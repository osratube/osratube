package com.osratube.tv.ui.screens.child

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.tv.R
import com.osratube.tv.data.TvPlaylistState
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.ui.components.TvErrorView
import com.osratube.tv.ui.components.TvLoadingView
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.TvVideoCard
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary

@Composable
internal fun TvPlaylistScreen(
    playlist: ChannelPlaylistUi,
    header: ChannelHeaderUi,
    state: TvPlaylistState,
    navExpanded: Boolean,
    onBack: () -> Unit,
    onVideoClick: (TvVideoItem, ChannelHeaderUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstVideoFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val videos = remember(state.videos, header, state.blockedIds) {
        state.videos
            .filterNot { it.videoId in state.blockedIds }
            .map { it.toTvVideo(header) }
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { backFocus.requestFocus() }
    }
    LaunchedEffect(videos.isNotEmpty()) {
        if (videos.isNotEmpty()) {
            withFrameNanos { }
            runCatching { firstVideoFocus.requestFocus() }
        }
    }

    when {
        state.isLoading && videos.isEmpty() -> {
            Column(modifier = modifier.fillMaxSize()) {
                PlaylistBackRow(onBack = onBack, backFocus = backFocus)
                TvLoadingView(
                    message = stringResource(R.string.playlist_loading),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        state.errorMessage != null && videos.isEmpty() -> {
            Column(modifier = modifier.fillMaxSize()) {
                PlaylistBackRow(onBack = onBack, backFocus = backFocus)
                TvErrorView(
                    message = state.errorMessage ?: stringResource(R.string.feed_error),
                    onRetry = state::retry,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        else -> {
            val startPadding = if (navExpanded) 0.dp else 16.dp
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 260.dp),
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = startPadding,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        PlaylistBackRow(onBack = onBack, backFocus = backFocus)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(240.dp)
                                    .height(135.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(TvSurfaceRaised),
                            ) {
                                if (playlist.thumbnailUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = playlist.thumbnailUrl,
                                        contentDescription = playlist.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                            }
                            Spacer(Modifier.size(16.dp))
                            Column {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TvTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.playlist_video_count,
                                        playlist.videoCount,
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TvTextPrimary,
                                )
                            }
                        }
                    }
                }

                if (videos.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = stringResource(R.string.no_videos),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvTextPrimary,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                } else {
                    items(videos, key = { it.videoId }) { video ->
                        TvVideoCard(
                            video = video,
                            onClick = { onVideoClick(video, header) },
                            modifier = Modifier.fillMaxWidth(),
                            width = null,
                            focusRequester = if (video.videoId == videos.first().videoId) {
                                firstVideoFocus
                            } else {
                                null
                            },
                        )
                    }
                }

                if (state.canLoadMore || state.isLoadingMore) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            TvPrimaryButton(
                                onClick = state::loadMore,
                                enabled = !state.isLoadingMore,
                            ) {
                                Text(
                                    text = if (state.isLoadingMore) {
                                        stringResource(R.string.playlist_loading)
                                    } else {
                                        stringResource(R.string.load_more)
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistBackRow(
    onBack: () -> Unit,
    backFocus: FocusRequester,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        TvSecondaryButton(
            onClick = onBack,
            modifier = Modifier.focusRequester(backFocus),
        ) {
            Text(stringResource(R.string.back))
        }
    }
}
