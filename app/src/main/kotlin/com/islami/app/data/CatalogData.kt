package com.islami.app.data

object CatalogData {
    const val CUSTOM_ADHAN_ID = "custom_adhan"
    const val CUSTOM_SALAWAT_ID = "custom_salawat"
    const val SALAWAT_GENTLE_BELL_ID = "salawat_gentle_bell"
    const val SALAWAT_SPEECH_ID = "salawat_speech_ar"

    val salawatIntervalsMin = listOf(1, 5, 10, 15, 30, 60)

    val tasbihPresets = listOf(
        "سبحان الله",
        "الحمد لله",
        "الله أكبر",
        "أستغفر الله العظيم",
        "لا إله إلا الله",
        "اللهم صلِّ على محمد"
    )

    val adhanVoices = listOf(
        AdhanVoice("makkah", "adhan_makkah", "أذان الحرم المكي", "المسجد الحرام"),
        AdhanVoice("madinah", "adhan_madinah", "أذان الحرم المدني", "المسجد النبوي"),
        AdhanVoice("alaqsa", "adhan_alaqsa", "أذان المسجد الأقصى", "القدس الشريف"),
        AdhanVoice("alafasy", "adhan_alafasy", "مشاري راشد العفاسي", "الكويت"),
        AdhanVoice("abdulbasit", "adhan_abdulbasit", "عبد الباسط عبد الصمد", "مصر"),
        AdhanVoice("minshawi", "adhan_minshawi", "محمد صديق المنشاوي", "مصر"),
        AdhanVoice("qatami", "adhan_qatami", "ناصر القطامي", "السعودية"),
        AdhanVoice("refaat", "adhan_refaat", "محمد رفعت", "مصر"),
        AdhanVoice("nuynea", "adhan_nuynea", "أحمد نعينع", "مصر"),
        AdhanVoice("deghreri", "adhan_deghreri", "حمد الدغريري", "السعودية"),
        AdhanVoice("zahrani", "adhan_zahrani", "منصور الزهراني", "السعودية")
    )

    val salawatVoices = listOf(
        SalawatVoice("salawat_mansour", "salawat_mansour", "الشيخ منصور السالمي", "تلاوة مؤثرة · مدمج", 12),
        SalawatVoice("salawat_classic", "salawat_classic", "صوت التذكير السريع", "الصلاة على محمد ﷺ", 4),
        SalawatVoice("salawat_chime", "salawat_chime", "نغمة صلي على محمد ﷺ", "صوت هادئ للإشعارات", 5),
        SalawatVoice("salawat_clear", "salawat_clear", "نداء صلى على محمد", "واضح للتنبيهات", 6),
        SalawatVoice("salawat_soft", "salawat_soft", "تذكير ناعم هادئ", "خفيف ومريح للأذن", 4),
        SalawatVoice(SALAWAT_GENTLE_BELL_ID, null, "رنة تنبيه هادئة لطيفة", "نغمة مدمجة دون كلام", 2),
        SalawatVoice(SALAWAT_SPEECH_ID, null, "نطق صوتي محلي", "عبر ناطق الجهاز بالعربية", 4)
    )

    val salawatMessages = listOf(
        "اللهم صلِّ وسلِّم على نبينا محمد ﷺ — من صلى عليه صلاة صلى الله عليه بها عشراً.",
        "عطّر لسانك بالصلاة على رسول الله ﷺ: اللهم صلِّ على محمد وعلى آل محمد.",
        "صلِّ على الحبيب المصطفى ﷺ لتنال السكينة والبركة في يومك."
    )

    val worldCities = listOf(
        CityPreset("cairo", "القاهرة", "مصر", 30.0444, 31.2357, CalcMethod.EGYPT),
        CityPreset("makkah", "مكة المكرمة", "السعودية", 21.4225, 39.8262, CalcMethod.UMM_AL_QURA),
        CityPreset("madinah", "المدينة المنورة", "السعودية", 24.4672, 39.6112, CalcMethod.UMM_AL_QURA),
        CityPreset("riyadh", "الرياض", "السعودية", 24.7136, 46.6753, CalcMethod.UMM_AL_QURA),
        CityPreset("dubai", "دبي", "الإمارات", 25.2048, 55.2708, CalcMethod.UMM_AL_QURA),
        CityPreset("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, CalcMethod.MWL),
        CityPreset("amman", "عمّان", "الأردن", 31.9539, 35.9106, CalcMethod.MWL),
        CityPreset("casablanca", "الدار البيضاء", "المغرب", 33.5731, -7.5898, CalcMethod.MWL),
        CityPreset("karachi", "كراتشي", "باكستان", 24.8607, 67.0011, CalcMethod.KARACHI),
        CityPreset("london", "لندن", "المملكة المتحدة", 51.5072, -0.1276, CalcMethod.MWL)
    )

    val adhkarList = listOf(
        DhikrItem("d1", "أَعُوذُ بِاللَّهِ مِنَ الشَّيْطَانِ الرَّجِيمِ — آية الكرسي", 1, "صباحاً ومساءً"),
        DhikrItem("d2", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", 100, "حُطَّت خطاياه وإن كانت مثل زبد البحر"),
        DhikrItem("d3", "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ", 10, "حرز عظيم"),
        DhikrItem("d4", "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ", 10, "أفضل الذكر والبركة"),
        DhikrItem("d5", "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ", 7, "يكفيه الله ما أهمه")
    )

    val duasList = listOf(
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْهُدَى وَالتُّقَى وَالْعَفَافَ وَالْغِنَى.",
        "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ.",
        "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ.",
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ.",
        "اللَّهُمَّ ارْزُقْنِي الصَّبْرَ وَالثَّبَاتَ وَالْعَافِيَةَ فِي الدِّينِ وَالدُّنْيَا."
    )

    val guidanceTips = listOf(
        "ابدأ يومك بصلاة الفجر وأذكار الصباح؛ فهي مفتاح الطمأنينة والبركة.",
        "المداومة على ورد قرآني يومي ولو صفحة واحدة تبني ثباتاً روحياً عميقاً.",
        "تصدّق بجزء مما تدّخره ليضاعف الله لك الأجر والبركة في الرزق.",
        "اضبط منبه الصلاة على النبي ﷺ كل ٥ أو ١٥ دقيقة ليبقى قلبك معطراً بالذكر."
    )

    fun resolveAdhanSoundName(voiceId: String): String =
        if (voiceId == CUSTOM_ADHAN_ID) CUSTOM_ADHAN_ID
        else adhanVoices.firstOrNull { it.id == voiceId }?.resName ?: "adhan_makkah"

    fun resolveSalawatSoundName(voiceId: String): String = when (voiceId) {
        CUSTOM_SALAWAT_ID -> CUSTOM_SALAWAT_ID
        SALAWAT_GENTLE_BELL_ID -> SALAWAT_GENTLE_BELL_ID
        SALAWAT_SPEECH_ID -> SALAWAT_SPEECH_ID
        else -> salawatVoices.firstOrNull { it.id == voiceId }?.resName ?: "salawat_mansour"
    }
}
