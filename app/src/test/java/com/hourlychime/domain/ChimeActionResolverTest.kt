package com.hourlychime.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ChimeActionResolverTest {

    private fun baseSettings(mode: ChimeMode) = ChimeSettings(
        mode = mode,
        lastActiveMode = ChimeMode.FOLLOW_SYSTEM,
        activeHours = ActiveHours(),
        sound = ChimeSound.SOFT_BELL,
        vibrationPattern = VibrationPattern.SINGLE_TAP
    )

    @Test
    fun mutedReturnsSkipMuted() {
        val action = ChimeActionResolver.resolve(
            settings = baseSettings(ChimeMode.MUTE),
            deviceState = DeviceAudioState(RingerState.NORMAL, isDndActive = false, isInCall = false)
        )
        assertEquals(ChimeAction.Skip(SkipReason.MUTED), action)
    }

    @Test
    fun dndBlocksAllActiveModes() {
        val activeModes = listOf(
            ChimeMode.FOLLOW_SYSTEM,
            ChimeMode.SOUND,
            ChimeMode.VIBRATE,
            ChimeMode.SOUND_AND_VIBRATE
        )
        val dndState = DeviceAudioState(RingerState.NORMAL, isDndActive = true, isInCall = false)

        activeModes.forEach { mode ->
            assertEquals(
                ChimeAction.Skip(SkipReason.DND_ACTIVE),
                ChimeActionResolver.resolve(baseSettings(mode), dndState)
            )
        }
    }

    @Test
    fun inCallBlocksAllActiveModes() {
        val activeModes = listOf(
            ChimeMode.FOLLOW_SYSTEM,
            ChimeMode.SOUND,
            ChimeMode.VIBRATE,
            ChimeMode.SOUND_AND_VIBRATE
        )
        val callState = DeviceAudioState(RingerState.NORMAL, isDndActive = false, isInCall = true)

        activeModes.forEach { mode ->
            assertEquals(
                ChimeAction.Skip(SkipReason.IN_CALL),
                ChimeActionResolver.resolve(baseSettings(mode), callState)
            )
        }
    }

    @Test
    fun followSystemMatchesRingerState() {
        val settings = baseSettings(ChimeMode.FOLLOW_SYSTEM)

        assertEquals(
            ChimeAction.Execute(
                sound = ChimeSound.SOFT_BELL,
                soundStream = SoundStream.NOTIFICATION,
                vibration = null,
                vibrationChannel = null
            ),
            ChimeActionResolver.resolve(settings, DeviceAudioState(RingerState.NORMAL, false, false))
        )

        assertEquals(
            ChimeAction.Execute(
                sound = null,
                soundStream = null,
                vibration = VibrationPattern.SINGLE_TAP,
                vibrationChannel = VibrationChannel.NOTIFICATION
            ),
            ChimeActionResolver.resolve(settings, DeviceAudioState(RingerState.VIBRATE, false, false))
        )

        assertEquals(
            ChimeAction.Skip(SkipReason.DEVICE_SILENT),
            ChimeActionResolver.resolve(settings, DeviceAudioState(RingerState.SILENT, false, false))
        )
    }

    @Test
    fun manualSoundUsesNotificationWhenNormalAndAlarmGentleWhenSilentOrVibrate() {
        val settings = baseSettings(ChimeMode.SOUND)

        assertEquals(
            ChimeAction.Execute(
                sound = ChimeSound.SOFT_BELL,
                soundStream = SoundStream.NOTIFICATION,
                vibration = null,
                vibrationChannel = null
            ),
            ChimeActionResolver.resolve(settings, DeviceAudioState(RingerState.NORMAL, false, false))
        )

        listOf(RingerState.VIBRATE, RingerState.SILENT).forEach { ringer ->
            assertEquals(
                ChimeAction.Execute(
                    sound = ChimeSound.SOFT_BELL,
                    soundStream = SoundStream.ALARM_GENTLE,
                    vibration = null,
                    vibrationChannel = null
                ),
                ChimeActionResolver.resolve(settings, DeviceAudioState(ringer, false, false))
            )
        }
    }

    @Test
    fun manualVibrateAlwaysUsesAlarmVibrationChannel() {
        val settings = baseSettings(ChimeMode.VIBRATE)

        RingerState.entries.forEach { ringer ->
            assertEquals(
                ChimeAction.Execute(
                    sound = null,
                    soundStream = null,
                    vibration = VibrationPattern.SINGLE_TAP,
                    vibrationChannel = VibrationChannel.ALARM
                ),
                ChimeActionResolver.resolve(settings, DeviceAudioState(ringer, false, false))
            )
        }
    }

    @Test
    fun manualSoundAndVibrateCombinesBothRules() {
        val settings = baseSettings(ChimeMode.SOUND_AND_VIBRATE)

        assertEquals(
            ChimeAction.Execute(
                sound = ChimeSound.SOFT_BELL,
                soundStream = SoundStream.NOTIFICATION,
                vibration = VibrationPattern.SINGLE_TAP,
                vibrationChannel = VibrationChannel.ALARM
            ),
            ChimeActionResolver.resolve(settings, DeviceAudioState(RingerState.NORMAL, false, false))
        )

        assertEquals(
            ChimeAction.Execute(
                sound = ChimeSound.SOFT_BELL,
                soundStream = SoundStream.ALARM_GENTLE,
                vibration = VibrationPattern.SINGLE_TAP,
                vibrationChannel = VibrationChannel.ALARM
            ),
            ChimeActionResolver.resolve(settings, DeviceAudioState(RingerState.SILENT, false, false))
        )
    }

    @Test
    fun repeatSettingsPropagateToResolvedExecuteAction() {
        val settings = baseSettings(ChimeMode.SOUND_AND_VIBRATE).copy(
            repeatCount = 4,
            repeatIntervalMs = 500
        )

        val action = ChimeActionResolver.resolve(
            settings,
            DeviceAudioState(RingerState.NORMAL, isDndActive = false, isInCall = false)
        ) as ChimeAction.Execute

        assertEquals(4, action.repeatCount)
        assertEquals(500, action.repeatIntervalMs)
    }

    @Test
    fun vibrationIntensityPropagatesInEveryVibratingPath() {
        val vibratingCases = listOf(
            ChimeMode.FOLLOW_SYSTEM to RingerState.VIBRATE,
            ChimeMode.VIBRATE to RingerState.SILENT,
            ChimeMode.SOUND_AND_VIBRATE to RingerState.NORMAL
        )

        vibratingCases.forEach { (mode, ringer) ->
            val action = ChimeActionResolver.resolve(
                baseSettings(mode).copy(vibrationIntensity = 5),
                DeviceAudioState(ringer, isDndActive = false, isInCall = false)
            ) as ChimeAction.Execute

            assertEquals("$mode should vibrate", VibrationPattern.SINGLE_TAP, action.vibration)
            assertEquals("$mode intensity", 5, action.vibrationIntensity)
        }
    }
}
