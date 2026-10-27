package com.osratube.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.TvDestination
import com.osratube.tv.ui.components.TvFocusCard
import com.osratube.tv.ui.theme.TvBlue
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvMotion
import com.osratube.tv.ui.theme.TvTealDeep
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import androidx.compose.foundation.layout.PaddingValues

@Composable
internal fun TvPlaceholderScreen(
    destination: TvDestination,
    modifier: Modifier = Modifier,
    profileName: String? = null,
    navExpanded: Boolean = false,
    initialFocusRequester: FocusRequester? = null,
) {
    val startPadding by animateDpAsState(
        targetValue = if (navExpanded) 0.dp else 16.dp,
        animationSpec = tween(durationMillis = TvMotion.StandardMillis),
        label = "tvContentStartPadding",
    )

    Column(modifier = modifier) {
        if (profileName != null) {
            Text(
                text = stringResource(R.string.child_shell_greeting, profileName),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
            )
            Spacer(Modifier.height(6.dp))
        }

        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.displaySmall,
            color = TvTextPrimary,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(
                if (profileName != null) R.string.child_shell_subtitle else R.string.phase_zero_subtitle,
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = TvTextSecondary,
        )

        Spacer(Modifier.height(24.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = startPadding, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                TvFocusCard(
                    title = stringResource(R.string.placeholder_continue),
                    subtitle = stringResource(R.string.placeholder_continue_body),
                    onClick = {},
                    accentColor = TvTealDeep,
                    modifier = if (initialFocusRequester != null) {
                        Modifier.focusRequester(initialFocusRequester)
                    } else {
                        Modifier
                    },
                )
            }
            item {
                TvFocusCard(
                    title = stringResource(R.string.placeholder_profiles),
                    subtitle = stringResource(R.string.placeholder_profiles_body),
                    onClick = {},
                    accentColor = TvBlue,
                )
            }
            item {
                TvFocusCard(
                    title = stringResource(R.string.placeholder_remote),
                    subtitle = stringResource(R.string.placeholder_remote_body),
                    onClick = {},
                    accentColor = TvFocusCoral,
                )
            }
        }
    }
}
