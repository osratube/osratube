package com.osratube.core.util

import com.osratube.core.model.IndexableVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TextNormalizerTest {

    @Test
    fun testArabicDiacriticsRemoval() {
        val input = "سُورَةُ البَقَرَةِ كَامِلَةً بِالتَّشْكِيلِ هُدًى لِلْمُتَّقِينَ"
        val expected = "سوره البقره كامله بالتشكيل هدي للمتقين"
        assertEquals(expected, TextNormalizer.normalize(input))
    }

    @Test
    fun testArabicTatweelRemoval() {
        val input = "تــــعــــلــــيــــم الأطــــفــــال"
        val expected = "تعليم الاطفال"
        assertEquals(expected, TextNormalizer.normalize(input))
    }

    @Test
    fun testArabicAlefUnification() {
        val input = "أَحْمَدُ إِبْرَاهِيمُ آدَمُ ٱلرَّحْمَٰنُ"
        val expected = "احمد ابراهيم ادم الرحمن"
        assertEquals(expected, TextNormalizer.normalize(input))
        assertEquals("المؤمن", TextNormalizer.normalize("ٱلْمُؤْمِنُ"))
    }

    @Test
    fun testArabicTaaMarbutaAndYaaUnification() {
        val input = "حَدِيقَةٌ جَمِيلَةٌ وَمُوسَى وَعِيسَى"
        val expected = "حديقه جميله وموسي وعيسي"
        assertEquals(expected, TextNormalizer.normalize(input))
    }

    @Test
    fun testLatinCaseAndAccents() {
        val input = "Pokémon Café: Crème Brûlée, Niño & Weiß"
        val expected = "pokemon cafe creme brulee nino weiss"
        assertEquals(expected, TextNormalizer.normalize(input))
    }

    @Test
    fun testMixedArabicAndLatin() {
        val input = "Learn Arabic 101: قِصَصُ الأَنْبِيَاءِ (Ep. #05)"
        val expected = "learn arabic 101 قصص الانبياء ep 05"
        assertEquals(expected, TextNormalizer.normalize(input))
    }

    @Test
    fun testPunctuationAndWhitespaceCollapsing() {
        val input = "   فيديو   ---   جديد!!! 🌟 [قصة نوح (عليه السلام)]   "
        val expected = "فيديو جديد قصه نوح عليه السلام"
        assertEquals(expected, TextNormalizer.normalize(input))
    }

    @Test
    fun testEmptyAndBlankInputs() {
        assertEquals("", TextNormalizer.normalize(""))
        assertEquals("", TextNormalizer.normalize("   "))
        assertEquals("", TextNormalizer.normalize(null))
        assertEquals("", TextNormalizer.normalize("--- !!! @@@"))
    }

    @Test
    fun testOriginalTitlePreservedUnchangedInIndexableVideo() {
        // Complex title containing:
        // 1. Tashkeel / diacritics
        // 2. Hamza variants (أ, إ, آ)
        // 3. Tatweel (kashida)
        // 4. Mixed Arabic and Latin text
        // 5. Punctuation, dashes, and brackets
        val originalTitle = "قِصَصُ الأَنْبِيَاءِ (Stories of the Prophets) - سَيِّدُنَا آدَمُ عَلَيْهِ السَّلَامُ --- تــــعــــلــــيــــم [Ep. 1]"

        val video = IndexableVideo(
            videoId = "vid_123456",
            videoUrl = "https://www.youtube.com/watch?v=vid_123456",
            title = originalTitle,
            channelKey = "UC_TEST_CHANNEL",
            channelName = "قناة الأطفال التعليمية",
            channelUrl = "https://www.youtube.com/@children_edu"
        )

        // 1. Prove the original title in the model is strictly identical to the input
        assertEquals(originalTitle, video.title)

        // 2. Prove the normalized title is computed for matching and differs from the original
        assertNotEquals(originalTitle, video.normalizedTitle)

        // 3. Verify normalized content has diacritics, tatweel, and punctuation stripped, alef unified, and latin lowercased
        val expectedNormalized = "قصص الانبياء stories of the prophets سيدنا ادم عليه السلام تعليم ep 1"
        assertEquals(expectedNormalized, video.normalizedTitle)

        // 4. Verify diacritics and tatweel are still present in video.title
        assertTrue(video.title.contains("قِصَصُ"))
        assertTrue(video.title.contains("تــــعــــلــــيــــم"))
        assertTrue(video.title.contains("آدَمُ"))
        assertTrue(video.title.contains("(Stories of the Prophets)"))
        assertEquals(TextNormalizer.CURRENT_VERSION, video.normalizationVersion)
    }
}
