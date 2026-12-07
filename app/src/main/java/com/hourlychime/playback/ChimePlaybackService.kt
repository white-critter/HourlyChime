package com.hourlychime.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.hourlychime.R
import com.hourlychime.alarm.ChimeTriggerPolicy
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.SoundStream
import com.hourlychime.domain.VibrationChannel
import com.hourlychime.domain.VibrationPattern
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChimePlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var chimePlayer: ChimePlayer
    private var wakeLock: PowerManager.WakeLock? = null
    private var playbackJob: Job? = null

    @Volatile
    private var latestStartId: Int = 0

    override fun onCreate() {
        super.onCreate()
        chimePlayer = ChimePlayer(this)
        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            WAKE_LOCK_TAG
        )?.apply {
            setReferenceCounted(false)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        wakeLock?.acquire(WAKE_LOCK_TIMEOUT_MS)

        val sound = parseEnum<ChimeSound>(intent?.getStringExtra(EXTRA_SOUND))
        val soundStream = parseEnum<SoundStream>(intent?.getStringExtra(EXTRA_SOUND_STREAM))
        val vibration = parseEnum<VibrationPattern>(intent?.getStringExtra(EXTRA_VIBRATION))
        val vibrationChannel = parseEnum<VibrationChannel>(
            intent?.getStringExtra(EXTRA_VIBRATION_CHANNEL)
        )

        ensureSilentChannel()
        val notification = buildDeferredNotification()
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

        val foregroundStarted = try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
            true
        } catch (_: Exception) {
            false
        }

        if (!foregroundStarted) {
            if (vibration != null && vibrationChannel != null) {
                chimePlayer.vibrate(vibration, vibrationChannel)
            }
            if (ChimeTriggerPolicy.shouldStopForegroundForStartId(startId, latestStartId)) {
                releaseWakeLockSafely()
            }
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        playbackJob?.cancel()
        playbackJob = serviceScope.launch {
            try {
                val startMs = SystemClock.elapsedRealtime()
                if (vibration != null && vibrationChannel != null) {
                    chimePlayer.vibrate(vibration, vibrationChannel)
                }
                if (sound != null && soundStream != null) {
                    chimePlayer.playSound(sound, soundStream, isPreview = false)
                }
                if (vibration != null && vibrationChannel != null) {
                    val targetMs = VibrationPatternSpec.forPattern(vibration).totalDurationMs + 100L
                    val remainingMs = targetMs - (SystemClock.elapsedRealtime() - startMs)
                    if (remainingMs > 0L) {
                        delay(remainingMs)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep service lifecycle safe even if audio playback fails unexpectedly
            } finally {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    if (ChimeTriggerPolicy.shouldStopForegroundForStartId(startId, latestStartId)) {
                        ServiceCompat.stopForeground(
                            this@ChimePlaybackService,
                            ServiceCompat.STOP_FOREGROUND_REMOVE
                        )
                        releaseWakeLockSafely()
                    }
                    stopSelfResult(startId)
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        releaseWakeLockSafely()
        super.onDestroy()
    }

    private fun releaseWakeLockSafely() {
        val lock = wakeLock ?: return
        if (lock.isHeld) {
            lock.release()
        }
    }

    private fun ensureSilentChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.chime_service_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildDeferredNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_chime_notification)
            .setContentTitle(getString(R.string.app_name))
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
            .build()
    }

    private inline fun <reified T : Enum<T>> parseEnum(name: String?): T? {
        if (name == null) return null
        return enumValues<T>().firstOrNull { it.name == name }
    }

    companion object {
        private const val CHANNEL_ID = "chime_service_internal"
        private const val NOTIFICATION_ID = 2001
        private const val WAKE_LOCK_TAG = "HourlyChime:ServicePlayback"
        private const val WAKE_LOCK_TIMEOUT_MS = 5_000L

        private const val EXTRA_SOUND = "extra_sound"
        private const val EXTRA_SOUND_STREAM = "extra_sound_stream"
        private const val EXTRA_VIBRATION = "extra_vibration"
        private const val EXTRA_VIBRATION_CHANNEL = "extra_vibration_channel"

        fun createIntent(
            context: Context,
            sound: ChimeSound,
            soundStream: SoundStream,
            vibration: VibrationPattern?,
            vibrationChannel: VibrationChannel?
        ): Intent = Intent(context, ChimePlaybackService::class.java).apply {
            putExtra(EXTRA_SOUND, sound.name)
            putExtra(EXTRA_SOUND_STREAM, soundStream.name)
            if (vibration != null && vibrationChannel != null) {
                putExtra(EXTRA_VIBRATION, vibration.name)
                putExtra(EXTRA_VIBRATION_CHANNEL, vibrationChannel.name)
            }
        }
    }
}
