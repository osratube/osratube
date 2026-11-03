package com.osratube.core.extractor

import com.osratube.core.model.ChannelIndexPage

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
}
