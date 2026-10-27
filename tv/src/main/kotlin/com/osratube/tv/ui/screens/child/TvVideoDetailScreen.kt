package com.osratube.tv.ui.screens.child

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.tv.R
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.formatCompactCount
import com.osratube.tv.data.formatDuration
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvRemoteAvatar
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.openRailOnStartKey
import com.osratube.tv.ui.components.bringIntoViewOnFocus
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun TvVideoDetailScreen(
    video: TvVideoItem,
    railVisible: Boolean,
    railReturnFocusRequester: FocusRequester,
    onOpenRail: () -> Unit,
    onBack: () -> Unit,
    onChannelClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backFocus = railReturnFocusRequester
    var showPhaseNotice by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()

    LaunchedEffect(railVisible) {
        if (!railVisible) {
            withFrameNanos { }
            runCatching { backFocus.requestFocus() }
        }
    }

    LaunchedEffect(video.videoUrl) {
        description = withContext(Dispatchers.IO) {
            runCatching {
                NewPipeVideoExtractor.fetchVideoDetails(video.videoUrl).description
            }.getOrNull()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TvSecondaryButton(
                onClick = onBack,
                modifier = Modifier.focusRequester(backFocus),
            ) {
                Text(stringResource(R.string.back))
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(TvSurfaceRaised),
        ) {
            AsyncImage(
                model = video.displayThumbnailUrl,
                contentDescription = video.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            val duration = formatDuration(video.durationSeconds)
            if (duration.isNotBlank()) {
                Text(
                    text = duration,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TvSurfaceRaised.copy(alpha = 0.9f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = video.title,
            style = MaterialTheme.typography.headlineMedium,
            color = TvTextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvRemoteAvatar(
                avatarUrl = video.channelAvatarUrl,
                name = video.channelName,
                size = 48.dp,
            )
            Column {
                Text(
                    text = video.channelName,
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary,
                )
                val views = if (video.viewCount >= 0) {
                    stringResource(R.string.views_count, formatCompactCount(video.viewCount))
                } else {
                    ""
                }
                val metadata = listOfNotNull(
                    video.uploadDateText?.takeIf { it.isNotBlank() },
                    views.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (metadata.isNotBlank()) {
                    Text(
                        text = metadata,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvPrimaryButton(
                onClick = { showPhaseNotice = true },
                modifier = Modifier
                    .height(56.dp)
                    .openRailOnStartKey(enabled = !railVisible, onOpenRail = onOpenRail)
                    .bringIntoViewOnFocus(),
            ) {
                Text(
                    text = stringResource(R.string.play),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            TvSecondaryButton(onClick = onChannelClick) {
                Text(
                    text = stringResource(R.string.section_channels),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }

        if (showPhaseNotice) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.player_phase3),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
            )
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.about),
            style = MaterialTheme.typography.titleLarge,
            color = TvTextPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.video_no_description),
            style = MaterialTheme.typography.bodyLarge,
            color = TvTextSecondary,
        )
    }
}
