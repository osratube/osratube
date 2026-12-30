package com.osratube.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.osratube.core.config.FetchConfig
import com.osratube.core.log.osraIndexLog
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import com.osratube.data.repository.ChannelIndexEngine
import com.osratube.data.repository.PlaybackActivityTracker
import com.osratube.data.repository.RoomChannelIndexStore
import com.osratube.extractor.NewPipeChannelIndexSource
import kotlin.random.Random

/**
 * Phone background indexing worker backed by the shared round-based engine.
 * When a video is playing, it exits immediately and reschedules a retry.
 */
class ChannelIndexWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val workType = inputData.getString(KEY_WORK_TYPE) ?: WORK_TYPE_ROUND
        val database = AppDatabase.getDatabase(applicationContext)
        val store = RoomChannelIndexStore(
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao(),
            roundStateDao = database.indexRoundStateDao()
        )
        val engine = ChannelIndexEngine(
            source = NewPipeChannelIndexSource,
            store = store
        )
        osraIndexLog("phone worker start workType=$workType")
        return when (workType) {
            WORK_TYPE_UPLOADS -> runUploadsCheck(database, engine)
            WORK_TYPE_RECONCILE -> runReconcile(database, engine)
            else -> runRound(database, engine)
        }
    }

    private suspend fun runRound(database: AppDatabase, engine: ChannelIndexEngine): Result {
        val slot = inputData.getString(KEY_SLOT) ?: ChannelIndexScheduler.SLOT_A
        if (!hasIncompleteChannels(database)) {
            osraIndexLog("phone round end no-incomplete-channels")
            return Result.success()
        }

        if (PlaybackActivityTracker.isPlaying()) {
            osraIndexLog("phone round paused-for-playback reschedule=${FetchConfig.INDEX_PAUSED_RESCHEDULE_MS}ms")
            ChannelIndexScheduler.scheduleNextRound(
                applicationContext,
                slot,
                FetchConfig.INDEX_PAUSED_RESCHEDULE_MS
            )
            return Result.success()
        }

        val bypassCircuit = inputData.getBoolean(KEY_BYPASS_CIRCUIT, false)
        val targetChannelKey = inputData.getString(KEY_TARGET_CHANNEL_KEY)
            ?.takeIf { it.isNotBlank() }
        val result = runCatching {
            engine.runRound(
                bypassCircuit = bypassCircuit,
                targetChannelKey = targetChannelKey
            )
        }.getOrNull()
        if (result == null) {
            if (hasIncompleteChannels(database)) {
                ChannelIndexScheduler.scheduleNextRound(
                    applicationContext,
                    slot,
                    Random.nextLong(
                        FetchConfig.INDEX_ROUND_DELAY_MIN_MS,
                        FetchConfig.INDEX_ROUND_DELAY_MAX_MS + 1
                    )
                )
            }
            return Result.success()
        }

        if (hasIncompleteChannels(database)) {
            val circuitUntil = result.circuitOpenUntil
            val delayMs = when {
                result.paused -> FetchConfig.INDEX_PAUSED_RESCHEDULE_MS
                result.systemicSlowdown -> {
                    val systemicDelay = FetchConfig.INDEX_SYSTEMIC_FAILURE_DELAY_MS
                    if (circuitUntil != null) {
                        val remaining = circuitUntil - System.currentTimeMillis()
                        maxOf(
                            systemicDelay,
                            remaining.coerceAtLeast(FetchConfig.INDEX_ROUND_DELAY_MIN_MS)
                        )
                    } else {
                        systemicDelay
                    }
                }
                circuitUntil != null -> {
                    val remaining = circuitUntil - System.currentTimeMillis()
                    remaining.coerceAtLeast(FetchConfig.INDEX_ROUND_DELAY_MIN_MS)
                }
                else -> Random.nextLong(
                    FetchConfig.INDEX_ROUND_DELAY_MIN_MS,
                    FetchConfig.INDEX_ROUND_DELAY_MAX_MS + 1
                )
            }
            osraIndexLog(
                "phone round scheduled slot=$slot delayMs=$delayMs " +
                    "systemic=${result.systemicSlowdown}"
            )
            ChannelIndexScheduler.scheduleNextRound(applicationContext, slot, delayMs)
        }
        return Result.success()
    }

    private suspend fun runUploadsCheck(database: AppDatabase, engine: ChannelIndexEngine): Result {
        if (PlaybackActivityTracker.isPlaying()) {
            osraIndexLog("phone uploads paused-for-playback reschedule")
            ChannelIndexScheduler.schedulePausedRetry(applicationContext, WORK_TYPE_UPLOADS)
            return Result.success()
        }
        val channels = database.channelDao().getAllUniqueAllowedChannels()
            .map { it.channelKey.ifBlank { it.channelId }.ifBlank { it.channelUrl } to it }
            .distinctBy { it.first }
        for ((channelKey, channel) in channels) {
            if (PlaybackActivityTracker.isPlaying()) {
                ChannelIndexScheduler.schedulePausedRetry(applicationContext, WORK_TYPE_UPLOADS)
                break
            }
            val state = database.videoLibraryDao().getIndexState(channelKey) ?: continue
            if (!state.isComplete) continue
            val res = runCatching {
                engine.checkNewUploads(channelKey, channel.channelUrl)
            }.getOrNull() ?: continue
            if (res.paused) {
                ChannelIndexScheduler.schedulePausedRetry(applicationContext, WORK_TYPE_UPLOADS)
                break
            }
            if (res.rateLimited) break
        }
        return Result.success()
    }

    private suspend fun runReconcile(database: AppDatabase, engine: ChannelIndexEngine): Result {
        if (PlaybackActivityTracker.isPlaying()) {
            osraIndexLog("phone reconcile paused-for-playback reschedule")
            ChannelIndexScheduler.schedulePausedRetry(applicationContext, WORK_TYPE_RECONCILE)
            return Result.success()
        }
        val channels = database.channelDao().getAllUniqueAllowedChannels()
            .map { it.channelKey.ifBlank { it.channelId }.ifBlank { it.channelUrl } to it }
            .distinctBy { it.first }
        for ((channelKey, channel) in channels) {
            if (PlaybackActivityTracker.isPlaying()) {
                ChannelIndexScheduler.schedulePausedRetry(applicationContext, WORK_TYPE_RECONCILE)
                break
            }
            val state = database.videoLibraryDao().getIndexState(channelKey) ?: continue
            if (!state.isComplete) continue
            val res = engine.reconcileChannel(channelKey, channel.channelUrl)
            if (res.aborted && res.error?.startsWith("Paused") == true) {
                ChannelIndexScheduler.schedulePausedRetry(applicationContext, WORK_TYPE_RECONCILE)
                break
            }
        }
        return Result.success()
    }

    private suspend fun hasIncompleteChannels(database: AppDatabase): Boolean {
        val channels = database.channelDao().getAllUniqueAllowedChannels()
            .map { it.channelKey.ifBlank { it.channelId }.ifBlank { it.channelUrl } }
            .distinct()
        for (key in channels) {
            if (key.isBlank()) continue
            val state = database.videoLibraryDao().getIndexState(key)
            if (state?.isComplete != true) return true
        }
        return false
    }

    companion object {
        // Legacy keys kept for any already-enqueued work during upgrade.
        const val KEY_CHANNEL_KEY = "channel_key"
        const val KEY_CHANNEL_URL = "channel_url"
        const val KEY_SYNC_MODE = "sync_mode"

        const val KEY_WORK_TYPE = "phone_work_type"
        const val KEY_SLOT = "phone_round_slot"
        const val KEY_BYPASS_CIRCUIT = "bypass_circuit"
        const val KEY_TARGET_CHANNEL_KEY = "target_channel_key"

        const val WORK_TYPE_ROUND = "round"
        const val WORK_TYPE_UPLOADS = "uploads"
        const val WORK_TYPE_RECONCILE = "reconcile"
    }
}
