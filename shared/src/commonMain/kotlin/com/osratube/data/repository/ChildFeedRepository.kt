package com.osratube.data.repository

import com.osratube.core.extractor.PageToken
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.WatchHistory
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.data.local.WatchHistoryDao
import com.osratube.data.model.FeedCardItem
import kotlinx.coroutines.flow.Flow

data class FeedChannel(
    val channelKey: String,
    val channelUrl: String,
    val channelName: String,
    val avatarUrl: String,
    val lastFetchedAt: Long,
    val nextAttemptAt: Long,
    val cachedVideoCount: Long
)

data class ChildHomeSnapshot(
    val continueWatching: List<WatchHistory>,
    val channels: List<FeedChannel>,
    val newVideosPage: FeedPage,
    val channelShelves: List<Pair<FeedChannel, List<FeedCardItem>>>,
    val discoverVideos: List<FeedCardItem>
)

interface ChildFeedStore {
    suspend fun backfillChannelKeys(profileId: String)
    suspend fun getChannels(profileId: String): List<FeedChannel>
    fun observeFeed(profileId: String): Flow<List<ChannelVideo>>
    suspend fun loadHomeSnapshot(profileId: String): ChildHomeSnapshot
    suspend fun loadMoreNewVideos(profileId: String, cursor: FeedCursor?): FeedPage
    suspend fun refreshChannel(channel: FeedChannel): PageToken?
    suspend fun loadMore(channel: FeedChannel, source: PageToken): PageToken?
}

class RoomChildFeedStore(
    private val channelDao: ChannelDao,
    private val videoLibraryDao: VideoLibraryDao,
    private val channelRepository: ChannelScreenRepository,
    private val watchHistoryDao: WatchHistoryDao? = null
) : ChildFeedStore {

    override suspend fun backfillChannelKeys(profileId: String) {
        channelDao.getChannelsNeedingKeyBackfill(profileId).forEach { channel ->
            val key = resolveChannelKey(
                channelKey = channel.channelKey,
                channelId = channel.channelId,
                channelUrl = channel.channelUrl
            )
            if (key.isNotBlank() && key != channel.channelKey) {
                channelDao.updateChannelKey(channel.id, key)
            }
        }
    }

    override suspend fun getChannels(profileId: String): List<FeedChannel> {
        return channelDao.getFeedChannelRows(profileId).map { row ->
            FeedChannel(
                channelKey = row.channelKey,
                channelUrl = row.channelUrl,
                channelName = row.channelName,
                avatarUrl = row.avatarUrl,
                lastFetchedAt = row.lastFetchedAt,
                nextAttemptAt = row.nextAttemptAt,
                cachedVideoCount = row.cachedVideoCount
            )
        }
    }

    override fun observeFeed(profileId: String): Flow<List<ChannelVideo>> {
        return videoLibraryDao.observeFeed(profileId)
    }

    override suspend fun loadHomeSnapshot(profileId: String): ChildHomeSnapshot {
        val channels = getChannels(profileId)
        val continueWatching = watchHistoryDao?.getContinueWatching(profileId, limit = 10).orEmpty()
        val firstBatchCandidates = videoLibraryDao.getDiverseFeedCandidates(
            profileId = profileId,
            channelKeys = channels.map { it.channelKey },
            perChannelLimit = 8
        )
        val newVideosPage = FeedInterleaver.interleave(firstBatchCandidates, targetCount = 20, maxPerChannel = 2)
        val channelShelves = channels.take(2).mapNotNull { channel ->
            val shelfVideos = videoLibraryDao.getChannelVideosShelf(profileId, channel.channelKey, limit = 10)
            if (shelfVideos.isNotEmpty()) channel to shelfVideos else null
        }
        val discoverVideos = videoLibraryDao.getDiscoverVideos(profileId, limit = 15)

        return ChildHomeSnapshot(
            continueWatching = continueWatching,
            channels = channels,
            newVideosPage = newVideosPage,
            channelShelves = channelShelves,
            discoverVideos = discoverVideos
        )
    }

    override suspend fun loadMoreNewVideos(profileId: String, cursor: FeedCursor?): FeedPage {
        val channelKeys = getChannels(profileId)
            .map { it.channelKey }
            .filter { it.isNotBlank() }
            .distinct()
        if (channelKeys.isEmpty()) {
            return FeedInterleaver.interleave(emptyList(), targetCount = 20, maxPerChannel = 2)
        }

        val perChannelLimit = 8
        val candidates = mutableListOf<FeedCardItem>()
        var hasMoreChannels = false
        for (channelKey in channelKeys) {
            val page = videoLibraryDao.getFeedCandidatesForChannelAfterCursor(
                profileId = profileId,
                channelKey = channelKey,
                cursorPublishedAt = cursor?.publishedAtEpochMs,
                cursorCachedAt = cursor?.cachedAt,
                cursorVideoId = cursor?.videoId,
                limit = perChannelLimit
            )
            if (page.size >= perChannelLimit) {
                hasMoreChannels = true
            }
            candidates += page
        }
        val sortedCandidates = candidates
            .distinctBy { "${it.channelKey}:${it.videoId}" }
            .sortedWith(
                compareByDescending<FeedCardItem> { it.publishedAtEpochMs }
                    .thenByDescending { it.cachedAt }
                    .thenByDescending { it.videoId }
            )
        return FeedInterleaver.interleave(
            candidates = sortedCandidates,
            targetCount = 20,
            maxPerChannel = 2,
            hasMoreOverride = hasMoreChannels
        )
    }

    override suspend fun refreshChannel(channel: FeedChannel): PageToken? {
        return channelRepository.fetchInitial(
            target = channel.toTarget(),
            includePlaylists = false
        ).source
    }

    override suspend fun loadMore(
        channel: FeedChannel,
        source: PageToken
    ): PageToken? {
        return channelRepository.fetchMore(channel.toHeader(), source).second
    }
}

private fun FeedChannel.toTarget(): ChannelTarget {
    return ChannelTarget(
        channelUrl = channelUrl,
        channelName = channelName,
        channelKey = channelKey,
        avatarUrl = avatarUrl,
        subscriberCount = -1
    )
}

private fun FeedChannel.toHeader(): ChannelHeaderUi {
    return ChannelHeaderUi(
        channelKey = channelKey,
        channelUrl = channelUrl,
        channelName = channelName,
        avatarUrl = avatarUrl,
        subscriberCount = -1
    )
}
