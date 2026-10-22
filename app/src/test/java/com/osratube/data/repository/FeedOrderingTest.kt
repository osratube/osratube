package com.osratube.data.repository

import com.osratube.data.entity.ChannelVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedOrderingTest {

    @Test
    fun showsEveryChannelBeforeRepeatingOne() {
        val videos = listOf(
            video("a1", "UC_A", 100),
            video("a2", "UC_A", 99),
            video("a3", "UC_A", 98),
            video("b1", "UC_B", 90),
            video("b2", "UC_B", 89),
            video("b3", "UC_B", 88),
            video("c1", "UC_C", 10),
            video("c2", "UC_C", 9),
            video("c3", "UC_C", 8)
        )

        val ordered = ChildFeedOrdering.order(videos)

        assertEquals(videos.size, ordered.size)
        assertEquals(videos.map { it.videoId }.toSet(), ordered.map { it.videoId }.toSet())
        assertEquals(
            listOf("a1", "b1", "c1", "a2", "b2", "c2", "a3", "b3", "c3"),
            ordered.map { it.videoId }
        )
        assertTrue(longestRun(ordered) <= 1)
    }

    @Test
    fun rotatesChannelsWhenNewestDatesAreEqual() {
        val videos = listOf(
            video("a1", "UC_A", 100),
            video("a2", "UC_A", 99),
            video("b1", "UC_B", 100),
            video("b2", "UC_B", 99),
            video("c1", "UC_C", 100)
        )

        val ordered = ChildFeedOrdering.order(videos)

        assertEquals(
            listOf("a1", "b1", "c1", "a2", "b2"),
            ordered.map { it.videoId }
        )
    }

    @Test
    fun relaxesConsecutiveLimitWhenOnlyOneChannelRemains() {
        val videos = (1..5).map { video("a$it", "UC_A", 100L - it) }

        val ordered = ChildFeedOrdering.order(videos)

        assertEquals(videos.map { it.videoId }, ordered.map { it.videoId })
    }

    private fun longestRun(videos: List<ChannelVideo>): Int {
        var longest = 0
        var current = 0
        var lastKey: String? = null

        for (video in videos) {
            if (video.channelKey == lastKey) {
                current++
            } else {
                current = 1
                lastKey = video.channelKey
            }
            longest = maxOf(longest, current)
        }

        return longest
    }

    private fun video(videoId: String, channelKey: String, publishedAt: Long): ChannelVideo {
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
