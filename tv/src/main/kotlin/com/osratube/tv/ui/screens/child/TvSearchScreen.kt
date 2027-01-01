package com.osratube.tv.ui.screens.child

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.core.extractor.SearchVideo
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.data.repository.LocalSearchEngine
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.tv.R
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.ui.components.TvEmptyView
import com.osratube.tv.ui.components.TvLoadingView
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.TvVideoRow
import com.osratube.tv.ui.components.openRailOnStartKey
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun TvSearchScreen(
    profile: ChildProfile,
    channelDao: ChannelDao,
    videoLibraryDao: VideoLibraryDao,
    railVisible: Boolean,
    initialFocusRequester: FocusRequester?,
    onOpenRail: () -> Unit,
    onVideoClick: (TvVideoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!profile.searchEnabled) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.search_disabled),
                style = MaterialTheme.typography.titleLarge,
                color = TvTextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val scope = rememberCoroutineScope()
    val channels by channelDao.getChannelsForProfile(profile.id).collectAsState(initial = emptyList())
    val blockedIds by channelDao.getBlockedVideoIds(profile.id).collectAsState(initial = emptyList())
    val localSearchEngine = remember(videoLibraryDao) { LocalSearchEngine(videoLibraryDao) }

    var query by rememberSaveable { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var hasSearched by rememberSaveable { mutableStateOf(false) }
    var onlineSearchPerformed by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<TvVideoItem>>(emptyList()) }

    val searchFieldFocusRequester = remember { FocusRequester() }
    val firstResultFocusRequester = remember { FocusRequester() }
    val primarySearchFocusRequester = initialFocusRequester ?: searchFieldFocusRequester

    LaunchedEffect(railVisible) {
        if (!railVisible) {
            withFrameNanos { }
            runCatching {
                primarySearchFocusRequester.requestFocus()
            }
        }
    }

    fun executeSearch() {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank() || isSearching || channels.isEmpty()) return
        isSearching = true
        hasSearched = true
        onlineSearchPerformed = false

        scope.launch(Dispatchers.IO) {
            try {
                val localMatches = localSearchEngine.search(profileId = profile.id, rawQuery = cleanQuery)
                val channelAvatars = channels.associate { it.channelKey to it.thumbnailUrl }
                val tvVideos = localMatches.map { cv ->
                    cv.toTvVideo(channelAvatars[cv.channelKey].orEmpty())
                }

                withContext(Dispatchers.Main) {
                    searchResults = tvVideos
                    isSearching = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    searchResults = emptyList()
                    isSearching = false
                }
            }
        }
    }

    LaunchedEffect(hasSearched, channels.isNotEmpty()) {
        if (hasSearched && searchResults.isEmpty() && !isSearching && query.isNotBlank() && channels.isNotEmpty()) {
            executeSearch()
        }
    }

    fun executeOnlineSearch() {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank() || isSearchingOnline || channels.isEmpty()) return
        isSearchingOnline = true
        onlineSearchPerformed = true

        scope.launch(Dispatchers.IO) {
            try {
                val results = NewPipeVideoExtractor.search(cleanQuery)
                val filtered = results.videos
                    .filterNot { it.isShort || it.videoUrl.contains("/shorts/") }
                    .mapNotNull { video ->
                        if (blockedIds.contains(video.videoId)) return@mapNotNull null
                        val matchedChannel = channels.firstOrNull { it.matches(video) }
                            ?: return@mapNotNull null
                        video.toTvVideo(channelKey = matchedChannel.channelKey.ifBlank { matchedChannel.channelUrl })
                    }
                    .distinctBy { it.videoId }

                withContext(Dispatchers.Main) {
                    val currentIds = searchResults.map { it.videoId }.toSet()
                    val newUnique = filtered.filterNot { it.videoId in currentIds }
                    searchResults = searchResults + newUnique
                    isSearchingOnline = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isSearchingOnline = false
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.nav_search),
            style = MaterialTheme.typography.displaySmall,
            color = TvTextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .width(440.dp)
                    .focusRequester(primarySearchFocusRequester)
                    .openRailOnStartKey(enabled = !railVisible, onOpenRail = onOpenRail)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown && searchResults.isNotEmpty()) {
                            firstResultFocusRequester.requestFocus()
                            true
                        } else {
                            false
                        }
                    },
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_hint),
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

            if (hasSearched && !onlineSearchPerformed && !isSearchingOnline) {
                TvSecondaryButton(onClick = { executeOnlineSearch() }) {
                    Icon(
                        painter = painterResource(R.drawable.tv_nav_search),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.search_online))
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        when {
            isSearching || isSearchingOnline -> {
                TvLoadingView(
                    message = stringResource(R.string.loading),
                    modifier = Modifier.weight(1f),
                )
            }

            !hasSearched -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.search_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvTextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.search_empty_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            searchResults.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.search_no_results),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvTextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        if (!onlineSearchPerformed) {
                            Spacer(Modifier.height(16.dp))
                            TvPrimaryButton(onClick = { executeOnlineSearch() }) {
                                Icon(
                                    painter = painterResource(R.drawable.tv_nav_search),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.search_online))
                            }
                        }
                    }
                }
            }

            else -> {
                TvVideoRow(
                    title = stringResource(R.string.section_videos),
                    videos = searchResults,
                    onVideoClick = onVideoClick,
                    railVisible = railVisible,
                    onOpenRail = onOpenRail,
                    firstCardFocusRequester = firstResultFocusRequester,
                    modifier = Modifier
                        .weight(1f)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                primarySearchFocusRequester.requestFocus()
                                true
                            } else {
                                false
                            }
                        },
                )
            }
        }
    }
}

private fun AllowedChannel.matches(video: SearchVideo): Boolean {
    val uploaderUrl = video.channelUrl.takeIf { it.isNotBlank() } ?: return false
    val uploaderKey = canonicalChannelKeyFromUrl(uploaderUrl)
    val approvedKey = channelKey.ifBlank {
        canonicalChannelKeyFromUrl(channelUrl).orEmpty()
    }
    if (
        uploaderKey != null &&
        approvedKey.isNotBlank() &&
        uploaderKey == approvedKey
    ) {
        return true
    }
    return normalizeChannelUrl(uploaderUrl) == normalizeChannelUrl(channelUrl)
}
