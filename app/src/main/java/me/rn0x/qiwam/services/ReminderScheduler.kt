package me.rn0x.qiwam.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import me.rn0x.qiwam.data.preferences.ReminderSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * جدولة تذكيرات قِوام محلياً عبر AlarmManager (تعمل دون إنترنت).
 * كل تذكير يجدول الموعد القادم فقط، وعند إطلاقه يعيد الجدولة تلقائياً.
 */
object ReminderScheduler {

    const val EXTRA_TYPE = "reminder_type"
    const val ACTION_REMINDER = "me.rn0x.qiwam.action.REMINDER"

    private const val RC_TEST = 1999
    private const val RC_WATER = 1001

    private val singleTypes = mapOf(
        "breakfast" to 1002, "lunch" to 1003, "dinner" to 1004,
        "movement" to 1005, "workout" to 1006, "sleep" to 1007, "adherence" to 1008
    )

    private fun pendingIntent(context: Context, type: String, requestCode: Int, isTest: Boolean = false): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_TYPE, type)
            putExtra("is_test", isTest)
            // unique data URI حتى لا تتصادم الـPendingIntents
            data = android.net.Uri.parse("qiwam://reminder/$type/$requestCode")
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun rescheduleAll(context: Context, settings: ReminderSettings) {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // إلغاء الكل أولاً
        pendingIntent(app, "water", RC_WATER).let { alarmManager.cancel(it); it.cancel() }
        singleTypes.forEach { (type, rc) ->
            pendingIntent(app, type, rc).let { alarmManager.cancel(it); it.cancel() }
        }
        if (!settings.masterEnabled) return

        val now = LocalDateTime.now()
        if (settings.waterEnabled) {
            val next = nextWater(now, settings)
            schedule(app, alarmManager, pendingIntent(app, "water", RC_WATER), next)
        }
        if (settings.mealsEnabled) {
            scheduleIfEnabled(app, alarmManager, "breakfast", settings.breakfastMin, now)
            scheduleIfEnabled(app, alarmManager, "lunch", settings.lunchMin, now)
            scheduleIfEnabled(app, alarmManager, "dinner", settings.dinnerMin, now)
        }
        if (settings.movementEnabled) scheduleIfEnabled(app, alarmManager, "movement", settings.movementMin, now)
        if (settings.workoutEnabled) scheduleIfEnabled(app, alarmManager, "workout", settings.workoutMin, now)
        if (settings.sleepEnabled) scheduleIfEnabled(app, alarmManager, "sleep", settings.sleepMin, now)
        if (settings.adherenceEnabled) scheduleIfEnabled(app, alarmManager, "adherence", settings.adherenceMin, now)
    }

    private fun scheduleIfEnabled(context: Context, alarmManager: AlarmManager, type: String, minutes: Int, now: LocalDateTime) {
        val rc = singleTypes[type] ?: return
        val time = LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
        var target = LocalDateTime.of(now.toLocalDate(), time)
        if (!target.isAfter(now)) target = target.plusDays(1)
        schedule(context, alarmManager, pendingIntent(context, type, rc), target)
    }

    private fun nextWater(now: LocalDateTime, settings: ReminderSettings): LocalDateTime {
        val interval = settings.waterIntervalHours.coerceIn(1, 6)
        val startMin = settings.waterStartMin.coerceIn(0, 1439)
        val endMin = settings.waterEndMin.coerceIn(startMin, 1439)
        val start = LocalTime.of(startMin / 60, startMin % 60)
        val end = LocalTime.of(endMin / 60, endMin % 60)
        val today = now.toLocalDate()
        var cursor = LocalDateTime.of(today, start)
        while (!cursor.toLocalTime().isAfter(end)) {
            if (cursor.isAfter(now)) return cursor
            cursor = cursor.plusHours(interval.toLong())
        }
        return LocalDateTime.of(today.plusDays(1), start)
    }

    private fun schedule(context: Context, alarmManager: AlarmManager, pending: PendingIntent, target: LocalDateTime) {
        val triggerAt = target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else true
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    /** يرسل إشعاراً تجريبياً بعد ثوانٍ قليلة عبر مسار AlarmManager الحقيقي */
    fun scheduleTest(context: Context, seconds: Int = 5) {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(app, "test", RC_TEST, isTest = true)
        val triggerAt = System.currentTimeMillis() + seconds.coerceAtLeast(1) * 1000L
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    fun describeNextWater(settings: ReminderSettings, now: LocalDateTime = LocalDateTime.now()): String {
        if (!settings.masterEnabled || !settings.waterEnabled) return "متوقف"
        val next = nextWater(now, settings)
        val time = me.rn0x.qiwam.core.util.Fmt.timeFromMinutes(next.hour * 60 + next.minute)
        return if (next.toLocalDate() == now.toLocalDate()) "القادم $time" else "القادم غداً $time"
    }
}
