package com.osratube.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase

class TvApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        com.osratube.extractor.NewPipeInitializer.initialize(
            com.osratube.tv.core.TvLocaleManager.currentLanguage(this)
        )
        com.osratube.tv.worker.ChannelIndexScheduler.ensureIndexingScheduled(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
