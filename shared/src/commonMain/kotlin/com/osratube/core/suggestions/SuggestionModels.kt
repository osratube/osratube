package com.osratube.core.suggestions

import com.osratube.core.util.TextNormalizer

/**
 * One candidate video for the local suggestion engine.
 * Candidates must already be restricted to the child's approved channels and
 * must not include blocked/deleted/hidden videos.
 */
data class SuggestionCandidate(
    val videoId: String,
    val channelKey: String,
    val channelUrl: String,
    val title: String,
    val normalizedTitle: String = TextNormalizer.normalize(title),
    val channelName: String = "",
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0L,
    val publishedAtEpochMs: Long = -1L,
    val cachedAt: Long = 0L,
    val uploadDateText: String? = null,
    val viewCount: Long = -1L,
    val isShort: Boolean = false
)

data class SuggestionHistoryItem(
    val videoId: String,
    val channelKey: String,
    val channelUrl: String = "",
    val lastPositionMs: Long = 0L,
    val durationSeconds: Long = 0L,
    val lastWatchedAt: Long = 0L,
    val completedAtEpochMs: Long = 0L
)

data class SuggestionRequest(
    val profileId: String,
    val currentVideoId: String,
    val currentChannelKey: String,
    val currentTitle: String,
    val currentDurationSeconds: Long = 0L,
    val currentPublishedAtEpochMs: Long = -1L,
    val allowedChannelKeys: Set<String>,
    val candidates: List<SuggestionCandidate>,
    val history: List<SuggestionHistoryItem> = emptyList(),
    val sessionPlayedVideoIds: Set<String> = emptySet(),
    val nowMs: Long,
    val dayEpoch: Long = nowMs / (24L * 60L * 60L * 1000L),
    val maxResults: Int = DEFAULT_MAX_RESULTS
) {
    companion object {
        const val MILLIS_PER_DAY: Long = 24L * 60L * 60L * 1000L
        const val DEFAULT_MAX_RESULTS: Int = 10
    }
}

enum class SuggestionCategory {
    NEXT_IN_SERIES,
    SIMILAR,
    FAVORITE_CHANNEL,
    FRESH
}

data class SuggestedVideo(
    val candidate: SuggestionCandidate,
    val score: Double,
    val category: SuggestionCategory
)

data class SuggestionResult(
    val items: List<SuggestedVideo>,
    val bestForAutoplay: SuggestedVideo? = items.firstOrNull()
)

data class SuggestionWeights(
    val textSimilarity: Double = 0.35,
    val sequelBonus: Double = 0.25,
    val channelAffinity: Double = 0.20,
    val freshness: Double = 0.12,
    val durationCloseness: Double = 0.08,
    val fullyWatchedPenalty: Double = 0.35,
    val recencyHalfLifeDays: Double = 7.0,
    val newMaxAgeDays: Double = 30.0,
    val mmrLambda: Double = 0.70,
    val maxPerChannel: Int = 2,
    val maxCandidates: Int = 300,
    val sequelMaxGapDays: Long = 60L
)
