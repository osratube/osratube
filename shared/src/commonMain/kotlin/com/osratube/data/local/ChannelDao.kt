package com.osratube.data.local

import androidx.room.*
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import kotlinx.coroutines.flow.Flow

data class ChannelFeedRow(
    val channelKey: String,
    val channelUrl: String,
    val channelName: String,
    val avatarUrl: String,
    val lastFetchedAt: Long,
    val nextAttemptAt: Long,
    val cachedVideoCount: Long
)

@Dao
interface ChannelDao {

    // Child Profiles
    @Query("SELECT * FROM child_profiles ORDER BY name ASC")
    fun getAllProfiles(): Flow<List<ChildProfile>>

    @Query("SELECT * FROM child_profiles WHERE id = :profileId LIMIT 1")
    fun getProfileById(profileId: String): Flow<ChildProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ChildProfile)

    @Delete
    suspend fun deleteProfile(profile: ChildProfile)

    @Query("UPDATE child_profiles SET dailyLimitMinutes = :limitMinutes WHERE id = :profileId")
    suspend fun updateDailyLimit(profileId: String, limitMinutes: Int)

    @Query("UPDATE child_profiles SET timeLimitEnabled = :enabled WHERE id = :profileId")
    suspend fun updateTimeLimitEnabled(profileId: String, enabled: Boolean)

    @Query("UPDATE child_profiles SET searchEnabled = :enabled WHERE id = :profileId")
    suspend fun updateSearchEnabled(profileId: String, enabled: Boolean)

    @Query("UPDATE child_profiles SET showOriginalTitles = :enabled WHERE id = :profileId")
    suspend fun updateShowOriginalTitles(profileId: String, enabled: Boolean)

    @Query("UPDATE child_profiles SET castEnabled = :enabled WHERE id = :profileId")
    suspend fun updateCastEnabled(profileId: String, enabled: Boolean)

    @Query("UPDATE child_profiles SET gender = :gender WHERE id = :profileId")
    suspend fun updateGender(profileId: String, gender: ChildGender)

    @Query("UPDATE child_profiles SET avatarPath = :avatarPath WHERE id = :profileId")
    suspend fun updateAvatarPath(profileId: String, avatarPath: String?)

    @Query("UPDATE child_profiles SET passwordEnabled = :enabled, pinHash = :hash, pinSalt = :salt WHERE id = :profileId")
    suspend fun updateProfilePassword(profileId: String, enabled: Boolean, hash: String?, salt: String?)

    @Query("SELECT COUNT(*) FROM child_profiles")
    suspend fun getProfilesCount(): Int

    // Allowed Channels
    @Query("SELECT * FROM allowed_channels WHERE profileId = :profileId ORDER BY id ASC")
    fun getChannelsForProfile(profileId: String): Flow<List<AllowedChannel>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannel(channel: AllowedChannel)

    @Delete
    suspend fun deleteChannel(channel: AllowedChannel)

    @Query("DELETE FROM allowed_channels WHERE profileId = :profileId")
    suspend fun deleteChannelsForProfile(profileId: String)

    @Query("""
        SELECT COUNT(*) FROM allowed_channels 
        WHERE profileId = :profileId 
        AND (channelUrl = :channelUrl OR channelName = :channelName)
    """)
    suspend fun isChannelAllowed(profileId: String, channelUrl: String, channelName: String): Int

    @Query("""
        SELECT COUNT(*) FROM allowed_channels
        WHERE profileId = :profileId
        AND (channelUrl = :channelUrl OR (channelKey != '' AND channelKey = :channelKey))
    """)
    suspend fun isChannelAllowedByUrlOrKey(
        profileId: String,
        channelUrl: String,
        channelKey: String
    ): Int

    @Query("""
        SELECT * FROM allowed_channels
        WHERE profileId = :profileId
        AND (channelUrl = :channelUrl OR (channelKey != '' AND channelKey = :channelKey))
        LIMIT 1
    """)
    suspend fun findAllowedChannel(
        profileId: String,
        channelUrl: String,
        channelKey: String
    ): AllowedChannel?

    @Query("""
        UPDATE allowed_channels
        SET channelKey = :channelKey
        WHERE profileId = :profileId AND channelUrl = :channelUrl AND channelKey = ''
    """)
    suspend fun backfillChannelKey(profileId: String, channelUrl: String, channelKey: String)

    @Query("""
        SELECT * FROM allowed_channels
        WHERE profileId = :profileId
        AND (channelKey = '' OR channelKey = channelUrl)
    """)
    suspend fun getChannelsNeedingKeyBackfill(profileId: String): List<AllowedChannel>

    @Query("UPDATE allowed_channels SET channelKey = :channelKey WHERE id = :id")
    suspend fun updateChannelKey(id: Long, channelKey: String)

    @Query(
        """
        UPDATE allowed_channels
        SET channelKey = :newKey,
            channelId = CASE WHEN channelId = '' OR channelId = :oldKey THEN :newKey ELSE channelId END
        WHERE channelKey = :oldKey OR channelId = :oldKey
        """
    )
    suspend fun adoptChannelKey(oldKey: String, newKey: String)

    @Query(
        """
        UPDATE allowed_channels
        SET channelName = :channelName
        WHERE (channelKey = :newKey OR channelKey = :oldKey)
          AND thumbnailUrl = ''
          AND :channelName != ''
        """
    )
    suspend fun updateChannelNameIfAvatarBlank(oldKey: String, newKey: String, channelName: String)

    @Query(
        """
        UPDATE allowed_channels
        SET thumbnailUrl = :avatarUrl
        WHERE (channelKey = :newKey OR channelKey = :oldKey)
          AND thumbnailUrl = ''
          AND :avatarUrl != ''
        """
    )
    suspend fun updateChannelAvatarIfBlank(oldKey: String, newKey: String, avatarUrl: String)

    @Query("""
        SELECT
            ac.channelKey AS channelKey,
            ac.channelUrl AS channelUrl,
            ac.channelName AS channelName,
            ac.thumbnailUrl AS avatarUrl,
            COALESCE(css.lastFetchedAt, 0) AS lastFetchedAt,
            COALESCE(css.nextAttemptAt, 0) AS nextAttemptAt,
            (
                SELECT COUNT(*)
                FROM channel_videos cv
                WHERE cv.channelKey = ac.channelKey
                AND cv.deletedAt IS NULL
            ) AS cachedVideoCount
        FROM allowed_channels ac
        LEFT JOIN channel_sync_state css ON css.channelKey = ac.channelKey
        WHERE ac.profileId = :profileId
        ORDER BY ac.id ASC
    """)
    suspend fun getFeedChannelRows(profileId: String): List<ChannelFeedRow>

    // Blocked Videos
    @Query("SELECT * FROM blocked_videos WHERE profileId = :profileId ORDER BY id DESC")
    fun getBlockedVideos(profileId: String): Flow<List<BlockedVideo>>

    @Query("SELECT videoId FROM blocked_videos WHERE profileId = :profileId")
    fun getBlockedVideoIds(profileId: String): Flow<List<String>>

    @Query("SELECT * FROM blocked_videos ORDER BY id DESC")
    fun getAllBlockedVideos(): Flow<List<BlockedVideo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockVideo(video: BlockedVideo)

    @Query("SELECT COUNT(*) FROM blocked_videos WHERE profileId = :profileId AND videoId = :videoId")
    suspend fun isVideoBlocked(profileId: String, videoId: String): Int

    @Delete
    suspend fun unblockVideo(video: BlockedVideo)

    @Query("DELETE FROM blocked_videos WHERE profileId = :profileId AND videoId = :videoId")
    suspend fun unblockVideoByKey(profileId: String, videoId: String)

    @Query("DELETE FROM blocked_videos WHERE profileId = :profileId")
    suspend fun deleteBlockedVideosForProfile(profileId: String)

    @Query("SELECT COUNT(*) FROM allowed_channels WHERE channelKey = :channelKey")
    suspend fun countChannelUsages(channelKey: String): Int

    @Query("""
        SELECT * FROM allowed_channels
        WHERE channelKey != ''
        GROUP BY channelKey
    """)
    suspend fun getAllUniqueAllowedChannels(): List<AllowedChannel>
}

