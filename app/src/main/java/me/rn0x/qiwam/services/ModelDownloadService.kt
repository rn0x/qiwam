package me.rn0x.qiwam.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import me.rn0x.qiwam.R

/**
 * خدمة أمامية خفيفة تُبقي عملية تنزيل النماذج حيّة إذا أُخفيت الشاشة/التطبيق.
 * التنزيل نفسه يديره ModelDownloadManager داخل AppContainer؛ الخدمة تعرض الإشعار فقط.
 */
class ModelDownloadService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val percent = intent?.getIntExtra(EXTRA_PERCENT, 0) ?: 0
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "جارٍ تنزيل نماذج التحليل المحلي…"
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
        private const val EXTRA_PERCENT = "percent"
        private const val EXTRA_TEXT = "text"

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID, "تنزيل نماذج التحليل", NotificationManager.IMPORTANCE_LOW).apply {
                            description = "تقدّم تنزيل نموذج التحليل المحلي Gemma 4 E2B — مرة واحدة"
                            setShowBadge(false)
                        }
                    )
                }
            }
        }

        private fun build(ctx: Context, percent: Int, text: String): Notification {
            ensureChannel(ctx)
            val p = percent.coerceIn(0, 100)
            return NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_qiwam)
                .setContentTitle("إعداد التحليل الذكي — قِوام")
                .setContentText(text)
                .setProgress(100, p, false)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        }

        fun start(ctx: Context, percent: Int, text: String) {
            val i = Intent(ctx, ModelDownloadService::class.java).apply {
                putExtra(EXTRA_PERCENT, percent); putExtra(EXTRA_TEXT, text)
            }
            runCatching { ctx.startForegroundService(i) }
        }

        fun update(ctx: Context, percent: Int, text: String) {
            ensureChannel(ctx)
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.notify(NOTIF_ID, build(ctx, percent, text)) }
        }

        fun stop(ctx: Context) {
            runCatching { ctx.stopService(Intent(ctx, ModelDownloadService::class.java)) }
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.cancel(NOTIF_ID) }
        }
    }
}
