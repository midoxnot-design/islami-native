package com.islami.app

import com.islami.app.data.AyahData
import com.islami.app.data.CalcMethod
import com.islami.app.data.ProphetChapterItem
import com.islami.app.data.ProphetStoryItem
import com.islami.app.data.SurahData
import com.islami.app.domain.AlarmSchedulePlanner
import com.islami.app.domain.BookPage
import com.islami.app.domain.MushafBookPaginator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class MushafAndAlarmPlannerTest {

    @Test
    fun mushafPaginatorSplitsLongParagraphsAndBuildsCoverChapterLessons() {
        val longText = List(14) { "هذا نص طويل يوضح أحداث قصة نبي الله بصبر ويقين وحكمة." }.joinToString(" ")
        val parts = MushafBookPaginator.splitParagraphSafely(longText, 220)
        assertTrue(parts.size >= 3)
        assertTrue(parts.all { it.length <= 225 })

        val story = ProphetStoryItem(
            id = "yusuf",
            order = 6,
            era = "israel",
            nameAr = "يوسف عليه السلام",
            nameEn = "Prophet Yusuf",
            titleAr = "أحسن القصص",
            titleEn = "The Best of Stories",
            surahRefAr = "سورة يوسف",
            surahRefEn = "Surah Yusuf",
            verseArabic = "نَحْنُ نَقُصُّ عَلَيْكَ أَحْسَنَ الْقَصَصِ",
            verseTranslationEn = "We relate to you the best of stories",
            imageAsset = null,
            cropFrame = false,
            emblemSymbol = "۞",
            captionAr = "",
            captionEn = "",
            readMinutes = 10,
            summaryAr = "ملخص القصة",
            summaryEn = "Story summary",
            chapters = listOf(
                ProphetChapterItem(
                    titleAr = "الرؤيا الأولى",
                    titleEn = "The First Dream",
                    verseArabic = null,
                    verseRefAr = null,
                    verseRefEn = null,
                    paragraphsAr = listOf(longText),
                    paragraphsEn = listOf("Long English chapter content.")
                )
            ),
            paragraphsAr = emptyList(),
            paragraphsEn = emptyList(),
            lessonsAr = listOf("الصبر عند البلاء مفتاح الفرج."),
            lessonsEn = listOf("Patience unlocks relief.")
        )

        val book = MushafBookPaginator.buildStoryBook(story, isAr = true)
        assertTrue(book.pages.first() is BookPage.Cover)
        assertTrue(book.pages.last() is BookPage.Lessons)
        assertEquals(1, book.chapterStartPages.first())
        val slices = book.pages.filterIsInstance<BookPage.ChapterSlice>()
        assertTrue(slices.size >= 2)
        assertTrue(slices.first().showBannerAndVerse)
        assertFalse(slices[1].showBannerAndVerse)
    }

    @Test
    fun quranMushafGroupingGroupsAyahsByPageNumberInOrder() {
        val surah = SurahData(
            number = 2,
            nameAr = "البقرة",
            nameEn = "Al-Baqara",
            englishTranslation = "The Cow",
            revelationType = "Medinan",
            ayahCount = 3,
            ayahs = listOf(
                AyahData(8, 1, "الم", 1, 2),
                AyahData(9, 2, "ذَٰلِكَ الْكِتَابُ", 1, 2),
                AyahData(13, 6, "إِنَّ الَّذِينَ كَفَرُوا", 1, 3)
            )
        )
        val pages = MushafBookPaginator.groupSurahIntoMushafPages(surah)
        assertEquals(2, pages.size)
        assertEquals(2, pages[0].mushafPageNumber)
        assertEquals(2, pages[0].ayahs.size)
        assertEquals(3, pages[1].mushafPageNumber)
        assertEquals(1, pages[1].ayahs.size)
    }

    @Test
    fun alarmPlannerRespectsQuietHoursCollisionBufferAndDedupKeys() {
        assertTrue(AlarmSchedulePlanner.isInQuietHours(true, 23, 6, 23))
        assertTrue(AlarmSchedulePlanner.isInQuietHours(true, 23, 6, 2))
        assertFalse(AlarmSchedulePlanner.isInQuietHours(true, 23, 6, 6))
        assertFalse(AlarmSchedulePlanner.isInQuietHours(false, 23, 6, 2))

        val tz = TimeZone.getTimeZone("Africa/Cairo")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MARCH, 15, 0, 10, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val slots = AlarmSchedulePlanner.planSchedule(
            nowMs = now,
            timeZone = tz,
            lat = 30.0444,
            lng = 31.2357,
            method = CalcMethod.EGYPT,
            adhanEnabled = true,
            adhanPlayAudio = true,
            adhanSoundName = "adhan_makkah",
            adhanVolume = 0.9f,
            adhanVibrate = true,
            prayersEnabled = mapOf("fajr" to true, "dhuhr" to true, "asr" to true, "maghrib" to true, "isha" to true),
            salawatEnabled = true,
            salawatPlayAudio = true,
            salawatIntervalMin = 5,
            salawatSoundName = "salawat_mansour",
            salawatVolume = 0.9f,
            salawatVibrate = true,
            quietHoursEnabled = true,
            quietStartHour = 23,
            quietEndHour = 6,
            salawatMessages = listOf("صل على محمد ﷺ"),
            adhanDays = 2,
            salawatSlots = 12,
            isAr = true
        )

        val adhanSlots = slots.filter { it.kind == "adhan" }
        val salawatSlots = slots.filter { it.kind == "salawat" }

        assertEquals(10, adhanSlots.size)
        assertTrue(adhanSlots.all { it.dedupKey.contains(":") })
        assertEquals(12, salawatSlots.size)

        val adhanTimes = adhanSlots.map { it.triggerAtMs }
        assertTrue(salawatSlots.none { AlarmSchedulePlanner.collidesWithAdhan(it.triggerAtMs, adhanTimes) })

        val quietHrs = salawatSlots.map { s ->
            Calendar.getInstance(tz).apply { timeInMillis = s.triggerAtMs }.get(Calendar.HOUR_OF_DAY)
        }
        assertTrue(quietHrs.none { AlarmSchedulePlanner.isInQuietHours(true, 23, 6, it) })
    }
}
