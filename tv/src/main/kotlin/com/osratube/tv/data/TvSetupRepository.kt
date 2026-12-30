package com.osratube.tv.data

import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.manager.OnboardingManager
import java.util.UUID
import kotlinx.coroutines.CancellationException

data class TvCreatedProfile(
    val profileId: String,
    val channels: List<AllowedChannel>
)

class TvSetupRepository(
    private val channelDao: ChannelDao,
    private val onboardingManager: OnboardingManager,
) {

    /**
     * Creates the profile and inserts the selected preset channels immediately without
     * blocking on per-channel network resolution; the indexing engine resolves and caches
     * channel metadata/videos in the background.
     */
    suspend fun createProfile(
        draft: TvChildDraft,
        presets: List<TvPresetChannel>,
    ): Result<TvCreatedProfile> {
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

            val insertedChannels = mutableListOf<AllowedChannel>()
            presets.forEach { preset ->
                val channelUrl = preset.url
                val channelKey = resolveChannelKey(channelUrl = channelUrl).ifBlank { channelUrl }
                val channel = AllowedChannel(
                    profileId = profile.id,
                    channelId = channelKey,
                    channelName = preset.name,
                    channelUrl = channelUrl,
                    thumbnailUrl = "",
                    channelKey = channelKey,
                )
                try {
                    channelDao.insertChannel(channel)
                    insertedChannels += channel
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                }
            }

            onboardingManager.setCompleted(true)
            Result.success(TvCreatedProfile(profile.id, insertedChannels))
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            Result.failure(error)
        }
    }
}
