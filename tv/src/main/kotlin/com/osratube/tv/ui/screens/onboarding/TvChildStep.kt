package com.osratube.tv.ui.screens.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.osratube.data.entity.ChildGender
import com.osratube.tv.R
import com.osratube.tv.ui.screens.parent.TvChildProfileContent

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
    modifier: Modifier = Modifier,
) {
    TvChildProfileContent(
        title = stringResource(R.string.onboarding_child_title),
        submitButtonLabel = stringResource(R.string.onboarding_continue),
        name = name,
        gender = gender,
        avatarToken = avatarToken,
        childPinHash = childPinHash,
        childPinSalt = childPinSalt,
        onNameChange = onNameChange,
        onGenderChange = onGenderChange,
        onAvatarTokenChange = onAvatarTokenChange,
        onChildPinChanged = onChildPinChanged,
        onSubmit = onContinue,
        isSettingPin = isSettingPin,
        onSettingPinChange = onSettingPinChange,
        modifier = modifier,
    )
}
