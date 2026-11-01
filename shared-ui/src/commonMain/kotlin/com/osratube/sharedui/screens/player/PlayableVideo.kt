package com.osratube.sharedui.screens.player

import com.osratube.core.extractor.SearchVideo
import com.osratube.core.model.ChannelVideoUi
import com.osratube.data.entity.ChannelVideo

data class PlayableVideo(
    val videoId: String,
    val videoUrl: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String,
    val durationSeconds: Long
)

fun ChannelVideo.toPlayableVideo(): PlayableVideo {
    return PlayableVideo(
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds
    )
}

fun ChannelVideoUi.toPlayableVideo(): PlayableVideo {
    return PlayableVideo(
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds
    )
}

fun SearchVideo.toPlayableVideo(): PlayableVideo {
    return PlayableVideo(
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds
    )
}
