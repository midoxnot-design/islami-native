package com.islami.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islami.app.alarm.NativeAlarmScheduler
import com.islami.app.data.AppRepository
import com.islami.app.data.AppState
import com.islami.app.data.CatalogData
import com.islami.app.data.OfflineAssetsLoader
import com.islami.app.data.PrayerLocation
import com.islami.app.data.ReminderSettings
import com.islami.app.data.SpiritSubTab
import com.islami.app.data.NavRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NavigationUiState(
    val route: NavRoute = NavRoute.TODAY,
    val spiritSubTab: SpiritSubTab = SpiritSubTab.PRAYERS,
    val canNavigateBack: Boolean = false
)

class IslamiViewModel(application: Application) : AndroidViewModel(application) {
    private val appCtx = application.applicationContext
    private val repository = AppRepository(appCtx)

    private val _appState = MutableStateFlow(AppState())
    val appState: StateFlow<AppState> = _appState.asStateFlow()

    private val _assetsReady = MutableStateFlow(false)
    val assetsReady: StateFlow<Boolean> = _assetsReady.asStateFlow()

    init {
        viewModelScope.launch {
            val initial = repository.loadInitialAndMigrate()
            _appState.value = initial
            OfflineAssetsLoader.preloadAll(appCtx)
            _assetsReady.value = true
            withContext(Dispatchers.IO) {
                NativeAlarmScheduler.ensureAlarmsArmed(appCtx)
            }
        }
    }

    private fun updateAndPersist(transform: (AppState) -> AppState) {
        val next = transform(_appState.value)
        _appState.value = next
        viewModelScope.launch {
            repository.save(next)
        }
    }

    fun togglePrayerLog(key: String) {
        updateAndPersist { cur ->
            val next = if (key in cur.prayersLogged) cur.prayersLogged - key else cur.prayersLogged + key
            cur.copy(prayersLogged = next)
        }
    }

    fun toggleReadProphet(id: String) {
        updateAndPersist { cur ->
            val next = if (id in cur.readProphetIds) cur.readProphetIds - id else cur.readProphetIds + id
            cur.copy(readProphetIds = next)
        }
    }

    fun updateReminders(nextReminders: ReminderSettings) {
        val loc = _appState.value.location
        updateAndPersist { it.copy(reminders = nextReminders) }
        viewModelScope.launch(Dispatchers.IO) {
            NativeAlarmScheduler.syncFromSettings(appCtx, loc, nextReminders)
        }
    }

    fun updateLocation(loc: PrayerLocation) {
        val rem = _appState.value.reminders
        updateAndPersist { it.copy(location = loc) }
        viewModelScope.launch(Dispatchers.IO) {
            NativeAlarmScheduler.syncFromSettings(appCtx, loc, rem)
        }
    }

    fun incrementTasbih() = updateAndPersist { it.copy(tasbihCount = it.tasbihCount + 1) }
    fun resetTasbih() = updateAndPersist { it.copy(tasbihCount = 0) }
    fun selectTasbihPreset(preset: String) = updateAndPersist { it.copy(tasbihPreset = preset, tasbihCount = 0) }
    fun setTasbihTarget(target: Int) = updateAndPersist { it.copy(tasbihTarget = target) }

    fun incrementAdhkar(id: String, target: Int) {
        updateAndPersist { cur ->
            val count = cur.adhkarCounts[id] ?: 0
            if (count < target) cur.copy(adhkarCounts = cur.adhkarCounts + (id to (count + 1))) else cur
        }
    }

    fun selectReciter(reciterId: String) = updateAndPersist { it.copy(selectedReciterId = reciterId) }

    fun updateLastRead(surah: Int, ayah: Int) = updateAndPersist {
        it.copy(lastReadSurah = surah.coerceIn(1, 114), lastReadAyah = ayah.coerceAtLeast(1))
    }

    fun toggleBookmark(key: String) {
        updateAndPersist { cur ->
            val next = if (key in cur.bookmarkedAyahs) cur.bookmarkedAyahs - key else cur.bookmarkedAyahs + key
            cur.copy(bookmarkedAyahs = next)
        }
    }

    fun selectHadithCollection(collection: String) = updateAndPersist { it.copy(hadithCollection = collection) }

    fun toggleTheme() = updateAndPersist { it.copy(darkTheme = !it.darkTheme) }

    fun toggleLanguage() = updateAndPersist {
        it.copy(language = if (it.isAr) "en" else "ar")
    }

    fun resetAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.resetAllData()
            val fresh = AppState()
            _appState.value = fresh
            withContext(Dispatchers.IO) {
                NativeAlarmScheduler.syncFromSettings(appCtx, fresh.location, fresh.reminders)
            }
            onDone()
        }
    }

    fun importCustomAudio(kind: String, uri: Uri, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val saved = repository.importCustomAudio(kind, uri)
            if (saved != null) {
                val label = uri.lastPathSegment?.substringAfterLast('/') ?: "صوت خاص"
                val cur = _appState.value
                val updated = if (kind == "adhan") {
                    cur.reminders.copy(adhanVoiceId = CatalogData.CUSTOM_ADHAN_ID, customAdhanName = label)
                } else {
                    cur.reminders.copy(salawatVoiceId = CatalogData.CUSTOM_SALAWAT_ID, customSalawatName = label)
                }
                updateReminders(updated)
                onComplete(true)
            } else {
                onComplete(false)
            }
        }
    }

    fun deleteCustomAudio(kind: String) {
        viewModelScope.launch {
            repository.removeCustomAudio(kind)
            val cur = _appState.value
            val updated = if (kind == "adhan") {
                cur.reminders.copy(adhanVoiceId = "makkah", customAdhanName = null)
            } else {
                cur.reminders.copy(salawatVoiceId = "salawat_mansour", customSalawatName = null)
            }
            updateReminders(updated)
        }
    }
}
