package com.osratube.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.model.ChannelIndexPage
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.model.IndexableVideo
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.AppDatabase
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class ChannelIndexReconcileTest {

    private lateinit var database: AppDatabase
    private val channelKey = "UC_RECONCILE_TEST"
    private val channelUrl = "https://youtube.com/@reconcile_test"
    private val profileId = "child_profile_1"

    private class FakeIndexSource : ChannelIndexSource {
        val pages = mutableMapOf<String?, ChannelIndexPage>()
        var shouldThrowOnToken: String? = null

        override suspend fun fetchChannelPage(
            channelKey: String,
            channelUrl: String,
            pageToken: String?
        ): ChannelIndexPage {
            if (shouldThrowOnToken != null && pageToken == shouldThrowOnToken) {
                throw IOException("Network timeout fetching page token $pageToken")
            }
            return pages[pageToken] ?: ChannelIndexPage(
                channelKey = channelKey,
                channelName = "Test Channel",
                avatarUrl = "",
                videos = emptyList(),
                nextPageToken = null
            )
        }
    }

    private lateinit var fakeSource: FakeIndexSource

    @BeforeTest
    fun setup() = runBlocking {
        database = Room.inMemoryDatabaseBuilder<AppDatabase>()
            .setDriver(BundledSQLiteDriver())
            .build()

        database.channelDao().insertProfile(ChildProfile(id = profileId, name = "Omar"))
        database.channelDao().insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "Test Channel",
                channelUrl = channelUrl,
                channelKey = channelKey
            )
        )

        fakeSource = FakeIndexSource()
    }

    @AfterTest
    fun tearDown() {
        database.close()
    }

    private fun createVideo(videoId: String, title: String): IndexableVideo {
        return IndexableVideo(
            videoId = videoId,
            videoUrl = "https://youtube.com/watch?v=$videoId",
            title = title,
            channelKey = channelKey,
            channelName = "Test Channel",
            channelUrl = channelUrl,
            publishedAtEpochMs = 1000L
        )
    }

    @Test
    fun testReconcileBlockedBeforeInitialIndexCompleted() = runBlocking {
        val coordinator = ChannelIndexCoordinator(
            indexSource = fakeSource,
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao(),
            delayMs = {}
        )

        val result = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertFalse(result.success)
        assertTrue(result.error!!.contains("before initial indexing is completed"))
    }

    @Test
    fun testEmptyLiveFeedTreatedAsAnomalyWhenDbHasVideos() = runBlocking {
        var currentTime = 100_000L
        val coordinator = ChannelIndexCoordinator(
            indexSource = fakeSource,
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao(),
            clock = { currentTime },
            delayMs = {}
        )

        // Seed with 2 videos via initial pass
        val vid1 = createVideo("v1", "Video 1")
        val vid2 = createVideo("v2", "Video 2")
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = listOf(vid1, vid2),
            nextPageToken = null
        )

        val initResult = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.INITIAL)
        assertTrue(initResult.success)
        assertEquals(2, database.videoLibraryDao().getVideoCount(channelKey))

        // Now live feed returns 0 videos
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = emptyList(),
            nextPageToken = null
        )

        currentTime += 25 * 60 * 60 * 1000L // 25 hours later
        val syncResult = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertFalse(syncResult.success)
        assertTrue(syncResult.error!!.contains("aborted to prevent accidental data loss"))

        // Verify data was untouched
        assertEquals(2, database.videoLibraryDao().getVideoCount(channelKey))
        val v1 = database.videoLibraryDao().getVideo(channelKey, "v1")!!
        assertEquals(0, v1.missCount)
        assertNull(v1.deletedAt)
    }

    @Test
    fun testPageFailureAbortsSyncWithoutTouchingMissCounts() = runBlocking {
        var currentTime = 100_000L
        val coordinator = ChannelIndexCoordinator(
            indexSource = fakeSource,
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao(),
            clock = { currentTime },
            delayMs = {}
        )

        val vid1 = createVideo("v1", "Video 1")
        val vid2 = createVideo("v2", "Video 2")
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = listOf(vid1, vid2),
            nextPageToken = null
        )
        coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.INITIAL)

        // Setup multi-page where page 2 fails
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = listOf(vid1),
            nextPageToken = "token_page_2"
        )
        fakeSource.shouldThrowOnToken = "token_page_2"

        currentTime += 25 * 60 * 60 * 1000L
        val syncResult = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertFalse(syncResult.success)

        // v2 was not seen on page 1, but sync failed so its missCount must remain 0
        val v2 = database.videoLibraryDao().getVideo(channelKey, "v2")!!
        assertEquals(0, v2.missCount)
        assertNull(v2.deletedAt)
    }

    @Test
    fun testTwoStrikeSoftDeleteWithTimeIntervalAndRestore() = runBlocking {
        var currentTime = 1_000_000L
        val coordinator = ChannelIndexCoordinator(
            indexSource = fakeSource,
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao(),
            clock = { currentTime },
            delayMs = {}
        )

        val vid1 = createVideo("v1", "Video 1")
        val vid2 = createVideo("v2", "Video 2 (Will be deleted on YT)")
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = listOf(vid1, vid2),
            nextPageToken = null
        )
        coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.INITIAL)
        assertEquals(2, database.videoLibraryDao().getVideoCount(channelKey))

        // 1. YouTube channel now only has vid1 (vid2 was removed by creator)
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = listOf(vid1),
            nextPageToken = null
        )

        // --- First Reconcile: Strike 1 ---
        currentTime += 3600_000L // 1 hour later
        val sync1 = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertTrue(sync1.success)

        val v2AfterStrike1 = database.videoLibraryDao().getVideo(channelKey, "v2")!!
        assertEquals(1, v2AfterStrike1.missCount)
        assertEquals(currentTime, v2AfterStrike1.lastMissAt)
        assertNull(v2AfterStrike1.deletedAt)
        // Video 2 is STILL visible in queries because it's only strike 1
        assertEquals(2, database.videoLibraryDao().getVideoCount(channelKey))

        // --- Second Reconcile too soon (< 24 hours): Ignored ---
        currentTime += 2 * 3600_000L // 2 hours later (< 24 hours)
        val syncTooSoon = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertTrue(syncTooSoon.success)

        val v2AfterTooSoon = database.videoLibraryDao().getVideo(channelKey, "v2")!!
        assertEquals(1, v2AfterTooSoon.missCount, "Miss count must not increment within 24 hours")
        assertNull(v2AfterTooSoon.deletedAt)
        assertEquals(2, database.videoLibraryDao().getVideoCount(channelKey))

        // --- Third Reconcile after >= 24 hours: Strike 2 -> Soft-delete ---
        currentTime += 25 * 3600_000L // 25 hours later
        val syncStrike2 = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertTrue(syncStrike2.success)

        val v2AfterStrike2 = database.videoLibraryDao().getVideo(channelKey, "v2")!!
        assertEquals(2, v2AfterStrike2.missCount)
        assertNotNull(v2AfterStrike2.deletedAt, "Video must be soft-deleted on 2nd strike")

        // Video 2 is now EXCLUDED from active video queries!
        assertEquals(1, database.videoLibraryDao().getVideoCount(channelKey))
        val activeVideos = database.videoLibraryDao().getVideos(channelKey)
        assertEquals(1, activeVideos.size)
        assertEquals("v1", activeVideos[0].videoId)

        // --- Video returns on YouTube in a future sync: RESTORE ---
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = listOf(vid1, vid2),
            nextPageToken = null
        )
        currentTime += 10 * 3600_000L
        val syncRestore = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertTrue(syncRestore.success)

        val v2Restored = database.videoLibraryDao().getVideo(channelKey, "v2")!!
        assertEquals(0, v2Restored.missCount, "Miss count must reset on return")
        assertNull(v2Restored.lastMissAt)
        assertNull(v2Restored.deletedAt, "deletedAt must be cleared on return")

        assertEquals(2, database.videoLibraryDao().getVideoCount(channelKey))
    }

    @Test
    fun testEightyPercentBulkDeleteConfirmedAfterTwoStrikes() = runBlocking {
        var currentTime = 1_000_000L
        val coordinator = ChannelIndexCoordinator(
            indexSource = fakeSource,
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao(),
            clock = { currentTime },
            delayMs = {}
        )

        // Seed 10 videos
        val allVideos = (1..10).map { createVideo("vid_$it", "Title $it") }
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = allVideos,
            nextPageToken = null
        )
        coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.INITIAL)
        assertEquals(10, database.videoLibraryDao().getVideoCount(channelKey))

        // Creator deletes 80% (8 videos removed, only 2 remain)
        val remainingVideos = listOf(allVideos[0], allVideos[1])
        fakeSource.pages[null] = ChannelIndexPage(
            channelKey = channelKey,
            channelName = "Test Channel",
            videos = remainingVideos,
            nextPageToken = null
        )

        // First pass: strike 1 for the 8 videos, all 10 still visible
        currentTime += 3600_000L
        val sync1 = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertTrue(sync1.success)
        assertEquals(10, database.videoLibraryDao().getVideoCount(channelKey))

        // Second pass after 25 hours: strike 2 confirmed, 8 videos soft-deleted
        currentTime += 25 * 3600_000L
        val sync2 = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.SYNC)
        assertTrue(sync2.success)

        assertEquals(2, database.videoLibraryDao().getVideoCount(channelKey))
        val visibleVideos = database.videoLibraryDao().getVideos(channelKey)
        assertEquals(2, visibleVideos.size)
        assertEquals(setOf("vid_1", "vid_2"), visibleVideos.map { it.videoId }.toSet())
    }
}

