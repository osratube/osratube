package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_metadata")
data class VideoMetadata(
    @PrimaryKey val videoId: String,
    val title: String,
    val fetchedAt: Long = System.currentTimeMillis()
)
