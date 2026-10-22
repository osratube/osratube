package com.osratube.ui.screens.child

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.osratube.core.model.ChannelTarget
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.extractVideoId
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.extractor.YouTubeExtractorHelper
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.PastelLavender
import com.osratube.ui.theme.PastelMint
import com.osratube.ui.theme.PastelYellow
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

@Composable
fun ChildSearchScreen(
    channelDao: ChannelDao,
    activeProfile: ChildProfile?,
    onVideoClick: (StreamInfoItem, String) -> Unit,
    onOpenChannel: (ChannelTarget) -> Unit
) {
    val profileId = activeProfile?.id ?: ""
    val channels by channelDao.getChannelsForProfile(profileId).collectAsState(initial = emptyList())
    val blockedIds by channelDao.getBlockedVideoIds(profileId).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Pair<StreamInfoItem, String>>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf(false) }

    val pastels = listOf(PastelYellow, PastelMint, PastelLavender)

    fun submitSearch() {
        val query = searchQuery.trim()
        if (query.isBlank() || isSearching || channels.isEmpty()) return
        isSearching = true
        hasSearched = true
        searchError = false

        scope.launch(Dispatchers.IO) {
            try {
                val queryHandler = ServiceList.YouTube.searchQHFactory.fromQuery(query)
                val info = SearchInfo.getInfo(ServiceList.YouTube, queryHandler)
                val matched = info.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .filterNot { YouTubeExtractorHelper.isShortVideo(it) }
                    .mapNotNull { video ->
                        val videoId = extractVideoId(video.url)
                        if (blockedIds.contains(videoId)) return@mapNotNull null
                        val channel = channels.firstOrNull { it.matches(video) }
                            ?: return@mapNotNull null
                        video to channel.channelUrl
                    }
                    .distinctBy { it.first.url }

                withContext(Dispatchers.Main) {
                    searchResults = matched
                    isSearching = false
                }
            } catch (e: Exception) {
                Log.e("OsraTube", "Child search failed", e)
                withContext(Dispatchers.Main) {
                    searchResults = emptyList()
                    searchError = true
                    isSearching = false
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
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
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
                            enabled = searchQuery.isNotBlank() && !isSearching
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

                        searchError -> Column(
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

                        !hasSearched -> Column(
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

                        searchResults.isEmpty() -> Text(
                            text = stringResource(id = R.string.no_search_results),
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )

                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 20.dp, top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(searchResults) { index, (video, channelUrl) ->
                                ChildVideoGridCard(
                                    video = video,
                                    bgColor = pastels[index % pastels.size],
                                    onClick = { onVideoClick(video, channelUrl) },
                                    onChannelClick = {
                                        onOpenChannel(
                                            ChannelTarget(
                                                channelUrl = channelUrl,
                                                channelName = video.uploaderName.orEmpty(),
                                                avatarUrl = video.uploaderAvatars
                                                    .maxByOrNull { it.width }?.url.orEmpty(),
                                                subscriberCount = -1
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
}

private fun AllowedChannel.matches(video: StreamInfoItem): Boolean {
    val uploaderUrl = video.uploaderUrl ?: return false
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
