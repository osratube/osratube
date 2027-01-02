package com.osratube.tv.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.data.TvAvatarPreset
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.formatDuration
import com.osratube.tv.ui.components.TvAvatar
import com.osratube.tv.ui.components.TvLoadingIndicator
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurface
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay

enum class TvRepeatMode { Off, One, Next }

/**
 * Full-screen controls overlay.
 *
 * Focus chain:
 *   [controls hidden] → any key → show controls, focus play/pause
 *   [center]  Up       → back button focused
 *   [back]    Down     → play/pause focused
 *   [back]    Up       → onHideControls()
 *   [buttons] Up       → progress bar focused
 *   [bar]     Left/Right → seek ±10 s (accelerates to ±30 s / ±60 s on hold)
 *   [bar]     Up×1     → show hint; Up×2 → onHideControls()
 *   [bar]     Down     → play/pause focused
 *   [buttons] Down     → onOpenSuggestionsPanel() (opens bottom 4-column tray)
 *   [tray]    Up / Back→ last focused button restored
 */
@Composable
fun TvPlayerControlsOverlay(
    visible: Boolean,
    title: String,
    channelName: String,
    channelAvatarPreset: TvAvatarPreset?,
    isPlaying: Boolean,
    isEnded: Boolean,
    isBuffering: Boolean = false,
    isLiked: Boolean,
    isChild: Boolean,
    currentPositionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    repeatMode: TvRepeatMode,
    currentSpeed: Float,
    hasCaptions: Boolean,
    hasSleepTimer: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    suggestions: List<TvVideoItem>,
    playPauseFocusRequester: FocusRequester,
    progressBarFocusRequester: FocusRequester,
    bottomControlsFocusRequester: FocusRequester,
    onPlayPause: () -> Unit,
    onSeekDirection: (Boolean) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLike: (() -> Unit)? = null,
    onOpenQuality: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDescription: () -> Unit,
    onOpenChannel: () -> Unit,
    onSuggestionClick: (TvVideoItem) -> Unit,
    /** Called when the user wants to open the full-screen suggestions panel.
     *  The [returnFocusRequester] should be used to restore focus when the panel closes. */
    onOpenSuggestionsPanel: (returnFocusRequester: FocusRequester) -> Unit,
    /** Called when the user presses Up twice from the progress bar (hide-controls gesture). */
    onHideControls: () -> Unit,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // ── Per-button FocusRequesters for peek-row return focus ──────────────────
    val qualityFr     = bottomControlsFocusRequester
    val repeatFr      = remember { FocusRequester() }
    val settingsFr    = remember { FocusRequester() }
    val prevFr        = remember { FocusRequester() }
    val nextFr        = remember { FocusRequester() }
    val likeFr        = remember { FocusRequester() }
    val channelFr     = remember { FocusRequester() }
    val descriptionFr = remember { FocusRequester() }
    val backFr        = remember { FocusRequester() }

    // Tracks which button had focus last — used to restore when peek/panel collapses
    var lastFocusedFr by remember { mutableStateOf<FocusRequester>(playPauseFocusRequester) }

    // ── Peek-row focus requester ───────────────────────────────────────────────
    val firstPeekFocus = remember { FocusRequester() }

    // ── Progress bar state ────────────────────────────────────────────────────
    var isBarFocused     by remember { mutableStateOf(false) }
    var barUpCount       by remember { mutableIntStateOf(0) }
    var showBarUpHint    by remember { mutableStateOf(false) }
    // Reset the double-Up counter after 2 s of inactivity
    LaunchedEffect(showBarUpHint) {
        if (showBarUpHint) {
            delay(2_000L)
            if (barUpCount == 1) {
                barUpCount = 0
                showBarUpHint = false
            }
        }
    }

    // Animated bar height (taller when focused)
    val barHeight by animateDpAsState(
        targetValue = if (isBarFocused) 12.dp else 6.dp,
        label = "progressBarHeight",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.85f),
                        0.20f to Color.Black.copy(alpha = 0.30f),
                        0.65f to Color.Black.copy(alpha = 0.30f),
                        1f to Color.Black.copy(alpha = 0.85f),
                    ),
                )
                .padding(horizontal = 48.dp, vertical = 32.dp),
        ) {
            // ── Top: back button + title + channel ─────────────────────────
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(0.85f),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TvPlayerBackButton(
                    onBack = onBack,
                    modifier = Modifier
                        .focusRequester(backFr)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                lastFocusedFr = backFr
                                onUserInteraction()
                            }
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionDown -> {
                                    runCatching { playPauseFocusRequester.requestFocus() }
                                    true
                                }
                                Key.DirectionUp -> {
                                    onHideControls()
                                    true
                                }
                                else -> false
                            }
                        },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (channelName.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = channelName,
                            style = MaterialTheme.typography.titleLarge,
                            color = TvTextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            // ── Center: previous, play/pause, next ─────────────────────────
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.DirectionUp -> {
                                runCatching { backFr.requestFocus() }
                                onUserInteraction()
                                true
                            }
                            Key.DirectionDown -> {
                                runCatching { progressBarFocusRequester.requestFocus() }
                                true
                            }
                            else -> false
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TvPlayerIconButton(
                            iconRes = R.drawable.ic_skip_previous,
                            contentDescription = stringResource(R.string.player_previous),
                            enabled = hasPrevious,
                            modifier = Modifier
                                .focusRequester(prevFr)
                                .onFocusChanged { if (it.isFocused) lastFocusedFr = prevFr },
                            onClick = { onUserInteraction(); onPrevious() },
                        )
                        TvPlayerIconButton(
                            iconRes = when {
                                isEnded -> R.drawable.ic_replay
                                isPlaying -> R.drawable.ic_pause
                                else -> R.drawable.ic_play
                            },
                            contentDescription = when {
                                isEnded -> stringResource(R.string.player_replay)
                                isPlaying -> "Pause"
                                else -> "Play"
                            },
                            loading = isBuffering,
                            size = 88.dp,
                            iconSize = 40.dp,
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .onFocusChanged { if (it.isFocused) lastFocusedFr = playPauseFocusRequester },
                            onClick = { onUserInteraction(); onPlayPause() },
                        )
                        TvPlayerIconButton(
                            iconRes = R.drawable.ic_skip_next,
                            contentDescription = stringResource(R.string.player_next),
                            enabled = hasNext,
                            modifier = Modifier
                                .focusRequester(nextFr)
                                .onFocusChanged { if (it.isFocused) lastFocusedFr = nextFr },
                            onClick = { onUserInteraction(); onNext() },
                        )
                    }
                }
            }

            // ── Bottom column: progress bar → spacer → buttons → peek row ──
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                // ── Progress bar (focusable, forced LTR) ──────────────────
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val currentText = formatDuration(currentPositionMs / 1000L).ifBlank { "0:00" }
                        val totalText   = formatDuration(durationMs / 1000L).ifBlank { "0:00" }

                        Text(
                            currentText,
                            style = MaterialTheme.typography.labelLarge,
                            color = TvTextPrimary,
                        )

                        val progress = if (durationMs > 0)
                            (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                        else 0f
                        val buffered = if (durationMs > 0)
                            (bufferedPositionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                        else 0f

                        // The progress-bar hit area — taller when focused to show coral ring clearly
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(24.dp)   // constant outer height, bar animates inside
                                .focusRequester(progressBarFocusRequester)
                                .onFocusChanged { state ->
                                    isBarFocused = state.isFocused
                                    if (!state.isFocused) {
                                        // Reset all bar-level state when focus leaves
                                        barUpCount = 0
                                        showBarUpHint = false
                                    }
                                }
                                .focusable()
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (event.key) {
                                        Key.DirectionLeft, Key.DirectionRight -> {
                                            val isForward = event.key == Key.DirectionRight
                                            onSeekDirection(isForward)
                                            onUserInteraction()
                                            // Reset Up-counter on any other key
                                            barUpCount = 0
                                            showBarUpHint = false
                                            true
                                        }
                                        Key.DirectionUp -> {
                                            barUpCount = 0
                                            showBarUpHint = false
                                            runCatching { playPauseFocusRequester.requestFocus() }
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            barUpCount = 0
                                            showBarUpHint = false
                                            runCatching { bottomControlsFocusRequester.requestFocus() }
                                            true
                                        }
                                        else -> {
                                            // Any other key resets counters
                                            barUpCount = 0
                                            showBarUpHint = false
                                            false
                                        }
                                    }
                                },
                        ) {
                            // Visual bar track
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeight)
                                    .clip(RoundedCornerShape(6.dp))
                                    .then(
                                        if (isBarFocused)
                                            Modifier.border(2.dp, TvFocusCoral, RoundedCornerShape(6.dp))
                                        else
                                            Modifier
                                    )
                                    .background(TvBorder),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(buffered)
                                        .fillMaxHeight()
                                        .background(Color.White.copy(alpha = 0.3f)),
                                )
                                Box(
                                    Modifier
                                        .fillMaxWidth(progress)
                                        .fillMaxHeight()
                                        .background(TvPrimary),
                                )
                            }

                            // "Press Up again to hide" hint — appears on first Up press
                            if (showBarUpHint) {
                                Text(
                                    text = "↑  ${stringResource(R.string.player_bar_up_hint)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TvTextSecondary.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(bottom = 4.dp),
                                )
                            }
                        }

                        Text(
                            totalText,
                            style = MaterialTheme.typography.labelLarge,
                            color = TvTextSecondary,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── Main control row ──────────────────────────────────────
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionUp -> {
                                    // Move focus from buttons → progress bar
                                    runCatching { progressBarFocusRequester.requestFocus() }
                                    true
                                }
                                Key.DirectionDown -> {
                                    if (suggestions.isNotEmpty()) {
                                        onOpenSuggestionsPanel(lastFocusedFr)
                                        true
                                    } else false
                                }
                                else -> false
                            }
                        },
                ) {
                    // All secondary controls in one centered row (RTL order)
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TvPlayerIconButton(
                            iconRes = R.drawable.ic_quality,
                            contentDescription = stringResource(R.string.player_quality),
                            modifier = Modifier
                                .focusRequester(qualityFr)
                                .onFocusChanged { if (it.isFocused) lastFocusedFr = qualityFr },
                            onClick = { onUserInteraction(); onOpenQuality() },
                        )
                        TvPlayerIconButton(
                            iconRes = if (repeatMode == TvRepeatMode.Next) {
                                R.drawable.ic_skip_next
                            } else {
                                R.drawable.ic_loop
                            },
                            contentDescription = when (repeatMode) {
                                TvRepeatMode.Off -> stringResource(R.string.player_repeat_off)
                                TvRepeatMode.One -> stringResource(R.string.player_repeat_on)
                                TvRepeatMode.Next -> stringResource(R.string.player_repeat_next)
                            },
                            isActive = repeatMode != TvRepeatMode.Off,
                            modifier = Modifier
                                .focusRequester(repeatFr)
                                .onFocusChanged { if (it.isFocused) lastFocusedFr = repeatFr },
                            onClick = { onUserInteraction(); onToggleRepeat() },
                        )
                        TvPlayerIconButton(
                            iconRes = R.drawable.ic_settings,
                            contentDescription = stringResource(R.string.player_settings),
                            isActive = hasSleepTimer,
                            modifier = Modifier
                                .focusRequester(settingsFr)
                                .onFocusChanged { if (it.isFocused) lastFocusedFr = settingsFr },
                            onClick = { onUserInteraction(); onOpenSettings() },
                        )
                        if (onToggleLike != null) {
                            TvPlayerIconButton(
                                iconRes = if (isLiked) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                                contentDescription = stringResource(R.string.player_like),
                                isActive = isLiked,
                                modifier = Modifier
                                    .focusRequester(likeFr)
                                    .onFocusChanged { if (it.isFocused) lastFocusedFr = likeFr },
                                onClick = { onUserInteraction(); onToggleLike() },
                            )
                        }
                        TvPlayerAvatarButton(
                            preset = channelAvatarPreset,
                            fallback = channelName.take(1),
                            modifier = Modifier
                                .focusRequester(channelFr)
                                .onFocusChanged { if (it.isFocused) lastFocusedFr = channelFr },
                            onClick = { onUserInteraction(); onOpenChannel() },
                        )
                        TvPlayerIconButton(
                            iconRes = R.drawable.ic_info,
                            contentDescription = stringResource(R.string.player_description),
                            modifier = Modifier
                                .focusRequester(descriptionFr)
                                .onFocusChanged { if (it.isFocused) lastFocusedFr = descriptionFr },
                            onClick = { onUserInteraction(); onOpenDescription() },
                        )
                    }
                }


            }
        }
    }
}

