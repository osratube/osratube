package com.osratube.ui.screens.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.cast.MediaRouteButton
import androidx.media3.common.util.UnstableApi
import com.osratube.R
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.CoralAccent
import com.osratube.ui.theme.TextWhite
import java.util.Locale

private val ControlBackground = Color.Black.copy(alpha = 0.45f)
private val ControlBorder = Color.White.copy(alpha = 0.12f)

enum class PhoneRepeatMode { Off, One, Next }

@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
internal fun PlayerControlsOverlay(
    isFullscreen: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    isBuffering: Boolean,
    isEnded: Boolean,
    isCasting: Boolean,
    isCastAllowed: Boolean,
    castMediaAvailable: Boolean = true,
    currentPositionMs: Long,
    durationMs: Long,
    videoTitle: String,
    onTitleClick: () -> Unit,
    hasPlaylist: Boolean,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onBack: () -> Unit,
    qualityLabel: String?,
    onQuality: () -> Unit,
    repeatMode: PhoneRepeatMode,
    onToggleRepeat: () -> Unit,
    onSettings: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onSeekTo: (Float) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val horizontalPadding = if (isFullscreen) 24.dp else 8.dp
    val verticalPadding = if (isFullscreen) 16.dp else 5.dp
    val topButtonSize = if (isFullscreen) 44.dp else 36.dp
    val topIconSize = if (isFullscreen) 22.dp else 18.dp
    val sideButtonSize = if (isFullscreen) 54.dp else 40.dp
    val sideIconSize = if (isFullscreen) 28.dp else 21.dp
    val playButtonSize = if (isFullscreen) 78.dp else 54.dp
    val playIconSize = if (isFullscreen) 38.dp else 27.dp
    val playlistButtonSize = if (isFullscreen) 46.dp else 36.dp
    val centerSpacing = if (isFullscreen) 20.dp else 8.dp
    val timeFontSize = if (isFullscreen) 13.sp else 10.sp
    val fullscreenButtonSize = if (isFullscreen) 44.dp else 28.dp
    val fullscreenIconSize = if (isFullscreen) 26.dp else 18.dp
    val sliderHeight = if (isFullscreen) 40.dp else 28.dp
    val insetsModifier = if (isFullscreen) {
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
    } else {
        Modifier
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.22f to Color.Transparent,
                        0.70f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.72f)
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(insetsModifier)
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding)
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerCircleButton(
                        iconRes = R.drawable.ic_arrow_back,
                        contentDescription = stringResource(id = R.string.back),
                        size = topButtonSize,
                        iconSize = topIconSize,
                        onClick = onBack
                    )

                    if (isFullscreen) {
                        Text(
                            text = videoTitle,
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onTitleClick)
                                .padding(horizontal = 12.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (isCastAllowed && (isCasting || castMediaAvailable)) {
                        PlayerCastButton(
                            isCasting = isCasting,
                            size = topButtonSize,
                            modifier = Modifier
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    PlayerQualityButton(
                        qualityLabel = qualityLabel,
                        contentDescription = stringResource(id = R.string.quality_title),
                        size = topButtonSize,
                        iconSize = topIconSize,
                        enabled = !isCasting,
                        onClick = onQuality
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    PlayerCircleButton(
                        iconRes = if (repeatMode == PhoneRepeatMode.Next) {
                            R.drawable.ic_skip_next
                        } else {
                            R.drawable.ic_loop
                        },
                        contentDescription = when (repeatMode) {
                            PhoneRepeatMode.Off -> stringResource(id = R.string.player_repeat_off)
                            PhoneRepeatMode.One -> stringResource(id = R.string.player_repeat_on)
                            PhoneRepeatMode.Next -> stringResource(id = R.string.player_repeat_next)
                        },
                        size = topButtonSize,
                        iconSize = topIconSize,
                        isActive = repeatMode != PhoneRepeatMode.Off,
                        enabled = !isCasting,
                        onClick = onToggleRepeat
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    PlayerCircleButton(
                        iconRes = R.drawable.ic_settings,
                        contentDescription = stringResource(id = R.string.player_settings_title),
                        size = topButtonSize,
                        iconSize = topIconSize,
                        onClick = onSettings
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasPlaylist) {
                        PlaylistSkipButton(
                            iconRes = R.drawable.ic_skip_previous,
                            contentDescription = stringResource(id = R.string.previous_video),
                            enabled = canGoPrevious,
                            size = playlistButtonSize,
                            backgroundColor = ControlBackground,
                            onClick = onPrevious
                        )
                        Spacer(modifier = Modifier.width(centerSpacing))
                    }

                    PlayerCircleButton(
                        iconRes = R.drawable.ic_replay_10,
                        contentDescription = stringResource(id = R.string.rewind_10),
                        size = sideButtonSize,
                        iconSize = sideIconSize,
                        onClick = onSeekBackward
                    )

                    Spacer(modifier = Modifier.width(centerSpacing))

                    PlayerPlayPauseButton(
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        isBuffering = isBuffering,
                        isEnded = isEnded,
                        size = playButtonSize,
                        iconSize = playIconSize,
                        onClick = onTogglePlayback
                    )

                    Spacer(modifier = Modifier.width(centerSpacing))

                    PlayerCircleButton(
                        iconRes = R.drawable.ic_forward_10,
                        contentDescription = stringResource(id = R.string.forward_10),
                        size = sideButtonSize,
                        iconSize = sideIconSize,
                        onClick = onSeekForward
                    )

                    if (hasPlaylist) {
                        Spacer(modifier = Modifier.width(centerSpacing))
                        PlaylistSkipButton(
                            iconRes = R.drawable.ic_skip_next,
                            contentDescription = stringResource(id = R.string.next_video),
                            enabled = canGoNext,
                            size = playlistButtonSize,
                            backgroundColor = ControlBackground,
                            onClick = onNext
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatPlayerTime(currentPositionMs),
                            color = TextWhite.copy(alpha = 0.92f),
                            fontSize = timeFontSize,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        Text(
                            text = formatPlayerTime(durationMs),
                            color = TextWhite.copy(alpha = 0.92f),
                            fontSize = timeFontSize,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Box(
                            modifier = Modifier
                                .size(fullscreenButtonSize)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleFullscreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isFullscreen) {
                                        R.drawable.ic_fullscreen_exit
                                    } else {
                                        R.drawable.ic_fullscreen
                                    }
                                ),
                                contentDescription = stringResource(id = R.string.fullscreen),
                                tint = TextWhite,
                                modifier = Modifier.size(fullscreenIconSize)
                            )
                        }
                    }

                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        Slider(
                            value = if (durationMs > 0) {
                                (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            },
                            onValueChange = onSeekTo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sliderHeight),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = CoralAccent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            thumb = {
                                Box(
                                    modifier = Modifier
                                        .size(if (isFullscreen) 14.dp else 12.dp)
                                        .background(Color.White, CircleShape)
                                )
                            },
                            track = { sliderState ->
                                PlayerProgressTrack(value = sliderState.value)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PlayerCastButton(
    isCasting: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isCasting) CoralAccent.copy(alpha = 0.9f) else ControlBackground)
            .border(
                width = 1.dp,
                color = if (isCasting) Color.White.copy(alpha = 0.45f) else ControlBorder,
                shape = CircleShape
            )
    ) {
        CompositionLocalProvider(
            LocalContentColor provides TextWhite,
            LocalMinimumInteractiveComponentSize provides 0.dp
        ) {
            MediaRouteButton(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PlayerQualityButton(
    qualityLabel: String?,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val label = qualityLabel
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let(::compactQualityLabel)
        ?.takeIf { compact -> compact.any { it.isDigit() } }
    Box(
        modifier = Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(ControlBackground)
            .border(width = 1.dp, color = ControlBorder, shape = CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (label == null) {
            Icon(
                painter = painterResource(id = R.drawable.ic_quality),
                contentDescription = contentDescription,
                tint = TextWhite,
                modifier = Modifier.size(iconSize)
            )
        } else {
            Text(
                text = label,
                color = TextWhite,
                fontSize = if (size.value >= 44f) 10.sp else 8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun compactQualityLabel(label: String): String {
    val base = label.substringBefore(' ')
    val pIndex = base.indexOf('p')
    if (pIndex <= 0 || pIndex == base.lastIndex) return base
    return if (base.substring(pIndex + 1).all { it.isDigit() }) {
        base.substring(0, pIndex + 1)
    } else {
        base
    }
}

@Composable
private fun PlayerCircleButton(
    iconRes: Int,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    isActive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(if (isActive) CoralAccent.copy(alpha = 0.9f) else ControlBackground)
            .border(
                width = 1.dp,
                color = if (isActive) Color.White.copy(alpha = 0.45f) else ControlBorder,
                shape = CircleShape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = TextWhite,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun PlayerPlayPauseButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    isBuffering: Boolean,
    isEnded: Boolean,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = CoralAccent.copy(alpha = 0.45f),
                spotColor = CoralAccent.copy(alpha = 0.45f)
            )
            .clip(CircleShape)
            .background(BgWhite)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
            isEnded -> {
                Icon(
                    painter = painterResource(id = R.drawable.ic_replay),
                    contentDescription = stringResource(id = R.string.replay),
                    tint = CoralAccent,
                    modifier = Modifier.size(iconSize)
                )
            }

            isLoading || isBuffering -> {
                CircularProgressIndicator(
                    color = CoralAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(iconSize * 0.85f)
                )
            }

            else -> {
                Icon(
                    painter = painterResource(
                        id = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                    ),
                    contentDescription = stringResource(
                        id = if (isPlaying) R.string.pause else R.string.play
                    ),
                    tint = CoralAccent,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@Composable
private fun PlayerProgressTrack(value: Float) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
    ) {
        val y = size.height / 2f
        val progress = value.coerceIn(0f, 1f)

        drawLine(
            color = Color.White.copy(alpha = 0.3f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = size.height,
            cap = StrokeCap.Round
        )
        drawLine(
            color = CoralAccent,
            start = Offset(0f, y),
            end = Offset(size.width * progress, y),
            strokeWidth = size.height,
            cap = StrokeCap.Round
        )
    }
}

private fun formatPlayerTime(positionMs: Long): String {
    val totalSeconds = positionMs.coerceAtLeast(0L) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
