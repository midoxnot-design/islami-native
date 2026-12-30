package com.islami.app.alarm

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.os.UserManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.islami.app.MainActivity
import com.islami.app.R
import com.islami.app.data.CalcMethod
import com.islami.app.data.CatalogData
import com.islami.app.data.PrayerLocation
import com.islami.app.data.QuranAudioManager
import com.islami.app.data.ReminderSettings
import com.islami.app.domain.AlarmSchedulePlanner
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class IslamiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread({
            try {
                NativeAlarmScheduler.ensureAlarmsArmed(applicationContext)
            } catch (e: Exception) {
                Log.w("IslamiApp", "Auto-arm failed", e)
            }
        }, "islami-native-arm").start()
    }
}

object NativeAlarmScheduler {
    private const val TAG = "IslamiNativeScheduler"
    private const val PREFS_NAME = "islami_native_alarms_v2"
    private const val KEY_ADHAN = "adhan_cfg"
    private const val KEY_SALAWAT = "salawat_cfg"
    private const val KEY_IDS = "alarm_ids"
    private const val KEY_ALARMS = "alarms_json"
    private const val KEY_LAST_ADHAN_KEY = "last_fired_adhan_key"
    private const val WATCHDOG_ALARM_ID = 9001
    private const val WATCHDOG_JOB_ID = 9002
    private const val ADHAN_DAYS = 14
    private const val SALAWAT_SLOTS = 36
    private val LOCK = Any()

    private fun prefs(context: Context): SharedPreferences {
        val appCtx = context.applicationContext ?: context
        val dpCtx = appCtx.createDeviceProtectedStorageContext()
        try {
            val um = appCtx.getSystemService(Context.USER_SERVICE) as? UserManager
            if (um == null || um.isUserUnlocked) {
                val dp = dpCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                if (!dp.contains(KEY_ADHAN) && !dp.contains(KEY_SALAWAT)) {
                    dpCtx.moveSharedPreferencesFrom(appCtx, PREFS_NAME)
                }
            }
        } catch (_: Exception) {}
        return dpCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    }

    /** Prevents duplicate Adhan playback for the same prayer and day across reboots or timezone shifts. */
    fun tryClaimAdhanSlot(context: Context, dedupKey: String?): Boolean = synchronized(LOCK) {
        if (dedupKey.isNullOrBlank()) return true
        val sp = prefs(context)
        if (sp.getString(KEY_LAST_ADHAN_KEY, null) == dedupKey) return false
        sp.edit().putString(KEY_LAST_ADHAN_KEY, dedupKey).commit()
        return true
    }

    fun scheduledCount(context: Context): Int = try {
        JSONArray(prefs(context).getString(KEY_IDS, "[]")).length()
    } catch (_: Exception) {
        0
    }

    fun syncFromSettings(context: Context, location: PrayerLocation, s: ReminderSettings): Int = synchronized(LOCK) {
        val adhanObj = JSONObject().apply {
            put("enabled", s.adhanEnabled)
            put("playAudio", s.adhanPlayAudio)
            put("soundName", CatalogData.resolveAdhanSoundName(s.adhanVoiceId))
            put("volume", s.adhanVolume.toDouble())
            put("vibrate", s.adhanVibrate)
            put("lat", location.lat)
            put("lng", location.lng)
            put("method", location.method.name)
            put("prayers", JSONObject().apply { s.prayersEnabled.forEach { (k, v) -> put(k, v) } })
        }
        val salawatObj = JSONObject().apply {
            put("enabled", s.salawatEnabled)
            put("playAudio", s.salawatPlayAudio)
            put("intervalMin", max(1, s.salawatIntervalMin))
            put("soundName", CatalogData.resolveSalawatSoundName(s.salawatVoiceId))
            put("volume", s.salawatVolume.toDouble())
            put("vibrate", s.salawatVibrate)
            put("quietEnabled", s.quietHoursEnabled)
            put("quietStart", s.quietStartHour)
            put("quietEnd", s.quietEndHour)
        }
        prefs(context).edit()
            .putString(KEY_ADHAN, adhanObj.toString())
            .putString(KEY_SALAWAT, salawatObj.toString())
            .commit()
        return rescheduleStoredAlarms(context)
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(AdhanPlaybackService.CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    AdhanPlaybackService.CHANNEL_ID,
                    "تشغيل الأذان والتذكير الصوتي",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(null, null)
                    enableVibration(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                }
            )
        }
        if (nm.getNotificationChannel(AdhanPlaybackService.SILENT_CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    AdhanPlaybackService.SILENT_CHANNEL_ID,
                    "ملخص تنبيهات الأذان والصلاة على النبي ﷺ",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
        }
    }

