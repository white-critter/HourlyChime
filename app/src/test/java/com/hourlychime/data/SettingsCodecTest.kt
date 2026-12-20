package com.hourlychime.data

import com.hourlychime.domain.ActiveHours
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.VibrationPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCodecTest {

    @Test
    fun nullInputsProduceSpecDefaults() {
        val settings = SettingsCodec.decode(
            modeName = null,
            lastActiveModeName = null,
            isAllDay = null,
            startHour = null,
            endHour = null,
            soundName = null,
            vibrationName = null
        )

        assertEquals(ChimeMode.FOLLOW_SYSTEM, settings.mode)
        assertEquals(ChimeMode.FOLLOW_SYSTEM, settings.lastActiveMode)
        assertEquals(ActiveHours(isAllDay = false, startHour = 9, endHour = 22), settings.activeHours)
        assertEquals(ChimeSound.SOFT_BELL, settings.sound)
        assertEquals(VibrationPattern.SINGLE_TAP, settings.vibrationPattern)
        assertEquals(ChimeSettings.DEFAULT_REPEAT_COUNT, settings.repeatCount)
        assertEquals(ChimeSettings.DEFAULT_REPEAT_INTERVAL_MS, settings.repeatIntervalMs)
        assertEquals(ChimeSettings.DEFAULT_VIBRATION_INTENSITY, settings.vibrationIntensity)
        assertTrue(settings.isEnabled)
    }

    @Test
    fun corruptEnumStringsAndOutOfRangeHoursFallBackSafely() {
        val settings = SettingsCodec.decode(
            modeName = "BAD_MODE",
            lastActiveModeName = "MUTE",
            isAllDay = true,
            startHour = -1,
            endHour = 25,
            soundName = "UNKNOWN_SOUND",
            vibrationName = "UNKNOWN_VIBRATION"
        )

        assertEquals(ChimeMode.FOLLOW_SYSTEM, settings.mode)
        assertEquals(ChimeMode.FOLLOW_SYSTEM, settings.lastActiveMode)
        assertEquals(ActiveHours(isAllDay = true, startHour = 9, endHour = 22), settings.activeHours)
        assertEquals(ChimeSound.SOFT_BELL, settings.sound)
        assertEquals(VibrationPattern.SINGLE_TAP, settings.vibrationPattern)
    }

    @Test
    fun toggleOffMovesToMuteAndPreservesLastActiveMode() {
        val initial = ChimeSettings(
            mode = ChimeMode.VIBRATE,
            lastActiveMode = ChimeMode.VIBRATE
        )

        val muted = SettingsCodec.withEnabled(initial, enabled = false)
        assertEquals(ChimeMode.MUTE, muted.mode)
        assertEquals(ChimeMode.VIBRATE, muted.lastActiveMode)
        assertFalse(muted.isEnabled)

        val restored = SettingsCodec.withEnabled(muted, enabled = true)
        assertEquals(ChimeMode.VIBRATE, restored.mode)
        assertEquals(ChimeMode.VIBRATE, restored.lastActiveMode)
        assertTrue(restored.isEnabled)
    }

    @Test
    fun selectingMuteSynchronizesOffAndSelectingActiveModeUpdatesLastActiveMode() {
        val initial = ChimeSettings(
            mode = ChimeMode.FOLLOW_SYSTEM,
            lastActiveMode = ChimeMode.FOLLOW_SYSTEM
        )

        val soundSelected = SettingsCodec.withMode(initial, ChimeMode.SOUND)
        assertEquals(ChimeMode.SOUND, soundSelected.mode)
        assertEquals(ChimeMode.SOUND, soundSelected.lastActiveMode)
        assertTrue(soundSelected.isEnabled)

        val muted = SettingsCodec.withMode(soundSelected, ChimeMode.MUTE)
        assertEquals(ChimeMode.MUTE, muted.mode)
        assertEquals(ChimeMode.SOUND, muted.lastActiveMode)
        assertFalse(muted.isEnabled)
    }

    @Test
    fun repeatCountAndIntervalAreClampedAndSnappedTo100msSteps() {
        assertEquals(1, SettingsCodec.sanitizeRepeatCount(null))
        assertEquals(1, SettingsCodec.sanitizeRepeatCount(0))
        assertEquals(3, SettingsCodec.sanitizeRepeatCount(3))
        assertEquals(5, SettingsCodec.sanitizeRepeatCount(10))

        assertEquals(300, SettingsCodec.sanitizeRepeatIntervalMs(null))
        assertEquals(0, SettingsCodec.sanitizeRepeatIntervalMs(-50))
        assertEquals(200, SettingsCodec.sanitizeRepeatIntervalMs(240))
        assertEquals(300, SettingsCodec.sanitizeRepeatIntervalMs(260))
        assertEquals(800, SettingsCodec.sanitizeRepeatIntervalMs(2000))
    }

    @Test
    fun vibrationIntensityDefaultsToMiddleLevelAndIsClamped() {
        assertEquals(3, SettingsCodec.sanitizeVibrationIntensity(null))
        assertEquals(1, SettingsCodec.sanitizeVibrationIntensity(0))
        assertEquals(1, SettingsCodec.sanitizeVibrationIntensity(-7))
        assertEquals(4, SettingsCodec.sanitizeVibrationIntensity(4))
        assertEquals(5, SettingsCodec.sanitizeVibrationIntensity(42))

        val decoded = SettingsCodec.decode(
            modeName = null,
            lastActiveModeName = null,
            isAllDay = null,
            startHour = null,
            endHour = null,
            soundName = null,
            vibrationName = null,
            vibrationIntensity = 9
        )
        assertEquals(5, decoded.vibrationIntensity)
    }
}
