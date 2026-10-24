package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.osratube.core.util.nowMillis

@Entity(tableName = "channel_sync_state")
data class ChannelSyncState(
    @PrimaryKey val channelKey: String,
    val channelUrl: String,
    val channelName: String,
    val avatarUrl: String = "",
    val lastFetchedAt: Long = 0,
    val nextAttemptAt: Long = 0,
    val consecutiveFailures: Int = 0,
    val lastError: String? = null,
    val updatedAt: Long = nowMillis()
)
