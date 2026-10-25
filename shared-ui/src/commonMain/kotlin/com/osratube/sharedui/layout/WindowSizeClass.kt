package com.osratube.sharedui.layout

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class OsraWindowSizeClass {
    Compact,
    Medium,
    Expanded
}

val LocalOsraWindowSizeClass = staticCompositionLocalOf {
    OsraWindowSizeClass.Expanded
}

@Composable
fun OsraWindowSizeProvider(content: @Composable () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sizeClass = when {
            maxWidth < 900.dp -> OsraWindowSizeClass.Compact
            maxWidth < 1280.dp -> OsraWindowSizeClass.Medium
            else -> OsraWindowSizeClass.Expanded
        }
        CompositionLocalProvider(
            LocalOsraWindowSizeClass provides sizeClass,
            content = content
        )
    }
}
