package com.osratube.ui.screens.channel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.ui.components.AutoLoadMoreEffect
import com.osratube.ui.components.LoadMoreButton
import com.osratube.ui.components.videoRowPalette
import com.osratube.ui.screens.channel.components.ChildChannelVideoRow
import com.osratube.ui.screens.channel.components.ChannelPlaylistRow
import com.osratube.ui.screens.channel.components.ParentChannelVideoRow
import com.osratube.ui.screens.channel.dialogs.ChooseChildDialog
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.screens.parent.childdetails.components.formatCompactCount
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.BorderNeutral
import com.osratube.ui.theme.CoralAccent
import com.osratube.ui.theme.RingBlue
import com.osratube.ui.theme.TealLight
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary
import com.osratube.ui.theme.TextWhite
import com.osratube.worker.ChannelIndexScheduler

@Composable
fun ChannelScreen(
    target: ChannelTarget,
    mode: ChannelScreenMode,
    onBack: () -> Unit,
    onExitParentMode: () -> Unit,
    onPlayVideo: (ChannelVideoUi, String) -> Unit,
    onOpenPlaylist: (ChannelPlaylistUi, ChannelHeaderUi) -> Unit = { _, _ -> },
    videoListState: LazyListState? = null
) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getDatabase(context) }
    val channelDao = remember(database) { database.channelDao() }
    val repository = remember(database) {
        ChannelScreenRepository(
            channelDao = database.channelDao(),
            videoLibraryDao = database.videoLibraryDao(),
            extractor = NewPipeVideoExtractor
        )
    }
    val scope = rememberCoroutineScope()
    val profiles by channelDao.getAllProfiles().collectAsState(initial = emptyList())

    val state = remember(target.channelUrl, mode) {
        ChannelScreenState(
            target = target,
            mode = mode,
            repository = repository,
            channelDao = channelDao,
            scope = scope,
            onChannelApproved = {
                ChannelIndexScheduler.triggerRoundNow(context)
            }
        )
    }

    LaunchedEffect(state) {
        state.start()
    }

    BackHandler(onBack = onBack)

    val fallbackVideoListState = rememberLazyListState()
    val resolvedVideoListState = videoListState ?: fallbackVideoListState
    val visibleVideos = state.videos.filterNot { it.videoId in state.blockedIds }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
    ) {
        ChannelTopBar(
            isChildMode = state.isChildMode,
            onBack = onBack,
            onExit = onExitParentMode
        )

        when {
            state.accessDenied -> ChannelAccessDenied()

            state.isChildMode -> ChildChannelContent(
                state = state,
                visibleVideos = visibleVideos,
                videoListState = resolvedVideoListState,
                onPlayVideo = onPlayVideo,
                onOpenPlaylist = onOpenPlaylist
            )

            else -> ParentChannelContent(
                state = state,
                visibleVideos = visibleVideos,
                videoListState = resolvedVideoListState,
                onPlayVideo = onPlayVideo
            )
        }
    }

    if (state.showChildPicker) {
        ChooseChildDialog(
            profiles = profiles,
            onSelect = state::selectChild,
            onDismiss = state::dismissChildPicker
        )
    }
}

private enum class ChannelContentTab {
    VIDEOS,
    PLAYLISTS
}

