package com.osratube.sharedui.screens.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.core.extractor.SearchChannel
import com.osratube.core.extractor.SearchResults
import com.osratube.core.extractor.SearchVideo
import com.osratube.core.extractor.VideoExtractor
import com.osratube.core.model.ChannelTarget
import com.osratube.data.entity.AllowedChannel
import com.osratube.sharedui.components.NetworkImage
import com.osratube.sharedui.layout.LocalOsraWindowSizeClass
import com.osratube.sharedui.layout.OsraWindowSizeClass
import com.osratube.sharedui.screens.player.PlayableVideo
import com.osratube.sharedui.screens.player.toPlayableVideo
import com.osratube.sharedui.resources.*
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ParentSearchScreen(
    data: ParentDashboardData,
    actions: ChildManagementActions,
    extractor: VideoExtractor,
    onOpenChannel: (ChannelTarget, String) -> Unit,
    onPlayVideo: (PlayableVideo) -> Unit
) {
    val scope = rememberCoroutineScope()
    val compact = LocalOsraWindowSizeClass.current == OsraWindowSizeClass.Compact
    var selectedChildId by remember {
        mutableStateOf(data.profiles.firstOrNull()?.id.orEmpty())
    }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(SearchResults(emptyList(), emptyList())) }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(data.profiles) {
        if (data.profiles.none { it.id == selectedChildId }) {
            selectedChildId = data.profiles.firstOrNull()?.id.orEmpty()
        }
    }

    fun search() {
        val clean = query.trim()
        if (clean.isBlank() || isSearching || selectedChildId.isBlank()) return
        isSearching = true
        hasSearched = true
        failed = false
        scope.launch {
            try {
                results = withContext(Dispatchers.Default) {
                    extractor.search(clean)
                }
            } catch (_: Exception) {
                results = SearchResults(emptyList(), emptyList())
                failed = true
            } finally {
                isSearching = false
            }
        }
    }

    val approvedChannels = data.channelsByProfile[selectedChildId].orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (compact) 20.dp else 40.dp,
                vertical = if (compact) 20.dp else 32.dp
            )
    ) {
        Text(
            text = stringResource(Res.string.parent_search_title),
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (data.profiles.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_children),
                fontSize = 13.sp,
                color = TextMuted
            )
            return@Column
        }

        Text(
            text = stringResource(Res.string.select_child),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            data.profiles.forEach { profile ->
                FilterChip(
                    selected = selectedChildId == profile.id,
                    onClick = { selectedChildId = profile.id },
                    label = { Text(profile.name) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        ParentSearchControls(
            query = query,
            compact = compact,
            onQueryChange = { query = it },
            onSearch = ::search,
            enabled = query.isNotBlank() && !isSearching
        )

        Spacer(modifier = Modifier.height(18.dp))

        when {
            isSearching -> Box(
                modifier = Modifier.fillMaxWidth().padding(30.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TealPrimary)
            }

            failed -> Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.search_failed),
                    fontSize = 13.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = ::search) {
                    Text(stringResource(Res.string.retry))
                }
            }

            hasSearched &&
                results.channels.isEmpty() &&
                results.videos.isEmpty() -> Text(
                text = stringResource(Res.string.search_no_results),
                fontSize = 13.sp,
                color = TextMuted
            )

            else -> {
                if (results.channels.isNotEmpty()) {
                    Text(
                        text = stringResource(Res.string.search_channels_section),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    results.channels.forEach { channel ->
                        SearchChannelRow(
                            channel = channel,
                            selectedChildId = selectedChildId,
                            approvedChannels = approvedChannels,
                            onApprove = {
                                actions.approveChannel(selectedChildId, channel)
                            },
                            onOpen = {
                                onOpenChannel(
                                    ChannelTarget(
                                        channelUrl = channel.channelUrl,
                                        channelName = channel.name,
                                        avatarUrl = channel.thumbnailUrl,
                                        subscriberCount = channel.subscriberCount
                                    ),
                                    selectedChildId
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (results.videos.isNotEmpty()) {
                    Text(
                        text = stringResource(Res.string.search_videos_section),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    results.videos.take(20).forEach { video ->
                        SearchVideoRow(
                            video = video,
                            onClick = { onPlayVideo(video.toPlayableVideo()) },
                            onChannelClick = {
                                onOpenChannel(
                                    ChannelTarget(
                                        channelUrl = video.channelUrl,
                                        channelName = video.channelName
                                    ),
                                    selectedChildId
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}


@Composable
private fun ParentSearchControls(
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
private fun SearchChannelRow(
    channel: SearchChannel,
    selectedChildId: String,
    approvedChannels: List<AllowedChannel>,
    onApprove: () -> Unit,
    onOpen: () -> Unit
) {
    val isApproved = approvedChannels.any {
        it.channelUrl == channel.channelUrl || it.channelName == channel.name
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpen() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NetworkImage(
                url = channel.thumbnailUrl,
                contentDescription = channel.name,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape),
                fallback = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(TealLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = channel.name.firstOrNull()?.toString().orEmpty(),
                            fontWeight = FontWeight.Bold,
                            color = TealPrimary
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        Res.string.subscribers_count,
                        channel.subscriberCount.toString()
                    ),
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
            if (isApproved) {
                Surface(color = TealLight, shape = RoundedCornerShape(50)) {
                    Text(
                        text = stringResource(Res.string.approved_channel),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontSize = 11.sp,
                        color = TealPrimary
                    )
                }
            } else {
                Button(
                    onClick = onApprove,
                    enabled = selectedChildId.isNotBlank()
                ) {
                    Text(stringResource(Res.string.approve_channel))
                }
            }
        }
    }
}

@Composable
private fun SearchVideoRow(
    video: SearchVideo,
    onClick: () -> Unit,
    onChannelClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(68.dp)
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
                    fontSize = 12.sp,
                    color = TextMuted,
                    maxLines = 1,
                    modifier = Modifier.clickable { onChannelClick() }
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

internal fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    } else {
        "$minutes:${secs.toString().padStart(2, '0')}"
    }
}
