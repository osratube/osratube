package com.osratube.desktop

import com.osratube.core.storage.PropertiesKeyValueStore
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.openDesktopDatabase
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.repository.ChannelIndexCoordinator
import com.osratube.data.security.PinManager
import com.osratube.data.security.ProfilePinManager
import com.osratube.extractor.NewPipeChannelIndexSource
import com.osratube.extractor.NewPipeInitializer
import com.osratube.sharedui.theme.AppLanguage
import java.io.File
import java.util.Locale as JavaLocale

class DesktopServices(
    val dataDir: File = defaultDataDir()
) {
    val databasePath: String = File(dataDir, "osratube_desktop.db").path
    val database: AppDatabase
    val settings: PropertiesKeyValueStore
    val pinManager: PinManager
    val profilePinManager: ProfilePinManager
    val onboardingManager: OnboardingManager
    val timeLimitManager: TimeLimitManager
    val language: AppLanguage
    val indexCoordinator: ChannelIndexCoordinator
    val indexRunner: DesktopChannelIndexRunner

    init {
        dataDir.mkdirs()
        database = openDesktopDatabase(databasePath)
        settings = PropertiesKeyValueStore(File(dataDir, "desktop.properties"))
        pinManager = PinManager(settings, createDefaultPin = false)
        profilePinManager = ProfilePinManager(settings)
        onboardingManager = OnboardingManager(settings)
        timeLimitManager = TimeLimitManager(settings)
        language = AppLanguage.entries.firstOrNull {
            it.name.equals(settings.getString("language"), ignoreCase = true)
        } ?: AppLanguage.Arabic
        NewPipeInitializer.initialize(language.tag)
        indexCoordinator = ChannelIndexCoordinator(
            indexSource = NewPipeChannelIndexSource,
            videoLibraryDao = database.videoLibraryDao(),
            channelDao = database.channelDao()
        )
        indexRunner = DesktopChannelIndexRunner(database)
        indexRunner.start()
    }

    fun setLanguage(language: AppLanguage) {
        settings.putString("language", language.name)
        JavaLocale.setDefault(JavaLocale.forLanguageTag(language.tag))
        NewPipeInitializer.initialize(language.tag)
    }

    fun hasReachedLimit(profile: ChildProfile): Boolean {
        return timeLimitManager.hasReachedLimit(
            profileId = profile.id,
            limitMinutes = profile.dailyLimitMinutes,
            enabled = profile.timeLimitEnabled
        )
    }

    fun close() {
        indexRunner.close()
        database.close()
    }

    companion object {
        fun defaultDataDir(): File {
            return File(System.getProperty("user.home"), ".osratube")
        }
    }
}
