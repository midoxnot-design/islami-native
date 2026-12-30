package com.islami.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islami.app.alarm.AdhanPlaybackService
import com.islami.app.alarm.NativeAlarmScheduler
import com.islami.app.alarm.OemPowerHelper
import com.islami.app.data.AppState
import com.islami.app.data.CatalogData
import com.islami.app.data.NavRoute
import com.islami.app.data.PrayerLocation
import com.islami.app.data.PrayerMath
import com.islami.app.data.QuranAudioManager
import com.islami.app.data.ReminderSettings
import com.islami.app.data.SpiritSubTab
import com.islami.app.ui.components.IslamiCard
import com.islami.app.ui.components.SectionHeader
import com.islami.app.ui.components.SelectablePill
import java.util.Calendar

@Composable
fun SpiritualityScreen(
    state: AppState,
    activeTab: SpiritSubTab,
    onSelectTab: (SpiritSubTab) -> Unit,
    onUpdateReminders: (ReminderSettings) -> Unit,
    onUpdateLocation: (PrayerLocation) -> Unit,
    onTogglePrayerLog: (String) -> Unit,
    onIncrementTasbih: () -> Unit,
    onResetTasbih: () -> Unit,
    onSelectTasbihPreset: (String) -> Unit,
    onSetTasbihTarget: (Int) -> Unit,
    onIncrementAdhkar: (String, Int) -> Unit,
    onSelectReciter: (String) -> Unit,
    onUpdateLastRead: (Int, Int) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onSelectHadithCollection: (String) -> Unit,
    onPickCustomAudio: (String) -> Unit,
    onDeleteCustomAudio: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isAr = state.isAr
    var customMinText by remember(state.reminders.salawatIntervalMin) {
        mutableStateOf(state.reminders.salawatIntervalMin.toString())
    }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            if (isAr) "الروحانيات والعبادات" else "Spirituality & Worship",
            if (isAr) "كل المميزات أصلية وتعمل دون إنترنت" else "All core features run 100% natively offline"
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpiritSubTab.entries.forEach { tab ->
                SelectablePill(label = tab.label(isAr), selected = tab == activeTab, onClick = { onSelectTab(tab) })
            }
        }

        when (activeTab) {
            SpiritSubTab.PRAYERS -> {
                val times = remember(state.location) {
                    PrayerMath.calculate(Calendar.getInstance(), state.location.lat, state.location.lng, state.location.method)
                }
                val qibla = remember(state.location) {
                    PrayerMath.calculateQiblaBearing(state.location.lat, state.location.lng)
                }
                val distKm = remember(state.location) {
                    PrayerMath.calculateDistanceToMakkahKm(state.location.lat, state.location.lng)
                }
                IslamiCard {
                    Text(
                        if (isAr) "${state.location.cityAr} • القبلة: %.1f° • المسافة لمكة: %.0f كم".format(qibla, distKm)
                        else "${state.location.cityAr} • Qibla: %.1f° • Makkah: %.0f km".format(qibla, distKm),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (isAr) "الشروق اليوم: ${PrayerMath.formatTime(times.sunriseMs)}"
                        else "Sunrise today: ${PrayerMath.formatTime(times.sunriseMs)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(
                        Triple("fajr", if (isAr) "الفجر" else "Fajr", times.fajrMs),
                        Triple("dhuhr", if (isAr) "الظهر" else "Dhuhr", times.dhuhrMs),
                        Triple("asr", if (isAr) "العصر" else "Asr", times.asrMs),
                        Triple("maghrib", if (isAr) "المغرب" else "Maghrib", times.maghribMs),
                        Triple("isha", if (isAr) "العشاء" else "Isha", times.ishaMs)
                    ).forEach { (key, label, ms) ->
                        val logged = key in state.prayersLogged
                        val adhanForPrayer = state.reminders.prayersEnabled[key] != false
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, fontWeight = FontWeight.Medium)
                                Text(
                                    PrayerMath.formatTime(ms),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 13.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                SelectablePill(
                                    label = if (logged) (if (isAr) "تمت ✓" else "Done ✓") else (if (isAr) "سجّل" else "Log"),
                                    selected = logged,
                                    onClick = { onTogglePrayerLog(key) }
                                )
                                SelectablePill(
                                    label = if (adhanForPrayer) (if (isAr) "أذان ✓" else "Adhan ✓") else (if (isAr) "صامت" else "Muted"),
                                    selected = adhanForPrayer,
                                    onClick = {
                                        onUpdateReminders(
                                            state.reminders.copy(
                                                prayersEnabled = state.reminders.prayersEnabled + (key to !adhanForPrayer)
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
                IslamiCard {
                    Text(if (isAr) "اختيار المدينة" else "Select City", fontWeight = FontWeight.Bold)
                    CatalogData.worldCities.chunked(2).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { city ->
                                SelectablePill(
                                    label = city.cityAr,
                                    selected = state.location.cityAr == city.cityAr,
                                    onClick = { onUpdateLocation(PrayerLocation(city.cityAr, city.countryAr, city.lat, city.lng, city.method)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            SpiritSubTab.QIBLA -> QiblaCompassSection(state = state)

            SpiritSubTab.ADHAN -> {
                IslamiCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isAr) "تفعيل الأذان التلقائي الدائم" else "Always-On Native Adhan", fontWeight = FontWeight.Bold)
                        Switch(checked = state.reminders.adhanEnabled, onCheckedChange = {
                            onUpdateReminders(state.reminders.copy(adhanEnabled = it))
                        })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            AdhanPlaybackService.testSound(
                                context,
                                "adhan",
                                CatalogData.resolveAdhanSoundName(state.reminders.adhanVoiceId),
                                state.reminders.adhanVolume
                            )
                        }) { Text(if (isAr) "تجربة الصوت" else "Test Sound") }
                        OutlinedButton(onClick = { AdhanPlaybackService.stopPlayback(context) }) { Text(if (isAr) "إيقاف" else "Stop") }
                    }
                }
                IslamiCard {
                    Text(if (isAr) "ملف صوت أذان خاص من جهازك" else "Custom Adhan Audio File", fontWeight = FontWeight.Bold)
                    state.reminders.customAdhanName?.let { name ->
                        Text(if (isAr) "الملف الحالي: $name" else "Active file: $name", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onPickCustomAudio("adhan") }) { Text(if (isAr) "رفع صوت أذان" else "Pick Audio") }
                        if (state.reminders.customAdhanName != null) {
                            OutlinedButton(onClick = { onDeleteCustomAudio("adhan") }) { Text(if (isAr) "حذف" else "Remove") }
                        }
                    }
                }
                CatalogData.adhanVoices.forEach { voice ->
                    val selected = state.reminders.adhanVoiceId == voice.id
                    IslamiCard(onClick = {
                        onUpdateReminders(state.reminders.copy(adhanVoiceId = voice.id))
                        AdhanPlaybackService.stopPlayback(context)
                        AdhanPlaybackService.testSound(context, "adhan", voice.resName, state.reminders.adhanVolume)
                    }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(voice.nameAr, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                Text(voice.originAr, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(if (selected) (if (isAr) "✓ مختار" else "✓ Selected") else (if (isAr) "تشغيل" else "Play"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            SpiritSubTab.SALAWAT -> {
                IslamiCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isAr) "تفعيل الصلاة على النبي ﷺ دائماً" else "Always-On Salawat Reminder", fontWeight = FontWeight.Bold)
                        Switch(checked = state.reminders.salawatEnabled, onCheckedChange = {
                            onUpdateReminders(state.reminders.copy(salawatEnabled = it))
                        })
                    }
                    Text(
                        if (isAr) "التكرار كل ${state.reminders.salawatIntervalMin} دقيقة"
                        else "Repeats every ${state.reminders.salawatIntervalMin} min",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    CatalogData.salawatIntervalsMin.chunked(3).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { mins ->
                                SelectablePill(
                                    label = if (isAr) (if (mins == 1) "كل دقيقة" else "$mins د") else "${mins}m",
                                    selected = state.reminders.salawatIntervalMin == mins,
                                    onClick = {
                                        customMinText = mins.toString()
                                        onUpdateReminders(state.reminders.copy(salawatIntervalMin = mins))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customMinText,
                            onValueChange = { customMinText = it.filter(Char::isDigit).take(3) },
                            label = { Text(if (isAr) "دقائق مخصصة (1–180)" else "Custom min (1–180)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val mins = customMinText.toIntOrNull()?.coerceIn(1, 180) ?: return@Button
                            onUpdateReminders(state.reminders.copy(salawatIntervalMin = mins))
                        }) { Text(if (isAr) "تطبيق" else "Apply") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            AdhanPlaybackService.testSound(
                                context,
                                "salawat",
                                CatalogData.resolveSalawatSoundName(state.reminders.salawatVoiceId),
                                state.reminders.salawatVolume
                            )
                        }) { Text(if (isAr) "تجربة الصوت" else "Test Sound") }
                        OutlinedButton(onClick = { AdhanPlaybackService.stopPlayback(context) }) { Text(if (isAr) "إيقاف" else "Stop") }
                    }
                }
                IslamiCard {
                    Text(if (isAr) "رفع صوت خاص للصلاة على النبي ﷺ" else "Custom Salawat Audio", fontWeight = FontWeight.Bold)
                    state.reminders.customSalawatName?.let { name ->
                        Text(if (isAr) "الملف الحالي: $name" else "Active file: $name", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onPickCustomAudio("salawat") }) { Text(if (isAr) "اختيار ملف صوتي" else "Pick Audio") }
                        if (state.reminders.customSalawatName != null) {
                            OutlinedButton(onClick = { onDeleteCustomAudio("salawat") }) { Text(if (isAr) "حذف" else "Remove") }
                        }
                    }
                }
                CatalogData.salawatVoices.forEach { voice ->
                    val selected = state.reminders.salawatVoiceId == voice.id
                    IslamiCard(onClick = {
                        onUpdateReminders(state.reminders.copy(salawatVoiceId = voice.id))
                        AdhanPlaybackService.stopPlayback(context)
                        AdhanPlaybackService.testSound(
                            context,
                            "salawat",
                            CatalogData.resolveSalawatSoundName(voice.id),
                            state.reminders.salawatVolume
                        )
                    }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(voice.nameAr, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                Text(voice.styleAr, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(if (selected) (if (isAr) "✓ مختار" else "✓ Selected") else (if (isAr) "تشغيل" else "Play"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            SpiritSubTab.QURAN -> QuranNativeSection(
                state = state,
                onSelectReciter = onSelectReciter,
                onUpdateLastRead = onUpdateLastRead,
                onToggleBookmark = onToggleBookmark
            )

            SpiritSubTab.HADITH -> HadithLibrarySection(
                state = state,
                onSelectCollection = onSelectHadithCollection
            )

            SpiritSubTab.ADHKAR -> FullAdhkarSection(
                state = state,
                onIncrementAdhkar = onIncrementAdhkar
            )

            SpiritSubTab.DUAS -> FullDuasSection(state = state)

            SpiritSubTab.TASBIH -> {
                IslamiCard {
                    Text(state.tasbihPreset, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("${state.tasbihCount} / ${state.tasbihTarget}", fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(33, 99, 100, 1000).forEach { target ->
                            SelectablePill(
                                label = "$target",
                                selected = state.tasbihTarget == target,
                                onClick = { onSetTasbihTarget(target) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrementTasbih()
                        },
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text(if (isAr) "سبِّح" else "Tap", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = onResetTasbih, modifier = Modifier.fillMaxWidth()) { Text(if (isAr) "تصفير العداد" else "Reset") }
                }
                CatalogData.tasbihPresets.chunked(2).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { preset ->
                            SelectablePill(
                                label = preset,
                                selected = state.tasbihPreset == preset,
                                onClick = { onSelectTasbihPreset(preset) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            SpiritSubTab.TASMEE -> TasmeeNativeSection(state = state)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun RemindersSettingsScreen(
    state: AppState,
    onUpdateReminders: (ReminderSettings) -> Unit
) {
    val context = LocalContext.current
    val isAr = state.isAr
    val exactOk = NativeAlarmScheduler.canScheduleExact(context)
    val batteryOk = OemPowerHelper.isBatteryOptimizationIgnored(context)
    val notifOk = OemPowerHelper.areNotificationsEnabled(context)
    val fullScreenOk = OemPowerHelper.isFullScreenIntentAllowed(context)
    val scheduledCount = NativeAlarmScheduler.scheduledCount(context)

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            if (isAr) "إعدادات المنبهات والجدولة" else "Native Alarm Engine & Permissions",
            if (isAr) "تعمل باستمرار حتى عند إغلاق التطبيق أو سكون الهاتف" else "Runs continuously even when closed or sleeping"
        )
        IslamiCard {
            Text(if (isAr) "حالة المحرك الأصلي ($scheduledCount منبه مجدول)" else "Native Engine ($scheduledCount scheduled)", fontWeight = FontWeight.Bold)
            Text(if (isAr) "• الإشعارات: ${if (notifOk) "مفعّلة ✓" else "تحتاج تفعيل"}" else "• Notifications: ${if (notifOk) "ON ✓" else "Needs permission"}")
            Text(if (isAr) "• المنبهات الدقيقة: ${if (exactOk) "مسموح ✓" else "تحتاج تفعيل"}" else "• Exact Alarms: ${if (exactOk) "ON ✓" else "Needs permission"}")
            Text(if (isAr) "• استثناء البطارية: ${if (batteryOk) "مفعّل ✓" else "مقيد"}" else "• Battery Exemption: ${if (batteryOk) "ON ✓" else "Restricted"}")
            Text(if (isAr) "• ملء الشاشة للأذان: ${if (fullScreenOk) "مفعّل ✓" else "يحتاج تفعيل"}" else "• Full-Screen Adhan: ${if (fullScreenOk) "ON ✓" else "Needs permission"}")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { OemPowerHelper.openNotificationSettings(context) }, modifier = Modifier.weight(1f)) {
                    Text(if (isAr) "الإشعارات" else "Notifs")
                }
                OutlinedButton(onClick = { OemPowerHelper.openExactAlarmSettings(context) }, modifier = Modifier.weight(1f)) {
                    Text(if (isAr) "الدقيقة" else "Exact")
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { OemPowerHelper.openBatteryOptimizationSettings(context) }, modifier = Modifier.weight(1f)) {
                    Text(if (isAr) "البطارية" else "Battery")
                }
                OutlinedButton(onClick = { OemPowerHelper.openFullScreenIntentSettings(context) }, modifier = Modifier.weight(1f)) {
                    Text(if (isAr) "ملء الشاشة" else "Full Screen")
                }
            }
            Button(
                onClick = { OemPowerHelper.openAutostartSettings(context) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isAr) "إعداد التشغيل التلقائي (Infinix / XOS / Xiaomi...)" else "Open Autostart Settings (Infinix/XOS...)")
            }
        }
        IslamiCard {
            Text(if (isAr) "مستوى صوت الأذان: ${(state.reminders.adhanVolume * 100).toInt()}%" else "Adhan volume: ${(state.reminders.adhanVolume * 100).toInt()}%")
            Slider(value = state.reminders.adhanVolume, onValueChange = { onUpdateReminders(state.reminders.copy(adhanVolume = it)) }, valueRange = 0.1f..1f)
            Text(if (isAr) "مستوى صوت الصلاة على النبي ﷺ: ${(state.reminders.salawatVolume * 100).toInt()}%" else "Salawat volume: ${(state.reminders.salawatVolume * 100).toInt()}%")
            Slider(value = state.reminders.salawatVolume, onValueChange = { onUpdateReminders(state.reminders.copy(salawatVolume = it)) }, valueRange = 0.1f..1f)
            Button(
                onClick = {
                    val count = NativeAlarmScheduler.syncFromSettings(context, state.location, state.reminders)
                    Toast.makeText(context, if (isAr) "تمت جدولة $count منبهاً" else "Scheduled $count alarms", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (isAr) "تحديث الجدولة الفورية" else "Reschedule Now") }
        }
        IslamiCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isAr) "الوضع الهادئ (كتم ليلي للصلاة على النبي)" else "Quiet Hours for Salawat")
                Switch(checked = state.reminders.quietHoursEnabled, onCheckedChange = {
                    onUpdateReminders(state.reminders.copy(quietHoursEnabled = it))
                })
            }
        }
    }
}

@Composable
fun GuidanceScreen() {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader("التوجيه والإرشاد", "نصائح عملية للثبات اليومي")
        CatalogData.guidanceTips.forEach { tip ->
            IslamiCard { Text(tip, fontSize = 14.sp, lineHeight = 22.sp) }
        }
    }
}

@Composable
fun SettingsScreen(
    state: AppState,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onResetData: () -> Unit,
    onNavigate: (NavRoute) -> Unit
) {
    val context = LocalContext.current
    val isAr = state.isAr
    var cacheTick by remember { mutableIntStateOf(0) }
    val cacheMb = remember(cacheTick) {
        QuranAudioManager.totalCacheBytes(context) / (1024.0 * 1024.0)
    }
    val cacheCount = remember(cacheTick) { QuranAudioManager.downloadedCount(context) }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            if (isAr) "الإعدادات" else "Settings",
            if (isAr) "تطبيق إِسْلَامِي الأصلي (Kotlin + Jetpack Compose)" else "Native Islami App (Kotlin + Jetpack Compose)"
        )
        IslamiCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isAr) "الوضع الليلي الفاخر" else "Dark Theme")
                Switch(checked = state.darkTheme, onCheckedChange = { onToggleTheme() })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isAr) "اللغة (العربية / English)" else "Language (Arabic / English)")
                OutlinedButton(onClick = onToggleLanguage) {
                    Text(if (isAr) "English" else "العربية")
                }
            }
        }
        IslamiCard {
            Text(if (isAr) "إدارة الملفات الصوتية المحلية" else "Offline Audio Cache", fontWeight = FontWeight.Bold)
            Text(
                if (isAr) "السور المحفوظة: $cacheCount سورة (%.1f ميجابايت)".format(cacheMb)
                else "Saved surahs: $cacheCount (%.1f MB)".format(cacheMb),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = {
                    QuranAudioManager.clearAllDownloads(context)
                    cacheTick++
                    Toast.makeText(context, if (isAr) "تم مسح التلاوات المؤقتة" else "Cache cleared", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (isAr) "مسح التلاوات المحملة" else "Clear Downloaded Audio") }
        }
        IslamiCard(onClick = { onNavigate(NavRoute.REMINDERS) }) {
            Text(if (isAr) "إعدادات الأذان والصلاحيات و Infinix/XOS" else "Alarms, Permissions & OEM Battery", fontWeight = FontWeight.Bold)
        }
        IslamiCard(onClick = { onNavigate(NavRoute.GUIDANCE) }) {
            Text(if (isAr) "التوجيه والإرشاد" else "Guidance & Tips", fontWeight = FontWeight.Bold)
        }
        IslamiCard(onClick = { onNavigate(NavRoute.COPYRIGHT) }) {
            Text(if (isAr) "حقوق التطبيق والإصدار" else "About & Version", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = onResetData, modifier = Modifier.fillMaxWidth()) {
            Text(if (isAr) "إعادة ضبط البيانات المحلية" else "Reset Local Data")
        }
    }
}

@Composable
fun CopyrightScreen() {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader("إِسْلَامِي — التطبيق الأصلي المستقل", "Kotlin • Jetpack Compose • Navigation Compose • ViewModel")
        IslamiCard {
            Text("معرّف الحزمة: com.islami.app")
            Text("واجهة المستخدم: Jetpack Compose & Material 3 (Kotlin فقط)")
            Text("التخزين المحلي: Jetpack DataStore + Room Database + Device-Protected Storage")
            Text("الصوت والقرآن: Media3 ExoPlayer + محرك أذان يعمل في الخلفية بصفة مستقلة")
            Text("المحتوى: المصحف والأحاديث والأذكار والأدعية وقصص الأنبياء محلياً ١٠٠٪ دون إنترنت")
        }
    }
}
