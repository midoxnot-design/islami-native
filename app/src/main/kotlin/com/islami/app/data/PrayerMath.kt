package com.islami.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class DailyPrayerTimes(
    val fajrMs: Long,
    val sunriseMs: Long,
    val dhuhrMs: Long,
    val asrMs: Long,
    val maghribMs: Long,
    val ishaMs: Long
) {
    fun asOrderedList(): List<Pair<String, Long>> = listOf(
        "fajr" to fajrMs,
        "dhuhr" to dhuhrMs,
        "asr" to asrMs,
        "maghrib" to maghribMs,
        "isha" to ishaMs
    )
}

object PrayerMath {
    private const val DEG = PI / 180.0
    private const val RAD = 180.0 / PI
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LNG = 39.826206

    private fun normalize360(x: Double): Double = ((x % 360.0) + 360.0) % 360.0

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0).toInt()
        val b = 2 - a + floor(a / 4.0).toInt()
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun hourAngle(lat: Double, decl: Double, altitudeDeg: Double): Double {
        val num = sin(altitudeDeg * DEG) - sin(lat * DEG) * sin(decl * DEG)
        val den = cos(lat * DEG) * cos(decl * DEG)
        return acos((num / den).coerceIn(-1.0, 1.0)) * RAD / 15.0
    }

    private fun solarToLocalMs(day: Calendar, solarHours: Double, lng: Double, tzOffsetHours: Double): Long {
        val utcHours = solarHours - lng / 15.0
        val localHours = ((utcHours + tzOffsetHours) % 24.0 + 24.0) % 24.0
        val h = floor(localHours).toInt()
        val m = floor((localHours - h) * 60.0).toInt()
        return (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun calculate(day: Calendar, lat: Double, lng: Double, method: CalcMethod): DailyPrayerTimes {
        val tzOffsetHours = day.timeZone.getOffset(day.timeInMillis) / 3600000.0
        return calculateWithOffset(day, lat, lng, method, tzOffsetHours)
    }

    fun calculateWithOffset(
        day: Calendar,
        lat: Double,
        lng: Double,
        method: CalcMethod,
        tzOffsetHours: Double = TimeZone.getDefault().getOffset(day.timeInMillis) / 3600000.0
    ): DailyPrayerTimes {
        val y = day.get(Calendar.YEAR)
        val mo = day.get(Calendar.MONTH) + 1
        val d = day.get(Calendar.DAY_OF_MONTH)
        val jd = julianDay(y, mo, d) + 0.5 - lng / 360.0
        val delta = jd - 2451545.0
        val g = normalize360(357.529 + 0.98560028 * delta)
        val q = normalize360(280.459 + 0.98564736 * delta)
        val l = normalize360(q + 1.915 * sin(g * DEG) + 0.02 * sin(2.0 * g * DEG))
        val e = 23.439 - 0.00000036 * delta
        val ra = atan2(cos(e * DEG) * sin(l * DEG), cos(l * DEG)) * RAD / 15.0
        val normalizedRA = ((ra % 24.0) + 24.0) % 24.0
        val decl = asin(sin(e * DEG) * sin(l * DEG)) * RAD
        var eqt = q / 15.0 - normalizedRA
        if (eqt > 12.0) eqt -= 24.0
        if (eqt < -12.0) eqt += 24.0

        val noon = 12.0 - eqt
        val sunriseH = noon - hourAngle(lat, decl, -0.833)
        val sunsetH = noon + hourAngle(lat, decl, -0.833)
        val fajrH = noon - hourAngle(lat, decl, -method.fajrAngle)
        val asrAlt = atan(1.0 / (1.0 + tan(abs(lat - decl) * DEG))) * RAD
        val asrH = noon + hourAngle(lat, decl, asrAlt)
        val ishaH = method.ishaMinsAfterMaghrib?.let { sunsetH + it / 60.0 }
            ?: (noon + hourAngle(lat, decl, -method.ishaAngle))

        return DailyPrayerTimes(
            fajrMs = solarToLocalMs(day, fajrH, lng, tzOffsetHours),
            sunriseMs = solarToLocalMs(day, sunriseH, lng, tzOffsetHours),
            dhuhrMs = solarToLocalMs(day, noon + 2.0 / 60.0, lng, tzOffsetHours),
            asrMs = solarToLocalMs(day, asrH, lng, tzOffsetHours),
            maghribMs = solarToLocalMs(day, sunsetH + 1.0 / 60.0, lng, tzOffsetHours),
            ishaMs = solarToLocalMs(day, ishaH, lng, tzOffsetHours)
        )
    }

    fun calculateQiblaBearing(lat: Double, lng: Double): Double {
        val phi1 = lat * DEG
        val phi2 = KAABA_LAT * DEG
        val dLambda = (KAABA_LNG - lng) * DEG
        val y = sin(dLambda)
        val x = cos(phi1) * tan(phi2) - sin(phi1) * cos(dLambda)
        return normalize360(atan2(y, x) * RAD)
    }

    fun calculateDistanceToMakkahKm(lat: Double, lng: Double): Double {
        val r = 6371.0
        val dLat = (KAABA_LAT - lat) * DEG
        val dLng = (KAABA_LNG - lng) * DEG
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat * DEG) * cos(KAABA_LAT * DEG) * sin(dLng / 2) * sin(dLng / 2)
        return r * 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
    }

    fun nextPrayer(times: DailyPrayerTimes, nowMs: Long): Pair<String, Long> {
        for (pair in times.asOrderedList()) {
            if (pair.second > nowMs) return pair
        }
        return "fajr" to (times.fajrMs + 24L * 60L * 60L * 1000L)
    }

    fun prayerLabelAr(key: String): String = when (key) {
        "fajr" -> "الفجر"
        "sunrise" -> "الشروق"
        "dhuhr" -> "الظهر"
        "asr" -> "العصر"
        "maghrib" -> "المغرب"
        "isha" -> "العشاء"
        else -> key
    }

    fun prayerLabelEn(key: String): String = when (key) {
        "fajr" -> "Fajr"
        "sunrise" -> "Sunrise"
        "dhuhr" -> "Dhuhr"
        "asr" -> "Asr"
        "maghrib" -> "Maghrib"
        "isha" -> "Isha"
        else -> key
    }

    fun formatTime(ms: Long, isAr: Boolean = true): String =
        SimpleDateFormat("hh:mm a", if (isAr) Locale("ar") else Locale.ENGLISH).format(Date(ms))
}
