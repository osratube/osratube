package com.osratube.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.screens.parent.childdetails.components.VideoThumbnail
import com.osratube.ui.theme.PastelBlue
import com.osratube.ui.theme.PastelButter
import com.osratube.ui.theme.PastelLavender
import com.osratube.ui.theme.PastelMint
import com.osratube.ui.theme.PastelSky
import com.osratube.ui.theme.PastelYellow
import com.osratube.ui.theme.RingBlue
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary

@Composable
fun VideoRowCard(
    title: String,
    thumbnailUrl: String?,
    durationSeconds: Long,
    backgroundColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    channelName: String = "",
    channelAvatarUrl: String = "",
    metadataText: String = channelName,
    metadataAvatarUrl: String = channelAvatarUrl,
    metadataColor: Color = TextSecondary,
    enabled: Boolean = true,
    borderColor: Color? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = borderColor?.let { BorderStroke(1.5.dp, it) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoThumbnail(
                imageUrl = thumbnailUrl,
                durationSeconds = durationSeconds,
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
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    lineHeight = 20.sp,
                    overflow = TextOverflow.Ellipsis
                )

                if (metadataText.isNotBlank() || metadataAvatarUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChannelAvatar(
                            imageUrl = metadataAvatarUrl,
                            name = metadataText.ifBlank { channelName },
                            size = 20.dp,
                            ringColor = RingBlue
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = metadataText,
                            fontSize = 12.sp,
                            color = metadataColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(4.dp))
                trailingContent()
            }
        }
    }
}

fun videoRowPalette(seed: String): Color {
    val palette = listOf(
        PastelLavender,
        PastelSky,
        PastelMint,
        PastelYellow,
        PastelBlue,
        PastelButter
    )
    return palette[(seed.hashCode() and Int.MAX_VALUE) % palette.size]
}
