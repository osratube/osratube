package com.osratube.ui.screens.onboarding

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.osratube.R
import com.osratube.core.util.LocaleHelper
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.getDatabase
import com.osratube.data.manager.ChildAvatarStore
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.model.PresetChannel
import com.osratube.data.preset.PresetChannels
import com.osratube.data.repository.ChannelIndexEngine
import com.osratube.data.repository.RoomChannelIndexStore
import com.osratube.data.security.PinManager
import com.osratube.extractor.NewPipeChannelIndexSource
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.worker.ChannelIndexScheduler
import com.osratube.ui.components.ChildAvatarPreview
import com.osratube.ui.components.GenderSelector
import com.osratube.ui.screens.parent.dialogs.LanguageSelectionDialog
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BorderNeutral
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.PastelBlue
import com.osratube.ui.theme.PastelLavender
import com.osratube.ui.theme.PastelMint
import com.osratube.ui.theme.TealLight
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary
import com.osratube.ui.theme.TextWhite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private data class ChildDraft(
    val id: String,
    val name: String,
    val gender: ChildGender?,
    val avatarPath: String?
)

private val ChildDraftsSaver = listSaver<List<ChildDraft>, String>(
    save = { drafts ->
        drafts.flatMap { draft ->
            listOf(draft.id, draft.name, draft.gender?.name.orEmpty(), draft.avatarPath.orEmpty())
        }
    },
    restore = { values ->
        values.chunked(4).map { parts ->
            ChildDraft(
                id = parts[0],
                name = parts[1],
                gender = parts[2].takeIf { it.isNotBlank() }?.let(ChildGender::valueOf),
                avatarPath = parts[3].takeIf { it.isNotBlank() }
            )
        }
    }
)

private val StringSetSaver = listSaver<Set<String>, String>(
    save = { it.toList() },
    restore = { it.toSet() }
)

