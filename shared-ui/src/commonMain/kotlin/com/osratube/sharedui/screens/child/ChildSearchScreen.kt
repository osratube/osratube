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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.core.extractor.SearchResults
import com.osratube.core.extractor.SearchVideo
import com.osratube.core.extractor.VideoExtractor
import com.osratube.core.model.ChannelTarget
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.local.VideoLibraryDao
import com.osratube.data.repository.LocalSearchEngine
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ChildSearchScreen(
    profileId: String = "",
    approvedChannels: List<AllowedChannel>,
    blockedVideoIds: Set<String>,
    extractor: VideoExtractor,
    videoLibraryDao: VideoLibraryDao? = null,
    onOpenChannel: (ChannelTarget) -> Unit,
    onPlayVideo: (PlayableVideo) -> Unit
) {
    val scope = rememberCoroutineScope()
    val compact = LocalOsraWindowSizeClass.current == OsraWindowSizeClass.Compact
    val localSearchEngine = remember(videoLibraryDao) { videoLibraryDao?.let { LocalSearchEngine(it) } }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchVideo>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var onlineSearchPerformed by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun searchOnline() {
        val clean = query.trim()
        if (clean.isBlank() || isSearchingOnline) return
        isSearchingOnline = true
        onlineSearchPerformed = true
        scope.launch {
            try {
                val info = withContext(Dispatchers.Default) {
                    extractor.search(clean)
                }
                val onlineVideos = info.videos
                    .filterNot { it.isShort || it.videoUrl.contains("/shorts/") }
                    .filterNot { it.videoId in blockedVideoIds }
                    .filter { video ->
                        approvedChannels.any { it.matches(video.channelUrl) }
                    }
                    .distinctBy { it.videoUrl }
                val currentIds = results.map { it.videoId }.toSet()
                results = results + onlineVideos.filterNot { it.videoId in currentIds }
            } catch (_: Exception) {
            } finally {
                isSearchingOnline = false
            }
        }
    }

    fun search() {
        val clean = query.trim()
        if (clean.isBlank() || isSearching) return
        isSearching = true
        hasSearched = true
        failed = false
        onlineSearchPerformed = false
        scope.launch {
            try {
                if (localSearchEngine != null && profileId.isNotBlank()) {
                    val localMatches = withContext(Dispatchers.Default) {
                        localSearchEngine.search(profileId = profileId, rawQuery = clean)
                    }
                    val avatars = approvedChannels.associate { it.channelKey to it.thumbnailUrl }
                    results = localMatches.map { cv ->
                        cv.toSearchVideo(avatars[cv.channelKey].orEmpty())
                    }
                } else {
                    val info = withContext(Dispatchers.Default) {
                        extractor.search(clean)
                    }
                    results = info.videos
                        .filterNot { it.isShort || it.videoUrl.contains("/shorts/") }
                        .filterNot { it.videoId in blockedVideoIds }
                        .filter { video ->
                            approvedChannels.any { it.matches(video.channelUrl) }
                        }
                        .distinctBy { it.videoUrl }
                    onlineSearchPerformed = true
                }
            } catch (_: Exception) {
                results = emptyList()
                failed = true
            } finally {
                isSearching = false
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Column(
            modifier = Modifier.fillMaxSize().padding(
                horizontal = if (compact) 16.dp else 28.dp,
                vertical = if (compact) 14.dp else 20.dp
            )
        ) {
            Text(
                text = stringResource(Res.string.nav_search),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))
            ChildSearchControls(
                query = query,
                compact = compact,
                onQueryChange = { query = it },
                onSearch = ::search,
                enabled = query.isNotBlank() && !isSearching
            )
            Spacer(modifier = Modifier.height(16.dp))

            when {
                isSearching -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TealPrimary)
                }

                failed -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(Res.string.search_failed),
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = ::search) {
                        Text(stringResource(Res.string.retry))
                    }
                }

                hasSearched && results.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(Res.string.search_no_results),
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                    if (!onlineSearchPerformed) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = ::searchOnline,
                            enabled = !isSearchingOnline
                        ) {
                            if (isSearchingOnline) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = BgWhite
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(Res.string.search_searching_online))
                            } else {
                                Text(stringResource(Res.string.search_online))
                            }
                        }
                    }
                }

                results.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(Res.string.search_hint),
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                }

                else -> Column(modifier = Modifier.fillMaxSize()) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 300.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(results, key = { it.videoUrl }) { video ->
                            ChildSearchVideoCard(
                                video = video,
                                onClick = { onPlayVideo(video.toPlayableVideo()) },
                                onChannelClick = {
                                    onOpenChannel(
                                        ChannelTarget(
                                            channelUrl = video.channelUrl,
                                            channelName = video.channelName
                                        )
                                    )
                                }
                            )
                        }
                    }

                    if (!onlineSearchPerformed) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Button(
                                onClick = ::searchOnline,
                                enabled = !isSearchingOnline
                            ) {
                                if (isSearchingOnline) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = BgWhite
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(Res.string.search_searching_online))
                                } else {
                                    Text(stringResource(Res.string.search_online))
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
private fun ChildSearchControls(
    query: String,
    compact: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    enabled: Boolean
) {
    val field: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(Res.string.search_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = modifier
        )
    }
    if (compact) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            field(Modifier.fillMaxWidth())
            Button(
                onClick = onSearch,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(Res.string.search_action))
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            field(Modifier.weight(1f))
            Button(onClick = onSearch, enabled = enabled) {
                Text(stringResource(Res.string.search_action))
            }
        }
    }
}

@Composable
private fun ChildSearchVideoCard(
    video: SearchVideo,
    onClick: () -> Unit,
    onChannelClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite)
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
            Column(modifier = Modifier.padding(12.dp)) {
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
                    maxLines = 1,
                    modifier = Modifier.clickable { onChannelClick() }
                )
            }
        }
    }
}

private fun AllowedChannel.matches(channelUrl: String): Boolean {
    val incomingKey = canonicalChannelKeyFromUrl(channelUrl)
    val allowedKey = channelKey.ifBlank {
        canonicalChannelKeyFromUrl(this.channelUrl).orEmpty()
    }
    if (incomingKey != null && allowedKey.isNotBlank() && incomingKey == allowedKey) {
        return true
    }
    return normalizeChannelUrl(channelUrl) == normalizeChannelUrl(this.channelUrl)
}

private fun ChannelVideo.toSearchVideo(avatarUrl: String = ""): SearchVideo = SearchVideo(
    videoId = videoId,
    videoUrl = videoUrl,
    title = title,
    channelName = channelName,
    channelUrl = channelUrl,
    channelAvatarUrl = avatarUrl,
    thumbnailUrl = thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
    durationSeconds = durationSeconds,
    uploadDateText = uploadDateText,
    viewCount = viewCount,
    publishedAtEpochMs = publishedAtEpochMs,
    isShort = false
)
