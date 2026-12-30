package com.osratube.ui.screens.onboarding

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.ui.theme.BorderNeutral
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.PastelBlue
import com.osratube.ui.theme.PastelLavender
import com.osratube.ui.theme.PastelMint
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary
import com.osratube.ui.theme.TextWhite

data class OnboardingPreparingChannelUi(
    val name: String,
    val percent: Int,
    val failed: Boolean = false
)

@Composable
fun OnboardingPreparingScreen(
    channels: List<OnboardingPreparingChannelUi>,
    overallPercent: Int,
    failed: Boolean,
    onSkip: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!failed) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                color = TealPrimary,
                strokeWidth = 4.dp
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        Text(
            text = stringResource(
                if (failed) {
                    R.string.onboarding_preparing_failed_title
                } else {
                    R.string.onboarding_preparing_title
                }
            ),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (failed) {
                    R.string.onboarding_preparing_failed_subtitle
                } else {
                    R.string.onboarding_preparing_subtitle
                }
            ),
            fontSize = 14.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(BorderNeutral)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(overallPercent.coerceIn(0, 100) / 100f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(TealPrimary)
                )
            }
            Text(
                text = "$overallPercent%",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            channels.forEachIndexed { index, channel ->
                val cardColor = when (index % 3) {
                    0 -> PastelBlue
                    1 -> PastelLavender
                    else -> PastelMint
                }
                val percent = channel.percent.coerceIn(0, 100)
                Column(
                    modifier = Modifier
                        .width(112.dp)
                        .height(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardColor)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(TextWhite),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = channel.name.firstOrNull()?.toString().orEmpty(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TealPrimary
                        )
                    }
                    Text(
                        text = channel.name,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (channel.failed) {
                            stringResource(R.string.onboarding_preparing_channel_failed)
                        } else {
                            "$percent%"
                        },
                        fontSize = if (channel.failed) 12.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (channel.failed) ErrorRed else TealPrimary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(TextSecondary.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(percent / 100f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(TealPrimary)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (failed) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_preparing_retry),
                        color = TealPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Button(
                onClick = onSkip,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
            ) {
                Text(
                    text = stringResource(R.string.onboarding_preparing_skip),
                    color = TextWhite,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
