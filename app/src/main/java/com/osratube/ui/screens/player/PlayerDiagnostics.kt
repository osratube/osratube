package com.osratube.ui.screens.player

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.osratube.extractor.NewPipeVideoExtractor

@OptIn(UnstableApi::class)
class PlayerDiagnostics(context: Context, private val device: String) {

    val enabled: Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private var started = false
    private var startedAtMs = 0L
    private var firstFrameRendered = false
    private var firstFrameMs = -1L
    private var rebufferCount = 0
    private var rebufferTotalMs = 0L
    private var rebufferStartedAtMs = -1L
    private var videoId = ""
    private var quality = ""
    private var client = ""
    private var extractionPath = ""
    private var isHls = false
    private var networkKbps: Int? = null

    val analyticsListener = object : AnalyticsListener {
        override fun onRenderedFirstFrame(
            eventTime: AnalyticsListener.EventTime,
            output: Any,
            renderTimeMs: Long
        ) {
            if (!enabled || !started || firstFrameRendered) return
            firstFrameRendered = true
            firstFrameMs = SystemClock.elapsedRealtime() - startedAtMs
            Log.i(
                TAG,
                "event=first_frame device=$device video=$videoId quality=$quality " +
                    "client=$client path=$extractionPath hls=$isHls ttffMs=$firstFrameMs " +
                    "networkKbps=${networkKbps ?: -1}"
            )
        }

        override fun onPlaybackStateChanged(
            eventTime: AnalyticsListener.EventTime,
            playbackState: Int
        ) {
            if (!enabled || !started) return
            val now = SystemClock.elapsedRealtime()
            if (playbackState == Player.STATE_BUFFERING && firstFrameRendered) {
                if (rebufferStartedAtMs < 0L) {
                    rebufferStartedAtMs = now
                    rebufferCount++
                    Log.i(
                        TAG,
                        "event=rebuffer_start device=$device video=$videoId " +
                            "client=$client path=$extractionPath quality=$quality"
                    )
                }
            } else if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                if (rebufferStartedAtMs >= 0L) {
                    val duration = now - rebufferStartedAtMs
                    rebufferTotalMs += duration
                    rebufferStartedAtMs = -1L
                    Log.i(
                        TAG,
                        "event=rebuffer_end device=$device video=$videoId " +
                            "durationMs=$duration count=$rebufferCount totalMs=$rebufferTotalMs"
                    )
                }
            }
        }

        override fun onPlayerError(
            eventTime: AnalyticsListener.EventTime,
            error: PlaybackException
        ) {
            if (!enabled) return
            Log.w(
                TAG,
                "event=error device=$device video=$videoId client=$client " +
                    "path=$extractionPath quality=$quality code=${error.errorCode} " +
                    "name=${error.errorCodeName}"
            )
        }
    }

    fun start(
        videoId: String,
        quality: String,
        client: String,
        extractionPath: String,
        isHls: Boolean,
        networkKbps: Int?,
        seekMs: Long
    ) {
        if (!enabled) return
        if (started) finish()
        this.videoId = videoId
        this.quality = quality
        this.client = client
        this.extractionPath = extractionPath
        this.isHls = isHls
        this.networkKbps = networkKbps
        started = true
        startedAtMs = SystemClock.elapsedRealtime()
        firstFrameRendered = false
        firstFrameMs = -1L
        rebufferCount = 0
        rebufferTotalMs = 0L
        rebufferStartedAtMs = -1L
        Log.i(
            TAG,
            "event=start device=$device video=$videoId quality=$quality client=$client " +
                "path=$extractionPath hls=$isHls networkKbps=${networkKbps ?: -1} seekMs=$seekMs"
        )
    }

    fun finish() {
        if (!enabled || !started) return
        val now = SystemClock.elapsedRealtime()
        if (rebufferStartedAtMs >= 0L) {
            rebufferTotalMs += now - rebufferStartedAtMs
            rebufferStartedAtMs = -1L
        }
        Log.i(
            TAG,
            "event=summary device=$device video=$videoId quality=$quality client=$client " +
                "path=$extractionPath hls=$isHls ttffMs=$firstFrameMs " +
                "rebufferCount=$rebufferCount rebufferMs=$rebufferTotalMs"
        )
        started = false
    }

    companion object {
        const val TAG = "OsraDiag"

        fun installExtractionPathLogger(context: Context) {
            val enabled = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            NewPipeVideoExtractor.debugPathListener = if (enabled) { url, path ->
                Log.i(TAG, "event=extraction video=$url path=$path")
            } else {
                null
            }
        }

        fun clientParam(url: String?): String? {
            if (url.isNullOrBlank()) return null
            return runCatching {
                android.net.Uri.parse(url).getQueryParameter("c")
            }.getOrNull()
        }
    }
}
