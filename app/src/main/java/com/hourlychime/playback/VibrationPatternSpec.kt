package com.hourlychime.playback

import com.hourlychime.data.SettingsCodec
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.VibrationPattern
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * [timingsMs]/[amplitudes]는 진폭 제어가 되는 기기용 파형이고,
 * [fallbackTimingsMs]는 켜짐/꺼짐만 되는 기기용 타이밍(off, on, off, on …)이다.
 */
data class VibrationSpec(
    val timingsMs: LongArray,
    val amplitudes: IntArray,
    val fallbackTimingsMs: LongArray = timingsMs
) {
    val totalDurationMs: Long
        get() = timingsMs.sum()

    val fallbackDurationMs: Long
        get() = fallbackTimingsMs.sum()

    fun durationMs(hasAmplitudeControl: Boolean): Long =
        if (hasAmplitudeControl) totalDurationMs else fallbackDurationMs
}

object VibrationPatternSpec {

    private const val MAX_AMPLITUDE = 255
    private const val MIN_ACTIVE_AMPLITUDE = 1
    private const val MIN_PULSE_MS = 30L

    /** 진폭이 이미 최대라 더 키울 수 없을 때 펄스를 늘려 주는 상한. */
    private const val MAX_PULSE_STRETCH = 1.5

    /** 세기 1~5단계의 배율. 3단계(1.0)가 패턴 원본이다. */
    private val INTENSITY_SCALE = doubleArrayOf(0.4, 0.7, 1.0, 1.3, 1.6)

    fun forPattern(
        pattern: VibrationPattern,
        intensity: Int = ChimeSettings.DEFAULT_VIBRATION_INTENSITY
    ): VibrationSpec {
        val base = baseSpec(pattern)
        val level = SettingsCodec.sanitizeVibrationIntensity(intensity)
        if (level == ChimeSettings.DEFAULT_VIBRATION_INTENSITY) return base
        return scale(base, INTENSITY_SCALE[level - ChimeSettings.MIN_VIBRATION_INTENSITY])
    }

    private fun baseSpec(pattern: VibrationPattern): VibrationSpec = when (pattern) {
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

    private fun scale(base: VibrationSpec, factor: Double): VibrationSpec {
        // 진폭 제어 기기: 진폭을 배율만큼 조절한다. 최대 진폭(255)을 넘는 몫은
        // 펄스 길이로 옮겨, 이미 최대 진폭인 패턴도 "강하게"에서 더 세게 느껴지게 한다.
        val peak = base.amplitudes.max()
        val pulseStretch = (peak * factor / MAX_AMPLITUDE).coerceIn(1.0, MAX_PULSE_STRETCH)
        val amplitudes = IntArray(base.amplitudes.size) { index ->
            val amplitude = base.amplitudes[index]
            if (amplitude == 0) {
                0
            } else {
                (amplitude * factor).roundToInt().coerceIn(MIN_ACTIVE_AMPLITUDE, MAX_AMPLITUDE)
            }
        }
        val timings = LongArray(base.timingsMs.size) { index ->
            val duration = base.timingsMs[index]
            if (base.amplitudes[index] > 0 && pulseStretch > 1.0) {
                (duration * pulseStretch).roundToLong()
            } else {
                duration
            }
        }

        // 진폭 제어가 없는 기기: 켜져 있는 구간(홀수 인덱스)의 길이로 세기를 대신한다.
        val fallbackTimings = LongArray(base.fallbackTimingsMs.size) { index ->
            val duration = base.fallbackTimingsMs[index]
            if (index % 2 == 1 && duration > 0L) {
                (duration * factor).roundToLong().coerceAtLeast(MIN_PULSE_MS)
            } else {
                duration
            }
        }

        return VibrationSpec(
            timingsMs = timings,
            amplitudes = amplitudes,
            fallbackTimingsMs = fallbackTimings
        )
    }
}
