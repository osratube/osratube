package com.osratube

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.osratube.core.navigation.AppScreenState
import com.osratube.data.local.AppDatabase
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.security.PinManager
import com.osratube.extractor.AppDownloader
import com.osratube.ui.screens.child.ChildHomeScreen
import com.osratube.ui.screens.onboarding.OnboardingFlow
import com.osratube.ui.screens.parent.ParentDashboardScreen
import com.osratube.ui.screens.picker.ProfilePickerScreen
import com.osratube.ui.screens.pin.CustomPinKeypadScreen
import com.osratube.ui.screens.player.VideoPlayerScreen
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
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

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

    var selectedVideo by remember { mutableStateOf<StreamInfoItem?>(null) }
    var selectedChannelUrl by rememberSaveable { mutableStateOf("") }
    var isDadPlayingVideo by rememberSaveable { mutableStateOf(false) }

    // عند تبديل اللغة يتم إعادة بناء الـ Activity، وبما أن selectedVideo غير قابل للحفظ
    // فقد يصبح null بينما currentScreen ما زال VIDEO_PLAYER، فنرجع لشاشة آمنة.
    LaunchedEffect(currentScreen, selectedVideo) {
        if (currentScreen == AppScreenState.VIDEO_PLAYER && selectedVideo == null) {
            currentScreen =
                if (isDadPlayingVideo) AppScreenState.PARENT_DASHBOARD
                else AppScreenState.CHILD_FEED
        }
    }

    fun onAttemptPlayVideo(video: StreamInfoItem, currentChannelUrl: String) {
        val profile = activeProfile ?: return

        if (timeLimitManager.hasReachedLimit(profile.id, profile.dailyLimitMinutes, profile.timeLimitEnabled)) {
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
                    selectedChannelUrl = currentChannelUrl
                    isDadPlayingVideo = false
                    returnScreenAfterPlayer = AppScreenState.CHILD_FEED
                    currentScreen = AppScreenState.VIDEO_PLAYER
                } else {
                    Toast.makeText(context, context.getString(R.string.whitelist_violation), Toast.LENGTH_LONG).show()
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
            ChildHomeScreen(
                channelDao = channelDao,
                activeProfile = activeProfile,
                onSwitchAccount = { currentScreen = AppScreenState.PROFILE_PICKER },
                onVideoClick = { video, channelUrl -> onAttemptPlayVideo(video, channelUrl) }
            )
        }

        AppScreenState.VIDEO_PLAYER -> {
            if (selectedVideo != null) {
                VideoPlayerScreen(
                    video = selectedVideo!!,
                    channelUrl = selectedChannelUrl,
                    activeProfile = if (isDadPlayingVideo) null else activeProfile,
                    sponsorBlockManager = sponsorBlockManager,
                    timeLimitManager = timeLimitManager,
                    onSelectSuggestedVideo = { nextVideo, nextChannelUrl ->
                        selectedVideo = nextVideo
                        selectedChannelUrl = nextChannelUrl
                    },
                    onTimeLimitReached = {
                        currentScreen = AppScreenState.TIME_OVER_SCREEN
                    },
                    onClose = {
                        selectedVideo = null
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
                    selectedVideo = video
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
