package com.osratube.data.manager

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class DailyWatchSeconds(
    val date: LocalDate,
    val seconds: Long
)

class TimeLimitManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("osratube_timelimits", Context.MODE_PRIVATE)
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    private fun getKey(profileId: String, date: LocalDate = LocalDate.now()): String {
        return "time_${profileId}_${date.format(dateFormatter)}"
    }

    @Synchronized
    fun addWatchedSeconds(profileId: String, seconds: Long) {
        if (seconds <= 0) return
        val current = getWatchedSecondsToday(profileId)
        prefs.edit().putLong(getKey(profileId), current + seconds).apply()
    }

    fun getWatchedSecondsToday(profileId: String): Long {
        return prefs.getLong(getKey(profileId), 0L)
    }

    fun getWatchedSecondsForDate(profileId: String, date: LocalDate): Long {
        return prefs.getLong(getKey(profileId, date), 0L)
    }

    fun getLast7Days(profileId: String, endDate: LocalDate = LocalDate.now()): List<DailyWatchSeconds> {
        return (6 downTo 0).map { daysAgo ->
            val date = endDate.minusDays(daysAgo.toLong())
            DailyWatchSeconds(date, getWatchedSecondsForDate(profileId, date))
        }
    }

    fun getWatchedSecondsLast7Days(profileId: String, endDate: LocalDate = LocalDate.now()): Long {
        return getLast7Days(profileId, endDate).sumOf { it.seconds }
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
