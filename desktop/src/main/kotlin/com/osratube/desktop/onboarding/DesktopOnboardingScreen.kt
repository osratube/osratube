package com.osratube.desktop.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import com.osratube.desktop.DesktopServices
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.sharedui.components.ProfileAvatar
import com.osratube.sharedui.resources.*
import com.osratube.sharedui.theme.AppLanguage
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.ErrorRed
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private data class OnboardingChildDraft(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val gender: ChildGender? = null
)

@Composable
fun DesktopOnboardingScreen(
    services: DesktopServices,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onFinished: (ChildProfile) -> Unit
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(1) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var drafts by remember {
        mutableStateOf(listOf(OnboardingChildDraft()))
    }
    var selectedPresets by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val channelDao = remember(services) { services.database.channelDao() }
    val pinMismatchText = stringResource(Res.string.onboarding_pin_mismatch)
    val childValidationText = stringResource(Res.string.onboarding_child_validation)

    fun finish() {
        if (isSaving) return
        isSaving = true
        error = null
        scope.launch {
            try {
                withContext(Dispatchers.Default) {
                    selectedPresets.forEach { url ->
                        val preset = DesktopPresetChannels.list.firstOrNull { it.url == url }
                            ?: return@forEach
                        val info = runCatching {
                            NewPipeVideoExtractor.resolveChannel(url)
                        }.getOrNull()
                        val channelName = info?.channelName ?: preset.name
                        val avatarUrl = info?.avatarUrl.orEmpty()
                        val channelKey = resolveChannelKey(
                            channelKey = info?.channelKey,
                            channelId = info?.channelKey,
                            channelUrl = url
                        )
                        drafts.forEach { draft ->
                            channelDao.insertChannel(
                                AllowedChannel(
                                    profileId = draft.id,
                                    channelId = info?.channelKey ?: url,
                                    channelName = channelName,
                                    channelUrl = url,
                                    thumbnailUrl = avatarUrl,
                                    channelKey = channelKey
                                )
                            )
                        }
                    }
                    services.onboardingManager.setCompleted(true)
                }
                services.indexRunner.triggerRoundNow()
                val first = drafts.firstOrNull()
                if (first != null) {
                    onFinished(
                        ChildProfile(
                            id = first.id,
                            name = first.name.trim(),
                            gender = first.gender ?: ChildGender.BOY
                        )
                    )
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Error"
            } finally {
                isSaving = false
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Card(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .padding(24.dp),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = BgWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(32.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.app_name),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TealPrimary
                        )
                        Text(
                            text = stringResource(Res.string.onboarding_step_of, step, 4),
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    when (step) {
                        1 -> OnboardingWelcomeStep(
                            language = language,
                            onLanguageChange = onLanguageChange,
                            onNext = { step = 2 }
                        )

                        2 -> OnboardingPinStep(
                            pin = pin,
                            confirmPin = confirmPin,
                            error = pinError,
                            onPinChange = { pin = it.filter(Char::isDigit).take(4); pinError = null },
                            onConfirmChange = {
                                confirmPin = it.filter(Char::isDigit).take(4)
                                pinError = null
                            },
                            onBack = { step = 1 },
                            onNext = {
                                if (pin.length == 4 && pin == confirmPin) {
                                    services.pinManager.setPin(pin)
                                    step = 3
                                } else {
                                    pinError = pinMismatchText
                                }
                            },
                            onSkip = {
                                pin = ""
                                confirmPin = ""
                                pinError = null
                                step = 3
                            }
                        )

                        3 -> OnboardingChildrenStep(
                            drafts = drafts,
                            error = error,
                            isSaving = isSaving,
                            onDraftChange = { updated ->
                                drafts = drafts.map { if (it.id == updated.id) updated else it }
                            },
                            onAdd = {
                                drafts = drafts + OnboardingChildDraft()
                            },
                            onRemove = { draft ->
                                if (drafts.size > 1) {
                                    drafts = drafts.filterNot { it.id == draft.id }
                                }
                            },
                            onBack = { step = 2 },
                            onNext = {
                                if (drafts.any { it.name.isBlank() || it.gender == null }) {
                                    error = childValidationText
                                } else {
                                    error = null
                                    isSaving = true
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.Default) {
                                                drafts.forEach { draft ->
                                                    channelDao.insertProfile(
                                                        ChildProfile(
                                                            id = draft.id,
                                                            name = draft.name.trim(),
                                                            gender = draft.gender ?: ChildGender.BOY
                                                        )
                                                    )
                                                }
                                            }
                                            step = 4
                                        } catch (e: Exception) {
                                            error = e.localizedMessage ?: "Error"
                                        } finally {
                                            isSaving = false
                                        }
                                    }
                                }
                            }
                        )

                        4 -> OnboardingChannelsStep(
                            selected = selectedPresets,
                            onToggle = { url ->
                                selectedPresets = if (url in selectedPresets) {
                                    selectedPresets - url
                                } else {
                                    selectedPresets + url
                                }
                            },
                            error = error,
                            isSaving = isSaving,
                            onBack = { step = 3 },
                            onFinish = ::finish
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onNext: () -> Unit
) {
    Text(
        text = stringResource(Res.string.welcome_title),
        fontSize = 30.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(Res.string.welcome_subtitle),
        fontSize = 14.sp,
        color = TextSecondary,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(22.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = language == AppLanguage.Arabic,
            onClick = { onLanguageChange(AppLanguage.Arabic) },
            label = { Text(stringResource(Res.string.language_arabic)) }
        )
        FilterChip(
            selected = language == AppLanguage.English,
            onClick = { onLanguageChange(AppLanguage.English) },
            label = { Text(stringResource(Res.string.language_english)) }
        )
    }
    Spacer(modifier = Modifier.height(26.dp))
    Button(
        onClick = onNext,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(25.dp)
    ) {
        Text(stringResource(Res.string.onboarding_start))
    }
}

@Composable
private fun OnboardingPinStep(
    pin: String,
    confirmPin: String,
    error: String?,
    onPinChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    Text(
        text = stringResource(Res.string.onboarding_pin_title),
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    )
    Text(
        text = stringResource(Res.string.onboarding_pin_subtitle),
        fontSize = 13.sp,
        color = TextMuted
    )
    Spacer(modifier = Modifier.height(18.dp))
    OutlinedTextField(
        value = pin,
        onValueChange = onPinChange,
        label = { Text(stringResource(Res.string.enter_pin_title)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedTextField(
        value = confirmPin,
        onValueChange = onConfirmChange,
        label = { Text(stringResource(Res.string.onboarding_pin_confirm)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth()
    )
    if (error != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = error, color = ErrorRed, fontSize = 12.sp)
    }
    Spacer(modifier = Modifier.height(20.dp))
    OnboardingNavigation(
        onBack = onBack,
        onNext = onNext,
        nextEnabled = pin.length == 4 && confirmPin.length == 4
    )
    Spacer(modifier = Modifier.height(4.dp))
    TextButton(
        onClick = onSkip,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(Res.string.onboarding_pin_skip))
    }
}

@Composable
private fun OnboardingChildrenStep(
    drafts: List<OnboardingChildDraft>,
    error: String?,
    isSaving: Boolean,
    onDraftChange: (OnboardingChildDraft) -> Unit,
    onAdd: () -> Unit,
    onRemove: (OnboardingChildDraft) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    Text(
        text = stringResource(Res.string.onboarding_children_title),
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    )
    Text(
        text = stringResource(Res.string.onboarding_children_subtitle),
        fontSize = 13.sp,
        color = TextMuted
    )
    Spacer(modifier = Modifier.height(16.dp))
    drafts.forEach { draft ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = BgCream)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(
                        profile = ChildProfile(
                            id = draft.id,
                            name = draft.name.ifBlank { "?" },
                            gender = draft.gender ?: ChildGender.BOY
                        ),
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { onRemove(draft) }, enabled = drafts.size > 1) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_delete),
                            contentDescription = stringResource(Res.string.btn_delete),
                            tint = ErrorRed
                        )
                    }
                }
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { onDraftChange(draft.copy(name = it)) },
                    placeholder = { Text(stringResource(Res.string.child_name_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = draft.gender == ChildGender.BOY,
                        onClick = { onDraftChange(draft.copy(gender = ChildGender.BOY)) },
                        label = { Text(stringResource(Res.string.gender_boy)) }
                    )
                    FilterChip(
                        selected = draft.gender == ChildGender.GIRL,
                        onClick = { onDraftChange(draft.copy(gender = ChildGender.GIRL)) },
                        label = { Text(stringResource(Res.string.gender_girl)) }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
    OutlinedButton(
        onClick = onAdd,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(Res.string.onboarding_add_another_child))
    }
    if (error != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = error, color = ErrorRed, fontSize = 12.sp)
    }
    Spacer(modifier = Modifier.height(18.dp))
    OnboardingNavigation(
        onBack = onBack,
        onNext = onNext,
        nextEnabled = !isSaving,
        isSaving = isSaving
    )
}

@Composable
private fun OnboardingChannelsStep(
    selected: Set<String>,
    onToggle: (String) -> Unit,
    error: String?,
    isSaving: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    Text(
        text = stringResource(Res.string.onboarding_channels_title),
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    )
    Text(
        text = stringResource(Res.string.onboarding_channels_subtitle),
        fontSize = 13.sp,
        color = TextMuted
    )
    Spacer(modifier = Modifier.height(12.dp))
    DesktopPresetChannels.list.forEach { preset ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BgCream)
                .clickable { onToggle(preset.url) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = preset.url in selected,
                onCheckedChange = null
            )
            Text(text = preset.name, fontSize = 14.sp, color = TextPrimary)
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
    if (error != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = error, color = ErrorRed, fontSize = 12.sp)
    }
    Spacer(modifier = Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onBack, enabled = !isSaving) {
            Text(stringResource(Res.string.back))
        }
        Button(
            onClick = onFinish,
            enabled = !isSaving,
            modifier = Modifier.weight(1f)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = BgWhite,
                    strokeWidth = 2.dp
                )
            } else {
                Text(stringResource(Res.string.onboarding_finish))
            }
        }
    }
}

@Composable
private fun OnboardingNavigation(
    onBack: () -> Unit,
    onNext: () -> Unit,
    nextEnabled: Boolean,
    isSaving: Boolean = false
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onBack, enabled = !isSaving) {
            Text(stringResource(Res.string.back))
        }
        Button(
            onClick = onNext,
            enabled = nextEnabled,
            modifier = Modifier.weight(1f)
        ) {
            Text(stringResource(Res.string.btn_next))
        }
    }
}
