package com.osratube.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.osratube.R

private val baseTypography = Typography()

private val arabicFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
)

private val latinFontFamily = FontFamily(
    Font(R.font.google_sans_flex_regular, FontWeight.Normal),
    Font(R.font.google_sans_flex_bold, FontWeight.Bold),
)

fun osraTypography(languageCode: String): Typography {
    val fontFamily = if (languageCode == "ar") arabicFontFamily else latinFontFamily
    val lineHeight = if (languageCode == "ar") 1.30.em else 1.22.em
    val base = baseTypography
    return Typography(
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
        labelSmall = base.labelSmall.withTypographyMetrics(fontFamily, lineHeight)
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
