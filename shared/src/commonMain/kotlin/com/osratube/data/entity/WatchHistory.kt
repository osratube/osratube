package com.osratube.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import com.osratube.core.util.nowMillis

@Entity(
    tableName = "watch_history",
    primaryKeys = ["profileId", "videoId"],
    indices = [Index(value = ["profileId", "lastWatchedAt"])]
)
data class WatchHistory(
    val videoId: String,
    val profileId: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0,
    val lastPositionMs: Long = 0,
    val lastWatchedAt: Long = nowMillis(),
    @ColumnInfo(defaultValue = "0")
    val completedAtEpochMs: Long = 0L,
)
