package com.osratube.tv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil

@OptIn(UnstableApi::class)
object TvPlayerCodecSupport {

    fun isVideoSupported(
        context: Context,
        codec: String?,
        width: Int,
        height: Int,
        frameRate: Int,
    ): Boolean {
        val mimeType = MimeTypes.getVideoMediaMimeType(codec) ?: return false
        if (width <= 0 || height <= 0) {
            return hasDecoder(mimeType)
        }

        val format = Format.Builder()
            .setSampleMimeType(mimeType)
            .setCodecs(codec)
            .setWidth(width)
            .setHeight(height)
            .setFrameRate(if (frameRate > 0) frameRate.toFloat() else Format.NO_VALUE.toFloat())
            .build()

        return try {
            MediaCodecUtil.getDecoderInfosSoftMatch(
                MediaCodecSelector.DEFAULT,
                format,
                false,
                false,
            ).any { decoderInfo ->
                decoderInfo.isFormatFunctionallySupported(context, format)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isAudioSupported(codec: String?): Boolean {
        val mimeType = MimeTypes.getAudioMediaMimeType(codec) ?: return true
        return hasDecoder(mimeType)
    }

    private fun hasDecoder(mimeType: String): Boolean {
        return try {
            MediaCodecUtil.getDecoderInfos(mimeType, false, false).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }
}
