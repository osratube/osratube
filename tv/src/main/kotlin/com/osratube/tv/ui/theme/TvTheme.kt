package com.osratube.tv.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

private val BaseTypography = Typography()
private val TvTypography = Typography(
    displaySmall = BaseTypography.displaySmall.copy(
        fontSize = 40.sp,
        lineHeight = 48.sp,
    ),
    headlineMedium = BaseTypography.headlineMedium.copy(
        fontSize = 32.sp,
        lineHeight = 40.sp,
    ),
    titleLarge = BaseTypography.titleLarge.copy(
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    bodyLarge = BaseTypography.bodyLarge.copy(
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    labelLarge = BaseTypography.labelLarge.copy(
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
)

private val TvShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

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
    border = TvFocusCoral,
    borderVariant = TvTextSecondary,
    error = TvError,
    onError = TvBackground,
)

@Composable
fun OsraTubeTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TvColorScheme,
        shapes = TvShapes,
        typography = TvTypography,
        content = content,
    )
}
