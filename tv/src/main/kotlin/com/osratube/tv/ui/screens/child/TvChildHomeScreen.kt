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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.entity.ChildProfile
import com.osratube.data.repository.FeedChannel
import com.osratube.tv.R
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.data.TvChildHomeState
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.ui.components.TvAvatar
import com.osratube.tv.ui.components.TvChannelCard
import com.osratube.tv.ui.components.TvEmptyView
import com.osratube.tv.ui.components.TvErrorView
import com.osratube.tv.ui.components.TvLoadingView
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvVideoCard
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
internal fun TvChildHomeScreen(
    profile: ChildProfile,
    state: TvChildHomeState,
    navExpanded: Boolean,
    initialFocusRequester: FocusRequester?,
    onVideoClick: (TvVideoItem) -> Unit,
    onChannelClick: (FeedChannel) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val channelAvatars = remember(state.channels) {
        state.channels.associate { it.channelKey to it.avatarUrl }
    }
    val videos = remember(state.videos, channelAvatars) {
        state.videos.map { video ->
            video.toTvVideo(channelAvatars[video.channelKey].orEmpty())
        }
    }
    val channels = state.channels
    val avatar = TvAvatarPresets.fromToken(profile.avatarPath)
    var initialFocusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(videos.isNotEmpty(), channels.isNotEmpty(), navExpanded) {
        if (!initialFocusApplied && initialFocusRequester != null && !navExpanded &&
            (videos.isNotEmpty() || channels.isNotEmpty())
        ) {
            withFrameNanos { }
            val result = runCatching { initialFocusRequester.requestFocus() }
            if (result.isSuccess) {
                initialFocusApplied = true
            }
        }
    }

    when {
        state.isInitialLoading && channels.isEmpty() && videos.isEmpty() -> {
            TvLoadingView(
                message = stringResource(R.string.feed_loading),
                modifier = modifier,
            )
        }

        state.errorMessage != null && channels.isEmpty() && videos.isEmpty() -> {
            TvErrorView(
                message = state.errorMessage ?: stringResource(R.string.feed_error),
                onRetry = onRetry,
                modifier = modifier,
            )
        }

        channels.isEmpty() && videos.isEmpty() -> {
            TvEmptyView(
                message = stringResource(R.string.no_channels),
                modifier = modifier,
            )
        }

        else -> {
            HomeGrid(
                profile = profile,
                avatarPreset = avatar,
                channels = channels,
                videos = videos,
                navExpanded = navExpanded,
                initialFocusRequester = initialFocusRequester,
                isLoadingMore = state.isLoadingMore,
                canLoadMore = state.canLoadMore,
                loadMoreError = state.loadMoreError,
                onVideoClick = onVideoClick,
                onChannelClick = onChannelClick,
                onLoadMore = state::loadMore,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun HomeGrid(
    profile: ChildProfile,
    avatarPreset: com.osratube.tv.data.TvAvatarPreset?,
    channels: List<FeedChannel>,
    videos: List<TvVideoItem>,
    navExpanded: Boolean,
    initialFocusRequester: FocusRequester?,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    loadMoreError: Boolean,
    onVideoClick: (TvVideoItem) -> Unit,
    onChannelClick: (FeedChannel) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvAvatar(
                    preset = avatarPreset,
                    fallbackText = profile.name,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.size(16.dp))
                Column {
                    Text(
                        text = stringResource(R.string.child_shell_greeting, profile.name),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                    )
                    Text(
                        text = stringResource(R.string.nav_home),
                        style = MaterialTheme.typography.displaySmall,
                        color = TvTextPrimary,
                    )
                }
            }
        }

        if (channels.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(
                        text = stringResource(R.string.section_channels),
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
                        channels.forEach { channel ->
                            item(key = channel.channelKey) {
                                TvChannelCard(
                                    name = channel.channelName,
                                    avatarUrl = channel.avatarUrl,
                                    onClick = { onChannelClick(channel) },
                                    modifier = if (videos.isEmpty() &&
                                        initialFocusRequester != null &&
                                        channel.channelKey == channels.first().channelKey
                                    ) {
                                        Modifier.focusRequester(initialFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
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
                    onClick = { onVideoClick(video) },
                    modifier = Modifier.fillMaxWidth(),
                    width = null,
                    focusRequester = if (initialFocusRequester != null &&
                        video.videoId == videos.first().videoId
                    ) {
                        initialFocusRequester
                    } else {
                        null
                    },
                )
            }
        }

        if (canLoadMore || isLoadingMore || loadMoreError) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TvPrimaryButton(
                        onClick = onLoadMore,
                        enabled = !isLoadingMore,
                    ) {
                        Text(
                            text = when {
                                isLoadingMore -> stringResource(R.string.feed_loading)
                                loadMoreError -> stringResource(R.string.retry)
                                else -> stringResource(R.string.load_more)
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
            }
        }
    }
}
