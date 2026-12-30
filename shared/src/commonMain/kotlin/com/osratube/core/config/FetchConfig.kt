package com.osratube.core.config

object FetchConfig {
    const val MAX_VIDEOS_PER_CHANNEL = 100

    // New round-based indexing engine (Phase A). Legacy constants above stay for old platform paths.
    const val INDEX_SAFETY_MAX_VIDEOS_PER_CHANNEL = 10_000
    const val INDEX_PAGES_PER_CHANNEL_PER_ROUND = 1
    const val INDEX_CHANNEL_ROUND_BUDGET_MS = 3 * 60 * 1000L
    const val INDEX_ROUND_DELAY_MIN_MS = 2 * 60 * 1000L
    const val INDEX_ROUND_DELAY_MAX_MS = 6 * 60 * 1000L
    const val INDEX_ONBOARDING_TOTAL_VIDEO_BUDGET = 60
    const val INDEX_PAUSED_RESCHEDULE_MS = 10 * 60 * 1000L
    const val INDEX_CIRCUIT_FAILURE_THRESHOLD = 3
    const val INDEX_CIRCUIT_OPEN_DURATION_MS = 60 * 60 * 1000L
    const val INDEX_SYSTEMIC_FAILURE_DELAY_MS = 30 * 60 * 1000L
    const val INDEX_MANUAL_BYPASS_COOLDOWN_MS = 2 * 60 * 1000L
    const val INDEX_DAILY_UPLOAD_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L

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
