package com.hourlychime.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hourlychime.data.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> Unit
            else -> return
        }
        if (!ChimeTriggerPolicy.isSupportedRescheduleAction(intent.action)) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val settings = SettingsRepository(appContext).getCurrentSettings()
                val scheduler = ChimeScheduler(appContext)
                if (settings.isEnabled) {
                    scheduler.scheduleNext(settings)
                } else {
                    scheduler.cancel()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Never crash on boot/time-change rescheduling errors
            } finally {
                pendingResult.finish()
            }
        }
    }
}
