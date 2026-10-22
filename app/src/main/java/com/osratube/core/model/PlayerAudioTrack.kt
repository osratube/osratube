package com.osratube.core.model

data class PlayerAudioTrack(
    val id: String,
    val label: String,
    val languageTag: String?,
    val url: String,
    val codec: String?,
    val bitrate: Int,
    val isOriginal: Boolean
)
