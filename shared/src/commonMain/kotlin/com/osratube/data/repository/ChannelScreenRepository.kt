package com.osratube.data.repository

import com.osratube.core.config.FetchConfig
import com.osratube.core.extractor.PageToken
import com.osratube.core.extractor.VideoExtractor
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.ChannelVideoUi
import com.osratube.core.policy.VideoWhitelist
import com.osratube.core.util.TextNormalizer
import com.osratube.core.util.canonicalChannelKeyFromUrl
import com.osratube.core.util.normalizeChannelUrl
import com.osratube.core.util.nowMillis
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChannelSyncState
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao

data class ChannelInitialResult(
    val header: ChannelHeaderUi,
    val videos: List<ChannelVideoUi>,
    val source: PageToken?,
    val playlists: List<ChannelPlaylistUi>,
    val playlistsSource: PageToken?
)

class ChannelScreenRepository(
    private val channelDao: ChannelDao,
    private val videoLibraryDao: VideoLibraryDao,
    private val extractor: VideoExtractor
) {
    private val whitelist = VideoWhitelist(channelDao)

    suspend fun cachedVideos(
        channelKey: String,
        limit: Int = 50,
        offset: Int = 0
    ): List<ChannelVideoUi> {
        return videoLibraryDao.getVideosPaged(channelKey, limit, offset).map { it.toUi() }
    }

    suspend fun getSyncState(channelKey: String): ChannelSyncState? {
        return videoLibraryDao.getSyncState(channelKey)
    }

    suspend fun shouldRefresh(channelKey: String, force: Boolean = false): Boolean {
        val state = videoLibraryDao.getSyncState(channelKey) ?: return true
        val now = nowMillis()
        if (state.nextAttemptAt > now) return false
        if (force) return true
        return now - state.lastFetchedAt >= FetchConfig.HOME_REFRESH_TTL_MS
    }

    suspend fun fetchInitial(
        target: ChannelTarget,
        includePlaylists: Boolean
    ): ChannelInitialResult {
        return try {
            val page = extractor.fetchChannel(target.channelUrl, includePlaylists)
            cacheVideos(page.header, page.videos)
            markSuccess(page.header)
            ChannelInitialResult(
                header = page.header,
                videos = page.videos,
                source = page.source,
                playlists = page.playlists,
                playlistsSource = page.playlistsSource
            )
        } catch (e: Exception) {
            markFailure(target, e)
            throw e
        }
    }

    suspend fun fetchMore(
        header: ChannelHeaderUi,
        source: PageToken
    ): Pair<List<ChannelVideoUi>, PageToken?> {
        val result = extractor.fetchMoreVideos(header, source)
        cacheVideos(header, result.videos)
        markSuccess(header)
        return result.videos to result.source
    }

    suspend fun fetchMorePlaylists(
        source: PageToken
    ): Pair<List<ChannelPlaylistUi>, PageToken?> {
        val result = extractor.fetchMorePlaylists(source)
        return result.playlists to result.source
    }

    suspend fun fetchPlaylists(
        target: ChannelTarget
    ): Pair<List<ChannelPlaylistUi>, PageToken?> {
        val result = extractor.fetchPlaylists(target.channelUrl)
        return result.playlists to result.source
    }

    suspend fun fetchPlaylistVideos(
        header: ChannelHeaderUi,
        playlistUrl: String
    ): Pair<List<ChannelVideoUi>, PageToken?> {
        val page = extractor.fetchPlaylistVideos(playlistUrl)
        return page.videos.map { it.withHeaderFallback(header) } to page.source
    }

    suspend fun fetchMorePlaylistVideos(
        header: ChannelHeaderUi,
        source: PageToken
    ): Pair<List<ChannelVideoUi>, PageToken?> {
        val result = extractor.fetchMorePlaylistVideos(source)
        return result.videos.map { it.withHeaderFallback(header) } to result.source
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

    suspend fun unapproveChannel(profileId: String, channel: AllowedChannel): Boolean {
        channelDao.deleteChannel(channel)
        val remainingUsages = channelDao.countChannelUsages(channel.channelKey)
        return if (remainingUsages <= 0) {
            videoLibraryDao.deleteVideosForChannel(channel.channelKey)
            videoLibraryDao.deleteFtsForChannel(channel.channelKey)
            videoLibraryDao.deleteIndexState(channel.channelKey)
            true
        } else {
            false
        }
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

    private suspend fun cacheVideos(header: ChannelHeaderUi, videos: List<ChannelVideoUi>) {
        if (videos.isEmpty()) return
        val now = nowMillis()
        videoLibraryDao.upsertVideosWithFts(
            videos.map { it.toEntity(header, now) }
        )
        videoLibraryDao.trimToLimit(header.channelKey, FetchConfig.MAX_VIDEOS_PER_CHANNEL)
    }

    private suspend fun markSuccess(header: ChannelHeaderUi) {
        val now = nowMillis()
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
        val now = nowMillis()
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

private fun ChannelVideoUi.withHeaderFallback(header: ChannelHeaderUi): ChannelVideoUi {
    if (channelName.isNotBlank() && channelUrl.isNotBlank()) return this
    return copy(
        channelName = channelName.ifBlank { header.channelName },
        channelUrl = channelUrl.ifBlank { header.channelUrl }
    )
}

private fun ChannelVideoUi.toEntity(header: ChannelHeaderUi, cachedAt: Long): ChannelVideo {
    return ChannelVideo(
        channelKey = header.channelKey,
        videoId = videoId,
        videoUrl = videoUrl,
        title = title,
        channelName = channelName.ifBlank { header.channelName },
        channelUrl = channelUrl.ifBlank { header.channelUrl },
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        publishedAtEpochMs = publishedAtEpochMs,
        uploadDateText = uploadDateText,
        viewCount = viewCount,
        cachedAt = cachedAt,
        normalizedTitle = TextNormalizer.normalize(title),
        normalizationVersion = TextNormalizer.CURRENT_VERSION,
        videoType = "VIDEO"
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