    private fun seedDefaultsIfMissing(sp: SharedPreferences) {
        if (sp.contains(KEY_ADHAN) || sp.contains(KEY_SALAWAT)) return
        val adhan = JSONObject().apply {
            put("enabled", true)
            put("playAudio", true)
            put("soundName", "adhan_makkah")
            put("volume", 0.9)
            put("vibrate", true)
            put("lat", 30.0444)
            put("lng", 31.2357)
            put("method", CalcMethod.EGYPT.name)
        }
        val salawat = JSONObject().apply {
            put("enabled", true)
            put("playAudio", true)
            put("intervalMin", 5)
            put("soundName", "salawat_mansour")
            put("volume", 0.9)
            put("vibrate", true)
        }
        sp.edit().putString(KEY_ADHAN, adhan.toString()).putString(KEY_SALAWAT, salawat.toString()).commit()
    }

    fun ensureAlarmsArmed(context: Context): Int = synchronized(LOCK) {
        ensureChannels(context)
        val sp = prefs(context)
        seedDefaultsIfMissing(sp)
        val raw = sp.getString(KEY_ALARMS, null)
        if (raw.isNullOrEmpty() || !isPending(context, WATCHDOG_ALARM_ID)) {
            return rescheduleStoredAlarms(context)
        }
        scheduleJobWatchdog(context)
        return try { JSONArray(sp.getString(KEY_IDS, "[]")).length() } catch (_: Exception) { 0 }
    }

