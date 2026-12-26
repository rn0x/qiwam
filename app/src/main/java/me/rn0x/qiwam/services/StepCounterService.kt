package me.rn0x.qiwam.services

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.rn0x.qiwam.QiwamApp
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.domain.body.ActivityGoals
import me.rn0x.qiwam.domain.body.StepPedometer
import me.rn0x.qiwam.domain.model.DailyActivity
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * خدمة أمامية لعدّ الخطوات في الخلفية «دائماً» مع إشعار دائم يتحدّث تلقائياً:
 * - تستخدم TYPE_STEP_COUNTER إن وُجد (الأجهزة الحقيقية)، مع حفظ آخر قراءة لاحتساب الفروق حتى بعد إعادة تشغيل الخدمة.
 * - وإلا تستخدم عدّاد accelerometer تقديرياً (المحاكي/الأجهزة بلا حساس خطوات).
 * - تضيف الفروق إلى قاعدة البيانات المحلية (activity_daily) مع حساب المسافة والوقت والسعرات من ملف المستخدم.
 * - الإشعار الدائم (RemoteViews) يعرض الخطوات والهدف والحرق والمسافة والمتبقي، ويُحدَّث بعد كل دفعة خطوات وعند تغيير الهدف.
 * كل الموارد تُحرَّر في onDestroy (الحساس، المعالج، النطاق) — دون أي تسريب ذاكرة.
 */
