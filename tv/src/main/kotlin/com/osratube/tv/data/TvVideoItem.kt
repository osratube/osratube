package com.osratube.tv.data

import com.osratube.core.extractor.SearchVideo
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.WatchHistory
import com.osratube.data.model.FeedCardItem

data class TvVideoItem(
    val videoId: String,
    val videoUrl: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val channelKey: String,
    val channelAvatarUrl: String,
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val uploadDateText: String?,
    val viewCount: Long,
    val publishedAtEpochMs: Long,
) {
    val displayThumbnailUrl: String
        get() = thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }

    fun toChannelTarget(): ChannelTarget {
        return ChannelTarget(
            channelUrl = channelUrl,
            channelName = channelName,
            channelKey = channelKey.takeIf { it.isNotBlank() },
            avatarUrl = channelAvatarUrl,
            subscriberCount = -1,
        )
    }
}

fun FeedCardItem.toTvVideo(channelAvatarUrl: String = ""): TvVideoItem {
    return TvVideoItem(
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        channelKey = channelKey,
        channelAvatarUrl = channelAvatarUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        uploadDateText = uploadDateText,
        viewCount = viewCount,
        publishedAtEpochMs = publishedAtEpochMs,
    )
}

fun ChannelVideo.toTvVideo(channelAvatarUrl: String): TvVideoItem {
    return TvVideoItem(
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        channelKey = channelKey,
        channelAvatarUrl = channelAvatarUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        uploadDateText = uploadDateText,
        viewCount = viewCount,
        publishedAtEpochMs = publishedAtEpochMs,
    )
}

fun ChannelVideoUi.toTvVideo(header: ChannelHeaderUi? = null): TvVideoItem {
    return TvVideoItem(
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName.ifBlank { header?.channelName.orEmpty() },
        channelUrl = channelUrl.ifBlank { header?.channelUrl.orEmpty() },
        channelKey = header?.channelKey
            ?: resolveChannelKey(channelUrl = channelUrl),
        channelAvatarUrl = channelAvatarUrl.ifBlank { header?.avatarUrl.orEmpty() },
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        uploadDateText = uploadDateText,
        viewCount = viewCount,
        publishedAtEpochMs = publishedAtEpochMs,
    )
}

fun FavoriteVideo.toTvVideo(): TvVideoItem {
    return TvVideoItem(
        videoId = videoId,
        videoUrl = "https://www.youtube.com/watch?v=$videoId",
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        channelKey = channelUrl,
        channelAvatarUrl = "",
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        uploadDateText = null,
        viewCount = 0L,
        publishedAtEpochMs = savedAt,
    )
}

fun SearchVideo.toTvVideo(channelKey: String = ""): TvVideoItem {
    return TvVideoItem(
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        channelKey = channelKey.ifBlank { channelUrl },
        channelAvatarUrl = channelAvatarUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        uploadDateText = uploadDateText,
        viewCount = viewCount,
        publishedAtEpochMs = publishedAtEpochMs,
    )
}

fun WatchHistory.toTvVideo(): TvVideoItem {
    return TvVideoItem(
        videoId = videoId,
        videoUrl = "https://www.youtube.com/watch?v=$videoId",
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        channelKey = channelUrl,
        channelAvatarUrl = "",
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        uploadDateText = null,
        viewCount = 0L,
        publishedAtEpochMs = lastWatchedAt,
    )
}
