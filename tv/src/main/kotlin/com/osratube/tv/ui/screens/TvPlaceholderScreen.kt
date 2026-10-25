package com.osratube.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.TvDestination
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
internal fun TvPlaceholderScreen(
    destination: TvDestination,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.displaySmall,
            color = TvTextPrimary,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.phase_zero_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = TvTextSecondary,
        )

        Spacer(Modifier.height(40.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                PlaceholderCard(
                    titleRes = R.string.placeholder_continue,
                    bodyRes = R.string.placeholder_continue_body,
                )
            }
            item {
                PlaceholderCard(
                    titleRes = R.string.placeholder_profiles,
                    bodyRes = R.string.placeholder_profiles_body,
                )
            }
            item {
                PlaceholderCard(
                    titleRes = R.string.placeholder_remote,
                    bodyRes = R.string.placeholder_remote_body,
                )
            }
        }
    }
}

@Composable
private fun PlaceholderCard(
    titleRes: Int,
    bodyRes: Int,
) {
    Card(
        onClick = {},
        modifier = Modifier
            .width(300.dp)
            .height(180.dp),
        colors = CardDefaults.colors(
            containerColor = TvSurfaceRaised,
            contentColor = TvTextPrimary,
            focusedContainerColor = TvSurfaceFocused,
            focusedContentColor = TvTextPrimary,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = TvTextSecondary,
            )
        }
    }
}
