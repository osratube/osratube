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
    private var loadJob: Job? = null
    private var blockedJob: Job? = null
    private var moreJob: Job? = null

    val canLoadMore: Boolean get() = videoSource != null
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
            val cached = repository.cachedVideos(initialKey)
            if (cached.isNotEmpty()) videos = cached
            isLoading = cached.isEmpty()
            errorMessage = null

            try {
                val result = repository.fetchInitial(target = target, includePlaylists = true)
                header = result.header
                videos = result.videos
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
        val source = videoSource ?: return
        if (isLoadingMore) return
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
