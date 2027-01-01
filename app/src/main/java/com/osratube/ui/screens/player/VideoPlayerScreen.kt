package com.osratube.ui.screens.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.cast.Cast
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.osratube.R
import com.osratube.core.extractor.AudioStreamInfo
import com.osratube.core.extractor.AudioTrackKind
import com.osratube.core.extractor.CaptionStreamInfo
import com.osratube.core.extractor.PageToken
import com.osratube.core.extractor.VideoDetails
import com.osratube.core.extractor.VideoStreamInfo
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.model.PlayerAudioTrack
import com.osratube.core.model.PlayerCaptionTrack
import com.osratube.core.model.QualityTrack
import com.osratube.core.model.toStreamInfoItem
import com.osratube.core.player.PlaybackQualityPolicy
import com.osratube.core.player.PlayerCodecSupport
import com.osratube.core.suggestions.SuggestedVideo
import com.osratube.core.util.extractVideoId
import com.osratube.core.util.resolveChannelKey
import com.osratube.core.util.resolveResumePositionMs
import com.osratube.core.util.findActivity
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.entity.WatchHistory
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import com.osratube.data.local.saveProgressPreservingCompletion
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.repository.PlaybackActivityTracker
import com.osratube.data.repository.SuggestionRepository
import com.osratube.data.storage.SharedPreferencesKeyValueStore
import com.osratube.extractor.AppDownloader
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.ui.components.AutoLoadMoreEffect
import com.osratube.ui.components.LoadMoreButton
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.screens.parent.childdetails.components.formatCompactCount
import com.osratube.ui.theme.*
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
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.Locale

private data class SuggestedVideoUi(
    val video: StreamInfoItem,
    val channelUrl: String,
    val channelAvatarUrl: String
)

