package com.hourlychime.data

import com.hourlychime.domain.ActiveHours
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.VibrationPattern

object SettingsCodec {

    fun decode(
        modeName: String?,
        lastActiveModeName: String?,
        isAllDay: Boolean?,
        startHour: Int?,
        endHour: Int?,
        soundName: String?,
        vibrationName: String?,
        repeatCount: Int? = null,
        repeatIntervalMs: Int? = null,
        vibrationIntensity: Int? = null
    ): ChimeSettings {
        val mode = parseEnum<ChimeMode>(modeName) ?: ChimeMode.FOLLOW_SYSTEM
        val parsedLastActive = parseEnum<ChimeMode>(lastActiveModeName)
        val lastActiveMode = when {
            parsedLastActive != null && parsedLastActive != ChimeMode.MUTE -> parsedLastActive
            mode != ChimeMode.MUTE -> mode
            else -> ChimeMode.FOLLOW_SYSTEM
        }
        val activeHours = ActiveHours(
            isAllDay = isAllDay ?: false,
            startHour = sanitizeHour(startHour, ActiveHours.DEFAULT_START_HOUR),
            endHour = sanitizeHour(endHour, ActiveHours.DEFAULT_END_HOUR)
        )
        val sound = parseEnum<ChimeSound>(soundName) ?: ChimeSound.SOFT_BELL
        val vibration = parseEnum<VibrationPattern>(vibrationName) ?: VibrationPattern.SINGLE_TAP

        return ChimeSettings(
            mode = mode,
            lastActiveMode = lastActiveMode,
            activeHours = activeHours,
            sound = sound,
            vibrationPattern = vibration,
            vibrationIntensity = sanitizeVibrationIntensity(vibrationIntensity),
            repeatCount = sanitizeRepeatCount(repeatCount),
            repeatIntervalMs = sanitizeRepeatIntervalMs(repeatIntervalMs)
        )
    }

    fun sanitizeRepeatCount(count: Int?): Int =
        (count ?: ChimeSettings.DEFAULT_REPEAT_COUNT).coerceIn(
            ChimeSettings.MIN_REPEAT_COUNT,
            ChimeSettings.MAX_REPEAT_COUNT
        )

    fun sanitizeVibrationIntensity(intensity: Int?): Int =
        (intensity ?: ChimeSettings.DEFAULT_VIBRATION_INTENSITY).coerceIn(
            ChimeSettings.MIN_VIBRATION_INTENSITY,
            ChimeSettings.MAX_VIBRATION_INTENSITY
        )

    fun sanitizeRepeatIntervalMs(intervalMs: Int?): Int {
        if (intervalMs == null) return ChimeSettings.DEFAULT_REPEAT_INTERVAL_MS
        val clamped = intervalMs.coerceIn(
            ChimeSettings.MIN_REPEAT_INTERVAL_MS,
            ChimeSettings.MAX_REPEAT_INTERVAL_MS
        )
        val step = ChimeSettings.REPEAT_INTERVAL_STEP_MS
        return ((clamped + step / 2) / step) * step
    }

    fun withEnabled(current: ChimeSettings, enabled: Boolean): ChimeSettings {
        return if (enabled) {
            if (current.isEnabled) {
                current
            } else {
                val restored = current.lastActiveMode.takeIf { it != ChimeMode.MUTE }
                    ?: ChimeMode.FOLLOW_SYSTEM
                current.copy(mode = restored, lastActiveMode = restored)
            }
        } else {
            val preservedLastActive = if (current.mode != ChimeMode.MUTE) {
                current.mode
            } else {
                current.lastActiveMode.takeIf { it != ChimeMode.MUTE } ?: ChimeMode.FOLLOW_SYSTEM
            }
            current.copy(mode = ChimeMode.MUTE, lastActiveMode = preservedLastActive)
        }
    }

    fun withMode(current: ChimeSettings, newMode: ChimeMode): ChimeSettings {
        return if (newMode == ChimeMode.MUTE) {
            withEnabled(current, enabled = false)
        } else {
            current.copy(mode = newMode, lastActiveMode = newMode)
        }
    }

    fun sanitizeHours(activeHours: ActiveHours): ActiveHours = ActiveHours(
        isAllDay = activeHours.isAllDay,
        startHour = sanitizeHour(activeHours.startHour, ActiveHours.DEFAULT_START_HOUR),
        endHour = sanitizeHour(activeHours.endHour, ActiveHours.DEFAULT_END_HOUR)
    )

    private fun sanitizeHour(hour: Int?, fallback: Int): Int =
        if (hour != null && hour in 0..23) hour else fallback

    private inline fun <reified T : Enum<T>> parseEnum(value: String?): T? {
        if (value == null) return null
        return enumValues<T>().firstOrNull { it.name == value }
    }
}
