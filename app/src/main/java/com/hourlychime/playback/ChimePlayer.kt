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
import com.hourlychime.data.SettingsCodec
import com.hourlychime.domain.ChimeSettings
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
    ) {
        playChime(
            sound = sound,
            soundStream = stream,
            vibration = null,
            vibrationChannel = null,
            repeatCount = 1,
            repeatIntervalMs = 0,
            isPreview = isPreview
        )
    }

    suspend fun playChime(
        sound: ChimeSound?,
        soundStream: SoundStream?,
        vibration: VibrationPattern?,
        vibrationChannel: VibrationChannel?,
        repeatCount: Int = ChimeSettings.DEFAULT_REPEAT_COUNT,
        repeatIntervalMs: Int = ChimeSettings.DEFAULT_REPEAT_INTERVAL_MS,
        vibrationIntensity: Int = ChimeSettings.DEFAULT_VIBRATION_INTENSITY,
        isPreview: Boolean = false,
        trackForegroundHandle: Boolean = isPreview
    ) = withContext(Dispatchers.Default) {
        val safeRepeats = SettingsCodec.sanitizeRepeatCount(repeatCount)
        val safeIntervalMs = SettingsCodec.sanitizeRepeatIntervalMs(repeatIntervalMs)
        val safeIntensity = SettingsCodec.sanitizeVibrationIntensity(vibrationIntensity)

        if (trackForegroundHandle) {
            stopPreview()
        }

        val hasVibration = vibration != null && vibrationChannel != null
        val vibrationDurationMs = if (hasVibration) {
            VibrationPatternSpec.forPattern(vibration, safeIntensity)
                .durationMs(hasAmplitudeControl())
        } else {
            0L
        }

        var track: AudioTrack? = null
        var soundDurationMs = 0L

        if (sound != null && soundStream != null) {
            val pcm = ChimeToneGenerator.generatePcm(sound)
            if (pcm.isNotEmpty()) {
                val usage = when {
                    isPreview -> AudioAttributes.USAGE_MEDIA
                    soundStream == SoundStream.NOTIFICATION -> AudioAttributes.USAGE_NOTIFICATION
                    else -> AudioAttributes.USAGE_ALARM
                }
                val gain = when {
                    isPreview -> 1.0f
                    soundStream == SoundStream.ALARM_GENTLE -> 0.5f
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
                val created = try {
                    AudioTrack.Builder()
                        .setAudioAttributes(attributes)
                        .setAudioFormat(format)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(bufferSize)
                        .build()
                } catch (_: Exception) {
                    null
                }

                if (created != null) {
                    if (trackForegroundHandle) {
                        synchronized(previewLock) {
                            activePreviewTrack = created
                        }
                    }

                    val readyToPlay = try {
                        if (!ChimePlayerPolicy.isReadyForStaticWrite(created.state)) {
                            false
                        } else {
                            val written = created.write(pcm, 0, pcm.size)
                            if (!ChimePlayerPolicy.isReadyForPlay(created.state, written)) {
                                false
                            } else {
                                created.setVolume(gain.coerceIn(0f, AudioTrack.getMaxVolume()))
                                true
                            }
                        }
                    } catch (_: Exception) {
                        false
                    }

                    if (readyToPlay) {
                        track = created
                        soundDurationMs = ChimeToneGenerator.durationMs(sound)
                    } else {
                        if (trackForegroundHandle) {
                            synchronized(previewLock) {
                                if (activePreviewTrack === created) {
                                    activePreviewTrack = null
                                }
                            }
                        }
                        safeReleaseTrack(created)
                    }
                }
            }
        }

        if (track == null && !hasVibration) return@withContext

        try {
            for (index in 0 until safeRepeats) {
                if (index > 0) {
                    delay(
                        ChimePlayerPolicy.interStrikeGapMs(
                            intervalMs = safeIntervalMs,
                            soundIncluded = track != null
                        )
                    )
                }

                if (hasVibration) {
                    vibrate(
                        pattern = vibration!!,
                        channel = vibrationChannel!!,
                        intensity = safeIntensity,
                        isPreview = isPreview
                    )
                }

                if (track != null) {
                    if (index > 0) {
                        track.stop()
                        val reloadResult = track.reloadStaticData()
                        if (reloadResult != AudioTrack.SUCCESS) break
                    }
                    track.play()
                }

                val waitMs = ChimePlayerPolicy.strikeWaitMs(
                    soundDurationMs = soundDurationMs,
                    vibrationDurationMs = vibrationDurationMs,
                    isLastStrike = index == safeRepeats - 1
                )
                if (waitMs > 0L) {
                    delay(waitMs)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // AudioTrack playback failed safely without crashing caller
        } finally {
            if (track != null) {
                if (trackForegroundHandle) {
                    synchronized(previewLock) {
                        if (activePreviewTrack === track) {
                            activePreviewTrack = null
                        }
                    }
                }
                safeReleaseTrack(track)
            }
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
        cancelVibration()
    }

    fun cancelVibration() {
        try {
            resolveVibrator()?.cancel()
        } catch (_: Exception) {
            // Ignore vibrator cancel errors
        }
    }

    /** 진폭(세기) 제어를 지원하지 않는 기기에서는 펄스 길이로 세기를 대신한다. */
    fun hasAmplitudeControl(): Boolean = try {
        resolveVibrator()?.hasAmplitudeControl() == true
    } catch (_: Exception) {
        false
    }

    fun vibrate(
        pattern: VibrationPattern,
        channel: VibrationChannel,
        intensity: Int = ChimeSettings.DEFAULT_VIBRATION_INTENSITY,
        isPreview: Boolean = false
    ) {
        try {
            val vibrator = resolveVibrator() ?: return
            if (!vibrator.hasVibrator()) return

            val spec = VibrationPatternSpec.forPattern(pattern, intensity)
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
