package com.osratube.ui.screens.channel.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.model.ChannelVideoUi
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.screens.parent.childdetails.components.VideoThumbnail
import com.osratube.ui.theme.DividerNeutral
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.RingBlue
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary

@Composable
fun ParentChannelVideoRow(
    video: ChannelVideoUi,
    onPlay: () -> Unit,
    onBlock: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val displayTitle = rememberOriginalVideoTitle(video.videoId, video.title)
    val thumbnail = video.thumbnailUrl.ifBlank {
        "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onPlay() }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoThumbnail(
                imageUrl = thumbnail,
                durationSeconds = video.durationSeconds,
                modifier = Modifier
                    .width(116.dp)
                    .height(70.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!video.uploadDateText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = video.uploadDateText,
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                }
            }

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

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = DividerNeutral.copy(alpha = 0.65f)
        )
    }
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .clickable { onPlay() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoThumbnail(
            imageUrl = thumbnail,
            durationSeconds = video.durationSeconds,
            modifier = Modifier
                .width(116.dp)
                .height(70.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = displayTitle,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelAvatar(
                    imageUrl = channelAvatarUrl,
                    name = video.channelName,
                    size = 20.dp,
                    ringColor = RingBlue
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = video.channelName,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
