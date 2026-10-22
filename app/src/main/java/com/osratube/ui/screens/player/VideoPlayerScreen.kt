package com.osratube.ui.screens.player

import android.content.pm.ActivityInfo
import android.net.Uri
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.osratube.R
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.model.PlayerAudioTrack
import com.osratube.core.model.PlayerCaptionTrack
import com.osratube.core.model.QualityTrack
import com.osratube.core.player.PlayerCodecSupport
import com.osratube.core.util.extractVideoId
import com.osratube.core.util.findActivity
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.FavoriteVideo
import com.osratube.data.local.AppDatabase
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.extractor.AppDownloader
import com.osratube.extractor.ChannelVideoPager
import com.osratube.extractor.ChannelVideoSource
import com.osratube.extractor.YouTubeExtractorHelper
import com.osratube.ui.components.AutoLoadMoreEffect
import com.osratube.ui.components.LoadMoreButton
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.screens.parent.childdetails.components.ChannelAvatar
import com.osratube.ui.screens.parent.childdetails.components.formatCompactCount
import com.osratube.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.SubtitlesStream
import org.schabi.newpipe.extractor.stream.VideoStream
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    video: StreamInfoItem,
    channelUrl: String,
    activeProfile: ChildProfile?,
    sponsorBlockManager: SponsorBlockManager,
    timeLimitManager: TimeLimitManager,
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

    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var playbackSpeed by rememberSaveable { mutableStateOf(1f) }
    var isLooping by rememberSaveable { mutableStateOf(false) }
    var sleepTimerMinutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var sleepTimerEndAtMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var sleepTimerNowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isEnded by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(1L) }

    var availableQualities by remember { mutableStateOf<List<QualityTrack>>(emptyList()) }
    var currentQuality by remember { mutableStateOf<QualityTrack?>(null) }
    var availableAudioTracks by remember { mutableStateOf<List<PlayerAudioTrack>>(emptyList()) }
    var selectedAudioTrack by remember { mutableStateOf<PlayerAudioTrack?>(null) }
    var availableCaptionTracks by remember { mutableStateOf<List<PlayerCaptionTrack>>(emptyList()) }
    var selectedCaptionLanguage by rememberSaveable { mutableStateOf<String?>(null) }

    var dynamicSuggestedVideos by remember { mutableStateOf<List<Pair<StreamInfoItem, String>>>(emptyList()) }
    var isSuggestionsLoading by remember { mutableStateOf(true) }
    var suggestionsSource by remember(video.url) { mutableStateOf<ChannelVideoSource?>(null) }
    var suggestedChannelUrl by remember(video.url) { mutableStateOf(channelUrl) }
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
    val keepScreenOn = isPlayerActive && (isLoading || isBuffering || isPlaying)
    var likeCount by remember(video.url) { mutableStateOf(-1L) }
    val videoId = remember(video.url) { extractVideoId(video.url) }
    val displayTitle = rememberOriginalVideoTitle(videoId, video.name)
    var descriptionText by remember(video.url) { mutableStateOf<String?>(null) }
    var isDescriptionLoading by remember(video.url) { mutableStateOf(true) }
    var descriptionLoadFailed by remember(video.url) { mutableStateOf(false) }
    var showDescription by remember(video.url) { mutableStateOf(false) }
    val initialSeekPosition = remember(video.url) { initialPositionMs }
    val hasNextPlaylistVideo = playlistVideos.isNotEmpty() && playlistIndex in 0 until playlistVideos.lastIndex
    val showReplay = isEnded && !hasNextPlaylistVideo
    val sleepTimerRemainingMs = sleepTimerEndAtMs?.let {
        (it - sleepTimerNowMs).coerceAtLeast(0L)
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
    val currentIsLooping by rememberUpdatedState(isLooping)
    val currentOnPlaybackPositionChanged by rememberUpdatedState(onPlaybackPositionChanged)
    val currentOnPlaylistAdvance by rememberUpdatedState(onPlaylistAdvance)
    var endedVideoUrl by remember { mutableStateOf<String?>(null) }

    val dataSourceFactory = remember {
        DefaultHttpDataSource.Factory()
            .setUserAgent(AppDownloader.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
    }
    val mediaSourceFactory = remember(context, dataSourceFactory) {
        DefaultMediaSourceFactory(dataSourceFactory)
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = (playbackState == Player.STATE_BUFFERING)
                    if (playbackState == Player.STATE_ENDED) {
                        isEnded = true
                        val url = currentVideoUrl
                        if (!currentIsLooping && endedVideoUrl != url) {
                            endedVideoUrl = url
                            currentOnPlaylistAdvance?.invoke()
                        }
                    } else if (playbackState == Player.STATE_READY ||
                        playbackState == Player.STATE_BUFFERING
                    ) {
                        isEnded = false
                    }
                }
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }
            })
        }
    }

    fun savePlaybackPosition() {
        currentOnPlaybackPositionChanged(video.url, exoPlayer.currentPosition)
    }

    val sponsorSkippedText = stringResource(id = R.string.sponsorblock_skipped)
    val noStreamText = stringResource(id = R.string.no_stream_available)
    val playbackFailedText = stringResource(id = R.string.video_playback_failed)
    val sleepTimerFinishedText = stringResource(id = R.string.sleep_timer_finished)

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
            exoPlayer.play()
        } else {
            savePlaybackPosition()
            exoPlayer.pause()
            isFullscreen = false
        }
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(isLooping) {
        exoPlayer.repeatMode = if (isLooping) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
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
                exoPlayer.pause()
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
        if (languageTag != null) {
            builder.setPreferredTextLanguage(languageTag)
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    LaunchedEffect(selectedCaptionLanguage, availableCaptionTracks) {
        applyCaptionSelection(selectedCaptionLanguage)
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

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(track.videoUrl))
            .setSubtitleConfigurations(buildCaptionConfigurations(captionTracks))
            .build()
        val videoSource = mediaSourceFactory.createMediaSource(mediaItem)

        val mediaSource = if (track.isVideoOnly && audio != null) {
            val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(audio.url))
            MergingMediaSource(videoSource, audioSource)
        } else {
            videoSource
        }

        applyCaptionSelection(captionLanguage)
        exoPlayer.setMediaSource(mediaSource, seekPos.coerceAtLeast(0L))
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = shouldPlay && currentIsPlayerActive
    }

    fun seekBy(deltaMs: Long) {
        isEnded = false
        endedVideoUrl = null
        val maxPosition = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, maxPosition)
        exoPlayer.seekTo(target)
    }

    fun togglePlayback() {
        if (isEnded) {
            exoPlayer.seekTo(0L)
            exoPlayer.play()
            isEnded = false
            endedVideoUrl = null
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    fun toggleLoop() {
        val enabling = !isLooping
        isLooping = enabling
        if (enabling && isEnded) {
            endedVideoUrl = null
            isEnded = false
            exoPlayer.seekTo(0L)
            exoPlayer.play()
        }
    }

    fun selectQuality(track: QualityTrack) {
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
                val (newVideos, nextSource) = ChannelVideoPager.fetchMore(source)
                val additions = newVideos
                    .filterNot { it.url == video.url }
                    .map { it to suggestedChannelUrl }
                dynamicSuggestedVideos = (dynamicSuggestedVideos + additions)
                    .distinctBy { it.first.url }
                suggestionsSource = nextSource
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
        suggestionsSource = null
        isLoadingMoreSuggestions = false
        suggestionsLoadMoreError = false
        dynamicSuggestedVideos = emptyList()
        availableQualities = emptyList()
        currentQuality = null
        availableAudioTracks = emptyList()
        selectedAudioTrack = null
        availableCaptionTracks = emptyList()

        val previousCaptionLanguage = selectedCaptionLanguage

        withContext(Dispatchers.IO) {
            if (sponsorBlockManager.isEnabled) {
                sponsorSegments = sponsorBlockManager.getSponsorSegments(videoId)
            }

            var streamInfo: StreamInfo? = null
            for (attempt in 1..3) {
                try {
                    streamInfo = StreamInfo.getInfo(ServiceList.YouTube, video.url)
                    if (streamInfo != null) break
                } catch (e: Exception) {
                    delay(400)
                }
            }

            if (streamInfo != null) {
                val loadedDescription = streamInfo.description?.content
                    ?.let {
                        HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_LEGACY)
                            .toString()
                            .trim()
                    }
                val audioTracks = buildAudioTracks(streamInfo.audioStreams)
                val defaultAudio = audioTracks.firstOrNull { it.isOriginal }
                    ?: audioTracks.firstOrNull()
                val qualityTracks = buildQualityTracks(
                    streamInfo = streamInfo,
                    includeVideoOnly = defaultAudio != null
                )
                val captionTracks = buildCaptionTracks(streamInfo.subtitles)
                val preferred = qualityTracks.firstOrNull {
                    it.isVideoOnly && it.height == 720
                } ?: qualityTracks.firstOrNull { it.height == 720 }
                    ?: qualityTracks.firstOrNull { it.isVideoOnly }
                    ?: qualityTracks.firstOrNull()
                val resolvedCaptionLanguage = previousCaptionLanguage?.takeIf { language ->
                    captionTracks.any { it.languageTag == language }
                }

                var nextSuggestionsSource: ChannelVideoSource? = null
                var suggestionSourceUrl = channelUrl
                val newSuggestions = try {
                    if (activeProfile == null) {
                        // وضع الأب: استخدام مقترحات يوتيوب الحقيقية التابعة للفيديو
                        streamInfo.relatedItems
                            .filterIsInstance<StreamInfoItem>()
                            .filterNot { YouTubeExtractorHelper.isShortVideo(it) || it.url == video.url }
                            .map { it to (it.url) }
                    } else {
                        // وضع الطفل: جلب الفيديوهات المعتمدة من قناة الفيديو
                        val safeChannelUrl = streamInfo.uploaderUrl ?: channelUrl
                        val page = ChannelVideoPager.fetchInitial(
                            safeChannelUrl,
                            includePlaylists = false
                        )
                        suggestionSourceUrl = safeChannelUrl
                        nextSuggestionsSource = page.source
                        page.videos
                            .filterNot { it.url == video.url }
                            .map { it to safeChannelUrl }
                    }
                } catch (e: Exception) {
                    emptyList()
                }

                withContext(Dispatchers.Main) {
                    availableQualities = qualityTracks
                    currentQuality = preferred
                    availableAudioTracks = audioTracks
                    selectedAudioTrack = defaultAudio
                    availableCaptionTracks = captionTracks
                    selectedCaptionLanguage = resolvedCaptionLanguage
                    dynamicSuggestedVideos = newSuggestions
                    suggestedChannelUrl = suggestionSourceUrl
                    suggestionsSource = nextSuggestionsSource
                    isSuggestionsLoading = false
                    likeCount = streamInfo.likeCount
                    descriptionText = loadedDescription
                    isDescriptionLoading = false
                    descriptionLoadFailed = false
                    if (preferred != null) {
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

    LaunchedEffect(video.url, isLoading, isPlayerActive) {
        if (!isLoading && isPlayerActive) {
            while (isActive) {
                delay(500)
                currentPositionMs = exoPlayer.currentPosition
                durationMs = if (exoPlayer.duration > 0) exoPlayer.duration else 1L
                savePlaybackPosition()

                if (exoPlayer.isPlaying) {
                    activeProfile?.let { prof ->
                        timeLimitManager.addWatchedSeconds(prof.id, 1)
                        if (timeLimitManager.hasReachedLimit(prof.id, prof.dailyLimitMinutes, prof.timeLimitEnabled)) {
                            exoPlayer.pause()
                            onTimeLimitReached()
                        }
                    }

                    val currentPos = exoPlayer.currentPosition
                    val segment = sponsorSegments.firstOrNull { currentPos in it.first until it.second }
                    if (segment != null) {
                        exoPlayer.seekTo(segment.second + 100)
                        Toast.makeText(context, sponsorSkippedText, Toast.LENGTH_SHORT).show()
                    }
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
                    modifier = Modifier.fillMaxSize()
                )

                // عرض بوستر الفيديو مع مؤشر التحميل ريثما يبدأ البث
                if (isLoading) {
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
                        currentPositionMs = currentPositionMs,
                        durationMs = durationMs,
                        videoTitle = displayTitle,
                        onTitleClick = { showDescription = true },
                        hasPlaylist = playlistVideos.isNotEmpty(),
                        canGoPrevious = playlistIndex > 0,
                        canGoNext = playlistIndex in 0 until playlistVideos.lastIndex,
                        onBack = { isFullscreen = false },
                        qualityLabel = currentQuality?.label,
                        onQuality = { showQualitySheet = true },
                        isLooping = isLooping,
                        onToggleLoop = { toggleLoop() },
                        onSettings = { showSettingsSheet = true },
                        onTogglePlayback = { togglePlayback() },
                        onSeekBackward = { seekBy(-10_000) },
                        onSeekForward = { seekBy(10_000) },
                        onSeekTo = { ratio ->
                            isEnded = false
                            endedVideoUrl = null
                            exoPlayer.seekTo((ratio * durationMs).toLong())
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
                        modifier = Modifier.fillMaxSize()
                    )

                    // في الوضع الرأسي: إظهار بوستر الفيديو الجديد ولودر التحميل فوراً عند التبديل
                    if (isLoading) {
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
                            currentPositionMs = currentPositionMs,
                            durationMs = durationMs,
                            videoTitle = displayTitle,
                            onTitleClick = { showDescription = true },
                            hasPlaylist = playlistVideos.isNotEmpty(),
                            canGoPrevious = playlistIndex > 0,
                            canGoNext = playlistIndex in 0 until playlistVideos.lastIndex,
                            onBack = onClose,
                            qualityLabel = currentQuality?.label,
                            onQuality = { showQualitySheet = true },
                            isLooping = isLooping,
                            onToggleLoop = { toggleLoop() },
                            onSettings = { showSettingsSheet = true },
                            onTogglePlayback = { togglePlayback() },
                            onSeekBackward = { seekBy(-10_000) },
                            onSeekForward = { seekBy(10_000) },
                            onSeekTo = { ratio ->
                                isEnded = false
                                endedVideoUrl = null
                                exoPlayer.seekTo((ratio * durationMs).toLong())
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
                                            avatarUrl = video.uploaderAvatars
                                                .maxByOrNull { it.width }?.url.orEmpty(),
                                            subscriberCount = -1
                                        )
                                    )
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChannelAvatar(
                                imageUrl = video.uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty(),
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
                            items(dynamicSuggestedVideos) { (suggested, chUrl) ->
                                SuggestedVideoRowCard(
                                    video = suggested,
                                    onClick = {
                                        // الضغط يوقف القديم فوراً ويبدأ الجديد
                                        onSelectSuggestedVideo(suggested, chUrl)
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
            playbackSpeed = playbackSpeed,
            audioTracks = availableAudioTracks,
            selectedAudioTrack = selectedAudioTrack,
            audioSelectable = audioSelectable,
            captionTracks = availableCaptionTracks,
            selectedCaptionLanguage = selectedCaptionLanguage,
            captionsSelectable = captionsSelectable,
            sleepTimerMinutes = sleepTimerMinutes,
            sleepTimerRemainingMs = sleepTimerRemainingMs,
            onSpeedSelected = { playbackSpeed = it },
            onAudioSelected = ::selectAudio,
            onCaptionSelected = { selectedCaptionLanguage = it },
            onSleepTimerSelected = ::setSleepTimer,
            onDismiss = { showSettingsSheet = false }
        )
    }
}

private fun buildAudioTracks(streams: List<AudioStream>): List<PlayerAudioTrack> {
    return streams
        .filter { PlayerCodecSupport.isAudioSupported(it.codec) }
        .groupBy { it.groupKey() }
        .mapNotNull { (key, group) ->
            val best = group.maxByOrNull { it.averageBitrate } ?: return@mapNotNull null
            val isOriginal = best.audioTrackType == null ||
                best.audioTrackType == AudioTrackType.ORIGINAL
            PlayerAudioTrack(
                id = key,
                label = best.audioTrackName.orEmpty(),
                languageTag = best.audioLocale?.toLanguageTag(),
                url = best.content,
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
    streamInfo: StreamInfo,
    includeVideoOnly: Boolean
): List<QualityTrack> {
    val videoOnly = if (includeVideoOnly) {
        streamInfo.videoOnlyStreams
            .filter { stream ->
                PlayerCodecSupport.isVideoSupported(
                    codec = stream.codec,
                    width = stream.width,
                    height = stream.height,
                    frameRate = stream.fps
                )
            }
            .groupBy { it.qualityLabel() }
            .mapNotNull { (label, streams) ->
                val best = streams.maxWithOrNull(
                    compareBy<VideoStream> { it.codecPriority() }
                        .thenBy { it.bitrate }
                ) ?: return@mapNotNull null
                QualityTrack(
                    label = label,
                    videoUrl = best.content,
                    width = best.width,
                    height = best.height,
                    codec = best.codec,
                    isVideoOnly = true
                )
            }
    } else {
        emptyList()
    }

    val muxed = streamInfo.videoStreams
        .filter { stream ->
            PlayerCodecSupport.isVideoSupported(
                codec = stream.codec,
                width = stream.width,
                height = stream.height,
                frameRate = stream.fps
            )
        }
        .groupBy { it.qualityLabel() }
        .mapNotNull { (label, streams) ->
            val best = streams.maxWithOrNull(
                compareBy<VideoStream> { it.codecPriority() }
                    .thenBy { it.bitrate }
            ) ?: return@mapNotNull null
            QualityTrack(
                label = label,
                videoUrl = best.content,
                width = best.width,
                height = best.height,
                codec = best.codec,
                isVideoOnly = false
            )
        }

    return (videoOnly + muxed)
        .distinctBy { it.label }
        .sortedByDescending { it.height }
}

private fun buildCaptionTracks(subtitles: List<SubtitlesStream>): List<PlayerCaptionTrack> {
    return subtitles
        .filter { subtitle ->
            val mimeType = subtitle.format?.mimeType ?: return@filter false
            !subtitle.languageTag.isNullOrBlank() &&
                subtitle.content.isNotBlank() &&
                (mimeType == "application/ttml+xml" || mimeType == "text/vtt")
        }
        .groupBy { it.languageTag.lowercase(Locale.ROOT) }
        .mapNotNull { (languageTag, group) ->
            val selected = group.firstOrNull { !it.isAutoGenerated } ?: group.first()
            val mimeType = selected.format?.mimeType ?: return@mapNotNull null
            PlayerCaptionTrack(
                languageTag = languageTag,
                label = selected.displayLanguageName
                    ?.takeIf { it.isNotBlank() }
                    ?: languageTag,
                url = selected.content,
                mimeType = mimeType,
                isAutoGenerated = selected.isAutoGenerated
            )
        }
        .sortedBy { it.label.lowercase(Locale.ROOT) }
}

private fun AudioStream.groupKey(): String {
    return audioTrackId?.takeIf { it.isNotBlank() }
        ?: listOfNotNull(
            audioTrackType?.name,
            audioTrackName?.takeIf { it.isNotBlank() },
            audioLocale?.toLanguageTag()
        ).joinToString("|").ifBlank { "original" }
}

private fun VideoStream.qualityLabel(): String {
    return resolution?.takeIf { it.isNotBlank() } ?: "${height}p"
}

private fun VideoStream.codecPriority(): Int {
    val normalized = codec?.lowercase(Locale.ROOT).orEmpty()
    return when {
        normalized.startsWith("avc") || normalized.startsWith("hvc") -> 3
        normalized.startsWith("vp9") -> 2
        normalized.startsWith("vp8") -> 1
        else -> 0
    }
}
