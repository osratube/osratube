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
    val naskh = if (Locale.getDefault().language == "ar") {
        FontFamily(
            Font(R.font.noto_naskh_arabic_regular, FontWeight.Normal),
            Font(R.font.noto_naskh_arabic_bold, FontWeight.Bold),
        )
    } else {
        FontFamily.Default
    }
    val fonted = Typography(
        displayLarge = base.displayLarge.copy(fontFamily = naskh),
        displayMedium = base.displayMedium.copy(fontFamily = naskh),
        displaySmall = base.displaySmall.copy(fontFamily = naskh),
        headlineLarge = base.headlineLarge.copy(fontFamily = naskh),
        headlineMedium = base.headlineMedium.copy(fontFamily = naskh),
        headlineSmall = base.headlineSmall.copy(fontFamily = naskh),
        titleLarge = base.titleLarge.copy(fontFamily = naskh),
        titleMedium = base.titleMedium.copy(fontFamily = naskh),
        titleSmall = base.titleSmall.copy(fontFamily = naskh),
        bodyLarge = base.bodyLarge.copy(fontFamily = naskh),
        bodyMedium = base.bodyMedium.copy(fontFamily = naskh),
        bodySmall = base.bodySmall.copy(fontFamily = naskh),
        labelLarge = base.labelLarge.copy(fontFamily = naskh),
        labelMedium = base.labelMedium.copy(fontFamily = naskh),
        labelSmall = base.labelSmall.copy(fontFamily = naskh),
    )
    return fonted.copy(
        displayMedium = fonted.displayMedium
            .copy(fontSize = 45.sp)
            .withCompactLineHeight(58.sp),
        displaySmall = fonted.displaySmall
            .copy(fontSize = 40.sp)
            .withCompactLineHeight(52.sp),
        headlineMedium = fonted.headlineMedium
            .copy(fontSize = 32.sp)
            .withCompactLineHeight(42.sp),
        titleLarge = fonted.titleLarge
            .copy(fontSize = 22.sp)
            .withCompactLineHeight(30.sp),
        bodyLarge = fonted.bodyLarge
            .copy(fontSize = 20.sp)
            .withCompactLineHeight(28.sp),
        labelLarge = fonted.labelLarge
            .copy(fontSize = 22.sp)
            .withCompactLineHeight(30.sp),
    )
}

private fun TextStyle.withCompactLineHeight(lineHeight: TextUnit): TextStyle {
    return copy(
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
