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
        vibrationName: String?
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
            vibrationPattern = vibration
        )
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
