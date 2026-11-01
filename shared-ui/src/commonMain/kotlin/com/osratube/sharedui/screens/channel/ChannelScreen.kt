package com.osratube.sharedui.screens.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.core.extractor.PageToken
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.sharedui.components.NetworkImage
import com.osratube.sharedui.layout.LocalOsraWindowSizeClass
import com.osratube.sharedui.layout.OsraWindowSizeClass
import com.osratube.sharedui.resources.*
import com.osratube.sharedui.screens.parent.formatDuration
import com.osratube.sharedui.screens.player.PlayableVideo
import com.osratube.sharedui.screens.player.toPlayableVideo
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.PastelBlue
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ChannelScreen(
    target: ChannelTarget,
    profileId: String,
    repository: ChannelScreenRepository,
    canApprove: Boolean = true,
    blockedVideoIds: Set<String> = emptySet(),
    onOpenPlaylist: ((ChannelPlaylistUi, ChannelHeaderUi) -> Unit)? = null,
    onPlayVideo: (PlayableVideo) -> Unit = {},
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val compact = LocalOsraWindowSizeClass.current == OsraWindowSizeClass.Compact
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var header by remember { mutableStateOf<ChannelHeaderUi?>(null) }
    var videos by remember { mutableStateOf<List<ChannelVideoUi>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<ChannelPlaylistUi>>(emptyList()) }
    var videoSource by remember { mutableStateOf<PageToken?>(null) }
    var playlistSource by remember { mutableStateOf<PageToken?>(null) }
    var isApproved by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            isLoading = true
            error = null
            try {
                val page = repository.fetchInitial(target, includePlaylists = true)
                header = page.header
                videos = page.videos
                playlists = page.playlists
                videoSource = page.source
                playlistSource = page.playlistsSource
                isApproved = if (canApprove) {
                    repository.isChannelApproved(
                        profileId = profileId,
                        target = target,
                        header = page.header
                    )
                } else {
                    false
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Error"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(target, profileId) {
        load()
    }

    fun approve() {
        val resolved = header ?: return
        scope.launch {
            try {
                repository.approveChannel(
                    profileId = profileId,
                    target = target,
                    header = resolved
                )
                isApproved = true
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Error"
            }
        }
    }

    fun loadMoreVideos() {
        val currentHeader = header ?: return
        val source = videoSource ?: return
        if (isLoadingMore) return
        isLoadingMore = true
        scope.launch {
            try {
                val result = repository.fetchMore(currentHeader, source)
                videos = (videos + result.first).distinctBy { it.videoId }
                videoSource = result.second
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Error"
            } finally {
                isLoadingMore = false
            }
        }
    }

    fun loadMorePlaylists() {
        val source = playlistSource ?: return
        if (isLoadingMore) return
        isLoadingMore = true
        scope.launch {
            try {
                val result = repository.fetchMorePlaylists(source)
                playlists = (playlists + result.first).distinctBy { it.url }
                playlistSource = result.second
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Error"
            } finally {
                isLoadingMore = false
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Column(
            modifier = Modifier.fillMaxSize().padding(if (compact) 16.dp else 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_arrow_back),
                        contentDescription = stringResource(Res.string.back),
                        tint = TextPrimary
                    )
                }
                Text(
                    text = header?.channelName ?: target.channelName,
                    fontSize = if (compact) 22.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (canApprove) {
                    if (isApproved) {
                        Surface(color = TealLight, shape = RoundedCornerShape(50)) {
                            Text(
                                text = stringResource(Res.string.approved_channel),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                fontSize = 12.sp,
                                color = TealPrimary
                            )
                        }
                    } else {
                        Button(
                            onClick = ::approve,
                            enabled = header != null
                        ) {
                            Text(stringResource(Res.string.approve_channel))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when {
                isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TealPrimary)
                }

                error != null -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = error.orEmpty(),
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = ::load) {
                        Text(stringResource(Res.string.retry))
                    }
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    val currentHeader = header
                    if (currentHeader != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = BgWhite)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NetworkImage(
                                    url = currentHeader.avatarUrl,
                                    contentDescription = currentHeader.channelName,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape),
                                    fallback = {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(PastelBlue),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = currentHeader.channelName
                                                    .firstOrNull()?.toString().orEmpty(),
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TealPrimary
                                            )
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentHeader.channelName,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = stringResource(
                                            Res.string.subscribers_count,
                                            currentHeader.subscriberCount.toString()
                                        ),
                                        fontSize = 12.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                    }

                    Text(
                        text = stringResource(Res.string.channel_videos),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val visibleVideos = videos.filterNot { it.videoId in blockedVideoIds }
                    if (visibleVideos.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.no_videos),
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                    } else {
                        visibleVideos.forEach { video ->
                            VideoRow(
                                video = video,
                                compact = compact,
                                onClick = { onPlayVideo(video.toPlayableVideo()) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        if (videoSource != null) {
                            Button(
                                onClick = ::loadMoreVideos,
                                enabled = !isLoadingMore
                            ) {
                                Text(stringResource(Res.string.load_more))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = stringResource(Res.string.channel_playlists),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (playlists.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.no_playlists),
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                    } else {
                        val openPlaylist = onOpenPlaylist
                        val playlistHeader = header
                        playlists.forEach { playlist ->
                            PlaylistRow(
                                playlist = playlist,
                                compact = compact,
                                onClick = if (openPlaylist != null && playlistHeader != null) {
                                    { openPlaylist(playlist, playlistHeader) }
                                } else {
                                    null
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        if (playlistSource != null) {
                            Button(
                                onClick = ::loadMorePlaylists,
                                enabled = !isLoadingMore
                            ) {
                                Text(stringResource(Res.string.load_more))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoRow(
    video: ChannelVideoUi,
    compact: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(if (compact) 96.dp else 120.dp)
                    .height(if (compact) 54.dp else 68.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TealLight),
                contentAlignment = Alignment.Center
            ) {
                val thumbnail = video.thumbnailUrl.ifBlank {
                    "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg"
                }
                NetworkImage(
                    url = thumbnail,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize(),
                    fallback = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_play),
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = video.channelName,
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
            Text(
                text = formatDuration(video.durationSeconds),
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: ChannelPlaylistUi,
    compact: Boolean,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(if (compact) 80.dp else 96.dp)
                    .height(if (compact) 45.dp else 54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TealLight),
                contentAlignment = Alignment.Center
            ) {
                NetworkImage(
                    url = playlist.thumbnailUrl,
                    contentDescription = playlist.name,
                    modifier = Modifier.fillMaxSize(),
                    fallback = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_playlist),
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        Res.string.video_count_label,
                        playlist.videoCount
                    ),
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        }
    }
}
