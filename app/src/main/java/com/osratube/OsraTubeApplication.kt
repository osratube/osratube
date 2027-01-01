package com.osratube

import android.app.Application
import androidx.media3.cast.Cast
import androidx.media3.cast.CastParams
import androidx.media3.common.util.UnstableApi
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

        ChannelIndexScheduler.ensureIndexingScheduled(this)
    }
}
