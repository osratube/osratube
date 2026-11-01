package com.osratube.tv.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.osratube.tv.R
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.formatDuration
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.launch

/** Duration (ms) of the tray expand/collapse animation. Change it here only. */
private const val TRAY_ANIM_MS = 0

/**
 * Bottom-anchored suggestions tray (4 columns).
 *
 * - The tray always has its FULL (expanded) height, so the grid never changes size while
 *   focus moves between rows. Row 1 is therefore already inside the grid's viewport and no
 *   scroll happens before the expand animation.
 * - Collapsed/expanded state is shown by sliding the whole tray vertically
 *   ([graphicsLayer] translationY driven by a single animated progress value), so the scroll
 *   and the expansion are one coordinated motion instead of two separate ones.
 * - Starts collapsed (~290dp visible) showing ~1.5 rows.
 * - When focus navigates to Row 1 or beyond (index >= 4), slides up to the expanded position.
 * - When focus navigates back to Row 0 (index < 4), slides back down.
 * - Video continues playing visibly behind/above the tray with a dark translucent backdrop.
 * - D-pad Down moves to the corresponding video in the next row without skipping.
 * - Up from Row 0 (items 0..3) or Back closes the tray and restores focus to [returnFocusRequester].
 * - Auto-loads more videos when approaching the end of the grid.
 */
@Composable
fun TvPlayerSuggestionsPanel(
    visible: Boolean,
    suggestions: List<TvVideoItem>,
    returnFocusRequester: FocusRequester,
    onClose: () -> Unit,
    onSuggestionClick: (TvVideoItem) -> Unit,
    onLoadMore: () -> Unit,
    isLoadingMore: Boolean,
    modifier: Modifier = Modifier,
) {
    val gridState   = rememberLazyGridState()
    val firstCardFr = remember { FocusRequester() }
    val scope       = rememberCoroutineScope()
    var isExpanded  by remember { mutableStateOf(false) }

    // Auto-load-more: trigger when the last visible item is within 4 items (1 row) of the end
    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            val total = layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !isLoadingMore) onLoadMore()
    }

    // When the tray opens, scroll to top, reset expansion, and focus the first card
    LaunchedEffect(visible) {
        if (visible) {
            isExpanded = false
            if (suggestions.isNotEmpty()) {
                gridState.scrollToItem(0)
                withFrameNanos { }
                runCatching { firstCardFr.requestFocus() }
            }
        } else {
            isExpanded = false
        }
    }

    // Back key closes the tray and restores button focus
    BackHandler(enabled = visible) {
        onClose()
        isExpanded = false
        scope.launch {
            withFrameNanos { }
            runCatching { returnFocusRequester.requestFocus() }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter  = slideInVertically(animationSpec = tween(TRAY_ANIM_MS)) { it } +
            fadeIn(animationSpec = tween(TRAY_ANIM_MS)),
        exit   = slideOutVertically(animationSpec = tween(TRAY_ANIM_MS)) { it } +
            fadeOut(animationSpec = tween(TRAY_ANIM_MS)),
        modifier = modifier.fillMaxSize(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val availableHeight = maxHeight
            val collapsedHeight = 290.dp
            // Full height: occupy the available space above the player, keeping a safe ~28dp top margin
            val expandedHeight = (availableHeight - 28.dp).coerceAtLeast(collapsedHeight)

            // Single animated value (0 = collapsed, 1 = expanded) that drives both the tray
            // and the backdrop, so they always move together.
            val density = LocalDensity.current
            val progress by animateFloatAsState(
                targetValue = if (isExpanded) 1f else 0f,
                animationSpec = tween(durationMillis = TRAY_ANIM_MS, easing = FastOutSlowInEasing),
                label = "trayProgress",
            )
            val trayHiddenPx = with(density) { (expandedHeight - collapsedHeight).toPx() }
            val backdropHiddenPx = with(density) {
                (availableHeight - collapsedHeight - 50.dp).coerceAtLeast(0.dp).toPx()
            }

            // Gradient backdrop extending above the tray for smooth readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(availableHeight)
                    .graphicsLayer { translationY = (1f - progress) * backdropHiddenPx }
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.70f),
                                Color.Black.copy(alpha = 0.94f),
                            ),
                        ),
                    ),
            )

            // Tray container (always full height; slid down when collapsed)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(expandedHeight)
                    .graphicsLayer { translationY = (1f - progress) * trayHiddenPx }
                    .padding(horizontal = 48.dp, vertical = 24.dp),
            ) {
                // ── Header Row ────────────────────────────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.player_suggestions),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextPrimary,
                    )
                    TvSecondaryButton(onClick = {
                        onClose()
                        isExpanded = false
                        scope.launch {
                            withFrameNanos { }
                            runCatching { returnFocusRequester.requestFocus() }
                        }
                    }) {
                        Text(
                            text = stringResource(R.string.close),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // ── 4-Column Grid ─────────────────────────────────────────
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        items = suggestions,
                        key   = { _, v -> v.videoId },
                    ) { index, video ->
                        val isFirst = index == 0
                        val isRowZero = index < 4

                        SuggestionGridCard(
                            video = video,
                            onClick = { onSuggestionClick(video) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isFirst) Modifier.focusRequester(firstCardFr) else Modifier)
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        // Expand on row 1 or beyond; collapse back on row 0
                                        isExpanded = (index >= 4)
                                    }
                                }
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (event.key) {
                                        Key.DirectionUp -> {
                                            if (isRowZero) {
                                                // Up from row 0 closes the tray and returns to player controls
                                                onClose()
                                                isExpanded = false
                                                scope.launch {
                                                    withFrameNanos { }
                                                    runCatching { returnFocusRequester.requestFocus() }
                                                }
                                                true
                                            } else false
                                        }
                                        Key.Back -> {
                                            onClose()
                                            isExpanded = false
                                            scope.launch {
                                                withFrameNanos { }
                                                runCatching { returnFocusRequester.requestFocus() }
                                            }
                                            true
                                        }
                                        else -> false
                                    }
                                },
                        )
                    }

                    if (isLoadingMore) {
                        item(
                            key = "loading_more",
                            span = { GridItemSpan(4) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.feed_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TvTextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─── 4-Column Suggestion Grid Card ───────────────────────────────────────────

@Composable
private fun SuggestionGridCard(
    video: TvVideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(10.dp)

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = CardDefaults.shape(cardShape),
        scale = CardDefaults.scale(focusedScale = 1f),
        border = CardDefaults.border(
            border = androidx.tv.material3.Border(
                androidx.compose.foundation.BorderStroke(1.dp, TvBorder),
                shape = cardShape,
            ),
            focusedBorder = TvFocus.ringBorder(cardShape),
        ),
        colors = CardDefaults.colors(
            containerColor = TvSurfaceRaised.copy(alpha = 0.90f),
            focusedContainerColor = TvSurfaceFocused,
            contentColor = TvTextPrimary,
            focusedContentColor = TvTextPrimary,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Thumbnail with duration badge (16:9)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.DarkGray),
            ) {
                if (video.displayThumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = video.displayThumbnailUrl,
                        contentDescription = video.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }

                val duration = formatDuration(video.durationSeconds)
                if (duration.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(TvBackground.copy(alpha = 0.85f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = duration,
                            style = MaterialTheme.typography.labelSmall,
                            color = TvTextPrimary,
                        )
                    }
                }
            }

            // Title + Channel subtitle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = TvTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (video.channelName.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = TvTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}