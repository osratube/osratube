package com.osratube.ui.screens.child

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.osratube.core.config.ChildFeedConfig
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.repository.ChildFeedOrdering
import com.osratube.data.repository.ChildFeedStore
import com.osratube.data.repository.ChildFeedSyncCoordinator
import com.osratube.data.repository.FeedChannel
import com.osratube.extractor.ChannelVideoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChildHomeState(
    private val profileId: String,
    private val store: ChildFeedStore,
    private val coordinator: ChildFeedSyncCoordinator,
    private val scope: CoroutineScope
) {
    var videos by mutableStateOf<List<ChannelVideo>>(emptyList())
        private set

    var channels by mutableStateOf<List<FeedChannel>>(emptyList())
        private set

    var isInitialLoading by mutableStateOf(true)
        private set

    var isSyncing by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var loadMoreError by mutableStateOf(false)
        private set

    private var sources by mutableStateOf<Map<String, FeedCursor>>(emptyMap())
    private var feedJob: Job? = null
    private var syncJob: Job? = null
    private var loadMoreJob: Job? = null
    private var started = false
    private var initialSyncFinished = false

    val canLoadMore: Boolean get() = sources.isNotEmpty()

    fun start(force: Boolean = false) {
        if (!started) {
            started = true
            feedJob = scope.launch {
                store.observeFeed(profileId).collect { feed ->
                    videos = ChildFeedOrdering.order(feed)
                    if (videos.isNotEmpty() || initialSyncFinished) {
                        isInitialLoading = false
                    }
                }
            }
        }

        sync(force)
    }

    fun refresh() {
        sync(force = true)
    }

    fun loadMore() {
        if (isLoadingMore || sources.isEmpty()) return
        isLoadingMore = true
        loadMoreError = false

        loadMoreJob = scope.launch {
            val batch = sources.entries.take(ChildFeedConfig.LOAD_MORE_CHANNELS_PER_BATCH)
            val updated = sources.toMutableMap()
            var hadError = false

            try {
                for ((channelKey, cursor) in batch) {
                    try {
                        val nextSource = withContext(Dispatchers.IO) {
                            store.loadMore(cursor.channel, cursor.source)
                        }
                        updated.remove(channelKey)
                        if (nextSource != null) {
                            updated[channelKey] = cursor.copy(source = nextSource)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        hadError = true
                    }
                }

                sources = updated
                loadMoreError = hadError
            } finally {
                isLoadingMore = false
            }
        }
    }

    fun close() {
        feedJob?.cancel()
        syncJob?.cancel()
        loadMoreJob?.cancel()
    }

    private fun sync(force: Boolean) {
        if (isSyncing) return
        isSyncing = true
        if (videos.isEmpty()) isInitialLoading = true
        errorMessage = null

        syncJob = scope.launch {
            try {
                channels = withContext(Dispatchers.IO) {
                    store.getChannels(profileId)
                }

                if (channels.isEmpty()) {
                    return@launch
                }

                val summary = withContext(Dispatchers.IO) {
                    coordinator.sync(profileId, force)
                }

                channels = withContext(Dispatchers.IO) {
                    store.getChannels(profileId)
                }

                val activeKeys = channels.map { it.channelKey }.toSet()
                val updatedSources = sources.filterKeys { it in activeKeys }.toMutableMap()
                summary.sources.forEach { (channelKey, source) ->
                    val channel = channels.firstOrNull { it.channelKey == channelKey }
                    if (channel == null || source == null) {
                        updatedSources.remove(channelKey)
                    } else {
                        updatedSources[channelKey] = FeedCursor(channel, source)
                    }
                }
                sources = updatedSources

                if (videos.isEmpty() && summary.failures.isNotEmpty()) {
                    errorMessage = summary.failures.joinToString("\n") { failure ->
                        "${failure.channelName}: ${failure.message}"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: e.javaClass.simpleName
            } finally {
                initialSyncFinished = true
                isSyncing = false
                isInitialLoading = false
            }
        }
    }

    private data class FeedCursor(
        val channel: FeedChannel,
        val source: ChannelVideoSource
    )
}
