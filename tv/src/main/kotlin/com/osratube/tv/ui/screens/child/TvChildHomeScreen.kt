package com.osratube.tv.ui.screens.child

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.osratube.tv.data.TvAvatarPreset
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.data.TvChildHomeState
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.ui.components.TvAvatar
import com.osratube.tv.ui.components.TvChannelCard
import com.osratube.tv.ui.components.TvEmptyView
import com.osratube.tv.ui.components.TvErrorView
import com.osratube.tv.ui.components.TvLoadingView
import com.osratube.tv.ui.components.TvVideoRow
import com.osratube.tv.ui.components.openRailOnStartKey
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
internal fun TvChildHomeScreen(
    profile: ChildProfile,
    state: TvChildHomeState,
    railVisible: Boolean,
    initialFocusRequester: FocusRequester?,
    onOpenRail: () -> Unit,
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

    LaunchedEffect(videos.isNotEmpty(), channels.isNotEmpty(), railVisible) {
        if (!initialFocusApplied && initialFocusRequester != null && !railVisible &&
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
            HomeRows(
                profile = profile,
                avatarPreset = avatar,
                channels = channels,
                videos = videos,
                railVisible = railVisible,
                initialFocusRequester = initialFocusRequester,
                isLoadingMore = state.isLoadingMore,
                canLoadMore = state.canLoadMore,
                loadMoreError = state.loadMoreError,
                onOpenRail = onOpenRail,
                onVideoClick = onVideoClick,
                onChannelClick = onChannelClick,
                onLoadMore = state::loadMore,
                modifier = modifier,
            )
        }
    }
}

private data class HomeVideoRow(
    val key: String,
    val title: String,
    val videos: List<TvVideoItem>,
)

@Composable
private fun HomeRows(
    profile: ChildProfile,
    avatarPreset: TvAvatarPreset?,
    channels: List<FeedChannel>,
    videos: List<TvVideoItem>,
    railVisible: Boolean,
    initialFocusRequester: FocusRequester?,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    loadMoreError: Boolean,
    onOpenRail: () -> Unit,
    onVideoClick: (TvVideoItem) -> Unit,
    onChannelClick: (FeedChannel) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(channels, videos) {
        val grouped = videos.groupBy { it.channelKey }
        val keys = (channels.map { it.channelKey } + grouped.keys).distinct()
        keys.mapNotNull { key ->
            val rowVideos = grouped[key].orEmpty()
            if (rowVideos.isEmpty()) {
                null
            } else {
                val name = channels.firstOrNull { it.channelKey == key }?.channelName
                    ?: rowVideos.first().channelName
                HomeVideoRow(key = key, title = name, videos = rowVideos)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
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
            item(key = "channels") {
                Column {
                    Text(
                        text = stringResource(R.string.section_channels),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        channels.forEachIndexed { index, channel ->
                            item(key = channel.channelKey) {
                                var cardModifier: Modifier = Modifier
                                if (index == 0) {
                                    cardModifier = cardModifier.openRailOnStartKey(
                                        enabled = !railVisible,
                                        onOpenRail = onOpenRail,
                                    )
                                    if (videos.isEmpty() && initialFocusRequester != null) {
                                        cardModifier = cardModifier.focusRequester(initialFocusRequester)
                                    }
                                }
                                TvChannelCard(
                                    name = channel.channelName,
                                    avatarUrl = channel.avatarUrl,
                                    onClick = { onChannelClick(channel) },
                                    modifier = cardModifier,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (rows.isEmpty()) {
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
            rows.forEachIndexed { index, row ->
                item(key = "row_${row.key}") {
                    TvVideoRow(
                        title = row.title,
                        videos = row.videos,
                        onVideoClick = onVideoClick,
                        railVisible = railVisible,
                        onOpenRail = onOpenRail,
                        firstCardFocusRequester = if (index == 0) initialFocusRequester else null,
                        showLoadMore = index == rows.lastIndex && canLoadMore,
                        isLoadingMore = isLoadingMore,
                        onLoadMore = onLoadMore,
                    )
                }
            }

            if (loadMoreError && !isLoadingMore) {
                item(key = "load_more_error") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        TvErrorView(
                            message = stringResource(R.string.feed_error),
                            onRetry = onLoadMore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                        )
                    }
                }
            }
        }
    }
}
