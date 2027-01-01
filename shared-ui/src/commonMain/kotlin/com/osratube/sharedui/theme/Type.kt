package com.osratube.sharedui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.osratube.sharedui.resources.GoogleSansFlex_Bold
import com.osratube.sharedui.resources.GoogleSansFlex_Regular
import com.osratube.sharedui.resources.IBMPlexSansArabic_Bold
import com.osratube.sharedui.resources.IBMPlexSansArabic_Regular
import com.osratube.sharedui.resources.Res
import org.jetbrains.compose.resources.Font

@Composable
fun osraTypography(language: AppLanguage): Typography {
    val fontFamily = if (language == AppLanguage.Arabic) {
        FontFamily(
            Font(Res.font.IBMPlexSansArabic_Regular, FontWeight.Normal),
            Font(Res.font.IBMPlexSansArabic_Bold, FontWeight.Bold)
        )
    } else {
        FontFamily(
            Font(Res.font.GoogleSansFlex_Regular, FontWeight.Normal),
            Font(Res.font.GoogleSansFlex_Bold, FontWeight.Bold)
        )
    }
    val base = Typography()
    val lineHeight = if (language == AppLanguage.Arabic) 1.30.em else 1.22.em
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
