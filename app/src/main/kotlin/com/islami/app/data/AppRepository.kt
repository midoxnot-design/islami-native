package com.islami.app.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private val Context.islamiDataStore by preferencesDataStore(name = "islami_datastore_v2")

class AppRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val db = IslamiDatabase.getInstance(appContext)
    private val dao = db.islamiDao()
    private val legacyPrefs by lazy {
        appContext.getSharedPreferences("islami_native_state", Context.MODE_PRIVATE)
    }

    val stateFlow: Flow<AppState> = appContext.islamiDataStore.data.map { prefs ->
        val raw = prefs[KEY_STATE_JSON] ?: legacyPrefs.getString(KEY_LEGACY_STATE, null)
        if (raw.isNullOrBlank()) AppState() else decodeState(raw)
    }

    suspend fun loadInitialAndMigrate(): AppState = withContext(Dispatchers.IO) {
        val currentPrefs = appContext.islamiDataStore.data.first()
        val storedRaw = currentPrefs[KEY_STATE_JSON]
        if (storedRaw.isNullOrBlank()) {
            val legacyRaw = legacyPrefs.getString(KEY_LEGACY_STATE, null)
            if (!legacyRaw.isNullOrBlank()) {
                val migrated = decodeState(legacyRaw)
                save(migrated)
                return@withContext migrated
            }
            return@withContext AppState()
        }
        decodeState(storedRaw)
    }

    suspend fun save(state: AppState) = withContext(Dispatchers.IO) {
        val encoded = encodeState(state)
        appContext.islamiDataStore.edit { prefs ->
            prefs[KEY_STATE_JSON] = encoded
        }
        syncRoomTables(state)
    }

    private suspend fun syncRoomTables(state: AppState) {
        val now = System.currentTimeMillis()
        dao.clearPrayerLogs()
        state.prayersLogged.forEach { key ->
            dao.upsertPrayerLog(PrayerLogEntity(key, now))
        }
        dao.clearBookmarks()
        state.bookmarkedAyahs.forEach { key ->
            val parts = key.split(":")
            val s = parts.getOrNull(0)?.toIntOrNull() ?: 1
            val a = parts.getOrNull(1)?.toIntOrNull() ?: 1
            dao.upsertBookmark(BookmarkEntity(key, s, a, now))
        }
        dao.clearReadProphets()
        state.readProphetIds.forEach { id ->
            dao.upsertReadProphet(ReadProphetEntity(id, now))
        }
    }

    suspend fun resetAllData() = withContext(Dispatchers.IO) {
        appContext.islamiDataStore.edit { it.remove(KEY_STATE_JSON) }
        legacyPrefs.edit().remove(KEY_LEGACY_STATE).apply()
        dao.clearPrayerLogs()
        dao.clearBookmarks()
        dao.clearReadProphets()
    }

    suspend fun importCustomAudio(kind: String, uri: Uri): File? = withContext(Dispatchers.IO) {
        val safeKind = if (kind == "adhan") "adhan" else "salawat"
        try {
            val dir = File(appContext.filesDir, "custom_audio").apply { mkdirs() }
            val out = File(dir, "${safeKind}_custom.bin")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(out).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            if (out.length() > 256) out else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun removeCustomAudio(kind: String) = withContext(Dispatchers.IO) {
        val safeKind = if (kind == "adhan") "adhan" else "salawat"
        val file = File(appContext.filesDir, "custom_audio/${safeKind}_custom.bin")
        if (file.exists()) file.delete()
    }

    private fun decodeState(raw: String): AppState = try {
        val o = JSONObject(raw)
        val locObj = o.optJSONObject("location")
        val remObj = o.optJSONObject("reminders")
        val prayersObj = remObj?.optJSONObject("prayersEnabled")
        val method = CalcMethod.entries.firstOrNull {
            it.name == (locObj?.optString("method") ?: CalcMethod.EGYPT.name)
        } ?: CalcMethod.EGYPT

        val readProphets = mutableSetOf<String>()
        o.optJSONArray("readProphetIds")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { readProphets.add(it) }
            }
        }

        val adhkarMap = mutableMapOf<String, Int>()
        o.optJSONObject("adhkarCounts")?.let { a ->
            val keys = a.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                adhkarMap[k] = a.optInt(k, 0)
            }
        }

        val loggedSet = mutableSetOf<String>()
        o.optJSONArray("prayersLogged")?.let { arr ->
            for (i in 0 until arr.length()) loggedSet.add(arr.optString(i))
        }

        val bookmarks = mutableSetOf<String>()
        o.optJSONArray("bookmarkedAyahs")?.let { arr ->
            for (i in 0 until arr.length()) bookmarks.add(arr.optString(i))
        }

        AppState(
            language = o.optString("language", "ar").let { if (it == "en") "en" else "ar" },
            darkTheme = o.optBoolean("darkTheme", false),
            motivation = o.optString("motivation", "السكينة وبركة الوقت والمال في طاعة الله"),
            tasbihCount = o.optInt("tasbihCount", 0),
            tasbihTarget = o.optInt("tasbihTarget", 33),
            tasbihPreset = o.optString("tasbihPreset", "سبحان الله"),
            journalText = o.optString("journalText", ""),
            selectedReciterId = o.optString("selectedReciterId", "ar.alafasy"),
            lastReadSurah = o.optInt("lastReadSurah", 1).coerceIn(1, 114),
            lastReadAyah = o.optInt("lastReadAyah", 1).coerceAtLeast(1),
            bookmarkedAyahs = bookmarks,
            hadithCollection = o.optString("hadithCollection", "nawawi"),
            location = PrayerLocation(
                cityAr = locObj?.optString("cityAr", "القاهرة") ?: "القاهرة",
                countryAr = locObj?.optString("countryAr", "مصر") ?: "مصر",
                lat = locObj?.optDouble("lat", 30.0444) ?: 30.0444,
                lng = locObj?.optDouble("lng", 31.2357) ?: 31.2357,
                method = method
            ),
            reminders = ReminderSettings(
                adhanEnabled = remObj?.optBoolean("adhanEnabled", true) ?: true,
                adhanPlayAudio = remObj?.optBoolean("adhanPlayAudio", true) ?: true,
                adhanVoiceId = remObj?.optString("adhanVoiceId", "makkah") ?: "makkah",
                adhanVolume = (remObj?.optDouble("adhanVolume", 0.9) ?: 0.9).toFloat(),
                adhanVibrate = remObj?.optBoolean("adhanVibrate", true) ?: true,
                customAdhanName = remObj?.optString("customAdhanName")?.takeIf { it.isNotEmpty() },
                prayersEnabled = mapOf(
                    "fajr" to (prayersObj?.optBoolean("fajr", true) ?: true),
                    "dhuhr" to (prayersObj?.optBoolean("dhuhr", true) ?: true),
                    "asr" to (prayersObj?.optBoolean("asr", true) ?: true),
                    "maghrib" to (prayersObj?.optBoolean("maghrib", true) ?: true),
                    "isha" to (prayersObj?.optBoolean("isha", true) ?: true)
                ),
                salawatEnabled = remObj?.optBoolean("salawatEnabled", true) ?: true,
                salawatPlayAudio = remObj?.optBoolean("salawatPlayAudio", true) ?: true,
                salawatIntervalMin = (remObj?.optInt("salawatIntervalMin", 5) ?: 5).coerceIn(1, 180),
                salawatVoiceId = remObj?.optString("salawatVoiceId", "salawat_mansour") ?: "salawat_mansour",
                salawatVolume = (remObj?.optDouble("salawatVolume", 0.9) ?: 0.9).toFloat(),
                salawatVibrate = remObj?.optBoolean("salawatVibrate", true) ?: true,
                customSalawatName = remObj?.optString("customSalawatName")?.takeIf { it.isNotEmpty() },
                quietHoursEnabled = remObj?.optBoolean("quietHoursEnabled", false) ?: false,
                quietStartHour = remObj?.optInt("quietStartHour", 23) ?: 23,
                quietEndHour = remObj?.optInt("quietEndHour", 6) ?: 6
            ),
            readProphetIds = readProphets,
            adhkarCounts = adhkarMap,
            prayersLogged = loggedSet
        )
    } catch (_: Exception) {
        AppState()
    }

    private fun encodeState(state: AppState): String = JSONObject().apply {
        put("language", state.language)
        put("darkTheme", state.darkTheme)
        put("motivation", state.motivation)
        put("tasbihCount", state.tasbihCount)
        put("tasbihTarget", state.tasbihTarget)
        put("tasbihPreset", state.tasbihPreset)
        put("journalText", state.journalText)
        put("selectedReciterId", state.selectedReciterId)
        put("lastReadSurah", state.lastReadSurah)
        put("lastReadAyah", state.lastReadAyah)
        put("bookmarkedAyahs", JSONArray().apply { state.bookmarkedAyahs.forEach { put(it) } })
        put("hadithCollection", state.hadithCollection)
        put("location", JSONObject().apply {
            put("cityAr", state.location.cityAr)
            put("countryAr", state.location.countryAr)
            put("lat", state.location.lat)
            put("lng", state.location.lng)
            put("method", state.location.method.name)
        })
        put("reminders", JSONObject().apply {
            put("adhanEnabled", state.reminders.adhanEnabled)
            put("adhanPlayAudio", state.reminders.adhanPlayAudio)
            put("adhanVoiceId", state.reminders.adhanVoiceId)
            put("adhanVolume", state.reminders.adhanVolume.toDouble())
            put("adhanVibrate", state.reminders.adhanVibrate)
            put("customAdhanName", state.reminders.customAdhanName ?: "")
            put("prayersEnabled", JSONObject().apply {
                state.reminders.prayersEnabled.forEach { (k, v) -> put(k, v) }
            })
            put("salawatEnabled", state.reminders.salawatEnabled)
            put("salawatPlayAudio", state.reminders.salawatPlayAudio)
            put("salawatIntervalMin", state.reminders.salawatIntervalMin)
            put("salawatVoiceId", state.reminders.salawatVoiceId)
            put("salawatVolume", state.reminders.salawatVolume.toDouble())
            put("salawatVibrate", state.reminders.salawatVibrate)
            put("customSalawatName", state.reminders.customSalawatName ?: "")
            put("quietHoursEnabled", state.reminders.quietHoursEnabled)
            put("quietStartHour", state.reminders.quietStartHour)
            put("quietEndHour", state.reminders.quietEndHour)
        })
        put("readProphetIds", JSONArray().apply { state.readProphetIds.forEach { put(it) } })
        put("adhkarCounts", JSONObject().apply { state.adhkarCounts.forEach { (k, v) -> put(k, v) } })
        put("prayersLogged", JSONArray().apply { state.prayersLogged.forEach { put(it) } })
    }.toString()

    companion object {
        private const val KEY_LEGACY_STATE = "state_json_v2"
        private val KEY_STATE_JSON = stringPreferencesKey("state_json_v2")
    }
}
