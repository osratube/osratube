package com.osratube.tv.ui.screens.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.osratube.core.extractor.SearchChannel
import com.osratube.core.extractor.SearchResults
import com.osratube.core.extractor.SearchVideo
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.tv.R
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.ui.components.RestoreTvDialogOpenerFocus
import com.osratube.tv.ui.components.TvAvatar
import com.osratube.tv.ui.components.TvEmptyView
import com.osratube.tv.ui.components.TvLoadingView
import com.osratube.tv.ui.components.rememberTvDialogFocusRequester
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvRemoteAvatar
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.TvVideoCard
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurface
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import androidx.compose.ui.platform.LocalContext
import com.osratube.tv.worker.ChannelIndexScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val VideoCardWidth = 198.dp

@Composable
fun TvDadSearchTab(
    profiles: List<ChildProfile>,
    channelDao: ChannelDao,
    firstFocusRequester: FocusRequester,
    previewFocusRequesterFor: (String) -> FocusRequester,
    onPlayVideo: (TvVideoItem, FocusRequester) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf(SearchResults(emptyList(), emptyList())) }

    var channelToApprove by remember { mutableStateOf<SearchChannel?>(null) }
    var videoToBlock by remember { mutableStateOf<SearchVideo?>(null) }
    var approveDialogReturnFocusRequester by remember { mutableStateOf<FocusRequester?>(null) }
    var blockDialogReturnFocusRequester by remember { mutableStateOf<FocusRequester?>(null) }
    var restoreApproveDialogFocus by remember { mutableStateOf(false) }
    var restoreBlockDialogFocus by remember { mutableStateOf(false) }

    RestoreTvDialogOpenerFocus(restoreApproveDialogFocus, approveDialogReturnFocusRequester) {
        restoreApproveDialogFocus = false
    }
    RestoreTvDialogOpenerFocus(restoreBlockDialogFocus, blockDialogReturnFocusRequester) {
        restoreBlockDialogFocus = false
    }

    fun closeApproveDialog() {
        channelToApprove = null
        restoreApproveDialogFocus = true
    }

    fun closeBlockDialog() {
        videoToBlock = null
        restoreBlockDialogFocus = true
    }

    fun executeSearch() {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank() || isSearching) return
        isSearching = true
        hasSearched = true

        scope.launch(Dispatchers.IO) {
            try {
                val results = NewPipeVideoExtractor.search(cleanQuery)
                withContext(Dispatchers.Main) {
                    searchResults = results
                    isSearching = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    searchResults = SearchResults(emptyList(), emptyList())
                    isSearching = false
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        // Title & Search Bar
        Text(
            text = stringResource(R.string.dad_search_title),
            style = MaterialTheme.typography.displaySmall,
            color = TvTextPrimary,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .focusRequester(firstFocusRequester),
            placeholder = {
                Text(
                    text = stringResource(R.string.dad_search_hint),
                    style = MaterialTheme.typography.titleMedium,
                    color = TvTextSecondary,
                )
            },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.tv_nav_search),
                    contentDescription = null,
                    tint = TvTextSecondary,
                    modifier = Modifier.size(24.dp),
                )
            },
            textStyle = MaterialTheme.typography.titleMedium.copy(color = TvTextPrimary),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { executeSearch() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TvTextPrimary,
                unfocusedTextColor = TvTextPrimary,
                focusedContainerColor = TvSurfaceRaised,
                unfocusedContainerColor = TvSurfaceRaised,
                focusedBorderColor = TvFocusCoral,
                unfocusedBorderColor = TvTextSecondary,
                cursorColor = TvFocusCoral,
            ),
        )

        Spacer(Modifier.height(20.dp))

        when {
            isSearching -> {
                TvLoadingView(message = stringResource(R.string.loading))
            }

            !hasSearched -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.dad_search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                    )
                }
            }

            searchResults.channels.isEmpty() && searchResults.videos.isEmpty() -> {
                TvEmptyView(message = stringResource(R.string.search_no_results))
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    // Channels Section
                    if (searchResults.channels.isNotEmpty()) {
                        item(key = "channels_header") {
                            Text(
                                text = stringResource(R.string.section_channels),
                                style = MaterialTheme.typography.titleLarge,
                                color = TvTextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        item(key = "channels_row") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                itemsIndexed(
                                    items = searchResults.channels,
                                    key = { index, channel ->
                                        "search_channel_${channel.channelUrl}_$index"
                                    },
                                ) { index, channel ->
                                    val approveFocusRequester = remember(channel.channelUrl, index) {
                                        FocusRequester()
                                    }
                                    DadChannelCard(
                                        channel = channel,
                                        approveFocusRequester = approveFocusRequester,
                                        onApprove = {
                                            approveDialogReturnFocusRequester = approveFocusRequester
                                            channelToApprove = channel
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Videos Section
                    if (searchResults.videos.isNotEmpty()) {
                        item(key = "videos_header") {
                            Text(
                                text = stringResource(R.string.section_videos),
                                style = MaterialTheme.typography.titleLarge,
                                color = TvTextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        itemsIndexed(
                            items = searchResults.videos,
                            key = { index, video ->
                                "search_video_${video.videoId}_$index"
                            },
                        ) { index, video ->
                            val playFocusRequester = previewFocusRequesterFor("search:${video.videoId}:$index")
                            val approveFocusRequester = remember(video.videoId, index) {
                                FocusRequester()
                            }
                            val blockFocusRequester = remember(video.videoId, index) {
                                FocusRequester()
                            }
                            DadVideoRowItem(
                                video = video,
                                playFocusRequester = playFocusRequester,
                                approveFocusRequester = approveFocusRequester,
                                blockFocusRequester = blockFocusRequester,
                                onPlay = { onPlayVideo(video.toTvVideo(), playFocusRequester) },
                                onApproveChannel = {
                                    approveDialogReturnFocusRequester = approveFocusRequester
                                    channelToApprove = SearchChannel(
                                        name = video.channelName,
                                        channelUrl = video.channelUrl,
                                        thumbnailUrl = "",
                                        subscriberCount = 0L,
                                        videoCount = 0L,
                                    )
                                },
                                onBlock = {
                                    blockDialogReturnFocusRequester = blockFocusRequester
                                    videoToBlock = video
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // Approve Channel Child Selector Dialog
    val approvingChannel = channelToApprove
    if (approvingChannel != null) {
        val cancelFocusRequester = rememberTvDialogFocusRequester()
        AlertDialog(
            onDismissRequest = { closeApproveDialog() },
            title = {
                Text(
                    text = stringResource(R.string.choose_child_to_approve),
                    color = TvTextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = approvingChannel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TvPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))

                    profiles.forEach { child ->
                        val childApprovedChannels by channelDao.getChannelsForProfile(child.id).collectAsState(initial = emptyList())
                        val isAlreadyApproved = childApprovedChannels.any { it.channelUrl == approvingChannel.channelUrl }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(TvSurfaceRaised)
                                .clickable {
                                    if (!isAlreadyApproved) {
                                        scope.launch(Dispatchers.IO) {
                                            val channelKey = resolveChannelKey(channelUrl = approvingChannel.channelUrl)
                                            channelDao.insertChannel(
                                                AllowedChannel(
                                                    profileId = child.id,
                                                    channelId = channelKey,
                                                    channelName = approvingChannel.name,
                                                    channelUrl = approvingChannel.channelUrl,
                                                    thumbnailUrl = approvingChannel.thumbnailUrl,
                                                    videoCount = approvingChannel.videoCount,
                                                    channelKey = channelKey,
                                                )
                                            )
                                            ChannelIndexScheduler.enqueueInitialSync(context, channelKey, approvingChannel.channelUrl)
                                        }
                                        closeApproveDialog()
                                    }
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TvAvatar(
                                    preset = TvAvatarPresets.fromToken(child.avatarPath),
                                    fallbackText = child.name,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = child.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TvTextPrimary,
                                )
                            }

                            if (isAlreadyApproved) {
                                Text(
                                    text = stringResource(R.string.channel_approved),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TvPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.btn_approve),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TvFocusCoral,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TvSecondaryButton(
                    onClick = { closeApproveDialog() },
                    modifier = Modifier.focusRequester(cancelFocusRequester),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            containerColor = TvSurfaceRaised,
        )
    }

    // Block Video Child Selector Dialog
    val blockingVideo = videoToBlock
    if (blockingVideo != null) {
        val cancelFocusRequester = rememberTvDialogFocusRequester()
        AlertDialog(
            onDismissRequest = { closeBlockDialog() },
            title = {
                Text(
                    text = stringResource(R.string.parent_block_video),
                    color = TvTextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = blockingVideo.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TvFocusCoral,
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(8.dp))

                    profiles.forEach { child ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(TvSurfaceRaised)
                                .clickable {
                                    scope.launch(Dispatchers.IO) {
                                        channelDao.blockVideo(
                                            BlockedVideo(
                                                profileId = child.id,
                                                videoId = blockingVideo.videoId,
                                                videoTitle = blockingVideo.title,
                                                channelName = blockingVideo.channelName,
                                            )
                                        )
                                    }
                                    closeBlockDialog()
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TvAvatar(
                                    preset = TvAvatarPresets.fromToken(child.avatarPath),
                                    fallbackText = child.name,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = child.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TvTextPrimary,
                                )
                            }
                            Text(
                                text = stringResource(R.string.parent_block_video),
                                style = MaterialTheme.typography.bodySmall,
                                color = TvFocusCoral,
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TvSecondaryButton(
                    onClick = { closeBlockDialog() },
                    modifier = Modifier.focusRequester(cancelFocusRequester),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            containerColor = TvSurfaceRaised,
        )
    }
}

@Composable
private fun DadChannelCard(
    channel: SearchChannel,
    approveFocusRequester: FocusRequester,
    onApprove: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .width(220.dp)
            .clip(shape)
            .background(TvSurfaceRaised)
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) TvFocusCoral else TvBorder, shape)
            .padding(14.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TvRemoteAvatar(
                avatarUrl = channel.thumbnailUrl,
                name = channel.name,
                size = 56.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium,
                color = TvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (channel.subscriberCount > 0) {
                Text(
                    text = "${channel.subscriberCount} subscribers",
                    style = MaterialTheme.typography.bodySmall,
                    color = TvTextSecondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            TvPrimaryButton(
                onClick = onApprove,
                modifier = Modifier.focusRequester(approveFocusRequester),
            ) {
                Text(text = stringResource(R.string.btn_approve))
            }
        }
    }
}

@Composable
private fun DadVideoRowItem(
    video: SearchVideo,
    playFocusRequester: FocusRequester,
    approveFocusRequester: FocusRequester,
    blockFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onApproveChannel: () -> Unit,
    onBlock: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    val thumbnail = video.thumbnailUrl.ifBlank {
        "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TvSurfaceRaised)
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) TvFocusCoral else TvBorder, shape)
            .padding(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AsyncImage(
                model = thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(100.dp)
                    .height(58.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TvSurface),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = video.channelName,
                    style = MaterialTheme.typography.bodySmall,
                    color = TvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            TvPrimaryButton(
                onClick = onPlay,
                modifier = Modifier
                    .height(36.dp)
                    .focusRequester(playFocusRequester),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = stringResource(R.string.parent_play_video),
                    modifier = Modifier.size(20.dp),
                )
            }

            TvSecondaryButton(
                onClick = onApproveChannel,
                modifier = Modifier
                    .height(36.dp)
                    .focusRequester(approveFocusRequester),
            ) {
                Text(
                    text = stringResource(R.string.btn_approve_channel),
                    color = TvPrimary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }

            TvSecondaryButton(
                onClick = onBlock,
                modifier = Modifier
                    .height(36.dp)
                    .focusRequester(blockFocusRequester),
            ) {
                Text(
                    text = stringResource(R.string.parent_block_video),
                    color = TvFocusCoral,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}
