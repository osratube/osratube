package com.osratube.data.repository

import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.model.ChannelIndexProgress
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.model.IndexableVideo
import com.osratube.core.util.TextNormalizer
import com.osratube.core.util.nowMillis
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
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
     * Exhaustive pass: continues paging through the entire channel history until no more pages exist.
     */
    FULL,

    /**
     * Incremental refresh: checks newest videos and stops as soon as already-indexed videos are encountered.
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
 *
 * Capabilities:
 * - Sequentially pages through channel videos via [ChannelIndexSource].
 * - Resumable after network interruption or app pause via stored `nextPageToken`.
 * - Polite rate-limiting between page requests (1.5s - 2.5s jittered delay).
 * - Excludes Shorts and Live streams at storage time.
 * - Stores original title for display and normalized title for FTS matching.
 * - Reference-counted removal of channel data when unapproved.
 */
class ChannelIndexCoordinator(
    private val indexSource: ChannelIndexSource,
    private val videoLibraryDao: VideoLibraryDao,
    private val channelDao: ChannelDao,
    private val clock: () -> Long = { nowMillis() },
    private val delayMs: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) }
) {

    /**
     * Indexes videos for a single approved channel.
     *
     * @param channelKey Canonical YouTube channel id/key.
     * @param channelUrl Full URL to the channel.
     * @param mode [IndexSyncMode] to execute.
     * @param onProgress Optional callback reporting progress.
     */
    suspend fun syncChannel(
        channelKey: String,
        channelUrl: String,
        mode: IndexSyncMode = IndexSyncMode.INITIAL,
        onProgress: ((ChannelIndexProgress) -> Unit)? = null
    ): ChannelIndexResult {
        val existingState = videoLibraryDao.getIndexState(channelKey)
        val now = clock()

        // 1. Mark state as RUNNING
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

        // 2. Determine initial token
        var currentToken: String? = when (mode) {
            IndexSyncMode.FULL -> existingState?.nextPageToken // Resume if previous token exists
            IndexSyncMode.INITIAL, IndexSyncMode.INCREMENTAL -> null // Newest first
        }

        var totalIndexedThisRun = 0
        var shouldStop = false
        val maxVideosForRun = when (mode) {
            IndexSyncMode.INITIAL -> 200
            IndexSyncMode.FULL, IndexSyncMode.INCREMENTAL -> Int.MAX_VALUE
        }
        val newestKnownPublishedAt = existingState?.newestVideoPublishedAt ?: 0L
        val newestKnownVideoId = existingState?.newestVideoId
        var recordedNewestVideoId: String? = null
        var recordedNewestPublishedAt: Long = 0L
        var latestChannelName: String = existingState?.channelName.orEmpty()
        var latestAvatarUrl: String = existingState?.avatarUrl.orEmpty()

        try {
            while (!shouldStop) {
                val page = indexSource.fetchChannelPage(channelKey, channelUrl, currentToken)

                if (page.channelName.isNotBlank()) latestChannelName = page.channelName
                if (page.avatarUrl.isNotBlank()) latestAvatarUrl = page.avatarUrl

                val pageVideos = page.videos

                // Check incremental stop condition
                val videosToStore = if (mode == IndexSyncMode.INCREMENTAL && newestKnownPublishedAt > 0) {
                    val freshVideos = mutableListOf<IndexableVideo>()
                    for (v in pageVideos) {
                        if (v.videoId == newestKnownVideoId || (v.publishedAtEpochMs in 1..newestKnownPublishedAt)) {
                            shouldStop = true
                            break
                        }
                        freshVideos.add(v)
                    }
                    freshVideos
                } else {
                    pageVideos
                }

                if (videosToStore.isNotEmpty()) {
                    // Track newest video published date/id
                    val pageNewest = videosToStore.firstOrNull()
                    if (recordedNewestVideoId == null && pageNewest != null) {
                        recordedNewestVideoId = pageNewest.videoId
                        recordedNewestPublishedAt = pageNewest.publishedAtEpochMs
                    }

                    // Save batch to database with FTS
                    val entities = videosToStore.map { it.toEntity(cachedAt = clock()) }
                    videoLibraryDao.upsertVideosWithFts(entities)
                    totalIndexedThisRun += entities.size
                }

                // Update intermediate progress
                val currentTotalCount = videoLibraryDao.getVideoCount(channelKey)
                onProgress?.invoke(
                    ChannelIndexProgress(
                        channelKey = channelKey,
                        status = ChannelIndexStatus.RUNNING,
                        indexedVideosCount = currentTotalCount,
                        totalVideosEstimate = page.totalVideosEstimate ?: maxOf(currentTotalCount, maxVideosForRun)
                    )
                )

                // Check initial limit
                if (mode == IndexSyncMode.INITIAL && totalIndexedThisRun >= maxVideosForRun) {
                    shouldStop = true
                }

                currentToken = page.nextPageToken
                if (currentToken == null) {
                    shouldStop = true
                }

                // Polite rate limiting between requests
                if (!shouldStop && currentToken != null) {
                    val delay = Random.nextLong(1500, 2500)
                    delayMs(delay)
                }
            }

            // 3. Mark COMPLETED
            val finalCount = videoLibraryDao.getVideoCount(channelKey)
            val completedState = runningState.copy(
                channelName = latestChannelName.ifBlank { runningState.channelName },
                avatarUrl = latestAvatarUrl.ifBlank { runningState.avatarUrl },
                status = ChannelIndexStatus.COMPLETED,
                indexedVideosCount = finalCount,
                lastSyncedAt = clock(),
                nextPageToken = currentToken,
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
                nextPageToken = currentToken
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failedState = runningState.copy(
                status = ChannelIndexStatus.FAILED,
                nextPageToken = currentToken,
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

    /**
     * Unapproves a channel for a child profile.
     * Removes the channel's indexed videos, FTS rows, and index metadata ONLY IF no other child profile uses it.
     *
     * @return true if the channel videos were deleted (zero remaining references), false if kept.
     */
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
fun IndexableVideo.toEntity(cachedAt: Long = nowMillis()): ChannelVideo {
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
        videoType = videoType
    )
}
