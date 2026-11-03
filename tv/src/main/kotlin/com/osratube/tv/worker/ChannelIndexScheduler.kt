package com.osratube.tv.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.osratube.data.repository.IndexSyncMode
import java.util.concurrent.TimeUnit

/**
 * Scheduler for channel indexing tasks on Android TV.
 */
object ChannelIndexScheduler {

    /**
     * Enqueues an initial indexing pass (~200 videos).
     * Runs on ANY connected network.
     */
    fun enqueueInitialSync(context: Context, channelKey: String, channelUrl: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<ChannelIndexWorker>()
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    ChannelIndexWorker.KEY_CHANNEL_KEY to channelKey,
                    ChannelIndexWorker.KEY_CHANNEL_URL to channelUrl,
                    ChannelIndexWorker.KEY_SYNC_MODE to IndexSyncMode.INITIAL.name
                )
            )
            .addTag("channel_index_initial")
            .addTag(channelKey)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "index_initial_$channelKey",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Enqueues a full indexing pass.
     * On TV (home Wi-Fi or Ethernet), requires unmetered network.
     */
    fun enqueueFullSync(context: Context, channelKey: String, channelUrl: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .build()

        val request = OneTimeWorkRequestBuilder<ChannelIndexWorker>()
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    ChannelIndexWorker.KEY_CHANNEL_KEY to channelKey,
                    ChannelIndexWorker.KEY_CHANNEL_URL to channelUrl,
                    ChannelIndexWorker.KEY_SYNC_MODE to IndexSyncMode.FULL.name
                )
            )
            .addTag("channel_index_full")
            .addTag(channelKey)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "index_full_$channelKey",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Enqueues periodic incremental sync.
     */
    fun enqueuePeriodicSync(context: Context, channelKey: String, channelUrl: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<ChannelIndexWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    ChannelIndexWorker.KEY_CHANNEL_KEY to channelKey,
                    ChannelIndexWorker.KEY_CHANNEL_URL to channelUrl,
                    ChannelIndexWorker.KEY_SYNC_MODE to IndexSyncMode.INCREMENTAL.name
                )
            )
            .addTag("channel_index_periodic")
            .addTag(channelKey)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "index_periodic_$channelKey",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Cancels any scheduled or running indexing jobs for this channel.
     */
    fun cancelChannelIndexing(context: Context, channelKey: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(channelKey)
    }
}

