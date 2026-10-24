package com.osratube.core.policy

import org.schabi.newpipe.extractor.stream.StreamInfoItem

object ShortsPolicy {
    fun isShort(video: StreamInfoItem): Boolean {
        if (video.url.contains("/shorts/", ignoreCase = true)) return true

        return runCatching { video.isShortFormContent }.getOrDefault(false)
    }

    fun filterOut(videos: Iterable<StreamInfoItem>): List<StreamInfoItem> {
        return videos.filterNot(::isShort)
    }
}
