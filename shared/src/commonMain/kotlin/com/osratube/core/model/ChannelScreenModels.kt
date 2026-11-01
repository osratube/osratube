package com.osratube.core.model

data class ChannelTarget(
    val channelUrl: String,
    val channelName: String,
    val channelKey: String? = null,
    val avatarUrl: String = "",
    val subscriberCount: Long = -1
)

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
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val uploadDateText: String?,
    val viewCount: Long,
    val publishedAtEpochMs: Long
)

data class ChannelPlaylistUi(
    val url: String,
    val name: String,
    val thumbnailUrl: String,
    val videoCount: Long,
    val channelName: String
)
