package com.osratube.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.osratube.sharedui.gallery.DesignGallery
import com.osratube.sharedui.theme.AppLanguage
import com.osratube.sharedui.theme.OsraDesktopTheme
import java.util.Locale as JavaLocale

fun main() {
    JavaLocale.setDefault(JavaLocale.forLanguageTag(AppLanguage.Arabic.tag))

    application {
        val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
        Window(
            onCloseRequest = ::exitApplication,
            title = "OsraTube | أسرتيوب",
            state = windowState
        ) {
            var language by remember { mutableStateOf(AppLanguage.Arabic) }
            var selectedIndex by remember { mutableIntStateOf(0) }

            OsraDesktopTheme(language = language) {
                DesignGallery(
                    selectedIndex = selectedIndex,
                    onSelect = { selectedIndex = it },
                    language = language,
                    onLanguageChange = { nextLanguage ->
                        JavaLocale.setDefault(
                            JavaLocale.forLanguageTag(nextLanguage.tag)
                        )
                        language = nextLanguage
                    }
                )
            }
        }
    }
}
