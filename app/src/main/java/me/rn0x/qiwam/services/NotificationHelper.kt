package me.rn0x.qiwam.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import me.rn0x.qiwam.MainActivity
import me.rn0x.qiwam.R
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.body.ActivityGoals
import me.rn0x.qiwam.domain.body.BodyAnalytics
import me.rn0x.qiwam.domain.model.DailyActivity

/** بيانات الإشعار الدائم لنشاط اليوم (تُحسب من القاعدة/الملف الشخصي أو تُمرَّر جاهزة). */
data class ActivityNotificationData(
    val steps: Int = 0,
    val goal: Int = ActivityGoals.DEFAULT_STEP_GOAL,
    val caloriesBurned: Int = 0,
    val distanceKm: Double = 0.0,
    val activeMinutes: Int = 0,
    /** عند true يُعرض نص «جارٍ تحديث النشاط…» بدل الأرقام (لبداية تشغيل الخدمة). */
    val starting: Boolean = false
) {
    val safeGoal: Int get() = ActivityGoals.normalizeGoal(goal)
    val safeSteps: Int get() = steps.coerceAtLeast(0)
    val remainingSteps: Int get() = (safeGoal - safeSteps).coerceAtLeast(0)
    val achieved: Boolean get() = safeSteps >= safeGoal
    val progressPercent: Int
        get() = ((safeSteps.toDouble() / safeGoal) * 100.0).toInt().let { pct ->
            pct.coerceIn(0, 100).coerceAtLeast(if (safeSteps > 0) 1 else 0)
        }

    companion object {
        fun from(activity: DailyActivity?, goal: Int, heightCm: Double, weightKg: Double): ActivityNotificationData {
            val g = ActivityGoals.normalizeGoal(goal)
            val steps = (activity?.steps ?: 0).coerceAtLeast(0)
            if (steps == 0) return ActivityNotificationData(0, g, 0, 0.0, 0)
            val h = if (heightCm > 0.0) heightCm else 170.0
            val w = if (weightKg > 0.0) weightKg else 75.0
            val fallback = BodyAnalytics.activitySummary(steps, h, w)
            return ActivityNotificationData(
                steps = steps, goal = g,
                caloriesBurned = activity?.caloriesBurned?.takeIf { it > 0 } ?: fallback.caloriesBurned,
                distanceKm = activity?.distanceKm?.takeIf { it > 0.0 } ?: fallback.distanceKm,
                activeMinutes = activity?.activeMinutes?.takeIf { it > 0 } ?: fallback.activeMinutes
            )
        }
    }
}

object NotificationHelper {

