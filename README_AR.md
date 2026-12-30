# تطبيق إِسْلَامِي — مشروع Android Native مستقل (Kotlin + Jetpack Compose)

تمت إزالة البنية القديمة (Web / React / Vite / JavaScript / TypeScript / HTML / CSS / Capacitor / WebView / Java) بالكامل، وإعادة بناء التطبيق كمشروع **Android Native نقي ١٠٠٪ بلغة Kotlin**.

## التقنيات المستخدمة
- **اللغة**: Kotlin 2.0 فقط (بدون أي ملفات `.java`).
- **الواجهة**: Jetpack Compose + Material 3 + دعم كامل للغة العربية RTL والإنجليزية LTR.
- **المعمارية والتنقل**: `IslamiViewModel` (`AndroidViewModel` + `StateFlow`) + `Navigation Compose` (`NavHost` + `BackHandler`).
- **التخزين المحلي**: Jetpack DataStore (`Preferences DataStore`) + قاعدة بيانات `Room` (مع KSP) + `Device-Protected Storage` للإقلاع المباشر.
- **الصوت والقرآن**: Media3 `ExoPlayer` لقراءة القرآن الكريم وحفظ السور محلياً + `MediaPlayer` / `AudioTrack` / `TextToSpeech` داخل خدمة الأذان الأمامية.
- **الجدولة في الخلفية**: `AlarmManager` (`setAlarmClock` / `setExactAndAllowWhileIdle`) + `BroadcastReceiver` + `ForegroundService` (`mediaPlayback`) + `BootRescheduleReceiver` (`LOCKED_BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `LOCALE_CHANGED`) + `JobScheduler` Watchdog + منع تكرار الأذان + دعم استثناء البطارية والتشغيل التلقائي لأجهزة Infinix وXOS وغيرها.
- **الأدوات والمحتوى المحلي دون إنترنت**:
  - المصحف كاملاً (١١٤ سورة بالرسم العثماني مع **وضع صفحات المصحف** و**قائمة الآيات** والعلامات).
  - قصص الأنبياء كاملةً في **قارئ كتاب بنظام المصحف** (فهرس فصول، ثيمات ورق متعددة، تقليب صفحات دون تمرير، لوحات تحترم عدم إظهار وجوه الأنبياء أو الصالحين).
  - الحاسبة الإسلامية الشاملة (الزكاة، المواريث بالعول والعمرية، زكاة الفطر والفدية والكفارة، المحول الهجري، وأقسام الليل والثلث الأخير).
  - الأحاديث النبوية والقدسية (عربي/إنجليزي)، الأذكار، الأدعية، القبلة المباشرة (`SensorManager`)، التسبيح، والتسميع الصوتي (`SpeechRecognizer`).
  - ميزة الإقلاع عن التدخين محذوفة نهائياً.

## البناء والاختبار
```bash
./gradlew testDebugUnitTest assembleDebug
```
أو افتح المجلد الرئيسي مباشرة في **Android Studio**.
