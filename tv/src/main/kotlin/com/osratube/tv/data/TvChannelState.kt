package com.osratube.tv.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osratube.core.extractor.PageToken
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.data.local.ChannelDao
import com.osratube.data.repository.ChannelScreenRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val CACHE_PAGE_SIZE = 50

class TvChannelState(
    private val profileId: String,
    val target: ChannelTarget,
    private val repository: ChannelScreenRepository,
    private val channelDao: ChannelDao,
    private val scope: CoroutineScope,
) {
    var header by mutableStateOf(
        ChannelHeaderUi(
            channelKey = target.channelKey
                ?: canonicalChannelKeyFromUrl(target.channelUrl)
                ?: target.channelUrl,
            channelUrl = target.channelUrl,
            channelName = target.channelName,
            avatarUrl = target.avatarUrl,
            subscriberCount = target.subscriberCount,
        ),
    )
        private set

    var videos by mutableStateOf<List<ChannelVideoUi>>(emptyList())
        private set

    var playlists by mutableStateOf<List<ChannelPlaylistUi>>(emptyList())
        private set

    var blockedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    var isLoading by mutableStateOf(true)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var isLoadingPlaylists by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var accessDenied by mutableStateOf(false)
        private set

    private var videoSource by mutableStateOf<PageToken?>(null)
    private var playlistsSource by mutableStateOf<PageToken?>(null)
    private var cachedVideoOffset: Int = 0
    private var usingCachedVideos: Boolean = false
    private var cachedVideosExhausted: Boolean = true
    private var loadJob: Job? = null
    private var blockedJob: Job? = null
    private var moreJob: Job? = null

    val canLoadMore: Boolean
        get() = if (usingCachedVideos) {
            !cachedVideosExhausted
        } else {
            videoSource != null
        }
    val canLoadMorePlaylists: Boolean get() = playlistsSource != null

    init {
        blockedJob = scope.launch {
            channelDao.getBlockedVideoIds(profileId).collect { ids ->
                blockedIds = ids.toSet()
            }
        }
    }

    fun start() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val allowed = repository.isChannelApproved(
                profileId = profileId,
                target = target,
                header = null,
            )
            if (!allowed) {
                accessDenied = true
                isLoading = false
                return@launch
            }

            val initialKey = header.channelKey
            val cached = repository.cachedVideos(
                channelKey = initialKey,
                limit = CACHE_PAGE_SIZE,
                offset = 0,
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
                val result = repository.fetchInitial(target = target, includePlaylists = true)
                header = result.header
                videos = result.videos
                usingCachedVideos = false
                cachedVideoOffset = 0
                cachedVideosExhausted = true
                playlists = result.playlists
                videoSource = result.source
                playlistsSource = result.playlistsSource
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
            moreJob = scope.launch {
                try {
                    val page = repository.cachedVideos(
                        channelKey = header.channelKey,
                        limit = CACHE_PAGE_SIZE,
                        offset = cachedVideoOffset,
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
        moreJob = scope.launch {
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
        if (isLoadingPlaylists) return
        isLoadingPlaylists = true
        moreJob = scope.launch {
            try {
                val (newPlaylists, nextSource) = repository.fetchMorePlaylists(source)
                playlists = (playlists + newPlaylists).distinctBy { it.url }
                playlistsSource = nextSource
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isLoadingPlaylists = false
            }
        }
    }

    fun retry() {
        isLoading = true
        errorMessage = null
        accessDenied = false
        start()
    }

    fun close() {
        loadJob?.cancel()
        blockedJob?.cancel()
        moreJob?.cancel()
    }
}
