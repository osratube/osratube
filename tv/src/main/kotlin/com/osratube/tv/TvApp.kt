package com.osratube.tv

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.osratube.core.navigation.StartupProfileSelectionDecision
import com.osratube.core.navigation.decideStartupProfileSelection
import com.osratube.core.update.AppUpdateStatus
import com.osratube.core.search.SearchSessionHolder
import com.osratube.core.update.InstallOutcome
import com.osratube.data.entity.ChildProfile
import com.osratube.tv.data.TvAppUpdateManager
import com.osratube.tv.data.TvSetupRepository
import com.osratube.tv.ui.components.TvStartupUpdateDialog
import com.osratube.tv.ui.screens.child.TvChildShellScreen
import com.osratube.tv.ui.screens.onboarding.TvOnboardingFlow
import com.osratube.tv.ui.screens.parent.TvParentDashboardScreen
import com.osratube.tv.ui.screens.picker.TvProfilePickerScreen
import com.osratube.tv.ui.screens.pin.TvPinMode
import com.osratube.tv.ui.screens.pin.TvUnifiedPinScreen
import com.osratube.tv.ui.search.TvChildSearchState
import com.osratube.tv.ui.search.TvParentSearchState
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

internal enum class TvDestination(val labelRes: Int) {
    Home(R.string.nav_home),
    Search(R.string.nav_search),
    Favorites(R.string.nav_favorites),
    Parents(R.string.nav_parents),
}

private enum class ParentStage {
    None,
    Gate,
    ForceChange,
    Granted,
    ChangePin,
}

