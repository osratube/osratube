package com.osratube.data.repository

import com.osratube.core.config.FetchConfig
import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.extractor.RateLimitException
import com.osratube.core.extractor.StalePageTokenException
import com.osratube.core.model.ChannelIndexPage
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.util.nowMillis
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncLog
import com.osratube.data.entity.IndexRoundState
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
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
    val completedChannels: Int = 0
)

data class OnboardingIndexResult(
    val enteredHome: Boolean,
    val readyChannelKey: String? = null,
    val timedOut: Boolean = false,
    val attemptedChannels: Int = 0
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

    suspend fun runRound(): IndexRoundResult {
        val now = clock()
        if (isPlaying()) {
            return IndexRoundResult(paused = true)
        }

        var roundState = store.getRoundState()
        if (roundState.circuitOpenUntil > now) {
            return IndexRoundResult(circuitOpenUntil = roundState.circuitOpenUntil)
        }
        if (roundState.circuitOpenUntil in 1 until now) {
            roundState = roundState.copy(circuitOpenUntil = 0L, consecutiveRoundFailures = 0)
        }
        roundState = roundState.copy(lastRoundStartedAt = now, updatedAt = now)
        store.upsertRoundState(roundState)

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
        var consecutiveFailures = 0

        for (channel in ordered) {
            if (isPlaying()) {
                store.upsertRoundState(
                    roundState.copy(updatedAt = clock())
                )
                return IndexRoundResult(
                    paused = true,
                    processedChannels = processed,
                    completedChannels = completed
                )
            }

            val currentState = store.getIndexState(channel.channelKey)
            if (currentState?.isComplete == true) continue
            if ((currentState?.nextAttemptAt ?: 0L) > clock()) continue

            processed++
            when (val result = indexChannelChunk(channel, pagesPerChannelPerRound)) {
                ChunkOutcome.Paused -> {
                    store.upsertRoundState(roundState.copy(updatedAt = clock()))
                    return IndexRoundResult(
                        paused = true,
                        processedChannels = processed,
                        completedChannels = completed
                    )
                }
                ChunkOutcome.RateLimited -> {
                    val openUntil = clock() + FetchConfig.INDEX_CIRCUIT_OPEN_DURATION_MS
                    roundState = roundState.copy(
                        circuitOpenUntil = openUntil,
                        consecutiveRoundFailures = roundState.consecutiveRoundFailures + 1,
                        updatedAt = clock()
                    )
                    store.upsertRoundState(roundState)
                    return IndexRoundResult(
                        circuitOpenUntil = openUntil,
                        processedChannels = processed,
                        completedChannels = completed
                    )
                }
                is ChunkOutcome.Failed -> {
                    consecutiveFailures++
                    if (consecutiveFailures >= FetchConfig.INDEX_CIRCUIT_FAILURE_THRESHOLD) {
                        val openUntil = clock() + FetchConfig.INDEX_CIRCUIT_OPEN_DURATION_MS
                        roundState = roundState.copy(
                            circuitOpenUntil = openUntil,
                            consecutiveRoundFailures = roundState.consecutiveRoundFailures + 1,
                            updatedAt = clock()
                        )
                        store.upsertRoundState(roundState)
                        return IndexRoundResult(
                            circuitOpenUntil = openUntil,
                            processedChannels = processed,
                            completedChannels = completed
                        )
                    }
                }
                is ChunkOutcome.Success -> {
                    consecutiveFailures = 0
                    if (result.completed) completed++
                }
            }
        }

        roundState = roundState.copy(
            lastRoundCompletedAt = clock(),
            consecutiveRoundFailures = 0,
            updatedAt = clock()
        )
        store.upsertRoundState(roundState)
        return IndexRoundResult(
            processedChannels = processed,
            completedChannels = completed
        )
    }

    /**
     * Sequential onboarding preparation: returns as soon as the first selected channel page is ready,
     * or when [maxWaitMs] elapses. A failing channel never blocks; remaining channels continue in rounds.
     */
    suspend fun indexOnboardingInitial(
        channels: List<AllowedChannel>,
        maxWaitMs: Long = 15_000L
    ): OnboardingIndexResult {
        val startedAt = clock()
        var attempted = 0
        for (channel in channels) {
            if (isPlaying()) {
                return OnboardingIndexResult(
                    enteredHome = false,
                    timedOut = false,
                    attemptedChannels = attempted
                )
            }
            if (clock() - startedAt >= maxWaitMs) {
                return OnboardingIndexResult(
                    enteredHome = false,
                    timedOut = true,
                    attemptedChannels = attempted
                )
            }
            attempted++
            val keyInfo = channel.toIndexKey()
            val result = indexChannelChunk(keyInfo, pagesPerChannelPerRound = 1)
            if (result is ChunkOutcome.Success) {
                val state = store.getIndexState(keyInfo.channelKey)
                if (result.pagesFetched > 0 || state?.indexedVideosCount ?: 0 > 0) {
                    return OnboardingIndexResult(
                        enteredHome = true,
                        readyChannelKey = keyInfo.channelKey,
                        timedOut = false,
                        attemptedChannels = attempted
                    )
                }
            }
        }
        return OnboardingIndexResult(
            enteredHome = false,
            timedOut = clock() - startedAt >= maxWaitMs,
            attemptedChannels = attempted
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
        var state = store.getIndexState(channel.channelKey) ?: ChannelIndexState(
            channelKey = channel.channelKey,
            channelId = channel.channelId.ifBlank { channel.channelKey },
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
                source.fetchIndexPage(channel.channelKey, channel.channelUrl, token)
            } catch (e: StalePageTokenException) {
                if (token != null && !staleRetried) {
                    staleRetried = true
                    state = state.copy(nextPageToken = null, updatedAt = clock())
                    store.upsertIndexState(state)
                    continue
                }
                val failures = state.consecutiveFailures + 1
                state = state.copy(
                    status = ChannelIndexStatus.FAILED,
                    consecutiveFailures = failures,
                    nextAttemptAt = clock() + FetchConfig.backoffDelayMs(failures),
                    lastError = e.message ?: "Stale page token",
                    updatedAt = clock()
                )
                store.upsertIndexState(state)
                return ChunkOutcome.Failed(e.message)
            } catch (e: RateLimitException) {
                state = state.copy(
                    lastError = e.message ?: "Rate limited",
                    updatedAt = clock()
                )
                store.upsertIndexState(state)
                return ChunkOutcome.RateLimited
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failures = state.consecutiveFailures + 1
                state = state.copy(
                    status = ChannelIndexStatus.FAILED,
                    consecutiveFailures = failures,
                    nextAttemptAt = clock() + FetchConfig.backoffDelayMs(failures),
                    lastError = e.message ?: e::class.simpleName ?: "Index failed",
                    updatedAt = clock()
                )
                store.upsertIndexState(state)
                return ChunkOutcome.Failed(state.lastError)
            }

            val now = clock()
            var count = store.upsertVideos(channel.channelKey, page.videos, now, now)
            val reachedCapBeforeTrim = count >= safetyMaxVideosPerChannel
            if (reachedCapBeforeTrim) {
                count = store.trimVideosToLimit(channel.channelKey, safetyMaxVideosPerChannel)
            }
            val completeByFeed = page.nextPageToken == null
            val completeByCap = count >= safetyMaxVideosPerChannel
            val isComplete = completeByFeed || completeByCap
            val newestVideo = page.videos.maxByOrNull { it.publishedAtEpochMs }
            val nextState = state.copy(
                channelId = state.channelId.ifBlank { channel.channelId.ifBlank { channel.channelKey } },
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
        val openUntil = now + FetchConfig.INDEX_CIRCUIT_OPEN_DURATION_MS
        store.upsertRoundState(
            roundState.copy(
                circuitOpenUntil = openUntil,
                consecutiveRoundFailures = roundState.consecutiveRoundFailures + 1,
                updatedAt = now
            )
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
        data object RateLimited : ChunkOutcome
        data class Failed(val error: String?) : ChunkOutcome
    }
}
