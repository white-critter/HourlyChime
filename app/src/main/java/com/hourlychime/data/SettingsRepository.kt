package com.hourlychime.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hourlychime.domain.ActiveHours
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.VibrationPattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.chimeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hourly_chime_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.chimeDataStore

    val settingsFlow: Flow<ChimeSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::decodePreferences)

    suspend fun getCurrentSettings(): ChimeSettings = settingsFlow.first()

    suspend fun setEnabled(enabled: Boolean): ChimeSettings =
        updateSettings { current -> SettingsCodec.withEnabled(current, enabled) }

    suspend fun setMode(mode: ChimeMode): ChimeSettings =
        updateSettings { current -> SettingsCodec.withMode(current, mode) }

    suspend fun setActiveHours(activeHours: ActiveHours): ChimeSettings =
        updateSettings { current ->
            current.copy(activeHours = SettingsCodec.sanitizeHours(activeHours))
        }

    suspend fun setAllDay(isAllDay: Boolean): ChimeSettings =
        updateSettings { current ->
            current.copy(activeHours = current.activeHours.copy(isAllDay = isAllDay))
        }

    suspend fun setStartHour(hour: Int): ChimeSettings =
        updateSettings { current ->
            val sanitized = SettingsCodec.sanitizeHours(
                current.activeHours.copy(isAllDay = false, startHour = hour.coerceIn(0, 23))
            )
            current.copy(activeHours = sanitized)
        }

    suspend fun setEndHour(hour: Int): ChimeSettings =
        updateSettings { current ->
            val sanitized = SettingsCodec.sanitizeHours(
                current.activeHours.copy(isAllDay = false, endHour = hour.coerceIn(0, 23))
            )
            current.copy(activeHours = sanitized)
        }

    suspend fun setSound(sound: ChimeSound): ChimeSettings =
        updateSettings { current -> current.copy(sound = sound) }

    suspend fun setVibrationPattern(pattern: VibrationPattern): ChimeSettings =
        updateSettings { current -> current.copy(vibrationPattern = pattern) }

    suspend fun setVibrationIntensity(intensity: Int): ChimeSettings =
        updateSettings { current ->
            current.copy(
                vibrationIntensity = SettingsCodec.sanitizeVibrationIntensity(intensity)
            )
        }

    suspend fun setRepeatCount(count: Int): ChimeSettings =
        updateSettings { current ->
            current.copy(repeatCount = SettingsCodec.sanitizeRepeatCount(count))
        }

    suspend fun setRepeatIntervalMs(intervalMs: Int): ChimeSettings =
        updateSettings { current ->
            current.copy(repeatIntervalMs = SettingsCodec.sanitizeRepeatIntervalMs(intervalMs))
        }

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
        modeName = safePref(prefs, KEY_MODE),
        lastActiveModeName = safePref(prefs, KEY_LAST_ACTIVE_MODE),
        isAllDay = safePref(prefs, KEY_IS_ALL_DAY),
        startHour = safePref(prefs, KEY_START_HOUR),
        endHour = safePref(prefs, KEY_END_HOUR),
        soundName = safePref(prefs, KEY_SOUND),
        vibrationName = safePref(prefs, KEY_VIBRATION),
        repeatCount = safePref(prefs, KEY_REPEAT_COUNT),
        repeatIntervalMs = safePref(prefs, KEY_REPEAT_INTERVAL_MS),
        vibrationIntensity = safePref(prefs, KEY_VIBRATION_INTENSITY)
    )

    private fun <T> safePref(prefs: Preferences, key: Preferences.Key<T>): T? = try {
        prefs[key]
    } catch (_: ClassCastException) {
        null
    }

    private fun writePreferences(prefs: MutablePreferences, settings: ChimeSettings) {
        prefs[KEY_MODE] = settings.mode.name
        prefs[KEY_LAST_ACTIVE_MODE] = settings.lastActiveMode.name
        prefs[KEY_IS_ALL_DAY] = settings.activeHours.isAllDay
        prefs[KEY_START_HOUR] = settings.activeHours.startHour
        prefs[KEY_END_HOUR] = settings.activeHours.endHour
        prefs[KEY_SOUND] = settings.sound.name
        prefs[KEY_VIBRATION] = settings.vibrationPattern.name
        prefs[KEY_REPEAT_COUNT] = settings.repeatCount
        prefs[KEY_REPEAT_INTERVAL_MS] = settings.repeatIntervalMs
        prefs[KEY_VIBRATION_INTENSITY] = settings.vibrationIntensity
    }

    private companion object {
        val KEY_MODE = stringPreferencesKey("mode")
        val KEY_LAST_ACTIVE_MODE = stringPreferencesKey("last_active_mode")
        val KEY_IS_ALL_DAY = booleanPreferencesKey("is_all_day")
        val KEY_START_HOUR = intPreferencesKey("start_hour")
        val KEY_END_HOUR = intPreferencesKey("end_hour")
        val KEY_SOUND = stringPreferencesKey("sound")
        val KEY_VIBRATION = stringPreferencesKey("vibration")
        val KEY_REPEAT_COUNT = intPreferencesKey("repeat_count")
        val KEY_REPEAT_INTERVAL_MS = intPreferencesKey("repeat_interval_ms")
        val KEY_VIBRATION_INTENSITY = intPreferencesKey("vibration_intensity")
    }
}
