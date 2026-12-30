package com.islami.app.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.islami.app.data.AppState
import com.islami.app.data.NavRoute
import com.islami.app.data.OfflineAssetsLoader
import com.islami.app.data.PrayerMath
import com.islami.app.data.ProphetStoryItem
import com.islami.app.data.SpiritSubTab
import com.islami.app.domain.BookPage
import com.islami.app.domain.IslamicCalculatorEngine
import com.islami.app.domain.MushafBookPaginator
import com.islami.app.ui.components.IslamiCard
import com.islami.app.ui.components.SectionHeader
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max

@Composable
fun TodayScreen(
    state: AppState,
    onNavigate: (NavRoute, SpiritSubTab?) -> Unit,
    onTogglePrayerLog: (String) -> Unit
) {
    val context = LocalContext.current
    val isAr = state.isAr
    val todayCal = remember { Calendar.getInstance() }
    val todayTimes = remember(state.location) {
        PrayerMath.calculate(todayCal, state.location.lat, state.location.lng, state.location.method)
    }
    val next = PrayerMath.nextPrayer(todayTimes, System.currentTimeMillis())
    val hijriToday = remember {
        IslamicCalculatorEngine.gregorianToHijri(
            todayCal.get(Calendar.YEAR),
            todayCal.get(Calendar.MONTH) + 1,
            todayCal.get(Calendar.DAY_OF_MONTH)
        )
    }
    val ramadanText = remember(hijriToday, isAr) {
        val hMonth = hijriToday.month
        val hDay = hijriToday.day
        if (hMonth == 9) {
            if (isAr) "اليوم $hDay من شهر رمضان المبارك" else "Day $hDay of Ramadan Mubarak"
        } else {
            val monthsLeft = if (hMonth < 9) 9 - hMonth else 12 - hMonth + 9
            val daysRemaining = ((monthsLeft * 29.53) - hDay).toInt().coerceAtLeast(1)
            if (isAr) "متبقٍ على رمضان حوالي $daysRemaining يوماً" else "Approx. $daysRemaining days until Ramadan"
        }
    }
    val prophets = remember(context) { OfflineAssetsLoader.loadProphets(context) }
    val featuredProphets = remember(prophets) {
        val withImages = prophets.filter { it.imageAsset != null }
        if (withImages.isNotEmpty()) withImages.take(3) else prophets.take(3)
    }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = if (isAr) "السلام عليكم ورحمة الله" else "Peace be upon you",
            subtitle = if (isAr) {
                "ملخص يومك الروحي والمعرفي • ${state.location.cityAr}"
            } else {
                "Your spiritual & learning overview • ${state.location.cityAr}"
            }
        )

        IslamiCard(onClick = { onNavigate(NavRoute.SPIRITUALITY, SpiritSubTab.PRAYERS) }) {
            Text(
                if (isAr) "الصلاة القادمة" else "Next Prayer",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    PrayerMath.prayerLabelAr(next.first),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    PrayerMath.formatTime(next.second),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                if (isAr) "اضغط لعرض المواقيت الكاملة والقبلة" else "Tap for full schedule & Qibla",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IslamiCard(onClick = { onNavigate(NavRoute.CALCULATOR, null) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isAr) "العدّاد الرمضاني والتقويم الهجري" else "Ramadan & Hijri Calendar",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        ramadanText,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    "${hijriToday.day}/${hijriToday.month}/${hijriToday.year}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        IslamiCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isAr) "متابعة صلوات اليوم (${state.prayersLogged.size} / 5)" else "Today's Prayers (${state.prayersLogged.size} / 5)",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (isAr) "الكل" else "Details",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onNavigate(NavRoute.SPIRITUALITY, SpiritSubTab.PRAYERS) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "fajr" to (if (isAr) "الفجر" else "Fajr"),
                    "dhuhr" to (if (isAr) "الظهر" else "Dhuhr"),
                    "asr" to (if (isAr) "العصر" else "Asr"),
                    "maghrib" to (if (isAr) "المغرب" else "Maghrib"),
                    "isha" to (if (isAr) "العشاء" else "Isha")
                ).forEach { (key, label) ->
                    val done = key in state.prayersLogged
                    FilterChip(
                        selected = done,
                        onClick = { onTogglePrayerLog(key) },
                        label = { Text(if (done) "$label ✓" else label, fontSize = 12.sp) }
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IslamiCard(
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(NavRoute.SPIRITUALITY, SpiritSubTab.QURAN) }
            ) {
                Text(
                    if (isAr) "القرآن الكريم" else "Holy Quran",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (isAr) "سورة ${state.lastReadSurah} • آية ${state.lastReadAyah}" else "S.${state.lastReadSurah}:${state.lastReadAyah}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IslamiCard(
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(NavRoute.PROPHETS, null) }
            ) {
                Text(
                    if (isAr) "قصص الأنبياء" else "Prophet Stories",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${state.readProphetIds.size} / ${prophets.size}",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Islamic Calculator shortcut card
        IslamiCard(onClick = { onNavigate(NavRoute.CALCULATOR, null) }) {
            Text(
                if (isAr) "الحاسبة الإسلامية" else "Islamic Calculator",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                if (isAr) {
                    "حساب الزكاة، تقسيم المواريث الشرعية، الفطرة والفدية والكفارة، والثلث الأخير من الليل."
                } else {
                    "Zakat al-Mal, Fara'id inheritance, Fitr/Fidyah/Kaffarah, and Last Third of the Night."
                },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = { onNavigate(NavRoute.CALCULATOR, null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isAr) "فتح الحاسبة الإسلامية" else "Open Islamic Calculator")
            }
        }

        if (featuredProphets.isNotEmpty()) {
            IslamiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isAr) "مختارات من قصص الأنبياء" else "Featured Prophet Stories",
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (isAr) "عرض الكل" else "View all",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onNavigate(NavRoute.PROPHETS, null) }
                    )
                }
                featuredProphets.forEach { story ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onNavigate(NavRoute.PROPHETS, null) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProphetArtworkThumbnail(
                            story = story,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (isAr) story.nameAr else story.nameEn,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                if (isAr) story.titleAr else story.titleEn,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onNavigate(NavRoute.SPIRITUALITY, SpiritSubTab.SALAWAT) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text(if (isAr) "الصلاة على النبي ﷺ" else "Salawat", fontSize = 12.sp) }
            OutlinedButton(
                onClick = { onNavigate(NavRoute.SPIRITUALITY, SpiritSubTab.TASBIH) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text(if (isAr) "المسبحة" else "Tasbih", fontSize = 12.sp) }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onNavigate(NavRoute.SPIRITUALITY, SpiritSubTab.ADHAN) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text(if (isAr) "أصوات الأذان" else "Adhan Voices", fontSize = 12.sp) }
            OutlinedButton(
                onClick = { onNavigate(NavRoute.REMINDERS, null) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text(if (isAr) "إعدادات المنبهات" else "Alarms", fontSize = 12.sp) }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun loadAssetBitmap(context: android.content.Context, assetName: String?): ImageBitmap? {
    if (assetName.isNullOrBlank()) return null
    return try {
        context.assets.open("prophets/$assetName").use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun ProphetArtworkThumbnail(
    story: ProphetStoryItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap = remember(story.imageAsset) { loadAssetBitmap(context, story.imageAsset) }
    if (bitmap != null) {
        Box(modifier = modifier.background(Color(0xFF1A2A24))) {
            Image(
                bitmap = bitmap,
                contentDescription = story.captionAr,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (story.cropFrame) {
                            scaleX = 1.24f
                            scaleY = 1.24f
                        }
                    }
            )
        }
    } else {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF145A47), Color(0xFF1E3E33), Color(0xFF3E3219))
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = story.emblemSymbol,
                fontSize = 28.sp,
                color = Color(0xFFDFBC6E)
            )
        }
    }
}

@Composable
fun IslamicCalculatorScreen(state: AppState) {
    val isAr = state.isAr
    var activeTab by remember { mutableIntStateOf(0) }
    var tabHistory by remember { mutableStateOf<List<Int>>(emptyList()) }
    val fmt = remember { DecimalFormat("#,##0.00") }

    BackHandler(enabled = tabHistory.isNotEmpty()) {
        activeTab = tabHistory.last()
        tabHistory = tabHistory.dropLast(1)
    }

    val tabs = if (isAr) {
        listOf("الزكاة", "المواريث", "الفطرة والكفارة", "الهجري وقيام الليل")
    } else {
        listOf("Zakat", "Inheritance", "Fitr & Kaffarah", "Hijri & Night")
    }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = if (isAr) "الحاسبة الإسلامية" else "Islamic Calculator",
            subtitle = if (isAr) {
                "حسابات شرعية دقيقة دون إنترنت — الزكاة، الفرائض، الكفارة، والتقويم"
            } else {
                "Offline Islamic calculations for Zakat, Fara'id, Kaffarah, and calendar"
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = {
                        if (activeTab != idx) {
                            tabHistory = (tabHistory + activeTab).takeLast(20)
                            activeTab = idx
                        }
                    },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        when (activeTab) {
            0 -> ZakatCalculatorSection(isAr = isAr, fmt = fmt)
            1 -> InheritanceCalculatorSection(isAr = isAr, fmt = fmt)
            2 -> ObligationsCalculatorSection(isAr = isAr, fmt = fmt)
            else -> HijriAndNightSection(state = state, isAr = isAr)
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ZakatCalculatorSection(isAr: Boolean, fmt: DecimalFormat) {
    var goldPrice by remember { mutableStateOf("4000") }
    var silverPrice by remember { mutableStateOf("50") }
    var cash by remember { mutableStateOf("") }
    var gold24 by remember { mutableStateOf("") }
    var gold21 by remember { mutableStateOf("") }
    var gold18 by remember { mutableStateOf("") }
    var silverGrams by remember { mutableStateOf("") }
    var investments by remember { mutableStateOf("") }
    var debts by remember { mutableStateOf("") }
    var useGoldNisab by remember { mutableStateOf(true) }

    val result = IslamicCalculatorEngine.calculateZakat(
        goldPricePerGram = goldPrice.toDoubleOrNull() ?: 0.0,
        silverPricePerGram = silverPrice.toDoubleOrNull() ?: 0.0,
        cashSavings = cash.toDoubleOrNull() ?: 0.0,
        gold24Grams = gold24.toDoubleOrNull() ?: 0.0,
        gold21Grams = gold21.toDoubleOrNull() ?: 0.0,
        gold18Grams = gold18.toDoubleOrNull() ?: 0.0,
        silverGrams = silverGrams.toDoubleOrNull() ?: 0.0,
        investments = investments.toDoubleOrNull() ?: 0.0,
        debts = debts.toDoubleOrNull() ?: 0.0,
        useGoldNisab = useGoldNisab
    )

    IslamiCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = useGoldNisab,
                onClick = { useGoldNisab = true },
                label = { Text(if (isAr) "نصاب الذهب (85 جم)" else "Gold Nisab (85g)") }
            )
            FilterChip(
                selected = !useGoldNisab,
                onClick = { useGoldNisab = false },
                label = { Text(if (isAr) "نصاب الفضة (595 جم)" else "Silver Nisab (595g)") }
            )
        }
        NumberInputField(goldPrice, { goldPrice = it }, if (isAr) "سعر جرام الذهب عيار 24" else "Gold 24k / gram")
        NumberInputField(silverPrice, { silverPrice = it }, if (isAr) "سعر جرام الفضة" else "Silver / gram")
        NumberInputField(cash, { cash = it }, if (isAr) "النقد والمدخرات البنكية" else "Cash & Bank Savings")
        NumberInputField(gold24, { gold24 = it }, if (isAr) "ذهب عيار 24 (جرام)" else "Gold 24k (grams)")
        NumberInputField(gold21, { gold21 = it }, if (isAr) "ذهب عيار 21 (جرام)" else "Gold 21k (grams)")
        NumberInputField(gold18, { gold18 = it }, if (isAr) "ذهب عيار 18 (جرام)" else "Gold 18k (grams)")
        NumberInputField(silverGrams, { silverGrams = it }, if (isAr) "الفضة (جرام)" else "Silver (grams)")
        NumberInputField(investments, { investments = it }, if (isAr) "الأسهم والتجارة" else "Investments & Trade Goods")
        NumberInputField(debts, { debts = it }, if (isAr) "الديون المستحقة خصمها" else "Deductible Debts")
    }

    IslamiCard {
        Text(
            if (isAr) "نتيجة حساب الزكاة" else "Zakat Summary",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        ResultRow(if (isAr) "إجمالي الأموال" else "Total Assets", fmt.format(result.totalAssets))
        ResultRow(if (isAr) "صافي الوعاء الزكوي" else "Net Zakatable Wealth", fmt.format(result.netWealth))
        ResultRow(if (isAr) "قيمة النصاب" else "Nisab Threshold", fmt.format(result.nisabThreshold))
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text(
            text = if (result.isDue) {
                (if (isAr) "الزكاة الواجبة (2.5%): " else "Zakat Due (2.5%): ") + fmt.format(result.zakatAmount)
            } else {
                if (isAr) "لم يبلغ صافي المال النصاب الشرعي بعد." else "Net wealth is below Nisab threshold."
            },
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = if (result.isDue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InheritanceCalculatorSection(isAr: Boolean, fmt: DecimalFormat) {
    var estateStr by remember { mutableStateOf("100000") }
    var debtsStr by remember { mutableStateOf("0") }
    var hasHusband by remember { mutableStateOf(false) }
    var wifeCount by remember { mutableIntStateOf(0) }
    var hasFather by remember { mutableStateOf(false) }
    var hasMother by remember { mutableStateOf(false) }
    var sons by remember { mutableIntStateOf(1) }
    var daughters by remember { mutableIntStateOf(1) }
    var fullBrothers by remember { mutableIntStateOf(0) }
    var fullSisters by remember { mutableIntStateOf(0) }

    val result = IslamicCalculatorEngine.calculateInheritance(
        totalEstate = estateStr.toDoubleOrNull() ?: 0.0,
        debtsAndBequest = debtsStr.toDoubleOrNull() ?: 0.0,
        hasHusband = hasHusband,
        wifeCount = wifeCount,
        hasFather = hasFather,
        hasMother = hasMother,
        sons = sons,
        daughters = daughters,
        fullBrothers = fullBrothers,
        fullSisters = fullSisters,
        isAr = isAr
    )

    IslamiCard {
        NumberInputField(estateStr, { estateStr = it }, if (isAr) "إجمالي التركة" else "Total Estate")
        NumberInputField(debtsStr, { debtsStr = it }, if (isAr) "الديون والوصايا (بحد أقصى الثلث)" else "Debts & Bequest (max 1/3)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = hasHusband, onClick = { hasHusband = !hasHusband; if (hasHusband) wifeCount = 0 }, label = { Text(if (isAr) "زوج" else "Husband") })
            FilterChip(selected = wifeCount > 0, onClick = { wifeCount = if (wifeCount > 0) 0 else 1; if (wifeCount > 0) hasHusband = false }, label = { Text(if (isAr) "زوجة" else "Wife") })
            FilterChip(selected = hasFather, onClick = { hasFather = !hasFather }, label = { Text(if (isAr) "أب" else "Father") })
            FilterChip(selected = hasMother, onClick = { hasMother = !hasMother }, label = { Text(if (isAr) "أم" else "Mother") })
        }
        CounterRow(if (isAr) "عدد الأبناء" else "Sons", sons) { sons = it }
        CounterRow(if (isAr) "عدد البنات" else "Daughters", daughters) { daughters = it }
        CounterRow(if (isAr) "إخوة أشقاء" else "Full Brothers", fullBrothers) { fullBrothers = it }
        CounterRow(if (isAr) "أخوات شقيقات" else "Full Sisters", fullSisters) { fullSisters = it }
    }

    IslamiCard {
        Text(
            if (isAr) "توزيع الأنصبة (تقديري)" else "Estimated Estate Distribution",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        ResultRow(if (isAr) "صافي التركة" else "Net Estate", fmt.format(result.netEstate))
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        result.shares.forEach { s ->
            ResultRow("${if (isAr) s.labelAr else s.labelEn} (${s.fractionPercentText})", fmt.format(s.amount))
        }
        result.notes.forEach { n ->
            Text(n, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            if (isAr) "تنبيه: للحالات المعقدة يُرجى مراجعة أهل العلم أو القضاء الشرعي." else "Note: Consult a qualified scholar for complex estates.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ObligationsCalculatorSection(isAr: Boolean, fmt: DecimalFormat) {
    var membersStr by remember { mutableStateOf("4") }
    var fitrPerPersonStr by remember { mutableStateOf("50") }
    var missedDaysStr by remember { mutableStateOf("0") }
    var mealCostStr by remember { mutableStateOf("50") }

    val res = IslamicCalculatorEngine.calculateObligations(
        householdMembers = membersStr.toIntOrNull() ?: 0,
        fitrPerPerson = fitrPerPersonStr.toDoubleOrNull() ?: 0.0,
        missedFastDays = missedDaysStr.toIntOrNull() ?: 0,
        mealCost = mealCostStr.toDoubleOrNull() ?: 0.0
    )

    IslamiCard {
        NumberInputField(membersStr, { membersStr = it }, if (isAr) "عدد أفراد الأسرة (زكاة الفطر)" else "Household Members")
        NumberInputField(fitrPerPersonStr, { fitrPerPersonStr = it }, if (isAr) "مقدار زكاة الفطر للفرد" else "Zakat al-Fitr per person")
        NumberInputField(missedDaysStr, { missedDaysStr = it }, if (isAr) "أيام الفدية (للعاجز الدائم)" else "Missed Fast Days (Fidyah)")
        NumberInputField(mealCostStr, { mealCostStr = it }, if (isAr) "تكلفة إطعام مسكين واحد" else "Cost to Feed 1 Person")
    }
    IslamiCard {
        ResultRow(if (isAr) "إجمالي زكاة الفطر" else "Total Zakat al-Fitr", fmt.format(res.fitrTotal))
        ResultRow(if (isAr) "إجمالي الفدية" else "Total Fidyah", fmt.format(res.fidyahTotal))
        ResultRow(if (isAr) "كفارة اليمين (10 مساكين)" else "Oath Kaffarah (10 meals)", fmt.format(res.oathKaffarahTotal))
    }
}

@Composable
private fun HijriAndNightSection(state: AppState, isAr: Boolean) {
    val cal = remember { Calendar.getInstance() }
    val times = remember(state.location) {
        PrayerMath.calculate(cal, state.location.lat, state.location.lng, state.location.method)
    }
    val night = remember(times) {
        IslamicCalculatorEngine.calculateNightDivisions(
            maghribMs = times.maghribMs,
            nextFajrMs = times.fajrMs + 24L * 60L * 60L * 1000L
        )
    }
    val hijri = remember {
        IslamicCalculatorEngine.gregorianToHijri(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    IslamiCard {
        Text(
            if (isAr) "التاريخ الهجري التقريبي اليوم" else "Approximate Hijri Date Today",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "${hijri.day} ${if (isAr) hijri.monthNameAr else hijri.monthNameEn} ${hijri.year}",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
    }

    IslamiCard {
        Text(
            if (isAr) "أقسام الليل اليوم • ${state.location.cityAr}" else "Tonight's Divisions • ${state.location.cityAr}",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        ResultRow(if (isAr) "المغرب" else "Maghrib", PrayerMath.formatTime(night.maghribMs, isAr))
        ResultRow(if (isAr) "منتصف الليل الشرعي" else "Islamic Midnight", PrayerMath.formatTime(night.midnightMs, isAr))
        ResultRow(if (isAr) "بداية الثلث الأخير (وقت النزول الإلهي)" else "Last Third Begins", PrayerMath.formatTime(night.lastThirdMs, isAr))
        ResultRow(if (isAr) "فجر الغد" else "Next Fajr", PrayerMath.formatTime(night.nextFajrMs, isAr))
    }
}

@Composable
private fun NumberInputField(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> onValueChange(s.filter { it.isDigit() || it == '.' }) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CounterRow(label: String, count: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { if (count > 0) onChange(count - 1) }) { Text("-") }
            Text("$count", fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
            OutlinedButton(onClick = { onChange(count + 1) }) { Text("+") }
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ProphetStoriesScreen(
    state: AppState,
    onToggleReadProphet: (String) -> Unit
) {
    val context = LocalContext.current
    val isAr = state.isAr
    val stories = remember(context) { OfflineAssetsLoader.loadProphets(context) }
    var selectedEra by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var activeStory by remember { mutableStateOf<ProphetStoryItem?>(null) }

    val filtered = remember(stories, selectedEra, searchQuery) {
        val eraList = if (selectedEra == "all") stories else stories.filter { it.era == selectedEra }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) eraList else eraList.filter { s ->
            s.nameAr.lowercase().contains(q) ||
                s.nameEn.lowercase().contains(q) ||
                s.titleAr.lowercase().contains(q) ||
                s.titleEn.lowercase().contains(q) ||
                s.summaryAr.lowercase().contains(q) ||
                s.summaryEn.lowercase().contains(q) ||
                s.surahRefAr.lowercase().contains(q) ||
                s.surahRefEn.lowercase().contains(q)
        }
    }

    val eras = listOf(
        "all" to if (isAr) "الكل (${stories.size})" else "All (${stories.size})",
        "ancient" to if (isAr) "الأنبياء الأوائل" else "Early Prophets",
        "israel" to if (isAr) "أنبياء بني إسرائيل" else "Prophets of Israel",
        "final" to if (isAr) "خاتم المرسلين ﷺ" else "Final Messenger"
    )

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = if (isAr) "قصص الأنبياء عليهم السلام" else "Stories of the Prophets",
            subtitle = if (isAr) {
                "مكتملة ${state.readProphetIds.size} من ${stories.size} • لوحات منمقة بدون وجوه الأنبياء أو الصالحين"
            } else {
                "Read ${state.readProphetIds.size} of ${stories.size} • Reverent illustrations without faces of prophets"
            }
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text(if (isAr) "ابحث باسم النبي أو السورة..." else "Search by prophet or surah...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            eras.forEach { (id, label) ->
                FilterChip(
                    selected = selectedEra == id,
                    onClick = { selectedEra = id },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        if (filtered.isEmpty()) {
            IslamiCard {
                Text(
                    if (stories.isEmpty()) {
                        if (isAr) "ملف قصص الأنبياء غير متوفر في أصول التطبيق."
                        else "Prophet stories asset file is missing from the app bundle."
                    } else {
                        if (isAr) "لا توجد قصة مطابقة لبحثك." else "No stories match your search."
                    },
                    fontSize = 13.sp
                )
            }
        } else {
            filtered.forEach { story ->
                val isRead = story.id in state.readProphetIds
                IslamiCard(onClick = { activeStory = story }) {
                    ProphetArtworkThumbnail(
                        story = story,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${if (isAr) story.surahRefAr else story.surahRefEn} • ${story.chapters.size} ${if (isAr) "فصول" else "ch"} • ${story.readMinutes} ${if (isAr) "د" else "min"}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (isRead) {
                            Text(
                                if (isAr) "✓ مقروءة" else "✓ Read",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        if (isAr) story.nameAr else story.nameEn,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        if (isAr) story.titleAr else story.titleEn,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (isAr) story.summaryAr else story.summaryEn,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    activeStory?.let { story ->
        val idx = stories.indexOfFirst { it.id == story.id }
        val isRead = story.id in state.readProphetIds
        val scope = rememberCoroutineScope()

        val bookLayout = remember(story, isAr) { MushafBookPaginator.buildStoryBook(story, isAr) }
        val pages = bookLayout.pages
        val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
        var paperMode by remember { mutableIntStateOf(if (state.darkTheme) 3 else 0) }
        var showFihrist by remember { mutableStateOf(false) }

        LaunchedEffect(story.id) {
            pagerState.scrollToPage(0)
            showFihrist = false
        }

        val outerBackdrop = when (paperMode) {
            1 -> Color(0xFFDFCFAF)
            2 -> Color(0xFFCBB182)
            3 -> Color(0xFF0C0E12)
            else -> Color(0xFFDCC79F)
        }
        val paperBg = when (paperMode) {
            1 -> Color(0xFFEBE0C8)
            2 -> Color(0xFFDCC49A)
            3 -> Color(0xFF161920)
            else -> Color(0xFFEBD9B6)
        }
        val isNight = paperMode == 3
        val innerInk = if (isNight) Color(0xFFEBD292) else Color(0xFF2B2007)
        val mutedInk = if (isNight) Color(0xFFBCA36A) else Color(0xFF5A4517)
        val accentInk = if (isNight) Color(0xFFDFBC6E) else Color(0xFF145A47)
        val borderGold = if (isNight) Color(0xFF7B6433) else Color(0xFFB0893E)
        val spineTint = if (isNight) Color(0xFF05070A) else Color(0xFF5E4316)

        Dialog(
            onDismissRequest = { activeStory = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            BackHandler(enabled = true) {
                when {
                    showFihrist -> showFihrist = false
                    pagerState.currentPage > 0 -> scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    else -> activeStory = null
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp),
                color = outerBackdrop
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        // Compact Single-Row Mushaf Toolbar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(paperBg.copy(alpha = 0.96f))
                                .border(1.dp, borderGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = { activeStory = null },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = if (isAr) "إغلاق" else "Close",
                                        tint = innerInk
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showFihrist = !showFihrist },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        if (isAr) "الفهرس" else "Index",
                                        fontSize = 11.sp,
                                        color = innerInk
                                    )
                                }
                            }

                            // 4 Mushaf Paper Swatches (Cream / Ivory / Sepia / Night)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val swatches = listOf(
                                    0 to Color(0xFFE4D1AD),
                                    1 to Color(0xFFF2E6CC),
                                    2 to Color(0xFFD3B683),
                                    3 to Color(0xFF171B23)
                                )
                                swatches.forEach { (modeIdx, colorVal) ->
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(colorVal)
                                            .border(
                                                width = if (paperMode == modeIdx) 2.dp else 1.dp,
                                                color = if (paperMode == modeIdx) accentInk else borderGold.copy(alpha = 0.6f),
                                                shape = CircleShape
                                            )
                                            .clickable { paperMode = modeIdx }
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { onToggleReadProphet(story.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(
                                    if (isRead) (if (isAr) "مقروءة ✓" else "Read ✓")
                                    else (if (isAr) "تمت" else "Mark"),
                                    fontSize = 11.sp,
                                    color = if (isRead) accentInk else innerInk
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Physical Illuminated Mushaf Book Stage (Full Remaining Height & Width, Zero Scroll Inside Pages)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { pageIdx ->
                                val page = pages[pageIdx]
                                val pageOffset = (pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            cameraDistance = 14f * density
                                            val clamped = pageOffset.coerceIn(-1f, 1f)
                                            rotationY = clamped * -26f
                                            val s = 1f - abs(clamped) * 0.035f
                                            scaleX = s
                                            scaleY = s
                                            alpha = 1f - abs(clamped) * 0.14f
                                        }
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(paperBg)
                                ) {
                                    // Spine binding shadow + stacked paper edge gradient
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .width(20.dp)
                                            .align(Alignment.CenterStart)
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(spineTint.copy(alpha = 0.24f), Color.Transparent)
                                                )
                                            )
                                    )

                                    // Illuminated Double Gold Frame & Four Corner Filigree Canvas
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp)
                                    ) {
                                        val w = size.width
                                        val h = size.height
                                        drawRoundRect(
                                            color = borderGold.copy(alpha = 0.72f),
                                            cornerRadius = CornerRadius(12f, 12f),
                                            style = Stroke(width = 2.4f)
                                        )
                                        drawRoundRect(
                                            color = accentInk.copy(alpha = 0.24f),
                                            topLeft = Offset(7f, 7f),
                                            size = Size((w - 14f).coerceAtLeast(0f), (h - 14f).coerceAtLeast(0f)),
                                            cornerRadius = CornerRadius(9f, 9f),
                                            style = Stroke(width = 1.2f)
                                        )
                                        val cornerLen = 30f
                                        val cornerRad = 7f
                                        // Corner ornamental arcs & medallion dots
                                        listOf(
                                            Offset(12f, 12f),
                                            Offset(w - 12f, 12f),
                                            Offset(12f, h - 12f),
                                            Offset(w - 12f, h - 12f)
                                        ).forEach { pt ->
                                            drawCircle(
                                                color = borderGold.copy(alpha = 0.65f),
                                                radius = cornerRad,
                                                center = pt,
                                                style = Stroke(width = 1.5f)
                                            )
                                            drawCircle(
                                                color = accentInk.copy(alpha = 0.4f),
                                                radius = 2.4f,
                                                center = pt
                                            )
                                        }
                                        // Top & bottom subtle corner arms
                                        drawLine(borderGold.copy(alpha = 0.55f), Offset(20f, 12f), Offset(20f + cornerLen, 12f), 1.4f)
                                        drawLine(borderGold.copy(alpha = 0.55f), Offset(w - 20f - cornerLen, 12f), Offset(w - 20f, 12f), 1.4f)
                                        drawLine(borderGold.copy(alpha = 0.55f), Offset(20f, h - 12f), Offset(20f + cornerLen, h - 12f), 1.4f)
                                        drawLine(borderGold.copy(alpha = 0.55f), Offset(w - 20f - cornerLen, h - 12f), Offset(w - 20f, h - 12f), 1.4f)
                                    }

                                    // Edge tap-to-turn zones matching Mushaf apps
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .width(26.dp)
                                            .align(Alignment.CenterStart)
                                            .clickable {
                                                val prevOrNext = if (isAr) pagerState.currentPage + 1 else pagerState.currentPage - 1
                                                if (prevOrNext in 0 until pages.size) {
                                                    scope.launch { pagerState.animateScrollToPage(prevOrNext) }
                                                }
                                            }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .width(26.dp)
                                            .align(Alignment.CenterEnd)
                                            .clickable {
                                                val nextOrPrev = if (isAr) pagerState.currentPage - 1 else pagerState.currentPage + 1
                                                if (nextOrPrev in 0 until pages.size) {
                                                    scope.launch { pagerState.animateScrollToPage(nextOrPrev) }
                                                }
                                            }
                                    )

                                    // Fixed Inner Page Content (header + body + ornamental hexagonal page seal)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 20.dp, vertical = 16.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Mushaf Alternating Running Header
                                        val chapterHint = when (page) {
                                            is BookPage.Cover -> if (isAr) story.surahRefAr else story.surahRefEn
                                            is BookPage.ChapterSlice -> if (isAr) "الفصل ${page.chapterIndex + 1}" else "Chapter ${page.chapterIndex + 1}"
                                            is BookPage.Lessons -> if (isAr) "الدروس والعِبر" else "Key Lessons"
                                        }
                                        val isOdd = (pageIdx + 1) % 2 == 1
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (isOdd) (if (isAr) story.nameAr else story.nameEn) else chapterHint,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isOdd) accentInk else mutedInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = if (isOdd) chapterHint else (if (isAr) story.nameAr else story.nameEn),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isOdd) mutedInk else accentInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        HorizontalDivider(color = borderGold.copy(alpha = 0.4f))

                                        // Bounded Center Body — Matches Screen Height Without Scrolling
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = if (page is BookPage.ChapterSlice) Alignment.TopStart else Alignment.Center
                                        ) {
                                            when (page) {
                                                BookPage.Cover -> {
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        ProphetArtworkThumbnail(
                                                            story = story,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(185.dp)
                                                                .clip(RoundedCornerShape(10.dp))
                                                        )
                                                        Text(
                                                            text = if (isAr) story.captionAr else story.captionEn,
                                                            fontSize = 11.sp,
                                                            color = mutedInk,
                                                            textAlign = TextAlign.Center
                                                        )
                                                        Text(
                                                            text = if (isAr) story.nameAr else story.nameEn,
                                                            fontSize = 24.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = innerInk,
                                                            textAlign = TextAlign.Center
                                                        )
                                                        Text(
                                                            text = if (isAr) story.titleAr else story.titleEn,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = accentInk,
                                                            textAlign = TextAlign.Center
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .border(1.dp, borderGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                                                .background(borderGold.copy(alpha = 0.10f))
                                                                .padding(12.dp)
                                                        ) {
                                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                Text(
                                                                    "﴿ ${story.verseArabic} ﴾",
                                                                    fontSize = 17.sp,
                                                                    fontWeight = FontWeight.Medium,
                                                                    color = accentInk,
                                                                    textAlign = TextAlign.Center,
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    lineHeight = 28.sp
                                                                )
                                                                if (!isAr) {
                                                                    Text(
                                                                        story.verseTranslationEn,
                                                                        fontSize = 12.sp,
                                                                        color = mutedInk,
                                                                        textAlign = TextAlign.Center,
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Button(onClick = {
                                                                if (pages.size > 1) scope.launch { pagerState.animateScrollToPage(1) }
                                                            }) {
                                                                Text(if (isAr) "ابدأ القراءة" else "Begin Reading", fontSize = 12.sp)
                                                            }
                                                            OutlinedButton(onClick = { showFihrist = true }) {
                                                                Text(if (isAr) "فهرس الفصول" else "Contents", fontSize = 12.sp, color = innerInk)
                                                            }
                                                        }
                                                    }
                                                }

                                                is BookPage.ChapterSlice -> {
                                                    val ch = page.chapter
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        if (page.showBannerAndVerse) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .border(1.dp, borderGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                                                    .background(borderGold.copy(alpha = 0.14f))
                                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                                    Text(
                                                                        text = if (isAr) "الفصل ${page.chapterIndex + 1} من ${page.totalChapters}" else "Chapter ${page.chapterIndex + 1} of ${page.totalChapters}",
                                                                        fontSize = 11.sp,
                                                                        color = mutedInk
                                                                    )
                                                                    Text(
                                                                        text = if (isAr) ch.titleAr else ch.titleEn,
                                                                        fontSize = 17.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = accentInk,
                                                                        textAlign = TextAlign.Center
                                                                    )
                                                                }
                                                            }
                                                            if (!ch.verseArabic.isNullOrBlank()) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .clip(RoundedCornerShape(8.dp))
                                                                        .border(1.dp, borderGold.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                                                                        .background(borderGold.copy(alpha = 0.09f))
                                                                        .padding(10.dp)
                                                                ) {
                                                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                                        Text(
                                                                            "﴿ ${ch.verseArabic} ﴾",
                                                                            fontSize = 15.sp,
                                                                            color = accentInk,
                                                                            textAlign = TextAlign.Center,
                                                                            modifier = Modifier.fillMaxWidth(),
                                                                            lineHeight = 25.sp
                                                                        )
                                                                        val ref = if (isAr) ch.verseRefAr else ch.verseRefEn
                                                                        if (!ref.isNullOrBlank()) {
                                                                            Text(
                                                                                ref,
                                                                                fontSize = 10.sp,
                                                                                color = mutedInk,
                                                                                textAlign = TextAlign.Center,
                                                                                modifier = Modifier.fillMaxWidth()
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        } else {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = if (isAr) ch.titleAr else ch.titleEn,
                                                                    fontSize = 15.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = accentInk,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                                Text(
                                                                    text = if (isAr) "تتمة" else "cont.",
                                                                    fontSize = 11.sp,
                                                                    color = mutedInk
                                                                )
                                                            }
                                                            HorizontalDivider(color = borderGold.copy(alpha = 0.35f))
                                                        }

                                                        val charTotal = page.paragraphs.sumOf { it.length }
                                                        val adaptiveFont = when {
                                                            charTotal > 430 -> 14.5.sp
                                                            charTotal > 330 -> 15.5.sp
                                                            else -> 16.5.sp
                                                        }
                                                        val adaptiveLine = when {
                                                            charTotal > 430 -> 25.sp
                                                            charTotal > 330 -> 27.sp
                                                            else -> 29.sp
                                                        }

                                                        page.paragraphs.forEach { para ->
                                                            Text(
                                                                text = para,
                                                                fontSize = adaptiveFont,
                                                                lineHeight = adaptiveLine,
                                                                color = innerInk
                                                            )
                                                        }
                                                    }
                                                }

                                                is BookPage.Lessons -> {
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .border(1.dp, borderGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                                                .background(borderGold.copy(alpha = 0.14f))
                                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = if (isAr) "ختام الكتاب — الدروس والعِبر" else "Finale — Spiritual Lessons",
                                                                fontSize = 17.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = accentInk
                                                            )
                                                        }
                                                        page.lessons.forEachIndexed { li, lesson ->
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .border(1.dp, borderGold.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                                                    .background(borderGold.copy(alpha = 0.09f))
                                                                    .padding(10.dp),
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                verticalAlignment = Alignment.Top
                                                            ) {
                                                                Text(
                                                                    text = "${li + 1}.",
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 14.sp,
                                                                    color = accentInk
                                                                )
                                                                Text(
                                                                    text = lesson,
                                                                    fontSize = 14.sp,
                                                                    lineHeight = 22.sp,
                                                                    color = innerInk,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                            }
                                                        }
                                                        Button(
                                                            onClick = { onToggleReadProphet(story.id) },
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text(
                                                                if (isRead) (if (isAr) "✓ تمت قراءة هذا الكتاب" else "✓ Book Marked Read")
                                                                else (if (isAr) "ختم القصة وتحديدها كمقروءة ✓" else "Complete & Mark Book Read ✓")
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Ornamental Mushaf Centered Page Seal Footer
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            HorizontalDivider(
                                                modifier = Modifier.weight(1f),
                                                color = borderGold.copy(alpha = 0.45f)
                                            )
                                            Box(
                                                modifier = Modifier.size(width = 58.dp, height = 24.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                    val path = Path().apply {
                                                        moveTo(6f, size.height / 2f)
                                                        lineTo(14f, 2f)
                                                        lineTo(size.width - 14f, 2f)
                                                        lineTo(size.width - 6f, size.height / 2f)
                                                        lineTo(size.width - 14f, size.height - 2f)
                                                        lineTo(14f, size.height - 2f)
                                                        close()
                                                    }
                                                    drawPath(
                                                        path = path,
                                                        color = borderGold.copy(alpha = 0.7f),
                                                        style = Stroke(width = 1.6f)
                                                    )
                                                }
                                                Text(
                                                    text = "${pageIdx + 1}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentInk
                                                )
                                            }
                                            HorizontalDivider(
                                                modifier = Modifier.weight(1f),
                                                color = borderGold.copy(alpha = 0.45f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Compact Bottom Book Navigation Ribbon
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(paperBg.copy(alpha = 0.96f))
                                .border(1.dp, borderGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (pagerState.currentPage > 0) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    } else if (idx > 0) {
                                        activeStory = stories[idx - 1]
                                    }
                                },
                                enabled = pagerState.currentPage > 0 || idx > 0,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(
                                    if (pagerState.currentPage > 0) (if (isAr) "الصفحة السابقة" else "Prev Page")
                                    else (if (isAr) "الكتاب السابق" else "Prev Book"),
                                    fontSize = 11.sp,
                                    color = innerInk
                                )
                            }

                            Text(
                                text = if (isAr) "صفحة ${pagerState.currentPage + 1} من ${pages.size}" else "Page ${pagerState.currentPage + 1} of ${pages.size}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = mutedInk
                            )

                            Button(
                                onClick = {
                                    if (pagerState.currentPage < pages.lastIndex) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    } else if (idx in 0 until stories.lastIndex) {
                                        activeStory = stories[idx + 1]
                                    }
                                },
                                enabled = pagerState.currentPage < pages.lastIndex || (idx in 0 until stories.lastIndex),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(
                                    if (pagerState.currentPage < pages.lastIndex) (if (isAr) "الصفحة التالية" else "Next Page")
                                    else (if (isAr) "الكتاب التالي" else "Next Book"),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    // Chapter Fihrist (Book Index) Modal Overlay
                    if (showFihrist) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.52f))
                                .clickable { showFihrist = false }
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(paperBg)
                                    .border(1.5.dp, borderGold, RoundedCornerShape(16.dp))
                                    .clickable(enabled = false) {}
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isAr) "فهرس ${story.nameAr}" else "${story.nameEn} Contents",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = innerInk
                                    )
                                    TextButton(onClick = { showFihrist = false }) {
                                        Text(if (isAr) "إغلاق" else "Close")
                                    }
                                }
                                HorizontalDivider(color = borderGold.copy(alpha = 0.45f))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    story.chapters.forEachIndexed { cIdx, ch ->
                                        val startPage = bookLayout.chapterStartPages.getOrElse(cIdx) { 0 }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(borderGold.copy(alpha = 0.12f))
                                                .clickable {
                                                    showFihrist = false
                                                    scope.launch { pagerState.animateScrollToPage(startPage) }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${cIdx + 1}. ${if (isAr) ch.titleAr else ch.titleEn}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = innerInk,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = if (isAr) "ص ${startPage + 1}" else "p.${startPage + 1}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentInk
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


