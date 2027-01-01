package com.osratube.tv.ui.screens.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.osratube.tv.ui.components.TvConfirmDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.IndexRoundStateDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.data.repository.ChannelIndexCoordinator
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.data.security.ProfilePinHasher
import com.osratube.extractor.NewPipeChannelIndexSource
import com.osratube.tv.R
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.ui.components.RestoreTvDialogOpenerFocus
import com.osratube.tv.ui.components.TvAvatar
import com.osratube.tv.ui.components.TvChannelCard
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.rememberTvDialogFocusRequester
import com.osratube.tv.ui.components.requestTvFocusWhenAvailable
import com.osratube.tv.ui.screens.pin.TvPinMode
import com.osratube.tv.ui.screens.pin.TvUnifiedPinScreen
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvError
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurface
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import com.osratube.tv.worker.ChannelIndexScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun tvFormatClockTime(epochMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))

private enum class ChildDetailsTab(val labelRes: Int) {
    TimeSafety(R.string.parent_safety_title),
    ApprovedChannels(R.string.parent_approved_channels),
    BlockedVideos(R.string.parent_summary_blocked),
}

@Composable
fun TvChildManagementScreen(
    child: ChildProfile,
    channelDao: ChannelDao,
    database: AppDatabase,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(ChildDetailsTab.TimeSafety) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showCustomLimitDialog by remember { mutableStateOf(false) }
    var isEditingChild by remember { mutableStateOf(false) }
    val editButtonFocusRequester = remember { FocusRequester() }
    val deleteButtonFocusRequester = remember { FocusRequester() }
    val pinCardFocusRequester = remember { FocusRequester() }
    val firstTabFocusRequester = remember { FocusRequester() }
    var restoreEditFocus by remember { mutableStateOf(false) }
    var restoreDeleteFocus by remember { mutableStateOf(false) }
    var restorePinCardFocus by remember { mutableStateOf(false) }
    var customLimitReturnFocusRequester by remember { mutableStateOf<FocusRequester?>(null) }
    var restoreCustomLimitFocus by remember { mutableStateOf(false) }
    var lastPinActionMs by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        requestTvFocusWhenAvailable(firstTabFocusRequester)
    }
    RestoreTvDialogOpenerFocus(restoreCustomLimitFocus, customLimitReturnFocusRequester) {
        restoreCustomLimitFocus = false
    }

    val liveChild by channelDao.getProfileById(child.id).collectAsState(initial = child)
    val currentChild = liveChild ?: child

    val approvedChannels by channelDao.getChannelsForProfile(currentChild.id).collectAsState(initial = emptyList())
    val blockedVideos by channelDao.getBlockedVideos(currentChild.id).collectAsState(initial = emptyList())

    BackHandler {
        if (isEditingChild) {
            isEditingChild = false
            restoreEditFocus = true
        } else {
            onBack()
        }
    }

    LaunchedEffect(restoreEditFocus) {
        if (restoreEditFocus) {
            for (i in 0..5) {
                withFrameNanos { }
                val ok = runCatching {
                    editButtonFocusRequester.requestFocus()
                    true
                }.getOrDefault(false)
                if (ok) break
            }
            restoreEditFocus = false
        }
    }

    LaunchedEffect(restoreDeleteFocus) {
        if (restoreDeleteFocus) {
            for (i in 0..5) {
                withFrameNanos { }
                val ok = runCatching {
                    deleteButtonFocusRequester.requestFocus()
                    true
                }.getOrDefault(false)
                if (ok) break
            }
            restoreDeleteFocus = false
        }
    }

    LaunchedEffect(restorePinCardFocus) {
        if (restorePinCardFocus) {
            for (i in 0..5) {
                withFrameNanos { }
                val ok = runCatching {
                    pinCardFocusRequester.requestFocus()
                    true
                }.getOrDefault(false)
                if (ok) break
            }
            restorePinCardFocus = false
        }
    }

    if (isEditingChild) {
        TvChildProfileScreen(
            mode = TvChildProfileMode.Edit(currentChild),
            onCancel = {
                isEditingChild = false
                restoreEditFocus = true
            },
            onSave = { name, gender, avatarToken, pinHash, pinSalt ->
                scope.launch(Dispatchers.IO) {
                    val updated = currentChild.copy(
                        name = name,
                        gender = gender,
                        avatarPath = avatarToken,
                        passwordEnabled = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank(),
                        pinHash = pinHash,
                        pinSalt = pinSalt,
                    )
                    channelDao.insertProfile(updated)
                }
                isEditingChild = false
                restoreEditFocus = true
            },
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
        // Top Bar: Back Button, Avatar, Name, Edit Button, and Delete Child Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TvSecondaryButton(onClick = onBack) {
                    Text(text = stringResource(R.string.back))
                }

                TvAvatar(
                    preset = TvAvatarPresets.fromToken(currentChild.avatarPath),
                    fallbackText = currentChild.name,
                    modifier = Modifier.size(48.dp),
                )

                Column {
                    Text(
                        text = currentChild.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.parent_summary_channels) + ": ${approvedChannels.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TvTextSecondary,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvSecondaryButton(
                    onClick = { isEditingChild = true },
                    modifier = Modifier.focusRequester(editButtonFocusRequester),
                ) {
                    Text(text = stringResource(R.string.btn_edit_child))
                }

                TvSecondaryButton(
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now - lastPinActionMs >= 500L) {
                            showDeleteConfirmDialog = true
                        }
                    },
                    modifier = Modifier.focusRequester(deleteButtonFocusRequester),
                ) {
                    Text(
                        text = stringResource(R.string.btn_delete),
                        color = TvFocusCoral,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Tabs Selector (Time & Safety, Approved Channels, Blocked Videos)
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChildDetailsTab.entries.forEach { tab ->
                val active = tab == selectedTab
                val interactionSource = remember { MutableInteractionSource() }
                val focused by interactionSource.collectIsFocusedAsState()

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) TvPrimary else TvSurfaceRaised)
                        .then(
                            if (focused) Modifier.border(2.dp, TvFocusCoral, RoundedCornerShape(14.dp)) else Modifier
                        )
                        .then(
                            if (tab == ChildDetailsTab.entries.first()) {
                                Modifier.focusRequester(firstTabFocusRequester)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { selectedTab = tab },
                        )
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (active || focused) TvTextPrimary else TvTextSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Tab Content
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                ChildDetailsTab.TimeSafety -> {
                    TimeSafetyTabContent(
                        child = currentChild,
                        onUpdateLimit = { minutes, enabled ->
                            scope.launch(Dispatchers.IO) {
                                channelDao.updateDailyLimit(currentChild.id, minutes)
                                channelDao.updateTimeLimitEnabled(currentChild.id, enabled)
                            }
                        },
                        onToggleSearch = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                channelDao.updateSearchEnabled(currentChild.id, enabled)
                            }
                        },
                        onTogglePin = { enablePin ->
                            if (enablePin) {
                                showPinDialog = true
                            } else {
                                scope.launch(Dispatchers.IO) {
                                    channelDao.updateProfilePassword(currentChild.id, false, null, null)
                                }
                                lastPinActionMs = System.currentTimeMillis()
                                restorePinCardFocus = true
                            }
                        },
                        onUpdateGender = { newGender ->
                            scope.launch(Dispatchers.IO) {
                                channelDao.updateGender(currentChild.id, newGender)
                            }
                        },
                        onOpenCustomLimit = { focusRequester ->
                            customLimitReturnFocusRequester = focusRequester
                            showCustomLimitDialog = true
                        },
                        pinToggleModifier = Modifier.focusRequester(pinCardFocusRequester),
                    )
                }

                ChildDetailsTab.ApprovedChannels -> {
                    ApprovedChannelsTabContent(
                        channels = approvedChannels,
                        videoLibraryDao = database.videoLibraryDao(),
                        roundStateDao = database.indexRoundStateDao(),
                        onRemoveChannel = { channel ->
                            scope.launch(Dispatchers.IO) {
                                val coordinator = ChannelIndexCoordinator(
                                    indexSource = NewPipeChannelIndexSource,
                                    videoLibraryDao = database.videoLibraryDao(),
                                    channelDao = database.channelDao()
                                )
                                coordinator.unapproveChannel(currentChild.id, channel)
                                ChannelIndexScheduler.cancelChannelIndexing(context, channel.channelKey)
                            }
                        },
                        onReindexChannel = { channel ->
                            ChannelIndexScheduler.enqueueAdd(
                                context,
                                channel.channelKey,
                                channel.channelUrl
                            )
                        },
                        onRetryChannel = { channel ->
                            ChannelIndexScheduler.triggerRoundNow(context, channel.channelKey)
                        },
                        onRetryNow = {
                            ChannelIndexScheduler.triggerRoundNow(context)
                        },
                        onFullSyncChannel = { channel ->
                            ChannelIndexScheduler.enqueueReconcileSync(
                                context,
                                channel.channelKey,
                                channel.channelUrl
                            )
                        },
                    )
                }

                ChildDetailsTab.BlockedVideos -> {
                    BlockedVideosTabContent(
                        blockedVideos = blockedVideos,
                        onUnblockVideo = { videoId ->
                            scope.launch(Dispatchers.IO) {
                                channelDao.unblockVideoByKey(currentChild.id, videoId)
                            }
                        },
                    )
                }
            }
        }
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirmDialog) {
        TvConfirmDialog(
            title = stringResource(R.string.dialog_delete_child_title),
            message = stringResource(R.string.dialog_delete_child_message, currentChild.name),
            confirmLabel = stringResource(R.string.btn_delete),
            cancelLabel = stringResource(R.string.cancel),
            onConfirm = {
                scope.launch(Dispatchers.IO) {
                    channelDao.deleteProfile(currentChild)
                }
                showDeleteConfirmDialog = false
                onBack()
            },
            onDismiss = {
                showDeleteConfirmDialog = false
                restoreDeleteFocus = true
            },
        )
    }

    // Set Child PIN Screen (Fullscreen)
    if (showPinDialog) {
        TvUnifiedPinScreen(
            mode = TvPinMode.Setup,
            title = stringResource(R.string.child_pin_title),
            subtitle = stringResource(R.string.child_pin_subtitle),
            rejectDefault = false,
            onCancel = {
                showPinDialog = false
                lastPinActionMs = System.currentTimeMillis()
                restorePinCardFocus = true
            },
            onComplete = { pin ->
                val salt = ProfilePinHasher.generateSalt()
                val hash = ProfilePinHasher.hash(pin, salt)
                scope.launch(Dispatchers.IO) {
                    channelDao.updateProfilePassword(currentChild.id, true, hash, salt)
                }
                showPinDialog = false
                lastPinActionMs = System.currentTimeMillis()
                restorePinCardFocus = true
            },
        )
    }

    // Custom Time Limit Dialog
    if (showCustomLimitDialog) {
        CustomTimeLimitDialog(
            initialMinutes = if (currentChild.dailyLimitMinutes > 0) currentChild.dailyLimitMinutes else 60,
            onDismiss = {
                showCustomLimitDialog = false
                restoreCustomLimitFocus = true
            },
            onConfirm = { minutes ->
                scope.launch(Dispatchers.IO) {
                    channelDao.updateDailyLimit(currentChild.id, minutes)
                    channelDao.updateTimeLimitEnabled(currentChild.id, true)
                }
                showCustomLimitDialog = false
                restoreCustomLimitFocus = true
            },
        )
    }
    }
}