// ─── Shared icon button ───────────────────────────────────────────────────────

@Composable
private fun TvPlayerBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Button(
        onClick = onBack,
        modifier = modifier.heightIn(min = 46.dp),
        shape = ButtonDefaults.shape(shape),
        scale = ButtonDefaults.scale(focusedScale = 1.0f),
        colors = ButtonDefaults.colors(
            containerColor = TvSurface.copy(alpha = 0.85f),
            contentColor = TvTextPrimary,
            focusedContainerColor = TvSurface,
            focusedContentColor = Color.White,
            pressedContainerColor = TvSurfaceFocused,
            pressedContentColor = Color.White,
        ),
        border = ButtonDefaults.border(
            focusedBorder = TvFocus.ringBorder(shape),
            pressedBorder = TvFocus.ringBorder(shape),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.back),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
fun TvPlayerIconButton(
    iconRes: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 56.dp,
    iconSize: Dp = 28.dp,
    isActive: Boolean = false,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.35f),
        enabled = enabled,
        shape = ButtonDefaults.shape(CircleShape),
        scale = ButtonDefaults.scale(focusedScale = 1.0f),
        colors = ButtonDefaults.colors(
            containerColor = if (isActive) TvPrimary else TvSurface.copy(alpha = 0.85f),
            contentColor = if (isActive) Color.White else TvTextPrimary,
            focusedContainerColor = if (isActive) TvPrimary else TvSurface,
            focusedContentColor = Color.White,
            pressedContainerColor = if (isActive) TvPrimary else TvSurfaceFocused,
            pressedContentColor = Color.White,
        ),
        border = ButtonDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, TvFocusCoral),
                shape = CircleShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(2.dp, TvFocusCoral),
                shape = CircleShape,
            ),
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                TvLoadingIndicator(size = iconSize)
            } else {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    modifier = Modifier.size(iconSize),
                    tint = if (isActive) Color.White else TvTextPrimary,
                )
            }
        }
    }
}

// ─── Channel avatar button ────────────────────────────────────────────────────

@Composable
private fun TvPlayerAvatarButton(
    preset: TvAvatarPreset?,
    fallback: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.size(56.dp),
        shape = ButtonDefaults.shape(CircleShape),
        scale = ButtonDefaults.scale(focusedScale = 1.0f),
        colors = ButtonDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.Transparent,
            pressedContainerColor = Color.Transparent,
        ),
        border = ButtonDefaults.border(
            focusedBorder = Border(BorderStroke(2.dp, TvFocusCoral), shape = CircleShape),
            pressedBorder = Border(BorderStroke(2.dp, TvFocusCoral), shape = CircleShape),
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            TvAvatar(
                preset = preset,
                fallbackText = fallback,
                modifier = Modifier.size(48.dp),
            )
        }
    }
}
