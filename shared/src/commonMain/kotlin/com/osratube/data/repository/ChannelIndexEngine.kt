package com.osratube.data.repository

import com.osratube.core.config.FetchConfig
import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.extractor.PlatformIoException
import com.osratube.core.extractor.RateLimitException
import com.osratube.core.extractor.StalePageTokenException
import com.osratube.core.log.osraIndexLog
import com.osratube.core.model.ChannelIndexPage
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.util.nowMillis
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncLog
import com.osratube.data.entity.IndexRoundState
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay

data class IndexChannelChunkResult(
    val pagesFetched: Int,
    val completed: Boolean,
    val paused: Boolean = false,
    val rateLimited: Boolean = false,
    val failed: Boolean = false,
    val error: String? = null
)

data class IndexRoundResult(
    val paused: Boolean = false,
    val circuitOpenUntil: Long? = null,
    val processedChannels: Int = 0,
    val completedChannels: Int = 0,
    val failedChannels: Int = 0,
    val succeededChannels: Int = 0,
    val systemicSlowdown: Boolean = false,
    val manualBypassCooldownUntil: Long? = null
)

internal object ManualBypassGate {
    private var lastBypassAtMs: Long = 0L

    fun cooldownUntil(now: Long, cooldownMs: Long): Long {
        if (lastBypassAtMs <= 0L) return 0L
        return lastBypassAtMs + cooldownMs
    }

    fun markStarted(now: Long) {
        lastBypassAtMs = now
    }

    fun resetForTest() {
        lastBypassAtMs = 0L
    }
}

private object CircuitReasonTracker {
    private var lastOpenUntil: Long = 0L
    private var lastReason: String = "unknown"

    fun record(openUntil: Long, reason: String) {
        lastOpenUntil = openUntil
        lastReason = reason
    }

    fun reasonFor(openUntil: Long): String =
        if (lastOpenUntil == openUntil) lastReason else "unknown"

    fun clear() {
        lastOpenUntil = 0L
        lastReason = "unknown"
    }
}

data class OnboardingChannelProgress(
    val channelKey: String,
    val channelName: String,
    val percent: Int,
    val failed: Boolean = false
)

data class OnboardingProgress(
    val channels: List<OnboardingChannelProgress>,
    val overallPercent: Int
)

data class OnboardingIndexResult(
    val enteredHome: Boolean,
    val readyChannelKey: String? = null,
    val timedOut: Boolean = false,
    val attemptedChannels: Int = 0,
    val completedChannels: Int = 0,
    val failedChannels: Int = 0,
    val abortedByRateLimit: Boolean = false
)

data class NewUploadsCheckResult(
    val checked: Boolean,
    val hasNewUploads: Boolean = false,
    val fetchedFirstPage: Boolean = false,
    val skipped: Boolean = false,
    val paused: Boolean = false,
    val rateLimited: Boolean = false
)

data class ReconcileResult(
    val success: Boolean,
    val aborted: Boolean = false,
    val wouldDeleteCount: Int = 0,
    val activeCount: Int = 0,
    val error: String? = null
)

/**
 * New round-based indexing engine introduced in Phase A.
 * Legacy platform workers keep using [ChannelIndexCoordinator] until each platform is migrated.
 */
