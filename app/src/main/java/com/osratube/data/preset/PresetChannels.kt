package com.osratube.data.preset

import com.osratube.R
import com.osratube.data.model.PresetChannel

object PresetChannels {
    val list = listOf(
        PresetChannel(
            name = "تعلم مع زكريا",
            url = "https://www.youtube.com/@LearnWithZakaria",
            descriptionRes = R.string.preset_channel_zakaria_desc
        ),
        PresetChannel(
            name = "بنين وبنات",
            url = "https://www.youtube.com/@kids.islamweb",
            descriptionRes = R.string.preset_channel_kids_islamweb_desc
        ),
        PresetChannel(
            name = "عدنان معلم القرآن",
            url = "https://www.youtube.com/@AdnanQuran",
            descriptionRes = R.string.preset_channel_adnan_desc
        )
    )
}
