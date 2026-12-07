package com.hourlychime.playback

import com.hourlychime.domain.ChimeSound
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

object ChimeToneGenerator {

    const val DEFAULT_SAMPLE_RATE_HZ: Int = 44_100
    private const val MAX_AMPLITUDE_SCALE = 0.72

    fun durationMs(sound: ChimeSound): Long = when (sound) {
        ChimeSound.SOFT_BELL -> 900L
        ChimeSound.GENTLE_CHIME -> 1000L
        ChimeSound.WATER_DROP -> 350L
        ChimeSound.WOOD_TICK -> 450L
        ChimeSound.DIGITAL_BEEP -> 400L
    }

    fun generatePcm(sound: ChimeSound, sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ): ShortArray {
        val duration = durationMs(sound)
        val totalSamples = (sampleRateHz * duration / 1000L).toInt()
        val buffer = DoubleArray(totalSamples)

        when (sound) {
            ChimeSound.SOFT_BELL -> renderSoftBell(buffer, sampleRateHz)
            ChimeSound.GENTLE_CHIME -> renderGentleChime(buffer, sampleRateHz)
            ChimeSound.WATER_DROP -> renderWaterDrop(buffer, sampleRateHz)
            ChimeSound.WOOD_TICK -> renderWoodTick(buffer, sampleRateHz)
            ChimeSound.DIGITAL_BEEP -> renderDigitalBeep(buffer, sampleRateHz)
        }

        applyGlobalFade(buffer, sampleRateHz, fadeMs = 8.0)
        return toPcm16(buffer)
    }

    private fun renderSoftBell(buffer: DoubleArray, sampleRateHz: Int) {
        for (i in buffer.indices) {
            val t = i.toDouble() / sampleRateHz
            val env = exp(-t * 4.5)
            val fundamental = sin(2.0 * PI * 880.0 * t)
            val harmonic2 = 0.35 * sin(2.0 * PI * 1760.0 * t) * exp(-t * 2.5)
            val harmonic3 = 0.12 * sin(2.0 * PI * 2640.0 * t) * exp(-t * 4.0)
            buffer[i] = (fundamental + harmonic2 + harmonic3) * env * 0.65
        }
    }

    private fun renderGentleChime(buffer: DoubleArray, sampleRateHz: Int) {
        addToneSegment(
            buffer = buffer,
            sampleRateHz = sampleRateHz,
            startSec = 0.0,
            lengthSec = 0.55,
            freqHz = 659.25,
            decayRate = 5.5,
            gain = 0.70
        )
        addToneSegment(
            buffer = buffer,
            sampleRateHz = sampleRateHz,
            startSec = 0.28,
            lengthSec = 0.72,
            freqHz = 523.25,
            decayRate = 4.2,
            gain = 0.75
        )
    }

    private fun renderWaterDrop(buffer: DoubleArray, sampleRateHz: Int) {
        val totalSec = buffer.size.toDouble() / sampleRateHz
        var phase = 0.0
        for (i in buffer.indices) {
            val t = i.toDouble() / sampleRateHz
            val progress = (t / totalSec).coerceIn(0.0, 1.0)
            val freq = 520.0 + 760.0 * progress * progress
            phase += 2.0 * PI * freq / sampleRateHz
            val env = sin(PI * progress) * exp(-t * 5.0)
            buffer[i] = sin(phase) * env * 0.90
        }
    }

    private fun renderWoodTick(buffer: DoubleArray, sampleRateHz: Int) {
        addWoodTap(buffer, sampleRateHz, startSec = 0.00, baseFreq = 1120.0, gain = 0.85)
        addWoodTap(buffer, sampleRateHz, startSec = 0.18, baseFreq = 980.0, gain = 0.75)
    }

    private fun renderDigitalBeep(buffer: DoubleArray, sampleRateHz: Int) {
        addBeepPulse(buffer, sampleRateHz, startSec = 0.01, lengthSec = 0.095, freqHz = 2048.0)
        addBeepPulse(buffer, sampleRateHz, startSec = 0.175, lengthSec = 0.095, freqHz = 2048.0)
    }

