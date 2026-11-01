package com.osratube.tv.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.osratube.tv.core.TvLocaleManager
import com.osratube.tv.ui.components.bringIntoViewOnFocus
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTealDeep
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvLanguageStep(
    currentCode: String,
    onLanguageSelected: (String) -> Unit,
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
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 40.dp)
                .padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.onboarding_language_title),
                style = MaterialTheme.typography.displaySmall,
                color = TvTextPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.onboarding_language_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TvLocaleManager.languages.forEachIndexed { index, language ->
                    val selected = language.code == currentCode
                    Surface(
                        selected = selected,
                        onClick = { onLanguageSelected(language.code) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .then(
                                if (index == 0) {
                                    Modifier.focusRequester(firstFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                            .bringIntoViewOnFocus(),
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
                                .padding(horizontal = 28.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = language.displayName,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(Modifier.weight(1f))
                            if (selected) {
                                Text(
                                    text = "✓",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TvTextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
