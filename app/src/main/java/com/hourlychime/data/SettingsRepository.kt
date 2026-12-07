package com.hourlychime.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hourlychime.domain.ActiveHours
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.VibrationPattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.chimeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hourly_chime_settings"
)

class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.chimeDataStore

    val settingsFlow: Flow<ChimeSettings> = dataStore.data.map(::decodePreferences)

    suspend fun getCurrentSettings(): ChimeSettings = settingsFlow.first()

    suspend fun setEnabled(enabled: Boolean): ChimeSettings =
        updateSettings { current -> SettingsCodec.withEnabled(current, enabled) }

    suspend fun setMode(mode: ChimeMode): ChimeSettings =
        updateSettings { current -> SettingsCodec.withMode(current, mode) }

    suspend fun setActiveHours(activeHours: ActiveHours): ChimeSettings =
        updateSettings { current ->
            current.copy(activeHours = SettingsCodec.sanitizeHours(activeHours))
        }

    suspend fun setSound(sound: ChimeSound): ChimeSettings =
        updateSettings { current -> current.copy(sound = sound) }

    suspend fun setVibrationPattern(pattern: VibrationPattern): ChimeSettings =
        updateSettings { current -> current.copy(vibrationPattern = pattern) }

    private suspend fun updateSettings(
        transform: (ChimeSettings) -> ChimeSettings
    ): ChimeSettings {
        val updated = dataStore.edit { prefs ->
            val current = decodePreferences(prefs)
            val next = transform(current)
            writePreferences(prefs, next)
        }
        return decodePreferences(updated)
    }

    private fun decodePreferences(prefs: Preferences): ChimeSettings = SettingsCodec.decode(
        modeName = prefs[KEY_MODE],
        lastActiveModeName = prefs[KEY_LAST_ACTIVE_MODE],
        isAllDay = prefs[KEY_IS_ALL_DAY],
        startHour = prefs[KEY_START_HOUR],
        endHour = prefs[KEY_END_HOUR],
        soundName = prefs[KEY_SOUND],
        vibrationName = prefs[KEY_VIBRATION]
    )

    private fun writePreferences(prefs: MutablePreferences, settings: ChimeSettings) {
        prefs[KEY_MODE] = settings.mode.name
        prefs[KEY_LAST_ACTIVE_MODE] = settings.lastActiveMode.name
        prefs[KEY_IS_ALL_DAY] = settings.activeHours.isAllDay
        prefs[KEY_START_HOUR] = settings.activeHours.startHour
        prefs[KEY_END_HOUR] = settings.activeHours.endHour
        prefs[KEY_SOUND] = settings.sound.name
        prefs[KEY_VIBRATION] = settings.vibrationPattern.name
    }

    private companion object {
        val KEY_MODE = stringPreferencesKey("mode")
        val KEY_LAST_ACTIVE_MODE = stringPreferencesKey("last_active_mode")
        val KEY_IS_ALL_DAY = booleanPreferencesKey("is_all_day")
        val KEY_START_HOUR = intPreferencesKey("start_hour")
        val KEY_END_HOUR = intPreferencesKey("end_hour")
        val KEY_SOUND = stringPreferencesKey("sound")
        val KEY_VIBRATION = stringPreferencesKey("vibration")
    }
}
