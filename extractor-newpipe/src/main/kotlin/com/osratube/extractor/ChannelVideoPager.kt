package com.osratube.extractor

import com.osratube.core.extractor.ExtractorFetchPolicy
import com.osratube.core.extractor.RateLimitException
import com.osratube.core.policy.ShortsPolicy
import com.osratube.core.util.normalizeChannelUrl
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem

data class ChannelHeader(
    val channelKey: String,
    val channelUrl: String,
    val channelName: String,
    val avatarUrl: String,
    val subscriberCount: Long
)

data class ChannelVideosPage(
    val header: ChannelHeader,
    val videos: List<StreamInfoItem>,
    val source: ChannelVideoSource?,
    val playlists: List<PlaylistInfoItem> = emptyList(),
    val playlistsSource: PlaylistVideosSource? = null
)

sealed interface ChannelVideoSource {
    data class Tab(val tab: ListLinkHandler, val nextPage: Page) : ChannelVideoSource
    data class Uulf(val url: String, val nextPage: Page) : ChannelVideoSource
}

sealed interface PlaylistVideosSource {
    data class PlaylistsTab(val tab: ListLinkHandler, val nextPage: Page) : PlaylistVideosSource
}

sealed interface PlaylistVideoPagingSource {
    data class Paged(val playlistUrl: String, val nextPage: Page) : PlaylistVideoPagingSource
}

data class PlaylistVideoPage(
    val videos: List<StreamInfoItem>,
    val source: PlaylistVideoPagingSource?
)

data class ChannelPlaylistsPage(
    val playlists: List<PlaylistInfoItem>,
    val source: PlaylistVideosSource?
)

object ChannelVideoPager {

    suspend fun fetchInitial(
        channelUrl: String,
        includePlaylists: Boolean
    ): ChannelVideosPage {
        return ExtractorFetchPolicy.execute {
            fetchInitialInternal(channelUrl, includePlaylists)
        }
    }

    /** Same as [fetchInitial] but without ExtractorFetchPolicy delay; caller controls pacing. */
    suspend fun fetchInitialForIndexing(
        channelUrl: String,
        includePlaylists: Boolean = false
    ): ChannelVideosPage {
        return NetworkCallCancellation.withCancellableCalls {
            fetchInitialInternal(channelUrl, includePlaylists)
        }
    }

    private suspend fun fetchInitialInternal(
        channelUrl: String,
        includePlaylists: Boolean
    ): ChannelVideosPage {
            val fullUrl = normalizeChannelUrl(channelUrl)
            val info = ChannelInfo.getInfo(ServiceList.YouTube, fullUrl)
            val header = ChannelHeader(
                channelKey = info.id.ifBlank { fullUrl },
                channelUrl = info.url.ifBlank { fullUrl },
                channelName = info.name,
                avatarUrl = info.avatars.maxByOrNull { it.width }?.url.orEmpty(),
                subscriberCount = info.subscriberCount
            )

            val videosTab = findTab(info, "videos", "/videos")
            var videos = emptyList<StreamInfoItem>()
            var videosSource: ChannelVideoSource? = null

            if (videosTab != null) {
                try {
                    val tabInfo = ChannelTabInfo.getInfo(ServiceList.YouTube, videosTab)
                    videos = filterVideos(tabInfo.relatedItems)
                    videosSource = tabInfo.nextPage?.let {
                        ChannelVideoSource.Tab(videosTab, it)
                    }
                } catch (e: Exception) {
                    if (e is RateLimitException || e is ReCaptchaException) throw e
                    videos = emptyList()
                }
            }

            if (videos.isEmpty() && info.id.startsWith("UC")) {
                val uulfUrl =
                    "https://www.youtube.com/playlist?list=UULF${info.id.removePrefix("UC")}"
                try {
                    val playlist = PlaylistInfo.getInfo(ServiceList.YouTube, uulfUrl)
                    videos = filterVideos(playlist.relatedItems)
                    videosSource = playlist.nextPage?.let {
                        ChannelVideoSource.Uulf(uulfUrl, it)
                    }
                } catch (e: Exception) {
                    if (e is RateLimitException || e is ReCaptchaException) throw e
                    videos = emptyList()
                    videosSource = null
                }
            }

            val playlistsTab = if (includePlaylists) {
                findTab(info, "playlists", "/playlists")
            } else {
                null
            }

            var playlists = emptyList<PlaylistInfoItem>()
            var playlistsSource: PlaylistVideosSource? = null

            if (playlistsTab != null) {
                try {
                    val tabInfo = ChannelTabInfo.getInfo(ServiceList.YouTube, playlistsTab)
                    playlists = tabInfo.relatedItems.filterIsInstance<PlaylistInfoItem>()
                    playlistsSource = tabInfo.nextPage?.let {
                        PlaylistVideosSource.PlaylistsTab(playlistsTab, it)
                    }
                } catch (e: Exception) {
                    if (e is RateLimitException || e is ReCaptchaException) throw e
                    playlists = emptyList()
                    playlistsSource = null
                }
            }

            return ChannelVideosPage(
                header = header,
                videos = videos,
                source = videosSource,
                playlists = playlists,
                playlistsSource = playlistsSource
            )
    }

