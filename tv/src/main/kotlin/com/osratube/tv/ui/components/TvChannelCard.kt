package com.osratube.tv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTealLight
import com.osratube.tv.ui.theme.TvTextPrimary

@Composable
fun TvRemoteAvatar(
    avatarUrl: String,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(TvSurfaceFocused),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarUrl.isBlank()) {
            Text(
                text = name.trim().take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = TvTealLight,
            )
        } else {
            AsyncImage(
                model = avatarUrl,
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
fun TvChannelCard(
    name: String,
    avatarUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Card(
        onClick = onClick,
        modifier = modifier
            .width(164.dp)
            .height(154.dp),
        shape = CardDefaults.shape(shape = shape),
        scale = CardDefaults.scale(focusedScale = TvFocus.ContentCardScale),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, TvBorder), shape = shape),
            focusedBorder = TvFocus.ringBorder(shape),
            pressedBorder = TvFocus.ringBorder(shape),
        ),
        colors = CardDefaults.colors(
            containerColor = TvSurfaceRaised,
            contentColor = TvTextPrimary,
            focusedContainerColor = TvSurfaceFocused,
            focusedContentColor = TvTextPrimary,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TvRemoteAvatar(
                avatarUrl = avatarUrl,
                name = name,
                size = 56.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = TvTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
