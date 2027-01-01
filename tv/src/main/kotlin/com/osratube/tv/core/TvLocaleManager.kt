package com.osratube.tv.core

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

class TvLocaleManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun currentCode(): String = currentLanguage(appContext)

    fun setLanguage(code: String) {
        if (!isSupported(code)) return
        prefs.edit().putString(KEY_LANGUAGE, code).apply()
        Locale.setDefault(Locale.forLanguageTag(code))
    }

    companion object {
        const val PREFS_NAME = "osratube_tv_settings"
        private const val KEY_LANGUAGE = "language"
        private const val DEFAULT_LANGUAGE = "en"

        data class TvLanguage(
            val code: String,
            val displayName: String,
        )

        val languages = listOf(
            TvLanguage("ar", "العربية"),
            TvLanguage("en", "English"),
            TvLanguage("es", "Español"),
            TvLanguage("id", "Bahasa Indonesia"),
            TvLanguage("de", "Deutsch"),
            TvLanguage("fr", "Français"),
        )

        fun isSupported(code: String?): Boolean =
            code != null && languages.any { it.code == code }

        fun storedLanguage(context: Context): String? {
            val code = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, null)
            return code?.takeIf { isSupported(it) }
        }

        fun currentLanguage(context: Context): String {
            storedLanguage(context)?.let { return it }

            val systemLanguage = context.resources.configuration.locales.get(0)?.language
                ?: Locale.getDefault().language
            return systemLanguage.takeIf { isSupported(it) } ?: DEFAULT_LANGUAGE
        }

        fun wrap(context: Context, code: String): Context {
            if (!isSupported(code)) return context

            val locale = Locale.forLanguageTag(code)
            Locale.setDefault(locale)

            val configuration = Configuration(context.resources.configuration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
            return context.createConfigurationContext(configuration)
        }
    }
}
