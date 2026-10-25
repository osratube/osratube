package com.osratube.sharedui.screens.playlist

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlaylistVideosScreen(
    playlist: ChannelPlaylistUi,
    header: ChannelHeaderUi,
    repository: ChannelScreenRepository,
    blockedVideoIds: Set<String>,
    onOpenChannel: (ChannelTarget) -> Unit,
    onPlayVideo: (PlayableVideo) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val compact = LocalOsraWindowSizeClass.current == OsraWindowSizeClass.Compact
    var videos by remember(playlist.url) { mutableStateOf<List<ChannelVideoUi>>(emptyList()) }
    var source by remember(playlist.url) { mutableStateOf<PageToken?>(null) }
    var isLoading by remember(playlist.url) { mutableStateOf(true) }
    var isLoadingMore by remember(playlist.url) { mutableStateOf(false) }
    var error by remember(playlist.url) { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            isLoading = true
            error = null
            try {
                val page = repository.fetchPlaylistVideos(header, playlist.url)
                videos = page.first
                source = page.second
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Error"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(playlist.url) {
        load()
    }

    fun loadMore() {
        val next = source ?: return
        if (isLoadingMore) return
        isLoadingMore = true
        scope.launch {
            try {
                val page = repository.fetchMorePlaylistVideos(header, next)
                videos = (videos + page.first).distinctBy { it.videoId }
                source = page.second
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
                    text = playlist.name,
                    fontSize = if (compact) 22.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = BgWhite)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (compact) 96.dp else 120.dp)
                            .height(if (compact) 54.dp else 68.dp)
                            .clip(RoundedCornerShape(12.dp))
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
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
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

            Spacer(modifier = Modifier.height(14.dp))

            when {
                isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TealPrimary)
                }

                error != null && videos.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(text = error.orEmpty(), fontSize = 13.sp, color = TextMuted)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = ::load) {
                        Text(stringResource(Res.string.retry))
                    }
                }

                else -> {
                    val visible = videos.filterNot { it.videoId in blockedVideoIds }
                    if (visible.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(Res.string.no_videos),
                                fontSize = 13.sp,
                                color = TextMuted
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visible, key = { it.videoId }) { video ->
                                PlaylistVideoRow(
                                    video = video,
                                    compact = compact,
                                    onClick = { onPlayVideo(video.toPlayableVideo()) }
                                )
                            }
                            if (source != null) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Button(
                                            onClick = ::loadMore,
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
        }
    }
}

@Composable
private fun PlaylistVideoRow(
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
            modifier = Modifier.fillMaxWidth().padding(10.dp),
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
            Spacer(modifier = Modifier.width(12.dp))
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
                    fontSize = 11.sp,
                    color = TextMuted,
                    maxLines = 1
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
