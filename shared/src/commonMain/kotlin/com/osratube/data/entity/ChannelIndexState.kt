package com.osratube.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.util.nowMillis

/**
 * Room entity representing the global indexing state for an approved channel.
 * Kept completely decoupled from child profiles to allow cloud sync future-proofing.
 */
@Entity(tableName = "channel_index_state")
data class ChannelIndexState(
    @PrimaryKey val channelKey: String,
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
    @ColumnInfo(defaultValue = "0") val lastSuccessfulSyncAt: Long = 0L,
    @ColumnInfo(defaultValue = "0") val isComplete: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isPartial: Boolean = false,
    @ColumnInfo(defaultValue = "0") val consecutiveFailures: Int = 0,
    @ColumnInfo(defaultValue = "0") val nextAttemptAt: Long = 0L,
    @ColumnInfo(defaultValue = "0") val lastUploadCheckAt: Long = 0L,
    val updatedAt: Long = nowMillis()
)
