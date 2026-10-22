package com.osratube.data.manager

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

class SponsorBlockManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("osratube_sponsorblock", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val KEY_ENABLED = "sponsorblock_enabled"
    }

    var isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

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
        } catch (e: Exception) {
            Log.d("OsraTube", "No sponsor segments found or connection error")
            emptyList()
        }
    }
}
