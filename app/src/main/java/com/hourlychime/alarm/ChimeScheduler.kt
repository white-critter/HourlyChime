package com.hourlychime.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.NextChimeCalculator
import java.time.ZonedDateTime

sealed interface ScheduleResult {
    data class Scheduled(val triggerAt: ZonedDateTime) : ScheduleResult
    data object Cancelled : ScheduleResult
    data object PermissionMissing : ScheduleResult
}

class ChimeScheduler(context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return alarmManager?.canScheduleExactAlarms() ?: false
    }

    fun scheduleNext(
        settings: ChimeSettings,
        now: ZonedDateTime = ZonedDateTime.now(),
        lastExpectedTrigger: ZonedDateTime? = null
    ): ScheduleResult {
        if (!settings.isEnabled) {
            cancel()
            return ScheduleResult.Cancelled
        }

        val manager = alarmManager ?: return ScheduleResult.PermissionMissing
        if (!canScheduleExactAlarms()) {
            cancel()
            return ScheduleResult.PermissionMissing
        }

        val nextTime = NextChimeCalculator.nextChimeTime(
            now = now,
            activeHours = settings.activeHours,
            isEnabled = settings.isEnabled,
            lastExpectedTrigger = lastExpectedTrigger
        ) ?: run {
            cancel()
            return ScheduleResult.Cancelled
        }

        val triggerMillis = nextTime.toInstant().toEpochMilli()
        val pendingIntent = buildPendingIntent(triggerMillis)

        return try {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
            ScheduleResult.Scheduled(nextTime)
        } catch (_: SecurityException) {
            ScheduleResult.PermissionMissing
        }
    }

    fun cancel() {
        val manager = alarmManager ?: return
        val existing = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            baseReceiverIntent(),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            manager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildPendingIntent(expectedTriggerMillis: Long): PendingIntent {
        val intent = baseReceiverIntent().apply {
            putExtra(EXTRA_EXPECTED_TRIGGER_MILLIS, expectedTriggerMillis)
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun baseReceiverIntent(): Intent =
        Intent(appContext, HourlyChimeReceiver::class.java).apply {
            action = ACTION_HOURLY_CHIME
        }

    companion object {
        const val ACTION_HOURLY_CHIME = "com.hourlychime.action.HOURLY_CHIME"
        const val EXTRA_EXPECTED_TRIGGER_MILLIS = "extra_expected_trigger_millis"
        private const val REQUEST_CODE = 1001
    }
}
