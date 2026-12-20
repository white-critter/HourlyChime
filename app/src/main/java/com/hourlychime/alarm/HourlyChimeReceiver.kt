package com.hourlychime.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.hourlychime.data.SettingsRepository
import com.hourlychime.domain.ChimeAction
import com.hourlychime.domain.ChimeActionResolver
import com.hourlychime.playback.ChimePlaybackService
import com.hourlychime.playback.ChimePlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZonedDateTime

class HourlyChimeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!ChimeTriggerPolicy.isHourlyChimeAction(intent.action)) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val powerManager = appContext.getSystemService(PowerManager::class.java)
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            WAKE_LOCK_TAG
        )?.apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }

        val expectedMillis = intent.getLongExtra(ChimeScheduler.EXTRA_EXPECTED_TRIGGER_MILLIS, -1L)

        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val repository = SettingsRepository(appContext)
                val settings = repository.getCurrentSettings()
                val scheduler = ChimeScheduler(appContext)
                if (!settings.isEnabled) {
                    scheduler.cancel()
                    return@launch
                }

                val now = ZonedDateTime.now()
                val nowMillis = now.toInstant().toEpochMilli()
                val lastExpected = if (
                    expectedMillis > 0L &&
                    !ChimeTriggerPolicy.isExpectedTriggerTooFarInFuture(nowMillis, expectedMillis)
                ) {
                    ZonedDateTime.ofInstant(Instant.ofEpochMilli(expectedMillis), now.zone)
                } else {
                    null
                }

                // Always chain the next hourly alarm before attempting playback.
                scheduler.scheduleNext(settings, now = now, lastExpectedTrigger = lastExpected)

                if (!ChimeTriggerPolicy.isWithinGraceWindow(nowMillis, expectedMillis)) {
                    return@launch
                }

                val triggerHour = (lastExpected ?: now).hour
                if (!settings.activeHours.containsHour(triggerHour)) {
                    return@launch
                }

                val deviceState = DeviceStateReader.read(appContext)
                val action = ChimeActionResolver.resolve(settings, deviceState)
                if (action !is ChimeAction.Execute) {
                    return@launch
                }

                val player = ChimePlayer(appContext)
                val sound = action.sound
                val soundStream = action.soundStream
                val vibration = action.vibration
                val vibrationChannel = action.vibrationChannel

                if (sound != null && soundStream != null &&
                    ChimeTriggerPolicy.requiresForegroundServiceForSound(Build.VERSION.SDK_INT)
                ) {
                    val serviceIntent = ChimePlaybackService.createIntent(
                        context = appContext,
                        sound = sound,
                        soundStream = soundStream,
                        vibration = vibration,
                        vibrationChannel = vibrationChannel,
                        repeatCount = action.repeatCount,
                        repeatIntervalMs = action.repeatIntervalMs,
                        vibrationIntensity = action.vibrationIntensity
                    )
                    try {
                        ContextCompat.startForegroundService(appContext, serviceIntent)
                    } catch (_: RuntimeException) {
                        if (vibration != null && vibrationChannel != null) {
                            player.playChime(
                                sound = null,
                                soundStream = null,
                                vibration = vibration,
                                vibrationChannel = vibrationChannel,
                                repeatCount = action.repeatCount,
                                repeatIntervalMs = action.repeatIntervalMs,
                                vibrationIntensity = action.vibrationIntensity,
                                isPreview = false
                            )
                        }
                    }
                } else {
                    player.playChime(
                        sound = sound,
                        soundStream = soundStream,
                        vibration = vibration,
                        vibrationChannel = vibrationChannel,
                        repeatCount = action.repeatCount,
                        repeatIntervalMs = action.repeatIntervalMs,
                        vibrationIntensity = action.vibrationIntensity,
                        isPreview = false
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Never crash the process on background receiver exceptions
            } finally {
                if (wakeLock != null && wakeLock.isHeld) {
                    wakeLock.release()
                }
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val WAKE_LOCK_TAG = "HourlyChime:Trigger"
        const val WAKE_LOCK_TIMEOUT_MS = 10_000L
    }
}
