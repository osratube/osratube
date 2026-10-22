package com.osratube.core.policy

import com.osratube.data.local.ChannelDao

class VideoWhitelist(private val channelDao: ChannelDao) {

    suspend fun isChannelAllowed(
        profileId: String,
        channelKey: String?,
        channelUrl: String,
        channelName: String
    ): Boolean {
        if (profileId.isBlank()) return false
        return channelDao.isChannelAllowedByUrlOrKey(
            profileId = profileId,
            channelUrl = channelUrl,
            channelKey = channelKey.orEmpty()
        ) > 0
    }

    suspend fun isVideoBlocked(profileId: String, videoId: String): Boolean {
        if (profileId.isBlank() || videoId.isBlank()) return false
        return channelDao.isVideoBlocked(profileId, videoId) > 0
    }
}
