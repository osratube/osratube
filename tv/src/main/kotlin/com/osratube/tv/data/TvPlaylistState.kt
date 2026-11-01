package com.osratube.tv.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osratube.core.extractor.PageToken
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelVideoUi
import com.osratube.data.local.ChannelDao
import com.osratube.data.repository.ChannelScreenRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class TvPlaylistState(
    private val profileId: String,
    val playlist: ChannelPlaylistUi,
    private val header: ChannelHeaderUi,
    private val repository: ChannelScreenRepository,
    channelDao: ChannelDao,
    private val scope: CoroutineScope,
) {
    var videos by mutableStateOf<List<ChannelVideoUi>>(emptyList())
        private set

    var blockedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    var isLoading by mutableStateOf(true)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var source by mutableStateOf<PageToken?>(null)
    private var loadJob: Job? = null
    private var blockedJob: Job? = null
    private var moreJob: Job? = null

    val canLoadMore: Boolean get() = source != null

    init {
        blockedJob = scope.launch {
            channelDao.getBlockedVideoIds(profileId).collect { ids ->
                blockedIds = ids.toSet()
            }
        }
    }

    fun start() {
        if (videos.isNotEmpty()) return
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
        videos = emptyList()
        source = null
        start()
    }

    fun loadMore() {
        val next = source ?: return
        if (isLoadingMore) return
        isLoadingMore = true
        moreJob = scope.launch {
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

    fun close() {
        loadJob?.cancel()
        blockedJob?.cancel()
        moreJob?.cancel()
    }
}
