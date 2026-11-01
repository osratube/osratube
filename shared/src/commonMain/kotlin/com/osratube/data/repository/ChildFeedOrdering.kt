package com.osratube.data.repository

import com.osratube.data.entity.ChannelVideo

object ChildFeedOrdering {

    fun order(videos: List<ChannelVideo>): List<ChannelVideo> {
        if (videos.isEmpty()) return emptyList()

        val groups = videos
            .sortedWith(
                compareByDescending<ChannelVideo> { it.effectiveDate() }
                    .thenByDescending { it.cachedAt }
            )
            .distinctBy { it.videoId }
            .groupBy { it.channelKey }
            .toSortedMap()
            .entries
            .mapIndexed { index, entry ->
                ChannelGroup(
                    index = index,
                    items = ArrayDeque(entry.value)
                )
            }

        val result = ArrayList<ChannelVideo>(videos.size)
        var lastGroupIndex = -1

        while (true) {
            val active = groups.filter { it.items.isNotEmpty() }
            if (active.isEmpty()) break

            active
                .map { group -> group to group.items.removeFirst() }
                .sortedWith(
                    compareByDescending<Pair<ChannelGroup, ChannelVideo>> {
                        it.second.effectiveDate()
                    }.thenBy {
                        cyclicDistance(it.first.index, lastGroupIndex, groups.size)
                    }
                )
                .forEach { (group, video) ->
                    result += video
                    lastGroupIndex = group.index
                }
        }

        return result
    }

    private fun cyclicDistance(index: Int, lastIndex: Int, size: Int): Int {
        if (lastIndex < 0) return index
        return (index - lastIndex + size) % size
    }

    private fun ChannelVideo.effectiveDate(): Long {
        return if (publishedAtEpochMs > 0) publishedAtEpochMs else cachedAt
    }

    private class ChannelGroup(
        val index: Int,
        val items: ArrayDeque<ChannelVideo>
    )
}
