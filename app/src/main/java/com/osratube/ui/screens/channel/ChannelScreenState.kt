package com.osratube.ui.screens.channel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.core.extractor.PageToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val CACHE_PAGE_SIZE = 50

sealed interface ChannelScreenMode {
    data class Parent(val initialChildId: String? = null) : ChannelScreenMode
    data class Child(val activeProfile: ChildProfile) : ChannelScreenMode
}

sealed interface ChannelPendingAction {
    data object Approve : ChannelPendingAction
    data class Block(val video: ChannelVideoUi) : ChannelPendingAction
}

class ChannelScreenState(
    val target: ChannelTarget,
    val mode: ChannelScreenMode,
    private val repository: ChannelScreenRepository,
    private val channelDao: ChannelDao,
    private val scope: CoroutineScope,
    private val onChannelApproved: () -> Unit = {}
) {
    var header by mutableStateOf(
        ChannelHeaderUi(
            channelKey = target.channelKey
                ?: canonicalChannelKeyFromUrl(target.channelUrl)
                ?: target.channelUrl,
            channelUrl = target.channelUrl,
            channelName = target.channelName,
            avatarUrl = target.avatarUrl,
            subscriberCount = target.subscriberCount
        )
    )
        private set

    var videos by mutableStateOf<List<ChannelVideoUi>>(emptyList())
        private set

    var playlists by mutableStateOf<List<ChannelPlaylistUi>>(emptyList())
        private set

    var isLoading by mutableStateOf(true)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var isApproving by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var accessDenied by mutableStateOf(false)
        private set

    var selectedChildId by mutableStateOf(
        (mode as? ChannelScreenMode.Parent)?.initialChildId.orEmpty()
    )
        private set

    var approvedForSelected by mutableStateOf(false)
        private set

    var blockedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    var showChildPicker by mutableStateOf(false)
        private set

    var pendingAction by mutableStateOf<ChannelPendingAction?>(null)
        private set

    var openedPlaylist by mutableStateOf<ChannelPlaylistUi?>(null)
        private set

    var playlistVideos by mutableStateOf<List<ChannelVideoUi>>(emptyList())
        private set

    var isPlaylistLoading by mutableStateOf(false)
        private set

    var isPlaylistLoadingMore by mutableStateOf(false)
        private set

    var isLoadingMorePlaylists by mutableStateOf(false)
        private set

    var playlistError by mutableStateOf<String?>(null)
        private set

    private var playlistVideoSource by mutableStateOf<PageToken?>(null)
    private var videoSource by mutableStateOf<PageToken?>(null)
    private var playlistsSource by mutableStateOf<PageToken?>(null)
    private var cachedVideoOffset: Int = 0
    private var usingCachedVideos: Boolean = false
    private var cachedVideosExhausted: Boolean = true
    private var blockedJob: Job? = null
    private var loadJob: Job? = null
    private var playlistJob: Job? = null

    val isChildMode: Boolean get() = mode is ChannelScreenMode.Child
    val canLoadMore: Boolean
        get() = if (usingCachedVideos) {
            !cachedVideosExhausted
        } else {
            videoSource != null
        }
    val canLoadMorePlaylists: Boolean get() = playlistsSource != null
    val hasMorePlaylistVideos: Boolean get() = playlistVideoSource != null

    init {
        val child = mode as? ChannelScreenMode.Child
        if (child != null) {
            selectedChildId = child.activeProfile.id
        }
        if (selectedChildId.isNotBlank()) {
            observeBlocked()
        }
    }

    fun start() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val child = mode as? ChannelScreenMode.Child
            if (child != null) {
                val allowed = repository.isChannelApproved(
                    profileId = child.activeProfile.id,
                    target = target,
                    header = null
                )
                if (!allowed) {
                    accessDenied = true
                    isLoading = false
                    return@launch
                }
            }

            refreshApproval()
            val initialKey = header.channelKey
            val cached = repository.cachedVideos(
                channelKey = initialKey,
                limit = CACHE_PAGE_SIZE,
                offset = 0
            )
            if (cached.isNotEmpty()) {
                videos = cached
                usingCachedVideos = true
                cachedVideoOffset = cached.size
                cachedVideosExhausted = cached.size < CACHE_PAGE_SIZE
            } else {
                usingCachedVideos = false
                cachedVideoOffset = 0
                cachedVideosExhausted = true
            }

            isLoading = cached.isEmpty()
            errorMessage = null
            try {
                val result = repository.fetchInitial(
                    target = target,
                    includePlaylists = isChildMode
                )
                header = result.header
                videos = result.videos
                usingCachedVideos = false
                cachedVideoOffset = 0
                cachedVideosExhausted = true
                playlists = result.playlists
                videoSource = result.source
                playlistsSource = result.playlistsSource
                refreshApproval()

                if (child != null && !repository.isChannelApproved(
                        profileId = child.activeProfile.id,
                        target = target,
                        header = result.header
                    )
                ) {
                    accessDenied = true
                } else {
                    loadPlaylistsIfNeeded()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isLoading = false
            }
        }
    }

    fun loadMore() {
        if (isLoadingMore) return
        if (usingCachedVideos) {
            if (cachedVideosExhausted) return
            isLoadingMore = true
            scope.launch {
                try {
                    val page = repository.cachedVideos(
                        channelKey = header.channelKey,
                        limit = CACHE_PAGE_SIZE,
                        offset = cachedVideoOffset
                    )
                    videos = (videos + page).distinctBy { it.videoId }
                    cachedVideoOffset += page.size
                    if (page.size < CACHE_PAGE_SIZE) {
                        cachedVideosExhausted = true
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errorMessage = e.localizedMessage
                } finally {
                    isLoadingMore = false
                }
            }
            return
        }

        val source = videoSource ?: return
        isLoadingMore = true
        scope.launch {
            try {
                val (newVideos, nextSource) = repository.fetchMore(header, source)
                videos = (videos + newVideos).distinctBy { it.videoId }
                videoSource = nextSource
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isLoadingMore = false
            }
        }
    }

    fun loadMorePlaylists() {
        val source = playlistsSource ?: return
        if (isLoadingMorePlaylists) return
        isLoadingMorePlaylists = true
        scope.launch {
            try {
                val (newPlaylists, nextSource) = repository.fetchMorePlaylists(source)
                playlists = (playlists + newPlaylists).distinctBy { it.url }
                playlistsSource = nextSource
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isLoadingMorePlaylists = false
            }
        }
    }

    fun openPlaylist(playlist: ChannelPlaylistUi) {
        playlistJob?.cancel()
        openedPlaylist = playlist
        playlistVideos = emptyList()
        playlistVideoSource = null
        playlistError = null
        isPlaylistLoading = true
        isPlaylistLoadingMore = false
        playlistJob = scope.launch {
            try {
                val (videos, source) = repository.fetchPlaylistVideos(header, playlist.url)
                if (openedPlaylist?.url != playlist.url) return@launch
                playlistVideos = videos
                playlistVideoSource = source
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (openedPlaylist?.url == playlist.url) {
                    playlistError = e.localizedMessage
                }
            } finally {
                if (openedPlaylist?.url == playlist.url) {
                    isPlaylistLoading = false
                }
            }
        }
    }

    fun closePlaylist() {
        playlistJob?.cancel()
        openedPlaylist = null
        playlistVideos = emptyList()
        playlistVideoSource = null
        playlistError = null
        isPlaylistLoading = false
        isPlaylistLoadingMore = false
    }

    fun retryPlaylist() {
        openedPlaylist?.let(::openPlaylist)
    }

    fun loadMorePlaylistVideos() {
        val source = playlistVideoSource ?: return
        if (isPlaylistLoadingMore) return
        val playlistUrl = openedPlaylist?.url ?: return
        isPlaylistLoadingMore = true
        scope.launch {
            try {
                val (newVideos, nextSource) = repository.fetchMorePlaylistVideos(header, source)
                if (openedPlaylist?.url != playlistUrl) return@launch
                playlistVideos = (playlistVideos + newVideos).distinctBy { it.videoId }
                playlistVideoSource = nextSource
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (openedPlaylist?.url == playlistUrl) {
                    playlistError = e.localizedMessage
                }
            } finally {
                isPlaylistLoadingMore = false
            }
        }
    }

    fun selectChild(childId: String) {
        selectedChildId = childId
        showChildPicker = false
        observeBlocked()
        refreshApproval()

        when (val action = pendingAction) {
            ChannelPendingAction.Approve -> {
                pendingAction = null
                approve()
            }

            is ChannelPendingAction.Block -> {
                pendingAction = null
                block(action.video)
            }

            null -> Unit
        }
    }

    fun requestApprove() {
        if (approvedForSelected) return
        if (selectedChildId.isBlank()) {
            pendingAction = ChannelPendingAction.Approve
            showChildPicker = true
            return
        }
        approve()
    }

    fun requestBlock(video: ChannelVideoUi) {
        if (selectedChildId.isBlank()) {
            pendingAction = ChannelPendingAction.Block(video)
            showChildPicker = true
            return
        }
        block(video)
    }

    fun dismissChildPicker() {
        showChildPicker = false
        pendingAction = null
    }

    fun retry() {
        isLoading = true
        errorMessage = null
        start()
    }

    private fun approve() {
        val childId = selectedChildId
        if (childId.isBlank()) return
        scope.launch {
            isApproving = true
            try {
                header = repository.approveChannel(
                    profileId = childId,
                    target = target,
                    header = header
                )
                approvedForSelected = true
                errorMessage = null
                onChannelApproved()
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isApproving = false
            }
        }
    }

    private fun block(video: ChannelVideoUi) {
        val childId = selectedChildId
        if (childId.isBlank()) return
        scope.launch {
            try {
                repository.blockVideo(childId, video, header.channelName)
                blockedIds = blockedIds + video.videoId
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            }
        }
    }

    private fun observeBlocked() {
        blockedJob?.cancel()
        val childId = selectedChildId
        if (childId.isBlank()) {
            blockedIds = emptySet()
            return
        }
        blockedJob = scope.launch {
            channelDao.getBlockedVideoIds(childId).collect { ids ->
                blockedIds = ids.toSet()
            }
        }
    }

    private fun refreshApproval() {
        val childId = selectedChildId
        if (childId.isBlank()) {
            approvedForSelected = false
            return
        }
        scope.launch {
            approvedForSelected = repository.isChannelApproved(
                profileId = childId,
                target = target,
                header = header
            )
        }
    }

    private fun loadPlaylistsIfNeeded() {
        if (!isChildMode || playlists.isNotEmpty()) return
        scope.launch {
            try {
                val (result, source) = repository.fetchPlaylists(target)
                if (playlists.isEmpty()) {
                    playlists = result
                    playlistsSource = source
                }
            } catch (_: Exception) {
                // Playlists are optional; video content stays available.
            }
        }
    }
}
