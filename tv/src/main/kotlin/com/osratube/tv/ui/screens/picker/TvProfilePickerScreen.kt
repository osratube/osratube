package com.osratube.tv.ui.screens.picker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import com.osratube.data.security.ProfilePinManager
import com.osratube.tv.R
import com.osratube.tv.data.TvAvatarPreset
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.ui.components.TvAvatar
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.TvScreenFrame
import com.osratube.tv.ui.screens.pin.TvPinMode
import com.osratube.tv.ui.screens.pin.TvUnifiedPinScreen
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvBlue
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTealLight
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvProfilePickerScreen(
    profiles: List<ChildProfile>,
    profilePinManager: ProfilePinManager,
    onProfileSelected: (ChildProfile) -> Unit,
    onOpenParent: () -> Unit,
) {
    var profileToUnlockId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFocusProfileId by remember { mutableStateOf<String?>(null) }
    val parentFocusRequester = remember { FocusRequester() }
    val profileFocusRequesters = remember(profiles.map { it.id }) {
        profiles.associate { it.id to FocusRequester() }
    }

    val profileToUnlock = profiles.firstOrNull { it.id == profileToUnlockId }

    LaunchedEffect(profiles.map { it.id }) {
        withFrameNanos { }
        runCatching {
            if (profiles.isNotEmpty()) {
                profileFocusRequesters[profiles.first().id]?.requestFocus()
            } else {
                parentFocusRequester.requestFocus()
            }
        }
    }

    LaunchedEffect(pendingFocusProfileId, profiles.map { it.id }) {
        val id = pendingFocusProfileId ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { profileFocusRequesters[id]?.requestFocus() }
        pendingFocusProfileId = null
    }

    if (profileToUnlock != null) {
        TvUnifiedPinScreen(
            mode = TvPinMode.Verify,
            title = profileToUnlock.name,
            subtitle = stringResource(R.string.child_pin_gate_subtitle),
            onCancel = {
                profileToUnlockId = null
                pendingFocusProfileId = profileToUnlock.id
            },
            verifyPin = { pin -> profilePinManager.verify(profileToUnlock, pin) },
            isLockedOut = { profilePinManager.isLockedOut(profileToUnlock.id) },
            onComplete = {
                profileToUnlockId = null
                onProfileSelected(profileToUnlock)
            },
        )
        return
    }

    TvScreenFrame {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.picker_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = TvTextPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.picker_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvTextSecondary,
                        )
                    }

                    TvSecondaryButton(
                        onClick = onOpenParent,
                        modifier = Modifier
                            .height(52.dp)
                            .focusRequester(parentFocusRequester),
                    ) {
                        Text(stringResource(R.string.picker_parents))
                    }
                }

                Spacer(Modifier.height(20.dp))

                if (profiles.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_no_profiles),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextSecondary,
                    )
                } else {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                    ) {
                        items(profiles, key = { it.id }) { profile ->
                            ProfileCard(
                                profile = profile,
                                onClick = {
                                    if (profile.passwordEnabled) {
                                        profileToUnlockId = profile.id
                                    } else {
                                        onProfileSelected(profile)
                                    }
                                },
                                modifier = Modifier.focusRequester(
                                    profileFocusRequesters[profile.id] ?: FocusRequester(),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(
    profile: ChildProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val avatarPreset: TvAvatarPreset? = TvAvatarPresets.fromToken(profile.avatarPath)
    val fallbackBackground = when (profile.gender) {
        ChildGender.BOY -> TvBlue
        ChildGender.GIRL -> TvTealLight
    }

    val cardShape = RoundedCornerShape(16.dp)

    Card(
        onClick = onClick,
        modifier = modifier
            .width(240.dp)
            .height(290.dp),
        shape = CardDefaults.shape(shape = cardShape),
        scale = CardDefaults.scale(focusedScale = TvFocus.ContentCardScale),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, TvBorder), shape = cardShape),
            focusedBorder = TvFocus.ringBorder(cardShape),
            pressedBorder = TvFocus.ringBorder(cardShape),
        ),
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
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            TvAvatar(
                preset = avatarPreset,
                fallbackText = profile.name,
                modifier = Modifier.size(96.dp),
                fallbackBackground = fallbackBackground,
                fallbackContentColor = TvBackground,
            )

            Text(
                text = profile.name,
                style = MaterialTheme.typography.titleLarge,
                color = TvTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (profile.passwordEnabled) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(TvSurfaceFocused)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.picker_profile_pin),
                        style = MaterialTheme.typography.labelLarge,
                        color = TvTealLight,
                    )
                }
            } else {
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
