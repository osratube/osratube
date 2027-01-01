package com.osratube.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.osratube.core.config.FetchConfig
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Phone background indexing scheduler.
 *
 * Uses two alternating unique WorkManager round slots (A/B) with KEEP so at most one
 * round runs at a time. Legacy work names/tags from the old queue implementation are
 * cancelled on every app start.
 */
object ChannelIndexScheduler {

    // Legacy names kept for source compatibility / cancellation on upgrade.
    const val INITIAL_QUEUE_NAME = "channel_indexing_initial_queue"
    const val ARCHIVE_QUEUE_NAME = "channel_indexing_archive_queue"
    const val DAILY_LOOP_WORK_NAME = "channel_indexing_daily_loop"
    const val RECONCILE_LOOP_WORK_NAME = "channel_indexing_reconcile_loop"

    private const val ROUND_WORK_A = "phone_channel_index_round_a_v2"
    private const val ROUND_WORK_B = "phone_channel_index_round_b_v2"
    private const val UPLOAD_CHECK_WORK_NAME = "phone_channel_index_upload_check_v2"
    private const val RECONCILE_PERIODIC_WORK_NAME = "phone_channel_index_reconcile_v2"
    private const val RECONCILE_ONCE_WORK_NAME = "phone_channel_index_reconcile_once_v2"
    private const val PAUSED_RETRY_PREFIX = "phone_channel_index_paused_retry_"

    private const val TAG_ROUND = "phone_channel_index_round"
    private const val TAG_UPLOADS = "phone_channel_index_uploads"
    private const val TAG_RECONCILE = "phone_channel_index_reconcile"

    const val SLOT_A = "A"
    const val SLOT_B = "B"

    private fun connectedOnlyConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    private fun uploadConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()

