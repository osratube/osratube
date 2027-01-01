package com.osratube.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey

/**
 * FTS4 virtual table entity for full-text search across indexed channel videos.
 *
 * Rules:
 * - [normalizedTitle] is the sole indexed text field for search matching.
 * - [videoId] and [channelKey] are stored to allow direct JOINs with [ChannelVideo]
 *   without duplicating the original display title or metadata in FTS.
 * - [rowid] is the standard SQLite FTS hidden 64-bit integer rowid.
 */
@Entity(tableName = "channel_videos_fts")
@Fts4
data class ChannelVideoFts(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowid: Int = 0,
    val videoId: String,
    val channelKey: String,
    val normalizedTitle: String
)
