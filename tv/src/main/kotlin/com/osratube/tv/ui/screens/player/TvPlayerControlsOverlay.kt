package com.osratube.tv.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.osratube.tv.ui.components.TvFocusCard
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurface
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

enum class TvRepeatMode { Off, One }

/**
 * Full-screen controls overlay with:
 * - Top: title / channel
 * - Center: LTR progress bar
 * - Bottom: [Start: like, repeat, (quality if not child), settings] [Center: prev, play/pause, next] [End: channel avatar, description]
 * - Peeking suggestions row below
 */
@Composable
fun TvPlayerControlsOverlay(
    visible: Boolean,
    title: String,
    channelName: String,
    channelAvatarPreset: TvAvatarPreset?,
    isPlaying: Boolean,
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
    isSuggestionsExpanded: Boolean,
    playPauseFocusRequester: FocusRequester,
    onPlayPause: () -> Unit,
    onSeekRelative: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDescription: () -> Unit,
    onOpenChannel: () -> Unit,
    onSuggestionClick: (TvVideoItem) -> Unit,
    onSuggestionsExpanded: (Boolean) -> Unit,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val suggestionsListState = rememberLazyListState()
    val firstSuggestionFocus = remember { FocusRequester() }

    // When suggestions expand, focus the first card
    LaunchedEffect(isSuggestionsExpanded) {
        if (isSuggestionsExpanded && suggestions.isNotEmpty()) {
            runCatching { firstSuggestionFocus.requestFocus() }
        }
    }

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
            // ── Top: title + channel ───────────────────────────────────────
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(0.8f),
            ) {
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

            // ── Bottom: progress + buttons + suggestions (below) ───────────
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                // ── Progress bar (forced LTR) ──────────────────────────────
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val currentText = formatDuration(currentPositionMs / 1000L).ifBlank { "0:00" }
                        val totalText = formatDuration(durationMs / 1000L).ifBlank { "0:00" }
                        Text(currentText, style = MaterialTheme.typography.labelLarge, color = TvTextPrimary)
                        val progress = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                        val buffered = if (durationMs > 0) (bufferedPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                        Box(
                            Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(TvBorder),
                        ) {
                            Box(Modifier.fillMaxWidth(buffered).height(6.dp).background(Color.White.copy(0.3f)))
                            Box(Modifier.fillMaxWidth(progress).height(6.dp).background(TvPrimary))
                        }
                        Text(totalText, style = MaterialTheme.typography.labelLarge, color = TvTextSecondary)
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── Main control row ──────────────────────────────────────
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown && suggestions.isNotEmpty()) {
                                if (!isSuggestionsExpanded) {
                                    onSuggestionsExpanded(true)
                                    true
                                } else false
                            } else false
                        },
                ) {
                    // START (LTR): quality, repeat, settings
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterStart),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TvPlayerIconButton(
                                iconRes = R.drawable.ic_quality,
                                contentDescription = stringResource(R.string.player_quality),
                                onClick = { onUserInteraction(); onOpenQuality() },
                            )
                            TvPlayerIconButton(
                                iconRes = R.drawable.ic_loop,
                                contentDescription = stringResource(R.string.player_repeat),
                                isActive = repeatMode == TvRepeatMode.One,
                                onClick = { onUserInteraction(); onToggleRepeat() },
                            )
                            TvPlayerIconButton(
                                iconRes = R.drawable.ic_settings,
                                contentDescription = stringResource(R.string.player_settings),
                                isActive = hasSleepTimer,
                                onClick = { onUserInteraction(); onOpenSettings() },
                            )
                        }
                    }

                    // CENTER (LTR): prev, play/pause, next
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (hasPrevious) {
                                TvPlayerIconButton(
                                    iconRes = R.drawable.ic_skip_previous,
                                    contentDescription = "Previous",
                                    onClick = { onUserInteraction(); onPrevious() },
                                )
                            }
                            TvPlayerIconButton(
                                iconRes = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                size = 72.dp,
                                iconSize = 36.dp,
                                modifier = Modifier.focusRequester(playPauseFocusRequester),
                                onClick = { onUserInteraction(); onPlayPause() },
                            )
                            if (hasNext) {
                                TvPlayerIconButton(
                                    iconRes = R.drawable.ic_skip_next,
                                    contentDescription = "Next",
                                    onClick = { onUserInteraction(); onNext() },
                                )
                            }
                        }
                    }

                    // END: like, channel avatar, description
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Like button (moved next to channel button)
                        TvPlayerIconButton(
                            iconRes = if (isLiked) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                            contentDescription = stringResource(R.string.player_like),
                            isActive = isLiked,
                            onClick = { onUserInteraction(); onToggleLike() },
                        )
                        // Channel avatar button
                        TvPlayerAvatarButton(
                            preset = channelAvatarPreset,
                            fallback = channelName.take(1),
                            onClick = { onUserInteraction(); onOpenChannel() },
                        )
                        // Description
                        TvPlayerIconButton(
                            iconRes = R.drawable.ic_info,
                            contentDescription = stringResource(R.string.player_description),
                            onClick = { onUserInteraction(); onOpenDescription() },
                        )
                    }
                }

                // ── Suggestions section (below the video controls) ─────────
                AnimatedVisibility(
                    visible = suggestions.isNotEmpty() && isSuggestionsExpanded,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    Column(modifier = Modifier.padding(top = 16.dp)) {
                        Text(
                            text = stringResource(R.string.player_suggestions),
                            style = MaterialTheme.typography.titleMedium,
                            color = TvTextSecondary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        LazyRow(
                            state = suggestionsListState,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        when (event.key) {
                                            Key.DirectionUp -> {
                                                onSuggestionsExpanded(false)
                                                runCatching { playPauseFocusRequester.requestFocus() }
                                                true
                                            }
                                            Key.Back -> {
                                                onSuggestionsExpanded(false)
                                                runCatching { playPauseFocusRequester.requestFocus() }
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                },
                        ) {
                            itemsIndexed(suggestions, key = { _, v -> v.videoId }) { index, suggVideo ->
                                TvFocusCard(
                                    title = suggVideo.title,
                                    subtitle = suggVideo.channelName,
                                    onClick = {
                                        onUserInteraction()
                                        onSuggestionClick(suggVideo)
                                    },
                                    imageUrl = suggVideo.displayThumbnailUrl,
                                    durationSeconds = suggVideo.durationSeconds,
                                    modifier = if (index == 0) Modifier.focusRequester(firstSuggestionFocus)
                                               else Modifier,
                                )
                            }
                        }
                    }
                }

                // Down-arrow hint when suggestions are present and collapsed
                if (suggestions.isNotEmpty() && !isSuggestionsExpanded) {
                    Spacer(Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "▾  ${stringResource(R.string.player_suggestions)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TvTextSecondary.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}

// ─── Shared icon button ───────────────────────────────────────────────────────

@Composable
fun TvPlayerIconButton(
    iconRes: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    iconSize: Dp = 28.dp,
    isActive: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier.size(size),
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
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                tint = if (isActive) Color.White else TvTextPrimary,
            )
        }
    }
}

// ─── Channel avatar button ────────────────────────────────────────────────────

@Composable
private fun TvPlayerAvatarButton(
    preset: TvAvatarPreset?,
    fallback: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(56.dp),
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
