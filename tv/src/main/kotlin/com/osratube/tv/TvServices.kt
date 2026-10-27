package com.osratube.tv

import com.osratube.data.local.AppDatabase
import com.osratube.data.local.ChannelDao
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.security.PinManager
import com.osratube.data.security.ProfilePinManager
import com.osratube.tv.core.TvLocaleManager

class TvServices(
    val database: AppDatabase,
    val pinManager: PinManager,
    val profilePinManager: ProfilePinManager,
    val onboardingManager: OnboardingManager,
    val localeManager: TvLocaleManager,
) {
    val channelDao: ChannelDao
        get() = database.channelDao()
}
