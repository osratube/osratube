package com.osratube.tv.worker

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
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Android TV background indexing scheduler.
 *
 * New round engine uses two alternating unique WorkManager slots (A/B) with KEEP,
 * so at most one round runs at a time and a finished round can schedule the next one
 * without replacing itself. TV work constraints require network only.
 */
object ChannelIndexScheduler {

    // Legacy names kept for source compatibility / cancellation on upgrade.
    const val INITIAL_QUEUE_NAME = "tv_channel_indexing_initial_queue"
    const val ARCHIVE_QUEUE_NAME = "tv_channel_indexing_archive_queue"
    const val DAILY_LOOP_WORK_NAME = "tv_channel_indexing_daily_loop"
    const val RECONCILE_LOOP_WORK_NAME = "tv_channel_indexing_reconcile_loop"

    private const val ROUND_WORK_A = "tv_channel_index_round_a_v2"
    private const val ROUND_WORK_B = "tv_channel_index_round_b_v2"
    private const val UPLOAD_CHECK_WORK_NAME = "tv_channel_index_upload_check_v2"
    private const val RECONCILE_PERIODIC_WORK_NAME = "tv_channel_index_reconcile_v2"
    private const val RECONCILE_ONCE_WORK_NAME = "tv_channel_index_reconcile_once_v2"
    private const val PAUSED_RETRY_PREFIX = "tv_channel_index_paused_retry_"

    const val SLOT_A = "A"
    const val SLOT_B = "B"

    private fun networkConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    private fun roundRequest(
        slot: String,
        delayMs: Long,
        bypassCircuit: Boolean = false,
        targetChannelKey: String? = null
    ) = OneTimeWorkRequestBuilder<ChannelIndexWorker>()
        .setConstraints(networkConstraints())
        .setInitialDelay(delayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .setInputData(
            workDataOf(
                ChannelIndexWorker.KEY_WORK_TYPE to ChannelIndexWorker.WORK_TYPE_ROUND,
                ChannelIndexWorker.KEY_SLOT to slot,
                ChannelIndexWorker.KEY_BYPASS_CIRCUIT to bypassCircuit,
                ChannelIndexWorker.KEY_TARGET_CHANNEL_KEY to (targetChannelKey ?: "")
            )
        )
        .addTag("channel_index_round")
        .build()

    private fun workRequest(workType: String, delayMs: Long = 0L) = OneTimeWorkRequestBuilder<ChannelIndexWorker>()
        .setConstraints(networkConstraints())
        .setInitialDelay(delayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .setInputData(workDataOf(ChannelIndexWorker.KEY_WORK_TYPE to workType))
        .addTag("channel_index_$workType")
        .build()

    /**
     * Ensures background work exists on every app start:
     * - cancels legacy chains from previous versions
     * - ensures daily upload check and biweekly safe reconcile periodic work
     * - ensures one round slot is scheduled if neither A nor B is active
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
        runCatching { wm.cancelAllWorkByTag("channel_index_initial") }
        runCatching { wm.cancelAllWorkByTag("channel_index_archive") }
        runCatching { wm.cancelUniqueWork(DAILY_LOOP_WORK_NAME) }
        runCatching { wm.cancelUniqueWork(RECONCILE_LOOP_WORK_NAME) }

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
                    roundRequest(SLOT_A, 0L)
                )
            }
        }
    }

    /** Called by the round worker after finishing to schedule the next round in the other slot. */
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
                    roundRequest(nextSlot, delayMs)
                )
            }
        }
    }

    fun schedulePausedRetry(context: Context, workType: String, delayMs: Long = FetchConfig.INDEX_PAUSED_RESCHEDULE_MS) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.enqueueUniqueWork(
                PAUSED_RETRY_PREFIX + workType,
                ExistingWorkPolicy.REPLACE,
                workRequest(workType, delayMs)
            )
        }
    }

    fun triggerRoundNow(context: Context, channelKey: String? = null) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            cancelLegacyAndEnsurePeriodic(appContext)
            val wm = WorkManager.getInstance(appContext)
            runCatching {
                val a = wm.getWorkInfosForUniqueWork(ROUND_WORK_A).get()
                val b = wm.getWorkInfosForUniqueWork(ROUND_WORK_B).get()
                val aRunning = a.any { it.state == WorkInfo.State.RUNNING }
                val bRunning = b.any { it.state == WorkInfo.State.RUNNING }
                val slot: String
                val name: String
                val existing: List<WorkInfo>
                when {
                    aRunning && !bRunning -> {
                        slot = SLOT_B
                        name = ROUND_WORK_B
                        existing = b
                    }
                    bRunning && !aRunning -> {
                        slot = SLOT_A
                        name = ROUND_WORK_A
                        existing = a
                    }
                    a.any { !it.state.isFinished } -> {
                        slot = SLOT_A
                        name = ROUND_WORK_A
                        existing = a
                    }
                    b.any { !it.state.isFinished } -> {
                        slot = SLOT_B
                        name = ROUND_WORK_B
                        existing = b
                    }
                    else -> {
                        slot = SLOT_A
                        name = ROUND_WORK_A
                        existing = emptyList()
                    }
                }
                if (existing.none { it.state == WorkInfo.State.RUNNING }) {
                    val policy = if (existing.any { !it.state.isFinished }) {
                        ExistingWorkPolicy.REPLACE
                    } else {
                        ExistingWorkPolicy.KEEP
                    }
                    wm.enqueueUniqueWork(
                        name,
                        policy,
                        roundRequest(
                            slot,
                            0L,
                            bypassCircuit = true,
                            targetChannelKey = channelKey
                        )
                    )
                }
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
        val wm = WorkManager.getInstance(appContext)
        runCatching {
            wm.enqueueUniqueWork(
                RECONCILE_ONCE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                workRequest(ChannelIndexWorker.WORK_TYPE_RECONCILE)
            )
        }
    }

    fun enqueueFullSync(context: Context, channelKey: String, channelUrl: String) {
        enqueueReconcileSync(context, channelKey, channelUrl)
    }

    fun enqueueDailyLoop(context: Context) {
        val appContext = context.applicationContext
        val request = PeriodicWorkRequestBuilder<ChannelIndexWorker>(24, TimeUnit.HOURS)
            .setConstraints(networkConstraints())
            .setInputData(workDataOf(ChannelIndexWorker.KEY_WORK_TYPE to ChannelIndexWorker.WORK_TYPE_UPLOADS))
            .addTag("channel_index_daily_loop")
            .build()
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            UPLOAD_CHECK_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueBiweeklyReconcileLoop(context: Context) {
        val appContext = context.applicationContext
        val request = PeriodicWorkRequestBuilder<ChannelIndexWorker>(14, TimeUnit.DAYS)
            .setConstraints(networkConstraints())
            .setInputData(workDataOf(ChannelIndexWorker.KEY_WORK_TYPE to ChannelIndexWorker.WORK_TYPE_RECONCILE))
            .addTag("channel_index_reconcile_loop")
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

    fun cancelChannelIndexing(context: Context, channelKey: String) {
        WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(channelKey)
    }

    @Deprecated("Use ensureIndexingScheduled(context)")
    fun bootstrapOldChannels(context: Context, database: AppDatabase, scope: CoroutineScope) {
        ensureIndexingScheduled(context)
    }
}
