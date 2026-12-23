package com.osratube.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.RoomChildFeedStore
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.sharedui.screens.child.ChildShellScreen
import com.osratube.sharedui.screens.parent.ChangeParentPinDialog
import com.osratube.sharedui.screens.parent.ParentDashboardData
import com.osratube.sharedui.screens.parent.ParentDashboardScreen
import com.osratube.sharedui.screens.player.PlayableVideo
import com.osratube.sharedui.screens.picker.ProfilePickerScreen
import com.osratube.sharedui.screens.pin.PinScreen
import com.osratube.sharedui.screens.shell.TimeOverPlaceholder
import com.osratube.desktop.onboarding.DesktopOnboardingScreen
import com.osratube.sharedui.resources.*
import com.osratube.sharedui.theme.AppLanguage
import com.osratube.sharedui.layout.OsraWindowSizeProvider
import com.osratube.sharedui.theme.OsraDesktopTheme
import java.util.Locale as JavaLocale
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

private enum class DesktopScreen {
    ONBOARDING,
    PROFILE_PICKER,
    PROFILE_PIN,
    PARENT_PIN,
    CHILD_SHELL,
    PARENT_SHELL,
    TIME_OVER
}

fun main() {
    val services = DesktopServices()
    JavaLocale.setDefault(JavaLocale.forLanguageTag(services.language.tag))

    try {
        application {
            val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
            Window(
                onCloseRequest = ::exitApplication,
                title = "OsraTube | أسرتيوب",
                state = windowState
            ) {
                ConfigureImageLoader(services.dataDir)
                DesktopRoot(services)
            }
        }
    } finally {
        services.close()
    }
}

