package com.hourlychime.domain

enum class ChimeMode {
    FOLLOW_SYSTEM,
    SOUND,
    VIBRATE,
    SOUND_AND_VIBRATE,
    MUTE
}

enum class ChimeSound {
    SOFT_BELL,
    GENTLE_CHIME,
    WATER_DROP,
    WOOD_TICK,
    DIGITAL_BEEP
}

enum class VibrationPattern {
    SINGLE_TAP,
    DOUBLE_TAP,
    GENTLE_PULSE,
    FIRM_DOUBLE
}

data class ActiveHours(
    val isAllDay: Boolean = false,
    val startHour: Int = DEFAULT_START_HOUR,
    val endHour: Int = DEFAULT_END_HOUR
) {
    fun containsHour(hour: Int): Boolean {
        if (isAllDay) return true
        if (hour !in 0..23) return false
        return if (startHour <= endHour) {
            hour in startHour..endHour
        } else {
            hour >= startHour || hour <= endHour
        }
    }

    companion object {
        const val DEFAULT_START_HOUR = 9
        const val DEFAULT_END_HOUR = 22
    }
}

data class ChimeSettings(
    val mode: ChimeMode = ChimeMode.FOLLOW_SYSTEM,
    val lastActiveMode: ChimeMode = ChimeMode.FOLLOW_SYSTEM,
    val activeHours: ActiveHours = ActiveHours(),
    val sound: ChimeSound = ChimeSound.SOFT_BELL,
    val vibrationPattern: VibrationPattern = VibrationPattern.SINGLE_TAP
) {
    val isEnabled: Boolean
        get() = mode != ChimeMode.MUTE
}

enum class RingerState {
    NORMAL,
    VIBRATE,
    SILENT
}

data class DeviceAudioState(
    val ringerState: RingerState,
    val isDndActive: Boolean,
    val isInCall: Boolean
)

enum class SoundStream {
    NOTIFICATION,
    ALARM_GENTLE
}

enum class VibrationChannel {
    NOTIFICATION,
    ALARM
}

enum class SkipReason {
    MUTED,
    DND_ACTIVE,
    IN_CALL,
    DEVICE_SILENT
}

sealed interface ChimeAction {
    data class Execute(
        val sound: ChimeSound?,
        val soundStream: SoundStream?,
        val vibration: VibrationPattern?,
        val vibrationChannel: VibrationChannel?
    ) : ChimeAction

    data class Skip(val reason: SkipReason) : ChimeAction
}
