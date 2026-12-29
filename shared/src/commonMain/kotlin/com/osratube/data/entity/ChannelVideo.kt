package com.osratube.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import com.osratube.core.util.nowMillis

@Entity(
    tableName = "channel_videos",
    primaryKeys = ["channelKey", "videoId"],
    indices = [
        Index(value = ["channelKey"]),
        Index(value = ["channelKey", "cachedAt"]),
        Index(value = ["channelKey", "deletedAt"]),
        Index(value = ["deletedAt"]),
        Index(
            value = ["channelKey", "publishedAtEpochMs"],
            name = "index_channel_videos_channel_published"
        ),
        Index(
            value = ["deletedAt", "publishedAtEpochMs", "cachedAt", "videoId"],
            name = "index_channel_videos_feed_order"
        )
    ]
)
data class ChannelVideo(
    val channelKey: String,
    val videoId: String,
    val videoUrl: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0,
    val publishedAtEpochMs: Long = -1,
    val uploadDateText: String? = null,
    val viewCount: Long = -1,
    val cachedAt: Long = nowMillis(),
    val normalizedTitle: String = "",
    val normalizationVersion: Int = 1,
    val videoType: String = "VIDEO",
    @ColumnInfo(defaultValue = "0") val missCount: Int = 0,
    val missingSince: Long? = null,
    val lastMissAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val lastSeenAt: Long = 0L,
    val deletedAt: Long? = null
)