@Composable
private fun DesktopRoot(services: DesktopServices) {
    var language by remember { mutableStateOf(services.language) }
    var screen by remember {
        mutableStateOf(
            if (services.onboardingManager.isCompleted()) {
                DesktopScreen.PROFILE_PICKER
            } else {
                DesktopScreen.ONBOARDING
            }
        )
    }
    var activeProfile by remember { mutableStateOf<ChildProfile?>(null) }
    var pendingProfile by remember { mutableStateOf<ChildProfile?>(null) }
    var playingVideo by remember { mutableStateOf<PlayableVideo?>(null) }
    var showParentPinSetup by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val actions = remember(services, scope) {
        DesktopChildManagementActions(services, scope)
    }
    val channelDao = remember { services.database.channelDao() }
    val videoLibraryDao = remember { services.database.videoLibraryDao() }
    val watchHistoryDao = remember { services.database.watchHistoryDao() }
    val channelRepository = remember(channelDao, videoLibraryDao) {
        ChannelScreenRepository(
            channelDao = channelDao,
            videoLibraryDao = videoLibraryDao,
            extractor = NewPipeVideoExtractor
        )
    }
    val feedStore = remember(channelDao, videoLibraryDao, channelRepository) {
        RoomChildFeedStore(
            channelDao = channelDao,
            videoLibraryDao = videoLibraryDao,
            channelRepository = channelRepository
        )
    }
    val feedCoordinator = remember(feedStore) {
        ChildFeedSyncCoordinator(feedStore)
    }
    val profilesFlow = remember(channelDao) { channelDao.getAllProfiles() }
    val profiles by profilesFlow.collectAsState(initial = emptyList())
    val channelsByProfile by produceState(
        emptyMap<String, List<AllowedChannel>>(),
        profiles
    ) {
        if (profiles.isEmpty()) {
            value = emptyMap()
            return@produceState
        }
        combine(
            profiles.map { profile ->
                channelDao.getChannelsForProfile(profile.id).map { channels ->
                    profile.id to channels
                }
            }
        ) { pairs ->
            pairs.toMap()
        }.collect { value = it }
    }
    val channelsCounts = channelsByProfile.mapValues { it.value.size }
    val historySince = remember { System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000 }
    val recentHistoryFlow = remember(watchHistoryDao, historySince) {
        watchHistoryDao.observeRecentSince(since = historySince, limit = 50)
    }
    val history by recentHistoryFlow.collectAsState(initial = emptyList())
    val blockedVideosFlow = remember(channelDao) { channelDao.getAllBlockedVideos() }
    val blockedVideos by blockedVideosFlow.collectAsState(initial = emptyList())
    val watchedSecondsToday = profiles.associate { profile ->
        profile.id to services.timeLimitManager.getWatchedSecondsToday(profile.id)
    }
    val parentData = ParentDashboardData(
        profiles = profiles,
        channelsCounts = channelsCounts,
        channelsByProfile = channelsByProfile,
        watchedSecondsToday = watchedSecondsToday,
        history = history,
        blockedVideos = blockedVideos
    )

    fun enterChild(profile: ChildProfile) {
        activeProfile = profile
        screen = if (services.hasReachedLimit(profile)) {
            DesktopScreen.TIME_OVER
        } else {
            DesktopScreen.CHILD_SHELL
        }
    }

    fun selectProfile(profile: ChildProfile) {
        if (profile.passwordEnabled) {
            pendingProfile = profile
            screen = DesktopScreen.PROFILE_PIN
        } else {
            enterChild(profile)
        }
    }

    OsraDesktopTheme(language = language) {
        OsraWindowSizeProvider {
        Box(modifier = Modifier.fillMaxSize()) {
        when (screen) {
            DesktopScreen.ONBOARDING -> {
                DesktopOnboardingScreen(
                    services = services,
                    language = language,
                    onLanguageChange = { nextLanguage ->
                        services.setLanguage(nextLanguage)
                        language = nextLanguage
                    },
                    onFinished = { profile ->
                        activeProfile = profile
                        screen = DesktopScreen.CHILD_SHELL
                    }
                )
            }

            DesktopScreen.PROFILE_PICKER -> {
                ProfilePickerScreen(
                    profiles = profiles,
                    channelsCounts = channelsCounts,
                    language = language,
                    onLanguageChange = { nextLanguage ->
                        services.setLanguage(nextLanguage)
                        language = nextLanguage
                    },
                    onSelectProfile = ::selectProfile,
                    onOpenSettings = {
                        pendingProfile = null
                        if (!services.pinManager.isPinSet() || services.pinManager.isDefaultPin()) {
                            showParentPinSetup = true
                        } else {
                            screen = DesktopScreen.PARENT_PIN
                        }
                    }
                )
            }

            DesktopScreen.PROFILE_PIN -> {
                val profile = pendingProfile
                if (profile == null) {
                    ProfilePickerScreen(
                        profiles = profiles,
                        channelsCounts = channelsCounts,
                        language = language,
                        onLanguageChange = { nextLanguage ->
                            services.setLanguage(nextLanguage)
                            language = nextLanguage
                        },
                        onSelectProfile = ::selectProfile,
                        onOpenSettings = {
                            pendingProfile = null
                            if (!services.pinManager.isPinSet() || services.pinManager.isDefaultPin()) {
                                showParentPinSetup = true
                            } else {
                                screen = DesktopScreen.PARENT_PIN
                            }
                        }
                    )
                } else {
                    PinScreen(
                        title = profile.name,
                        onCancel = {
                            pendingProfile = null
                            screen = DesktopScreen.PROFILE_PICKER
                        },
                        onSuccess = {
                            pendingProfile = null
                            enterChild(profile)
                        },
                        verifyPin = { pin ->
                            services.profilePinManager.verify(profile, pin)
                        },
                        isLockedOut = {
                            services.profilePinManager.isLockedOut(profile.id)
                        }
                    )
                }
            }

            DesktopScreen.PARENT_PIN -> {
                PinScreen(
                    onCancel = { screen = DesktopScreen.PROFILE_PICKER },
                    onSuccess = {
                        if (services.pinManager.isDefaultPin()) {
                            showParentPinSetup = true
                        } else {
                            screen = DesktopScreen.PARENT_SHELL
                        }
                    },
                    verifyPin = services.pinManager::verifyPin,
                    isLockedOut = services.pinManager::isLockedOut
                )
            }

            DesktopScreen.CHILD_SHELL -> {
                val profile = activeProfile
                if (profile == null) {
                    LaunchedEffect(Unit) {
                        screen = DesktopScreen.PROFILE_PICKER
                    }
                } else {
                    ChildShellScreen(
                        profile = profile,
                        channelsCount = channelsCounts[profile.id] ?: 0,
                        approvedChannels = channelsByProfile[profile.id].orEmpty(),
                        blockedVideoIds = blockedVideos
                            .filter { it.profileId == profile.id }
                            .map { it.videoId }
                            .toSet(),
                        extractor = NewPipeVideoExtractor,
                        feedStore = feedStore,
                        feedCoordinator = feedCoordinator,
                        channelRepository = channelRepository,
                        videoLibraryDao = services.database.videoLibraryDao(),
                        onPlayVideo = { playingVideo = it },
                        onSwitchProfile = {
                            activeProfile = null
                            screen = DesktopScreen.PROFILE_PICKER
                        }
                    )
                }
            }

            DesktopScreen.PARENT_SHELL -> {
                ParentDashboardScreen(
                    data = parentData,
                    language = language,
                    actions = actions,
                    extractor = NewPipeVideoExtractor,
                    channelRepository = channelRepository,
                    onPlayVideo = { playingVideo = it },
                    verifyParentPin = services.pinManager::verifyPin,
                    onChangeParentPin = services.pinManager::setPin,
                    onLanguageChange = { nextLanguage ->
                        services.setLanguage(nextLanguage)
                        language = nextLanguage
                    },
                    onExitParentMode = {
                        activeProfile = null
                        screen = DesktopScreen.PROFILE_PICKER
                    }
                )
            }

            DesktopScreen.TIME_OVER -> {
                TimeOverPlaceholder(
                    onBackToProfiles = {
                        activeProfile = null
                        screen = DesktopScreen.PROFILE_PICKER
                    }
                )
            }
        }
        val playerVideo = playingVideo
        if (playerVideo != null) {
            DesktopVideoPlayer(
                video = playerVideo,
                profile = if (screen == DesktopScreen.CHILD_SHELL) activeProfile else null,
                extractor = NewPipeVideoExtractor,
                watchHistoryDao = watchHistoryDao,
                timeLimitManager = services.timeLimitManager,
                blockedVideoIds = if (screen == DesktopScreen.CHILD_SHELL) {
                    blockedVideos
                        .filter { it.profileId == activeProfile?.id }
                        .map { it.videoId }
                        .toSet()
                } else {
                    emptySet()
                },
                onPlayVideo = { playingVideo = it },
                onClose = { playingVideo = null },
                onLimitReached = {
                    playingVideo = null
                    screen = DesktopScreen.TIME_OVER
                }
            )
        }
        if (showParentPinSetup) {
            ChangeParentPinDialog(
                title = stringResource(
                    if (services.pinManager.isPinSet()) {
                        Res.string.force_change_pin_title
                    } else {
                        Res.string.create_parent_pin_title
                    }
                ),
                requireCurrentPin = services.pinManager.isPinSet(),
                verifyCurrentPin = services.pinManager::verifyPin,
                onSavePin = { pin ->
                    services.pinManager.setPin(pin)
                    showParentPinSetup = false
                    screen = DesktopScreen.PARENT_SHELL
                },
                onDismiss = { showParentPinSetup = false }
            )
        }
        }
        }
    }
}
