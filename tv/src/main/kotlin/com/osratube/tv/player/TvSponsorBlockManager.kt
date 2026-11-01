package com.osratube.tv.player

import android.util.Log
import com.osratube.core.storage.KeyValueStore
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

class TvSponsorBlockManager(private val store: KeyValueStore) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val KEY_ENABLED = "sponsorblock_enabled"
    }

    var isEnabled: Boolean
        get() = store.getBoolean(KEY_ENABLED, true)
        set(value) = store.putBoolean(KEY_ENABLED, value)

    fun getSponsorSegments(videoId: String): List<Pair<Long, Long>> {
        if (!isEnabled || videoId.isBlank()) return emptyList()

        return try {
            val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId&categories=[\"sponsor\"]"
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) return emptyList()

            val body = response.body?.string() ?: return emptyList()
            val jsonArray = JSONArray(body)
            val segments = mutableListOf<Pair<Long, Long>>()

            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val segment = obj.getJSONArray("segment")
                val startMs = (segment.getDouble(0) * 1000).toLong()
                val endMs = (segment.getDouble(1) * 1000).toLong()
                segments.add(Pair(startMs, endMs))
            }
            segments
        } catch (_: Exception) {
            Log.d("OsraTubeTV", "No sponsor segments found or connection error")
            emptyList()
        }
    }
}
