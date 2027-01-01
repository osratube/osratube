package com.osratube.extractor

import com.osratube.core.extractor.AudioStreamInfo
import com.osratube.core.extractor.AudioTrackKind
import com.osratube.core.extractor.CaptionStreamInfo
import com.osratube.core.extractor.ChannelPage
import com.osratube.core.extractor.PageToken
import com.osratube.core.extractor.PlaylistPage
import com.osratube.core.extractor.SearchChannel
import com.osratube.core.extractor.SearchResults
import com.osratube.core.extractor.SearchVideo
import com.osratube.core.extractor.VideoDetails
import com.osratube.core.extractor.VideoExtractor
import com.osratube.core.extractor.VideoPage
import com.osratube.core.extractor.VideoStreamInfo
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.update.ExtractionHealthTracker
import com.osratube.core.util.extractVideoId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

object NewPipeVideoExtractor : VideoExtractor {

    private val sources = ConcurrentHashMap<String, Any>()
    private val extractionPaths = ConcurrentHashMap<String, String>()

    @Volatile
    var debugPathListener: ((videoUrl: String, path: String) -> Unit)? = null

    fun extractionPathFor(videoUrl: String): String? {
        val id = extractVideoId(videoUrl)
        return extractionPaths[videoUrl] ?: extractionPaths[id]
    }

    private fun recordPath(videoUrl: String, path: String) {
        val id = extractVideoId(videoUrl)
        if (extractionPaths.size > 200) extractionPaths.clear()
        extractionPaths[videoUrl] = path
        if (id.isNotBlank()) extractionPaths[id] = path
        debugPathListener?.invoke(videoUrl, path)
    }

    override suspend fun fetchChannel(channelUrl: String, includePlaylists: Boolean): ChannelPage {
        val page = ChannelVideoPager.fetchInitial(channelUrl, includePlaylists)
        val header = page.header.toUi()
        return ChannelPage(
            header = header,
            videos = page.videos.map { it.toUi(header) },
            source = page.source?.let(::remember),
            playlists = page.playlists.map { it.toUi() },
            playlistsSource = page.playlistsSource?.let(::remember)
        )
    }

    fun fetchVideoDetailsFallback(videoUrl: String): VideoDetails? {
        val id = extractVideoId(videoUrl)
        return InnerTubePlayerFallback.fetchVideoDetails(id)?.also {
            recordPath(videoUrl, "IOS_PRODUCER_FALLBACK")
        }
    }

    override suspend fun fetchVideoDetails(videoUrl: String): VideoDetails {
        val info = try {
            StreamInfo.getInfo(ServiceList.YouTube, videoUrl).also {
                recordPath(videoUrl, "VISIONOS")
            }
        } catch (e: Exception) {
            if (e is ParsingException || e is ExtractionException) {
                val fallback = InnerTubePlayerFallback.fetchVideoDetails(extractVideoId(videoUrl))
                if (fallback != null) {
                    recordPath(videoUrl, "IOS_PRODUCER_FALLBACK")
                    return fallback
                }
                ExtractionHealthTracker.recordExtractionFailure()
            }
            throw e
        }
        return VideoDetails(
            videoId = info.id.orEmpty(),
            title = info.name,
            description = info.description?.content,
            uploaderUrl = info.uploaderUrl,
            uploaderAvatarUrl = info.uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty(),
            likeCount = info.likeCount,
            hlsUrl = info.hlsUrl,
            audioStreams = info.audioStreams.map {
                AudioStreamInfo(
                    url = it.content,
                    codec = it.codec,
                    averageBitrate = it.averageBitrate,
                    trackId = it.audioTrackId,
                    trackName = it.audioTrackName,
                    trackKind = it.audioTrackType?.name?.let { name ->
                        AudioTrackKind.entries.firstOrNull { kind -> kind.name == name }
                            ?: AudioTrackKind.UNKNOWN
                    },
                    languageTag = it.audioLocale?.toLanguageTag()
                )
            },
            videoStreams = info.videoStreams.map {
                VideoStreamInfo(
                    url = it.content,
                    codec = it.codec,
                    width = it.width,
                    height = it.height,
                    fps = it.fps,
                    bitrate = it.bitrate,
                    isVideoOnly = it.isVideoOnly,
                    resolutionLabel = it.resolution
                )
            },
            videoOnlyStreams = info.videoOnlyStreams.map {
                VideoStreamInfo(
                    url = it.content,
                    codec = it.codec,
                    width = it.width,
                    height = it.height,
                    fps = it.fps,
                    bitrate = it.bitrate,
                    isVideoOnly = true,
                    resolutionLabel = it.resolution
                )
            },
            captions = info.subtitles.map {
                CaptionStreamInfo(
                    url = it.content,
                    languageTag = it.languageTag,
                    displayLanguageName = it.displayLanguageName,
                    mimeType = it.format?.mimeType,
                    isAutoGenerated = it.isAutoGenerated
                )
            },
            relatedVideos = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filterNot { YouTubeExtractorHelper.isShortVideo(it) }
                .map { it.toUi(preferUploader = true) }
        )
    }

