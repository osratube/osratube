package com.osratube.tv.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.entity.ChildGender
import com.osratube.tv.R
import com.osratube.tv.TvServices
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.data.TvChildDraft
import com.osratube.tv.data.TvPresetChannels
import com.osratube.tv.data.TvSetupRepository
import com.osratube.tv.ui.components.TvScreenFrame
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SelectedUrlsSaver = listSaver<Set<String>, String>(
    save = { it.toList() },
    restore = { it.toSet() },
)

@Composable
fun TvOnboardingFlow(
    services: TvServices,
    setupRepository: TvSetupRepository,
    onLanguageSelected: (String) -> Unit,
    onRecreate: () -> Unit,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var childName by rememberSaveable { mutableStateOf("") }
    var genderName by rememberSaveable { mutableStateOf(ChildGender.BOY.name) }
    var childPinHash by rememberSaveable { mutableStateOf<String?>(null) }
    var childPinSalt by rememberSaveable { mutableStateOf<String?>(null) }
    var avatarToken by rememberSaveable { mutableStateOf(TvAvatarPresets.defaultToken) }
    var selectedUrls by rememberSaveable(stateSaver = SelectedUrlsSaver) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingLanguageRecreate by remember { mutableStateOf(false) }
    var isSettingChildPin by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pendingLanguageRecreate) {
        if (pendingLanguageRecreate) {
            withFrameNanos { }
            pendingLanguageRecreate = false
            onRecreate()
        }
    }

    val gender = runCatching { ChildGender.valueOf(genderName) }
        .getOrDefault(ChildGender.BOY)

    BackHandler(enabled = step > 0 && !(step == 2 && isSettingChildPin)) {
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
                avatarToken = avatarToken,
                passwordEnabled = childPinHash != null && childPinSalt != null,
                pinHash = childPinHash,
                pinSalt = childPinSalt,
            )
            val selectedPresets = TvPresetChannels.list.filter { it.url in selectedUrls }

            val result = withContext(Dispatchers.IO) {
                setupRepository.createProfile(draft, selectedPresets)
            }

            if (result.isSuccess) {
                onFinished()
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
                            if (step == 2 && isSettingChildPin) {
                                isSettingChildPin = false
                            } else {
                                step -= 1
                            }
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
                text = stringResource(R.string.onboarding_step, step + 1, 4),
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
            when (step) {
                0 -> TvLanguageStep(
                    currentCode = services.localeManager.currentCode(),
                    onLanguageSelected = { code ->
                        val languageChanged = code != services.localeManager.currentCode()
                        onLanguageSelected(code)
                        step = 1
                        pendingLanguageRecreate = languageChanged
                    },
                )

                1 -> TvParentPinStep(
                    pinManager = services.pinManager,
                    onCompleted = { step = 2 },
                )

                2 -> TvChildStep(
                    name = childName,
                    gender = gender,
                    avatarToken = avatarToken,
                    childPinHash = childPinHash,
                    childPinSalt = childPinSalt,
                    onNameChange = { childName = it },
                    onGenderChange = { genderName = it.name },
                    onAvatarTokenChange = { avatarToken = it },
                    onChildPinChanged = { hash, salt ->
                        childPinHash = hash
                        childPinSalt = salt
                    },
                    onContinue = { step = 3 },
                    isSettingPin = isSettingChildPin,
                    onSettingPinChange = { isSettingChildPin = it },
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
