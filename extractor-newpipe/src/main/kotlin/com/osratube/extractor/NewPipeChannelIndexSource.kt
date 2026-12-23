package com.osratube.extractor

import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.model.ChannelIndexPage
import com.osratube.core.model.IndexableVideo
import com.osratube.core.policy.ShortsPolicy
import com.osratube.core.update.ExtractionHealthTracker
import com.osratube.core.util.TextNormalizer
import com.osratube.core.util.extractVideoId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

/**
 * Concrete implementation of [ChannelIndexSource] using NewPipe extractor.
 *
 * Rules:
 * - Excludes Shorts: via [YouTubeExtractorHelper.isShortVideo], [ShortsPolicy.isShort], and duration in 1..59s.
 * - Excludes Live Streams: via [StreamType.LIVE_STREAM], [StreamType.AUDIO_LIVE_STREAM], and duration <= 0.
 * - Preserves original unmodified title in [IndexableVideo.title].
 * - Computes normalized title for matching via [TextNormalizer].
 * - Supports sequential pagination via page tokens.
 */
object NewPipeChannelIndexSource : ChannelIndexSource {

    private val activeSources = ConcurrentHashMap<String, ChannelVideoSource>()

    override suspend fun fetchChannelPage(
        channelKey: String,
        channelUrl: String,
        pageToken: String?
    ): ChannelIndexPage {
        return try {
            if (pageToken == null) {
                fetchInitialPage(channelKey, channelUrl)
            } else {
                fetchSubsequentPage(channelKey, channelUrl, pageToken)
            }
        } catch (e: Exception) {
            if (e is ParsingException || e is ExtractionException) {
                ExtractionHealthTracker.recordExtractionFailure()
            }
            throw e
        }
    }

    private suspend fun fetchInitialPage(
        channelKey: String,
        channelUrl: String
    ): ChannelIndexPage {
        val page = ChannelVideoPager.fetchInitial(channelUrl, includePlaylists = false)
        val resolvedKey = page.header.channelKey.ifBlank { channelKey }
        val nextToken = page.source?.let { rememberSource(it) }

        val validVideos = page.videos
            .filter { isIndexable(it) }
            .map { it.toIndexableVideo(resolvedKey, page.header.channelName, page.header.channelUrl) }

        return ChannelIndexPage(
            channelKey = resolvedKey,
            channelName = page.header.channelName,
            avatarUrl = page.header.avatarUrl,
            videos = validVideos,
            nextPageToken = nextToken,
            totalVideosEstimate = null
        )
    }

    private suspend fun fetchSubsequentPage(
        channelKey: String,
        channelUrl: String,
        pageToken: String
    ): ChannelIndexPage {
        val source = activeSources.remove(pageToken)
            ?: return fetchInitialPage(channelKey, channelUrl) // If token lost/expired, restart from initial

        val (videos, nextSource) = ChannelVideoPager.fetchMore(source)
        val nextToken = nextSource?.let { rememberSource(it) }

        val validVideos = videos
            .filter { isIndexable(it) }
            .map { it.toIndexableVideo(channelKey, "", channelUrl) }

        return ChannelIndexPage(
            channelKey = channelKey,
            channelName = "",
            avatarUrl = "",
            videos = validVideos,
            nextPageToken = nextToken,
            totalVideosEstimate = null
        )
    }

    private fun rememberSource(source: ChannelVideoSource): String {
        val token = UUID.randomUUID().toString()
        activeSources[token] = source
        return token
    }

    private fun isIndexable(item: StreamInfoItem): Boolean {
        // Exclude Shorts
        if (YouTubeExtractorHelper.isShortVideo(item)) return false
        if (ShortsPolicy.isShort(item)) return false
        if (item.url.contains("/shorts/", ignoreCase = true)) return false
        if (item.duration in 1..59) return false

        // Exclude Live Streams and unended / upcoming broadcasts
        if (item.streamType == StreamType.LIVE_STREAM || item.streamType == StreamType.AUDIO_LIVE_STREAM) return false
        if (item.duration <= 0) return false

        return true
    }

    private fun StreamInfoItem.toIndexableVideo(
        channelKey: String,
        channelName: String,
        channelUrl: String
    ): IndexableVideo {
        val resolvedName = channelName.ifBlank { uploaderName.orEmpty() }
        val resolvedUrl = channelUrl.ifBlank { uploaderUrl.orEmpty() }
        val vid = extractVideoId(url)

        return IndexableVideo(
            videoId = vid,
            videoUrl = url,
            title = name,
            normalizedTitle = TextNormalizer.normalize(name),
            channelKey = channelKey,
            channelName = resolvedName,
            channelUrl = resolvedUrl,
            thumbnailUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
            durationSeconds = duration,
            publishedAtEpochMs = uploadDate?.instant?.toEpochMilli() ?: -1L,
            uploadDateText = textualUploadDate,
            viewCount = viewCount,
            videoType = "VIDEO",
            normalizationVersion = TextNormalizer.CURRENT_VERSION
        )
    }
}
