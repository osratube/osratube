package com.osratube.core.model

import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

data class ChannelTarget(
    val channelUrl: String,
    val channelName: String,
    val channelKey: String? = null,
    val avatarUrl: String = "",
    val subscriberCount: Long = -1
)

fun ChannelInfoItem.toChannelTarget(): ChannelTarget {
    return ChannelTarget(
        channelUrl = url,
        channelName = name,
        channelKey = null,
        avatarUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
        subscriberCount = subscriberCount
    )
}

data class ChannelHeaderUi(
    val channelKey: String,
    val channelUrl: String,
    val channelName: String,
    val avatarUrl: String,
    val subscriberCount: Long
)

data class ChannelVideoUi(
    val videoId: String,
    val videoUrl: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val uploadDateText: String?,
    val viewCount: Long,
    val publishedAtEpochMs: Long
) {
    fun toStreamInfoItem(): StreamInfoItem {
        return StreamInfoItem(
            ServiceList.YouTube.serviceId,
            videoUrl,
            title,
            StreamType.VIDEO_STREAM
        ).apply {
            duration = durationSeconds
            uploaderName = this@ChannelVideoUi.channelName
            uploaderUrl = this@ChannelVideoUi.channelUrl
            viewCount = this@ChannelVideoUi.viewCount
            textualUploadDate = this@ChannelVideoUi.uploadDateText
            thumbnails = if (thumbnailUrl.isNotBlank()) {
                listOf(Image(thumbnailUrl, 0, 0, Image.ResolutionLevel.UNKNOWN))
            } else {
                emptyList()
            }
        }
    }
}

data class ChannelPlaylistUi(
    val url: String,
    val name: String,
    val thumbnailUrl: String,
    val videoCount: Long,
    val channelName: String
)
