package com.hourlychime.alarm

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import com.hourlychime.domain.DeviceAudioState
import com.hourlychime.domain.RingerState

object ChimeTriggerPolicy {

    const val MAX_DELAY_MILLIS: Long = 120_000L
    const val ANDROID_17_API_LEVEL: Int = 37

    fun isWithinGraceWindow(nowMillis: Long, expectedTriggerMillis: Long): Boolean {
        if (expectedTriggerMillis <= 0L) return true
        return nowMillis - expectedTriggerMillis <= MAX_DELAY_MILLIS
    }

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
}
