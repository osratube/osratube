package com.osratube.ui.screens.playlist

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import coil.compose.AsyncImage
import com.osratube.R
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoritePlaylist
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.ui.components.AutoLoadMoreEffect
import com.osratube.ui.components.LoadMoreButton
import com.osratube.ui.screens.channel.components.ChildChannelVideoRow
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.CoralAccent
import com.osratube.ui.theme.PastelBlue
import com.osratube.ui.theme.PastelButter
import com.osratube.ui.theme.PastelLavender
import com.osratube.ui.theme.PastelMint
import com.osratube.ui.theme.PastelSky
import com.osratube.ui.theme.PastelYellow
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TealSubtle
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary
import com.osratube.ui.theme.TextWhite
import kotlinx.coroutines.launch

@Composable
fun PlaylistDetailScreen(
    playlist: ChannelPlaylistUi,
    header: ChannelHeaderUi,
    activeProfile: ChildProfile,
    onBack: () -> Unit,
    onPlayAll: (List<ChannelVideoUi>) -> Unit,
    onPlayVideo: (List<ChannelVideoUi>, Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember(context) { AppDatabase.getDatabase(context) }
    val videoLibraryDao = remember(database) { database.videoLibraryDao() }
    val repository = remember(database) {
        ChannelScreenRepository(
            channelDao = database.channelDao(),
            videoLibraryDao = database.videoLibraryDao(),
            extractor = NewPipeVideoExtractor
        )
    }
    val state = remember(playlist.url, activeProfile.id) {
        PlaylistDetailState(
            playlist = playlist,
            header = header,
            repository = repository,
            channelDao = database.channelDao(),
            scope = scope,
            profileId = activeProfile.id
        )
    }

    LaunchedEffect(state) {
        state.start()
    }

    BackHandler(onBack = onBack)

    val favoriteCount by videoLibraryDao
        .observeFavoritePlaylistCount(playlist.url, activeProfile.id)
        .collectAsState(initial = 0)
    val isLiked = favoriteCount > 0

    val channels by database.channelDao()
        .getChannelsForProfile(activeProfile.id)
        .collectAsState(initial = emptyList())
    val approvedUrls = channels.map { normalizeChannelUrl(it.channelUrl) }.toSet()
    val approvedKeys = channels
        .mapNotNull { channel ->
            channel.channelKey.ifBlank {
                canonicalChannelKeyFromUrl(channel.channelUrl).orEmpty()
            }.takeIf { it.isNotBlank() }
        }
        .toSet()
    fun selectPlayableVideos(videos: List<ChannelVideoUi>): List<ChannelVideoUi> {
        return videos
            .filterNot { it.videoId in state.blockedIds }
            .filter { video ->
                val key = canonicalChannelKeyFromUrl(video.channelUrl)
                normalizeChannelUrl(video.channelUrl) in approvedUrls ||
                    (key != null && key in approvedKeys)
            }
    }

    val visibleVideos = selectPlayableVideos(state.videos)
    val listState = rememberLazyListState()

    AutoLoadMoreEffect(
        enabled = state.canLoadMore &&
            state.isLoadingMore.not() &&
            !state.isPreparingAll &&
            visibleVideos.isNotEmpty(),
        itemCount = visibleVideos.size,
        isNearEnd = {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= visibleVideos.size - 3
        },
        onLoadMore = state::loadMore
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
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
                text = stringResource(id = R.string.playlists_title),
                modifier = Modifier.weight(1f),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        when {
            state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TealPrimary)
            }

            state.errorMessage != null && visibleVideos.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(onClick = state::retry) {
                        Text(
                            text = stringResource(id = R.string.retry),
                            color = TealPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            else -> Column(modifier = Modifier.fillMaxSize()) {
                PlaylistHeaderCard(
                    playlist = playlist,
                    header = header,
                    isLiked = isLiked,
                    onToggleLike = {
                        scope.launch {
                            if (isLiked) {
                                videoLibraryDao.deleteFavoritePlaylist(
                                    playlist.url,
                                    activeProfile.id
                                )
                            } else {
                                videoLibraryDao.upsertFavoritePlaylist(
                                    FavoritePlaylist(
                                        playlistUrl = playlist.url,
                                        profileId = activeProfile.id,
                                        name = playlist.name,
                                        channelName = header.channelName
                                            .ifBlank { playlist.channelName },
                                        channelUrl = header.channelUrl,
                                        thumbnailUrl = playlist.thumbnailUrl,
                                        videoCount = playlist.videoCount
                                    )
                                )
                            }
                        }
                    },
                    canPlayAll = visibleVideos.isNotEmpty() && !state.isPreparingAll,
                    isPreparingAll = state.isPreparingAll,
                    onPlayAll = {
                        state.prepareAll { allVideos ->
                            onPlayAll(selectPlayableVideos(allVideos))
                        }
                    }
                )

                if (visibleVideos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.no_playlist_videos),
                            color = TextSecondary,
                            fontSize = 15.sp
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 20.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            items = visibleVideos,
                            key = { _, video -> video.videoId }
                        ) { index, video ->
                            val usesParentAvatar =
                                normalizeChannelUrl(video.channelUrl) ==
                                    normalizeChannelUrl(header.channelUrl)
                            ChildChannelVideoRow(
                                video = video,
                                channelAvatarUrl = if (usesParentAvatar) header.avatarUrl else "",
                                backgroundColor = playlistPalette(index),
                                onPlay = { onPlayVideo(visibleVideos, index) }
                            )
                        }

                        if (state.canLoadMore || state.isLoadingMore || state.isPreparingAll) {
                            item {
                                LoadMoreButton(
                                    isLoading = state.isLoadingMore || state.isPreparingAll,
                                    onClick = state::loadMore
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
private fun PlaylistHeaderCard(
    playlist: ChannelPlaylistUi,
    header: ChannelHeaderUi,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    canPlayAll: Boolean,
    isPreparingAll: Boolean,
    onPlayAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(BgWhite)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TealSubtle),
                contentAlignment = Alignment.Center
            ) {
                if (playlist.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = playlist.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_playlist),
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChannelAvatar(
                        imageUrl = header.avatarUrl,
                        name = header.channelName,
                        size = 22.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = header.channelName.ifBlank { playlist.channelName },
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        id = R.string.video_count_label,
                        playlist.videoCount
                    ),
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onPlayAll,
                enabled = canPlayAll,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlueButton,
                    contentColor = TextWhite
                )
            ) {
                if (isPreparingAll) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = TextWhite
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.loading_more),
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_play),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.play_all),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isLiked) CoralAccent.copy(alpha = 0.14f) else PastelBlue)
                    .clickable(onClick = onToggleLike)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(
                        id = if (isLiked) R.drawable.ic_favorite else R.drawable.ic_favorite_border
                    ),
                    contentDescription = null,
                    tint = if (isLiked) CoralAccent else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isLiked) {
                        stringResource(id = R.string.liked)
                    } else {
                        stringResource(id = R.string.like)
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLiked) CoralAccent else TextSecondary
                )
            }
        }
    }
}

private fun playlistPalette(index: Int): androidx.compose.ui.graphics.Color {
    val colors = listOf(
        PastelSky,
        PastelButter,
        PastelMint,
        PastelLavender,
        PastelYellow,
        PastelBlue
    )
    return colors[index % colors.size]
}
