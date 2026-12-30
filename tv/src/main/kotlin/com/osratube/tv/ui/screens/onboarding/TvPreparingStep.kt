package com.osratube.tv.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.ui.components.TvLoadingIndicator
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

data class TvPreparingChannelUi(
    val name: String,
    val percent: Int,
    val failed: Boolean = false
)

private val CardBlue = Color(0xFFDCEBFB)
private val CardLavender = Color(0xFFDED2F9)
private val CardMint = Color(0xFFA8E6CF)
private val CardTextPrimary = Color(0xFF2B2D42)
private val CardTextSecondary = Color(0xFF4A4E69)
private val CardTeal = Color(0xFF006D77)

@Composable
fun TvPreparingStep(
    channels: List<TvPreparingChannelUi>,
    overallPercent: Int,
    failed: Boolean,
    onSkip: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val skipFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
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
            TvLoadingIndicator(size = 56.dp)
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
        Spacer(Modifier.height(14.dp))

        // One horizontal row of vertical channel cards showing percentages only
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            channels.forEachIndexed { index, channel ->
                val bg = when (index % 3) {
                    0 -> CardBlue
                    1 -> CardLavender
                    else -> CardMint
                }
                val percent = channel.percent.coerceIn(0, 100)
                Column(
                    modifier = Modifier
                        .width(112.dp)
                        .height(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = channel.name.firstOrNull()?.toString().orEmpty(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CardTeal,
                        )
                    }
                    Text(
                        text = channel.name,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CardTextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                    Text(
                        text = if (channel.failed) {
                            stringResource(R.string.tv_onboarding_channel_failed)
                        } else {
                            "$percent%"
                        },
                        fontSize = if (channel.failed) 12.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (channel.failed) Color(0xFFB64B4B) else CardTeal,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(CardTextSecondary.copy(alpha = 0.18f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(percent / 100f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(CardTeal),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (failed) {
                TvSecondaryButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .width(220.dp)
                        .height(52.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tv_onboarding_retry),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            TvPrimaryButton(
                onClick = onSkip,
                modifier = Modifier
                    .width(220.dp)
                    .height(52.dp)
                    .focusRequester(skipFocus),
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
