package com.osratube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.osratube.data.entity.ChannelSyncState
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.FavoritePlaylist
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.VideoMetadata
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoLibraryDao {

    @Query(
        """
        SELECT * FROM channel_videos
        WHERE channelKey = :channelKey
        ORDER BY publishedAtEpochMs DESC, cachedAt DESC
        """
    )
    fun observeVideos(channelKey: String): Flow<List<ChannelVideo>>

    @Query(
        """
        SELECT * FROM channel_videos
        WHERE channelKey = :channelKey
        ORDER BY publishedAtEpochMs DESC, cachedAt DESC
        """
    )
    suspend fun getVideos(channelKey: String): List<ChannelVideo>

    @Query("SELECT COUNT(*) FROM channel_videos WHERE channelKey = :channelKey")
    suspend fun getVideoCount(channelKey: String): Int

    @Query("SELECT MAX(cachedAt) FROM channel_videos WHERE channelKey = :channelKey")
    suspend fun getLastCachedAt(channelKey: String): Long?

    @Query(
        """
        SELECT DISTINCT cv.* FROM channel_videos cv
        INNER JOIN allowed_channels ac ON ac.channelKey = cv.channelKey
        WHERE ac.profileId = :profileId
        AND ac.channelKey != ''
        AND NOT EXISTS (
            SELECT 1 FROM blocked_videos bv
            WHERE bv.profileId = :profileId AND bv.videoId = cv.videoId
        )
        """
    )
    fun observeFeed(profileId: String): Flow<List<ChannelVideo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideos(videos: List<ChannelVideo>)

    @Query(
        """
        DELETE FROM channel_videos
        WHERE channelKey = :channelKey
        AND videoId NOT IN (
            SELECT videoId FROM channel_videos
            WHERE channelKey = :channelKey
            ORDER BY publishedAtEpochMs DESC, cachedAt DESC
            LIMIT :limit
        )
        """
    )
    suspend fun trimToLimit(channelKey: String, limit: Int)

    @Query("DELETE FROM channel_videos WHERE channelKey = :channelKey")
    suspend fun deleteVideosForChannel(channelKey: String)

    @Query("DELETE FROM channel_videos")
    suspend fun clearAllVideos()

    @Query("DELETE FROM channel_sync_state")
    suspend fun clearAllSyncState()

    @Query("SELECT * FROM video_metadata WHERE videoId = :videoId LIMIT 1")
    suspend fun getVideoMetadata(videoId: String): VideoMetadata?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoMetadata(metadata: VideoMetadata)

    @Query("DELETE FROM video_metadata WHERE fetchedAt < :cutoff")
    suspend fun deleteExpiredVideoMetadata(cutoff: Long)

    @Query(
        """
        SELECT COUNT(*) FROM favorite_videos
        WHERE videoId = :videoId AND profileId = :profileId
        """
    )
    fun observeFavoriteCount(videoId: String, profileId: String): Flow<Int>

    @Query(
        """
        SELECT * FROM favorite_videos
        WHERE profileId = :profileId
        ORDER BY savedAt DESC
        """
    )
    fun observeFavorites(profileId: String): Flow<List<FavoriteVideo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(video: FavoriteVideo)

    @Query("DELETE FROM favorite_videos WHERE videoId = :videoId AND profileId = :profileId")
    suspend fun deleteFavorite(videoId: String, profileId: String)

    @Query(
        """
        SELECT COUNT(*) FROM favorite_playlists
        WHERE playlistUrl = :playlistUrl AND profileId = :profileId
        """
    )
    fun observeFavoritePlaylistCount(playlistUrl: String, profileId: String): Flow<Int>

    @Query(
        """
        SELECT * FROM favorite_playlists
        WHERE profileId = :profileId
        ORDER BY savedAt DESC
        """
    )
    fun observeFavoritePlaylists(profileId: String): Flow<List<FavoritePlaylist>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavoritePlaylist(playlist: FavoritePlaylist)

    @Query(
        """
        DELETE FROM favorite_playlists
        WHERE playlistUrl = :playlistUrl AND profileId = :profileId
        """
    )
    suspend fun deleteFavoritePlaylist(playlistUrl: String, profileId: String)

    @Query("SELECT * FROM channel_sync_state WHERE channelKey = :channelKey LIMIT 1")
    suspend fun getSyncState(channelKey: String): ChannelSyncState?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncState(state: ChannelSyncState)
}
