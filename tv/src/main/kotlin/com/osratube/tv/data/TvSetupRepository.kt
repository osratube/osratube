package com.osratube.tv.data

import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.manager.OnboardingManager
import com.osratube.extractor.NewPipeVideoExtractor
import java.util.UUID
import kotlinx.coroutines.CancellationException

class TvSetupRepository(
    private val channelDao: ChannelDao,
    private val onboardingManager: OnboardingManager,
) {

    suspend fun createProfile(
        draft: TvChildDraft,
        presets: List<TvPresetChannel>,
    ): Result<Unit> {
        return try {
            require(draft.name.isNotBlank()) { "Child name must not be blank" }

            val hasChildPin = draft.passwordEnabled &&
                !draft.pinHash.isNullOrBlank() &&
                !draft.pinSalt.isNullOrBlank()

            val profile = ChildProfile(
                id = UUID.randomUUID().toString(),
                name = draft.name.trim(),
                gender = draft.gender,
                avatarPath = draft.avatarToken,
                passwordEnabled = hasChildPin,
                pinHash = draft.pinHash.takeIf { hasChildPin },
                pinSalt = draft.pinSalt.takeIf { hasChildPin },
            )
            channelDao.insertProfile(profile)

            presets.forEach { preset ->
                val info = try {
                    NewPipeVideoExtractor.resolveChannel(preset.url)
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    null
                }

                val channelUrl = info?.channelUrl?.takeIf { it.isNotBlank() } ?: preset.url
                val channelName = info?.channelName?.takeIf { it.isNotBlank() } ?: preset.name
                val channelKey = if (info == null) {
                    resolveChannelKey(channelUrl = channelUrl)
                } else {
                    resolveChannelKey(
                        channelKey = info.channelKey,
                        channelId = info.channelKey,
                        channelUrl = channelUrl,
                    )
                }.ifBlank { channelUrl }

                try {
                    channelDao.insertChannel(
                        AllowedChannel(
                            profileId = profile.id,
                            channelId = info?.channelKey?.takeIf { it.isNotBlank() } ?: channelName,
                            channelName = channelName,
                            channelUrl = channelUrl,
                            thumbnailUrl = info?.avatarUrl.orEmpty(),
                            channelKey = channelKey,
                        )
                    )
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                }
            }

            onboardingManager.setCompleted(true)
            Result.success(Unit)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            Result.failure(error)
        }
    }
}