class StepCounterService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private lateinit var statePrefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    private var usingStepCounter = false
    private var usingStepDetector = false
    private var sensorRegistered = false
    private var lastCounter = -1f
    private val pedometer = StepPedometer()
    private var sessionSteps = 0

    private val pendingLock = Any()
    private var pendingSteps = 0
    private var pendingDate = DateKeys.today()

    // تُلمس فقط على الخيط الرئيسي (Handler)
    private var lastNotifyAt = 0L
    private var lastPublished: ActivityNotificationData? = null
    private var pendingNotification: ActivityNotificationData? = null

    private val flushRunnable = Runnable { flushPending() }

    private val notifyRunnable = Runnable {
        val data = pendingNotification ?: return@Runnable
        pendingNotification = null
        lastNotifyAt = SystemClock.elapsedRealtime()
        lastPublished = data
        runCatching { NotificationHelper.updateActivityNotification(this, data) }
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            runCatching { tick() }
            handler.postDelayed(this, TICK_MS)
        }
    }

    /** يعمل بعد منتصف الليل بقليل لفصل خطوات اليومين بدقة (بدل انتظار دورة الفحص). */
    private val rolloverRunnable = object : Runnable {
        override fun run() {
            runCatching { onMidnightRollover() }
            scheduleMidnightRollover()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        statePrefs = applicationContext.getSharedPreferences(PREFS_STATE, Context.MODE_PRIVATE)
        NotificationHelper.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTracking(userInitiated = true)
            return START_NOT_STICKY
        }
        if (intent == null) {
            // إعادة تشغيل تلقائية من النظام بعد قتل العملية: لا نستأنف إلا إذا كان المستخدم ما زال مفعّلاً التتبع
            val app = application as? QiwamApp
            val enabled = runCatching {
                app != null && runBlocking(Dispatchers.IO) { app.container.prefs.current().stepsTrackingEnabled }
            }.getOrDefault(false)
            if (!enabled) {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        if (!hasActivityPermission()) {
            Log.i(TAG, "activity permission missing — stopping")
            stopSelf()
            return START_NOT_STICKY
        }
        if (!startForegroundCompat()) return START_NOT_STICKY
        if (!sensorRegistered) startTracking()
        if (!sensorRegistered) {
            Log.w(TAG, "no step counter or accelerometer available — stopping")
            stopSelf()
            return START_NOT_STICKY
        }
        handler.removeCallbacks(tickRunnable)
        handler.postDelayed(tickRunnable, TICK_MS)
        scheduleMidnightRollover()
        // أول مزامنة: اكتب أي خطوات معلّقة ثم اعرض أرقام اليوم الحقيقية في الإشعار
        scope.launch { syncAndPublish(force = true) }
        return START_STICKY
    }

    private fun hasActivityPermission(): Boolean = hasPermission(this)

    private fun startForegroundCompat(): Boolean {
        val notification = NotificationHelper.buildActivityStartingNotification(this)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0
        return try {
            ServiceCompat.startForeground(this, NotificationHelper.ACTIVITY_NOTIFICATION_ID, notification, type)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground failed: ${t.message}")
            stopSelf()
            false
        }
    }

    private fun startTracking() {
        pedometer.reset()
        // 1) حساس الخطوات العدّاد (الأدق — نفس ما تستخدمه تطبيقات الصحة الكبرى)
        val stepCounter = runCatching { sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) }.getOrNull()
        if (stepCounter != null) {
            usingStepCounter = true
            sensorRegistered = runCatching {
                sensorManager.registerListener(this, stepCounter, SensorManager.SENSOR_DELAY_NORMAL)
            }.getOrDefault(false)
        }
        // 2) حساس كاشف الخطوات (حدث لكل خطوة) إن وُجد دون العدّاد
        if (!sensorRegistered) {
            usingStepCounter = false
            val detector = runCatching { sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) }.getOrNull()
            if (detector != null) {
                usingStepDetector = true
                sensorRegistered = runCatching {
                    sensorManager.registerListener(this, detector, SensorManager.SENSOR_DELAY_NORMAL)
                }.getOrDefault(false)
            }
        }
        // 3) البديل الأخير: عدّاد مشي محسّن من مقياس التسارع
        if (!sensorRegistered) {
            usingStepDetector = false
            val accel = runCatching { sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }.getOrNull()
            if (accel != null) {
                sensorRegistered = runCatching {
                    sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
                }.getOrDefault(false)
            }
        }
        val source = when {
            usingStepCounter -> "step_counter"
            usingStepDetector -> "step_detector"
            else -> "accelerometer_pedometer"
        }
        Log.i(TAG, "tracking started source=$source registered=$sensorRegistered")
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        runCatching {
            when (event.sensor.type) {
                Sensor.TYPE_STEP_COUNTER -> {
                    val cumulative = event.values.firstOrNull() ?: return
                    handleStepCounter(cumulative)
                }
                Sensor.TYPE_STEP_DETECTOR -> addDetectedSteps(1)
                Sensor.TYPE_ACCELEROMETER -> {
                    val ts = if (event.timestamp > 0L) event.timestamp / 1_000_000L else SystemClock.elapsedRealtime()
                    val x = event.values.getOrElse(0) { 0f }
                    val y = event.values.getOrElse(1) { 0f }
                    val z = event.values.getOrElse(2) { 0f }
                    val steps = pedometer.onSample(ts, x, y, z)
                    if (steps > 0) addDetectedSteps(steps)
                }
            }
        }.onFailure { Log.w(TAG, "sensor event failed: ${it.message}") }
    }

    /** حساس الخطوات: يعطي مجموع الخطوات منذ الإقلاع. نتعامل مع أول قراءة وإعادة تشغيل الخدمة/الجهاز. */
    private fun handleStepCounter(cumulative: Float) {
        if (cumulative < 0f || cumulative.isNaN()) return
        val today = DateKeys.today()
        if (lastCounter < 0f) {
            // أول قراءة بعد تشغيل الخدمة: إن وُجدت قراءة محفوظة لنفس اليوم (أو أمس بفارق صغير) نضيف ما فات.
            val saved = statePrefs.getFloat(KEY_LAST_COUNTER, -1f)
            val savedDay = statePrefs.getString(KEY_LAST_COUNTER_DAY, "").orEmpty()
            lastCounter = cumulative
            if (saved >= 0f && cumulative >= saved) {
                val missed = (cumulative - saved).toInt()
                val yesterday = LocalDate.now().minusDays(1).toString()
                val sameDay = savedDay == today
                val carryFromYesterday = savedDay == yesterday && missed in 1..MAX_MISSED_CARRY
                if (missed > 0 && (sameDay || carryFromYesterday)) addDetectedSteps(missed)
            }
            saveCounterState(cumulative, today)
            return
        }
        if (cumulative < lastCounter) {
            // أُعيد تشغيل الجهاز (العدّاد يعود للصفر): خط أساس جديد دون قفزات خاطئة.
            lastCounter = cumulative
            saveCounterState(cumulative, today)
            return
        }
        val delta = (cumulative - lastCounter).toInt()
        lastCounter = cumulative
        saveCounterState(cumulative, today)
        if (delta > 0) addDetectedSteps(delta)
    }

    /** يجدول تنفيذاً دقيقاً بعد منتصف الليل بقليل لفصل خطوات اليومين بدقة. */
    private fun scheduleMidnightRollover() {
        handler.removeCallbacks(rolloverRunnable)
        val delayMs = runCatching {
            val now = ZonedDateTime.now()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1000L) + 750L
        }.getOrDefault(TICK_MS)
        handler.postDelayed(rolloverRunnable, delayMs)
    }

    /** عند منتصف الليل: تُكتب خطوات الأمس ليومها ثم يبدأ يوم جديد بإشعار محدّث. */
    private fun onMidnightRollover() {
        val today = DateKeys.today()
        var oldSteps = 0
        var oldDate = ""
        synchronized(pendingLock) {
            if (pendingDate != today) {
                oldSteps = pendingSteps
                oldDate = pendingDate
                pendingSteps = 0
                pendingDate = today
            }
        }
        sessionSteps = 0
        if (oldSteps > 0 && oldDate.isNotEmpty()) launchWriteForDay(oldDate, oldSteps)
        scope.launch { syncAndPublish(force = true) }
    }

    private fun saveCounterState(counter: Float, day: String) {
        runCatching {
            statePrefs.edit().putFloat(KEY_LAST_COUNTER, counter).putString(KEY_LAST_COUNTER_DAY, day).apply()
        }
    }

    private fun addDetectedSteps(delta: Int) {
        if (delta <= 0) return
        val today = DateKeys.today()
        var rollover: Pair<String, Int>? = null
        synchronized(pendingLock) {
            if (today != pendingDate) {
                if (pendingSteps > 0) rollover = pendingDate to pendingSteps
                pendingSteps = 0
                pendingDate = today
                sessionSteps = 0
            }
            pendingSteps += delta
        }
        // خطوات ما قبل منتصف الليل تُكتب ليومها الصحيح
        rollover?.let { (date, steps) -> launchWriteForDay(date, steps) }
        sessionSteps += delta
        handler.removeCallbacks(flushRunnable)
        handler.postDelayed(flushRunnable, FLUSH_DELAY_MS)
    }

    private fun launchWriteForDay(date: String, delta: Int) {
        val app = application as? QiwamApp ?: return
        scope.launch {
            writeMutex.withLock {
                runCatching { app.container.repository.addStepsDelta(date, delta, SOURCE) }
                    .onFailure { Log.w(TAG, "write for $date failed: ${it.message}") }
            }
        }
    }

    private fun flushPending() {
        scope.launch { syncAndPublish(force = false) }
    }

    /**
     * يكتب الخطوات المعلّقة إلى القاعدة ثم يقرأ نشاط اليوم ويحدّث الإشعار الدائم.
     * كل الكتابات تتسلسل عبر writeMutex حتى لا تتضارب قيم اليوم.
     */
    private suspend fun syncAndPublish(force: Boolean) {
        val app = application as? QiwamApp ?: return
        writeMutex.withLock {
            runCatching {
                val (delta, date) = synchronized(pendingLock) {
                    val d = pendingSteps
                    pendingSteps = 0
                    d to pendingDate
                }
                val today = DateKeys.today()
                var activity: DailyActivity? = null
                if (delta > 0) {
                    activity = runCatching { app.container.repository.addStepsDelta(date, delta, SOURCE) }.getOrNull()
                }
                val todayActivity = when {
                    activity != null && activity.date == today -> activity
                    else -> runCatching { app.container.repository.getActivity(today) }.getOrNull() ?: DailyActivity(today)
                }
                val goal = runCatching { app.container.prefs.current().stepGoal }
                    .getOrDefault(ActivityGoals.DEFAULT_STEP_GOAL)
                val profile = runCatching { app.container.repository.getProfile() }.getOrNull()
                val data = ActivityNotificationData.from(todayActivity, goal, profile?.heightCm ?: 170.0, profile?.weightKg ?: 75.0)
                publishNotification(data, force)
            }.onFailure { Log.w(TAG, "sync failed: ${it.message}") }
        }
    }

    /** يحدّث الإشعار على الخيط الرئيسي مع كبح التحديثات المتقاربة (≥ NOTIFY_MIN_INTERVAL_MS). */
    private fun publishNotification(data: ActivityNotificationData, force: Boolean) {
        handler.post {
            if (!force && data == lastPublished && pendingNotification == null) return@post
            val now = SystemClock.elapsedRealtime()
            val elapsed = now - lastNotifyAt
            if (elapsed >= NOTIFY_MIN_INTERVAL_MS) {
                pendingNotification = null
                lastNotifyAt = now
                lastPublished = data
                runCatching { NotificationHelper.updateActivityNotification(this, data) }
            } else {
                pendingNotification = data
                handler.removeCallbacks(notifyRunnable)
                handler.postDelayed(notifyRunnable, NOTIFY_MIN_INTERVAL_MS - elapsed)
            }
        }
    }

    private fun tick() {
        if (!hasActivityPermission()) {
            Log.i(TAG, "activity permission revoked — stopping tracking")
            stopTracking(userInitiated = false)
            return
        }
        val today = DateKeys.today()
        val hasPending = synchronized(pendingLock) { pendingSteps > 0 }
        val staleDate = synchronized(pendingLock) { pendingDate != today }
        // إن أُزيل الإشعار الدائم بأي طريقة (حتى بدون حدث الحذف) نعيد نشره تلقائياً في أول فحص
        val notificationMissing = notificationsAllowed() && !isActivityNotificationActive()
        if (hasPending) {
            // يكتب القديم ليومه ثم يحدّث إشعار اليوم الجديد
            scope.launch { syncAndPublish(force = staleDate || notificationMissing) }
        } else {
            if (staleDate) {
                synchronized(pendingLock) { pendingDate = today }
                sessionSteps = 0
            }
            scope.launch { syncAndPublish(force = staleDate || notificationMissing) }
        }
    }

    private fun notificationsAllowed(): Boolean = runCatching {
        NotificationManagerCompat.from(this).areNotificationsEnabled()
    }.getOrDefault(false)

    private fun isActivityNotificationActive(): Boolean = runCatching {
        NotificationManagerCompat.from(this).activeNotifications.any { it.id == NotificationHelper.ACTIVITY_NOTIFICATION_ID }
    }.getOrDefault(false)

    private fun stopTracking(userInitiated: Boolean) {
        handler.removeCallbacksAndMessages(null)
        val (delta, date) = synchronized(pendingLock) {
            val d = pendingSteps
            pendingSteps = 0
            d to pendingDate
        }
        unregisterSensor()
        val app = application as? QiwamApp
        if (app != null) {
            runCatching {
                runBlocking(Dispatchers.IO) {
                    if (delta > 0) runCatching { app.container.repository.addStepsDelta(date, delta, SOURCE) }
                    if (userInitiated) runCatching { app.container.prefs.setStepsTrackingEnabled(false) }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        } else {
            @Suppress("DEPRECATION")
            runCatching { stopForeground(true) }
        }
        stopSelf()
    }

    private fun unregisterSensor() {
        if (sensorRegistered) {
            runCatching { sensorManager.unregisterListener(this) }
            sensorRegistered = false
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        unregisterSensor()
        // حفظ أي خطوات متبقية بشكل متزامن قصير قبل إغلاق النطاق
        val (delta, date) = synchronized(pendingLock) {
            val d = pendingSteps
            pendingSteps = 0
            d to pendingDate
        }
        if (delta > 0) {
            val app = application as? QiwamApp
            if (app != null) {
                runCatching {
                    runBlocking(Dispatchers.IO) { app.container.repository.addStepsDelta(date, delta, SOURCE) }
                }
            }
        }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "QiwamSteps"
        const val ACTION_STOP = "me.rn0x.qiwam.action.STOP_STEPS"
        private const val SOURCE = "sensor"
        private const val PREFS_STATE = "qiwam_steps_state"
        private const val KEY_LAST_COUNTER = "last_counter"
        private const val KEY_LAST_COUNTER_DAY = "last_counter_day"
        private const val FLUSH_DELAY_MS = 1200L
        private const val NOTIFY_MIN_INTERVAL_MS = 1500L
        private const val TICK_MS = 30_000L
        private const val MAX_MISSED_CARRY = 3000

        fun hasPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

        /** يشغّل الخدمة (لا يرمي أي استثناء حتى لو مُنع بدء الخدمات الأمامية من الخلفية). */
        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, StepCounterService::class.java)) }
        }

        /** يشغّل الخدمة فقط إن كانت صلاحية النشاط البدني ممنوحة — للاستدعاء التلقائي عند الإقلاع وفتح التطبيق. */
        fun startIfPermitted(context: Context): Boolean {
            if (!hasPermission(context)) return false
            return runCatching {
                ContextCompat.startForegroundService(context, Intent(context, StepCounterService::class.java))
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, StepCounterService::class.java)) }
        }
    }
}
