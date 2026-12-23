package com.osratube.ui.screens.parent.childdetails.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.data.entity.BlockedVideo
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.screens.parent.childdetails.components.EmptyState
import com.osratube.ui.screens.parent.childdetails.components.PillButton
import com.osratube.ui.screens.parent.childdetails.components.PillButtonStyle
import com.osratube.ui.screens.parent.childdetails.components.VideoThumbnail
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary

@Composable
fun BlockedVideosTab(
    blockedVideos: List<BlockedVideo>,
    onUnblock: (BlockedVideo) -> Unit
) {
    var videoToUnblock by remember { mutableStateOf<BlockedVideo?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(id = R.string.blocked_videos_title),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        if (blockedVideos.isEmpty()) {
            EmptyState(text = stringResource(id = R.string.no_blocked_videos_child), modifier = Modifier.weight(1f))
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(blockedVideos, key = { it.id }) { video ->
                val displayTitle = rememberOriginalVideoTitle(video.videoId, video.videoTitle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BgWhite)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoThumbnail(
                        imageUrl = "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg",
                        durationSeconds = 0,
                        modifier = Modifier
                            .width(96.dp)
                            .height(56.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = video.channelName,
                            fontSize = 12.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    PillButton(
                        text = stringResource(id = R.string.btn_unblock),
                        onClick = { videoToUnblock = video },
                        style = PillButtonStyle.Outlined
                    )
                }
            }
        }
    }

    videoToUnblock?.let { target ->
        AlertDialog(
            onDismissRequest = { videoToUnblock = null },
            title = { Text(stringResource(id = R.string.dialog_unblock_video_title)) },
            text = { Text(stringResource(id = R.string.dialog_unblock_video_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        onUnblock(target)
                        videoToUnblock = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text(stringResource(id = R.string.btn_unblock))
                }
            },
            dismissButton = {
                TextButton(onClick = { videoToUnblock = null }) {
                    Text(stringResource(id = R.string.cancel))
                }
            }
        )
    }
}
