package com.osratube.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.core.extractor.VideoExtractor
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.WatchHistory
import com.osratube.data.local.WatchHistoryDao
import com.osratube.data.manager.TimeLimitManager
import com.osratube.extractor.AppDownloader
import com.osratube.sharedui.resources.*
import com.osratube.sharedui.screens.player.PlayableVideo
import java.awt.Desktop
import java.net.URI
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import uk.co.caprica.vlcj.player.component.CallbackMediaPlayerComponent

@Composable
fun DesktopVideoPlayer(
    video: PlayableVideo,
    profile: ChildProfile?,
    extractor: VideoExtractor,
    watchHistoryDao: WatchHistoryDao,
    timeLimitManager: TimeLimitManager,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit,
    onLimitReached: () -> Unit = onClose
) {
    fun exitPlayer() {
        if (isFullscreen) {
            onToggleFullscreen()
        }
        onClose()
    }

    val vlcStatus = remember { VlcRuntime.status() }
    val factory = vlcStatus.factory
    if (factory == null) {
        PlayerFailure(
            message = stringResource(Res.string.player_vlc_unavailable),
            videoUrl = video.videoUrl,
            onClose = ::exitPlayer
        )
        return
    }

    val renderer = remember { ComposeVideoRenderer() }
    val playerComponent = remember(factory) {
        runCatching {
            CallbackMediaPlayerComponent(
                factory,
                null,
                null,
                true,
                renderer,
                renderer,
                null
            )
        }.getOrNull()
    }
    if (playerComponent == null) {
        PlayerFailure(
            message = stringResource(Res.string.player_vlc_unavailable),
            videoUrl = video.videoUrl,
            onClose = ::exitPlayer
        )
        return
    }

    val player = remember(playerComponent) { playerComponent.mediaPlayer() }
    val frame by renderer.frames.collectAsState()
    var reloadKey by remember { mutableLongStateOf(0L) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var lengthMs by remember { mutableLongStateOf(0L) }
    var isDragging by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(0.8f) }
    val streamErrorText = stringResource(Res.string.player_stream_error)

    fun openExternal() {
        runCatching {
            Desktop.getDesktop().browse(URI(video.videoUrl))
        }
    }

    DisposableEffect(playerComponent) {
        onDispose {
            runCatching { player.controls().stop() }
            playerComponent.release()
        }
    }

    LaunchedEffect(video.videoUrl, reloadKey) {
        isLoading = true
        error = null
        positionMs = 0L
        lengthMs = 0L
        runCatching { player.controls().stop() }
        try {
            val details = withContext(Dispatchers.Default) {
                extractor.fetchVideoDetails(video.videoUrl)
            }
            val muxed = details.videoStreams.filterNot { it.isVideoOnly }
            val preferred = muxed.firstOrNull { it.height == 720 }
                ?: muxed.filter { it.height in 1..720 }.maxByOrNull { it.height }
                ?: muxed.minByOrNull { abs(it.height - 720) }
            val streamUrl = preferred?.url ?: details.hlsUrl
            if (streamUrl.isNullOrBlank()) {
                error = streamErrorText
                isLoading = false
                return@LaunchedEffect
            }
            val started = player.media().play(
                streamUrl,
                ":http-user-agent=${AppDownloader.USER_AGENT}",
                ":http-referrer=https://www.youtube.com/"
            )
            if (!started) {
                error = streamErrorText
                isLoading = false
                return@LaunchedEffect
            }
            player.audio().setVolume((volume * 100).toInt())
            isLoading = false
        } catch (e: Exception) {
            error = e.localizedMessage ?: streamErrorText
            isLoading = false
        }
    }

    LaunchedEffect(player) {
        while (isActive) {
            isPlaying = player.status().isPlaying()
            lengthMs = player.status().length()
            if (!isDragging) {
                positionMs = player.status().time()
            }
            delay(500)
        }
    }

    LaunchedEffect(player, profile?.id) {
        val child = profile ?: return@LaunchedEffect
        var lastTick = System.currentTimeMillis()
        var wasPlaying = false
        while (isActive) {
            delay(5_000)
            val now = System.currentTimeMillis()
            val elapsedSeconds = ((now - lastTick) / 1000).coerceAtLeast(0)
            if (wasPlaying) {
                timeLimitManager.addWatchedSeconds(child.id, elapsedSeconds)
            }
            lastTick = now
            val position = player.status().time()
            if (position > 0) {
                watchHistoryDao.upsert(
                    WatchHistory(
                        videoId = video.videoId,
                        profileId = child.id,
                        title = video.title,
                        channelName = video.channelName,
                        channelUrl = video.channelUrl,
                        thumbnailUrl = video.thumbnailUrl,
                        durationSeconds = video.durationSeconds,
                        lastPositionMs = position,
                        lastWatchedAt = now
                    )
                )
            }
            wasPlaying = player.status().isPlaying()
            if (timeLimitManager.hasReachedLimit(
                    profileId = child.id,
                    limitMinutes = child.dailyLimitMinutes,
                    enabled = child.timeLimitEnabled
                )
            ) {
                runCatching { player.controls().stop() }
                if (isFullscreen) {
                    onToggleFullscreen()
                }
                onLimitReached()
                return@LaunchedEffect
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.9f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    runCatching { player.controls().stop() }
                    exitPlayer()
                }
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_close),
                    contentDescription = stringResource(Res.string.player_close),
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = video.channelName,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            IconButton(onClick = onToggleFullscreen) {
                Icon(
                    painter = painterResource(
                        if (isFullscreen) {
                            Res.drawable.ic_fullscreen_exit
                        } else {
                            Res.drawable.ic_fullscreen
                        }
                    ),
                    contentDescription = stringResource(
                        if (isFullscreen) {
                            Res.string.player_exit_fullscreen
                        } else {
                            Res.string.player_fullscreen
                        }
                    ),
                    tint = Color.White
                )
            }
            TextButton(onClick = ::openExternal) {
                Text(
                    text = stringResource(Res.string.player_open_external),
                    color = Color.White
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> CircularProgressIndicator(color = Color.White)
                error != null -> PlayerErrorContent(
                    message = error.orEmpty(),
                    onRetry = { reloadKey++ },
                    onOpenExternal = ::openExternal
                )
                frame != null -> Image(
                    bitmap = frame!!,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                else -> CircularProgressIndicator(color = Color.White)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.9f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    if (player.status().isPlaying()) {
                        player.controls().pause()
                    } else {
                        player.controls().play()
                    }
                }
            ) {
                Icon(
                    painter = painterResource(
                        if (isPlaying) Res.drawable.ic_pause else Res.drawable.ic_play
                    ),
                    contentDescription = stringResource(
                        if (isPlaying) Res.string.player_pause else Res.string.player_play
                    ),
                    tint = Color.White
                )
            }
            Text(
                text = formatPlayerTime(positionMs),
                color = Color.White,
                fontSize = 11.sp
            )
            Slider(
                value = if (lengthMs > 0) {
                    (positionMs.toFloat() / lengthMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                },
                onValueChange = { fraction ->
                    if (lengthMs > 0) {
                        isDragging = true
                        positionMs = (fraction * lengthMs).toLong()
                    }
                },
                onValueChangeFinished = {
                    if (lengthMs > 0) {
                        runCatching { player.controls().setTime(positionMs) }
                        isDragging = false
                    }
                },
                enabled = lengthMs > 0,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatPlayerTime(lengthMs),
                color = Color.White,
                fontSize = 11.sp
            )
            Text(
                text = stringResource(Res.string.player_volume),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 10.sp
            )
            Slider(
                value = volume,
                onValueChange = {
                    volume = it
                    runCatching { player.audio().setVolume((it * 100).toInt()) }
                },
                modifier = Modifier.width(110.dp)
            )
        }
    }
}

@Composable
private fun PlayerErrorContent(
    message: String,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(24.dp)
    ) {
        Text(
            text = message,
            color = Color.White,
            fontSize = 14.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onRetry) {
                Text(stringResource(Res.string.retry))
            }
            TextButton(onClick = onOpenExternal) {
                Text(
                    text = stringResource(Res.string.player_open_external),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun PlayerFailure(
    message: String,
    videoUrl: String,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            color = Color.White,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    runCatching { Desktop.getDesktop().browse(URI(videoUrl)) }
                }
            ) {
                Text(stringResource(Res.string.player_open_external))
            }
            TextButton(onClick = onClose) {
                Text(
                    text = stringResource(Res.string.player_close),
                    color = Color.White
                )
            }
        }
    }
}

private fun formatPlayerTime(valueMs: Long): String {
    val totalSeconds = (valueMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    } else {
        "$minutes:${seconds.toString().padStart(2, '0')}"
    }
}
