package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "blocked_videos",
    indices = [Index(value = ["profileId", "videoId"], unique = true)]
)
data class BlockedVideo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val videoId: String,
    val videoTitle: String,
    val channelName: String
)
