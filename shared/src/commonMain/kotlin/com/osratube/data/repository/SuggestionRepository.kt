package com.osratube.data.repository

import com.osratube.core.suggestions.SuggestionCandidate
import com.osratube.core.suggestions.SuggestionEngine
import com.osratube.core.suggestions.SuggestionHistoryItem
import com.osratube.core.suggestions.SuggestionRequest
import com.osratube.core.suggestions.SuggestionResult
import com.osratube.core.util.TextNormalizer
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.core.util.nowMillis
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.WatchHistory
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.ChannelFeedRow
import com.osratube.data.local.VideoLibraryDao
import com.osratube.data.local.WatchHistoryDao
import com.osratube.data.model.FeedCardItem
import kotlin.math.max
import kotlin.math.pow

/**
 * Room-backed candidate provider for the pure local suggestion engine.
 * Every query is bounded and restricted to the profile's approved channels and non-blocked videos.
 */
class SuggestionRepository(
    private val channelDao: ChannelDao,
    private val videoLibraryDao: VideoLibraryDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val engine: SuggestionEngine = SuggestionEngine(),
    private val clock: () -> Long = { nowMillis() }
) {
    suspend fun suggest(
        profileId: String,
        currentVideoId: String,
        currentChannelKey: String,
        currentTitle: String,
        currentDurationSeconds: Long = 0L,
        currentPublishedAtEpochMs: Long = -1L,
        sessionPlayedVideoIds: Set<String> = emptySet(),
        maxResults: Int = SuggestionRequest.DEFAULT_MAX_RESULTS
    ): SuggestionResult {
        if (profileId.isBlank()) return SuggestionResult(emptyList(), null)
        val nowMs = clock()
        val allowedChannels = channelDao.getFeedChannelRows(profileId)
            .filter { it.channelKey.isNotBlank() }
            .distinctBy { it.channelKey }
        if (allowedChannels.isEmpty()) return SuggestionResult(emptyList(), null)

        val channelByKey = allowedChannels.associateBy { it.channelKey }
        val allowedKeys = channelByKey.keys
        val channelByNormalizedUrl = allowedChannels.associate { channel ->
            normalizeChannelUrl(channel.channelUrl) to channel.channelKey
        }
        val resolvedCurrentChannelKey = resolveCurrentChannelKey(
            rawChannel = currentChannelKey,
            allowedKeys = allowedKeys,
            channelByNormalizedUrl = channelByNormalizedUrl
        ) ?: currentChannelKey
        val historyRows = watchHistoryDao.getRecentForProfile(profileId, HISTORY_LIMIT)
        val resolvedHistoryKeys = historyRows.map { row ->
            resolveHistoryChannelKey(
                rawChannel = row.channelUrl,
                allowedKeys = allowedKeys,
                channelByNormalizedUrl = channelByNormalizedUrl
            )
        }
        val favoriteKeys = favoriteChannelKeys(
            historyRows = historyRows,
            resolvedKeys = resolvedHistoryKeys,
            nowMs = nowMs
        )

        val candidateMap = LinkedHashMap<String, SuggestionCandidate>()
        fun addCandidate(candidate: SuggestionCandidate) {
            if (candidateMap.size >= MAX_CANDIDATES) return
            val key = "${candidate.channelKey}:${candidate.videoId}"
            if (key !in candidateMap) {
                candidateMap[key] = candidate
            }
        }

        // 1. Recent approved videos across all allowed channels (fresh + general pool).
        runCatching {
            videoLibraryDao.getRecentApprovedVideos(profileId, RECENT_LIMIT)
        }.getOrElse { emptyList() }.forEach { video ->
            toCandidate(video, channelByKey)?.let(::addCandidate)
        }

        // 2. Title-similarity candidates from FTS (OR of important normalized tokens).
        val ftsQuery = engine.buildFtsQuery(currentTitle)
        if (ftsQuery.isNotBlank()) {
            runCatching {
                videoLibraryDao.searchVideosFts(profileId, ftsQuery, FTS_LIMIT)
            }.getOrElse { emptyList() }.forEach { video ->
                toCandidate(video, channelByKey)?.let(::addCandidate)
            }
        }

        // 3. Extra recent candidates from the child's favorite channels.
        for (channelKey in favoriteKeys) {
            if (candidateMap.size >= MAX_CANDIDATES) break
            runCatching {
                videoLibraryDao.getFeedCandidatesForChannel(
                    profileId = profileId,
                    channelKey = channelKey,
                    limit = FAVORITE_PER_CHANNEL
                )
            }.getOrElse { emptyList() }.forEach { video ->
                toCandidate(video, channelByKey)?.let(::addCandidate)
            }
        }

        val history = historyRows.mapIndexed { index, row ->
            SuggestionHistoryItem(
                videoId = row.videoId,
                channelKey = resolvedHistoryKeys[index].orEmpty(),
                channelUrl = row.channelUrl,
                lastPositionMs = row.lastPositionMs,
                durationSeconds = row.durationSeconds,
                lastWatchedAt = row.lastWatchedAt,
                completedAtEpochMs = row.completedAtEpochMs
            )
        }

        return engine.suggest(
            SuggestionRequest(
                profileId = profileId,
                currentVideoId = currentVideoId,
                currentChannelKey = resolvedCurrentChannelKey,
                currentTitle = currentTitle,
                currentDurationSeconds = currentDurationSeconds,
                currentPublishedAtEpochMs = currentPublishedAtEpochMs,
                allowedChannelKeys = allowedKeys,
                candidates = candidateMap.values.toList(),
                history = history,
                sessionPlayedVideoIds = sessionPlayedVideoIds,
                nowMs = nowMs,
                dayEpoch = nowMs / SuggestionRequest.MILLIS_PER_DAY,
                maxResults = maxResults
            )
        )
    }

    private fun toCandidate(
        video: ChannelVideo,
        channelByKey: Map<String, ChannelFeedRow>
    ): SuggestionCandidate? {
        if (video.channelKey.isBlank() || video.channelKey !in channelByKey) return null
        val channel = channelByKey[video.channelKey]
        return SuggestionCandidate(
            videoId = video.videoId,
            channelKey = video.channelKey,
            channelUrl = video.channelUrl.ifBlank { channel?.channelUrl.orEmpty() },
            title = video.title,
            normalizedTitle = video.normalizedTitle.ifBlank { TextNormalizer.normalize(video.title) },
            channelName = video.channelName.ifBlank { channel?.channelName.orEmpty() },
            channelAvatarUrl = channel?.avatarUrl.orEmpty(),
            thumbnailUrl = video.thumbnailUrl,
            durationSeconds = video.durationSeconds,
            publishedAtEpochMs = video.publishedAtEpochMs,
            cachedAt = video.cachedAt,
            uploadDateText = video.uploadDateText,
            viewCount = video.viewCount,
            isShort = video.videoType != "VIDEO" || video.durationSeconds in 1L..59L
        )
    }

    private fun toCandidate(
        video: FeedCardItem,
        channelByKey: Map<String, ChannelFeedRow>
    ): SuggestionCandidate? {
        if (video.channelKey.isBlank() || video.channelKey !in channelByKey) return null
        val channel = channelByKey[video.channelKey]
        return SuggestionCandidate(
            videoId = video.videoId,
            channelKey = video.channelKey,
            channelUrl = video.channelUrl.ifBlank { channel?.channelUrl.orEmpty() },
            title = video.title,
            normalizedTitle = TextNormalizer.normalize(video.title),
            channelName = video.channelName.ifBlank { channel?.channelName.orEmpty() },
            channelAvatarUrl = channel?.avatarUrl.orEmpty(),
            thumbnailUrl = video.thumbnailUrl,
            durationSeconds = video.durationSeconds,
            publishedAtEpochMs = video.publishedAtEpochMs,
            cachedAt = video.cachedAt,
            uploadDateText = video.uploadDateText,
            viewCount = video.viewCount,
            isShort = video.durationSeconds in 1L..59L
        )
    }

    private fun resolveHistoryChannelKey(
        rawChannel: String,
        allowedKeys: Set<String>,
        channelByNormalizedUrl: Map<String, String>
    ): String? = resolveCurrentChannelKey(rawChannel, allowedKeys, channelByNormalizedUrl)

    private fun resolveCurrentChannelKey(
        rawChannel: String,
        allowedKeys: Set<String>,
        channelByNormalizedUrl: Map<String, String>
    ): String? {
        val raw = rawChannel.trim()
        if (raw.isBlank()) return null
        if (raw in allowedKeys) return raw
        channelByNormalizedUrl[normalizeChannelUrl(raw)]?.let { return it }
        val canonical = canonicalChannelKeyFromUrl(raw)
        if (canonical != null && canonical in allowedKeys) return canonical
        return null
    }

    private fun favoriteChannelKeys(
        historyRows: List<WatchHistory>,
        resolvedKeys: List<String?>,
        nowMs: Long
    ): List<String> {
        val seenVideos = mutableSetOf<String>()
        val weights = mutableMapOf<String, Double>()
        historyRows.forEachIndexed { index, row ->
            if (!seenVideos.add(row.videoId)) return@forEachIndexed
            val key = resolvedKeys[index] ?: return@forEachIndexed
            val ageDays = max(
                0.0,
                (nowMs - row.lastWatchedAt).toDouble() / SuggestionRequest.MILLIS_PER_DAY.toDouble()
            )
            val decay = 0.5.pow(ageDays / 7.0)
            weights[key] = (weights[key] ?: 0.0) + decay
        }
        return weights.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Double>> { it.value }
                    .thenBy { it.key }
            )
            .map { it.key }
            .take(FAVORITE_CHANNEL_LIMIT)
    }

    private companion object {
        const val MAX_CANDIDATES = 300
        const val RECENT_LIMIT = 120
        const val FTS_LIMIT = 100
        const val FAVORITE_CHANNEL_LIMIT = 4
        const val FAVORITE_PER_CHANNEL = 20
        const val HISTORY_LIMIT = 200
    }
}
