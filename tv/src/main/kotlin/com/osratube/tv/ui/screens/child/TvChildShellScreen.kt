package com.osratube.tv.ui.screens.child

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.data.entity.ChildProfile
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.RoomChildFeedStore
import com.osratube.data.repository.FeedChannel
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.tv.TvDestination
import com.osratube.tv.TvServices
import com.osratube.tv.data.TvChannelState
import com.osratube.tv.data.TvChildHomeState
import com.osratube.tv.data.TvPlaylistState
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.ui.components.TvNavRail
import com.osratube.tv.ui.components.TvScreenFrame
import com.osratube.tv.ui.screens.TvPlaceholderScreen
import kotlinx.coroutines.CoroutineScope

private sealed interface TvChildRoute {
    data object Home : TvChildRoute
    data class Channel(val target: ChannelTarget) : TvChildRoute
    data class Playlist(
        val header: ChannelHeaderUi,
        val playlist: ChannelPlaylistUi,
    ) : TvChildRoute
    data class Video(val video: TvVideoItem) : TvChildRoute
}

@Composable
internal fun TvChildShellScreen(
    profile: ChildProfile,
    services: TvServices,
    onSwitchProfile: () -> Unit,
    onOpenParent: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val channelDao = services.channelDao
    val videoLibraryDao = services.database.videoLibraryDao()
    val channelRepository = remember(services) {
        ChannelScreenRepository(
            channelDao = channelDao,
            videoLibraryDao = videoLibraryDao,
            extractor = NewPipeVideoExtractor,
        )
    }
    val feedStore = remember(channelDao, videoLibraryDao, channelRepository) {
        RoomChildFeedStore(
            channelDao = channelDao,
            videoLibraryDao = videoLibraryDao,
            channelRepository = channelRepository,
        )
    }
    val syncCoordinator = remember(feedStore) {
        ChildFeedSyncCoordinator(feedStore)
    }
    val homeState = remember(profile.id, feedStore, syncCoordinator, scope) {
        TvChildHomeState(
            profileId = profile.id,
            store = feedStore,
            coordinator = syncCoordinator,
            scope = scope,
        )
    }

    var selectedTab by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var navExpanded by remember { mutableStateOf(false) }
    val backStack = remember(profile.id) {
        mutableStateListOf<TvChildRoute>(TvChildRoute.Home)
    }
    val currentRoute = backStack.last()
    val contentFocusRequester = remember { FocusRequester() }

    LaunchedEffect(homeState) {
        homeState.start()
    }
    DisposableEffect(homeState) {
        onDispose { homeState.close() }
    }

    fun goHome() {
        selectedTab = 0
        backStack.clear()
        backStack.add(TvChildRoute.Home)
    }

    fun openParents() {
        onOpenParent()
    }

    fun push(route: TvChildRoute) {
        selectedTab = 0
        backStack.add(route)
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        } else {
            onSwitchProfile()
        }
    }

    BackHandler {
        if (selectedTab != 0) {
            goHome()
        } else if (backStack.size > 1) {
            pop()
        } else {
            onSwitchProfile()
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab != 0) {
            withFrameNanos { }
            runCatching { contentFocusRequester.requestFocus() }
        }
    }

    TvScreenFrame {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            TvNavRail(
                selected = TvDestination.entries[selectedTab],
                onSelect = { destination ->
                    when (destination) {
                        TvDestination.Home -> goHome()
                        TvDestination.Search -> {
                            selectedTab = 1
                            backStack.clear()
                            backStack.add(TvChildRoute.Home)
                        }
                        TvDestination.Favorites -> {
                            selectedTab = 2
                            backStack.clear()
                            backStack.add(TvChildRoute.Home)
                        }
                        TvDestination.Parents -> openParents()
                    }
                },
                onExpandedChange = { navExpanded = it },
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                if (selectedTab == 0) {
                    when (val route = currentRoute) {
                        TvChildRoute.Home -> TvChildHomeScreen(
                            profile = profile,
                            state = homeState,
                            navExpanded = navExpanded,
                            initialFocusRequester = contentFocusRequester,
                            onVideoClick = { video -> push(TvChildRoute.Video(video)) },
                            onChannelClick = { channel -> push(TvChildRoute.Channel(channel.toTarget())) },
                            onRetry = homeState::refresh,
                            modifier = Modifier.fillMaxSize(),
                        )

                        is TvChildRoute.Channel -> ChildChannelRoute(
                            target = route.target,
                            profileId = profile.id,
                            repository = channelRepository,
                            channelDao = channelDao,
                            scope = scope,
                            navExpanded = navExpanded,
                            onBack = { pop() },
                            onVideoClick = { video -> push(TvChildRoute.Video(video)) },
                            onPlaylistClick = { playlist, header ->
                                push(TvChildRoute.Playlist(header, playlist))
                            },
                        )

                        is TvChildRoute.Playlist -> ChildPlaylistRoute(
                            header = route.header,
                            playlist = route.playlist,
                            profileId = profile.id,
                            repository = channelRepository,
                            channelDao = channelDao,
                            scope = scope,
                            navExpanded = navExpanded,
                            onBack = { pop() },
                            onVideoClick = { video -> push(TvChildRoute.Video(video)) },
                        )

                        is TvChildRoute.Video -> TvVideoDetailScreen(
                            video = route.video,
                            onBack = { pop() },
                            onChannelClick = { push(TvChildRoute.Channel(route.video.toChannelTarget())) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    TvPlaceholderScreen(
                        destination = TvDestination.entries[selectedTab],
                        profileName = profile.name,
                        navExpanded = navExpanded,
                        initialFocusRequester = contentFocusRequester,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChildChannelRoute(
    target: ChannelTarget,
    profileId: String,
    repository: ChannelScreenRepository,
    channelDao: com.osratube.data.local.ChannelDao,
    scope: CoroutineScope,
    navExpanded: Boolean,
    onBack: () -> Unit,
    onVideoClick: (TvVideoItem) -> Unit,
    onPlaylistClick: (ChannelPlaylistUi, ChannelHeaderUi) -> Unit,
) {
    val state = remember(target.channelUrl, target.channelName) {
        TvChannelState(
            profileId = profileId,
            target = target,
            repository = repository,
            channelDao = channelDao,
            scope = scope,
        )
    }
    LaunchedEffect(state) { state.start() }
    DisposableEffect(state) { onDispose { state.close() } }

    TvChannelScreen(
        state = state,
        navExpanded = navExpanded,
        onBack = onBack,
        onVideoClick = { video, _ -> onVideoClick(video) },
        onPlaylistClick = onPlaylistClick,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun ChildPlaylistRoute(
    header: ChannelHeaderUi,
    playlist: ChannelPlaylistUi,
    profileId: String,
    repository: ChannelScreenRepository,
    channelDao: com.osratube.data.local.ChannelDao,
    scope: CoroutineScope,
    navExpanded: Boolean,
    onBack: () -> Unit,
    onVideoClick: (TvVideoItem) -> Unit,
) {
    val state = remember(playlist.url, profileId) {
        TvPlaylistState(
            profileId = profileId,
            playlist = playlist,
            header = header,
            repository = repository,
            channelDao = channelDao,
            scope = scope,
        )
    }
    LaunchedEffect(state) { state.start() }
    DisposableEffect(state) { onDispose { state.close() } }

    TvPlaylistScreen(
        playlist = playlist,
        header = header,
        state = state,
        navExpanded = navExpanded,
        onBack = onBack,
        onVideoClick = { video, _ -> onVideoClick(video) },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun FeedChannel.toTarget(): ChannelTarget {
    return ChannelTarget(
        channelUrl = channelUrl,
        channelName = channelName,
        channelKey = channelKey,
        avatarUrl = avatarUrl,
        subscriberCount = -1,
    )
}
