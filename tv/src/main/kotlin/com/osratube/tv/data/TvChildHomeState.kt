package com.osratube.tv.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osratube.data.entity.WatchHistory
import com.osratube.data.model.FeedCardItem
import com.osratube.data.repository.ChildFeedStore
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.FeedChannel
import com.osratube.data.repository.FeedCursor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TvChildHomeState(
    private val profileId: String,
    private val store: ChildFeedStore,
    private val coordinator: ChildFeedSyncCoordinator? = null,
    private val scope: CoroutineScope,
) {
    var continueWatching by mutableStateOf<List<WatchHistory>>(emptyList())
        private set

    var channels by mutableStateOf<List<FeedChannel>>(emptyList())
        private set

    var newVideos by mutableStateOf<List<FeedCardItem>>(emptyList())
        private set

    var channelShelves by mutableStateOf<List<Pair<FeedChannel, List<FeedCardItem>>>>(emptyList())
        private set

    var discoverVideos by mutableStateOf<List<FeedCardItem>>(emptyList())
        private set

    var hasNewVideosAvailable by mutableStateOf(false)
        private set

    var isInitialLoading by mutableStateOf(true)
        private set

    var isRefreshing by mutableStateOf(false)
        private set

    val isSyncing: Boolean get() = isRefreshing

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var loadMoreError by mutableStateOf(false)
        private set

    var canLoadMore by mutableStateOf(false)
        private set

    val videos: List<FeedCardItem>
        get() = newVideos

    private var currentCursor: FeedCursor? = null
    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var started = false

    fun start(force: Boolean = false) {
        if (!started || force) {
            started = true
            loadSnapshot(force = force)
        }
    }

    fun refresh() {
        hasNewVideosAvailable = false
        loadSnapshot(force = true)
    }

    fun markNewVideosAvailable() {
        hasNewVideosAvailable = true
    }

    /**
     * Called when the user returns to the Home screen (from a video, another tab, or background).
     * If new indexed videos arrived while the user was away, silently applies them now.
     */
    fun refreshIfPending() {
        if (hasNewVideosAvailable) {
            refresh()
        }
    }

    fun loadMore() {
        if (isLoadingMore || !canLoadMore) return
        isLoadingMore = true
        loadMoreError = false

        loadMoreJob = scope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    store.loadMoreNewVideos(profileId, currentCursor)
                }
                newVideos = (newVideos + page.items).distinctBy { "${it.channelKey}:${it.videoId}" }
                currentCursor = page.nextCursor
                canLoadMore = page.hasMore
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loadMoreError = true
            } finally {
                isLoadingMore = false
            }
        }
    }

    private fun loadSnapshot(force: Boolean) {
        if (isRefreshing) return
        isRefreshing = true
        if (newVideos.isEmpty() && channels.isEmpty()) {
            isInitialLoading = true
        }
        errorMessage = null

        loadJob = scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    store.loadHomeSnapshot(profileId)
                }
                continueWatching = snapshot.continueWatching
                channels = snapshot.channels
                newVideos = snapshot.newVideosPage.items.distinctBy { "${it.channelKey}:${it.videoId}" }
                currentCursor = snapshot.newVideosPage.nextCursor
                canLoadMore = snapshot.newVideosPage.hasMore
                channelShelves = snapshot.channelShelves
                discoverVideos = snapshot.discoverVideos
                hasNewVideosAvailable = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: e.javaClass.simpleName
            } finally {
                isRefreshing = false
                isInitialLoading = false
            }
        }
    }

    fun close() {
        loadJob?.cancel()
        loadMoreJob?.cancel()
    }
}
