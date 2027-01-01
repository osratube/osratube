package com.osratube.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.osratube.core.util.LocaleHelper

private val LightColorScheme = lightColorScheme(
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
fun OsraTubeTheme(content: @Composable () -> Unit) {
    val languageCode = LocaleHelper.getCurrentLanguageCode()
    val typography = remember(languageCode) { osraTypography(languageCode) }
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = typography,
    ) {
        ProvideTextStyle(typography.bodyLarge) {
            content()
        }
    }
}
