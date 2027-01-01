package com.osratube.desktop

import com.osratube.core.extractor.SearchChannel
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import com.osratube.sharedui.screens.parent.ChildManagementActions
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DesktopChildManagementActions(
    private val services: DesktopServices,
    private val scope: CoroutineScope
) : ChildManagementActions {

    private val channelDao get() = services.database.channelDao()
    private val historyDao get() = services.database.watchHistoryDao()

    override fun addChild(name: String, gender: ChildGender) {
        scope.launch(Dispatchers.IO) {
            channelDao.insertProfile(
                ChildProfile(
                    id = UUID.randomUUID().toString(),
                    name = name.trim(),
                    gender = gender
                )
            )
        }
    }

    override fun updateChild(profile: ChildProfile) {
        scope.launch(Dispatchers.IO) {
            channelDao.insertProfile(profile)
        }
    }

    override fun deleteChild(profile: ChildProfile) {
        scope.launch(Dispatchers.IO) {
            channelDao.deleteChannelsForProfile(profile.id)
            channelDao.deleteBlockedVideosForProfile(profile.id)
            historyDao.deleteForProfile(profile.id)
            channelDao.deleteProfile(profile)
        }
    }

    override fun setTimeLimitEnabled(profile: ChildProfile, enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            if (enabled) {
                channelDao.updateTimeLimitEnabled(profile.id, true)
                if (profile.dailyLimitMinutes <= 0) {
                    channelDao.updateDailyLimit(profile.id, 60)
                }
            } else {
                channelDao.updateTimeLimitEnabled(profile.id, false)
            }
        }
    }

    override fun updateDailyLimit(profileId: String, minutes: Int) {
        scope.launch(Dispatchers.IO) {
            channelDao.updateDailyLimit(profileId, minutes)
        }
    }

    override fun updateSearchEnabled(profileId: String, enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            channelDao.updateSearchEnabled(profileId, enabled)
        }
    }

    override fun removeChannel(channel: AllowedChannel) {
        scope.launch(Dispatchers.IO) {
            services.indexRunner.cancelIndexing(channel.channelKey)
            services.indexCoordinator.unapproveChannel(channel.profileId, channel)
        }
    }

    override fun unblockVideo(video: BlockedVideo) {
        scope.launch(Dispatchers.IO) {
            channelDao.unblockVideo(video)
        }
    }

    override fun approveChannel(profileId: String, channel: SearchChannel) {
        scope.launch(Dispatchers.IO) {
            val key = resolveChannelKey(
                channelId = channel.channelUrl,
                channelUrl = channel.channelUrl
            )
            channelDao.insertChannel(
                AllowedChannel(
                    profileId = profileId,
                    channelId = channel.channelUrl,
                    channelName = channel.name,
                    channelUrl = channel.channelUrl,
                    thumbnailUrl = channel.thumbnailUrl,
                    videoCount = channel.videoCount,
                    channelKey = key
                )
            )
            services.indexRunner.startIndexing(key, channel.channelUrl)
        }
    }
}
