package com.osratube.core.model

data class QualityTrack(
    val label: String,
    val videoUrl: String,
    val width: Int = 0,
    val height: Int = 0,
    val codec: String? = null,
    val isVideoOnly: Boolean = false,
    val bitrateKbps: Int = 0
)