class ChannelIndexEngine(
    private val source: ChannelIndexSource,
    private val store: ChannelIndexStore,
    private val clock: () -> Long = { nowMillis() },
    private val delayMs: suspend (Long) -> Unit = { delay(it) },
    private val isPlaying: () -> Boolean = { PlaybackActivityTracker.isPlaying() },
    private val random: Random = Random.Default,
    private val safetyMaxVideosPerChannel: Int = FetchConfig.INDEX_SAFETY_MAX_VIDEOS_PER_CHANNEL,
    private val pagesPerChannelPerRound: Int = FetchConfig.INDEX_PAGES_PER_CHANNEL_PER_ROUND,
    private val channelRoundBudgetMs: Long = FetchConfig.INDEX_CHANNEL_ROUND_BUDGET_MS,
    private val requestDelayMs: LongRange = FetchConfig.REQUEST_DELAY_MIN_MS..FetchConfig.REQUEST_DELAY_MAX_MS
) {

    suspend fun runRound(
        bypassCircuit: Boolean = false,
        targetChannelKey: String? = null
    ): IndexRoundResult {
        val now = clock()
        if (isPlaying()) {
            osraIndexLog("round paused-for-playback")
            return IndexRoundResult(paused = true)
        }

        var roundState = store.getRoundState()
        val resolvedTarget = targetChannelKey?.takeIf { it.isNotBlank() }
        val manualBypass = bypassCircuit || resolvedTarget != null
        if (manualBypass) {
            val cooldownUntil = ManualBypassGate.cooldownUntil(
                now,
                FetchConfig.INDEX_MANUAL_BYPASS_COOLDOWN_MS
            )
            if (cooldownUntil > now) {
                val remainingMs = cooldownUntil - now
                val circuitActive = roundState.circuitOpenUntil > now
                osraIndexLog(
                    "round skipped manual-cooldown remainingMs=$remainingMs circuitOpen=$circuitActive"
                )
                return IndexRoundResult(
                    circuitOpenUntil = roundState.circuitOpenUntil.takeIf { it > now },
                    manualBypassCooldownUntil = cooldownUntil
                )
            }
        }

        val circuitActive = roundState.circuitOpenUntil > now
        if (circuitActive && !manualBypass) {
            val remainingMs = (roundState.circuitOpenUntil - now).coerceAtLeast(0L)
            val reason = CircuitReasonTracker.reasonFor(roundState.circuitOpenUntil)
            osraIndexLog(
                "round skipped circuit-open until=${roundState.circuitOpenUntil} " +
                    "remainingMs=$remainingMs reason=$reason"
            )
            return IndexRoundResult(circuitOpenUntil = roundState.circuitOpenUntil)
        }
        if (!circuitActive && roundState.circuitOpenUntil in 1 until now) {
            roundState = roundState.copy(circuitOpenUntil = 0L, consecutiveRoundFailures = 0)
            CircuitReasonTracker.clear()
        }
        if (manualBypass) {
            ManualBypassGate.markStarted(now)
            val remainingMs = (roundState.circuitOpenUntil - now).coerceAtLeast(0L)
            osraIndexLog(
                "round manual-bypass target=${resolvedTarget ?: "all"} " +
                    "circuitOpen=$circuitActive remainingMs=$remainingMs"
            )
        }
        val manualCooldownUntil = if (manualBypass) {
            now + FetchConfig.INDEX_MANUAL_BYPASS_COOLDOWN_MS
        } else {
            null
        }
        roundState = roundState.copy(lastRoundStartedAt = now, updatedAt = now)
        store.upsertRoundState(roundState)
        osraIndexLog("round start")

        val states = store.getAllowedChannels()
            .map { it.toIndexKey() }
            .filter { it.channelKey.isNotBlank() }
            .distinctBy { it.channelKey }

        val channelStates = states.associate { channel ->
            channel.channelKey to store.getIndexState(channel.channelKey)
        }
        val ordered = states.sortedWith(
            compareBy<ChannelKeyInfo>(
                { channelStates[it.channelKey]?.updatedAt ?: 0L },
                { it.channelKey }
            )
        )

        var processed = 0
        var completed = 0
        var failedChannels = 0
        var succeededChannels = 0
        var consecutiveNetworkFailures = 0

        for (channel in ordered) {
            if (isPlaying()) {
                osraIndexLog("round paused-for-playback")
                store.upsertRoundState(
                    roundState.copy(updatedAt = clock())
                )
                return IndexRoundResult(
                    paused = true,
                    processedChannels = processed,
                    completedChannels = completed,
                    failedChannels = failedChannels,
                    succeededChannels = succeededChannels,
                    manualBypassCooldownUntil = manualCooldownUntil
                )
            }

            val currentState = store.getIndexState(channel.channelKey)
            if (currentState?.isComplete == true) continue
            val bypassThisChannel = resolvedTarget != null && channel.channelKey == resolvedTarget
            if (!bypassThisChannel && (currentState?.nextAttemptAt ?: 0L) > clock()) continue

            processed++
            when (val result = indexChannelChunk(channel, pagesPerChannelPerRound)) {
                ChunkOutcome.Paused -> {
                    store.upsertRoundState(roundState.copy(updatedAt = clock()))
                    return IndexRoundResult(
                        paused = true,
                        processedChannels = processed,
                        completedChannels = completed,
                        failedChannels = failedChannels,
                        succeededChannels = succeededChannels,
                        manualBypassCooldownUntil = manualCooldownUntil
                    )
                }
                is ChunkOutcome.RateLimited -> {
                    val openUntil = maxOf(
                        roundState.circuitOpenUntil,
                        clock() + FetchConfig.INDEX_CIRCUIT_OPEN_DURATION_MS
                    )
                    roundState = roundState.copy(
                        circuitOpenUntil = openUntil,
                        consecutiveRoundFailures = roundState.consecutiveRoundFailures + 1,
                        updatedAt = clock()
                    )
                    store.upsertRoundState(roundState)
                    CircuitReasonTracker.record(openUntil, "rate-limit")
                    osraIndexLog(
                        "circuit opened until=$openUntil reason=rate-limit " +
                            "channel=${result.channelKey} " +
                            "error=${result.error::class.simpleName} " +
                            "message=${result.error.message} " +
                            "consecutiveFailures=$consecutiveNetworkFailures " +
                            "threshold=${FetchConfig.INDEX_CIRCUIT_FAILURE_THRESHOLD}"
                    )
                    return IndexRoundResult(
                        circuitOpenUntil = openUntil,
                        processedChannels = processed,
                        completedChannels = completed,
                        failedChannels = failedChannels,
                        succeededChannels = succeededChannels,
                        manualBypassCooldownUntil = manualCooldownUntil
                    )
                }
                is ChunkOutcome.Failed -> {
                    failedChannels++
                    if (result.globalNetworkFailure) {
                        consecutiveNetworkFailures++
                        osraIndexLog(
                            "round network-failure consecutive=$consecutiveNetworkFailures " +
                                "threshold=${FetchConfig.INDEX_CIRCUIT_FAILURE_THRESHOLD} " +
                                "channel=${result.channelKey} " +
                                "error=${result.error::class.simpleName} " +
                                "message=${result.error.message}"
                        )
                        if (consecutiveNetworkFailures >= FetchConfig.INDEX_CIRCUIT_FAILURE_THRESHOLD) {
                            val openUntil = maxOf(
                                roundState.circuitOpenUntil,
                                clock() + FetchConfig.INDEX_CIRCUIT_OPEN_DURATION_MS
                            )
                            roundState = roundState.copy(
                                circuitOpenUntil = openUntil,
                                consecutiveRoundFailures = roundState.consecutiveRoundFailures + 1,
                                updatedAt = clock()
                            )
                            store.upsertRoundState(roundState)
                            CircuitReasonTracker.record(openUntil, "network-io")
                            osraIndexLog(
                                "circuit opened until=$openUntil reason=network-io " +
                                    "channel=${result.channelKey} " +
                                    "error=${result.error::class.simpleName} " +
                                    "message=${result.error.message} " +
                                    "consecutiveFailures=$consecutiveNetworkFailures " +
                                    "threshold=${FetchConfig.INDEX_CIRCUIT_FAILURE_THRESHOLD}"
                            )
                            return IndexRoundResult(
                                circuitOpenUntil = openUntil,
                                processedChannels = processed,
                                completedChannels = completed,
                                failedChannels = failedChannels,
                                succeededChannels = succeededChannels,
                                manualBypassCooldownUntil = manualCooldownUntil
                            )
                        }
                    }
                }
                is ChunkOutcome.Success -> {
                    succeededChannels++
                    consecutiveNetworkFailures = 0
                    if (result.completed) completed++
                }
            }
        }

        val systemicSlowdown = failedChannels >= FetchConfig.INDEX_CIRCUIT_FAILURE_THRESHOLD &&
            succeededChannels == 0 &&
            processed > 0
        if (systemicSlowdown) {
            osraIndexLog(
                "round systemic-failure failures=$failedChannels successes=$succeededChannels " +
                    "delayMs=${FetchConfig.INDEX_SYSTEMIC_FAILURE_DELAY_MS} action=slowdown"
            )
        }
        val preservedCircuitUntil = roundState.circuitOpenUntil.takeIf { it > clock() }
        roundState = roundState.copy(
            lastRoundCompletedAt = clock(),
            consecutiveRoundFailures = 0,
            updatedAt = clock()
        )
        store.upsertRoundState(roundState)
        osraIndexLog(
            "round end processed=$processed completed=$completed " +
                "failed=$failedChannels succeeded=$succeededChannels"
        )
        return IndexRoundResult(
            circuitOpenUntil = preservedCircuitUntil,
            processedChannels = processed,
            completedChannels = completed,
            failedChannels = failedChannels,
            succeededChannels = succeededChannels,
            systemicSlowdown = systemicSlowdown,
            manualBypassCooldownUntil = manualCooldownUntil
        )
    }

    /**
     * Sequential onboarding preparation with a global video budget (default 60) distributed
     * across the selected channels. Progress is reported as percentages only. A failing channel
     * never blocks the rest.
     */
    suspend fun indexOnboardingInitial(
        channels: List<AllowedChannel>,
        totalBudget: Int = FetchConfig.INDEX_ONBOARDING_TOTAL_VIDEO_BUDGET,
        maxWaitMs: Long = Long.MAX_VALUE,
        onProgress: suspend (OnboardingProgress) -> Unit = {}
    ): OnboardingIndexResult {
        val keyed = channels
            .map { it.toIndexKey() }
            .filter { it.channelKey.isNotBlank() }
            .distinctBy { it.channelKey }
        if (keyed.isEmpty()) {
            onProgress(OnboardingProgress(emptyList(), 100))
            return OnboardingIndexResult(enteredHome = true)
        }
        val n = keyed.size
        val base = totalBudget / n
        val remainder = totalBudget % n
        val progress = keyed.map { info ->
            OnboardingChannelProgress(
                channelKey = info.channelKey,
                channelName = info.channelName,
                percent = 0
            )
        }.toMutableList()
        val channelCounts = MutableList(keyed.size) { 0 }
        for (index in keyed.indices) {
            channelCounts[index] = store.getVideoCount(keyed[index].channelKey)
        }
        var lastOverallPercent = 0

        suspend fun emitProgress() {
            val totalIndexed = channelCounts
                .sum()
                .coerceAtLeast(0)
                .coerceAtMost(totalBudget)
            val overall = if (totalBudget > 0) {
                (totalIndexed * 100) / totalBudget
            } else {
                100
            }.coerceIn(0, 100)
            lastOverallPercent = maxOf(lastOverallPercent, overall)
            onProgress(OnboardingProgress(progress.toList(), lastOverallPercent))
        }
        emitProgress()

        var completed = 0
        var failed = 0
        var attempted = 0
        var abortedByRateLimit = false
        for ((index, info) in keyed.withIndex()) {
            if (store.getRoundState().circuitOpenUntil > clock()) {
                abortedByRateLimit = true
                osraIndexLog("onboarding aborted circuit-open")
                break
            }
            val quota = base + if (index < remainder) 1 else 0
            if (quota <= 0) {
                progress[index] = progress[index].copy(percent = 100)
                completed++
                emitProgress()
                continue
            }
            attempted++
            val result = indexOnboardingChannel(info, quota) { inserted, channelCount ->
                val pct = ((inserted * 100) / quota).coerceIn(0, 100)
                progress[index] = progress[index].copy(percent = pct, failed = false)
                channelCounts[index] = maxOf(channelCounts[index], channelCount)
                emitProgress()
            }
            if (result.success) {
                completed++
                progress[index] = progress[index].copy(percent = 100, failed = false)
            } else {
                failed++
                val pct = ((result.inserted * 100) / quota).coerceIn(0, 100)
                progress[index] = progress[index].copy(percent = pct, failed = true)
            }
            emitProgress()
            if (result.rateLimited) {
                abortedByRateLimit = true
                osraIndexLog("onboarding aborted rate-limit channel=${info.channelKey}")
                break
            }
        }
        return OnboardingIndexResult(
            enteredHome = abortedByRateLimit || failed == 0,
            timedOut = false,
            attemptedChannels = attempted,
            completedChannels = completed,
            failedChannels = failed,
            abortedByRateLimit = abortedByRateLimit
        )
    }

    private data class OnboardingChannelResult(
        val success: Boolean,
        val inserted: Int,
        val error: String? = null,
        val rateLimited: Boolean = false
    )

    private suspend fun indexOnboardingChannel(
        channel: ChannelKeyInfo,
        quota: Int,
        onIndexed: suspend (inserted: Int, channelCount: Int) -> Unit
    ): OnboardingChannelResult {
        var effectiveKey = channel.channelKey
        var state = store.getIndexState(effectiveKey) ?: ChannelIndexState(
            channelKey = effectiveKey,
            channelId = channel.channelId.ifBlank { effectiveKey },
            channelUrl = channel.channelUrl,
            channelName = channel.channelName
        )
        var inserted = 0
        var pagesRead = 0
        var lastSavedNextToken: String? = null
        var pageExhausted = false
        var cutMidPage = false
        var failed = false
        var rateLimited = false
        var errorMessage: String? = null
        var currentToken: String? = null
        var latestName = state.channelName.ifBlank { channel.channelName }
        var latestAvatar = state.avatarUrl.ifBlank { channel.avatarUrl }

        try {
            while (inserted < quota) {
                if (isPlaying()) break
                delayForRequest()
                osraIndexLog(
                    "onboarding channel=$effectiveKey ${if (currentToken != null) "resume-from-token" else "initial-page"}"
                )
                val page = source.fetchIndexPage(effectiveKey, channel.channelUrl, currentToken)
                pagesRead++
                val resolvedKey = page.channelKey.ifBlank { effectiveKey }
                if (page.channelName.isNotBlank()) latestName = page.channelName
                if (page.avatarUrl.isNotBlank()) latestAvatar = page.avatarUrl
                if (resolvedKey != effectiveKey || page.channelName.isNotBlank() || page.avatarUrl.isNotBlank()) {
                    store.adoptResolvedChannel(
                        oldKey = effectiveKey,
                        newKey = resolvedKey,
                        channelId = resolvedKey,
                        channelName = latestName,
                        avatarUrl = latestAvatar
                    )
                    if (resolvedKey != effectiveKey) {
                        effectiveKey = resolvedKey
                        state = state.copy(channelKey = effectiveKey, channelId = effectiveKey)
                    }
                }
                val remaining = quota - inserted
                val take = page.videos.take(remaining)
                if (take.isNotEmpty()) {
                    for (video in take) {
                        val now = clock()
                        val channelCount = store.upsertVideos(
                            effectiveKey,
                            listOf(video),
                            now,
                            now
                        )
                        inserted++
                        onIndexed(inserted, channelCount)
                        // Let the UI render the progress step before saving the next video.
                        kotlinx.coroutines.yield()
                    }
                }
                if (take.size < page.videos.size) {
                    cutMidPage = true
                    lastSavedNextToken = null
                    break
                }
                if (page.nextPageToken == null) {
                    pageExhausted = true
                    lastSavedNextToken = null
                    break
                }
                lastSavedNextToken = page.nextPageToken
                currentToken = page.nextPageToken
                if (inserted >= quota) break
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RateLimitException) {
            failed = true
            rateLimited = true
            errorMessage = e.message ?: "Rate limited"
            openCircuit(clock(), e)
        } catch (e: Exception) {
            if (currentCoroutineContext()[Job]?.isActive == false) {
                throw CancellationException("Onboarding cancelled", e)
            }
            failed = true
            errorMessage = e.message ?: e::class.simpleName ?: "Index failed"
        }

        val now = clock()
        val dbCount = store.getVideoCount(effectiveKey)
        val failures = if (failed) state.consecutiveFailures + 1 else 0
        val isComplete = !failed && pageExhausted && !cutMidPage
        val nextToken = when {
            failed -> lastSavedNextToken
            pageExhausted -> null
            cutMidPage -> null // background round will refetch page 1 and recover un-taken videos
            else -> lastSavedNextToken
        }
        state = state.copy(
            channelId = effectiveKey,
            channelUrl = state.channelUrl.ifBlank { channel.channelUrl },
            channelName = latestName,
            avatarUrl = latestAvatar,
            status = when {
                failed -> ChannelIndexStatus.FAILED
                isComplete -> ChannelIndexStatus.COMPLETED
                else -> ChannelIndexStatus.PENDING
            },
            indexedVideosCount = dbCount,
            nextPageToken = nextToken,
            isComplete = isComplete,
            isPartial = false,
            consecutiveFailures = failures,
            nextAttemptAt = if (failed) now + FetchConfig.backoffDelayMs(failures) else 0L,
            lastError = errorMessage,
            lastSyncedAt = if (!failed && inserted > 0) now else state.lastSyncedAt,
            lastSuccessfulSyncAt = if (!failed && inserted > 0) now else state.lastSuccessfulSyncAt,
            updatedAt = now
        )
        store.upsertIndexState(state)
        osraIndexLog("onboarding channel=$effectiveKey pages=$pagesRead count=$dbCount complete=$isComplete failed=$failed")
        return OnboardingChannelResult(
            success = !failed,
            inserted = inserted,
            error = errorMessage,
            rateLimited = rateLimited
        )
    }

    /**
     * Daily lightweight new-uploads check for completed channels.
     * Uses RSS when available; falls back to one NewPipe first page; does not restart archive indexing.
     */
    suspend fun checkNewUploads(
        channelKey: String,
        channelUrl: String,
        force: Boolean = false
    ): NewUploadsCheckResult {
        if (isPlaying()) return NewUploadsCheckResult(checked = false, paused = true)
        val now = clock()
        var state = store.getIndexState(channelKey)
        if (!force && state != null &&
            state.lastUploadCheckAt > 0L &&
            now - state.lastUploadCheckAt < FetchConfig.INDEX_DAILY_UPLOAD_CHECK_INTERVAL_MS
        ) {
            return NewUploadsCheckResult(checked = false, skipped = true)
        }

        val recent = try {
            delayForRequest()
            source.fetchRecentUploads(channelKey, channelUrl)
        } catch (e: RateLimitException) {
            openCircuit(now, e)
            return NewUploadsCheckResult(checked = false, rateLimited = true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null // unsupported/failed RSS -> fallback to first page
        }

        val baseState = state ?: ChannelIndexState(
            channelKey = channelKey,
            channelId = channelKey,
            channelUrl = channelUrl,
            channelName = ""
        )
        val hasNewFromRss = recent?.any { upload ->
            store.getVideo(channelKey, upload.videoId) == null
        } ?: false

        if (recent != null && !hasNewFromRss) {
            state = baseState.copy(lastUploadCheckAt = now, updatedAt = now)
            store.upsertIndexState(state)
            return NewUploadsCheckResult(checked = true, hasNewUploads = false, fetchedFirstPage = false)
        }

        if (recent == null) {
            return try {
                delayForRequest()
                val page = source.fetchIndexPage(channelKey, channelUrl, null)
                val hasNew = page.videos.any { store.getVideo(channelKey, it.videoId) == null }
                if (hasNew) {
                    val count = store.upsertVideos(channelKey, page.videos, now, now)
                    state = baseState.copy(
                        channelName = page.channelName.ifBlank { baseState.channelName },
                        avatarUrl = page.avatarUrl.ifBlank { baseState.avatarUrl },
                        indexedVideosCount = count,
                        lastUploadCheckAt = now,
                        updatedAt = now
                    )
                    store.upsertIndexState(state)
                } else {
                    store.upsertIndexState(baseState.copy(lastUploadCheckAt = now, updatedAt = now))
                }
                NewUploadsCheckResult(
                    checked = true,
                    hasNewUploads = hasNew,
                    fetchedFirstPage = true
                )
            } catch (e: RateLimitException) {
                openCircuit(now, e)
                NewUploadsCheckResult(checked = false, rateLimited = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                NewUploadsCheckResult(checked = false, fetchedFirstPage = true, rateLimited = false)
            }
        }

        return try {
            delayForRequest()
            val page = source.fetchIndexPage(channelKey, channelUrl, null)
            val count = store.upsertVideos(channelKey, page.videos, now, now)
            state = baseState.copy(
                channelName = page.channelName.ifBlank { baseState.channelName },
                avatarUrl = page.avatarUrl.ifBlank { baseState.avatarUrl },
                indexedVideosCount = count,
                lastUploadCheckAt = now,
                lastSyncedAt = now,
                lastSuccessfulSyncAt = now,
                newestVideoId = page.videos.firstOrNull()?.videoId ?: baseState.newestVideoId,
                newestVideoPublishedAt = maxOf(
                    page.videos.maxOfOrNull { it.publishedAtEpochMs } ?: 0L,
                    baseState.newestVideoPublishedAt
                ),
                updatedAt = now
            )
            store.upsertIndexState(state)
            NewUploadsCheckResult(checked = true, hasNewUploads = true, fetchedFirstPage = true)
        } catch (e: RateLimitException) {
            openCircuit(now, e)
            NewUploadsCheckResult(checked = false, rateLimited = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NewUploadsCheckResult(checked = false, fetchedFirstPage = true)
        }
    }

    /**
     * Safe reconciliation (SYNC): full successful walk required; abort if >30% of active videos
     * would be deleted. The abort event is stored in sync_log only (no parent notification UI in Phase A).
     */
    suspend fun reconcileChannel(
        channelKey: String,
        channelUrl: String,
        minMissIntervalMs: Long = 24L * 60 * 60 * 1000,
        purgeAfterMs: Long = 30L * 24 * 60 * 60 * 1000
    ): ReconcileResult {
        val startedAt = clock()
        if (isPlaying()) {
            return ReconcileResult(success = false, aborted = true, error = "Paused: video playing")
        }
        val state = store.getIndexState(channelKey)
        if (state?.isComplete != true) {
            val error = "Cannot reconcile before channel indexing is complete"
            store.insertSyncLog(
                ChannelSyncLog(
                    channelKey = channelKey,
                    startedAt = startedAt,
                    completedAt = clock(),
                    mode = "SYNC",
                    success = false,
                    errorMessage = error
                )
            )
            return ReconcileResult(success = false, aborted = true, error = error)
        }

        val liveVideos = mutableListOf<com.osratube.core.model.IndexableVideo>()
        val seenTokens = mutableSetOf<String>()
        var token: String? = null
        var guard = 0
        try {
            while (true) {
                if (isPlaying()) {
                    val error = "Paused: video playing"
                    store.insertSyncLog(
                        ChannelSyncLog(
                            channelKey = channelKey,
                            startedAt = startedAt,
                            completedAt = clock(),
                            mode = "SYNC",
                            success = false,
                            errorMessage = error
                        )
                    )
                    return ReconcileResult(success = false, aborted = true, error = error)
                }
                if (token != null && !seenTokens.add(token)) {
                    throw IllegalStateException("Pagination loop detected")
                }
                delayForRequest()
                val page = source.fetchIndexPage(channelKey, channelUrl, token)
                liveVideos += page.videos
                token = page.nextPageToken
                guard++
                if (guard > 10_000) throw IllegalStateException("Reconcile page limit exceeded")
                if (token == null) break
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is RateLimitException) openCircuit(clock(), e)
            val error = e.message ?: e::class.simpleName ?: "Sync failed"
            store.insertSyncLog(
                ChannelSyncLog(
                    channelKey = channelKey,
                    startedAt = startedAt,
                    completedAt = clock(),
                    mode = "SYNC",
                    success = false,
                    errorMessage = error
                )
            )
            return ReconcileResult(success = false, aborted = true, error = error)
        }

        val existing = store.getAllVideosForChannel(channelKey).filter { it.deletedAt == null }
        if (liveVideos.isEmpty() && existing.isNotEmpty()) {
            val error = "Live channel returned 0 videos while local DB has ${existing.size}; aborting"
            store.insertSyncLog(
                ChannelSyncLog(
                    channelKey = channelKey,
                    startedAt = startedAt,
                    completedAt = clock(),
                    mode = "SYNC",
                    videosVisible = 0,
                    success = false,
                    errorMessage = error
                )
            )
            return ReconcileResult(success = false, aborted = true, error = error)
        }

        val liveIds = liveVideos.map { it.videoId }.toSet()
        val wouldDelete = existing.count { it.videoId !in liveIds }
        val deleteRatio = if (existing.isEmpty()) 0.0 else wouldDelete.toDouble() / existing.size.toDouble()
        if (existing.isNotEmpty() && deleteRatio > 0.30) {
            val error = "Reconcile aborted: would delete $wouldDelete of ${existing.size} videos (>30%)"
            store.insertSyncLog(
                ChannelSyncLog(
                    channelKey = channelKey,
                    startedAt = startedAt,
                    completedAt = clock(),
                    mode = "SYNC",
                    videosVisible = liveVideos.size,
                    videosMarkedMissing = wouldDelete,
                    success = false,
                    errorMessage = error
                )
            )
            return ReconcileResult(
                success = false,
                aborted = true,
                wouldDeleteCount = wouldDelete,
                activeCount = existing.size,
                error = error
            )
        }

        val now = clock()
        store.upsertVideos(channelKey, liveVideos, now, now)
        store.markVideosSeen(channelKey, liveIds.toList(), now)

        var markedMissing = 0
        var softDeleted = 0
        var restored = 0
        val updatedExisting = store.getAllVideosForChannel(channelKey)
        for (video in updatedExisting) {
            if (video.videoId in liveIds) {
                if (video.deletedAt != null) restored++
            } else {
                val lastMiss = video.lastMissAt
                if (lastMiss == null) {
                    store.recordMiss(channelKey, video.videoId, now)
                    markedMissing++
                } else if (now - lastMiss >= minMissIntervalMs) {
                    store.recordMiss(channelKey, video.videoId, now)
                    markedMissing++
                    if (video.missCount + 1 >= 2 && video.deletedAt == null) {
                        store.softDeleteVideo(channelKey, video.videoId, now)
                        softDeleted++
                    }
                }
            }
        }
        store.purgeExpiredDeletedVideos(now - purgeAfterMs)
        store.insertSyncLog(
            ChannelSyncLog(
                channelKey = channelKey,
                startedAt = startedAt,
                completedAt = clock(),
                mode = "SYNC",
                videosVisible = liveVideos.size,
                videosNew = liveVideos.size,
                videosMarkedMissing = markedMissing,
                videosSoftDeleted = softDeleted,
                videosRestored = restored,
                success = true
            )
        )
        return ReconcileResult(
            success = true,
            wouldDeleteCount = wouldDelete,
            activeCount = existing.size
        )
    }

    private suspend fun indexChannelChunk(
        channel: ChannelKeyInfo,
        pagesPerChannelPerRound: Int
    ): ChunkOutcome {
        var effectiveKey = channel.channelKey
        var state = store.getIndexState(effectiveKey) ?: ChannelIndexState(
            channelKey = effectiveKey,
            channelId = channel.channelId.ifBlank { effectiveKey },
            channelUrl = channel.channelUrl,
            channelName = channel.channelName
        )
        val startedAt = clock()
        var pages = 0
        var staleRetried = false

        while (pages < pagesPerChannelPerRound) {
            if (isPlaying()) return ChunkOutcome.Paused
            if (pages > 0 && clock() - startedAt >= channelRoundBudgetMs) break

            state = state.copy(status = ChannelIndexStatus.RUNNING, updatedAt = clock())
            store.upsertIndexState(state)

            val token = state.nextPageToken
            val page: ChannelIndexPage = try {
                delayForRequest()
                if (token == null) {
                    osraIndexLog("channel=$effectiveKey page=${pages + 1} initial-page")
                } else {
                    osraIndexLog("channel=$effectiveKey page=${pages + 1} resume-from-token")
                }
                source.fetchIndexPage(effectiveKey, channel.channelUrl, token)
            } catch (e: StalePageTokenException) {
                if (token != null && !staleRetried) {
                    staleRetried = true
                    osraIndexLog("channel=$effectiveKey restart-from-page-1 after stale-token")
                    state = state.copy(nextPageToken = null, updatedAt = clock())
                    store.upsertIndexState(state)
                    continue
                }
                val failures = state.consecutiveFailures + 1
                val nextAttemptAt = clock() + FetchConfig.backoffDelayMs(failures)
                state = state.copy(
                    status = ChannelIndexStatus.FAILED,
                    consecutiveFailures = failures,
                    nextAttemptAt = nextAttemptAt,
                    lastError = e.message ?: "Stale page token",
                    updatedAt = clock()
                )
                store.upsertIndexState(state)
                osraIndexLog(
                    "channel=$effectiveKey failed kind=stale-token " +
                        "error=${e::class.simpleName} message=${e.message} " +
                        "consecutiveFailures=$failures nextAttemptAt=$nextAttemptAt"
                )
                return ChunkOutcome.Failed(
                    channelKey = effectiveKey,
                    error = e,
                    kind = "stale-token",
                    globalNetworkFailure = false
                )
            } catch (e: RateLimitException) {
                state = state.copy(
                    status = ChannelIndexStatus.PENDING,
                    lastError = e.message ?: "Rate limited",
                    updatedAt = clock()
                )
                store.upsertIndexState(state)
                osraIndexLog(
                    "channel=$effectiveKey failed kind=rate-limit " +
                        "error=${e::class.simpleName} message=${e.message} " +
                        "retryAfterMs=${e.retryAfterMs} " +
                        "consecutiveFailures=${state.consecutiveFailures}"
                )
                return ChunkOutcome.RateLimited(effectiveKey, e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failures = state.consecutiveFailures + 1
                val nextAttemptAt = clock() + FetchConfig.backoffDelayMs(failures)
                val kind = if (e is PlatformIoException) "network-io" else "extraction"
                state = state.copy(
                    status = ChannelIndexStatus.FAILED,
                    consecutiveFailures = failures,
                    nextAttemptAt = nextAttemptAt,
                    lastError = e.message ?: e::class.simpleName ?: "Index failed",
                    updatedAt = clock()
                )
                store.upsertIndexState(state)
                osraIndexLog(
                    "channel=$effectiveKey failed kind=$kind " +
                        "error=${e::class.simpleName} message=${e.message} " +
                        "consecutiveFailures=$failures nextAttemptAt=$nextAttemptAt"
                )
                return ChunkOutcome.Failed(
                    channelKey = effectiveKey,
                    error = e,
                    kind = kind,
                    globalNetworkFailure = e is PlatformIoException
                )
            }

            val resolvedKey = page.channelKey.ifBlank { effectiveKey }
            if (resolvedKey != effectiveKey || page.channelName.isNotBlank() || page.avatarUrl.isNotBlank()) {
                store.adoptResolvedChannel(
                    oldKey = effectiveKey,
                    newKey = resolvedKey,
                    channelId = resolvedKey,
                    channelName = page.channelName.ifBlank {
                        state.channelName.ifBlank { channel.channelName }
                    },
                    avatarUrl = page.avatarUrl.ifBlank {
                        state.avatarUrl.ifBlank { channel.avatarUrl }
                    }
                )
                if (resolvedKey != effectiveKey) {
                    effectiveKey = resolvedKey
                    state = state.copy(channelKey = effectiveKey, channelId = effectiveKey)
                }
            }
            val now = clock()
            var count = store.upsertVideos(effectiveKey, page.videos, now, now)
            val reachedCapBeforeTrim = count >= safetyMaxVideosPerChannel
            if (reachedCapBeforeTrim) {
                count = store.trimVideosToLimit(effectiveKey, safetyMaxVideosPerChannel)
            }
            val completeByFeed = page.nextPageToken == null
            val completeByCap = count >= safetyMaxVideosPerChannel
            val isComplete = completeByFeed || completeByCap
            val newestVideo = page.videos.maxByOrNull { it.publishedAtEpochMs }
            val nextState = state.copy(
                channelId = effectiveKey,
                channelUrl = state.channelUrl.ifBlank { channel.channelUrl },
                channelName = page.channelName.ifBlank {
                    state.channelName.ifBlank { channel.channelName }
                },
                avatarUrl = page.avatarUrl.ifBlank {
                    state.avatarUrl.ifBlank { channel.avatarUrl }
                },
                status = if (isComplete) ChannelIndexStatus.COMPLETED else ChannelIndexStatus.PENDING,
                indexedVideosCount = count,
                totalVideosEstimate = page.totalVideosEstimate ?: state.totalVideosEstimate,
                nextPageToken = if (isComplete) null else page.nextPageToken,
                isComplete = isComplete,
                isPartial = completeByCap,
                consecutiveFailures = 0,
                nextAttemptAt = 0L,
                lastError = null,
                lastSyncedAt = now,
                lastSuccessfulSyncAt = now,
                newestVideoId = newestVideo?.videoId ?: page.videos.firstOrNull()?.videoId ?: state.newestVideoId,
                newestVideoPublishedAt = maxOf(
                    newestVideo?.publishedAtEpochMs ?: 0L,
                    state.newestVideoPublishedAt
                ),
                updatedAt = now
            )
            state = nextState
            store.upsertIndexState(nextState)
            pages++
            osraIndexLog("channel=$effectiveKey page=$pages count=$count complete=$isComplete")
            if (isComplete) return ChunkOutcome.Success(pages, completed = true)
        }
        if (state.status == ChannelIndexStatus.RUNNING) {
            state = state.copy(status = ChannelIndexStatus.PENDING, updatedAt = clock())
            store.upsertIndexState(state)
        }
        return ChunkOutcome.Success(pages, completed = state.isComplete)
    }

    private suspend fun delayForRequest() {
        val min = requestDelayMs.first.coerceAtLeast(0L)
        val max = requestDelayMs.last.coerceAtLeast(min)
        val wait = if (max > min) random.nextLong(min, max + 1) else min
        if (wait > 0L) delayMs(wait)
    }

    private suspend fun openCircuit(now: Long, error: Throwable) {
        val roundState = store.getRoundState()
        val openUntil = maxOf(
            roundState.circuitOpenUntil,
            now + FetchConfig.INDEX_CIRCUIT_OPEN_DURATION_MS
        )
        store.upsertRoundState(
            roundState.copy(
                circuitOpenUntil = openUntil,
                consecutiveRoundFailures = roundState.consecutiveRoundFailures + 1,
                updatedAt = now
            )
        )
        val reason = if (error is RateLimitException) "rate-limit" else "network-io"
        CircuitReasonTracker.record(openUntil, reason)
        osraIndexLog(
            "circuit opened until=$openUntil reason=$reason " +
                "error=${error::class.simpleName} message=${error.message}"
        )
    }

    private fun AllowedChannel.toIndexKey(): ChannelKeyInfo = ChannelKeyInfo(
        channelKey = channelKey.ifBlank { channelId }.ifBlank { channelUrl },
        channelId = channelId,
        channelUrl = channelUrl,
        channelName = channelName,
        avatarUrl = thumbnailUrl
    )

    private data class ChannelKeyInfo(
        val channelKey: String,
        val channelId: String,
        val channelUrl: String,
        val channelName: String,
        val avatarUrl: String
    )

    private sealed interface ChunkOutcome {
        data class Success(val pagesFetched: Int, val completed: Boolean) : ChunkOutcome
        data object Paused : ChunkOutcome
        data class RateLimited(val channelKey: String, val error: Throwable) : ChunkOutcome
        data class Failed(
            val channelKey: String,
            val error: Throwable,
            val kind: String,
            val globalNetworkFailure: Boolean
        ) : ChunkOutcome
    }
}
