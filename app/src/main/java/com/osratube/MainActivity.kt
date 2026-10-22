package com.osratube

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.osratube.core.navigation.AppScreenState
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.util.findActivity
import com.osratube.data.local.AppDatabase
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.RoomChildFeedStore
import com.osratube.data.security.PinManager
import com.osratube.extractor.AppDownloader
import com.osratube.ui.screens.channel.ChannelScreen
import com.osratube.ui.screens.channel.ChannelScreenMode
import com.osratube.ui.screens.child.ChildBottomBar
import com.osratube.ui.screens.child.ChildHomeState
import com.osratube.ui.screens.child.ChildShellScreen
import com.osratube.ui.screens.child.ChildTab
import com.osratube.ui.screens.onboarding.OnboardingFlow
import com.osratube.ui.screens.parent.ParentDashboardScreen
import com.osratube.ui.screens.picker.ProfilePickerScreen
import com.osratube.ui.screens.pin.CustomPinKeypadScreen
import com.osratube.ui.screens.player.VideoPlayerScreen
import com.osratube.ui.screens.playlist.PlaylistDetailScreen
import com.osratube.ui.screens.timeover.TimeOverScreen
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.OsraTubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NewPipe.init(AppDownloader.init())
        val database = AppDatabase.getDatabase(this)
        val pinManager = PinManager(this)
        val sponsorBlockManager = SponsorBlockManager(this)
        val timeLimitManager = TimeLimitManager(this)
        val onboardingManager = OnboardingManager(this)

        setContent {
            OsraTubeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BgCream
                ) {
                    AppRoot(
                        database = database,
                        pinManager = pinManager,
                        sponsorBlockManager = sponsorBlockManager,
                        timeLimitManager = timeLimitManager,
                        onboardingManager = onboardingManager
                    )
                }
            }
        }
    }
}

