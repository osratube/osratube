package com.osratube.data.repository

import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.extractor.RateLimitException
import com.osratube.core.extractor.StalePageTokenException
import com.osratube.core.model.ChannelIndexPage
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.core.model.IndexableVideo
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncLog
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.IndexRoundState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class ChannelIndexEngineTest {

    private val channelKey = "UC_TEST_CHANNEL"
    private val channelUrl = "https://youtube.com/@test"

    private fun video(id: String, publishedAt: Long = 1000L): IndexableVideo = IndexableVideo(
        videoId = id,
        videoUrl = "https://youtube.com/watch?v=$id",
        title = "Video $id",
        channelKey = channelKey,
        channelName = "Test Channel",
        channelUrl = channelUrl,
        publishedAtEpochMs = publishedAt
    )

    private fun page(
        videos: List<IndexableVideo>,
        next: String? = null
    ) = ChannelIndexPage(
        channelKey = channelKey,
        channelName = "Test Channel",
        videos = videos,
        nextPageToken = next
    )

    private fun engine(
        source: ChannelIndexSource,
        store: FakeStore,
        now: Long = 10_000L,
        isPlaying: () -> Boolean = { false },
        safetyMax: Int = 10_000,
        pagesPerRound: Int = 3,
        clock: () -> Long = { now }
    ) = ChannelIndexEngine(
        source = source,
        store = store,
        clock = clock,
        delayMs = {},
        isPlaying = isPlaying,
        random = Random(1),
        safetyMaxVideosPerChannel = safetyMax,
        pagesPerChannelPerRound = pagesPerRound,
        channelRoundBudgetMs = Long.MAX_VALUE
    )

    @Test
    fun resumeFromPersistedTokenIsPrimaryPath() = runBlocking {
        val store = FakeStore(channelKey)
        store.states[channelKey] = ChannelIndexState(
            channelKey = channelKey,
            channelId = channelKey,
            channelUrl = channelUrl,
            channelName = "Test Channel",
            nextPageToken = "persisted_page_2"
        )
        val source = FakeSource(
            pages = mapOf(
                null to page(listOf(video("p1"))),
                "persisted_page_2" to page(listOf(video("p2")), next = null)
            )
        )

        val result = engine(source, store).runRound()

        assertEquals<List<String?>>(listOf("persisted_page_2"), source.requests)
        assertTrue(result.circuitOpenUntil == null)
        val state = store.states.getValue(channelKey)
        assertEquals(1, state.indexedVideosCount)
        assertTrue(state.isComplete)
        assertEquals("p2", state.newestVideoId)
        assertEquals(1, store.videoCount(channelKey))
    }

    @Test
    fun staleTokenRestartsFromPageOneAndSkipsExistingVideos() = runBlocking {
        val store = FakeStore(channelKey)
        store.seedVideo(channelKey, video("existing", publishedAt = 2000L))
        store.states[channelKey] = ChannelIndexState(
            channelKey = channelKey,
            channelId = channelKey,
            channelUrl = channelUrl,
            channelName = "Test Channel",
            nextPageToken = "expired_token",
            indexedVideosCount = 99 // intentionally stale; engine must rewrite with DB COUNT
        )
        val source = FakeSource(
            pages = mapOf(
                null to page(
                    listOf(
                        video("existing", publishedAt = 2000L),
                        video("new_video", publishedAt = 1000L)
                    ),
                    next = null
                )
            ),
            staleTokens = setOf("expired_token")
        )

        val result = engine(source, store).runRound()

        assertEquals(listOf("expired_token", null), source.requests)
        assertTrue(result.circuitOpenUntil == null)
        assertEquals(2, store.videoCount(channelKey))
        val state = store.states.getValue(channelKey)
        assertEquals(2, state.indexedVideosCount, "Count must be derived from DB count, not incremented")
        assertTrue(state.isComplete)
        assertFalse(state.isPartial)
        assertNull(state.nextPageToken)
    }

    @Test
    fun rateLimitOpensCircuitForOneHourAndStopsRound() = runBlocking {
        val store = FakeStore(channelKey)
        var now = 50_000L
        val source = FakeSource(
            pages = mapOf(
                null to page(listOf(video("v1"))),
                "page2" to page(listOf(video("v2")), next = null)
            )
        )
        var calls = 0
        val flakySource = object : ChannelIndexSource {
            override suspend fun fetchChannelPage(
                channelKey: String,
                channelUrl: String,
                pageToken: String?
            ): ChannelIndexPage = fetchIndexPage(channelKey, channelUrl, pageToken)

            override suspend fun fetchIndexPage(
                channelKey: String,
                channelUrl: String,
                pageToken: String?
            ): ChannelIndexPage {
                calls++
                if (calls == 1) throw RateLimitException("429", retryAfterMs = 1000L)
                return source.fetchIndexPage(channelKey, channelUrl, pageToken)
            }
        }
        val engine = engine(flakySource, store, clock = { now })

        val first = engine.runRound()
        assertNotNull(first.circuitOpenUntil)
        assertEquals(now + 60 * 60 * 1000L, first.circuitOpenUntil)
        assertEquals(1, calls)
        val roundState = store.roundState
        assertEquals(now + 60 * 60 * 1000L, roundState.circuitOpenUntil)

        val second = engine.runRound()
        assertEquals(1, calls, "Circuit must prevent any requests while open")
        assertEquals(now + 60 * 60 * 1000L, second.circuitOpenUntil)

        now += 60 * 60 * 1000L + 1
        val third = engine.runRound()
        assertEquals(2, calls)
        assertNull(third.circuitOpenUntil)
        assertEquals(1, store.videoCount(channelKey))
    }

    @Test
    fun threeConsecutiveFailuresOpenCircuit() = runBlocking {
        val store = FakeStore("UC_A", "UC_B", "UC_C", "UC_D")
        var now = 5_000L
        var calls = 0
        val failingSource = object : ChannelIndexSource {
            override suspend fun fetchChannelPage(
                channelKey: String,
                channelUrl: String,
                pageToken: String?
            ): ChannelIndexPage = fetchIndexPage(channelKey, channelUrl, pageToken)

            override suspend fun fetchIndexPage(
                channelKey: String,
                channelUrl: String,
                pageToken: String?
            ): ChannelIndexPage {
                calls++
                throw IllegalStateException("temporary failure")
            }
        }
        val engine = engine(failingSource, store, clock = { now }, pagesPerRound = 1)

        val result = engine.runRound()
        assertNotNull(result.circuitOpenUntil)
        assertEquals(now + 60 * 60 * 1000L, result.circuitOpenUntil)
        assertEquals(3, calls, "Circuit opens after 3 consecutive failures and stops the round")
        val state = store.states.getValue("UC_A")
        assertEquals(1, state.consecutiveFailures)
        assertTrue(state.nextAttemptAt > now)
        assertFalse(state.isComplete)
    }

    @Test
    fun safetyCapMarksPartialAndStopsFurtherPages() = runBlocking {
        val store = FakeStore(channelKey)
        val source = FakeSource(
            pages = mapOf(
                null to page(
                    listOf(
                        video("v1", 5000L),
                        video("v2", 4000L),
                        video("v3", 3000L),
                        video("v4", 2000L),
                        video("v5", 1000L)
                    ),
                    next = "should_not_be_requested"
                )
            )
        )

        val result = engine(source, store, safetyMax = 3).runRound()

        assertEquals<List<String?>>(listOf(null), source.requests)
        assertNull(result.circuitOpenUntil)
        val state = store.states.getValue(channelKey)
        assertEquals(3, state.indexedVideosCount, "Safety cap must be derived from DB count")
        assertTrue(state.isComplete)
        assertTrue(state.isPartial)
        assertNull(state.nextPageToken)
        assertEquals(3, store.videoCount(channelKey))
        assertEquals(ChannelIndexStatus.COMPLETED, state.status)
    }

    @Test
    fun playingVideoPausesRoundWithoutBlockingOrFetching() = runBlocking {
        val store = FakeStore(channelKey)
        val source = FakeSource(pages = mapOf(null to page(listOf(video("v1")))))
        val result = engine(source, store, isPlaying = { true }).runRound()
        assertTrue(result.paused)
        assertTrue(source.requests.isEmpty())
        assertEquals(0, store.videoCount(channelKey))
    }

    private class FakeSource(
        private val pages: Map<String?, ChannelIndexPage>,
        private val staleTokens: Set<String> = emptySet()
    ) : ChannelIndexSource {
        val requests = mutableListOf<String?>()

        override suspend fun fetchIndexPage(
            channelKey: String,
            channelUrl: String,
            pageToken: String?
        ): ChannelIndexPage {
            requests += pageToken
            if (pageToken != null && pageToken in staleTokens) {
                throw StalePageTokenException("Token expired")
            }
            return pages[pageToken] ?: throw IllegalStateException("No fake page for token=$pageToken")
        }

        override suspend fun fetchChannelPage(
            channelKey: String,
            channelUrl: String,
            pageToken: String?
        ): ChannelIndexPage = fetchIndexPage(channelKey, channelUrl, pageToken)
    }

    private class FakeStore(
        vararg channelKeys: String
    ) : ChannelIndexStore {
        val states = mutableMapOf<String, ChannelIndexState>()
        var roundState = IndexRoundState()
        private val videosByChannel = mutableMapOf<String, MutableMap<String, IndexableVideo>>()
        private val deletedByChannel = mutableMapOf<String, MutableSet<String>>()
        val logs = mutableListOf<ChannelSyncLog>()
        private val channels = channelKeys.mapIndexed { index, key ->
            AllowedChannel(
                id = (index + 1).toLong(),
                profileId = "child",
                channelId = key,
                channelName = "Channel $key",
                channelUrl = "https://youtube.com/@${key.lowercase()}",
                channelKey = key
            )
        }

        fun seedVideo(channelKey: String, video: IndexableVideo) {
            videosByChannel.getOrPut(channelKey) { linkedMapOf() }[video.videoId] = video
        }

        fun videoCount(channelKey: String): Int =
            videosByChannel[channelKey]?.keys?.count { it !in deletedByChannel[channelKey].orEmpty() } ?: 0

        override suspend fun getAllowedChannels(): List<AllowedChannel> = channels

        override suspend fun adoptResolvedChannel(
            oldKey: String,
            newKey: String,
            channelId: String,
            channelName: String,
            avatarUrl: String
        ) {
            val resolved = newKey.ifBlank { oldKey }
            if (oldKey.isNotBlank() && resolved != oldKey) {
                states[oldKey]?.let { oldState ->
                    if (states[resolved] == null) {
                        states[resolved] = oldState.copy(channelKey = resolved, channelId = channelId.ifBlank { resolved })
                    }
                    states.remove(oldKey)
                }
                videosByChannel.remove(oldKey)?.let { videoMap ->
                    val target = videosByChannel.getOrPut(resolved) { linkedMapOf() }
                    videoMap.forEach { (id, video) -> target.putIfAbsent(id, video) }
                }
            }
        }

        override suspend fun getIndexState(channelKey: String): ChannelIndexState? = states[channelKey]

        override suspend fun upsertIndexState(state: ChannelIndexState) {
            states[state.channelKey] = state
        }

        override suspend fun getRoundState(): IndexRoundState = roundState

        override suspend fun upsertRoundState(state: IndexRoundState) {
            roundState = state
        }

        override suspend fun upsertVideos(
            channelKey: String,
            videos: List<IndexableVideo>,
            cachedAt: Long,
            lastSeenAt: Long
        ): Int {
            val map = videosByChannel.getOrPut(channelKey) { linkedMapOf() }
            videos.forEach { video ->
                map[video.videoId] = video
                deletedByChannel[channelKey]?.remove(video.videoId)
            }
            return videoCount(channelKey)
        }

        override suspend fun trimVideosToLimit(channelKey: String, limit: Int): Int {
            val map = videosByChannel[channelKey] ?: return 0
            val keep = map.values
                .sortedByDescending { it.publishedAtEpochMs }
                .take(limit)
                .map { it.videoId }
                .toSet()
            val toRemove = map.keys - keep
            toRemove.forEach { map.remove(it) }
            return videoCount(channelKey)
        }

        override suspend fun getVideoCount(channelKey: String): Int = videoCount(channelKey)

        override suspend fun getVideo(channelKey: String, videoId: String): ChannelVideo? {
            val v = videosByChannel[channelKey]?.get(videoId) ?: return null
            return ChannelVideo(
                channelKey = channelKey,
                videoId = v.videoId,
                videoUrl = v.videoUrl,
                title = v.title,
                channelName = v.channelName,
                channelUrl = v.channelUrl,
                thumbnailUrl = v.thumbnailUrl,
                durationSeconds = v.durationSeconds,
                publishedAtEpochMs = v.publishedAtEpochMs,
                uploadDateText = v.uploadDateText,
                viewCount = v.viewCount,
                deletedAt = if (videoId in deletedByChannel[channelKey].orEmpty()) 1L else null
            )
        }

        override suspend fun getAllVideosForChannel(channelKey: String): List<ChannelVideo> {
            val result = mutableListOf<ChannelVideo>()
            videosByChannel[channelKey]?.keys?.forEach { id ->
                getVideo(channelKey, id)?.let { result.add(it) }
            }
            return result
        }

        override suspend fun markVideosSeen(channelKey: String, videoIds: List<String>, now: Long) = Unit

        override suspend fun recordMiss(channelKey: String, videoId: String, now: Long) = Unit

        override suspend fun softDeleteVideo(channelKey: String, videoId: String, now: Long) {
            deletedByChannel.getOrPut(channelKey) { mutableSetOf() }.add(videoId)
        }

        override suspend fun purgeExpiredDeletedVideos(cutoff: Long): Int = 0

        override suspend fun insertSyncLog(log: ChannelSyncLog) {
            logs += log
        }
    }
}
