package com.osratube.sharedui.screens.parent

import com.osratube.core.extractor.SearchChannel
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile

interface ChildManagementActions {
    fun addChild(name: String, gender: ChildGender)

    fun updateChild(profile: ChildProfile)

    fun deleteChild(profile: ChildProfile)

    fun setTimeLimitEnabled(profile: ChildProfile, enabled: Boolean)

    fun updateDailyLimit(profileId: String, minutes: Int)

    fun updateSearchEnabled(profileId: String, enabled: Boolean)

    fun removeChannel(channel: AllowedChannel)

    fun unblockVideo(video: BlockedVideo)

    fun approveChannel(profileId: String, channel: SearchChannel)
}
