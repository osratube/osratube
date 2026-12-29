package com.osratube.sharedui.screens.child

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.core.extractor.VideoExtractor
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.VideoLibraryDao
import com.osratube.data.repository.ChildFeedStore
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.sharedui.components.ProfileAvatar
import com.osratube.sharedui.layout.LocalOsraWindowSizeClass
import com.osratube.sharedui.layout.OsraWindowSizeClass
import com.osratube.sharedui.resources.Res
import com.osratube.sharedui.screens.channel.ChannelScreen
import com.osratube.sharedui.screens.playlist.PlaylistVideosScreen
import com.osratube.sharedui.screens.player.PlayableVideo
import com.osratube.sharedui.resources.app_name
import com.osratube.sharedui.resources.approved_channels_count
import com.osratube.sharedui.resources.child_favorites_body
import com.osratube.sharedui.resources.child_home_body
import com.osratube.sharedui.resources.child_profile_body
import com.osratube.sharedui.resources.child_search_body
import com.osratube.sharedui.resources.child_shell_title
import com.osratube.sharedui.resources.ic_child
import com.osratube.sharedui.resources.ic_favorite
import com.osratube.sharedui.resources.ic_home
import com.osratube.sharedui.resources.ic_search
import com.osratube.sharedui.resources.ic_switch_account
import com.osratube.sharedui.resources.nav_favorites
import com.osratube.sharedui.resources.nav_home
import com.osratube.sharedui.resources.nav_profile
import com.osratube.sharedui.resources.nav_search
import com.osratube.sharedui.resources.switch_profile
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.BorderNeutral
import com.osratube.sharedui.theme.PastelBlue
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TealSubtle
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

enum class ChildSidebarTab {
    HOME,
    SEARCH,
    FAVORITES,
    PROFILE
}

private data class ChildNavItem(
    val tab: ChildSidebarTab,
    val label: StringResource,
    val icon: DrawableResource
)

private val childNavItems = listOf(
    ChildNavItem(ChildSidebarTab.HOME, Res.string.nav_home, Res.drawable.ic_home),
    ChildNavItem(ChildSidebarTab.SEARCH, Res.string.nav_search, Res.drawable.ic_search),
    ChildNavItem(ChildSidebarTab.FAVORITES, Res.string.nav_favorites, Res.drawable.ic_favorite),
    ChildNavItem(ChildSidebarTab.PROFILE, Res.string.nav_profile, Res.drawable.ic_child)
)

