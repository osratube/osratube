package com.osratube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.osratube.data.entity.WatchHistory
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId ORDER BY lastWatchedAt DESC LIMIT :limit")
    fun observeRecent(profileId: String, limit: Int): Flow<List<WatchHistory>>

    @Query(
        """
        SELECT * FROM watch_history
        WHERE profileId = :profileId
          AND completedAtEpochMs = 0
          AND lastPositionMs > 5000
          AND (durationSeconds <= 0 OR lastPositionMs < (durationSeconds * 1000 - 5000))
        ORDER BY lastWatchedAt DESC
        LIMIT :limit
        """
    )
    suspend fun getContinueWatching(profileId: String, limit: Int = 10): List<WatchHistory>

    @Query("SELECT * FROM watch_history WHERE lastWatchedAt >= :since ORDER BY lastWatchedAt DESC LIMIT :limit")
    fun observeRecentSince(since: Long, limit: Int): Flow<List<WatchHistory>>

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND videoId = :videoId LIMIT 1")
    suspend fun getEntry(profileId: String, videoId: String): WatchHistory?

    @Query(
        """
        UPDATE watch_history
        SET title = :title,
            channelName = :channelName,
            channelUrl = :channelUrl,
            thumbnailUrl = :thumbnailUrl,
            durationSeconds = :durationSeconds,
            lastPositionMs = :lastPositionMs,
            lastWatchedAt = :lastWatchedAt
        WHERE profileId = :profileId AND videoId = :videoId
        """
    )
    suspend fun updateProgress(
        profileId: String,
        videoId: String,
        title: String,
        channelName: String,
        channelUrl: String,
        thumbnailUrl: String,
        durationSeconds: Long,
        lastPositionMs: Long,
        lastWatchedAt: Long,
    ): Int

    @Query(
        """
        SELECT * FROM watch_history
        WHERE profileId = :profileId
        ORDER BY lastWatchedAt DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentForProfile(profileId: String, limit: Int = 200): List<WatchHistory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(history: WatchHistory)

    @Query("DELETE FROM watch_history WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: String)

    @Query("DELETE FROM watch_history WHERE lastWatchedAt < :before")
    suspend fun deleteOlderThan(before: Long)
}

/**
 * Saves periodic playback progress without overwriting a completion marker.
 * Existing rows are updated by position/metadata columns only; missing rows are inserted.
 */
suspend fun WatchHistoryDao.saveProgressPreservingCompletion(history: WatchHistory) {
    val updated = updateProgress(
        profileId = history.profileId,
        videoId = history.videoId,
        title = history.title,
        channelName = history.channelName,
        channelUrl = history.channelUrl,
        thumbnailUrl = history.thumbnailUrl,
        durationSeconds = history.durationSeconds,
        lastPositionMs = history.lastPositionMs,
        lastWatchedAt = history.lastWatchedAt,
    )
    if (updated == 0) {
        upsert(history)
    }
}
