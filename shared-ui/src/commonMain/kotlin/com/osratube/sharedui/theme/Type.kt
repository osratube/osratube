package com.osratube.sharedui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.osratube.sharedui.resources.NotoNaskhArabic_Bold
import com.osratube.sharedui.resources.NotoNaskhArabic_Regular
import com.osratube.sharedui.resources.Res
import org.jetbrains.compose.resources.Font

@Composable
fun osraTypography(language: AppLanguage): Typography {
    val naskh = if (language == AppLanguage.Arabic) {
        FontFamily(
            Font(Res.font.NotoNaskhArabic_Regular, FontWeight.Normal),
            Font(Res.font.NotoNaskhArabic_Bold, FontWeight.Bold)
        )
    } else {
        FontFamily.Default
    }
    val base = Typography()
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
        labelSmall = base.labelSmall.copy(fontFamily = naskh)
    )
    if (language != AppLanguage.Arabic) return fonted
    return fonted.copy(
        displayLarge = fonted.displayLarge.withCompactLineHeight(74.sp),
        displayMedium = fonted.displayMedium.withCompactLineHeight(58.sp),
        displaySmall = fonted.displaySmall.withCompactLineHeight(48.sp),
        headlineLarge = fonted.headlineLarge.withCompactLineHeight(42.sp),
        headlineMedium = fonted.headlineMedium.withCompactLineHeight(36.sp),
        headlineSmall = fonted.headlineSmall.withCompactLineHeight(32.sp),
        titleLarge = fonted.titleLarge.withCompactLineHeight(30.sp),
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
