package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.osratube.core.util.nowMillis

@Entity(tableName = "video_metadata")
data class VideoMetadata(
    @PrimaryKey val videoId: String,
    val title: String,
    val fetchedAt: Long = nowMillis()
)
