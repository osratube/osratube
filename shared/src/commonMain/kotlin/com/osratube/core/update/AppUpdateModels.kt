package com.osratube.core.update

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppReleaseInfo(
    val latestVersionCode: Long,
    val latestVersionName: String,
    val minWorkingVersionCode: Long,
    val apkUrl: String,
    val sha256: String = "",
    val notesAr: String = "",
    val notesEn: String = ""
)

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object UpToDate : AppUpdateStatus
    data class Available(
        val info: AppReleaseInfo,
        val isUrgent: Boolean
    ) : AppUpdateStatus
    data class Error(val message: String) : AppUpdateStatus
}

enum class InstallOutcome {
    STARTED_INSTALL,
    PERMISSION_REQUIRED
}

/**
 * Tracks whether NewPipeExtractor encountered a parsing/extraction failure
 * (typically caused by YouTube upstream changes requiring an app update).
 */
object ExtractionHealthTracker {
    private val _hasExtractionFailure = MutableStateFlow(false)
    val hasExtractionFailure: StateFlow<Boolean> = _hasExtractionFailure.asStateFlow()

    fun recordExtractionFailure() {
        _hasExtractionFailure.value = true
    }

    fun clear() {
        _hasExtractionFailure.value = false
    }
}

