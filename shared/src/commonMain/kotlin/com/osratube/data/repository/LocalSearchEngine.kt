package com.osratube.data.repository

import com.osratube.core.util.TextNormalizer
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.local.VideoLibraryDao

/**
 * Lightweight, pure-Kotlin search engine running entirely on local Room FTS4 and in-memory scoring.
 *
 * Search pipeline:
 * 1. Normalize query (Arabic diacritics/tatweel/alef/taa/yaa unification, Latin lowercase/accents).
 * 2. Room FTS4 prefix query (AND logic for all tokens).
 * 3. Fallback 1: If results < 5, execute FTS4 with OR logic and synonym expansion.
 * 4. Fallback 2: If results < 5, pull candidate pool from approved channels and run Levenshtein typo matching.
 * 5. Multi-tier ranking:
 *    - Exact title match (Score 1000)
 *    - Exact phrase match (Score 850 / 750)
 *    - All words present in any order (Score 600)
 *    - Prefix matches for all words (Score 450)
 *    - Partial word matches (Score 200..350)
 *    - Fuzzy / Levenshtein typo match (Score 50..150)
 *    - Tie-breaker: publishedAtEpochMs DESC (newer videos first).
 * 6. Preserves original title for UI display and normalized title for debugging/matching.
 */
class LocalSearchEngine(
    private val videoLibraryDao: VideoLibraryDao
) {

    suspend fun search(
        profileId: String,
        rawQuery: String,
        limit: Int = 50
    ): List<ChannelVideo> {
        val normalizedQuery = TextNormalizer.normalize(rawQuery)
        if (normalizedQuery.isBlank()) return emptyList()

        val queryTokens = normalizedQuery.split(" ").filter { it.isNotBlank() }
        if (queryTokens.isEmpty()) return emptyList()

        val candidateMap = LinkedHashMap<String, ChannelVideo>()

        // 1. Primary FTS search: All tokens prefix-matched (AND logic: word1* word2*)
        val andFtsQuery = queryTokens.joinToString(" ") { "$it*" }
        val ftsResults = videoLibraryDao.searchVideosFts(profileId, andFtsQuery, limit = limit * 2)
        for (v in ftsResults) {
            candidateMap[v.videoId] = v
        }

        // 2. Fallback 1: If results < 5 and multi-word query, run OR FTS query
        if (candidateMap.size < 5 && queryTokens.size > 1) {
            val orTokens = mutableListOf<String>()
            for (token in queryTokens) {
                orTokens.add("$token*")
                // Add synonyms if any
                SYNONYMS[token]?.forEach { syn ->
                    orTokens.add("$syn*")
                }
            }
            val orFtsQuery = orTokens.distinct().joinToString(" OR ")
            val orResults = videoLibraryDao.searchVideosFts(profileId, orFtsQuery, limit = limit)
            for (v in orResults) {
                if (!candidateMap.containsKey(v.videoId)) {
                    candidateMap[v.videoId] = v
                }
            }
        }

        // 3. Fallback 2: If results < 5, pull candidate pool from approved channels for fuzzy Levenshtein matching
        if (candidateMap.size < 5) {
            val pool = videoLibraryDao.getRecentApprovedVideos(profileId, limit = 100)
            for (v in pool) {
                if (!candidateMap.containsKey(v.videoId)) {
                    candidateMap[v.videoId] = v
                }
            }
        }

        // 4. Compute relevance score and rank
        val scoredList = candidateMap.values.mapNotNull { video ->
            val score = computeRelevance(video, normalizedQuery, queryTokens)
            if (score > 0) video to score else null
        }

        // 5. Sort: Score DESC, then publishedAtEpochMs DESC (newer first)
        return scoredList
            .sortedWith(
                compareByDescending<Pair<ChannelVideo, Int>> { it.second }
                    .thenByDescending { it.first.publishedAtEpochMs }
            )
            .map { it.first }
            .take(limit)
    }

    companion object {

        /**
         * Common children search synonyms in Arabic and English.
         */
        val SYNONYMS: Map<String, List<String>> = mapOf(
            "نشيد" to listOf("انشوده", "اغنيه"),
            "انشوده" to listOf("نشيد", "اغنيه"),
            "اغنيه" to listOf("نشيد", "انشوده"),
            "كرتون" to listOf("رسوم"),
            "حروف" to listOf("ابجديه", "هجاء"),
            "ابجديه" to listOf("حروف"),
            "ارقام" to listOf("اعداد"),
            "اعداد" to listOf("ارقام"),
            "letters" to listOf("alphabet", "alphabets"),
            "alphabet" to listOf("letters"),
            "numbers" to listOf("counting"),
            "counting" to listOf("numbers")
        )

        /**
         * Calculates relevance score for ranking.
         */
        fun computeRelevance(
            video: ChannelVideo,
            normalizedQuery: String,
            queryTokens: List<String>
        ): Int {
            val title = video.normalizedTitle.ifBlank { TextNormalizer.normalize(video.title) }
            val titleTokens = title.split(" ").filter { it.isNotBlank() }

            // Tier 1: Exact Title Match
            if (title == normalizedQuery) return 1000

            // Tier 2: Exact Phrase Match
            if (title.contains(normalizedQuery)) {
                return if (title.startsWith(normalizedQuery)) 850 else 750
            }

            // Tier 3: All Query Words Present in exact form
            val allExactPresent = queryTokens.all { q ->
                titleTokens.any { t -> t == q || SYNONYMS[q]?.contains(t) == true }
            }
            if (allExactPresent) return 600

            // Tier 4: All Query Words match as prefixes
            val allPrefixesMatch = queryTokens.all { q ->
                titleTokens.any { t -> t.startsWith(q) || SYNONYMS[q]?.any { s -> t.startsWith(s) } == true }
            }
            if (allPrefixesMatch) return 450

            // Tier 5: Partial Word Matches (ratio of words matching)
            val matchedWordsCount = queryTokens.count { q ->
                titleTokens.any { t -> t == q || t.startsWith(q) || SYNONYMS[q]?.contains(t) == true }
            }
            if (matchedWordsCount > 0) {
                val ratio = matchedWordsCount.toDouble() / queryTokens.size
                return (200 + (ratio * 150)).toInt()
            }

            // Tier 6: Fuzzy / Typo Match (Levenshtein distance <= 2 on key tokens)
            var fuzzyMatches = 0
            for (q in queryTokens) {
                val maxDist = if (q.length <= 4) 1 else 2
                if (titleTokens.any { t -> levenshteinDistance(q, t) <= maxDist }) {
                    fuzzyMatches++
                }
            }
            if (fuzzyMatches > 0) {
                val ratio = fuzzyMatches.toDouble() / queryTokens.size
                return (50 + (ratio * 100)).toInt()
            }

            return 0
        }

        /**
         * Pure Kotlin Levenshtein distance using standard 2-row dynamic programming.
         */
        fun levenshteinDistance(s1: String, s2: String): Int {
            if (s1 == s2) return 0
            if (s1.isEmpty()) return s2.length
            if (s2.isEmpty()) return s1.length

            val len1 = s1.length
            val len2 = s2.length

            var prev = IntArray(len2 + 1) { it }
            var curr = IntArray(len2 + 1)

            for (i in 0 until len1) {
                curr[0] = i + 1
                val c1 = s1[i]
                for (j in 0 until len2) {
                    val c2 = s2[j]
                    val cost = if (c1 == c2) 0 else 1
                    curr[j + 1] = minOf(
                        curr[j] + 1,       // insertion
                        prev[j + 1] + 1,   // deletion
                        prev[j] + cost     // substitution
                    )
                }
                val temp = prev
                prev = curr
                curr = temp
            }

            return prev[len2]
        }
    }
}

