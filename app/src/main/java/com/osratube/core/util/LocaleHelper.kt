package com.osratube.core.util

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object LocaleHelper {
    private const val DEFAULT_LANGUAGE = "en"

    data class SupportedLanguage(
        val code: String,
        val displayName: String
    )

    val SUPPORTED_LANGUAGES = listOf(
        SupportedLanguage("ar", "العربية"),
        SupportedLanguage("en", "English"),
        SupportedLanguage("es", "Español"),
        SupportedLanguage("id", "Bahasa Indonesia"),
        SupportedLanguage("de", "Deutsch"),
        SupportedLanguage("fr", "Français")
    )

    fun isSupported(code: String?): Boolean =
        code != null && SUPPORTED_LANGUAGES.any { it.code == code }

    fun getCurrentLanguageCode(): String {
        val tag = AppCompatDelegate.getApplicationLocales().get(0)?.language
        if (isSupported(tag)) return tag!!

        val systemLang = Locale.getDefault().language
        return if (isSupported(systemLang)) systemLang else DEFAULT_LANGUAGE
    }

    fun getCurrentLanguageDisplayName(): String {
        val code = getCurrentLanguageCode()
        return SUPPORTED_LANGUAGES.find { it.code == code }?.displayName
            ?: SUPPORTED_LANGUAGES.first { it.code == DEFAULT_LANGUAGE }.displayName
    }

    fun setLocale(languageCode: String) {
        val locales = LocaleListCompat.forLanguageTags(languageCode)
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
