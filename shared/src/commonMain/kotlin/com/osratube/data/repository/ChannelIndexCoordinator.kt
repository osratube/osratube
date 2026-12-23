package com.osratube.data.repository

import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.model.ChannelIndexProgress
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.model.IndexableVideo
import com.osratube.core.util.TextNormalizer
import com.osratube.core.util.nowMillis
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncLog
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao
import kotlin.random.Random
import kotlinx.coroutines.CancellationException

/**
 * Synchronization mode for channel video indexing.
 */
enum class IndexSyncMode {
    /**
     * Quick initial pass: indexes up to ~200 newest videos so the child can search immediately.
     */
    INITIAL,

    /**
     * Incremental add: indexes fresh new uploads first, then resumes any unfinished archive pass.
     * Never deletes or soft-deletes videos.
     */
    ADD,

    /**
     * Full reconciliation sync: walks all pages, updates metadata, and marks missing videos.
     * Performs safe soft-delete with 2-strike confirmation spaced by >= 24h.
     */
    SYNC,

    /**
     * Backward-compatible alias for exhaustive pass.
     */
    FULL,

    /**
     * Backward-compatible alias for incremental refresh.
     */
    INCREMENTAL
}

data class ChannelIndexResult(
    val channelKey: String,
    val success: Boolean,
    val videosIndexedThisRun: Int,
    val totalVideosInIndex: Int,
    val nextPageToken: String?,
    val error: String? = null
)

/**
 * Shared coordinator for indexing approved channels into the local Room database and FTS index.
 */
