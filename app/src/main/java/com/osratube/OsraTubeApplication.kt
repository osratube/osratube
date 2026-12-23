package com.osratube

import android.app.Application
import androidx.media3.cast.Cast
import androidx.media3.cast.CastParams
import androidx.media3.common.util.UnstableApi
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import com.osratube.worker.ChannelIndexScheduler

@OptIn(UnstableApi::class)
class OsraTubeApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        Cast.getSingletonInstance(this).initialize(
            CastParams.Builder()
                .setRemoteToLocalEnabled(false)
                .setShowSystemOutputSwitcherOnCastButtonClick(false)
                .build()
        )

        val database = com.osratube.data.local.AppDatabase.getDatabase(this)
        com.osratube.worker.ChannelIndexScheduler.enqueueDailyLoop(this)
        com.osratube.worker.ChannelIndexScheduler.enqueueBiweeklyReconcileLoop(this)
        com.osratube.worker.ChannelIndexScheduler.bootstrapOldChannels(
            this,
            database,
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default)
        )
    }
}
