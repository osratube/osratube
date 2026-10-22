package com.osratube.ui.screens.playlist

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelVideoUi
import com.osratube.data.local.ChannelDao
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.extractor.PlaylistVideoPagingSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class PlaylistDetailState(
    val playlist: ChannelPlaylistUi,
    private val header: ChannelHeaderUi,
    private val repository: ChannelScreenRepository,
    private val channelDao: ChannelDao,
    private val scope: CoroutineScope,
    private val profileId: String
) {
    var videos by mutableStateOf<List<ChannelVideoUi>>(emptyList())
        private set

    var blockedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    var isLoading by mutableStateOf(true)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var isPreparingAll by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var source by mutableStateOf<PlaylistVideoPagingSource?>(null)
    private var loadJob: Job? = null

    val canLoadMore: Boolean get() = source != null

    init {
        scope.launch {
            channelDao.getBlockedVideoIds(profileId).collect { ids ->
                blockedIds = ids.toSet()
            }
        }
    }

    fun start(forceRefresh: Boolean = false) {
        if (isLoading && videos.isNotEmpty() && !forceRefresh) return
        loadJob?.cancel()
        isLoading = true
        errorMessage = null
        loadJob = scope.launch {
            try {
                val (result, nextSource) = repository.fetchPlaylistVideos(header, playlist.url)
                videos = result
                source = nextSource
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isLoading = false
            }
        }
    }

    fun retry() {
        start(forceRefresh = true)
    }

    fun loadMore() {
        val next = source ?: return
        if (isLoadingMore || isPreparingAll) return
        isLoadingMore = true
        scope.launch {
            try {
                val (result, nextSource) = repository.fetchMorePlaylistVideos(header, next)
                videos = (videos + result).distinctBy { it.videoId }
                source = nextSource
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isLoadingMore = false
            }
        }
    }

    fun prepareAll(onReady: (List<ChannelVideoUi>) -> Unit) {
        if (isPreparingAll) return
        if (source == null) {
            onReady(videos)
            return
        }
        isPreparingAll = true
        errorMessage = null
        scope.launch {
            try {
                var next = source
                while (next != null) {
                    val (result, nextSource) = repository.fetchMorePlaylistVideos(header, next)
                    videos = (videos + result).distinctBy { it.videoId }
                    source = nextSource
                    next = nextSource
                }
                onReady(videos)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isPreparingAll = false
            }
        }
    }
}
