package com.islami.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islami.app.data.AppState
import com.islami.app.data.OfflineAssetsLoader
import com.islami.app.data.PrayerMath
import com.islami.app.data.QuranAudioManager
import com.islami.app.domain.MushafBookPaginator
import com.islami.app.sensors.NativeTasmeeHelper
import com.islami.app.sensors.QiblaCompassSensor
import com.islami.app.ui.components.IslamiCard
import com.islami.app.ui.components.SelectablePill
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun QuranNativeSection(
    state: AppState,
    onSelectReciter: (String) -> Unit,
    onUpdateLastRead: (Int, Int) -> Unit,
    onToggleBookmark: (String) -> Unit
) {
    val context = LocalContext.current
    val isAr = state.isAr
    val surahs = remember { OfflineAssetsLoader.loadQuran(context) }
    val reciters = remember { OfflineAssetsLoader.loadReciters(context) }
    val audioState by QuranAudioManager.audioState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var search by remember { mutableStateOf("") }
    var showBookmarksOnly by remember { mutableStateOf(false) }
    var openSurahNumber by remember { mutableIntStateOf(0) }
    var mushafBookMode by remember { mutableStateOf(true) }
    var downloadTick by remember { mutableIntStateOf(0) }
    var downloadingSurah by remember { mutableIntStateOf(0) }

    val selectedReciter = reciters.firstOrNull { it.id == state.selectedReciterId } ?: reciters.firstOrNull()

    BackHandler(enabled = openSurahNumber != 0) {
        openSurahNumber = 0
    }

    if (surahs.isEmpty()) {
        IslamiCard {
            Text(
                if (isAr) "ملف المصحف المحلي غير موجود في حزمة التطبيق."
                else "Local Quran bundle is missing from app assets.",
                fontWeight = FontWeight.Bold
            )
            Text(
                if (isAr) "يعمل التطبيق محلياً بالكامل بتقنيات Android Native دون الحاجة للاتصال بالإنترنت."
                else "The app runs 100% natively offline on Android.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val openSurah = surahs.firstOrNull { it.number == openSurahNumber }
    if (openSurah != null) {
        val isDownloaded = remember(openSurah.number, selectedReciter?.id, downloadTick) {
            selectedReciter != null && QuranAudioManager.isDownloaded(context, selectedReciter.id, openSurah.number)
        }
        val thisKey = selectedReciter?.let { "${it.id}:${openSurah.number}" }
        val playingThis = audioState.isPlaying && audioState.currentKey == thisKey
        val bufferingThis = audioState.isBuffering && audioState.currentKey == thisKey

        IslamiCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { openSurahNumber = 0 }) {
                    Text(if (isAr) "قائمة السور" else "All Surahs")
                }
                Text(
                    if (isAr) "${openSurah.number}. ${openSurah.nameAr}" else "${openSurah.number}. ${openSurah.nameEn}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                "${openSurah.englishTranslation} • ${openSurah.ayahCount} " +
                    if (isAr) "آية • ${if (openSurah.revelationType == "Meccan") "مكية" else "مدنية"}"
                    else "ayahs • ${openSurah.revelationType}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectablePill(
                    label = if (isAr) "وضع المصحف (صفحات)" else "Mushaf Pages",
                    selected = mushafBookMode,
                    onClick = { mushafBookMode = true },
                    modifier = Modifier.weight(1f)
                )
                SelectablePill(
                    label = if (isAr) "قائمة الآيات" else "Ayah List",
                    selected = !mushafBookMode,
                    onClick = { mushafBookMode = false },
                    modifier = Modifier.weight(1f)
                )
            }

            if (selectedReciter != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (playingThis || bufferingThis) {
                                QuranAudioManager.stop()
                            } else {
                                QuranAudioManager.playSurah(context, selectedReciter, openSurah.number) { _, _, err ->
                                    if (err != null) {
                                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            when {
                                bufferingThis -> if (isAr) "جارٍ التحضير..." else "Buffering..."
                                playingThis -> if (isAr) "إيقاف التلاوة" else "Stop"
                                isDownloaded -> if (isAr) "تشغيل محلياً" else "Play Offline"
                                else -> if (isAr) "تشغيل السورة (Media3)" else "Play Surah (Media3)"
                            }
                        )
                    }
                    OutlinedButton(
                        enabled = downloadingSurah == 0 && !isDownloaded,
                        onClick = {
                            downloadingSurah = openSurah.number
                            QuranAudioManager.downloadSurah(context, selectedReciter, openSurah.number) { ok, err ->
                                downloadingSurah = 0
                                downloadTick++
                                val msg = if (ok) {
                                    if (isAr) "تم حفظ السورة للعمل بدون إنترنت" else "Surah saved offline"
                                } else {
                                    err ?: (if (isAr) "تعذر التحميل" else "Download failed")
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text(
                            when {
                                isDownloaded -> if (isAr) "✓ محفوظة" else "✓ Saved"
                                downloadingSurah == openSurah.number -> if (isAr) "جارٍ..." else "Saving..."
                                else -> if (isAr) "تحميل" else "Save"
                            }
                        )
                    }
                }
            }
        }

        if (mushafBookMode) {
            val mushafPages = remember(openSurah.number) { MushafBookPaginator.groupSurahIntoMushafPages(openSurah) }
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { mushafPages.size.coerceAtLeast(1) })
            val borderGold = Color(0xFFB0893E)
            val accentColor = MaterialTheme.colorScheme.primary

            if (mushafPages.isNotEmpty()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { idx ->
                    val page = mushafPages[idx]
                    val combinedAyahs = remember(page) {
                        buildString {
                            page.ayahs.forEach { ayah ->
                                append(ayah.text)
                                append(" ﴿${ayah.numberInSurah}﴾ ")
                            }
                        }.trim()
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(2.dp, borderGold.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isAr) openSurah.nameAr else openSurah.nameEn,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                                Text(
                                    text = if (isAr) "الجزء ${page.juzNumber} • صفحة المصحف ${page.mushafPageNumber}"
                                    else "Juz ${page.juzNumber} • Page ${page.mushafPageNumber}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(color = borderGold.copy(alpha = 0.4f))

                            if (idx == 0 && openSurah.number != 1 && openSurah.number != 9) {
                                Text(
                                    "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Text(
                                text = combinedAyahs,
                                fontSize = 20.sp,
                                lineHeight = 36.sp,
                                textAlign = TextAlign.Justify,
                                modifier = Modifier.fillMaxWidth()
                            )

                            HorizontalDivider(color = borderGold.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { scope.launch { pagerState.animateScrollToPage((idx - 1).coerceAtLeast(0)) } },
                                    enabled = idx > 0
                                ) { Text(if (isAr) "السابقة" else "Prev", fontSize = 11.sp) }

                                Text(
                                    text = if (isAr) "${idx + 1} / ${mushafPages.size}" else "${idx + 1} / ${mushafPages.size}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )

                                OutlinedButton(
                                    onClick = { scope.launch { pagerState.animateScrollToPage((idx + 1).coerceAtMost(mushafPages.lastIndex)) } },
                                    enabled = idx < mushafPages.lastIndex
                                ) { Text(if (isAr) "التالية" else "Next", fontSize = 11.sp) }
                            }
                        }
                    }
                }
            }
        } else {
            if (openSurah.number != 1 && openSurah.number != 9) {
                Text(
                    "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
            }

            openSurah.ayahs.forEach { ayah ->
                val bmKey = "${openSurah.number}:${ayah.numberInSurah}"
                val bookmarked = bmKey in state.bookmarkedAyahs
                IslamiCard(onClick = { onUpdateLastRead(openSurah.number, ayah.numberInSurah) }) {
                    Text(ayah.text, fontSize = 20.sp, lineHeight = 34.sp, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (isAr) "آية ${ayah.numberInSurah} • جزء ${ayah.juz} • ص ${ayah.page}"
                            else "Ayah ${ayah.numberInSurah} • Juz ${ayah.juz} • p.${ayah.page}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { onToggleBookmark(bmKey) }) {
                            Text(if (bookmarked) (if (isAr) "★ محفوظة" else "★ Saved") else (if (isAr) "☆ حفظ" else "☆ Bookmark"), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        return
    }

    IslamiCard {
        Text(
            if (isAr) "القرآن الكريم كاملاً (١١٤ سورة دون إنترنت)" else "Complete Quran (114 Surahs Offline)",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Text(
            if (isAr) "آخر قراءة: سورة رقم ${state.lastReadSurah} — آية ${state.lastReadAyah} • العلامات: ${state.bookmarkedAyahs.size}"
            else "Last read: Surah ${state.lastReadSurah}, Ayah ${state.lastReadAyah} • Bookmarks: ${state.bookmarkedAyahs.size}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = { openSurahNumber = state.lastReadSurah }, modifier = Modifier.fillMaxWidth()) {
            Text(if (isAr) "متابعة القراءة" else "Continue Reading")
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectablePill(
                label = if (isAr) "كل السور (١١٤)" else "All Surahs (114)",
                selected = !showBookmarksOnly,
                onClick = { showBookmarksOnly = false },
                modifier = Modifier.weight(1f)
            )
            SelectablePill(
                label = if (isAr) "المحفوظة (${state.bookmarkedAyahs.size})" else "Bookmarks (${state.bookmarkedAyahs.size})",
                selected = showBookmarksOnly,
                onClick = { showBookmarksOnly = true },
                modifier = Modifier.weight(1f)
            )
        }
        if (reciters.isNotEmpty()) {
            Text(if (isAr) "القارئ:" else "Reciter:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                reciters.forEach { rec ->
                    SelectablePill(
                        label = rec.label(isAr),
                        selected = rec.id == state.selectedReciterId,
                        onClick = { onSelectReciter(rec.id) }
                    )
                }
            }
        }
        if (!showBookmarksOnly) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text(if (isAr) "ابحث عن سورة..." else "Search surah...") },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showBookmarksOnly) {
        val bookmarkedEntries = remember(surahs, state.bookmarkedAyahs) {
            state.bookmarkedAyahs.mapNotNull { key ->
                val parts = key.split(":")
                val sNum = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                val aNum = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
                val surah = surahs.firstOrNull { it.number == sNum } ?: return@mapNotNull null
                val ayah = surah.ayahs.firstOrNull { it.numberInSurah == aNum } ?: return@mapNotNull null
                Triple(key, surah, ayah)
            }.sortedWith(compareBy({ it.second.number }, { it.third.numberInSurah }))
        }

        if (bookmarkedEntries.isEmpty()) {
            IslamiCard {
                Text(
                    if (isAr) "لا توجد آيات محفوظة بعد. اضغط ☆ حفظ بجانب أي آية لإضافتها هنا."
                    else "No bookmarked ayahs yet. Tap ☆ Bookmark inside any Surah.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            bookmarkedEntries.forEach { (key, surah, ayah) ->
                IslamiCard(onClick = {
                    onUpdateLastRead(surah.number, ayah.numberInSurah)
                    openSurahNumber = surah.number
                }) {
                    Text(
                        if (isAr) "${surah.nameAr} • آية ${ayah.numberInSurah}" else "${surah.nameEn} • Ayah ${ayah.numberInSurah}",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(ayah.text, fontSize = 18.sp, lineHeight = 30.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onUpdateLastRead(surah.number, ayah.numberInSurah)
                                openSurahNumber = surah.number
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "فتح السورة" else "Open Surah", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = { onToggleBookmark(key) }) {
                            Text(if (isAr) "إزالة" else "Remove", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        return
    }

    val filtered = remember(surahs, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) surahs else surahs.filter {
            it.nameAr.contains(q) || it.nameEn.lowercase().contains(q) || it.number.toString() == q
        }
    }

    filtered.forEach { s ->
        val cached = selectedReciter != null && QuranAudioManager.isDownloaded(context, selectedReciter.id, s.number)
        IslamiCard(onClick = { openSurahNumber = s.number }) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${s.number}. ${if (isAr) s.nameAr else s.nameEn}", fontWeight = FontWeight.Bold)
                    Text("${s.englishTranslation} • ${s.ayahCount} " + if (isAr) "آية" else "ayahs", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (cached) (if (isAr) "محلي ✓" else "Offline ✓") else (if (isAr) "اقرأ" else "Read"),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun HadithLibrarySection(
    state: AppState,
    onSelectCollection: (String) -> Unit
) {
    val context = LocalContext.current
    val isAr = state.isAr
    var search by remember { mutableStateOf("") }
    val items = remember(state.hadithCollection, state.language) {
        OfflineAssetsLoader.loadHadiths(context, state.hadithCollection, state.language)
    }
    val filtered = remember(items, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) items else items.filter { it.text.lowercase().contains(q) || it.number.toString() == q }
    }

    IslamiCard {
        Text(if (isAr) "الأحاديث النبوية الشريفة (دون إنترنت)" else "Prophetic Hadiths (Offline)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectablePill(
                label = if (isAr) "الأربعين النووية (٤٢)" else "40 Nawawi (42)",
                selected = state.hadithCollection == "nawawi",
                onClick = { onSelectCollection("nawawi") },
                modifier = Modifier.weight(1f)
            )
            SelectablePill(
                label = if (isAr) "الأحاديث القدسية (٤٠)" else "40 Qudsi (40)",
                selected = state.hadithCollection == "qudsi",
                onClick = { onSelectCollection("qudsi") },
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text(if (isAr) "ابحث في الأحاديث..." else "Search hadiths...") },
            modifier = Modifier.fillMaxWidth()
        )
    }

    filtered.forEach { h ->
        IslamiCard {
            Text(if (isAr) "حديث رقم ${h.number}" else "Hadith #${h.number}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(h.text, fontSize = 15.sp, lineHeight = 26.sp)
        }
    }
}

@Composable
fun FullAdhkarSection(
    state: AppState,
    onIncrementAdhkar: (String, Int) -> Unit
) {
    val context = LocalContext.current
    val isAr = state.isAr
    val (categories, items) = remember { OfflineAssetsLoader.loadAdhkar(context) }
    var selectedCat by remember { mutableStateOf(categories.firstOrNull()?.id ?: "morning") }

    if (categories.isNotEmpty()) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { cat ->
                SelectablePill(label = cat.label(isAr), selected = cat.id == selectedCat, onClick = { selectedCat = cat.id })
            }
        }
    }

    items.filter { it.category == selectedCat }.forEach { d ->
        val count = state.adhkarCounts[d.id] ?: 0
        IslamiCard(onClick = { onIncrementAdhkar(d.id, d.repeat) }) {
            Text(d.arabic, fontSize = 18.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium)
            if (!isAr && d.transliteration.isNotEmpty()) {
                Text(d.transliteration, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (isAr) d.meaningAr else d.meaningEn, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(d.reference, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$count / ${d.repeat}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun FullDuasSection(state: AppState) {
    val context = LocalContext.current
    val isAr = state.isAr
    val (categories, items) = remember { OfflineAssetsLoader.loadDuas(context) }
    var selectedCat by remember { mutableStateOf(categories.firstOrNull()?.id ?: "rabbana") }

    if (categories.isNotEmpty()) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { cat ->
                SelectablePill(label = cat.label(isAr), selected = cat.id == selectedCat, onClick = { selectedCat = cat.id })
            }
        }
    }

    items.filter { it.category == selectedCat }.forEach { d ->
        IslamiCard {
            Text(if (isAr) d.titleAr else d.titleEn, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(d.arabic, fontSize = 18.sp, lineHeight = 30.sp)
            if (!isAr && d.transliteration.isNotEmpty()) {
                Text(d.transliteration, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (isAr) d.meaningAr else d.meaningEn, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(d.reference, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun QiblaCompassSection(state: AppState) {
    val context = LocalContext.current
    val isAr = state.isAr
    var heading by remember { mutableFloatStateOf(0f) }
    val sensor = remember { QiblaCompassSensor(context) { heading = it } }
    val qiblaBearing = remember(state.location) {
        PrayerMath.calculateQiblaBearing(state.location.lat, state.location.lng).toFloat()
    }
    val distKm = remember(state.location) {
        PrayerMath.calculateDistanceToMakkahKm(state.location.lat, state.location.lng)
    }

    DisposableEffect(Unit) {
        sensor.start()
        onDispose { sensor.stop() }
    }

    val delta = ((qiblaBearing - heading + 540f) % 360f) - 180f
    val aligned = kotlin.math.abs(delta) <= 8f
    val primary = MaterialTheme.colorScheme.primary
    val gold = Color(0xFFB58C35)

    IslamiCard {
        Text(
            if (isAr) "اتجاه القبلة المباشر (${state.location.cityAr})" else "Live Qibla Compass (${state.location.cityAr})",
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp
        )
        Text(
            if (isAr) "الزاوية نحو الكعبة: %.1f° • المسافة: %.0f كم".format(qiblaBearing, distKm)
            else "Bearing: %.1f° • Distance: %.0f km".format(qiblaBearing, distKm),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!sensor.isAvailable) {
            Text(
                if (isAr) "جهازك لا يحتوي على مستشعر بوصلة. يمكنك الاعتماد على زاوية القبلة أعلاه."
                else "No compass sensor detected on this device. Use the numeric bearing above.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error
            )
        }
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(220.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 12f
                drawCircle(color = if (aligned) primary.copy(alpha = 0.14f) else Color.Gray.copy(alpha = 0.08f), radius = radius, center = center)
                drawCircle(color = if (aligned) primary else Color.Gray.copy(alpha = 0.45f), radius = radius, center = center, style = Stroke(width = 6f))
                val angleRad = Math.toRadians((delta - 90f).toDouble())
                val tip = Offset(
                    center.x + (radius - 20f) * cos(angleRad).toFloat(),
                    center.y + (radius - 20f) * sin(angleRad).toFloat()
                )
                drawLine(color = if (aligned) primary else gold, start = center, end = tip, strokeWidth = 10f)
                drawCircle(color = if (aligned) primary else gold, radius = 14f, center = tip)
                drawCircle(color = primary, radius = 10f, center = center)
            }
        }
        Text(
            text = when {
                aligned -> if (isAr) "أنت متجه الآن نحو القبلة ✓" else "You are facing the Qibla ✓"
                delta > 0 -> if (isAr) "استدر يميناً %.0f°".format(delta) else "Turn right %.0f°".format(delta)
                else -> if (isAr) "استدر يساراً %.0f°".format(-delta) else "Turn left %.0f°".format(-delta)
            },
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = if (aligned) primary else gold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun TasmeeNativeSection(state: AppState) {
    val context = LocalContext.current
    val isAr = state.isAr
    val surahs = remember { OfflineAssetsLoader.loadQuran(context) }
    var targetSurahNum by remember { mutableIntStateOf(1) }
    val targetSurah = surahs.firstOrNull { it.number == targetSurahNum } ?: surahs.firstOrNull()
    var ayahIdx by remember { mutableIntStateOf(0) }
    val targetAyah = targetSurah?.ayahs?.getOrNull(ayahIdx)
    var spokenText by remember { mutableStateOf("") }
    var score by remember { mutableIntStateOf(-1) }
    var listening by remember { mutableStateOf(false) }
    var activeRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, if (isAr) "يرجى منح إذن الميكروفون للتسميع" else "Grant microphone permission for Tasmee", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecognizer?.destroy()
            activeRecognizer = null
        }
    }

    IslamiCard {
        Text(if (isAr) "التسميع الصوتي الأصلي" else "Native Quran Tasmee", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(
            if (isAr) "يعمل عبر محرك التعرف الصوتي الأصلي لنظام Android (SpeechRecognizer)."
            else "Powered natively by Android SpeechRecognizer.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (surahs.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 112, 113, 114, 108, 103).forEach { num ->
                    val s = surahs.firstOrNull { it.number == num }
                    if (s != null) {
                        SelectablePill(
                            label = if (isAr) s.nameAr else s.nameEn,
                            selected = targetSurahNum == num,
                            onClick = {
                                targetSurahNum = num
                                ayahIdx = 0
                                spokenText = ""
                                score = -1
                            }
                        )
                    }
                }
            }
        }
        targetAyah?.let { a ->
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(14.dp)
            ) {
                Text(a.text, fontSize = 20.sp, lineHeight = 32.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (listening) {
                            activeRecognizer?.stopListening()
                            listening = false
                            return@Button
                        }
                        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (!hasPerm) {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            return@Button
                        }
                        spokenText = ""
                        score = -1
                        listening = true
                        activeRecognizer?.destroy()
                        activeRecognizer = NativeTasmeeHelper.startListening(
                            context = context,
                            onPartial = { spokenText = it },
                            onFinal = { text ->
                                listening = false
                                spokenText = text
                                score = NativeTasmeeHelper.scoreMatchPercent(a.text, text)
                            },
                            onError = {
                                listening = false
                                Toast.makeText(context, if (isAr) "تعذر التعرف على الصوت، حاول مجدداً" else "Could not recognize speech", Toast.LENGTH_SHORT).show()
                            }
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (listening) (if (isAr) "إيقاف الاستماع" else "Stop") else (if (isAr) "ابدأ التسميع" else "Start Reciting"))
                }
                OutlinedButton(
                    onClick = {
                        val size = targetSurah.ayahs.size
                        ayahIdx = if (size > 0) (ayahIdx + 1) % size else 0
                        spokenText = ""
                        score = -1
                    }
                ) {
                    Text(if (isAr) "الآية التالية" else "Next")
                }
            }
            if (spokenText.isNotEmpty()) {
                Text(if (isAr) "ما قرأته: $spokenText" else "Heard: $spokenText", fontSize = 13.sp)
            }
            if (score >= 0) {
                Text(
                    if (isAr) "نسبة التطابق: $score%" else "Match score: $score%",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (score >= 70) MaterialTheme.colorScheme.primary else Color(0xFFB58C35)
                )
            }
        }
    }
}
