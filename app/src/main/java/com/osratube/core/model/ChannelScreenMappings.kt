package com.osratube.core.model

import com.osratube.core.extractor.SearchChannel
import com.osratube.core.extractor.SearchVideo
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

fun ChannelInfoItem.toChannelTarget(): ChannelTarget {
    return ChannelTarget(
        channelUrl = url,
        channelName = name,
        channelKey = null,
        avatarUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
        subscriberCount = subscriberCount
    )
}

fun SearchChannel.toChannelTarget(): ChannelTarget {
    return ChannelTarget(
        channelUrl = channelUrl,
        channelName = name,
        channelKey = null,
        avatarUrl = thumbnailUrl,
        subscriberCount = subscriberCount
    )
}

fun SearchVideo.toStreamInfoItem(): StreamInfoItem {
    return StreamInfoItem(
        ServiceList.YouTube.serviceId,
        videoUrl,
        title,
        StreamType.VIDEO_STREAM
    ).apply {
        duration = durationSeconds
        uploaderName = this@toStreamInfoItem.channelName
        uploaderUrl = this@toStreamInfoItem.channelUrl
        viewCount = this@toStreamInfoItem.viewCount
        textualUploadDate = this@toStreamInfoItem.uploadDateText
        thumbnails = if (this@toStreamInfoItem.thumbnailUrl.isNotBlank()) {
            listOf(Image(this@toStreamInfoItem.thumbnailUrl, 0, 0, Image.ResolutionLevel.UNKNOWN))
        } else {
            emptyList()
        }
    }
}

fun ChannelVideoUi.toStreamInfoItem(): StreamInfoItem {
    return StreamInfoItem(
        ServiceList.YouTube.serviceId,
        videoUrl,
        title,
        StreamType.VIDEO_STREAM
    ).apply {
        duration = durationSeconds
        uploaderName = this@toStreamInfoItem.channelName
        uploaderUrl = this@toStreamInfoItem.channelUrl
        viewCount = this@toStreamInfoItem.viewCount
        textualUploadDate = this@toStreamInfoItem.uploadDateText
        thumbnails = if (this@toStreamInfoItem.thumbnailUrl.isNotBlank()) {
            listOf(Image(this@toStreamInfoItem.thumbnailUrl, 0, 0, Image.ResolutionLevel.UNKNOWN))
        } else {
            emptyList()
        }
    }
}
