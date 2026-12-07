package com.hourlychime.playback

import com.hourlychime.domain.VibrationPattern

data class VibrationSpec(
    val timingsMs: LongArray,
    val amplitudes: IntArray,
    val fallbackTimingsMs: LongArray = timingsMs
) {
    val totalDurationMs: Long
        get() = timingsMs.sum()
}

object VibrationPatternSpec {

    fun forPattern(pattern: VibrationPattern): VibrationSpec = when (pattern) {
        VibrationPattern.SINGLE_TAP -> VibrationSpec(
            timingsMs = longArrayOf(0L, 120L),
            amplitudes = intArrayOf(0, 185)
        )
        VibrationPattern.DOUBLE_TAP -> VibrationSpec(
            timingsMs = longArrayOf(0L, 80L, 100L, 80L),
            amplitudes = intArrayOf(0, 175, 0, 195)
        )
        VibrationPattern.GENTLE_PULSE -> VibrationSpec(
            timingsMs = longArrayOf(0L, 55L, 110L, 55L),
            amplitudes = intArrayOf(0, 110, 210, 110),
            fallbackTimingsMs = longArrayOf(0L, 220L)
        )
        VibrationPattern.FIRM_DOUBLE -> VibrationSpec(
            timingsMs = longArrayOf(0L, 180L, 120L, 180L),
            amplitudes = intArrayOf(0, 230, 0, 255)
        )
    }
}
