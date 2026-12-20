package com.hourlychime.domain

object ChimeActionResolver {

    fun resolve(settings: ChimeSettings, deviceState: DeviceAudioState): ChimeAction {
        if (settings.mode == ChimeMode.MUTE) {
            return ChimeAction.Skip(SkipReason.MUTED)
        }
        if (deviceState.isInCall) {
            return ChimeAction.Skip(SkipReason.IN_CALL)
        }
        if (deviceState.isDndActive) {
            return ChimeAction.Skip(SkipReason.DND_ACTIVE)
        }

        return when (settings.mode) {
            ChimeMode.FOLLOW_SYSTEM -> resolveFollowSystem(settings, deviceState.ringerState)
            ChimeMode.SOUND -> ChimeAction.Execute(
                sound = settings.sound,
                soundStream = manualSoundStream(deviceState.ringerState),
                vibration = null,
                vibrationChannel = null,
                repeatCount = settings.repeatCount,
                repeatIntervalMs = settings.repeatIntervalMs,
            vibrationIntensity = settings.vibrationIntensity
            )
            ChimeMode.VIBRATE -> ChimeAction.Execute(
                sound = null,
                soundStream = null,
                vibration = settings.vibrationPattern,
                vibrationChannel = VibrationChannel.ALARM,
                repeatCount = settings.repeatCount,
                repeatIntervalMs = settings.repeatIntervalMs,
            vibrationIntensity = settings.vibrationIntensity
            )
            ChimeMode.SOUND_AND_VIBRATE -> ChimeAction.Execute(
                sound = settings.sound,
                soundStream = manualSoundStream(deviceState.ringerState),
                vibration = settings.vibrationPattern,
                vibrationChannel = VibrationChannel.ALARM,
                repeatCount = settings.repeatCount,
                repeatIntervalMs = settings.repeatIntervalMs,
            vibrationIntensity = settings.vibrationIntensity
            )
            ChimeMode.MUTE -> ChimeAction.Skip(SkipReason.MUTED)
        }
    }

    private fun resolveFollowSystem(
        settings: ChimeSettings,
        ringerState: RingerState
    ): ChimeAction = when (ringerState) {
        RingerState.NORMAL -> ChimeAction.Execute(
            sound = settings.sound,
            soundStream = SoundStream.NOTIFICATION,
            vibration = null,
            vibrationChannel = null,
            repeatCount = settings.repeatCount,
            repeatIntervalMs = settings.repeatIntervalMs,
            vibrationIntensity = settings.vibrationIntensity
        )
        RingerState.VIBRATE -> ChimeAction.Execute(
            sound = null,
            soundStream = null,
            vibration = settings.vibrationPattern,
            vibrationChannel = VibrationChannel.NOTIFICATION,
            repeatCount = settings.repeatCount,
            repeatIntervalMs = settings.repeatIntervalMs,
            vibrationIntensity = settings.vibrationIntensity
        )
        RingerState.SILENT -> ChimeAction.Skip(SkipReason.DEVICE_SILENT)
    }

    private fun manualSoundStream(ringerState: RingerState): SoundStream =
        if (ringerState == RingerState.NORMAL) {
            SoundStream.NOTIFICATION
        } else {
            SoundStream.ALARM_GENTLE
        }
}
