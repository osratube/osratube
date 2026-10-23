package com.osratube.ui.screens.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.osratube.core.util.extractVideoId
import com.osratube.ui.components.VideoRowCard
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.components.videoRowPalette
import org.schabi.newpipe.extractor.stream.StreamInfoItem

@Composable
fun SuggestedVideoRowCard(
    video: StreamInfoItem,
    channelAvatarUrl: String,
    onClick: () -> Unit
) {
    val videoId = remember(video.url) { extractVideoId(video.url) }
    val displayTitle = rememberOriginalVideoTitle(videoId, video.name)
    val fallbackUrl = if (videoId.isNotBlank()) {
        "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    } else {
        null
    }
    val imageUrl = video.thumbnails.maxByOrNull { it.width }?.url ?: fallbackUrl
    val resolvedChannelAvatarUrl = channelAvatarUrl.ifBlank {
        video.uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty()
    }

    VideoRowCard(
        title = displayTitle,
        thumbnailUrl = imageUrl,
        durationSeconds = video.duration,
        backgroundColor = videoRowPalette(videoId.ifBlank { video.url }),
        onClick = onClick,
        channelName = video.uploaderName.orEmpty(),
        channelAvatarUrl = resolvedChannelAvatarUrl
    )
}
