package com.osratube.tv.data

import androidx.annotation.StringRes
import com.osratube.tv.R

data class TvPresetChannel(
    val name: String,
    val url: String,
    @StringRes val descriptionRes: Int,
)

// Keep in sync with :app app/src/main/java/com/osratube/data/preset/PresetChannels.kt
// and desktop/src/main/kotlin/com/osratube/desktop/onboarding/DesktopPresetChannels.kt.
object TvPresetChannels {
    val list = listOf(
        TvPresetChannel(
            name = "تعلم مع زكريا",
            url = "https://www.youtube.com/@LearnWithZakaria",
            descriptionRes = R.string.preset_channel_zakaria_desc,
        ),
        TvPresetChannel(
            name = "بنين وبنات",
            url = "https://www.youtube.com/@kids.islamweb",
            descriptionRes = R.string.preset_channel_kids_islamweb_desc,
        ),
        TvPresetChannel(
            name = "عدنان معلم القرآن",
            url = "https://www.youtube.com/@AdnanQuran",
            descriptionRes = R.string.preset_channel_adnan_desc,
        ),
        TvPresetChannel(
            name = "عالم زيدو",
            url = "https://www.youtube.com/@zidoworld3421",
            descriptionRes = R.string.preset_channel_zido_desc,
        ),
        TvPresetChannel(
            name = "مبدعون",
            url = "https://www.youtube.com/@Mobdeoon",
            descriptionRes = R.string.preset_channel_mobdeoon_desc,
        ),
        TvPresetChannel(
            name = "المعتصم بالله همام فخر الدين",
            url = "https://www.youtube.com/@Almoatsm.Fakhreddin",
            descriptionRes = R.string.preset_channel_moatasim_desc,
        ),
        TvPresetChannel(
            name = "قناة سراج",
            url = "https://www.youtube.com/@sirajshowofficial",
            descriptionRes = R.string.preset_channel_siraj_desc,
        ),
        TvPresetChannel(
            name = "قناة زاد الحروف",
            url = "https://www.youtube.com/@zadalhorof",
            descriptionRes = R.string.preset_channel_zadalhorof_desc,
        ),
    )
}
