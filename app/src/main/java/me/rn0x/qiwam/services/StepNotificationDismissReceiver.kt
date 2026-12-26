package me.rn0x.qiwam.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rn0x.qiwam.QiwamApp
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.domain.model.DailyActivity

/**
 * يستقبل حدث إزالة الإشعار الدائم (setDeleteIntent) ويعيد نشره فوراً بصمت ما دام تتبع الخطوات مفعّلاً.
 * - إن أوقف المستخدم التتبع (أو سحبت الصلاحية) لا يُعاد الإشعار نهائياً.
 * - الإزالة النهائية المقصودة تكون بزر «إيقاف التتبع» أو بمفتاح التتبع في صفحة «تقدّمي».
 * - يوجد أيضاً فحص دوري داخل الخدمة (كل 30 ثانية) يعيد الإشعار إن أُزيل بأي طريقة لم تُطلق هذا الحدث.
 */
class StepNotificationDismissReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != NotificationHelper.ACTION_ACTIVITY_DISMISSED) return
        val appContext = context.applicationContext
        val app = appContext as? QiwamApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = app.container.prefs.current()
                if (!settings.stepsTrackingEnabled || !StepCounterService.hasPermission(appContext)) return@launch
                if (!NotificationHelper.notificationsEnabled(appContext)) return@launch
                // مهلة قصيرة جداً لتفادي أي نزاع مع نظام الإشعارات لحظة الإزالة
                delay(300)
                val today = DateKeys.today()
                val activity = runCatching { app.container.repository.getActivity(today) }.getOrNull() ?: DailyActivity(today)
                val profile = runCatching { app.container.repository.getProfile() }.getOrNull()
                val data = ActivityNotificationData.from(
                    activity, settings.stepGoal, profile?.heightCm ?: 170.0, profile?.weightKg ?: 75.0
                )
                NotificationHelper.updateActivityNotification(appContext, data)
                // إن كانت الخدمة قد توقفت لأي سبب نحاول استئنافها بهدوء (قد يمنع النظام البدء من الخلفية — نتجاهل بأمان)
                runCatching { StepCounterService.startIfPermitted(appContext) }
            } catch (_: Throwable) {
                // لا نُسقط التطبيق تحت أي ظرف
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }
}
