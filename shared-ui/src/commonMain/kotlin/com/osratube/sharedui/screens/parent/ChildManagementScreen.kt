package com.osratube.sharedui.screens.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.core.model.ChannelIndexStatus
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import com.osratube.sharedui.components.ProfileAvatar
import com.osratube.sharedui.layout.LocalOsraWindowSizeClass
import com.osratube.sharedui.layout.OsraWindowSizeClass
import com.osratube.sharedui.resources.*
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.BorderNeutral
import com.osratube.sharedui.theme.ErrorRed
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private enum class ChildDetailsTab {
    APPROVED,
    BLOCKED,
    CONTROLS
}

@Composable
fun ChildManagementScreen(
    child: ChildProfile,
    approvedChannels: List<AllowedChannel>,
    channelIndexStates: Map<String, ChannelIndexState> = emptyMap(),
    blockedVideos: List<BlockedVideo>,
    watchedSecondsToday: Long,
    actions: ChildManagementActions,
    onBack: () -> Unit
) {
    val compact = LocalOsraWindowSizeClass.current == OsraWindowSizeClass.Compact
    var selectedTab by remember(child.id) { mutableStateOf(ChildDetailsTab.APPROVED) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showCustomLimitDialog by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Column(
            modifier = Modifier.fillMaxSize().padding(if (compact) 16.dp else 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_arrow_back),
                        contentDescription = stringResource(Res.string.back),
                        tint = TextPrimary
                    )
                }
                Text(
                    text = child.name,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showEditDialog = true }) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_edit),
                        contentDescription = stringResource(Res.string.btn_edit_child),
                        tint = TealPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BgWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAvatar(profile = child, size = 72.dp)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = child.name,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(
                                Res.string.approved_channels_count,
                                approvedChannels.size
                            ),
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(
                                Res.string.watched_today,
                                (watchedSecondsToday / 60).toInt()
                            ),
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                        Text(
                            text = if (child.timeLimitEnabled && child.dailyLimitMinutes > 0) {
                                stringResource(
                                    Res.string.remaining_today,
                                    (child.dailyLimitMinutes - (watchedSecondsToday / 60).toInt())
                                        .coerceAtLeast(0)
                                )
                            } else {
                                stringResource(Res.string.no_daily_limit)
                            },
                            fontSize = 12.sp,
                            color = TealPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == ChildDetailsTab.APPROVED,
                    onClick = { selectedTab = ChildDetailsTab.APPROVED },
                    label = { Text(stringResource(Res.string.approved_channels_tab)) }
                )
                FilterChip(
                    selected = selectedTab == ChildDetailsTab.BLOCKED,
                    onClick = { selectedTab = ChildDetailsTab.BLOCKED },
                    label = { Text(stringResource(Res.string.blocked_videos_tab)) }
                )
                FilterChip(
                    selected = selectedTab == ChildDetailsTab.CONTROLS,
                    onClick = { selectedTab = ChildDetailsTab.CONTROLS },
                    label = { Text(stringResource(Res.string.controls_tab)) }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                when (selectedTab) {
                    ChildDetailsTab.APPROVED -> ApprovedChannelsContent(
                        channels = approvedChannels,
                        channelIndexStates = channelIndexStates,
                        onRemove = actions::removeChannel
                    )

                    ChildDetailsTab.BLOCKED -> BlockedVideosContent(
                        videos = blockedVideos,
                        onUnblock = actions::unblockVideo
                    )

                    ChildDetailsTab.CONTROLS -> ChildControlsContent(
                        child = child,
                        watchedSecondsToday = watchedSecondsToday,
                        onTimeLimitEnabledChange = {
                            actions.setTimeLimitEnabled(child, it)
                        },
                        onDailyLimitChange = {
                            actions.updateDailyLimit(child.id, it)
                        },
                        onSearchEnabledChange = {
                            actions.updateSearchEnabled(child.id, it)
                        },
                        onCustomLimit = { showCustomLimitDialog = true }
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        ChildFormDialog(
            title = stringResource(Res.string.dialog_edit_child_title),
            initialName = child.name,
            initialGender = child.gender,
            confirmLabel = stringResource(Res.string.btn_save),
            onDismiss = { showEditDialog = false },
            onConfirm = { name, gender ->
                actions.updateChild(child.copy(name = name, gender = gender))
                showEditDialog = false
            }
        )
    }

    if (showCustomLimitDialog) {
        CustomTimeLimitDialog(
            initialMinutes = child.dailyLimitMinutes.coerceAtLeast(1),
            onDismiss = { showCustomLimitDialog = false },
            onConfirm = { minutes ->
                actions.updateDailyLimit(child.id, minutes)
                showCustomLimitDialog = false
            }
        )
    }
}

@Composable
fun ChildFormDialog(
    title: String,
    initialName: String = "",
    initialGender: ChildGender = ChildGender.BOY,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, ChildGender) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var gender by remember { mutableStateOf(initialGender) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(stringResource(Res.string.child_name_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(Res.string.gender_label),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = gender == ChildGender.BOY,
                        onClick = { gender = ChildGender.BOY },
                        label = { Text(stringResource(Res.string.gender_boy)) }
                    )
                    FilterChip(
                        selected = gender == ChildGender.GIRL,
                        onClick = { gender = ChildGender.GIRL },
                        label = { Text(stringResource(Res.string.gender_girl)) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), gender) },
                enabled = name.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        }
    )
}

