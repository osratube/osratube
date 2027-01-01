package com.osratube.tv.ui.screens.child

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.FeedChannel
import com.osratube.data.repository.RoomChildFeedStore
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
import com.osratube.tv.ui.screens.player.TvPlayerScreen
import com.osratube.tv.ui.search.TvChildSearchState
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvMotion
import com.osratube.tv.ui.theme.TvRail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private sealed interface TvChildRoute {
    data object Home : TvChildRoute
    data class Channel(val target: ChannelTarget) : TvChildRoute
    data class Playlist(
        val header: ChannelHeaderUi,
        val playlist: ChannelPlaylistUi,
    ) : TvChildRoute
    data class Player(
        val video: TvVideoItem,
        val playlist: List<TvVideoItem> = emptyList(),
        val playlistIndex: Int = 0,
        val returnTab: Int = 0,
    ) : TvChildRoute
}

@Composable
internal fun TvChildShellScreen(
    profile: ChildProfile,
    services: TvServices,
    searchState: TvChildSearchState,
    onSwitchProfile: () -> Unit,
    onOpenParent: () -> Unit,
    onTimeLimitReached: () -> Unit,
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
    val feedStore = remember(channelDao, videoLibraryDao, channelRepository, services) {
        RoomChildFeedStore(
            channelDao = channelDao,
            videoLibraryDao = videoLibraryDao,
            channelRepository = channelRepository,
            watchHistoryDao = services.database.watchHistoryDao(),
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
    var railHasFocus by remember { mutableStateOf(false) }
    val backStack = remember(profile.id) {
        mutableStateListOf<TvChildRoute>(TvChildRoute.Home)
    }
    val currentRoute = backStack.last()
    val contentFocusRequester = remember { FocusRequester() }
    val railSelectedFocusRequester = remember { FocusRequester() }
    val homeListState = rememberLazyListState()

    val railWidth by animateDpAsState(
        targetValue = if (railHasFocus) TvRail.Width else 0.dp,
        animationSpec = tween(
            durationMillis = TvMotion.StandardMillis,
            easing = FastOutSlowInEasing,
        ),
        label = "TvRailWidth",
    )

    LaunchedEffect(homeState) {
        homeState.start()
    }

    LaunchedEffect(videoLibraryDao, homeState) {
        var lastSeenUpdatedAt = System.currentTimeMillis()
        videoLibraryDao.observeAllIndexStates().collect { states ->
            val newestUpdatedAt = states.maxOfOrNull { it.updatedAt } ?: 0L
            if (newestUpdatedAt > lastSeenUpdatedAt) {
                lastSeenUpdatedAt = newestUpdatedAt
                if (homeState.newVideos.size < 5) {
                    // Empty/near-empty Home: safe to refresh automatically.
                    homeState.refresh()
                } else {
                    // Keep current focus/scroll; apply on next return to Home.
                    homeState.markNewVideosAvailable()
                }
            }
        }
    }

    DisposableEffect(homeState) {
        onDispose { homeState.close() }
    }

    fun goHome() {
        selectedTab = 0
        backStack.clear()
        backStack.add(TvChildRoute.Home)
        homeState.refreshIfPending()
    }

    fun push(route: TvChildRoute) {
        backStack.add(route)
    }

    fun pop() {
        if (backStack.size > 1) {
            val popped = backStack.removeAt(backStack.lastIndex)
            if (popped is TvChildRoute.Player) {
                selectedTab = popped.returnTab
            }
            if (currentRoute is TvChildRoute.Home && selectedTab == 0) {
                homeState.refreshIfPending()
            }
        } else {
            onSwitchProfile()
        }
    }

    fun openRail() {
        railHasFocus = true
        scope.launch {
            withFrameNanos { }
            runCatching { railSelectedFocusRequester.requestFocus() }
        }
    }

    fun closeRail() {
        railHasFocus = false
        scope.launch {
            withFrameNanos { }
            runCatching { contentFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        when {
            railHasFocus -> closeRail()
            selectedTab != 0 -> goHome()
            backStack.size > 1 -> pop()
            else -> onSwitchProfile()
        }
    }

    if (currentRoute is TvChildRoute.Player) {
        val playerRoute = currentRoute as TvChildRoute.Player
        TvPlayerScreen(
            video = playerRoute.video,
            profile = profile,
            services = services,
            playlist = playerRoute.playlist,
            playlistIndex = playerRoute.playlistIndex,
            onBack = { pop() },
            onOpenChannel = { videoItem ->
                push(TvChildRoute.Channel(videoItem.toChannelTarget()))
            },
            onVideoChange = { newVideo, newPlaylist, newIndex ->
                if (backStack.isNotEmpty() && backStack.last() is TvChildRoute.Player) {
                    val current = backStack.last() as TvChildRoute.Player
                    if (current.returnTab == 1) {
                        searchState.pendingFocusVideoId = newVideo.videoId
                    }
                    backStack[backStack.lastIndex] = TvChildRoute.Player(
                        video = newVideo,
                        playlist = newPlaylist,
                        playlistIndex = newIndex,
                        returnTab = current.returnTab,
                    )
                }
            },
            onTimeLimitReached = onTimeLimitReached,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(TvBackground),
    ) {
        Box(
            modifier = Modifier
                .width(railWidth)
                .fillMaxHeight()
                .clipToBounds()
                .onFocusChanged { state ->
                    railHasFocus = state.hasFocus
                },
        ) {
            if (railWidth > 0.dp || railHasFocus) {
                TvNavRail(
                    selected = TvDestination.entries[selectedTab],
                    profile = profile,
                    onSwitchProfile = onSwitchProfile,
                    selectedFocusRequester = railSelectedFocusRequester,
                    onSelect = { destination ->
                        when (destination) {
                            TvDestination.Home -> goHome()
                            TvDestination.Search -> {
                                if (profile.searchEnabled) {
                                    selectedTab = 1
                                    backStack.clear()
                                    backStack.add(TvChildRoute.Home)
                                } else {
                                    goHome()
                                }
                            }
                            TvDestination.Favorites -> {
                                selectedTab = 2
                                backStack.clear()
                                backStack.add(TvChildRoute.Home)
                            }
                            TvDestination.Parents -> onOpenParent()
                        }
                    },
                    onRequestContentFocus = { closeRail() },
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            TvScreenFrame {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (selectedTab) {
                        0 -> {
                            when (val route = currentRoute) {
                                TvChildRoute.Home -> TvChildHomeScreen(
                                    profile = profile,
                                    state = homeState,
                                    listState = homeListState,
                                    railVisible = railHasFocus,
                                    initialFocusRequester = contentFocusRequester,
                                    onOpenRail = { openRail() },
                                    onVideoClick = { video -> push(TvChildRoute.Player(video = video, returnTab = 0)) },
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
                                    railVisible = railHasFocus,
                                    railReturnFocusRequester = contentFocusRequester,
                                    onOpenRail = { openRail() },
                                    onBack = { pop() },
                                    onVideoClick = { video -> push(TvChildRoute.Player(video = video, returnTab = 0)) },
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
                                    railVisible = railHasFocus,
                                    railReturnFocusRequester = contentFocusRequester,
                                    onOpenRail = { openRail() },
                                    onBack = { pop() },
                                    onVideoClick = { video -> push(TvChildRoute.Player(video = video, returnTab = 0)) },
                                )

                                is TvChildRoute.Player -> Unit
                            }
                        }
                        1 -> {
                            TvSearchScreen(
                                profile = profile,
                                channelDao = channelDao,
                                videoLibraryDao = videoLibraryDao,
                                searchState = searchState,
                                railVisible = railHasFocus,
                                initialFocusRequester = contentFocusRequester,
                                onOpenRail = { openRail() },
                                onVideoClick = { video, playlist, index ->
                                    push(
                                        TvChildRoute.Player(
                                            video = video,
                                            playlist = playlist,
                                            playlistIndex = index,
                                            returnTab = 1,
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        2 -> {
                            TvFavoritesScreen(
                                profile = profile,
                                videoLibraryDao = videoLibraryDao,
                                railVisible = railHasFocus,
                                initialFocusRequester = contentFocusRequester,
                                onOpenRail = { openRail() },
                                onVideoClick = { video -> push(TvChildRoute.Player(video = video, returnTab = 2)) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            TvPlaceholderScreen(
                                destination = TvDestination.entries[selectedTab],
                                profileName = profile.name,
                                railVisible = railHasFocus,
                                onOpenRail = { openRail() },
                                initialFocusRequester = contentFocusRequester,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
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
    channelDao: ChannelDao,
    scope: CoroutineScope,
    railVisible: Boolean,
    railReturnFocusRequester: FocusRequester,
    onOpenRail: () -> Unit,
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
        railVisible = railVisible,
        railReturnFocusRequester = railReturnFocusRequester,
        onOpenRail = onOpenRail,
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
    channelDao: ChannelDao,
    scope: CoroutineScope,
    railVisible: Boolean,
    railReturnFocusRequester: FocusRequester,
    onOpenRail: () -> Unit,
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
        railVisible = railVisible,
        railReturnFocusRequester = railReturnFocusRequester,
        onOpenRail = onOpenRail,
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
