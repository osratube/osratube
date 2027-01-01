package com.osratube.ui.screens.child

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.ui.search.PhoneChildSearchState
import org.schabi.newpipe.extractor.stream.StreamInfoItem

@Composable
fun ChildShellScreen(
    selectedTab: ChildTab,
    onTabSelected: (ChildTab) -> Unit,
    channelDao: ChannelDao,
    videoLibraryDao: VideoLibraryDao,
    homeState: ChildHomeState?,
    homeGridState: LazyGridState,
    activeProfile: ChildProfile?,
    searchState: PhoneChildSearchState?,
    onSwitchAccount: () -> Unit,
    onVideoClick: (StreamInfoItem, String) -> Unit,
    onOpenChannel: (ChannelTarget) -> Unit,
    onOpenPlaylist: (ChannelPlaylistUi, ChannelHeaderUi) -> Unit
) {
    BackHandler(enabled = selectedTab != ChildTab.HOME) {
        onTabSelected(ChildTab.HOME)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                ChildTab.HOME -> {
                    if (homeState != null) {
                        ChildHomeScreen(
                            state = homeState,
                            gridState = homeGridState,
                            activeProfile = activeProfile,
                            onSwitchAccount = onSwitchAccount,
                            onVideoClick = onVideoClick,
                            onOpenChannel = onOpenChannel
                        )
                    }
                }

                ChildTab.SEARCH -> {
                    val resolvedSearchState = searchState ?: remember { PhoneChildSearchState() }
                    ChildSearchScreen(
                        channelDao = channelDao,
                        videoLibraryDao = videoLibraryDao,
                        activeProfile = activeProfile,
                        searchState = resolvedSearchState,
                        onVideoClick = onVideoClick,
                        onOpenChannel = onOpenChannel
                    )
                }

                ChildTab.FAVORITES -> ChildFavoritesScreen(
                    channelDao = channelDao,
                    videoLibraryDao = videoLibraryDao,
                    activeProfile = activeProfile,
                    onVideoClick = onVideoClick,
                    onOpenChannel = onOpenChannel,
                    onOpenPlaylist = onOpenPlaylist
                )

                ChildTab.PROFILE -> ChildProfileTab(
                    activeProfile = activeProfile,
                    onSwitchAccount = onSwitchAccount
                )
            }
        }

        ChildBottomBar(
            selectedTab = selectedTab,
            onTabSelected = onTabSelected
        )
    }
}
