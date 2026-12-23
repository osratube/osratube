package com.osratube.extractor

import com.osratube.core.update.ExtractionHealthTracker
import java.util.logging.Level
import java.util.logging.Logger
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

object YouTubeExtractorHelper {

    private val logger = Logger.getLogger("OsraTube")

    fun isShortVideo(video: StreamInfoItem): Boolean {
        val isShortUrl = video.url.contains("/shorts/")
        val isConfirmedShortDuration = video.duration in 1..59
        return isShortUrl || isConfirmedShortDuration
    }

    fun loadChannelVideos(channelUrl: String): List<StreamInfoItem> {
        val fullUrl = if (channelUrl.startsWith("http")) channelUrl
        else "https://www.youtube.com/${channelUrl.trim()}"

        val info = ChannelInfo.getInfo(ServiceList.YouTube, fullUrl)

        // 1. Try finding the "videos" tab
        val videosTab = info.tabs.firstOrNull { tab ->
            tab.contentFilters?.any { it.equals("videos", ignoreCase = true) } == true
        } ?: info.tabs.firstOrNull { it.url.contains("/videos") }

        if (videosTab != null) {
            try {
                val items = ChannelTabInfo.getInfo(ServiceList.YouTube, videosTab)
                    .relatedItems.filterIsInstance<StreamInfoItem>()
                val clean = items.filterNot { isShortVideo(it) }
                if (clean.isNotEmpty()) return clean
            } catch (e: Exception) {
                if (e is ParsingException || e is ExtractionException) {
                    ExtractionHealthTracker.recordExtractionFailure()
                }
                logger.log(Level.WARNING, "Failed to fetch videos tab", e)
            }
        }

        // 2. Fallback: UULF automated YouTube Long-Form playlist
        val channelId = info.id
        if (channelId.startsWith("UC")) {
            try {
                val uulf = "UULF" + channelId.removePrefix("UC")
                val playlist = PlaylistInfo.getInfo(
                    ServiceList.YouTube, "https://www.youtube.com/playlist?list=$uulf"
                )
                return playlist.relatedItems.filterNot { isShortVideo(it) }
            } catch (e: Exception) {
                if (e is ParsingException || e is ExtractionException) {
                    ExtractionHealthTracker.recordExtractionFailure()
                }
                logger.log(Level.WARNING, "Failed to fetch UULF playlist", e)
            }
        }

        return emptyList()
    }
}
