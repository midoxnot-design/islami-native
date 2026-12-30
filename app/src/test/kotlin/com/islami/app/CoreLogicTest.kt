package com.islami.app

import com.islami.app.data.CalcMethod
import com.islami.app.data.CatalogData
import com.islami.app.data.NavRoute
import com.islami.app.data.PrayerMath
import com.islami.app.data.SpiritSubTab
import com.islami.app.ui.navigation.BackStackNavigator
import com.islami.app.ui.navigation.NavStackEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class CoreLogicTest {

    @Test
    fun prayerMathOrdersFiveDailyPrayersChronologicallyForCairo() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Africa/Cairo")).apply {
            set(2026, Calendar.MARCH, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val times = PrayerMath.calculate(cal, 30.0444, 31.2357, CalcMethod.EGYPT)
        assertTrue(times.fajrMs < times.sunriseMs)
        assertTrue(times.sunriseMs < times.dhuhrMs)
        assertTrue(times.dhuhrMs < times.asrMs)
        assertTrue(times.asrMs < times.maghribMs)
        assertTrue(times.maghribMs < times.ishaMs)
    }

    @Test
    fun qiblaBearingFromCairoPointsSoutheastTowardMakkah() {
        val bearing = PrayerMath.calculateQiblaBearing(30.0444, 31.2357)
        val distanceKm = PrayerMath.calculateDistanceToMakkahKm(30.0444, 31.2357)
        assertTrue("Expected Qibla bearing near 136 deg, got $bearing", bearing in 130.0..142.0)
        assertTrue("Expected distance Cairo->Makkah ~1285km, got $distanceKm", distanceKm in 1150.0..1400.0)
    }

    @Test
    fun backStackNavigatorStepsBackChronologicallyBeforeRoot() {
        val nav = BackStackNavigator()
        assertFalse(nav.canPop())
        assertEquals(NavRoute.TODAY, nav.current.route)

        assertTrue(nav.push(NavStackEntry(NavRoute.PROPHETS)))
        assertTrue(nav.push(NavStackEntry(NavRoute.CALCULATOR)))
        assertTrue(nav.push(NavStackEntry(NavRoute.SPIRITUALITY, SpiritSubTab.QURAN)))
        // Duplicate push should return false and not pollute history
        assertFalse(nav.push(NavStackEntry(NavRoute.SPIRITUALITY, SpiritSubTab.QURAN)))

        assertTrue(nav.canPop())
        assertTrue(nav.pop())
        assertEquals(NavRoute.CALCULATOR, nav.current.route)

        assertTrue(nav.pop())
        assertEquals(NavRoute.PROPHETS, nav.current.route)

        assertTrue(nav.pop())
        assertEquals(NavRoute.TODAY, nav.current.route)

        assertFalse(nav.pop())
    }

    @Test
    fun audioCatalogIncludesAllAdhanAndSalawatVoicesAndFiveMinInterval() {
        assertEquals(11, CatalogData.adhanVoices.size)
        assertEquals(7, CatalogData.salawatVoices.size)
        assertTrue(5 in CatalogData.salawatIntervalsMin)
        assertEquals("adhan_makkah", CatalogData.resolveAdhanSoundName("makkah"))
        assertEquals("salawat_mansour", CatalogData.resolveSalawatSoundName("salawat_mansour"))
        assertEquals(CatalogData.CUSTOM_ADHAN_ID, CatalogData.resolveAdhanSoundName(CatalogData.CUSTOM_ADHAN_ID))
    }
}
