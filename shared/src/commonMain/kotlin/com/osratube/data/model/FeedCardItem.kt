package com.osratube.data.model

/**
 * Lightweight projection for feed cards on TV and Phone home screens.
 * Contains only the fields required for card rendering, avoiding heavy FTS/sync columns.
 */
data class FeedCardItem(
    val videoId: String,
    val channelKey: String,
    val videoUrl: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0,
    val publishedAtEpochMs: Long = -1,
    val cachedAt: Long = 0,
    val uploadDateText: String? = null,
    val viewCount: Long = -1
)

