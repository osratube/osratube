package com.osratube.ui.screens.parent.childdetails.tabs

import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.extractor.SearchChannel
import com.osratube.core.extractor.SearchResults
import com.osratube.core.extractor.SearchVideo
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.toChannelTarget
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.worker.ChannelIndexScheduler
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.screens.parent.childdetails.components.EmptyState
import com.osratube.ui.screens.parent.childdetails.components.PillButton
import com.osratube.ui.screens.parent.childdetails.components.PillButtonStyle
import com.osratube.ui.screens.parent.childdetails.components.SectionHeader
import com.osratube.ui.screens.parent.childdetails.components.VideoThumbnail
import com.osratube.ui.screens.parent.childdetails.components.formatCompactCount
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SearchAndAddTab(
    child: ChildProfile,
    approvedChannels: List<AllowedChannel>,
    blockedVideos: List<BlockedVideo>,
    channelDao: ChannelDao,
    onOpenChannel: (ChannelTarget) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf(SearchResults(emptyList(), emptyList())) }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var pendingApprovals by remember { mutableStateOf(setOf<String>()) }

    fun performSearch() {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank() || isSearching) return

        isSearching = true
        hasSearched = true

        scope.launch(Dispatchers.IO) {
            try {
                val searchResults = NewPipeVideoExtractor.search(cleanQuery)
                withContext(Dispatchers.Main) {
                    results = searchResults
                    isSearching = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    results = SearchResults(emptyList(), emptyList())
                    isSearching = false
                }
            }
        }
    }

    fun approveChannel(item: SearchChannel) {
        if (item.channelUrl in pendingApprovals) return
        pendingApprovals = pendingApprovals + item.channelUrl

        scope.launch(Dispatchers.IO) {
            val channelKey = resolveChannelKey(
                channelId = item.channelUrl,
                channelUrl = item.channelUrl
            )
            channelDao.insertChannel(
                AllowedChannel(
                    profileId = child.id,
                    channelId = item.channelUrl,
                    channelName = item.name,
                    channelUrl = item.channelUrl,
                    thumbnailUrl = item.thumbnailUrl,
                    videoCount = if (item.videoCount > 0) item.videoCount else 0,
                    channelKey = channelKey
                )
            )
            ChannelIndexScheduler.enqueueInitialSync(context, channelKey, item.channelUrl)
            withContext(Dispatchers.Main) {
                pendingApprovals = pendingApprovals - item.channelUrl
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_channel_approved_for_child, child.name),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun blockVideo(item: SearchVideo, videoTitle: String = item.title) {
        val videoId = item.videoId
        if (videoId.isBlank()) return

        scope.launch(Dispatchers.IO) {
            channelDao.blockVideo(
                BlockedVideo(
                    profileId = child.id,
                    videoId = videoId,
                    videoTitle = videoTitle,
                    channelName = item.channelName
                )
            )
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_video_blocked, child.name),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val channelResults = results.channels
    val videoResults = results.videos

    Column(modifier = Modifier.fillMaxSize()) {
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    text = stringResource(id = R.string.search_placeholder_channels_videos),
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
            trailingIcon = {
                if (query.isNotBlank()) {
                    TextButton(onClick = { performSearch() }) {
                        Text(
                            text = stringResource(id = R.string.search_btn),
                            color = com.osratube.ui.theme.TealPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color(0xFFF1F3F4),
                unfocusedContainerColor = Color(0xFFF1F3F4),
                disabledContainerColor = Color(0xFFF1F3F4),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { performSearch() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        )

        when {
            isSearching -> {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = com.osratube.ui.theme.TealPrimary)
                }
            }

            !hasSearched -> {
                EmptyState(text = stringResource(id = R.string.search_empty_hint), modifier = Modifier.weight(1f))
            }

            results.channels.isEmpty() && results.videos.isEmpty() -> {
                EmptyState(text = stringResource(id = R.string.search_no_results), modifier = Modifier.weight(1f))
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (channelResults.isNotEmpty()) {
                        item(key = "channels_header") {
                            SectionHeader(title = stringResource(id = R.string.section_channels))
                        }
                        items(channelResults, key = { "ch_${it.channelUrl}" }) { channel ->
                            ChannelResultRow(
                                item = channel,
                                isApproved = approvedChannels.any {
                                    it.channelUrl.contains(channel.channelUrl) ||
                                        it.channelName == channel.name
                                },
                                isPending = channel.channelUrl in pendingApprovals,
                                onApprove = { approveChannel(channel) },
                                onOpen = { onOpenChannel(channel.toChannelTarget()) }
                            )
                        }
                    }

                    if (videoResults.isNotEmpty()) {
                        item(key = "videos_header") {
                            SectionHeader(
                                title = stringResource(id = R.string.section_videos),
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                        items(videoResults, key = { "vid_${it.videoUrl}" }) { video ->
                            val isApproved = approvedChannels.any { ch ->
                                ch.channelUrl.contains(video.channelUrl) || ch.channelName == video.channelName
                            }
                            val isPending = video.channelUrl in pendingApprovals
                            VideoResultRow(
                                item = video,
                                isBlocked = blockedVideos.any { it.videoId == video.videoId },
                                isChannelApproved = isApproved,
                                isChannelPending = isPending,
                                onBlock = { title -> blockVideo(video, title) },
                                onApproveChannel = {
                                    approveChannel(
                                        SearchChannel(
                                            channelUrl = video.channelUrl,
                                            name = video.channelName,
                                            thumbnailUrl = video.channelAvatarUrl.ifBlank { video.thumbnailUrl },
                                            subscriberCount = 0L,
                                            videoCount = 0L
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelResultRow(
    item: SearchChannel,
    isApproved: Boolean,
    isPending: Boolean,
    onApprove: () -> Unit,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgWhite)
            .clickable(onClick = onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChannelAvatar(
            imageUrl = item.thumbnailUrl,
            name = item.name,
            size = 48.dp
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subscribers = formatCompactCount(item.subscriberCount)
            if (subscribers.isNotBlank()) {
                Text(
                    text = stringResource(id = R.string.subscribers_count, subscribers),
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (isApproved) {
            PillButton(
                text = stringResource(id = R.string.btn_approved),
                onClick = {},
                style = PillButtonStyle.Soft,
                enabled = false
            )
        } else {
            PillButton(
                text = stringResource(id = R.string.btn_approve),
                onClick = onApprove,
                enabled = !isPending
            )
        }
    }
}

@Composable
private fun VideoResultRow(
    item: SearchVideo,
    isBlocked: Boolean,
    isChannelApproved: Boolean,
    isChannelPending: Boolean,
    onBlock: (String) -> Unit,
    onApproveChannel: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    val videoId = item.videoId
    val displayTitle = rememberOriginalVideoTitle(videoId, item.title)
    val thumbnailUrl = item.thumbnailUrl.ifBlank {
        "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }
    val meta = listOfNotNull(
        item.channelName.takeIf { it.isNotBlank() },
        item.uploadDateText?.takeIf { it.isNotBlank() }
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgWhite)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoThumbnail(
            imageUrl = thumbnailUrl,
            durationSeconds = item.durationSeconds,
            modifier = Modifier
                .width(108.dp)
                .height(62.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (meta.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = meta,
                    fontSize = 12.sp,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (isChannelApproved) {
            PillButton(
                text = stringResource(id = R.string.btn_approved),
                onClick = {},
                style = PillButtonStyle.Soft,
                enabled = false
            )
        } else {
            PillButton(
                text = stringResource(id = R.string.btn_approve_channel),
                onClick = onApproveChannel,
                enabled = !isChannelPending
            )
        }

        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_more_vert),
                    contentDescription = null,
                    tint = TextSecondary
                )
            }

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(
                                id = if (isBlocked) R.string.already_blocked else R.string.btn_block_this_video
                            ),
                            color = if (isBlocked) TextMuted else ErrorRed,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_block),
                            contentDescription = null,
                            tint = if (isBlocked) TextMuted else ErrorRed,
                            modifier = Modifier.width(20.dp)
                        )
                    },
                    enabled = !isBlocked,
                    onClick = {
                        menuOpen = false
                        onBlock(displayTitle)
                    }
                )
            }
        }
    }
}
