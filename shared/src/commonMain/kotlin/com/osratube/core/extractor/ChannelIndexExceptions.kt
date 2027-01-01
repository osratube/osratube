package com.osratube.core.extractor

/**
 * Thrown when a source receives HTTP 429 / reCAPTCHA / explicit rate limiting.
 * The indexing engine treats this as a circuit-breaker event.
 */
class RateLimitException(
    message: String = "Rate limited",
    val retryAfterMs: Long? = null,
    cause: Throwable? = null
) : PlatformIoException(message, cause)

/**
 * Thrown when a persisted page token cannot be parsed or was rejected by the source.
 * The engine falls back to restarting the channel from page 1 and skipping existing videos.
 */
class StalePageTokenException(
    message: String = "Stale or invalid page token",
    cause: Throwable? = null
) : Exception(message, cause)
