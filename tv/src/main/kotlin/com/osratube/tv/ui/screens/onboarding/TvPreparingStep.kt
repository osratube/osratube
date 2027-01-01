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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.ui.components.TvLoadingIndicator
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvPreparingStep(
    overallPercent: Int,
    failed: Boolean,
    onSkip: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val skipFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    LaunchedEffect(failed) {
        withFrameNanos { }
        runCatching { skipFocus.requestFocus() }
    }
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!failed) {
                TvLoadingIndicator(size = 56.dp)
            }
            Text(
                text = stringResource(
                    if (failed) R.string.tv_onboarding_preparing_failed_title
                    else R.string.tv_onboarding_preparing_title
                ),
                style = MaterialTheme.typography.displaySmall,
                color = TvTextPrimary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (failed) R.string.tv_onboarding_preparing_failed_subtitle
                else R.string.tv_onboarding_preparing_subtitle
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = TvTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))

        // Single progress bar (no video counts or stat cards)
        Row(
            modifier = Modifier.fillMaxWidth(0.92f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(overallPercent.coerceIn(0, 100) / 100f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color(0xFF2BB3B3)),
                )
            }
            Text(
                text = "$overallPercent%",
                style = MaterialTheme.typography.labelLarge,
                color = TvTextPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(24.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (failed) {
                TvSecondaryButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .width(220.dp)
                        .height(52.dp)
                        .focusRequester(retryFocus)
                        .focusProperties {
                            left = skipFocus
                            right = skipFocus
                        },
                ) {
                    Text(
                        text = stringResource(R.string.tv_onboarding_retry),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            val skipModifier = Modifier
                .width(220.dp)
                .height(52.dp)
                .focusRequester(skipFocus)
                .then(
                    if (failed) {
                        Modifier.focusProperties {
                            left = retryFocus
                            right = retryFocus
                        }
                    } else {
                        Modifier
                    }
                )
            TvPrimaryButton(
                onClick = onSkip,
                modifier = skipModifier,
            ) {
                Text(
                    text = stringResource(R.string.tv_onboarding_skip),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
