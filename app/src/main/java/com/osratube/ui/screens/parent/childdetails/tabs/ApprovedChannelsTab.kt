package com.osratube.ui.screens.parent.childdetails.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.local.VideoLibraryDao
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.screens.parent.childdetails.components.EmptyState
import com.osratube.ui.screens.parent.childdetails.components.PillButton
import com.osratube.ui.screens.parent.childdetails.components.PillButtonStyle
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.RingGreen
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.worker.ChannelIndexScheduler

private val IndexErrorRed = Color(0xFFE53935)

@Composable
fun ApprovedChannelsTab(
    channels: List<AllowedChannel>,
    videoLibraryDao: VideoLibraryDao,
    onRemove: (AllowedChannel) -> Unit
) {
    val context = LocalContext.current
    var channelToRemove by remember { mutableStateOf<AllowedChannel?>(null) }

    if (channels.isEmpty()) {
        EmptyState(text = stringResource(id = R.string.no_approved_channels_child))
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(channels, key = { it.id }) { channel ->
            val indexState by videoLibraryDao
                .observeIndexState(channel.channelKey)
                .collectAsState(initial = null)
            val indexedCount = indexState?.indexedVideosCount ?: 0
            val status = indexState?.status
            val isPartial = indexState?.isPartial == true
            val canRetryOrResume = status == ChannelIndexStatus.FAILED ||
                status == ChannelIndexStatus.PENDING ||
                status == null ||
                (status == ChannelIndexStatus.COMPLETED && isPartial)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(BgWhite)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChannelAvatar(
                    imageUrl = channel.thumbnailUrl,
                    name = channel.channelName,
                    size = 46.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.channelName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (indexedCount > 0) {
                        Text(
                            text = stringResource(id = R.string.video_count_label, indexedCount),
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Index status badge
                    when {
                        status == ChannelIndexStatus.RUNNING -> Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = TealPrimary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.index_status_indexing),
                                fontSize = 11.sp,
                                color = TealPrimary
                            )
                        }
                        status == ChannelIndexStatus.COMPLETED && isPartial -> Text(
                            text = stringResource(R.string.index_status_partial),
                            fontSize = 11.sp,
                            color = TealPrimary
                        )
                        status == ChannelIndexStatus.COMPLETED -> Text(
                            text = stringResource(R.string.index_status_complete),
                            fontSize = 11.sp,
                            color = RingGreen
                        )
                        status == ChannelIndexStatus.FAILED -> Text(
                            text = stringResource(R.string.index_status_failed),
                            fontSize = 11.sp,
                            color = IndexErrorRed
                        )
                        else -> Text(
                            text = stringResource(R.string.index_status_paused),
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }

                    if (canRetryOrResume) {
                        TextButton(
                            onClick = {
                                ChannelIndexScheduler.triggerRoundNow(context)
                            },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (status == ChannelIndexStatus.FAILED) {
                                        R.string.index_retry
                                    } else {
                                        R.string.index_resume
                                    }
                                ),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary
                            )
                        }
                    }
                }

                // Refresh / re-index button (calls ADD mode)
                IconButton(
                    onClick = {
                        ChannelIndexScheduler.enqueueAdd(
                            context,
                            channel.channelKey,
                            channel.channelUrl
                        )
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_replay),
                        contentDescription = stringResource(R.string.btn_refresh),
                        tint = TealPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Full reconcile sync button
                IconButton(
                    onClick = {
                        ChannelIndexScheduler.enqueueReconcileSync(
                            context,
                            channel.channelKey,
                            channel.channelUrl
                        )
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_settings),
                        contentDescription = stringResource(R.string.btn_full_sync),
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Remove button — shows confirmation dialog first
                PillButton(
                    text = stringResource(id = R.string.btn_remove),
                    onClick = { channelToRemove = channel },
                    style = PillButtonStyle.OutlinedDanger
                )
            }
        }
    }

    // Confirm removal dialog
    val target = channelToRemove
    if (target != null) {
        AlertDialog(
            onDismissRequest = { channelToRemove = null },
            title = { Text(stringResource(id = R.string.dialog_remove_channel_title)) },
            text = { Text(stringResource(id = R.string.dialog_remove_channel_message, target.channelName)) },
            confirmButton = {
                Button(
                    onClick = {
                        onRemove(target)
                        channelToRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text(stringResource(id = R.string.btn_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { channelToRemove = null }) {
                    Text(stringResource(id = R.string.cancel))
                }
            }
        )
    }
}
