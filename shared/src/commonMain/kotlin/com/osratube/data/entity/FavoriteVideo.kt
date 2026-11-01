package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.Index
import com.osratube.core.util.nowMillis

@Entity(
    tableName = "favorite_videos",
    primaryKeys = ["profileId", "videoId"],
    indices = [Index(value = ["profileId"])]
)
data class FavoriteVideo(
    val videoId: String,
    val profileId: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0,
    val savedAt: Long = nowMillis()
)
