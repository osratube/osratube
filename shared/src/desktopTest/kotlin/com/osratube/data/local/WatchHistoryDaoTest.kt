package com.osratube.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.osratube.data.entity.WatchHistory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.runBlocking

class WatchHistoryDaoTest {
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
    fun periodicProgressSavePreservesCompletionMarker() = runBlocking {
        val dao = database.watchHistoryDao()
        dao.upsert(
            WatchHistory(
                videoId = "video-1",
                profileId = "child-1",
                title = "Completed Video",
                channelName = "Channel",
                channelUrl = "https://youtube.com/@c",
                durationSeconds = 120L,
                lastPositionMs = 0L,
                lastWatchedAt = 1000L,
                completedAtEpochMs = 2000L,
            )
        )

        dao.saveProgressPreservingCompletion(
            WatchHistory(
                videoId = "video-1",
                profileId = "child-1",
                title = "Completed Video",
                channelName = "Channel",
                channelUrl = "https://youtube.com/@c",
                durationSeconds = 120L,
                lastPositionMs = 30_000L,
                lastWatchedAt = 3000L,
                completedAtEpochMs = 0L,
            )
        )

        val saved = dao.getEntry("child-1", "video-1")
        assertNotNull(saved)
        assertEquals(30_000L, saved.lastPositionMs)
        assertEquals(3000L, saved.lastWatchedAt)
        assertEquals(2000L, saved.completedAtEpochMs)
    }

    @Test
    fun periodicProgressSaveInsertsWhenRowDoesNotExist() = runBlocking {
        val dao = database.watchHistoryDao()
        dao.saveProgressPreservingCompletion(
            WatchHistory(
                videoId = "video-2",
                profileId = "child-1",
                title = "New Video",
                channelName = "Channel",
                channelUrl = "https://youtube.com/@c",
                durationSeconds = 120L,
                lastPositionMs = 10_000L,
                lastWatchedAt = 3000L,
            )
        )

        val saved = dao.getEntry("child-1", "video-2")
        assertNotNull(saved)
        assertEquals(10_000L, saved.lastPositionMs)
        assertEquals(0L, saved.completedAtEpochMs)
    }

    @Test
    fun completedItemsAreExcludedFromContinueWatching() = runBlocking {
        val dao = database.watchHistoryDao()
        dao.upsert(
            WatchHistory(
                videoId = "completed",
                profileId = "child-1",
                title = "Completed",
                channelName = "Channel",
                channelUrl = "https://youtube.com/@c",
                durationSeconds = 120L,
                lastPositionMs = 30_000L,
                completedAtEpochMs = 2000L,
            )
        )
        dao.upsert(
            WatchHistory(
                videoId = "in-progress",
                profileId = "child-1",
                title = "In Progress",
                channelName = "Channel",
                channelUrl = "https://youtube.com/@c",
                durationSeconds = 120L,
                lastPositionMs = 30_000L,
            )
        )

        val continueWatching = dao.getContinueWatching("child-1")
        assertEquals(listOf("in-progress"), continueWatching.map { it.videoId })
    }
}
