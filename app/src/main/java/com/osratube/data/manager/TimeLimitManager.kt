package com.osratube.data.manager

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.*

class TimeLimitManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("osratube_timelimits", Context.MODE_PRIVATE)

    private fun getTodayDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun getKey(profileId: String): String {
        return "time_${profileId}_${getTodayDate()}"
    }

    fun addWatchedSeconds(profileId: String, seconds: Long) {
        val current = getWatchedSecondsToday(profileId)
        prefs.edit().putLong(getKey(profileId), current + seconds).apply()
    }

    fun getWatchedSecondsToday(profileId: String): Long {
        return prefs.getLong(getKey(profileId), 0L)
    }

    fun hasReachedLimit(profileId: String, limitMinutes: Int, enabled: Boolean = true): Boolean {
        if (!enabled || limitMinutes <= 0) return false
        val watchedMinutes = getWatchedSecondsToday(profileId) / 60
        return watchedMinutes >= limitMinutes
    }

    fun getRemainingMinutes(profileId: String, limitMinutes: Int): Int {
        if (limitMinutes <= 0) return -1
        val watchedMinutes = (getWatchedSecondsToday(profileId) / 60).toInt()
        val remaining = limitMinutes - watchedMinutes
        return if (remaining > 0) remaining else 0
    }
}
