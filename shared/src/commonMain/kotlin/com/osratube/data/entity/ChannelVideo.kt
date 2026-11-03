package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.Index
import com.osratube.core.util.nowMillis

@Entity(
    tableName = "channel_videos",
    primaryKeys = ["channelKey", "videoId"],
    indices = [
        Index(value = ["channelKey"]),
        Index(value = ["channelKey", "cachedAt"])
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
    val videoType: String = "VIDEO"
)
