package com.osratube.data.repository

import android.content.Context
import com.osratube.data.entity.VideoMetadata
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.VideoLibraryDao
import com.osratube.data.local.getDatabase
import com.osratube.extractor.AppDownloader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class VideoMetadataRepository private constructor(
    private val videoLibraryDao: VideoLibraryDao,
    private val client: OkHttpClient,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private data class CachedTitle(val title: String, val fetchedAt: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val semaphore = Semaphore(REQUEST_CONCURRENCY)
    private val memoryCache = ConcurrentHashMap<String, CachedTitle>()
    private val failedAt = ConcurrentHashMap<String, Long>()
    private val inFlight = ConcurrentHashMap<String, Deferred<String?>>()

    suspend fun getOriginalTitle(videoId: String, fallback: String): String {
        val id = videoId.trim()
        if (id.isBlank()) return fallback

        val now = clock()
        val memory = memoryCache[id]
        if (memory != null && now - memory.fetchedAt < CACHE_TTL_MS) {
            return memory.title
        }

        val cached = try {
            videoLibraryDao.getVideoMetadata(id)
        } catch (_: Exception) {
            null
        }
        if (cached != null && now - cached.fetchedAt < CACHE_TTL_MS) {
            memoryCache[id] = CachedTitle(cached.title, cached.fetchedAt)
            return cached.title
        }

        val staleTitle = memory?.title ?: cached?.title
        val lastFailure = failedAt[id]
        if (lastFailure != null && now - lastFailure < FAILURE_TTL_MS) {
            return staleTitle ?: fallback
        }

        val pending = inFlight.getOrPut(id) {
            scope.async {
                try {
                    fetchTitle(id)
                } finally {
                    inFlight.remove(id)
                }
            }
        }

        return try {
            pending.await() ?: staleTitle ?: fallback
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            staleTitle ?: fallback
        }
    }

    private suspend fun fetchTitle(videoId: String): String? {
        return try {
            semaphore.withPermit {
                val url = OEMBED_ENDPOINT.toHttpUrl().newBuilder()
                    .addQueryParameter("url", "https://www.youtube.com/watch?v=$videoId")
                    .addQueryParameter("format", "json")
                    .build()
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", AppDownloader.USER_AGENT)
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        failedAt[videoId] = clock()
                        return@withPermit null
                    }

                    val body = response.body?.string()
                    if (body.isNullOrBlank()) {
                        failedAt[videoId] = clock()
                        return@withPermit null
                    }

                    val title = JSONObject(body).optString("title").trim()
                    if (title.isBlank()) {
                        failedAt[videoId] = clock()
                        return@withPermit null
                    }

                    val fetchedAt = clock()
                    memoryCache[videoId] = CachedTitle(title, fetchedAt)
                    failedAt.remove(videoId)
                    try {
                        videoLibraryDao.upsertVideoMetadata(
                            VideoMetadata(
                                videoId = videoId,
                                title = title,
                                fetchedAt = fetchedAt
                            )
                        )
                    } catch (_: Exception) {
                        // The in-memory value is still useful for this session.
                    }
                    title
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failedAt[videoId] = clock()
            null
        }
    }

    companion object {
        private const val OEMBED_ENDPOINT = "https://www.youtube.com/oembed"
        private const val REQUEST_CONCURRENCY = 4
        private const val CACHE_TTL_MS = 30L * 24 * 60 * 60 * 1000
        private const val FAILURE_TTL_MS = 10L * 60 * 1000

        @Volatile
        private var instance: VideoMetadataRepository? = null

        fun get(context: Context): VideoMetadataRepository {
            return instance ?: synchronized(this) {
                instance ?: VideoMetadataRepository(
                    videoLibraryDao = AppDatabase.getDatabase(context).videoLibraryDao(),
                    client = OkHttpClient.Builder()
                        .connectTimeout(10, TimeUnit.SECONDS)
                        .readTimeout(10, TimeUnit.SECONDS)
                        .build()
                ).also { instance = it }
            }
        }
    }
}
