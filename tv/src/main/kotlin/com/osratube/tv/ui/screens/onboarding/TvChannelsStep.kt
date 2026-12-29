package com.osratube.tv.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.tv.R
import com.osratube.tv.data.TvPresetChannel
import com.osratube.tv.data.TvPresetChannels
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.bringIntoViewOnFocus
import com.osratube.tv.ui.theme.TvError
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvTealLight
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PastelBlue = Color(0xFFDCEBFB)
private val PastelLavender = Color(0xFFDED2F9)
private val PastelMint = Color(0xFFA8E6CF)
private val CardTextPrimary = Color(0xFF2B2D42)
private val CardTextSecondary = Color(0xFF4A4E69)
private val CardTeal = Color(0xFF006D77)
private val CardBorder = Color(0xFFD1D5DB)

@Composable
fun TvChannelsStep(
    selectedUrls: Set<String>,
    isSaving: Boolean,
    errorMessage: String?,
    onToggle: (String) -> Unit,
    onFinish: () -> Unit,
) {
    val presets = TvPresetChannels.list
    val listState = rememberLazyListState()
    val focusRequesters = remember { List(presets.size) { FocusRequester() } }
    var avatarUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(Unit) {
        presets.forEach { preset ->
            runCatching {
                withContext(Dispatchers.IO) {
                    NewPipeVideoExtractor.resolveChannel(preset.url)
                }
            }.onSuccess { info ->
                avatarUrls = avatarUrls + (preset.url to info.avatarUrl)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (presets.isNotEmpty()) {
            runCatching { focusRequesters.first().requestFocus() }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.onboarding_channels_title),
                style = MaterialTheme.typography.displaySmall,
                color = TvTextPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = stringResource(R.string.onboarding_channels_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = stringResource(R.string.onboarding_channels_selected, selectedUrls.size),
                style = MaterialTheme.typography.bodyMedium,
                color = TvTealLight,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(8.dp))

            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
            ) {
                itemsIndexed(presets, key = { _, preset -> preset.url }) { index, preset ->
                    PresetChannelCard(
                        preset = preset,
                        avatarUrl = avatarUrls[preset.url].orEmpty(),
                        selected = preset.url in selectedUrls,
                        enabled = !isSaving,
                        backgroundColor = when (index % 3) {
                            0 -> PastelBlue
                            1 -> PastelLavender
                            else -> PastelMint
                        },
                        onClick = { onToggle(preset.url) },
                        modifier = Modifier
                            .width(196.dp)
                            .height(190.dp)
                            .focusRequester(focusRequesters[index])
                            .bringIntoViewOnFocus(),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                val activeIndex = listState.firstVisibleItemIndex.coerceIn(0, presets.lastIndex)
                presets.indices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(if (activeIndex == index) 20.dp else 8.dp)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (activeIndex == index) TvTealLight else Color(0xFF2E4660)
                            )
                    )
                }
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvError,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(8.dp))

            TvPrimaryButton(
                onClick = onFinish,
                enabled = !isSaving,
                modifier = Modifier
                    .width(300.dp)
                    .height(52.dp)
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
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PresetChannelCard(
    preset: TvPresetChannel,
    avatarUrl: String,
    selected: Boolean,
    enabled: Boolean,
    backgroundColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = SelectableSurfaceDefaults.shape(shape = RoundedCornerShape(20.dp)),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = backgroundColor,
            contentColor = CardTextPrimary,
            focusedContainerColor = backgroundColor,
            focusedContentColor = CardTextPrimary,
            pressedContainerColor = backgroundColor,
            pressedContentColor = CardTextPrimary,
            selectedContainerColor = backgroundColor,
            selectedContentColor = CardTextPrimary,
            focusedSelectedContainerColor = backgroundColor,
            focusedSelectedContentColor = CardTextPrimary,
        ),
        border = SelectableSurfaceDefaults.border(
            focusedBorder = TvFocus.ringBorder(RoundedCornerShape(20.dp)),
            focusedSelectedBorder = TvFocus.ringBorder(RoundedCornerShape(20.dp)),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp)
                .padding(top = 10.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = preset.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = preset.name.firstOrNull()?.toString().orEmpty(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = CardTeal,
                    )
                }
            }

            Spacer(Modifier.height(5.dp))

            Text(
                text = preset.name,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = CardTextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = stringResource(preset.descriptionRes),
                fontSize = 10.sp,
                color = CardTextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (selected) Color.Transparent else CardTeal)
                    .then(
                        if (selected) {
                            Modifier.border(1.5.dp, CardBorder, RoundedCornerShape(15.dp))
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (selected) {
                        "✓ ${stringResource(R.string.channel_approved)}"
                    } else {
                        stringResource(R.string.btn_approve_channel)
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) CardTextSecondary else Color.White,
                )
            }
        }
    }
}
