package com.osratube.core.extractor

import com.osratube.core.model.ChannelHeaderUi
import com.osratube.core.model.ChannelPlaylistUi
import com.osratube.core.model.ChannelVideoUi

data class PageToken(val value: String)

data class ChannelPage(
    val header: ChannelHeaderUi,
    val videos: List<ChannelVideoUi>,
    val source: PageToken?,
    val playlists: List<ChannelPlaylistUi> = emptyList(),
    val playlistsSource: PageToken? = null
)

data class VideoPage(
    val videos: List<ChannelVideoUi>,
    val source: PageToken?
)

data class PlaylistPage(
    val playlists: List<ChannelPlaylistUi>,
    val source: PageToken?
)

interface VideoExtractor {
    suspend fun fetchChannel(channelUrl: String, includePlaylists: Boolean): ChannelPage

    suspend fun fetchVideoDetails(videoUrl: String): VideoDetails

    suspend fun search(query: String): SearchResults

    suspend fun resolveChannel(channelUrl: String): ChannelHeaderUi

    suspend fun fetchMoreVideos(header: ChannelHeaderUi, source: PageToken): VideoPage

    suspend fun fetchPlaylists(channelUrl: String): PlaylistPage

    suspend fun fetchMorePlaylists(source: PageToken): PlaylistPage

    suspend fun fetchPlaylistVideos(playlistUrl: String): VideoPage

    suspend fun fetchMorePlaylistVideos(source: PageToken): VideoPage
}
