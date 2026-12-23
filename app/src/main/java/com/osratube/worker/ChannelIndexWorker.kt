package com.osratube.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import com.osratube.data.repository.ChannelIndexCoordinator
import com.osratube.data.repository.IndexSyncMode
import com.osratube.extractor.NewPipeChannelIndexSource
import kotlinx.coroutines.delay

/**
 * Background worker for indexing approved YouTube channels locally using WorkManager.
 */
class ChannelIndexWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val channelKey = inputData.getString(KEY_CHANNEL_KEY)
        val channelUrl = inputData.getString(KEY_CHANNEL_URL)
        val modeStr = inputData.getString(KEY_SYNC_MODE) ?: IndexSyncMode.INITIAL.name
        val mode = runCatching { IndexSyncMode.valueOf(modeStr) }.getOrDefault(IndexSyncMode.INITIAL)

        val database = AppDatabase.getDatabase(applicationContext)
        val coordinator = ChannelIndexCoordinator(
            indexSource = NewPipeChannelIndexSource,
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao()
        )

        // If no specific channelKey is provided, run the loop over all approved channels sequentially
        if (channelKey.isNullOrBlank()) {
            val channels = database.channelDao().getAllUniqueAllowedChannels()
            for (channel in channels) {
                if (isStopped) break
                try {
                    coordinator.syncChannel(
                        channelKey = channel.channelKey,
                        channelUrl = channel.channelUrl,
                        mode = mode
                    )
                } catch (_: Exception) {
                    // Continue to next channel on error
                }
                delay(3000L) // Gentle pause between channels to avoid rate limits
            }
            return Result.success()
        }

        val url = channelUrl ?: return Result.failure()
        val result = coordinator.syncChannel(
            channelKey = channelKey,
            channelUrl = url,
            mode = mode
        )

        return if (result.success) {
            // Rule: INITIAL pass completion automatically chains archive pass to fetch remaining history
            if (mode == IndexSyncMode.INITIAL) {
                ChannelIndexScheduler.enqueueArchivePass(applicationContext, channelKey, url)
            }
            Result.success()
        } else {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_CHANNEL_KEY = "channel_key"
        const val KEY_CHANNEL_URL = "channel_url"
        const val KEY_SYNC_MODE = "sync_mode"
    }
}
