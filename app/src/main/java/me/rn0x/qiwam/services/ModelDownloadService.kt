package me.rn0x.qiwam.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import me.rn0x.qiwam.R
import java.util.concurrent.ConcurrentHashMap

/**
 * خدمة أمامية خفيفة تُبقي عملية تجهيز النماذج المحلية حيّة إذا أُخفيت الشاشة/التطبيق.
 * - التنزيل نفسه يديره ModelDownloadManager وSpeechModelManager داخل AppContainer.
 * - تدعم أكثر من مهمة متزامنة (نماذج التحليل + نموذج الصوت) وتدمج تقدّمها في إشعار واحد،
 *   وتُنهي نفسها تلقائياً عند انتهاء آخر مهمة نشطة.
 */
class ModelDownloadService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val percent = intent?.getIntExtra(EXTRA_PERCENT, 0) ?: 0
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "جارٍ تجهيز النماذج المحلية…"
        startForegroundSafe(percent, text)
        return START_NOT_STICKY
    }

    private fun startForegroundSafe(percent: Int, text: String) {
        val notif = build(this, percent, text)
        runCatching { startForeground(NOTIF_ID, notif) }
    }

    companion object {
        const val CHANNEL_ID = "qiwam_model_downloads"
        const val NOTIF_ID = 7301
        const val TASK_MODELS = "models"
        const val TASK_SPEECH = "speech"
        private const val EXTRA_PERCENT = "percent"
        private const val EXTRA_TEXT = "text"

        private data class Task(val percent: Int, val text: String)

        /** المهام النشطة حالياً داخل عملية التطبيق (تُضاف عند البدء وتُزال عند الانتهاء/الإيقاف). */
        private val activeTasks = ConcurrentHashMap<String, Task>()

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID, "تجهيز النماذج المحلية", NotificationManager.IMPORTANCE_LOW).apply {
                            description = "تقدّم تنزيل نماذج التحليل والصوت المحلية — مرة واحدة"
                            setShowBadge(false)
                        }
                    )
                }
            }
        }

        private fun snapshot(): Pair<Int, String> {
            val tasks = activeTasks.values.toList()
            return when {
                tasks.isEmpty() -> 0 to "جارٍ تجهيز النماذج المحلية…"
                tasks.size == 1 -> tasks[0].percent.coerceIn(0, 100) to tasks[0].text
                else -> {
                    val avg = tasks.sumOf { it.percent.coerceIn(0, 100) } / tasks.size
                    avg to "جارٍ تجهيز نماذج التحليل والصوت المحلية… $avg%"
                }
            }
        }

        private fun build(ctx: Context, percent: Int, text: String): Notification {
            ensureChannel(ctx)
            val p = percent.coerceIn(0, 100)
            val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
                ?: Intent().setPackage(ctx.packageName)
            val contentIntent = PendingIntent.getActivity(
                ctx, 0, launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_qiwam)
                .setContentTitle("إعداد الذكاء المحلي — قِوام")
                .setContentText(text)
                .setContentIntent(contentIntent)
                .setProgress(100, p, false)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        }

        /** بدء/تحديث مهمة تنزيل نشطة وإظهار الخدمة الأمامية إن لم تكن تعمل. */
        fun startTask(ctx: Context, taskId: String, percent: Int, text: String) {
            activeTasks[taskId] = Task(percent.coerceIn(0, 100), text)
            val (p, t) = snapshot()
            val i = Intent(ctx, ModelDownloadService::class.java).apply {
                putExtra(EXTRA_PERCENT, p); putExtra(EXTRA_TEXT, t)
            }
            runCatching { ctx.startForegroundService(i) }
        }

        /** تحديث تقدّم مهمة دون إعادة تشغيل الخدمة. */
        fun updateTask(ctx: Context, taskId: String, percent: Int, text: String) {
            if (!activeTasks.containsKey(taskId)) {
                startTask(ctx, taskId, percent, text)
                return
            }
            activeTasks[taskId] = Task(percent.coerceIn(0, 100), text)
            val (p, t) = snapshot()
            ensureChannel(ctx)
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.notify(NOTIF_ID, build(ctx, p, t)) }
        }

        /** إزالة مهمة؛ وعند انتهاء كل المهام تُوقف الخدمة ويختفي الإشعار. */
        fun stopTask(ctx: Context, taskId: String) {
            activeTasks.remove(taskId)
            if (activeTasks.isEmpty()) {
                runCatching { ctx.stopService(Intent(ctx, ModelDownloadService::class.java)) }
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                runCatching { nm.cancel(NOTIF_ID) }
            } else {
                val (p, t) = snapshot()
                ensureChannel(ctx)
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                runCatching { nm.notify(NOTIF_ID, build(ctx, p, t)) }
            }
        }
    }
}
