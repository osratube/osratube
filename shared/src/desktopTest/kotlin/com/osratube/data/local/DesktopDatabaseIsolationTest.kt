package com.osratube.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.WatchHistory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class DesktopDatabaseIsolationTest {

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
    fun profilesAreIsolated() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()
        val historyDao = database.watchHistoryDao()

        channelDao.insertProfile(ChildProfile(id = "child-1", name = "One"))
        channelDao.insertProfile(ChildProfile(id = "child-2", name = "Two"))

        libraryDao.upsertFavorite(favoriteVideo(profileId = "child-1"))
        libraryDao.upsertFavorite(favoriteVideo(profileId = "child-2"))

        assertEquals(
            listOf("child-1"),
            libraryDao.observeFavorites("child-1").first().map { it.profileId }
        )
        assertEquals(
            listOf("child-2"),
            libraryDao.observeFavorites("child-2").first().map { it.profileId }
        )
        assertEquals(
            1,
            libraryDao.observeFavoriteCount(videoId = "video-1", profileId = "child-1").first()
        )

        libraryDao.deleteFavorite(videoId = "video-1", profileId = "child-1")

        assertEquals(
            emptyList<String>(),
            libraryDao.observeFavorites("child-1").first().map { it.profileId }
        )
        assertEquals(
            listOf("child-2"),
            libraryDao.observeFavorites("child-2").first().map { it.profileId }
        )

        historyDao.upsert(watchHistory(profileId = "child-1"))
        historyDao.upsert(watchHistory(profileId = "child-2"))

        assertEquals(
            listOf("child-1"),
            historyDao.observeRecent("child-1", limit = 10).first().map { it.profileId }
        )
        assertEquals(
            listOf("child-2"),
            historyDao.observeRecent("child-2", limit = 10).first().map { it.profileId }
        )
        assertEquals("child-2", historyDao.getEntry("child-2", "video-1")?.profileId)
        assertNull(historyDao.getEntry("child-1", "video-2"))

        historyDao.deleteForProfile("child-1")

        assertEquals(
            emptyList<String>(),
            historyDao.observeRecent("child-1", limit = 10).first().map { it.profileId }
        )
        assertEquals(
            listOf("child-2"),
            historyDao.observeRecent("child-2", limit = 10).first().map { it.profileId }
        )
    }

    private fun favoriteVideo(profileId: String) = FavoriteVideo(
        videoId = "video-1",
        profileId = profileId,
        title = "Title",
        channelName = "Channel",
        channelUrl = "https://example.com/channel"
    )

    private fun watchHistory(profileId: String) = WatchHistory(
        videoId = "video-1",
        profileId = profileId,
        title = "Title",
        channelName = "Channel",
        channelUrl = "https://example.com/channel"
    )
}
