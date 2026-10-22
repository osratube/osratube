package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "watch_history",
    indices = [Index(value = ["profileId"])]
)
data class WatchHistory(
    @PrimaryKey val videoId: String,
    val profileId: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0,
    val lastPositionMs: Long = 0,
    val lastWatchedAt: Long = System.currentTimeMillis()
)
