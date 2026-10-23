package com.osratube.data.model

import androidx.annotation.StringRes

data class PresetChannel(
    val name: String,
    val url: String,
    @StringRes val descriptionRes: Int
)
