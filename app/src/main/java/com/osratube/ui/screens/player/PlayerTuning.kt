package com.osratube.ui.screens.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl

@OptIn(UnstableApi::class)
fun createPlayerLoadControl(): DefaultLoadControl {
    val maxHeap = Runtime.getRuntime().maxMemory()
    val safeTargetBytes = minOf(
        MAX_TARGET_BUFFER_BYTES,
        (maxHeap / 8L).coerceAtLeast(MIN_TARGET_BUFFER_BYTES.toLong()).toInt()
    )
    return DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            MIN_BUFFER_MS,
            MAX_BUFFER_MS,
            DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS,
            DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
        )
        .setTargetBufferBytes(safeTargetBytes)
        .build()
}

private const val MIN_BUFFER_MS = 50_000
private const val MAX_BUFFER_MS = 300_000
private const val MAX_TARGET_BUFFER_BYTES = 48 * 1024 * 1024
private const val MIN_TARGET_BUFFER_BYTES = 8 * 1024 * 1024
