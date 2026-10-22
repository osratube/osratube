package com.osratube.ui.screens.child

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoritePlaylist
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.ui.screens.channel.components.ChannelPlaylistRow
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.PastelMint
import com.osratube.ui.theme.PastelYellow
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary
import com.osratube.ui.theme.TextWhite
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

private enum class FavoriteContentTab {
    VIDEOS,
    PLAYLISTS
}

@Composable
fun ChildFavoritesScreen(
    channelDao: ChannelDao,
    videoLibraryDao: VideoLibraryDao,
    activeProfile: ChildProfile?,
    onVideoClick: (StreamInfoItem, String) -> Unit,
    onOpenChannel: (ChannelTarget) -> Unit,
    onOpenPlaylist: (ChannelPlaylistUi, ChannelHeaderUi) -> Unit
) {
    val profileId = activeProfile?.id ?: ""
    val favorites by videoLibraryDao
        .observeFavorites(profileId)
        .collectAsState(initial = emptyList())
    val favoritePlaylists by videoLibraryDao
        .observeFavoritePlaylists(profileId)
        .collectAsState(initial = emptyList())
    val blockedIds by channelDao
        .getBlockedVideoIds(profileId)
        .collectAsState(initial = emptyList())
    val channels by channelDao
        .getChannelsForProfile(profileId)
        .collectAsState(initial = emptyList())

    var selectedTab by rememberSaveable { mutableStateOf(FavoriteContentTab.VIDEOS) }

    val approvedUrls = channels
        .map { normalizeChannelUrl(it.channelUrl) }
        .toSet()
    val approvedKeys = channels
        .mapNotNull { channel ->
            channel.channelKey.ifBlank {
                canonicalChannelKeyFromUrl(channel.channelUrl).orEmpty()
            }.takeIf { it.isNotBlank() }
        }
        .toSet()

    fun isChannelApproved(channelUrl: String, channelKey: String? = null): Boolean {
        val key = channelKey ?: canonicalChannelKeyFromUrl(channelUrl)
        return normalizeChannelUrl(channelUrl) in approvedUrls ||
            (key != null && key in approvedKeys)
    }

    val visibleFavorites = favorites
        .filterNot { it.videoId in blockedIds }
        .filter { favorite -> isChannelApproved(favorite.channelUrl) }

    val visiblePlaylists = favoritePlaylists
        .filter { playlist -> isChannelApproved(playlist.channelUrl) }

    val pastels = listOf(PastelYellow, PastelMint)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
    ) {
        Text(
            text = stringResource(id = R.string.favorites_title),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
        )

        FavoriteTabs(
            selectedTab = selectedTab,
            onSelect = { selectedTab = it }
        )

        when (selectedTab) {
            FavoriteContentTab.VIDEOS -> {
                if (visibleFavorites.isEmpty()) {
                    FavoriteEmptyState(
                        iconRes = R.drawable.ic_favorite_border,
                        message = stringResource(id = R.string.favorites_empty)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 14.dp),
                        contentPadding = PaddingValues(bottom = 20.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = visibleFavorites,
                            key = { _, favorite -> favorite.videoId }
                        ) { index, favorite ->
                            val item = favorite.toStreamInfoItem()
                            ChildVideoGridCard(
                                video = item,
                                bgColor = pastels[index % pastels.size],
                                onClick = { onVideoClick(item, favorite.channelUrl) },
                                onChannelClick = {
                                    onOpenChannel(
                                        ChannelTarget(
                                            channelUrl = favorite.channelUrl,
                                            channelName = favorite.channelName,
                                            avatarUrl = "",
                                            subscriberCount = -1
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }

            FavoriteContentTab.PLAYLISTS -> {
                if (visiblePlaylists.isEmpty()) {
                    FavoriteEmptyState(
                        iconRes = R.drawable.ic_playlist,
                        message = stringResource(id = R.string.favorites_playlists_empty)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = visiblePlaylists,
                            key = { it.playlistUrl }
                        ) { favorite ->
                            ChannelPlaylistRow(
                                playlist = favorite.toUi(),
                                onClick = {
                                    val approvedChannel = channels.firstOrNull { channel ->
                                        normalizeChannelUrl(channel.channelUrl) ==
                                            normalizeChannelUrl(favorite.channelUrl)
                                    }
                                    onOpenPlaylist(
                                        favorite.toUi(),
                                        ChannelHeaderUi(
                                            channelKey = canonicalChannelKeyFromUrl(
                                                favorite.channelUrl
                                            ) ?: favorite.channelUrl,
                                            channelUrl = favorite.channelUrl,
                                            channelName = favorite.channelName,
                                            avatarUrl = approvedChannel?.thumbnailUrl.orEmpty(),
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

@Composable
private fun FavoriteTabs(
    selectedTab: FavoriteContentTab,
    onSelect: (FavoriteContentTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FavoriteContentTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) BlueButton else BgWhite)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(
                        id = if (tab == FavoriteContentTab.VIDEOS) {
                            R.string.videos_tab
                        } else {
                            R.string.playlists_title
                        }
                    ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) TextWhite else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun FavoriteEmptyState(
    iconRes: Int,
    message: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(52.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                color = TextMuted,
                textAlign = TextAlign.Center,
                fontSize = 15.sp
            )
        }
    }
}

private fun FavoriteVideo.toStreamInfoItem(): StreamInfoItem {
    return StreamInfoItem(
        ServiceList.YouTube.serviceId,
        "https://www.youtube.com/watch?v=$videoId",
        title,
        StreamType.VIDEO_STREAM
    ).apply {
        uploaderName = channelName
        uploaderUrl = channelUrl
        duration = durationSeconds
        thumbnails = if (thumbnailUrl.isNotBlank()) {
            listOf(Image(thumbnailUrl, 0, 0, Image.ResolutionLevel.UNKNOWN))
        } else {
            emptyList()
        }
    }
}

private fun FavoritePlaylist.toUi(): ChannelPlaylistUi {
    return ChannelPlaylistUi(
        url = playlistUrl,
        name = name,
        thumbnailUrl = thumbnailUrl,
        videoCount = videoCount,
        channelName = channelName
    )
}