@Composable
private fun TimeSafetyTabContent(
    child: ChildProfile,
    onUpdateLimit: (minutes: Int, enabled: Boolean) -> Unit,
    onToggleSearch: (enabled: Boolean) -> Unit,
    onTogglePin: (enabled: Boolean) -> Unit,
    onUpdateGender: (gender: ChildGender) -> Unit,
    onOpenCustomLimit: (FocusRequester) -> Unit,
    pinToggleModifier: Modifier = Modifier,
) {
    val presetLimits = listOf(0, 30, 45, 60, 90, 120)
    val customLimitFocusRequester = remember { FocusRequester() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Daily Watch Limit Card
        item(key = "daily_limit_card") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(TvSurfaceRaised)
                    .border(1.dp, TvBorder, RoundedCornerShape(16.dp))
                    .padding(20.dp),
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.time_limit_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (child.timeLimitEnabled && child.dailyLimitMinutes > 0) {
                            stringResource(R.string.minutes_format, child.dailyLimitMinutes)
                        } else {
                            stringResource(R.string.time_unlimited)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvPrimary,
                        fontWeight = FontWeight.Bold,
                    )

                    Spacer(Modifier.height(14.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(presetLimits) { limitMinutes ->
                            val isSelected = if (limitMinutes == 0) {
                                !child.timeLimitEnabled || child.dailyLimitMinutes <= 0
                            } else {
                                child.timeLimitEnabled && child.dailyLimitMinutes == limitMinutes
                            }
                            val interactionSource = remember { MutableInteractionSource() }
                            val focused by interactionSource.collectIsFocusedAsState()

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) TvPrimary else TvSurfaceFocused)
                                    .then(
                                        if (focused) Modifier.border(2.dp, TvFocusCoral, RoundedCornerShape(12.dp)) else Modifier
                                    )
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = {
                                            if (limitMinutes == 0) {
                                                onUpdateLimit(0, false)
                                            } else {
                                                onUpdateLimit(limitMinutes, true)
                                            }
                                        },
                                    )
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = if (limitMinutes == 0) stringResource(R.string.time_unlimited) else "$limitMinutes m",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSelected || focused) TvTextPrimary else TvTextSecondary,
                                )
                            }
                        }
                        item {
                            val isCustomSelected = child.timeLimitEnabled && child.dailyLimitMinutes > 0 && child.dailyLimitMinutes !in presetLimits.filter { it > 0 }
                            val customLabel = if (isCustomSelected) "${child.dailyLimitMinutes} m" else stringResource(R.string.time_custom)
                            val interactionSource = remember { MutableInteractionSource() }
                            val focused by interactionSource.collectIsFocusedAsState()

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCustomSelected) TvPrimary else TvSurfaceFocused)
                                    .then(
                                        if (focused) Modifier.border(2.dp, TvFocusCoral, RoundedCornerShape(12.dp)) else Modifier
                                    )
                                    .focusRequester(customLimitFocusRequester)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = { onOpenCustomLimit(customLimitFocusRequester) },
                                    )
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = customLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isCustomSelected || focused) TvTextPrimary else TvTextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Gender Card
        item(key = "gender_card") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(TvSurfaceRaised)
                    .border(1.dp, TvBorder, RoundedCornerShape(16.dp))
                    .padding(20.dp),
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.gender_label),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val isBoy = child.gender == ChildGender.BOY
                        TvSecondaryButton(
                            onClick = { onUpdateGender(ChildGender.BOY) },
                            modifier = Modifier.background(if (isBoy) TvPrimary else Color.Transparent, CircleShape),
                        ) {
                            Text(stringResource(R.string.gender_boy), color = if (isBoy) Color.White else TvTextPrimary)
                        }
                        val isGirl = child.gender == ChildGender.GIRL
                        TvSecondaryButton(
                            onClick = { onUpdateGender(ChildGender.GIRL) },
                            modifier = Modifier.background(if (isGirl) TvPrimary else Color.Transparent, CircleShape),
                        ) {
                            Text(stringResource(R.string.gender_girl), color = if (isGirl) Color.White else TvTextPrimary)
                        }
                    }
                }
            }
        }

        // Search Permission Card
        item(key = "search_card") {
            SettingToggleCard(
                title = stringResource(R.string.parent_search_status, ""),
                subtitle = stringResource(if (child.searchEnabled) R.string.parent_enabled else R.string.parent_disabled),
                isActive = child.searchEnabled,
                toggleText = if (child.searchEnabled) stringResource(R.string.parent_disabled) else stringResource(R.string.parent_enabled),
                onToggle = { onToggleSearch(!child.searchEnabled) },
            )
        }

        // Child PIN Card
        item(key = "pin_card") {
            SettingToggleCard(
                title = stringResource(R.string.parent_pin_status, ""),
                subtitle = stringResource(if (child.passwordEnabled) R.string.parent_enabled else R.string.parent_disabled),
                isActive = child.passwordEnabled,
                toggleText = if (child.passwordEnabled) stringResource(R.string.child_pin_remove) else stringResource(R.string.child_pin_set),
                onToggle = { onTogglePin(!child.passwordEnabled) },
                toggleButtonModifier = pinToggleModifier,
            )
        }
    }
}

