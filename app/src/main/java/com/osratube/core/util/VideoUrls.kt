package com.osratube.core.util

private val CHANNEL_ID_REGEX = Regex("/channel/(UC[^/?#]+)")

fun normalizeChannelUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
    return "https://www.youtube.com/${trimmed.removePrefix("/")}"
}

fun canonicalChannelKeyFromUrl(raw: String): String? {
    return CHANNEL_ID_REGEX.find(raw)?.groupValues?.getOrNull(1)
}

fun resolveChannelKey(
    channelKey: String? = null,
    channelId: String? = null,
    channelUrl: String? = null
): String {
    val candidates = listOf(channelKey, channelId)
    for (candidate in candidates) {
        val value = candidate?.trim().orEmpty()
        if (value.startsWith("UC") &&
            !value.contains('/') &&
            !value.contains('?') &&
            !value.contains('&')
        ) {
            return value
        }
        canonicalChannelKeyFromUrl(value)?.let { return it }
    }
    return channelUrl?.let(::canonicalChannelKeyFromUrl).orEmpty()
}

fun extractVideoId(url: String): String {
    return when {
        url.contains("v=") -> url.substringAfter("v=").substringBefore("&")
        url.contains("youtu.be/") -> url.substringAfter("youtu.be/").substringBefore("?")
        url.contains("/shorts/") -> url.substringAfter("/shorts/").substringBefore("?")
        else -> url.substringAfterLast("/")
    }
}

fun thumbnailFallbackUrl(videoId: String): String? {
    return if (videoId.isBlank()) null else "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
}
