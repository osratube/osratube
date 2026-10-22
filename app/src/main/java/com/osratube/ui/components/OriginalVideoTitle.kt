package com.osratube.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.osratube.data.repository.VideoMetadataRepository

val LocalShowOriginalTitles = compositionLocalOf { true }

@Composable
fun rememberOriginalVideoTitle(videoId: String?, fallback: String): String {
    val enabled = LocalShowOriginalTitles.current
    if (!enabled || videoId.isNullOrBlank()) return fallback

    val context = LocalContext.current
    val repository = remember(context) { VideoMetadataRepository.get(context) }
    val title by produceState(
        initialValue = fallback,
        videoId,
        fallback,
        enabled
    ) {
        value = repository.getOriginalTitle(videoId, fallback)
    }
    return title
}