    private fun addToneSegment(
        buffer: DoubleArray,
        sampleRateHz: Int,
        startSec: Double,
        lengthSec: Double,
        freqHz: Double,
        decayRate: Double,
        gain: Double
    ) {
        val startIdx = (startSec * sampleRateHz).toInt().coerceAtLeast(0)
        val endIdx = ((startSec + lengthSec) * sampleRateHz).toInt().coerceAtMost(buffer.size)
        val attackSamples = (0.008 * sampleRateHz).coerceAtLeast(1.0)
        val releaseSamples = (0.025 * sampleRateHz).coerceAtLeast(1.0)
        val lenSamples = (endIdx - startIdx).coerceAtLeast(1)

        for (i in startIdx until endIdx) {
            val localIdx = i - startIdx
            val t = localIdx.toDouble() / sampleRateHz
            val attack = (localIdx / attackSamples).coerceAtMost(1.0)
            val release = ((lenSamples - 1 - localIdx) / releaseSamples).coerceAtMost(1.0)
            val env = exp(-t * decayRate) * attack * release
            val wave = sin(2.0 * PI * freqHz * t) + 0.25 * sin(2.0 * PI * freqHz * 2.0 * t) * exp(-t * 3.0)
            buffer[i] += wave * env * gain
        }
    }

    private fun addWoodTap(
        buffer: DoubleArray,
        sampleRateHz: Int,
        startSec: Double,
        baseFreq: Double,
        gain: Double
    ) {
        val startIdx = (startSec * sampleRateHz).toInt().coerceAtLeast(0)
        val endIdx = ((startSec + 0.14) * sampleRateHz).toInt().coerceAtMost(buffer.size)
        val attackSamples = (0.005 * sampleRateHz).coerceAtLeast(1.0)
        val releaseSamples = (0.015 * sampleRateHz).coerceAtLeast(1.0)
        val lenSamples = (endIdx - startIdx).coerceAtLeast(1)

        for (i in startIdx until endIdx) {
            val localIdx = i - startIdx
            val t = localIdx.toDouble() / sampleRateHz
            val attack = (localIdx / attackSamples).coerceAtMost(1.0)
            val release = ((lenSamples - 1 - localIdx) / releaseSamples).coerceAtMost(1.0)
            val env = exp(-t * 34.0) * attack * release
            val wave = sin(2.0 * PI * baseFreq * t) + 0.4 * sin(2.0 * PI * (baseFreq * 1.48) * t)
            buffer[i] += wave * env * gain
        }
    }

    private fun addBeepPulse(
        buffer: DoubleArray,
        sampleRateHz: Int,
        startSec: Double,
        lengthSec: Double,
        freqHz: Double
    ) {
        val startIdx = (startSec * sampleRateHz).toInt().coerceAtLeast(0)
        val endIdx = ((startSec + lengthSec) * sampleRateHz).toInt().coerceAtMost(buffer.size)
        val fadeSamples = (0.006 * sampleRateHz).coerceAtLeast(1.0)
        val lenSamples = (endIdx - startIdx).coerceAtLeast(1)

        for (i in startIdx until endIdx) {
            val localIdx = i - startIdx
            val t = localIdx.toDouble() / sampleRateHz
            val fadeIn = (localIdx / fadeSamples).coerceAtMost(1.0)
            val fadeOut = ((lenSamples - 1 - localIdx) / fadeSamples).coerceAtMost(1.0)
            buffer[i] += sin(2.0 * PI * freqHz * t) * fadeIn * fadeOut * 0.72
        }
    }

    private fun applyGlobalFade(buffer: DoubleArray, sampleRateHz: Int, fadeMs: Double) {
        if (buffer.isEmpty()) return
        val fadeSamples = ((fadeMs / 1000.0) * sampleRateHz).toInt().coerceIn(1, buffer.size / 2)
        for (i in 0 until fadeSamples) {
            val scale = i.toDouble() / fadeSamples
            buffer[i] *= scale
            buffer[buffer.size - 1 - i] *= scale
        }
    }

    private fun toPcm16(buffer: DoubleArray): ShortArray {
        val peak = buffer.maxOfOrNull { kotlin.math.abs(it) } ?: 0.0
        val normalizer = if (peak > 1.0) 1.0 / peak else 1.0
        val out = ShortArray(buffer.size)
        for (i in buffer.indices) {
            val scaled = (buffer[i] * normalizer * MAX_AMPLITUDE_SCALE * Short.MAX_VALUE)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = scaled.toShort()
        }
        return out
    }
}
