package com.osratube.data.preset

import com.osratube.R
import com.osratube.data.model.PresetChannel

// Keep in sync with desktop/src/main/kotlin/com/osratube/desktop/onboarding/DesktopPresetChannels.kt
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
        ),
        PresetChannel(
            name = "عالم زيدو",
            url = "https://www.youtube.com/@zidoworld3421",
            descriptionRes = R.string.preset_channel_zido_desc
        ),
        PresetChannel(
            name = "مبدعون",
            url = "https://www.youtube.com/@Mobdeoon",
            descriptionRes = R.string.preset_channel_mobdeoon_desc
        ),
        PresetChannel(
            name = "مسك",
            url = "https://www.youtube.com/@MuskChannel",
            descriptionRes = R.string.preset_channel_musk_desc
        ),
        PresetChannel(
            name = "المعتصم بالله همام فخر الدين",
            url = "https://www.youtube.com/@Almoatsm.Fakhreddin",
            descriptionRes = R.string.preset_channel_moatasim_desc
        ),
        PresetChannel(
            name = "أنس حافظ القرآن",
            url = "https://www.youtube.com/@AnasforQuran",
            descriptionRes = R.string.preset_channel_anas_desc
        ),
        PresetChannel(
            name = "المسلم الصغير",
            url = "https://www.youtube.com/@themuslimkid7608",
            descriptionRes = R.string.preset_channel_muslimkid_desc
        )
    )
}
