package com.osratube.desktop

import com.osratube.core.config.FetchConfig
import com.osratube.core.log.osraIndexLog
import com.osratube.data.local.AppDatabase
import com.osratube.data.repository.ChannelIndexEngine
import com.osratube.data.repository.IndexSyncMode
import com.osratube.data.repository.PlaybackActivityTracker
import com.osratube.data.repository.RoomChannelIndexStore
import com.osratube.extractor.NewPipeChannelIndexSource
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Desktop in-app indexing scheduler. Runs while the desktop app is open, resumes from Room state
 * on launch, pauses during playback, and follows the shared round/fairness policies.
 */
class DesktopChannelIndexRunner(
    private val database: AppDatabase,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val engine = ChannelIndexEngine(
        source = NewPipeChannelIndexSource,
        store = RoomChannelIndexStore(
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao(),
            roundStateDao = database.indexRoundStateDao()
        )
    )
    private val roundMutex = Mutex()
    private val wakeTick = MutableStateFlow(0)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private var schedulerJob: Job? = null

    fun start() {
        if (schedulerJob?.isActive == true) return
        schedulerJob = scope.launch { runLoop() }
    }

    /** Wakes the scheduler to run a round immediately (e.g. after onboarding or approving a channel). */
    fun triggerRoundNow() {
        start()
        wakeTick.value = wakeTick.value + 1
    }

    /**
     * Legacy entry point kept source-compatible for desktop management actions.
     * It wakes the in-app scheduler instead of launching a separate legacy pass.
     */
    fun startIndexing(
        channelKey: String,
        channelUrl: String,
        mode: IndexSyncMode = IndexSyncMode.INITIAL
    ): Job {
        triggerRoundNow()
        val job = scope.launch { }
        activeJobs[channelKey] = job
        job.invokeOnCompletion { activeJobs.remove(channelKey, job) }
        return job
    }

    fun cancelIndexing(channelKey: String) {
        activeJobs.remove(channelKey)?.cancel()
    }

    fun isIndexing(channelKey: String): Boolean =
        activeJobs[channelKey]?.isActive == true || schedulerJob?.isActive == true

    fun close() {
        schedulerJob?.cancel()
        schedulerJob = null
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        scope.cancel()
    }

    private suspend fun runLoop() {
        while (currentCoroutineContext().isActive) {
            if (PlaybackActivityTracker.isPlaying()) {
                osraIndexLog("desktop paused-for-playback")
                delayOrWake(FetchConfig.INDEX_PAUSED_RESCHEDULE_MS)
                continue
            }

            val hasIncomplete = hasIncompleteChannels()
            if (hasIncomplete) {
                var circuitUntil: Long? = null
                var paused = false
                try {
                    val result = roundMutex.withLock { engine.runRound() }
                    circuitUntil = result.circuitOpenUntil
                    paused = result.paused
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    osraIndexLog("desktop round error=${e.message ?: e::class.simpleName}")
                }
                val now = System.currentTimeMillis()
                if (paused) {
                    osraIndexLog("desktop paused-for-playback reschedule")
                    delayOrWake(FetchConfig.INDEX_PAUSED_RESCHEDULE_MS)
                    continue
                }
                if (circuitUntil != null) {
                    val waitMs = (circuitUntil - now).coerceAtLeast(1_000L)
                    osraIndexLog("desktop circuit-wait ms=$waitMs")
                    delayOrWake(waitMs)
                    continue
                }
                if (hasIncompleteChannels()) {
                    val delayMs = Random.nextLong(
                        FetchConfig.INDEX_ROUND_DELAY_MIN_MS,
                        FetchConfig.INDEX_ROUND_DELAY_MAX_MS + 1
                    )
                    osraIndexLog("desktop next-round delayMs=$delayMs")
                    delayOrWake(delayMs)
                }
            } else {
                runUploadsPass()
                delayOrWake(FetchConfig.INDEX_DAILY_UPLOAD_CHECK_INTERVAL_MS)
            }
        }
    }

    private suspend fun runUploadsPass() {
        if (PlaybackActivityTracker.isPlaying()) {
            osraIndexLog("desktop uploads paused-for-playback")
            return
        }
        val channels = database.channelDao().getAllUniqueAllowedChannels()
            .map { tripleKey(it.channelKey, it.channelId, it.channelUrl) to it.channelUrl }
            .distinctBy { it.first }
        for ((key, url) in channels) {
            if (PlaybackActivityTracker.isPlaying()) {
                osraIndexLog("desktop uploads paused-for-playback")
                return
            }
            val state = database.videoLibraryDao().getIndexState(key) ?: continue
            if (!state.isComplete) continue
            val result = runCatching { engine.checkNewUploads(key, url) }.getOrNull() ?: continue
            if (result.paused) return
            if (result.rateLimited) return
        }
    }

    private suspend fun hasIncompleteChannels(): Boolean {
        val keys = database.channelDao().getAllUniqueAllowedChannels()
            .map { tripleKey(it.channelKey, it.channelId, it.channelUrl) }
            .distinct()
        for (key in keys) {
            if (key.isBlank()) continue
            val state = database.videoLibraryDao().getIndexState(key)
            if (state?.isComplete != true) return true
        }
        return false
    }

    private fun tripleKey(channelKey: String, channelId: String, channelUrl: String): String =
        channelKey.ifBlank { channelId }.ifBlank { channelUrl }

    private suspend fun delayOrWake(ms: Long) {
        val startTick = wakeTick.value
        withTimeoutOrNull(ms.coerceAtLeast(0L)) {
            wakeTick.first { it != startTick }
        }
    }
}
