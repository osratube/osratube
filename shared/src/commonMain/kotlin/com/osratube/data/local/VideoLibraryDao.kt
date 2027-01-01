package com.osratube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncState
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.ChannelVideoFts
import com.osratube.data.entity.FavoritePlaylist
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.VideoMetadata
import com.osratube.data.model.FeedCardItem
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoLibraryDao {

    @Query(
        """
        SELECT * FROM channel_videos
        WHERE channelKey = :channelKey
        AND deletedAt IS NULL
        ORDER BY publishedAtEpochMs DESC, cachedAt DESC
        LIMIT 200
        """
    )
    fun observeVideos(channelKey: String): Flow<List<ChannelVideo>>

    @Query(
        """
        SELECT * FROM channel_videos
        WHERE channelKey = :channelKey
        AND deletedAt IS NULL
        ORDER BY publishedAtEpochMs DESC, cachedAt DESC
        LIMIT 200
        """
    )
    suspend fun getVideos(channelKey: String): List<ChannelVideo>

    @Query(
        """
        SELECT * FROM channel_videos
        WHERE channelKey = :channelKey
        AND deletedAt IS NULL
        ORDER BY publishedAtEpochMs DESC, cachedAt DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getVideosPaged(channelKey: String, limit: Int, offset: Int): List<ChannelVideo>

    @Query("SELECT COUNT(*) FROM channel_videos WHERE channelKey = :channelKey AND deletedAt IS NULL")
    suspend fun getVideoCount(channelKey: String): Int

    @Query("SELECT MAX(cachedAt) FROM channel_videos WHERE channelKey = :channelKey AND deletedAt IS NULL")
    suspend fun getLastCachedAt(channelKey: String): Long?

    @Query(
        """
        SELECT DISTINCT cv.* FROM channel_videos cv
        INNER JOIN allowed_channels ac ON ac.channelKey = cv.channelKey
        WHERE ac.profileId = :profileId
        AND ac.channelKey != ''
        AND cv.deletedAt IS NULL
        AND NOT EXISTS (
            SELECT 1 FROM blocked_videos bv
            WHERE bv.profileId = :profileId AND bv.videoId = cv.videoId
        )
        ORDER BY cv.publishedAtEpochMs DESC
        LIMIT 200
        """
    )
    fun observeFeed(profileId: String): Flow<List<ChannelVideo>>

    @Query(
        """
        SELECT cv.videoId, cv.channelKey, cv.videoUrl, cv.title, cv.channelName, cv.channelUrl,
               cv.thumbnailUrl, cv.durationSeconds, cv.publishedAtEpochMs, cv.cachedAt,
               cv.uploadDateText, cv.viewCount
        FROM channel_videos cv
        WHERE cv.deletedAt IS NULL
          AND EXISTS (
              SELECT 1 FROM allowed_channels ac
              WHERE ac.profileId = :profileId
                AND ac.channelKey = cv.channelKey
                AND ac.channelKey != ''
          )
          AND NOT EXISTS (
              SELECT 1 FROM blocked_videos bv
              WHERE bv.profileId = :profileId AND bv.videoId = cv.videoId
          )
          AND (
              :cursorPublishedAt IS NULL OR
              cv.publishedAtEpochMs < :cursorPublishedAt OR
              (cv.publishedAtEpochMs = :cursorPublishedAt AND cv.cachedAt < :cursorCachedAt) OR
              (cv.publishedAtEpochMs = :cursorPublishedAt AND cv.cachedAt = :cursorCachedAt AND cv.videoId < :cursorVideoId)
          )
        ORDER BY cv.publishedAtEpochMs DESC, cv.cachedAt DESC, cv.videoId DESC
        LIMIT :limit
        """
    )
    suspend fun getFeedCandidates(
        profileId: String,
        cursorPublishedAt: Long?,
        cursorCachedAt: Long?,
        cursorVideoId: String?,
        limit: Int = 40
    ): List<FeedCardItem>

    @Query(
        """
        SELECT cv.videoId, cv.channelKey, cv.videoUrl, cv.title, cv.channelName, cv.channelUrl,
               cv.thumbnailUrl, cv.durationSeconds, cv.publishedAtEpochMs, cv.cachedAt,
               cv.uploadDateText, cv.viewCount
        FROM channel_videos cv
        WHERE cv.channelKey = :channelKey
          AND cv.deletedAt IS NULL
          AND EXISTS (
              SELECT 1 FROM allowed_channels ac
              WHERE ac.profileId = :profileId
                AND ac.channelKey = cv.channelKey
                AND ac.channelKey != ''
          )
          AND NOT EXISTS (
              SELECT 1 FROM blocked_videos bv
              WHERE bv.profileId = :profileId AND bv.videoId = cv.videoId
          )
        ORDER BY cv.publishedAtEpochMs DESC, cv.cachedAt DESC, cv.videoId DESC
        LIMIT :limit
        """
    )
    suspend fun getFeedCandidatesForChannel(
        profileId: String,
        channelKey: String,
        limit: Int
    ): List<FeedCardItem>

    @Query(
        """
        SELECT cv.videoId, cv.channelKey, cv.videoUrl, cv.title, cv.channelName, cv.channelUrl,
               cv.thumbnailUrl, cv.durationSeconds, cv.publishedAtEpochMs, cv.cachedAt,
               cv.uploadDateText, cv.viewCount
        FROM channel_videos cv
        WHERE cv.channelKey = :channelKey
          AND cv.deletedAt IS NULL
          AND EXISTS (
              SELECT 1 FROM allowed_channels ac
              WHERE ac.profileId = :profileId
                AND ac.channelKey = cv.channelKey
                AND ac.channelKey != ''
          )
          AND NOT EXISTS (
              SELECT 1 FROM blocked_videos bv
              WHERE bv.profileId = :profileId AND bv.videoId = cv.videoId
          )
          AND (
              :cursorPublishedAt IS NULL OR
              cv.publishedAtEpochMs < :cursorPublishedAt OR
              (cv.publishedAtEpochMs = :cursorPublishedAt AND cv.cachedAt < :cursorCachedAt) OR
              (cv.publishedAtEpochMs = :cursorPublishedAt AND cv.cachedAt = :cursorCachedAt AND cv.videoId < :cursorVideoId)
          )
        ORDER BY cv.publishedAtEpochMs DESC, cv.cachedAt DESC, cv.videoId DESC
        LIMIT :limit
        """
    )
    suspend fun getFeedCandidatesForChannelAfterCursor(
        profileId: String,
        channelKey: String,
        cursorPublishedAt: Long?,
        cursorCachedAt: Long?,
        cursorVideoId: String?,
        limit: Int
    ): List<FeedCardItem>

    /**
     * Per-channel top-N candidates inside one transaction, then interleaved by callers.
     * Avoids global top-40 being dominated by a single channel. No window functions used.
     */
    @Transaction
    suspend fun getDiverseFeedCandidates(
        profileId: String,
        channelKeys: List<String>,
        perChannelLimit: Int = 8
    ): List<FeedCardItem> {
        val out = mutableListOf<FeedCardItem>()
        for (key in channelKeys.distinct()) {
            if (key.isBlank()) continue
            out += getFeedCandidatesForChannel(profileId, key, perChannelLimit)
        }
        return out.distinctBy { "${it.channelKey}:${it.videoId}" }
    }

    @Query(
        """
        SELECT cv.videoId, cv.channelKey, cv.videoUrl, cv.title, cv.channelName, cv.channelUrl,
               cv.thumbnailUrl, cv.durationSeconds, cv.publishedAtEpochMs, cv.cachedAt,
               cv.uploadDateText, cv.viewCount
        FROM channel_videos cv
        WHERE cv.channelKey = :channelKey
          AND cv.deletedAt IS NULL
          AND NOT EXISTS (
              SELECT 1 FROM blocked_videos bv
              WHERE bv.profileId = :profileId AND bv.videoId = cv.videoId
          )
        ORDER BY cv.publishedAtEpochMs DESC, cv.cachedAt DESC, cv.videoId DESC
        LIMIT :limit
        """
    )
    suspend fun getChannelVideosShelf(
        profileId: String,
        channelKey: String,
        limit: Int = 10
    ): List<FeedCardItem>

    @Query(
        """
        SELECT cv.videoId, cv.channelKey, cv.videoUrl, cv.title, cv.channelName, cv.channelUrl,
               cv.thumbnailUrl, cv.durationSeconds, cv.publishedAtEpochMs, cv.cachedAt,
               cv.uploadDateText, cv.viewCount
        FROM channel_videos cv
        WHERE cv.deletedAt IS NULL
          AND EXISTS (
              SELECT 1 FROM allowed_channels ac
              WHERE ac.profileId = :profileId
                AND ac.channelKey = cv.channelKey
                AND ac.channelKey != ''
          )
          AND NOT EXISTS (
              SELECT 1 FROM blocked_videos bv
              WHERE bv.profileId = :profileId AND bv.videoId = cv.videoId
          )
        ORDER BY RANDOM()
        LIMIT :limit
        """
    )
    suspend fun getDiscoverVideos(
        profileId: String,
        limit: Int = 20
    ): List<FeedCardItem>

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

    @Query("DELETE FROM channel_sync_state WHERE channelKey = :channelKey")
    suspend fun deleteSyncState(channelKey: String)

    // Resolved channel key adoption
    @Query(
        """
        SELECT * FROM allowed_channels
        WHERE channelKey = :oldKey OR channelId = :oldKey
           OR channelKey = :resolvedKey OR channelId = :resolvedKey
        ORDER BY id ASC
        """
    )
    suspend fun getChannelsForAdoption(
        oldKey: String,
        resolvedKey: String
    ): List<AllowedChannel>

    @Query(
        """
        UPDATE allowed_channels
        SET channelKey = :channelKey,
            channelId = :channelId,
            channelName = :channelName,
            thumbnailUrl = :thumbnailUrl,
            videoCount = :videoCount
        WHERE id = :id
        """
    )
    suspend fun updateChannelForAdoption(
        id: Long,
        channelKey: String,
        channelId: String,
        channelName: String,
        thumbnailUrl: String,
        videoCount: Long
    )

    @Query("DELETE FROM allowed_channels WHERE id = :id")
    suspend fun deleteChannelById(id: Long)

    @Query(
        """
        UPDATE allowed_channels
        SET channelName = :channelName
        WHERE channelKey = :channelKey
          AND thumbnailUrl = ''
          AND :channelName != ''
        """
    )
    suspend fun updateAdoptedChannelNameIfAvatarBlank(
        channelKey: String,
        channelName: String
    )

    @Query(
        """
        UPDATE allowed_channels
        SET thumbnailUrl = :avatarUrl
        WHERE channelKey = :channelKey
          AND thumbnailUrl = ''
          AND :avatarUrl != ''
        """
    )
    suspend fun updateAdoptedChannelAvatarIfBlank(
        channelKey: String,
        avatarUrl: String
    )

    @Query(
        """
        UPDATE channel_videos
        SET channelKey = :newKey
        WHERE channelKey = :oldKey AND videoId = :videoId
        """
    )
    suspend fun moveVideoToResolvedChannel(
        oldKey: String,
        newKey: String,
        videoId: String
    )

    @Query("UPDATE sync_log SET channelKey = :newKey WHERE channelKey = :oldKey")
    suspend fun renameSyncLogs(
        oldKey: String,
        newKey: String
    )

    @Query(
        """
        INSERT INTO channel_videos_fts(videoId, channelKey, normalizedTitle)
        SELECT videoId, channelKey, normalizedTitle FROM channel_videos
        WHERE channelKey = :channelKey
        """
    )
    suspend fun rebuildFtsForChannel(channelKey: String)

    @Transaction
    suspend fun adoptResolvedChannelData(
        oldKey: String,
        resolvedKey: String,
        channelId: String,
        channelName: String,
        avatarUrl: String
    ) {
        if (oldKey.isNotBlank() && resolvedKey.isNotBlank() && oldKey != resolvedKey) {
            // 1. allowed_channels: migrate old references and merge duplicate rows per profile.
            val affectedChannels = getChannelsForAdoption(oldKey, resolvedKey)
            affectedChannels.groupBy { it.profileId }.values.forEach { rows ->
                val canonical = rows
                    .sortedWith(
                        compareBy<AllowedChannel> { if (it.channelKey == resolvedKey) 0 else 1 }
                            .thenBy { it.id }
                    )
                    .first()
                val mergedChannelId = canonical.channelId
                    .takeIf { it.isNotBlank() && it != oldKey }
                    ?: rows.asSequence()
                        .map { it.channelId }
                        .firstOrNull { it.isNotBlank() && it != oldKey }
                    ?: channelId.ifBlank { resolvedKey }
                val mergedName = canonical.channelName.ifBlank {
                    rows.asSequence()
                        .map { it.channelName }
                        .firstOrNull { it.isNotBlank() }
                        .orEmpty()
                }
                val mergedThumbnail = canonical.thumbnailUrl.ifBlank {
                    rows.asSequence()
                        .map { it.thumbnailUrl }
                        .firstOrNull { it.isNotBlank() }
                        .orEmpty()
                }
                updateChannelForAdoption(
                    id = canonical.id,
                    channelKey = resolvedKey,
                    channelId = mergedChannelId,
                    channelName = mergedName,
                    thumbnailUrl = mergedThumbnail,
                    videoCount = rows.maxOf { it.videoCount }
                )
                rows.forEach { row ->
                    if (row.id != canonical.id) {
                        deleteChannelById(row.id)
                    }
                }
            }

            // 2. channel_videos: move old rows and merge PK conflicts by (channelKey, videoId).
            val oldVideos = getAllVideosForChannel(oldKey)
            for (oldVideo in oldVideos) {
                val existing = getVideo(resolvedKey, oldVideo.videoId)
                if (existing == null) {
                    moveVideoToResolvedChannel(oldKey, resolvedKey, oldVideo.videoId)
                } else {
                    val mergedDeletedAt = when {
                        existing.deletedAt == null || oldVideo.deletedAt == null -> null
                        else -> maxOf(existing.deletedAt, oldVideo.deletedAt)
                    }
                    val mergedVideo = existing.copy(
                        channelKey = resolvedKey,
                        videoUrl = existing.videoUrl.ifBlank { oldVideo.videoUrl },
                        title = existing.title.ifBlank { oldVideo.title },
                        channelName = existing.channelName.ifBlank { oldVideo.channelName },
                        channelUrl = existing.channelUrl.ifBlank { oldVideo.channelUrl },
                        thumbnailUrl = existing.thumbnailUrl.ifBlank { oldVideo.thumbnailUrl },
                        durationSeconds = if (existing.durationSeconds > 0) {
                            existing.durationSeconds
                        } else {
                            oldVideo.durationSeconds
                        },
                        publishedAtEpochMs = maxOf(
                            existing.publishedAtEpochMs,
                            oldVideo.publishedAtEpochMs
                        ),
                        uploadDateText = existing.uploadDateText ?: oldVideo.uploadDateText,
                        viewCount = maxOf(existing.viewCount, oldVideo.viewCount),
                        cachedAt = maxOf(existing.cachedAt, oldVideo.cachedAt),
                        normalizedTitle = existing.normalizedTitle.ifBlank { oldVideo.normalizedTitle },
                        normalizationVersion = maxOf(
                            existing.normalizationVersion,
                            oldVideo.normalizationVersion
                        ),
                        videoType = existing.videoType.ifBlank { oldVideo.videoType },
                        missCount = if (mergedDeletedAt == null) {
                            0
                        } else {
                            maxOf(existing.missCount, oldVideo.missCount)
                        },
                        missingSince = if (mergedDeletedAt == null) {
                            null
                        } else {
                            listOfNotNull(existing.missingSince, oldVideo.missingSince).minOrNull()
                        },
                        lastMissAt = listOfNotNull(existing.lastMissAt, oldVideo.lastMissAt).maxOrNull(),
                        lastSeenAt = maxOf(existing.lastSeenAt, oldVideo.lastSeenAt),
                        deletedAt = mergedDeletedAt
                    )
                    upsertVideos(listOf(mergedVideo))
                }
            }
            deleteVideosForChannel(oldKey)

            // 3. FTS: rebuild for the resolved key after moving/merging base rows.
            deleteFtsForChannel(oldKey)
            deleteFtsForChannel(resolvedKey)
            rebuildFtsForChannel(resolvedKey)

            // 4. channel_sync_state: merge into resolved key.
            val oldSync = getSyncState(oldKey)
            if (oldSync != null) {
                val existingSync = getSyncState(resolvedKey)
                val mergedSync = if (existingSync == null) {
                    oldSync.copy(channelKey = resolvedKey)
                } else {
                    existingSync.copy(
                        channelKey = resolvedKey,
                        channelUrl = existingSync.channelUrl.ifBlank { oldSync.channelUrl },
                        channelName = existingSync.channelName.ifBlank { oldSync.channelName },
                        avatarUrl = existingSync.avatarUrl.ifBlank { oldSync.avatarUrl },
                        lastFetchedAt = maxOf(existingSync.lastFetchedAt, oldSync.lastFetchedAt),
                        nextAttemptAt = maxOf(existingSync.nextAttemptAt, oldSync.nextAttemptAt),
                        consecutiveFailures = maxOf(
                            existingSync.consecutiveFailures,
                            oldSync.consecutiveFailures
                        ),
                        lastError = existingSync.lastError ?: oldSync.lastError,
                        updatedAt = maxOf(existingSync.updatedAt, oldSync.updatedAt)
                    )
                }
                upsertSyncState(mergedSync)
                deleteSyncState(oldKey)
            }

            // 5. sync_log: keep history under the resolved key.
            renameSyncLogs(oldKey, resolvedKey)

            // 6. channel_index_state: merge progress without dropping an existing resolved state.
            val oldState = getIndexState(oldKey)
            val existingState = getIndexState(resolvedKey)
            if (oldState != null || existingState != null) {
                val actualCount = getVideoCount(resolvedKey)
                val mergedState = when {
                    existingState == null && oldState != null -> oldState.copy(
                        channelKey = resolvedKey,
                        channelId = when {
                            oldState.channelId.isBlank() || oldState.channelId == oldKey ->
                                channelId.ifBlank { resolvedKey }
                            else -> oldState.channelId
                        },
                        indexedVideosCount = if (actualCount > 0) {
                            actualCount
                        } else {
                            oldState.indexedVideosCount
                        }
                    )
                    existingState != null -> existingState.copy(
                        channelKey = resolvedKey,
                        channelId = when {
                            existingState.channelId.isBlank() || existingState.channelId == oldKey ->
                                channelId.ifBlank { resolvedKey }
                            else -> existingState.channelId
                        },
                        channelUrl = existingState.channelUrl.ifBlank {
                            oldState?.channelUrl.orEmpty()
                        },
                        channelName = existingState.channelName.ifBlank {
                            oldState?.channelName.orEmpty()
                        },
                        avatarUrl = existingState.avatarUrl.ifBlank {
                            oldState?.avatarUrl.orEmpty()
                        },
                        indexedVideosCount = if (actualCount > 0) {
                            actualCount
                        } else {
                            maxOf(
                                existingState.indexedVideosCount,
                                oldState?.indexedVideosCount ?: 0
                            )
                        },
                        totalVideosEstimate = maxOf(
                            existingState.totalVideosEstimate,
                            oldState?.totalVideosEstimate ?: 0
                        ),
                        lastSyncedAt = maxOf(
                            existingState.lastSyncedAt,
                            oldState?.lastSyncedAt ?: 0
                        ),
                        indexVersion = maxOf(
                            existingState.indexVersion,
                            oldState?.indexVersion ?: 0
                        ),
                        newestVideoId = existingState.newestVideoId ?: oldState?.newestVideoId,
                        newestVideoPublishedAt = maxOf(
                            existingState.newestVideoPublishedAt,
                            oldState?.newestVideoPublishedAt ?: 0
                        ),
                        lastSuccessfulSyncAt = maxOf(
                            existingState.lastSuccessfulSyncAt,
                            oldState?.lastSuccessfulSyncAt ?: 0
                        ),
                        lastUploadCheckAt = maxOf(
                            existingState.lastUploadCheckAt,
                            oldState?.lastUploadCheckAt ?: 0
                        ),
                        updatedAt = maxOf(
                            existingState.updatedAt,
                            oldState?.updatedAt ?: 0
                        )
                    )
                    else -> null
                }
                if (mergedState != null) {
                    upsertIndexState(mergedState)
                }
                deleteIndexState(oldKey)
            }
        }

        if (resolvedKey.isNotBlank()) {
            if (channelName.isNotBlank()) {
                updateAdoptedChannelNameIfAvatarBlank(resolvedKey, channelName)
            }
            if (avatarUrl.isNotBlank()) {
                updateAdoptedChannelAvatarIfBlank(resolvedKey, avatarUrl)
            }
        }
    }

    // FTS & Search
    @Transaction
    suspend fun upsertVideosWithFts(videos: List<ChannelVideo>) {
        if (videos.isEmpty()) return
        upsertVideos(videos)
        insertFtsVideos(
            videos.map {
                ChannelVideoFts(
                    videoId = it.videoId,
                    channelKey = it.channelKey,
                    normalizedTitle = it.normalizedTitle
                )
            }
        )
    }

    @Query(
        """
        SELECT cv.* FROM channel_videos cv
        JOIN channel_videos_fts fts 
            ON fts.channelKey = cv.channelKey AND fts.videoId = cv.videoId
        INNER JOIN allowed_channels ac 
            ON ac.channelKey = cv.channelKey AND ac.profileId = :profileId
        WHERE cv.videoId NOT IN (
            SELECT bv.videoId FROM blocked_videos bv WHERE bv.profileId = :profileId
        )
        AND cv.deletedAt IS NULL
        AND fts.channel_videos_fts MATCH :query
        ORDER BY cv.publishedAtEpochMs DESC
        LIMIT :limit
        """
    )
    suspend fun searchVideosFts(
        profileId: String,
        query: String,
        limit: Int = 100
    ): List<ChannelVideo>

    @Query(
        """
        SELECT cv.* FROM channel_videos cv
        INNER JOIN allowed_channels ac 
            ON ac.channelKey = cv.channelKey AND ac.profileId = :profileId
        WHERE cv.videoId NOT IN (
            SELECT bv.videoId FROM blocked_videos bv WHERE bv.profileId = :profileId
        )
        AND cv.deletedAt IS NULL
        ORDER BY cv.publishedAtEpochMs DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentApprovedVideos(
        profileId: String,
        limit: Int = 100
    ): List<ChannelVideo>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFtsVideos(ftsVideos: List<ChannelVideoFts>)

    @Query("DELETE FROM channel_videos_fts WHERE channelKey = :channelKey")
    suspend fun deleteFtsForChannel(channelKey: String)

    @Query("DELETE FROM channel_videos_fts WHERE videoId = :videoId AND channelKey = :channelKey")
    suspend fun deleteFtsVideo(videoId: String, channelKey: String)

    @Query("DELETE FROM channel_videos_fts")
    suspend fun clearFts()

    @Query(
        """
        INSERT INTO channel_videos_fts(videoId, channelKey, normalizedTitle)
        SELECT videoId, channelKey, normalizedTitle FROM channel_videos
        """
    )
    suspend fun rebuildFtsFromBase()

    @Transaction
    suspend fun rebuildFts() {
        clearFts()
        rebuildFtsFromBase()
    }

    // Channel Index State
    @Query("SELECT * FROM channel_index_state WHERE channelKey = :channelKey LIMIT 1")
    suspend fun getIndexState(channelKey: String): ChannelIndexState?

    @Query("SELECT * FROM channel_index_state WHERE channelKey = :channelKey LIMIT 1")
    fun observeIndexState(channelKey: String): Flow<ChannelIndexState?>

    @Query("SELECT * FROM channel_index_state")
    fun observeAllIndexStates(): Flow<List<ChannelIndexState>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIndexState(state: ChannelIndexState)

    @Query("DELETE FROM channel_index_state WHERE channelKey = :channelKey")
    suspend fun deleteIndexState(channelKey: String)

    @Query("DELETE FROM channel_index_state")
    suspend fun clearAllIndexState()

    @Query("SELECT * FROM channel_index_state")
    suspend fun getAllIndexStates(): List<ChannelIndexState>

    // Reconcile and Sync Operations
    @Query("SELECT * FROM channel_videos WHERE channelKey = :channelKey AND videoId = :videoId LIMIT 1")
    suspend fun getVideo(channelKey: String, videoId: String): ChannelVideo?

    @Query("SELECT videoId FROM channel_videos WHERE channelKey = :channelKey AND deletedAt IS NULL")
    suspend fun getActiveVideoIds(channelKey: String): List<String>

    @Query("SELECT * FROM channel_videos WHERE channelKey = :channelKey")
    suspend fun getAllVideosForChannel(channelKey: String): List<ChannelVideo>

    @Query(
        """
        UPDATE channel_videos
        SET missCount = 0,
            missingSince = NULL,
            lastMissAt = NULL,
            lastSeenAt = :now,
            deletedAt = NULL
        WHERE channelKey = :channelKey AND videoId IN (:videoIds)
        """
    )
    suspend fun markVideosSeen(channelKey: String, videoIds: List<String>, now: Long)

    @Query(
        """
        UPDATE channel_videos
        SET missCount = missCount + 1,
            lastMissAt = :now,
            missingSince = COALESCE(missingSince, :now)
        WHERE channelKey = :channelKey AND videoId = :videoId
        """
    )
    suspend fun recordMiss(channelKey: String, videoId: String, now: Long)

    @Query(
        """
        UPDATE channel_videos
        SET deletedAt = :now
        WHERE channelKey = :channelKey AND videoId = :videoId
        """
    )
    suspend fun softDeleteVideo(channelKey: String, videoId: String, now: Long)

    @Query("DELETE FROM channel_videos WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
    suspend fun purgeExpiredDeletedVideos(cutoff: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncLog(log: com.osratube.data.entity.ChannelSyncLog): Long

    @Query("SELECT * FROM sync_log WHERE channelKey = :channelKey ORDER BY startedAt DESC LIMIT :limit")
    suspend fun getRecentSyncLogs(channelKey: String, limit: Int = 10): List<com.osratube.data.entity.ChannelSyncLog>

    @Query("SELECT * FROM sync_log WHERE channelKey = :channelKey ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecentSyncLogs(channelKey: String, limit: Int = 10): Flow<List<com.osratube.data.entity.ChannelSyncLog>>
}
