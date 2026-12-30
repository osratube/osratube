package com.osratube.data.repository

import com.osratube.core.util.nowMillis
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Process-wide playback activity signal shared by player screens and background indexing.
 * Workers must never block while a video is playing; they check this and reschedule.
 *
 * The flag is a boolean (not a counter) and carries a last-updated timestamp so a stale
 * "playing" signal left behind by a killed process is ignored after a few hours.
 */
object PlaybackActivityTracker {
    private const val STALE_AFTER_MS = 6 * 60 * 60 * 1000L

    private data class State(
        val playing: Boolean = false,
        val updatedAtMs: Long = 0L
    )

    private val state = MutableStateFlow(State())

    fun isPlaying(): Boolean {
        val current = state.value
        if (!current.playing) return false
        val age = nowMillis() - current.updatedAtMs
        if (age > STALE_AFTER_MS) {
            state.value = State(playing = false, updatedAtMs = 0L)
            return false
        }
        return true
    }

    fun startPlayback() {
        state.value = State(playing = true, updatedAtMs = nowMillis())
    }

    fun stopPlayback() {
        state.value = State(playing = false, updatedAtMs = 0L)
    }

    fun setPlaying(playing: Boolean) {
        state.value = if (playing) {
            State(playing = true, updatedAtMs = nowMillis())
        } else {
            State(playing = false, updatedAtMs = 0L)
        }
    }

    fun resetForTest() {
        state.value = State()
    }
}