@Composable
private fun ChildChannelContent(
    state: ChannelScreenState,
    visibleVideos: List<ChannelVideoUi>,
    videoListState: LazyListState,
    onPlayVideo: (ChannelVideoUi, String) -> Unit,
    onOpenPlaylist: (ChannelPlaylistUi, ChannelHeaderUi) -> Unit
) {
    var selectedTab by rememberSaveable(state.target.channelUrl) {
        mutableStateOf(ChannelContentTab.VIDEOS)
    }
    val playlistListState = rememberLazyListState()

    AutoLoadMoreEffect(
        enabled = selectedTab == ChannelContentTab.VIDEOS &&
            state.canLoadMore &&
            !state.isLoadingMore &&
            visibleVideos.isNotEmpty(),
        itemCount = visibleVideos.size,
        isNearEnd = {
            val lastVisible = videoListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= visibleVideos.size - 3
        },
        onLoadMore = state::loadMore
    )

    AutoLoadMoreEffect(
        enabled = selectedTab == ChannelContentTab.PLAYLISTS &&
            state.canLoadMorePlaylists &&
            !state.isLoadingMorePlaylists &&
            state.playlists.isNotEmpty(),
        itemCount = state.playlists.size,
        isNearEnd = {
            val lastVisible = playlistListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= state.playlists.size - 3
        },
        onLoadMore = state::loadMorePlaylists
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ChildChannelHeader(
            name = state.header.channelName,
            avatarUrl = state.header.avatarUrl,
            subscriberCount = state.header.subscriberCount
        )

        ChannelContentTabs(
            selectedTab = selectedTab,
            onSelect = { selectedTab = it }
        )

        when (selectedTab) {
            ChannelContentTab.VIDEOS -> {
                when {
                    state.isLoading && visibleVideos.isEmpty() -> LoadingBox()

                    state.errorMessage != null && visibleVideos.isEmpty() -> {
                        ChannelErrorCard(
                            message = state.errorMessage.orEmpty(),
                            onRetry = state::retry
                        )
                    }

                    visibleVideos.isEmpty() -> {
                        EmptyChannelMessage(stringResource(id = R.string.no_channel_videos))
                    }

                    else -> LazyColumn(
                        state = videoListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(
                            items = visibleVideos,
                            key = { it.videoId }
                        ) { video ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                                ChildChannelVideoRow(
                                    video = video,
                                    channelAvatarUrl = state.header.avatarUrl,
                                    backgroundColor = videoRowPalette(video.videoId),
                                    onPlay = { onPlayVideo(video, state.header.channelUrl) }
                                )
                            }
                        }

                        if (state.canLoadMore || state.isLoadingMore) {
                            item {
                                LoadMoreButton(
                                    isLoading = state.isLoadingMore,
                                    onClick = state::loadMore
                                )
                            }
                        }
                    }
                }
            }

            ChannelContentTab.PLAYLISTS -> {
                when {
                    state.isLoading && state.playlists.isEmpty() -> LoadingBox()

                    state.playlists.isEmpty() -> {
                        EmptyChannelMessage(stringResource(id = R.string.no_channel_playlists))
                    }

                    else -> LazyColumn(
                        state = playlistListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(
                            items = state.playlists,
                            key = { it.url }
                        ) { playlist ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                                ChannelPlaylistRow(
                                    playlist = playlist,
                                    onClick = { onOpenPlaylist(playlist, state.header) }
                                )
                            }
                        }

                        if (state.canLoadMorePlaylists || state.isLoadingMorePlaylists) {
                            item {
                                LoadMoreButton(
                                    isLoading = state.isLoadingMorePlaylists,
                                    onClick = state::loadMorePlaylists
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
private fun ChannelContentTabs(
    selectedTab: ChannelContentTab,
    onSelect: (ChannelContentTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ChannelContentTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) BlueButton else BgWhite)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(
                        id = if (tab == ChannelContentTab.VIDEOS) {
                            R.string.videos_tab
                        } else {
                            R.string.playlists_title
                        }
                    ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) TextWhite else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ParentChannelContent(
    state: ChannelScreenState,
    visibleVideos: List<ChannelVideoUi>,
    videoListState: LazyListState,
    onPlayVideo: (ChannelVideoUi, String) -> Unit
) {
    AutoLoadMoreEffect(
        enabled = state.canLoadMore && !state.isLoadingMore && visibleVideos.isNotEmpty(),
        itemCount = visibleVideos.size,
        isNearEnd = {
            val lastVisible = videoListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= visibleVideos.size - 3
        },
        onLoadMore = state::loadMore
    )

    LazyColumn(
        state = videoListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            ParentChannelHeader(
                name = state.header.channelName,
                avatarUrl = state.header.avatarUrl,
                subscriberCount = state.header.subscriberCount,
                isApproved = state.approvedForSelected,
                isApproving = state.isApproving,
                onApprove = state::requestApprove
            )
        }

        item {
            SectionTitle(stringResource(id = R.string.latest_videos))
        }

        if (state.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TealPrimary)
                }
            }
        } else if (visibleVideos.isEmpty() && state.errorMessage == null) {
            item {
                EmptyChannelMessage(stringResource(id = R.string.no_channel_videos))
            }
        }

        if (state.errorMessage != null && visibleVideos.isEmpty() && !state.isLoading) {
            item {
                ChannelErrorCard(
                    message = state.errorMessage.orEmpty(),
                    onRetry = state::retry
                )
            }
        }

        items(
            items = visibleVideos,
            key = { it.videoId }
        ) { video ->
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                ParentChannelVideoRow(
                    video = video,
                    channelAvatarUrl = state.header.avatarUrl,
                    onPlay = { onPlayVideo(video, state.header.channelUrl) },
                    onBlock = { state.requestBlock(video) }
                )
            }
        }

        if (visibleVideos.isNotEmpty() && (state.canLoadMore || state.isLoadingMore)) {
            item {
                LoadMoreButton(
                    isLoading = state.isLoadingMore,
                    onClick = state::loadMore
                )
            }
        }
    }
}

@Composable
private fun LoadingBox() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = TealPrimary)
    }
}

