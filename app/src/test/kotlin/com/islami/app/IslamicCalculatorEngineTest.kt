package com.islami.app

import com.islami.app.domain.IslamicCalculatorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IslamicCalculatorEngineTest {

    @Test
    fun zakatCalculatesPureGoldEquivalentsAndThresholdAccurately() {
        val below = IslamicCalculatorEngine.calculateZakat(
            goldPricePerGram = 4000.0,
            silverPricePerGram = 50.0,
            cashSavings = 100000.0,
            gold24Grams = 0.0,
            gold21Grams = 0.0,
            gold18Grams = 0.0,
            silverGrams = 0.0,
            investments = 0.0,
            debts = 0.0,
            useGoldNisab = true
        )
        assertEquals(340000.0, below.nisabThreshold, 0.01)
        assertFalse(below.isDue)
        assertEquals(0.0, below.zakatAmount, 0.01)

        val above = IslamicCalculatorEngine.calculateZakat(
            goldPricePerGram = 4000.0,
            silverPricePerGram = 50.0,
            cashSavings = 400000.0,
            gold24Grams = 10.0,
            gold21Grams = 24.0, // = 21g pure gold
            gold18Grams = 24.0, // = 18g pure gold
            silverGrams = 0.0,
            investments = 100000.0,
            debts = 96000.0,
            useGoldNisab = true
        )
        assertEquals(49.0, above.pureGoldGrams, 0.01)
        assertEquals(696000.0, above.totalAssets, 0.01)
        assertEquals(600000.0, above.netWealth, 0.01)
        assertTrue(above.isDue)
        assertEquals(15000.0, above.zakatAmount, 0.01)
    }

    @Test
    fun inheritanceAppliesUmariyyahAwlAndResiduaryRules() {
        val standard = IslamicCalculatorEngine.calculateInheritance(
            totalEstate = 120000.0,
            debtsAndBequest = 20000.0,
            hasHusband = true,
            wifeCount = 0,
            hasFather = false,
            hasMother = false,
            sons = 1,
            daughters = 1,
            fullBrothers = 0,
            fullSisters = 0,
            isAr = true
        )
        assertEquals(100000.0, standard.netEstate, 0.01)
        val totalDistributed = standard.shares.sumOf { it.amount }
        assertEquals(100000.0, totalDistributed, 1.0)
        assertEquals(25000.0, standard.shares.first().amount, 1.0)

        // Al-Umariyyah: Husband (1/2) + Mother (1/3 of remainder = 1/6) + Father (residuary = 1/3)
        val umariyyah = IslamicCalculatorEngine.calculateInheritance(
            totalEstate = 60000.0,
            debtsAndBequest = 0.0,
            hasHusband = true,
            wifeCount = 0,
            hasFather = true,
            hasMother = true,
            sons = 0,
            daughters = 0,
            fullBrothers = 0,
            fullSisters = 0,
            isAr = false
        )
        assertTrue(umariyyah.notes.any { it.contains("Umariyyah") })
        assertEquals(60000.0, umariyyah.shares.sumOf { it.amount }, 1.0)

        // Awl case: Husband (1/2) + 2 Daughters? No, Husband(1/4) + Father(1/6) + Mother(1/6) + 2 Daughters(2/3) = 15/12 -> Awl
        val awlCase = IslamicCalculatorEngine.calculateInheritance(
            totalEstate = 150000.0,
            debtsAndBequest = 0.0,
            hasHusband = true,
            wifeCount = 0,
            hasFather = true,
            hasMother = true,
            sons = 0,
            daughters = 2,
            fullBrothers = 0,
            fullSisters = 0,
            isAr = false
        )
        assertTrue(awlCase.notes.any { it.contains("Awl") })
        assertEquals(150000.0, awlCase.shares.sumOf { it.amount }, 5.0)
    }

    @Test
    fun obligationsHijriAndNightDivisionsComputeDeterministically() {
        val ob = IslamicCalculatorEngine.calculateObligations(
            householdMembers = 5,
            fitrPerPerson = 40.0,
            missedFastDays = 6,
            mealCost = 50.0
        )
        assertEquals(200.0, ob.fitrTotal, 0.01)
        assertEquals(300.0, ob.fidyahTotal, 0.01)
        assertEquals(500.0, ob.oathKaffarahTotal, 0.01)

        val hijri = IslamicCalculatorEngine.gregorianToHijri(2026, 3, 20)
        assertEquals(1447, hijri.year)
        assertTrue(hijri.month in 9..10)

        val night = IslamicCalculatorEngine.calculateNightDivisions(
            maghribMs = 0L,
            nextFajrMs = 9L * 3600_000L
        )
        assertEquals(4L * 3600_000L + 1800_000L, night.midnightMs)
        assertEquals(6L * 3600_000L, night.lastThirdMs)
    }
}
