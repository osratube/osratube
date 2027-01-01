package com.osratube.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.ui.theme.TvTextPrimary

private val VideoCardWidth = 198.dp

@Composable
fun TvVideoRow(
    title: String,
    videos: List<TvVideoItem>,
    onVideoClick: (TvVideoItem) -> Unit,
    railVisible: Boolean,
    onOpenRail: () -> Unit,
    modifier: Modifier = Modifier,
    firstCardFocusRequester: FocusRequester? = null,
    focusedCardIndex: Int = 0,
    focusedCardFocusRequester: FocusRequester? = null,
    listState: LazyListState? = null,
    showLoadMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: () -> Unit = {},
) {
    val internalListState = rememberLazyListState()
    val resolvedListState = listState ?: internalListState
    val lastVisibleIndex = resolvedListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1

    LaunchedEffect(
        lastVisibleIndex,
        videos.size,
        showLoadMore,
        isLoadingMore,
    ) {
        if (
            showLoadMore &&
            !isLoadingMore &&
            videos.isNotEmpty() &&
            lastVisibleIndex >= videos.size - 3
        ) {
            onLoadMore()
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TvTextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
        LazyRow(
            state = resolvedListState,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            videos.forEachIndexed { index, video ->
                val videoKey = video.videoId
                    .ifBlank { video.videoUrl }
                    .ifBlank { "video_$index" }
                item(key = videoKey) {
                    var cardModifier: Modifier = Modifier
                    if (index == 0) {
                        cardModifier = cardModifier
                            .openRailOnStartKey(enabled = !railVisible, onOpenRail = onOpenRail)
                        if (firstCardFocusRequester != null) {
                            cardModifier = cardModifier.focusRequester(firstCardFocusRequester)
                        }
                    }
                    if (focusedCardFocusRequester != null && index == focusedCardIndex) {
                        cardModifier = cardModifier.focusRequester(focusedCardFocusRequester)
                    }
                    TvVideoCard(
                        video = video,
                        onClick = { onVideoClick(video) },
                        modifier = cardModifier,
                        width = VideoCardWidth,
                    )
                }
            }

            if (showLoadMore || isLoadingMore) {
                item(key = "load_more") {
                    Box(
                        modifier = Modifier
                            .width(VideoCardWidth)
                            .height(88.dp),
                    ) {
                        TvPrimaryButton(
                            onClick = onLoadMore,
                            enabled = !isLoadingMore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .align(androidx.compose.ui.Alignment.Center),
                        ) {
                            Text(
                                text = stringResource(
                                    if (isLoadingMore) R.string.feed_loading else R.string.load_more,
                                ),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    }
                }
            }

            if (videos.isEmpty()) {
                item {
                    Spacer(Modifier.height(1.dp))
                }
            }
        }
    }
}
