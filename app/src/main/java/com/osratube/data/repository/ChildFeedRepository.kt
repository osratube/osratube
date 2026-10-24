package com.osratube.data.repository

import com.osratube.core.extractor.PageToken
import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelTarget
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.extractor.NewPipeVideoExtractor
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

interface ChildFeedStore {
    suspend fun backfillChannelKeys(profileId: String)
    suspend fun getChannels(profileId: String): List<FeedChannel>
    fun observeFeed(profileId: String): Flow<List<ChannelVideo>>
    suspend fun refreshChannel(channel: FeedChannel): PageToken?
    suspend fun loadMore(channel: FeedChannel, source: PageToken): PageToken?
}

class RoomChildFeedStore(
    private val channelDao: ChannelDao,
    private val videoLibraryDao: VideoLibraryDao,
    private val channelRepository: ChannelScreenRepository = ChannelScreenRepository(
        channelDao = channelDao,
        videoLibraryDao = videoLibraryDao,
        extractor = NewPipeVideoExtractor
    )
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
