package com.osratube.tv.ui.screens.child

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.VideoLibraryDao
import com.osratube.tv.R
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.ui.components.TvVideoRow
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
internal fun TvFavoritesScreen(
    profile: ChildProfile,
    videoLibraryDao: VideoLibraryDao,
    railVisible: Boolean,
    initialFocusRequester: FocusRequester?,
    onOpenRail: () -> Unit,
    onVideoClick: (TvVideoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val favorites by videoLibraryDao.observeFavorites(profile.id).collectAsState(initial = emptyList())
    val videoItems = remember(favorites) {
        favorites.map { it.toTvVideo() }
    }

    var initialFocusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(videoItems.isNotEmpty(), railVisible) {
        if (!initialFocusApplied && initialFocusRequester != null && !railVisible && videoItems.isNotEmpty()) {
            withFrameNanos { }
            val result = runCatching { initialFocusRequester.requestFocus() }
            if (result.isSuccess) {
                initialFocusApplied = true
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.nav_favorites),
            style = MaterialTheme.typography.displaySmall,
            color = TvTextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        Spacer(Modifier.height(16.dp))

        if (videoItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.favorites_empty),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.favorites_empty_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            TvVideoRow(
                title = stringResource(R.string.section_videos),
                videos = videoItems,
                onVideoClick = onVideoClick,
                railVisible = railVisible,
                onOpenRail = onOpenRail,
                firstCardFocusRequester = initialFocusRequester,
            )
        }
    }
}
