package com.osratube.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Composable
fun Modifier.openRailOnStartKey(
    enabled: Boolean,
    onOpenRail: () -> Unit,
): Modifier {
    val startKey = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
        Key.DirectionRight
    } else {
        Key.DirectionLeft
    }
    return onPreviewKeyEvent { event ->
        if (enabled && event.type == KeyEventType.KeyDown && event.key == startKey) {
            onOpenRail()
            true
        } else {
            false
        }
    }
}
