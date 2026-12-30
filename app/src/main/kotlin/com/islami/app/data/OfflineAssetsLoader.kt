package com.islami.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Loads all real offline Islamic datasets directly from app/src/main/assets/data/
 * with thread-safe in-memory caching and Coroutines Dispatchers.IO preloading.
 */
object OfflineAssetsLoader {
    @Volatile
    private var quranCache: List<SurahData>? = null
    @Volatile
    private var adhkarCache: Pair<List<CategoryMeta>, List<FullAdhkarItem>>? = null
    @Volatile
    private var duasCache: Pair<List<CategoryMeta>, List<FullDuaItem>>? = null
    @Volatile
    private var recitersCache: List<ReciterInfo>? = null
    @Volatile
    private var prophetsCache: List<ProphetStoryItem>? = null
    private val hadithCache = mutableMapOf<String, List<HadithEntry>>()

    private fun readAssetText(context: Context, path: String): String =
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

    suspend fun preloadAll(context: Context) = withContext(Dispatchers.IO) {
        loadProphets(context)
        loadReciters(context)
        loadAdhkar(context)
        loadDuas(context)
        loadQuran(context)
        loadHadiths(context, "nawawi", "ar")
    }

    fun loadQuran(context: Context): List<SurahData> {
        quranCache?.let { return it }
        return synchronized(this) {
            quranCache?.let { return@synchronized it }
            val result = mutableListOf<SurahData>()
            try {
                val root = JSONObject(readAssetText(context, "data/quran-uthmani.json"))
                val arr = root.getJSONArray("surahs")
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    val ayahsJson = s.getJSONArray("a")
                    val ayahs = ArrayList<AyahData>(ayahsJson.length())
                    for (j in 0 until ayahsJson.length()) {
                        val a = ayahsJson.getJSONArray(j)
                        ayahs.add(
                            AyahData(
                                globalNumber = a.optInt(0, j + 1),
                                numberInSurah = a.optInt(1, j + 1),
                                text = a.optString(2, "").trimStart('\uFEFF'),
                                juz = a.optInt(3, 1),
                                page = a.optInt(4, 1)
                            )
                        )
                    }
                    result.add(
                        SurahData(
                            number = s.optInt("n", i + 1),
                            nameAr = s.optString("name", ""),
                            nameEn = s.optString("en", ""),
                            englishTranslation = s.optString("tr", ""),
                            revelationType = s.optString("t", "Meccan"),
                            ayahCount = s.optInt("c", ayahs.size),
                            ayahs = ayahs
                        )
                    )
                }
            } catch (_: Exception) {
            }
            quranCache = result
            result
        }
    }

    fun loadHadiths(context: Context, collection: String, lang: String): List<HadithEntry> {
        val safeCol = if (collection == "qudsi") "qudsi" else "nawawi"
        val safeLang = if (lang == "en") "eng" else "ara"
        val key = "${safeCol}_${safeLang}"
        synchronized(this) {
            hadithCache[key]?.let { return it }
            val list = mutableListOf<HadithEntry>()
            try {
                val root = JSONObject(readAssetText(context, "data/hadith-$safeCol-$safeLang.json"))
                val items = root.getJSONArray("items")
                for (i in 0 until items.length()) {
                    val o = items.getJSONObject(i)
                    list.add(
                        HadithEntry(
                            number = o.optInt("n", i + 1),
                            arabicNumber = o.optInt("an", i + 1),
                            text = o.optString("tx", "")
                        )
                    )
                }
            } catch (_: Exception) {}
            hadithCache[key] = list
            return list
        }
    }

    fun loadAdhkar(context: Context): Pair<List<CategoryMeta>, List<FullAdhkarItem>> {
        adhkarCache?.let { return it }
        return synchronized(this) {
            adhkarCache?.let { return@synchronized it }
            val categories = mutableListOf<CategoryMeta>()
            val items = mutableListOf<FullAdhkarItem>()
            try {
                val root = JSONObject(readAssetText(context, "data/adhkar.json"))
                val catObj = root.getJSONObject("categories")
                val keys = catObj.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    val meta = catObj.getJSONObject(id)
                    categories.add(CategoryMeta(id, meta.optString("labelAr", id), meta.optString("labelEn", id)))
                }
                val arr = root.getJSONArray("items")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    items.add(
                        FullAdhkarItem(
                            id = o.optString("id", "dhikr_$i"),
                            category = o.optString("category", "morning"),
                            arabic = o.optString("arabic", ""),
                            transliteration = o.optString("transliteration", ""),
                            meaningAr = o.optString("meaningAr", ""),
                            meaningEn = o.optString("meaningEn", ""),
                            reference = o.optString("reference", ""),
                            repeat = o.optInt("repeat", 1).coerceAtLeast(1)
                        )
                    )
                }
            } catch (_: Exception) {}
            val pair = categories to items
            adhkarCache = pair
            pair
        }
    }

    fun loadDuas(context: Context): Pair<List<CategoryMeta>, List<FullDuaItem>> {
        duasCache?.let { return it }
        return synchronized(this) {
            duasCache?.let { return@synchronized it }
            val categories = mutableListOf<CategoryMeta>()
            val items = mutableListOf<FullDuaItem>()
            try {
                val root = JSONObject(readAssetText(context, "data/duas.json"))
                val catObj = root.getJSONObject("categories")
                val keys = catObj.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    val meta = catObj.getJSONObject(id)
                    categories.add(CategoryMeta(id, meta.optString("labelAr", id), meta.optString("labelEn", id)))
                }
                val arr = root.getJSONArray("items")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    items.add(
                        FullDuaItem(
                            id = o.optString("id", "dua_$i"),
                            category = o.optString("category", "rabbana"),
                            titleAr = o.optString("titleAr", ""),
                            titleEn = o.optString("titleEn", ""),
                            arabic = o.optString("arabic", ""),
                            transliteration = o.optString("transliteration", ""),
                            meaningAr = o.optString("meaningAr", ""),
                            meaningEn = o.optString("meaningEn", ""),
                            reference = o.optString("reference", "")
                        )
                    )
                }
            } catch (_: Exception) {}
            val pair = categories to items
            duasCache = pair
            pair
        }
    }

    fun loadReciters(context: Context): List<ReciterInfo> {
        recitersCache?.let { return it }
        return synchronized(this) {
            recitersCache?.let { return@synchronized it }
            val list = mutableListOf<ReciterInfo>()
            try {
                val root = JSONObject(readAssetText(context, "data/reminders.json"))
                val arr = root.getJSONArray("reciters")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        ReciterInfo(
                            id = o.optString("id", ""),
                            nameAr = o.optString("nameAr", ""),
                            nameEn = o.optString("nameEn", ""),
                            styleAr = o.optString("styleAr", "مرتل"),
                            styleEn = o.optString("styleEn", "Murattal"),
                            surahBaseUrl = o.optString("surahBaseUrl", "")
                        )
                    )
                }
            } catch (_: Exception) {}
            recitersCache = list
            list
        }
    }

    fun loadProphets(context: Context): List<ProphetStoryItem> {
        prophetsCache?.let { return it }
        return synchronized(this) {
            prophetsCache?.let { return@synchronized it }
            val list = mutableListOf<ProphetStoryItem>()
            try {
                val root = JSONObject(readAssetText(context, "data/prophets.json"))
                val arr = root.getJSONArray("items")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    fun readStrings(key: String): List<String> {
                        val ja = o.optJSONArray(key) ?: return emptyList()
                        return (0 until ja.length()).mapNotNull { idx -> ja.optString(idx, "").takeIf { it.isNotBlank() } }
                    }
                    val chaptersList = mutableListOf<ProphetChapterItem>()
                    val chaptersArr = o.optJSONArray("chapters")
                    if (chaptersArr != null) {
                        for (c in 0 until chaptersArr.length()) {
                            val ch = chaptersArr.optJSONObject(c) ?: continue
                            val cpAr = ch.optJSONArray("paragraphsAr")?.let { ja ->
                                (0 until ja.length()).mapNotNull { idx -> ja.optString(idx, "").takeIf { it.isNotBlank() } }
                            } ?: emptyList()
                            val cpEn = ch.optJSONArray("paragraphsEn")?.let { ja ->
                                (0 until ja.length()).mapNotNull { idx -> ja.optString(idx, "").takeIf { it.isNotBlank() } }
                            } ?: emptyList()
                            chaptersList.add(
                                ProphetChapterItem(
                                    titleAr = ch.optString("titleAr", ""),
                                    titleEn = ch.optString("titleEn", ""),
                                    verseArabic = ch.optString("verseArabic", "").takeIf { it.isNotBlank() && it != "null" },
                                    verseRefAr = ch.optString("verseRefAr", "").takeIf { it.isNotBlank() && it != "null" },
                                    verseRefEn = ch.optString("verseRefEn", "").takeIf { it.isNotBlank() && it != "null" },
                                    paragraphsAr = cpAr,
                                    paragraphsEn = cpEn
                                )
                            )
                        }
                    }
                    val assetName = o.optString("imageAsset", "").takeIf { it.isNotBlank() && it != "null" }
                    list.add(
                        ProphetStoryItem(
                            id = o.optString("id", "prophet_$i"),
                            order = o.optInt("order", i + 1),
                            era = o.optString("era", "ancient"),
                            nameAr = o.optString("nameAr", ""),
                            nameEn = o.optString("nameEn", ""),
                            titleAr = o.optString("titleAr", ""),
                            titleEn = o.optString("titleEn", ""),
                            surahRefAr = o.optString("surahRefAr", ""),
                            surahRefEn = o.optString("surahRefEn", ""),
                            verseArabic = o.optString("verseArabic", ""),
                            verseTranslationEn = o.optString("verseTranslationEn", ""),
                            imageAsset = assetName,
                            cropFrame = o.optBoolean("cropFrame", false),
                            emblemSymbol = o.optString("emblemSymbol", "۞"),
                            captionAr = o.optString("captionAr", ""),
                            captionEn = o.optString("captionEn", ""),
                            readMinutes = o.optInt("readMinutes", 8),
                            summaryAr = o.optString("summaryAr", ""),
                            summaryEn = o.optString("summaryEn", ""),
                            chapters = chaptersList,
                            paragraphsAr = readStrings("paragraphsAr"),
                            paragraphsEn = readStrings("paragraphsEn"),
                            lessonsAr = readStrings("lessonsAr"),
                            lessonsEn = readStrings("lessonsEn")
                        )
                    )
                }
            } catch (_: Exception) {}
            prophetsCache = list
            list
        }
    }
}
