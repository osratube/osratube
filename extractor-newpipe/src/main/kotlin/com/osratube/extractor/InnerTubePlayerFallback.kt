package com.osratube.extractor

import com.osratube.core.extractor.AudioStreamInfo
import com.osratube.core.extractor.AudioTrackKind
import com.osratube.core.extractor.CaptionStreamInfo
import com.osratube.core.extractor.VideoDetails
import com.osratube.core.extractor.VideoStreamInfo
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal object InnerTubePlayerFallback {

    private data class ClientSpec(
        val name: String,
        val version: String,
        val userAgent: String,
        val osName: String,
        val osVersion: String,
        val androidSdkVersion: Int? = null,
        val deviceMake: String? = null,
        val deviceModel: String? = null
    )

    private val clients = listOf(
        ClientSpec(
            name = "IOS_PRODUCER",
            version = "0.147.945",
            userAgent = "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2"
        ),
        ClientSpec(
            name = "ANDROID",
            version = "20.10.38",
            userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 15) gzip",
            osName = "Android",
            osVersion = "15",
            androidSdkVersion = 35
        ),
        ClientSpec(
            name = "IOS",
            version = "20.10.4",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2"
        )
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun fetchVideoDetails(videoId: String): VideoDetails? {
        if (videoId.isBlank()) return null
        for (client in clients) {
            val result = runCatching { queryClient(videoId, client) }.getOrNull()
            if (result != null &&
                (result.videoStreams.isNotEmpty() ||
                    result.videoOnlyStreams.isNotEmpty() ||
                    !result.hlsUrl.isNullOrBlank())
            ) {
                return result
            }
        }
        return null
    }

    private fun queryClient(videoId: String, spec: ClientSpec): VideoDetails? {
        val extraFields = buildString {
            if (spec.androidSdkVersion != null) {
                append(",\"androidSdkVersion\":${spec.androidSdkVersion}")
            }
            if (spec.deviceMake != null) {
                append(",\"deviceMake\":\"${spec.deviceMake}\"")
            }
            if (spec.deviceModel != null) {
                append(",\"deviceModel\":\"${spec.deviceModel}\"")
            }
        }
        val payload = """
            {
              "videoId": "$videoId",
              "contentCheckOk": true,
              "racyCheckOk": true,
              "context": {
                "client": {
                  "clientName": "${spec.name}",
                  "clientVersion": "${spec.version}",
                  "osName": "${spec.osName}",
                  "osVersion": "${spec.osVersion}"$extraFields
                }
              }
            }
        """.trimIndent()

        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", spec.userAgent)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string() ?: return null
            val root = MiniJson.parseObject(body) ?: return null

            val status = root.obj("playabilityStatus")?.str("status")
            if (!"OK".equals(status, ignoreCase = true)) return null

            val detailsObj = root.obj("videoDetails")
            val streamingData = root.obj("streamingData") ?: return null

            val muxed = mutableListOf<VideoStreamInfo>()
            val videoOnly = mutableListOf<VideoStreamInfo>()
            val audio = mutableListOf<AudioStreamInfo>()

            streamingData.arr("formats").forEach { item ->
                val obj = item as? Map<*, *> ?: return@forEach
                parseVideoStream(obj, isVideoOnly = false)?.let(muxed::add)
            }

            streamingData.arr("adaptiveFormats").forEach { item ->
                val obj = item as? Map<*, *> ?: return@forEach
                val mime = obj.str("mimeType").orEmpty()
                when {
                    mime.startsWith("video/", ignoreCase = true) ->
                        parseVideoStream(obj, isVideoOnly = true)?.let(videoOnly::add)
                    mime.startsWith("audio/", ignoreCase = true) ->
                        parseAudioStream(obj)?.let(audio::add)
                }
            }

            val captions = parseCaptions(root)
            val channelId = detailsObj?.str("channelId").orEmpty()
            val uploaderUrl = if (channelId.isNotBlank()) {
                "https://www.youtube.com/channel/$channelId"
            } else {
                null
            }

            return VideoDetails(
                videoId = detailsObj?.str("videoId").orEmpty().ifBlank { videoId },
                title = detailsObj?.str("title").orEmpty(),
                description = detailsObj?.str("shortDescription"),
                uploaderUrl = uploaderUrl,
                uploaderAvatarUrl = "",
                likeCount = -1L,
                hlsUrl = streamingData.str("hlsManifestUrl")?.takeIf { it.isNotBlank() },
                audioStreams = audio,
                videoStreams = muxed,
                videoOnlyStreams = videoOnly,
                captions = captions,
                relatedVideos = emptyList()
            )
        }
    }

    private fun parseVideoStream(obj: Map<*, *>, isVideoOnly: Boolean): VideoStreamInfo? {
        val url = obj.str("url")?.takeIf { it.isNotBlank() } ?: return null
        val mime = obj.str("mimeType").orEmpty()
        return VideoStreamInfo(
            url = url,
            codec = extractCodec(mime),
            width = obj.int("width", 0),
            height = obj.int("height", 0),
            fps = obj.int("fps", 30),
            bitrate = obj.int("bitrate", 0),
            isVideoOnly = isVideoOnly,
            resolutionLabel = obj.str("qualityLabel")
        )
    }

    private fun parseAudioStream(obj: Map<*, *>): AudioStreamInfo? {
        val url = obj.str("url")?.takeIf { it.isNotBlank() } ?: return null
        val mime = obj.str("mimeType").orEmpty()
        val trackObj = obj.obj("audioTrack")
        val trackId = trackObj?.str("id")?.takeIf { it.isNotBlank() }
        val trackName = trackObj?.str("displayName")?.takeIf { it.isNotBlank() }
        val isDefault = trackObj?.bool("audioIsDefault") ?: false
        val langTag = trackId?.substringBefore(".")?.takeIf { it.isNotBlank() }
        val trackKind = when {
            trackObj == null || isDefault -> AudioTrackKind.ORIGINAL
            trackName?.contains("original", ignoreCase = true) == true -> AudioTrackKind.ORIGINAL
            else -> AudioTrackKind.DUBBED
        }
        return AudioStreamInfo(
            url = url,
            codec = extractCodec(mime),
            averageBitrate = obj.int("averageBitrate", obj.int("bitrate", 0)),
            trackId = trackId,
            trackName = trackName,
            trackKind = trackKind,
            languageTag = langTag
        )
    }

    private fun parseCaptions(root: Map<*, *>): List<CaptionStreamInfo> {
        val tracks = root.obj("captions")
            ?.obj("playerCaptionsTracklistRenderer")
            ?.arr("captionTracks")
            ?: return emptyList()
        val list = mutableListOf<CaptionStreamInfo>()
        for (item in tracks) {
            val obj = item as? Map<*, *> ?: continue
            val baseUrl = obj.str("baseUrl")?.takeIf { it.isNotBlank() } ?: continue
            val lang = obj.str("languageCode")
            val nameObj = obj.obj("name")
            val displayName = nameObj?.str("simpleText")
                ?: (nameObj?.arr("runs")?.firstOrNull() as? Map<*, *>)?.str("text")
            val kind = obj.str("kind")
            list.add(
                CaptionStreamInfo(
                    url = "$baseUrl&fmt=vtt",
                    languageTag = lang,
                    displayLanguageName = displayName,
                    mimeType = "text/vtt",
                    isAutoGenerated = "asr".equals(kind, ignoreCase = true)
                )
            )
        }
        return list
    }

    private fun extractCodec(mimeType: String): String? {
        val marker = "codecs=\""
        val start = mimeType.indexOf(marker, ignoreCase = true)
        if (start == -1) return null
        val valueStart = start + marker.length
        val end = mimeType.indexOf('"', valueStart)
        if (end <= valueStart) return null
        return mimeType.substring(valueStart, end).substringBefore(',').trim().ifBlank { null }
    }
}

