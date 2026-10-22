package com.osratube.ui.screens.child

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.config.ChildFeedConfig
import com.osratube.core.model.ChannelTarget
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.ChildProfile
import com.osratube.ui.components.AutoLoadMoreEffect
import com.osratube.ui.components.LoadMoreButton
import com.osratube.ui.theme.*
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

    LaunchedEffect(activeProfile?.id) {
        searchQuery = ""
    }

    val videos = state.videos
    val channels = state.channels
    val cardPastels = listOf(PastelYellow, PastelMint, PastelMint, PastelYellow, PastelLavender, PastelMint)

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
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .border(3.dp, RingPink, CircleShape)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFEBEE)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_child),
                            contentDescription = activeProfile?.name,
                            tint = RingPink,
                            modifier = Modifier.size(30.dp)
                        )
                    }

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
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 20.dp, top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(
                                items = visibleVideos,
                                key = { _, video -> "${video.channelKey}:${video.videoId}" }
                            ) { index, video ->
                                val pastelColor = cardPastels[index % cardPastels.size]
                                val stream = video.toStreamInfoItem()
                                ChildVideoGridCard(
                                    video = stream,
                                    bgColor = pastelColor,
                                    onClick = {
                                        onVideoClick(stream, video.channelUrl)
                                    },
                                    onChannelClick = {
                                        onOpenChannel(
                                            ChannelTarget(
                                                channelUrl = video.channelUrl,
                                                channelName = video.channelName,
                                                channelKey = video.channelKey,
                                                avatarUrl = channels
                                                    .firstOrNull { it.channelKey == video.channelKey }
                                                    ?.avatarUrl
                                                    .orEmpty(),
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
            }
        }
    }
}

private fun ChannelVideo.toStreamInfoItem(): StreamInfoItem {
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
