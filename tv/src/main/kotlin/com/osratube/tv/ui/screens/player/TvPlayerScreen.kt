package com.osratube.tv.ui.screens.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.core.extractor.PageToken
import com.osratube.core.extractor.VideoDetails
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.PlayerAudioTrack
import com.osratube.core.model.PlayerCaptionTrack
import com.osratube.core.model.QualityTrack
import com.osratube.core.player.PlaybackQualityPolicy
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.WatchHistory
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.tv.R
import com.osratube.tv.TvServices
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.formatDuration
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.player.TvNetworkSpeedEstimator
import com.osratube.tv.player.TvPlayerDiagnostics
import com.osratube.tv.player.TvStreamHelper
import com.osratube.tv.player.createTvPlayerLoadControl
import com.osratube.tv.ui.components.TvLoadingView
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun extractVideoId(url: String): String {
    return when {
        url.contains("v=") -> url.substringAfter("v=").substringBefore("&")
        url.contains("youtu.be/") -> url.substringAfter("youtu.be/").substringBefore("?")
        url.contains("/shorts/") -> url.substringAfter("/shorts/").substringBefore("?")
        else -> url
    }
}

private fun streamDataSourceFactory(url: String): DefaultHttpDataSource.Factory {
    return DefaultHttpDataSource.Factory()
        .setUserAgent(TvStreamHelper.userAgentForStream(url))
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(15_000)
}

private fun buildProgressiveMediaSource(videoUrl: String, audioUrl: String?): MediaSource {
    val videoSource = ProgressiveMediaSource.Factory(streamDataSourceFactory(videoUrl))
        .createMediaSource(MediaItem.fromUri(Uri.parse(videoUrl)))
    return if (audioUrl != null) {
        val audioSource = ProgressiveMediaSource.Factory(streamDataSourceFactory(audioUrl))
            .createMediaSource(MediaItem.fromUri(Uri.parse(audioUrl)))
        MergingMediaSource(videoSource, audioSource)
    } else {
        videoSource
    }
}

private fun buildHlsMediaSource(hlsUrl: String, userAgent: String): MediaSource? {
    return runCatching {
        val factory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
        DefaultMediaSourceFactory(factory).createMediaSource(
            MediaItem.Builder()
                .setUri(Uri.parse(hlsUrl))
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build()
        )
    }.getOrNull()
}

// ─── Which dialog / panel is open ────────────────────────────────────────────

private enum class TvActiveDialog { None, Settings, Description, Quality }

