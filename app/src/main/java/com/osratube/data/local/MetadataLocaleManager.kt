package com.osratube.data.local

import com.osratube.core.storage.KeyValueStore
import com.osratube.core.util.LocaleHelper

object MetadataLocaleManager {
    private const val KEY_CONTENT_LANGUAGE = "content_language"
    private const val METADATA_TTL_MS = 30L * 24 * 60 * 60 * 1000

    suspend fun ensureCurrentLocale(store: KeyValueStore, videoLibraryDao: VideoLibraryDao) {
        val currentLanguage = LocaleHelper.getCurrentLanguageCode()
        if (store.getString(KEY_CONTENT_LANGUAGE) == currentLanguage) return

        videoLibraryDao.clearAllVideos()
        videoLibraryDao.clearAllSyncState()
        videoLibraryDao.deleteExpiredVideoMetadata(
            System.currentTimeMillis() - METADATA_TTL_MS
        )
        store.putString(KEY_CONTENT_LANGUAGE, currentLanguage)
    }
}
