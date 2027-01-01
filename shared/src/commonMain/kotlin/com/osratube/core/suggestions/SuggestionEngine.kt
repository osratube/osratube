package com.osratube.core.suggestions

import com.osratube.core.util.TextNormalizer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure local suggestion engine. No Android/Room/network dependencies.
 * Candidates are supplied by a repository after filtering to the profile's approved channels.
 */
class SuggestionEngine(
    private val weights: SuggestionWeights = SuggestionWeights()
) {
    fun suggest(request: SuggestionRequest): SuggestionResult {
        val allowed = request.allowedChannelKeys
        if (allowed.isEmpty() || request.maxResults <= 0) {
            return SuggestionResult(emptyList(), null)
        }
        val candidates = request.candidates
            .asSequence()
            .filter { it.channelKey in allowed }
            .filter { it.videoId.isNotBlank() && it.videoId != request.currentVideoId }
            .filter { it.videoId !in request.sessionPlayedVideoIds }
            .filter { !it.isShort }
            .distinctBy { "${it.channelKey}:${it.videoId}" }
            .take(weights.maxCandidates.coerceAtLeast(1))
            .toList()
        if (candidates.isEmpty()) {
            return SuggestionResult(emptyList(), null)
        }

        val currentNormalized = normalizeForEngine(request.currentTitle)
        val currentTokens = tokenizeTitle(request.currentTitle)
        val currentSeries = parseSeries(currentNormalized)
        val candidateTokens = candidates.associate { candidate ->
            candidateKey(candidate) to tokenizeTitle(candidate.title)
        }
        val documentFrequency = mutableMapOf<String, Int>()
        candidateTokens.values.forEach { tokens ->
            tokens.forEach { token ->
                documentFrequency[token] = (documentFrequency[token] ?: 0) + 1
            }
        }
        val docCount = candidates.size
        fun inverseDocumentFrequency(token: String): Double {
            val df = documentFrequency[token] ?: 0
            return ln((docCount + 1.0) / (df + 1.0)) + 1.0
        }

        val historyByVideo = request.history
            .asSequence()
            .filter { it.videoId.isNotBlank() }
            .distinctBy { it.videoId }
            .associateBy { it.videoId }
        val historyChannelAffinity = mutableMapOf<String, Double>()
        val seenHistoryPerChannel = mutableMapOf<String, MutableSet<String>>()
        for (item in historyByVideo.values) {
            val channelKey = resolveHistoryChannelKey(item, allowed)
            if (channelKey == null) continue
            val seen = seenHistoryPerChannel.getOrPut(channelKey) { mutableSetOf() }
            if (!seen.add(item.videoId)) continue
            val ageDays = ageDays(request.nowMs, item.lastWatchedAt)
            val decay = 0.5.pow(ageDays / weights.recencyHalfLifeDays.coerceAtLeast(0.1))
            historyChannelAffinity[channelKey] =
                (historyChannelAffinity[channelKey] ?: 0.0) + decay
        }
        val maxChannelAffinity = historyChannelAffinity.values.maxOrNull() ?: 0.0

        val scored = candidates.map { candidate ->
            val key = candidateKey(candidate)
            val tokens = candidateTokens[key].orEmpty()
            val series = parseSeries(normalizeForEngine(candidate.title))
            val sameSeries = isSameSeries(
                currentChannelKey = request.currentChannelKey,
                currentSeries = currentSeries,
                candidateChannelKey = candidate.channelKey,
                candidateSeries = series,
                currentPublishedAt = request.currentPublishedAtEpochMs,
                candidatePublishedAt = candidate.publishedAtEpochMs
            )
            val episodeGap = if (
                sameSeries &&
                currentSeries.episode != null &&
                series.episode != null &&
                series.episode > currentSeries.episode
            ) {
                series.episode - currentSeries.episode
            } else {
                null
            }
            val sequelBonus = when {
                episodeGap == null -> 0.0
                episodeGap == 1 -> 1.0
                else -> 1.0 / episodeGap.coerceAtMost(5)
            }
            val isNextInSeries = sameSeries && episodeGap == 1
            val textSimilarity = weightedSimilarity(
                currentTokens = currentTokens,
                candidateTokens = tokens,
                idf = ::inverseDocumentFrequency
            )
            val affinity = if (maxChannelAffinity > 0.0) {
                (historyChannelAffinity[candidate.channelKey] ?: 0.0) / maxChannelAffinity
            } else {
                0.0
            }
            val published = when {
                candidate.publishedAtEpochMs > 0L -> candidate.publishedAtEpochMs
                candidate.cachedAt > 0L -> candidate.cachedAt
                else -> 0L
            }
            val freshness = if (published <= 0L) {
                0.0
            } else {
                val age = ageDays(request.nowMs, published)
                exp(-age / weights.newMaxAgeDays.coerceAtLeast(0.1))
            }
            val durationCloseness = durationCloseness(
                request.currentDurationSeconds,
                candidate.durationSeconds
            )

            val historyItem = historyByVideo[candidate.videoId]
            var recentlyFullyWatched = false
            val watchedPenalty = if (historyItem != null) {
                val fullyWatched = isFullyWatched(historyItem)
                val watchedAtMs = if (historyItem.completedAtEpochMs > 0L) {
                    historyItem.completedAtEpochMs
                } else {
                    historyItem.lastWatchedAt
                }
                val age = ageDays(request.nowMs, watchedAtMs)
                val decay = 0.5.pow(age / weights.recencyHalfLifeDays.coerceAtLeast(0.1))
                if (fullyWatched && age <= weights.recencyHalfLifeDays * 2.0) {
                    recentlyFullyWatched = true
                }
                if (fullyWatched) weights.fullyWatchedPenalty * decay else 0.0
            } else {
                0.0
            }

            val jitter = stableUnit(
                "${request.dayEpoch}|${request.currentVideoId}|$key"
            ) * 0.02
            val baseScore = (
                weights.textSimilarity * textSimilarity +
                    weights.sequelBonus * sequelBonus +
                    weights.channelAffinity * affinity +
                    weights.freshness * freshness +
                    weights.durationCloseness * durationCloseness -
                    watchedPenalty +
                    jitter
                ).coerceAtLeast(0.0)
            ScoredCandidate(
                candidate = candidate,
                tokens = tokens,
                textSimilarity = textSimilarity,
                sequelBonus = sequelBonus,
                isNextInSeries = isNextInSeries,
                channelAffinity = affinity,
                freshness = freshness,
                durationCloseness = durationCloseness,
                recentlyFullyWatched = recentlyFullyWatched,
                baseScore = baseScore
            )
        }

        val selectedIds = mutableSetOf<String>()
        val selectedScored = mutableListOf<ScoredCandidate>()
        val channelCounts = mutableMapOf<String, Int>()
        val maxPerChannel = weights.maxPerChannel.coerceAtLeast(1)
        val maxResults = request.maxResults
        val seedBase = "${request.dayEpoch}|${request.currentVideoId}"

        fun selectSlice(
            pool: List<ScoredCandidate>,
            target: Int
        ): List<ScoredCandidate> {
            val chosen = mutableListOf<ScoredCandidate>()
            if (target <= 0) return chosen
            repeat(target) {
                var best: ScoredCandidate? = null
                var bestMmr = Double.NEGATIVE_INFINITY
                for (candidate in pool) {
                    val id = candidate.candidate.videoId
                    if (id in selectedIds) continue
                    val channelKey = candidate.candidate.channelKey
                    if ((channelCounts[channelKey] ?: 0) >= maxPerChannel) continue
                    val maxSimilarity = selectedScored.maxOfOrNull { existing ->
                        similarity(candidate, existing)
                    } ?: 0.0
                    val mmr = weights.mmrLambda * candidate.baseScore -
                        (1.0 - weights.mmrLambda) * maxSimilarity
                    val isBetter = best == null ||
                        mmr > bestMmr + 1e-12 ||
                        (abs(mmr - bestMmr) <= 1e-12 &&
                            candidate.candidate.videoId < best!!.candidate.videoId)
                    if (isBetter) {
                        best = candidate
                        bestMmr = mmr
                    }
                }
                val picked = best ?: return chosen
                selectedIds += picked.candidate.videoId
                selectedScored += picked
                channelCounts[picked.candidate.channelKey] =
                    (channelCounts[picked.candidate.channelKey] ?: 0) + 1
                chosen += picked
            }
            return chosen
        }

        val result = mutableListOf<SuggestedVideo>()
        var remaining = maxResults

        val nextSlice = selectSlice(
            scored.filter { it.isNextInSeries }
                .sortedWith(candidateOrder()),
            minOf(2, remaining)
        )
        result += shuffled(nextSlice, "$seedBase|next").map {
            SuggestedVideo(it.candidate, it.baseScore, SuggestionCategory.NEXT_IN_SERIES)
        }
        remaining -= nextSlice.size

        val similarSlice = selectSlice(
            scored.filter { it.textSimilarity > 0.01 && !it.isNextInSeries }
                .sortedWith(candidateOrder()),
            minOf(5, remaining)
        )
        result += shuffled(similarSlice, "$seedBase|similar").map {
            SuggestedVideo(it.candidate, it.baseScore, SuggestionCategory.SIMILAR)
        }
        remaining -= similarSlice.size

        val favoriteSlice = selectSlice(
            scored.filter { it.channelAffinity > 0.0 }
                .sortedWith(candidateOrder()),
            minOf(2, remaining)
        )
        result += shuffled(favoriteSlice, "$seedBase|favorite").map {
            SuggestedVideo(it.candidate, it.baseScore, SuggestionCategory.FAVORITE_CHANNEL)
        }
        remaining -= favoriteSlice.size

        val freshSlice = selectSlice(
            scored.filter { it.freshness > 0.0 }
                .sortedWith(candidateOrder()),
            minOf(2, remaining)
        )
        result += shuffled(freshSlice, "$seedBase|fresh").map {
            SuggestedVideo(it.candidate, it.baseScore, SuggestionCategory.FRESH)
        }
        remaining -= freshSlice.size

        if (remaining > 0) {
            val fill = selectSlice(
                scored.sortedWith(candidateOrder()),
                remaining
            )
            result += shuffled(fill, "$seedBase|fill").map {
                SuggestedVideo(it.candidate, it.baseScore, categoryFor(it))
            }
        }

        val recentlyWatchedKeys = scored
            .asSequence()
            .filter { it.recentlyFullyWatched }
            .map { candidateKey(it.candidate) }
            .toSet()
        val displayed = result
            .withIndex()
            .sortedWith(
                compareBy<IndexedValue<SuggestedVideo>> {
                    if (candidateKey(it.value.candidate) in recentlyWatchedKeys) 1 else 0
                }.thenBy { it.index }
            )
            .map { it.value }
            .take(maxResults)
        val best = displayed.firstOrNull()
        return SuggestionResult(displayed, best)
    }

    /**
     * Builds a safe FTS4 MATCH expression (OR of quoted normalized tokens).
     */
    fun buildFtsQuery(title: String, maxTerms: Int = 6): String {
        val tokens = tokenizeTitle(title)
            .sortedWith(compareByDescending<String> { it.length }.thenBy { it })
            .take(maxTerms.coerceAtLeast(1))
        return tokens.joinToString(" OR ") { "\"$it\"" }
    }

    private fun categoryFor(scored: ScoredCandidate): SuggestionCategory = when {
        scored.isNextInSeries -> SuggestionCategory.NEXT_IN_SERIES
        scored.channelAffinity > 0.0 -> SuggestionCategory.FAVORITE_CHANNEL
        scored.textSimilarity > 0.01 -> SuggestionCategory.SIMILAR
        else -> SuggestionCategory.FRESH
    }

    private fun candidateOrder(): Comparator<ScoredCandidate> =
        compareByDescending<ScoredCandidate> { it.baseScore }
            .thenBy { it.candidate.channelKey }
            .thenBy { it.candidate.videoId }

    private fun similarity(a: ScoredCandidate, b: ScoredCandidate): Double {
        if (a.candidate.channelKey == b.candidate.channelKey &&
            a.candidate.channelKey.isNotBlank()
        ) {
            return 1.0
        }
        val union = a.tokens + b.tokens
        if (union.isEmpty()) return 0.0
        val intersection = a.tokens.count { it in b.tokens }
        return intersection.toDouble() / union.size.toDouble()
    }

    private fun shuffled(list: List<ScoredCandidate>, seedText: String): List<ScoredCandidate> {
        if (list.size <= 1) return list
        val copy = list.toMutableList()
        val random = Random(stableHash(seedText).toInt())
        for (index in copy.lastIndex downTo 1) {
            val swap = random.nextInt(index + 1)
            val tmp = copy[index]
            copy[index] = copy[swap]
            copy[swap] = tmp
        }
        return copy
    }

    private fun weightedSimilarity(
        currentTokens: Set<String>,
        candidateTokens: Set<String>,
        idf: (String) -> Double
    ): Double {
        if (currentTokens.isEmpty() || candidateTokens.isEmpty()) return 0.0
        val common = currentTokens.filter { it in candidateTokens }
        if (common.isEmpty()) return 0.0
        val dot = common.sumOf { token ->
            val weight = idf(token)
            weight * weight
        }
        val currentNorm = sqrt(currentTokens.sumOf { idf(it) * idf(it) })
        val candidateNorm = sqrt(candidateTokens.sumOf { idf(it) * idf(it) })
        if (currentNorm <= 0.0 || candidateNorm <= 0.0) return 0.0
        return (dot / (currentNorm * candidateNorm)).coerceIn(0.0, 1.0)
    }

    private fun durationCloseness(currentDuration: Long, candidateDuration: Long): Double {
        if (currentDuration <= 0L || candidateDuration <= 0L) return 0.5
        val maxDuration = max(currentDuration, candidateDuration).toDouble()
        val difference = abs(currentDuration - candidateDuration).toDouble()
        return (1.0 - difference / maxDuration).coerceIn(0.0, 1.0)
    }

    private fun isFullyWatched(item: SuggestionHistoryItem): Boolean {
        if (item.completedAtEpochMs > 0L) return true
        if (item.durationSeconds <= 0L) return false
        return item.lastPositionMs >= item.durationSeconds * 1000L - 5_000L
    }

    private fun resolveHistoryChannelKey(
        item: SuggestionHistoryItem,
        allowed: Set<String>
    ): String? {
        val direct = item.channelKey.trim()
        if (direct.isNotBlank() && direct in allowed) return direct
        val fromUrl = item.channelUrl.trim()
        if (fromUrl.isNotBlank() && fromUrl in allowed) return fromUrl
        val canonicalUrlKey = fromUrl
            .substringAfter("/channel/", missingDelimiterValue = "")
            .substringBefore("/")
            .substringBefore("?")
        if (canonicalUrlKey.isNotBlank() && canonicalUrlKey in allowed) return canonicalUrlKey
        return null
    }

    private fun isSameSeries(
        currentChannelKey: String,
        currentSeries: SeriesInfo,
        candidateChannelKey: String,
        candidateSeries: SeriesInfo,
        currentPublishedAt: Long,
        candidatePublishedAt: Long
    ): Boolean {
        if (currentChannelKey.isBlank() || currentChannelKey != candidateChannelKey) return false
        val currentEpisode = currentSeries.episode ?: return false
        val candidateEpisode = candidateSeries.episode ?: return false
        if (currentEpisode <= 0 || candidateEpisode <= 0) return false
        if (!prefixSimilar(currentSeries.prefixTokens, candidateSeries.prefixTokens)) return false
        if (currentPublishedAt > 0L && candidatePublishedAt > 0L) {
            val gap = weights.sequelMaxGapDays * SuggestionRequest.MILLIS_PER_DAY
            if (abs(currentPublishedAt - candidatePublishedAt) > gap) return false
        }
        return true
    }

    private fun prefixSimilar(first: Set<String>, second: Set<String>): Boolean {
        if (first.isEmpty() || second.isEmpty()) return first.isEmpty() && second.isEmpty()
        val union = first + second
        val common = first.count { it in second }
        return common.toDouble() / union.size.toDouble() >= 0.6
    }

    private data class SeriesInfo(
        val episode: Int?,
        val prefixTokens: Set<String>
    )

    private data class ScoredCandidate(
        val candidate: SuggestionCandidate,
        val tokens: Set<String>,
        val textSimilarity: Double,
        val sequelBonus: Double,
        val isNextInSeries: Boolean,
        val channelAffinity: Double,
        val freshness: Double,
        val durationCloseness: Double,
        val recentlyFullyWatched: Boolean,
        val baseScore: Double
    )

    private fun ageDays(nowMs: Long, timestampMs: Long): Double {
        if (timestampMs <= 0L) return Double.POSITIVE_INFINITY
        return max(0.0, (nowMs - timestampMs).toDouble() / SuggestionRequest.MILLIS_PER_DAY.toDouble())
    }

    private fun candidateKey(candidate: SuggestionCandidate): String =
        "${candidate.channelKey}:${candidate.videoId}"

    private fun normalizeForEngine(text: String): String {
        val normalized = TextNormalizer.normalize(text)
        val builder = StringBuilder(normalized.length)
        for (char in normalized) {
            when (char) {
                in '\u0660'..'\u0669' -> builder.append(('0' + (char - '\u0660')))
                in '\u06F0'..'\u06F9' -> builder.append(('0' + (char - '\u06F0')))
                else -> builder.append(char)
            }
        }
        return builder.toString()
    }

    private fun tokenizeTitle(title: String): Set<String> {
        val normalized = normalizeForEngine(title)
        if (normalized.isBlank()) return emptySet()
        return normalized
            .split(' ')
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filter { it !in STOP_WORDS }
            .filter { token -> token.length >= 2 && !token.all { it.isDigit() } }
            .toSet()
    }

    private fun parseSeries(normalizedTitle: String): SeriesInfo {
        if (normalizedTitle.isBlank()) return SeriesInfo(null, emptySet())
        for (pattern in EPISODE_PATTERNS) {
            val match = pattern.find(normalizedTitle) ?: continue
            val episode = match.groupValues.getOrNull(1)?.toIntOrNull()
            if (episode == null) continue
            val prefix = normalizedTitle.removeRange(match.range).trim()
            return SeriesInfo(
                episode = episode,
                prefixTokens = tokenizeTitle(prefix)
            )
        }
        return SeriesInfo(null, tokenizeTitle(normalizedTitle))
    }

    private fun stableHash(input: String): Long {
        var hash = 1469598103934665603L
        for (char in input) {
            hash = hash xor char.code.toLong()
            hash *= 1099511628211L
        }
        return hash
    }

    private fun stableUnit(input: String): Double {
        val positive = stableHash(input) and Long.MAX_VALUE
        return (positive % 1_000_003L).toDouble() / 1_000_003.0
    }

    companion object {
        private val EPISODE_PATTERNS = listOf(
            Regex("""(?:^|\s)(?:الحلقه|حلقه|حلقة|episode|ep|part|الجزء|جزء)\s*([0-9]{1,4})(?=\s|$)"""),
            Regex("""(?:^|\s)([0-9]{1,4})(?=\s*$)""")
        )

        private val STOP_WORDS = setOf(
            // Arabic normalized forms
            "من", "في", "علي", "الي", "عن", "مع", "هذا", "هذه", "ذلك", "التي", "الذي",
            "او", "ثم", "لا", "ما", "كان", "كانت", "هو", "هي", "هم", "ان", "انا", "نحن",
            "كل", "بعد", "قبل", "عند", "حتي", "كما", "قد", "لقد", "يا", "اي", "ال", "و",
            "الحلقه", "حلقه", "حلقة", "الجزء", "جزء",
            // English
            "the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "with", "from",
            "by", "at", "as", "is", "are", "was", "were", "be", "been", "this", "that",
            "these", "those", "it", "its", "you", "your", "we", "our", "they", "their",
            "he", "she", "his", "her", "not", "no", "but", "if", "then", "than", "so",
            "too", "very", "can", "will", "just", "into", "about", "over", "under",
            "new", "episode", "ep", "part"
        )
    }
}