    override suspend fun search(query: String): SearchResults {
        val queryHandler = ServiceList.YouTube.searchQHFactory.fromQuery(query)
        val info = SearchInfo.getInfo(ServiceList.YouTube, queryHandler)
        return SearchResults(
            channels = info.relatedItems
                .filterIsInstance<ChannelInfoItem>()
                .map {
                    SearchChannel(
                        channelUrl = it.url,
                        name = it.name,
                        thumbnailUrl = it.thumbnails.maxByOrNull { image -> image.width }?.url.orEmpty(),
                        subscriberCount = it.subscriberCount,
                        videoCount = it.streamCount
                    )
                },
            videos = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .map { it.toSearchVideo() }
        )
    }

    override suspend fun resolveChannel(channelUrl: String): ChannelHeaderUi {
        val info = ChannelInfo.getInfo(ServiceList.YouTube, channelUrl)
        return ChannelHeaderUi(
            channelKey = info.id.orEmpty().ifBlank { channelUrl },
            channelUrl = info.url.ifBlank { channelUrl },
            channelName = info.name,
            avatarUrl = info.avatars.maxByOrNull { it.width }?.url.orEmpty(),
            subscriberCount = info.subscriberCount
        )
    }

    override suspend fun fetchMoreVideos(header: ChannelHeaderUi, source: PageToken): VideoPage {
        val handle = sources[source.value] as? ChannelVideoSource
            ?: error("Unknown video page token")
        val (videos, next) = ChannelVideoPager.fetchMore(handle)
        return VideoPage(
            videos = videos.map { it.toUi(header) },
            source = next?.let(::remember)
        )
    }

    override suspend fun fetchPlaylists(channelUrl: String): PlaylistPage {
        val page = ChannelVideoPager.fetchPlaylists(channelUrl)
        return PlaylistPage(
            playlists = page.playlists.map { it.toUi() },
            source = page.source?.let(::remember)
        )
    }

    override suspend fun fetchMorePlaylists(source: PageToken): PlaylistPage {
        val handle = sources[source.value] as? PlaylistVideosSource
            ?: error("Unknown playlist page token")
        val (playlists, next) = ChannelVideoPager.fetchMorePlaylists(handle)
        return PlaylistPage(
            playlists = playlists.map { it.toUi() },
            source = next?.let(::remember)
        )
    }

    override suspend fun fetchPlaylistVideos(playlistUrl: String): VideoPage {
        val page = ChannelVideoPager.fetchPlaylistVideos(playlistUrl)
        return VideoPage(
            videos = page.videos.map { it.toUi(preferUploader = true) },
            source = page.source?.let(::remember)
        )
    }

    override suspend fun fetchMorePlaylistVideos(source: PageToken): VideoPage {
        val handle = sources[source.value] as? PlaylistVideoPagingSource
            ?: error("Unknown playlist videos token")
        val (videos, next) = ChannelVideoPager.fetchMorePlaylistVideos(handle)
        return VideoPage(
            videos = videos.map { it.toUi(preferUploader = true) },
            source = next?.let(::remember)
        )
    }

    private fun remember(source: Any): PageToken {
        val value = UUID.randomUUID().toString()
        sources[value] = source
        return PageToken(value)
    }
}

private fun ChannelHeader.toUi(): ChannelHeaderUi {
    return ChannelHeaderUi(
        channelKey = channelKey,
        channelUrl = channelUrl,
        channelName = channelName,
        avatarUrl = avatarUrl,
        subscriberCount = subscriberCount
    )
}

private fun StreamInfoItem.toUi(
    header: ChannelHeaderUi,
    preferUploader: Boolean = false
): ChannelVideoUi {
    val resolvedChannelName = if (preferUploader) {
        uploaderName.orEmpty().ifBlank { header.channelName }
    } else {
        header.channelName.ifBlank { uploaderName.orEmpty() }
    }
    val resolvedChannelUrl = if (preferUploader) {
        uploaderUrl.orEmpty().ifBlank { header.channelUrl }
    } else {
        header.channelUrl
    }
    return ChannelVideoUi(
        videoId = extractVideoId(url),
        videoUrl = url,
        title = name,
        channelName = resolvedChannelName,
        channelUrl = resolvedChannelUrl,
        channelAvatarUrl = uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty(),
        thumbnailUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
        durationSeconds = duration,
        uploadDateText = textualUploadDate,
        viewCount = viewCount,
        publishedAtEpochMs = uploadDate?.instant?.toEpochMilli() ?: -1L
    )
}

private fun StreamInfoItem.toSearchVideo(): SearchVideo {
    return SearchVideo(
        videoId = extractVideoId(url),
        videoUrl = url,
        title = name,
        channelName = uploaderName.orEmpty(),
        channelUrl = uploaderUrl.orEmpty(),
        channelAvatarUrl = uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty(),
        thumbnailUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
        durationSeconds = duration,
        uploadDateText = textualUploadDate,
        viewCount = viewCount,
        publishedAtEpochMs = uploadDate?.instant?.toEpochMilli() ?: -1L,
        isShort = YouTubeExtractorHelper.isShortVideo(this)
    )
}

private fun StreamInfoItem.toUi(preferUploader: Boolean): ChannelVideoUi {
    return toUi(
        header = ChannelHeaderUi(
            channelKey = "",
            channelUrl = uploaderUrl.orEmpty(),
            channelName = uploaderName.orEmpty(),
            avatarUrl = "",
            subscriberCount = -1
        ),
        preferUploader = preferUploader
    )
}

private fun PlaylistInfoItem.toUi(): ChannelPlaylistUi {
    return ChannelPlaylistUi(
        url = url,
        name = name,
        thumbnailUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
        videoCount = streamCount,
        channelName = uploaderName.orEmpty()
    )
}
