package com.osratube.tv.data

data class TvPresetChannel(
    val name: String,
    val url: String,
)

// Keep in sync with :app app/src/main/java/com/osratube/data/preset/PresetChannels.kt
// and desktop/src/main/kotlin/com/osratube/desktop/onboarding/DesktopPresetChannels.kt.
object TvPresetChannels {
    val list = listOf(
        TvPresetChannel(
            name = "تعلم مع زكريا",
            url = "https://www.youtube.com/@LearnWithZakaria",
        ),
        TvPresetChannel(
            name = "بنين وبنات",
            url = "https://www.youtube.com/@kids.islamweb",
        ),
        TvPresetChannel(
            name = "عدنان معلم القرآن",
            url = "https://www.youtube.com/@AdnanQuran",
        ),
        TvPresetChannel(
            name = "عالم زيدو",
            url = "https://www.youtube.com/@zidoworld3421",
        ),
        TvPresetChannel(
            name = "مبدعون",
            url = "https://www.youtube.com/@Mobdeoon",
        ),
        TvPresetChannel(
            name = "مسك",
            url = "https://www.youtube.com/@MuskChannel",
        ),
        TvPresetChannel(
            name = "المعتصم بالله همام فخر الدين",
            url = "https://www.youtube.com/@Almoatsm.Fakhreddin",
        ),
        TvPresetChannel(
            name = "أنس حافظ القرآن",
            url = "https://www.youtube.com/@AnasforQuran",
        ),
        TvPresetChannel(
            name = "المسلم الصغير",
            url = "https://www.youtube.com/@themuslimkid7608",
        ),
    )
}
