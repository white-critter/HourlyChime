package com.hourlychime.playback

import android.media.AudioTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChimePlayerPolicyTest {

    @Test
    fun modeStaticAcceptsNoStaticDataBeforeWriteAndRejectsUninitialized() {
        assertTrue(ChimePlayerPolicy.isReadyForStaticWrite(AudioTrack.STATE_NO_STATIC_DATA))
        assertTrue(ChimePlayerPolicy.isReadyForStaticWrite(AudioTrack.STATE_INITIALIZED))
        assertFalse(ChimePlayerPolicy.isReadyForStaticWrite(AudioTrack.STATE_UNINITIALIZED))
    }

    @Test
    fun playRequiresInitializedStateAndPositiveWrittenSamples() {
        assertTrue(ChimePlayerPolicy.isReadyForPlay(AudioTrack.STATE_INITIALIZED, 100))
        assertFalse(ChimePlayerPolicy.isReadyForPlay(AudioTrack.STATE_NO_STATIC_DATA, 100))
        assertFalse(ChimePlayerPolicy.isReadyForPlay(AudioTrack.STATE_UNINITIALIZED, 100))
        assertFalse(ChimePlayerPolicy.isReadyForPlay(AudioTrack.STATE_INITIALIZED, 0))
        assertFalse(ChimePlayerPolicy.isReadyForPlay(AudioTrack.STATE_INITIALIZED, -1))
    }

    @Test
    fun calculatesStrikeWaitAndInterStrikeGapForSoundVibrationAndCombined() {
        assertEquals(0L, ChimePlayerPolicy.strikeWaitMs(0L, 0L, isLastStrike = false))
        assertEquals(930L, ChimePlayerPolicy.strikeWaitMs(900L, 120L, isLastStrike = false))
        assertEquals(1020L, ChimePlayerPolicy.strikeWaitMs(900L, 120L, isLastStrike = true))
        assertEquals(510L, ChimePlayerPolicy.strikeWaitMs(0L, 480L, isLastStrike = false))

        assertEquals(270L, ChimePlayerPolicy.interStrikeGapMs(300, soundIncluded = true))
        assertEquals(0L, ChimePlayerPolicy.interStrikeGapMs(0, soundIncluded = true))
        assertEquals(300L, ChimePlayerPolicy.interStrikeGapMs(300, soundIncluded = false))
    }
}
