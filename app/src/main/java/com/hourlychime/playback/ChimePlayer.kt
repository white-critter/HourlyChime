package com.hourlychime.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.SoundStream
import com.hourlychime.domain.VibrationChannel
import com.hourlychime.domain.VibrationPattern
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class ChimePlayer(context: Context) {

    private val appContext = context.applicationContext
    private val previewLock = Any()

    @Volatile
    private var activePreviewTrack: AudioTrack? = null

    suspend fun playSound(
        sound: ChimeSound,
        stream: SoundStream,
        isPreview: Boolean = false
    ) = withContext(Dispatchers.Default) {
        if (isPreview) {
            stopPreview()
        }

        val pcm = ChimeToneGenerator.generatePcm(sound)
        if (pcm.isEmpty()) return@withContext

        val usage = when {
            isPreview -> AudioAttributes.USAGE_MEDIA
            stream == SoundStream.NOTIFICATION -> AudioAttributes.USAGE_NOTIFICATION
            else -> AudioAttributes.USAGE_ALARM
        }
        val gain = when {
            isPreview -> 1.0f
            stream == SoundStream.ALARM_GENTLE -> 0.5f
            else -> 1.0f
        }

        val attributes = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(ChimeToneGenerator.DEFAULT_SAMPLE_RATE_HZ)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val bufferSize = pcm.size * Short.SIZE_BYTES
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferSize)
                .build()
        } catch (_: Exception) {
            return@withContext
        }

        if (isPreview) {
            synchronized(previewLock) {
                activePreviewTrack = track
            }
        }

        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return@withContext
            val written = track.write(pcm, 0, pcm.size)
            if (written <= 0) return@withContext
            track.setVolume(gain)
            track.play()
            delay(ChimeToneGenerator.durationMs(sound) + 120L)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // AudioTrack playback failed safely without crashing caller
        } finally {
            if (isPreview) {
                synchronized(previewLock) {
                    if (activePreviewTrack === track) {
                        activePreviewTrack = null
                    }
                }
            }
            safeReleaseTrack(track)
        }
    }

    fun stopPreview() {
        val trackToStop = synchronized(previewLock) {
            val current = activePreviewTrack
            activePreviewTrack = null
            current
        }
        if (trackToStop != null) {
            safeReleaseTrack(trackToStop)
        }
    }

    fun vibrate(
        pattern: VibrationPattern,
        channel: VibrationChannel,
        isPreview: Boolean = false
    ) {
        try {
            val vibrator = resolveVibrator() ?: return
            if (!vibrator.hasVibrator()) return

            val spec = VibrationPatternSpec.forPattern(pattern)
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(spec.timingsMs, spec.amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(spec.fallbackTimingsMs, -1)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val usage = when {
                    isPreview -> VibrationAttributes.USAGE_ALARM
                    channel == VibrationChannel.NOTIFICATION -> VibrationAttributes.USAGE_NOTIFICATION
                    else -> VibrationAttributes.USAGE_ALARM
                }
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(usage))
            } else {
                @Suppress("DEPRECATION")
                val audioUsage = when {
                    isPreview -> AudioAttributes.USAGE_ALARM
                    channel == VibrationChannel.NOTIFICATION -> AudioAttributes.USAGE_NOTIFICATION
                    else -> AudioAttributes.USAGE_ALARM
                }
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    effect,
                    AudioAttributes.Builder()
                        .setUsage(audioUsage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
        } catch (_: Exception) {
            // OEM vibrator error must not crash or block chime playback
        }
    }

    private fun resolveVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun safeReleaseTrack(track: AudioTrack) {
        try {
            if (track.state == AudioTrack.STATE_INITIALIZED &&
                track.playState == AudioTrack.PLAYSTATE_PLAYING
            ) {
                track.stop()
            }
        } catch (_: IllegalStateException) {
            // Already stopped or released concurrently during rapid preview switches
        } finally {
            try {
                track.release()
            } catch (_: IllegalStateException) {
                // Ignore double release
            }
        }
    }
}
