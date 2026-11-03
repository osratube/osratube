package com.osratube.desktop

import com.osratube.data.repository.ChannelIndexCoordinator
import com.osratube.data.repository.IndexSyncMode
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Coroutine-based background runner for channel indexing on Desktop.
 */
class DesktopChannelIndexRunner(
    private val coordinator: ChannelIndexCoordinator,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    private val activeJobs = ConcurrentHashMap<String, Job>()

    /**
     * Starts an indexing job for the given channel in the background.
     */
    fun startIndexing(
        channelKey: String,
        channelUrl: String,
        mode: IndexSyncMode = IndexSyncMode.INITIAL
    ): Job {
        activeJobs[channelKey]?.cancel()
        val job = scope.launch {
            try {
                coordinator.syncChannel(channelKey, channelUrl, mode)
            } finally {
                activeJobs.remove(channelKey)
            }
        }
        activeJobs[channelKey] = job
        return job
    }

    /**
     * Cancels any active indexing job for the given channel.
     */
    fun cancelIndexing(channelKey: String) {
        activeJobs.remove(channelKey)?.cancel()
    }

    /**
     * Checks if an indexing job is currently running for the channel.
     */
    fun isIndexing(channelKey: String): Boolean {
        return activeJobs[channelKey]?.isActive == true
    }
}

