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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.core.update.AppUpdateStatus
import com.osratube.core.update.ExtractionHealthTracker
import com.osratube.core.update.InstallOutcome
import com.osratube.data.entity.ChildProfile
import com.osratube.data.repository.FeedChannel
import com.osratube.tv.R
import com.osratube.tv.data.TvAppUpdateManager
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
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvVideoRow
import com.osratube.tv.ui.components.openRailOnStartKey
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.launch

@Composable
internal fun TvChildHomeScreen(
    profile: ChildProfile,
    state: TvChildHomeState,
    listState: LazyListState,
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

    val continueWatching = remember(state.continueWatching) {
        state.continueWatching.map { it.toTvVideo() }
    }

    val newVideos = remember(state.newVideos, channelAvatars) {
        state.newVideos.map { video ->
            video.toTvVideo(channelAvatars[video.channelKey].orEmpty())
        }
    }

    val channelShelves = remember(state.channelShelves, channelAvatars) {
        state.channelShelves.map { (channel, videos) ->
            channel to videos.map { it.toTvVideo(channelAvatars[it.channelKey].orEmpty()) }
        }
    }

    val discoverVideos = remember(state.discoverVideos, channelAvatars) {
        state.discoverVideos.map { video ->
            video.toTvVideo(channelAvatars[video.channelKey].orEmpty())
        }
    }

    val channels = state.channels
    val avatar = TvAvatarPresets.fromToken(profile.avatarPath)
    var initialFocusApplied by remember { mutableStateOf(false) }

    val hasAnyContent = continueWatching.isNotEmpty() ||
        channels.isNotEmpty() ||
        newVideos.isNotEmpty() ||
        channelShelves.isNotEmpty() ||
        discoverVideos.isNotEmpty()

    LaunchedEffect(hasAnyContent, railVisible, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        if (!initialFocusApplied && initialFocusRequester != null && !railVisible && hasAnyContent &&
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        ) {
            withFrameNanos { }
            val result = runCatching { initialFocusRequester.requestFocus() }
            if (result.isSuccess) {
                initialFocusApplied = true
            }
        }
    }

    when {
        state.isInitialLoading && !hasAnyContent -> {
            TvLoadingView(
                message = stringResource(R.string.feed_loading),
                modifier = modifier,
            )
        }

        state.errorMessage != null && !hasAnyContent -> {
            TvErrorView(
                message = state.errorMessage ?: stringResource(R.string.feed_error),
                onRetry = onRetry,
                modifier = modifier,
            )
        }

        !hasAnyContent -> {
            TvEmptyView(
                message = stringResource(R.string.no_channels),
                modifier = modifier,
            )
        }

        else -> {
            HomeRows(
                profile = profile,
                listState = listState,
                avatarPreset = avatar,
                continueWatching = continueWatching,
                channels = channels,
                newVideos = newVideos,
                channelShelves = channelShelves,
                discoverVideos = discoverVideos,
                railVisible = railVisible,
                initialFocusRequester = initialFocusRequester,
                isLoadingMore = state.isLoadingMore,
                canLoadMore = state.canLoadMore,
                loadMoreError = state.loadMoreError,
                hasNewVideosAvailable = state.hasNewVideosAvailable,
                onOpenRail = onOpenRail,
                onVideoClick = onVideoClick,
                onChannelClick = onChannelClick,
                onLoadMore = state::loadMore,
                onRefresh = state::refresh,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun HomeRows(
    profile: ChildProfile,
    listState: LazyListState,
    avatarPreset: TvAvatarPreset?,
    continueWatching: List<TvVideoItem>,
    channels: List<FeedChannel>,
    newVideos: List<TvVideoItem>,
    channelShelves: List<Pair<FeedChannel, List<TvVideoItem>>>,
    discoverVideos: List<TvVideoItem>,
    railVisible: Boolean,
    initialFocusRequester: FocusRequester?,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    loadMoreError: Boolean,
    hasNewVideosAvailable: Boolean,
    onOpenRail: () -> Unit,
    onVideoClick: (TvVideoItem) -> Unit,
    onChannelClick: (FeedChannel) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstFocusRow = when {
        continueWatching.isNotEmpty() -> "continue"
        channels.isNotEmpty() -> "channels"
        newVideos.isNotEmpty() -> "new"
        channelShelves.any { (_, videos) -> videos.isNotEmpty() } -> "shelf"
        discoverVideos.isNotEmpty() -> "discover"
        else -> null
    }
    val firstNonEmptyShelfIndex = channelShelves.indexOfFirst { (_, videos) -> videos.isNotEmpty() }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header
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
                if (hasNewVideosAvailable) {
                    Spacer(Modifier.weight(1f))
                    TvPrimaryButton(onClick = onRefresh) {
                        Text(text = stringResource(R.string.new_videos_available_badge))
                    }
                }
            }
        }

        item(key = "tv_child_app_update") {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val updateManager = remember(context) { TvAppUpdateManager.get(context) }
            val hasExtractionFailure by ExtractionHealthTracker.hasExtractionFailure.collectAsState()
            var updateStatus by remember { mutableStateOf<AppUpdateStatus>(AppUpdateStatus.Idle) }
            var isDownloading by remember { mutableStateOf(false) }
            var downloadPct by remember { mutableIntStateOf(0) }
            var notice by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(hasExtractionFailure) {
                val res = updateManager.checkForUpdate(force = hasExtractionFailure)
                if (res !is AppUpdateStatus.Idle) {
                    updateStatus = res
                }
            }

            val availableUpdate = updateStatus as? AppUpdateStatus.Available
            if (availableUpdate != null) {
                val isCached = remember(availableUpdate.info, isDownloading) {
                    updateManager.isApkCached(availableUpdate.info)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(TvSurfaceRaised)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(
                                if (availableUpdate.isUrgent) R.string.update_urgent_title else R.string.update_available_title,
                                availableUpdate.info.latestVersionName
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (availableUpdate.isUrgent) TvFocusCoral else TvPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (notice != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = notice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextSecondary,
                            )
                        }
                    }
                    if (isDownloading) {
                        Text(
                            text = stringResource(R.string.update_downloading_pct, downloadPct),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextPrimary,
                        )
                    } else {
                        TvPrimaryButton(
                            onClick = {
                                isDownloading = true
                                downloadPct = 0
                                notice = null
                                scope.launch {
                                    val res = updateManager.downloadAndInstall(availableUpdate.info) { pct ->
                                        downloadPct = pct
                                    }
                                    isDownloading = false
                                    res.onSuccess { outcome ->
                                        if (outcome == InstallOutcome.PERMISSION_REQUIRED) {
                                            notice = context.getString(R.string.update_permission_required)
                                        }
                                    }.onFailure { err ->
                                        notice = context.getString(
                                            R.string.update_failed,
                                            err.localizedMessage ?: "Error"
                                        )
                                    }
                                }
                            }
                        ) {
                            Text(
                                text = stringResource(
                                    if (isCached) R.string.update_install_ready_btn else R.string.update_now_btn
                                )
                            )
                        }
                    }
                }
            }
        }

        // Shelf 1: Continue Watching (<= 10 items)
        if (continueWatching.isNotEmpty()) {
            item(key = "continue_watching") {
                TvVideoRow(
                    title = stringResource(R.string.section_continue_watching),
                    videos = continueWatching,
                    onVideoClick = onVideoClick,
                    railVisible = railVisible,
                    onOpenRail = onOpenRail,
                    firstCardFocusRequester = if (firstFocusRow == "continue") initialFocusRequester else null,
                )
            }
        }

        // Shelf 2: Channels (Icons Row)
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
                            val channelItemKey = channel.channelKey
                                .ifBlank { channel.channelUrl }
                                .ifBlank { "channel_$index" }
                            item(key = channelItemKey) {
                                var cardModifier: Modifier = Modifier
                                if (index == 0) {
                                    cardModifier = cardModifier.openRailOnStartKey(
                                        enabled = !railVisible,
                                        onOpenRail = onOpenRail,
                                    )
                                    if (firstFocusRow == "channels" && initialFocusRequester != null) {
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

        // Shelf 3: New Videos (Keyset Paged, 20 items per page)
        if (newVideos.isNotEmpty()) {
            item(key = "new_videos") {
                TvVideoRow(
                    title = stringResource(R.string.section_new_videos),
                    videos = newVideos,
                    onVideoClick = onVideoClick,
                    railVisible = railVisible,
                    onOpenRail = onOpenRail,
                    firstCardFocusRequester = if (firstFocusRow == "new") initialFocusRequester else null,
                    showLoadMore = canLoadMore,
                    isLoadingMore = isLoadingMore,
                    onLoadMore = onLoadMore,
                )
            }
        }

        // Shelf 4 & 5: Channel Shelves (max 2 channels, <= 10 items each)
        channelShelves.forEachIndexed { index, (channel, videos) ->
            val shelfKey = channel.channelKey
                .ifBlank { channel.channelUrl }
                .ifBlank { "channel_$index" }
            item(key = "channel_shelf_${shelfKey}_$index") {
                TvVideoRow(
                    title = channel.channelName,
                    videos = videos,
                    onVideoClick = onVideoClick,
                    railVisible = railVisible,
                    onOpenRail = onOpenRail,
                    firstCardFocusRequester = if (firstFocusRow == "shelf" && index == firstNonEmptyShelfIndex) initialFocusRequester else null,
                )
            }
        }

        // Shelf 6: Discover (15-20 varied items)
        if (discoverVideos.isNotEmpty()) {
            item(key = "discover_shelf") {
                TvVideoRow(
                    title = stringResource(R.string.section_discover),
                    videos = discoverVideos,
                    onVideoClick = onVideoClick,
                    railVisible = railVisible,
                    onOpenRail = onOpenRail,
                    firstCardFocusRequester = if (firstFocusRow == "discover") initialFocusRequester else null,
                )
            }
        }

        // Load more error retry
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
