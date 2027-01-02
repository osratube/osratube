package com.osratube.tv.ui.screens.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.painterResource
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
import androidx.tv.material3.Icon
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
import com.osratube.core.suggestions.SuggestedVideo
import com.osratube.core.util.resolveResumePositionMs
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.WatchHistory
import com.osratube.data.local.saveProgressPreservingCompletion
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.data.repository.PlaybackActivityTracker
import com.osratube.data.repository.SuggestionRepository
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
import com.osratube.tv.ui.components.TvLoadingIndicator
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurface
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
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

private fun SuggestedVideo.toTvVideoItem(): TvVideoItem {
    val candidate = this.candidate
    return TvVideoItem(
        videoId = candidate.videoId,
        videoUrl = "https://www.youtube.com/watch?v=${candidate.videoId}",
        title = candidate.title,
        channelName = candidate.channelName,
        channelUrl = candidate.channelUrl,
        channelKey = candidate.channelKey,
        channelAvatarUrl = candidate.channelAvatarUrl,
        thumbnailUrl = candidate.thumbnailUrl,
        durationSeconds = candidate.durationSeconds,
        uploadDateText = candidate.uploadDateText,
        viewCount = candidate.viewCount,
        publishedAtEpochMs = candidate.publishedAtEpochMs,
    )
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
    onTimeLimitReached: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val videoId = remember(video.videoUrl) { extractVideoId(video.videoUrl) }
    val currentVideo by rememberUpdatedState(video)
    val currentVideoId by rememberUpdatedState(videoId)
    val currentVideoUrl by rememberUpdatedState(video.videoUrl)
    val currentOnTimeLimitReached by rememberUpdatedState(onTimeLimitReached)
    val videoLibraryDao = remember(services) { services.database.videoLibraryDao() }
    val suggestionRepository = remember(services) {
        SuggestionRepository(
            channelDao = services.channelDao,
            videoLibraryDao = videoLibraryDao,
            watchHistoryDao = services.database.watchHistoryDao(),
        )
    }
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
    var loadedVideoId by remember { mutableStateOf<String?>(null) }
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
    var isBuffering by remember { mutableStateOf(false) }
    var isEnded by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var pendingSeekPositionMs by remember { mutableStateOf<Long?>(null) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableStateOf(1.0f) }
    var repeatMode by remember { mutableStateOf(TvRepeatMode.Next) }
    val historyWriterJobRef = remember { arrayOfNulls<Job>(1) }
    var historyWriterEpoch by remember { mutableIntStateOf(0) }
    var completionHandledVideoId by remember { mutableStateOf<String?>(null) }

    // ── Sleep timer ───────────────────────────────────────────────────────────
    var sleepTimerMinutes by remember { mutableStateOf<Int?>(null) }
    var sleepTimerEndMs by remember { mutableLongStateOf(0L) }
    var sleepTimerRemainingMs by remember { mutableLongStateOf(0L) }

    // ── Suggestions ───────────────────────────────────────────────────────────
    var suggestions by remember { mutableStateOf<List<TvVideoItem>>(emptyList()) }
    var suggestionsHeader by remember { mutableStateOf<ChannelHeaderUi?>(null) }
    var suggestionsPageToken by remember { mutableStateOf<PageToken?>(null) }
    var isLoadingMoreSuggestions by remember { mutableStateOf(false) }
    var bestAutoplaySuggestion by remember { mutableStateOf<TvVideoItem?>(null) }

    // Session navigation history / visited videos to avoid A ↔ B ping-pong
    var sessionHistory by remember { mutableStateOf<List<TvVideoItem>>(emptyList()) }
    var visitedVideoIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val isPlaylistActive = playlist.isNotEmpty() && playlistIndex in playlist.indices
    val displayedSuggestions = if (isPlaylistActive) {
        playlist.filterNot { it.videoId == video.videoId }
    } else {
        suggestions
    }
    val playlistNextVideo = if (
        isPlaylistActive &&
        playlistIndex + 1 < playlist.size
    ) {
        playlist[playlistIndex + 1]
    } else {
        null
    }
    val playlistPreviousVideo = if (
        isPlaylistActive &&
        playlistIndex > 0
    ) {
        playlist[playlistIndex - 1]
    } else {
        null
    }
    val nextSuggestion = bestAutoplaySuggestion
        ?.takeIf { candidate ->
            candidate.videoId != video.videoId && candidate.videoId !in visitedVideoIds
        }
        ?: suggestions.firstOrNull { candidate ->
            candidate.videoId != video.videoId && candidate.videoId !in visitedVideoIds
        }
    val nextTargetVideo = if (isParentMode) null else playlistNextVideo ?: nextSuggestion
    val previousTargetVideo = if (isParentMode) {
        null
    } else {
        sessionHistory.lastOrNull() ?: playlistPreviousVideo
    }

    fun navigateToVideo(target: TvVideoItem, pushCurrent: Boolean) {
        if (target.videoId == video.videoId) return
        if (pushCurrent) {
            sessionHistory = (sessionHistory + video).takeLast(50)
        }
        isEnded = false
        val targetIndex = playlist.indexOfFirst { it.videoId == target.videoId }
        val nextIndex = when {
            targetIndex >= 0 -> targetIndex
            playlist.isNotEmpty() -> playlist.size
            else -> 0
        }
        onVideoChange(target, playlist, nextIndex)
    }

    fun navigateToNext() {
        val target = nextTargetVideo ?: return
        navigateToVideo(target, pushCurrent = true)
    }

    fun navigateToPrevious() {
        val target = previousTargetVideo ?: return
        val historyLast = sessionHistory.lastOrNull()
        if (historyLast != null && historyLast.videoId == target.videoId) {
            sessionHistory = sessionHistory.dropLast(1)
        }
        navigateToVideo(target, pushCurrent = false)
    }

    val latestNavigateTo = rememberUpdatedState<(TvVideoItem, Boolean) -> Unit>(
        { target, pushCurrent -> navigateToVideo(target, pushCurrent) }
    )
    val latestNextTarget = rememberUpdatedState(nextTargetVideo)
    val latestRepeatMode = rememberUpdatedState(repeatMode)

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
    var playerNoticeText by remember { mutableStateOf<String?>(null) }
    var seekHudDelta by remember { mutableStateOf<String?>(null) }
    var seekHudTarget by remember { mutableStateOf<String?>(null) }
    var seekHudRevision by remember { mutableIntStateOf(0) }
    var seekRepeatCount by remember { mutableIntStateOf(0) }
    var lastSeekDirection by remember { mutableStateOf<Boolean?>(null) }
    var lastSeekAtMs by remember { mutableLongStateOf(0L) }

    // Focus requesters
    val playPauseFocusRequester  = remember { FocusRequester() }
    val progressBarFocusRequester = remember { FocusRequester() }
    val bottomControlsFocusRequester = remember { FocusRequester() }
    val rootFocusRequester       = remember { FocusRequester() }

    // Suggestions panel — open state + which button to return focus to on close
    var isSuggestionsPanelOpen by remember { mutableStateOf(false) }
    var panelReturnFocus by remember { mutableStateOf(playPauseFocusRequester) }

    fun handleNaturalCompletion() {
        val endedVideo = video
        val endedVideoId = videoId
        val endedProfile = profile
        val endedParentMode = isParentMode
        val completedAtEpochMs = System.currentTimeMillis()
        val durationSecondsForHistory = if (durationMs > 0L) {
            durationMs / 1000L
        } else {
            endedVideo.durationSeconds
        }
        val writer = historyWriterJobRef[0]
        historyWriterJobRef[0] = null
        scope.launch {
            writer?.cancelAndJoin()
            if (!endedParentMode) {
                val history = WatchHistory(
                    videoId = endedVideoId,
                    profileId = endedProfile.id,
                    title = endedVideo.title,
                    channelName = endedVideo.channelName,
                    channelUrl = endedVideo.channelKey,
                    thumbnailUrl = endedVideo.thumbnailUrl,
                    durationSeconds = durationSecondsForHistory,
                    lastPositionMs = 0L,
                    lastWatchedAt = completedAtEpochMs,
                    completedAtEpochMs = completedAtEpochMs,
                )
                withContext(Dispatchers.IO + NonCancellable) {
                    services.database.watchHistoryDao().upsert(history)
                }
            }
            when (latestRepeatMode.value) {
                TvRepeatMode.One -> {
                    isEnded = false
                    completionHandledVideoId = null
                    exoPlayer.seekTo(0L)
                    exoPlayer.play()
                    historyWriterEpoch += 1
                }
                TvRepeatMode.Next -> {
                    val next = latestNextTarget.value
                    if (next != null) {
                        latestNavigateTo.value(next, true)
                    } else {
                        isEnded = true
                        exoPlayer.pause()
                        controlsVisible = true
                    }
                }
                TvRepeatMode.Off -> {
                    isEnded = true
                    exoPlayer.pause()
                    controlsVisible = true
                }
            }
        }
    }
    val latestHandleNaturalCompletion = rememberUpdatedState { handleNaturalCompletion() }

    // Pause background indexing while a video is actively playing.
    DisposableEffect(isPlaying) {
        if (isPlaying) {
            PlaybackActivityTracker.startPlayback()
        }
        onDispose {
            if (isPlaying) {
                PlaybackActivityTracker.stopPlayback()
            }
        }
    }

    // ── Screen-on lifecycle ────────────────────────────────────────────────────
    DisposableEffect(exoPlayer) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    val endedId = currentVideo.videoId
                    if (completionHandledVideoId != endedId) {
                        completionHandledVideoId = endedId
                        latestHandleNaturalCompletion.value()
                    }
                } else if (state == Player.STATE_READY || state == Player.STATE_BUFFERING) {
                    isEnded = false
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
        isEnded = false
        completionHandledVideoId = null
        loadedVideoId = null
        currentPositionMs = 0L
        pendingSeekPositionMs = null
        bufferedPositionMs = 0L
        durationMs = 0L
        isBuffering = false
        isPlaying = false
        seekHudDelta = null
        seekHudTarget = null
        seekHudRevision = 0
        seekRepeatCount = 0
        lastSeekDirection = null
        lastSeekAtMs = 0L
        exoPlayer.pause()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        val playedSnapshot = visitedVideoIds + video.videoId
        visitedVideoIds = playedSnapshot
        selectedCaptionTrack = null
        selectedAudioTrack = null
        usingHls = false
        extractionPath = "UNKNOWN"
        suggestions = emptyList()
        suggestionsHeader = null
        suggestionsPageToken = null
        isLoadingMoreSuggestions = false
        bestAutoplaySuggestion = null
        var engineSuggestionsUsed = false
        if (!isParentMode) {
            val result = withContext(Dispatchers.Default) {
                val startedAt = System.currentTimeMillis()
                try {
                    val suggestionResult = suggestionRepository.suggest(
                        profileId = profile.id,
                        currentVideoId = videoId,
                        currentChannelKey = video.channelKey.ifBlank { video.channelUrl },
                        currentTitle = video.title,
                        currentDurationSeconds = video.durationSeconds.coerceAtLeast(0L),
                        currentPublishedAtEpochMs = video.publishedAtEpochMs,
                        sessionPlayedVideoIds = playedSnapshot,
                        maxResults = 10
                    )
                    val elapsedMs = System.currentTimeMillis() - startedAt
                    val summary = suggestionResult.items.joinToString(" | ") { item ->
                        val shortTitle = item.candidate.title
                            .replace('\n', ' ')
                            .replace('\r', ' ')
                            .take(36)
                        "${item.category.name} ${(item.score * 1000).toInt() / 1000.0} $shortTitle"
                    }
                    Log.d(
                        "OsraSuggest",
                        "ms=$elapsedMs count=${suggestionResult.items.size} " +
                            "best=${suggestionResult.bestForAutoplay?.candidate?.videoId ?: "none"} :: $summary"
                    )
                    suggestionResult
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val elapsedMs = System.currentTimeMillis() - startedAt
                    Log.w(
                        "OsraSuggest",
                        "ms=$elapsedMs failed error=${e::class.simpleName} fallback-to-legacy"
                    )
                    null
                }
            }
            if (result != null && result.items.isNotEmpty()) {
                engineSuggestionsUsed = true
                suggestions = result.items.map { it.toTvVideoItem() }
                bestAutoplaySuggestion = result.bestForAutoplay?.toTvVideoItem()
                suggestionsHeader = null
                suggestionsPageToken = null
            }
        }
        val useEngineSuggestions = engineSuggestionsUsed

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
                val savedHistory = withContext(Dispatchers.IO) {
                    services.database.watchHistoryDao().getEntry(profile.id, videoId)
                }
                val savedDurationSeconds = savedHistory?.durationSeconds
                    ?.takeIf { it > 0L }
                    ?: video.durationSeconds
                val startPositionMs = resolveResumePositionMs(
                    lastPositionMs = savedHistory?.lastPositionMs ?: 0L,
                    durationMs = savedDurationSeconds * 1000L,
                )
                diagnostics.start(
                    videoId = videoId,
                    quality = chosenQuality?.label ?: "auto",
                    client = TvPlayerDiagnostics.clientParam(chosenQuality?.videoUrl ?: hlsUrl) ?: "HLS",
                    extractionPath = extractionPath,
                    isHls = usingHls,
                    networkKbps = networkEstimateKbps,
                    seekMs = startPositionMs
                )
                exoPlayer.setMediaSource(mediaSource, startPositionMs)
                exoPlayer.prepare()
                loadedVideoId = videoId
                exoPlayer.play()
            }

            if (!useEngineSuggestions) {
                // Legacy fallback: cached same-channel suggestions + channel page.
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
    LaunchedEffect(exoPlayer, loadedVideoId, historyWriterEpoch) {
        val activeVideoId = loadedVideoId ?: return@LaunchedEffect
        val writerJob = currentCoroutineContext()[Job]
        historyWriterJobRef[0] = writerJob
        var lastHistoryWrite = 0L
        try {
            val sponsorSegments = withContext(Dispatchers.IO) {
                services.sponsorBlockManager.getSponsorSegments(activeVideoId)
            }

            while (isActive) {
                if (loadedVideoId != activeVideoId) break
                val currentPos = exoPlayer.currentPosition
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                currentPositionMs = currentPos
                pendingSeekPositionMs?.let { pending ->
                    if (kotlin.math.abs(currentPos - pending) < 1_500L) {
                        pendingSeekPositionMs = null
                    }
                }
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
                            if (!timeLimitReached) {
                                timeLimitReached = true
                                exoPlayer.pause()
                                currentOnTimeLimitReached()
                            }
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
                            videoId = activeVideoId,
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
                            services.database.watchHistoryDao()
                                .saveProgressPreservingCompletion(history)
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
        } finally {
            if (historyWriterJobRef[0] === writerJob) {
                historyWriterJobRef[0] = null
            }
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
    LaunchedEffect(playerNoticeText) {
        if (playerNoticeText != null) { delay(2_000L); playerNoticeText = null }
    }
    LaunchedEffect(seekHudRevision) {
        if (seekHudRevision > 0) {
            delay(1_800L)
            seekHudDelta = null
            seekHudTarget = null
        }
    }

    // ── Focus management ──────────────────────────────────────────────────────
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { playPauseFocusRequester.requestFocus() }
    }
    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) {
            withFrameNanos { }
            runCatching { rootFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(isLoadingDetails, isEnded) {
        if (!isLoadingDetails && controlsVisible && activeDialog == TvActiveDialog.None) {
            withFrameNanos { }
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

    fun togglePlayback() {
        if (isEnded) {
            isEnded = false
            pendingSeekPositionMs = null
            completionHandledVideoId = null
            exoPlayer.seekTo(0L)
            exoPlayer.play()
            historyWriterEpoch += 1
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    fun seekByDirection(isForward: Boolean) {
        val now = System.currentTimeMillis()
        if (lastSeekDirection == isForward && now - lastSeekAtMs <= 1_000L) {
            seekRepeatCount++
        } else {
            seekRepeatCount = 0
            lastSeekDirection = isForward
        }
        lastSeekAtMs = now
        val stepMs = when {
            seekRepeatCount < 3 -> 10_000L
            seekRepeatCount < 7 -> 30_000L
            else -> 60_000L
        }
        val totalMs = durationMs.takeIf { it > 0L } ?: (video.durationSeconds * 1000L)
        val baseMs = pendingSeekPositionMs ?: currentPositionMs
        val rawTarget = baseMs + if (isForward) stepMs else -stepMs
        val targetMs = if (totalMs > 0L) {
            rawTarget.coerceIn(0L, totalMs)
        } else {
            rawTarget.coerceAtLeast(0L)
        }
        pendingSeekPositionMs = targetMs
        currentPositionMs = targetMs
        exoPlayer.seekTo(targetMs)
        seekNoticeText = null
        playerNoticeText = null
        seekHudDelta = if (isForward) "+${stepMs / 1000}s" else "−${stepMs / 1000}s"
        seekHudTarget = formatDuration(targetMs / 1000L)
        seekHudRevision++
    }

    val displayPositionMs = pendingSeekPositionMs ?: currentPositionMs
    val repeatOffLabel = stringResource(R.string.player_repeat_off)
    val repeatOnLabel = stringResource(R.string.player_repeat_on)
    val repeatNextLabel = stringResource(R.string.player_repeat_next)
    val seekUpdatingLabel = stringResource(R.string.player_seek_updating)
    val seekBufferingLabel = stringResource(R.string.player_seek_buffering)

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
                            val wasEnded = isEnded
                            val wasPlaying = exoPlayer.isPlaying
                            togglePlayback()
                            seekNoticeText = if (wasEnded) "play" else if (wasPlaying) "pause" else "play"
                            true
                        } else false
                    }

                    Key.DirectionLeft -> {
                        if (!controlsVisible) {
                            seekByDirection(isForward = false)
                            true
                        } else false
                    }

                    Key.DirectionRight -> {
                        if (!controlsVisible) {
                            seekByDirection(isForward = true)
                            true
                        } else false
                    }

                    Key.DirectionUp -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            scope.launch {
                                withFrameNanos { }
                                runCatching { playPauseFocusRequester.requestFocus() }
                            }
                            true
                        } else false
                    }

                    Key.DirectionDown -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            scope.launch {
                                withFrameNanos { }
                                runCatching { bottomControlsFocusRequester.requestFocus() }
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



        // ── Play/pause HUD (hidden controls) ───────────────────────────────────
        AnimatedVisibility(
            visible = seekNoticeText != null && !isLoadingDetails && !isBuffering &&
                seekHudDelta == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            if (seekNoticeText == "play" || seekNoticeText == "pause") {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(TvSurface.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(
                            if (seekNoticeText == "pause") R.drawable.ic_pause else R.drawable.ic_play
                        ),
                        contentDescription = null,
                        tint = TvTextPrimary,
                        modifier = Modifier.size(40.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(TvSurfaceRaised.copy(alpha = 0.9f))
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = seekNoticeText.orEmpty(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary,
                    )
                }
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
            visible = controlsVisible && activeDialog == TvActiveDialog.None &&
                !isSuggestionsPanelOpen && !isLoadingDetails,
            title = video.title,
            channelName = video.channelName,
            channelAvatarPreset = TvAvatarPresets.fromToken(video.channelAvatarUrl),
            isPlaying = isPlaying,
            isEnded = isEnded,
            isBuffering = isBuffering,
            isLiked = isLiked,
            isChild = true,
            currentPositionMs = displayPositionMs,
            bufferedPositionMs = bufferedPositionMs,
            durationMs = durationMs,
            repeatMode = repeatMode,
            currentSpeed = playbackSpeed,
            hasCaptions = captionTracks.isNotEmpty(),
            hasSleepTimer = sleepTimerMinutes != null,
            hasPrevious = previousTargetVideo != null,
            hasNext = nextTargetVideo != null,
            suggestions = displayedSuggestions,
            playPauseFocusRequester = playPauseFocusRequester,
            progressBarFocusRequester = progressBarFocusRequester,
            bottomControlsFocusRequester = bottomControlsFocusRequester,
            onPlayPause = { togglePlayback() },
            onSeekDirection = { isForward -> seekByDirection(isForward) },
            onPrevious = { navigateToPrevious() },
            onNext = { navigateToNext() },
            onBack = onBack,
            onToggleRepeat = {
                val nextMode = when (repeatMode) {
                    TvRepeatMode.Off -> TvRepeatMode.One
                    TvRepeatMode.One -> TvRepeatMode.Next
                    TvRepeatMode.Next -> TvRepeatMode.Off
                }
                repeatMode = nextMode
                seekHudDelta = null
                seekHudTarget = null
                playerNoticeText = when (nextMode) {
                    TvRepeatMode.Off -> repeatOffLabel
                    TvRepeatMode.One -> repeatOnLabel
                    TvRepeatMode.Next -> repeatNextLabel
                }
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
                navigateToVideo(suggVideo, pushCurrent = true)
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

        // ── Simplified seek HUD when controls are hidden ───────────────────────
        AnimatedVisibility(
            visible = !controlsVisible && seekHudDelta != null && !isLoadingDetails,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(TvSurface.copy(alpha = 0.90f))
                    .padding(horizontal = 26.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = seekHudDelta.orEmpty(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = seekHudTarget.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextSecondary,
                    )
                }
            }
        }

        // ── Seek feedback tag while progress bar is focused ────────────────────
        AnimatedVisibility(
            visible = controlsVisible && seekHudDelta != null && !isLoadingDetails &&
                activeDialog == TvActiveDialog.None && !isSuggestionsPanelOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 148.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(TvSurfaceRaised.copy(alpha = 0.97f))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = seekHudDelta.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = TvPrimary
                )
                Text(
                    text = if (isBuffering) seekBufferingLabel else seekUpdatingLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary,
                )
            }
        }

        // ── Player notice (repeat mode) above the progress bar, above controls layer ──
        AnimatedVisibility(
            visible = playerNoticeText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 148.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(TvSurfaceRaised.copy(alpha = 0.95f))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = playerNoticeText.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = TvTextPrimary,
                )
            }
        }

        // ── Buffering indicator when controls are hidden (no full-screen blackout) ──
        if (isBuffering && !controlsVisible && seekHudDelta == null && !isLoadingDetails) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(TvSurface.copy(alpha = 0.80f)),
                    contentAlignment = Alignment.Center,
                ) {
                    TvLoadingIndicator(size = 44.dp)
                }
            }
        }

        // ── Initial loading overlay only ────────────────────────────────────────
        if (isLoadingDetails) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                TvLoadingIndicator(size = 72.dp)
            }
        }

        // ── Suggestions panel (full-screen, above controls, below time-over) ────
        TvPlayerSuggestionsPanel(
            visible = isSuggestionsPanelOpen,
            suggestions = displayedSuggestions,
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
                navigateToVideo(suggVideo, pushCurrent = true)
            },
            onLoadMore = {
                if (!isPlaylistActive) {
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
                }
            },
            isLoadingMore = if (isPlaylistActive) false else isLoadingMoreSuggestions,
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