@Composable
fun AppRoot(
    database: AppDatabase,
    pinManager: PinManager,
    sponsorBlockManager: SponsorBlockManager,
    timeLimitManager: TimeLimitManager,
    onboardingManager: OnboardingManager
) {
    val channelDao = database.channelDao()
    val videoLibraryDao = database.videoLibraryDao()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = remember(context) { context.findActivity() as? LifecycleOwner }

    val profiles by channelDao.getAllProfiles().collectAsState(initial = emptyList())
    var activeProfileId by rememberSaveable { mutableStateOf<String?>(null) }

    // إذا لم يكتمل المعالج، نعرضه أولاً
    var currentScreen by rememberSaveable {
        mutableStateOf(
            if (!onboardingManager.isCompleted()) AppScreenState.ONBOARDING
            else AppScreenState.PROFILE_PICKER
        )
    }

    var returnScreenAfterPlayer by rememberSaveable { mutableStateOf(AppScreenState.PROFILE_PICKER) }

    val activeProfile = remember(profiles, activeProfileId) {
        profiles.find { it.id == activeProfileId } ?: profiles.firstOrNull()
    }

    val childHomeState = remember(activeProfile?.id) {
        activeProfile?.let { profile ->
            val feedStore = RoomChildFeedStore(channelDao, videoLibraryDao)
            ChildHomeState(
                profileId = profile.id,
                store = feedStore,
                coordinator = ChildFeedSyncCoordinator(feedStore),
                scope = scope
            )
        }
    }
    val childHomeGridState = rememberLazyGridState()
    var refreshFeedOnResume by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val owner = lifecycleOwner
        if (owner == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    refreshFeedOnResume = true
                }
            }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
    }

    LaunchedEffect(childHomeState, currentScreen, refreshFeedOnResume) {
        if (currentScreen == AppScreenState.CHILD_FEED) {
            val state = childHomeState ?: return@LaunchedEffect
            val force = refreshFeedOnResume
            refreshFeedOnResume = false
            state.start(force)
        }
    }

    DisposableEffect(childHomeState) {
        onDispose { childHomeState?.close() }
    }

    LaunchedEffect(activeProfile?.id) {
        childHomeGridState.scrollToItem(0)
    }

    var selectedVideo by remember { mutableStateOf<StreamInfoItem?>(null) }
    var selectedVideoPositionMs by remember { mutableStateOf(0L) }
    var selectedChannelUrl by rememberSaveable { mutableStateOf("") }
    var selectedChannelTarget by remember { mutableStateOf<ChannelTarget?>(null) }
    var selectedChannelReturnScreen by remember { mutableStateOf(AppScreenState.CHILD_FEED) }
    var selectedPlaylist by remember { mutableStateOf<ChannelPlaylistUi?>(null) }
    var selectedPlaylistHeader by remember { mutableStateOf<ChannelHeaderUi?>(null) }
    var selectedPlaylistReturnScreen by remember { mutableStateOf(AppScreenState.CHILD_FEED) }
    var playlistQueue by remember { mutableStateOf<List<ChannelVideoUi>>(emptyList()) }
    var playlistQueueIndex by remember { mutableStateOf(0) }
    var selectedChildTab by rememberSaveable { mutableStateOf(ChildTab.HOME) }
    var isDadPlayingVideo by rememberSaveable { mutableStateOf(false) }

    // عند تبديل اللغة يتم إعادة بناء الـ Activity، وبما أن selectedVideo غير قابل للحفظ
    // فقد يصبح null بينما currentScreen ما زال VIDEO_PLAYER، فنرجع لشاشة آمنة.
    LaunchedEffect(currentScreen, selectedVideo) {
        if (currentScreen == AppScreenState.VIDEO_PLAYER && selectedVideo == null) {
            selectedVideoPositionMs = 0L
            selectedChannelTarget = null
            selectedPlaylist = null
            selectedPlaylistHeader = null
            playlistQueue = emptyList()
            currentScreen =
                if (isDadPlayingVideo) AppScreenState.PARENT_DASHBOARD
                else AppScreenState.CHILD_FEED
        }
    }

    fun onAttemptPlayVideo(
        video: StreamInfoItem,
        currentChannelUrl: String,
        returnScreen: AppScreenState = AppScreenState.CHILD_FEED
    ) {
        val profile = activeProfile ?: return

        if (timeLimitManager.hasReachedLimit(profile.id, profile.dailyLimitMinutes, profile.timeLimitEnabled)) {
            playlistQueue = emptyList()
            currentScreen = AppScreenState.TIME_OVER_SCREEN
            return
        }

        scope.launch(Dispatchers.IO) {
            val isAllowed = channelDao.isChannelAllowed(
                profileId = profile.id,
                channelUrl = currentChannelUrl,
                channelName = video.uploaderName
            ) > 0

            withContext(Dispatchers.Main) {
                if (isAllowed) {
                    selectedVideo = video
                    selectedVideoPositionMs = 0L
                    selectedChannelUrl = currentChannelUrl
                    isDadPlayingVideo = false
                    returnScreenAfterPlayer = returnScreen
                    currentScreen = AppScreenState.VIDEO_PLAYER
                } else {
                    Toast.makeText(context, context.getString(R.string.whitelist_violation), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun startPlaylistPlayback(videos: List<ChannelVideoUi>, startIndex: Int) {
        if (videos.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, videos.lastIndex)
        playlistQueue = videos
        playlistQueueIndex = safeIndex
        val first = videos[safeIndex]
        onAttemptPlayVideo(
            video = first.toStreamInfoItem(),
            currentChannelUrl = first.channelUrl.ifBlank {
                selectedPlaylistHeader?.channelUrl.orEmpty()
            },
            returnScreen = AppScreenState.PLAYLIST
        )
    }

    fun playPlaylistIndex(index: Int) {
        val profile = activeProfile ?: return
        val queue = playlistQueue
        if (index !in queue.indices) return
        if (timeLimitManager.hasReachedLimit(
                profile.id,
                profile.dailyLimitMinutes,
                profile.timeLimitEnabled
            )
        ) {
            playlistQueue = emptyList()
            currentScreen = AppScreenState.TIME_OVER_SCREEN
            return
        }
        val selected = queue[index]
        playlistQueueIndex = index
        selectedVideo = selected.toStreamInfoItem()
        selectedVideoPositionMs = 0L
        selectedChannelUrl = selected.channelUrl.ifBlank {
            selectedPlaylistHeader?.channelUrl.orEmpty()
        }
        isDadPlayingVideo = false
        returnScreenAfterPlayer = AppScreenState.PLAYLIST
    }

    fun advancePlaylist() {
        val profile = activeProfile ?: return
        val queue = playlistQueue
        if (queue.isEmpty()) return
        if (timeLimitManager.hasReachedLimit(
                profile.id,
                profile.dailyLimitMinutes,
                profile.timeLimitEnabled
            )
        ) {
            playlistQueue = emptyList()
            currentScreen = AppScreenState.TIME_OVER_SCREEN
            return
        }

        val nextIndex = playlistQueueIndex + 1
        if (nextIndex >= queue.size) {
            playlistQueue = emptyList()
            return
        }

        val playlistHeader = selectedPlaylistHeader
        scope.launch(Dispatchers.IO) {
            var index = nextIndex
            var next: ChannelVideoUi? = null
            while (index < queue.size) {
                val candidate = queue[index]
                val candidateUrl = candidate.channelUrl.ifBlank {
                    playlistHeader?.channelUrl.orEmpty()
                }
                val allowed = channelDao.isChannelAllowed(
                    profileId = profile.id,
                    channelUrl = candidateUrl,
                    channelName = candidate.channelName
                ) > 0
                val blocked = channelDao.isVideoBlocked(profile.id, candidate.videoId) > 0
                if (allowed && !blocked) {
                    next = candidate
                    break
                }
                index++
            }

            withContext(Dispatchers.Main) {
                val selected = next
                if (selected != null) {
                    playlistQueueIndex = index
                    selectedVideo = selected.toStreamInfoItem()
                    selectedVideoPositionMs = 0L
                    selectedChannelUrl = selected.channelUrl.ifBlank {
                        playlistHeader?.channelUrl.orEmpty()
                    }
                    isDadPlayingVideo = false
                    returnScreenAfterPlayer = AppScreenState.PLAYLIST
                } else {
                    playlistQueue = emptyList()
                }
            }
        }
    }

    when (currentScreen) {
        AppScreenState.ONBOARDING -> {
            OnboardingFlow(
                channelDao = channelDao,
                pinManager = pinManager,
                onboardingManager = onboardingManager,
                onFinished = { firstChildId ->
                    activeProfileId = firstChildId
                    selectedChildTab = ChildTab.HOME
                    currentScreen = AppScreenState.CHILD_FEED
                }
            )
        }

        AppScreenState.PROFILE_PICKER -> {
            ProfilePickerScreen(
                profiles = profiles,
                channelDao = channelDao,
                onSelectProfile = { profile ->
                    activeProfileId = profile.id
                    selectedChildTab = ChildTab.HOME
                    currentScreen = AppScreenState.CHILD_FEED
                },
                onOpenSettings = { currentScreen = AppScreenState.PIN_KEYPAD }
            )
        }

        AppScreenState.PIN_KEYPAD -> {
            CustomPinKeypadScreen(
                pinManager = pinManager,
                onCancel = { currentScreen = AppScreenState.PROFILE_PICKER },
                onSuccess = { currentScreen = AppScreenState.PARENT_DASHBOARD }
            )
        }

        AppScreenState.CHILD_FEED -> {
            ChildShellScreen(
                selectedTab = selectedChildTab,
                onTabSelected = { selectedChildTab = it },
                channelDao = channelDao,
                videoLibraryDao = videoLibraryDao,
                homeState = childHomeState,
                homeGridState = childHomeGridState,
                activeProfile = activeProfile,
                onSwitchAccount = { currentScreen = AppScreenState.PROFILE_PICKER },
                onVideoClick = { video, channelUrl ->
                    playlistQueue = emptyList()
                    onAttemptPlayVideo(video, channelUrl)
                },
                onOpenChannel = { target ->
                    selectedChannelReturnScreen = AppScreenState.CHILD_FEED
                    selectedChannelTarget = target
                    currentScreen = AppScreenState.CHANNEL
                },
                onOpenPlaylist = { playlist, header ->
                    selectedPlaylist = playlist
                    selectedPlaylistHeader = header
                    selectedPlaylistReturnScreen = AppScreenState.CHILD_FEED
                    currentScreen = AppScreenState.PLAYLIST
                }
            )
        }

        AppScreenState.CHANNEL -> {
            val target = selectedChannelTarget
            val profile = activeProfile
            if (target != null && profile != null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        ChannelScreen(
                            target = target,
                            mode = ChannelScreenMode.Child(profile),
                            onBack = {
                                val returningToPlayer =
                                    selectedChannelReturnScreen == AppScreenState.VIDEO_PLAYER &&
                                        selectedVideo != null
                                if (!returningToPlayer) {
                                    selectedChannelTarget = null
                                }
                                currentScreen = if (returningToPlayer) {
                                    AppScreenState.VIDEO_PLAYER
                                } else {
                                    AppScreenState.CHILD_FEED
                                }
                            },
                            onExitParentMode = {
                                selectedChannelTarget = null
                                currentScreen = AppScreenState.CHILD_FEED
                            },
                            onPlayVideo = { video, url ->
                                playlistQueue = emptyList()
                                selectedChannelReturnScreen = AppScreenState.CHILD_FEED
                                onAttemptPlayVideo(
                                    video = video.toStreamInfoItem(),
                                    currentChannelUrl = url,
                                    returnScreen = AppScreenState.CHANNEL
                                )
                            },
                            onOpenPlaylist = { playlist, header ->
                                selectedPlaylist = playlist
                                selectedPlaylistHeader = header
                                selectedPlaylistReturnScreen = AppScreenState.CHANNEL
                                currentScreen = AppScreenState.PLAYLIST
                            }
                        )
                    }

                    ChildBottomBar(
                        selectedTab = selectedChildTab,
                        onTabSelected = { tab ->
                            selectedChildTab = tab
                            selectedChannelTarget = null
                            currentScreen = AppScreenState.CHILD_FEED
                        }
                    )
                }
            } else {
                LaunchedEffect(Unit) {
                    selectedChannelTarget = null
                    currentScreen = AppScreenState.CHILD_FEED
                }
            }
        }

        AppScreenState.PLAYLIST -> {
            val playlist = selectedPlaylist
            val header = selectedPlaylistHeader
            val profile = activeProfile
            if (playlist != null && header != null && profile != null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        PlaylistDetailScreen(
                            playlist = playlist,
                            header = header,
                            activeProfile = profile,
                            onBack = {
                                selectedPlaylist = null
                                selectedPlaylistHeader = null
                                currentScreen =
                                    if (
                                        selectedPlaylistReturnScreen == AppScreenState.CHANNEL &&
                                        selectedChannelTarget != null
                                    ) {
                                        AppScreenState.CHANNEL
                                    } else {
                                        AppScreenState.CHILD_FEED
                                    }
                            },
                            onPlayAll = { videos ->
                                startPlaylistPlayback(videos, 0)
                            },
                            onPlayVideo = { videos, index ->
                                startPlaylistPlayback(videos, index)
                            }
                        )
                    }

                    ChildBottomBar(
                        selectedTab = selectedChildTab,
                        onTabSelected = { tab ->
                            selectedChildTab = tab
                            selectedPlaylist = null
                            selectedPlaylistHeader = null
                            selectedChannelTarget = null
                            currentScreen = AppScreenState.CHILD_FEED
                        }
                    )
                }
            } else {
                LaunchedEffect(Unit) {
                    selectedPlaylist = null
                    selectedPlaylistHeader = null
                    currentScreen = AppScreenState.CHILD_FEED
                }
            }
        }

        AppScreenState.VIDEO_PLAYER -> {
            if (selectedVideo != null) {
                VideoPlayerScreen(
                    video = selectedVideo!!,
                    channelUrl = selectedChannelUrl,
                    activeProfile = if (isDadPlayingVideo) null else activeProfile,
                    sponsorBlockManager = sponsorBlockManager,
                    timeLimitManager = timeLimitManager,
                    initialPositionMs = selectedVideoPositionMs,
                    onPlaybackPositionChanged = { selectedVideoPositionMs = it },
                    onSelectSuggestedVideo = { nextVideo, nextChannelUrl ->
                        playlistQueue = emptyList()
                        selectedVideo = nextVideo
                        selectedVideoPositionMs = 0L
                        selectedChannelUrl = nextChannelUrl
                    },
                    onTimeLimitReached = {
                        playlistQueue = emptyList()
                        currentScreen = AppScreenState.TIME_OVER_SCREEN
                    },
                    onPlaylistAdvance = if (playlistQueue.isNotEmpty()) {
                        { advancePlaylist() }
                    } else {
                        null
                    },
                    playlistVideos = playlistQueue,
                    playlistIndex = playlistQueueIndex,
                    onPlaylistSelected = { index -> playPlaylistIndex(index) },
                    onPlaylistPrevious = if (playlistQueue.isNotEmpty()) {
                        {
                            if (playlistQueueIndex > 0) {
                                playPlaylistIndex(playlistQueueIndex - 1)
                            }
                        }
                    } else {
                        null
                    },
                    onPlaylistNext = if (playlistQueue.isNotEmpty()) {
                        {
                            if (playlistQueueIndex < playlistQueue.lastIndex) {
                                playPlaylistIndex(playlistQueueIndex + 1)
                            }
                        }
                    } else {
                        null
                    },
                    onOpenChannel = if (!isDadPlayingVideo && activeProfile != null) {
                        { target: ChannelTarget ->
                            selectedChannelReturnScreen = AppScreenState.VIDEO_PLAYER
                            selectedChannelTarget = target
                            currentScreen = AppScreenState.CHANNEL
                        }
                    } else {
                        null
                    },
                    onClose = {
                        selectedVideo = null
                        selectedVideoPositionMs = 0L
                        playlistQueue = emptyList()
                        currentScreen = returnScreenAfterPlayer
                    }
                )
            }
        }

        AppScreenState.TIME_OVER_SCREEN -> {
            TimeOverScreen(
                onBackToProfiles = { currentScreen = AppScreenState.PROFILE_PICKER }
            )
        }

        AppScreenState.PARENT_DASHBOARD -> {
            ParentDashboardScreen(
                channelDao = channelDao,
                pinManager = pinManager,
                sponsorBlockManager = sponsorBlockManager,
                profiles = profiles,
                onSelectVideoToWatch = { video, url ->
                    playlistQueue = emptyList()
                    selectedVideo = video
                    selectedVideoPositionMs = 0L
                    selectedChannelUrl = url
                    isDadPlayingVideo = true
                    returnScreenAfterPlayer = AppScreenState.PARENT_DASHBOARD
                    currentScreen = AppScreenState.VIDEO_PLAYER
                },
                onExitParentMode = { currentScreen = AppScreenState.PROFILE_PICKER }
            )
        }
    }
}
