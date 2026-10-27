package com.osratube.tv

import com.osratube.core.storage.KeyValueStore
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.ChannelDao
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.security.PinManager
import com.osratube.data.security.ProfilePinManager
import com.osratube.tv.core.TvLocaleManager
import com.osratube.tv.player.TvSponsorBlockManager

class TvServices(
    val database: AppDatabase,
    val pinManager: PinManager,
    val profilePinManager: ProfilePinManager,
    val onboardingManager: OnboardingManager,
    val localeManager: TvLocaleManager,
    val timeLimitManager: TimeLimitManager,
    val sponsorBlockManager: TvSponsorBlockManager,
    val settingsStore: KeyValueStore,
) {
    val channelDao: ChannelDao
        get() = database.channelDao()
}
