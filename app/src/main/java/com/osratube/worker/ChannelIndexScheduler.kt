package com.osratube.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.osratube.data.local.AppDatabase
import com.osratube.data.repository.IndexSyncMode
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Sequential background indexing scheduler.
 *
 * Guarantees:
 * - O(1) concurrent indexing tasks: INITIAL passes run sequentially one channel at a time.
 * - Single daily loop for incremental ADD passes across all channels with delay between channels.
 * - Bi-weekly full reconciliation SYNC on unmetered Wi-Fi + charging.
 * - One-time bootstrap for channels added prior to indexing.
 */
object ChannelIndexScheduler {

    const val INITIAL_QUEUE_NAME = "channel_indexing_initial_queue"
    const val ARCHIVE_QUEUE_NAME = "channel_indexing_archive_queue"
    const val DAILY_LOOP_WORK_NAME = "channel_indexing_daily_loop"
    const val RECONCILE_LOOP_WORK_NAME = "channel_indexing_reconcile_loop"

    /**
     * Enqueues an initial indexing pass (~200 videos).
     * Strictly queued sequentially so multiple channel approvals never run in parallel.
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
            INITIAL_QUEUE_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }

    /**
     * Enqueues a low-priority archive pass on unmetered Wi-Fi.
     * Sequenced in background archive queue.
     */
    fun enqueueArchivePass(context: Context, channelKey: String, channelUrl: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .build()

        val request = OneTimeWorkRequestBuilder<ChannelIndexWorker>()
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    ChannelIndexWorker.KEY_CHANNEL_KEY to channelKey,
                    ChannelIndexWorker.KEY_CHANNEL_URL to channelUrl,
                    ChannelIndexWorker.KEY_SYNC_MODE to IndexSyncMode.ADD.name
                )
            )
            .addTag("channel_index_archive")
            .addTag(channelKey)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            ARCHIVE_QUEUE_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }

    fun enqueueAdd(context: Context, channelKey: String, channelUrl: String) {
        enqueueArchivePass(context, channelKey, channelUrl)
    }

    fun enqueueReconcileSync(context: Context, channelKey: String, channelUrl: String) {
        enqueueArchivePass(context, channelKey, channelUrl)
    }

    fun enqueueFullSync(context: Context, channelKey: String, channelUrl: String) {
        enqueueArchivePass(context, channelKey, channelUrl)
    }

    /**
     * Enqueues single daily periodic worker looping through all approved channels sequentially.
     */
    fun enqueueDailyLoop(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<ChannelIndexWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    ChannelIndexWorker.KEY_SYNC_MODE to IndexSyncMode.ADD.name
                )
            )
            .addTag("channel_index_daily_loop")
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_LOOP_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Enqueues bi-weekly reconciliation SYNC pass requiring Wi-Fi and charging.
     */
    fun enqueueBiweeklyReconcileLoop(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .setRequiresCharging(true)
            .build()

        val request = PeriodicWorkRequestBuilder<ChannelIndexWorker>(14, TimeUnit.DAYS)
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    ChannelIndexWorker.KEY_SYNC_MODE to IndexSyncMode.SYNC.name
                )
            )
            .addTag("channel_index_reconcile_loop")
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            RECONCILE_LOOP_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun enqueuePeriodicSync(context: Context, channelKey: String, channelUrl: String) {
        enqueueDailyLoop(context)
    }

    fun enqueueWeeklyReconcile(context: Context, channelKey: String, channelUrl: String) {
        enqueueBiweeklyReconcileLoop(context)
    }

    /**
     * Cancels any scheduled or running indexing jobs for this channel.
     */
    fun cancelChannelIndexing(context: Context, channelKey: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(channelKey)
    }

    /**
     * One-time bootstrap for channels added prior to the indexing system.
     * Enqueues any channel with no completed index into the sequential queue.
     */
    fun bootstrapOldChannels(context: Context, database: AppDatabase, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val allowedChannels = database.channelDao().getAllUniqueAllowedChannels()
            for (channel in allowedChannels) {
                val state = database.videoLibraryDao().getIndexState(channel.channelKey)
                if (state == null || state.indexedVideosCount == 0) {
                    enqueueInitialSync(context, channel.channelKey, channel.channelUrl)
                }
            }
        }
    }
}
