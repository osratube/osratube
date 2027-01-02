package com.osratube

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.osratube.core.model.toStreamInfoItem
import com.osratube.core.navigation.AppScreenState
import com.osratube.core.navigation.ParentNavTab
import com.osratube.core.navigation.StartupProfileSelectionDecision
import com.osratube.core.navigation.decideStartupProfileSelection
import com.osratube.core.search.SearchSessionHolder
import com.osratube.core.update.AppUpdateStatus
import com.osratube.core.update.InstallOutcome
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.util.LocaleHelper
import com.osratube.core.util.findActivity
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.MetadataLocaleManager
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.getDatabase
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.RoomChildFeedStore
import com.osratube.data.security.PinManager
import com.osratube.data.security.ProfilePinManager
import com.osratube.data.storage.SharedPreferencesKeyValueStore
import com.osratube.data.update.AppUpdateManager
import com.osratube.extractor.AppDownloader
import com.osratube.extractor.NewPipeVideoExtractor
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
import com.osratube.ui.components.LocalShowOriginalTitles
import com.osratube.ui.screens.pin.ParentPinSetupScreen
import com.osratube.ui.screens.player.PlayerDiagnostics
import com.osratube.ui.screens.player.VideoPlayerScreen
import com.osratube.ui.screens.playlist.PlaylistDetailScreen
import com.osratube.ui.screens.timeover.TimeOverScreen
import com.osratube.ui.search.PhoneChildSearchState
import com.osratube.ui.search.PhoneParentSearchState
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.OsraTubeTheme
import com.osratube.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NewPipe.init(
            AppDownloader.init(),
            Localization(LocaleHelper.getCurrentLanguageCode())
        )
        PlayerDiagnostics.installExtractionPathLogger(this)
        val database = AppDatabase.getDatabase(this)
        lifecycleScope.launch(Dispatchers.IO) {
            MetadataLocaleManager.ensureCurrentLocale(
                SharedPreferencesKeyValueStore(applicationContext, "metadata_prefs"),
                database.videoLibraryDao()
            )
        }
        val pinManager = PinManager(
            SharedPreferencesKeyValueStore(this, "osratube_security"),
            createDefaultPin = false
        )
        val sponsorBlockManager = SponsorBlockManager(
            SharedPreferencesKeyValueStore(this, "osratube_sponsorblock")
        )
        val timeLimitManager = TimeLimitManager(
            SharedPreferencesKeyValueStore(this, "osratube_timelimits")
        )
        val onboardingManager = OnboardingManager(
            SharedPreferencesKeyValueStore(this, "osratube_onboarding")
        )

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

    val updateManager = remember(context) { AppUpdateManager.get(context) }
    var startupUpdateStatus by remember { mutableStateOf<AppUpdateStatus.Available?>(null) }
    var showStartupUpdateDialog by remember { mutableStateOf(false) }
    var isStartupDownloading by remember { mutableStateOf(false) }
    var startupDownloadPct by remember { mutableIntStateOf(0) }
    var startupUpdateNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val result = updateManager.checkForUpdate(force = true)
        if (result is AppUpdateStatus.Available) {
            startupUpdateStatus = result
            showStartupUpdateDialog = true
        }
    }

    val profilesFlow = remember(channelDao) {
        channelDao.getAllProfiles().catch { emit(emptyList()) }
    }
    val profilesState by profilesFlow.collectAsState(initial = null as List<ChildProfile>?)
    val profiles = profilesState.orEmpty()
    var activeProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    val childSearchSessions = remember {
        SearchSessionHolder<String, PhoneChildSearchState>(trim = { it.trim() })
    }
    val parentSearchSessions = remember {
        SearchSessionHolder<String, PhoneParentSearchState>(trim = { it.trim() })
    }
    var selectedParentTab by remember { mutableStateOf(ParentNavTab.HOME) }
    var startupAutoSelectConsumed by remember { mutableStateOf(false) }
    var startupPinProfileId by remember { mutableStateOf<String?>(null) }
    val profilePinManager = remember(context) {
        ProfilePinManager(
            SharedPreferencesKeyValueStore(
                context.applicationContext,
                "osratube_profile_security"
            )
        )
    }
    fun clearAllSearchSessions() {
        childSearchSessions.clearAll()
        parentSearchSessions.clearAll()
        selectedParentTab = ParentNavTab.HOME
    }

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
            val channelRepository = ChannelScreenRepository(
                channelDao = channelDao,
                videoLibraryDao = videoLibraryDao,
                extractor = NewPipeVideoExtractor
            )
            val feedStore = RoomChildFeedStore(
                channelDao = channelDao,
                videoLibraryDao = videoLibraryDao,
                channelRepository = channelRepository,
                watchHistoryDao = database.watchHistoryDao()
            )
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

    var selectedChildTab by rememberSaveable { mutableStateOf(ChildTab.HOME) }

    LaunchedEffect(childHomeState, currentScreen, selectedChildTab) {
        if (currentScreen == AppScreenState.CHILD_FEED && selectedChildTab == ChildTab.HOME) {
            childHomeState?.start(force = false)
            childHomeState?.refreshIfPending()
        }
    }

    LaunchedEffect(videoLibraryDao, childHomeState) {
        var lastSeenCompletedAt = System.currentTimeMillis()
        videoLibraryDao.observeAllIndexStates().collect { states ->
            val newestCompletedAt = states
                .filter { it.status == com.osratube.core.model.ChannelIndexStatus.COMPLETED }
                .maxOfOrNull { it.updatedAt } ?: 0L
            if (newestCompletedAt > lastSeenCompletedAt) {
                lastSeenCompletedAt = newestCompletedAt
                childHomeState?.markNewVideosAvailable()
            }
        }
    }

    DisposableEffect(childHomeState) {
        onDispose { childHomeState?.close() }
    }

    LaunchedEffect(activeProfile?.id) {
        childHomeGridState.scrollToItem(0)
    }

    var selectedVideo by remember { mutableStateOf<StreamInfoItem?>(null) }
    val playbackPositions = remember { mutableMapOf<String, Long>() }
    var isPlayerSessionActive by remember { mutableStateOf(false) }
    var selectedChannelUrl by rememberSaveable { mutableStateOf("") }
    var selectedChannelTarget by remember { mutableStateOf<ChannelTarget?>(null) }
    var selectedChannelReturnScreen by remember { mutableStateOf(AppScreenState.CHILD_FEED) }
    val channelVideoListStates = remember { mutableMapOf<String, LazyListState>() }
    var selectedPlaylist by remember { mutableStateOf<ChannelPlaylistUi?>(null) }
    var selectedPlaylistHeader by remember { mutableStateOf<ChannelHeaderUi?>(null) }
    var selectedPlaylistReturnScreen by remember { mutableStateOf(AppScreenState.CHILD_FEED) }
    var playlistQueue by remember { mutableStateOf<List<ChannelVideoUi>>(emptyList()) }
    var playlistQueueIndex by remember { mutableStateOf(0) }
    var isDadPlayingVideo by rememberSaveable { mutableStateOf(false) }

    fun clearPlaybackSession() {
        selectedVideo = null
        isPlayerSessionActive = false
        playbackPositions.clear()
        playlistQueue = emptyList()
        playlistQueueIndex = 0
        selectedChannelReturnScreen = AppScreenState.CHILD_FEED
        selectedPlaylistReturnScreen = AppScreenState.CHILD_FEED
        isDadPlayingVideo = false
    }

    fun endPlayerSession() {
        clearPlaybackSession()
        selectedChannelTarget = null
        selectedPlaylist = null
        selectedPlaylistHeader = null
        returnScreenAfterPlayer = AppScreenState.CHILD_FEED
    }

    fun selectChildProfile(profile: ChildProfile) {
        clearAllSearchSessions()
        endPlayerSession()
        activeProfileId = profile.id
        selectedChildTab = ChildTab.HOME
        currentScreen = AppScreenState.CHILD_FEED
    }

    val startupDecision = decideStartupProfileSelection(
        profileCount = profilesState?.size,
        autoSelectConsumed = startupAutoSelectConsumed,
    )
    val startupPinProfile = remember(profiles, startupPinProfileId) {
        profiles.firstOrNull { it.id == startupPinProfileId }
    }

    LaunchedEffect(profilesState, startupAutoSelectConsumed, currentScreen) {
        val loaded = profilesState ?: return@LaunchedEffect
        if (startupAutoSelectConsumed) return@LaunchedEffect
        if (currentScreen != AppScreenState.PROFILE_PICKER) {
            startupAutoSelectConsumed = true
            return@LaunchedEffect
        }
        when (decideStartupProfileSelection(loaded.size, startupAutoSelectConsumed)) {
            StartupProfileSelectionDecision.LOADING -> Unit
            StartupProfileSelectionDecision.SHOW_PICKER -> startupAutoSelectConsumed = true
            StartupProfileSelectionDecision.AUTO_SELECT -> {
                startupAutoSelectConsumed = true
                val onlyProfile = loaded.singleOrNull() ?: return@LaunchedEffect
                if (onlyProfile.passwordEnabled) {
                    startupPinProfileId = onlyProfile.id
                } else {
                    selectChildProfile(onlyProfile)
                }
            }
        }
    }

    // عند تبديل اللغة يتم إعادة بناء الـ Activity، وبما أن selectedVideo غير قابل للحفظ
    // فقد يصبح null بينما currentScreen ما زال VIDEO_PLAYER، فنرجع لشاشة آمنة.
    LaunchedEffect(currentScreen, selectedVideo) {
        if (currentScreen == AppScreenState.VIDEO_PLAYER && selectedVideo == null) {
            val destination =
                if (isDadPlayingVideo) AppScreenState.PARENT_DASHBOARD
                else AppScreenState.CHILD_FEED
            endPlayerSession()
            currentScreen = destination
        }
    }

    fun onAttemptPlayVideo(
        video: StreamInfoItem,
        currentChannelUrl: String,
        returnScreen: AppScreenState = AppScreenState.CHILD_FEED
    ) {
        val profile = activeProfile ?: return

        if (timeLimitManager.hasReachedLimit(profile.id, profile.dailyLimitMinutes, profile.timeLimitEnabled)) {
            clearAllSearchSessions()
            endPlayerSession()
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
                    playbackPositions.clear()
                    selectedVideo = video
                    isPlayerSessionActive = true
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
            clearAllSearchSessions()
            endPlayerSession()
            currentScreen = AppScreenState.TIME_OVER_SCREEN
            return
        }
        val selected = queue[index]
        playlistQueueIndex = index
        selectedVideo = selected.toStreamInfoItem()
        isPlayerSessionActive = true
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
            clearAllSearchSessions()
            endPlayerSession()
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
                    isPlayerSessionActive = true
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

    val playerSessionVisible = isPlayerSessionActive &&
        selectedVideo != null &&
        (
            currentScreen == AppScreenState.VIDEO_PLAYER ||
                currentScreen == AppScreenState.CHANNEL ||
                currentScreen == AppScreenState.PLAYLIST
        )

    val showOriginalTitles = if (
        currentScreen == AppScreenState.PARENT_DASHBOARD || isDadPlayingVideo
    ) {
        true
    } else {
        activeProfile?.showOriginalTitles ?: true
    }

    CompositionLocalProvider(LocalShowOriginalTitles provides showOriginalTitles) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (playerSessionVisible) {
            val video = selectedVideo!!
            VideoPlayerScreen(
                video = video,
                channelUrl = selectedChannelUrl,
                activeProfile = if (isDadPlayingVideo) null else activeProfile,
                sponsorBlockManager = sponsorBlockManager,
                timeLimitManager = timeLimitManager,
                isCastAllowed = isDadPlayingVideo || activeProfile?.castEnabled == true,
                isPlayerActive = currentScreen == AppScreenState.VIDEO_PLAYER,
                initialPositionMs = playbackPositions[video.url] ?: 0L,
                onPlaybackPositionChanged = { url, position ->
                    playbackPositions[url] = position
                },
                onSelectSuggestedVideo = { nextVideo, nextChannelUrl ->
                    playbackPositions.clear()
                    playlistQueue = emptyList()
                    selectedVideo = nextVideo
                    isPlayerSessionActive = true
                    selectedChannelUrl = nextChannelUrl
                },
                onTimeLimitReached = {
                    clearAllSearchSessions()
                    endPlayerSession()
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
                    val destination = returnScreenAfterPlayer
                    val keepChannel = destination == AppScreenState.CHANNEL
                    val keepPlaylist = destination == AppScreenState.PLAYLIST
                    val playlistReturnScreen = selectedPlaylistReturnScreen
                    val playlistReturnsToChannel =
                        playlistReturnScreen == AppScreenState.CHANNEL
                    clearPlaybackSession()
                    if (!keepChannel && !(keepPlaylist && playlistReturnsToChannel)) {
                        selectedChannelTarget = null
                    }
                    if (keepPlaylist) {
                        selectedPlaylistReturnScreen = playlistReturnScreen
                    } else {
                        selectedPlaylist = null
                        selectedPlaylistHeader = null
                    }
                    currentScreen = destination
                }
            )
        }

        when (currentScreen) {
            AppScreenState.ONBOARDING -> {
                OnboardingFlow(
                    channelDao = channelDao,
                    pinManager = pinManager,
                    onboardingManager = onboardingManager,
                    onFinished = { firstChildId ->
                        clearAllSearchSessions()
                        startupAutoSelectConsumed = true
                        activeProfileId = firstChildId
                        selectedChildTab = ChildTab.HOME
                        currentScreen = AppScreenState.CHILD_FEED
                    }
                )
            }

            AppScreenState.PROFILE_PICKER -> {
                val showStartupLoading = profilesState == null || (
                    !startupAutoSelectConsumed &&
                        startupDecision == StartupProfileSelectionDecision.AUTO_SELECT
                    )
                val pinProfile = startupPinProfile
                when {
                    showStartupLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(BgCream),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = BlueButton)
                        }
                    }

                    pinProfile != null -> CustomPinKeypadScreen(
                        title = pinProfile.name,
                        onCancel = { startupPinProfileId = null },
                        onSuccess = {
                            startupPinProfileId = null
                            selectChildProfile(pinProfile)
                        },
                        onVerifyPin = { pin -> profilePinManager.verify(pinProfile, pin) },
                        isLockedOut = { profilePinManager.isLockedOut(pinProfile.id) }
                    )

                    else -> ProfilePickerScreen(
                        profiles = profiles,
                        channelDao = channelDao,
                        onSelectProfile = { profile ->
                            selectChildProfile(profile)
                        },
                        onOpenSettings = {
                            clearAllSearchSessions()
                            currentScreen = if (pinManager.isPinSet()) {
                                AppScreenState.PIN_KEYPAD
                            } else {
                                AppScreenState.PARENT_PIN_SETUP
                            }
                        }
                    )
                }
            }

            AppScreenState.PARENT_PIN_SETUP -> {
                ParentPinSetupScreen(
                    pinManager = pinManager,
                    onCancel = { currentScreen = AppScreenState.PROFILE_PICKER },
                    onSuccess = { currentScreen = AppScreenState.PARENT_DASHBOARD }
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
                val childSearchState = activeProfile?.let { profile ->
                    childSearchSessions.getOrPut(profile.id) { PhoneChildSearchState() }
                }
                ChildShellScreen(
                    selectedTab = selectedChildTab,
                    onTabSelected = { selectedChildTab = it },
                    channelDao = channelDao,
                    videoLibraryDao = videoLibraryDao,
                    homeState = childHomeState,
                    homeGridState = childHomeGridState,
                    activeProfile = activeProfile,
                    searchState = childSearchState,
                    onSwitchAccount = {
                        clearAllSearchSessions()
                        endPlayerSession()
                        currentScreen = AppScreenState.PROFILE_PICKER
                    },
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
                    val channelListKey = "${target.channelKey ?: target.channelUrl}:${profile.id}"
                    val channelVideoListState = remember(channelListKey) {
                        channelVideoListStates.getOrPut(channelListKey) { LazyListState() }
                    }
                    PlayerOverlay {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f)) {
                                ChannelScreen(
                                    target = target,
                                    mode = ChannelScreenMode.Child(profile),
                                    videoListState = channelVideoListState,
                                    onBack = {
                                        val returningToPlayer =
                                            selectedChannelReturnScreen == AppScreenState.VIDEO_PLAYER &&
                                                selectedVideo != null &&
                                                isPlayerSessionActive
                                        if (returningToPlayer) {
                                            currentScreen = AppScreenState.VIDEO_PLAYER
                                        } else {
                                            endPlayerSession()
                                            currentScreen = AppScreenState.CHILD_FEED
                                        }
                                    },
                                    onExitParentMode = {
                                        endPlayerSession()
                                        currentScreen = AppScreenState.CHILD_FEED
                                    },
                                    onPlayVideo = { video, url ->
                                        playlistQueue = emptyList()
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
                                    endPlayerSession()
                                    currentScreen = AppScreenState.CHILD_FEED
                                }
                            )
                        }
                    }
                } else {
                    LaunchedEffect(Unit) {
                        endPlayerSession()
                        currentScreen = AppScreenState.CHILD_FEED
                    }
                }
            }

            AppScreenState.PLAYLIST -> {
                val playlist = selectedPlaylist
                val header = selectedPlaylistHeader
                val profile = activeProfile
                if (playlist != null && header != null && profile != null) {
                    PlayerOverlay {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f)) {
                                PlaylistDetailScreen(
                                    playlist = playlist,
                                    header = header,
                                    activeProfile = profile,
                                    onBack = {
                                        val destination =
                                            if (
                                                selectedPlaylistReturnScreen == AppScreenState.CHANNEL &&
                                                selectedChannelTarget != null
                                            ) {
                                                AppScreenState.CHANNEL
                                            } else {
                                                AppScreenState.CHILD_FEED
                                            }
                                        selectedPlaylist = null
                                        selectedPlaylistHeader = null
                                        if (destination == AppScreenState.CHILD_FEED) {
                                            endPlayerSession()
                                        }
                                        currentScreen = destination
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
                                    endPlayerSession()
                                    currentScreen = AppScreenState.CHILD_FEED
                                }
                            )
                        }
                    }
                } else {
                    LaunchedEffect(Unit) {
                        endPlayerSession()
                        currentScreen = AppScreenState.CHILD_FEED
                    }
                }
            }

            AppScreenState.VIDEO_PLAYER -> Unit

            AppScreenState.TIME_OVER_SCREEN -> {
                TimeOverScreen(
                    onBackToProfiles = {
                        endPlayerSession()
                        currentScreen = AppScreenState.PROFILE_PICKER
                    }
                )
            }

            AppScreenState.PARENT_DASHBOARD -> {
                val parentSearchState = parentSearchSessions.getOrPut("parent") { PhoneParentSearchState() }
                ParentDashboardScreen(
                    channelDao = channelDao,
                    watchHistoryDao = database.watchHistoryDao(),
                    pinManager = pinManager,
                    sponsorBlockManager = sponsorBlockManager,
                    timeLimitManager = timeLimitManager,
                    profiles = profiles,
                    selectedTab = selectedParentTab,
                    onSelectTab = { selectedParentTab = it },
                    parentSearchState = parentSearchState,
                    onSelectVideoToWatch = { video, url ->
                        playbackPositions.clear()
                        playlistQueue = emptyList()
                        selectedVideo = video
                        isPlayerSessionActive = true
                        selectedChannelUrl = url
                        isDadPlayingVideo = true
                        returnScreenAfterPlayer = AppScreenState.PARENT_DASHBOARD
                        currentScreen = AppScreenState.VIDEO_PLAYER
                    },
                    onExitParentMode = {
                        clearAllSearchSessions()
                        endPlayerSession()
                        currentScreen = AppScreenState.PROFILE_PICKER
                    }
                )
            }
        }
    }

    val pendingUpdate = startupUpdateStatus
    if (showStartupUpdateDialog && pendingUpdate != null) {
        val isArabic = java.util.Locale.getDefault().language == "ar"
        val notes = if (isArabic) {
            pendingUpdate.info.notesAr.ifBlank { pendingUpdate.info.notesEn }
        } else {
            pendingUpdate.info.notesEn.ifBlank { pendingUpdate.info.notesAr }
        }
        val isCached = remember(pendingUpdate.info, isStartupDownloading) {
            updateManager.isApkCached(pendingUpdate.info)
        }
        AlertDialog(
            onDismissRequest = {
                if (!isStartupDownloading) showStartupUpdateDialog = false
            },
            title = {
                Text(
                    text = stringResource(
                        id = if (pendingUpdate.isUrgent) R.string.update_urgent_title else R.string.update_available_title,
                        pendingUpdate.info.latestVersionName
                    ),
                    fontWeight = FontWeight.Bold,
                    color = if (pendingUpdate.isUrgent) ErrorRed else BlueButton
                )
            },
            text = {
                Column {
                    if (notes.isNotBlank()) {
                        Text(text = notes, color = TextSecondary)
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    if (isStartupDownloading) {
                        LinearProgressIndicator(
                            progress = { startupDownloadPct / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(id = R.string.update_downloading_pct, startupDownloadPct),
                            color = TextSecondary
                        )
                    } else if (startupUpdateNotice != null) {
                        Text(text = startupUpdateNotice.orEmpty(), color = ErrorRed)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isStartupDownloading,
                    onClick = {
                        isStartupDownloading = true
                        startupDownloadPct = 0
                        startupUpdateNotice = null
                        scope.launch {
                            val res = updateManager.downloadAndInstall(pendingUpdate.info) { pct ->
                                startupDownloadPct = pct
                            }
                            isStartupDownloading = false
                            res.onSuccess { outcome ->
                                if (outcome == InstallOutcome.PERMISSION_REQUIRED) {
                                    startupUpdateNotice = context.getString(R.string.update_permission_required)
                                }
                            }.onFailure { err ->
                                startupUpdateNotice = context.getString(
                                    R.string.update_failed,
                                    err.localizedMessage ?: "Error"
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pendingUpdate.isUrgent) ErrorRed else BlueButton
                    )
                ) {
                    Text(
                        text = stringResource(
                            id = if (isCached) R.string.update_install_ready_btn else R.string.update_now_btn
                        )
                    )
                }
            },
            dismissButton = {
                if (!isStartupDownloading) {
                    TextButton(onClick = { showStartupUpdateDialog = false }) {
                        Text(text = stringResource(id = R.string.update_later_btn))
                    }
                }
            }
        )
    }
    }
}

@Composable
private fun PlayerOverlay(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                                .changes
                                .forEach { it.consume() }
                        }
                    }
                }
        )
        content()
    }
}