@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(
    video: TvVideoItem,
    profile: ChildProfile,
    services: TvServices,
    onBack: () -> Unit,
    onOpenChannel: (TvVideoItem) -> Unit = {},
    modifier: Modifier = Modifier,
    playlist: List<TvVideoItem> = emptyList(),
    playlistIndex: Int = 0,
    onVideoChange: (TvVideoItem, List<TvVideoItem>, Int) -> Unit = { _, _, _ -> },
    isParentMode: Boolean = false,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val videoId = remember(video.videoUrl) { extractVideoId(video.videoUrl) }
    val currentVideoId by rememberUpdatedState(videoId)
    val currentVideoUrl by rememberUpdatedState(video.videoUrl)
    val videoLibraryDao = remember(services) { services.database.videoLibraryDao() }
    val channelRepository = remember(services) {
        ChannelScreenRepository(
            channelDao = services.channelDao,
            videoLibraryDao = videoLibraryDao,
            extractor = NewPipeVideoExtractor,
        )
    }
    val defaultQualitySetting = remember(services) {
        services.settingsStore.getString("default_quality", "720") ?: "720"
    }
    val qualityCapHeight = remember(defaultQualitySetting) {
        PlaybackQualityPolicy.parseCapHeight(defaultQualitySetting)
    }
    val networkEstimateKbps = remember(video.videoUrl) {
        TvNetworkSpeedEstimator.estimateDownstreamKbps(context)
    }
    val diagnostics = remember(context) { TvPlayerDiagnostics(context, "tv") }

    // ── ExoPlayer ─────────────────────────────────────────────────────────────
    val exoPlayer = remember(context, qualityCapHeight) {
        ExoPlayer.Builder(context)
            .setLoadControl(createTvPlayerLoadControl())
            .build()
            .apply {
                if (qualityCapHeight != null) {
                    trackSelectionParameters = trackSelectionParameters.buildUpon()
                        .setMaxVideoSize(Int.MAX_VALUE, qualityCapHeight)
                        .build()
                }
                addAnalyticsListener(diagnostics.analyticsListener)
            }
    }

    // ── Playback state ────────────────────────────────────────────────────────
    var isLoadingDetails by remember { mutableStateOf(true) }
    var details by remember { mutableStateOf<VideoDetails?>(null) }
    var captionTracks by remember { mutableStateOf<List<PlayerCaptionTrack>>(emptyList()) }
    var selectedCaptionTrack by remember { mutableStateOf<PlayerCaptionTrack?>(null) }
    var audioTracks by remember { mutableStateOf<List<PlayerAudioTrack>>(emptyList()) }
    var selectedAudioTrack by remember { mutableStateOf<PlayerAudioTrack?>(null) }
    var qualityTracks by remember { mutableStateOf<List<QualityTrack>>(emptyList()) }
    var selectedQuality by remember { mutableStateOf<QualityTrack?>(null) }
    var usingHls by remember { mutableStateOf(false) }
    var extractionPath by remember { mutableStateOf("UNKNOWN") }

    var isPlaying by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableStateOf(1.0f) }
    var repeatMode by remember { mutableStateOf(TvRepeatMode.Off) }

    // ── Sleep timer ───────────────────────────────────────────────────────────
    var sleepTimerMinutes by remember { mutableStateOf<Int?>(null) }
    var sleepTimerEndMs by remember { mutableLongStateOf(0L) }
    var sleepTimerRemainingMs by remember { mutableLongStateOf(0L) }

    // ── Suggestions ───────────────────────────────────────────────────────────
    var suggestions by remember { mutableStateOf<List<TvVideoItem>>(emptyList()) }
    var suggestionsHeader by remember { mutableStateOf<ChannelHeaderUi?>(null) }
    var suggestionsPageToken by remember { mutableStateOf<PageToken?>(null) }
    var isLoadingMoreSuggestions by remember { mutableStateOf(false) }


    // ── Favorite state (reactive from DB) ─────────────────────────────────────
    val favoriteCount by videoLibraryDao
        .observeFavoriteCount(videoId, profile.id)
        .collectAsState(initial = 0)
    val isLiked = favoriteCount > 0

    // ── UI control state ──────────────────────────────────────────────────────
    var controlsVisible by remember { mutableStateOf(true) }
    var userActivityTick by remember { mutableIntStateOf(0) }
    var activeDialog by remember { mutableStateOf(TvActiveDialog.None) }
    var timeLimitReached by remember { mutableStateOf(false) }
    var sponsorNotice by remember { mutableStateOf(false) }
    var seekNoticeText by remember { mutableStateOf<String?>(null) }

    // Focus requesters
    val playPauseFocusRequester  = remember { FocusRequester() }
    val progressBarFocusRequester = remember { FocusRequester() }
    val rootFocusRequester       = remember { FocusRequester() }

    // Suggestions panel — open state + which button to return focus to on close
    var isSuggestionsPanelOpen by remember { mutableStateOf(false) }
    var panelReturnFocus by remember { mutableStateOf(playPauseFocusRequester) }

    // ── Screen-on lifecycle ────────────────────────────────────────────────────
    DisposableEffect(exoPlayer) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    when (repeatMode) {
                        TvRepeatMode.One -> {
                            exoPlayer.seekTo(0L)
                            exoPlayer.play()
                        }
                        TvRepeatMode.Off -> {
                            if (playlistIndex + 1 < playlist.size) {
                                val nextIndex = playlistIndex + 1
                                onVideoChange(playlist[nextIndex], playlist, nextIndex)
                            }
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (usingHls) {
                    val track = selectedQuality
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val wasPlaying = exoPlayer.playWhenReady
                    usingHls = false
                    if (track != null) {
                        val audioUrl = if (track.isVideoOnly && audioTracks.isNotEmpty()) {
                            audioTracks.first().url
                        } else null
                        extractionPath = NewPipeVideoExtractor.extractionPathFor(currentVideoUrl)
                            ?: extractionPath
                        diagnostics.start(
                            videoId = currentVideoId,
                            quality = track.label,
                            client = TvPlayerDiagnostics.clientParam(track.videoUrl) ?: "unknown",
                            extractionPath = extractionPath,
                            isHls = false,
                            networkKbps = null,
                            seekMs = pos
                        )
                        exoPlayer.setMediaSource(buildProgressiveMediaSource(track.videoUrl, audioUrl))
                        exoPlayer.prepare()
                        exoPlayer.seekTo(pos)
                        exoPlayer.playWhenReady = wasPlaying
                    }
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            diagnostics.finish()
            exoPlayer.removeListener(listener)
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            exoPlayer.release()
        }
    }

    // ── Fetch details & setup MediaSource ──────────────────────────────────────
    LaunchedEffect(video.videoUrl) {
        isLoadingDetails = true
        selectedCaptionTrack = null
        selectedAudioTrack = null
        usingHls = false
        extractionPath = "UNKNOWN"
        suggestions = emptyList()
        suggestionsHeader = null
        suggestionsPageToken = null
        isLoadingMoreSuggestions = false

        val fetchedDetails = withContext(Dispatchers.IO) {
            runCatching { NewPipeVideoExtractor.fetchVideoDetails(video.videoUrl) }.getOrNull()
        }
        details = fetchedDetails
        isLoadingDetails = false

        if (fetchedDetails != null) {
            val tracks = PlaybackQualityPolicy.filterByCap(
                TvStreamHelper.buildQualityTracks(context, fetchedDetails),
                qualityCapHeight
            )
            qualityTracks = tracks
            val chosenQuality = TvStreamHelper.selectDefaultQualityTrack(
                tracks = tracks,
                preference = defaultQualitySetting,
                networkEstimateKbps = networkEstimateKbps
            )
            selectedQuality = chosenQuality
            audioTracks = TvStreamHelper.buildAudioTracks(fetchedDetails.audioStreams)
            selectedAudioTrack = audioTracks.firstOrNull()
            captionTracks = TvStreamHelper.buildCaptionTracks(fetchedDetails.captions)
            extractionPath = NewPipeVideoExtractor.extractionPathFor(video.videoUrl) ?: "UNKNOWN"

            val hlsUrl = fetchedDetails.hlsUrl?.takeIf { it.isNotBlank() }
            val hlsSource = hlsUrl?.let {
                buildHlsMediaSource(
                    hlsUrl = it,
                    userAgent = TvStreamHelper.userAgentForStream(chosenQuality?.videoUrl ?: it)
                )
            }
            val mediaSource: MediaSource? = if (hlsSource != null) {
                usingHls = true
                hlsSource
            } else {
                usingHls = false
                val streamUrl = chosenQuality?.videoUrl
                    ?: fetchedDetails.videoStreams.firstOrNull()?.url
                if (!streamUrl.isNullOrBlank()) {
                    val audioUrl = if (chosenQuality?.isVideoOnly == true && audioTracks.isNotEmpty()) {
                        audioTracks.first().url
                    } else null
                    buildProgressiveMediaSource(streamUrl, audioUrl)
                } else null
            }

            if (mediaSource != null) {
                diagnostics.start(
                    videoId = videoId,
                    quality = chosenQuality?.label ?: "auto",
                    client = TvPlayerDiagnostics.clientParam(chosenQuality?.videoUrl ?: hlsUrl) ?: "HLS",
                    extractionPath = extractionPath,
                    isHls = usingHls,
                    networkKbps = networkEstimateKbps,
                    seekMs = 0L
                )
                exoPlayer.setMediaSource(mediaSource)
                exoPlayer.prepare()

                val savedHistory = withContext(Dispatchers.IO) {
                    services.database.watchHistoryDao().getEntry(profile.id, videoId)
                }
                if (savedHistory != null && savedHistory.lastPositionMs > 5_000L) {
                    exoPlayer.seekTo(savedHistory.lastPositionMs)
                }
                exoPlayer.play()
            }

            // Load suggestions:
            // 1. Initial cached suggestions from local DB (instant)
            val channelDao = services.database.channelDao()
            val cachedSuggestions = withContext(Dispatchers.IO) {
                runCatching<List<TvVideoItem>> {
                    videoLibraryDao.getVideos(video.channelKey)
                        .filter { cv ->
                            cv.videoId != videoId &&
                                channelDao.isVideoBlocked(profile.id, cv.videoId) == 0
                        }
                        .map { cv -> cv.toTvVideo(video.channelAvatarUrl) }
                }.getOrElse { emptyList() }
            }
            if (cachedSuggestions.isNotEmpty()) {
                suggestions = cachedSuggestions
            }

            // 2. Fetch fresh channel page and pagination token from repository
            val target = ChannelTarget(
                channelUrl = video.channelKey.ifBlank { video.channelUrl },
                channelName = video.channelName,
                avatarUrl = video.channelAvatarUrl,
            )
            withContext(Dispatchers.IO) {
                runCatching {
                    val initialResult = channelRepository.fetchInitial(target = target, includePlaylists = false)
                    suggestionsHeader = initialResult.header
                    suggestionsPageToken = initialResult.source
                    val freshVideos = initialResult.videos
                        .filter { cv ->
                            cv.videoId != videoId &&
                                channelDao.isVideoBlocked(profile.id, cv.videoId) == 0
                        }
                        .map { cv -> cv.toTvVideo(initialResult.header) }
                    if (freshVideos.isNotEmpty()) {
                        suggestions = (suggestions + freshVideos).distinctBy { it.videoId }
                    }
                }
            }
        }
    }

    // ── Sleep timer countdown ─────────────────────────────────────────────────
    LaunchedEffect(sleepTimerMinutes) {
        if (sleepTimerMinutes != null) {
            sleepTimerEndMs = System.currentTimeMillis() + sleepTimerMinutes!! * 60_000L
        } else {
            sleepTimerEndMs = 0L
            sleepTimerRemainingMs = 0L
        }
    }

    // ── Playback loop ──────────────────────────────────────────────────────────
    LaunchedEffect(exoPlayer, videoId) {
        var lastHistoryWrite = 0L
        val sponsorSegments = withContext(Dispatchers.IO) {
            services.sponsorBlockManager.getSponsorSegments(videoId)
        }

        while (isActive) {
            val currentPos = exoPlayer.currentPosition
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            currentPositionMs = currentPos
            durationMs = dur
            bufferedPositionMs = exoPlayer.bufferedPosition

            if (exoPlayer.isPlaying) {
                if (!isParentMode) {
                    services.timeLimitManager.addWatchedSeconds(profile.id, 1L)

                    if (services.timeLimitManager.hasReachedLimit(
                            profile.id,
                            profile.dailyLimitMinutes,
                            profile.timeLimitEnabled,
                        )
                    ) {
                        timeLimitReached = true
                        exoPlayer.pause()
                    }
                }

                // SponsorBlock
                if (services.sponsorBlockManager.isEnabled && sponsorSegments.isNotEmpty()) {
                    val segment = sponsorSegments.firstOrNull { (start, end) -> currentPos in start..end }
                    if (segment != null) {
                        exoPlayer.seekTo(segment.second + 100)
                        sponsorNotice = true
                    }
                }

                // History persist every 5 s
                val now = System.currentTimeMillis()
                if (!isParentMode && now - lastHistoryWrite >= 5_000L && currentPos > 0L) {
                    lastHistoryWrite = now
                    val history = WatchHistory(
                        videoId = videoId,
                        profileId = profile.id,
                        title = video.title,
                        channelName = video.channelName,
                        channelUrl = video.channelKey,
                        thumbnailUrl = video.thumbnailUrl,
                        durationSeconds = if (dur > 0L) dur / 1000L else video.durationSeconds,
                        lastPositionMs = currentPos,
                        lastWatchedAt = now,
                    )
                    withContext(Dispatchers.IO) {
                        services.database.watchHistoryDao().upsert(history)
                    }
                }

                // Sleep timer
                if (sleepTimerEndMs > 0L) {
                    val remaining = sleepTimerEndMs - now
                    sleepTimerRemainingMs = remaining.coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        exoPlayer.pause()
                        sleepTimerMinutes = null
                        sleepTimerEndMs = 0L
                        sleepTimerRemainingMs = 0L
                    }
                }
            }

            delay(1_000L)
        }
    }

    // ── Auto-hide controls ─────────────────────────────────────────────────────
    LaunchedEffect(controlsVisible, userActivityTick, isPlaying, activeDialog, isSuggestionsPanelOpen) {
        if (controlsVisible && isPlaying && activeDialog == TvActiveDialog.None && !isSuggestionsPanelOpen) {
            delay(3_000L)
            controlsVisible = false
        }
    }

    // ── Auto-clear notices ────────────────────────────────────────────────────
    LaunchedEffect(sponsorNotice) {
        if (sponsorNotice) { delay(2_500L); sponsorNotice = false }
    }
    LaunchedEffect(seekNoticeText) {
        if (seekNoticeText != null) { delay(2_000L); seekNoticeText = null }
    }

    // ── Focus management ──────────────────────────────────────────────────────
    // Return focus to play-pause when controls become visible or dialog closes
    LaunchedEffect(controlsVisible, activeDialog) {
        withFrameNanos { }
        if (!controlsVisible) {
            runCatching { rootFocusRequester.requestFocus() }
        } else if (activeDialog == TvActiveDialog.None) {
            runCatching { playPauseFocusRequester.requestFocus() }
        }
    }

    // ── Back handling ─────────────────────────────────────────────────────────
    BackHandler {
        when {
            activeDialog == TvActiveDialog.Description -> activeDialog = TvActiveDialog.None
            activeDialog != TvActiveDialog.None -> activeDialog = TvActiveDialog.None
            isSuggestionsPanelOpen -> {
                isSuggestionsPanelOpen = false
                scope.launch { withFrameNanos { }; runCatching { panelReturnFocus.requestFocus() } }
            }
            controlsVisible -> controlsVisible = false
            else -> onBack()
        }
    }

    if (timeLimitReached) {
        TvTimeOverScreen(onExit = onBack)
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                userActivityTick++

                when (event.key) {
                    Key.Back -> {
                        when {
                            activeDialog == TvActiveDialog.Description -> {
                                activeDialog = TvActiveDialog.None; true
                            }
                            activeDialog != TvActiveDialog.None -> {
                                activeDialog = TvActiveDialog.None
                                scope.launch {
                                    withFrameNanos { }
                                    runCatching { playPauseFocusRequester.requestFocus() }
                                }
                                true
                            }
                            isSuggestionsPanelOpen -> {
                                isSuggestionsPanelOpen = false
                                scope.launch {
                                    withFrameNanos { }
                                    runCatching { panelReturnFocus.requestFocus() }
                                }
                                true
                            }
                            controlsVisible -> { controlsVisible = false; true }
                            else -> { onBack(); true }
                        }
                    }

                    Key.DirectionCenter, Key.Enter, Key.MediaPlayPause -> {
                        if (!controlsVisible) {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            seekNoticeText = if (exoPlayer.isPlaying) "▶" else "⏸"
                            true
                        } else false
                    }

                    Key.DirectionLeft -> {
                        if (!controlsVisible) {
                            val newPos = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(newPos)
                            seekNoticeText = "−10s (${formatDuration(newPos / 1000L)})"
                            true
                        } else false
                    }

                    Key.DirectionRight -> {
                        if (!controlsVisible) {
                            val newPos = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)
                            exoPlayer.seekTo(newPos)
                            seekNoticeText = "+10s (${formatDuration(newPos / 1000L)})"
                            true
                        } else false
                    }

                    Key.DirectionUp, Key.DirectionDown -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            scope.launch {
                                withFrameNanos { }
                                runCatching { playPauseFocusRequester.requestFocus() }
                            }
                            true
                        } else false
                    }

                    else -> false
                }
            },
    ) {
        // ── Video surface ──────────────────────────────────────────────────────
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isLoadingDetails) {
            TvLoadingView(
                message = stringResource(R.string.feed_loading),
                modifier = Modifier.fillMaxSize(),
            )
        }

        // ── Seek / play-pause HUD ──────────────────────────────────────────────
        AnimatedVisibility(
            visible = seekNoticeText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(TvSurfaceRaised.copy(alpha = 0.9f))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = seekNoticeText.orEmpty(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TvTextPrimary,
                )
            }
        }

        // ── SponsorBlock toast ─────────────────────────────────────────────────
        AnimatedVisibility(
            visible = sponsorNotice,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(32.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TvSurfaceRaised.copy(alpha = 0.9f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.sponsor_skipped),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextPrimary,
                )
            }
        }

        // ── Controls overlay ───────────────────────────────────────────────────
        // Hidden while suggestions panel is open (panel slides above everything)
        TvPlayerControlsOverlay(
            visible = controlsVisible && activeDialog == TvActiveDialog.None && !isSuggestionsPanelOpen,
            title = video.title,
            channelName = video.channelName,
            channelAvatarPreset = TvAvatarPresets.fromToken(video.channelAvatarUrl),
            isPlaying = isPlaying,
            isLiked = isLiked,
            isChild = true,
            currentPositionMs = currentPositionMs,
            bufferedPositionMs = bufferedPositionMs,
            durationMs = durationMs,
            repeatMode = repeatMode,
            currentSpeed = playbackSpeed,
            hasCaptions = captionTracks.isNotEmpty(),
            hasSleepTimer = sleepTimerMinutes != null,
            hasPrevious = playlist.isNotEmpty() && playlistIndex > 0,
            hasNext = playlist.isNotEmpty() && playlistIndex + 1 < playlist.size,
            suggestions = suggestions,
            playPauseFocusRequester = playPauseFocusRequester,
            progressBarFocusRequester = progressBarFocusRequester,
            onPlayPause = {
                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
            },
            onSeekRelative = { offsetMs ->
                val newPos = (exoPlayer.currentPosition + offsetMs).coerceIn(0L, durationMs)
                exoPlayer.seekTo(newPos)
            },
            onPrevious = {
                if (playlist.isNotEmpty() && playlistIndex > 0) {
                    val prevIndex = playlistIndex - 1
                    onVideoChange(playlist[prevIndex], playlist, prevIndex)
                }
            },
            onNext = {
                if (playlist.isNotEmpty() && playlistIndex + 1 < playlist.size) {
                    val nextIndex = playlistIndex + 1
                    onVideoChange(playlist[nextIndex], playlist, nextIndex)
                }
            },
            onToggleRepeat = {
                repeatMode = if (repeatMode == TvRepeatMode.Off) TvRepeatMode.One else TvRepeatMode.Off
            },
            onToggleLike = if (isParentMode) null else {
                {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            if (isLiked) {
                                videoLibraryDao.deleteFavorite(videoId, profile.id)
                            } else {
                                videoLibraryDao.upsertFavorite(
                                    FavoriteVideo(
                                        videoId = videoId,
                                        profileId = profile.id,
                                        title = video.title,
                                        channelName = video.channelName,
                                        channelUrl = video.channelUrl,
                                        thumbnailUrl = video.thumbnailUrl,
                                        durationSeconds = video.durationSeconds,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
            onOpenQuality = { activeDialog = TvActiveDialog.Quality },
            onOpenSettings = {
                activeDialog = TvActiveDialog.Settings
            },
            onOpenDescription = { activeDialog = TvActiveDialog.Description },
            onOpenChannel = { onOpenChannel(video) },
            onSuggestionClick = { suggVideo ->
                isSuggestionsPanelOpen = false
                onVideoChange(suggVideo, listOf(suggVideo), 0)
            },
            onOpenSuggestionsPanel = { returnFr ->
                panelReturnFocus = returnFr
                isSuggestionsPanelOpen = true
            },
            onHideControls = {
                controlsVisible = false
            },
            onUserInteraction = { userActivityTick++ },
        )

        // ── Suggestions panel (full-screen, above controls, below time-over) ────
        TvPlayerSuggestionsPanel(
            visible = isSuggestionsPanelOpen,
            suggestions = suggestions,
            returnFocusRequester = panelReturnFocus,
            onClose = {
                isSuggestionsPanelOpen = false
                scope.launch {
                    withFrameNanos { }
                    runCatching { panelReturnFocus.requestFocus() }
                }
            },
            onSuggestionClick = { suggVideo ->
                isSuggestionsPanelOpen = false
                onVideoChange(suggVideo, listOf(suggVideo), 0)
            },
            onLoadMore = {
                val header = suggestionsHeader
                val token = suggestionsPageToken
                if (header != null && token != null && !isLoadingMoreSuggestions) {
                    isLoadingMoreSuggestions = true
                    scope.launch(Dispatchers.IO) {
                        val moreResult = runCatching {
                            channelRepository.fetchMore(header, token)
                        }.getOrNull()
                        if (moreResult != null) {
                            val (newVideos, nextToken) = moreResult
                            val channelDao = services.database.channelDao()
                            val mapped = newVideos
                                .filter { cv ->
                                    cv.videoId != videoId &&
                                        channelDao.isVideoBlocked(profile.id, cv.videoId) == 0
                                }
                                .map { cv -> cv.toTvVideo(header) }
                            suggestions = (suggestions + mapped).distinctBy { it.videoId }
                            suggestionsPageToken = nextToken
                        }
                        isLoadingMoreSuggestions = false
                    }
                }
            },
            isLoadingMore = isLoadingMoreSuggestions,
        )

        // ── Settings dialog (speed, audio, captions, sleep timer) ─────────────
        if (activeDialog == TvActiveDialog.Settings) {
            TvSettingsDialog(
                currentSpeed = playbackSpeed,
                audioTracks = audioTracks,
                selectedAudioTrackId = selectedAudioTrack?.id,
                captionTracks = captionTracks,
                selectedCaptionUrl = selectedCaptionTrack?.url,
                sleepTimerMinutes = sleepTimerMinutes,
                sleepTimerRemainingMs = if (sleepTimerMinutes != null) sleepTimerRemainingMs else null,
                onSelectSpeed = { speed ->
                    playbackSpeed = speed
                    exoPlayer.playbackParameters = PlaybackParameters(speed)
                },
                onSelectAudio = { track ->
                    selectedAudioTrack = track
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setPreferredAudioLanguage(track.languageTag)
                        .build()
                },
                onSelectCaption = { track ->
                    selectedCaptionTrack = track
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .apply {
                            if (track != null) setPreferredTextLanguage(track.languageTag)
                            else setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        }
                        .build()
                },
                onSelectSleep = { minutes ->
                    sleepTimerMinutes = minutes
                },
                onDismiss = {
                    activeDialog = TvActiveDialog.None
                    scope.launch {
                        withFrameNanos { }
                        runCatching { playPauseFocusRequester.requestFocus() }
                    }
                    userActivityTick++
                },
            )
        }

        // ── Quality dialog ───────────────────────────────────────────────────
        if (activeDialog == TvActiveDialog.Quality) {
            TvQualityDialog(
                tracks = qualityTracks,
                selectedTrack = selectedQuality,
                onSelectQuality = { track ->
                    selectedQuality = track
                    usingHls = false
                    val currentPos = exoPlayer.currentPosition
                    val isCurrentlyPlaying = exoPlayer.isPlaying
                    val audioUrl = if (track.isVideoOnly && audioTracks.isNotEmpty()) {
                        audioTracks.first().url
                    } else null
                    val mediaSource = buildProgressiveMediaSource(track.videoUrl, audioUrl)
                    diagnostics.start(
                        videoId = videoId,
                        quality = track.label,
                        client = TvPlayerDiagnostics.clientParam(track.videoUrl) ?: "unknown",
                        extractionPath = extractionPath,
                        isHls = false,
                        networkKbps = networkEstimateKbps,
                        seekMs = currentPos
                    )
                    exoPlayer.setMediaSource(mediaSource)
                    exoPlayer.prepare()
                    exoPlayer.seekTo(currentPos)
                    if (isCurrentlyPlaying) exoPlayer.play()
                },
                onDismiss = {
                    activeDialog = TvActiveDialog.None
                    scope.launch {
                        withFrameNanos { }
                        runCatching { playPauseFocusRequester.requestFocus() }
                    }
                    userActivityTick++
                },
            )
        }

        // ── Description panel ──────────────────────────────────────────────────
        TvPlayerDescriptionPanel(
            visible = activeDialog == TvActiveDialog.Description,
            title = video.title,
            channelName = video.channelName,
            description = details?.description,
            onClose = {
                activeDialog = TvActiveDialog.None
                scope.launch {
                    withFrameNanos { }
                    runCatching { playPauseFocusRequester.requestFocus() }
                }
            },
        )
    }
}
