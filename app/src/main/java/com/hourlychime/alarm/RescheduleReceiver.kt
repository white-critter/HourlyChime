package com.hourlychime.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hourlychime.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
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
            } finally {
                pendingResult.finish()
            }
        }
    }
}
