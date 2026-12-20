package com.standby.clock.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.standby.clock.data.StandByPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts StandByMonitorService automatically after device reboot or app update
 * when the user enabled automatic lockscreen StandBy mode.
 */
class StandByBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = StandByPreferencesRepository(context.applicationContext)
                    .preferencesFlow
                    .first()
                if (prefs.backgroundAutoTriggerEnabled && Settings.canDrawOverlays(context)) {
                    StandByMonitorService.start(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