@Composable
fun ChildShellScreen(
    profile: ChildProfile,
    channelsCount: Int,
    approvedChannels: List<AllowedChannel>,
    blockedVideoIds: Set<String>,
    extractor: VideoExtractor,
    feedStore: ChildFeedStore,
    feedCoordinator: ChildFeedSyncCoordinator,
    channelRepository: ChannelScreenRepository,
    videoLibraryDao: VideoLibraryDao? = null,
    onPlayVideo: (PlayableVideo) -> Unit,
    onSwitchProfile: () -> Unit
) {
    var selectedTab by remember(profile.id) { mutableStateOf(ChildSidebarTab.HOME) }
    var selectedChannelTarget by remember(profile.id) {
        mutableStateOf<ChannelTarget?>(null)
    }
    var selectedPlaylist by remember(profile.id) {
        mutableStateOf<ChannelPlaylistUi?>(null)
    }
    var selectedPlaylistHeader by remember(profile.id) {
        mutableStateOf<ChannelHeaderUi?>(null)
    }

    LaunchedEffect(profile.id, profile.searchEnabled) {
        if (!profile.searchEnabled && selectedTab == ChildSidebarTab.SEARCH) {
            selectedTab = ChildSidebarTab.HOME
        }
    }

    val playlist = selectedPlaylist
    val playlistHeader = selectedPlaylistHeader
    if (playlist != null && playlistHeader != null) {
        PlaylistVideosScreen(
            playlist = playlist,
            header = playlistHeader,
            repository = channelRepository,
            blockedVideoIds = blockedVideoIds,
            onOpenChannel = {
                selectedChannelTarget = it
                selectedPlaylist = null
                selectedPlaylistHeader = null
            },
            onPlayVideo = onPlayVideo,
            onBack = {
                selectedPlaylist = null
                selectedPlaylistHeader = null
            }
        )
        return
    }

    val channelTarget = selectedChannelTarget
    if (channelTarget != null) {
        ChannelScreen(
            target = channelTarget,
            profileId = profile.id,
            repository = channelRepository,
            canApprove = false,
            blockedVideoIds = blockedVideoIds,
            onOpenPlaylist = { playlist, header ->
                selectedPlaylist = playlist
                selectedPlaylistHeader = header
            },
            onPlayVideo = onPlayVideo,
            onBack = { selectedChannelTarget = null }
        )
        return
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Row(modifier = Modifier.fillMaxSize()) {
            ChildSidebar(
                profile = profile,
                selectedTab = selectedTab,
                onSelect = { selectedTab = it },
                onSwitchProfile = onSwitchProfile
            )
            ChildContent(
                profile = profile,
                channelsCount = channelsCount,
                approvedChannels = approvedChannels,
                blockedVideoIds = blockedVideoIds,
                extractor = extractor,
                feedStore = feedStore,
                feedCoordinator = feedCoordinator,
                videoLibraryDao = videoLibraryDao,
                selectedTab = selectedTab,
                onOpenChannel = { selectedChannelTarget = it },
                onPlayVideo = onPlayVideo,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChildSidebar(
    profile: ChildProfile,
    selectedTab: ChildSidebarTab,
    onSelect: (ChildSidebarTab) -> Unit,
    onSwitchProfile: () -> Unit
) {
    val sizeClass = LocalOsraWindowSizeClass.current
    val compact = sizeClass == OsraWindowSizeClass.Compact
    val visibleItems = remember(profile.searchEnabled) {
        if (profile.searchEnabled) {
            childNavItems
        } else {
            childNavItems.filter { it.tab != ChildSidebarTab.SEARCH }
        }
    }
    Column(
        modifier = Modifier
            .width(
                if (compact) 86.dp else if (sizeClass == OsraWindowSizeClass.Medium) 220.dp else 280.dp
            )
            .fillMaxHeight()
            .background(BgWhite)
            .padding(
                horizontal = if (compact) 8.dp else 18.dp,
                vertical = if (compact) 16.dp else 24.dp
            )
    ) {
        Text(
            text = stringResource(Res.string.app_name),
            fontSize = if (compact) 16.sp else 28.sp,
            fontWeight = FontWeight.Bold,
            color = TealPrimary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(if (compact) 12.dp else 18.dp))
        if (compact) {
            ProfileAvatar(profile = profile, size = 44.dp)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(profile = profile, size = 46.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = profile.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(Res.string.child_shell_title),
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(if (compact) 12.dp else 18.dp))
        HorizontalDivider(color = BorderNeutral.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(if (compact) 8.dp else 14.dp))

        visibleItems.forEach { item ->
            val selected = item.tab == selectedTab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) TealSubtle else Color.Transparent)
                    .clickable { onSelect(item.tab) }
                    .padding(
                        horizontal = if (compact) 8.dp else 14.dp,
                        vertical = 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (compact) {
                    Arrangement.Center
                } else {
                    Arrangement.spacedBy(12.dp)
                }
            ) {
                Icon(
                    painter = painterResource(item.icon),
                    contentDescription = stringResource(item.label),
                    tint = if (selected) TealPrimary else TextMuted,
                    modifier = Modifier.size(22.dp)
                )
                if (!compact) {
                    Text(
                        text = stringResource(item.label),
                        fontSize = 16.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) TealPrimary else TextPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        if (compact) {
            IconButton(onClick = onSwitchProfile) {
                Icon(
                    painter = painterResource(Res.drawable.ic_switch_account),
                    contentDescription = stringResource(Res.string.switch_profile),
                    tint = TealPrimary
                )
            }
        } else {
            OutlinedButton(
                onClick = onSwitchProfile,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(Res.string.switch_profile))
            }
        }
    }
}

@Composable
private fun ChildContent(
    profile: ChildProfile,
    channelsCount: Int,
    approvedChannels: List<AllowedChannel>,
    blockedVideoIds: Set<String>,
    extractor: VideoExtractor,
    feedStore: ChildFeedStore,
    feedCoordinator: ChildFeedSyncCoordinator,
    videoLibraryDao: VideoLibraryDao? = null,
    selectedTab: ChildSidebarTab,
    onOpenChannel: (ChannelTarget) -> Unit,
    onPlayVideo: (PlayableVideo) -> Unit,
    modifier: Modifier = Modifier
) {
    val compact = LocalOsraWindowSizeClass.current == OsraWindowSizeClass.Compact
    Box(modifier = modifier.fillMaxHeight().background(BgCream)) {
        when (selectedTab) {
            ChildSidebarTab.HOME -> ChildHomeScreen(
                profile = profile,
                store = feedStore,
                coordinator = feedCoordinator,
                onOpenChannel = onOpenChannel,
                onPlayVideo = onPlayVideo
            )

            ChildSidebarTab.SEARCH -> ChildSearchScreen(
                profileId = profile.id,
                approvedChannels = approvedChannels,
                blockedVideoIds = blockedVideoIds,
                extractor = extractor,
                videoLibraryDao = videoLibraryDao,
                onOpenChannel = onOpenChannel,
                onPlayVideo = onPlayVideo
            )

            ChildSidebarTab.FAVORITES -> Box(
                modifier = Modifier.fillMaxSize().padding(if (compact) 16.dp else 40.dp),
                contentAlignment = Alignment.Center
            ) {
                ChildMessage(
                    icon = Res.drawable.ic_favorite,
                    title = stringResource(Res.string.nav_favorites),
                    body = stringResource(Res.string.child_favorites_body),
                    accent = PastelBlue
                )
            }

            ChildSidebarTab.PROFILE -> Box(
                modifier = Modifier.fillMaxSize().padding(if (compact) 16.dp else 40.dp),
                contentAlignment = Alignment.Center
            ) {
                ChildProfileContent(
                    profile = profile,
                    channelsCount = channelsCount
                )
            }
        }
    }
}

@Composable
private fun ChildMessage(
    icon: DrawableResource,
    title: String,
    body: String,
    accent: Color
) {
    Card(
        modifier = Modifier.widthIn(max = 620.dp),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 34.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = TealPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = body,
                fontSize = 14.sp,
                color = TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ChildProfileContent(
    profile: ChildProfile,
    channelsCount: Int
) {
    Card(
        modifier = Modifier.widthIn(max = 560.dp),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 34.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ProfileAvatar(profile = profile, size = 96.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = profile.name,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    Res.string.approved_channels_count,
                    channelsCount
                ),
                fontSize = 14.sp,
                color = TealPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(Res.string.child_profile_body),
                fontSize = 14.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
