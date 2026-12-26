package me.rn0x.qiwam.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import me.rn0x.qiwam.QiwamApp

/** يعيد جدولة التذكيرات بعد إعادة تشغيل الجهاز أو تحديث التطبيق */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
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
                // استئناف تتبع الخطوات في الخلفية تلقائياً بعد إعادة التشغيل (إن كان مفعّلاً والصلاحية ممنوحة)
                if (settings.stepsTrackingEnabled) {
                    runCatching { StepCounterService.startIfPermitted(context.applicationContext) }
                }
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
