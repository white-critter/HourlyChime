package com.hourlychime.playback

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
}
