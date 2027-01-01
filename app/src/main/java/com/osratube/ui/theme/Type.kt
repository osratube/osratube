package com.osratube.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private val baseTypography = Typography()

// Set of Material typography styles to start with
val Typography = Typography(
    displayLarge = baseTypography.displayLarge.withCompactLineHeight(74.sp),
    displayMedium = baseTypography.displayMedium.withCompactLineHeight(58.sp),
    displaySmall = baseTypography.displaySmall.withCompactLineHeight(48.sp),
    headlineLarge = baseTypography.headlineLarge.withCompactLineHeight(42.sp),
    headlineMedium = baseTypography.headlineMedium.withCompactLineHeight(36.sp),
    headlineSmall = baseTypography.headlineSmall.withCompactLineHeight(32.sp),
    titleLarge = baseTypography.titleLarge.withCompactLineHeight(30.sp),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)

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
