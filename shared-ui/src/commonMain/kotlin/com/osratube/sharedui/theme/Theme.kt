package com.osratube.sharedui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

enum class AppLanguage(
    val tag: String,
    val isRtl: Boolean
) {
    Arabic(tag = "ar", isRtl = true),
    English(tag = "en", isRtl = false)
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.Arabic }

private val OsraColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TextWhite,
    primaryContainer = TealLight,
    onPrimaryContainer = TealPrimary,
    secondary = BlueButton,
    background = BgCream,
    surface = BgWhite,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    error = ErrorRed,
    onError = TextWhite
)

@Composable
fun OsraDesktopTheme(
    language: AppLanguage = AppLanguage.Arabic,
    content: @Composable () -> Unit
) {
    val direction = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalLayoutDirection provides direction
    ) {
        val typography = osraTypography(language)
        MaterialTheme(
            colorScheme = OsraColorScheme,
            typography = typography,
        ) {
            ProvideTextStyle(typography.bodyLarge) {
                content()
            }
        }
    }
}
