package com.islami.app.domain

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

data class ZakatCalculationResult(
    val pureGoldGrams: Double,
    val totalAssets: Double,
    val netWealth: Double,
    val nisabThreshold: Double,
    val isDue: Boolean,
    val zakatAmount: Double
)

data class HeirShare(
    val labelAr: String,
    val labelEn: String,
    val fractionPercentText: String,
    val amount: Double
)

data class InheritanceResult(
    val netEstate: Double,
    val shares: List<HeirShare>,
    val notes: List<String>
)

data class ObligationsResult(
    val fitrTotal: Double,
    val fidyahTotal: Double,
    val oathKaffarahTotal: Double
)

data class HijriDateResult(
    val year: Int,
    val month: Int,
    val day: Int,
    val monthNameAr: String,
    val monthNameEn: String
)

data class NightDivisions(
    val maghribMs: Long,
    val midnightMs: Long,
    val lastThirdMs: Long,
    val nextFajrMs: Long
)

object IslamicCalculatorEngine {
    val hijriMonthsAr = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )

    val hijriMonthsEn = listOf(
        "Muharram", "Safar", "Rabi' I", "Rabi' II", "Jumada I", "Jumada II",
        "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    )

    fun calculateZakat(
        goldPricePerGram: Double,
        silverPricePerGram: Double,
        cashSavings: Double,
        gold24Grams: Double,
        gold21Grams: Double,
        gold18Grams: Double,
        silverGrams: Double,
        investments: Double,
        debts: Double,
        useGoldNisab: Boolean
    ): ZakatCalculationResult {
        val gp = goldPricePerGram.coerceAtLeast(0.0)
        val sp = silverPricePerGram.coerceAtLeast(0.0)
        val pureGold = gold24Grams.coerceAtLeast(0.0) +
            gold21Grams.coerceAtLeast(0.0) * (21.0 / 24.0) +
            gold18Grams.coerceAtLeast(0.0) * (18.0 / 24.0)
        val totalAssets = cashSavings.coerceAtLeast(0.0) +
            pureGold * gp +
            silverGrams.coerceAtLeast(0.0) * sp +
            investments.coerceAtLeast(0.0)
        val netWealth = max(0.0, totalAssets - debts.coerceAtLeast(0.0))
        val nisab = if (useGoldNisab) 85.0 * gp else 595.0 * sp
        val isDue = nisab > 0.0 && netWealth >= nisab
        val zakatAmount = if (isDue) netWealth * 0.025 else 0.0
        return ZakatCalculationResult(
            pureGoldGrams = pureGold,
            totalAssets = totalAssets,
            netWealth = netWealth,
            nisabThreshold = nisab,
            isDue = isDue,
            zakatAmount = zakatAmount
        )
    }

    fun calculateInheritance(
        totalEstate: Double,
        debtsAndBequest: Double,
        hasHusband: Boolean,
        wifeCount: Int,
        hasFather: Boolean,
        hasMother: Boolean,
        sons: Int,
        daughters: Int,
        fullBrothers: Int,
        fullSisters: Int,
        isAr: Boolean
    ): InheritanceResult {
        val net = max(0.0, totalEstate.coerceAtLeast(0.0) - debtsAndBequest.coerceAtLeast(0.0))
        val safeWives = if (hasHusband) 0 else wifeCount.coerceAtLeast(0)
        val safeSons = sons.coerceAtLeast(0)
        val safeDaughters = daughters.coerceAtLeast(0)
        val safeBrothers = fullBrothers.coerceAtLeast(0)
        val safeSisters = fullSisters.coerceAtLeast(0)

        val hasDesc = safeSons > 0 || safeDaughters > 0
        val sibCount = safeBrothers + safeSisters
        val hasMultiSib = sibCount >= 2

        val fixedShares = mutableListOf<Triple<String, String, Double>>()
        val notes = mutableListOf<String>()

        if (hasHusband) {
            val f = if (hasDesc) 0.25 else 0.5
            fixedShares.add(Triple("الزوج", "Husband", f))
        } else if (safeWives > 0) {
            val f = if (hasDesc) 0.125 else 0.25
            fixedShares.add(Triple("الزوجات ($safeWives)", "Wives ($safeWives)", f))
        }

        val umariyyah = !hasDesc && !hasMultiSib && hasFather && hasMother && (hasHusband || safeWives > 0)
        if (hasMother) {
            if (umariyyah) {
                val sp = if (hasHusband) 0.5 else 0.25
                fixedShares.add(Triple("الأم (ثلث الباقي)", "Mother (1/3 remainder)", (1.0 - sp) / 3.0))
                notes.add(
                    if (isAr) "مسألة غرّاوية (عمرية): تأخذ الأم ثلث الباقي بعد فرض الزوج/الزوجة."
                    else "Al-Umariyyah case: Mother takes 1/3 of remainder."
                )
            } else {
                val f = if (hasDesc || hasMultiSib) (1.0 / 6.0) else (1.0 / 3.0)
                fixedShares.add(Triple("الأم", "Mother", f))
            }
        }
        if (hasFather && hasDesc) {
            fixedShares.add(Triple("الأب (فرضاً)", "Father (fixed)", 1.0 / 6.0))
        }
        if (safeSons == 0 && safeDaughters > 0) {
            val f = if (safeDaughters == 1) 0.5 else (2.0 / 3.0)
            fixedShares.add(
                Triple(
                    if (safeDaughters == 1) "بنت واحدة" else "بنات ($safeDaughters)",
                    "Daughters ($safeDaughters)",
                    f
                )
            )
        }

        val sumFixed = fixedShares.sumOf { it.third }
        val shares = mutableListOf<HeirShare>()

        if (sumFixed > 1.0001) {
            notes.add(
                if (isAr) "عَوْل: زادت الفروض على أصل التركة فخُفّضت بالتناسب."
                else "Awl applied: fixed shares scaled proportionally."
            )
            fixedShares.forEach { (ar, en, f) ->
                val norm = f / sumFixed
                shares.add(HeirShare(ar, en, "${round(norm * 1000) / 10.0}%", net * norm))
            }
        } else {
            fixedShares.forEach { (ar, en, f) ->
                shares.add(HeirShare(ar, en, "${round(f * 1000) / 10.0}%", net * f))
            }
            val rem = max(0.0, 1.0 - sumFixed)
            if (rem > 0.0001) {
                when {
                    safeSons > 0 -> {
                        val units = safeSons * 2 + safeDaughters
                        val sonShare = rem * (safeSons * 2.0 / units)
                        shares.add(
                            HeirShare(
                                "أبناء ($safeSons)",
                                "Sons ($safeSons)",
                                "${round(sonShare * 1000) / 10.0}%",
                                net * sonShare
                            )
                        )
                        if (safeDaughters > 0) {
                            val dShare = rem * (safeDaughters.toDouble() / units)
                            shares.add(
                                HeirShare(
                                    "بنات ($safeDaughters)",
                                    "Daughters ($safeDaughters)",
                                    "${round(dShare * 1000) / 10.0}%",
                                    net * dShare
                                )
                            )
                        }
                    }
                    hasFather -> {
                        shares.add(
                            HeirShare(
                                "الأب (تعصيباً)",
                                "Father (residuary)",
                                "${round(rem * 1000) / 10.0}%",
                                net * rem
                            )
                        )
                    }
                    sibCount > 0 -> {
                        if (safeBrothers > 0) {
                            val units = safeBrothers * 2 + safeSisters
                            val bShare = rem * (safeBrothers * 2.0 / units)
                            shares.add(
                                HeirShare(
                                    "إخوة أشقاء ($safeBrothers)",
                                    "Full Brothers ($safeBrothers)",
                                    "${round(bShare * 1000) / 10.0}%",
                                    net * bShare
                                )
                            )
                            if (safeSisters > 0) {
                                val sShare = rem * (safeSisters.toDouble() / units)
                                shares.add(
                                    HeirShare(
                                        "أخوات شقيقات ($safeSisters)",
                                        "Full Sisters ($safeSisters)",
                                        "${round(sShare * 1000) / 10.0}%",
                                        net * sShare
                                    )
                                )
                            }
                        } else if (safeDaughters > 0) {
                            shares.add(
                                HeirShare(
                                    "أخوات شقيقات (عصبة مع الغير)",
                                    "Full Sisters (residuary)",
                                    "${round(rem * 1000) / 10.0}%",
                                    net * rem
                                )
                            )
                        }
                    }
                }
            }
        }

        return InheritanceResult(netEstate = net, shares = shares, notes = notes)
    }

    fun calculateObligations(
        householdMembers: Int,
        fitrPerPerson: Double,
        missedFastDays: Int,
        mealCost: Double
    ): ObligationsResult {
        val safeMembers = householdMembers.coerceAtLeast(0)
        val safeFitr = fitrPerPerson.coerceAtLeast(0.0)
        val safeDays = missedFastDays.coerceAtLeast(0)
        val safeMeal = mealCost.coerceAtLeast(0.0)
        return ObligationsResult(
            fitrTotal = safeMembers * safeFitr,
            fidyahTotal = safeDays * safeMeal,
            oathKaffarahTotal = 10.0 * safeMeal
        )
    }

    fun gregorianToHijri(year: Int, month1Based: Int, day: Int): HijriDateResult {
        val a = (14 - month1Based) / 12
        val y = year + 4800 - a
        val m = month1Based + 12 * a - 3
        val jd = day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
        var l = jd - 1948440 + 10632
        val n = floor((l - 1) / 10631.0).toInt()
        l = l - 10631 * n + 354
        val j = (floor((10985 - l) / 5316.0).toInt()) * (floor((50 * l) / 17719.0).toInt()) +
            (floor(l / 5670.0).toInt()) * (floor((43 * l) / 15238.0).toInt())
        l = l - (floor((30 - j) / 15.0).toInt()) * (floor((17719 * j) / 50.0).toInt()) -
            (floor(j / 16.0).toInt()) * (floor((15238 * j) / 43.0).toInt()) + 29
        val hMonth = floor((24 * l) / 709.0).toInt().coerceIn(1, 12)
        val hDay = l - floor((709 * hMonth) / 24.0).toInt()
        val hYear = 30 * n + j - 30
        return HijriDateResult(
            year = hYear,
            month = hMonth,
            day = hDay,
            monthNameAr = hijriMonthsAr[hMonth - 1],
            monthNameEn = hijriMonthsEn[hMonth - 1]
        )
    }

    fun calculateNightDivisions(maghribMs: Long, nextFajrMs: Long): NightDivisions {
        val nightLen = (nextFajrMs - maghribMs).coerceAtLeast(60L * 60L * 1000L)
        return NightDivisions(
            maghribMs = maghribMs,
            midnightMs = maghribMs + nightLen / 2L,
            lastThirdMs = nextFajrMs - nightLen / 3L,
            nextFajrMs = nextFajrMs
        )
    }
}
