package com.osratube.core.extractor

import com.osratube.core.model.ChannelIndexPage
import com.osratube.core.model.ChannelRecentUpload

/**
 * Abstraction for fetching indexable channel videos sequentially.
 *
 * Current implementation uses NewPipe (:extractor-newpipe); a future cloud index implementation
 * can be plugged in without changing indexing, database, or UI logic.
 */
interface ChannelIndexSource {

    /**
     * Fetches a single page of channel videos for indexing.
     *
     * @param channelKey Canonical YouTube channel key/id.
     * @param channelUrl Full channel URL.
     * @param pageToken Continuation token, or null for the initial (newest) page.
     * @return [ChannelIndexPage] containing the videos and next page token.
     */
    suspend fun fetchChannelPage(
        channelKey: String,
        channelUrl: String,
        pageToken: String?
    ): ChannelIndexPage

    /**
     * Persistent-token page fetch used by the round-based engine.
     * Implementations that support serializable tokens must override this.
     */
    suspend fun fetchIndexPage(
        channelKey: String,
        channelUrl: String,
        pageToken: String?
    ): ChannelIndexPage = fetchChannelPage(channelKey, channelUrl, pageToken)

    /**
     * Lightweight latest-uploads check (RSS where supported).
     * Throws when unsupported/unavailable so callers can fall back to a first page fetch.
     */
    suspend fun fetchRecentUploads(
        channelKey: String,
        channelUrl: String
    ): List<ChannelRecentUpload> {
        throw UnsupportedOperationException("Recent uploads not supported by this source")
    }
}
