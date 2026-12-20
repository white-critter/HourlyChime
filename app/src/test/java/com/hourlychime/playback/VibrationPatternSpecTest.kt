package com.hourlychime.playback

import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.VibrationPattern
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationPatternSpecTest {

    @Test
    fun allPatternsStayUnder1000msAndHaveMatchingTimingsAndAmplitudes() {
        VibrationPattern.entries.forEach { pattern ->
            val spec = VibrationPatternSpec.forPattern(pattern)

            assertEquals("${pattern.name} timings/amplitudes size mismatch", spec.timingsMs.size, spec.amplitudes.size)
            assertTrue(
                "${pattern.name} duration ${spec.totalDurationMs} should be in 80..1000ms",
                spec.totalDurationMs in 80L..1000L
            )
            assertTrue("${pattern.name} amplitudes out of 0..255", spec.amplitudes.all { it in 0..255 })
            if (spec.timingsMs.first() == 0L) {
                assertEquals("${pattern.name} initial delay must have 0 amplitude", 0, spec.amplitudes.first())
            }
        }
    }

    @Test
    fun exactSpecTimingsMatchDesign() {
        assertArrayEquals(longArrayOf(0, 120), VibrationPatternSpec.forPattern(VibrationPattern.SINGLE_TAP).timingsMs)
        assertArrayEquals(longArrayOf(0, 80, 100, 80), VibrationPatternSpec.forPattern(VibrationPattern.DOUBLE_TAP).timingsMs)
        assertArrayEquals(longArrayOf(0, 180, 120, 180), VibrationPatternSpec.forPattern(VibrationPattern.FIRM_DOUBLE).timingsMs)
        assertEquals(220L, VibrationPatternSpec.forPattern(VibrationPattern.GENTLE_PULSE).totalDurationMs)
    }

    @Test
    fun defaultIntensityKeepsOriginalPatternUnchanged() {
        VibrationPattern.entries.forEach { pattern ->
            val original = VibrationPatternSpec.forPattern(pattern)
            val atDefault = VibrationPatternSpec.forPattern(
                pattern,
                ChimeSettings.DEFAULT_VIBRATION_INTENSITY
            )

            assertArrayEquals(original.timingsMs, atDefault.timingsMs)
            assertArrayEquals(original.amplitudes, atDefault.amplitudes)
            assertArrayEquals(original.fallbackTimingsMs, atDefault.fallbackTimingsMs)
        }
    }

    @Test
    fun everyIntensityLevelStaysWithinPlatformLimits() {
        VibrationPattern.entries.forEach { pattern ->
            for (level in ChimeSettings.MIN_VIBRATION_INTENSITY..ChimeSettings.MAX_VIBRATION_INTENSITY) {
                val spec = VibrationPatternSpec.forPattern(pattern, level)
                val label = "${pattern.name}@$level"

                assertEquals("$label size mismatch", spec.timingsMs.size, spec.amplitudes.size)
                assertTrue("$label amplitudes out of 0..255", spec.amplitudes.all { it in 0..255 })
                assertTrue("$label must keep at least one active segment", spec.amplitudes.any { it > 0 })
                assertTrue("$label duration ${spec.totalDurationMs}", spec.totalDurationMs in 80L..1000L)
                assertTrue(
                    "$label fallback duration ${spec.fallbackDurationMs}",
                    spec.fallbackDurationMs in 30L..1000L
                )
                assertTrue("$label timings must be non-negative", spec.timingsMs.all { it >= 0L })
            }
        }
    }

    @Test
    fun strongerLevelNeverFeelsWeakerOnAnyDevice() {
        VibrationPattern.entries.forEach { pattern ->
            val levels = ChimeSettings.MIN_VIBRATION_INTENSITY..ChimeSettings.MAX_VIBRATION_INTENSITY
            val energies = levels.map { level ->
                val spec = VibrationPatternSpec.forPattern(pattern, level)
                spec.timingsMs.indices.sumOf { spec.timingsMs[it] * spec.amplitudes[it] }
            }
            val fallbackOnTimes = levels.map { level ->
                VibrationPatternSpec.forPattern(pattern, level).fallbackTimingsMs
                    .filterIndexed { index, _ -> index % 2 == 1 }
                    .sum()
            }

            assertEquals("${pattern.name} energy must strictly increase", energies.sorted().distinct(), energies)
            assertEquals(
                "${pattern.name} fallback on-time must strictly increase",
                fallbackOnTimes.sorted().distinct(),
                fallbackOnTimes
            )
        }
    }

    @Test
    fun weakerLevelsOnlyLowerAmplitudeAndKeepRhythm() {
        val base = VibrationPatternSpec.forPattern(VibrationPattern.DOUBLE_TAP)
        val weakest = VibrationPatternSpec.forPattern(
            VibrationPattern.DOUBLE_TAP,
            ChimeSettings.MIN_VIBRATION_INTENSITY
        )

        assertArrayEquals(base.timingsMs, weakest.timingsMs)
        assertArrayEquals(intArrayOf(0, 70, 0, 78), weakest.amplitudes)
    }

    @Test
    fun alreadyMaxedPatternGetsLongerPulsesInsteadOfClippingSilently() {
        val base = VibrationPatternSpec.forPattern(VibrationPattern.FIRM_DOUBLE)
        val strongest = VibrationPatternSpec.forPattern(
            VibrationPattern.FIRM_DOUBLE,
            ChimeSettings.MAX_VIBRATION_INTENSITY
        )

        assertArrayEquals(intArrayOf(0, 255, 0, 255), strongest.amplitudes)
        assertArrayEquals(longArrayOf(0, 270, 120, 270), strongest.timingsMs)
        assertTrue(strongest.totalDurationMs > base.totalDurationMs)
    }

    @Test
    fun outOfRangeIntensityIsClampedToNearestLevel() {
        val pattern = VibrationPattern.SINGLE_TAP
        assertArrayEquals(
            VibrationPatternSpec.forPattern(pattern, ChimeSettings.MIN_VIBRATION_INTENSITY).amplitudes,
            VibrationPatternSpec.forPattern(pattern, -3).amplitudes
        )
        assertArrayEquals(
            VibrationPatternSpec.forPattern(pattern, ChimeSettings.MAX_VIBRATION_INTENSITY).amplitudes,
            VibrationPatternSpec.forPattern(pattern, 99).amplitudes
        )
    }

    @Test
    fun durationFollowsTheTimelineTheDeviceActuallyPlays() {
        val spec = VibrationPatternSpec.forPattern(
            VibrationPattern.FIRM_DOUBLE,
            ChimeSettings.MAX_VIBRATION_INTENSITY
        )

        assertEquals(spec.totalDurationMs, spec.durationMs(hasAmplitudeControl = true))
        assertEquals(spec.fallbackDurationMs, spec.durationMs(hasAmplitudeControl = false))
        assertEquals(696L, spec.fallbackDurationMs)
    }
}
