package com.osratube.ui.screens.player

import android.content.Context
import android.net.ConnectivityManager

object NetworkSpeedEstimator {
    fun estimateDownstreamKbps(context: Context): Int? {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return null
            val capabilities = cm.getNetworkCapabilities(cm.activeNetwork) ?: return null
            capabilities.linkDownstreamBandwidthKbps.takeIf { it > 0 }
        }.getOrNull()
    }
}
