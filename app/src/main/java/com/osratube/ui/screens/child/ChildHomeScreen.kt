package com.osratube.ui.screens.child

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.config.ChildFeedConfig
import com.osratube.core.model.ChannelTarget
import com.osratube.core.update.AppUpdateStatus
import com.osratube.core.update.ExtractionHealthTracker
import com.osratube.core.update.InstallOutcome
import com.osratube.data.entity.ChildProfile
import com.osratube.data.model.FeedCardItem
import com.osratube.data.update.AppUpdateManager
import com.osratube.ui.components.AutoLoadMoreEffect
import com.osratube.ui.components.ChildAvatar
import com.osratube.ui.components.LoadMoreButton
import com.osratube.ui.components.VideoStackedCard
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.components.videoRowPalette
import com.osratube.ui.theme.*
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

@Composable
fun ChildHomeScreen(
    state: ChildHomeState,
    gridState: LazyGridState,
    activeProfile: ChildProfile?,
    onSwitchAccount: () -> Unit,
    onVideoClick: (StreamInfoItem, String) -> Unit,
    onOpenChannel: (ChannelTarget) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val updateManager = remember(context) { AppUpdateManager.get(context) }
    val hasExtractionFailure by ExtractionHealthTracker.hasExtractionFailure.collectAsState()
    var updateStatus by remember { mutableStateOf<AppUpdateStatus>(AppUpdateStatus.Idle) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var updateNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hasExtractionFailure) {
        val result = updateManager.checkForUpdate(force = hasExtractionFailure)
        if (result !is AppUpdateStatus.Idle) {
            updateStatus = result
        }
    }

    LaunchedEffect(activeProfile?.id) {
        searchQuery = ""
    }

    LaunchedEffect(state.hasNewVideosAvailable, gridState.firstVisibleItemIndex) {
        if (state.hasNewVideosAvailable && gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0) {
            state.refresh()
        }
    }

    val videos = state.videos
    val channels = state.channels

    val channelAvatars = remember(channels) {
        channels.associate { it.channelKey to it.avatarUrl }
    }

    val visibleVideos = remember(videos, searchQuery) {
        val query = searchQuery.trim()
        videos.filter { video ->
            query.isBlank() ||
                video.title.contains(query, ignoreCase = true) ||
                video.channelName.contains(query, ignoreCase = true)
        }
    }

    AutoLoadMoreEffect(
        enabled = state.canLoadMore &&
            !state.isLoadingMore &&
            !state.loadMoreError &&
            searchQuery.isBlank() &&
            visibleVideos.isNotEmpty(),
        itemCount = visibleVideos.size,
        isNearEnd = {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= visibleVideos.size - ChildFeedConfig.AUTO_LOAD_MORE_THRESHOLD
        },
        onLoadMore = state::loadMore
    )

    Scaffold(
        containerColor = BgCream,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChildAvatar(profile = activeProfile, size = 54.dp)

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = activeProfile?.name ?: "",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onSwitchAccount() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFE3DD)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_logout),
                            contentDescription = stringResource(id = R.string.logout_child_mode),
                            tint = CoralAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val availableUpdate = updateStatus as? AppUpdateStatus.Available
            if (availableUpdate != null) {
                val isCached = remember(availableUpdate.info, isDownloadingUpdate) {
                    updateManager.isApkCached(availableUpdate.info)
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (availableUpdate.isUrgent) Color(0xFFFFEDE8) else TealLight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    id = if (availableUpdate.isUrgent) R.string.update_urgent_title else R.string.update_available_title,
                                    availableUpdate.info.latestVersionName
                                ),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (availableUpdate.isUrgent) CoralAccent else TealPrimary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            if (!isDownloadingUpdate) {
                                Button(
                                    onClick = {
                                        isDownloadingUpdate = true
                                        downloadProgress = 0
                                        updateNotice = null
                                        coroutineScope.launch {
                                            val res = updateManager.downloadAndInstall(availableUpdate.info) { pct ->
                                                downloadProgress = pct
                                            }
                                            isDownloadingUpdate = false
                                            res.onSuccess { outcome ->
                                                if (outcome == InstallOutcome.PERMISSION_REQUIRED) {
                                                    updateNotice = context.getString(R.string.update_permission_required)
                                                }
                                            }.onFailure { err ->
                                                updateNotice = context.getString(
                                                    R.string.update_failed,
                                                    err.localizedMessage ?: "Error"
                                                )
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (availableUpdate.isUrgent) CoralAccent else BlueButton
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            id = if (isCached) R.string.update_install_ready_btn else R.string.update_now_btn
                                        ),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        if (isDownloadingUpdate) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(id = R.string.update_downloading_pct, downloadProgress),
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        } else if (updateNotice != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = updateNotice.orEmpty(),
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            if (activeProfile?.searchEnabled == true && channels.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.search_videos_hint),
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = null,
                            tint = TextMuted
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    state.isInitialLoading && visibleVideos.isEmpty() -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = BlueButton)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(id = R.string.loading_feed),
                                color = TextSecondary
                            )
                        }
                    }

                    visibleVideos.isNotEmpty() -> {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(1),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 20.dp, top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(
                                items = visibleVideos,
                                key = { _, video -> "${video.channelKey}:${video.videoId}" }
                            ) { _, video ->
                                val stream = video.toStreamInfoItem()
                                val displayTitle = rememberOriginalVideoTitle(video.videoId, video.title)
                                val thumbnail = video.thumbnailUrl.ifBlank {
                                    "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg"
                                }
                                VideoStackedCard(
                                    title = displayTitle,
                                    thumbnailUrl = thumbnail,
                                    durationSeconds = video.durationSeconds,
                                    viewCount = video.viewCount,
                                    backgroundColor = videoRowPalette(video.videoId),
                                    onClick = {
                                        onVideoClick(stream, video.channelUrl)
                                    },
                                    channelName = video.channelName,
                                    channelAvatarUrl = channelAvatars[video.channelKey].orEmpty(),
                                    onChannelClick = {
                                        onOpenChannel(
                                            ChannelTarget(
                                                channelUrl = video.channelUrl,
                                                channelName = video.channelName,
                                                channelKey = video.channelKey,
                                                avatarUrl = channelAvatars[video.channelKey].orEmpty(),
                                                subscriberCount = -1
                                            )
                                        )
                                    }
                                )
                            }

                            if (state.canLoadMore || state.isLoadingMore) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    LoadMoreButton(
                                        isLoading = state.isLoadingMore,
                                        onClick = state::loadMore
                                    )
                                }
                            }

                            if (state.loadMoreError && !state.isLoadingMore) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TextButton(onClick = state::loadMore) {
                                            Text(
                                                text = stringResource(id = R.string.retry),
                                                color = BlueButton,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    state.errorMessage != null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    id = R.string.feed_load_failed,
                                    state.errorMessage ?: ""
                                ),
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = state::refresh,
                                colors = ButtonDefaults.buttonColors(containerColor = BlueButton)
                            ) {
                                Text(text = stringResource(id = R.string.retry))
                            }
                        }
                    }

                    channels.isEmpty() -> {
                        Text(
                            text = stringResource(id = R.string.no_approved_channels),
                            textAlign = TextAlign.Center,
                            color = TextMuted
                        )
                    }

                    searchQuery.isNotBlank() -> {
                        Text(
                            text = stringResource(id = R.string.no_search_results),
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }

                    state.isSyncing -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = BlueButton)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(id = R.string.loading_feed),
                                color = TextSecondary
                            )
                        }
                    }

                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    id = R.string.registered_channels_info,
                                    channels.joinToString { it.channelName }
                                ),
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = state::refresh,
                                colors = ButtonDefaults.buttonColors(containerColor = BlueButton)
                            ) {
                                Text(text = stringResource(id = R.string.retry))
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.hasNewVideosAvailable && visibleVideos.isNotEmpty() && gridState.firstVisibleItemIndex > 0,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it }
                    ) {
                        Surface(
                            onClick = {
                                state.refresh()
                                coroutineScope.launch {
                                    gridState.animateScrollToItem(0)
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = BlueButton,
                            contentColor = Color.White,
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = stringResource(id = R.string.new_videos_available_badge),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun FeedCardItem.toStreamInfoItem(): StreamInfoItem {
    return StreamInfoItem(
        ServiceList.YouTube.serviceId,
        videoUrl,
        title,
        StreamType.VIDEO_STREAM
    ).apply {
        duration = durationSeconds
        uploaderName = this@toStreamInfoItem.channelName
        uploaderUrl = this@toStreamInfoItem.channelUrl
        viewCount = this@toStreamInfoItem.viewCount
        textualUploadDate = this@toStreamInfoItem.uploadDateText
        thumbnails = if (this@toStreamInfoItem.thumbnailUrl.isNotBlank()) {
            listOf(
                Image(
                    this@toStreamInfoItem.thumbnailUrl,
                    0,
                    0,
                    Image.ResolutionLevel.UNKNOWN
                )
            )
        } else {
            emptyList()
        }
    }
}
