package com.hourlychime.playback

import com.hourlychime.domain.ChimeSound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChimeToneGeneratorTest {

    @Test
    fun allPresetsHaveValidDurationUnder1500msAndNonZeroEnergy() {
        ChimeSound.entries.forEach { sound ->
            val pcm = ChimeToneGenerator.generatePcm(sound)
            val durationMs = ChimeToneGenerator.durationMs(sound)

            assertTrue("${sound.name} PCM should not be empty", pcm.isNotEmpty())
            assertTrue(
                "${sound.name} duration $durationMs should be in 250..1500ms",
                durationMs in 250L..1500L
            )
            val expectedSamples = (ChimeToneGenerator.DEFAULT_SAMPLE_RATE_HZ * durationMs / 1000L).toInt()
            assertEquals("${sound.name} sample length mismatch", expectedSamples, pcm.size)

            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue(
                "${sound.name} peak amplitude $peak should be in 3000..32767",
                peak in 3_000..32_767
            )
        }
    }

    @Test
    fun allPresetsFadeInAndOutNearZeroToPreventClick() {
        ChimeSound.entries.forEach { sound ->
            val pcm = ChimeToneGenerator.generatePcm(sound)
            assertTrue("${sound.name} first sample ${pcm.first()} too loud", abs(pcm.first().toInt()) < 200)
            assertTrue("${sound.name} last sample ${pcm.last()} too loud", abs(pcm.last().toInt()) < 200)
        }
    }

    @Test
    fun allFivePresetsProduceDistinctWaveforms() {
        val signatures = ChimeSound.entries.map { sound ->
            ChimeToneGenerator.generatePcm(sound).contentHashCode()
        }
        assertEquals(ChimeSound.entries.size, signatures.toSet().size)
    }

    @Test
    fun tinySampleRateDoesNotThrowInGlobalFade() {
        val tinyPcm = ChimeToneGenerator.generatePcm(ChimeSound.WATER_DROP, sampleRateHz = 1)
        assertTrue(tinyPcm.isEmpty())
    }
}
