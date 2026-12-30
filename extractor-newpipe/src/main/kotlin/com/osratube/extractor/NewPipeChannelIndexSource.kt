package com.osratube.extractor

import com.osratube.core.extractor.ChannelIndexSource
import com.osratube.core.extractor.PlatformIoException
import com.osratube.core.extractor.RateLimitException
import com.osratube.core.extractor.StalePageTokenException
import com.osratube.core.model.ChannelIndexPage
import com.osratube.core.model.ChannelRecentUpload
import com.osratube.core.model.IndexableVideo
import com.osratube.core.policy.ShortsPolicy
import com.osratube.core.update.ExtractionHealthTracker
import com.osratube.core.util.TextNormalizer
import com.osratube.core.util.extractVideoId
import java.io.IOException
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.HttpResponseException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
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

    override suspend fun fetchIndexPage(
        channelKey: String,
        channelUrl: String,
        pageToken: String?
    ): ChannelIndexPage {
        return runIndexFetch {
            if (pageToken == null) {
                val page = ChannelVideoPager.fetchInitialForIndexing(channelUrl, includePlaylists = false)
                val resolvedKey = page.header.channelKey.ifBlank { channelKey }
                val validVideos = page.videos
                    .filter { isIndexable(it) }
                    .map { it.toIndexableVideo(resolvedKey, page.header.channelName, page.header.channelUrl) }
                ChannelIndexPage(
                    channelKey = resolvedKey,
                    channelName = page.header.channelName,
                    avatarUrl = page.header.avatarUrl,
                    videos = validVideos,
                    nextPageToken = page.source?.let { ChannelPageTokenCodec.encode(it) },
                    totalVideosEstimate = null
                )
            } else {
                val source = ChannelPageTokenCodec.decode(pageToken)
                val (videos, nextSource) = ChannelVideoPager.fetchMoreForIndexing(source)
                val validVideos = videos
                    .filter { isIndexable(it) }
                    .map { it.toIndexableVideo(channelKey, "", channelUrl) }
                ChannelIndexPage(
                    channelKey = channelKey,
                    channelName = "",
                    avatarUrl = "",
                    videos = validVideos,
                    nextPageToken = nextSource?.let { ChannelPageTokenCodec.encode(it) },
                    totalVideosEstimate = null
                )
            }
        }
    }

    override suspend fun fetchRecentUploads(
        channelKey: String,
        channelUrl: String
    ): List<ChannelRecentUpload> {
        return runIndexFetch {
            if (!channelKey.startsWith("UC")) {
                throw UnsupportedOperationException("RSS requires a UC channel id")
            }
            val downloader = AppDownloader.active()
                ?: throw IllegalStateException("AppDownloader is not initialized")
            val xml = NetworkCallCancellation.withCancellableCalls {
                downloader.fetchText(
                    "https://www.youtube.com/feeds/videos.xml?channel_id=$channelKey"
                )
            }
            parseRssEntries(xml)
        }
    }

    private suspend fun <T> runIndexFetch(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: StalePageTokenException) {
            throw e
        } catch (e: RateLimitException) {
            throw e
        } catch (e: ReCaptchaException) {
            throw RateLimitException("YouTube reCAPTCHA / rate limit: ${e.message}", cause = e)
        } catch (e: PlatformIoException) {
            throw e
        } catch (e: HttpResponseException) {
            val msg = e.message.orEmpty()
            if (msg.contains("429") || msg.contains("Too Many Requests", ignoreCase = true)) {
                throw RateLimitException("HTTP 429 from YouTube", cause = e)
            }
            ExtractionHealthTracker.recordExtractionFailure()
            if (Regex("""\b5\d\d\b""").containsMatchIn(msg)) {
                throw PlatformIoException("HTTP 5xx from YouTube: $msg", e)
            }
            throw e
        } catch (e: IOException) {
            throw PlatformIoException(e.message ?: "Network I/O error", e)
        } catch (e: Exception) {
            if (e is ParsingException || e is ExtractionException) {
                ExtractionHealthTracker.recordExtractionFailure()
            }
            throw e
        }
    }

    private fun parseRssEntries(xml: String): List<ChannelRecentUpload> {
        val entryRegex = Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL)
        val idRegex = Regex("<yt:videoId>(.*?)</yt:videoId>", RegexOption.DOT_MATCHES_ALL)
        val titleRegex = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
        val publishedRegex = Regex("<published>(.*?)</published>", RegexOption.DOT_MATCHES_ALL)
        return entryRegex.findAll(xml).mapNotNull { match ->
            val entry = match.groupValues[1]
            val id = idRegex.find(entry)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (id.isBlank()) return@mapNotNull null
            val title = unescapeXml(titleRegex.find(entry)?.groupValues?.getOrNull(1).orEmpty())
            val published = publishedRegex.find(entry)?.groupValues?.getOrNull(1)?.trim()
            val publishedMs = published?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: -1L
            ChannelRecentUpload(videoId = id, title = title, publishedAtEpochMs = publishedMs)
        }.toList()
    }

    private fun unescapeXml(value: String): String = value
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")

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
