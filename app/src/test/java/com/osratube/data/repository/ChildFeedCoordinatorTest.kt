package com.osratube.data.repository

import com.osratube.data.entity.ChannelVideo
import com.osratube.extractor.ChannelVideoSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChildFeedCoordinatorTest {

    @Test
    fun firstChannelAppearsBeforeSlowSecondChannel() = runBlocking {
        val firstVideo = video("a1", "UC_A", 1_000)
        val secondVideo = video("b1", "UC_B", 2_000)
        val slowGate = CompletableDeferred<Unit>()
        val store = FakeFeedStore(
            channels = listOf(
                channel("UC_A", "A", cachedVideoCount = 0),
                channel("UC_B", "B", cachedVideoCount = 0)
            ),
            onRefresh = { channelKey ->
                when (channelKey) {
                    "UC_A" -> firstVideo
                    else -> {
                        slowGate.await()
                        secondVideo
                    }
                }
            }
        )
        val coordinator = ChildFeedSyncCoordinator(store)
        val firstSeen = CompletableDeferred<List<ChannelVideo>>()

        val collectJob = launch {
            store.observeFeed(PROFILE_ID).collect { feed ->
                if (feed.any { it.channelKey == "UC_A" } && !firstSeen.isCompleted) {
                    firstSeen.complete(feed)
                }
            }
        }

        val startedAt = System.nanoTime()
        val syncJob = async { coordinator.sync(PROFILE_ID) }

        val snapshot = try {
            withTimeout(3_000) { firstSeen.await() }
        } finally {
            slowGate.complete(Unit)
        }

        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
        assertTrue("first channel took ${elapsedMs}ms", elapsedMs < 3_000)
        assertTrue(snapshot.any { it.channelKey == "UC_A" })
        assertFalse(snapshot.any { it.channelKey == "UC_B" })

        val summary = syncJob.await()
        assertEquals(2, summary.refreshed)
        collectJob.cancel()
    }

    @Test
    fun freshSecondVisitDoesNotRequestChannels() = runBlocking {
        val now = 10_000_000L
        val cachedVideo = video("a1", "UC_A", 1_000)
        val store = FakeFeedStore(
            channels = listOf(
                channel(
                    channelKey = "UC_A",
                    name = "A",
                    cachedVideoCount = 1,
                    lastFetchedAt = now
                )
            ),
            initialFeed = listOf(cachedVideo),
            onRefresh = { error("fresh channel must not be refreshed") }
        )
        val coordinator = ChildFeedSyncCoordinator(store, clock = { now })

        val summary = coordinator.sync(PROFILE_ID)

        assertEquals(0, store.refreshCount)
        assertEquals(0, summary.attempted)
        assertEquals(1, summary.skippedFresh)
    }

    private class FakeFeedStore(
        private val channels: List<FeedChannel>,
        private val initialFeed: List<ChannelVideo> = emptyList(),
        private val onRefresh: suspend (String) -> ChannelVideo
    ) : ChildFeedStore {

        private val feed = MutableStateFlow(initialFeed)
        var refreshCount = 0
            private set

        override suspend fun backfillChannelKeys(profileId: String) = Unit

        override suspend fun getChannels(profileId: String): List<FeedChannel> = channels

        override fun observeFeed(profileId: String): Flow<List<ChannelVideo>> = feed

        override suspend fun refreshChannel(channel: FeedChannel): ChannelVideoSource? {
            refreshCount++
            val video = onRefresh(channel.channelKey)
            feed.value = feed.value + video
            return null
        }

        override suspend fun loadMore(
            channel: FeedChannel,
            source: ChannelVideoSource
        ): ChannelVideoSource? = null
    }

    private companion object {
        const val PROFILE_ID = "profile"

        fun channel(
            channelKey: String,
            name: String,
            cachedVideoCount: Long,
            lastFetchedAt: Long = 0
        ): FeedChannel {
            return FeedChannel(
                channelKey = channelKey,
                channelUrl = "https://www.youtube.com/channel/$channelKey",
                channelName = name,
                avatarUrl = "",
                lastFetchedAt = lastFetchedAt,
                nextAttemptAt = 0,
                cachedVideoCount = cachedVideoCount
            )
        }

        fun video(videoId: String, channelKey: String, publishedAt: Long): ChannelVideo {
            return ChannelVideo(
                channelKey = channelKey,
                videoId = videoId,
                videoUrl = "https://www.youtube.com/watch?v=$videoId",
                title = videoId,
                channelName = channelKey,
                channelUrl = "https://www.youtube.com/channel/$channelKey",
                publishedAtEpochMs = publishedAt,
                cachedAt = publishedAt
            )
        }
    }
}
