package com.osratube.tv.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import com.osratube.tv.R
import java.util.Locale

private val TvShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val TvColorScheme = darkColorScheme(
    primary = TvPrimary,
    onPrimary = TvBackground,
    primaryContainer = TvSurfaceRaised,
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
    border = TvBorder,
    borderVariant = TvBorder,
    error = TvError,
    onError = TvBackground,
)

private fun buildTypography(): Typography {
    val base = Typography()
    val fontFamily = if (Locale.getDefault().language == "ar") {
        FontFamily(
            Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
            Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
        )
    } else {
        FontFamily(
            Font(R.font.google_sans_flex_regular, FontWeight.Normal),
            Font(R.font.google_sans_flex_bold, FontWeight.Bold),
        )
    }
    val lineHeight = if (Locale.getDefault().language == "ar") 1.30.em else 1.22.em
    val fonted = Typography(
        displayLarge = base.displayLarge.withTypographyMetrics(fontFamily, lineHeight),
        displayMedium = base.displayMedium.withTypographyMetrics(fontFamily, lineHeight),
        displaySmall = base.displaySmall.withTypographyMetrics(fontFamily, lineHeight),
        headlineLarge = base.headlineLarge.withTypographyMetrics(fontFamily, lineHeight),
        headlineMedium = base.headlineMedium.withTypographyMetrics(fontFamily, lineHeight),
        headlineSmall = base.headlineSmall.withTypographyMetrics(fontFamily, lineHeight),
        titleLarge = base.titleLarge.withTypographyMetrics(fontFamily, lineHeight),
        titleMedium = base.titleMedium.withTypographyMetrics(fontFamily, lineHeight),
        titleSmall = base.titleSmall.withTypographyMetrics(fontFamily, lineHeight),
        bodyLarge = base.bodyLarge.withTypographyMetrics(fontFamily, lineHeight),
        bodyMedium = base.bodyMedium.withTypographyMetrics(fontFamily, lineHeight),
        bodySmall = base.bodySmall.withTypographyMetrics(fontFamily, lineHeight),
        labelLarge = base.labelLarge.withTypographyMetrics(fontFamily, lineHeight),
        labelMedium = base.labelMedium.withTypographyMetrics(fontFamily, lineHeight),
        labelSmall = base.labelSmall.withTypographyMetrics(fontFamily, lineHeight),
    )
    return fonted.copy(
        displayMedium = fonted.displayMedium.copy(fontSize = 45.sp),
        displaySmall = fonted.displaySmall.copy(fontSize = 40.sp),
        headlineMedium = fonted.headlineMedium.copy(fontSize = 32.sp),
        titleLarge = fonted.titleLarge.copy(fontSize = 22.sp),
        bodyLarge = fonted.bodyLarge.copy(fontSize = 20.sp),
        labelLarge = fonted.labelLarge.copy(fontSize = 22.sp),
    )
}

private fun TextStyle.withTypographyMetrics(
    fontFamily: FontFamily,
    lineHeight: TextUnit,
): TextStyle {
    return copy(
        fontFamily = fontFamily,
        lineHeight = lineHeight,
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
            mode = LineHeightStyle.Mode.Fixed,
        ),
    )
}

@Composable
fun OsraTubeTvTheme(content: @Composable () -> Unit) {
    val typography = remember { buildTypography() }
    MaterialTheme(
        colorScheme = TvColorScheme,
        shapes = TvShapes,
        typography = typography,
        content = content,
    )
}
