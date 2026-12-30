package com.osratube.extractor

import java.util.Collections
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Call

/**
 * Tracks OkHttp calls started during a suspend indexing fetch and cancels them when the
 * coroutine is cancelled (e.g. onboarding hard timeout or user skip).
 */
object NetworkCallCancellation {
    private val currentCalls = ThreadLocal<MutableList<Call>?>()

    fun register(call: Call) {
        currentCalls.get()?.let { calls ->
            synchronized(calls) { calls.add(call) }
        }
    }

    fun unregister(call: Call) {
        currentCalls.get()?.let { calls ->
            synchronized(calls) { calls.remove(call) }
        }
    }

    suspend fun <T> withCancellableCalls(block: suspend () -> T): T = coroutineScope {
        val calls = Collections.synchronizedList(mutableListOf<Call>())
        val job = coroutineContext[Job]
        val handle = job?.invokeOnCompletion { cause ->
            if (cause != null) {
                val snapshot = synchronized(calls) { calls.toList() }
                snapshot.forEach { call -> runCatching { call.cancel() } }
            }
        }
        try {
            withContext(Dispatchers.IO) {
                currentCalls.set(calls)
                try {
                    block()
                } finally {
                    currentCalls.remove()
                }
            }
        } catch (e: CancellationException) {
            val snapshot = synchronized(calls) { calls.toList() }
            snapshot.forEach { call -> runCatching { call.cancel() } }
            throw e
        } catch (e: Exception) {
            if (coroutineContext[Job]?.isActive == false) {
                val snapshot = synchronized(calls) { calls.toList() }
                snapshot.forEach { call -> runCatching { call.cancel() } }
                throw CancellationException("HTTP call cancelled", e)
            }
            throw e
        } finally {
            handle?.dispose()
        }
    }
}