    suspend fun fetchMore(source: ChannelVideoSource): Pair<List<StreamInfoItem>, ChannelVideoSource?> {
        return ExtractorFetchPolicy.execute {
            fetchMoreInternal(source)
        }
    }

    /** Same as [fetchMore] but without ExtractorFetchPolicy delay; caller controls pacing. */
    suspend fun fetchMoreForIndexing(source: ChannelVideoSource): Pair<List<StreamInfoItem>, ChannelVideoSource?> {
        return NetworkCallCancellation.withCancellableCalls {
            fetchMoreInternal(source)
        }
    }

    private suspend fun fetchMoreInternal(source: ChannelVideoSource): Pair<List<StreamInfoItem>, ChannelVideoSource?> {
            return when (source) {
                is ChannelVideoSource.Tab -> {
                    val page = ChannelTabInfo.getMoreItems(
                        ServiceList.YouTube,
                        source.tab,
                        source.nextPage
                    )
                    val next = page.nextPage?.let {
                        ChannelVideoSource.Tab(source.tab, it)
                    }
                    Pair(filterVideos(page.items), next)
                }

                is ChannelVideoSource.Uulf -> {
                    val page = PlaylistInfo.getMoreItems(
                        ServiceList.YouTube,
                        source.url,
                        source.nextPage
                    )
                    val next = page.nextPage?.let {
                        ChannelVideoSource.Uulf(source.url, it)
                    }
                    Pair(filterVideos(page.items), next)
                }
            }
    }


    suspend fun fetchPlaylistVideos(playlistUrl: String): PlaylistVideoPage {
        return ExtractorFetchPolicy.execute {
            val fullUrl = normalizeChannelUrl(playlistUrl)
            val info = PlaylistInfo.getInfo(ServiceList.YouTube, fullUrl)
            PlaylistVideoPage(
                videos = filterVideos(info.relatedItems),
                source = info.nextPage?.let {
                    PlaylistVideoPagingSource.Paged(fullUrl, it)
                }
            )
        }
    }

    suspend fun fetchMorePlaylistVideos(
        source: PlaylistVideoPagingSource
    ): Pair<List<StreamInfoItem>, PlaylistVideoPagingSource?> {
        return ExtractorFetchPolicy.execute {
            when (source) {
                is PlaylistVideoPagingSource.Paged -> {
                    val page = PlaylistInfo.getMoreItems(
                        ServiceList.YouTube,
                        source.playlistUrl,
                        source.nextPage
                    )
                    val next = page.nextPage?.let {
                        PlaylistVideoPagingSource.Paged(source.playlistUrl, it)
                    }
                    Pair(filterVideos(page.items), next)
                }
            }
        }
    }

    suspend fun fetchMorePlaylists(
        source: PlaylistVideosSource
    ): Pair<List<PlaylistInfoItem>, PlaylistVideosSource?> {
        return ExtractorFetchPolicy.execute {
            when (source) {
                is PlaylistVideosSource.PlaylistsTab -> {
                    val page = ChannelTabInfo.getMoreItems(
                        ServiceList.YouTube,
                        source.tab,
                        source.nextPage
                    )
                    val next = page.nextPage?.let {
                        PlaylistVideosSource.PlaylistsTab(source.tab, it)
                    }
                    Pair(page.items.filterIsInstance<PlaylistInfoItem>(), next)
                }
            }
        }
    }

    suspend fun fetchPlaylists(channelUrl: String): ChannelPlaylistsPage {
        return ExtractorFetchPolicy.execute {
            val fullUrl = normalizeChannelUrl(channelUrl)
            val info = ChannelInfo.getInfo(ServiceList.YouTube, fullUrl)
            val playlistsTab = findTab(info, "playlists", "/playlists")
            if (playlistsTab == null) {
                ChannelPlaylistsPage(emptyList(), null)
            } else {
                val tabInfo = ChannelTabInfo.getInfo(ServiceList.YouTube, playlistsTab)
                val playlists = tabInfo.relatedItems.filterIsInstance<PlaylistInfoItem>()
                ChannelPlaylistsPage(
                    playlists = playlists,
                    source = tabInfo.nextPage?.let {
                        PlaylistVideosSource.PlaylistsTab(playlistsTab, it)
                    }
                )
            }
        }
    }

    private fun findTab(
        info: ChannelInfo,
        contentFilter: String,
        urlPart: String
    ): ListLinkHandler? {
        return info.tabs.firstOrNull { tab ->
            tab.contentFilters?.any { it.equals(contentFilter, ignoreCase = true) } == true
        } ?: info.tabs.firstOrNull { it.url.contains(urlPart) }
    }

    private fun filterVideos(items: Iterable<InfoItem>): List<StreamInfoItem> {
        return items
            .filterIsInstance<StreamInfoItem>()
            .filterNot { YouTubeExtractorHelper.isShortVideo(it) }
            .filterNot { ShortsPolicy.isShort(it) }
    }
}
