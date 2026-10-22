package com.osratube.ui.screens.parent.childdetails.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.data.entity.AllowedChannel
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.screens.parent.childdetails.components.EmptyState
import com.osratube.ui.screens.parent.childdetails.components.PillButton
import com.osratube.ui.screens.parent.childdetails.components.PillButtonStyle
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary

@Composable
fun ApprovedChannelsTab(
    channels: List<AllowedChannel>,
    onRemove: (AllowedChannel) -> Unit
) {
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
                    if (channel.videoCount > 0) {
                        Text(
                            text = stringResource(id = R.string.video_count_label, channel.videoCount),
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                PillButton(
                    text = stringResource(id = R.string.btn_remove),
                    onClick = { onRemove(channel) },
                    style = PillButtonStyle.OutlinedDanger
                )
            }
        }
    }
}
