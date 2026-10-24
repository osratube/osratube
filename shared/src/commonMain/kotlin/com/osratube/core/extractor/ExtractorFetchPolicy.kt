package com.osratube.core.extractor

import com.osratube.core.config.FetchConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

object ExtractorFetchPolicy {
    private val mutex = Mutex()
    private val random = Random.Default

    suspend fun <T> execute(block: suspend () -> T): T {
        return mutex.withLock {
            val delayMs = if (FetchConfig.REQUEST_DELAY_MAX_MS > FetchConfig.REQUEST_DELAY_MIN_MS) {
                random.nextLong(
                    FetchConfig.REQUEST_DELAY_MIN_MS,
                    FetchConfig.REQUEST_DELAY_MAX_MS + 1
                )
            } else {
                FetchConfig.REQUEST_DELAY_MIN_MS
            }
            delay(delayMs)
            withContext(Dispatchers.IO) { block() }
        }
    }
}
