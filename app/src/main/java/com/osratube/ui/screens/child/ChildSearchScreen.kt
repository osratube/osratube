package com.osratube.ui.screens.child

import android.util.Log
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.extractor.SearchVideo
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.toStreamInfoItem
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.data.repository.LocalSearchEngine
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.PastelLavender
import com.osratube.ui.theme.PastelMint
import com.osratube.ui.theme.PastelYellow
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.search.PhoneChildSearchState
import com.osratube.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

data class ChildSearchResultItem(
    val videoId: String,
    val title: String,
    val stream: StreamInfoItem,
    val channelUrl: String,
    val channelTarget: ChannelTarget,
    val isOnline: Boolean = false
)

@Composable
fun ChildSearchScreen(
    channelDao: ChannelDao,
    videoLibraryDao: VideoLibraryDao,
    activeProfile: ChildProfile?,
    searchState: PhoneChildSearchState,
    onVideoClick: (StreamInfoItem, String) -> Unit,
    onOpenChannel: (ChannelTarget) -> Unit
) {
    val profileId = activeProfile?.id ?: ""
    val channelsState by channelDao.getChannelsForProfile(profileId).collectAsState(initial = null)
    val blockedIdsState by channelDao.getBlockedVideoIds(profileId).collectAsState(initial = null)
    val channels = channelsState.orEmpty()
    val blockedIds = blockedIdsState.orEmpty()
    val localSearchEngine = remember(videoLibraryDao) { LocalSearchEngine(videoLibraryDao) }
    val scope = rememberCoroutineScope()

    var isSearching by remember { mutableStateOf(false) }
    var isSearchingOnline by remember { mutableStateOf(false) }

    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = searchState.scrollIndex,
        initialFirstVisibleItemScrollOffset = searchState.scrollOffset,
    )
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                searchState.scrollIndex = index
                searchState.scrollOffset = offset
            }
    }

    val visibleResults = if (channelsState != null && blockedIdsState != null) {
        val blocked = blockedIdsState.orEmpty().toSet()
        searchState.results.filter { item ->
            item.videoId !in blocked && channels.any { channel ->
                channel.matchesChannelUrl(item.channelUrl) ||
                    channel.matchesChannelUrl(item.channelTarget.channelUrl)
            }
        }.take(com.osratube.ui.search.MAX_CHILD_SEARCH_RESULTS)
    } else {
        emptyList()
    }

    LaunchedEffect(channelsState, blockedIdsState) {
        if (channelsState == null || blockedIdsState == null) return@LaunchedEffect
        val filtered = searchState.results.filter { item ->
            item.videoId !in blockedIds && channels.any { channel ->
                channel.matchesChannelUrl(item.channelUrl) ||
                    channel.matchesChannelUrl(item.channelTarget.channelUrl)
            }
        }.take(com.osratube.ui.search.MAX_CHILD_SEARCH_RESULTS)
        if (filtered != searchState.results) {
            searchState.replaceResults(filtered)
        }
    }

    val pastels = listOf(PastelYellow, PastelMint, PastelLavender)

    fun submitSearch() {
        val query = searchState.query.trim()
        if (query.isBlank() || isSearching || channelsState == null || channels.isEmpty()) return
        isSearching = true
        searchState.hasSearched = true
        searchState.searchError = false
        searchState.onlineSearchPerformed = false
        searchState.scrollIndex = 0
        searchState.scrollOffset = 0
        scope.launch { runCatching { gridState.scrollToItem(0) } }

        scope.launch(Dispatchers.IO) {
            try {
                val localMatches = localSearchEngine.search(profileId = profileId, rawQuery = query)
                val items = localMatches.map { video ->
                    val matchedCh = channels.firstOrNull { it.channelKey == video.channelKey }
                    val chUrl = matchedCh?.channelUrl ?: video.channelUrl
                    ChildSearchResultItem(
                        videoId = video.videoId,
                        title = video.title,
                        stream = video.toStreamInfoItem(),
                        channelUrl = chUrl,
                        channelTarget = ChannelTarget(
                            channelUrl = chUrl,
                            channelName = video.channelName,
                            avatarUrl = matchedCh?.thumbnailUrl.orEmpty(),
                            subscriberCount = -1
                        ),
                        isOnline = false
                    )
                }

                withContext(Dispatchers.Main) {
                    searchState.replaceResults(items)
                    isSearching = false
                }
            } catch (e: Exception) {
                Log.e("OsraTube", "Child local search failed", e)
                withContext(Dispatchers.Main) {
                    searchState.replaceResults(emptyList())
                    searchState.searchError = true
                    isSearching = false
                }
            }
        }
    }

    fun searchOnline() {
        val query = searchState.query.trim()
        if (query.isBlank() || isSearchingOnline || channelsState == null || channels.isEmpty()) return
        isSearchingOnline = true
        searchState.onlineSearchPerformed = true

        scope.launch(Dispatchers.IO) {
            try {
                val info = NewPipeVideoExtractor.search(query)
                val onlineMatches = info.videos
                    .filterNot { it.isShort || it.videoUrl.contains("/shorts/") }
                    .mapNotNull { video ->
                        if (blockedIds.contains(video.videoId)) return@mapNotNull null
                        val matchedChannel = channels.firstOrNull { it.matches(video) } ?: return@mapNotNull null
                        val stream = video.toStreamInfoItem()
                        ChildSearchResultItem(
                            videoId = video.videoId,
                            title = video.title,
                            stream = stream,
                            channelUrl = matchedChannel.channelUrl,
                            channelTarget = ChannelTarget(
                                channelUrl = matchedChannel.channelUrl,
                                channelName = video.channelName,
                                avatarUrl = video.channelAvatarUrl.ifBlank { matchedChannel.thumbnailUrl },
                                subscriberCount = -1
                            ),
                            isOnline = true
                        )
                    }

                withContext(Dispatchers.Main) {
                    val currentIds = searchState.results.map { it.videoId }.toSet()
                    val newUnique = onlineMatches.filterNot { it.videoId in currentIds }
                    searchState.replaceResults(searchState.results + newUnique)
                    isSearchingOnline = false
                }
            } catch (e: Exception) {
                Log.e("OsraTube", "Child online search failed", e)
                withContext(Dispatchers.Main) {
                    isSearchingOnline = false
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
    ) {
        Text(
            text = stringResource(id = R.string.nav_search),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
        )

        when {
            activeProfile?.searchEnabled != true -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.search_not_allowed),
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp
                    )
                }
            }

            channelsState == null || blockedIdsState == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = BlueButton)
                }
            }

            channels.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.no_approved_channels),
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp
                    )
                }
            }

            else -> {
                OutlinedTextField(
                    value = searchState.query,
                    onValueChange = { searchState.query = it },
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.search_prompt),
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
                        IconButton(
                            onClick = { submitSearch() },
                            enabled = searchState.query.isNotBlank() && !isSearching
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = stringResource(id = R.string.nav_search),
                                tint = BlueButton
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isSearching -> CircularProgressIndicator(color = BlueButton)

                        searchState.searchError -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(id = R.string.search_failed),
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { submitSearch() },
                                colors = ButtonDefaults.buttonColors(containerColor = BlueButton)
                            ) {
                                Text(text = stringResource(id = R.string.retry))
                            }
                        }

                        !searchState.hasSearched -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(id = R.string.search_prompt),
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }

                        visibleResults.isEmpty() -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.no_search_results),
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                            if (!searchState.onlineSearchPerformed) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = { searchOnline() },
                                    colors = ButtonDefaults.buttonColors(containerColor = BlueButton),
                                    shape = RoundedCornerShape(24.dp),
                                    enabled = !isSearchingOnline
                                ) {
                                    if (isSearchingOnline) {
                                        CircularProgressIndicator(
                                            color = BgCream,
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text(text = stringResource(id = R.string.search_searching_online))
                                    } else {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_search),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text(text = stringResource(id = R.string.search_online))
                                    }
                                }
                            }
                        }

                        else -> Column(modifier = Modifier.fillMaxSize()) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                state = gridState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(bottom = 20.dp, top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(visibleResults, key = { _, item -> item.videoId }) { index, item ->
                                    ChildVideoGridCard(
                                        video = item.stream,
                                        bgColor = pastels[index % pastels.size],
                                        onClick = { onVideoClick(item.stream, item.channelUrl) },
                                        onChannelClick = { onOpenChannel(item.channelTarget) }
                                    )
                                }
                            }

                            if (!searchState.onlineSearchPerformed) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { searchOnline() },
                                        colors = ButtonDefaults.buttonColors(containerColor = BlueButton),
                                        shape = RoundedCornerShape(24.dp),
                                        enabled = !isSearchingOnline
                                    ) {
                                        if (isSearchingOnline) {
                                            CircularProgressIndicator(
                                                color = BgCream,
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text(
                                                text = stringResource(id = R.string.search_searching_online),
                                                fontSize = 13.sp
                                            )
                                        } else {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_search),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text(
                                                text = stringResource(id = R.string.search_online),
                                                fontSize = 13.sp
                                            )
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

private fun AllowedChannel.matchesChannelUrl(url: String): Boolean {
    if (url.isBlank()) return false
    val urlKey = canonicalChannelKeyFromUrl(url)
    val allowedKey = channelKey.ifBlank { canonicalChannelKeyFromUrl(channelUrl).orEmpty() }
    if (urlKey != null && allowedKey.isNotBlank() && urlKey == allowedKey) return true
    return normalizeChannelUrl(url) == normalizeChannelUrl(channelUrl)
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
            listOf(Image(this@toStreamInfoItem.thumbnailUrl, 0, 0, Image.ResolutionLevel.UNKNOWN))
        } else {
            emptyList()
        }
    }
}
