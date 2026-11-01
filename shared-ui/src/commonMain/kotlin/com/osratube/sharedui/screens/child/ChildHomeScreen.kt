package com.osratube.sharedui.screens.child

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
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
import com.osratube.core.config.ChildFeedConfig
import com.osratube.core.extractor.PageToken
import com.osratube.core.model.ChannelTarget
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.ChildProfile
import com.osratube.data.repository.ChildFeedOrdering
import com.osratube.data.repository.ChildFeedStore
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.FeedChannel
import com.osratube.sharedui.components.NetworkImage
import com.osratube.sharedui.layout.LocalOsraWindowSizeClass
import com.osratube.sharedui.layout.OsraWindowSizeClass
import com.osratube.sharedui.components.ProfileAvatar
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private data class FeedCursor(
    val channel: FeedChannel,
    val source: PageToken
)

@Composable
fun ChildHomeScreen(
    profile: ChildProfile,
    store: ChildFeedStore,
    coordinator: ChildFeedSyncCoordinator,
    onOpenChannel: (ChannelTarget) -> Unit,
    onPlayVideo: (PlayableVideo) -> Unit
) {
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val compact = LocalOsraWindowSizeClass.current == OsraWindowSizeClass.Compact
    var videos by remember(profile.id) { mutableStateOf<List<ChannelVideo>>(emptyList()) }
    var channels by remember(profile.id) { mutableStateOf<List<FeedChannel>>(emptyList()) }
    var sources by remember(profile.id) { mutableStateOf<Map<String, FeedCursor>>(emptyMap()) }
    var isInitialLoading by remember(profile.id) { mutableStateOf(true) }
    var isSyncing by remember(profile.id) { mutableStateOf(false) }
    var isLoadingMore by remember(profile.id) { mutableStateOf(false) }
    var errorMessage by remember(profile.id) { mutableStateOf<String?>(null) }

    suspend fun sync(force: Boolean) {
        if (isSyncing) return
        isSyncing = true
        errorMessage = null
        try {
            channels = withContext(Dispatchers.Default) {
                store.getChannels(profile.id)
            }
            if (channels.isNotEmpty()) {
                val summary = withContext(Dispatchers.Default) {
                    coordinator.sync(profile.id, force)
                }
                channels = withContext(Dispatchers.Default) {
                    store.getChannels(profile.id)
                }
                val activeKeys = channels.map { it.channelKey }.toSet()
                val updated = sources.filterKeys { it in activeKeys }.toMutableMap()
                summary.sources.forEach { (channelKey, source) ->
                    val channel = channels.firstOrNull { it.channelKey == channelKey }
                    if (channel != null && source != null) {
                        updated[channelKey] = FeedCursor(channel, source)
                    }
                }
                sources = updated
                if (videos.isEmpty() && summary.failures.isNotEmpty()) {
                    errorMessage = summary.failures.joinToString("\n") {
                        "${it.channelName}: ${it.message}"
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "Error"
        } finally {
            isSyncing = false
            isInitialLoading = false
        }
    }

    LaunchedEffect(profile.id) {
        launch {
            store.observeFeed(profile.id).collect { feed ->
                videos = ChildFeedOrdering.order(feed)
                if (videos.isNotEmpty()) {
                    isInitialLoading = false
                }
            }
        }
        sync(force = false)
    }

    fun loadMore() {
        if (isLoadingMore || sources.isEmpty()) return
        isLoadingMore = true
        scope.launch {
            val batch = sources.entries.take(ChildFeedConfig.LOAD_MORE_CHANNELS_PER_BATCH)
            val updated = sources.toMutableMap()
            var failed = false
            for ((channelKey, cursor) in batch) {
                try {
                    val next = withContext(Dispatchers.Default) {
                        store.loadMore(cursor.channel, cursor.source)
                    }
                    updated.remove(channelKey)
                    if (next != null) {
                        updated[channelKey] = cursor.copy(source = next)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                }
            }
            sources = updated
            if (failed) {
                errorMessage = "Some channels failed to load more."
            }
            isLoadingMore = false
        }
    }

    val channelAvatars = remember(channels) {
        channels.associate { it.channelKey to it.avatarUrl }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) 16.dp else 28.dp,
                        vertical = if (compact) 14.dp else 20.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(profile = profile, size = 52.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(
                            Res.string.approved_channels_count,
                            channels.size
                        ),
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
                IconButton(onClick = { scope.launch { sync(force = true) } }) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_loop),
                        contentDescription = stringResource(Res.string.refresh),
                        tint = TealPrimary
                    )
                }
            }

            when {
                isInitialLoading && videos.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TealPrimary)
                }

                errorMessage != null && videos.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = { scope.launch { sync(force = true) } }) {
                        Text(stringResource(Res.string.retry))
                    }
                }

                videos.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(Res.string.feed_empty),
                        fontSize = 14.sp,
                        color = TextMuted
                    )
                }

                else -> LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 300.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = if (compact) 12.dp else 24.dp,
                        end = if (compact) 12.dp else 24.dp,
                        top = 2.dp,
                        bottom = 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(videos, key = { "${it.channelKey}:${it.videoId}" }) { video ->
                        FeedVideoCard(
                            video = video,
                            channelAvatarUrl = channelAvatars[video.channelKey].orEmpty(),
                            onClick = { onPlayVideo(video.toPlayableVideo()) },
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
                    if (sources.isNotEmpty() || isLoadingMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Button(
                                    onClick = ::loadMore,
                                    enabled = !isLoadingMore && !isSyncing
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

@Composable
private fun FeedVideoCard(
    video: ChannelVideo,
    channelAvatarUrl: String,
    onClick: () -> Unit,
    onChannelClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(TealLight)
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
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(TextPrimary.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = formatDuration(video.durationSeconds),
                        color = BgWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChannelClick() }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NetworkImage(
                    url = channelAvatarUrl,
                    contentDescription = video.channelName,
                    modifier = Modifier.size(30.dp).clip(CircleShape),
                    fallback = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(PastelBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = video.channelName.firstOrNull()?.toString().orEmpty(),
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                )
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
                        fontSize = 11.sp,
                        color = TextMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
