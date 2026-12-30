package com.islami.app.domain

import com.islami.app.data.CalcMethod
import com.islami.app.data.PrayerMath
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

data class PlannedAlarmSlot(
    val id: Int,
    val kind: String,
    val dedupKey: String,
    val triggerAtMs: Long,
    val title: String,
    val body: String,
    val soundName: String,
    val playAudio: Boolean,
    val vibrate: Boolean,
    val volume: Float
)

object AlarmSchedulePlanner {
    fun isInQuietHours(enabled: Boolean, startHour: Int, endHour: Int, hour: Int): Boolean {
        if (!enabled || startHour == endHour) return false
        return if (startHour < endHour) hour in startHour until endHour else (hour >= startHour || hour < endHour)
    }

    fun collidesWithAdhan(slotMs: Long, adhanTimes: List<Long>, beforeMs: Long = 5 * 60_000L, afterMs: Long = 7 * 60_000L): Boolean =
        adhanTimes.any { slotMs in (it - beforeMs)..(it + afterMs) }

    fun planSchedule(
        nowMs: Long,
        timeZone: TimeZone,
        lat: Double,
        lng: Double,
        method: CalcMethod,
        adhanEnabled: Boolean,
        adhanPlayAudio: Boolean,
        adhanSoundName: String,
        adhanVolume: Float,
        adhanVibrate: Boolean,
        prayersEnabled: Map<String, Boolean>,
        salawatEnabled: Boolean,
        salawatPlayAudio: Boolean,
        salawatIntervalMin: Int,
        salawatSoundName: String,
        salawatVolume: Float,
        salawatVibrate: Boolean,
        quietHoursEnabled: Boolean,
        quietStartHour: Int,
        quietEndHour: Int,
        salawatMessages: List<String>,
        adhanDays: Int = 14,
        salawatSlots: Int = 36,
        isAr: Boolean = true
    ): List<PlannedAlarmSlot> {
        val out = mutableListOf<PlannedAlarmSlot>()
        val adhanTimes = mutableListOf<Long>()

        var adhanId = 1000
        for (d in 0 until adhanDays) {
            val cal = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, d)
            }
            val tzOffsetHours = timeZone.getOffset(cal.timeInMillis) / 3600000.0
            val times = PrayerMath.calculateWithOffset(cal, lat, lng, method, tzOffsetHours)
            for ((key, atMs) in times.asOrderedList()) {
                if (prayersEnabled[key] == false) continue
                if (atMs <= nowMs + 10_000L) continue
                adhanTimes.add(atMs)
                if (!adhanEnabled) continue
                val dayStamp = String.format(
                    Locale.ROOT,
                    "%04d-%02d-%02d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
                )
                val label = if (isAr) PrayerMath.prayerLabelAr(key) else PrayerMath.prayerLabelEn(key)
                out.add(
                    PlannedAlarmSlot(
                        id = adhanId++,
                        kind = "adhan",
                        dedupKey = "$dayStamp:$key",
                        triggerAtMs = atMs,
                        title = if (isAr) "حان الآن موعد أذان $label" else "Time for $label Prayer",
                        body = if (isAr) "حيَّ على الصلاة، حيَّ على الفلاح — أقم صلاتك يطمئن قلبك."
                        else "Come to prayer, come to success — time for your prayer.",
                        soundName = adhanSoundName,
                        playAudio = adhanPlayAudio,
                        vibrate = adhanVibrate,
                        volume = adhanVolume.coerceIn(0.1f, 1.0f)
                    )
                )
            }
        }

        if (salawatEnabled) {
            val safeInterval = max(1, salawatIntervalMin)
            val stepMs = safeInterval * 60_000L
            var cursor = nowMs
            var salawatId = 2000
            var scheduled = 0
            var attempts = 0
            val fallbackMsg = if (isAr) "اللهم صلِّ وسلِّم على نبينا محمد ﷺ" else "Send blessings upon Prophet Muhammad ﷺ"
            while (scheduled < salawatSlots && attempts < salawatSlots * 12) {
                attempts++
                val slotMs = cursor + stepMs
                val cal = Calendar.getInstance(timeZone).apply { timeInMillis = slotMs }
                val hr = cal.get(Calendar.HOUR_OF_DAY)
                if (isInQuietHours(quietHoursEnabled, quietStartHour, quietEndHour, hr)) {
                    val wake = (cal.clone() as Calendar).apply {
                        set(Calendar.HOUR_OF_DAY, quietEndHour)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        if (timeInMillis <= slotMs) add(Calendar.DAY_OF_YEAR, 1)
                    }
                    cursor = wake.timeInMillis - stepMs
                    continue
                }
                cursor = slotMs
                if (adhanEnabled && collidesWithAdhan(slotMs, adhanTimes)) continue
                val msg = if (salawatMessages.isNotEmpty()) salawatMessages[(attempts - 1) % salawatMessages.size] else fallbackMsg
                out.add(
                    PlannedAlarmSlot(
                        id = salawatId++,
                        kind = "salawat",
                        dedupKey = "",
                        triggerAtMs = slotMs,
                        title = if (isAr) "صلِّ على رسول الله ﷺ" else "Send Blessings Upon the Prophet ﷺ",
                        body = msg,
                        soundName = salawatSoundName,
                        playAudio = salawatPlayAudio,
                        vibrate = salawatVibrate,
                        volume = salawatVolume.coerceIn(0.1f, 1.0f)
                    )
                )
                scheduled++
            }
        }

        return out
    }
}
