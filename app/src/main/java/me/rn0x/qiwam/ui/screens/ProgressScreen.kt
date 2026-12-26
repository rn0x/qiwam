package me.rn0x.qiwam.ui.screens

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.core.util.ImageStore
import me.rn0x.qiwam.domain.body.ActivityInsights
import me.rn0x.qiwam.domain.body.BodyAnalytics
import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.services.HealthAvailability
import me.rn0x.qiwam.services.NotificationHelper
import me.rn0x.qiwam.services.StepCounterService
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.MiniLineChart
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.components.SectionTitle
import me.rn0x.qiwam.ui.components.StatTile
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.io.File
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun ProgressScreen(vm: QiwamViewModel, onNavigate: (String) -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val metrics by vm.bodyMetrics.collectAsStateWithLifecycle()
    val forecast by vm.forecast.collectAsStateWithLifecycle()
    val activities by vm.activities.collectAsStateWithLifecycle()
    val todayActivity by vm.todayActivity.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val stepGoal by vm.stepGoal.collectAsStateWithLifecycle()
    val gamification by vm.gamification.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasHardwareStepSensor = remember {
        runCatching {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
        }.getOrDefault(false)
    }
    val p = profile ?: return
    if (plan == null) return

    var showAddMetric by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showActivityDisclosure by rememberSaveable { mutableStateOf(false) }
    var photoToDelete by remember { mutableStateOf<BodyMetric?>(null) }
    var photoViewer by remember { mutableStateOf<BodyMetric?>(null) }
    var showAllMetrics by rememberSaveable { mutableStateOf(false) }
    var hcGranted by remember { mutableStateOf(false) }

    // ===== حالة تتبع الخطوات والصلاحيات =====
    var activityPermission by remember { mutableStateOf(StepCounterService.hasPermission(context)) }
    var notificationsEnabled by remember { mutableStateOf(NotificationHelper.notificationsEnabled(context)) }
    var serviceActive by remember { mutableStateOf(isStepServiceRunning(context)) }
    var askedActivity by rememberSaveable { mutableStateOf(false) }
    val trackingEnabled = settings.stepsTrackingEnabled

    fun refreshStepsUi() {
        activityPermission = StepCounterService.hasPermission(context)
        notificationsEnabled = NotificationHelper.notificationsEnabled(context)
        serviceActive = isStepServiceRunning(context)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refreshStepsUi()
        if (granted) {
            vm.setStepsTrackingPreference(true)
            vm.showMessage("تم تفعيل الإشعار الدائم لنشاط اليوم")
        } else {
            vm.showMessage("لم تُمنح صلاحية الإشعارات — يبقى التتبع يعمل ويمكنك تفعيلها من إعدادات التطبيق.")
        }
    }
    val activityPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        askedActivity = true
        refreshStepsUi()
        if (granted) {
            vm.setStepsTrackingPreference(true)
            if (Build.VERSION.SDK_INT >= 33 && !NotificationHelper.notificationsEnabled(context)) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                vm.showMessage("تم تفعيل تتبع الخطوات في الخلفية")
            }
        } else {
            vm.showMessage("تم رفض صلاحية النشاط البدني — يمكنك تسجيل المشي يدوياً أو منح الصلاحية لاحقاً من الإعدادات.")
        }
        refreshStepsUi()
    }
    /** يطلب صلاحية النشاط البدني فعلياً (يُستدعى بعد شاشة الإفصاح البارز). */
    fun launchActivityPermission() {
        if (Build.VERSION.SDK_INT >= 29 && !StepCounterService.hasPermission(context)) {
            askedActivity = true
            activityPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        } else {
            vm.setStepsTrackingPreference(true)
            refreshStepsUi()
        }
    }
    /**
     * إفصاح بارز (متطلب سياسة Google Play لصلاحيات الصحة واللياقة): نشرح سبب طلب صلاحية
     * «النشاط البدني» وأن البيانات تبقى على الجهاز قبل إظهار نافذة الصلاحية للنظام.
     */
    fun requestActivityPermission() {
        if (Build.VERSION.SDK_INT >= 29 && !StepCounterService.hasPermission(context)) {
            showActivityDisclosure = true
        } else {
            launchActivityPermission()
        }
    }
    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAppSettings(context)
            vm.showMessage("فعّل الإشعارات من إعدادات التطبيق")
        }
    }

    // إعادة فحص الصلاحيات وحالة الخدمة عند كل عودة للشاشة (مثلاً بعد منح الصلاحية من الإعدادات)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshToday()
                refreshStepsUi()
                if (StepCounterService.hasPermission(context) && vm.settings.value.stepsTrackingEnabled) {
                    runCatching { StepCounterService.startIfPermitted(context) }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(trackingEnabled, activityPermission) {
        if (trackingEnabled && activityPermission) {
            runCatching { StepCounterService.startIfPermitted(context) }
            delay(600)
        }
        refreshStepsUi()
    }

    // ===== Health Connect =====
    val healthPermission = vm.healthManager.readStepsPermission
    val healthContract = remember { PermissionController.createRequestPermissionResultContract() }
    val healthLauncher = rememberLauncherForActivityResult(healthContract) { granted ->
        hcGranted = granted.contains(healthPermission)
        if (hcGranted) vm.syncHealthConnect() else vm.showMessage("لم تُمنح صلاحية قراءة الخطوات من Health Connect.")
    }
    LaunchedEffect(Unit) {
        hcGranted = runCatching { vm.healthManager.grantedPermissions().contains(healthPermission) }.getOrDefault(false)
    }

    // ===== منتقي صور التقدم =====
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = ImageStore.importUri(context, uri, "progress", maxDim = 1400)
                if (path != null) vm.saveBodyMetric(null, null, null, null, null, "", path)
                else vm.showMessage("تعذّر حفظ الصورة")
            }
        }
    }
    fun pickPhoto() {
        runCatching { photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { vm.showMessage("تعذّر فتح المعرض") }
    }

    // ===== قيم النشاط المحسوبة من ملف المستخدم =====
    val weightKg = p?.weightKg ?: 75.0
    val heightCm = p?.heightCm ?: 170.0
    val goal = stepGoal
    val today = todayActivity
    val baseSummary = BodyAnalytics.activitySummary(today.steps, heightCm, weightKg)
    val burnedKcal = today.caloriesBurned.takeIf { it > 0 } ?: baseSummary.caloriesBurned
    val distanceKm = today.distanceKm.takeIf { it > 0.0 } ?: baseSummary.distanceKm
    val activeMinutes = today.activeMinutes.takeIf { it > 0 } ?: baseSummary.activeMinutes
    val history = remember(activities, goal, heightCm, weightKg) {
        ActivityInsights.history(activities, goal, heightCm, weightKg)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "تقدّمي", subtitle = "الجسم، النشاط، والقياسات",
            actions = {
                IconButton(onClick = { onNavigate(me.rn0x.qiwam.Routes.ACHIEVEMENTS) }) {
                    Icon(Icons.Rounded.EmojiEvents, "الإنجازات", tint = extra.gold)
                }
                IconButton(onClick = { onNavigate(me.rn0x.qiwam.Routes.REPORTS) }) {
                    Icon(Icons.Rounded.Description, "التقارير", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 92.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ===== 1) بطاقة نشاط اليوم البطولية =====
            item {
                ActivityHeroCard(
                    steps = today.steps, goal = goal, caloriesBurned = burnedKcal,
                    distanceKm = distanceKm, activeMinutes = activeMinutes,
                    onEditGoal = { showGoalDialog = true }, onShare = { vm.shareStepsCard() }
                )
            }

            // ===== 2) هدف المشي اليومي + حاسبة السعرات =====
            item {
                GoalWalkCard(
                    goal = goal, weightKg = weightKg, heightCm = heightCm,
                    onSelectGoal = { preset -> if (preset != goal) vm.setStepGoal(preset) },
                    onEditGoal = { showGoalDialog = true }
                )
            }

            // ===== 3) الرسوم التفاعلية والتحليل =====
            item {
                ActivityInsightsCard(
                    activities = activities, goal = goal, heightCm = heightCm, weightKg = weightKg
                )
            }

            // ===== 4) سجل الخطوات والحرق الكامل =====
            item {
                ActivityLogCard(history = history)
            }

            // ===== 5) تتبع الخطوات في الخلفية والصلاحيات =====
            item {
                TrackingControlCard(
                    trackingEnabled = trackingEnabled,
                    activityPermission = activityPermission,
                    notificationsEnabled = notificationsEnabled,
                    serviceActive = serviceActive,
                    showSettingsLink = askedActivity && !activityPermission,
                    usingHardwareStepSensor = hasHardwareStepSensor,
                    onToggle = { enabled ->
                        if (enabled) {
                            if (StepCounterService.hasPermission(context)) {
                                vm.setStepsTrackingPreference(true)
                                vm.showMessage("تم تشغيل تتبع الخطوات في الخلفية")
                            } else requestActivityPermission()
                        } else {
                            vm.setStepsTrackingPreference(false)
                            vm.showMessage("تم إيقاف تتبع الخطوات في الخلفية")
                        }
                        scope.launch { delay(500); refreshStepsUi() }
                    },
                    onRequestActivityPermission = { requestActivityPermission() },
                    onRequestNotifications = { requestNotificationPermission() },
                    onOpenSettings = { openAppSettings(context) }
                )
            }

            // ===== 6) تسجيل مشي يدوي =====
            item {
                ManualWalkCard(onAddMinutes = { vm.addManualWalk(it) })
            }

            // ===== 7) Health Connect =====
            item {
                val availability = remember { vm.healthManager.availability() }
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconBadge(Icons.Rounded.MonitorHeart, extra.protein, extra.protein.copy(alpha = 0.13f), size = 42.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Health Connect (البديل الرسمي لـ Google Fit)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    when (availability) {
                                        HealthAvailability.AVAILABLE -> if (hcGranted) "متاح • صلاحية قراءة الخطوات ممنوحة — تُزامن خطوات اليوم تلقائياً لتعويض أي انقطاع" else "متاح • امنح صلاحية قراءة الخطوات لمزامنة نشاطك"
                                        HealthAvailability.UPDATE_REQUIRED -> "يتطلب تحديث تطبيق Health Connect من المتجر"
                                        HealthAvailability.UNAVAILABLE -> "غير متاح على هذا الجهاز — لا مشكلة، التتبع المحلي والمشي اليدوي يعملان دائماً"
                                    },
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (availability == HealthAvailability.AVAILABLE) {
                            SecondaryButton(
                                if (hcGranted) "مزامنة خطوات اليوم" else "منح الصلاحية والمزامنة",
                                {
                                    if (hcGranted) vm.syncHealthConnect()
                                    else runCatching { healthLauncher.launch(setOf(healthPermission)) }
                                        .onFailure { vm.showMessage("تعذّر فتح شاشة صلاحيات Health Connect") }
                                },
                                Modifier.fillMaxWidth(), icon = Icons.Rounded.Sync
                            )
                        }
                    }
                }
            }

            // ===== 8) الوزن =====
            item {
                val weightPoints = metrics.mapNotNull { m -> m.weightKg?.let { w -> DateKeys.parse(m.date)?.let { it to w } } }
                    .groupBy { it.first }.map { it.value.last() }.sortedBy { it.first }
                val current = weightPoints.lastOrNull()?.second ?: p.weightKg
                val target = p.targetWeightKg
                val start = weightPoints.firstOrNull()?.second ?: current
                val progress: Float = if (abs(start - target) < 0.1) 1f
                else (1.0 - abs(current - target) / abs(start - target)).coerceIn(0.0, 1.0).toFloat()
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconBadge(Icons.Rounded.MonitorWeight, extra.protein, extra.protein.copy(alpha = 0.13f), size = 42.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("الوزن الحالي", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(Fmt.double(current, 1), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                                    Text(" كغ  /  الهدف ${Fmt.double(target, 1)} كغ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                                }
                            }
                            Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = { vm.shareWeightCard() }) {
                                Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Share, null, tint = extra.protein, modifier = Modifier.size(14.dp))
                                    Text("مشاركة", style = MaterialTheme.typography.labelSmall, color = extra.protein, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(extra.protein.copy(alpha = 0.15f))) {
                            Box(Modifier.fillMaxWidth(progress.coerceAtLeast(if (progress > 0f) 0.04f else 0f)).height(10.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(extra.protein, extra.lime))))
                        }
                        if (weightPoints.size >= 2) {
                            MiniLineChart(
                                values = weightPoints.takeLast(14).map { it.second.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(120.dp), color = extra.protein, target = target.toFloat()
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${ArabicDates.medium(weightPoints.first().first)} • ${Fmt.double(weightPoints.first().second, 1)} كغ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${ArabicDates.medium(weightPoints.last().first)} • ${Fmt.double(weightPoints.last().second, 1)} كغ", style = MaterialTheme.typography.labelSmall, color = extra.protein, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(extra.softSurface).padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.MonitorWeight, null, tint = extra.protein, modifier = Modifier.size(17.dp))
                                Text("سجّل قياس الوزن لعدة أيام لعرض منحنى تقدمك وتوقع الوصول لهدفك.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            }
                        }
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(extra.softSurface).padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val fc = forecast
                            Text(fc?.message ?: "أضف قياساتك لمشاهدة توقع الوزن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            if (fc != null) {
                                Text("الطريقة: ${fc.method} • المعدل ${Fmt.double(fc.weeklyRateKg, 2)} كغ/أسبوع • المتوقع بعد 30 يوماً ${Fmt.double(fc.projected30DaysKg, 1)} كغ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        PrimaryButton("أضف قياساً جديداً", { showAddMetric = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
                    }
                }
            }

            // ===== 9) أحدث القياسات =====
            item {
                val latestWeight = metrics.lastOrNull { it.weightKg != null }
                val latestWaist = metrics.lastOrNull { it.waistCm != null }
                val latestChest = metrics.lastOrNull { it.chestCm != null }
                val latestArm = metrics.lastOrNull { it.armCm != null }
                fun changeText(latest: BodyMetric?, selector: (BodyMetric) -> Double?): String? {
                    if (latest == null) return null
                    val first = metrics.firstOrNull { selector(it) != null } ?: return null
                    val firstV = selector(first) ?: return null
                    val lastV = selector(latest) ?: return null
                    if (metrics.count { selector(it) != null } < 2) return "قياس أول"
                    val diff = lastV - firstV
                    return if (abs(diff) < 0.05) "بدون تغيير" else (if (diff > 0) "▲ +" else "▼ ") + Fmt.double(diff, 1)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("الوزن", latestWeight?.weightKg?.let { "${Fmt.double(it, 1)} كغ" } ?: "—", Modifier.weight(1f), icon = Icons.Rounded.MonitorWeight, tint = extra.protein, sub = changeText(latestWeight) { it.weightKg })
                    StatTile("الخصر", latestWaist?.waistCm?.let { "${Fmt.double(it, 0)} سم" } ?: "—", Modifier.weight(1f), icon = Icons.Rounded.Straighten, tint = extra.water, sub = changeText(latestWaist) { it.waistCm })
                    StatTile("الصدر", latestChest?.chestCm?.let { "${Fmt.double(it, 0)} سم" } ?: "—", Modifier.weight(1f), icon = Icons.Rounded.Favorite, tint = extra.calorie, sub = changeText(latestChest) { it.chestCm })
                    StatTile("الذراع", latestArm?.armCm?.let { "${Fmt.double(it, 0)} سم" } ?: "—", Modifier.weight(1f), icon = Icons.Rounded.Favorite, tint = extra.fat, sub = changeText(latestArm) { it.armCm })
                }
            }

            // ===== 10) صور التقدم (تصميم محدّث) =====
            item {
                val photos = metrics.filter { !it.photoPath.isNullOrBlank() }.sortedByDescending { it.createdAt }
                SectionTitle(
                    "صور التقدم", subtitle = "وثّق تحوّلك بصرياً — الصور تبقى على جهازك",
                    actionText = "+ إضافة صورة", onAction = { pickPhoto() }
                )
                Spacer(Modifier.height(8.dp))
                if (photos.isEmpty()) {
                    QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(16.dp), onClick = { pickPhoto() }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconBadge(Icons.Rounded.PhotoCamera, extra.protein, extra.protein.copy(alpha = 0.14f), size = 46.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("أضف أول صورة تقدم", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("اختر صورة من معرضك لتوثيق رحلتك ومقارنتها لاحقاً — تُحفظ على جهازك فقط.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = extra.protein)
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(photos, key = { it.id }) { photo ->
                            val dateObj = DateKeys.parse(photo.date)
                            val weightOnDay = metrics.firstOrNull { it.date == photo.date && it.weightKg != null }?.weightKg
                            Box(
                                Modifier.width(150.dp).height(200.dp).clip(RoundedCornerShape(24.dp))
                                    .border(1.dp, extra.cardBorder, RoundedCornerShape(24.dp))
                                    .clickable { photoViewer = photo }
                            ) {
                                AsyncImage(
                                    model = File(photo.photoPath ?: ""), contentDescription = "صورة تقدم",
                                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().background(extra.softSurface)
                                )
                                // تدرّج سفلي لعرض التاريخ والوزن بوضوح
                                Box(
                                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(78.dp)
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC071613))))
                                )
                                Column(
                                    Modifier.align(Alignment.BottomStart).padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        dateObj?.let { ArabicDates.medium(it) } ?: photo.date,
                                        color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold
                                    )
                                    if (weightOnDay != null) {
                                        Surface(shape = RoundedCornerShape(50), color = extra.lime) {
                                            Text(
                                                "${Fmt.double(weightOnDay, 1)} كغ", color = extra.onLime,
                                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (photo.note.isNotBlank()) {
                                        Text(photo.note, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Surface(
                                    shape = CircleShape, color = Color(0xAA0B1F1A),
                                    onClick = { photoToDelete = photo },
                                    modifier = Modifier.align(Alignment.TopEnd).padding(7.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, "حذف الصورة", tint = Color.White, modifier = Modifier.padding(5.dp).size(15.dp))
                                }
                            }
                        }
                        item(key = "add_photo_card") {
                            Surface(
                                shape = RoundedCornerShape(24.dp), color = extra.softSurface,
                                onClick = { pickPhoto() }, modifier = Modifier.width(104.dp).height(200.dp)
                            ) {
                                Column(
                                    Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(extra.protein.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Add, "إضافة صورة", tint = extra.protein, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text("أضف صورة", style = MaterialTheme.typography.labelSmall, color = extra.protein, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // ===== 11) سجل القياسات (تصميم محدّث) =====
            item {
                val sorted = metrics.sortedByDescending { it.createdAt }
                if (sorted.isNotEmpty()) {
                    val shown = if (showAllMetrics) sorted else sorted.take(5)
                    SectionTitle("سجل القياسات", subtitle = "${Fmt.int(sorted.size)} قياساً مسجّلاً")
                    Spacer(Modifier.height(8.dp))
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            shown.forEachIndexed { idx, m ->
                                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                                MetricLogRow(m, onDelete = { vm.deleteBodyMetric(m.id) })
                            }
                            if (sorted.size > 5) {
                                Surface(
                                    shape = RoundedCornerShape(50), color = extra.softSurface,
                                    onClick = { showAllMetrics = !showAllMetrics },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text(
                                        if (showAllMetrics) "طي السجل" else "عرض كل القياسات (${Fmt.int(sorted.size)})",
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ===== 12) الإنجازات =====
            item {
                val g = gamification
                if (g != null) {
                    QiwamCard(
                        Modifier.fillMaxWidth(), onClick = { onNavigate(me.rn0x.qiwam.Routes.ACHIEVEMENTS) },
                        containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                IconBadge(Icons.Rounded.EmojiEvents, extra.gold, extra.gold.copy(alpha = 0.15f), size = 42.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${g.unlockedCount} من ${g.achievements.size} إنجازاً • ${Fmt.int(g.points)} نقطة", style = MaterialTheme.typography.titleSmall)
                                    Text("المستوى ${g.level}: ${g.levelTitle} • سلسلة ${g.streak} يوم — اضغط لعرض الإنجازات والتحديات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = extra.gold)
                            }
                            Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)).background(extra.gold.copy(alpha = 0.18f))) {
                                Box(Modifier.fillMaxWidth(g.levelProgress.coerceAtLeast(0.04f)).height(7.dp).clip(RoundedCornerShape(50)).background(extra.gold))
                            }
                        }
                    }
                }
            }
        }
    }

    // ===== النوافذ الحوارية =====
    if (showActivityDisclosure) {
        Dialog(onDismissRequest = { showActivityDisclosure = false }) {
            QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconBadge(Icons.Rounded.DirectionsWalk, extra.protein, extra.protein.copy(alpha = 0.13f), size = 38.dp, iconSize = 20.dp)
                        Text("قبل تفعيل تتبع الخطوات", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    }
                    Text(
                        "يطلب قِوام صلاحية «النشاط البدني» لعدّ خطواتك تلقائياً في الخلفية عبر حساسات الجهاز، وعرضها داخل التطبيق وفي الإشعار الدائم فقط.\n\n" +
                            "• تُحسب الخطوات والمسافة والسعرات وتُخزَّن على جهازك فقط.\n" +
                            "• لا تُرسل بيانات نشاطك إلى أي خادم ولا تُشارك مع أي طرف ثالث.\n" +
                            "• يمكنك إيقاف التتبع أو سحب الصلاحية في أي وقت، ويبقى تسجيل المشي اليدوي متاحاً دائماً.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("ليس الآن", { showActivityDisclosure = false }, Modifier.weight(1f))
                        PrimaryButton(
                            "متابعة ومنح الصلاحية",
                            { showActivityDisclosure = false; launchActivityPermission() },
                            Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
    if (showGoalDialog) {
        ActivityGoalDialog(
            currentGoal = goal, weightKg = weightKg, heightCm = heightCm,
            onDismiss = { showGoalDialog = false },
            onConfirm = { vm.setStepGoal(it); showGoalDialog = false }
        )
    }
    if (showAddMetric) {
        AddMetricDialog(onDismiss = { showAddMetric = false }) { weight, waist, chest, arm, hip, note ->
            vm.saveBodyMetric(weight, waist, chest, arm, hip, note, null)
            showAddMetric = false
        }
    }
    photoViewer?.let { photo ->
        val dateObj = DateKeys.parse(photo.date)
        val weightOnDay = metrics.firstOrNull { it.date == photo.date && it.weightKg != null }?.weightKg
        Dialog(onDismissRequest = { photoViewer = null }) {
            QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("صورة التقدم", style = MaterialTheme.typography.titleMedium)
                            Text(dateObj?.let { ArabicDates.full(it) } ?: photo.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { photoViewer = null }) { Icon(Icons.Rounded.Close, "إغلاق") }
                    }
                    AsyncImage(
                        model = File(photo.photoPath ?: ""), contentDescription = "صورة تقدم",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(18.dp)).background(extra.softSurface)
                    )
                    val details = buildList {
                        weightOnDay?.let { add("الوزن ${Fmt.double(it, 1)} كغ") }
                        photo.waistCm?.let { add("الخصر ${Fmt.double(it, 0)} سم") }
                        photo.chestCm?.let { add("الصدر ${Fmt.double(it, 0)} سم") }
                        photo.armCm?.let { add("الذراع ${Fmt.double(it, 0)} سم") }
                        photo.hipCm?.let { add("الأرداف ${Fmt.double(it, 0)} سم") }
                    }
                    if (details.isNotEmpty()) {
                        Text(details.joinToString(" • "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    }
                    if (photo.note.isNotBlank()) {
                        Text(photo.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("إغلاق", { photoViewer = null }, Modifier.weight(1f))
                        PrimaryButton(
                            "حذف الصورة", { photoToDelete = photo; photoViewer = null }, Modifier.weight(1f),
                            container = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
    photoToDelete?.let { photo ->
        Dialog(onDismissRequest = { photoToDelete = null }) {
            QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("حذف صورة التقدم؟", style = MaterialTheme.typography.titleMedium)
                    AsyncImage(
                        model = File(photo.photoPath ?: ""), contentDescription = "صورة", contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(18.dp))
                    )
                    Text("لا يمكن التراجع عن الحذف.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("إلغاء", { photoToDelete = null }, Modifier.weight(1f))
                        PrimaryButton(
                            "حذف", { vm.deleteBodyMetric(photo.id); photoToDelete = null }, Modifier.weight(1f),
                            container = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
}

// ==================== صف سجل القياسات ====================
@Composable
private fun MetricLogRow(m: BodyMetric, onDelete: () -> Unit) {
    val extra = QiwamColors.extra
    val dateObj = DateKeys.parse(m.date)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // شارة تاريخ صغيرة
        Column(
            Modifier.width(44.dp).clip(RoundedCornerShape(14.dp)).background(extra.softSurface).padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(dateObj?.dayOfMonth?.toString() ?: "—", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = extra.protein)
            Text(dateObj?.let { ArabicDates.monthName(it.monthValue) } ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            val pills = buildList {
                m.weightKg?.let { add(Triple("الوزن", "${Fmt.double(it, 1)} كغ", extra.protein)) }
                m.waistCm?.let { add(Triple("الخصر", "${Fmt.double(it, 0)} سم", extra.water)) }
                m.chestCm?.let { add(Triple("الصدر", "${Fmt.double(it, 0)} سم", extra.calorie)) }
                m.armCm?.let { add(Triple("الذراع", "${Fmt.double(it, 0)} سم", extra.fat)) }
                m.hipCm?.let { add(Triple("الأرداف", "${Fmt.double(it, 0)} سم", extra.carbs)) }
                if (!m.photoPath.isNullOrBlank()) add(Triple("صورة", "", extra.success))
            }
            if (pills.isEmpty()) {
                Text("قياس", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pills.forEach { (label, value, color) ->
                        Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.11f)) {
                            Text(
                                if (value.isBlank()) "صورة مرفقة" else "$label $value",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold, maxLines = 1
                            )
                        }
                    }
                }
            }
            if (m.note.isNotBlank()) {
                Text(m.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Close, "حذف القياس", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
        }
    }
}

// ==================== نافذة إضافة قياس ====================
@Composable
private fun AddMetricDialog(onDismiss: () -> Unit, onSave: (Double?, Double?, Double?, Double?, Double?, String) -> Unit) {
    var weight by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    var chest by remember { mutableStateOf("") }
    var arm by remember { mutableStateOf("") }
    var hip by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val hasAny = listOf(weight, waist, chest, arm, hip).any { it.toDoubleOrNull() != null && (it.toDoubleOrNull() ?: 0.0) > 0 }
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("إضافة قياس جديد", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                }
                Text("أدخل القياسات المتاحة فقط. تحديث الوزن يعيد حساب خطتك تلقائياً.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                QiwamTextField(weight, { weight = filterDecimal(it, 5) }, "الوزن", Modifier.fillMaxWidth(), KeyboardType.Decimal, suffix = "كغ")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QiwamTextField(waist, { waist = filterDecimal(it, 5) }, "الخصر", Modifier.weight(1f), KeyboardType.Decimal, suffix = "سم")
                    QiwamTextField(chest, { chest = filterDecimal(it, 5) }, "الصدر", Modifier.weight(1f), KeyboardType.Decimal, suffix = "سم")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QiwamTextField(arm, { arm = filterDecimal(it, 5) }, "الذراع", Modifier.weight(1f), KeyboardType.Decimal, suffix = "سم")
                    QiwamTextField(hip, { hip = filterDecimal(it, 5) }, "الأرداف", Modifier.weight(1f), KeyboardType.Decimal, suffix = "سم")
                }
                QiwamTextField(note, { note = it.take(120) }, "ملاحظة (اختياري)", Modifier.fillMaxWidth())
                PrimaryButton(
                    "احفظ القياس",
                    {
                        onSave(
                            weight.toDoubleOrNull()?.takeIf { it > 0 }, waist.toDoubleOrNull()?.takeIf { it > 0 },
                            chest.toDoubleOrNull()?.takeIf { it > 0 }, arm.toDoubleOrNull()?.takeIf { it > 0 },
                            hip.toDoubleOrNull()?.takeIf { it > 0 }, note
                        )
                    },
                    Modifier.fillMaxWidth(), enabled = hasAny, icon = Icons.Rounded.Add
                )
            }
        }
    }
}

private fun openAppSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

private fun isStepServiceRunning(context: Context): Boolean = runCatching {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    @Suppress("DEPRECATION")
    am.getRunningServices(80).any { it.service.className == StepCounterService::class.java.name }
}.getOrDefault(false)