class ChannelIndexCoordinator(
    private val indexSource: ChannelIndexSource,
    private val videoLibraryDao: VideoLibraryDao,
    private val channelDao: ChannelDao,
    private val clock: () -> Long = { nowMillis() },
    private val delayMs: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) }
) {

    companion object {
        const val INITIAL_MAX_VIDEOS = 200
        const val MIN_MISS_INTERVAL_MS = 24L * 60 * 60 * 1000 // 24 hours
        const val PURGE_AFTER_MS = 30L * 24 * 60 * 60 * 1000 // 30 days
    }

    suspend fun syncChannel(
        channelKey: String,
        channelUrl: String,
        mode: IndexSyncMode = IndexSyncMode.INITIAL,
        onProgress: ((ChannelIndexProgress) -> Unit)? = null
    ): ChannelIndexResult {
        return when (mode) {
            IndexSyncMode.INITIAL -> runInitialOrAdd(channelKey, channelUrl, isInitial = true, onProgress = onProgress)
            IndexSyncMode.ADD, IndexSyncMode.INCREMENTAL, IndexSyncMode.FULL -> runInitialOrAdd(channelKey, channelUrl, isInitial = false, onProgress = onProgress)
            IndexSyncMode.SYNC -> runReconcileSync(channelKey, channelUrl, onProgress = onProgress)
        }
    }

    private suspend fun runInitialOrAdd(
        channelKey: String,
        channelUrl: String,
        isInitial: Boolean,
        onProgress: ((ChannelIndexProgress) -> Unit)?
    ): ChannelIndexResult {
        val existingState = videoLibraryDao.getIndexState(channelKey)
        val now = clock()

        val runningState = (existingState ?: ChannelIndexState(
            channelKey = channelKey,
            channelId = channelKey,
            channelUrl = channelUrl,
            channelName = existingState?.channelName ?: "",
            status = ChannelIndexStatus.RUNNING,
            updatedAt = now
        )).copy(
            status = ChannelIndexStatus.RUNNING,
            lastError = null,
            updatedAt = now
        )
        videoLibraryDao.upsertIndexState(runningState)
        onProgress?.invoke(
            ChannelIndexProgress(
                channelKey = channelKey,
                status = ChannelIndexStatus.RUNNING,
                indexedVideosCount = runningState.indexedVideosCount,
                totalVideosEstimate = runningState.totalVideosEstimate
            )
        )

        var totalIndexedThisRun = 0
        val newestKnownPublishedAt = existingState?.newestVideoPublishedAt ?: 0L
        val newestKnownVideoId = existingState?.newestVideoId
        var recordedNewestVideoId: String? = null
        var recordedNewestPublishedAt: Long = 0L
        var latestChannelName: String = existingState?.channelName.orEmpty()
        var latestAvatarUrl: String = existingState?.avatarUrl.orEmpty()
        var currentToken: String? = null

        try {
            // Stage 1: New uploads pass (starts from newest)
            var shouldStopNewPass = false
            while (!shouldStopNewPass) {
                val page = indexSource.fetchChannelPage(channelKey, channelUrl, currentToken)
                if (page.channelName.isNotBlank()) latestChannelName = page.channelName
                if (page.avatarUrl.isNotBlank()) latestAvatarUrl = page.avatarUrl

                val pageVideos = page.videos
                val freshVideos = mutableListOf<IndexableVideo>()

                if (!isInitial && newestKnownPublishedAt > 0) {
                    for (v in pageVideos) {
                        if (v.videoId == newestKnownVideoId || (v.publishedAtEpochMs in 1..newestKnownPublishedAt)) {
                            shouldStopNewPass = true
                            break
                        }
                        freshVideos.add(v)
                    }
                } else {
                    freshVideos.addAll(pageVideos)
                }

                if (freshVideos.isNotEmpty()) {
                    if (recordedNewestVideoId == null) {
                        recordedNewestVideoId = freshVideos.first().videoId
                        recordedNewestPublishedAt = freshVideos.first().publishedAtEpochMs
                    }
                    val entities = freshVideos.map { it.toEntity(cachedAt = clock(), lastSeenAt = clock()) }
                    videoLibraryDao.upsertVideosWithFts(entities)
                    totalIndexedThisRun += entities.size
                }

                if (isInitial && totalIndexedThisRun >= INITIAL_MAX_VIDEOS) {
                    shouldStopNewPass = true
                }

                currentToken = page.nextPageToken
                if (currentToken == null) {
                    shouldStopNewPass = true
                }

                val currentTotal = videoLibraryDao.getVideoCount(channelKey)
                onProgress?.invoke(
                    ChannelIndexProgress(
                        channelKey = channelKey,
                        status = ChannelIndexStatus.RUNNING,
                        indexedVideosCount = currentTotal,
                        totalVideosEstimate = page.totalVideosEstimate ?: maxOf(currentTotal, totalIndexedThisRun)
                    )
                )

                if (!shouldStopNewPass && currentToken != null) {
                    delayMs(Random.nextLong(1500, 2500))
                }
            }

            // Stage 2 for ADD mode: If previous archive pass was incomplete, resume it
            var finalNextPageToken = if (isInitial) currentToken else existingState?.nextPageToken
            if (!isInitial && finalNextPageToken != null) {
                var archiveToken: String? = finalNextPageToken
                var shouldStopArchive = false
                while (!shouldStopArchive && archiveToken != null) {
                    val page = indexSource.fetchChannelPage(channelKey, channelUrl, archiveToken)
                    val entities = page.videos.map { it.toEntity(cachedAt = clock(), lastSeenAt = clock()) }
                    if (entities.isNotEmpty()) {
                        videoLibraryDao.upsertVideosWithFts(entities)
                        totalIndexedThisRun += entities.size
                    }

                    archiveToken = page.nextPageToken
                    finalNextPageToken = archiveToken

                    if (archiveToken == null) {
                        shouldStopArchive = true
                    } else {
                        delayMs(Random.nextLong(1500, 2500))
                    }
                }
            }

            val finalCount = videoLibraryDao.getVideoCount(channelKey)
            val completedState = runningState.copy(
                channelName = latestChannelName.ifBlank { runningState.channelName },
                avatarUrl = latestAvatarUrl.ifBlank { runningState.avatarUrl },
                status = ChannelIndexStatus.COMPLETED,
                indexedVideosCount = finalCount,
                lastSyncedAt = clock(),
                nextPageToken = finalNextPageToken,
                newestVideoId = recordedNewestVideoId ?: existingState?.newestVideoId,
                newestVideoPublishedAt = maxOf(recordedNewestPublishedAt, existingState?.newestVideoPublishedAt ?: 0L),
                lastError = null,
                updatedAt = clock()
            )
            videoLibraryDao.upsertIndexState(completedState)

            onProgress?.invoke(
                ChannelIndexProgress(
                    channelKey = channelKey,
                    status = ChannelIndexStatus.COMPLETED,
                    indexedVideosCount = finalCount,
                    totalVideosEstimate = finalCount
                )
            )

            return ChannelIndexResult(
                channelKey = channelKey,
                success = true,
                videosIndexedThisRun = totalIndexedThisRun,
                totalVideosInIndex = finalCount,
                nextPageToken = finalNextPageToken
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failedState = runningState.copy(
                status = ChannelIndexStatus.FAILED,
                nextPageToken = currentToken ?: existingState?.nextPageToken,
                lastError = e.message ?: e::class.simpleName ?: "Sync failed",
                updatedAt = clock()
            )
            videoLibraryDao.upsertIndexState(failedState)

            onProgress?.invoke(
                ChannelIndexProgress(
                    channelKey = channelKey,
                    status = ChannelIndexStatus.FAILED,
                    indexedVideosCount = videoLibraryDao.getVideoCount(channelKey),
                    lastError = failedState.lastError
                )
            )

            return ChannelIndexResult(
                channelKey = channelKey,
                success = false,
                videosIndexedThisRun = totalIndexedThisRun,
                totalVideosInIndex = videoLibraryDao.getVideoCount(channelKey),
                nextPageToken = currentToken,
                error = failedState.lastError
            )
        }
    }

    private suspend fun runReconcileSync(
        channelKey: String,
        channelUrl: String,
        onProgress: ((ChannelIndexProgress) -> Unit)?
    ): ChannelIndexResult {
        val existingState = videoLibraryDao.getIndexState(channelKey)
        val now = clock()
        val startedAt = now

        // Requirement 6: Do not reconcile before initial indexing is completed
        if (existingState == null || existingState.status != ChannelIndexStatus.COMPLETED) {
            val errorMsg = "Cannot reconcile channel before initial indexing is completed"
            videoLibraryDao.insertSyncLog(
                ChannelSyncLog(
                    channelKey = channelKey,
                    startedAt = startedAt,
                    completedAt = clock(),
                    mode = "SYNC",
                    success = false,
                    errorMessage = errorMsg
                )
            )
            return ChannelIndexResult(
                channelKey = channelKey,
                success = false,
                videosIndexedThisRun = 0,
                totalVideosInIndex = videoLibraryDao.getVideoCount(channelKey),
                nextPageToken = null,
                error = errorMsg
            )
        }

        val runningState = existingState.copy(
            status = ChannelIndexStatus.RUNNING,
            lastError = null,
            updatedAt = now
        )
        videoLibraryDao.upsertIndexState(runningState)
        onProgress?.invoke(
            ChannelIndexProgress(
                channelKey = channelKey,
                status = ChannelIndexStatus.RUNNING,
                indexedVideosCount = runningState.indexedVideosCount,
                totalVideosEstimate = runningState.totalVideosEstimate
            )
        )

        val seenLiveVideos = mutableListOf<IndexableVideo>()
        val seenTokens = mutableSetOf<String>()
        var currentToken: String? = null
        var walkFinished = false
        var latestChannelName = existingState.channelName
        var latestAvatarUrl = existingState.avatarUrl

        try {
            while (!walkFinished) {
                if (currentToken != null && !seenTokens.add(currentToken)) {
                    throw IllegalStateException("Pagination loop detected with token: $currentToken")
                }

                val page = indexSource.fetchChannelPage(channelKey, channelUrl, currentToken)
                if (page.channelName.isNotBlank()) latestChannelName = page.channelName
                if (page.avatarUrl.isNotBlank()) latestAvatarUrl = page.avatarUrl

                seenLiveVideos.addAll(page.videos)

                currentToken = page.nextPageToken
                if (currentToken == null) {
                    walkFinished = true
                } else {
                    delayMs(Random.nextLong(1500, 2500))
                }
            }

            val existingDbVideos = videoLibraryDao.getAllVideosForChannel(channelKey)
            val activeDbVideos = existingDbVideos.filter { it.deletedAt == null }

            // Requirement 2b: Empty list when videos previously existed is treated as anomaly
            if (seenLiveVideos.isEmpty() && activeDbVideos.isNotEmpty()) {
                throw IllegalStateException("Live channel returned 0 videos while local database contains ${activeDbVideos.size}. Reconcile aborted to prevent accidental data loss.")
            }

            // Save/update live videos into database
            val entities = seenLiveVideos.map { it.toEntity(cachedAt = clock(), lastSeenAt = clock()) }
            if (entities.isNotEmpty()) {
                videoLibraryDao.upsertVideosWithFts(entities)
            }

            val liveVideoIds = seenLiveVideos.map { it.videoId }.toSet()
            val liveVideoIdList = liveVideoIds.toList()

            // Reset miss counters for all seen live videos in SQLite-safe chunks (< 999 params)
            if (liveVideoIdList.isNotEmpty()) {
                liveVideoIdList.chunked(500).forEach { chunk ->
                    videoLibraryDao.markVideosSeen(channelKey, chunk, now)
                }
            }

            var markedMissingCount = 0
            var softDeletedCount = 0
            var restoredCount = 0

            // Re-fetch all DB videos to inspect latest counters
            val updatedDbVideos = videoLibraryDao.getAllVideosForChannel(channelKey)

            for (video in updatedDbVideos) {
                if (video.videoId in liveVideoIds) {
                    if (video.deletedAt != null) {
                        restoredCount++
                    }
                } else {
                    // Video is absent from live feed
                    val lastMiss = video.lastMissAt
                    if (lastMiss == null) {
                        // First miss
                        videoLibraryDao.recordMiss(channelKey, video.videoId, now)
                        markedMissingCount++
                    } else {
                        // Subsequent miss: only strike if >= 24h passed
                        val timeSinceLastMiss = now - lastMiss
                        if (timeSinceLastMiss >= MIN_MISS_INTERVAL_MS) {
                            videoLibraryDao.recordMiss(channelKey, video.videoId, now)
                            markedMissingCount++
                            val newMissCount = video.missCount + 1
                            if (newMissCount >= 2 && video.deletedAt == null) {
                                videoLibraryDao.softDeleteVideo(channelKey, video.videoId, now)
                                softDeletedCount++
                            }
                        }
                    }
                }
            }

            // Purge expired records (deletedAt > 30 days)
            val purgeCutoff = now - PURGE_AFTER_MS
            videoLibraryDao.purgeExpiredDeletedVideos(purgeCutoff)

            val finalActiveCount = videoLibraryDao.getVideoCount(channelKey)
            val completedState = runningState.copy(
                channelName = latestChannelName.ifBlank { runningState.channelName },
                avatarUrl = latestAvatarUrl.ifBlank { runningState.avatarUrl },
                status = ChannelIndexStatus.COMPLETED,
                indexedVideosCount = finalActiveCount,
                lastSyncedAt = clock(),
                lastSuccessfulSyncAt = clock(),
                lastError = null,
                updatedAt = clock()
            )
            videoLibraryDao.upsertIndexState(completedState)

            // Record successful sync log
            videoLibraryDao.insertSyncLog(
                ChannelSyncLog(
                    channelKey = channelKey,
                    startedAt = startedAt,
                    completedAt = clock(),
                    mode = "SYNC",
                    videosVisible = finalActiveCount,
                    videosNew = entities.size,
                    videosMarkedMissing = markedMissingCount,
                    videosSoftDeleted = softDeletedCount,
                    videosRestored = restoredCount,
                    success = true
                )
            )

            onProgress?.invoke(
                ChannelIndexProgress(
                    channelKey = channelKey,
                    status = ChannelIndexStatus.COMPLETED,
                    indexedVideosCount = finalActiveCount,
                    totalVideosEstimate = finalActiveCount
                )
            )

            return ChannelIndexResult(
                channelKey = channelKey,
                success = true,
                videosIndexedThisRun = entities.size,
                totalVideosInIndex = finalActiveCount,
                nextPageToken = null
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errorMsg = e.message ?: e::class.simpleName ?: "Reconcile failed"
            val failedState = runningState.copy(
                status = ChannelIndexStatus.FAILED,
                lastError = errorMsg,
                updatedAt = clock()
            )
            videoLibraryDao.upsertIndexState(failedState)

            videoLibraryDao.insertSyncLog(
                ChannelSyncLog(
                    channelKey = channelKey,
                    startedAt = startedAt,
                    completedAt = clock(),
                    mode = "SYNC",
                    videosVisible = videoLibraryDao.getVideoCount(channelKey),
                    success = false,
                    errorMessage = errorMsg
                )
            )

            onProgress?.invoke(
                ChannelIndexProgress(
                    channelKey = channelKey,
                    status = ChannelIndexStatus.FAILED,
                    indexedVideosCount = videoLibraryDao.getVideoCount(channelKey),
                    lastError = errorMsg
                )
            )

            return ChannelIndexResult(
                channelKey = channelKey,
                success = false,
                videosIndexedThisRun = 0,
                totalVideosInIndex = videoLibraryDao.getVideoCount(channelKey),
                nextPageToken = null,
                error = errorMsg
            )
        }
    }

    suspend fun unapproveChannel(profileId: String, channel: AllowedChannel): Boolean {
        channelDao.deleteChannel(channel)
        val remainingUsages = channelDao.countChannelUsages(channel.channelKey)
        return if (remainingUsages <= 0) {
            videoLibraryDao.deleteVideosForChannel(channel.channelKey)
            videoLibraryDao.deleteFtsForChannel(channel.channelKey)
            videoLibraryDao.deleteIndexState(channel.channelKey)
            true
        } else {
            false
        }
    }
}

/**
 * Converts [IndexableVideo] to [ChannelVideo] entity for database insertion.
 */
fun IndexableVideo.toEntity(
    cachedAt: Long = nowMillis(),
    lastSeenAt: Long = nowMillis()
): ChannelVideo {
    return ChannelVideo(
        channelKey = channelKey,
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        publishedAtEpochMs = publishedAtEpochMs,
        uploadDateText = uploadDateText,
        viewCount = viewCount,
        cachedAt = cachedAt,
        normalizedTitle = normalizedTitle.ifBlank { TextNormalizer.normalize(title) },
        normalizationVersion = normalizationVersion,
        videoType = videoType,
        missCount = 0,
        missingSince = null,
        lastMissAt = null,
        lastSeenAt = lastSeenAt,
        deletedAt = null
    )
}
