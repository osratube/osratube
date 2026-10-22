package com.osratube.data.repository

import com.osratube.core.config.FetchConfig
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.policy.VideoWhitelist
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.extractVideoId
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChannelSyncState
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.extractor.ChannelHeader
import com.osratube.extractor.ChannelPlaylistsPage
import com.osratube.extractor.ChannelVideoPager
import com.osratube.extractor.ChannelVideoSource
import com.osratube.extractor.PlaylistVideoPagingSource
import com.osratube.extractor.PlaylistVideosSource
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem

data class ChannelInitialResult(
    val header: ChannelHeaderUi,
    val videos: List<ChannelVideoUi>,
    val source: ChannelVideoSource?,
    val playlists: List<ChannelPlaylistUi>,
    val playlistsSource: PlaylistVideosSource?
)

class ChannelScreenRepository(
    private val channelDao: ChannelDao,
    private val videoLibraryDao: VideoLibraryDao
) {
    private val whitelist = VideoWhitelist(channelDao)

    suspend fun cachedVideos(channelKey: String): List<ChannelVideoUi> {
        return videoLibraryDao.getVideos(channelKey).map { it.toUi() }
    }

    suspend fun getSyncState(channelKey: String): ChannelSyncState? {
        return videoLibraryDao.getSyncState(channelKey)
    }

    suspend fun shouldRefresh(channelKey: String, force: Boolean = false): Boolean {
        val state = videoLibraryDao.getSyncState(channelKey) ?: return true
        val now = System.currentTimeMillis()
        if (state.nextAttemptAt > now) return false
        if (force) return true
        return now - state.lastFetchedAt >= FetchConfig.HOME_REFRESH_TTL_MS
    }

    suspend fun fetchInitial(
        target: ChannelTarget,
        includePlaylists: Boolean
    ): ChannelInitialResult {
        return try {
            val page = ChannelVideoPager.fetchInitial(target.channelUrl, includePlaylists)
            cacheVideos(page.header, page.videos)
            markSuccess(page.header)
            ChannelInitialResult(
                header = page.header.toUi(),
                videos = page.videos.map { it.toUi(page.header) },
                source = page.source,
                playlists = page.playlists.map { it.toUi() },
                playlistsSource = page.playlistsSource
            )
        } catch (e: Exception) {
            markFailure(target, e)
            throw e
        }
    }

    suspend fun fetchMore(
        header: ChannelHeaderUi,
        source: ChannelVideoSource
    ): Pair<List<ChannelVideoUi>, ChannelVideoSource?> {
        val result = ChannelVideoPager.fetchMore(source)
        val videos = result.first
        cacheVideos(header.toExtractorHeader(), videos)
        markSuccess(header.toExtractorHeader())
        return videos.map { it.toUi(header.toExtractorHeader()) } to result.second
    }

    suspend fun fetchMorePlaylists(
        source: PlaylistVideosSource
    ): Pair<List<ChannelPlaylistUi>, PlaylistVideosSource?> {
        val result = ChannelVideoPager.fetchMorePlaylists(source)
        return result.first.map { it.toUi() } to result.second
    }

    suspend fun fetchPlaylists(
        target: ChannelTarget
    ): Pair<List<ChannelPlaylistUi>, PlaylistVideosSource?> {
        val result = ChannelVideoPager.fetchPlaylists(target.channelUrl)
        return result.playlists.map { it.toUi() } to result.source
    }

    suspend fun fetchPlaylistVideos(
        header: ChannelHeaderUi,
        playlistUrl: String
    ): Pair<List<ChannelVideoUi>, PlaylistVideoPagingSource?> {
        val page = ChannelVideoPager.fetchPlaylistVideos(playlistUrl)
        val extractorHeader = header.toExtractorHeader()
        return page.videos.map { it.toUi(extractorHeader, preferUploader = true) } to page.source
    }

    suspend fun fetchMorePlaylistVideos(
        header: ChannelHeaderUi,
        source: PlaylistVideoPagingSource
    ): Pair<List<ChannelVideoUi>, PlaylistVideoPagingSource?> {
        val result = ChannelVideoPager.fetchMorePlaylistVideos(source)
        val extractorHeader = header.toExtractorHeader()
        return result.first.map {
            it.toUi(extractorHeader, preferUploader = true)
        } to result.second
    }

    suspend fun approveChannel(
        profileId: String,
        target: ChannelTarget,
        header: ChannelHeaderUi?
    ): ChannelHeaderUi {
        val resolved = header ?: fetchInitial(target, includePlaylists = false).header
        val key = resolveChannelKey(
            channelKey = resolved.channelKey,
            channelId = target.channelKey,
            channelUrl = resolved.channelUrl.ifBlank { target.channelUrl }
        )
        val url = normalizeChannelUrl(resolved.channelUrl.ifBlank { target.channelUrl })
        val existing = channelDao.findAllowedChannel(profileId, url, key)
        channelDao.insertChannel(
            AllowedChannel(
                id = existing?.id ?: 0,
                profileId = profileId,
                channelId = key,
                channelName = resolved.channelName.ifBlank { target.channelName },
                channelUrl = existing?.channelUrl ?: url,
                thumbnailUrl = resolved.avatarUrl.ifBlank { target.avatarUrl },
                videoCount = existing?.videoCount ?: 0,
                channelKey = key
            )
        )
        return resolved
    }

    suspend fun isChannelApproved(
        profileId: String,
        target: ChannelTarget,
        header: ChannelHeaderUi?
    ): Boolean {
        val key = header?.channelKey
            ?: target.channelKey
            ?: canonicalChannelKeyFromUrl(target.channelUrl)
            ?: ""
        return whitelist.isChannelAllowed(
            profileId = profileId,
            channelKey = key,
            channelUrl = normalizeChannelUrl(target.channelUrl),
            channelName = header?.channelName ?: target.channelName
        )
    }

    suspend fun blockVideo(profileId: String, video: ChannelVideoUi, channelName: String) {
        channelDao.blockVideo(
            BlockedVideo(
                profileId = profileId,
                videoId = video.videoId,
                videoTitle = video.title,
                channelName = channelName
            )
        )
    }

    private suspend fun cacheVideos(header: ChannelHeader, videos: List<StreamInfoItem>) {
        if (videos.isEmpty()) return
        val now = System.currentTimeMillis()
        videoLibraryDao.upsertVideos(
            videos.map { it.toEntity(header, now) }
        )
        videoLibraryDao.trimToLimit(header.channelKey, FetchConfig.MAX_VIDEOS_PER_CHANNEL)
    }

    private suspend fun markSuccess(header: ChannelHeader) {
        val now = System.currentTimeMillis()
        videoLibraryDao.upsertSyncState(
            ChannelSyncState(
                channelKey = header.channelKey,
                channelUrl = header.channelUrl,
                channelName = header.channelName,
                avatarUrl = header.avatarUrl,
                lastFetchedAt = now,
                nextAttemptAt = 0,
                consecutiveFailures = 0,
                lastError = null,
                updatedAt = now
            )
        )
    }

    private suspend fun markFailure(target: ChannelTarget, error: Exception) {
        val key = target.channelKey
            ?: canonicalChannelKeyFromUrl(target.channelUrl)
            ?: target.channelUrl
        val previous = videoLibraryDao.getSyncState(key)
        val failures = (previous?.consecutiveFailures ?: 0) + 1
        val now = System.currentTimeMillis()
        videoLibraryDao.upsertSyncState(
            ChannelSyncState(
                channelKey = key,
                channelUrl = previous?.channelUrl ?: normalizeChannelUrl(target.channelUrl),
                channelName = previous?.channelName ?: target.channelName,
                avatarUrl = previous?.avatarUrl ?: target.avatarUrl,
                lastFetchedAt = previous?.lastFetchedAt ?: 0,
                nextAttemptAt = now + FetchConfig.backoffDelayMs(failures),
                consecutiveFailures = failures,
                lastError = error.localizedMessage ?: error.javaClass.simpleName,
                updatedAt = now
            )
        )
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

private fun ChannelHeaderUi.toExtractorHeader(): ChannelHeader {
    return ChannelHeader(
        channelKey = channelKey,
        channelUrl = channelUrl,
        channelName = channelName,
        avatarUrl = avatarUrl,
        subscriberCount = subscriberCount
    )
}

private fun StreamInfoItem.toEntity(header: ChannelHeader, cachedAt: Long): ChannelVideo {
    return ChannelVideo(
        channelKey = header.channelKey,
        videoId = extractVideoId(url),
        videoUrl = url,
        title = name,
        channelName = header.channelName.ifBlank { uploaderName.orEmpty() },
        channelUrl = header.channelUrl,
        thumbnailUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
        durationSeconds = duration,
        publishedAtEpochMs = uploadDate?.instant?.toEpochMilli() ?: -1L,
        uploadDateText = textualUploadDate,
        viewCount = viewCount,
        cachedAt = cachedAt
    )
}

private fun ChannelVideo.toUi(): ChannelVideoUi {
    return ChannelVideoUi(
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        uploadDateText = uploadDateText,
        viewCount = viewCount,
        publishedAtEpochMs = publishedAtEpochMs
    )
}

private fun StreamInfoItem.toUi(
    header: ChannelHeader,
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
        thumbnailUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
        durationSeconds = duration,
        uploadDateText = textualUploadDate,
        viewCount = viewCount,
        publishedAtEpochMs = uploadDate?.instant?.toEpochMilli() ?: -1L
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
