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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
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
import com.osratube.core.update.AppUpdateStatus
import com.osratube.core.update.InstallOutcome
import com.osratube.data.entity.ChildProfile
import com.osratube.tv.data.TvAppUpdateManager
import com.osratube.tv.data.TvSetupRepository
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.screens.child.TvChildShellScreen
import com.osratube.tv.ui.screens.onboarding.TvOnboardingFlow
import com.osratube.tv.ui.screens.parent.TvParentDashboardScreen
import com.osratube.tv.ui.screens.picker.TvProfilePickerScreen
import com.osratube.tv.ui.screens.pin.TvPinMode
import com.osratube.tv.ui.screens.pin.TvUnifiedPinScreen
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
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
    val profilesFlow = remember(services) { services.channelDao.getAllProfiles() }
    val profiles by profilesFlow.collectAsState(initial = null as List<ChildProfile>?)

    var onboardingComplete by rememberSaveable {
        mutableStateOf(services.onboardingManager.isCompleted())
    }
    var pinSet by rememberSaveable { mutableStateOf(services.pinManager.isPinSet()) }
    var activeProfileId by remember { mutableStateOf<String?>(null) }
    var parentStageName by remember {
        mutableStateOf(ParentStage.None.name)
    }

    val parentStage = runCatching { ParentStage.valueOf(parentStageName) }
        .getOrDefault(ParentStage.None)
    val activeProfile = profiles?.firstOrNull { it.id == activeProfileId }

    Surface(
        modifier = Modifier.fillMaxSize(),
        colors = SurfaceDefaults.colors(containerColor = TvBackground),
    ) {
        when {
            !onboardingComplete || !pinSet -> {
                TvOnboardingFlow(
                    services = services,
                    setupRepository = setupRepository,
                    onLanguageSelected = { code ->
                        services.localeManager.setLanguage(code)
                    },
                    onRecreate = { activity?.recreate() },
                    onFinished = {
                        onboardingComplete = services.onboardingManager.isCompleted()
                        pinSet = services.pinManager.isPinSet()
                        activeProfileId = null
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
                            parentStageName = if (services.pinManager.isDefaultPin()) {
                                ParentStage.ForceChange.name
                            } else {
                                ParentStage.Granted.name
                            }
                        },
                    )

                    ParentStage.ForceChange -> TvUnifiedPinScreen(
                        mode = TvPinMode.Setup,
                        title = stringResource(R.string.pin_change_required_title),
                        subtitle = stringResource(R.string.pin_change_required_subtitle),
                        rejectDefault = true,
                        onComplete = { pin ->
                            services.pinManager.setPin(pin)
                            parentStageName = ParentStage.Granted.name
                        },
                        onCancel = { parentStageName = ParentStage.None.name },
                    )

                    ParentStage.Granted -> TvParentDashboardScreen(
                        services = services,
                        onChangePin = { parentStageName = ParentStage.ChangePin.name },
                        onSwitchLanguage = {
                            val currentLang = services.localeManager.currentCode()
                            val nextLang = if (currentLang == "ar") "en" else "ar"
                            services.localeManager.setLanguage(nextLang)
                            activity?.recreate()
                        },
                        onExit = { parentStageName = ParentStage.None.name },
                    )

                    ParentStage.ChangePin -> TvUnifiedPinScreen(
                        mode = TvPinMode.Setup,
                        title = stringResource(R.string.parent_change_pin),
                        subtitle = stringResource(R.string.pin_enter_title),
                        rejectDefault = true,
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

            activeProfile != null -> TvChildShellScreen(
                profile = activeProfile,
                services = services,
                onSwitchProfile = { activeProfileId = null },
                onOpenParent = { parentStageName = ParentStage.Gate.name },
            )

            else -> TvProfilePickerScreen(
                profiles = profiles.orEmpty(),
                profilePinManager = services.profilePinManager,
                onProfileSelected = { profile -> activeProfileId = profile.id },
                onOpenParent = { parentStageName = ParentStage.Gate.name },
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
            AlertDialog(
                onDismissRequest = {
                    if (!isStartupDownloading) showStartupUpdateDialog = false
                },
                containerColor = TvSurfaceRaised,
                title = {
                    Text(
                        text = stringResource(
                            if (pendingUpdate.isUrgent) R.string.update_urgent_title else R.string.update_available_title,
                            pendingUpdate.info.latestVersionName
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (pendingUpdate.isUrgent) TvFocusCoral else TvPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Column {
                        if (notes.isNotBlank()) {
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextSecondary,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        if (isStartupDownloading) {
                            LinearProgressIndicator(
                                progress = { startupDownloadPct / 100f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.update_downloading_pct, startupDownloadPct),
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextPrimary,
                            )
                        } else if (startupUpdateNotice != null) {
                            Text(
                                text = startupUpdateNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TvFocusCoral,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (!isStartupDownloading) {
                        TvPrimaryButton(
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
                            }
                        ) {
                            Text(
                                text = stringResource(
                                    if (isCached) R.string.update_install_ready_btn else R.string.update_now_btn
                                )
                            )
                        }
                    }
                },
                dismissButton = {
                    if (!isStartupDownloading) {
                        TvSecondaryButton(onClick = { showStartupUpdateDialog = false }) {
                            Text(text = stringResource(R.string.update_later_btn))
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
