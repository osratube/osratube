package com.osratube.tv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.osratube.tv.data.formatDuration
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvSpacing
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTealDeep
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvFocusCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    image: Painter? = null,
    imageUrl: String? = null,
    imageContentDescription: String? = null,
    durationSeconds: Long = 0L,
    accentColor: Color = TvTealDeep,
    width: Dp? = 300.dp,
) {
    val cardShape = RoundedCornerShape(16.dp)

    Card(
        onClick = onClick,
        modifier = modifier.then(
            if (width != null) Modifier.width(width) else Modifier.fillMaxWidth(),
        ),
        shape = CardDefaults.shape(shape = cardShape),
        scale = CardDefaults.scale(focusedScale = TvFocus.ContentCardScale),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, TvBorder), shape = cardShape),
            focusedBorder = TvFocus.ringBorder(cardShape),
            pressedBorder = TvFocus.ringBorder(cardShape),
        ),
        colors = CardDefaults.colors(
            containerColor = TvSurfaceRaised,
            contentColor = TvTextPrimary,
            focusedContainerColor = TvSurfaceFocused,
            focusedContentColor = TvTextPrimary,
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(accentColor),
            ) {
                when {
                    image != null -> Image(
                        painter = image,
                        contentDescription = imageContentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )

                    !imageUrl.isNullOrBlank() -> AsyncImage(
                        model = imageUrl,
                        contentDescription = imageContentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }

                val duration = formatDuration(durationSeconds)
                if (duration.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(TvBackground.copy(alpha = 0.86f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = duration,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextPrimary,
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(TvSpacing.Sm)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
