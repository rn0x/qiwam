package me.rn0x.qiwam.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import me.rn0x.qiwam.QiwamApp

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra(ReminderScheduler.EXTRA_TYPE) ?: "test"
        val isTest = intent.getBooleanExtra("is_test", false)
        NotificationHelper.showReminder(context, type)
        if (isTest) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? QiwamApp
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = app.container.prefs.current()
                ReminderScheduler.rescheduleAll(context.applicationContext, settings.reminders)
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
