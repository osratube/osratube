package com.osratube.data.local

import android.content.Context
import com.osratube.core.util.LocaleHelper

object MetadataLocaleManager {
    private const val PREFS_NAME = "metadata_prefs"
    private const val KEY_CONTENT_LANGUAGE = "content_language"
    private const val METADATA_TTL_MS = 30L * 24 * 60 * 60 * 1000

    suspend fun ensureCurrentLocale(context: Context, videoLibraryDao: VideoLibraryDao) {
        val currentLanguage = LocaleHelper.getCurrentLanguageCode()
        val prefs = context.applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )
        if (prefs.getString(KEY_CONTENT_LANGUAGE, null) == currentLanguage) return

        videoLibraryDao.clearAllVideos()
        videoLibraryDao.clearAllSyncState()
        videoLibraryDao.deleteExpiredVideoMetadata(
            System.currentTimeMillis() - METADATA_TTL_MS
        )
        prefs.edit().putString(KEY_CONTENT_LANGUAGE, currentLanguage).apply()
    }
}
