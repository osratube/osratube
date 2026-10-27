package com.osratube.tv.ui.screens.child

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.tv.R
import com.osratube.tv.data.TvChannelState
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.formatCompactCount
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.ui.components.TvErrorView
import com.osratube.tv.ui.components.TvFocusCard
import com.osratube.tv.ui.components.TvLoadingView
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvRemoteAvatar
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.TvVideoCard
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
internal fun TvChannelScreen(
    state: TvChannelState,
    navExpanded: Boolean,
    onBack: () -> Unit,
    onVideoClick: (TvVideoItem, ChannelHeaderUi) -> Unit,
    onPlaylistClick: (ChannelPlaylistUi, ChannelHeaderUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstVideoFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val videos = remember(state.videos, state.header, state.blockedIds) {
        state.videos
            .filterNot { it.videoId in state.blockedIds }
            .map { it.toTvVideo(state.header) }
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
        state.accessDenied -> {
            Column(modifier = modifier.fillMaxSize()) {
                ChannelBackRow(onBack = onBack, backFocus = backFocus)
                TvErrorView(
                    message = stringResource(R.string.channel_not_allowed),
                    onRetry = null,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        state.isLoading && videos.isEmpty() -> {
            Column(modifier = modifier.fillMaxSize()) {
                ChannelBackRow(onBack = onBack, backFocus = backFocus)
                TvLoadingView(
                    message = stringResource(R.string.channel_loading),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        state.errorMessage != null && videos.isEmpty() -> {
            Column(modifier = modifier.fillMaxSize()) {
                ChannelBackRow(onBack = onBack, backFocus = backFocus)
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
                        ChannelBackRow(onBack = onBack, backFocus = backFocus)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TvRemoteAvatar(
                                avatarUrl = state.header.avatarUrl,
                                name = state.header.channelName,
                                size = 80.dp,
                            )
                            Spacer(Modifier.size(16.dp))
                            Column {
                                Text(
                                    text = state.header.channelName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TvTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.header.subscriberCount > 0) {
                                    Text(
                                        text = stringResource(
                                            R.string.subscribers_count,
                                            formatCompactCount(state.header.subscriberCount),
                                        ),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TvTextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.playlists.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Text(
                                text = stringResource(R.string.section_playlists),
                                style = MaterialTheme.typography.titleLarge,
                                color = TvTextPrimary,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(
                                    start = if (navExpanded) 0.dp else 16.dp,
                                    end = 16.dp,
                                ),
                            ) {
                                state.playlists.forEach { playlist ->
                                    item(key = playlist.url) {
                                        TvFocusCard(
                                            title = playlist.name,
                                            subtitle = stringResource(
                                                R.string.playlist_video_count,
                                                playlist.videoCount,
                                            ),
                                            onClick = { onPlaylistClick(playlist, state.header) },
                                            imageUrl = playlist.thumbnailUrl,
                                            imageContentDescription = playlist.name,
                                            width = 260.dp,
                                        )
                                    }
                                }
                                if (state.canLoadMorePlaylists) {
                                    item {
                                        TvPrimaryButton(
                                            onClick = state::loadMorePlaylists,
                                            enabled = !state.isLoadingPlaylists,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.load_more),
                                                style = MaterialTheme.typography.titleLarge,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.section_videos),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                if (videos.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.no_videos),
                                style = MaterialTheme.typography.bodyLarge,
                                color = TvTextSecondary,
                            )
                        }
                    }
                } else {
                    items(videos, key = { it.videoId }) { video ->
                        TvVideoCard(
                            video = video,
                            onClick = { onVideoClick(video, state.header) },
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
                                        stringResource(R.string.channel_loading)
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
private fun ChannelBackRow(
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
