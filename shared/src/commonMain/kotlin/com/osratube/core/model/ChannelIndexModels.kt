package com.osratube.core.model

import com.osratube.core.util.TextNormalizer

/**
 * Domain model representing an indexed video for local search.
 *
 * Requirements:
 * - [title] is the original, unmodified title from YouTube. It is preserved exactly as received
 *   for display purposes and is never overwritten.
 * - [normalizedTitle] is the normalized title computed via [TextNormalizer] for search matching.
 * - Natural primary key is YouTube's [videoId] and [channelKey].
 * - [videoType] is recorded for future-proofing ("VIDEO", "PLAYLIST_ITEM", etc.).
 */
data class IndexableVideo(
    val videoId: String,
    val videoUrl: String,
    val title: String,
    val normalizedTitle: String = TextNormalizer.normalize(title),
    val channelKey: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0,
    val publishedAtEpochMs: Long = -1,
    val uploadDateText: String? = null,
    val viewCount: Long = -1,
    val videoType: String = "VIDEO",
    val normalizationVersion: Int = TextNormalizer.CURRENT_VERSION
)

/**
 * One page of indexed videos returned by a [com.osratube.core.extractor.ChannelIndexSource].
 */
data class ChannelIndexPage(
    val channelKey: String,
    val channelName: String,
    val avatarUrl: String = "",
    val videos: List<IndexableVideo>,
    val nextPageToken: String? = null,
    val totalVideosEstimate: Int? = null
)

enum class ChannelIndexStatus {
    PENDING,
    RUNNING,
    COMPLETED,
    FAILED
}

data class ChannelRecentUpload(
    val videoId: String,
    val title: String = "",
    val publishedAtEpochMs: Long = -1L
)

data class ChannelIndexProgress(
    val channelKey: String,
    val status: ChannelIndexStatus,
    val indexedVideosCount: Int,
    val totalVideosEstimate: Int = 0,
    val lastError: String? = null
)

/**
 * Global index metadata per approved channel.
 * Completely separate from per-child/profile tables.
 */
data class ChannelIndexMetadata(
    val channelKey: String,
    val channelId: String,
    val channelUrl: String,
    val channelName: String,
    val avatarUrl: String = "",
    val status: ChannelIndexStatus = ChannelIndexStatus.PENDING,
    val indexedVideosCount: Int = 0,
    val totalVideosEstimate: Int = 0,
    val lastSyncedAt: Long = 0,
    val indexVersion: Int = 1,
    val nextPageToken: String? = null,
    val newestVideoId: String? = null,
    val newestVideoPublishedAt: Long = 0,
    val lastError: String? = null,
    val updatedAt: Long = 0
)