private fun Map<*, *>.obj(key: String): Map<*, *>? = this[key] as? Map<*, *>
private fun Map<*, *>.arr(key: String): List<*> = (this[key] as? List<*>) ?: emptyList<Any?>()
private fun Map<*, *>.str(key: String): String? = this[key] as? String
private fun Map<*, *>.int(key: String, default: Int): Int = (this[key] as? Number)?.toInt() ?: default
private fun Map<*, *>.bool(key: String): Boolean = this[key] as? Boolean ?: false

private class MiniJson(private val src: String) {
    private var pos = 0

    companion object {
        fun parseObject(json: String): Map<String, Any?>? {
            return runCatching { MiniJson(json).readValue() as? Map<*, *> }
                .getOrNull()
                ?.let { map ->
                    buildMap {
                        map.forEach { (k, v) -> if (k is String) put(k, v) }
                    }
                }
        }
    }

    private fun skipWs() {
        while (pos < src.length && src[pos].isWhitespace()) pos++
    }

    private fun readValue(): Any? {
        skipWs()
        if (pos >= src.length) return null
        return when (src[pos]) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> readString()
            't', 'f' -> readBoolean()
            'n' -> { pos += 4; null }
            else -> readNumber()
        }
    }

    private fun readObject(): Map<String, Any?> {
        pos++ // '{'
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (pos < src.length && src[pos] == '}') {
            pos++
            return map
        }
        while (pos < src.length) {
            skipWs()
            val key = readString()
            skipWs()
            if (pos < src.length && src[pos] == ':') pos++
            map[key] = readValue()
            skipWs()
            if (pos < src.length && src[pos] == ',') {
                pos++
            } else {
                if (pos < src.length && src[pos] == '}') pos++
                break
            }
        }
        return map
    }

    private fun readArray(): List<Any?> {
        pos++ // '['
        val list = ArrayList<Any?>()
        skipWs()
        if (pos < src.length && src[pos] == ']') {
            pos++
            return list
        }
        while (pos < src.length) {
            list.add(readValue())
            skipWs()
            if (pos < src.length && src[pos] == ',') {
                pos++
            } else {
                if (pos < src.length && src[pos] == ']') pos++
                break
            }
        }
        return list
    }

    private fun readString(): String {
        pos++ // '"'
        val sb = StringBuilder()
        while (pos < src.length) {
            val c = src[pos++]
            if (c == '"') break
            if (c == '\\' && pos < src.length) {
                when (val esc = src[pos++]) {
                    '"', '\\', '/' -> sb.append(esc)
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> if (pos + 4 <= src.length) {
                        sb.append(src.substring(pos, pos + 4).toInt(16).toChar())
                        pos += 4
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun readBoolean(): Boolean {
        return if (src.startsWith("true", pos)) {
            pos += 4; true
        } else {
            pos += 5; false
        }
    }

    private fun readNumber(): Number {
        val start = pos
        while (pos < src.length && src[pos] in "-0123456789.eE+") pos++
        val token = src.substring(start, pos)
        return if ('.' in token || 'e' in token || 'E' in token) {
            token.toDoubleOrNull() ?: 0.0
        } else {
            token.toLongOrNull() ?: 0L
        }
    }
}
