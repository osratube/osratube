package com.osratube.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.osratube.tv.R
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.formatCompactCount

@Composable
fun TvVideoCard(
    video: TvVideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    focusRequester: FocusRequester? = null,
) {
    val views = if (video.viewCount >= 0) {
        stringResource(R.string.views_count, formatCompactCount(video.viewCount))
    } else {
        null
    }
    val subtitle = listOfNotNull(
        video.channelName.takeIf { it.isNotBlank() },
        video.uploadDateText?.takeIf { it.isNotBlank() },
        views?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    TvFocusCard(
        title = video.title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = if (focusRequester != null) {
            modifier.focusRequester(focusRequester)
        } else {
            modifier
        },
        imageUrl = video.displayThumbnailUrl,
        imageContentDescription = video.title,
        durationSeconds = video.durationSeconds,
        width = width,
    )
}
