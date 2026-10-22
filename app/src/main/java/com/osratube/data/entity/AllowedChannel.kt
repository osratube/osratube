package com.osratube.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "allowed_channels",
    indices = [
        Index(value = ["profileId", "channelUrl"], unique = true),
        Index(value = ["profileId", "channelKey"])
    ]
)
data class AllowedChannel(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val channelId: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String = "",
    val videoCount: Long = 0,
    @ColumnInfo(defaultValue = "''")
    val channelKey: String = ""
)