private fun SuggestedVideo.toSuggestedVideoUi(fallbackAvatarUrl: String): SuggestedVideoUi {
    val videoCandidate = this.candidate
    val item = StreamInfoItem(
        org.schabi.newpipe.extractor.ServiceList.YouTube.serviceId,
        "https://www.youtube.com/watch?v=${videoCandidate.videoId}",
        videoCandidate.title,
        org.schabi.newpipe.extractor.stream.StreamType.VIDEO_STREAM
    ).apply {
        duration = videoCandidate.durationSeconds
        uploaderName = videoCandidate.channelName
        uploaderUrl = videoCandidate.channelUrl
        viewCount = videoCandidate.viewCount
        textualUploadDate = videoCandidate.uploadDateText
        thumbnails = if (videoCandidate.thumbnailUrl.isNotBlank()) {
            listOf(
                org.schabi.newpipe.extractor.Image(
                    videoCandidate.thumbnailUrl,
                    0,
                    0,
                    org.schabi.newpipe.extractor.Image.ResolutionLevel.UNKNOWN
                )
            )
        } else {
            emptyList()
        }
    }
    return SuggestedVideoUi(
        video = item,
        channelUrl = videoCandidate.channelUrl,
        channelAvatarUrl = videoCandidate.channelAvatarUrl.ifBlank { fallbackAvatarUrl }
    )
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    video: StreamInfoItem,
    channelUrl: String,
    activeProfile: ChildProfile?,
    sponsorBlockManager: SponsorBlockManager,
    timeLimitManager: TimeLimitManager,
    isCastAllowed: Boolean = false,
    isPlayerActive: Boolean = true,
    initialPositionMs: Long = 0L,
    onPlaybackPositionChanged: (String, Long) -> Unit = { _, _ -> },
    onSelectSuggestedVideo: (StreamInfoItem, String) -> Unit,
    onTimeLimitReached: () -> Unit,
    onPlaylistAdvance: (() -> Unit)? = null,
    playlistVideos: List<ChannelVideoUi> = emptyList(),
    playlistIndex: Int = -1,
    onPlaylistSelected: (Int) -> Unit = {},
    onPlaylistPrevious: (() -> Unit)? = null,
    onPlaylistNext: (() -> Unit)? = null,
    onOpenChannel: ((ChannelTarget) -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val database = remember(context) { AppDatabase.getDatabase(context) }
    val videoLibraryDao = remember(database) { database.videoLibraryDao() }
    val watchHistoryDao = remember(database) { database.watchHistoryDao() }
    val suggestionRepository = remember(database) {
        SuggestionRepository(
            channelDao = database.channelDao(),
            videoLibraryDao = videoLibraryDao,
            watchHistoryDao = watchHistoryDao
        )
    }
    val settingsStore = remember(context) {
        SharedPreferencesKeyValueStore(context.applicationContext, "osratube_settings")
    }
    val qualitySetting = remember(settingsStore) {
        settingsStore.getString("default_quality", "720") ?: "720"
    }
    val qualityCapHeight = remember(qualitySetting) {
        PlaybackQualityPolicy.parseCapHeight(qualitySetting)
    }
    val networkEstimateKbps = remember(video.url) {
        NetworkSpeedEstimator.estimateDownstreamKbps(context)
    }
    val diagnostics = remember(context) { PlayerDiagnostics(context, "phone") }

    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var playbackSpeed by rememberSaveable { mutableStateOf(1f) }
    var repeatMode by rememberSaveable { mutableStateOf(PhoneRepeatMode.Next) }
    var sleepTimerMinutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var sleepTimerEndAtMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var sleepTimerNowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    val historyWriterJobRef = remember { arrayOfNulls<Job>(1) }
    var historyWriterEpoch by remember(video.url, activeProfile?.id) { mutableIntStateOf(0) }
    var completionHandledUrl by remember(video.url) { mutableStateOf<String?>(null) }
    val watchTickState = remember(video.url, activeProfile?.id) { longArrayOf(0L) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isEnded by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(1L) }

    var isCasting by remember { mutableStateOf(false) }
    var isCastConnecting by remember { mutableStateOf(false) }
    var isCastReconnecting by remember { mutableStateOf(false) }
    var isCastRetrying by remember { mutableStateOf(false) }
    var castRetryCount by remember { mutableIntStateOf(0) }
    var castMediaItem by remember { mutableStateOf<MediaItem?>(null) }
    var castStartPositionMs by remember { mutableStateOf(0L) }
    var castShouldPlay by remember { mutableStateOf(true) }
    var lastCastPositionMs by remember { mutableStateOf(0L) }
    var isStoppingCastForBackground by remember { mutableStateOf(false) }

    var availableQualities by remember { mutableStateOf<List<QualityTrack>>(emptyList()) }
    var muxedQualities by remember { mutableStateOf<List<QualityTrack>>(emptyList()) }
    var currentQuality by remember { mutableStateOf<QualityTrack?>(null) }
    var hlsFallbackUrl by remember(video.url) { mutableStateOf<String?>(null) }
    var triedHlsFallback by remember(video.url) { mutableStateOf(false) }
    var usingHls by remember(video.url) { mutableStateOf(false) }
    var extractionPath by remember(video.url) { mutableStateOf("UNKNOWN") }
    var triedInnerTubeFallback by remember(video.url) { mutableStateOf(false) }
    var availableAudioTracks by remember { mutableStateOf<List<PlayerAudioTrack>>(emptyList()) }
    var selectedAudioTrack by remember { mutableStateOf<PlayerAudioTrack?>(null) }
    var availableCaptionTracks by remember { mutableStateOf<List<PlayerCaptionTrack>>(emptyList()) }
    var selectedCaptionLanguage by rememberSaveable { mutableStateOf<String?>(null) }

    var currentChannelAvatarUrl by remember(video.url) {
        mutableStateOf(video.uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty())
    }
    var dynamicSuggestedVideos by remember { mutableStateOf<List<SuggestedVideoUi>>(emptyList()) }
    var isSuggestionsLoading by remember { mutableStateOf(true) }
    var suggestionsSource by remember(video.url) { mutableStateOf<PageToken?>(null) }
    var suggestionsHeader by remember(video.url) { mutableStateOf<ChannelHeaderUi?>(null) }
    var suggestedChannelUrl by remember(video.url) { mutableStateOf(channelUrl) }
    var suggestedChannelAvatarUrl by remember(video.url) { mutableStateOf("") }
    var bestAutoplaySuggestion by remember(video.url) { mutableStateOf<SuggestedVideoUi?>(null) }
    val sessionPlayedVideoIds = remember(activeProfile?.id) { mutableSetOf<String>() }
    var isLoadingMoreSuggestions by remember { mutableStateOf(false) }
    var suggestionsLoadMoreError by remember { mutableStateOf(false) }
    var selectedContentTab by rememberSaveable {
        mutableStateOf(
            if (playlistVideos.isNotEmpty()) {
                PlayerContentTab.PLAYLIST
            } else {
                PlayerContentTab.SUGGESTIONS
            }
        )
    }
    val suggestionsListState = rememberLazyListState()

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val keepScreenOn = isPlayerActive &&
        (isLoading || isBuffering || isPlaying || isCastReconnecting || isCastConnecting)
    var likeCount by remember(video.url) { mutableStateOf(-1L) }
    val videoId = remember(video.url) { extractVideoId(video.url) }
    val displayTitle = rememberOriginalVideoTitle(videoId, video.name)
    var descriptionText by remember(video.url) { mutableStateOf<String?>(null) }
    var isDescriptionLoading by remember(video.url) { mutableStateOf(true) }
    var descriptionLoadFailed by remember(video.url) { mutableStateOf(false) }
    var showDescription by remember(video.url) { mutableStateOf(false) }
    var initialSeekPosition by remember(video.url) { mutableStateOf(initialPositionMs) }
    val hasNextPlaylistVideo = playlistVideos.isNotEmpty() && playlistIndex in 0 until playlistVideos.lastIndex
    val showReplay = isEnded && (repeatMode == PhoneRepeatMode.Off || !hasNextPlaylistVideo)
    val isPlaybackActive = isPlayerActive &&
        isPlaying &&
        !isLoading &&
        !isEnded &&
        errorMessage == null
    val sleepTimerRemainingMs = sleepTimerEndAtMs?.let {
        (it - sleepTimerNowMs).coerceAtLeast(0L)
    }

    DisposableEffect(isPlaybackActive) {
        PlaybackActivityTracker.setPlaying(isPlaybackActive)
        onDispose {
            if (isPlaybackActive) {
                PlaybackActivityTracker.setPlaying(false)
            }
        }
    }

    // Heartbeat keeps the shared boolean tracker fresh during very long playback.
    LaunchedEffect(isPlaybackActive) {
        if (isPlaybackActive) {
            while (isActive) {
                PlaybackActivityTracker.setPlaying(true)
                delay(15 * 60 * 1000L)
            }
        }
    }
    val audioSelectable = availableAudioTracks.size > 1 &&
        availableQualities.any { it.isVideoOnly }
    val captionsSelectable = availableCaptionTracks.isNotEmpty()

    val favoriteProfileId = activeProfile?.id ?: "parent"
    val favoriteFlow = remember(videoId, favoriteProfileId) {
        videoLibraryDao.observeFavoriteCount(videoId, favoriteProfileId)
    }
    val favoriteCount by favoriteFlow.collectAsState(initial = 0)
    val isLiked = favoriteCount > 0
    val displayedLikeCount = if (likeCount >= 0) {
        likeCount + (if (isLiked) 1 else 0)
    } else {
        likeCount
    }

    val currentVideoUrl by rememberUpdatedState(video.url)
    val currentIsPlayerActive by rememberUpdatedState(isPlayerActive)
    val currentIsCastAllowed by rememberUpdatedState(isCastAllowed)
    val currentIsCasting by rememberUpdatedState(isCasting)
    val currentRepeatMode by rememberUpdatedState(repeatMode)
    val currentOnPlaybackPositionChanged by rememberUpdatedState(onPlaybackPositionChanged)
    val currentOnPlaylistAdvance by rememberUpdatedState(onPlaylistAdvance)
    val currentAutoplayNext by rememberUpdatedState(bestAutoplaySuggestion)
    val currentOnSelectSuggestedVideo by rememberUpdatedState(onSelectSuggestedVideo)
    val currentDisplayTitle by rememberUpdatedState(displayTitle)
    val currentVideo by rememberUpdatedState(video)
    var endedVideoUrl by remember { mutableStateOf<String?>(null) }
    var onPlayerErrorCallback by remember { mutableStateOf<(PlaybackException) -> Unit>({}) }
    val currentOnPlayerError by rememberUpdatedState(onPlayerErrorCallback)

    fun advanceToNextOnEnded() {
        val playlistAdvance = currentOnPlaylistAdvance
        if (playlistAdvance != null) {
            playlistAdvance()
        } else {
            currentAutoplayNext?.let { suggested ->
                currentOnSelectSuggestedVideo(suggested.video, suggested.channelUrl)
            }
        }
    }

    fun triggerNaturalCompletion(endedUrl: String, restartWriterAfterCompletion: Boolean) {
        if (completionHandledUrl == endedUrl) return
        completionHandledUrl = endedUrl
        val prof = activeProfile
        val completedAtMs = System.currentTimeMillis()
        val history = WatchHistory(
            videoId = videoId,
            profileId = prof?.id.orEmpty(),
            title = video.name,
            channelName = video.uploaderName.orEmpty(),
            channelUrl = channelUrl,
            thumbnailUrl = video.thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
            durationSeconds = video.duration,
            lastPositionMs = 0L,
            lastWatchedAt = completedAtMs,
            completedAtEpochMs = completedAtMs,
        )
        val writer = historyWriterJobRef[0]
        historyWriterJobRef[0] = null
        scope.launch {
            writer?.cancelAndJoin()
            if (prof != null) {
                withContext(Dispatchers.IO + NonCancellable) {
                    watchHistoryDao.upsert(history)
                }
            }
            if (restartWriterAfterCompletion) {
                historyWriterEpoch += 1
            }
        }
    }

    val latestTriggerNaturalCompletion = rememberUpdatedState<(String, Boolean) -> Unit> { endedUrl, restart ->
        triggerNaturalCompletion(endedUrl, restart)
    }

    fun userAgentForStream(url: String): String {
        return when {
            url.contains("c=ANDROID") -> "com.google.android.youtube/20.10.38 (Linux; U; Android 15) gzip"
            url.contains("c=IOS_PRODUCER") -> "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
            url.contains("c=IOS") -> "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
            url.contains("c=VISIONOS") -> "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; )"
            else -> AppDownloader.USER_AGENT
        }
    }

    val exoPlayer = remember(context, qualityCapHeight) {
        val player = ExoPlayer.Builder(context)
            .setLoadControl(createPlayerLoadControl())
            .build()
        if (qualityCapHeight != null) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(Int.MAX_VALUE, qualityCapHeight)
                .build()
        }
        player.addAnalyticsListener(diagnostics.analyticsListener)
        player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (isCasting) return
                    isBuffering = (playbackState == Player.STATE_BUFFERING)
                    if (playbackState == Player.STATE_ENDED) {
                        isEnded = true
                        val url = currentVideoUrl
                        latestTriggerNaturalCompletion.value(url, currentRepeatMode == PhoneRepeatMode.One)
                        when (currentRepeatMode) {
                            PhoneRepeatMode.One -> {
                                isEnded = false
                                endedVideoUrl = null
                                player.seekTo(0L)
                                player.play()
                            }
                            PhoneRepeatMode.Next -> {
                                if (endedVideoUrl != url) {
                                    endedVideoUrl = url
                                    advanceToNextOnEnded()
                                }
                            }
                            PhoneRepeatMode.Off -> {
                                endedVideoUrl = null
                            }
                        }
                    } else if (playbackState == Player.STATE_READY ||
                        playbackState == Player.STATE_BUFFERING
                    ) {
                        isEnded = false
                        completionHandledUrl = null
                    }
                }
                override fun onIsPlayingChanged(playing: Boolean) {
                    if (!isCasting) {
                        isPlaying = playing
                    }
                }
                override fun onPlayerError(error: PlaybackException) {
                    if (!isCasting) {
                        isPlaying = false
                        currentOnPlayerError(error)
                    }
                }
            })
        player
    }

    val remoteCastPlayer = remember(context) {
        RemoteCastPlayer.Builder(context).build()
    }

    fun finishCastSession() {
        if (!isCasting && !isCastConnecting) return
        // Read position directly from remoteCastPlayer if it is in a valid state,
        // avoiding the 500ms polling lag from lastCastPositionMs.
        val finalPosition = if (isEnded) {
            0L
        } else if (remoteCastPlayer.playbackState == Player.STATE_READY ||
                remoteCastPlayer.playbackState == Player.STATE_BUFFERING) {
            remoteCastPlayer.currentPosition.coerceAtLeast(0L)
        } else {
            lastCastPositionMs.coerceAtLeast(0L)
        }
        isCasting = false
        isCastConnecting = false
        isCastReconnecting = false
        isCastRetrying = false
        castRetryCount = 0
        isBuffering = false
        isPlaying = false
        PlaybackActivityTracker.setPlaying(false)
        currentOnPlaybackPositionChanged(currentVideoUrl, finalPosition)
        exoPlayer.seekTo(finalPosition)
        // Always pause on return to local player — never auto-resume.
        exoPlayer.pause()
        isStoppingCastForBackground = false
    }

    DisposableEffect(remoteCastPlayer) {
        var isDisposed = false
        val playerListener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (isDisposed || !currentIsCasting) return
                if (playbackState == Player.STATE_BUFFERING) {
                    isBuffering = true
                } else if (playbackState == Player.STATE_READY) {
                    isBuffering = false
                    // Reset retry state upon successful playback on TV
                    castRetryCount = 0
                    isCastRetrying = false
                } else if (playbackState == Player.STATE_ENDED) {
                    isBuffering = false
                }
                // Update lastCastPositionMs immediately on state changes to minimise polling lag
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING) {
                    val pos = remoteCastPlayer.currentPosition
                    if (pos > 0) lastCastPositionMs = pos
                }
                if (playbackState == Player.STATE_ENDED) {
                    isEnded = true
                    val url = currentVideoUrl
                    latestTriggerNaturalCompletion.value(url, currentRepeatMode == PhoneRepeatMode.One)
                    when (currentRepeatMode) {
                        PhoneRepeatMode.One -> {
                            isEnded = false
                            endedVideoUrl = null
                            remoteCastPlayer.seekTo(0L)
                            remoteCastPlayer.play()
                        }
                        PhoneRepeatMode.Next -> {
                            if (endedVideoUrl != url) {
                                endedVideoUrl = url
                                advanceToNextOnEnded()
                            }
                        }
                        PhoneRepeatMode.Off -> {
                            endedVideoUrl = null
                            remoteCastPlayer.pause()
                        }
                    }
                } else if (playbackState == Player.STATE_READY ||
                    playbackState == Player.STATE_BUFFERING
                ) {
                    isEnded = false
                    completionHandledUrl = null
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                if (!isDisposed && currentIsCasting) {
                    isPlaying = playing
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (isDisposed || !currentIsCasting) return
                Log.e("Cast", "Cast player error code=${error.errorCode}: ${error.message}")
                isPlaying = false
                if (isCastRetrying) return

                if (castRetryCount >= 1) {
                    Log.e("Cast", "Cast retry limit reached (1 attempt exhausted). Ending session safely.")
                    Toast.makeText(
                        context,
                        context.getString(R.string.cast_unavailable),
                        Toast.LENGTH_SHORT
                    ).show()
                    finishCastSession()
                    Cast.getSingletonInstance(context).endCurrentSession(true)
                    return
                }

                isCastRetrying = true
                isBuffering = true
                castRetryCount++

                scope.launch {
                    try {
                        // مهلة انتظار معقولة (2.5 ثانية) لمراعاة بطء الشبكة ومنح مشغل التلفاز مهلة للاستقرار
                        delay(2500)
                        if (!currentIsCasting || isDisposed) {
                            isCastRetrying = false
                            return@launch
                        }

                        val refreshedInfo = withContext(Dispatchers.IO) {
                            NewPipeVideoExtractor.fetchVideoDetails(currentVideoUrl)
                        }
                        val newItem = buildCastMediaItem(currentVideo, currentDisplayTitle, refreshedInfo)
                        if (newItem != null && currentIsCasting && !isDisposed) {
                            Log.d("Cast", "Cast retry: retrying with refreshed media item")
                            val retryPosition = if (lastCastPositionMs > 10_000L) lastCastPositionMs else 0L
                            remoteCastPlayer.setMediaItem(newItem, retryPosition)
                            remoteCastPlayer.prepare()
                            remoteCastPlayer.playWhenReady = castShouldPlay && currentIsPlayerActive
                        } else {
                            Log.e("Cast", "Cast retry: no valid stream after refresh")
                            Toast.makeText(
                                context,
                                context.getString(R.string.cast_unavailable),
                                Toast.LENGTH_SHORT
                            ).show()
                            finishCastSession()
                            Cast.getSingletonInstance(context).endCurrentSession(true)
                        }
                    } catch (e: Exception) {
                        Log.e("Cast", "Cast retry failed: ${e.message}")
                        Toast.makeText(
                            context,
                            context.getString(R.string.cast_unavailable),
                            Toast.LENGTH_SHORT
                        ).show()
                        finishCastSession()
                        Cast.getSingletonInstance(context).endCurrentSession(true)
                    } finally {
                        isCastRetrying = false
                    }
                }
            }
        }

        val sessionListener = object : SessionAvailabilityListener {
            override fun onCastSessionAvailable() {
                if (isDisposed) return
                if (!currentIsCastAllowed) {
                    Cast.getSingletonInstance(context).endCurrentSession(true)
                    return
                }
                isCastConnecting = false
                isCastReconnecting = false
                isCastRetrying = false
                castRetryCount = 0
                if (currentIsCasting) {
                    isBuffering = remoteCastPlayer.playbackState == Player.STATE_BUFFERING
                    isPlaying = remoteCastPlayer.isPlaying
                    return
                }

                val localPosition = if (isLoading) {
                    initialSeekPosition
                } else {
                    exoPlayer.currentPosition
                }
                val startPosition = if (isEnded) 0L else localPosition.coerceAtLeast(0L)
                castStartPositionMs = startPosition
                val shouldPlay = if (isLoading) {
                    currentIsPlayerActive
                } else {
                    exoPlayer.playWhenReady
                }
                castShouldPlay = shouldPlay && !isEnded
                lastCastPositionMs = startPosition
                isCasting = true
                isBuffering = true
                isPlaying = false
                showQualitySheet = false
                showSettingsSheet = false
                exoPlayer.pause()
            }

            override fun onCastSessionUnavailable() {
                if (isDisposed) return
                isCastConnecting = false
                isCastReconnecting = false
                isCastRetrying = false
                castRetryCount = 0
                isStoppingCastForBackground = false
                if (currentIsCasting) {
                    // Cast disconnected unexpectedly (TV turned off, network loss, etc.)
                    finishCastSession()
                }
            }
        }

        val sessionManagerListener = object : SessionManagerListener<CastSession> {
            override fun onSessionStarting(session: CastSession) {
                isCastConnecting = true
                isBuffering = true
                exoPlayer.pause()
            }

            override fun onSessionStarted(session: CastSession, sessionId: String) {
                isCastConnecting = false
                isCastReconnecting = false
                castRetryCount = 0
            }

            override fun onSessionStartFailed(session: CastSession, error: Int) {
                Log.e("Cast", "Session start failed: error=$error")
                isCastConnecting = false
                isCastReconnecting = false
                finishCastSession()
            }

            override fun onSessionEnding(session: CastSession) = Unit

            override fun onSessionEnded(session: CastSession, error: Int) {
                Log.d("Cast", "Cast session ended: error=$error")
                isCastConnecting = false
                isCastReconnecting = false
                finishCastSession()
            }

            override fun onSessionResuming(session: CastSession, sessionId: String) = Unit

            override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
                isCastConnecting = false
                isCastReconnecting = false
            }

            override fun onSessionResumeFailed(session: CastSession, error: Int) {
                Log.d("Cast", "Cast session resume failed: error=$error")
                isCastConnecting = false
                isCastReconnecting = false
                finishCastSession()
            }

            override fun onSessionSuspended(session: CastSession, reason: Int) {
                if (isDisposed || !currentIsCasting) return
                Log.d("Cast", "Cast session suspended: reason=$reason")
                // Capture current position immediately before suspension
                val pos = remoteCastPlayer.currentPosition
                if (pos > 0) lastCastPositionMs = pos
                currentOnPlaybackPositionChanged(currentVideoUrl, lastCastPositionMs)
                isCastReconnecting = true
                isBuffering = true
            }
        }

        remoteCastPlayer.addListener(playerListener)
        remoteCastPlayer.setSessionAvailabilityListener(sessionListener)
        Cast.getSingletonInstance(context).addSessionManagerListener(sessionManagerListener)
        onDispose {
            isDisposed = true
            // Only remove listeners and release here.
            // Cast session ending is handled in DisposableEffect(Unit) which runs first (LIFO order).
            Cast.getSingletonInstance(context).removeSessionManagerListener(sessionManagerListener)
            remoteCastPlayer.removeListener(playerListener)
            remoteCastPlayer.setSessionAvailabilityListener(null)
            remoteCastPlayer.release()
        }
    }

    LaunchedEffect(isCastAllowed) {
        if (!isCastAllowed && isCasting) {
            currentOnPlaybackPositionChanged(currentVideoUrl, lastCastPositionMs)
            Cast.getSingletonInstance(context).endCurrentSession(true)
        }
    }

    DisposableEffect(activity) {
        val owner = activity as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (currentIsCasting && activeProfile != null) {
                    // Child mode: end cast session immediately when app goes to background.
                    // The screen-time counter stops in background, so we must stop the session
                    // to prevent the child from bypassing the daily limit via Chromecast.
                    val pos = if (remoteCastPlayer.playbackState == Player.STATE_READY ||
                            remoteCastPlayer.playbackState == Player.STATE_BUFFERING) {
                        remoteCastPlayer.currentPosition.coerceAtLeast(0L)
                    } else {
                        lastCastPositionMs
                    }
                    currentOnPlaybackPositionChanged(currentVideoUrl, pos)
                    isStoppingCastForBackground = true
                    Cast.getSingletonInstance(context).endCurrentSession(true)
                }
                // Parent cast and local playback may continue in background; only clear
                // tracking when the active player is actually not playing.
                val stillPlaying = if (currentIsCasting) {
                    remoteCastPlayer.isPlaying
                } else {
                    exoPlayer.isPlaying
                }
                PlaybackActivityTracker.setPlaying(
                    stillPlaying && !isEnded && currentIsPlayerActive
                )
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
        }
    }

    fun activePlayer(): Player = if (isCasting) remoteCastPlayer else exoPlayer

    fun savePlaybackPosition() {
        val position = if (isEnded) {
            0L
        } else if (isCasting) {
            lastCastPositionMs
        } else {
            exoPlayer.currentPosition
        }
        currentOnPlaybackPositionChanged(video.url, position)
    }

    LaunchedEffect(video.url, isLoading, isPlayerActive, isCasting, activeProfile?.id, historyWriterEpoch) {
        val prof = activeProfile ?: return@LaunchedEffect
        if (isLoading || !isPlayerActive) return@LaunchedEffect
        val writerJob = currentCoroutineContext()[Job]
        historyWriterJobRef[0] = writerJob
        try {
            while (isActive) {
                val player = activePlayer()
                if (player.isPlaying) {
                    val position = player.currentPosition.coerceAtLeast(0L)
                    val now = System.currentTimeMillis()
                    val history = WatchHistory(
                        videoId = videoId,
                        profileId = prof.id,
                        title = video.name,
                        channelName = video.uploaderName.orEmpty(),
                        channelUrl = channelUrl,
                        thumbnailUrl = video.thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
                        durationSeconds = video.duration,
                        lastPositionMs = position,
                        lastWatchedAt = now,
                    )
                    withContext(Dispatchers.IO) {
                        watchHistoryDao.saveProgressPreservingCompletion(history)
                    }
                }
                delay(5_000L)
            }
        } finally {
            if (historyWriterJobRef[0] === writerJob) {
                historyWriterJobRef[0] = null
            }
        }
    }

    val sponsorSkippedText = stringResource(id = R.string.sponsorblock_skipped)
    val noStreamText = stringResource(id = R.string.no_stream_available)
    val playbackFailedText = stringResource(id = R.string.video_playback_failed)
    val sleepTimerFinishedText = stringResource(id = R.string.sleep_timer_finished)
    val castUnavailableText = stringResource(id = R.string.cast_unavailable)

    DisposableEffect(isFullscreen) {
        if (activity == null) {
            Log.w("VideoPlayerScreen", "Activity غير متوفرة: تم تخطي إعدادات fullscreen/orientation")
        }
        activity?.let { act ->
            val window = act.window
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)

            if (isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                WindowCompat.setDecorFitsSystemWindows(window, false)
                insetsController.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                WindowCompat.setDecorFitsSystemWindows(window, true)
                insetsController.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            }
        }
        onDispose { }
    }

    DisposableEffect(activity, keepScreenOn) {
        val window = activity?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (keepScreenOn) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    LaunchedEffect(areControlsVisible, isPlaying, isPlayerActive) {
        if (isPlayerActive && areControlsVisible && isPlaying) {
            delay(3500)
            areControlsVisible = false
        }
    }

    LaunchedEffect(showReplay) {
        if (showReplay) {
            areControlsVisible = true
        }
    }

    BackHandler(enabled = isPlayerActive) {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onClose()
        }
    }

    LaunchedEffect(isPlayerActive) {
        if (isPlayerActive) {
            areControlsVisible = true
            activePlayer().play()
        } else {
            savePlaybackPosition()
            activePlayer().pause()
            isFullscreen = false
        }
    }

    LaunchedEffect(playbackSpeed) {
        if (!isCasting) {
            exoPlayer.setPlaybackSpeed(playbackSpeed)
        }
    }

    LaunchedEffect(repeatMode) {
        if (!isCasting) {
            exoPlayer.repeatMode = if (repeatMode == PhoneRepeatMode.One) {
                Player.REPEAT_MODE_ONE
            } else {
                Player.REPEAT_MODE_OFF
            }
        }
    }

    LaunchedEffect(sleepTimerEndAtMs) {
        val endAt = sleepTimerEndAtMs
        if (endAt == null) {
            sleepTimerNowMs = System.currentTimeMillis()
            return@LaunchedEffect
        }

        while (isActive) {
            val now = System.currentTimeMillis()
            sleepTimerNowMs = now
            if (now >= endAt) {
                activePlayer().pause()
                sleepTimerEndAtMs = null
                sleepTimerMinutes = null
                Toast.makeText(context, sleepTimerFinishedText, Toast.LENGTH_SHORT).show()
                break
            }
            delay(500)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                act.window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                WindowCompat.setDecorFitsSystemWindows(act.window, true)
                val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
                insetsController.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            }
            if (isCasting) {
                // This DisposableEffect runs first (LIFO) while remoteCastPlayer is still alive.
                // Read the most accurate position directly from the cast player.
                val finalPos = if (isEnded) {
                    0L
                } else if (remoteCastPlayer.playbackState == Player.STATE_READY ||
                        remoteCastPlayer.playbackState == Player.STATE_BUFFERING) {
                    remoteCastPlayer.currentPosition.coerceAtLeast(0L)
                } else {
                    lastCastPositionMs.coerceAtLeast(0L)
                }
                currentOnPlaybackPositionChanged(video.url, finalPos)
                // End session before exoPlayer is released (order guaranteed by LIFO)
                Cast.getSingletonInstance(context).endCurrentSession(true)
            }
            PlaybackActivityTracker.setPlaying(false)
            diagnostics.finish()
            exoPlayer.release()
        }
    }

    fun buildCaptionConfigurations(
        tracks: List<PlayerCaptionTrack>
    ): List<MediaItem.SubtitleConfiguration> {
        return tracks.map { caption ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(caption.url))
                .setMimeType(caption.mimeType)
                .setLanguage(caption.languageTag)
                .setLabel(caption.label)
                .setId(caption.languageTag)
                .build()
        }
    }

    fun applyCaptionSelection(languageTag: String?) {
        val builder = TrackSelectionParameters.Builder(context)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, languageTag == null)
            .setSelectUndeterminedTextLanguage(false)
        if (qualityCapHeight != null) {
            builder.setMaxVideoSize(Int.MAX_VALUE, qualityCapHeight)
        }
        if (languageTag != null) {
            builder.setPreferredTextLanguage(languageTag)
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    LaunchedEffect(selectedCaptionLanguage, availableCaptionTracks) {
        applyCaptionSelection(selectedCaptionLanguage)
    }

    fun createHlsSource(
        hlsUrl: String,
        userAgent: String,
        captionTracks: List<PlayerCaptionTrack>
    ): MediaSource? {
        return runCatching {
            val hlsFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(userAgent)
                .setAllowCrossProtocolRedirects(true)
            val hlsItem = MediaItem.Builder()
                .setUri(Uri.parse(hlsUrl))
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .setSubtitleConfigurations(buildCaptionConfigurations(captionTracks))
                .build()
            DefaultMediaSourceFactory(hlsFactory).createMediaSource(hlsItem)
        }.getOrNull()
    }

    fun playHls(
        hlsUrl: String,
        fallbackTrack: QualityTrack?,
        seekPos: Long,
        shouldPlay: Boolean,
        captionTracks: List<PlayerCaptionTrack>,
        captionLanguage: String?
    ): Boolean {
        val userAgent = userAgentForStream(fallbackTrack?.videoUrl ?: hlsUrl)
        val hlsSource = createHlsSource(hlsUrl, userAgent, captionTracks) ?: return false
        isEnded = false
        endedVideoUrl = null
        errorMessage = null
        usingHls = true
        triedHlsFallback = true
        applyCaptionSelection(captionLanguage)
        diagnostics.start(
            videoId = videoId,
            quality = "${fallbackTrack?.label ?: "auto"}-HLS",
            client = PlayerDiagnostics.clientParam(fallbackTrack?.videoUrl ?: hlsUrl) ?: "HLS",
            extractionPath = extractionPath,
            isHls = true,
            networkKbps = networkEstimateKbps,
            seekMs = seekPos
        )
        exoPlayer.setMediaSource(hlsSource, seekPos.coerceAtLeast(0L))
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        if (!isCasting) {
            exoPlayer.prepare()
        }
        exoPlayer.playWhenReady = shouldPlay && currentIsPlayerActive && !isCasting
        return true
    }

    fun playMedia(
        track: QualityTrack,
        audio: PlayerAudioTrack?,
        seekPos: Long,
        shouldPlay: Boolean,
        captionTracks: List<PlayerCaptionTrack>,
        captionLanguage: String?
    ) {
        isEnded = false
        endedVideoUrl = null
        errorMessage = null
        usingHls = false

        val trackFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgentForStream(track.videoUrl))
            .setAllowCrossProtocolRedirects(true)
        val trackMediaSourceFactory = DefaultMediaSourceFactory(trackFactory)

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(track.videoUrl))
            .setSubtitleConfigurations(buildCaptionConfigurations(captionTracks))
            .build()
        val videoSource = trackMediaSourceFactory.createMediaSource(mediaItem)

        val mediaSource = if (track.isVideoOnly && audio != null) {
            val audioFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(userAgentForStream(audio.url))
                .setAllowCrossProtocolRedirects(true)
            val audioSource = ProgressiveMediaSource.Factory(audioFactory)
                .createMediaSource(MediaItem.fromUri(audio.url))
            MergingMediaSource(videoSource, audioSource)
        } else {
            videoSource
        }

        applyCaptionSelection(captionLanguage)
        diagnostics.start(
            videoId = videoId,
            quality = track.label,
            client = PlayerDiagnostics.clientParam(track.videoUrl) ?: "unknown",
            extractionPath = extractionPath,
            isHls = false,
            networkKbps = networkEstimateKbps,
            seekMs = seekPos
        )
        exoPlayer.setMediaSource(mediaSource, seekPos.coerceAtLeast(0L))
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        if (!isCasting) {
            // Skip prepare() while casting — avoids unnecessary network and CPU usage
            exoPlayer.prepare()
        }
        exoPlayer.playWhenReady = shouldPlay && currentIsPlayerActive && !isCasting
    }

    onPlayerErrorCallback = { error ->
        val activeTrack = currentQuality
        val clientParam = PlayerDiagnostics.clientParam(activeTrack?.videoUrl)
        Log.e(
            "OsraPlayer",
            "onPlayerError code=${error.errorCode} name=${error.errorCodeName} client=$clientParam path=$extractionPath hls=${!hlsFallbackUrl.isNullOrBlank()} msg=${error.message}",
            error
        )
        val resume = isPlayerActive
        val seekPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val muxedFallback = if (activeTrack?.isVideoOnly == true) {
            muxedQualities.firstOrNull { it.height <= activeTrack.height } ?: muxedQualities.firstOrNull()
        } else null
        val hls = hlsFallbackUrl?.takeIf { it.isNotBlank() }

        if (usingHls && activeTrack != null) {
            triedHlsFallback = true
            playMedia(
                track = activeTrack,
                audio = if (activeTrack.isVideoOnly) selectedAudioTrack else null,
                seekPos = seekPos,
                shouldPlay = resume,
                captionTracks = availableCaptionTracks,
                captionLanguage = selectedCaptionLanguage
            )
        } else if (muxedFallback != null) {
            currentQuality = muxedFallback
            playMedia(
                track = muxedFallback,
                audio = null,
                seekPos = seekPos,
                shouldPlay = resume,
                captionTracks = availableCaptionTracks,
                captionLanguage = selectedCaptionLanguage
            )
        } else if (hls != null && !triedHlsFallback &&
            playHls(
                hlsUrl = hls,
                fallbackTrack = activeTrack,
                seekPos = seekPos,
                shouldPlay = resume,
                captionTracks = availableCaptionTracks,
                captionLanguage = selectedCaptionLanguage
            )
        ) {
            // HLS fallback started in playHls
        } else if (!triedInnerTubeFallback) {
            triedInnerTubeFallback = true
            isLoading = true
            scope.launch {
                val fb = withContext<VideoDetails?>(Dispatchers.IO) {
                    NewPipeVideoExtractor.fetchVideoDetailsFallback(video.url)
                }
                if (fb != null) {
                    val fbAudio = buildAudioTracks(fb.audioStreams)
                    val fbDefaultAudio = fbAudio.firstOrNull { it.isOriginal } ?: fbAudio.firstOrNull()
                    val fbQualities = PlaybackQualityPolicy.filterByCap(
                        buildQualityTracks(
                            context = context,
                            details = fb,
                            includeVideoOnly = fbDefaultAudio != null
                        ),
                        qualityCapHeight
                    )
                    val fbMuxed = PlaybackQualityPolicy.filterByCap(
                        buildQualityTracks(context = context, details = fb, includeVideoOnly = false),
                        qualityCapHeight
                    )
                    val fbPreferred = PlaybackQualityPolicy.chooseStartTrack(
                        tracks = fbQualities,
                        capHeight = qualityCapHeight,
                        networkEstimateKbps = networkEstimateKbps
                    )
                    val fbCaptions = buildCaptionTracks(fb.captions)
                    val fbHls = fb.hlsUrl?.takeIf { it.isNotBlank() }
                    extractionPath = NewPipeVideoExtractor.extractionPathFor(video.url)
                        ?: "IOS_PRODUCER_FALLBACK"
                    if (fbPreferred != null || fbHls != null) {
                        availableQualities = fbQualities
                        muxedQualities = fbMuxed
                        currentQuality = fbPreferred
                        hlsFallbackUrl = fbHls
                        availableAudioTracks = fbAudio
                        selectedAudioTrack = fbDefaultAudio
                        availableCaptionTracks = fbCaptions
                        val startedHls = fbHls != null && playHls(
                            hlsUrl = fbHls,
                            fallbackTrack = fbPreferred,
                            seekPos = seekPos,
                            shouldPlay = resume,
                            captionTracks = fbCaptions,
                            captionLanguage = selectedCaptionLanguage
                        )
                        if (!startedHls && fbPreferred != null) {
                            playMedia(
                                track = fbPreferred,
                                audio = fbDefaultAudio,
                                seekPos = seekPos,
                                shouldPlay = resume,
                                captionTracks = fbCaptions,
                                captionLanguage = selectedCaptionLanguage
                            )
                        }
                        if (startedHls || fbPreferred != null) {
                            isLoading = false
                            return@launch
                        }
                    }
                }
                isLoading = false
                isBuffering = false
                isPlaying = false
                errorMessage = playbackFailedText
            }
        } else {
            isLoading = false
            isBuffering = false
            isPlaying = false
            errorMessage = playbackFailedText
        }
    }

    fun seekBy(deltaMs: Long) {
        isEnded = false
        endedVideoUrl = null
        completionHandledUrl = null
        val player = activePlayer()
        val maxPosition = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, maxPosition)
        player.seekTo(target)
    }

    fun togglePlayback() {
        val player = activePlayer()
        if (isEnded) {
            player.seekTo(0L)
            player.play()
            isEnded = false
            endedVideoUrl = null
            completionHandledUrl = null
            historyWriterEpoch += 1
        } else if (player.isPlaying) {
            player.pause()
        } else {
            completionHandledUrl = null
            player.play()
            if (historyWriterJobRef[0] == null) {
                historyWriterEpoch += 1
            }
        }
    }

    fun toggleRepeat() {
        val nextMode = when (repeatMode) {
            PhoneRepeatMode.Off -> PhoneRepeatMode.One
            PhoneRepeatMode.One -> PhoneRepeatMode.Next
            PhoneRepeatMode.Next -> PhoneRepeatMode.Off
        }
        repeatMode = nextMode
        val messageRes = when (nextMode) {
            PhoneRepeatMode.Off -> R.string.player_repeat_off
            PhoneRepeatMode.One -> R.string.player_repeat_on
            PhoneRepeatMode.Next -> R.string.player_repeat_next
        }
        Toast.makeText(context, context.getString(messageRes), Toast.LENGTH_SHORT).show()
    }

    fun selectQuality(track: QualityTrack) {
        if (isCasting) return
        val resume = exoPlayer.isPlaying
        val position = exoPlayer.currentPosition
        val audio = if (track.isVideoOnly) selectedAudioTrack else null
        currentQuality = track
        playMedia(
            track = track,
            audio = audio,
            seekPos = position,
            shouldPlay = resume,
            captionTracks = availableCaptionTracks,
            captionLanguage = selectedCaptionLanguage
        )
        showQualitySheet = false
    }

    fun selectAudio(track: PlayerAudioTrack) {
        if (isCasting) return
        val videoOnlyQuality = availableQualities
            .filter { it.isVideoOnly }
            .maxByOrNull { it.height }
            ?: return
        val resume = exoPlayer.isPlaying
        val position = exoPlayer.currentPosition
        selectedAudioTrack = track
        currentQuality = videoOnlyQuality
        playMedia(
            track = videoOnlyQuality,
            audio = track,
            seekPos = position,
            shouldPlay = resume,
            captionTracks = availableCaptionTracks,
            captionLanguage = selectedCaptionLanguage
        )
    }

    fun setSleepTimer(minutes: Int?) {
        if (minutes == null) {
            sleepTimerMinutes = null
            sleepTimerEndAtMs = null
        } else {
            sleepTimerMinutes = minutes
            sleepTimerEndAtMs = System.currentTimeMillis() + minutes * 60_000L
            sleepTimerNowMs = System.currentTimeMillis()
        }
    }

    fun loadMoreSuggestions() {
        val source = suggestionsSource ?: return
        if (isLoadingMoreSuggestions) return
        isLoadingMoreSuggestions = true
        suggestionsLoadMoreError = false
        scope.launch {
            try {
                val header = suggestionsHeader ?: return@launch
                val page = NewPipeVideoExtractor.fetchMoreVideos(header, source)
                val additions = page.videos
                    .filterNot { it.videoUrl == video.url }
                    .map {
                        SuggestedVideoUi(
                            it.toStreamInfoItem(),
                            suggestedChannelUrl,
                            suggestedChannelAvatarUrl
                        )
                    }
                dynamicSuggestedVideos = (dynamicSuggestedVideos + additions)
                    .distinctBy { it.video.url }
                suggestionsSource = page.source
            } catch (e: Exception) {
                suggestionsLoadMoreError = true
            } finally {
                isLoadingMoreSuggestions = false
            }
        }
    }

    var sponsorSegments by remember { mutableStateOf<List<Pair<Long, Long>>>(emptyList()) }

    // عند تغيير الفيديو: إيقاف وتفريغ الفيديو القديم فوراً وإظهار مؤشرات التحميل
    LaunchedEffect(video.url) {
        // إيقاف تشغيل الفيديو القديم فوراً ومسح الذاكرة
        exoPlayer.stop()
        exoPlayer.clearMediaItems()

        isLoading = true
        isBuffering = true
        isEnded = false
        isSuggestionsLoading = true
        likeCount = -1L
        descriptionText = null
        isDescriptionLoading = true
        descriptionLoadFailed = false
        showDescription = false
        showQualitySheet = false
        showSettingsSheet = false
        endedVideoUrl = null
        completionHandledUrl = null
        suggestionsSource = null
        suggestionsHeader = null
        isLoadingMoreSuggestions = false
        suggestionsLoadMoreError = false
        dynamicSuggestedVideos = emptyList()
        currentChannelAvatarUrl = video.uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty()
        suggestedChannelAvatarUrl = ""
        availableQualities = emptyList()
        muxedQualities = emptyList()
        currentQuality = null
        hlsFallbackUrl = null
        triedHlsFallback = false
        usingHls = false
        extractionPath = "UNKNOWN"
        triedInnerTubeFallback = false
        errorMessage = null
        availableAudioTracks = emptyList()
        selectedAudioTrack = null
        availableCaptionTracks = emptyList()
        castMediaItem = null
        castStartPositionMs = 0L
        isCastConnecting = false
        isCastRetrying = false
        castRetryCount = 0
        // Reflect the actual cast player state when switching videos during an active cast session
        castShouldPlay = if (isCasting) remoteCastPlayer.playWhenReady else isPlaying
        lastCastPositionMs = 0L
        if (isCasting) {
            remoteCastPlayer.pause()
            isBuffering = true
        }

        val previousCaptionLanguage = selectedCaptionLanguage
        bestAutoplaySuggestion = null
        if (videoId.isNotBlank()) {
            sessionPlayedVideoIds.add(videoId)
        }
        val playedSnapshot = sessionPlayedVideoIds.toSet()
        val currentChannelKey = resolveChannelKey("", "", channelUrl)
            .ifBlank { channelUrl.ifBlank { video.uploaderUrl.orEmpty() } }
        var engineSuggestionsUsed = false
        val engineSuggestions = if (activeProfile != null) {
            val result = withContext(Dispatchers.Default) {
                val startedAt = SystemClock.elapsedRealtime()
                try {
                    val suggestionResult = suggestionRepository.suggest(
                        profileId = activeProfile.id,
                        currentVideoId = videoId,
                        currentChannelKey = currentChannelKey,
                        currentTitle = video.name,
                        currentDurationSeconds = video.duration.coerceAtLeast(0L),
                        currentPublishedAtEpochMs = -1L,
                        sessionPlayedVideoIds = playedSnapshot,
                        maxResults = 10
                    )
                    val elapsedMs = SystemClock.elapsedRealtime() - startedAt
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
                    val elapsedMs = SystemClock.elapsedRealtime() - startedAt
                    Log.w(
                        "OsraSuggest",
                        "ms=$elapsedMs failed error=${e::class.simpleName} fallback-to-legacy"
                    )
                    null
                }
            }
            if (result != null && result.items.isNotEmpty()) {
                engineSuggestionsUsed = true
                bestAutoplaySuggestion = result.bestForAutoplay
                    ?.toSuggestedVideoUi(currentChannelAvatarUrl)
                result.items.map { it.toSuggestedVideoUi(currentChannelAvatarUrl) }
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }
        if (engineSuggestionsUsed) {
            dynamicSuggestedVideos = engineSuggestions
            suggestionsSource = null
            suggestionsHeader = null
            isSuggestionsLoading = false
        }

        val cachedChildSuggestions = if (activeProfile != null && !engineSuggestionsUsed) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val channelKey = resolveChannelKey("", "", channelUrl)
                    val channelDao = database.channelDao()
                    val allowed = if (channelKey.isNotBlank()) {
                        videoLibraryDao.getVideosPaged(
                            channelKey = channelKey,
                            limit = 50,
                            offset = 0
                        )
                    } else emptyList()
                    allowed
                        .filter { cv ->
                            cv.deletedAt == null &&
                                cv.videoId != videoId &&
                                channelDao.isVideoBlocked(activeProfile.id, cv.videoId) == 0
                        }
                        .take(30)
                        .map { cv ->
                            val item = StreamInfoItem(
                                org.schabi.newpipe.extractor.ServiceList.YouTube.serviceId,
                                cv.videoUrl,
                                cv.title,
                                org.schabi.newpipe.extractor.stream.StreamType.VIDEO_STREAM
                            ).apply {
                                duration = cv.durationSeconds
                                uploaderName = cv.channelName
                                uploaderUrl = cv.channelUrl
                                viewCount = cv.viewCount
                                textualUploadDate = cv.uploadDateText
                                thumbnails = if (cv.thumbnailUrl.isNotBlank()) {
                                    listOf(
                                        org.schabi.newpipe.extractor.Image(
                                            cv.thumbnailUrl,
                                            0,
                                            0,
                                            org.schabi.newpipe.extractor.Image.ResolutionLevel.UNKNOWN
                                        )
                                    )
                                } else emptyList()
                            }
                            SuggestedVideoUi(item, cv.channelUrl, currentChannelAvatarUrl)
                        }
                }.getOrElse { emptyList() }
            }
        } else emptyList()

        if (cachedChildSuggestions.isNotEmpty()) {
            dynamicSuggestedVideos = cachedChildSuggestions
            isSuggestionsLoading = false
        }
        val useEngineSuggestions = engineSuggestionsUsed

        withContext(Dispatchers.IO) {
            if (sponsorBlockManager.isEnabled) {
                sponsorSegments = sponsorBlockManager.getSponsorSegments(videoId)
            }

            var videoDetails: VideoDetails? = null
            for (attempt in 1..3) {
                try {
                    videoDetails = NewPipeVideoExtractor.fetchVideoDetails(video.url)
                    if (videoDetails != null) break
                } catch (e: Exception) {
                    Log.e("OsraPlayer", "fetchVideoDetails attempt=$attempt failed for ${video.url}: ${e.javaClass.simpleName}: ${e.message}", e)
                    if (e is org.schabi.newpipe.extractor.exceptions.ExtractionException) {
                        break
                    }
                    delay(400)
                }
            }

            val details = videoDetails
            if (details != null) {
                val resolvedChannelAvatar = details.uploaderAvatarUrl.ifBlank {
                    details.uploaderUrl?.takeIf { it.isNotBlank() }?.let { uploaderUrl ->
                        runCatching {
                            NewPipeVideoExtractor.resolveChannel(uploaderUrl).avatarUrl
                        }.getOrDefault("")
                    }.orEmpty()
                }
                val loadedDescription = details.description
                    ?.let {
                        HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_LEGACY)
                            .toString()
                            .trim()
                    }
                val audioTracks = buildAudioTracks(details.audioStreams)
                val defaultAudio = audioTracks.firstOrNull { it.isOriginal }
                    ?: audioTracks.firstOrNull()
                val qualityTracks = PlaybackQualityPolicy.filterByCap(
                    buildQualityTracks(
                        context = context,
                        details = details,
                        includeVideoOnly = defaultAudio != null
                    ),
                    qualityCapHeight
                )
                val muxedOnlyTracks = PlaybackQualityPolicy.filterByCap(
                    buildQualityTracks(
                        context = context,
                        details = details,
                        includeVideoOnly = false
                    ),
                    qualityCapHeight
                )
                val captionTracks = buildCaptionTracks(details.captions)
                val preferred = PlaybackQualityPolicy.chooseStartTrack(
                    tracks = qualityTracks,
                    capHeight = qualityCapHeight,
                    networkEstimateKbps = networkEstimateKbps
                )
                val resolvedCaptionLanguage = previousCaptionLanguage?.takeIf { language ->
                    captionTracks.any { it.languageTag == language }
                }

                var nextSuggestionsSource: PageToken? = null
                var nextSuggestionsHeader: ChannelHeaderUi? = null
                var suggestionSourceUrl = channelUrl
                var loadedSuggestedChannelAvatarUrl = ""
                val newSuggestions = try {
                    if (activeProfile == null) {
                        // وضع الأب: استخدام مقترحات يوتيوب الحقيقية التابعة للفيديو
                        details.relatedVideos
                            .filterNot { it.videoUrl == video.url }
                            .map { item ->
                                val avatar = item.channelAvatarUrl.ifBlank {
                                    if (item.channelUrl == details.uploaderUrl) {
                                        resolvedChannelAvatar
                                    } else {
                                        ""
                                    }
                                }
                                SuggestedVideoUi(
                                    item.toStreamInfoItem(),
                                    item.channelUrl,
                                    avatar
                                )
                            }
                    } else if (useEngineSuggestions) {
                        emptyList()
                    } else {
                        // وضع الطفل: fallback القديم عند فشل/فراغ محرك الاقتراحات
                        val safeChannelUrl = details.uploaderUrl ?: channelUrl
                        val page = NewPipeVideoExtractor.fetchChannel(
                            safeChannelUrl,
                            includePlaylists = false
                        )
                        val channelAvatar = page.header.avatarUrl.ifBlank { resolvedChannelAvatar }
                        suggestionSourceUrl = safeChannelUrl
                        nextSuggestionsSource = page.source
                        nextSuggestionsHeader = page.header
                        loadedSuggestedChannelAvatarUrl = channelAvatar
                        page.videos
                            .filterNot { it.videoUrl == video.url }
                            .map {
                                SuggestedVideoUi(
                                    it.toStreamInfoItem(),
                                    safeChannelUrl,
                                    channelAvatar
                                )
                            }
                    }
                } catch (e: Exception) {
                    emptyList()
                }

                val savedHistory = if (initialPositionMs <= 0L && videoId.isNotBlank()) {
                    watchHistoryDao.getEntry(activeProfile?.id ?: "", videoId)
                } else null
                val resolvedSeekPosition = if (savedHistory != null) {
                    val savedDurationSeconds = savedHistory.durationSeconds.takeIf { it > 0L } ?: video.duration
                    resolveResumePositionMs(
                        lastPositionMs = savedHistory.lastPositionMs,
                        durationMs = savedDurationSeconds * 1000L,
                    )
                } else if (initialPositionMs > 0L) {
                    resolveResumePositionMs(
                        lastPositionMs = initialPositionMs,
                        durationMs = video.duration.coerceAtLeast(0L) * 1000L,
                    )
                } else {
                    0L
                }

                withContext(Dispatchers.Main) {
                    initialSeekPosition = resolvedSeekPosition
                    availableQualities = qualityTracks
                    muxedQualities = muxedOnlyTracks
                    currentQuality = preferred
                    hlsFallbackUrl = details.hlsUrl?.takeIf { it.isNotBlank() }
                    availableAudioTracks = audioTracks
                    selectedAudioTrack = defaultAudio
                    availableCaptionTracks = captionTracks
                    selectedCaptionLanguage = resolvedCaptionLanguage
                    currentChannelAvatarUrl = resolvedChannelAvatar.ifBlank { currentChannelAvatarUrl }
                    if (newSuggestions.isNotEmpty()) {
                        dynamicSuggestedVideos = newSuggestions
                    }
                    suggestedChannelUrl = suggestionSourceUrl
                    suggestedChannelAvatarUrl = loadedSuggestedChannelAvatarUrl
                    suggestionsSource = nextSuggestionsSource
                    suggestionsHeader = nextSuggestionsHeader
                    isSuggestionsLoading = false
                    likeCount = details.likeCount
                    descriptionText = loadedDescription
                    isDescriptionLoading = false
                    descriptionLoadFailed = false
                    extractionPath = NewPipeVideoExtractor.extractionPathFor(video.url) ?: "UNKNOWN"
                    val builtCastItem = buildCastMediaItem(
                        video = video,
                        displayTitle = displayTitle,
                        details = details
                    )
                    castMediaItem = builtCastItem
                    // If already casting but no compatible stream was found, end the session now
                    if (isCasting && builtCastItem == null) {
                        Toast.makeText(context, castUnavailableText, Toast.LENGTH_SHORT).show()
                        Cast.getSingletonInstance(context).endCurrentSession(true)
                    }
                    val hlsUrl = details.hlsUrl?.takeIf { it.isNotBlank() }
                    val startedHls = hlsUrl != null && playHls(
                        hlsUrl = hlsUrl,
                        fallbackTrack = preferred,
                        seekPos = initialSeekPosition,
                        shouldPlay = isPlayerActive,
                        captionTracks = captionTracks,
                        captionLanguage = resolvedCaptionLanguage
                    )
                    if (startedHls) {
                        isLoading = false
                    } else if (preferred != null) {
                        playMedia(
                            track = preferred,
                            audio = defaultAudio,
                            seekPos = initialSeekPosition,
                            shouldPlay = isPlayerActive,
                            captionTracks = captionTracks,
                            captionLanguage = resolvedCaptionLanguage
                        )
                        isLoading = false
                    } else {
                        Log.e("OsraPlayer", "No playable stream found for ${video.url} (videoStreams=${details.videoStreams.size}, videoOnly=${details.videoOnlyStreams.size}, audio=${details.audioStreams.size}, hls=${details.hlsUrl})")
                        errorMessage = noStreamText
                        isLoading = false
                    }
                }
            } else {
                withContext(Dispatchers.Main) {
                    errorMessage = playbackFailedText
                    isLoading = false
                    isSuggestionsLoading = false
                    isDescriptionLoading = false
                    descriptionLoadFailed = true
                }
            }
        }
    }

    // Load media into remoteCastPlayer once isCasting is true and castMediaItem is ready.
    // Using (isCasting, castMediaItem, video.url) as keys avoids unnecessary re-runs on isLoading.
    LaunchedEffect(isCasting, castMediaItem, video.url) {
        if (!isCasting) return@LaunchedEffect
        // Return early and wait — castMediaItem will become non-null after stream info loads
        val item = castMediaItem ?: return@LaunchedEffect
        Log.d("Cast", "Loading media into cast player: ${item.localConfiguration?.uri}")
        remoteCastPlayer.setMediaItem(item, castStartPositionMs.coerceAtLeast(0L))
        remoteCastPlayer.prepare()
        remoteCastPlayer.playWhenReady = castShouldPlay && currentIsPlayerActive
    }

    LaunchedEffect(video.url, isLoading, isPlayerActive, isCasting) {
        if (!isLoading && isPlayerActive) {
            while (isActive) {
                delay(500)
                val player = activePlayer()
                val position = player.currentPosition.coerceAtLeast(0L)
                val playerDuration = player.duration
                currentPositionMs = position
                if (isCasting && playerDuration > 0) {
                    lastCastPositionMs = position
                }
                durationMs = if (playerDuration > 0) playerDuration else 1L
                savePlaybackPosition()

                if (player.isPlaying) {
                    activeProfile?.let { prof ->
                        val elapsedNow = SystemClock.elapsedRealtime()
                        if (watchTickState[0] == 0L) {
                            watchTickState[0] = elapsedNow
                        }
                        val elapsedMs = elapsedNow - watchTickState[0]
                        if (elapsedMs >= 1000L) {
                            val elapsedSeconds = elapsedMs / 1000L
                            watchTickState[0] += elapsedSeconds * 1000L
                            timeLimitManager.addWatchedSeconds(prof.id, elapsedSeconds)
                        }
                        if (timeLimitManager.hasReachedLimit(prof.id, prof.dailyLimitMinutes, prof.timeLimitEnabled)) {
                            player.pause()
                            onTimeLimitReached()
                        }
                    }

                    val segment = sponsorSegments.firstOrNull { position in it.first until it.second }
                    if (segment != null) {
                        player.seekTo(segment.second + 100)
                        Toast.makeText(context, sponsorSkippedText, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    watchTickState[0] = 0L
                }
            }
        }
    }

    val fallbackPosterUrl = remember(video.url) {
        val vid = video.url.substringAfter("v=").substringBefore("&")
        if (vid.isNotBlank()) "https://i.ytimg.com/vi/$vid/hqdefault.jpg" else null
    }
    val posterUrl = video.thumbnails.maxByOrNull { it.width }?.url ?: fallbackPosterUrl

    AutoLoadMoreEffect(
        enabled = suggestionsSource != null &&
            !isLoadingMoreSuggestions &&
            !isSuggestionsLoading &&
            !suggestionsLoadMoreError &&
            dynamicSuggestedVideos.isNotEmpty(),
        itemCount = dynamicSuggestedVideos.size,
        isNearEnd = {
            val lastVisible = suggestionsListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= dynamicSuggestedVideos.size - 3
        },
        onLoadMore = ::loadMoreSuggestions
    )

    // Show cast button while loading (optimistic) or when a valid cast stream is available
    val castMediaAvailable = isLoading || castMediaItem != null

    Scaffold(containerColor = if (isFullscreen) BgDark else BgCream) { innerPadding ->
        if (isFullscreen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgDark)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        areControlsVisible = !areControlsVisible
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                        }
                    },
                    update = { view ->
                        view.player = if (isCasting || isCastConnecting) null else exoPlayer
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (isCasting || isCastConnecting) {
                    CastingOverlay(
                        posterUrl = posterUrl,
                        isBuffering = isBuffering || isCastRetrying,
                        isReconnecting = isCastReconnecting,
                        isConnecting = isCastConnecting,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = posterUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CoralAccent, strokeWidth = 3.dp)
                        }
                    }
                } else if (isBuffering) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CoralAccent, strokeWidth = 3.dp)
                    }
                } else if (errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.75f))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = Color.White,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = areControlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    PlayerControlsOverlay(
                        isFullscreen = true,
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        isBuffering = isBuffering,
                        isEnded = showReplay,
                        isCasting = isCasting,
                        isCastAllowed = isCastAllowed,
                        castMediaAvailable = castMediaAvailable,
                        currentPositionMs = currentPositionMs,
                        durationMs = durationMs,
                        videoTitle = displayTitle,
                        onTitleClick = { showDescription = true },
                        hasPlaylist = playlistVideos.isNotEmpty(),
                        canGoPrevious = playlistIndex > 0,
                        canGoNext = playlistIndex in 0 until playlistVideos.lastIndex,
                        onBack = { isFullscreen = false },
                        qualityLabel = if (isCasting) null else currentQuality?.label,
                        onQuality = { showQualitySheet = true },
                        repeatMode = repeatMode,
                        onToggleRepeat = { toggleRepeat() },
                        onSettings = { showSettingsSheet = true },
                        onTogglePlayback = { togglePlayback() },
                        onSeekBackward = { seekBy(-10_000) },
                        onSeekForward = { seekBy(10_000) },
                        onSeekTo = { ratio ->
                            isEnded = false
                            endedVideoUrl = null
                            completionHandledUrl = null
                            activePlayer().seekTo((ratio * durationMs).toLong())
                        },
                        onPrevious = {
                            savePlaybackPosition()
                            onPlaylistPrevious?.invoke()
                        },
                        onNext = {
                            savePlaybackPosition()
                            onPlaylistNext?.invoke()
                        },
                        onToggleFullscreen = { isFullscreen = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(BgDark)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            areControlsVisible = !areControlsVisible
                        }
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = false
                            }
                        },
                        update = { view ->
                            view.player = if (isCasting || isCastConnecting) null else exoPlayer
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isCasting || isCastConnecting) {
                        CastingOverlay(
                            posterUrl = posterUrl,
                            isBuffering = isBuffering || isCastRetrying,
                            isReconnecting = isCastReconnecting,
                            isConnecting = isCastConnecting,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (isLoading) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = posterUrl,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = CoralAccent, strokeWidth = 3.dp)
                            }
                        }
                    } else if (isBuffering) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = CoralAccent, strokeWidth = 3.dp)
                        }
                    } else if (errorMessage != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.75f))
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = Color.White,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = areControlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        PlayerControlsOverlay(
                            isFullscreen = false,
                            isPlaying = isPlaying,
                            isLoading = isLoading,
                            isBuffering = isBuffering,
                            isEnded = showReplay,
                            isCasting = isCasting,
                            isCastAllowed = isCastAllowed,
                            castMediaAvailable = castMediaAvailable,
                            currentPositionMs = currentPositionMs,
                            durationMs = durationMs,
                            videoTitle = displayTitle,
                            onTitleClick = { showDescription = true },
                            hasPlaylist = playlistVideos.isNotEmpty(),
                            canGoPrevious = playlistIndex > 0,
                            canGoNext = playlistIndex in 0 until playlistVideos.lastIndex,
                            onBack = onClose,
                            qualityLabel = if (isCasting) null else currentQuality?.label,
                            onQuality = { showQualitySheet = true },
                            repeatMode = repeatMode,
                            onToggleRepeat = { toggleRepeat() },
                            onSettings = { showSettingsSheet = true },
                            onTogglePlayback = { togglePlayback() },
                            onSeekBackward = { seekBy(-10_000) },
                            onSeekForward = { seekBy(10_000) },
                            onSeekTo = { ratio ->
                                isEnded = false
                                endedVideoUrl = null
                                completionHandledUrl = null
                                activePlayer().seekTo((ratio * durationMs).toLong())
                            },
                            onPrevious = {
                                savePlaybackPosition()
                                onPlaylistPrevious?.invoke()
                            },
                            onNext = {
                                savePlaybackPosition()
                                onPlaylistNext?.invoke()
                            },
                            onToggleFullscreen = { isFullscreen = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = displayTitle,
                        modifier = Modifier.clickable { showDescription = true },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 2
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    enabled = onOpenChannel != null && channelUrl.isNotBlank()
                                ) {
                                    savePlaybackPosition()
                                    onOpenChannel?.invoke(
                                        ChannelTarget(
                                            channelUrl = channelUrl,
                                            channelName = video.uploaderName.orEmpty(),
                                            avatarUrl = currentChannelAvatarUrl,
                                            subscriberCount = -1
                                        )
                                    )
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChannelAvatar(
                                imageUrl = currentChannelAvatarUrl,
                                name = video.uploaderName.orEmpty(),
                                size = 32.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = video.uploaderName.orEmpty(),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }

                        if (activeProfile != null) {
                            Spacer(modifier = Modifier.width(10.dp))

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isLiked) CoralAccent.copy(alpha = 0.14f) else BgWhite)
                                    .clickable {
                                        scope.launch {
                                            if (isLiked) {
                                                videoLibraryDao.deleteFavorite(videoId, favoriteProfileId)
                                            } else {
                                                videoLibraryDao.upsertFavorite(
                                                    FavoriteVideo(
                                                        videoId = videoId,
                                                        profileId = favoriteProfileId,
                                                        title = displayTitle,
                                                        channelName = video.uploaderName.orEmpty(),
                                                        channelUrl = channelUrl,
                                                        thumbnailUrl = video.thumbnails
                                                            .maxByOrNull { it.width }?.url.orEmpty(),
                                                        durationSeconds = video.duration
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (isLiked) R.drawable.ic_favorite else R.drawable.ic_favorite_border
                                    ),
                                    contentDescription = null,
                                    tint = if (isLiked) CoralAccent else TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isLiked) {
                                        stringResource(id = R.string.liked)
                                    } else {
                                        stringResource(id = R.string.like)
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLiked) CoralAccent else TextSecondary
                                )
                                if (displayedLikeCount >= 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = formatCompactCount(displayedLikeCount),
                                        fontSize = 12.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }

                if (playlistVideos.isNotEmpty()) {
                    PlayerContentTabs(
                        selectedTab = selectedContentTab,
                        onSelect = { selectedContentTab = it },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                HorizontalDivider(color = BorderNeutral.copy(alpha = 0.5f))

                Box(modifier = Modifier.weight(1f)) {
                    if (playlistVideos.isNotEmpty() && selectedContentTab == PlayerContentTab.PLAYLIST) {
                        PlaylistQueuePanel(
                            videos = playlistVideos,
                            currentIndex = playlistIndex,
                            currentVideoUrl = video.url,
                            currentChannelUrl = channelUrl,
                            currentChannelAvatarUrl = currentChannelAvatarUrl,
                            onSelect = { index ->
                                savePlaybackPosition()
                                onPlaylistSelected(index)
                            }
                        )
                    } else if (isSuggestionsLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = BlueButton, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(id = R.string.loading_suggestions),
                                    fontSize = 13.sp,
                                    color = TextMuted
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = suggestionsListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(dynamicSuggestedVideos) { suggested ->
                                SuggestedVideoRowCard(
                                    video = suggested.video,
                                    channelAvatarUrl = suggested.channelAvatarUrl,
                                    onClick = {
                                        // الضغط يوقف القديم فوراً ويبدأ الجديد
                                        onSelectSuggestedVideo(suggested.video, suggested.channelUrl)
                                    }
                                )
                            }

                            if (suggestionsSource != null || isLoadingMoreSuggestions) {
                                item {
                                    LoadMoreButton(
                                        isLoading = isLoadingMoreSuggestions,
                                        onClick = ::loadMoreSuggestions
                                    )
                                }
                            }

                            if (suggestionsLoadMoreError && !isLoadingMoreSuggestions) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TextButton(onClick = ::loadMoreSuggestions) {
                                            Text(
                                                text = stringResource(id = R.string.retry),
                                                color = BlueButton,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDescription) {
        VideoDescriptionSheet(
            title = displayTitle,
            description = descriptionText,
            isLoading = isDescriptionLoading,
            loadFailed = descriptionLoadFailed,
            onDismiss = { showDescription = false }
        )
    }

    if (showQualitySheet) {
        QualityBottomSheet(
            availableQualities = availableQualities,
            currentQuality = currentQuality,
            onSelectQuality = ::selectQuality,
            onDismiss = { showQualitySheet = false }
        )
    }

    if (showSettingsSheet) {
        PlayerSettingsSheet(
            playbackSpeed = if (isCasting) 1f else playbackSpeed,
            speedSelectable = !isCasting,
            audioTracks = availableAudioTracks,
            selectedAudioTrack = selectedAudioTrack,
            audioSelectable = audioSelectable && !isCasting,
            captionTracks = availableCaptionTracks,
            selectedCaptionLanguage = selectedCaptionLanguage,
            captionsSelectable = captionsSelectable && !isCasting,
            sleepTimerMinutes = sleepTimerMinutes,
            sleepTimerRemainingMs = sleepTimerRemainingMs,
            onSpeedSelected = { if (!isCasting) playbackSpeed = it },
            onAudioSelected = ::selectAudio,
            onCaptionSelected = { if (!isCasting) selectedCaptionLanguage = it },
            onSleepTimerSelected = ::setSleepTimer,
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun CastingOverlay(
    posterUrl: String?,
    isBuffering: Boolean,
    isReconnecting: Boolean,
    isConnecting: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color.Black)) {
        if (posterUrl != null) {
            AsyncImage(
                model = posterUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isBuffering || isConnecting) {
                    CircularProgressIndicator(color = CoralAccent, strokeWidth = 3.dp)
                }
                Spacer(modifier = Modifier.height(16.dp))
                val stringRes = when {
                    isConnecting -> R.string.cast_connecting
                    isReconnecting -> R.string.cast_reconnecting
                    isBuffering -> R.string.cast_buffering
                    else -> R.string.casting_to_tv
                }
                Text(
                    text = stringResource(id = stringRes),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite
                )
            }
        }
    }
}

private fun buildCastMediaItem(
    video: StreamInfoItem,
    displayTitle: String,
    details: VideoDetails
): MediaItem? {
    val videoId = video.url.substringAfter("v=", "").substringBefore("&")
    val artworkUrl = video.thumbnails.maxByOrNull { it.width }?.url
        ?: videoId.takeIf { it.isNotBlank() }?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    val metadataBuilder = MediaMetadata.Builder().setTitle(displayTitle)
    if (!artworkUrl.isNullOrBlank()) {
        metadataBuilder.setArtworkUri(Uri.parse(artworkUrl))
    }
    val metadata = metadataBuilder.build()

    // Strategy 1: Best muxed H.264/AVC stream at or below 1080p (typically 720p or 360p).
    // Standalone progressive MP4 (H.264 + AAC) is natively supported by Chromecast
    // without requiring specific request headers or custom Web Receivers.
    val muxedStream = details.videoStreams
        .filterNot { it.isVideoOnly }
        .filter { stream ->
            val codec = stream.codec?.lowercase(Locale.ROOT).orEmpty()
            // Accept AVC/H.264 explicitly, or streams with no codec info (assume compatible)
            (codec.startsWith("avc") || codec.startsWith("h264") || codec.isBlank()) &&
                stream.height <= 1080
        }
        .maxByOrNull { it.height }

    if (muxedStream != null) {
        Log.d("Cast", "buildCastMediaItem: using muxed stream codec=${muxedStream.codec}, height=${muxedStream.height}p")
        return MediaItem.Builder()
            .setUri(Uri.parse(muxedStream.url))
            .setMimeType(MimeTypes.VIDEO_MP4)
            .setMediaMetadata(metadata)
            .build()
    }

    // Strategy 2: HLS — use as fallback (e.g. for live streams)
    val hlsUrl = details.hlsUrl?.takeIf { it.isNotBlank() }
    if (hlsUrl != null) {
        Log.d("Cast", "buildCastMediaItem: using HLS fallback")
        return MediaItem.Builder()
            .setUri(Uri.parse(hlsUrl))
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .setMediaMetadata(metadata)
            .build()
    }

    Log.w("Cast", "buildCastMediaItem: no compatible stream found (no H.264 muxed \u22641080p, no HLS)")
    return null
}

private fun buildAudioTracks(streams: List<AudioStreamInfo>): List<PlayerAudioTrack> {
    return streams
        .filter { PlayerCodecSupport.isAudioSupported(it.codec) }
        .groupBy { it.groupKey() }
        .mapNotNull { (key, group) ->
            val best = group.maxByOrNull { it.averageBitrate } ?: return@mapNotNull null
            val isOriginal = best.trackKind == null ||
                best.trackKind == AudioTrackKind.ORIGINAL
            PlayerAudioTrack(
                id = key,
                label = best.trackName.orEmpty(),
                languageTag = best.languageTag,
                url = best.url,
                codec = best.codec,
                bitrate = best.averageBitrate,
                isOriginal = isOriginal
            )
        }
        .sortedWith(
            compareByDescending<PlayerAudioTrack> { it.isOriginal }
                .thenBy { it.label.lowercase(Locale.ROOT) }
        )
}

private fun buildQualityTracks(
    context: Context,
    details: VideoDetails,
    includeVideoOnly: Boolean
): List<QualityTrack> {
    val videoOnly = if (includeVideoOnly) {
        details.videoOnlyStreams
            .filter { stream ->
                PlayerCodecSupport.isVideoSupported(
                    context = context,
                    codec = stream.codec,
                    width = stream.width,
                    height = stream.height,
                    frameRate = stream.fps
                )
            }
            .groupBy { it.qualityLabel() }
            .mapNotNull { (label, streams) ->
                val best = streams.maxWithOrNull(
                    compareBy<VideoStreamInfo> { it.codecPriority() }
                        .thenBy { it.bitrate }
                ) ?: return@mapNotNull null
                QualityTrack(
                    label = label,
                    videoUrl = best.url,
                    width = best.width,
                    height = best.height,
                    codec = best.codec,
                    isVideoOnly = true,
                    bitrateKbps = best.bitrate / 1000
                )
            }
    } else {
        emptyList()
    }

    val muxed = details.videoStreams
        .filter { stream ->
            PlayerCodecSupport.isVideoSupported(
                context = context,
                codec = stream.codec,
                width = stream.width,
                height = stream.height,
                frameRate = stream.fps
            )
        }
        .groupBy { it.qualityLabel() }
        .mapNotNull { (label, streams) ->
            val best = streams.maxWithOrNull(
                compareBy<VideoStreamInfo> { it.codecPriority() }
                    .thenBy { it.bitrate }
            ) ?: return@mapNotNull null
            QualityTrack(
                label = label,
                videoUrl = best.url,
                width = best.width,
                height = best.height,
                codec = best.codec,
                isVideoOnly = false,
                bitrateKbps = best.bitrate / 1000
            )
        }

    return (videoOnly + muxed)
        .distinctBy { it.label }
        .sortedByDescending { it.height }
}

private fun buildCaptionTracks(captions: List<CaptionStreamInfo>): List<PlayerCaptionTrack> {
    return captions
        .filter { caption ->
            val mimeType = caption.mimeType ?: return@filter false
            !caption.languageTag.isNullOrBlank() &&
                caption.url.isNotBlank() &&
                (mimeType == "application/ttml+xml" || mimeType == "text/vtt")
        }
	.groupBy { it.languageTag.orEmpty().lowercase(Locale.ROOT) }        
        .mapNotNull { (languageTag, group) ->
            val selected = group.firstOrNull { !it.isAutoGenerated } ?: group.first()
            val mimeType = selected.mimeType ?: return@mapNotNull null
            PlayerCaptionTrack(
                languageTag = languageTag,
                label = selected.displayLanguageName
                    ?.takeIf { it.isNotBlank() }
                    ?: languageTag,
                url = selected.url,
                mimeType = mimeType,
                isAutoGenerated = selected.isAutoGenerated
            )
        }
        .sortedBy { it.label.lowercase(Locale.ROOT) }
}

private fun AudioStreamInfo.groupKey(): String {
    return trackId?.takeIf { it.isNotBlank() }
        ?: listOfNotNull(
            trackKind?.name,
            trackName?.takeIf { it.isNotBlank() },
            languageTag
        ).joinToString("|").ifBlank { "original" }
}

private fun VideoStreamInfo.qualityLabel(): String {
    return resolutionLabel?.takeIf { it.isNotBlank() } ?: "${height}p"
}

private fun VideoStreamInfo.codecPriority(): Int {
    val normalized = codec?.lowercase(Locale.ROOT).orEmpty()
    return when {
        normalized.startsWith("avc") || normalized.startsWith("hvc") -> 3
        normalized.startsWith("vp9") -> 2
        normalized.startsWith("vp8") -> 1
        else -> 0
    }
}