@Composable
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    toggleText: String,
    onToggle: () -> Unit,
    toggleButtonModifier: Modifier = Modifier,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(TvSurfaceRaised)
            .border(1.dp, TvBorder, RoundedCornerShape(16.dp))
            .padding(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.trim(),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isActive) TvPrimary else TvTextSecondary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            TvSecondaryButton(
                onClick = onToggle,
                modifier = toggleButtonModifier,
            ) {
                Text(text = toggleText)
            }
        }
    }
}

@Composable
private fun ApprovedChannelsTabContent(
    channels: List<AllowedChannel>,
    videoLibraryDao: VideoLibraryDao,
    roundStateDao: IndexRoundStateDao,
    onRemoveChannel: (AllowedChannel) -> Unit,
    onReindexChannel: (AllowedChannel) -> Unit,
    onRetryChannel: (AllowedChannel) -> Unit,
    onRetryNow: () -> Unit,
    onFullSyncChannel: (AllowedChannel) -> Unit = {},
) {
    var channelToRemove by remember { mutableStateOf<AllowedChannel?>(null) }
    val roundState by roundStateDao.observeRoundState().collectAsState(initial = null)
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val circuitOpenUntil = roundState?.circuitOpenUntil ?: 0L
    val circuitOpen = circuitOpenUntil > nowMs
    val circuitUntilLabel = remember(circuitOpenUntil) { tvFormatClockTime(circuitOpenUntil) }

    if (channels.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.no_channels),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (circuitOpen) {
                item(key = "circuit_banner") {
                    TvIndexPausedBanner(
                        untilLabel = circuitUntilLabel,
                        onRetryNow = onRetryNow
                    )
                }
            }
            items(channels, key = { it.id }) { channel ->
                val indexState by videoLibraryDao
                    .observeIndexState(channel.channelKey)
                    .collectAsState(initial = null)
                val indexedCount = indexState?.indexedVideosCount ?: 0
                val status = indexState?.status
                val isPartial = indexState?.isPartial == true
                val nextAttemptAt = indexState?.nextAttemptAt ?: 0L
                val backoffActive = nextAttemptAt > nowMs
                val nextAttemptLabel = remember(nextAttemptAt) { tvFormatClockTime(nextAttemptAt) }
                val canRetry = status == ChannelIndexStatus.FAILED ||
                    status == ChannelIndexStatus.PENDING ||
                    status == null ||
                    (status == ChannelIndexStatus.COMPLETED && isPartial)
                val statusText = when {
                    circuitOpen && status != ChannelIndexStatus.COMPLETED ->
                        stringResource(R.string.tv_index_status_paused_globally_until, circuitUntilLabel)
                    status == ChannelIndexStatus.RUNNING ->
                        stringResource(R.string.tv_index_status_indexing, indexedCount)
                    status == ChannelIndexStatus.COMPLETED && isPartial ->
                        stringResource(R.string.tv_index_status_complete_partial, indexedCount)
                    status == ChannelIndexStatus.COMPLETED ->
                        stringResource(R.string.tv_index_status_complete, indexedCount)
                    status == ChannelIndexStatus.FAILED && backoffActive ->
                        stringResource(R.string.tv_index_status_backoff_until, nextAttemptLabel)
                    status == ChannelIndexStatus.FAILED ->
                        stringResource(R.string.tv_index_status_failed_retry)
                    backoffActive ->
                        stringResource(R.string.tv_index_status_backoff_until, nextAttemptLabel)
                    else ->
                        stringResource(R.string.tv_index_status_waiting_turn)
                }
                val statusColor = when {
                    circuitOpen && status != ChannelIndexStatus.COMPLETED -> TvTextSecondary
                    status == ChannelIndexStatus.COMPLETED && isPartial -> TvPrimary
                    status == ChannelIndexStatus.COMPLETED -> Color(0xFF66BB6A)
                    status == ChannelIndexStatus.FAILED -> TvError
                    status == ChannelIndexStatus.RUNNING -> TvPrimary
                    else -> TvTextSecondary
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(TvSurfaceRaised)
                        .border(1.dp, TvBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channel.channelName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TvTextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            if (indexedCount > 0) {
                                Text(
                                    text = "$indexedCount videos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TvTextSecondary,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            // Index status row
                            if (status == ChannelIndexStatus.RUNNING && !circuitOpen) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.5.dp,
                                        color = TvPrimary,
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                    )
                                }
                            } else {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (canRetry) {
                                TvSecondaryButton(onClick = { onRetryChannel(channel) }) {
                                    Text(
                                        text = stringResource(
                                            if (status == ChannelIndexStatus.FAILED) {
                                                R.string.tv_index_retry
                                            } else {
                                                R.string.tv_index_resume
                                            }
                                        ),
                                        color = TvPrimary,
                                    )
                                }
                            }
                            TvSecondaryButton(onClick = { onReindexChannel(channel) }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_replay),
                                    contentDescription = stringResource(R.string.tv_btn_refresh),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.tv_btn_refresh),
                                    color = TvPrimary,
                                )
                            }

                            TvSecondaryButton(onClick = { onFullSyncChannel(channel) }) {
                                Text(
                                    text = stringResource(R.string.tv_btn_full_sync),
                                    color = TvTextSecondary,
                                )
                            }

                            TvSecondaryButton(onClick = { channelToRemove = channel }) {
                                Text(
                                    text = stringResource(R.string.btn_remove_channel),
                                    color = TvFocusCoral,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val targetChannel = channelToRemove
    if (targetChannel != null) {
        TvConfirmDialog(
            title = stringResource(R.string.dialog_remove_channel_title),
            message = stringResource(R.string.dialog_remove_channel_message, targetChannel.channelName),
            confirmLabel = stringResource(R.string.btn_remove_channel),
            cancelLabel = stringResource(R.string.cancel),
            onConfirm = {
                onRemoveChannel(targetChannel)
                channelToRemove = null
            },
            onDismiss = {
                channelToRemove = null
            },
        )
    }
}

@Composable
private fun TvIndexPausedBanner(
    untilLabel: String,
    onRetryNow: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TvSurfaceRaised)
            .border(1.dp, TvBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.tv_index_status_paused_globally_until, untilLabel),
            style = MaterialTheme.typography.bodyMedium,
            color = TvTextPrimary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        TvSecondaryButton(onClick = onRetryNow) {
            Text(
                text = stringResource(R.string.tv_index_retry_now),
                color = TvPrimary,
            )
        }
    }
}

