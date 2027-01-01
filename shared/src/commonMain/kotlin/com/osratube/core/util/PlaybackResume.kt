package com.osratube.core.util

private const val MIN_RESUME_POSITION_MS = 5_000L
private const val END_RESUME_GUARD_MS = 15_000L
private const val NEAR_END_PERCENT = 0.95

/**
 * Resolves where playback should start from a saved position.
 * Positions at/before 5s, within the last 15s, or in the last 5% restart from 0.
 */
fun resolveResumePositionMs(lastPositionMs: Long, durationMs: Long): Long {
    if (lastPositionMs <= MIN_RESUME_POSITION_MS) return 0L
    if (durationMs > 0L) {
        val remainingMs = durationMs - lastPositionMs
        if (remainingMs <= END_RESUME_GUARD_MS) return 0L
        if (lastPositionMs.toDouble() >= durationMs.toDouble() * NEAR_END_PERCENT) return 0L
    }
    return lastPositionMs
}
