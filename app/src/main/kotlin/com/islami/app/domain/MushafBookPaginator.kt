package com.islami.app.domain

import com.islami.app.data.AyahData
import com.islami.app.data.ProphetChapterItem
import com.islami.app.data.ProphetStoryItem
import com.islami.app.data.SurahData

data class MushafStoryBook(
    val pages: List<BookPage>,
    val chapterStartPages: List<Int>
)

sealed interface BookPage {
    data object Cover : BookPage
    data class ChapterSlice(
        val chapterIndex: Int,
        val totalChapters: Int,
        val chapter: ProphetChapterItem,
        val paragraphs: List<String>,
        val showBannerAndVerse: Boolean
    ) : BookPage
    data class Lessons(val lessons: List<String>) : BookPage
}

data class MushafQuranPage(
    val mushafPageNumber: Int,
    val juzNumber: Int,
    val ayahs: List<AyahData>
)

object MushafBookPaginator {

    fun splitParagraphSafely(text: String, maxChars: Int): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.length <= maxChars) return listOf(trimmed)
        val result = mutableListOf<String>()
        var remaining = trimmed
        while (remaining.length > maxChars) {
            var cut = remaining.lastIndexOf('.', maxChars)
            if (cut < maxChars / 2) cut = remaining.lastIndexOf('،', maxChars)
            if (cut < maxChars / 2) cut = remaining.lastIndexOf(' ', maxChars)
            if (cut < maxChars / 3) cut = maxChars
            result.add(remaining.substring(0, cut + 1).trim())
            remaining = remaining.substring(cut + 1).trim()
        }
        if (remaining.isNotEmpty()) result.add(remaining)
        return result
    }

    fun buildStoryBook(story: ProphetStoryItem, isAr: Boolean): MushafStoryBook {
        val pages = mutableListOf<BookPage>(BookPage.Cover)
        val chapterStartPages = mutableListOf<Int>()

        if (story.chapters.isNotEmpty()) {
            story.chapters.forEachIndexed { cIdx, ch ->
                chapterStartPages.add(pages.size)
                val rawParas = if (isAr) ch.paragraphsAr else ch.paragraphsEn
                val hasVerse = !ch.verseArabic.isNullOrBlank()
                val firstBudget = if (hasVerse) 300 else 420
                val contBudget = 450

                val expanded = rawParas.flatMap { splitParagraphSafely(it, contBudget) }
                val slices = mutableListOf<List<String>>()
                var current = mutableListOf<String>()
                var currentChars = 0

                for (piece in expanded) {
                    val budget = if (slices.isEmpty()) firstBudget else contBudget
                    val nextChars = currentChars + (if (current.isNotEmpty()) 16 else 0) + piece.length
                    if (current.isNotEmpty() && nextChars > budget) {
                        slices.add(current)
                        current = mutableListOf(piece)
                        currentChars = piece.length
                    } else {
                        current.add(piece)
                        currentChars = nextChars
                    }
                }
                if (current.isNotEmpty()) slices.add(current)
                if (slices.isEmpty()) slices.add(emptyList())

                slices.forEachIndexed { sIdx, slice ->
                    pages.add(
                        BookPage.ChapterSlice(
                            chapterIndex = cIdx,
                            totalChapters = story.chapters.size,
                            chapter = ch,
                            paragraphs = slice,
                            showBannerAndVerse = sIdx == 0
                        )
                    )
                }
            }
        } else {
            val rawParas = if (isAr) story.paragraphsAr else story.paragraphsEn
            val fallbackChapter = ProphetChapterItem(
                titleAr = story.titleAr,
                titleEn = story.titleEn,
                verseArabic = story.verseArabic,
                verseRefAr = story.surahRefAr,
                verseRefEn = story.surahRefEn,
                paragraphsAr = story.paragraphsAr,
                paragraphsEn = story.paragraphsEn
            )
            rawParas.chunked(2).forEachIndexed { sIdx, chunk ->
                pages.add(
                    BookPage.ChapterSlice(
                        chapterIndex = 0,
                        totalChapters = 1,
                        chapter = fallbackChapter,
                        paragraphs = chunk,
                        showBannerAndVerse = sIdx == 0
                    )
                )
            }
        }

        val lessons = if (isAr) story.lessonsAr else story.lessonsEn
        if (lessons.isNotEmpty()) {
            pages.add(BookPage.Lessons(lessons))
        }

        return MushafStoryBook(pages = pages, chapterStartPages = chapterStartPages)
    }

    fun groupSurahIntoMushafPages(surah: SurahData): List<MushafQuranPage> {
        if (surah.ayahs.isEmpty()) return emptyList()
        return surah.ayahs
            .groupBy { it.page.coerceAtLeast(1) }
            .toSortedMap()
            .map { (pageNum, list) ->
                MushafQuranPage(
                    mushafPageNumber = pageNum,
                    juzNumber = list.firstOrNull()?.juz?.coerceAtLeast(1) ?: 1,
                    ayahs = list
                )
            }
    }
}
