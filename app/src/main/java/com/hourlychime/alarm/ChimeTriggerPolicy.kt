package com.hourlychime.alarm

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import com.hourlychime.domain.DeviceAudioState
import com.hourlychime.domain.RingerState

object ChimeTriggerPolicy {

    const val MAX_EARLY_MILLIS: Long = 60_000L
    const val MAX_DELAY_MILLIS: Long = 120_000L
    const val ANDROID_17_API_LEVEL: Int = 37
    private const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
        "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

    private val SUPPORTED_RESCHEDULE_ACTIONS = setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        ACTION_EXACT_ALARM_PERMISSION_CHANGED
    )

    fun isWithinGraceWindow(nowMillis: Long, expectedTriggerMillis: Long): Boolean {
        if (expectedTriggerMillis <= 0L) return true
        return (nowMillis - expectedTriggerMillis) in -MAX_EARLY_MILLIS..MAX_DELAY_MILLIS
    }

    fun isExpectedTriggerTooFarInFuture(nowMillis: Long, expectedTriggerMillis: Long): Boolean =
        expectedTriggerMillis > 0L && (expectedTriggerMillis - nowMillis) > MAX_EARLY_MILLIS

    fun isHourlyChimeAction(action: String?): Boolean =
        action == ChimeScheduler.ACTION_HOURLY_CHIME

    fun isSupportedRescheduleAction(action: String?): Boolean =
        action != null && action in SUPPORTED_RESCHEDULE_ACTIONS

    fun requiresForegroundServiceForSound(sdkInt: Int): Boolean =
        sdkInt >= ANDROID_17_API_LEVEL

    fun isDndActive(interruptionFilter: Int): Boolean = when (interruptionFilter) {
        NotificationManager.INTERRUPTION_FILTER_PRIORITY,
        NotificationManager.INTERRUPTION_FILTER_NONE,
        NotificationManager.INTERRUPTION_FILTER_ALARMS -> true
        else -> false
    }

    fun isInCall(audioMode: Int): Boolean = when (audioMode) {
        AudioManager.MODE_IN_CALL,
        AudioManager.MODE_IN_COMMUNICATION,
        AudioManager.MODE_RINGTONE -> true
        else -> false
    }

    fun shouldStopForegroundForStartId(completedStartId: Int, latestStartId: Int): Boolean =
        completedStartId == latestStartId
}

object DeviceStateReader {

    fun read(context: Context): DeviceAudioState {
        val appContext = context.applicationContext
        val audioManager = appContext.getSystemService(AudioManager::class.java)
        val notificationManager = appContext.getSystemService(NotificationManager::class.java)

        val ringerState = when (audioManager?.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> RingerState.VIBRATE
            AudioManager.RINGER_MODE_SILENT -> RingerState.SILENT
            else -> RingerState.NORMAL
        }
        val isInCall = audioManager?.let { ChimeTriggerPolicy.isInCall(it.mode) } ?: false
        val isDndActive = notificationManager?.let {
            ChimeTriggerPolicy.isDndActive(it.currentInterruptionFilter)
        } ?: false

        return DeviceAudioState(
            ringerState = ringerState,
            isDndActive = isDndActive,
            isInCall = isInCall
        )
    }

    fun isStreamVolumeZero(context: Context, audioStreamType: Int): Boolean {
        val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
            ?: return false
        return audioManager.getStreamVolume(audioStreamType) == 0
    }
}
