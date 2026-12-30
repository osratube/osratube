package com.osratube.data.repository

import com.osratube.core.model.IndexableVideo
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncLog
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.IndexRoundState
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.IndexRoundStateDao
import com.osratube.data.local.VideoLibraryDao
import com.osratube.core.util.nowMillis

class RoomChannelIndexStore(
    private val videoLibraryDao: VideoLibraryDao,
    private val channelDao: ChannelDao,
    private val roundStateDao: IndexRoundStateDao
) : ChannelIndexStore {

    override suspend fun getAllowedChannels(): List<AllowedChannel> =
        channelDao.getAllUniqueAllowedChannels()

    override suspend fun adoptResolvedChannel(
        oldKey: String,
        newKey: String,
        channelId: String,
        channelName: String,
        avatarUrl: String
    ) {
        val resolvedKey = newKey.ifBlank { oldKey }
        if (oldKey.isNotBlank() && resolvedKey != oldKey) {
            channelDao.adoptChannelKey(oldKey, resolvedKey)
            val oldState = videoLibraryDao.getIndexState(oldKey)
            if (oldState != null && videoLibraryDao.getIndexState(resolvedKey) == null) {
                videoLibraryDao.upsertIndexState(
                    oldState.copy(channelKey = resolvedKey, channelId = channelId.ifBlank { resolvedKey })
                )
            }
            videoLibraryDao.deleteIndexState(oldKey)
        }
        if (channelName.isNotBlank()) {
            channelDao.updateChannelNameIfAvatarBlank(oldKey, resolvedKey, channelName)
        }
        if (avatarUrl.isNotBlank()) {
            channelDao.updateChannelAvatarIfBlank(oldKey, resolvedKey, avatarUrl)
        }
    }

    override suspend fun getIndexState(channelKey: String): ChannelIndexState? =
        videoLibraryDao.getIndexState(channelKey)

    override suspend fun upsertIndexState(state: ChannelIndexState) =
        videoLibraryDao.upsertIndexState(state)

    override suspend fun getRoundState(): IndexRoundState =
        roundStateDao.getRoundState() ?: IndexRoundState(updatedAt = nowMillis())

    override suspend fun upsertRoundState(state: IndexRoundState) =
        roundStateDao.upsertRoundState(state.copy(id = 1))

    override suspend fun upsertVideos(
        channelKey: String,
        videos: List<IndexableVideo>,
        cachedAt: Long,
        lastSeenAt: Long
    ): Int {
        if (videos.isNotEmpty()) {
            videoLibraryDao.upsertVideosWithFts(
                videos.map { it.toEntity(cachedAt = cachedAt, lastSeenAt = lastSeenAt) }
            )
        }
        return videoLibraryDao.getVideoCount(channelKey)
    }

    override suspend fun trimVideosToLimit(channelKey: String, limit: Int): Int {
        videoLibraryDao.trimToLimit(channelKey, limit)
        return videoLibraryDao.getVideoCount(channelKey)
    }

    override suspend fun getVideoCount(channelKey: String): Int =
        videoLibraryDao.getVideoCount(channelKey)

    override suspend fun getVideo(channelKey: String, videoId: String): ChannelVideo? =
        videoLibraryDao.getVideo(channelKey, videoId)

    override suspend fun getAllVideosForChannel(channelKey: String): List<ChannelVideo> =
        videoLibraryDao.getAllVideosForChannel(channelKey)

    override suspend fun markVideosSeen(channelKey: String, videoIds: List<String>, now: Long) {
        if (videoIds.isNotEmpty()) {
            videoIds.chunked(500).forEach { chunk ->
                videoLibraryDao.markVideosSeen(channelKey, chunk, now)
            }
        }
    }

    override suspend fun recordMiss(channelKey: String, videoId: String, now: Long) =
        videoLibraryDao.recordMiss(channelKey, videoId, now)

    override suspend fun softDeleteVideo(channelKey: String, videoId: String, now: Long) =
        videoLibraryDao.softDeleteVideo(channelKey, videoId, now)

    override suspend fun purgeExpiredDeletedVideos(cutoff: Long): Int =
        videoLibraryDao.purgeExpiredDeletedVideos(cutoff)

    override suspend fun insertSyncLog(log: ChannelSyncLog) {
        videoLibraryDao.insertSyncLog(log)
    }
}
