package com.osratube.tv.data

import java.util.Locale

fun formatDuration(seconds: Long): String {
    if (seconds <= 0L) return ""
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, secs)
    }
}

fun formatCompactCount(count: Long): String {
    if (count < 0) return ""
    return when {
        count < 1_000 -> count.toString()
        count < 1_000_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        count < 1_000_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        else -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
    }
}