@Composable
fun TvApp(services: TvServices) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val updateManager = remember(context) { TvAppUpdateManager.get(context) }
    var startupUpdate by remember { mutableStateOf<AppUpdateStatus.Available?>(null) }
    var showStartupUpdateDialog by remember { mutableStateOf(false) }
    var isStartupDownloading by remember { mutableStateOf(false) }
    var startupDownloadPct by remember { mutableIntStateOf(0) }
    var startupUpdateNotice by remember { mutableStateOf<String?>(null) }
    var startupUpdateJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(Unit) {
        val result = updateManager.checkForUpdate(force = true)
        if (result is AppUpdateStatus.Available) {
            startupUpdate = result
            showStartupUpdateDialog = true
        }
    }
    val setupRepository = remember(services) {
        TvSetupRepository(
            channelDao = services.channelDao,
            onboardingManager = services.onboardingManager,
        )
    }
    val profilesFlow = remember(services) {
        services.channelDao.getAllProfiles().catch { emit(emptyList()) }
    }
    val profiles by profilesFlow.collectAsState(initial = null as List<ChildProfile>?)

    var onboardingComplete by rememberSaveable {
        mutableStateOf(services.onboardingManager.isCompleted())
    }
    var activeProfileId by remember { mutableStateOf<String?>(null) }
    var parentStageName by remember {
        mutableStateOf(ParentStage.None.name)
    }
    val childSearchSessions = remember {
        SearchSessionHolder<String, TvChildSearchState>(trim = { it.trim() })
    }
    val parentSearchSessions = remember {
        SearchSessionHolder<String, TvParentSearchState>(trim = { it.trim() })
    }
    var startupAutoSelectConsumed by remember { mutableStateOf(false) }
    var startupSingleProfilePinId by remember { mutableStateOf<String?>(null) }

    val parentStage = runCatching { ParentStage.valueOf(parentStageName) }
        .getOrDefault(ParentStage.None)
    val activeProfile = profiles?.firstOrNull { it.id == activeProfileId }
    val startupDecision = decideStartupProfileSelection(
        profileCount = profiles?.size,
        autoSelectConsumed = startupAutoSelectConsumed,
    )
    val startupPinProfile = remember(profiles, startupSingleProfilePinId) {
        profiles?.firstOrNull { it.id == startupSingleProfilePinId }
    }

    fun selectChildProfile(profile: ChildProfile) {
        childSearchSessions.clearAll()
        activeProfileId = profile.id
    }

    LaunchedEffect(profiles, onboardingComplete, startupAutoSelectConsumed) {
        val loaded = profiles ?: return@LaunchedEffect
        if (!onboardingComplete || startupAutoSelectConsumed) return@LaunchedEffect
        if (activeProfileId != null) {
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
                    startupSingleProfilePinId = onlyProfile.id
                } else {
                    selectChildProfile(onlyProfile)
                }
            }
        }
    }

    fun openParentArea() {
        childSearchSessions.clearAll()
        parentSearchSessions.clearAll()
        parentStageName = if (services.pinManager.isPinSet()) {
            ParentStage.Gate.name
        } else {
            ParentStage.ForceChange.name
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        colors = SurfaceDefaults.colors(containerColor = TvBackground),
    ) {
        when {
            !onboardingComplete -> {
                TvOnboardingFlow(
                    services = services,
                    setupRepository = setupRepository,
                    onFinished = { profileId ->
                        childSearchSessions.clearAll()
                        parentSearchSessions.clearAll()
                        startupAutoSelectConsumed = true
                        onboardingComplete = services.onboardingManager.isCompleted()
                        activeProfileId = profileId
                    },
                )
            }

            parentStage != ParentStage.None -> {
                when (parentStage) {
                    ParentStage.Gate -> TvUnifiedPinScreen(
                        mode = TvPinMode.Verify,
                        title = stringResource(R.string.pin_enter_parent),
                        subtitle = stringResource(R.string.parent_pin_gate_subtitle),
                        onCancel = { parentStageName = ParentStage.None.name },
                        verifyPin = services.pinManager::verifyPin,
                        isLockedOut = services.pinManager::isLockedOut,
                        onComplete = {
                            parentStageName = ParentStage.Granted.name
                        },
                    )

                    ParentStage.ForceChange -> TvUnifiedPinScreen(
                        mode = TvPinMode.Setup,
                        title = stringResource(R.string.onboarding_parent_pin_title),
                        subtitle = stringResource(R.string.onboarding_parent_pin_subtitle),
                        rejectDefault = false,
                        onComplete = { pin ->
                            services.pinManager.setPin(pin)
                            parentStageName = ParentStage.Granted.name
                        },
                        onCancel = { parentStageName = ParentStage.None.name },
                    )

                    ParentStage.Granted -> {
                        val parentSearchState = parentSearchSessions.getOrPut("parent") {
                            TvParentSearchState()
                        }
                        TvParentDashboardScreen(
                            services = services,
                            parentSearchState = parentSearchState,
                            onChangePin = {
                                parentSearchSessions.clearAll()
                                parentStageName = ParentStage.ChangePin.name
                            },
                            onSelectLanguage = { languageCode ->
                                services.localeManager.setLanguage(languageCode)
                                activity?.recreate()
                            },
                            onExit = {
                                parentSearchSessions.clearAll()
                                parentStageName = ParentStage.None.name
                            },
                        )
                    }

                    ParentStage.ChangePin -> TvUnifiedPinScreen(
                        mode = TvPinMode.Setup,
                        title = stringResource(R.string.parent_change_pin),
                        subtitle = stringResource(R.string.pin_enter_title),
                        rejectDefault = false,
                        onComplete = { pin ->
                            services.pinManager.setPin(pin)
                            parentStageName = ParentStage.Granted.name
                        },
                        onCancel = { parentStageName = ParentStage.Granted.name },
                    )

                    ParentStage.None -> Unit
                }
            }

            profiles == null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary,
                    )
                }
            }

            startupPinProfile != null -> TvUnifiedPinScreen(
                mode = TvPinMode.Verify,
                title = startupPinProfile.name,
                subtitle = stringResource(R.string.child_pin_gate_subtitle),
                onCancel = { startupSingleProfilePinId = null },
                verifyPin = { pin -> services.profilePinManager.verify(startupPinProfile, pin) },
                isLockedOut = { services.profilePinManager.isLockedOut(startupPinProfile.id) },
                onComplete = {
                    startupSingleProfilePinId = null
                    selectChildProfile(startupPinProfile)
                },
            )

            !startupAutoSelectConsumed &&
                startupDecision == StartupProfileSelectionDecision.AUTO_SELECT -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary,
                    )
                }
            }

            activeProfile != null -> {
                val childSearchState = childSearchSessions.getOrPut(activeProfile.id) {
                    TvChildSearchState()
                }
                TvChildShellScreen(
                    profile = activeProfile,
                    services = services,
                    searchState = childSearchState,
                    onSwitchProfile = {
                        childSearchSessions.clearAll()
                        activeProfileId = null
                    },
                    onOpenParent = { openParentArea() },
                    onTimeLimitReached = { childSearchSessions.clear(activeProfile.id) },
                )
            }

            else -> TvProfilePickerScreen(
                profiles = profiles.orEmpty(),
                profilePinManager = services.profilePinManager,
                onProfileSelected = { profile ->
                    selectChildProfile(profile)
                },
                onOpenParent = { openParentArea() },
            )
        }

        val pendingUpdate = startupUpdate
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
            TvStartupUpdateDialog(
                title = stringResource(
                    if (pendingUpdate.isUrgent) R.string.update_urgent_title else R.string.update_available_title,
                    pendingUpdate.info.latestVersionName
                ),
                notes = notes,
                isUrgent = pendingUpdate.isUrgent,
                isDownloading = isStartupDownloading,
                downloadPercent = startupDownloadPct,
                notice = startupUpdateNotice,
                isCached = isCached,
                onLater = {
                    startupUpdateJob?.cancel()
                    startupUpdateJob = null
                    isStartupDownloading = false
                    showStartupUpdateDialog = false
                },
                onCancelDownload = {
                    startupUpdateJob?.cancel()
                    startupUpdateJob = null
                    isStartupDownloading = false
                    startupDownloadPct = 0
                    startupUpdateNotice = null
                    showStartupUpdateDialog = false
                },
                onUpdate = {
                    startupUpdateJob?.cancel()
                    isStartupDownloading = true
                    startupDownloadPct = 0
                    startupUpdateNotice = null
                    startupUpdateJob = scope.launch {
                        try {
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
                        } finally {
                            isStartupDownloading = false
                        }
                    }
                },
            )
        }
    }
}

private fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
