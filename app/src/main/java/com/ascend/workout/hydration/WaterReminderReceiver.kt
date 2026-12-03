package com.ascend.workout.hydration

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ascend.workout.AscendApplication
import com.ascend.workout.widget.AscendWorkoutWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WaterReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? AscendApplication ?: return
        val manager = app.container.waterReminderManager
        when (intent?.action) {
            ACTION_REMINDER_TRIGGER -> manager.onAlarmTriggered()
            ACTION_LOG_QUICK_WATER -> {
                if (app.container.preferences.settings.value.appLockEnabled) {
                    manager.dismissNotification()
                    return
                }
                val amountMl = intent.getIntExtra(EXTRA_AMOUNT_ML, 250).coerceIn(50, 2000)
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        app.container.repository.logWaterIntake(amountMl)
                        AscendWorkoutWidget.refresh(context)
                        manager.dismissNotification()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> manager.syncSchedule()
        }
    }

    companion object {
        const val ACTION_REMINDER_TRIGGER = "com.ascend.workout.hydration.ACTION_REMINDER"
        const val ACTION_LOG_QUICK_WATER = "com.ascend.workout.hydration.ACTION_LOG_QUICK"
        const val EXTRA_AMOUNT_ML = "extra_amount_ml"
    }
}
