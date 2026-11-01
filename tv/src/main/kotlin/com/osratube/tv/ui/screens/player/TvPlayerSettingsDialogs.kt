package com.osratube.tv.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.core.model.PlayerAudioTrack
import com.osratube.core.model.PlayerCaptionTrack
import com.osratube.core.model.QualityTrack
import com.osratube.tv.R
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurface
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

private val SpeedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val SleepTimerOptions = listOf(5, 10, 15, 30, 60) // minutes

// ─── Shared helper ───────────────────────────────────────────────────────────

@Composable
private fun TvDialogShell(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 480.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(TvSurface)
                .border(1.dp, TvBorder, RoundedCornerShape(20.dp))
                .padding(24.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TvTextPrimary,
            )
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

// ─── Speed dialog ─────────────────────────────────────────────────────────────

@Composable
fun TvSpeedDialog(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }

    TvDialogShell(title = stringResource(R.string.player_speed), onDismiss = onDismiss) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SpeedOptions) { speed ->
                val isSelected = speed == currentSpeed
                TvSecondaryButton(
                    onClick = { onSelectSpeed(speed); onDismiss() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (speed == SpeedOptions.first()) Modifier.focusRequester(firstFocus) else Modifier),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (speed == 1.0f) "1.0×" else "${speed}×",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isSelected) TvPrimary else TvTextPrimary,
                        )
                        if (isSelected) {
                            Text("✓", color = TvPrimary, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}

// ─── Captions dialog ─────────────────────────────────────────────────────────

@Composable
fun TvCaptionsDialog(
    tracks: List<PlayerCaptionTrack>,
    selectedTrackUrl: String?,
    onSelectTrack: (PlayerCaptionTrack?) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }

    TvDialogShell(title = stringResource(R.string.player_captions), onDismiss = onDismiss) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                TvSecondaryButton(
                    onClick = { onSelectTrack(null); onDismiss() },
                    modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.player_captions_off),
                            color = if (selectedTrackUrl == null) TvPrimary else TvTextPrimary,
                        )
                        if (selectedTrackUrl == null) Text("✓", color = TvPrimary)
                    }
                }
            }
            items(tracks) { track ->
                val isSelected = track.url == selectedTrackUrl
                TvSecondaryButton(
                    onClick = { onSelectTrack(track); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            track.label,
                            color = if (isSelected) TvPrimary else TvTextPrimary,
                        )
                        if (isSelected) Text("✓", color = TvPrimary)
                    }
                }
            }
        }
    }
}

// ─── Audio track dialog ───────────────────────────────────────────────────────

@Composable
fun TvAudioTrackDialog(
    tracks: List<PlayerAudioTrack>,
    selectedTrackId: String?,
    onSelectTrack: (PlayerAudioTrack) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }

    TvDialogShell(title = stringResource(R.string.player_audio_track), onDismiss = onDismiss) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tracks) { track ->
                val isSelected = track.id == selectedTrackId
                val label = track.label.ifBlank {
                    if (track.isOriginal) stringResource(R.string.player_audio_original) else track.id
                }
                TvSecondaryButton(
                    onClick = { onSelectTrack(track); onDismiss() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (track == tracks.first()) Modifier.focusRequester(firstFocus) else Modifier),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            label,
                            color = if (isSelected) TvPrimary else TvTextPrimary,
                        )
                        if (isSelected) Text("✓", color = TvPrimary)
                    }
                }
            }
        }
    }
}

// ─── Sleep timer dialog ───────────────────────────────────────────────────────

@Composable
fun TvSleepTimerDialog(
    activeMinutes: Int?,
    remainingMs: Long?,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }

    TvDialogShell(title = stringResource(R.string.player_sleep_timer), onDismiss = onDismiss) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Off
            item {
                val isSelected = activeMinutes == null
                TvSecondaryButton(
                    onClick = { onSelectMinutes(null); onDismiss() },
                    modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.player_sleep_timer_off),
                            color = if (isSelected) TvPrimary else TvTextPrimary,
                        )
                        if (isSelected) Text("✓", color = TvPrimary)
                    }
                }
            }
            items(SleepTimerOptions) { minutes ->
                val isSelected = minutes == activeMinutes
                val label = if (isSelected && remainingMs != null) {
                    val remSec = (remainingMs / 1000L).coerceAtLeast(0L)
                    val m = remSec / 60
                    val s = remSec % 60
                    "$m:${s.toString().padStart(2, '0')} remaining"
                } else {
                    stringResource(R.string.player_sleep_minutes, minutes)
                }
                TvSecondaryButton(
                    onClick = { onSelectMinutes(minutes); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            label,
                            color = if (isSelected) TvPrimary else TvTextPrimary,
                        )
                        if (isSelected) Text("✓", color = TvPrimary)
                    }
                }
            }
        }
    }
}

// ─── Main settings menu ───────────────────────────────────────────────────────

private enum class TvSettingsPage { MAIN, SPEED, AUDIO, CAPTIONS, SLEEP }

