package com.osratube.ui.screens.channel.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.model.ChannelVideoUi
import com.osratube.ui.components.VideoRowCard
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.components.videoRowPalette
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.TextSecondary

@Composable
fun ParentChannelVideoRow(
    video: ChannelVideoUi,
    channelAvatarUrl: String,
    onPlay: () -> Unit,
    onBlock: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val displayTitle = rememberOriginalVideoTitle(video.videoId, video.title)
    val thumbnail = video.thumbnailUrl.ifBlank {
        "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg"
    }
    val metadata = video.uploadDateText?.takeIf { it.isNotBlank() } ?: video.channelName

    VideoRowCard(
        title = displayTitle,
        thumbnailUrl = thumbnail,
        durationSeconds = video.durationSeconds,
        backgroundColor = videoRowPalette(video.videoId),
        onClick = onPlay,
        channelName = video.channelName,
        metadataText = metadata,
        metadataAvatarUrl = channelAvatarUrl,
        trailingContent = {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_more_vert),
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(id = R.string.btn_block_this_video),
                                color = ErrorRed,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_block),
                                contentDescription = null,
                                tint = ErrorRed,
                                modifier = Modifier.width(20.dp)
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onBlock()
                        }
                    )
                }
            }
        }
    )
}

@Composable
fun ChildChannelVideoRow(
    video: ChannelVideoUi,
    channelAvatarUrl: String,
    backgroundColor: Color,
    onPlay: () -> Unit
) {
    val displayTitle = rememberOriginalVideoTitle(video.videoId, video.title)
    val thumbnail = video.thumbnailUrl.ifBlank {
        "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg"
    }

    VideoRowCard(
        title = displayTitle,
        thumbnailUrl = thumbnail,
        durationSeconds = video.durationSeconds,
        backgroundColor = backgroundColor,
        onClick = onPlay,
        channelName = video.channelName,
        channelAvatarUrl = channelAvatarUrl
    )
}
