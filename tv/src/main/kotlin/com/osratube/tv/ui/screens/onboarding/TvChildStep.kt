package com.osratube.tv.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.osratube.data.entity.ChildGender
import com.osratube.data.security.ProfilePinHasher
import com.osratube.tv.R
import com.osratube.tv.data.TvAvatarPreset
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.ui.components.TvAvatar
import androidx.compose.runtime.withFrameNanos
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.bringIntoViewOnFocus
import com.osratube.tv.ui.screens.pin.TvPinMode
import com.osratube.tv.ui.screens.pin.TvUnifiedPinContent
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTealDeep
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvChildStep(
    name: String,
    gender: ChildGender,
    avatarToken: String,
    childPinHash: String?,
    childPinSalt: String?,
    onNameChange: (String) -> Unit,
    onGenderChange: (ChildGender) -> Unit,
    onAvatarTokenChange: (String) -> Unit,
    onChildPinChanged: (String?, String?) -> Unit,
    onContinue: () -> Unit,
    isSettingPin: Boolean = false,
    onSettingPinChange: (Boolean) -> Unit = {},
) {
    val nameFocusRequester = remember { FocusRequester() }
    val boyGenderFocusRequester = remember { FocusRequester() }
    val pinButtonFocusRequester = remember { FocusRequester() }

    var restorePinFocus by remember { mutableStateOf(false) }

    val selectedAvatar = TvAvatarPresets.fromToken(avatarToken) ?: TvAvatarPresets.default
    val childPinEnabled = !childPinHash.isNullOrBlank() && !childPinSalt.isNullOrBlank()

    LaunchedEffect(Unit) {
        if (!isSettingPin) {
            nameFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(restorePinFocus) {
        if (restorePinFocus) {
            withFrameNanos { }
            runCatching { pinButtonFocusRequester.requestFocus() }
            restorePinFocus = false
        }
    }

    if (isSettingPin) {
        BackHandler {
            onSettingPinChange(false)
            restorePinFocus = true
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            TvUnifiedPinContent(
                mode = TvPinMode.Setup,
                title = stringResource(R.string.child_pin_title),
                subtitle = stringResource(R.string.child_pin_subtitle),
                rejectDefault = false,
                onComplete = { pin ->
                    val salt = ProfilePinHasher.generateSalt()
                    val hash = ProfilePinHasher.hash(pin, salt)
                    onChildPinChanged(hash, salt)
                    onSettingPinChange(false)
                    restorePinFocus = true
                },
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 864.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.width(190.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_child_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = TvTextPrimary,
                    )

                    Spacer(Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .border(TvFocus.RingWidth, TvFocusCoral, CircleShape),
                    ) {
                        TvAvatar(
                            preset = selectedAvatar,
                            fallbackText = name,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = name.ifBlank { stringResource(R.string.child_name_hint) },
                        style = MaterialTheme.typography.titleLarge,
                        color = if (name.isBlank()) TvTextSecondary else TvTextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.child_name_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextPrimary,
                    )

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 24) onNameChange(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocusRequester)
                            .bringIntoViewOnFocus(),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.child_name_hint),
                                style = MaterialTheme.typography.titleLarge,
                                color = TvTextSecondary,
                            )
                        },
                        textStyle = MaterialTheme.typography.titleLarge.copy(color = TvTextPrimary),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                boyGenderFocusRequester.requestFocus()
                            },
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TvTextPrimary,
                            unfocusedTextColor = TvTextPrimary,
                            focusedContainerColor = TvSurfaceRaised,
                            unfocusedContainerColor = TvSurfaceRaised,
                            focusedBorderColor = TvFocusCoral,
                            unfocusedBorderColor = TvTextSecondary,
                            cursorColor = TvFocusCoral,
                        ),
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.child_gender_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextPrimary,
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ChildGenderOption(
                            label = stringResource(R.string.child_boy),
                            selected = gender == ChildGender.BOY,
                            onClick = { onGenderChange(ChildGender.BOY) },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(boyGenderFocusRequester)
                                .bringIntoViewOnFocus(),
                        )
                        ChildGenderOption(
                            label = stringResource(R.string.child_girl),
                            selected = gender == ChildGender.GIRL,
                            onClick = { onGenderChange(ChildGender.GIRL) },
                            modifier = Modifier
                                .weight(1f)
                                .bringIntoViewOnFocus(),
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.child_pin_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextPrimary,
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = stringResource(R.string.child_pin_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvTextSecondary,
                    )

                    Spacer(Modifier.height(8.dp))

                    TvSecondaryButton(
                        onClick = { onSettingPinChange(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .focusRequester(pinButtonFocusRequester)
                            .bringIntoViewOnFocus(),
                    ) {
                        Text(
                            text = stringResource(
                                if (childPinEnabled) {
                                    R.string.child_pin_change
                                } else {
                                    R.string.child_pin_set
                                },
                            ),
                        )
                    }

                    if (childPinEnabled) {
                        Spacer(Modifier.height(8.dp))
                        TvSecondaryButton(
                            onClick = { onChildPinChanged(null, null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .bringIntoViewOnFocus(),
                        ) {
                            Text(stringResource(R.string.child_pin_remove))
                        }
                    }

                    if (childPinEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.child_pin_enabled),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvFocusCoral,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    TvPrimaryButton(
                        onClick = onContinue,
                        enabled = name.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .bringIntoViewOnFocus(),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_continue),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }

                Column(
                    modifier = Modifier.width(300.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.child_avatar_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvAvatarPresets.list.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { preset ->
                                    AvatarChoice(
                                        preset = preset,
                                        selected = preset.id == selectedAvatar.id,
                                        onClick = { onAvatarTokenChange(preset.token) },
                                        modifier = Modifier.bringIntoViewOnFocus(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildGenderOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.height(64.dp),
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
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

@Composable
private fun AvatarChoice(
    preset: TvAvatarPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) TvFocus.Scale else 1f,
        animationSpec = tween(durationMillis = TvFocus.AnimationMillis),
        label = "avatarScale",
    )

    Box(
        modifier = modifier
            .size(60.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .border(
                width = when {
                    focused -> TvFocus.RingWidth
                    selected -> 2.dp
                    else -> 0.dp
                },
                color = if (focused || selected) TvFocusCoral else Color.Transparent,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        TvAvatar(
            preset = preset,
            fallbackText = preset.label,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
