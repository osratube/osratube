package com.osratube.tv.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.entity.ChildGender
import com.osratube.data.repository.ChannelIndexEngine
import com.osratube.data.repository.RoomChannelIndexStore
import com.osratube.extractor.NewPipeChannelIndexSource
import com.osratube.tv.R
import com.osratube.tv.TvServices
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.data.TvChildDraft
import com.osratube.tv.data.TvCreatedProfile
import com.osratube.tv.data.TvPresetChannels
import com.osratube.tv.data.TvSetupRepository
import com.osratube.tv.ui.components.TvScreenFrame
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import com.osratube.tv.worker.ChannelIndexScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val SelectedUrlsSaver = listSaver<Set<String>, String>(
    save = { it.toList() },
    restore = { it.toSet() },
)

@Composable
fun TvOnboardingFlow(
    services: TvServices,
    setupRepository: TvSetupRepository,
    onFinished: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var childName by rememberSaveable { mutableStateOf("") }
    var genderName by rememberSaveable { mutableStateOf(ChildGender.BOY.name) }
    var selectedUrls by rememberSaveable(stateSaver = SelectedUrlsSaver) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var createdProfile by remember { mutableStateOf<TvCreatedProfile?>(null) }
    var prepareJob by remember { mutableStateOf<Job?>(null) }
    var prepareAttempt by remember { mutableIntStateOf(0) }
    var preparingChannels by remember { mutableStateOf<List<TvPreparingChannelUi>>(emptyList()) }
    var preparingOverall by remember { mutableIntStateOf(0) }
    var preparingFailed by remember { mutableStateOf(false) }

    fun finishOnboarding(created: TvCreatedProfile) {
        if (!preparing && createdProfile == null) return
        preparing = false
        prepareJob = null
        ChannelIndexScheduler.ensureIndexingScheduled(context)
        onFinished(created.profileId)
    }

    fun startPreparing(created: TvCreatedProfile) {
        prepareJob?.cancel()
        preparing = true
        createdProfile = created
        errorMessage = null
        preparingFailed = false
        preparingOverall = 0
        preparingChannels = created.channels.map { TvPreparingChannelUi(it.channelName, 0) }
        ChannelIndexScheduler.ensureIndexingScheduled(context)
        if (created.channels.isEmpty()) {
            finishOnboarding(created)
            return
        }
        val attempt = ++prepareAttempt
        prepareJob = scope.launch {
            val engine = ChannelIndexEngine(
                source = NewPipeChannelIndexSource,
                store = RoomChannelIndexStore(
                    videoLibraryDao = services.database.videoLibraryDao(),
                    channelDao = services.channelDao,
                    roundStateDao = services.database.indexRoundStateDao()
                )
            )
            var preparationError = false
            val result = withTimeoutOrNull(30_000L) {
                try {
                    engine.indexOnboardingInitial(created.channels) { progress ->
                        if (attempt == prepareAttempt) {
                            preparingChannels = progress.channels.map { channel ->
                                TvPreparingChannelUi(
                                    name = channel.channelName,
                                    percent = channel.percent,
                                    failed = channel.failed
                                )
                            }
                            preparingOverall = progress.overallPercent
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    preparationError = true
                    null
                }
            }
            if (attempt != prepareAttempt || createdProfile?.profileId != created.profileId) {
                return@launch
            }
            if (result == null) {
                if (preparationError) {
                    preparingFailed = true
                    preparingChannels = preparingChannels.map { it.copy(failed = true) }
                } else {
                    // Hard 30s timeout: enter Home with whatever has been indexed so far.
                    finishOnboarding(created)
                }
            } else if (result.enteredHome || result.abortedByRateLimit) {
                finishOnboarding(created)
            } else {
                preparingFailed = true
            }
        }
    }

    val gender = runCatching { ChildGender.valueOf(genderName) }
        .getOrDefault(ChildGender.BOY)

    BackHandler(enabled = step > 0) {
        if (!isSaving) {
            step -= 1
        }
    }

    fun finishSetup() {
        if (isSaving) return

        isSaving = true
        errorMessage = null

        scope.launch {
            val draft = TvChildDraft(
                name = childName.trim(),
                gender = gender,
                avatarToken = TvAvatarPresets.defaultToken,
                passwordEnabled = false,
                pinHash = null,
                pinSalt = null,
            )
            val selectedPresets = TvPresetChannels.list.filter { it.url in selectedUrls }

            val result = withContext(Dispatchers.IO) {
                setupRepository.createProfile(draft, selectedPresets)
            }

            val created = result.getOrNull()
            if (created != null) {
                startPreparing(created)
            } else {
                isSaving = false
                errorMessage = context.getString(R.string.onboarding_setup_failed)
            }
        }
    }

    TvScreenFrame {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (step > 0) {
                TvSecondaryButton(
                    onClick = {
                        if (!isSaving) {
                            step -= 1
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Text(stringResource(R.string.back))
                }
            }

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = TvTextPrimary,
                modifier = Modifier.align(Alignment.Center),
            )
            Text(
                text = stringResource(R.string.onboarding_step, step + 1, 3),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }

        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (preparing && createdProfile != null) {
                val created = createdProfile!!
                TvPreparingStep(
                    channels = preparingChannels,
                    overallPercent = preparingOverall,
                    failed = preparingFailed,
                    onSkip = {
                        prepareJob?.cancel()
                        finishOnboarding(created)
                    },
                    onRetry = { startPreparing(created) },
                )
            } else when (step) {
                0 -> TvParentPinStep(
                    pinManager = services.pinManager,
                    onCompleted = { step = 1 },
                    onSkip = { step = 1 },
                )

                1 -> TvChildStep(
                    name = childName,
                    gender = gender,
                    onNameChange = { childName = it },
                    onGenderChange = { genderName = it.name },
                    onContinue = { step = 2 },
                )

                else -> TvChannelsStep(
                    selectedUrls = selectedUrls,
                    isSaving = isSaving,
                    errorMessage = errorMessage,
                    onToggle = { url ->
                        selectedUrls = if (url in selectedUrls) {
                            selectedUrls - url
                        } else {
                            selectedUrls + url
                        }
                    },
                    onFinish = { finishSetup() },
                )
            }
        }
    }
}
