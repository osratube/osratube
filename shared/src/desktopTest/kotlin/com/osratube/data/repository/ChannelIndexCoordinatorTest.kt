package com.osratube.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.model.ChannelIndexPage
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.model.IndexableVideo
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.AppDatabaseConstructor
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class ChannelIndexCoordinatorTest {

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
    fun testInitialSyncIndexesVideosAndPopulatesState() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val channelKey = "UC_TEST_ZAKARIA"
        val channelUrl = "https://youtube.com/@zakaria"

        val fakeSource = FakeChannelIndexSource(
            pages = mapOf(
                null to ChannelIndexPage(
                    channelKey = channelKey,
                    channelName = "تعلم مع زكريا",
                    avatarUrl = "https://example.com/avatar.png",
                    videos = listOf(
                        fakeVideo(channelKey, "v1", "تَعْلِيمُ الحُرُوفِ العَرَبِيَّةِ لِلأَطْفَالِ", 3000),
                        fakeVideo(channelKey, "v2", "أَنْشُودَةُ الأَرْقَامِ جَدِيدَة", 2000)
                    ),
                    nextPageToken = "token_page_2"
                ),
                "token_page_2" to ChannelIndexPage(
                    channelKey = channelKey,
                    channelName = "تعلم مع زكريا",
                    avatarUrl = "https://example.com/avatar.png",
                    videos = listOf(
                        fakeVideo(channelKey, "v3", "قِصَصُ الأَنْبِيَاءِ - سَيِّدُنَا يُونُسُ", 1000)
                    ),
                    nextPageToken = null
                )
            )
        )

        val coordinator = ChannelIndexCoordinator(
            indexSource = fakeSource,
            videoLibraryDao = libraryDao,
            channelDao = channelDao,
            clock = { 10_000L },
            delayMs = {}
        )

        val result = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.INITIAL)

        assertTrue(result.success)
        assertEquals(3, result.videosIndexedThisRun)
        assertEquals(3, result.totalVideosInIndex)

        // Check index state
        val state = libraryDao.getIndexState(channelKey)
        assertNotNull(state)
        assertEquals(ChannelIndexStatus.COMPLETED, state.status)
        assertEquals(3, state.indexedVideosCount)
        assertEquals("v1", state.newestVideoId)
        assertEquals(3000L, state.newestVideoPublishedAt)

        // Verify FTS query works on indexed videos
        val profileId = "child_1"
        channelDao.insertProfile(ChildProfile(id = profileId, name = "Ahmad"))
        channelDao.insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "تعلم مع زكريا",
                channelUrl = channelUrl,
                channelKey = channelKey
            )
        )

        val ftsResults = libraryDao.searchVideosFts(profileId, query = "الحروف*")
        assertEquals(1, ftsResults.size)
        assertEquals("v1", ftsResults[0].videoId)
        assertEquals("تَعْلِيمُ الحُرُوفِ العَرَبِيَّةِ لِلأَطْفَالِ", ftsResults[0].title, "Original title preserved for display")
    }

    @Test
    fun testIncrementalSyncStopsWhenHittingExistingVideos() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val channelKey = "UC_INCREMENTAL_TEST"
        val channelUrl = "https://youtube.com/@test"

        // Seed initial run
        val fakeSource1 = FakeChannelIndexSource(
            pages = mapOf(
                null to ChannelIndexPage(
                    channelKey = channelKey,
                    channelName = "Test Channel",
                    videos = listOf(
                        fakeVideo(channelKey, "old_1", "Old Video 1", 2000),
                        fakeVideo(channelKey, "old_2", "Old Video 2", 1000)
                    ),
                    nextPageToken = null
                )
            )
        )

        val coordinator1 = ChannelIndexCoordinator(
            indexSource = fakeSource1,
            videoLibraryDao = libraryDao,
            channelDao = channelDao,
            clock = { 5_000L },
            delayMs = {}
        )

        coordinator1.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.INITIAL)
        assertEquals(2, libraryDao.getVideoCount(channelKey))

        // Incremental run: returns 1 fresh video, followed by old_1
        val fakeSource2 = FakeChannelIndexSource(
            pages = mapOf(
                null to ChannelIndexPage(
                    channelKey = channelKey,
                    channelName = "Test Channel",
                    videos = listOf(
                        fakeVideo(channelKey, "fresh_1", "Brand New Video", 5000),
                        fakeVideo(channelKey, "old_1", "Old Video 1", 2000)
                    ),
                    nextPageToken = "should_not_be_called"
                )
            )
        )

        val coordinator2 = ChannelIndexCoordinator(
            indexSource = fakeSource2,
            videoLibraryDao = libraryDao,
            channelDao = channelDao,
            clock = { 10_000L },
            delayMs = {}
        )

        val result = coordinator2.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.INCREMENTAL)

        assertTrue(result.success)
        assertEquals(1, result.videosIndexedThisRun, "Only fresh_1 should be indexed")
        assertEquals(3, result.totalVideosInIndex)

        val updatedState = libraryDao.getIndexState(channelKey)
        assertNotNull(updatedState)
        assertEquals("fresh_1", updatedState.newestVideoId)
        assertEquals(5000L, updatedState.newestVideoPublishedAt)
    }

    @Test
    fun testInterruptedSyncSavesFailedStateWithNextToken() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val channelKey = "UC_FAIL_TEST"
        val channelUrl = "https://youtube.com/@fail"

        val failingSource = object : ChannelIndexSource {
            private var calls = 0
            override suspend fun fetchChannelPage(
                channelKey: String,
                channelUrl: String,
                pageToken: String?
            ): ChannelIndexPage {
                calls++
                if (calls == 1) {
                    return ChannelIndexPage(
                        channelKey = channelKey,
                        channelName = "Fail Channel",
                        videos = listOf(fakeVideo(channelKey, "v1", "First Page Video", 1000)),
                        nextPageToken = "resume_token_123"
                    )
                } else {
                    throw RuntimeException("Network timeout 429")
                }
            }
        }

        val coordinator = ChannelIndexCoordinator(
            indexSource = failingSource,
            videoLibraryDao = libraryDao,
            channelDao = channelDao,
            clock = { 10_000L },
            delayMs = {}
        )

        val result = coordinator.syncChannel(channelKey, channelUrl, mode = IndexSyncMode.FULL)

        assertFalse(result.success)
        assertEquals("resume_token_123", result.nextPageToken)
        assertEquals("Network timeout 429", result.error)

        val state = libraryDao.getIndexState(channelKey)
        assertNotNull(state)
        assertEquals(ChannelIndexStatus.FAILED, state.status)
        assertEquals("resume_token_123", state.nextPageToken)
        assertEquals("Network timeout 429", state.lastError)
        assertEquals(1, libraryDao.getVideoCount(channelKey), "First page videos must be preserved")
    }

    @Test
    fun testReferenceCountedChannelRemoval() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val channelKey = "UC_SHARED_CHANNEL"
        val channelUrl = "https://youtube.com/@shared"

        val channel1 = AllowedChannel(
            id = 1,
            profileId = "child_a",
            channelId = channelKey,
            channelName = "Shared Channel",
            channelUrl = channelUrl,
            channelKey = channelKey
        )
        val channel2 = AllowedChannel(
            id = 2,
            profileId = "child_b",
            channelId = channelKey,
            channelName = "Shared Channel",
            channelUrl = channelUrl,
            channelKey = channelKey
        )

        channelDao.insertProfile(ChildProfile(id = "child_a", name = "Child A"))
        channelDao.insertProfile(ChildProfile(id = "child_b", name = "Child B"))
        channelDao.insertChannel(channel1)
        channelDao.insertChannel(channel2)

        val fakeSource = FakeChannelIndexSource(
            pages = mapOf(
                null to ChannelIndexPage(
                    channelKey = channelKey,
                    channelName = "Shared Channel",
                    videos = listOf(fakeVideo(channelKey, "v1", "Video 1", 1000)),
                    nextPageToken = null
                )
            )
        )

        val coordinator = ChannelIndexCoordinator(
            indexSource = fakeSource,
            videoLibraryDao = libraryDao,
            channelDao = channelDao,
            clock = { 1000L },
            delayMs = {}
        )

        coordinator.syncChannel(channelKey, channelUrl)
        assertEquals(1, libraryDao.getVideoCount(channelKey))
        assertNotNull(libraryDao.getIndexState(channelKey))

        // 1. Unapprove for Child A: Child B still has it -> do NOT delete data
        val deletedForA = coordinator.unapproveChannel("child_a", channel1)
        assertFalse(deletedForA, "Data should NOT be deleted while Child B still has channel approved")
        assertEquals(1, libraryDao.getVideoCount(channelKey))
        assertNotNull(libraryDao.getIndexState(channelKey))

        // 2. Unapprove for Child B: zero remaining references -> delete videos and index state
        val deletedForB = coordinator.unapproveChannel("child_b", channel2)
        assertTrue(deletedForB, "Data SHOULD be deleted when no child profiles use the channel")
        assertEquals(0, libraryDao.getVideoCount(channelKey))
        assertEquals(null, libraryDao.getIndexState(channelKey))
    }

    private fun fakeVideo(channelKey: String, id: String, title: String, publishedAt: Long): IndexableVideo {
        return IndexableVideo(
            videoId = id,
            videoUrl = "https://youtube.com/watch?v=$id",
            title = title,
            channelKey = channelKey,
            channelName = "Channel",
            channelUrl = "https://youtube.com/@channel",
            publishedAtEpochMs = publishedAt
        )
    }

    private class FakeChannelIndexSource(
        private val pages: Map<String?, ChannelIndexPage>
    ) : ChannelIndexSource {
        override suspend fun fetchChannelPage(
            channelKey: String,
            channelUrl: String,
            pageToken: String?
        ): ChannelIndexPage {
            return pages[pageToken] ?: ChannelIndexPage(
                channelKey = channelKey,
                channelName = "",
                videos = emptyList(),
                nextPageToken = null
            )
        }
    }
}