    private fun archiveConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.UNMETERED)
        .setRequiresBatteryNotLow(true)
        .build()

    private fun roundRequest(
        slot: String,
        delayMs: Long,
        manual: Boolean = false,
        bypassCircuit: Boolean = false,
        targetChannelKey: String? = null
    ) = OneTimeWorkRequestBuilder<ChannelIndexWorker>()
        .setConstraints(
            if (manual) connectedOnlyConstraints() else archiveConstraints()
        )
        .setInitialDelay(delayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .setInputData(
            workDataOf(
                ChannelIndexWorker.KEY_WORK_TYPE to ChannelIndexWorker.WORK_TYPE_ROUND,
                ChannelIndexWorker.KEY_SLOT to slot,
                ChannelIndexWorker.KEY_BYPASS_CIRCUIT to bypassCircuit,
                ChannelIndexWorker.KEY_TARGET_CHANNEL_KEY to (targetChannelKey ?: "")
            )
        )
        .addTag(TAG_ROUND)
        .build()

    private fun workRequest(
        workType: String,
        delayMs: Long = 0L,
        manual: Boolean = false
    ) = OneTimeWorkRequestBuilder<ChannelIndexWorker>()
        .setConstraints(
            when {
                manual -> connectedOnlyConstraints()
                workType == ChannelIndexWorker.WORK_TYPE_UPLOADS -> uploadConstraints()
                else -> archiveConstraints()
            }
        )
        .setInitialDelay(delayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .setInputData(workDataOf(ChannelIndexWorker.KEY_WORK_TYPE to workType))
        .addTag(
            when (workType) {
                ChannelIndexWorker.WORK_TYPE_UPLOADS -> TAG_UPLOADS
                ChannelIndexWorker.WORK_TYPE_RECONCILE -> TAG_RECONCILE
                else -> TAG_ROUND
            }
        )
        .build()

    /**
     * Ensures background work exists on every app start:
     * - cancels legacy chains/tags from previous versions
     * - ensures daily upload check and biweekly safe reconcile periodic work
     * - ensures one archive round slot is scheduled if neither A nor B is active
     */
    fun ensureIndexingScheduled(context: Context) {
        val appContext = context.applicationContext
        cancelLegacyAndEnsurePeriodic(appContext)
        CoroutineScope(Dispatchers.IO).launch {
            ensureRoundExists(appContext)
        }
    }

    private fun cancelLegacyAndEnsurePeriodic(appContext: Context) {
        val wm = WorkManager.getInstance(appContext)
        // Cancel old legacy schedules once on every start (idempotent).
        runCatching { wm.cancelUniqueWork(INITIAL_QUEUE_NAME) }
        runCatching { wm.cancelUniqueWork(ARCHIVE_QUEUE_NAME) }
        runCatching { wm.cancelUniqueWork(DAILY_LOOP_WORK_NAME) }
        runCatching { wm.cancelUniqueWork(RECONCILE_LOOP_WORK_NAME) }
        runCatching { wm.cancelAllWorkByTag("channel_index_initial") }
        runCatching { wm.cancelAllWorkByTag("channel_index_archive") }
        runCatching { wm.cancelAllWorkByTag("channel_index_daily_loop") }
        runCatching { wm.cancelAllWorkByTag("channel_index_reconcile_loop") }

        enqueueDailyLoop(appContext)
        enqueueBiweeklyReconcileLoop(appContext)
    }

    private fun ensureRoundExists(appContext: Context) {
        val wm = WorkManager.getInstance(appContext)
        val active = runCatching {
            val a = wm.getWorkInfosForUniqueWork(ROUND_WORK_A).get()
            val b = wm.getWorkInfosForUniqueWork(ROUND_WORK_B).get()
            (a + b).any { !it.state.isFinished }
        }.getOrDefault(false)
        if (!active) {
            runCatching {
                wm.enqueueUniqueWork(
                    ROUND_WORK_A,
                    ExistingWorkPolicy.KEEP,
                    roundRequest(SLOT_A, 0L, manual = false)
                )
            }
        }
    }

    /**
     * Called by the round worker after finishing to schedule the next archive round
     * in the other slot (or by a paused retry). Uses UNMETERED + battery-not-low.
     */
    fun scheduleNextRound(context: Context, currentSlot: String, delayMs: Long) {
        val nextSlot = if (currentSlot == SLOT_A) SLOT_B else SLOT_A
        val name = if (nextSlot == SLOT_A) ROUND_WORK_A else ROUND_WORK_B
        val wm = WorkManager.getInstance(context.applicationContext)
        runCatching {
            val existing = wm.getWorkInfosForUniqueWork(name).get()
            val hasUnfinished = existing.any { !it.state.isFinished }
            if (!hasUnfinished) {
                wm.enqueueUniqueWork(
                    name,
                    ExistingWorkPolicy.KEEP,
                    roundRequest(nextSlot, delayMs, manual = false)
                )
            }
        }
    }

    fun schedulePausedRetry(
        context: Context,
        workType: String,
        delayMs: Long = FetchConfig.INDEX_PAUSED_RESCHEDULE_MS
    ) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.enqueueUniqueWork(
                PAUSED_RETRY_PREFIX + workType,
                ExistingWorkPolicy.REPLACE,
                workRequest(workType, delayMs, manual = false)
            )
        }
    }

    /**
     * User-triggered round wake (approve/add/manual retry). Runs immediately with
     * CONNECTED network constraint only.
     */
    fun triggerRoundNow(context: Context, channelKey: String? = null) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            triggerRoundNowSync(appContext, channelKey)
        }
    }

    private fun triggerRoundNowSync(appContext: Context, channelKey: String? = null) {
        cancelLegacyAndEnsurePeriodic(appContext)
        enqueueManualRoundNow(appContext, channelKey)
    }

    private fun enqueueManualRoundNow(appContext: Context, channelKey: String? = null) {
        val wm = WorkManager.getInstance(appContext)
        runCatching {
            val a = wm.getWorkInfosForUniqueWork(ROUND_WORK_A).get()
            val b = wm.getWorkInfosForUniqueWork(ROUND_WORK_B).get()
            val aRunning = a.any { it.state == WorkInfo.State.RUNNING }
            val bRunning = b.any { it.state == WorkInfo.State.RUNNING }

            val targetSlot: String
            val targetName: String
            val targetExisting: List<WorkInfo>
            when {
                aRunning && !bRunning -> {
                    targetSlot = SLOT_B
                    targetName = ROUND_WORK_B
                    targetExisting = b
                }
                bRunning && !aRunning -> {
                    targetSlot = SLOT_A
                    targetName = ROUND_WORK_A
                    targetExisting = a
                }
                a.any { !it.state.isFinished } -> {
                    targetSlot = SLOT_A
                    targetName = ROUND_WORK_A
                    targetExisting = a
                }
                b.any { !it.state.isFinished } -> {
                    targetSlot = SLOT_B
                    targetName = ROUND_WORK_B
                    targetExisting = b
                }
                else -> {
                    targetSlot = SLOT_A
                    targetName = ROUND_WORK_A
                    targetExisting = emptyList()
                }
            }

            val hasRunningTarget = targetExisting.any { it.state == WorkInfo.State.RUNNING }
            if (!hasRunningTarget) {
                val hasQueuedTarget = targetExisting.any { !it.state.isFinished }
                val policy = if (hasQueuedTarget) {
                    ExistingWorkPolicy.REPLACE
                } else {
                    ExistingWorkPolicy.KEEP
                }
                wm.enqueueUniqueWork(
                    targetName,
                    policy,
                    roundRequest(
                        targetSlot,
                        0L,
                        manual = true,
                        bypassCircuit = true,
                        targetChannelKey = channelKey
                    )
                )
            }
        }
    }

    // ── Legacy public API kept source-compatible; all route to the new scheduler ──

    fun enqueueInitialSync(context: Context, channelKey: String, channelUrl: String) {
        triggerRoundNow(context)
    }

    fun enqueueArchivePass(context: Context, channelKey: String, channelUrl: String) {
        triggerRoundNow(context)
    }

    fun enqueueAdd(context: Context, channelKey: String, channelUrl: String) {
        triggerRoundNow(context)
    }

    fun enqueueReconcileSync(context: Context, channelKey: String, channelUrl: String) {
        val appContext = context.applicationContext
        if (channelKey.isBlank()) {
            triggerRoundNow(appContext)
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            val state = runCatching {
                AppDatabase.getDatabase(appContext)
                    .videoLibraryDao()
                    .getIndexState(channelKey)
            }.getOrNull()
            if (state?.isComplete == true) {
                cancelLegacyAndEnsurePeriodic(appContext)
                enqueueReconcileOnce(appContext)
            } else {
                // Incomplete channel: never a silent no-op; run a round instead.
                triggerRoundNowSync(appContext, channelKey)
            }
        }
    }

    fun enqueueFullSync(context: Context, channelKey: String, channelUrl: String) {
        enqueueReconcileSync(context, channelKey, channelUrl)
    }

    private fun enqueueReconcileOnce(appContext: Context) {
        val wm = WorkManager.getInstance(appContext)
        runCatching {
            val existing = wm.getWorkInfosForUniqueWork(RECONCILE_ONCE_WORK_NAME).get()
            if (existing.none { !it.state.isFinished }) {
                wm.enqueueUniqueWork(
                    RECONCILE_ONCE_WORK_NAME,
                    ExistingWorkPolicy.KEEP,
                    workRequest(ChannelIndexWorker.WORK_TYPE_RECONCILE, 0L, manual = true)
                )
            }
        }
    }

    fun enqueueDailyLoop(context: Context) {
        val appContext = context.applicationContext
        val request = PeriodicWorkRequestBuilder<ChannelIndexWorker>(24, TimeUnit.HOURS)
            .setConstraints(uploadConstraints())
            .setInputData(
                workDataOf(
                    ChannelIndexWorker.KEY_WORK_TYPE to ChannelIndexWorker.WORK_TYPE_UPLOADS
                )
            )
            .addTag(TAG_UPLOADS)
            .build()
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            UPLOAD_CHECK_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Bi-weekly safe reconciliation (no destructive deletes) on unmetered network and
     * battery-not-low. Legacy charging requirement has been removed.
     */
    fun enqueueBiweeklyReconcileLoop(context: Context) {
        val appContext = context.applicationContext
        val request = PeriodicWorkRequestBuilder<ChannelIndexWorker>(14, TimeUnit.DAYS)
            .setConstraints(archiveConstraints())
            .setInputData(
                workDataOf(
                    ChannelIndexWorker.KEY_WORK_TYPE to ChannelIndexWorker.WORK_TYPE_RECONCILE
                )
            )
            .addTag(TAG_RECONCILE)
            .build()
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            RECONCILE_PERIODIC_WORK_NAME,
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
     * Cancels any legacy scheduled or running indexing jobs for this channel.
     */
    fun cancelChannelIndexing(context: Context, channelKey: String) {
        WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(channelKey)
    }

    /**
     * Legacy bootstrap entry point retained for source compatibility.
     */
    @Deprecated("Use ensureIndexingScheduled(context)")
    fun bootstrapOldChannels(context: Context, database: AppDatabase, scope: CoroutineScope) {
        ensureIndexingScheduled(context)
    }
}
