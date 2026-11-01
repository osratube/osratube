package com.osratube.core.config

object FetchConfig {
    const val MAX_VIDEOS_PER_CHANNEL = 100

    const val HOME_REFRESH_TTL_MS = 2 * 60 * 60 * 1000L
    const val MANUAL_REFRESH_COOLDOWN_MS = 10 * 60 * 1000L

    const val REQUEST_DELAY_MIN_MS = 1_000L
    const val REQUEST_DELAY_MAX_MS = 3_000L

    const val DEEP_SEARCH_MAX_PAGES = 5

    private const val BACKOFF_BASE_MS = 60_000L
    private const val BACKOFF_MAX_MS = 60 * 60 * 1000L

    fun backoffDelayMs(consecutiveFailures: Int): Long {
        if (consecutiveFailures <= 0) return 0L
        val multiplier = 1L shl (consecutiveFailures - 1).coerceAtMost(6)
        return (BACKOFF_BASE_MS * multiplier).coerceAtMost(BACKOFF_MAX_MS)
    }
}
