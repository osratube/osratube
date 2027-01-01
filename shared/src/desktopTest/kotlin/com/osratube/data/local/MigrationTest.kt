package com.osratube.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.util.TextNormalizer
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.ChildProfile
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class MigrationTest {

    private lateinit var database: AppDatabase

    @BeforeTest
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder<AppDatabase>(
            factory = AppDatabaseConstructor::initialize
        )
            .setDriver(BundledSQLiteDriver())
            .build()
    }

    @AfterTest
    fun tearDown() {
        database.close()
    }

    @Test
    fun testMigration10To11PreservesExistingDataAndCreatesFts() {
        val driver = BundledSQLiteDriver()
        val connection = driver.open(":memory:")

        try {
            // 1. Create Schema Version 10 tables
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

            // 2. Insert existing sample videos (Arabic with diacritics and Latin)
            val arabicTitle = "سُورَةُ الفَاتِحَةِ كَامِلَةً بِالتَّشْكِيلِ"
            val latinTitle = "Learn English Alphabet for Kids"

            connection.execSQL(
                """
                INSERT INTO channel_videos (
                    channelKey, videoId, videoUrl, title, channelName, channelUrl,
                    thumbnailUrl, durationSeconds, publishedAtEpochMs, uploadDateText,
                    viewCount, cachedAt
                ) VALUES (
                    'UC_TEST_1', 'vid_ar_1', 'https://youtube.com/watch?v=vid_ar_1',
                    '$arabicTitle', 'Children Channel', 'https://youtube.com/@c',
                    '', 120, 1000, '1 day ago', 500, 1000
                )
                """.trimIndent()
            )

            connection.execSQL(
                """
                INSERT INTO channel_videos (
                    channelKey, videoId, videoUrl, title, channelName, channelUrl,
                    thumbnailUrl, durationSeconds, publishedAtEpochMs, uploadDateText,
                    viewCount, cachedAt
                ) VALUES (
                    'UC_TEST_1', 'vid_en_1', 'https://youtube.com/watch?v=vid_en_1',
                    '$latinTitle', 'Children Channel', 'https://youtube.com/@c',
                    '', 300, 2000, '2 days ago', 1500, 2000
                )
                """.trimIndent()
            )

            // 3. Run MIGRATION_10_11
            val migration10to11 = AppDatabase.MIGRATIONS.first { it.startVersion == 10 && it.endVersion == 11 }
            migration10to11.migrate(connection)

            // 4. Verify existing data survived and new columns were added
            val stmt = connection.prepare(
                "SELECT videoId, title, normalizedTitle, normalizationVersion, videoType FROM channel_videos ORDER BY videoId ASC"
            )
            try {
                // Row 1: Arabic video
                assertTrue(stmt.step(), "Row 1 should exist")
                assertEquals("vid_ar_1", stmt.getText(0))
                assertEquals(arabicTitle, stmt.getText(1), "Original title must be strictly preserved")
                assertEquals(1L, stmt.getLong(3))
                assertEquals("VIDEO", stmt.getText(4))

                // Row 2: Latin video
                assertTrue(stmt.step(), "Row 2 should exist")
                assertEquals("vid_en_1", stmt.getText(0))
                assertEquals(latinTitle, stmt.getText(1), "Original title must be strictly preserved")
                assertEquals(1L, stmt.getLong(3))
                assertEquals("VIDEO", stmt.getText(4))
            } finally {
                stmt.close()
            }

            // 5. Verify channel_index_state table was created and can accept writes
            connection.execSQL(
                """
                INSERT INTO channel_index_state (
                    channelKey, channelId, channelUrl, channelName, avatarUrl,
                    status, indexedVideosCount, totalVideosEstimate, lastSyncedAt,
                    indexVersion, nextPageToken, newestVideoId, newestVideoPublishedAt,
                    lastError, updatedAt
                ) VALUES (
                    'UC_TEST_1', 'UC_TEST_1', 'https://youtube.com/@c', 'Children Channel', '',
                    'COMPLETED', 2, 2, 1000, 1, NULL, 'vid_en_1', 2000, NULL, 1000
                )
                """.trimIndent()
            )

            val stateStmt = connection.prepare("SELECT status, indexedVideosCount FROM channel_index_state WHERE channelKey = 'UC_TEST_1'")
            try {
                assertTrue(stateStmt.step())
                assertEquals("COMPLETED", stateStmt.getText(0))
                assertEquals(2L, stateStmt.getLong(1))
            } finally {
                stateStmt.close()
            }

            // 6. Verify channel_videos_fts virtual table was created and populated
            val ftsStmt = connection.prepare(
                "SELECT videoId FROM channel_videos_fts WHERE channel_videos_fts MATCH 'alphabet*'"
            )
            try {
                assertTrue(ftsStmt.step(), "FTS query should match migrated latin title")
                assertEquals("vid_en_1", ftsStmt.getText(0))
            } finally {
                ftsStmt.close()
            }
        } finally {
            connection.close()
        }
    }

    @Test
    fun testRoomV11FtsSearchAndRebuild() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val profileId = "child_test_1"
        val channelKey = "UC_QURAN_KIDS"

        // Setup child profile and allowed channel
        channelDao.insertProfile(ChildProfile(id = profileId, name = "Zaid"))
        channelDao.insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "قصص الأنبياء والقرآن",
                channelUrl = "https://youtube.com/@quran_kids",
                channelKey = channelKey
            )
        )

        // Insert videos via upsertVideosWithFts
        val originalTitle1 = "سُورَةُ الفَاتِحَةِ (تَعْلِيمُ الأَطْفَالِ)"
        val video1 = ChannelVideo(
            channelKey = channelKey,
            videoId = "v_fatiha",
            videoUrl = "https://youtube.com/watch?v=v_fatiha",
            title = originalTitle1,
            channelName = "قصص الأنبياء والقرآن",
            channelUrl = "https://youtube.com/@quran_kids",
            publishedAtEpochMs = 1000,
            normalizedTitle = TextNormalizer.normalize(originalTitle1)
        )

        val originalTitle2 = "Stories of the Prophets: Prophet Adam"
        val video2 = ChannelVideo(
            channelKey = channelKey,
            videoId = "v_adam",
            videoUrl = "https://youtube.com/watch?v=v_adam",
            title = originalTitle2,
            channelName = "قصص الأنبياء والقرآن",
            channelUrl = "https://youtube.com/@quran_kids",
            publishedAtEpochMs = 2000,
            normalizedTitle = TextNormalizer.normalize(originalTitle2)
        )

        libraryDao.upsertVideosWithFts(listOf(video1, video2))

        // Search Arabic with normalized query (no diacritics, unified taa marbuta)
        val arabicQuery = "الفاتحه*"
        val arabicResults = libraryDao.searchVideosFts(profileId = profileId, query = arabicQuery)
        assertEquals(1, arabicResults.size)
        assertEquals("v_fatiha", arabicResults[0].videoId)
        assertEquals(originalTitle1, arabicResults[0].title, "Original title with diacritics must be returned for display")
        assertEquals(TextNormalizer.normalize(originalTitle1), arabicResults[0].normalizedTitle)

        // Search Latin with prefix
        val latinQuery = "prophet*"
        val latinResults = libraryDao.searchVideosFts(profileId = profileId, query = latinQuery)
        assertEquals(1, latinResults.size)
        assertEquals("v_adam", latinResults[0].videoId)
        assertEquals(originalTitle2, latinResults[0].title)

        // Blocked video should be excluded from search
        channelDao.blockVideo(
            BlockedVideo(
                profileId = profileId,
                videoId = "v_fatiha",
                videoTitle = originalTitle1,
                channelName = "قصص الأنبياء والقرآن"
            )
        )

        val blockedResults = libraryDao.searchVideosFts(profileId = profileId, query = arabicQuery)
        assertEquals(0, blockedResults.size, "Blocked video must be excluded from search")

        // Unblock
        channelDao.unblockVideoByKey(profileId = profileId, videoId = "v_fatiha")
        val unblockedResults = libraryDao.searchVideosFts(profileId = profileId, query = arabicQuery)
        assertEquals(1, unblockedResults.size)

        // Test FTS Rebuild
        libraryDao.rebuildFts()
        val postRebuildResults = libraryDao.searchVideosFts(profileId = profileId, query = arabicQuery)
        assertEquals(1, postRebuildResults.size)
        assertEquals("v_fatiha", postRebuildResults[0].videoId)

        // Test Channel Index State operations
        val indexState = ChannelIndexState(
            channelKey = channelKey,
            channelId = channelKey,
            channelUrl = "https://youtube.com/@quran_kids",
            channelName = "قصص الأنبياء والقرآن",
            status = ChannelIndexStatus.COMPLETED,
            indexedVideosCount = 2,
            totalVideosEstimate = 2,
            lastSyncedAt = 5000
        )
        libraryDao.upsertIndexState(indexState)

        val retrievedState = libraryDao.getIndexState(channelKey)
        assertNotNull(retrievedState)
        assertEquals(ChannelIndexStatus.COMPLETED, retrievedState.status)
        assertEquals(2, retrievedState.indexedVideosCount)

        // Test countChannelUsages
        assertEquals(1, channelDao.countChannelUsages(channelKey))
        assertEquals(0, channelDao.countChannelUsages("NON_EXISTENT_KEY"))
    }

    @Test
    fun testMigration11To12() {
        val driver = BundledSQLiteDriver()
        val connection = driver.open(":memory:")

        try {
            // Setup V11 schema tables
            connection.execSQL(
                """
                CREATE TABLE channel_videos (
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
                    normalizedTitle TEXT NOT NULL DEFAULT '',
                    normalizationVersion INTEGER NOT NULL DEFAULT 1,
                    videoType TEXT NOT NULL DEFAULT 'VIDEO',
                    PRIMARY KEY(channelKey, videoId)
                )
                """.trimIndent()
            )

            connection.execSQL(
                """
                CREATE TABLE channel_index_state (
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

            // Insert sample v11 data
            connection.execSQL(
                """
                INSERT INTO channel_videos (
                    channelKey, videoId, videoUrl, title, channelName, channelUrl,
                    thumbnailUrl, durationSeconds, publishedAtEpochMs, uploadDateText,
                    viewCount, cachedAt, normalizedTitle, normalizationVersion, videoType
                ) VALUES (
                    'UC_TEST', 'vid_1', 'https://youtube.com/watch?v=1', 'Alphabet Song', 'Kids TV', 'https://youtube.com/@c',
                    '', 120, 1000, 'Yesterday', 500, 1000, 'alphabet song', 1, 'VIDEO'
                )
                """.trimIndent()
            )

            connection.execSQL(
                """
                INSERT INTO channel_index_state (
                    channelKey, channelId, channelUrl, channelName, avatarUrl, status,
                    indexedVideosCount, totalVideosEstimate, lastSyncedAt, indexVersion,
                    nextPageToken, newestVideoId, newestVideoPublishedAt, lastError, updatedAt
                ) VALUES (
                    'UC_TEST', 'UC_TEST', 'https://youtube.com/@c', 'Kids TV', '', 'COMPLETED',
                    1, 1, 1000, 1, NULL, 'vid_1', 1000, NULL, 1000
                )
                """.trimIndent()
            )

            // Execute MIGRATION_11_12
            val migration = AppDatabase.MIGRATIONS.first { it.startVersion == 11 && it.endVersion == 12 }
            migration.migrate(connection)

            // Verify channel_videos has new columns with default values
            val videoStmt = connection.prepare("SELECT missCount, missingSince, lastMissAt, lastSeenAt, deletedAt FROM channel_videos WHERE videoId = 'vid_1'")
            try {
                assertTrue(videoStmt.step())
                assertEquals(0L, videoStmt.getLong(0)) // missCount
                assertTrue(videoStmt.isNull(1)) // missingSince
                assertTrue(videoStmt.isNull(2)) // lastMissAt
                assertEquals(0L, videoStmt.getLong(3)) // lastSeenAt
                assertTrue(videoStmt.isNull(4)) // deletedAt
            } finally {
                videoStmt.close()
            }

            // Verify channel_index_state has lastSuccessfulSyncAt
            val stateStmt = connection.prepare("SELECT lastSuccessfulSyncAt FROM channel_index_state WHERE channelKey = 'UC_TEST'")
            try {
                assertTrue(stateStmt.step())
                assertEquals(0L, stateStmt.getLong(0))
            } finally {
                stateStmt.close()
            }

            // Verify sync_log table exists and works
            connection.execSQL(
                """
                INSERT INTO sync_log (
                    channelKey, startedAt, completedAt, mode, videosVisible, videosNew,
                    videosMarkedMissing, videosSoftDeleted, videosRestored, success, errorMessage
                ) VALUES (
                    'UC_TEST', 1000, 2000, 'SYNC', 1, 0, 0, 0, 0, 1, NULL
                )
                """.trimIndent()
            )

            val logStmt = connection.prepare("SELECT channelKey, mode, success FROM sync_log WHERE channelKey = 'UC_TEST'")
            try {
                assertTrue(logStmt.step())
                assertEquals("UC_TEST", logStmt.getText(0))
                assertEquals("SYNC", logStmt.getText(1))
                assertEquals(1L, logStmt.getLong(2))
            } finally {
                logStmt.close()
            }
        } finally {
            connection.close()
        }
    }

    @Test
    fun testMigration12To13CreatesFeedOrderIndex() {
        val driver = BundledSQLiteDriver()
        val connection = driver.open(":memory:")

        try {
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
                    normalizedTitle TEXT NOT NULL DEFAULT '',
                    normalizationVersion INTEGER NOT NULL DEFAULT 1,
                    videoType TEXT NOT NULL DEFAULT 'VIDEO',
                    missCount INTEGER NOT NULL DEFAULT 0,
                    missingSince INTEGER,
                    lastMissAt INTEGER,
                    lastSeenAt INTEGER NOT NULL DEFAULT 0,
                    deletedAt INTEGER,
                    PRIMARY KEY(channelKey, videoId)
                )
                """.trimIndent()
            )

            val migration = AppDatabase.MIGRATIONS.first { it.startVersion == 12 && it.endVersion == 13 }
            migration.migrate(connection)

            val stmt = connection.prepare(
                "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_channel_videos_feed_order'"
            )
            try {
                assertTrue(stmt.step())
                assertEquals("index_channel_videos_feed_order", stmt.getText(0))
            } finally {
                stmt.close()
            }
        } finally {
            connection.close()
        }
    }

    @Test
    fun testRoomSchemaValidationForVersion13() = runBlocking {
        // Ensure Room can initialize, validate its schema, and query all new fields
        val libraryDao = database.videoLibraryDao()
        assertEquals(0, libraryDao.getVideoCount("NON_EXISTENT_KEY"))
        assertEquals(0, libraryDao.getActiveVideoIds("NON_EXISTENT_KEY").size)
        assertEquals(0, libraryDao.getRecentSyncLogs("NON_EXISTENT_KEY").size)
        assertEquals(0, libraryDao.getFeedCandidates("p1", null, null, null, 10).size)
    }

    @Test
    fun testMigration13To14AddsRoundIndexingColumnsAndState() {
        val driver = BundledSQLiteDriver()
        val connection = driver.open(":memory:")
        try {
            connection.execSQL(
                """
                CREATE TABLE channel_index_state (
                    channelKey TEXT NOT NULL,
                    channelId TEXT NOT NULL,
                    channelUrl TEXT NOT NULL,
                    channelName TEXT NOT NULL,
                    avatarUrl TEXT NOT NULL,
                    status TEXT NOT NULL,
                    indexedVideosCount INTEGER NOT NULL,
                    totalVideosEstimate INTEGER NOT NULL,
                    lastSyncedAt INTEGER NOT NULL,
                    indexVersion INTEGER NOT NULL,
                    nextPageToken TEXT,
                    newestVideoId TEXT,
                    newestVideoPublishedAt INTEGER NOT NULL,
                    lastError TEXT,
                    lastSuccessfulSyncAt INTEGER NOT NULL DEFAULT 0,
                    updatedAt INTEGER NOT NULL,
                    PRIMARY KEY(channelKey)
                )
                """.trimIndent()
            )
            connection.execSQL(
                """
                CREATE TABLE channel_videos (
                    channelKey TEXT NOT NULL,
                    videoId TEXT NOT NULL,
                    publishedAtEpochMs INTEGER NOT NULL,
                    PRIMARY KEY(channelKey, videoId)
                )
                """.trimIndent()
            )
            val insert = """
                INSERT INTO channel_index_state (
                    channelKey, channelId, channelUrl, channelName, avatarUrl, status,
                    indexedVideosCount, totalVideosEstimate, lastSyncedAt, indexVersion,
                    nextPageToken, newestVideoId, newestVideoPublishedAt, lastError,
                    lastSuccessfulSyncAt, updatedAt
                ) VALUES (?, ?, ?, ?, '', ?, ?, 0, 0, 1, ?, NULL, 0, NULL, 0, 0)
            """.trimIndent()
            fun row(key: String, status: String, count: Int, token: String?) {
                val stmt = connection.prepare(insert)
                try {
                    stmt.bindText(1, key)
                    stmt.bindText(2, key)
                    stmt.bindText(3, "https://youtube.com/@$key")
                    stmt.bindText(4, key)
                    stmt.bindText(5, status)
                    stmt.bindInt(6, count)
                    if (token == null) stmt.bindNull(7) else stmt.bindText(7, token)
                    stmt.step()
                } finally {
                    stmt.close()
                }
            }
            row("A_below100", "COMPLETED", 99, null)
            row("B_at100", "COMPLETED", 100, null)
            row("C_at199", "COMPLETED", 199, null)
            row("D_with_token", "COMPLETED", 50, "old-in-memory-uuid")
            row("E_running", "RUNNING", 10, null)
            connection.execSQL(
                "INSERT INTO channel_videos (channelKey, videoId, publishedAtEpochMs) " +
                    "VALUES ('A_below100', 'vid_keep', 1234)"
            )

            val migration = AppDatabase.MIGRATIONS.first {
                it.startVersion == 13 && it.endVersion == 14
            }
            migration.migrate(connection)

            val stmt = connection.prepare(
                "SELECT channelKey, status, isComplete, isPartial, nextPageToken, " +
                    "consecutiveFailures, nextAttemptAt, lastUploadCheckAt " +
                    "FROM channel_index_state ORDER BY channelKey"
            )
            try {
                assertTrue(stmt.step())
                assertEquals("A_below100", stmt.getText(0))
                assertEquals("COMPLETED", stmt.getText(1))
                assertEquals(1L, stmt.getLong(2))
                assertEquals(0L, stmt.getLong(3))
                assertTrue(stmt.isNull(4))
                assertEquals(0L, stmt.getLong(5))
                assertEquals(0L, stmt.getLong(6))
                assertEquals(0L, stmt.getLong(7))

                assertTrue(stmt.step())
                assertEquals("B_at100", stmt.getText(0))
                assertEquals("COMPLETED", stmt.getText(1))
                assertEquals(0L, stmt.getLong(2))
                assertTrue(stmt.step())
                assertEquals("C_at199", stmt.getText(0))
                assertEquals("COMPLETED", stmt.getText(1))
                assertEquals(0L, stmt.getLong(2))
                assertTrue(stmt.step())
                assertEquals("D_with_token", stmt.getText(0))
                assertEquals("COMPLETED", stmt.getText(1))
                assertEquals(0L, stmt.getLong(2))
                assertTrue(stmt.isNull(4), "Old in-memory token must be cleared")
                assertTrue(stmt.step())
                assertEquals("E_running", stmt.getText(0))
                assertEquals("PENDING", stmt.getText(1))
                assertEquals(0L, stmt.getLong(2))
                assertEquals(0L, stmt.getLong(3))
                assertTrue(stmt.isNull(4))
            } finally {
                stmt.close()
            }

            val videoStmt = connection.prepare(
                "SELECT videoId, publishedAtEpochMs FROM channel_videos WHERE channelKey = 'A_below100'"
            )
            try {
                assertTrue(videoStmt.step())
                assertEquals("vid_keep", videoStmt.getText(0))
                assertEquals(1234L, videoStmt.getLong(1))
            } finally {
                videoStmt.close()
            }

            val tableStmt = connection.prepare(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='index_round_state'"
            )
            try {
                assertTrue(tableStmt.step())
            } finally {
                tableStmt.close()
            }
            val roundStmt = connection.prepare("SELECT COUNT(*) FROM index_round_state WHERE id = 1")
            try {
                assertTrue(roundStmt.step())
                assertEquals(1L, roundStmt.getLong(0))
            } finally {
                roundStmt.close()
            }
            val indexStmt = connection.prepare(
                "SELECT name FROM sqlite_master WHERE type='index' " +
                    "AND name='index_channel_videos_channel_published'"
            )
            try {
                assertTrue(indexStmt.step())
            } finally {
                indexStmt.close()
            }
        } finally {
            connection.close()
        }
    }

    @Test
    fun testMigration14To15AddsCompletionMarkerAndBackfillsFinishedRows() {
        val driver = BundledSQLiteDriver()
        val connection = driver.open(":memory:")
        try {
            connection.execSQL(
                """
                CREATE TABLE watch_history (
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
                INSERT INTO watch_history (
                    videoId, profileId, title, channelName, channelUrl, thumbnailUrl,
                    durationSeconds, lastPositionMs, lastWatchedAt
                ) VALUES
                    ('finished', 'child-1', 'Finished', 'Channel', 'https://youtube.com/@c', '', 120, 118000, 555),
                    ('in_progress', 'child-1', 'Progress', 'Channel', 'https://youtube.com/@c', '', 120, 40000, 666)
                """.trimIndent()
            )

            val migration = AppDatabase.MIGRATIONS.first {
                it.startVersion == 14 && it.endVersion == 15
            }
            migration.migrate(connection)

            val stmt = connection.prepare(
                "SELECT videoId, lastPositionMs, completedAtEpochMs " +
                    "FROM watch_history ORDER BY videoId"
            )
            try {
                assertTrue(stmt.step())
                assertEquals("finished", stmt.getText(0))
                assertEquals(118000L, stmt.getLong(1))
                assertEquals(555L, stmt.getLong(2))

                assertTrue(stmt.step())
                assertEquals("in_progress", stmt.getText(0))
                assertEquals(40000L, stmt.getLong(1))
                assertEquals(0L, stmt.getLong(2))
            } finally {
                stmt.close()
            }
        } finally {
            connection.close()
        }
    }
}
