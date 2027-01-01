package com.osratube.data.repository

import com.osratube.data.model.FeedCardItem

data class FeedCursor(
    val publishedAtEpochMs: Long,
    val cachedAt: Long,
    val videoId: String
)

data class FeedPage(
    val items: List<FeedCardItem>,
    val nextCursor: FeedCursor?,
    val hasMore: Boolean
)

object FeedInterleaver {

    /**
     * Selects up to [targetCount] items from [candidates] (typically 40),
     * ensuring at most [maxPerChannel] items per channel in the page.
     * Backfills from remaining candidates if fewer than [targetCount] items match the diversity filter.
     */
    fun interleave(
        candidates: List<FeedCardItem>,
        targetCount: Int = 20,
        maxPerChannel: Int = 2,
        hasMoreOverride: Boolean? = null
    ): FeedPage {
        if (candidates.isEmpty()) {
            return FeedPage(emptyList(), null, hasMore = false)
        }

        val selected = mutableListOf<FeedCardItem>()
        val unselected = mutableListOf<FeedCardItem>()
        val channelCounts = mutableMapOf<String, Int>()

        for (item in candidates) {
            val count = channelCounts.getOrElse(item.channelKey) { 0 }
            if (count < maxPerChannel && selected.size < targetCount) {
                selected.add(item)
                channelCounts[item.channelKey] = count + 1
            } else {
                unselected.add(item)
            }
        }

        // Backfill if needed to reach targetCount
        if (selected.size < targetCount && unselected.isNotEmpty()) {
            val needed = targetCount - selected.size
            selected.addAll(unselected.take(needed))
        }

        val lastCandidate = candidates.last()
        val hasMore = hasMoreOverride ?: (candidates.size >= 40)
        val nextCursor = if (hasMore) {
            FeedCursor(
                publishedAtEpochMs = lastCandidate.publishedAtEpochMs,
                cachedAt = lastCandidate.cachedAt,
                videoId = lastCandidate.videoId
            )
        } else {
            null
        }

        return FeedPage(
            items = selected,
            nextCursor = nextCursor,
            hasMore = hasMore
        )
    }
}

