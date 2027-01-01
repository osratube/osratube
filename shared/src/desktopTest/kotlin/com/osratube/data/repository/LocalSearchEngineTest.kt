package com.osratube.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.osratube.core.util.TextNormalizer
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChannelVideo
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.AppDatabaseConstructor
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class LocalSearchEngineTest {

    private lateinit var database: AppDatabase
    private lateinit var searchEngine: LocalSearchEngine

    @BeforeTest
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder<AppDatabase>(
            factory = AppDatabaseConstructor::initialize
        )
            .setDriver(BundledSQLiteDriver())
            .build()

        searchEngine = LocalSearchEngine(database.videoLibraryDao())
    }

    @AfterTest
    fun tearDown() {
        database.close()
    }

    @Test
    fun testExactPhraseRanksAboveWordAndPartialMatches() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val profileId = "child_1"
        val channelKey = "UC_STORIES"

        channelDao.insertProfile(ChildProfile(id = profileId, name = "Sara"))
        channelDao.insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "قناة القصص",
                channelUrl = "https://youtube.com/@stories",
                channelKey = channelKey
            )
        )

        // Three videos:
        // v1: Exact phrase match
        val v1 = createVideo(channelKey, "v1", "قِصَصُ الأَنْبِيَاءِ - سَيِّدُنَا نُوحٌ", publishedAt = 1000)
        // v2: All words present but separated / different order
        val v2 = createVideo(channelKey, "v2", "الأنبياء وحياتهم في أحسن قصص", publishedAt = 2000)
        // v3: Partial match (only one word)
        val v3 = createVideo(channelKey, "v3", "قصص الحيوان في القرآن", publishedAt = 3000)

        libraryDao.upsertVideosWithFts(listOf(v1, v2, v3))

        val results = searchEngine.search(profileId, rawQuery = "قصص الانبياء")

        assertTrue(results.isNotEmpty())
        assertEquals("v1", results[0].videoId, "Exact phrase match must rank first")
        assertEquals(v1.title, results[0].title, "Original title with diacritics must be preserved for display")
    }

    @Test
    fun testArabicDiacriticsAndAlefNormalizationMatching() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val profileId = "child_2"
        val channelKey = "UC_QURAN"

        channelDao.insertProfile(ChildProfile(id = profileId, name = "Omar"))
        channelDao.insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "القرآن الكريم",
                channelUrl = "https://youtube.com/@quran",
                channelKey = channelKey
            )
        )

        val originalTitle = "سُورَةُ الفَاتِحَةِ مَعَ الدُّعَاءِ (لِلأَطْفَالِ)"
        val video = createVideo(channelKey, "v_quran", originalTitle, publishedAt = 5000)
        libraryDao.upsertVideosWithFts(listOf(video))

        // Query with bare alef, no tashkeel, different taa marbuta
        val results = searchEngine.search(profileId, rawQuery = "سوره الفاتحه")

        assertEquals(1, results.size)
        assertEquals("v_quran", results[0].videoId)
        assertEquals(originalTitle, results[0].title, "Original title must be returned for UI")
    }

    @Test
    fun testPrefixMatching() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val profileId = "child_3"
        val channelKey = "UC_ALPHABET"

        channelDao.insertProfile(ChildProfile(id = profileId, name = "Ali"))
        channelDao.insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "Alphabet Channel",
                channelUrl = "https://youtube.com/@alphabet",
                channelKey = channelKey
            )
        )

        val video = createVideo(channelKey, "v_alpha", "Learn Arabic Alphabet for Children", publishedAt = 2000)
        libraryDao.upsertVideosWithFts(listOf(video))

        // Prefix query
        val results = searchEngine.search(profileId, rawQuery = "learn arab alph")

        assertEquals(1, results.size)
        assertEquals("v_alpha", results[0].videoId)
    }

    @Test
    fun testFuzzyTypoToleranceLevenshtein() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val profileId = "child_4"
        val channelKey = "UC_CARTOONS"

        channelDao.insertProfile(ChildProfile(id = profileId, name = "Mona"))
        channelDao.insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "Cartoons",
                channelUrl = "https://youtube.com/@cartoons",
                channelKey = channelKey
            )
        )

        val v1 = createVideo(channelKey, "v_peppa", "Peppa Pig Official English Episodes", publishedAt = 2000)
        val v2 = createVideo(channelKey, "v_tom", "Tom and Jerry Classic Cartoon", publishedAt = 1000)
        libraryDao.upsertVideosWithFts(listOf(v1, v2))

        // Child misspelled "peppa" as "pepa" (distance 1)
        val results = searchEngine.search(profileId, rawQuery = "pepa pig")

        assertEquals(1, results.size)
        assertEquals("v_peppa", results[0].videoId)
    }

    @Test
    fun testBlockedVideoIsExcludedFromSearch() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val profileId = "child_5"
        val channelKey = "UC_TEST"

        channelDao.insertProfile(ChildProfile(id = profileId, name = "Child"))
        channelDao.insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "Channel",
                channelUrl = "https://youtube.com/@test",
                channelKey = channelKey
            )
        )

        val video = createVideo(channelKey, "v_blocked", "تعليم الوضوء للأطفال", publishedAt = 1000)
        libraryDao.upsertVideosWithFts(listOf(video))

        // Block the video
        channelDao.blockVideo(
            BlockedVideo(
                profileId = profileId,
                videoId = "v_blocked",
                videoTitle = video.title,
                channelName = "Channel"
            )
        )

        val results = searchEngine.search(profileId, rawQuery = "الوضوء")
        assertEquals(0, results.size, "Blocked video must never appear in search results")
    }

    @Test
    fun testDateTieBreakerForEqualScores() = runBlocking {
        val channelDao = database.channelDao()
        val libraryDao = database.videoLibraryDao()

        val profileId = "child_6"
        val channelKey = "UC_NEWS"

        channelDao.insertProfile(ChildProfile(id = profileId, name = "Child"))
        channelDao.insertChannel(
            AllowedChannel(
                id = 1,
                profileId = profileId,
                channelId = channelKey,
                channelName = "Channel",
                channelUrl = "https://youtube.com/@test",
                channelKey = channelKey
            )
        )

        // Two videos matching exact phrase, but different publish dates
        val older = createVideo(channelKey, "v_older", "أناشيد الروضة الجميلة (الجزء 1)", publishedAt = 1000)
        val newer = createVideo(channelKey, "v_newer", "أناشيد الروضة الجميلة (الجزء 2)", publishedAt = 5000)

        libraryDao.upsertVideosWithFts(listOf(older, newer))

        val results = searchEngine.search(profileId, rawQuery = "أناشيد الروضة")

        assertEquals(2, results.size)
        assertEquals("v_newer", results[0].videoId, "Newer video must rank first when scores are tied")
        assertEquals("v_older", results[1].videoId)
    }

    private fun createVideo(
        channelKey: String,
        id: String,
        title: String,
        publishedAt: Long
    ): ChannelVideo {
        return ChannelVideo(
            channelKey = channelKey,
            videoId = id,
            videoUrl = "https://youtube.com/watch?v=$id",
            title = title,
            channelName = "Channel",
            channelUrl = "https://youtube.com/@channel",
            publishedAtEpochMs = publishedAt,
            normalizedTitle = TextNormalizer.normalize(title)
        )
    }
}