@Composable
private fun BlockedVideosTabContent(
    blockedVideos: List<BlockedVideo>,
    onUnblockVideo: (videoId: String) -> Unit,
) {
    var videoToUnblock by remember { mutableStateOf<BlockedVideo?>(null) }

    if (blockedVideos.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.parent_no_blocked),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(blockedVideos, key = { it.videoId }) { blocked ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(TvSurfaceRaised)
                        .border(1.dp, TvBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = blocked.videoTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TvTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = blocked.channelName,
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextSecondary,
                            )
                        }

                        TvSecondaryButton(onClick = { videoToUnblock = blocked }) {
                            Text(
                                text = stringResource(R.string.parent_unblock_video),
                                color = TvTextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }

    val targetVideo = videoToUnblock
    if (targetVideo != null) {
        TvConfirmDialog(
            title = stringResource(R.string.dialog_unblock_video_title),
            message = stringResource(R.string.dialog_unblock_video_message),
            confirmLabel = stringResource(R.string.parent_unblock_video),
            cancelLabel = stringResource(R.string.cancel),
            confirmColor = TvPrimary,
            onConfirm = {
                onUnblockVideo(targetVideo.videoId)
                videoToUnblock = null
            },
            onDismiss = {
                videoToUnblock = null
            },
        )
    }
}

@Composable
private fun CustomTimeLimitDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var minutes by remember { mutableIntStateOf(if (initialMinutes in 5..720) initialMinutes else 60) }
    var textInput by remember { mutableStateOf(minutes.toString()) }
    val initialFocusRequester = rememberTvDialogFocusRequester()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.custom_limit_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                color = TvTextPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Large numeric display
                Text(
                    text = "$minutes ${stringResource(R.string.minutes_label)}",
                    style = MaterialTheme.typography.displayMedium,
                    color = TvFocusCoral,
                    fontWeight = FontWeight.Bold,
                )

                // Remote-friendly stepper buttons (-15, -5, +5, +15)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvSecondaryButton(
                        onClick = {
                            val newM = (minutes - 15).coerceAtLeast(5)
                            minutes = newM
                            textInput = newM.toString()
                        },
                        enabled = minutes > 5,
                    ) {
                        Text("-15", style = MaterialTheme.typography.labelSmall)
                    }
                    TvSecondaryButton(
                        onClick = {
                            val newM = (minutes - 5).coerceAtLeast(5)
                            minutes = newM
                            textInput = newM.toString()
                        },
                        enabled = minutes > 5,
                    ) {
                        Text("-5", style = MaterialTheme.typography.labelSmall)
                    }
                    TvSecondaryButton(
                        onClick = {
                            val newM = (minutes + 5).coerceAtMost(720)
                            minutes = newM
                            textInput = newM.toString()
                        },
                        enabled = minutes < 720,
                    ) {
                        Text("+5", style = MaterialTheme.typography.labelSmall)
                    }
                    TvSecondaryButton(
                        onClick = {
                            val newM = (minutes + 15).coerceAtMost(720)
                            minutes = newM
                            textInput = newM.toString()
                        },
                        enabled = minutes < 720,
                    ) {
                        Text("+15", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Text field for direct numeric keypad input
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }.take(4)
                        textInput = digits
                        val parsed = digits.toIntOrNull()
                        if (parsed != null && parsed in 5..720) {
                            minutes = parsed
                        }
                    },
                    label = { Text(stringResource(R.string.minutes_label), color = TvTextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                        focusedBorderColor = TvFocusCoral,
                        unfocusedBorderColor = TvBorder,
                    ),
                    modifier = Modifier
                        .width(160.dp)
                        .focusRequester(initialFocusRequester),
                )

                val isValid = minutes in 5..720
                if (!isValid) {
                    Text(
                        text = stringResource(R.string.invalid_minutes_error),
                        color = Color.Red,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TvPrimaryButton(
                onClick = {
                    if (minutes in 5..720) {
                        onConfirm(minutes)
                    }
                },
                enabled = minutes in 5..720,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TvSecondaryButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        containerColor = TvSurfaceRaised,
    )
}