    const val CHANNEL_REMINDERS = "qiwam_reminders"
    const val CHANNEL_WATER = "qiwam_water"
    const val CHANNEL_ACTIVITY = "qiwam_activity"
    const val CHANNEL_ACHIEVEMENTS = "qiwam_achievements"
    const val ACTIVITY_NOTIFICATION_ID = 2001
    const val WATER_LOGGED_ID = 2101
    const val ACTION_ACTIVITY_DISMISSED = "me.rn0x.qiwam.action.ACTIVITY_NOTIFICATION_DISMISSED"
    private const val ACTIVITY_STOP_REQUEST = 7001
    private const val ACTIVITY_DISMISS_REQUEST = 7002

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val reminders = NotificationChannel(
            CHANNEL_REMINDERS, "تذكيرات قِوام", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "تذكيرات الوجبات والحركة والتمارين والنوم والالتزام" }
        val water = NotificationChannel(
            CHANNEL_WATER, "تذكير الماء", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "تذكير بشرب الماء مع زر تسجيل سريع" }
        val activity = NotificationChannel(
            CHANNEL_ACTIVITY, "تتبع النشاط", NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "إشعار دائم يعرض خطواتك وسعراتك المحروقة والمتبقي لهدفك ويتحدّث تلقائياً"
            setShowBadge(false)
        }
        val ach = NotificationChannel(
            CHANNEL_ACHIEVEMENTS, "الإنجازات", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "إشعارات الإنجازات والتحديات" }
        runCatching { manager.createNotificationChannels(listOf(reminders, water, activity, ach)) }
    }

    private fun contentIntent(context: Context, route: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (route != null) putExtra("route", route)
        }
        return PendingIntent.getActivity(
            context, 5000, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** يُطلق عند إزالة المستخدم للإشعار الدائم (سحب/مسح) — يعيد نشره فوراً ما دام التتبع مفعّلاً. */
    private fun dismissTrackingPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, StepNotificationDismissReceiver::class.java).apply {
            action = ACTION_ACTIVITY_DISMISSED
        }
        return PendingIntent.getBroadcast(
            context, ACTIVITY_DISMISS_REQUEST, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun stopTrackingPendingIntent(context: Context): PendingIntent {
        val stopIntent = Intent(context, StepCounterService::class.java).apply { action = StepCounterService.ACTION_STOP }
        return PendingIntent.getService(
            context, ACTIVITY_STOP_REQUEST, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun reminderContent(type: String): Triple<String, String, String> = when (type) {
        "water" -> Triple("حان وقت شرب الماء", "اشرب كوباً (250 مل) وواصل نحو هدفك اليومي.", CHANNEL_WATER)
        "breakfast" -> Triple("وجبة الفطور", "ابدأ يومك بوجبة متوازنة تمنحك طاقة حتى الغداء.", CHANNEL_REMINDERS)
        "lunch" -> Triple("حان وقت الغداء", "وجبتك الرئيسية اليوم؛ اختر بروتيناً جيداً مع خضار.", CHANNEL_REMINDERS)
        "dinner" -> Triple("تذكير العشاء", "عشاء خفيف غني بالبروتين يساعدك على النوم براحة.", CHANNEL_REMINDERS)
        "movement" -> Triple("تحرّك دقيقتين", "قف وامشِ قليلاً لتنشيط الدورة الدموية وتجديد التركيز.", CHANNEL_REMINDERS)
        "workout" -> Triple("تمرين اليوم", "10 دقائق أفضل من لا شيء — افتح خطتك وابدأ الآن.", CHANNEL_REMINDERS)
        "sleep" -> Triple("استعد للنوم", "أطفئ الشاشات واشرب ماءً قبل النوم للحصول على 7–9 ساعات.", CHANNEL_REMINDERS)
        "adherence" -> Triple("تقييم يومك", "سجّل وجباتك وماءك وخطواتك قبل نهاية اليوم لتحافظ على سلسلتك.", CHANNEL_REMINDERS)
        "test" -> Triple("إشعار تجريبي من قِوام", "التذكيرات تعمل بنجاح على هذا الجهاز.", CHANNEL_REMINDERS)
        else -> Triple("قِوام", "تذكير من تطبيق قِوام.", CHANNEL_REMINDERS)
    }

    fun showReminder(context: Context, type: String) {
        val (title, text, channel) = reminderContent(type)
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_qiwam)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .setColor(0xFF0E8F72.toInt())

        if (type == "water") {
            val waterIntent = Intent(context, WaterActionReceiver::class.java).apply {
                action = WaterActionReceiver.ACTION_WATER_250
            }
            val waterPending = PendingIntent.getBroadcast(
                context, 6001, waterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(R.drawable.ic_stat_qiwam, "شربت 250 مل", waterPending)
        }
        val id = if (type == "water") 2200 else 2300 + (type.hashCode() and 0x0F)
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // لا توجد صلاحية إشعارات — نتجاهل بهدوء
        } catch (_: Throwable) {
        }
    }

    /** هل الإشعارات مفعّلة لهذا التطبيق (صلاحية POST_NOTIFICATIONS + إعدادات النظام)؟ */
    fun notificationsEnabled(context: Context): Boolean =
        runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(true)

    private fun activitySummaryLine(data: ActivityNotificationData): String =
        if (data.starting) "جارٍ تحديث خطواتك ونشاطك…"
        else if (data.achieved) "أنجزت هدفك! ${Fmt.int(data.safeSteps)} خطوة • حرق ${Fmt.int(data.caloriesBurned)} سعرة"
        else "${Fmt.int(data.safeSteps)} من ${Fmt.int(data.safeGoal)} خطوة • حرق ${Fmt.int(data.caloriesBurned)} سعرة • المتبقي ${Fmt.int(data.remainingSteps)}"

    private fun baseActivityBuilder(context: Context, data: ActivityNotificationData): NotificationCompat.Builder {
        val details = if (data.starting) "عدّاد الخطوات المحلي يعمل في الخلفية"
        else "${Fmt.double(data.distanceKm, 2)} كم • ${data.activeMinutes} دقيقة حركة • الهدف ${Fmt.int(data.safeGoal)} خطوة"
        return NotificationCompat.Builder(context, CHANNEL_ACTIVITY)
            .setSmallIcon(R.drawable.ic_stat_qiwam)
            .setContentTitle("نشاط اليوم • قِوام")
            .setContentText(activitySummaryLine(data))
            .setSubText(details)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setLocalOnly(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(0xFF0E8F72.toInt())
            .setContentIntent(contentIntent(context, "progress"))
            .setDeleteIntent(dismissTrackingPendingIntent(context))
            .addAction(R.drawable.ic_stat_qiwam, "إيقاف التتبع", stopTrackingPendingIntent(context))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
    }

    /**
     * يبني الإشعار الدائم الموسّع: شعار قِوام + الخطوات والهدف + شريط تقدّم + الحرق والمسافة والحركة + المتبقي.
     * عند أي تعذّر في RemoteViews (أجهزة/واجهات غير معتادة) يعود تلقائياً إلى إشعار نصي قياسي بدل الانهيار.
     */
    fun buildActivityNotification(context: Context, data: ActivityNotificationData): Notification {
        val builder = baseActivityBuilder(context, data)
        val customOk = if (data.starting) false else runCatching { attachActivityCustomViews(context, builder, data) }.getOrDefault(false)
        if (!customOk) {
            val details = if (data.starting) "عدّاد الخطوات المحلي يعمل في الخلفية"
            else "${Fmt.double(data.distanceKm, 2)} كم • ${data.activeMinutes} دقيقة حركة • الهدف ${Fmt.int(data.safeGoal)} خطوة"
            builder.setStyle(NotificationCompat.BigTextStyle().bigText("${activitySummaryLine(data)}\n$details"))
        }
        return builder.build()
    }

    /**
     * فئات العرض المسموح بها في RemoteViews (قائمة أندرويد المقيّدة للـ NotifContentInflater منذ أندرويد 12).
     * أي عنصر خارج القائمة (مثل android.view.View) يجعل SystemUI يفشل في نفخ الإشعار،
     * وعلى أندرويد 14+ يُسقط التطبيق إذا كان الإشعار يخص خدمة أمامية — لذلك نتحقق محلياً ونسقط للنسخة النصية.
     */
    private val allowedRemoteViewClasses = setOf(
        "android.widget.LinearLayout", "android.widget.FrameLayout", "android.widget.RelativeLayout",
        "android.widget.GridLayout", "android.widget.TextView", "android.widget.ImageView",
        "android.widget.ProgressBar", "android.widget.Button", "android.widget.ImageButton",
        "android.widget.Chronometer", "android.view.ViewStub", "android.widget.ViewFlipper",
        "android.widget.ListView", "android.widget.GridView", "android.widget.StackView",
        "android.widget.AdapterViewFlipper", "android.widget.AnalogClock", "android.widget.TextClock"
    )

    private fun remoteViewsAreSafe(context: Context, views: RemoteViews): Boolean = runCatching {
        val root = views.apply(context, FrameLayout(context))
        fun allowed(v: View): Boolean {
            if (v.javaClass.name !in allowedRemoteViewClasses) return false
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) if (!allowed(v.getChildAt(i))) return false
            }
            return true
        }
        allowed(root)
    }.getOrDefault(false)

    @Volatile
    private var customViewsValidated: Boolean? = null

    private fun customViewsAllowed(context: Context, small: RemoteViews, big: RemoteViews): Boolean {
        customViewsValidated?.let { return it }
        val ok = remoteViewsAreSafe(context, small) && remoteViewsAreSafe(context, big)
        customViewsValidated = ok
        return ok
    }

    /**
     * يبني نسختي RemoteViews للإشعار الدائم: (المطويّة small، الموسّعة big).
     * عامّة أيضاً لشاشة معاينة الإشعار في بناء debug.
     */
    fun buildActivityCustomViews(context: Context, data: ActivityNotificationData): Pair<RemoteViews, RemoteViews> {
        val pkg = context.packageName
        val big = RemoteViews(pkg, R.layout.notif_activity_big)
        val small = RemoteViews(pkg, R.layout.notif_activity_small)
        val goal = data.safeGoal
        val pct = data.progressPercent

        // النسخة الموسّعة
        big.setTextViewText(R.id.notif_steps, Fmt.int(data.safeSteps))
        big.setTextViewText(R.id.notif_goal, "/ ${Fmt.int(goal)} خطوة")
        big.setTextViewText(
            R.id.notif_remaining,
            if (data.achieved) "الهدف مكتمل ✓" else "المتبقي ${Fmt.int(data.remainingSteps)} خطوة"
        )
        big.setTextViewText(R.id.notif_percent, "$pct%")
        big.setTextViewText(R.id.notif_kcal, "${Fmt.int(data.caloriesBurned)} سعرة")
        big.setTextViewText(R.id.notif_distance, "${Fmt.double(data.distanceKm, 2)} كم")
        big.setTextViewText(R.id.notif_minutes, "${data.activeMinutes} دقيقة")
        big.setTextViewText(
            R.id.notif_subtitle,
            if (data.achieved) "أحسنت! حققت هدف اليوم" else "يتحدّث تلقائياً مع خطواتك"
        )
        big.setTextViewText(R.id.notif_footer, "عدّاد قِوام المحلي • دون إنترنت")
        big.setProgressBar(R.id.notif_progress, 100, pct, false)
        big.setOnClickPendingIntent(R.id.notif_stop, stopTrackingPendingIntent(context))

        // النسخة المطويّة
        small.setTextViewText(
            R.id.notif_small_summary,
            if (data.achieved) "${Fmt.int(data.safeSteps)} خطوة • حرق ${Fmt.int(data.caloriesBurned)} سعرة • الهدف مكتمل"
            else "${Fmt.int(data.safeSteps)} خطوة • حرق ${Fmt.int(data.caloriesBurned)} سعرة • المتبقي ${Fmt.int(data.remainingSteps)}"
        )
        small.setTextViewText(R.id.notif_small_percent, "$pct%")
        return small to big
    }

    private fun attachActivityCustomViews(context: Context, builder: NotificationCompat.Builder, data: ActivityNotificationData): Boolean {
        val (small, big) = buildActivityCustomViews(context, data)
        if (!customViewsAllowed(context, small, big)) return false
        builder.setCustomContentView(small)
        builder.setCustomBigContentView(big)
        return true
    }

    /** تحديث الإشعار الدائم فوراً (يتجاهل بصمت إذا مُنعت الإشعارات). */
    fun updateActivityNotification(context: Context, data: ActivityNotificationData) {
        runCatching {
            NotificationManagerCompat.from(context).notify(
                ACTIVITY_NOTIFICATION_ID, buildActivityNotification(context, data)
            )
        }
    }

    /** إشعار بدء الخدمة قبل قراءة خطوات اليوم من القاعدة. */
    fun buildActivityStartingNotification(context: Context): Notification =
        buildActivityNotification(context, ActivityNotificationData(starting = true))

    @Deprecated("استخدم buildActivityNotification(context, ActivityNotificationData)")
    fun buildActivityNotification(context: Context, stepsInSession: Int): Notification =
        buildActivityNotification(context, ActivityNotificationData(steps = stepsInSession))

    fun showWaterLogged(context: Context, totalTodayMl: Int, goalMl: Int) {
        val text = if (totalTodayMl >= goalMl) "أحسنت! أكملت هدف الماء اليوم ($totalTodayMl مل)"
        else "تم تسجيل 250 مل — المجموع اليوم $totalTodayMl من $goalMl مل."
        val notif = NotificationCompat.Builder(context, CHANNEL_WATER)
            .setSmallIcon(R.drawable.ic_stat_qiwam)
            .setContentTitle("سُجّلت كمية الماء")
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentIntent(context))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(WATER_LOGGED_ID, notif)
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }

    fun showAchievement(context: Context, title: String, text: String) {
        val notif = NotificationCompat.Builder(context, CHANNEL_ACHIEVEMENTS)
            .setSmallIcon(R.drawable.ic_stat_qiwam)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, "achievements"))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(2400, notif)
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }
}
