package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.osratube.core.util.nowMillis

@Entity(
    tableName = "sync_log",
    indices = [
        Index(value = ["channelKey"]),
        Index(value = ["startedAt"])
    ]
)
data class ChannelSyncLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelKey: String,
    val startedAt: Long = nowMillis(),
    val completedAt: Long = 0L,
    val mode: String,
    val videosVisible: Int = 0,
    val videosNew: Int = 0,
    val videosMarkedMissing: Int = 0,
    val videosSoftDeleted: Int = 0,
    val videosRestored: Int = 0,
    val success: Boolean = false,
    val errorMessage: String? = null
)

