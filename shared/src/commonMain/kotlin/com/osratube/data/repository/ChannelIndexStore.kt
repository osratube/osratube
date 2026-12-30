package com.osratube.data.repository

import com.osratube.core.model.IndexableVideo
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChannelSyncLog
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.IndexRoundState

/**
 * Storage boundary for the round-based indexing engine.
 * Kept separate from DAOs so the engine can be tested in commonTest with an in-memory fake.
 */
interface ChannelIndexStore {
    suspend fun getAllowedChannels(): List<AllowedChannel>
    suspend fun adoptResolvedChannel(
        oldKey: String,
        newKey: String,
        channelId: String,
        channelName: String,
        avatarUrl: String
    )
    suspend fun getIndexState(channelKey: String): ChannelIndexState?
    suspend fun upsertIndexState(state: ChannelIndexState)
    suspend fun getRoundState(): IndexRoundState
    suspend fun upsertRoundState(state: IndexRoundState)
    suspend fun upsertVideos(
        channelKey: String,
        videos: List<IndexableVideo>,
        cachedAt: Long,
        lastSeenAt: Long
    ): Int
    suspend fun trimVideosToLimit(channelKey: String, limit: Int): Int
    suspend fun getVideoCount(channelKey: String): Int
    suspend fun getVideo(channelKey: String, videoId: String): ChannelVideo?
    suspend fun getAllVideosForChannel(channelKey: String): List<ChannelVideo>
    suspend fun markVideosSeen(channelKey: String, videoIds: List<String>, now: Long)
    suspend fun recordMiss(channelKey: String, videoId: String, now: Long)
    suspend fun softDeleteVideo(channelKey: String, videoId: String, now: Long)
    suspend fun purgeExpiredDeletedVideos(cutoff: Long): Int
    suspend fun insertSyncLog(log: ChannelSyncLog)
}