@Composable
fun OnboardingFlow(
    channelDao: ChannelDao,
    pinManager: PinManager,
    onboardingManager: OnboardingManager,
    onFinished: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getDatabase(context) }

    var step by rememberSaveable { mutableStateOf(1) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    var tempPin by rememberSaveable { mutableStateOf("") }
    var tempConfirmPin by rememberSaveable { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var drafts by rememberSaveable(stateSaver = ChildDraftsSaver) {
        mutableStateOf(
            listOf(
                ChildDraft(
                    id = UUID.randomUUID().toString(),
                    name = "",
                    gender = null,
                    avatarPath = null
                )
            )
        )
    }
    var isCreatingProfiles by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf<String?>(null) }

    var channelInput by rememberSaveable { mutableStateOf("") }
    var approvedPresetUrls by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var approvedSearchCount by rememberSaveable { mutableIntStateOf(0) }
    var existingChannelCount by remember { mutableIntStateOf(0) }
    var approvingUrl by remember { mutableStateOf<String?>(null) }
    var isAddingSearch by remember { mutableStateOf(false) }
    var channelError by remember { mutableStateOf<String?>(null) }

    var preparing by remember { mutableStateOf(false) }
    var preparingProfileId by remember { mutableStateOf<String?>(null) }
    var prepareJob by remember { mutableStateOf<Job?>(null) }
    var prepareAttempt by remember { mutableIntStateOf(0) }
    var preparingChannels by remember { mutableStateOf<List<OnboardingPreparingChannelUi>>(emptyList()) }
    var preparingOverall by remember { mutableIntStateOf(0) }
    var preparingFailed by remember { mutableStateOf(false) }
    var isFinishingOnboarding by remember { mutableStateOf(false) }

    val canContinueWithChildren = drafts.isNotEmpty() && drafts.all {
        it.name.isNotBlank() && it.gender != null
    }
    val hasApprovedChannel = approvedPresetUrls.isNotEmpty() ||
        approvedSearchCount > 0 ||
        existingChannelCount > 0

    fun updateDraft(updated: ChildDraft) {
        drafts = drafts.map { if (it.id == updated.id) updated else it }
    }

    fun addChannelForAll(url: String, onSuccess: () -> Unit, onFailure: () -> Unit = {}) {
        scope.launch {
            try {
                val info = withContext(Dispatchers.IO) {
                    NewPipeVideoExtractor.resolveChannel(url)
                }
                val channelName = info.channelName
                val avatarUrl = info.avatarUrl
                val channelKey = resolveChannelKey(
                    channelKey = info.channelKey,
                    channelId = info.channelKey,
                    channelUrl = url
                ).ifBlank { url }
                withContext(Dispatchers.IO) {
                    drafts.forEach { draft ->
                        val alreadyApproved = channelDao.isChannelAllowed(
                            profileId = draft.id,
                            channelUrl = url,
                            channelName = channelName
                        ) > 0
                        if (!alreadyApproved) {
                            channelDao.insertChannel(
                                AllowedChannel(
                                    profileId = draft.id,
                                    channelId = info.channelKey.ifBlank { channelName },
                                    channelName = channelName,
                                    channelUrl = url,
                                    thumbnailUrl = avatarUrl,
                                    channelKey = channelKey
                                )
                            )
                        }
                    }
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.onboarding_channel_added, channelName),
                        Toast.LENGTH_SHORT
                    ).show()
                    onSuccess()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    channelError = context.getString(R.string.onboarding_channel_add_failed)
                    onFailure()
                }
            }
        }
    }

    fun approvePreset(preset: PresetChannel) {
        if (approvingUrl != null || isAddingSearch) return
        approvingUrl = preset.url
        channelError = null
        addChannelForAll(
            url = preset.url,
            onSuccess = {
                approvedPresetUrls = approvedPresetUrls + preset.url
                approvingUrl = null
                channelError = null
            },
            onFailure = { approvingUrl = null }
        )
    }

    fun approveSearchChannel() {
        val raw = channelInput.trim()
        if (raw.isBlank() || isAddingSearch || approvingUrl != null) return
        val fullUrl = when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.startsWith("@") -> "https://www.youtube.com/$raw"
            else -> "https://www.youtube.com/@$raw"
        }
        isAddingSearch = true
        channelError = null
        addChannelForAll(
            url = fullUrl,
            onSuccess = {
                approvedSearchCount += 1
                channelInput = ""
                isAddingSearch = false
                channelError = null
            },
            onFailure = { isAddingSearch = false }
        )
    }

    fun finishOnboarding(profileId: String) {
        if (isFinishingOnboarding) return
        isFinishingOnboarding = true
        prepareJob = null
        preparing = false
        preparingFailed = false
        onboardingManager.setCompleted(true)
        ChannelIndexScheduler.ensureIndexingScheduled(context)
        onFinished(profileId)
    }

    fun startPreparing(profileId: String) {
        prepareJob?.cancel()
        val attempt = ++prepareAttempt
        preparingProfileId = profileId
        preparing = true
        preparingFailed = false
        preparingOverall = 0
        preparingChannels = preparingChannels.map { it.copy(percent = 0, failed = false) }

        prepareJob = scope.launch {
            val distinctChannels = withContext(Dispatchers.IO) {
                drafts
                    .flatMap { draft ->
                        channelDao.getChannelsForProfile(draft.id).first()
                    }
                    .distinctBy { channel ->
                        channel.channelKey
                            .ifBlank { channel.channelId }
                            .ifBlank { channel.channelUrl }
                    }
                    .filter { channel ->
                        channel.channelKey
                            .ifBlank { channel.channelId }
                            .ifBlank { channel.channelUrl }
                            .isNotBlank()
                    }
            }
            if (attempt != prepareAttempt) return@launch
            if (distinctChannels.isEmpty()) {
                finishOnboarding(profileId)
                return@launch
            }

            preparingChannels = distinctChannels.map {
                OnboardingPreparingChannelUi(name = it.channelName, percent = 0)
            }
            ChannelIndexScheduler.ensureIndexingScheduled(context)

            val engine = ChannelIndexEngine(
                source = NewPipeChannelIndexSource,
                store = RoomChannelIndexStore(
                    videoLibraryDao = database.videoLibraryDao(),
                    channelDao = channelDao,
                    roundStateDao = database.indexRoundStateDao()
                )
            )
            var preparationError = false
            // NewPipeChannelIndexSource wraps OkHttp calls with NetworkCallCancellation;
            // cancelling prepareJob/timeout cancels any in-flight HTTP call.
            val result = withTimeoutOrNull(30_000L) {
                try {
                    engine.indexOnboardingInitial(
                        channels = distinctChannels,
                        totalBudget = 60
                    ) { progress ->
                        if (attempt == prepareAttempt) {
                            preparingChannels = progress.channels.map { channel ->
                                OnboardingPreparingChannelUi(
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
            if (attempt != prepareAttempt) return@launch

            if (result == null) {
                if (preparationError) {
                    preparingFailed = true
                    preparingChannels = preparingChannels.map { it.copy(failed = true) }
                } else {
                    // Hard 30s timeout: enter Home with whatever was indexed so far.
                    finishOnboarding(profileId)
                }
            } else if (result.enteredHome || result.abortedByRateLimit) {
                // 429 / open circuit or all channels ready: continue to Home.
                finishOnboarding(profileId)
            } else {
                preparingFailed = true
            }
        }
    }

    LaunchedEffect(step) {
        if (step == 4) {
            existingChannelCount = withContext(Dispatchers.IO) {
                drafts.sumOf { draft ->
                    channelDao.getChannelsForProfile(draft.id).first().size
                }
            }
        }
    }

    Scaffold(containerColor = BgCream) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            if (preparing) {
                OnboardingPreparingScreen(
                    channels = preparingChannels,
                    overallPercent = preparingOverall,
                    failed = preparingFailed,
                    onSkip = {
                        val profileId = preparingProfileId ?: drafts.firstOrNull()?.id
                        if (profileId != null) {
                            prepareAttempt++
                            prepareJob?.cancel()
                            prepareJob = null
                            finishOnboarding(profileId)
                        }
                    },
                    onRetry = {
                        preparingProfileId?.let { startPreparing(it) }
                    }
                )
            } else when (step) {
                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .clip(CircleShape)
                                .background(TealLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_child),
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(56.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = stringResource(id = R.string.welcome_title),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = stringResource(id = R.string.onboarding_welcome_tagline),
                            fontSize = 16.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            lineHeight = 24.sp
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        OutlinedButton(
                            onClick = { showLanguageDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, TealPrimary)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_language),
                                contentDescription = null,
                                tint = TealPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = LocaleHelper.getCurrentLanguageDisplayName(),
                                color = TealPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        Button(
                            onClick = { step = 2 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                        ) {
                            Text(
                                text = stringResource(id = R.string.onboarding_start),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                    }
                }

                2 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(id = R.string.onboarding_pin_title),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(id = R.string.onboarding_pin_subtitle),
                            fontSize = 14.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        OutlinedTextField(
                            value = tempPin,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) tempPin = it },
                            placeholder = { Text("••••") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = tempConfirmPin,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) tempConfirmPin = it },
                            placeholder = { Text(stringResource(id = R.string.onboarding_pin_confirm)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (pinError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = pinError!!, color = ErrorRed, fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        Button(
                            onClick = {
                                if (tempPin.length == 4 && tempPin == tempConfirmPin) {
                                    pinManager.setPin(tempPin)
                                    step = 3
                                } else {
                                    pinError = context.getString(R.string.onboarding_pin_mismatch)
                                }
                            },
                            enabled = tempPin.length == 4 && tempConfirmPin.length == 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                        ) {
                            Text(
                                text = stringResource(id = R.string.btn_next),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        TextButton(
                            onClick = {
                                tempPin = ""
                                tempConfirmPin = ""
                                pinError = null
                                step = 3
                            },
                            enabled = !isCreatingProfiles
                        ) {
                            Text(
                                text = stringResource(id = R.string.btn_skip),
                                color = TextMuted,
                                fontSize = 15.sp
                            )
                        }
                    }
                }

                3 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.onboarding_children_title),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(id = R.string.onboarding_children_subtitle),
                            fontSize = 13.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            itemsIndexed(drafts, key = { _, draft -> draft.id }) { index, draft ->
                                ChildDraftEditor(
                                    draft = draft,
                                    canRemove = drafts.size > 1,
                                    onChange = ::updateDraft,
                                    onRemove = {
                                        ChildAvatarStore.deleteAvatar(context, draft.avatarPath)
                                        drafts = drafts.filterNot { it.id == draft.id }
                                    }
                                )
                            }

                            item {
                                OutlinedButton(
                                    onClick = {
                                        drafts = drafts + ChildDraft(
                                            id = UUID.randomUUID().toString(),
                                            name = "",
                                            gender = null,
                                            avatarPath = null
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.5.dp, TealPrimary)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.onboarding_add_another_child),
                                        color = TealPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (profileError != null) {
                            Text(
                                text = profileError!!,
                                color = ErrorRed,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }

                        if (!canContinueWithChildren) {
                            Text(
                                text = stringResource(id = R.string.onboarding_child_validation),
                                color = TextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }

                        Button(
                            onClick = {
                                if (canContinueWithChildren && !isCreatingProfiles) {
                                    isCreatingProfiles = true
                                    profileError = null
                                    scope.launch(Dispatchers.IO) {
                                        try {
                                            drafts.forEach { draft ->
                                                val gender = draft.gender ?: return@forEach
                                                channelDao.insertProfile(
                                                    ChildProfile(
                                                        id = draft.id,
                                                        name = draft.name.trim(),
                                                        gender = gender,
                                                        avatarPath = draft.avatarPath
                                                    )
                                                )
                                            }
                                            withContext(Dispatchers.Main) {
                                                isCreatingProfiles = false
                                                step = 4
                                            }
                                        } catch (e: Exception) {
                                            withContext(Dispatchers.Main) {
                                                isCreatingProfiles = false
                                                profileError = context.getString(R.string.onboarding_create_failed)
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = canContinueWithChildren && !isCreatingProfiles,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                        ) {
                            if (isCreatingProfiles) {
                                CircularProgressIndicator(
                                    color = TextWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Text(
                                    text = stringResource(id = R.string.btn_next),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextWhite
                                )
                            }
                        }
                    }
                }

                4 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.onboarding_channel_title),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(id = R.string.onboarding_channel_subtitle),
                            fontSize = 14.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        PresetChannelCarousel(
                            approvedUrls = approvedPresetUrls,
                            approvingUrl = approvingUrl,
                            onApprove = ::approvePreset
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = channelInput,
                            onValueChange = { channelInput = it },
                            placeholder = { Text(stringResource(id = R.string.onboarding_channel_search_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                TextButton(
                                    onClick = ::approveSearchChannel,
                                    enabled = channelInput.isNotBlank() && !isAddingSearch
                                ) {
                                    if (isAddingSearch) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(stringResource(id = R.string.btn_add_short))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (channelError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = channelError!!, color = ErrorRed, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (!hasApprovedChannel) {
                            Text(
                                text = stringResource(id = R.string.onboarding_channel_required),
                                color = TextMuted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            )
                        }

                        Button(
                            onClick = {
                                if (hasApprovedChannel) {
                                    val profileId = drafts.firstOrNull()?.id
                                    if (profileId != null) {
                                        preparingChannels = emptyList()
                                        startPreparing(profileId)
                                    }
                                }
                            },
                            enabled = hasApprovedChannel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                        ) {
                            Text(
                                text = stringResource(id = R.string.btn_next),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            prepareJob?.cancel()
        }
    }

    if (showLanguageDialog) {
        LanguageSelectionDialog(
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
private fun ChildDraftEditor(
    draft: ChildDraft,
    canRemove: Boolean,
    onChange: (ChildDraft) -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val path = ChildAvatarStore.saveAvatar(context, draft.id, uri, draft.avatarPath)
                if (path != null) {
                    withContext(Dispatchers.Main) {
                        onChange(draft.copy(avatarPath = path))
                    }
                }
            }
        }
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        border = BorderStroke(1.dp, BorderNeutral)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChildAvatarPreview(
                    avatarPath = draft.avatarPath,
                    gender = draft.gender,
                    seed = draft.id,
                    size = 72.dp
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    TextButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Text(
                            text = stringResource(
                                id = if (draft.avatarPath == null) R.string.choose_photo else R.string.change_photo
                            ),
                            color = TealPrimary,
                            fontSize = 13.sp
                        )
                    }
                    if (draft.avatarPath != null) {
                        TextButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    ChildAvatarStore.deleteAvatar(context, draft.avatarPath)
                                    withContext(Dispatchers.Main) {
                                        onChange(draft.copy(avatarPath = null))
                                    }
                                }
                            }
                        ) {
                            Text(
                                text = stringResource(id = R.string.remove_photo),
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (canRemove) {
                    IconButton(onClick = onRemove) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = stringResource(id = R.string.onboarding_remove_child),
                            tint = ErrorRed
                        )
                    }
                }
            }

            OutlinedTextField(
                value = draft.name,
                onValueChange = { onChange(draft.copy(name = it)) },
                placeholder = { Text(stringResource(id = R.string.onboarding_child_name_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(id = R.string.gender_label),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextMuted
            )

            GenderSelector(
                selected = draft.gender,
                onSelect = { onChange(draft.copy(gender = it)) }
            )
        }
    }
}

@Composable
private fun PresetChannelCarousel(
    approvedUrls: Set<String>,
    approvingUrl: String?,
    onApprove: (PresetChannel) -> Unit
) {
    val presets = PresetChannels.list
    val pagerState = rememberPagerState(pageCount = { presets.size })
    var avatarUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(Unit) {
        presets.forEach { preset ->
            runCatching {
                withContext(Dispatchers.IO) {
                    NewPipeVideoExtractor.resolveChannel(preset.url)
                }
            }.onSuccess { info ->
                avatarUrls = avatarUrls + (preset.url to info.avatarUrl)
            }
        }
    }

    Column {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 8.dp),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
        ) { page ->
            val preset = presets[page]
            PresetChannelCard(
                preset = preset,
                avatarUrl = avatarUrls[preset.url].orEmpty(),
                approved = preset.url in approvedUrls,
                isApproving = approvingUrl == preset.url,
                backgroundColor = when (page % 3) {
                    0 -> PastelBlue
                    1 -> PastelLavender
                    else -> PastelMint
                },
                onApprove = { onApprove(preset) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            presets.indices.forEach { index ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(if (pagerState.currentPage == index) 20.dp else 8.dp)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (pagerState.currentPage == index) TealPrimary else BorderNeutral
                        )
                )
            }
        }
    }
}

@Composable
private fun PresetChannelCard(
    preset: PresetChannel,
    avatarUrl: String,
    approved: Boolean,
    isApproving: Boolean,
    backgroundColor: androidx.compose.ui.graphics.Color,
    onApprove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .size(102.dp)
                    .clip(CircleShape)
                    .background(BgWhite),
                contentAlignment = Alignment.Center
            ) {
                if (avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = preset.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = preset.name.firstOrNull()?.toString().orEmpty(),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = TealPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = preset.name,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(id = preset.descriptionRes),
                fontSize = 13.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.weight(1f))

            if (approved) {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(23.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_check),
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(id = R.string.btn_approved), color = TextMuted)
                }
            } else {
                Button(
                    onClick = onApprove,
                    enabled = !isApproving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(23.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                ) {
                    if (isApproving) {
                        CircularProgressIndicator(
                            color = TextWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = stringResource(id = R.string.btn_approve),
                            color = TextWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