@Composable
private fun ApprovedChannelsContent(
    channels: List<AllowedChannel>,
    channelIndexStates: Map<String, ChannelIndexState>,
    onRemove: (AllowedChannel) -> Unit
) {
    if (channels.isEmpty()) {
        EmptyManagementState(
            text = stringResource(Res.string.no_approved_channels_child)
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        channels.forEach { channel ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = BgWhite)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(TealLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = channel.channelName.firstOrNull()?.toString().orEmpty(),
                            fontWeight = FontWeight.Bold,
                            color = TealPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.channelName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val indexState = channelIndexStates[channel.channelKey]
                        val indexedCount = indexState?.indexedVideosCount ?: channel.videoCount.toInt()
                        if (indexedCount > 0) {
                            Text(
                                text = stringResource(
                                    Res.string.video_count_label,
                                    indexedCount
                                ),
                                fontSize = 12.sp,
                                color = TextMuted
                            )
                        }
                        val statusRes = when (indexState?.status) {
                            ChannelIndexStatus.RUNNING -> Res.string.index_status_running
                            ChannelIndexStatus.COMPLETED -> if (indexState.isPartial) {
                                Res.string.index_status_partial
                            } else {
                                Res.string.index_status_complete
                            }
                            ChannelIndexStatus.FAILED -> Res.string.index_status_failed
                            ChannelIndexStatus.PENDING, null -> Res.string.index_status_paused
                        }
                        Text(
                            text = stringResource(statusRes),
                            fontSize = 11.sp,
                            color = when (indexState?.status) {
                                ChannelIndexStatus.COMPLETED -> TealPrimary
                                ChannelIndexStatus.FAILED -> ErrorRed
                                else -> TextMuted
                            }
                        )
                    }
                    TextButton(onClick = { onRemove(channel) }) {
                        Text(
                            text = stringResource(Res.string.btn_remove),
                            color = ErrorRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedVideosContent(
    videos: List<BlockedVideo>,
    onUnblock: (BlockedVideo) -> Unit
) {
    if (videos.isEmpty()) {
        EmptyManagementState(
            text = stringResource(Res.string.no_blocked_videos)
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        videos.forEach { video ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = BgWhite)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.videoTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = video.channelName,
                            fontSize = 12.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { onUnblock(video) }) {
                        Text(stringResource(Res.string.btn_unblock))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildControlsContent(
    child: ChildProfile,
    watchedSecondsToday: Long,
    onTimeLimitEnabledChange: (Boolean) -> Unit,
    onDailyLimitChange: (Int) -> Unit,
    onSearchEnabledChange: (Boolean) -> Unit,
    onCustomLimit: () -> Unit
) {
    val limitActive = child.timeLimitEnabled && child.dailyLimitMinutes > 0
    val presetMinutes = listOf(30, 60, 120)
    val isCustomSelected = limitActive && child.dailyLimitMinutes !in presetMinutes

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = BgWhite)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(Res.string.watch_time_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        Res.string.watched_today,
                        (watchedSecondsToday / 60).toInt()
                    ),
                    fontSize = 13.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.daily_limit_label),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                    Switch(
                        checked = limitActive,
                        onCheckedChange = onTimeLimitEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BgWhite,
                            checkedTrackColor = TealPrimary
                        )
                    )
                }
                if (limitActive) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = child.dailyLimitMinutes == 30,
                            onClick = { onDailyLimitChange(30) },
                            label = { Text(stringResource(Res.string.time_30_min)) }
                        )
                        FilterChip(
                            selected = child.dailyLimitMinutes == 60,
                            onClick = { onDailyLimitChange(60) },
                            label = { Text(stringResource(Res.string.time_1_hour)) }
                        )
                        FilterChip(
                            selected = child.dailyLimitMinutes == 120,
                            onClick = { onDailyLimitChange(120) },
                            label = { Text(stringResource(Res.string.time_2_hours)) }
                        )
                        FilterChip(
                            selected = isCustomSelected,
                            onClick = onCustomLimit,
                            label = { Text(stringResource(Res.string.time_custom)) }
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = BgWhite)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(Res.string.search_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.allow_search_label),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                    Switch(
                        checked = child.searchEnabled,
                        onCheckedChange = onSearchEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BgWhite,
                            checkedTrackColor = TealPrimary
                        )
                    )
                }
            }
        }

        HorizontalDivider(color = BorderNeutral.copy(alpha = 0.7f))
    }
}

@Composable
private fun EmptyManagementState(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = 13.sp, color = TextMuted)
    }
}

@Composable
private fun CustomTimeLimitDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var value by remember { mutableStateOf(initialMinutes.toString()) }
    val minutes = value.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.custom_minutes_label)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { updated ->
                    value = updated.filter { it.isDigit() }.take(5)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = {
            Button(
                onClick = { minutes?.let(onConfirm) },
                enabled = minutes != null && minutes > 0
            ) {
                Text(stringResource(Res.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        }
    )
}
