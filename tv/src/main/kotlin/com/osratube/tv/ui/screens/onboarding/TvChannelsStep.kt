package com.osratube.tv.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.data.TvPresetChannel
import com.osratube.tv.data.TvPresetChannels
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.bringIntoViewOnFocus
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvError
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTealDeep
import com.osratube.tv.ui.theme.TvTealLight
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvChannelsStep(
    selectedUrls: Set<String>,
    isSaving: Boolean,
    errorMessage: String?,
    onToggle: (String) -> Unit,
    onFinish: () -> Unit,
) {
    val firstFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        firstFocusRequester.requestFocus()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp)
                .padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.onboarding_channels_title),
                style = MaterialTheme.typography.displaySmall,
                color = TvTextPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.onboarding_channels_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.onboarding_channels_selected, selectedUrls.size),
                style = MaterialTheme.typography.bodyMedium,
                color = TvTealLight,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TvPresetChannels.list.chunked(3).forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        row.forEachIndexed { columnIndex, preset ->
                            PresetChannelCard(
                                preset = preset,
                                selected = preset.url in selectedUrls,
                                enabled = !isSaving,
                                onClick = { onToggle(preset.url) },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (rowIndex == 0 && columnIndex == 0) {
                                            Modifier.focusRequester(firstFocusRequester)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .bringIntoViewOnFocus(),
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvError,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(20.dp))

            TvPrimaryButton(
                onClick = onFinish,
                enabled = !isSaving,
                modifier = Modifier
                    .width(320.dp)
                    .height(60.dp)
                    .bringIntoViewOnFocus(),
            ) {
                Text(
                    text = stringResource(
                        if (isSaving) {
                            R.string.onboarding_creating_profile
                        } else {
                            R.string.onboarding_create_profile
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }
    }
}

@Composable
private fun PresetChannelCard(
    preset: TvPresetChannel,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = TvSurfaceRaised,
            contentColor = TvTextPrimary,
            focusedContainerColor = TvSurfaceRaised,
            focusedContentColor = TvTextPrimary,
            pressedContainerColor = TvSurfaceFocused,
            pressedContentColor = TvTextPrimary,
            selectedContainerColor = TvTealDeep,
            selectedContentColor = TvTextPrimary,
            focusedSelectedContainerColor = TvTealDeep,
            focusedSelectedContentColor = TvTextPrimary,
        ),
        border = SelectableSurfaceDefaults.border(
            focusedBorder = TvFocus.ringBorder(),
            focusedSelectedBorder = TvFocus.ringBorder(),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) TvTealLight else TvSurfaceFocused),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Text(
                        text = "✓",
                        style = MaterialTheme.typography.titleMedium,
                        color = TvBackground,
                    )
                }
            }

            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
            )
        }
    }
}
