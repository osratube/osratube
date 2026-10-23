package com.osratube.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.model.ChannelVideoUi
import com.osratube.ui.components.VideoRowCard
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.components.videoRowPalette
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.CoralAccent
import com.osratube.ui.theme.TextSecondary
import com.osratube.ui.theme.TextWhite

enum class PlayerContentTab {
    SUGGESTIONS,
    PLAYLIST
}

@Composable
fun PlaylistSkipButton(
    iconRes: Int,
    contentDescription: String,
    enabled: Boolean,
    size: Dp,
    backgroundColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(backgroundColor)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = if (enabled) TextWhite else TextWhite.copy(alpha = 0.35f),
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

@Composable
fun PlayerContentTabs(
    selectedTab: PlayerContentTab,
    onSelect: (PlayerContentTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PlayerContentTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) BlueButton else BgWhite)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(
                        id = if (tab == PlayerContentTab.SUGGESTIONS) {
                            R.string.suggestions_title
                        } else {
                            R.string.current_playlist_title
                        }
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) TextWhite else TextSecondary
                )
            }
        }
    }
}

@Composable
fun PlaylistQueuePanel(
    videos: List<ChannelVideoUi>,
    currentIndex: Int,
    currentVideoUrl: String,
    currentChannelUrl: String,
    currentChannelAvatarUrl: String,
    onSelect: (Int) -> Unit
) {
    val listState = rememberLazyListState()
    val resolvedIndex = remember(currentIndex, videos, currentVideoUrl) {
        when {
            currentIndex in videos.indices -> currentIndex
            else -> videos.indexOfFirst { it.videoUrl == currentVideoUrl }
        }
    }

    LaunchedEffect(resolvedIndex) {
        if (resolvedIndex >= 0) {
            listState.animateScrollToItem(resolvedIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(
            items = videos,
            key = { _, video -> video.videoId }
        ) { index, queuedVideo ->
            PlaylistQueueRow(
                video = queuedVideo,
                channelAvatarUrl = if (queuedVideo.channelUrl == currentChannelUrl) {
                    currentChannelAvatarUrl
                } else {
                    ""
                },
                isCurrent = index == resolvedIndex,
                onClick = {
                    if (index != resolvedIndex) onSelect(index)
                }
            )
        }
    }
}

@Composable
private fun PlaylistQueueRow(
    video: ChannelVideoUi,
    channelAvatarUrl: String,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val displayTitle = rememberOriginalVideoTitle(video.videoId, video.title)
    val thumbnail = video.thumbnailUrl.ifBlank {
        "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg"
    }

    VideoRowCard(
        title = displayTitle,
        thumbnailUrl = thumbnail,
        durationSeconds = video.durationSeconds,
        backgroundColor = if (isCurrent) {
            CoralAccent.copy(alpha = 0.10f)
        } else {
            videoRowPalette(video.videoId)
        },
        onClick = onClick,
        channelName = video.channelName,
        channelAvatarUrl = channelAvatarUrl,
        metadataText = if (isCurrent) {
            stringResource(id = R.string.now_playing)
        } else {
            video.channelName
        },
        metadataColor = if (isCurrent) CoralAccent else TextSecondary,
        enabled = !isCurrent,
        borderColor = if (isCurrent) CoralAccent else null
    )
}
