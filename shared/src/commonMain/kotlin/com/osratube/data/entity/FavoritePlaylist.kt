package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.Index
import com.osratube.core.util.nowMillis

@Entity(
    tableName = "favorite_playlists",
    primaryKeys = ["profileId", "playlistUrl"],
    indices = [Index(value = ["profileId"])]
)
data class FavoritePlaylist(
    val playlistUrl: String,
    val profileId: String,
    val name: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String = "",
    val videoCount: Long = 0,
    val savedAt: Long = nowMillis()
)
