package com.osratube.core.search

/**
 * In-memory, per-key search session holder. It is intentionally not saveable
 * across process death; callers own the holder for the lifetime of a profile
 * or parent session and clear it at session boundaries.
 */
class SearchSessionHolder<K, T>(
    private val trim: (T) -> T = { it },
) {
    private val sessions = mutableMapOf<K, T>()

    fun get(key: K): T? = sessions[key]

    fun containsKey(key: K): Boolean = sessions.containsKey(key)

    fun getOrPut(key: K, create: () -> T): T {
        sessions[key]?.let { return it }
        val created = trim(create())
        sessions[key] = created
        return created
    }

    fun put(key: K, value: T) {
        sessions[key] = trim(value)
    }

    fun update(key: K, transform: (T) -> T): T? {
        val current = sessions[key] ?: return null
        val updated = trim(transform(current))
        sessions[key] = updated
        return updated
    }

    fun clear(key: K) {
        sessions.remove(key)
    }

    fun clearAll() {
        sessions.clear()
    }

    fun size(): Int = sessions.size
}
