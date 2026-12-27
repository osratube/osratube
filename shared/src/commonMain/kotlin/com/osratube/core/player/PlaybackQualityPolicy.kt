package com.osratube.core.player

import com.osratube.core.model.QualityTrack

object PlaybackQualityPolicy {

    /** Parses parent's default_quality. "auto" (or blank) means no explicit height cap. */
    fun parseCapHeight(setting: String?): Int? {
        val normalized = setting?.trim()?.lowercase().orEmpty()
        if (normalized.isBlank() || normalized == "auto") return null
        return normalized.toIntOrNull()?.takeIf { it > 0 }
    }

    /**
     * Keeps tracks within the parent cap. If cap is smaller than all available tracks,
     * keeps the lowest available track so playback still works.
     */
    fun filterByCap(tracks: List<QualityTrack>, capHeight: Int?): List<QualityTrack> {
        if (tracks.isEmpty() || capHeight == null) return tracks
        val withinCap = tracks.filter { it.height in 1..capHeight }
        if (withinCap.isNotEmpty()) return withinCap
        val lowestHeight = tracks.minOfOrNull { it.height } ?: return tracks
        return tracks.filter { it.height == lowestHeight }
    }

    /**
     * Picks a conservative starting quality from the current network estimate.
     * The parent cap is a hard upper bound.
     */
    fun chooseStartTrack(
        tracks: List<QualityTrack>,
        capHeight: Int?,
        networkEstimateKbps: Int?
    ): QualityTrack? {
        val candidates = filterByCap(tracks, capHeight)
        if (candidates.isEmpty()) return null

        val budgetKbps = estimatedBudgetKbps(networkEstimateKbps)
        val sorted = candidates.sortedWith(
            compareByDescending<QualityTrack> { it.height }
                .thenByDescending { it.isVideoOnly }
                .thenByDescending { it.bitrateKbps }
        )
        val withinBudget = sorted.filter { track ->
            if (track.bitrateKbps > 0) {
                track.bitrateKbps <= budgetKbps
            } else {
                track.height <= fallbackHeightBudget(budgetKbps)
            }
        }
        return withinBudget.firstOrNull() ?: sorted.lastOrNull()
    }

    private fun estimatedBudgetKbps(networkEstimateKbps: Int?): Int {
        if (networkEstimateKbps == null || networkEstimateKbps <= 0) return 700
        return (networkEstimateKbps * 0.65).toInt().coerceAtLeast(200)
    }

    private fun fallbackHeightBudget(budgetKbps: Int): Int = when {
        budgetKbps < 500 -> 240
        budgetKbps < 1000 -> 360
        budgetKbps < 2000 -> 480
        budgetKbps < 3500 -> 720
        else -> 1080
    }
}
