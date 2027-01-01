package com.osratube.tv.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedButtonDefaults
import com.osratube.tv.ui.theme.TvFocus
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTealDeep
import com.osratube.tv.ui.theme.TvTextPrimary

import androidx.tv.material3.ButtonScale

private val TvButtonMinHeight = 46.dp

@Composable
fun TvPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scale: ButtonScale = ButtonDefaults.scale(focusedScale = 1.0f),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = TvButtonMinHeight),
        enabled = enabled,
        scale = scale,
        colors = ButtonDefaults.colors(
            containerColor = TvTealDeep,
            contentColor = TvTextPrimary,
            focusedContainerColor = TvSurfaceRaised,
            focusedContentColor = TvTextPrimary,
            pressedContainerColor = TvSurfaceFocused,
            pressedContentColor = TvTextPrimary,
        ),
        border = ButtonDefaults.border(
            focusedBorder = TvFocus.ringBorder(CircleShape),
            pressedBorder = TvFocus.ringBorder(CircleShape),
        ),
        content = content,
    )
}

@Composable
fun TvSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scale: ButtonScale = OutlinedButtonDefaults.scale(focusedScale = 1.0f),
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = TvButtonMinHeight),
        enabled = enabled,
        scale = scale,
        colors = OutlinedButtonDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = TvTextPrimary,
            focusedContainerColor = TvSurfaceRaised,
            focusedContentColor = TvTextPrimary,
            pressedContainerColor = TvSurfaceFocused,
            pressedContentColor = TvTextPrimary,
        ),
        border = OutlinedButtonDefaults.border(
            focusedBorder = TvFocus.ringBorder(CircleShape),
            pressedBorder = TvFocus.ringBorder(CircleShape),
        ),
        content = content,
    )
}
