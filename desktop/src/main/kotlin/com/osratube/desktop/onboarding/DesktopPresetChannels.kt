package com.osratube.desktop.onboarding

// Keep in sync with app/src/main/java/com/osratube/data/preset/PresetChannels.kt
data class DesktopPresetChannel(
    val name: String,
    val url: String
)

object DesktopPresetChannels {
    val list = listOf(
        DesktopPresetChannel("تعلم مع زكريا", "https://www.youtube.com/@LearnWithZakaria"),
        DesktopPresetChannel("بنين وبنات", "https://www.youtube.com/@kids.islamweb"),
        DesktopPresetChannel("عدنان معلم القرآن", "https://www.youtube.com/@AdnanQuran"),
        DesktopPresetChannel("عالم زيدو", "https://www.youtube.com/@zidoworld3421"),
        DesktopPresetChannel("مبدعون", "https://www.youtube.com/@Mobdeoon"),
        DesktopPresetChannel("المعتصم بالله همام فخر الدين", "https://www.youtube.com/@Almoatsm.Fakhreddin"),
        DesktopPresetChannel("قناة سراج", "https://www.youtube.com/@sirajshowofficial"),
        DesktopPresetChannel("قناة زاد الحروف", "https://www.youtube.com/@zadalhorof")
    )
}
