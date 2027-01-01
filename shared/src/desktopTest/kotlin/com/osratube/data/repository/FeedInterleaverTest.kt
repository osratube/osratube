package com.osratube.data.repository

import com.osratube.data.model.FeedCardItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeedInterleaverTest {

    private fun createItem(
        videoId: String,
        channelKey: String,
        publishedAt: Long = 1000L
    ) = FeedCardItem(
        videoId = videoId,
        channelKey = channelKey,
        videoUrl = "https://youtube.com/watch?v=$videoId",
        title = "Title $videoId",
        channelName = "Channel $channelKey",
        channelUrl = "https://youtube.com/$channelKey",
        publishedAtEpochMs = publishedAt,
        cachedAt = 1000L
    )

    @Test
    fun testEmptyCandidatesReturnsEmptyPage() {
        val page = FeedInterleaver.interleave(emptyList())
        assertTrue(page.items.isEmpty())
        assertNull(page.nextCursor)
        assertFalse(page.hasMore)
    }

    @Test
    fun testLimitsChannelVideosToTwoByDefault() {
        // 10 items from channel A, 10 items from channel B, 10 items from channel C
        val candidates = mutableListOf<FeedCardItem>()
        for (i in 1..10) candidates.add(createItem("a_$i", "channel_A", (100 - i).toLong()))
        for (i in 1..10) candidates.add(createItem("b_$i", "channel_B", (80 - i).toLong()))
        for (i in 1..10) candidates.add(createItem("c_$i", "channel_C", (60 - i).toLong()))

        val page = FeedInterleaver.interleave(candidates, targetCount = 6, maxPerChannel = 2)

        assertEquals(6, page.items.size)
        val channelCounts = page.items.groupingBy { it.channelKey }.eachCount()
        assertEquals(2, channelCounts["channel_A"])
        assertEquals(2, channelCounts["channel_B"])
        assertEquals(2, channelCounts["channel_C"])
    }

    @Test
    fun testBackfillsWhenFewerChannelsThanTarget() {
        // Only channel A with 5 videos
        val candidates = (1..5).map { createItem("a_$it", "channel_A") }
        val page = FeedInterleaver.interleave(candidates, targetCount = 5, maxPerChannel = 2)

        // Initial pass took 2, backfill took remaining 3
        assertEquals(5, page.items.size)
        assertFalse(page.hasMore)
        assertNull(page.nextCursor)
    }

    @Test
    fun testCursorPointsToLastEvaluatedCandidateWhenFullBatch() {
        val candidates = (1..40).map { createItem("v_$it", "ch_${it % 5}", (1000 - it).toLong()) }
        val page = FeedInterleaver.interleave(candidates, targetCount = 20, maxPerChannel = 2)

        assertEquals(20, page.items.size)
        assertTrue(page.hasMore)
        assertNotNull(page.nextCursor)
        assertEquals("v_40", page.nextCursor.videoId)
        assertEquals((1000 - 40).toLong(), page.nextCursor.publishedAtEpochMs)
    }
}