@Composable
fun TvSettingsDialog(
    currentSpeed: Float,
    audioTracks: List<PlayerAudioTrack>,
    selectedAudioTrackId: String?,
    captionTracks: List<PlayerCaptionTrack>,
    selectedCaptionUrl: String?,
    sleepTimerMinutes: Int?,
    sleepTimerRemainingMs: Long?,
    onSelectSpeed: (Float) -> Unit,
    onSelectAudio: (PlayerAudioTrack) -> Unit,
    onSelectCaption: (PlayerCaptionTrack?) -> Unit,
    onSelectSleep: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(TvSettingsPage.MAIN) }

    when (page) {
        TvSettingsPage.SPEED -> TvSpeedDialog(
            currentSpeed = currentSpeed,
            onSelectSpeed = onSelectSpeed,
            onDismiss = { page = TvSettingsPage.MAIN },
        )
        TvSettingsPage.AUDIO -> TvAudioTrackDialog(
            tracks = audioTracks,
            selectedTrackId = selectedAudioTrackId,
            onSelectTrack = onSelectAudio,
            onDismiss = { page = TvSettingsPage.MAIN },
        )
        TvSettingsPage.CAPTIONS -> TvCaptionsDialog(
            tracks = captionTracks,
            selectedTrackUrl = selectedCaptionUrl,
            onSelectTrack = onSelectCaption,
            onDismiss = { page = TvSettingsPage.MAIN },
        )
        TvSettingsPage.SLEEP -> TvSleepTimerDialog(
            activeMinutes = sleepTimerMinutes,
            remainingMs = sleepTimerRemainingMs,
            onSelectMinutes = onSelectSleep,
            onDismiss = { page = TvSettingsPage.MAIN },
        )
        TvSettingsPage.MAIN -> {
            val firstFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) { firstFocus.requestFocus() }

            val speedLabel = if (currentSpeed == 1.0f) "1.0×" else "${currentSpeed}×"
            val captionsLabel = captionTracks
                .firstOrNull { it.url == selectedCaptionUrl }?.label
                ?: stringResource(R.string.player_captions_off)
            val audioLabel = audioTracks
                .firstOrNull { it.id == selectedAudioTrackId }
                ?.let { it.label.ifBlank { if (it.isOriginal) stringResource(R.string.player_audio_original) else it.id } }
                ?: stringResource(R.string.player_audio_original)
            val sleepLabel = if (sleepTimerMinutes != null)
                stringResource(R.string.player_sleep_minutes, sleepTimerMinutes)
            else
                stringResource(R.string.player_sleep_timer_off)

            TvDialogShell(title = stringResource(R.string.player_settings), onDismiss = onDismiss) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Speed
                    TvSettingsMenuItem(
                        label = stringResource(R.string.player_speed),
                        value = speedLabel,
                        iconRes = R.drawable.ic_speed,
                        isFirst = true,
                        firstFocus = firstFocus,
                        onClick = { page = TvSettingsPage.SPEED },
                    )
                    // Audio (only if > 1 track)
                    if (audioTracks.size > 1) {
                        TvSettingsMenuItem(
                            label = stringResource(R.string.player_audio_track),
                            value = audioLabel,
                            iconRes = R.drawable.ic_audio_track,
                            onClick = { page = TvSettingsPage.AUDIO },
                        )
                    }
                    // Captions
                    TvSettingsMenuItem(
                        label = stringResource(R.string.player_captions),
                        value = captionsLabel,
                        iconRes = R.drawable.ic_captions,
                        onClick = { page = TvSettingsPage.CAPTIONS },
                    )
                    // Sleep timer
                    TvSettingsMenuItem(
                        label = stringResource(R.string.player_sleep_timer),
                        value = sleepLabel,
                        iconRes = R.drawable.ic_sleep_timer,
                        onClick = { page = TvSettingsPage.SLEEP },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSettingsMenuItem(
    label: String,
    value: String,
    iconRes: Int,
    onClick: () -> Unit,
    isFirst: Boolean = false,
    firstFocus: FocusRequester? = null,
) {
    TvSecondaryButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFirst && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = TvTextPrimary,
                )
                Text(label, style = MaterialTheme.typography.bodyLarge, color = TvTextPrimary)
            }
            Text(value, style = MaterialTheme.typography.bodyMedium, color = TvTextSecondary)
        }
    }
}

// ─── Quality dialog ──────────────────────────────────────────────────────────

@Composable
fun TvQualityDialog(
    tracks: List<QualityTrack>,
    selectedTrack: QualityTrack?,
    onSelectQuality: (QualityTrack) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }

    TvDialogShell(title = stringResource(R.string.player_quality), onDismiss = onDismiss) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(tracks) { index, track ->
                val isSelected = track == selectedTrack || (selectedTrack != null && track.videoUrl == selectedTrack.videoUrl)
                TvSecondaryButton(
                    onClick = { onSelectQuality(track); onDismiss() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = track.label,
                            color = if (isSelected) TvPrimary else TvTextPrimary,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (isSelected) {
                            Text("✓", color = TvPrimary, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}
