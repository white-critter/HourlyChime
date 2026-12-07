package com.hourlychime.playback

import android.media.AudioTrack

object ChimePlayerPolicy {

    fun isReadyForStaticWrite(trackState: Int): Boolean =
        trackState == AudioTrack.STATE_NO_STATIC_DATA ||
            trackState == AudioTrack.STATE_INITIALIZED

    fun isReadyForPlay(trackState: Int, writtenSamples: Int): Boolean =
        trackState == AudioTrack.STATE_INITIALIZED && writtenSamples > 0

    fun strikeWaitMs(
        soundDurationMs: Long,
        vibrationDurationMs: Long,
        isLastStrike: Boolean
    ): Long {
        val base = maxOf(soundDurationMs, vibrationDurationMs)
        if (base <= 0L) return 0L
        return if (isLastStrike) base + 120L else base + 30L
    }

    fun interStrikeGapMs(intervalMs: Int, soundIncluded: Boolean): Long {
        val safe = intervalMs.coerceAtLeast(0).toLong()
        return if (soundIncluded) (safe - 30L).coerceAtLeast(0L) else safe
    }
}
