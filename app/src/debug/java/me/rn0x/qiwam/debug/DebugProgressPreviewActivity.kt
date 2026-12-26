package me.rn0x.qiwam.debug

import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.domain.body.ActivityInsights
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.services.ActivityNotificationData
import me.rn0x.qiwam.services.NotificationHelper
import me.rn0x.qiwam.services.StepNotificationDismissReceiver
import me.rn0x.qiwam.ui.screens.ActivityHeroCard
import me.rn0x.qiwam.ui.screens.ActivityInsightsCard
import me.rn0x.qiwam.ui.screens.ActivityLogCard
import me.rn0x.qiwam.ui.screens.GoalWalkCard
import me.rn0x.qiwam.ui.screens.ManualWalkCard
import me.rn0x.qiwam.ui.screens.TrackingControlCard
import me.rn0x.qiwam.ui.theme.QiwamTheme
import java.time.LocalDate

/**
 * QA (بناء debug فقط) لمعاينة تصميم بطاقات «تقدّمي» والإشعار الدائم ببيانات تجريبية — دون لمس بيانات المستخدم:
 *   am start -n me.rn0x.qiwam/.debug.DebugProgressPreviewActivity --es mode cards  [--es theme dark]
 *   am start -n me.rn0x.qiwam/.debug.DebugProgressPreviewActivity --es mode notif  [--es theme light]
 * لا يكتب أي شيء في قاعدة البيانات أو الإعدادات.
 */
class DebugProgressPreviewActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra("mode") ?: "cards"
        val section = intent.getStringExtra("section") ?: "all"
        val theme = intent.getStringExtra("theme")?.let { raw ->
            runCatching { ThemeMode.valueOf(raw.uppercase()) }.getOrNull()
        } ?: ThemeMode.LIGHT
        if (mode == "dismiss" || mode == "drop") {
            // اختبار إعادة نشر الإشعار الدائم بعد إزالته:
            // dismiss = إلغاء الإشعار ثم إرسال حدث الحذف (يحاكي السحب) — يجب أن يعود خلال ثانية تقريباً.
            // drop = إلغاء الإشعار فقط — يعود خلال الفحص الدوري (≤ 30 ثانية).
            val ctx = applicationContext
            lifecycleScope.launch {
                delay(1500)
                runCatching { NotificationManagerCompat.from(ctx).cancel(NotificationHelper.ACTIVITY_NOTIFICATION_ID) }
                if (mode == "dismiss") {
                    delay(400)
                    runCatching {
                        ctx.sendBroadcast(Intent(ctx, StepNotificationDismissReceiver::class.java).apply {
                            action = NotificationHelper.ACTION_ACTIVITY_DISMISSED
                        })
                    }
                }
            }
        }
        setContent {
            QiwamTheme(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (mode == "notif" || mode == "dismiss" || mode == "drop") NotificationPreview() else CardsPreview(section)
                }
            }
        }
    }
}

@Composable
private fun CardsPreview(section: String = "all") {
    val today = LocalDate.now()
    val goal = 8000
    val weight = 85.0
    val height = 175.0
    val activities = sampleActivities(today)
    val history = ActivityInsights.history(activities, goal, height, weight)
    val items = when (section) {
        "hero" -> listOf("hero")
        "goal" -> listOf("goal")
        "charts" -> listOf("charts")
        "log" -> listOf("log")
        "tools" -> listOf("tools")
        else -> listOf("hero", "goal", "charts", "log", "tools", "denied")
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (section == "all") {
            item {
                Text("معاينة بطاقات تقدّمي (بيانات تجريبية)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
        }
        items.forEach { key ->
            when (key) {
                "hero" -> item {
                    ActivityHeroCard(
                        steps = 6420, goal = goal, caloriesBurned = 245, distanceKm = 4.52, activeMinutes = 64,
                        onEditGoal = {}, onShare = {}
                    )
                }
                "goal" -> item { GoalWalkCard(goal = goal, weightKg = weight, heightCm = height, onSelectGoal = {}, onEditGoal = {}) }
                "charts" -> item { ActivityInsightsCard(activities = activities, goal = goal, heightCm = height, weightKg = weight) }
                "log" -> item { ActivityLogCard(history = history, initialExpanded = true) }
                "tools" -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ManualWalkCard(onAddMinutes = {})
                        TrackingControlCard(
                            trackingEnabled = true, activityPermission = true, notificationsEnabled = true, serviceActive = true,
                            onToggle = {}, onRequestActivityPermission = {}, onRequestNotifications = {}, onOpenSettings = {}
                        )
                    }
                }
                "denied" -> item {
                    TrackingControlCard(
                        trackingEnabled = true, activityPermission = false, notificationsEnabled = false, serviceActive = false,
                        showSettingsLink = true,
                        onToggle = {}, onRequestActivityPermission = {}, onRequestNotifications = {}, onOpenSettings = {}
                    )
                }
            }
        }
    }
}

private fun sampleActivities(today: LocalDate): List<DailyActivity> {
    val stepsByDaysAgo = listOf(6 to 4200, 5 to 9100, 4 to 3800, 3 to 10400, 2 to 7600, 1 to 11200, 0 to 6420)
    return stepsByDaysAgo.map { (ago, steps) ->
        DailyActivity(date = today.minusDays(ago.toLong()).toString(), steps = steps, source = "sensor")
    }
}

@Composable
private fun NotificationPreview() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val small = NotificationHelper.buildActivityCustomViews(
        context,
        ActivityNotificationData(steps = 6420, goal = 8000, caloriesBurned = 245, distanceKm = 4.52, activeMinutes = 64)
    ).first
    val big = NotificationHelper.buildActivityCustomViews(
        context,
        ActivityNotificationData(steps = 6420, goal = 8000, caloriesBurned = 245, distanceKm = 4.52, activeMinutes = 64)
    ).second
    val bigDone = NotificationHelper.buildActivityCustomViews(
        context,
        ActivityNotificationData(steps = 9230, goal = 8000, caloriesBurned = 353, distanceKm = 6.51, activeMinutes = 92)
    ).second
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("معاينة الإشعار الدائم (الجداول الحقيقية للـ RemoteViews)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Text("المطويّ — 6,420 / 8,000 خطوة", style = MaterialTheme.typography.labelMedium)
        RemotePreview(small)
        Text("الموسّع — 6,420 / 8,000 خطوة", style = MaterialTheme.typography.labelMedium)
        RemotePreview(big)
        Text("الموسّع — الهدف مكتمل (9,230 / 8,000)", style = MaterialTheme.typography.labelMedium)
        RemotePreview(bigDone)
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF071613)).padding(10.dp)) {
            Text("خلفية داكنة (لون خلفية الإشعارات في الوضع الليلي)", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun RemotePreview(remoteViews: RemoteViews) {
    AndroidView(
        factory = { ctx ->
            val parent = FrameLayout(ctx)
            runCatching { parent.addView(remoteViews.apply(ctx, parent)) }
            parent
        },
        modifier = Modifier.fillMaxWidth()
    )
}
