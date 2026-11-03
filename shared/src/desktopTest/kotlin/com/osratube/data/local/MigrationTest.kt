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
}
