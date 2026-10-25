package com.osratube.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val TvColorScheme = darkColorScheme(
    primary = TvTealLight,
    onPrimary = TvBackground,
    primaryContainer = TvTealDeep,
    onPrimaryContainer = TvTextPrimary,
    secondary = TvBlue,
    onSecondary = TvBackground,
    secondaryContainer = TvSurfaceRaised,
    onSecondaryContainer = TvTextPrimary,
    background = TvBackground,
    onBackground = TvTextPrimary,
    surface = TvSurface,
    onSurface = TvTextPrimary,
    surfaceVariant = TvSurfaceRaised,
    onSurfaceVariant = TvTextSecondary,
    error = TvError,
    onError = TvBackground,
)

@Composable
fun OsraTubeTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TvColorScheme,
        content = content,
    )
}
