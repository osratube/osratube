package com.osratube.data.repository

import com.osratube.core.config.FetchConfig
import com.osratube.extractor.ChannelVideoSource
import kotlinx.coroutines.CancellationException

data class FeedChannelFailure(
    val channelKey: String,
    val channelName: String,
    val message: String
)

data class FeedSyncSummary(
    val attempted: Int,
    val refreshed: Int,
    val skippedFresh: Int,
    val skippedBackoff: Int,
    val failures: List<FeedChannelFailure>,
    val sources: Map<String, ChannelVideoSource?>
)

class ChildFeedSyncCoordinator(
    private val store: ChildFeedStore,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun sync(profileId: String, force: Boolean = false): FeedSyncSummary {
        store.backfillChannelKeys(profileId)

        val channels = store.getChannels(profileId)
            .filter { it.channelKey.isNotBlank() }
            .sortedWith(
                compareBy<FeedChannel>(
                    { it.cachedVideoCount > 0 },
                    { it.lastFetchedAt },
                    { it.channelName }
                )
            )

        val now = clock()
        var attempted = 0
        var refreshed = 0
        var skippedFresh = 0
        var skippedBackoff = 0
        val failures = mutableListOf<FeedChannelFailure>()
        val sources = linkedMapOf<String, ChannelVideoSource?>()

        for (channel in channels) {
            if (channel.nextAttemptAt > now) {
                skippedBackoff++
                continue
            }

            if (!force &&
                channel.cachedVideoCount > 0 &&
                channel.lastFetchedAt > 0 &&
                now - channel.lastFetchedAt < FetchConfig.HOME_REFRESH_TTL_MS
            ) {
                skippedFresh++
                continue
            }

            attempted++
            try {
                sources[channel.channelKey] = store.refreshChannel(channel)
                refreshed++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += FeedChannelFailure(
                    channelKey = channel.channelKey,
                    channelName = channel.channelName,
                    message = e.localizedMessage ?: e.javaClass.simpleName
                )
            }
        }

        return FeedSyncSummary(
            attempted = attempted,
            refreshed = refreshed,
            skippedFresh = skippedFresh,
            skippedBackoff = skippedBackoff,
            failures = failures,
            sources = sources
        )
    }
}
