package com.osratube.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncLog
import com.osratube.data.entity.ChannelSyncState
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.ChannelVideoFts
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoritePlaylist
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.IndexRoundState
import com.osratube.data.entity.VideoMetadata
import com.osratube.data.entity.WatchHistory

@TypeConverters(ChildGenderConverter::class, ChannelIndexStatusConverter::class)
@Database(
    entities = [
        ChildProfile::class,
        AllowedChannel::class,
        BlockedVideo::class,
        ChannelVideo::class,
        ChannelSyncState::class,
        FavoriteVideo::class,
        FavoritePlaylist::class,
        VideoMetadata::class,
        WatchHistory::class,
        ChannelIndexState::class,
        IndexRoundState::class,
        ChannelVideoFts::class,
        ChannelSyncLog::class
    ],
    version = 15,
    exportSchema = true
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun channelDao(): ChannelDao

    abstract fun watchHistoryDao(): WatchHistoryDao

    abstract fun videoLibraryDao(): VideoLibraryDao

    abstract fun indexRoundStateDao(): IndexRoundStateDao

    companion object {
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE child_profiles ADD COLUMN timeLimitEnabled INTEGER NOT NULL DEFAULT 1")
                connection.execSQL("ALTER TABLE child_profiles ADD COLUMN searchEnabled INTEGER NOT NULL DEFAULT 1")
                connection.execSQL("ALTER TABLE child_profiles ADD COLUMN passwordEnabled INTEGER NOT NULL DEFAULT 0")
                connection.execSQL("ALTER TABLE child_profiles ADD COLUMN pinHash TEXT")
                connection.execSQL("ALTER TABLE child_profiles ADD COLUMN pinSalt TEXT")
                connection.execSQL("ALTER TABLE allowed_channels ADD COLUMN videoCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE allowed_channels ADD COLUMN channelKey TEXT NOT NULL DEFAULT ''")
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_allowed_channels_profileId_channelKey " +
                        "ON allowed_channels (profileId, channelKey)"
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS channel_sync_state (
                        channelKey TEXT NOT NULL,
                        channelUrl TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        avatarUrl TEXT NOT NULL,
                        lastFetchedAt INTEGER NOT NULL,
                        nextAttemptAt INTEGER NOT NULL,
                        consecutiveFailures INTEGER NOT NULL,
                        lastError TEXT,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(channelKey)
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS channel_videos (
                        channelKey TEXT NOT NULL,
                        videoId TEXT NOT NULL,
                        videoUrl TEXT NOT NULL,
                        title TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        channelUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        durationSeconds INTEGER NOT NULL,
                        publishedAtEpochMs INTEGER NOT NULL,
                        uploadDateText TEXT,
                        viewCount INTEGER NOT NULL,
                        cachedAt INTEGER NOT NULL,
                        PRIMARY KEY(channelKey, videoId)
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_channel_videos_channelKey " +
                        "ON channel_videos (channelKey)"
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_channel_videos_channelKey_cachedAt " +
                        "ON channel_videos (channelKey, cachedAt)"
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS favorite_videos (
                        videoId TEXT NOT NULL,
                        profileId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        channelUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        durationSeconds INTEGER NOT NULL,
                        savedAt INTEGER NOT NULL,
                        PRIMARY KEY(videoId)
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_favorite_videos_profileId " +
                        "ON favorite_videos (profileId)"
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watch_history (
                        videoId TEXT NOT NULL,
                        profileId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        channelUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        durationSeconds INTEGER NOT NULL,
                        lastPositionMs INTEGER NOT NULL,
                        lastWatchedAt INTEGER NOT NULL,
                        PRIMARY KEY(videoId)
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_watch_history_profileId " +
                        "ON watch_history (profileId)"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("DROP TABLE IF EXISTS favorite_videos_new")
                connection.execSQL(
                    """
                    CREATE TABLE favorite_videos_new (
                        videoId TEXT NOT NULL,
                        profileId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        channelUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        durationSeconds INTEGER NOT NULL,
                        savedAt INTEGER NOT NULL,
                        PRIMARY KEY(profileId, videoId)
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    """
                    INSERT OR REPLACE INTO favorite_videos_new (
                        videoId, profileId, title, channelName, channelUrl,
                        thumbnailUrl, durationSeconds, savedAt
                    )
                    SELECT
                        videoId, profileId, title, channelName, channelUrl,
                        thumbnailUrl, durationSeconds, savedAt
                    FROM favorite_videos
                    """.trimIndent()
                )
                connection.execSQL("DROP TABLE favorite_videos")
                connection.execSQL("ALTER TABLE favorite_videos_new RENAME TO favorite_videos")
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_favorite_videos_profileId " +
                        "ON favorite_videos (profileId)"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS favorite_playlists (
                        playlistUrl TEXT NOT NULL,
                        profileId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        channelUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        videoCount INTEGER NOT NULL,
                        savedAt INTEGER NOT NULL,
                        PRIMARY KEY(profileId, playlistUrl)
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_favorite_playlists_profileId " +
                        "ON favorite_playlists (profileId)"
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE child_profiles ADD COLUMN castEnabled INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE child_profiles ADD COLUMN gender TEXT NOT NULL DEFAULT 'BOY'"
                )
                connection.execSQL(
                    "ALTER TABLE child_profiles ADD COLUMN avatarPath TEXT"
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watch_history_new (
                        videoId TEXT NOT NULL,
                        profileId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        channelUrl TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        durationSeconds INTEGER NOT NULL,
                        lastPositionMs INTEGER NOT NULL,
                        lastWatchedAt INTEGER NOT NULL,
                        PRIMARY KEY(profileId, videoId)
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    """
                    INSERT OR REPLACE INTO watch_history_new (
                        videoId, profileId, title, channelName, channelUrl,
                        thumbnailUrl, durationSeconds, lastPositionMs, lastWatchedAt
                    )
                    SELECT
                        videoId, profileId, title, channelName, channelUrl,
                        thumbnailUrl, durationSeconds, lastPositionMs, lastWatchedAt
                    FROM watch_history
                    """.trimIndent()
                )
                connection.execSQL("DROP TABLE watch_history")
                connection.execSQL("ALTER TABLE watch_history_new RENAME TO watch_history")
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_watch_history_profileId_lastWatchedAt " +
                        "ON watch_history (profileId, lastWatchedAt)"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE child_profiles ADD COLUMN showOriginalTitles INTEGER NOT NULL DEFAULT 1"
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS video_metadata (
                        videoId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        fetchedAt INTEGER NOT NULL,
                        PRIMARY KEY(videoId)
                    )
                    """.trimIndent()
                )
                connection.execSQL("DELETE FROM channel_videos")
                connection.execSQL("DELETE FROM channel_sync_state")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE channel_videos ADD COLUMN normalizedTitle TEXT NOT NULL DEFAULT ''")
                connection.execSQL("ALTER TABLE channel_videos ADD COLUMN normalizationVersion INTEGER NOT NULL DEFAULT 1")
                connection.execSQL("ALTER TABLE channel_videos ADD COLUMN videoType TEXT NOT NULL DEFAULT 'VIDEO'")

                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS channel_index_state (
                        channelKey TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        channelUrl TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        avatarUrl TEXT NOT NULL,
                        status TEXT NOT NULL,
                        indexedVideosCount INTEGER NOT NULL DEFAULT 0,
                        totalVideosEstimate INTEGER NOT NULL DEFAULT 0,
                        lastSyncedAt INTEGER NOT NULL DEFAULT 0,
                        indexVersion INTEGER NOT NULL DEFAULT 1,
                        nextPageToken TEXT,
                        newestVideoId TEXT,
                        newestVideoPublishedAt INTEGER NOT NULL DEFAULT 0,
                        lastError TEXT,
                        updatedAt INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(channelKey)
                    )
                    """.trimIndent()
                )

                connection.execSQL(
                    """
                    CREATE VIRTUAL TABLE IF NOT EXISTS channel_videos_fts USING FTS4(
                        videoId,
                        channelKey,
                        normalizedTitle
                    )
                    """.trimIndent()
                )

                connection.execSQL(
                    "UPDATE channel_videos SET normalizedTitle = LOWER(title) WHERE normalizedTitle = ''"
                )
                connection.execSQL(
                    """
                    INSERT INTO channel_videos_fts(videoId, channelKey, normalizedTitle)
                    SELECT videoId, channelKey, normalizedTitle FROM channel_videos
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE channel_videos ADD COLUMN missCount INTEGER NOT NULL DEFAULT 0")
                connection.execSQL("ALTER TABLE channel_videos ADD COLUMN missingSince INTEGER")
                connection.execSQL("ALTER TABLE channel_videos ADD COLUMN lastMissAt INTEGER")
                connection.execSQL("ALTER TABLE channel_videos ADD COLUMN lastSeenAt INTEGER NOT NULL DEFAULT 0")
                connection.execSQL("ALTER TABLE channel_videos ADD COLUMN deletedAt INTEGER")

                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_channel_videos_channelKey_deletedAt " +
                        "ON channel_videos (channelKey, deletedAt)"
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_channel_videos_deletedAt " +
                        "ON channel_videos (deletedAt)"
                )

                connection.execSQL(
                    "ALTER TABLE channel_index_state ADD COLUMN lastSuccessfulSyncAt INTEGER NOT NULL DEFAULT 0"
                )

                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_log (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        channelKey TEXT NOT NULL,
                        startedAt INTEGER NOT NULL,
                        completedAt INTEGER NOT NULL,
                        mode TEXT NOT NULL,
                        videosVisible INTEGER NOT NULL,
                        videosNew INTEGER NOT NULL,
                        videosMarkedMissing INTEGER NOT NULL,
                        videosSoftDeleted INTEGER NOT NULL,
                        videosRestored INTEGER NOT NULL,
                        success INTEGER NOT NULL,
                        errorMessage TEXT
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_sync_log_channelKey ON sync_log (channelKey)"
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_sync_log_startedAt ON sync_log (startedAt)"
                )
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_channel_videos_feed_order " +
                        "ON channel_videos (deletedAt, publishedAtEpochMs, cachedAt, videoId)"
                )
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE channel_index_state ADD COLUMN isComplete INTEGER NOT NULL DEFAULT 0"
                )
                connection.execSQL(
                    "ALTER TABLE channel_index_state ADD COLUMN isPartial INTEGER NOT NULL DEFAULT 0"
                )
                connection.execSQL(
                    "ALTER TABLE channel_index_state ADD COLUMN consecutiveFailures INTEGER NOT NULL DEFAULT 0"
                )
                connection.execSQL(
                    "ALTER TABLE channel_index_state ADD COLUMN nextAttemptAt INTEGER NOT NULL DEFAULT 0"
                )
                connection.execSQL(
                    "ALTER TABLE channel_index_state ADD COLUMN lastUploadCheckAt INTEGER NOT NULL DEFAULT 0"
                )
                connection.execSQL(
                    """
                    UPDATE channel_index_state
                    SET isComplete = CASE
                        WHEN status = 'COMPLETED'
                            AND nextPageToken IS NULL
                            AND indexedVideosCount < 100
                        THEN 1
                        ELSE 0
                    END
                    """.trimIndent()
                )
                // Old tokens were in-memory UUID handles from the legacy source and cannot be resumed.
                connection.execSQL("UPDATE channel_index_state SET nextPageToken = NULL")
                connection.execSQL(
                    "UPDATE channel_index_state SET status = 'PENDING' WHERE status = 'RUNNING'"
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS index_round_state (
                        id INTEGER NOT NULL,
                        circuitOpenUntil INTEGER NOT NULL,
                        lastRoundStartedAt INTEGER NOT NULL,
                        lastRoundCompletedAt INTEGER NOT NULL,
                        consecutiveRoundFailures INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO index_round_state " +
                        "(id, circuitOpenUntil, lastRoundStartedAt, lastRoundCompletedAt, consecutiveRoundFailures, updatedAt) " +
                        "VALUES (1, 0, 0, 0, 0, 0)"
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_channel_videos_channel_published " +
                        "ON channel_videos (channelKey, publishedAtEpochMs)"
                )
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE watch_history ADD COLUMN completedAtEpochMs INTEGER NOT NULL DEFAULT 0"
                )
                connection.execSQL(
                    """
                    UPDATE watch_history
                    SET completedAtEpochMs = lastWatchedAt
                    WHERE durationSeconds > 0
                      AND lastPositionMs >= durationSeconds * 1000 - 5000
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATIONS = arrayOf(
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15
        )
    }
}

@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}
