package com.islami.app.data

enum class NavRoute(val labelAr: String, val labelEn: String) {
    TODAY("اليوم", "Today"),
    CALCULATOR("الحاسبة الإسلامية", "Calculator"),
    PROPHETS("قصص الأنبياء", "Prophets"),
    SPIRITUALITY("الروحانيات", "Spirituality"),
    GUIDANCE("التوجيه", "Guidance"),
    REMINDERS("التنبيهات", "Alarms"),
    SETTINGS("الإعدادات", "Settings"),
    COPYRIGHT("الحقوق", "About");

    fun label(isAr: Boolean): String = if (isAr) labelAr else labelEn
}

enum class SpiritSubTab(val labelAr: String, val labelEn: String) {
    PRAYERS("الصلاة", "Prayers"),
    QIBLA("القبلة", "Qibla"),
    ADHAN("الأذان", "Adhan"),
    SALAWAT("الصلاة على النبي", "Salawat"),
    QURAN("القرآن", "Quran"),
    HADITH("الأحاديث", "Hadith"),
    ADHKAR("الأذكار", "Adhkar"),
    DUAS("الأدعية", "Duas"),
    TASBIH("التسبيح", "Tasbih"),
    TASMEE("التسميع", "Tasmee");

    fun label(isAr: Boolean): String = if (isAr) labelAr else labelEn
}

enum class CalcMethod(val labelAr: String, val fajrAngle: Double, val ishaAngle: Double, val ishaMinsAfterMaghrib: Double? = null) {
    EGYPT("الهيئة المصرية العامة", 19.5, 17.5),
    MWL("رابطة العالم الإسلامي", 18.0, 17.0),
    ISNA("أمريكا الشمالية (ISNA)", 15.0, 15.0),
    UMM_AL_QURA("أم القرى (مكة)", 18.5, 17.0, 90.0),
    KARACHI("جامعة كراتشي", 18.0, 18.0)
}

data class AdhanVoice(
    val id: String,
    val resName: String,
    val nameAr: String,
    val originAr: String
)

data class SalawatVoice(
    val id: String,
    val resName: String?,
    val nameAr: String,
    val styleAr: String,
    val durationSec: Int
)

data class CityPreset(
    val id: String,
    val cityAr: String,
    val countryAr: String,
    val lat: Double,
    val lng: Double,
    val method: CalcMethod
)

data class DhikrItem(
    val id: String,
    val text: String,
    val target: Int,
    val note: String
)

data class AyahData(
    val globalNumber: Int,
    val numberInSurah: Int,
    val text: String,
    val juz: Int,
    val page: Int
)

data class SurahData(
    val number: Int,
    val nameAr: String,
    val nameEn: String,
    val englishTranslation: String,
    val revelationType: String,
    val ayahCount: Int,
    val ayahs: List<AyahData>
)

data class HadithEntry(
    val number: Int,
    val arabicNumber: Int,
    val text: String
)

data class CategoryMeta(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    fun label(isAr: Boolean): String = if (isAr) labelAr else labelEn
}

data class FullAdhkarItem(
    val id: String,
    val category: String,
    val arabic: String,
    val transliteration: String,
    val meaningAr: String,
    val meaningEn: String,
    val reference: String,
    val repeat: Int
)

data class FullDuaItem(
    val id: String,
    val category: String,
    val titleAr: String,
    val titleEn: String,
    val arabic: String,
    val transliteration: String,
    val meaningAr: String,
    val meaningEn: String,
    val reference: String
)

data class ReciterInfo(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val styleAr: String,
    val styleEn: String,
    val surahBaseUrl: String
) {
    fun surahUrl(surahNumber: Int): String =
        "${surahBaseUrl.trimEnd('/')}/${surahNumber.toString().padStart(3, '0')}.mp3"

    fun label(isAr: Boolean): String = if (isAr) nameAr else nameEn
}

data class ProphetChapterItem(
    val titleAr: String,
    val titleEn: String,
    val verseArabic: String?,
    val verseRefAr: String?,
    val verseRefEn: String?,
    val paragraphsAr: List<String>,
    val paragraphsEn: List<String>
)

data class ProphetStoryItem(
    val id: String,
    val order: Int,
    val era: String,
    val nameAr: String,
    val nameEn: String,
    val titleAr: String,
    val titleEn: String,
    val surahRefAr: String,
    val surahRefEn: String,
    val verseArabic: String,
    val verseTranslationEn: String,
    val imageAsset: String?,
    val cropFrame: Boolean,
    val emblemSymbol: String,
    val captionAr: String,
    val captionEn: String,
    val readMinutes: Int,
    val summaryAr: String,
    val summaryEn: String,
    val chapters: List<ProphetChapterItem>,
    val paragraphsAr: List<String>,
    val paragraphsEn: List<String>,
    val lessonsAr: List<String>,
    val lessonsEn: List<String>
)

data class PrayerLocation(
    val cityAr: String = "القاهرة",
    val countryAr: String = "مصر",
    val lat: Double = 30.0444,
    val lng: Double = 31.2357,
    val method: CalcMethod = CalcMethod.EGYPT
)

data class ReminderSettings(
    val adhanEnabled: Boolean = true,
    val adhanPlayAudio: Boolean = true,
    val adhanVoiceId: String = "makkah",
    val adhanVolume: Float = 0.9f,
    val adhanVibrate: Boolean = true,
    val customAdhanName: String? = null,
    val prayersEnabled: Map<String, Boolean> = mapOf(
        "fajr" to true,
        "dhuhr" to true,
        "asr" to true,
        "maghrib" to true,
        "isha" to true
    ),
    val salawatEnabled: Boolean = true,
    val salawatPlayAudio: Boolean = true,
    val salawatIntervalMin: Int = 5,
    val salawatVoiceId: String = "salawat_mansour",
    val salawatVolume: Float = 0.9f,
    val salawatVibrate: Boolean = true,
    val customSalawatName: String? = null,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 6
)

data class AppState(
    val language: String = "ar",
    val darkTheme: Boolean = false,
    val motivation: String = "السكينة وبركة الوقت والمال في طاعة الله",
    val tasbihCount: Int = 0,
    val tasbihTarget: Int = 33,
    val tasbihPreset: String = "سبحان الله",
    val journalText: String = "",
    val selectedReciterId: String = "ar.alafasy",
    val lastReadSurah: Int = 1,
    val lastReadAyah: Int = 1,
    val bookmarkedAyahs: Set<String> = emptySet(),
    val hadithCollection: String = "nawawi",
    val location: PrayerLocation = PrayerLocation(),
    val reminders: ReminderSettings = ReminderSettings(),
    val readProphetIds: Set<String> = emptySet(),
    val adhkarCounts: Map<String, Int> = emptyMap(),
    val prayersLogged: Set<String> = emptySet()
) {
    val isAr: Boolean get() = language == "ar"
}
