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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.osratube.tv.ui.components.TvRemoteAvatar
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.TvVideoRow
import com.osratube.tv.ui.components.openRailOnStartKey
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
internal fun TvChannelScreen(
    state: TvChannelState,
    railVisible: Boolean,
    railReturnFocusRequester: FocusRequester,
    onOpenRail: () -> Unit,
    onBack: () -> Unit,
    onVideoClick: (TvVideoItem, ChannelHeaderUi) -> Unit,
    onPlaylistClick: (ChannelPlaylistUi, ChannelHeaderUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstVideoFocus = remember { FocusRequester() }
    val videos = remember(state.videos, state.header, state.blockedIds) {
        state.videos
            .filterNot { it.videoId in state.blockedIds }
            .map { it.toTvVideo(state.header) }
    }

    LaunchedEffect(Unit, railVisible) {
        if (!railVisible) {
            withFrameNanos { }
            runCatching { railReturnFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(videos.isNotEmpty(), railVisible) {
        if (!railVisible && videos.isNotEmpty()) {
            withFrameNanos { }
            runCatching { firstVideoFocus.requestFocus() }
        }
    }

    when {
        state.accessDenied -> {
            Column(modifier = modifier.fillMaxSize()) {
                ChannelBackRow(
                    onBack = onBack,
                    focusRequester = railReturnFocusRequester,
                )
                TvErrorView(
                    message = stringResource(R.string.channel_not_allowed),
                    onRetry = null,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        state.isLoading && videos.isEmpty() -> {
            Column(modifier = modifier.fillMaxSize()) {
                ChannelBackRow(
                    onBack = onBack,
                    focusRequester = railReturnFocusRequester,
                )
                TvLoadingView(
                    message = stringResource(R.string.channel_loading),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        state.errorMessage != null && videos.isEmpty() -> {
            Column(modifier = modifier.fillMaxSize()) {
                ChannelBackRow(
                    onBack = onBack,
                    focusRequester = railReturnFocusRequester,
                )
                TvErrorView(
                    message = state.errorMessage ?: stringResource(R.string.feed_error),
                    onRetry = state::retry,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "header") {
                    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                        ChannelBackRow(
                            onBack = onBack,
                            focusRequester = railReturnFocusRequester,
                        )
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

                if (videos.isEmpty()) {
                    item(key = "no_videos") {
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
                    item(key = "videos") {
                        TvVideoRow(
                            title = stringResource(R.string.section_videos),
                            videos = videos,
                            onVideoClick = { video -> onVideoClick(video, state.header) },
                            railVisible = railVisible,
                            onOpenRail = onOpenRail,
                            firstCardFocusRequester = firstVideoFocus,
                            showLoadMore = state.canLoadMore,
                            isLoadingMore = state.isLoadingMore,
                            onLoadMore = state::loadMore,
                        )
                    }
                }

                if (state.playlists.isNotEmpty()) {
                    item(key = "playlists") {
                        Column {
                            Text(
                                text = stringResource(R.string.section_playlists),
                                style = MaterialTheme.typography.titleLarge,
                                color = TvTextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                state.playlists.forEachIndexed { index, playlist ->
                                    item(key = playlist.url) {
                                        var cardModifier: Modifier = Modifier
                                        if (index == 0) {
                                            cardModifier = cardModifier.openRailOnStartKey(
                                                enabled = !railVisible,
                                                onOpenRail = onOpenRail,
                                            )
                                        }
                                        TvFocusCard(
                                            title = playlist.name,
                                            subtitle = stringResource(
                                                R.string.playlist_video_count,
                                                playlist.videoCount,
                                            ),
                                            onClick = { onPlaylistClick(playlist, state.header) },
                                            imageUrl = playlist.thumbnailUrl,
                                            imageContentDescription = playlist.name,
                                            width = 198.dp,
                                            modifier = cardModifier,
                                        )
                                    }
                                }
                                if (state.canLoadMorePlaylists) {
                                    item {
                                        TvSecondaryButton(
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
            }
        }
    }
}

@Composable
private fun ChannelBackRow(
    onBack: () -> Unit,
    focusRequester: FocusRequester,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TvSecondaryButton(
            onClick = onBack,
            modifier = Modifier.focusRequester(focusRequester),
        ) {
            Text(stringResource(R.string.back))
        }
    }
}
