package com.osratube.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncLog
import com.osratube.data.entity.ChannelSyncState
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.AppDatabaseConstructor
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class RoomChannelIndexStoreAdoptionTest {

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

    private fun store(): RoomChannelIndexStore = RoomChannelIndexStore(
        videoLibraryDao = database.videoLibraryDao(),
        channelDao = database.channelDao(),
        roundStateDao = database.indexRoundStateDao()
    )

    private fun video(
        channelKey: String,
        videoId: String,
        title: String,
        normalizedTitle: String,
        publishedAtEpochMs: Long,
        viewCount: Long = 0,
        thumbnailUrl: String = "",
        cachedAt: Long = 100L,
        deletedAt: Long? = null
    ) = ChannelVideo(
        channelKey = channelKey,
        videoId = videoId,
        videoUrl = "https://youtube.com/watch?v=$videoId",
        title = title,
        channelName = "Channel $channelKey",
        channelUrl = "https://youtube.com/@$channelKey",
        thumbnailUrl = thumbnailUrl,
        publishedAtEpochMs = publishedAtEpochMs,
        viewCount = viewCount,
        cachedAt = cachedAt,
        normalizedTitle = normalizedTitle,
        deletedAt = deletedAt
    )

    @Test
    fun adoptMergesConflictsAcrossAllTablesAndIsIdempotent() = runBlocking {
        val oldKey = "https://youtube.com/@temp_channel"
        val newKey = "UC_REAL_CHANNEL"
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        channelDao.insertChannel(
            AllowedChannel(
                profileId = "p1",
                channelId = oldKey,
                channelName = "Old Name",
                channelUrl = "https://youtube.com/@temp_channel",
                thumbnailUrl = "",
                videoCount = 2,
                channelKey = oldKey
            )
        )
        channelDao.insertChannel(
            AllowedChannel(
                profileId = "p1",
                channelId = newKey,
                channelName = "Real Name",
                channelUrl = "https://youtube.com/@real_channel",
                thumbnailUrl = "https://avatar/real.png",
                videoCount = 1,
                channelKey = newKey
            )
        )
        channelDao.insertChannel(
            AllowedChannel(
                profileId = "p2",
                channelId = oldKey,
                channelName = "P2 Old Name",
                channelUrl = "https://youtube.com/@temp_channel",
                thumbnailUrl = "",
                videoCount = 4,
                channelKey = oldKey
            )
        )

        libraryDao.upsertVideosWithFts(
            listOf(
                video(
                    channelKey = oldKey,
                    videoId = "old_only",
                    title = "Old only",
                    normalizedTitle = "uniqueoldtokens",
                    publishedAtEpochMs = 100L
                ),
                video(
                    channelKey = oldKey,
                    videoId = "v_conflict",
                    title = "Old Title",
                    normalizedTitle = "old conflicttokens",
                    publishedAtEpochMs = 200L,
                    viewCount = 5L,
                    thumbnailUrl = "https://thumb/old.png",
                    cachedAt = 20L
                )
            )
        )
        libraryDao.upsertVideosWithFts(
            listOf(
                video(
                    channelKey = newKey,
                    videoId = "v_conflict",
                    title = "New Title",
                    normalizedTitle = "new conflicttokens",
                    publishedAtEpochMs = 150L,
                    viewCount = 10L,
                    thumbnailUrl = "",
                    cachedAt = 30L
                ),
                video(
                    channelKey = newKey,
                    videoId = "new_only",
                    title = "New only",
                    normalizedTitle = "uniquenewtokens",
                    publishedAtEpochMs = 80L
                )
            )
        )

        libraryDao.upsertIndexState(
            ChannelIndexState(
                channelKey = oldKey,
                channelId = oldKey,
                channelUrl = "https://youtube.com/@temp_channel",
                channelName = "Old Name",
                avatarUrl = "",
                status = ChannelIndexStatus.COMPLETED,
                indexedVideosCount = 2,
                totalVideosEstimate = 10,
                lastSyncedAt = 100L,
                indexVersion = 2,
                newestVideoId = "old_only",
                newestVideoPublishedAt = 50L,
                lastError = "old error",
                lastSuccessfulSyncAt = 120L,
                isComplete = true,
                isPartial = false,
                consecutiveFailures = 1,
                nextAttemptAt = 30L,
                lastUploadCheckAt = 40L,
                updatedAt = 500L
            )
        )
        libraryDao.upsertIndexState(
            ChannelIndexState(
                channelKey = newKey,
                channelId = newKey,
                channelUrl = "https://youtube.com/@real_channel",
                channelName = "Real Name",
                avatarUrl = "https://avatar/real.png",
                status = ChannelIndexStatus.RUNNING,
                indexedVideosCount = 1,
                totalVideosEstimate = 20,
                lastSyncedAt = 80L,
                indexVersion = 1,
                nextPageToken = "page_2",
                newestVideoId = null,
                newestVideoPublishedAt = 10L,
                lastError = null,
                lastSuccessfulSyncAt = 60L,
                isComplete = false,
                isPartial = true,
                consecutiveFailures = 0,
                nextAttemptAt = 0L,
                lastUploadCheckAt = 70L,
                updatedAt = 400L
            )
        )

        libraryDao.upsertSyncState(
            ChannelSyncState(
                channelKey = oldKey,
                channelUrl = "https://youtube.com/@temp_channel",
                channelName = "Old Sync",
                avatarUrl = "https://avatar/old.png",
                lastFetchedAt = 100L,
                nextAttemptAt = 20L,
                consecutiveFailures = 2,
                lastError = "old sync error",
                updatedAt = 200L
            )
        )
        libraryDao.upsertSyncState(
            ChannelSyncState(
                channelKey = newKey,
                channelUrl = "https://youtube.com/@real_channel",
                channelName = "New Sync",
                avatarUrl = "",
                lastFetchedAt = 50L,
                nextAttemptAt = 0L,
                consecutiveFailures = 0,
                lastError = null,
                updatedAt = 300L
            )
        )
        libraryDao.insertSyncLog(
            ChannelSyncLog(channelKey = oldKey, mode = "ADD", startedAt = 10L)
        )
        libraryDao.insertSyncLog(
            ChannelSyncLog(channelKey = newKey, mode = "SYNC", startedAt = 20L)
        )

        store().adoptResolvedChannel(
            oldKey = oldKey,
            newKey = newKey,
            channelId = newKey,
            channelName = "Resolved Name",
            avatarUrl = "https://avatar/resolved.png"
        )

        // allowed_channels: one row per profile, old references removed.
        val p1Channels = channelDao.getChannelsForProfile("p1").first()
        val p2Channels = channelDao.getChannelsForProfile("p2").first()
        assertEquals(1, p1Channels.size)
        assertEquals(newKey, p1Channels.single().channelKey)
        assertEquals("Real Name", p1Channels.single().channelName)
        assertEquals("https://avatar/real.png", p1Channels.single().thumbnailUrl)
        assertEquals(1, p2Channels.size)
        assertEquals(newKey, p2Channels.single().channelKey)
        assertEquals("Resolved Name", p2Channels.single().channelName)
        assertEquals("https://avatar/resolved.png", p2Channels.single().thumbnailUrl)

        // channel_videos: all rows moved; PK conflict merged.
        assertTrue(libraryDao.getAllVideosForChannel(oldKey).isEmpty())
        val mergedVideos = libraryDao.getAllVideosForChannel(newKey)
        assertEquals(3, mergedVideos.size)
        assertEquals(setOf("old_only", "v_conflict", "new_only"), mergedVideos.map { it.videoId }.toSet())
        val conflict = libraryDao.getVideo(newKey, "v_conflict")
        assertNotNull(conflict)
        assertEquals("New Title", conflict.title)
        assertEquals("https://thumb/old.png", conflict.thumbnailUrl)
        assertEquals(200L, conflict.publishedAtEpochMs)
        assertEquals(10L, conflict.viewCount)
        assertEquals(30L, conflict.cachedAt)
        assertNull(conflict.deletedAt)
        assertEquals(3, libraryDao.getVideoCount(newKey))

        // FTS rebuilt for the resolved key and old prefixed entries removed.
        val oldFts = libraryDao.searchVideosFts("p1", "uniqueoldtokens", limit = 10)
        assertEquals(listOf("old_only"), oldFts.map { it.videoId })
        val newFts = libraryDao.searchVideosFts("p1", "uniquenewtokens", limit = 10)
        assertEquals(listOf("new_only"), newFts.map { it.videoId })

        // channel_index_state: merged into newKey, old removed.
        assertNull(libraryDao.getIndexState(oldKey))
        val mergedState = libraryDao.getIndexState(newKey)
        assertNotNull(mergedState)
        assertEquals(ChannelIndexStatus.RUNNING, mergedState.status)
        assertEquals("page_2", mergedState.nextPageToken)
        assertEquals(false, mergedState.isComplete)
        assertEquals(true, mergedState.isPartial)
        assertEquals(3, mergedState.indexedVideosCount)
        assertEquals(20, mergedState.totalVideosEstimate)
        assertEquals(100L, mergedState.lastSyncedAt)
        assertEquals(120L, mergedState.lastSuccessfulSyncAt)
        assertEquals(70L, mergedState.lastUploadCheckAt)
        assertEquals("old_only", mergedState.newestVideoId)
        assertEquals(500L, mergedState.updatedAt)

        // channel_sync_state: merged into newKey, old removed.
        assertNull(libraryDao.getSyncState(oldKey))
        val mergedSync = libraryDao.getSyncState(newKey)
        assertNotNull(mergedSync)
        assertEquals(100L, mergedSync.lastFetchedAt)
        assertEquals(20L, mergedSync.nextAttemptAt)
        assertEquals(2, mergedSync.consecutiveFailures)
        assertEquals("old sync error", mergedSync.lastError)
        assertEquals("https://avatar/old.png", mergedSync.avatarUrl)
        assertEquals(300L, mergedSync.updatedAt)

        // sync_log: history moved to newKey.
        assertTrue(libraryDao.getRecentSyncLogs(oldKey, limit = 10).isEmpty())
        assertEquals(2, libraryDao.getRecentSyncLogs(newKey, limit = 10).size)

        // Idempotent second call.
        store().adoptResolvedChannel(
            oldKey = oldKey,
            newKey = newKey,
            channelId = newKey,
            channelName = "Resolved Name",
            avatarUrl = "https://avatar/resolved.png"
        )
        assertEquals(1, channelDao.getChannelsForProfile("p1").first().size)
        assertEquals(1, channelDao.getChannelsForProfile("p2").first().size)
        assertEquals(3, libraryDao.getAllVideosForChannel(newKey).size)
        assertEquals(mergedState, libraryDao.getIndexState(newKey))
        assertEquals(mergedSync, libraryDao.getSyncState(newKey))
        assertEquals(2, libraryDao.getRecentSyncLogs(newKey, limit = 10).size)
        assertEquals(listOf("old_only"), libraryDao.searchVideosFts("p1", "uniqueoldtokens", limit = 10).map { it.videoId })
    }

    @Test
    fun adoptMovesOldOnlyRowsToResolvedKey() = runBlocking {
        val oldKey = "TEMP_OLD"
        val newKey = "UC_NEW"
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        channelDao.insertChannel(
            AllowedChannel(
                profileId = "p1",
                channelId = oldKey,
                channelName = "Old",
                channelUrl = "https://youtube.com/@old",
                channelKey = oldKey
            )
        )
        libraryDao.upsertVideosWithFts(
            listOf(
                video(
                    channelKey = oldKey,
                    videoId = "v1",
                    title = "One",
                    normalizedTitle = "onlyoldtoken",
                    publishedAtEpochMs = 10L
                )
            )
        )
        libraryDao.upsertIndexState(
            ChannelIndexState(
                channelKey = oldKey,
                channelId = oldKey,
                channelUrl = "https://youtube.com/@old",
                channelName = "Old",
                status = ChannelIndexStatus.COMPLETED,
                indexedVideosCount = 1,
                isComplete = true,
                updatedAt = 10L
            )
        )
        libraryDao.upsertSyncState(
            ChannelSyncState(
                channelKey = oldKey,
                channelUrl = "https://youtube.com/@old",
                channelName = "Old"
            )
        )
        libraryDao.insertSyncLog(ChannelSyncLog(channelKey = oldKey, mode = "INITIAL"))

        store().adoptResolvedChannel(
            oldKey = oldKey,
            newKey = newKey,
            channelId = newKey,
            channelName = "New",
            avatarUrl = "https://avatar/new.png"
        )

        val channels = channelDao.getChannelsForProfile("p1").first()
        assertEquals(1, channels.size)
        assertEquals(newKey, channels.single().channelKey)
        assertEquals(newKey, channels.single().channelId)
        assertTrue(libraryDao.getAllVideosForChannel(oldKey).isEmpty())
        assertEquals(listOf("v1"), libraryDao.getAllVideosForChannel(newKey).map { it.videoId })
        assertNotNull(libraryDao.getIndexState(newKey))
        assertNull(libraryDao.getIndexState(oldKey))
        assertEquals(newKey, libraryDao.getIndexState(newKey)?.channelKey)
        assertNotNull(libraryDao.getSyncState(newKey))
        assertNull(libraryDao.getSyncState(oldKey))
        assertEquals(1, libraryDao.getRecentSyncLogs(newKey, limit = 10).size)
        assertEquals(
            listOf("v1"),
            libraryDao.searchVideosFts("p1", "onlyoldtoken", limit = 10).map { it.videoId }
        )
    }

    @Test
    fun adoptSameKeyKeepsExistingStateAndVideos() = runBlocking {
        val key = "UC_SAME"
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        channelDao.insertChannel(
            AllowedChannel(
                profileId = "p1",
                channelId = key,
                channelName = "Same",
                channelUrl = "https://youtube.com/@same",
                channelKey = key
            )
        )
        libraryDao.upsertVideosWithFts(
            listOf(
                video(
                    channelKey = key,
                    videoId = "v1",
                    title = "One",
                    normalizedTitle = "sametoken",
                    publishedAtEpochMs = 10L
                )
            )
        )
        libraryDao.upsertIndexState(
            ChannelIndexState(
                channelKey = key,
                channelId = key,
                channelUrl = "https://youtube.com/@same",
                channelName = "Same",
                status = ChannelIndexStatus.COMPLETED,
                indexedVideosCount = 1,
                isComplete = true,
                updatedAt = 10L
            )
        )

        store().adoptResolvedChannel(
            oldKey = key,
            newKey = key,
            channelId = key,
            channelName = "Same Updated",
            avatarUrl = "https://avatar/same.png"
        )

        assertEquals(1, libraryDao.getAllVideosForChannel(key).size)
        val state = libraryDao.getIndexState(key)
        assertNotNull(state)
        assertEquals(1, state.indexedVideosCount)
        assertTrue(state.isComplete)
        assertEquals(1, channelDao.getChannelsForProfile("p1").first().size)
        assertEquals(
            "Same Updated",
            channelDao.getChannelsForProfile("p1").first().single().channelName
        )
        assertEquals(
            "https://avatar/same.png",
            channelDao.getChannelsForProfile("p1").first().single().thumbnailUrl
        )
    }
}
