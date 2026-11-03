package com.osratube.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import com.osratube.data.repository.ChannelIndexCoordinator
import com.osratube.data.repository.IndexSyncMode
import com.osratube.extractor.NewPipeChannelIndexSource

/**
 * Background worker for indexing approved YouTube channels locally using WorkManager.
 */
class ChannelIndexWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val channelKey = inputData.getString(KEY_CHANNEL_KEY) ?: return Result.failure()
        val channelUrl = inputData.getString(KEY_CHANNEL_URL) ?: return Result.failure()
        val modeStr = inputData.getString(KEY_SYNC_MODE) ?: IndexSyncMode.INITIAL.name
        val mode = runCatching { IndexSyncMode.valueOf(modeStr) }.getOrDefault(IndexSyncMode.INITIAL)

        val database = AppDatabase.getDatabase(applicationContext)
        val coordinator = ChannelIndexCoordinator(
            indexSource = NewPipeChannelIndexSource,
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao()
        )

        val result = coordinator.syncChannel(
            channelKey = channelKey,
            channelUrl = channelUrl,
            mode = mode
        )

        return if (result.success) {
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