@Composable
private fun ChannelTopBar(
    isChildMode: Boolean,
    onBack: () -> Unit,
    onExit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                painter = painterResource(id = R.drawable.ic_arrow_back),
                contentDescription = stringResource(id = R.string.back),
                tint = TextPrimary
            )
        }

        Text(
            text = if (isChildMode) "" else stringResource(id = R.string.channel_title),
            modifier = Modifier.weight(1f),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (!isChildMode) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFE3DD))
                    .clickable(onClick = onExit),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_logout),
                    contentDescription = stringResource(id = R.string.exit_parent_mode),
                    tint = CoralAccent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun ParentChannelHeader(
    name: String,
    avatarUrl: String,
    subscriberCount: Long,
    isApproved: Boolean,
    isApproving: Boolean,
    onApprove: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ChannelAvatar(
            imageUrl = avatarUrl,
            name = name,
            size = 92.dp,
            ringColor = RingBlue
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = name,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )

        if (subscriberCount >= 0) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(
                    id = R.string.subscribers_count,
                    formatCompactCount(subscriberCount)
                ),
                fontSize = 14.sp,
                color = TextMuted
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        OutlinedButton(
            onClick = onApprove,
            enabled = !isApproved && !isApproving,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(
                1.5.dp,
                if (isApproved) BorderNeutral else TealPrimary
            ),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                containerColor = if (isApproved) BgWhite else TealLight,
                contentColor = if (isApproved) TextMuted else TealPrimary
            )
        ) {
            if (isApproving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = TealPrimary
                )
            } else {
                Text(
                    text = stringResource(
                        id = if (isApproved) R.string.btn_approved else R.string.btn_approve
                    ),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ChildChannelHeader(
    name: String,
    avatarUrl: String,
    subscriberCount: Long
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChannelAvatar(
            imageUrl = avatarUrl,
            name = name,
            size = 46.dp,
            ringColor = RingBlue
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = name,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subscriberCount >= 0) {
                Text(
                    text = stringResource(
                        id = R.string.subscribers_count,
                        formatCompactCount(subscriberCount)
                    ),
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    )
}

@Composable
private fun EmptyChannelMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            fontSize = 15.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ChannelErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(BgWhite)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            fontSize = 14.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(id = R.string.retry),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(TealLight)
                .clickable(onClick = onRetry)
                .padding(horizontal = 18.dp, vertical = 9.dp),
            color = TealPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun ChannelAccessDenied() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(id = R.string.channel_access_denied),
            fontSize = 16.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
