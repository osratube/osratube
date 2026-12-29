package com.osratube.tv.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.osratube.core.update.AppReleaseInfo
import com.osratube.core.update.AppUpdateStatus
import com.osratube.core.update.ExtractionHealthTracker
import com.osratube.core.update.InstallOutcome
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class TvAppUpdateManager private constructor(
    private val context: Context,
    private val client: OkHttpClient
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getCurrentVersionCode(): Long {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
        } catch (_: Exception) {
            1L
        }
    }

    suspend fun checkForUpdate(force: Boolean = false): AppUpdateStatus = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val lastCheckedAt = prefs.getLong(KEY_LAST_CHECKED_AT, 0L)
        val extractionFailed = ExtractionHealthTracker.hasExtractionFailure.value

        if (!force && !extractionFailed && now - lastCheckedAt < CHECK_INTERVAL_MS) {
            return@withContext AppUpdateStatus.Idle
        }

        try {
            val request = Request.Builder()
                .url(VERSION_JSON_URL)
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext AppUpdateStatus.Error("HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext AppUpdateStatus.Error("Empty response")
                }

                prefs.edit().putLong(KEY_LAST_CHECKED_AT, now).apply()

                val root = JSONObject(body)
                val targetObj = root.optJSONObject("tv")
                    ?: return@withContext AppUpdateStatus.UpToDate

                val latestCode = targetObj.optLong("latestVersionCode", 0L)
                val latestName = targetObj.optString("latestVersionName", "")
                val minWorkingCode = targetObj.optLong("minWorkingVersionCode", 0L)
                val apkUrl = targetObj.optString("apkUrl", "")
                val sha256 = targetObj.optString("sha256", "")
                val notesAr = targetObj.optString("notesAr", "")
                val notesEn = targetObj.optString("notesEn", "")

                val currentCode = getCurrentVersionCode()
                if (latestCode > currentCode && apkUrl.isNotBlank()) {
                    val info = AppReleaseInfo(
                        latestVersionCode = latestCode,
                        latestVersionName = latestName.ifBlank { latestCode.toString() },
                        minWorkingVersionCode = minWorkingCode,
                        apkUrl = apkUrl,
                        sha256 = sha256,
                        notesAr = notesAr,
                        notesEn = notesEn
                    )
                    val isUrgent = currentCode < minWorkingCode || extractionFailed
                    AppUpdateStatus.Available(info = info, isUrgent = isUrgent)
                } else {
                    AppUpdateStatus.UpToDate
                }
            }
        } catch (e: Exception) {
            AppUpdateStatus.Error(e.localizedMessage ?: "Update check failed")
        }
    }

    fun isApkCached(info: AppReleaseInfo): Boolean {
        val apkFile = File(File(context.cacheDir, "updates"), "osratube-tv-update.apk")
        if (!apkFile.exists() || apkFile.length() == 0L) return false
        if (info.sha256.isBlank()) return true
        return computeSha256(apkFile).equals(info.sha256.trim(), ignoreCase = true)
    }

    suspend fun downloadAndInstall(
        info: AppReleaseInfo,
        onProgress: (Int) -> Unit
    ): Result<InstallOutcome> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "osratube-tv-update.apk")
        try {
            val outcome = runCatching {
                if (!isApkCached(info)) {
                    if (apkFile.exists()) apkFile.delete()

                    val request = Request.Builder().url(info.apkUrl).get().build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            error("Download failed: HTTP ${response.code}")
                        }
                        val body = response.body ?: error("Empty download body")
                        val totalBytes = body.contentLength()
                        var downloadedBytes = 0L

                        body.byteStream().use { input ->
                            FileOutputStream(apkFile).use { output ->
                                val buffer = ByteArray(8 * 1024)
                                while (true) {
                                    if (!isActive) {
                                        throw CancellationException("Update download cancelled")
                                    }
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    downloadedBytes += read
                                    if (totalBytes > 0) {
                                        val pct = ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
                                        onProgress(pct)
                                    }
                                }
                                output.flush()
                            }
                        }
                    }

                    if (info.sha256.isNotBlank()) {
                        val actualSha = computeSha256(apkFile)
                        if (!actualSha.equals(info.sha256.trim(), ignoreCase = true)) {
                            apkFile.delete()
                            error("Checksum verification failed")
                        }
                    }
                } else {
                    onProgress(100)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    val permIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(permIntent)
                    return@runCatching InstallOutcome.PERMISSION_REQUIRED
                }

                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
                InstallOutcome.STARTED_INSTALL
            }.getOrElse { throwable ->
                if (throwable is CancellationException) throw throwable
                return@withContext Result.failure(throwable)
            }
            Result.success(outcome)
        } catch (e: CancellationException) {
            apkFile.delete()
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val VERSION_JSON_URL =
            "https://github.com/osratube/osratube/releases/latest/download/version.json"
        private const val PREFS_NAME = "osratube_tv_app_update"
        private const val KEY_LAST_CHECKED_AT = "last_checked_at"
        private const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000

        @Volatile
        private var instance: TvAppUpdateManager? = null

        fun get(context: Context): TvAppUpdateManager {
            return instance ?: synchronized(this) {
                instance ?: TvAppUpdateManager(
                    context = context.applicationContext,
                    client = OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(60, TimeUnit.SECONDS)
                        .build()
                ).also { instance = it }
            }
        }
    }
}

