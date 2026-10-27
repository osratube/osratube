package com.osratube.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.entity.ChildProfile
import com.osratube.tv.R
import com.osratube.tv.TvDestination
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvRail
import com.osratube.tv.ui.theme.TvRailText
import com.osratube.tv.ui.theme.TvSurface
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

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
    onRequestContentFocus: () -> Unit,
    modifier: Modifier = Modifier,
    profile: ChildProfile? = null,
    onSwitchProfile: () -> Unit = {},
    selectedFocusRequester: FocusRequester = remember { FocusRequester() },
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val exitKey = if (isRtl) Key.DirectionLeft else Key.DirectionRight

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { selectedFocusRequester.requestFocus() }
    }

    val destinations = remember(profile?.searchEnabled) {
        if (profile?.searchEnabled == false) {
            TvDestination.entries.filterNot { it == TvDestination.Search }
        } else {
            TvDestination.entries
        }
    }

    Box(
        modifier = modifier
            .width(TvRail.Width)
            .fillMaxHeight()
            .background(TvSurface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 24.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == exitKey) {
                        onRequestContentFocus()
                        true
                    } else {
                        false
                    }
                },
            verticalArrangement = Arrangement.spacedBy(TvRail.ItemSpacing),
        ) {
            destinations.forEach { destination ->
                NavItem(
                    destination = destination,
                    selected = destination == selected,
                    onClick = { onSelect(destination) },
                    modifier = if (destination == selected) {
                        Modifier.focusRequester(selectedFocusRequester)
                    } else {
                        Modifier
                    },
                )
            }

            if (profile != null) {
                Spacer(Modifier.weight(1f))
                val avatarInteractionSource = remember { MutableInteractionSource() }
                val avatarFocused by avatarInteractionSource.collectIsFocusedAsState()
                val pillShape = RoundedCornerShape(TvRail.PillRadius)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = TvRail.ItemInset)
                        .clip(pillShape)
                        .then(
                            if (avatarFocused) {
                                Modifier
                                    .background(TvPrimary.copy(alpha = 0.25f))
                                    .border(TvRail.RingWidth, TvFocusCoral, pillShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = avatarInteractionSource,
                            indication = null,
                            onClick = onSwitchProfile,
                        )
                        .padding(
                            horizontal = TvRail.EdgePadding - TvRail.ItemInset,
                            vertical = 8.dp,
                        ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TvAvatar(
                            preset = TvAvatarPresets.fromToken(profile.avatarPath),
                            fallbackText = profile.name,
                            modifier = Modifier.size(40.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.watching_now),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (avatarFocused) TvTextPrimary else TvTextSecondary,
                                maxLines = 1,
                            )
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TvTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .align(Alignment.CenterEnd)
                .background(TvBorder),
        )
    }
}

@Composable
private fun NavItem(
    destination: TvDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val pillShape = RoundedCornerShape(TvRail.PillRadius)
    val contentColor = if (focused) TvTextPrimary else TvRailText

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(TvRail.ItemHeight)
            .padding(horizontal = TvRail.ItemInset)
            .clip(pillShape)
            .then(
                if (focused) {
                    Modifier
                        .background(TvPrimary.copy(alpha = 0.25f))
                        .border(TvRail.RingWidth, TvFocusCoral, pillShape)
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = TvRail.EdgePadding - TvRail.ItemInset, end = TvRail.EdgePadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(destination.iconRes),
                contentDescription = stringResource(destination.labelRes),
                tint = contentColor,
                modifier = Modifier.size(TvRail.IconSize),
            )

            Spacer(Modifier.size(TvRail.EdgePadding))

            Text(
                text = stringResource(destination.labelRes),
                style = MaterialTheme.typography.titleLarge,
                color = contentColor,
                fontSize = TvRail.LabelSize,
                maxLines = 1,
            )

            Spacer(Modifier.weight(1f))

            if (selected && !focused) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(TvPrimary),
                )
            }
        }
    }
}
