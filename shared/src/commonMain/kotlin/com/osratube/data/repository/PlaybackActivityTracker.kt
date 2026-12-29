package com.osratube.data.repository

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Process-wide playback activity signal shared by player screens and background indexing.
 * Workers must never block while a video is playing; they check this and reschedule.
 */
object PlaybackActivityTracker {
    private val activePlayers = MutableStateFlow(0)

    fun isPlaying(): Boolean = activePlayers.value > 0

    fun startPlayback() {
        activePlayers.value = activePlayers.value + 1
    }

    fun stopPlayback() {
        activePlayers.value = (activePlayers.value - 1).coerceAtLeast(0)
    }

    fun setPlaying(playing: Boolean) {
        activePlayers.value = if (playing) 1 else 0
    }

    fun resetForTest() {
        activePlayers.value = 0
    }
}
