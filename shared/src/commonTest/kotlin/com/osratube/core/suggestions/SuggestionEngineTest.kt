package com.osratube.core.suggestions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SuggestionEngineTest {

    private val engine = SuggestionEngine()
    private val now = 200L * SuggestionRequest.MILLIS_PER_DAY
    private val currentId = "current_video"
    private val currentChannel = "UC_CURRENT"
    private val currentTitle = "سلسلة الحروف الحلقة ٢"

    private fun candidate(
        id: String,
        channel: String,
        title: String,
        duration: Long = 120L,
        publishedAt: Long = -1L,
        cachedAt: Long = -1L,
        isShort: Boolean = false
    ): SuggestionCandidate {
        val resolvedPublished = if (publishedAt > 0L) {
            publishedAt
        } else {
            now - SuggestionRequest.MILLIS_PER_DAY
        }
        return SuggestionCandidate(
            videoId = id,
            channelKey = channel,
            channelUrl = "https://youtube.com/channel/$channel",
            title = title,
            durationSeconds = duration,
            publishedAtEpochMs = resolvedPublished,
            cachedAt = if (cachedAt > 0L) cachedAt else resolvedPublished,
            isShort = isShort
        )
    }

    private fun request(
        candidates: List<SuggestionCandidate>,
        allowed: Set<String> = candidates.map { it.channelKey }.toSet() + currentChannel,
        history: List<SuggestionHistoryItem> = emptyList(),
        session: Set<String> = emptySet(),
        title: String = currentTitle,
        currentDuration: Long = 120L,
        maxResults: Int = 10,
        dayEpoch: Long = 100L
    ) = SuggestionRequest(
        profileId = "child",
        currentVideoId = currentId,
        currentChannelKey = currentChannel,
        currentTitle = title,
        currentDurationSeconds = currentDuration,
        currentPublishedAtEpochMs = now - SuggestionRequest.MILLIS_PER_DAY,
        allowedChannelKeys = allowed,
        candidates = candidates,
        history = history,
        sessionPlayedVideoIds = session,
        nowMs = now,
        dayEpoch = dayEpoch,
        maxResults = maxResults
    )

    @Test
    fun sequelDetectionSupportsArabicDigitsAndSameChannel() {
        val next = candidate(
            id = "next",
            channel = currentChannel,
            title = "سلسلة الحروف الحلقة ٣",
            publishedAt = now - SuggestionRequest.MILLIS_PER_DAY / 2
        )
        val unrelated = candidate(
            id = "unrelated",
            channel = "UC_OTHER",
            title = "سيارات وسباقات",
            publishedAt = now - SuggestionRequest.MILLIS_PER_DAY
        )

        val result = engine.suggest(
            request(
                listOf(unrelated, next),
                allowed = setOf(currentChannel, "UC_OTHER")
            )
        )

        assertTrue(result.items.isNotEmpty())
        assertEquals("next", result.items.first().candidate.videoId)
        assertEquals(SuggestionCategory.NEXT_IN_SERIES, result.items.first().category)
    }

    @Test
    fun sequelDetectionSupportsLatinEpisodeNumbers() {
        val next = candidate(
            id = "ep5",
            channel = currentChannel,
            title = "Learning Letters Episode 5",
            publishedAt = now - SuggestionRequest.MILLIS_PER_DAY / 2
        )
        val result = engine.suggest(
            request(
                candidates = listOf(next),
                allowed = setOf(currentChannel),
                title = "Learning Letters Episode 4"
            )
        )
        assertEquals(List(1) { "ep5" }, result.items.map { it.candidate.videoId })
        assertEquals(SuggestionCategory.NEXT_IN_SERIES, result.items.first().category)
    }

    @Test
    fun textSimilarityRanksRelatedTitleOverUnrelated() {
        val related = candidate(
            id = "related",
            channel = "UC_SIMILAR",
            title = "تعلم الحروف العربية للاطفال",
            publishedAt = now - SuggestionRequest.MILLIS_PER_DAY
        )
        val unrelated = candidate(
            id = "unrelated",
            channel = "UC_OTHER",
            title = "سيارات وسباقات سريعة",
            publishedAt = now - SuggestionRequest.MILLIS_PER_DAY
        )
        val result = engine.suggest(
            request(
                candidates = listOf(unrelated, related),
                allowed = setOf(currentChannel, "UC_SIMILAR", "UC_OTHER"),
                title = "تعلم الحروف العربية"
            )
        )
        val relatedItem = result.items.firstOrNull { it.candidate.videoId == "related" }
        val unrelatedItem = result.items.firstOrNull { it.candidate.videoId == "unrelated" }
        assertNotNull(relatedItem)
        if (unrelatedItem != null) {
            assertTrue(relatedItem.score > unrelatedItem.score)
        }
        assertTrue(result.items.indexOfFirst { it.candidate.videoId == "related" } < result.items.size)
    }

    @Test
    fun channelAffinityUsesRecentHistoryWithDecay() {
        val recentChannel = candidate(
            id = "recent",
            channel = "UC_RECENT",
            title = "فيديو قديم",
            publishedAt = now - 100 * SuggestionRequest.MILLIS_PER_DAY
        )
        val oldChannel = candidate(
            id = "old",
            channel = "UC_OLD",
            title = "فيديو قديم",
            publishedAt = now - 100 * SuggestionRequest.MILLIS_PER_DAY
        )
        val history = listOf(
            SuggestionHistoryItem(
                videoId = "watched_recent",
                channelKey = "UC_RECENT",
                lastPositionMs = 10_000,
                durationSeconds = 100,
                lastWatchedAt = now - SuggestionRequest.MILLIS_PER_DAY
            ),
            SuggestionHistoryItem(
                videoId = "watched_old",
                channelKey = "UC_OLD",
                lastPositionMs = 10_000,
                durationSeconds = 100,
                lastWatchedAt = now - 60 * SuggestionRequest.MILLIS_PER_DAY
            )
        )
        val result = engine.suggest(
            request(
                candidates = listOf(oldChannel, recentChannel),
                allowed = setOf(currentChannel, "UC_RECENT", "UC_OLD"),
                history = history,
                title = "عنوان مختلف تماما"
            )
        )
        val recentScore = result.items.first { it.candidate.videoId == "recent" }.score
        val oldScore = result.items.first { it.candidate.videoId == "old" }.score
        assertTrue(recentScore > oldScore)
    }

    @Test
    fun recentlyFullyWatchedGetsPenaltyAndIsNotAutoplayBest() {
        val watched = candidate(
            id = "watched",
            channel = "UC_A",
            title = "نفس العنوان",
            duration = 120L
        )
        val fresh = candidate(
            id = "fresh",
            channel = "UC_B",
            title = "نفس العنوان",
            duration = 120L
        )
        val history = listOf(
            SuggestionHistoryItem(
                videoId = "watched",
                channelKey = "UC_A",
                lastPositionMs = 120_000L,
                durationSeconds = 120L,
                lastWatchedAt = now - SuggestionRequest.MILLIS_PER_DAY
            )
        )
        val result = engine.suggest(
            request(
                candidates = listOf(watched, fresh),
                allowed = setOf(currentChannel, "UC_A", "UC_B"),
                history = history,
                title = "عنوان مختلف"
            )
        )
        assertNotEquals("watched", result.bestForAutoplay?.candidate?.videoId)
        val watchedScore = result.items.first { it.candidate.videoId == "watched" }.score
        val freshScore = result.items.first { it.candidate.videoId == "fresh" }.score
        assertTrue(freshScore > watchedScore)
    }

    @Test
    fun mmrLimitsVideosPerChannelAndDeduplicates() {
        val candidates = buildList {
            for (i in 1..8) {
                add(candidate("a_$i", "UC_A", "تعلم الحروف", publishedAt = now - i * 1000L))
            }
            for (i in 1..4) {
                add(candidate("b_$i", "UC_B", "تعلم الحروف", publishedAt = now - i * 1000L))
            }
            for (i in 1..4) {
                add(candidate("c_$i", "UC_C", "تعلم الحروف", publishedAt = now - i * 1000L))
            }
        }
        val result = engine.suggest(
            request(
                candidates = candidates,
                allowed = setOf(currentChannel, "UC_A", "UC_B", "UC_C"),
                title = "تعلم الحروف",
                maxResults = 10
            )
        )
        val perChannel = result.items.groupingBy { it.candidate.channelKey }.eachCount()
        assertTrue(perChannel.values.all { it <= 2 }, "max per channel exceeded: $perChannel")
        assertEquals(result.items.size, result.items.map { it.candidate.videoId }.distinct().size)
    }

    @Test
    fun sessionExclusionAndCurrentVideoAreRemoved() {
        val played = candidate("played", "UC_A", "تعلم الحروف")
        val available = candidate("available", "UC_B", "تعلم الحروف")
        val current = candidate(currentId, currentChannel, currentTitle)
        val result = engine.suggest(
            request(
                candidates = listOf(played, available, current),
                allowed = setOf(currentChannel, "UC_A", "UC_B"),
                session = setOf("played"),
                title = "تعلم الحروف"
            )
        )
        val ids = result.items.map { it.candidate.videoId }
        assertFalse("played" in ids)
        assertFalse(currentId in ids)
        assertTrue("available" in ids)
    }

    @Test
    fun stableSeedSameDaySameVideoButCanVaryByDay() {
        val candidates = buildList {
            for (i in 1..16) {
                add(candidate("v_$i", "UC_${i % 5}", "تعلم الحروف", publishedAt = now - 1000L))
            }
        }
        val day1a = engine.suggest(request(candidates, dayEpoch = 50L))
        val day1b = engine.suggest(request(candidates, dayEpoch = 50L))
        val day2 = engine.suggest(request(candidates, dayEpoch = 51L))
        assertEquals(
            day1a.items.map { it.candidate.videoId },
            day1b.items.map { it.candidate.videoId }
        )
        assertNotEquals(
            day1a.items.map { it.candidate.videoId },
            day2.items.map { it.candidate.videoId }
        )
    }

    @Test
    fun firstItemIsAlwaysAutoplayTarget() {
        val candidates = listOf(
            candidate("a", "UC_A", "تعلم الحروف"),
            candidate("b", "UC_B", "فيديو مختلف"),
            candidate("c", "UC_C", "شيء آخر")
        )
        val result = engine.suggest(
            request(
                candidates = candidates,
                allowed = setOf(currentChannel, "UC_A", "UC_B", "UC_C")
            )
        )
        assertTrue(result.items.isNotEmpty())
        assertEquals(result.items.firstOrNull(), result.bestForAutoplay)
    }

    @Test
    fun recentlyFullyWatchedNeverFirstWhenAlternativeExists() {
        val watchedNext = candidate(
            id = "watched_next",
            channel = currentChannel,
            title = "سلسلة الحروف الحلقة ٣",
            publishedAt = now - SuggestionRequest.MILLIS_PER_DAY / 2
        )
        val alternative = candidate(
            id = "alternative",
            channel = "UC_OTHER",
            title = "فيديو مختلف تماما"
        )
        val history = listOf(
            SuggestionHistoryItem(
                videoId = "watched_next",
                channelKey = currentChannel,
                lastPositionMs = 120_000L,
                durationSeconds = 120L,
                lastWatchedAt = now - SuggestionRequest.MILLIS_PER_DAY
            )
        )

        val result = engine.suggest(
            request(
                candidates = listOf(watchedNext, alternative),
                allowed = setOf(currentChannel, "UC_OTHER"),
                history = history
            )
        )

        assertTrue(result.items.isNotEmpty())
        assertNotEquals("watched_next", result.items.first().candidate.videoId)
        assertEquals("alternative", result.items.first().candidate.videoId)
        assertEquals(result.items.firstOrNull(), result.bestForAutoplay)
    }

    @Test
    fun sequelStaysFirstWhenUnwatched() {
        val next = candidate(
            id = "next_unwatched",
            channel = currentChannel,
            title = "سلسلة الحروف الحلقة ٣",
            publishedAt = now - SuggestionRequest.MILLIS_PER_DAY / 2
        )
        val similarOther = candidate(
            id = "similar_other",
            channel = "UC_OTHER",
            title = "سلسلة الحروف"
        )

        val result = engine.suggest(
            request(
                candidates = listOf(similarOther, next),
                allowed = setOf(currentChannel, "UC_OTHER")
            )
        )

        assertTrue(result.items.isNotEmpty())
        assertEquals("next_unwatched", result.items.first().candidate.videoId)
        assertEquals(SuggestionCategory.NEXT_IN_SERIES, result.items.first().category)
        assertEquals(result.items.firstOrNull(), result.bestForAutoplay)
    }

    @Test
    fun allRecentlyWatchedFirstRemainsAutoplayTarget() {
        val candidates = listOf(
            candidate("w1", "UC_A", "تعلم الحروف"),
            candidate("w2", "UC_B", "تعلم الحروف")
        )
        val history = candidates.map { item ->
            SuggestionHistoryItem(
                videoId = item.videoId,
                channelKey = item.channelKey,
                lastPositionMs = 120_000L,
                durationSeconds = 120L,
                lastWatchedAt = now - SuggestionRequest.MILLIS_PER_DAY
            )
        }

        val result = engine.suggest(
            request(
                candidates = candidates,
                allowed = setOf(currentChannel, "UC_A", "UC_B"),
                history = history
            )
        )

        assertTrue(result.items.isNotEmpty())
        assertEquals(result.items.firstOrNull(), result.bestForAutoplay)
    }

    @Test
    fun shortsAndDisallowedChannelsAreExcludedAndEmptyIsSafe() {
        val short = candidate("short", "UC_A", "تعلم الحروف", isShort = true)
        val disallowed = candidate("disallowed", "UC_BLOCKED", "تعلم الحروف")
        val valid = candidate("valid", "UC_A", "تعلم الحروف")
        val result = engine.suggest(
            request(
                candidates = listOf(short, disallowed, valid),
                allowed = setOf(currentChannel, "UC_A")
            )
        )
        assertEquals(listOf("valid"), result.items.map { it.candidate.videoId })
        assertTrue(engine.suggest(request(emptyList(), allowed = emptySet())).items.isEmpty())
    }

    @Test
    fun buildFtsQueryOmitsStopwordsNumbersAndQuotesTerms() {
        val query = engine.buildFtsQuery("تعلم الحروف ٢ للاطفال Episode")
        assertTrue(query.contains("\"تعلم\""))
        assertTrue(query.contains("\"الحروف\""))
        assertTrue(query.contains(" OR "))
        assertFalse(query.contains("2"))
        assertFalse(query.contains("Episode"))
    }

    @Test
    fun completedMarkerWithZeroPositionMatchesNearEndPenaltyAndOrdering() {
        val watched = candidate(
            id = "watched",
            channel = "UC_A",
            title = "نفس العنوان",
            duration = 120L
        )
        val fresh = candidate(
            id = "fresh",
            channel = "UC_B",
            title = "نفس العنوان",
            duration = 120L
        )
        val watchedAt = now - SuggestionRequest.MILLIS_PER_DAY
        val candidates = listOf(watched, fresh)
        val allowed = setOf(currentChannel, "UC_A", "UC_B")

        val nearEndResult = engine.suggest(
            request(
                candidates = candidates,
                allowed = allowed,
                history = listOf(
                    SuggestionHistoryItem(
                        videoId = "watched",
                        channelKey = "UC_A",
                        lastPositionMs = 120_000L,
                        durationSeconds = 120L,
                        lastWatchedAt = watchedAt
                    )
                ),
                title = "عنوان مختلف"
            )
        )
        val completedResult = engine.suggest(
            request(
                candidates = candidates,
                allowed = allowed,
                history = listOf(
                    SuggestionHistoryItem(
                        videoId = "watched",
                        channelKey = "UC_A",
                        lastPositionMs = 0L,
                        durationSeconds = 120L,
                        lastWatchedAt = watchedAt,
                        completedAtEpochMs = watchedAt
                    )
                ),
                title = "عنوان مختلف"
            )
        )

        val nearEndWatchedScore = nearEndResult.items.first { it.candidate.videoId == "watched" }.score
        val completedWatchedScore = completedResult.items.first { it.candidate.videoId == "watched" }.score
        assertEquals(nearEndWatchedScore, completedWatchedScore, 0.0)
        assertNotEquals("watched", completedResult.bestForAutoplay?.candidate?.videoId)
        assertEquals("fresh", completedResult.bestForAutoplay?.candidate?.videoId)
        assertEquals(
            nearEndResult.items.map { it.candidate.videoId },
            completedResult.items.map { it.candidate.videoId }
        )
    }

    @Test
    fun recentlyFullyWatchedAgeUsesCompletedAtEpochMsWhenPresent() {
        val watched = candidate(
            id = "watched",
            channel = "UC_A",
            title = "نفس العنوان",
            duration = 120L
        )
        val fresh = candidate(
            id = "fresh",
            channel = "UC_B",
            title = "نفس العنوان",
            duration = 120L
        )
        val allowed = setOf(currentChannel, "UC_A", "UC_B", "UC_HISTORY_ONLY")
        fun scoreForCompletedAt(completedAt: Long): Double {
            val result = engine.suggest(
                request(
                    candidates = listOf(watched, fresh),
                    allowed = allowed,
                    history = listOf(
                        SuggestionHistoryItem(
                            videoId = "watched",
                            channelKey = "UC_HISTORY_ONLY",
                            lastPositionMs = 0L,
                            durationSeconds = 120L,
                            lastWatchedAt = now,
                            completedAtEpochMs = completedAt
                        )
                    ),
                    title = "عنوان مختلف"
                )
            )
            return result.items.first { it.candidate.videoId == "watched" }.score
        }

        val recentCompletionScore = scoreForCompletedAt(now - SuggestionRequest.MILLIS_PER_DAY)
        val oldCompletionScore = scoreForCompletedAt(now - 60L * SuggestionRequest.MILLIS_PER_DAY)
        assertTrue(recentCompletionScore < oldCompletionScore)
    }
}
