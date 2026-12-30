package com.osratube.data.repository

import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.extractor.PlatformIoException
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
    fun threeConsecutiveNetworkFailuresOpenCircuit() = runBlocking {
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
                throw PlatformIoException("network down")
            }
        }
        val engine = engine(failingSource, store, clock = { now }, pagesPerRound = 1)

        val result = engine.runRound()
        assertNotNull(result.circuitOpenUntil)
        assertEquals(now + 60 * 60 * 1000L, result.circuitOpenUntil)
        assertEquals(3, calls, "Circuit opens after 3 consecutive network failures and stops the round")
        val state = store.states.getValue("UC_A")
        assertEquals(1, state.consecutiveFailures)
        assertTrue(state.nextAttemptAt > now)
        assertFalse(state.isComplete)
    }

    @Test
    fun extractionErrorsDoNotOpenCircuitButBackOffChannel() = runBlocking {
        val store = FakeStore("UC_A", "UC_B", "UC_C")
        val now = 5_000L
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
                throw IllegalStateException("channel not available")
            }
        }
        val engine = engine(failingSource, store, clock = { now }, pagesPerRound = 1)

        val result = engine.runRound()

        assertNull(result.circuitOpenUntil)
        assertTrue(result.systemicSlowdown)
        assertEquals(3, result.failedChannels)
        assertEquals(0, result.succeededChannels)
        assertEquals(0L, store.roundState.circuitOpenUntil)
        for (key in listOf("UC_A", "UC_B", "UC_C")) {
            val state = store.states.getValue(key)
            assertEquals(ChannelIndexStatus.FAILED, state.status)
            assertEquals(1, state.consecutiveFailures)
            assertTrue(state.nextAttemptAt > now)
        }
    }

    @Test
    fun threeFailuresWithOneSuccessDoesNotTriggerSystemicSlowdown() = runBlocking {
        val store = FakeStore("UC_A", "UC_B", "UC_C", "UC_D")
        val now = 5_000L
        val mixedSource = object : ChannelIndexSource {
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
                if (channelKey == "UC_D") {
                    return ChannelIndexPage(
                        channelKey = channelKey,
                        channelName = "Healthy",
                        videos = listOf(
                            IndexableVideo(
                                videoId = "v_healthy",
                                videoUrl = "https://youtube.com/watch?v=v_healthy",
                                title = "Healthy",
                                channelKey = channelKey,
                                channelName = "Healthy",
                                channelUrl = channelUrl
                            )
                        ),
                        nextPageToken = null
                    )
                }
                throw IllegalStateException("channel not available")
            }
        }
        val engine = engine(mixedSource, store, clock = { now }, pagesPerRound = 1)

        val result = engine.runRound()

        assertNull(result.circuitOpenUntil)
        assertFalse(result.systemicSlowdown)
        assertEquals(3, result.failedChannels)
        assertEquals(1, result.succeededChannels)
        assertEquals(0L, store.roundState.circuitOpenUntil)
    }

    @Test
    fun manualBypassIgnoresCircuitAndTargetBackoffWithCooldown() = runBlocking {
        ManualBypassGate.resetForTest()
        val now = 100_000L
        val store = FakeStore("UC_A")
        val openUntil = now + 3_600_000L
        store.roundState = IndexRoundState(
            circuitOpenUntil = openUntil,
            updatedAt = now
        )
        store.states["UC_A"] = ChannelIndexState(
            channelKey = "UC_A",
            channelId = "UC_A",
            channelUrl = "https://youtube.com/@uc_a",
            channelName = "A",
            nextAttemptAt = now + 600_000L
        )
        var calls = 0
        val source = object : ChannelIndexSource {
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
                return ChannelIndexPage(
                    channelKey = channelKey,
                    channelName = "A",
                    videos = listOf(
                        IndexableVideo(
                            videoId = "v1",
                            videoUrl = "https://youtube.com/watch?v=v1",
                            title = "One",
                            channelKey = channelKey,
                            channelName = "A",
                            channelUrl = channelUrl
                        )
                    ),
                    nextPageToken = null
                )
            }
        }
        val engine = engine(source, store, clock = { now })

        val first = engine.runRound(bypassCircuit = true, targetChannelKey = "UC_A")

        assertEquals(1, calls)
        assertEquals(1, store.videoCount("UC_A"))
        assertEquals(openUntil, first.circuitOpenUntil)
        assertEquals(openUntil, store.roundState.circuitOpenUntil)
        assertEquals(now + 2 * 60 * 1000L, first.manualBypassCooldownUntil)

        val second = engine.runRound(bypassCircuit = true, targetChannelKey = "UC_A")
        assertEquals(1, calls, "Manual bypass must be blocked during cooldown")
        assertNotNull(second.manualBypassCooldownUntil)
        assertTrue(second.processedChannels == 0)
    }

    @Test
    fun rateLimitDuringManualBypassReopensCircuit() = runBlocking {
        ManualBypassGate.resetForTest()
        val now = 100_000L
        val store = FakeStore("UC_A")
        val oldOpenUntil = now + 600_000L
        store.roundState = IndexRoundState(
            circuitOpenUntil = oldOpenUntil,
            updatedAt = now
        )
        val source = object : ChannelIndexSource {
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
                throw RateLimitException("HTTP 429")
            }
        }
        val engine = engine(source, store, clock = { now })

        val result = engine.runRound(bypassCircuit = true)

        assertEquals(now + 60 * 60 * 1000L, result.circuitOpenUntil)
        assertEquals(now + 60 * 60 * 1000L, store.roundState.circuitOpenUntil)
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

    @Test
    fun fakeStoreAdoptionConflictPreservesResolvedStateAndMergesVideos() = runBlocking {
        val oldKey = "UC_TEMP"
        val newKey = "UC_REAL"
        val store = FakeStore(oldKey)
        store.states[oldKey] = ChannelIndexState(
            channelKey = oldKey,
            channelId = oldKey,
            channelUrl = "https://youtube.com/@temp",
            channelName = "Temp",
            status = ChannelIndexStatus.COMPLETED,
            indexedVideosCount = 2,
            totalVideosEstimate = 10,
            lastSyncedAt = 100L,
            indexVersion = 2,
            newestVideoId = "old_video",
            newestVideoPublishedAt = 50L,
            lastSuccessfulSyncAt = 120L,
            isComplete = true,
            updatedAt = 500L
        )
        store.states[newKey] = ChannelIndexState(
            channelKey = newKey,
            channelId = newKey,
            channelUrl = "https://youtube.com/@real",
            channelName = "Real",
            status = ChannelIndexStatus.RUNNING,
            indexedVideosCount = 1,
            totalVideosEstimate = 20,
            lastSyncedAt = 80L,
            nextPageToken = "page_2",
            isPartial = true,
            lastUploadCheckAt = 70L,
            updatedAt = 400L
        )
        store.seedVideo(oldKey, video("old_video", publishedAt = 100L))
        store.seedVideo(oldKey, video("dup_video", publishedAt = 200L))
        store.seedVideo(newKey, video("new_video", publishedAt = 300L))
        store.seedVideo(
            newKey,
            video("dup_video", publishedAt = 400L).copy(title = "New Dup")
        )

        store.adoptResolvedChannel(
            oldKey = oldKey,
            newKey = newKey,
            channelId = newKey,
            channelName = "Real Updated",
            avatarUrl = "https://avatar/real.png"
        )

        assertNull(store.states[oldKey])
        assertEquals(0, store.videoCount(oldKey))
        assertEquals(3, store.videoCount(newKey))
        assertEquals("New Dup", store.getVideo(newKey, "dup_video")?.title)
        assertNotNull(store.getVideo(newKey, "old_video"))
        assertNotNull(store.getVideo(newKey, "new_video"))
        val merged = store.states.getValue(newKey)
        assertEquals(newKey, merged.channelKey)
        assertEquals(newKey, merged.channelId)
        assertEquals(ChannelIndexStatus.RUNNING, merged.status)
        assertEquals("page_2", merged.nextPageToken)
        assertEquals(3, merged.indexedVideosCount)
        assertEquals(20, merged.totalVideosEstimate)
        assertEquals(100L, merged.lastSyncedAt)
        assertEquals(120L, merged.lastSuccessfulSyncAt)
        assertEquals(70L, merged.lastUploadCheckAt)
        assertEquals("old_video", merged.newestVideoId)
        assertEquals(500L, merged.updatedAt)
        assertEquals(newKey, store.getAllowedChannels().single().channelKey)
    }

    @Test
    fun engineAdoptionMovesTemporaryKeyIntoResolvedKey() = runBlocking {
        val oldKey = "UC_TEMP_ENGINE"
        val newKey = "UC_REAL_ENGINE"
        val store = FakeStore(oldKey)
        store.states[oldKey] = ChannelIndexState(
            channelKey = oldKey,
            channelId = oldKey,
            channelUrl = "https://youtube.com/@temp_engine",
            channelName = "Temp",
            indexedVideosCount = 0
        )
        store.seedVideo(oldKey, video("old_video", publishedAt = 10L))
        val source = FakeSource(
            pages = mapOf(
                null to ChannelIndexPage(
                    channelKey = newKey,
                    channelName = "Resolved",
                    avatarUrl = "https://avatar/resolved.png",
                    videos = listOf(video("page_video", publishedAt = 20L)),
                    nextPageToken = null
                )
            )
        )

        val result = engine(source, store).runRound()

        assertNull(result.circuitOpenUntil)
        assertNull(store.states[oldKey])
        assertEquals(0, store.videoCount(oldKey))
        assertEquals(2, store.videoCount(newKey))
        assertNotNull(store.getVideo(newKey, "old_video"))
        assertNotNull(store.getVideo(newKey, "page_video"))
        val state = store.states.getValue(newKey)
        assertEquals(ChannelIndexStatus.COMPLETED, state.status)
        assertEquals(2, state.indexedVideosCount)
        assertEquals(newKey, store.getAllowedChannels().single().channelKey)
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
        private var channels = channelKeys.mapIndexed { index, key ->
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
                // Videos: move old rows, keeping the resolved row when the PK conflicts.
                val oldDeleted = deletedByChannel.remove(oldKey).orEmpty()
                val targetDeleted = deletedByChannel.getOrPut(resolved) { mutableSetOf() }
                videosByChannel.remove(oldKey)?.let { videoMap ->
                    val target = videosByChannel.getOrPut(resolved) { linkedMapOf() }
                    videoMap.forEach { (id, video) ->
                        val hadResolved = target.containsKey(id)
                        if (!hadResolved) {
                            target[id] = video
                            if (id in oldDeleted) {
                                targetDeleted.add(id)
                            }
                        } else if (id !in oldDeleted) {
                            targetDeleted.remove(id)
                        }
                    }
                }

                // State: merge progress into an existing resolved state without losing it.
                val oldState = states.remove(oldKey)
                if (oldState != null) {
                    val existing = states[resolved]
                    states[resolved] = if (existing == null) {
                        oldState.copy(
                            channelKey = resolved,
                            channelId = when {
                                oldState.channelId.isBlank() || oldState.channelId == oldKey ->
                                    channelId.ifBlank { resolved }
                                else -> oldState.channelId
                            },
                            indexedVideosCount = videoCount(resolved)
                        )
                    } else {
                        val actualCount = videoCount(resolved)
                        existing.copy(
                            channelKey = resolved,
                            channelId = when {
                                existing.channelId.isBlank() || existing.channelId == oldKey ->
                                    channelId.ifBlank { resolved }
                                else -> existing.channelId
                            },
                            indexedVideosCount = if (actualCount > 0) {
                                actualCount
                            } else {
                                maxOf(existing.indexedVideosCount, oldState.indexedVideosCount)
                            },
                            totalVideosEstimate = maxOf(
                                existing.totalVideosEstimate,
                                oldState.totalVideosEstimate
                            ),
                            lastSyncedAt = maxOf(existing.lastSyncedAt, oldState.lastSyncedAt),
                            indexVersion = maxOf(existing.indexVersion, oldState.indexVersion),
                            newestVideoId = existing.newestVideoId ?: oldState.newestVideoId,
                            newestVideoPublishedAt = maxOf(
                                existing.newestVideoPublishedAt,
                                oldState.newestVideoPublishedAt
                            ),
                            lastSuccessfulSyncAt = maxOf(
                                existing.lastSuccessfulSyncAt,
                                oldState.lastSuccessfulSyncAt
                            ),
                            lastUploadCheckAt = maxOf(
                                existing.lastUploadCheckAt,
                                oldState.lastUploadCheckAt
                            ),
                            updatedAt = maxOf(existing.updatedAt, oldState.updatedAt)
                        )
                    }
                }

                // Allowed channels: migrate old references and dedupe per profile.
                val migrated = channels.map { channel ->
                    if (channel.channelKey == oldKey || channel.channelId == oldKey) {
                        channel.copy(
                            channelKey = resolved,
                            channelId = when {
                                channel.channelId.isBlank() || channel.channelId == oldKey ->
                                    resolved
                                else -> channel.channelId
                            },
                            channelName = if (channel.thumbnailUrl.isBlank() && channelName.isNotBlank()) {
                                channelName
                            } else {
                                channel.channelName
                            },
                            thumbnailUrl = if (channel.thumbnailUrl.isBlank() && avatarUrl.isNotBlank()) {
                                avatarUrl
                            } else {
                                channel.thumbnailUrl
                            }
                        )
                    } else {
                        channel
                    }
                }
                channels = migrated.distinctBy { it.profileId to it.channelKey }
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