    fun rescheduleStoredAlarms(context: Context): Int = synchronized(LOCK) {
        ensureChannels(context)
        val sp = prefs(context)
        seedDefaultsIfMissing(sp)
        val adhan = try { JSONObject(sp.getString(KEY_ADHAN, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        val salawat = try { JSONObject(sp.getString(KEY_SALAWAT, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        val built = buildAlarmsJson(adhan, salawat)
        cancelAll(context)
        sp.edit().putString(KEY_ALARMS, built.toString()).commit()
        val count = scheduleAll(context, built)
        scheduleWatchdog(context)
        scheduleJobWatchdog(context)
        return count
    }

    private fun buildAlarmsJson(adhan: JSONObject, salawat: JSONObject): JSONArray {
        val method = CalcMethod.entries.firstOrNull { it.name == adhan.optString("method", "EGYPT") } ?: CalcMethod.EGYPT
        val prayersObj = adhan.optJSONObject("prayers")
        val prayersMap = mutableMapOf<String, Boolean>()
        if (prayersObj != null) {
            val keys = prayersObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                prayersMap[k] = prayersObj.optBoolean(k, true)
            }
        }
        val planned = AlarmSchedulePlanner.planSchedule(
            nowMs = System.currentTimeMillis(),
            timeZone = TimeZone.getDefault(),
            lat = adhan.optDouble("lat", 30.0444),
            lng = adhan.optDouble("lng", 31.2357),
            method = method,
            adhanEnabled = adhan.optBoolean("enabled", true),
            adhanPlayAudio = adhan.optBoolean("playAudio", true),
            adhanSoundName = adhan.optString("soundName", "adhan_makkah"),
            adhanVolume = adhan.optDouble("volume", 0.9).toFloat(),
            adhanVibrate = adhan.optBoolean("vibrate", true),
            prayersEnabled = prayersMap,
            salawatEnabled = salawat.optBoolean("enabled", true),
            salawatPlayAudio = salawat.optBoolean("playAudio", true),
            salawatIntervalMin = max(1, salawat.optInt("intervalMin", 5)),
            salawatSoundName = salawat.optString("soundName", "salawat_mansour"),
            salawatVolume = salawat.optDouble("volume", 0.9).toFloat(),
            salawatVibrate = salawat.optBoolean("vibrate", true),
            quietHoursEnabled = salawat.optBoolean("quietEnabled", false),
            quietStartHour = salawat.optInt("quietStart", 23),
            quietEndHour = salawat.optInt("quietEnd", 6),
            salawatMessages = CatalogData.salawatMessages,
            adhanDays = ADHAN_DAYS,
            salawatSlots = SALAWAT_SLOTS,
            isAr = true
        )

        val out = JSONArray()
        planned.forEach { slot ->
            out.put(JSONObject().apply {
                put("id", slot.id)
                put("kind", slot.kind)
                if (slot.dedupKey.isNotEmpty()) put("dedupKey", slot.dedupKey)
                put("triggerAtMs", slot.triggerAtMs)
                put("title", slot.title)
                put("body", slot.body)
                put("soundName", slot.soundName)
                put("playAudio", slot.playAudio)
                put("vibrate", slot.vibrate)
                put("volume", slot.volume.toDouble())
            })
        }
        return out
    }

    private fun scheduleAll(context: Context, alarms: JSONArray): Int {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return 0
        val exact = canScheduleExact(context)
        val ids = JSONArray()
        val showIntent = PendingIntent.getActivity(
            context,
            9900,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        var count = 0
        for (i in 0 until alarms.length()) {
            val o = alarms.optJSONObject(i) ?: continue
            val id = o.optInt("id", 0)
            val triggerAt = o.optLong("triggerAtMs", 0L)
            if (id <= 0 || triggerAt <= System.currentTimeMillis() + 3000L) continue
            val pi = PendingIntent.getBroadcast(
                context,
                id,
                Intent(context, AdhanAlarmReceiver::class.java).apply {
                    action = "com.islami.app.ALARM_$id"
                    putExtra("alarmId", id)
                    putExtra("kind", o.optString("kind", "adhan"))
                    putExtra("title", o.optString("title", "إِسْلَامِي"))
                    putExtra("body", o.optString("body", ""))
                    putExtra("soundName", o.optString("soundName", "adhan_makkah"))
                    putExtra("playAudio", o.optBoolean("playAudio", true))
                    putExtra("vibrate", o.optBoolean("vibrate", true))
                    putExtra("volume", o.optDouble("volume", 0.9).toFloat())
                    val dk = o.optString("dedupKey", "")
                    if (dk.isNotEmpty()) putExtra("dedupKey", dk)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                if (o.optString("kind") == "adhan" && exact) {
                    am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showIntent), pi)
                } else if (exact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
                ids.put(id)
                count++
            } catch (e: SecurityException) {
                Log.w(TAG, "Exact alarm fallback for id=$id", e)
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                ids.put(id)
                count++
            }
        }
        prefs(context).edit().putString(KEY_IDS, ids.toString()).commit()
        return count
    }

    private fun scheduleWatchdog(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            WATCHDOG_ALARM_ID,
            Intent(context, AdhanAlarmReceiver::class.java).apply {
                action = "com.islami.app.ALARM_$WATCHDOG_ALARM_ID"
                putExtra("kind", "watchdog")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val at = System.currentTimeMillis() + 3L * 60L * 60L * 1000L
        try {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun scheduleJobWatchdog(context: Context) {
        val js = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (js.getPendingJob(WATCHDOG_JOB_ID) != null) return
        val info = JobInfo.Builder(
            WATCHDOG_JOB_ID,
            ComponentName(context, AlarmWatchdogJobService::class.java)
        )
            .setPersisted(true)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
            .setPeriodic(15L * 60L * 1000L)
            .build()
        js.schedule(info)
    }

    private fun isPending(context: Context, id: Int): Boolean =
        PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, AdhanAlarmReceiver::class.java).apply { action = "com.islami.app.ALARM_$id" },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) != null

    fun cancelAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        for (id in (1000..1120) + (2000..2120) + listOf(WATCHDOG_ALARM_ID)) {
            val pi = PendingIntent.getBroadcast(
                context,
                id,
                Intent(context, AdhanAlarmReceiver::class.java).apply { action = "com.islami.app.ALARM_$id" },
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }
}

object OemPowerHelper {
    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isFullScreenIntentAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return true
        return nm.canUseFullScreenIntent()
    }

    fun areNotificationsEnabled(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.areNotificationsEnabled()
    }

    fun openBatteryOptimizationSettings(context: Context) {
        try {
            val intent = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Exception) {}
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Exception) {}
        }
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Exception) {}
        }
    }

    fun openNotificationSettings(context: Context) {
        try {
            val intent = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    /** Targets Infinix/TECNO/Itel XOS (Transsion), Xiaomi MIUI, Huawei EMUI, Oppo, Vivo, and Samsung. */
    fun openAutostartSettings(context: Context): Boolean {
        val pkg = context.packageName
        val candidates = listOf(
            Intent().setClassName("com.transsion.phonemanager", "com.itel.autobootmanager.activity.AutoBootMgrActivity"),
            Intent().setClassName("com.transsion.phonemanager", "com.transsion.phonemanager.MainActivity"),
            Intent().setClassName("com.transsion.smartmanager", "com.transsion.smartmanager.MainActivity"),
            Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            Intent().setClassName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            Intent().setClassName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            Intent().setClassName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            Intent().setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            Intent().setClassName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = android.net.Uri.parse("package:$pkg") }
        )
        for (intent in candidates) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Exception) {}
        }
        return false
    }
}

class AlarmWatchdogJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        Thread({
            try {
                NativeAlarmScheduler.ensureAlarmsArmed(applicationContext)
            } finally {
                jobFinished(params, false)
            }
        }, "islami-job").start()
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true
}

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        Thread({
            try {
                val action = intent?.action.orEmpty()
                if (action == Intent.ACTION_USER_PRESENT || action == "android.intent.action.USER_UNLOCKED") {
                    NativeAlarmScheduler.ensureAlarmsArmed(context.applicationContext)
                } else {
                    NativeAlarmScheduler.rescheduleStoredAlarms(context.applicationContext)
                }
            } finally {
                pending.finish()
            }
        }, "islami-boot").start()
    }
}

class AdhanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        intent ?: return
        val kind = intent.getStringExtra("kind") ?: "adhan"
        if (kind == "watchdog") {
            val pending = goAsync()
            Thread({
                try { NativeAlarmScheduler.ensureAlarmsArmed(context.applicationContext) }
                finally { pending.finish() }
            }, "islami-wd").start()
            return
        }
        if (kind == "adhan" && !NativeAlarmScheduler.tryClaimAdhanSlot(context, intent.getStringExtra("dedupKey"))) {
            val pending = goAsync()
            Thread({
                try { NativeAlarmScheduler.rescheduleStoredAlarms(context.applicationContext) }
                finally { pending.finish() }
            }, "islami-dedup").start()
            return
        }
        if (kind != "adhan" && AdhanPlaybackService.isAdhanActive) {
            return
        }
        val svc = Intent(context, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_PLAY
            putExtras(intent)
        }
        ContextCompat.startForegroundService(context, svc)
        val pending = goAsync()
        Thread({
            try { NativeAlarmScheduler.rescheduleStoredAlarms(context.applicationContext) }
            finally { pending.finish() }
        }, "islami-replenish").start()
    }
}

class AdhanPlaybackService : Service() {
    private val tokenGen = AtomicInteger(0)
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null
    private var tts: TextToSpeech? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastVolume: Float = 0.9f
    private var pausedByFocusLoss: Boolean = false
    private var lastKind: String = "adhan"
    private var lastTitle: String = ""
    private var lastBody: String = ""
    private var isPreview: Boolean = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                try {
                    val d = (lastVolume * 0.45f).coerceIn(0.1f, 1f)
                    mediaPlayer?.setVolume(d, d)
                } catch (_: Exception) {}
            }
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                tokenGen.incrementAndGet()
                stopEverything(postSummary = false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                try {
                    if (mediaPlayer?.isPlaying == true) {
                        mediaPlayer?.pause()
                        pausedByFocusLoss = true
                    }
                } catch (_: Exception) {}
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try {
                    val d = (lastVolume * 0.25f).coerceIn(0.05f, 1f)
                    mediaPlayer?.setVolume(d, d)
                } catch (_: Exception) {}
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                try {
                    mediaPlayer?.setVolume(lastVolume, lastVolume)
                    if (pausedByFocusLoss) {
                        pausedByFocusLoss = false
                        mediaPlayer?.start()
                    }
                } catch (_: Exception) {}
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            val filter = android.content.IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(noisyReceiver, filter)
            }
        } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            tokenGen.incrementAndGet()
            stopEverything(postSummary = false)
            return START_NOT_STICKY
        }

        val kind = intent.getStringExtra("kind") ?: "adhan"
        val isAdhan = kind == "adhan"
        val title = intent.getStringExtra("title") ?: if (isAdhan) "حان الآن موعد الأذان" else "صلِّ على رسول الله ﷺ"
        val body = intent.getStringExtra("body").orEmpty()
        val sound = intent.getStringExtra("soundName") ?: if (isAdhan) "adhan_makkah" else "salawat_mansour"
        val playAudio = intent.getBooleanExtra("playAudio", true)
        val vibrate = intent.getBooleanExtra("vibrate", true)
        val volume = intent.getFloatExtra("volume", 0.9f).coerceIn(0.1f, 1.0f)

        lastKind = kind
        lastTitle = title
        lastBody = body
        lastVolume = volume
        pausedByFocusLoss = false
        isPreview = intent.getBooleanExtra("isPreview", false)

        if (isAdhan) {
            try { QuranAudioManager.stop() } catch (_: Exception) {}
        }

        NativeAlarmScheduler.ensureChannels(this)
        val openPi = PendingIntent.getActivity(
            this,
            7710,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this,
            7711,
            Intent(this, AdhanPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.ifEmpty { title }))
            .setCategory(if (isAdhan) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(isAdhan && playAudio)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف الصوت", stopPi)
            .setContentIntent(openPi)
            .apply { if (isAdhan && !isPreview) setFullScreenIntent(openPi, true) }
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(7701, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(7701, notif)
        }

        if (vibrate) vibrateAlert(isAdhan)
        if (!playAudio) {
            stopEverything(postSummary = !isPreview)
            return START_NOT_STICKY
        }

        acquireWakeLock(if (isAdhan) 6 * 60_000L else 90_000L)
        isAdhanActive = isAdhan
        val token = tokenGen.incrementAndGet()
        stopMedia()

        when {
            !isAdhan && sound == CatalogData.SALAWAT_GENTLE_BELL_ID -> playChime(token, volume)
            !isAdhan && sound == CatalogData.SALAWAT_SPEECH_ID -> playTts(token, body.ifEmpty { title }, volume)
            sound == CatalogData.CUSTOM_ADHAN_ID || sound == CatalogData.CUSTOM_SALAWAT_ID -> {
                val f = File(filesDir, "custom_audio/${kind}_custom.bin")
                if (f.exists() && f.length() > 256) playFile(token, f, volume) else playRaw(token, sound, kind, volume)
            }
            else -> playRaw(token, sound, kind, volume)
        }
        return START_NOT_STICKY
    }

    private fun playRaw(token: Int, name: String, kind: String, volume: Float) {
        val clean = name.lowercase(Locale.ROOT).removeSuffix(".mp3").replace(Regex("[^a-z0-9_]"), "")
        val resId = resources.getIdentifier(clean, "raw", packageName)
            .takeIf { it != 0 }
            ?: resources.getIdentifier(if (kind == "adhan") "adhan_makkah" else "salawat_mansour", "raw", packageName)
        if (resId == 0) {
            playChime(token, volume)
            return
        }
        try {
            requestFocus()
            val afd = resources.openRawResourceFd(resId) ?: run { stopEverything(postSummary = false); return }
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnPreparedListener {
                    if (token == tokenGen.get()) {
                        it.setVolume(volume, volume)
                        it.start()
                    }
                }
                setOnCompletionListener { if (token == tokenGen.get()) stopEverything(postSummary = !isPreview) }
                setOnErrorListener { _, _, _ -> if (token == tokenGen.get()) stopEverything(postSummary = false); true }
                prepareAsync()
            }
        } catch (_: Exception) {
            stopEverything(postSummary = false)
        }
    }

    private fun playFile(token: Int, file: File, volume: Float) {
        try {
            requestFocus()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener {
                    if (token == tokenGen.get()) {
                        it.setVolume(volume, volume)
                        it.start()
                    }
                }
                setOnCompletionListener { if (token == tokenGen.get()) stopEverything(postSummary = !isPreview) }
                setOnErrorListener { _, _, _ -> if (token == tokenGen.get()) stopEverything(postSummary = false); true }
                prepareAsync()
            }
        } catch (_: Exception) {
            stopEverything(postSummary = false)
        }
    }

    private fun playChime(token: Int, volume: Float) {
        Thread({
            try {
                requestFocus()
                val sr = 22050
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
                val total = (sr * 1.15).toInt()
                val pcm = ShortArray(total)
                notes.forEachIndexed { idx, freq ->
                    val start = (idx * 0.14 * sr).toInt()
                    val dur = (0.55 * sr).toInt()
                    for (s in 0 until dur) {
                        val pos = start + s
                        if (pos >= total) break
                        val t = s.toDouble() / sr
                        val env = min(1.0, t / 0.03) * exp(-t * 5.2)
                        val v = pcm[pos] + (sin(2 * PI * freq * t) * env * 12000.0 * volume).toInt()
                        pcm[pos] = v.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }
                val track = AudioTrack(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                    pcm.size * 2,
                    AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
                track.write(pcm, 0, pcm.size)
                audioTrack = track
                track.play()
                Thread.sleep(1250L)
            } finally {
                if (token == tokenGen.get()) stopEverything(postSummary = !isPreview)
            }
        }, "islami-chime").start()
    }

    private fun playTts(token: Int, text: String, volume: Float) {
        var ref: TextToSpeech? = null
        ref = TextToSpeech(applicationContext) { status ->
            if (token != tokenGen.get() || status != TextToSpeech.SUCCESS) {
                ref?.shutdown()
                if (token == tokenGen.get()) stopEverything(postSummary = false)
                return@TextToSpeech
            }
            ref?.setLanguage(Locale("ar"))
            ref?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { if (token == tokenGen.get()) stopEverything(postSummary = !isPreview) }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { if (token == tokenGen.get()) stopEverything(postSummary = false) }
            })
            val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }
            ref?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "salawat_$token")
        }
        tts = ref
    }

    private fun requestFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build().also { am.requestAudioFocus(it) }
        }
    }

    private fun vibrateAlert(isAdhan: Boolean) {
        @Suppress("DEPRECATION")
        val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        val pattern = if (isAdhan) longArrayOf(0, 500, 300, 500) else longArrayOf(0, 260, 160, 260)
        v.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private fun acquireWakeLock(ms: Long) {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "islami:playback").apply {
            setReferenceCounted(false)
            acquire(ms)
        }
    }

    private fun releaseWakeLock() {
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) {}
        wakeLock = null
    }

    private fun stopMedia() {
        mediaPlayer?.let { try { it.stop() } catch (_: Exception) {}; try { it.release() } catch (_: Exception) {} }
        mediaPlayer = null
        audioTrack?.let { try { it.stop() } catch (_: Exception) {}; try { it.release() } catch (_: Exception) {} }
        audioTrack = null
        tts?.let { try { it.stop(); it.shutdown() } catch (_: Exception) {} }
        tts = null
    }

    private fun postSummaryReminderNotification() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val openPi = PendingIntent.getActivity(
                this,
                7720,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val summaryId = if (lastKind == "adhan") 7702 else 7703
            val notif = NotificationCompat.Builder(this, SILENT_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(lastTitle.ifEmpty { "إِسْلَامِي" })
                .setContentText(lastBody.ifEmpty { "أقم صلاتك يطمئن قلبك" })
                .setAutoCancel(true)
                .setOngoing(false)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openPi)
                .build()
            nm.notify(summaryId, notif)
        } catch (_: Exception) {}
    }

    private fun stopEverything(postSummary: Boolean) {
        isAdhanActive = false
        stopMedia()
        audioFocusRequest?.let { req ->
            (getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.abandonAudioFocusRequest(req)
        }
        audioFocusRequest = null
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (postSummary) {
            postSummaryReminderNotification()
        }
        stopSelf()
    }

    override fun onDestroy() {
        tokenGen.incrementAndGet()
        isAdhanActive = false
        stopMedia()
        releaseWakeLock()
        try { unregisterReceiver(noisyReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_PLAY = "com.islami.app.action.PLAY"
        const val ACTION_STOP = "com.islami.app.action.STOP"
        const val CHANNEL_ID = "islami_alarm_playback_v3"
        const val SILENT_CHANNEL_ID = "islami_alarm_visual_v1"

        @Volatile
        var isAdhanActive: Boolean = false
            private set

        fun testSound(context: Context, kind: String, soundName: String, volume: Float) {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra("kind", kind)
                putExtra("soundName", soundName)
                putExtra("volume", volume)
                putExtra("playAudio", true)
                putExtra("vibrate", false)
                putExtra("isPreview", true)
                putExtra("title", if (kind == "adhan") "تجربة صوت الأذان" else "تجربة صوت الصلاة على النبي ﷺ")
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopPlayback(context: Context) {
            try { context.stopService(Intent(context, AdhanPlaybackService::class.java)) } catch (_: Exception) {}
        }
    }
}
