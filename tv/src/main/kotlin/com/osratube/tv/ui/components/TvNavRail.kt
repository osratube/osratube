package com.osratube.tv.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.TvDestination
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvMotion
import com.osratube.tv.ui.theme.TvSpacing
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

private val CollapsedWidth = 70.dp
private val ExpandedWidth = 220.dp

private val TvDestination.iconRes: Int
    get() = when (this) {
        TvDestination.Home -> R.drawable.tv_nav_home
        TvDestination.Search -> R.drawable.tv_nav_search
        TvDestination.Favorites -> R.drawable.tv_nav_favorites
        TvDestination.Parents -> R.drawable.tv_nav_parents
    }

@Composable
internal fun TvNavRail(
    selected: TvDestination,
    onSelect: (TvDestination) -> Unit,
    modifier: Modifier = Modifier,
    onExpandedChange: (Boolean) -> Unit = {},
) {
    var focusedItems by remember { mutableIntStateOf(0) }
    val expanded = focusedItems > 0
    val railWidth by animateDpAsState(
        targetValue = if (expanded) ExpandedWidth else CollapsedWidth,
        animationSpec = tween(durationMillis = TvMotion.StandardMillis),
        label = "tvNavRailWidth",
    )

    LaunchedEffect(expanded) {
        onExpandedChange(expanded)
    }

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .padding(vertical = TvSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(TvSpacing.Xs),
    ) {
        TvDestination.entries.forEach { destination ->
            NavItem(
                destination = destination,
                selected = destination == selected,
                expanded = expanded,
                onClick = { onSelect(destination) },
                onFocusChange = { focused ->
                    focusedItems = (focusedItems + if (focused) 1 else -1)
                        .coerceAtLeast(0)
                },
            )
        }
    }
}

@Composable
private fun NavItem(
    destination: TvDestination,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .onFocusChanged { state ->
                if (state.isFocused != focused) {
                    focused = state.isFocused
                    onFocusChange(state.isFocused)
                }
            },
        colors = SelectableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = TvTextSecondary,
            focusedContainerColor = TvSurfaceRaised,
            focusedContentColor = TvTextPrimary,
            pressedContainerColor = TvSurfaceFocused,
            pressedContentColor = TvTextPrimary,
            selectedContainerColor = TvFocusCoral,
            selectedContentColor = TvTextPrimary,
            focusedSelectedContainerColor = TvSurfaceRaised,
            focusedSelectedContentColor = TvTextPrimary,
        ),
        border = SelectableSurfaceDefaults.border(
            focusedBorder = TvFocus.ringBorder(),
            focusedSelectedBorder = TvFocus.ringBorder(),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(CollapsedWidth)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(4.dp)
                            .height(32.dp)
                            .background(TvFocusCoral),
                    )
                }

                Icon(
                    painter = painterResource(destination.iconRes),
                    contentDescription = stringResource(destination.labelRes),
                    tint = LocalContentColor.current,
                    modifier = Modifier.size(32.dp),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(TvMotion.StandardMillis)),
                exit = fadeOut(tween(TvMotion.StandardMillis)),
            ) {
                Text(
                    text = stringResource(destination.labelRes),
                    style = MaterialTheme.typography.titleLarge,
                    color = LocalContentColor.current,
                    maxLines = 1,
                    modifier = Modifier.padding(start = TvSpacing.Xs, end = TvSpacing.Xs),
                )
            }
        }
    }
}
