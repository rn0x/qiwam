package me.rn0x.qiwam.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dining
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.ai.DownloadStatus
import me.rn0x.qiwam.ai.ModelFileState
import me.rn0x.qiwam.ai.SpeechModelStatus
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.data.preferences.ReminderSettings
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.services.ReminderScheduler
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.components.SwitchRow
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.time.LocalDate

private fun permissionGranted(context: android.content.Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

/**
 * صفحة الإعدادات (المرحلة 47) — أقسام واضحة بعناوين وألوان، تخصيص أوسع،
 * معالجة شاملة للأخطاء والصلاحيات، وربط مباشر بمركز النماذج بدل تكرار ملفاتها هنا.
 */
@Composable
fun SettingsScreen(
    vm: QiwamViewModel,
    onBack: () -> Unit,
    autoOpenEdit: Boolean = false,
    onOpenModels: (() -> Unit)? = null,
    onOpenAbout: (() -> Unit)? = null,
    onOpenPrivacy: (() -> Unit)? = null,
    onOpenLicenses: (() -> Unit)? = null
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val setup by vm.setupState.collectAsStateWithLifecycle()
    val files by vm.modelFileStates.collectAsStateWithLifecycle()
    val speech by vm.speechModelState.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val stepGoal by vm.stepGoal.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extra = QiwamColors.extra
    val reminders = settings.reminders
    val p = profile

    var showEditProfile by remember { mutableStateOf(autoOpenEdit) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var notificationsAllowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var activityAllowed by remember { mutableStateOf(Build.VERSION.SDK_INT < 29 || permissionGranted(context, Manifest.permission.ACTIVITY_RECOGNITION)) }
    var cameraAllowed by remember { mutableStateOf(permissionGranted(context, Manifest.permission.CAMERA)) }

    LifecycleResumeEffect(Unit) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        activityAllowed = Build.VERSION.SDK_INT < 29 || permissionGranted(context, Manifest.permission.ACTIVITY_RECOGNITION)
        cameraAllowed = permissionGranted(context, Manifest.permission.CAMERA)
        onPauseOrDispose { }
    }

    val notificationPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        vm.showMessage(if (granted) "تم منح صلاحية الإشعارات" else "تم رفض صلاحية الإشعارات — يمكنك تفعيلها من إعدادات التطبيق")
    }
    val activityPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        activityAllowed = granted
        vm.showMessage(if (granted) "تم منح صلاحية النشاط البدني" else "تم رفض صلاحية النشاط — يمكنك تسجيل المشي يدوياً")
    }
    val cameraPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraAllowed = granted
        vm.showMessage(if (granted) "تم منح صلاحية الكاميرا" else "تم رفض صلاحية الكاميرا — يمكنك إدخال الباركود يدوياً")
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                vm.exportBackup().onSuccess { json ->
                    runCatching {
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openOutputStream(uri)?.use { out -> out.write(json.toByteArray(Charsets.UTF_8)) }
                                ?: error("تعذّر فتح الملف")
                        }
                    }.onSuccess { vm.showMessage("تم حفظ النسخة الاحتياطية بنجاح") }
                        .onFailure { vm.showMessage("تعذّر كتابة الملف: ${it.message}") }
                }.onFailure { vm.showMessage("تعذّر التصدير: ${it.message ?: "خطأ غير معروف"}") }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }
                }.getOrNull()
                when {
                    text.isNullOrBlank() -> vm.showMessage("تعذّر قراءة ملف النسخة الاحتياطية — الملف فارغ أو غير قابل للوصول")
                    !text.trimStart().startsWith("{") -> vm.showMessage("الملف المختار ليس نسخة احتياطية صالحة لقِوام")
                    else -> pendingRestoreJson = text
                }
            }
        }
    }

    fun openAppSettings() {
        val ok = runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.isSuccess
        if (!ok) vm.showMessage("تعذّر فتح إعدادات التطبيق — افتحها يدوياً من إعدادات النظام")
    }

    fun pickTime(initialMinutes: Int, onPicked: (Int) -> Unit) {
        runCatching {
            TimePickerDialog(context, { _, hour, minute -> onPicked(hour * 60 + minute) }, initialMinutes / 60, initialMinutes % 60, true).show()
        }.onFailure { vm.showMessage("تعذّر فتح منتقي الوقت") }
    }

    // ===== ملخص حالة النماذج (بدون تكرار الملفات — التفاصيل في مركز النماذج) =====
    val gemmaFiles = files.filter { it.spec.model == me.rn0x.qiwam.ai.AnalysisModel.GEMMA4 }
    val gemmaReady = gemmaFiles.isNotEmpty() && gemmaFiles.all { it.status == DownloadStatus.COMPLETED }
    val gemmaPercent = if (gemmaFiles.isEmpty()) 0 else {
        val total = gemmaFiles.sumOf { it.spec.sizeBytes }.coerceAtLeast(1L)
        val done = gemmaFiles.sumOf { if (it.status == DownloadStatus.COMPLETED) it.spec.sizeBytes else it.downloadedBytes.coerceIn(0L, it.spec.sizeBytes) }
        ((done * 100) / total).toInt().coerceIn(0, 100)
    }
    val gemmaDownloading = gemmaFiles.any { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.VERIFYING || it.status == DownloadStatus.QUEUED }
    val gemmaFailed = gemmaFiles.any { it.status == DownloadStatus.FAILED }
    val gemmaWaiting = setup.waitingForWifi || gemmaFiles.any { it.status == DownloadStatus.WAITING_WIFI }
    val segFile = files.firstOrNull { it.spec.kind == "segmentation" }
    val segReady = segFile?.status == DownloadStatus.COMPLETED

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(title = "الإعدادات", subtitle = "تحكّم كامل في تجربتك وبياناتك", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ===== الملف الشخصي =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.Person, "الملف الشخصي", "بياناتك التي تُبنى عليها الخطة والحسابات", extra.protein)
                    if (p != null) {
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                                .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
                                            .border(1.5.dp, Color.White.copy(alpha = 0.38f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            p.name.trim().firstOrNull()?.toString() ?: "ق",
                                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
                                            color = extra.lime
                                        )
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            p.name.ifBlank { "صديق قِوام" },
                                            color = Color.White, style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold, maxLines = 1
                                        )
                                        Text(
                                            "${p.gender.label} • ${p.age} سنة • ${p.heightCm.toInt()} سم",
                                            color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f), onClick = { showEditProfile = true }) {
                                        Icon(
                                            Icons.Rounded.Edit, contentDescription = "تعديل الملف الشخصي",
                                            tint = Color.White, modifier = Modifier.padding(10.dp).size(19.dp)
                                        )
                                    }
                                }

                                // شريط أرقام زجاجي
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.12f)).padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProfileHeroStat(
                                        "${Fmt.double(p.weightKg, 1)} كغ", "الوزن الحالي",
                                        extra.lime, Modifier.weight(1f)
                                    )
                                    Box(Modifier.size(width = 1.dp, height = 30.dp).background(Color.White.copy(alpha = 0.22f)))
                                    ProfileHeroStat(
                                        "${Fmt.double(p.targetWeightKg, 1)} كغ", "الوزن المستهدف",
                                        extra.lime, Modifier.weight(1f)
                                    )
                                    Box(Modifier.size(width = 1.dp, height = 30.dp).background(Color.White.copy(alpha = 0.22f)))
                                    ProfileHeroStat(
                                        p.goal.label, "الهدف",
                                        extra.lime, Modifier.weight(1f)
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (p.goal != Goal.MAINTAIN) ProfileGlassChip("وتيرة ${p.pace.label}")
                                    ProfileGlassChip("نشاط ${p.activityLevel.label}")
                                    ProfileGlassChip("${p.mealsPerDay} وجبات يومياً")
                                    ProfileGlassChip(p.workoutPlace.label)
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp), color = extra.lime,
                                    onClick = { showEditProfile = true }
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 11.dp),
                                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Edit, null, tint = extra.onLime, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "تعديل الملف الشخصي", style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold, color = extra.onLime
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), containerColor = extra.softSurface, border = false) {
                            Text(
                                "لم يُنشأ ملف شخصي بعد — أكمل بياناتك من شاشة البداية لتظهر خطتك.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ===== المظهر والتخصيص =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.Palette, "المظهر والتخصيص", "الوضع اللوني وشاشة البداية", extra.fat)
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    ThemeTile(mode, settings.themeMode == mode, { vm.setTheme(mode) }, Modifier.weight(1f))
                                }
                            }
                            Text(
                                "تلقائي يتبع إعداد النظام • نهاري باللوحة العاجية الزمردية • ليلي باللوحة الليلية العميقة.",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                            )
                            HorizontalDivider(color = extra.cardBorder)
                            SwitchRow(
                                title = "شاشة البداية عند التشغيل",
                                subtitle = "عرض شعار قِوام لوهلة قصيرة عند فتح التطبيق",
                                checked = settings.showSplash,
                                onCheckedChange = { vm.setShowSplash(it) },
                                icon = Icons.Rounded.DarkMode,
                                iconTint = extra.fat
                            )
                        }
                    }
                }
            }

            // ===== الأهداف اليومية =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.Flag, "الأهداف اليومية", "عدّل هدفك بسرعة حسب يومك", extra.success)
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("هدف الخطوات اليومي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("يُحسب الحرّق والمسافة والمتبقي تلقائياً وفق وزنك وطولك.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${Fmt.int(stepGoal)} خطوة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(5000, 8000, 10000, 12000, 15000).forEach { goal ->
                                    PillChip(Fmt.int(goal), stepGoal == goal, { vm.setStepGoal(goal) })
                                }
                            }
                            Text("يمكنك أيضاً تعديله بحرّية (1,000 – 50,000) من صفحة «تقدّمي» ومتابعة تحليلاتك اليومية.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // ===== النماذج المحلية (قسم مستقل باختصار — التفاصيل في المركز) =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.Memory, "النماذج المحلية", "حالة نماذج الذكاء على جهازك", MaterialTheme.colorScheme.primary)
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            ModelStatusLine(
                                icon = Icons.Rounded.Psychology, color = extra.protein,
                                title = "Gemma 4 E2B — فهم صور الطعام والنصوص",
                                status = when {
                                    gemmaReady -> "جاهز"
                                    gemmaFailed -> "يحتاج إعادة محاولة"
                                    gemmaDownloading -> "قيد التنزيل $gemmaPercent%"
                                    gemmaWaiting -> "بانتظار Wi-Fi"
                                    gemmaFiles.any { it.status == DownloadStatus.PAUSED } -> "متوقف مؤقتاً"
                                    !setup.advice.supported -> "غير مدعوم على الجهاز"
                                    else -> "غير منزَّل"
                                },
                                ok = gemmaReady,
                                warn = !gemmaReady && (gemmaFailed || gemmaWaiting || !setup.advice.supported)
                            )
                            HorizontalDivider(color = extra.cardBorder)
                            ModelStatusLine(
                                icon = Icons.Rounded.AutoStories, color = extra.water,
                                title = "FoodSeg103 — تقسيم مناطق الطعام",
                                status = if (segReady) "مدمج وجاهز" else "يُجهَّز تلقائياً",
                                ok = segReady, warn = false
                            )
                            HorizontalDivider(color = extra.cardBorder)
                            ModelStatusLine(
                                icon = Icons.Rounded.Notifications, color = extra.fat,
                                title = "Whisper Small — تحويل الصوت إلى نص",
                                status = when {
                                    speech.ready -> "جاهز"
                                    speech.status == SpeechModelStatus.DOWNLOADING -> "قيد التنزيل ${speech.percent}%"
                                    speech.status == SpeechModelStatus.ERROR -> "تعذّر التنزيل"
                                    else -> "غير منزَّل (اختياري)"
                                },
                                ok = speech.ready,
                                warn = speech.status == SpeechModelStatus.ERROR
                            )
                            Text(
                                if (setup.allDone) "نماذج التحليل جاهزة للعمل دون إنترنت. إعدادات التنزيل وWi-Fi فقط داخل المركز."
                                else "أكمل تنزيل النماذج من المركز ليعمل تحليل الصور دون إنترنت.",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (onOpenModels != null) {
                                PrimaryButton("إدارة مركز النماذج المحلية", onOpenModels, Modifier.fillMaxWidth(), icon = Icons.Rounded.Memory)
                            } else {
                                SecondaryButton("تحديث حالة النماذج", { vm.refreshSetup(); vm.refreshSpeechModel() }, Modifier.fillMaxWidth(), icon = Icons.Rounded.CloudDownload)
                            }
                        }
                    }
                }
            }

            // ===== التذكيرات والإشعارات =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.NotificationsActive, "التذكيرات والإشعارات", "تذكيرات محلية لطيفة طوال اليوم", extra.calorie)
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            if (!notificationsAllowed) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    InfoBanner(
                                        "صلاحية الإشعارات غير مفعّلة؛ لن تظهر التذكيرات حتى تسمح بها.",
                                        icon = Icons.Rounded.ErrorOutline,
                                        container = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    SecondaryButton("السماح بالإشعارات", {
                                        if (Build.VERSION.SDK_INT >= 33) notificationPerm.launch(Manifest.permission.POST_NOTIFICATIONS) else openAppSettings()
                                    }, Modifier.fillMaxWidth(), icon = Icons.Rounded.NotificationsActive)
                                }
                            }

                            // المفتاح الرئيسي
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (reminders.masterEnabled) extra.calorie.copy(alpha = 0.09f) else extra.softSurfaceAlt,
                                border = BorderStroke(1.dp, if (reminders.masterEnabled) extra.calorie.copy(alpha = 0.28f) else extra.cardBorder)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    IconBadge(Icons.Rounded.NotificationsActive, extra.calorie, extra.calorie.copy(alpha = 0.15f), size = 38.dp, iconSize = 20.dp)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("تشغيل كل التذكيرات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (reminders.masterEnabled) "مفعّلة — اضبط الأنواع والأوقات بالأسفل"
                                            else "متوقفة — فعّلها لبدء التذكيرات المحلية",
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = reminders.masterEnabled,
                                        onCheckedChange = { enabled -> vm.updateReminders { it.copy(masterEnabled = enabled) } },
                                        colors = SwitchDefaults.colors(checkedTrackColor = extra.calorie, checkedThumbColor = Color.White, uncheckedThumbColor = MaterialTheme.colorScheme.outline)
                                    )
                                }
                            }

                            if (reminders.masterEnabled) {
                                // شرب الماء: من — إلى — كل
                                ReminderCard(
                                    icon = Icons.Rounded.WaterDrop, color = extra.water,
                                    title = "شرب الماء", subtitle = ReminderScheduler.describeNextWater(reminders),
                                    enabled = reminders.waterEnabled, onEnabled = { on -> vm.updateReminders { it.copy(waterEnabled = on) } }
                                ) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TimeField("من", reminders.waterStartMin, extra.water, Modifier.weight(1f)) {
                                            pickTime(reminders.waterStartMin) { picked -> vm.updateReminders { it.copy(waterStartMin = picked.coerceAtMost(reminders.waterEndMin - 60)) } }
                                        }
                                        Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
                                        TimeField("إلى", reminders.waterEndMin, extra.water, Modifier.weight(1f)) {
                                            pickTime(reminders.waterEndMin) { picked -> vm.updateReminders { it.copy(waterEndMin = picked.coerceAtLeast(reminders.waterStartMin + 60)) } }
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        listOf(1, 2, 3).forEach { h ->
                                            val selected = reminders.waterIntervalHours == h
                                            val label = when (h) {
                                                1 -> "كل ساعة"
                                                2 -> "كل ساعتين"
                                                else -> "كل 3 ساعات"
                                            }
                                            Surface(
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (selected) extra.water else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, if (selected) extra.water else extra.cardBorder),
                                                onClick = { vm.updateReminders { it.copy(waterIntervalHours = h) } }
                                            ) {
                                                Text(
                                                    label,
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center, maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    val span = (reminders.waterEndMin - reminders.waterStartMin).coerceAtLeast(0)
                                    val dailyCount = (span / (reminders.waterIntervalHours.coerceAtLeast(1) * 60)) + 1
                                    Text(
                                        "نحو ${Fmt.int(dailyCount)} تذكيرات يومياً بين ${Fmt.timeFromMinutes(reminders.waterStartMin)} و${Fmt.timeFromMinutes(reminders.waterEndMin)}",
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // وجبات اليوم
                                ReminderCard(
                                    icon = Icons.Rounded.Notifications, color = extra.protein,
                                    title = "وجبات اليوم", subtitle = "تذكير بالفطور والغداء والعشاء",
                                    enabled = reminders.mealsEnabled, onEnabled = { on -> vm.updateReminders { it.copy(mealsEnabled = on) } }
                                ) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TimeField("الفطور", reminders.breakfastMin, extra.protein, Modifier.weight(1f)) {
                                            pickTime(reminders.breakfastMin) { picked -> vm.updateReminders { it.copy(breakfastMin = picked) } }
                                        }
                                        TimeField("الغداء", reminders.lunchMin, extra.protein, Modifier.weight(1f)) {
                                            pickTime(reminders.lunchMin) { picked -> vm.updateReminders { it.copy(lunchMin = picked) } }
                                        }
                                        TimeField("العشاء", reminders.dinnerMin, extra.protein, Modifier.weight(1f)) {
                                            pickTime(reminders.dinnerMin) { picked -> vm.updateReminders { it.copy(dinnerMin = picked) } }
                                        }
                                    }
                                }

                                // الحركة وتجنّب الخمول
                                ReminderCard(
                                    icon = Icons.Rounded.DirectionsWalk, color = extra.water,
                                    title = "الحركة وتجنّب الخمول", subtitle = "تذكير للوقوف والمشي لدقيقتين",
                                    enabled = reminders.movementEnabled, onEnabled = { on -> vm.updateReminders { it.copy(movementEnabled = on) } }
                                ) {
                                    SingleTimeRow("وقت التذكير اليومي", reminders.movementMin, extra.water) {
                                        pickTime(reminders.movementMin) { picked -> vm.updateReminders { it.copy(movementMin = picked) } }
                                    }
                                }

                                // تذكير التمرين
                                ReminderCard(
                                    icon = Icons.Rounded.FitnessCenter, color = extra.protein,
                                    title = "تذكير التمرين", subtitle = "حفّز نفسك على جلسة اليوم",
                                    enabled = reminders.workoutEnabled, onEnabled = { on -> vm.updateReminders { it.copy(workoutEnabled = on) } }
                                ) {
                                    SingleTimeRow("وقت تذكير الجلسة", reminders.workoutMin, extra.protein) {
                                        pickTime(reminders.workoutMin) { picked -> vm.updateReminders { it.copy(workoutMin = picked) } }
                                    }
                                }

                                // تذكير النوم
                                ReminderCard(
                                    icon = Icons.Rounded.DarkMode, color = extra.fat,
                                    title = "تذكير النوم", subtitle = "استعد للنوم مبكراً",
                                    enabled = reminders.sleepEnabled, onEnabled = { on -> vm.updateReminders { it.copy(sleepEnabled = on) } }
                                ) {
                                    SingleTimeRow("وقت الاستعداد للنوم", reminders.sleepMin, extra.fat) {
                                        pickTime(reminders.sleepMin) { picked -> vm.updateReminders { it.copy(sleepMin = picked) } }
                                    }
                                }

                                // تقييم الالتزام اليومي
                                ReminderCard(
                                    icon = Icons.Rounded.CheckCircle, color = extra.gold,
                                    title = "تقييم الالتزام اليومي", subtitle = "سجّل وجباتك وماءك وخطواتك قبل نهاية اليوم",
                                    enabled = reminders.adherenceEnabled, onEnabled = { on -> vm.updateReminders { it.copy(adherenceEnabled = on) } }
                                ) {
                                    SingleTimeRow("وقت التقييم", reminders.adherenceMin, extra.gold) {
                                        pickTime(reminders.adherenceMin) { picked -> vm.updateReminders { it.copy(adherenceMin = picked) } }
                                    }
                                }
                            } else {
                                Text(
                                    "التذكيرات متوقفة حالياً — فعّل المفتاح الرئيسي لضبط الماء والوجبات والحركة والتمرين والنوم.",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp
                                )
                            }

                            SecondaryButton("إرسال إشعار تجريبي (بعد 3 ثوانٍ)", {
                                if (Build.VERSION.SDK_INT >= 33 && !permissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)) {
                                    notificationPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else vm.sendTestReminder()
                            }, Modifier.fillMaxWidth(), icon = Icons.Rounded.NotificationsActive)
                            Text(
                                "تُجدول التذكيرات محلياً عبر AlarmManager وتُعاد جدولتها بعد إعادة تشغيل الجهاز. قد يتأخر التذكير دقيقة أو دقيقتين في وضع توفير الطاقة.",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                            )
                        }
                    }
                }
            }

            // ===== الصلاحيات والخصوصية =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.Shield, "الصلاحيات والخصوصية", "صلاحيات اختيارية وبدائلها متاحة دائماً", extra.water)
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PermissionRow(Icons.Rounded.Notifications, "الإشعارات", "للتذكير بالماء والوجبات والحركة والتمارين والنوم", notificationsAllowed, "طلب الصلاحية", {
                                if (Build.VERSION.SDK_INT >= 33) notificationPerm.launch(Manifest.permission.POST_NOTIFICATIONS) else openAppSettings()
                            }, extra.calorie)
                            HorizontalDivider(color = extra.cardBorder)
                            PermissionRow(Icons.Rounded.DirectionsWalk, "النشاط البدني", "لعدّ الخطوات في الخلفية عبر حساس الجهاز", activityAllowed, "طلب الصلاحية", {
                                if (Build.VERSION.SDK_INT >= 29) activityPerm.launch(Manifest.permission.ACTIVITY_RECOGNITION) else vm.showMessage("هذه الصلاحية غير مطلوبة في إصدار أندرويد الحالي")
                            }, extra.water)
                            HorizontalDivider(color = extra.cardBorder)
                            PermissionRow(Icons.Rounded.CameraAlt, "الكاميرا", "لمسح الباركود وتصوير الوجبات (رفضها لا يعطّل الإدخال اليدوي)", cameraAllowed, "طلب الصلاحية", {
                                cameraPerm.launch(Manifest.permission.CAMERA)
                            }, extra.protein)
                            SecondaryButton("فتح إعدادات صلاحيات التطبيق", { openAppSettings() }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Settings)
                            onOpenPrivacy?.let { open ->
                                SecondaryButton("قراءة سياسة الخصوصية", open, Modifier.fillMaxWidth(), icon = Icons.Rounded.Shield)
                            }
                            Text(
                                "لا يطلب قِوام صلاحية الموقع أو جهات الاتصال أو التخزين. اختيار الصور يتم عبر منتقي الصور الرسمي في أندرويد دون صلاحيات إضافية.",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                            )
                        }
                    }
                }
            }

            // ===== النسخ الاحتياطي والاسترجاع =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.Backup, "النسخ الاحتياطي والاسترجاع", "نسخة واحدة تشمل كل بياناتك", extra.protein)
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "نسخة واحدة بصيغة JSON تشمل ملفك الشخصي، الوجبات والماء، النشاط والخطوات، قياسات الجسم، سجل التمارين، الخطط، المنتجات المخصصة، المحادثة، الإعدادات، والصور الداخلية.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PrimaryButton("تصدير نسخة", {
                                    val name = "qiwam_backup_${LocalDate.now()}.json"
                                    val ok = runCatching { exportLauncher.launch(name) }.isSuccess
                                    if (!ok) vm.showMessage("تعذّر فتح منتقي الملفات — حاول مرة أخرى")
                                }, Modifier.weight(1f), icon = Icons.Rounded.CloudUpload)
                                SecondaryButton("استرجاع", {
                                    val ok = runCatching { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }.isSuccess
                                    if (!ok) vm.showMessage("تعذّر فتح منتقي الملفات — حاول مرة أخرى")
                                }, Modifier.weight(1f), icon = Icons.Rounded.CloudDownload)
                            }
                            InfoBanner(
                                "الاسترجاع يستبدل كل البيانات الحالية بمحتوى النسخة، ولا يمكن التراجع. احتفظ بنسخة احتياطية دورية في مكان آمن.",
                                icon = Icons.Rounded.ErrorOutline,
                                container = extra.warning.copy(alpha = 0.12f),
                                contentColor = extra.warning
                            )
                        }
                    }
                }
            }

            // ===== عن التطبيق والمصادر =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.Info, "عن التطبيق والمصادر", "تعرّف على قِوام وسياساته", extra.gold)
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                        Column {
                            onOpenAbout?.let { open ->
                                SettingsLinkRow(Icons.Rounded.Info, extra.protein, "عن قِوام", "المزايا والهوية والمبادئ والأرقام", open)
                                HorizontalDivider(color = extra.cardBorder, modifier = Modifier.padding(start = 54.dp))
                            }
                            onOpenPrivacy?.let { open ->
                                SettingsLinkRow(Icons.Rounded.Shield, extra.water, "سياسة الخصوصية", "كيف نحافظ على بياناتك وصلاحياتك", open)
                                HorizontalDivider(color = extra.cardBorder, modifier = Modifier.padding(start = 54.dp))
                            }
                            onOpenLicenses?.let { open ->
                                SettingsLinkRow(Icons.Rounded.AutoStories, extra.gold, "التراخيص والمصادر", "النماذج والبيانات والمكتبات المستخدمة", open)
                            }
                            if (onOpenAbout == null && onOpenPrivacy == null && onOpenLicenses == null) {
                                Text("قِوام — الإصدار ${me.rn0x.qiwam.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
                            }
                        }
                    }
                }
            }

            // ===== إعادة ضبط البيانات =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHeader(Icons.Rounded.DeleteForever, "إعادة ضبط البيانات", "منطقة الحذر — لا يمكن التراجع", MaterialTheme.colorScheme.error)
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "حذف جميع بياناتك الشخصية والصور والإعدادات من هذا الجهاز والعودة لشاشة البداية. حذف النماذج المنزَّلة يحتاج أيضاً حذف بيانات التطبيق من إعدادات النظام إن رغبت.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp
                            )
                            SecondaryButton("حذف كل بياناتي", { showResetConfirm = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.DeleteForever, contentColor = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            item {
                Column(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("قِوام ${me.rn0x.qiwam.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("يعمل محلياً دون إنترنت • خصوصية كاملة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }

    if (showEditProfile && p != null) {
        ProfileEditDialog(profile = p, onDismiss = { showEditProfile = false }) { updated ->
            vm.updateProfile(updated)
            showEditProfile = false
        }
    }
    pendingRestoreJson?.let { json ->
        Dialog(onDismissRequest = { pendingRestoreJson = null }) {
            QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("استرجاع النسخة الاحتياطية؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "سيتم استبدال جميع البيانات والإعدادات والصور الحالية بمحتوى الملف المختار (${Fmt.int(json.length / 1024)} كيلوبايت). هل تريد المتابعة؟",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("إلغاء", { pendingRestoreJson = null }, Modifier.weight(1f))
                        PrimaryButton("استرجاع الآن", { vm.restoreBackup(json); pendingRestoreJson = null }, Modifier.weight(1f), icon = Icons.Rounded.Restore)
                    }
                }
            }
        }
    }
    if (showResetConfirm) {
        Dialog(onDismissRequest = { showResetConfirm = false }) {
            QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("حذف كل البيانات نهائياً؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "سيتم حذف ملفك الشخصي ووجباتك وقياساتك وصورك وتمارينك وإعداداتك، والعودة لشاشة الترحيب. لا يمكن التراجع.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("إلغاء", { showResetConfirm = false }, Modifier.weight(1f))
                        PrimaryButton(
                            "حذف الكل", { vm.resetAllData(); showResetConfirm = false }, Modifier.weight(1f),
                            container = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
}

// ================= عناصر الإعدادات =================

@Composable
private fun SettingsHeader(icon: ImageVector, title: String, subtitle: String, color: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBadge(icon, color, color.copy(alpha = 0.13f), size = 32.dp, iconSize = 17.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProfileHeroStat(value: String, label: String, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            value, color = Color.White, style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 18.sp
        )
        Text(label, color = accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ProfileGlassChip(text: String) {
    Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.13f)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun InfoChip(text: String) {
    Surface(shape = RoundedCornerShape(50), color = QiwamColors.extra.softSurfaceAlt) {
        Text(text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ThemeTile(mode: ThemeMode, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val extra = QiwamColors.extra
    val previewBg = when (mode) {
        ThemeMode.LIGHT -> Color(0xFFF4F7F2)
        ThemeMode.DARK -> Color(0xFF071613)
        ThemeMode.SYSTEM -> null
    }
    val swatchPrimary = if (mode == ThemeMode.DARK) Color(0xFF56DDB8) else Color(0xFF0E8F72)
    val swatchInk = if (mode == ThemeMode.DARK) Color(0xFFE4F3ED) else Color(0xFF0B1F1A)
    val swatchLime = if (mode == ThemeMode.DARK) Color(0xFFC8F26A) else Color(0xFFC7F36B)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) primary.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) primary else extra.cardBorder),
        onClick = onClick
    ) {
        Column(
            Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(12.dp))
                    .background(
                        if (previewBg != null) Brush.linearGradient(listOf(previewBg, previewBg))
                        else Brush.horizontalGradient(listOf(Color(0xFFF4F7F2), Color(0xFF071613)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(width = 22.dp, height = 8.dp).clip(RoundedCornerShape(50)).background(swatchPrimary))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(swatchLime))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(swatchInk.copy(alpha = 0.72f)))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = primary, modifier = Modifier.size(14.dp))
                Text(
                    mode.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ModelStatusLine(icon: ImageVector, color: Color, title: String, status: String, ok: Boolean, warn: Boolean) {
    val extra = QiwamColors.extra
    val statusColor = when {
        ok -> extra.success
        warn -> extra.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBadge(icon, color, color.copy(alpha = 0.13f), size = 34.dp, iconSize = 18.dp)
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2)
        Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.12f)) {
            Text(status, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsLinkRow(icon: ImageVector, color: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon, color, color.copy(alpha = 0.13f), size = 40.dp, iconSize = 21.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
        }
        Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ReminderCard(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onEnabled: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    val extra = QiwamColors.extra
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (enabled) extra.softSurfaceAlt else MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, if (enabled) color.copy(alpha = 0.26f) else extra.cardBorder)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(
                    icon,
                    if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant,
                    (if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.13f),
                    size = 36.dp, iconSize = 19.dp
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp)
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = color, checkedThumbColor = Color.White, uncheckedThumbColor = MaterialTheme.colorScheme.outline)
                )
            }
            AnimatedVisibility(
                visible = enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun TimeField(label: String, minutes: Int, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, QiwamColors.extra.cardBorder),
        onClick = onClick
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(Fmt.timeFromMinutes(minutes), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun SingleTimeRow(label: String, minutes: Int, color: Color, onPick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        TimeField("الوقت", minutes, color, Modifier.width(140.dp), onPick)
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, subtitle: String, granted: Boolean, actionLabel: String, onAction: () -> Unit, color: Color) {
    val extra = QiwamColors.extra
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(icon, color, color.copy(alpha = 0.13f), size = 38.dp, iconSize = 20.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
            }
            Surface(shape = RoundedCornerShape(50), color = if (granted) extra.success.copy(alpha = 0.14f) else extra.calorie.copy(alpha = 0.14f)) {
                Text(if (granted) "ممنوحة" else "غير ممنوحة", modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = if (granted) extra.success else extra.calorie, fontWeight = FontWeight.Bold)
            }
        }
        if (!granted) {
            SecondaryButton(actionLabel, onAction, Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditDialog(profile: UserProfile, onDismiss: () -> Unit, onSave: (UserProfile) -> Unit) {
    var name by remember { mutableStateOf(profile.name) }
    var gender by remember { mutableStateOf(profile.gender) }
    var age by remember { mutableStateOf(profile.age.toString()) }
    var height by remember { mutableStateOf(profile.heightCm.toInt().toString()) }
    var weight by remember { mutableStateOf(profile.weightKg.toString()) }
    var target by remember { mutableStateOf(profile.targetWeightKg.toString()) }
    var goal by remember { mutableStateOf(profile.goal) }
    var pace by remember { mutableStateOf(profile.pace) }
    var activity by remember { mutableStateOf(profile.activityLevel) }
    var meals by remember { mutableStateOf(profile.mealsPerDay) }
    var place by remember { mutableStateOf(profile.workoutPlace) }
    var error by remember { mutableStateOf<String?>(null) }
    val extra = QiwamColors.extra
    val primary = MaterialTheme.colorScheme.primary

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.96f).heightIn(max = 720.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, extra.cardBorder, RoundedCornerShape(28.dp))
        ) {
            // رأس متدرّج بهوية قِوام
            Box(
                Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Person, null, tint = extra.lime, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("تعديل الملف الشخصي", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text("حدّث بياناتك لتبقى خطتك وحساباتك دقيقة", color = Color.White.copy(alpha = 0.84f), style = MaterialTheme.typography.labelSmall)
                    }
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f), onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White, modifier = Modifier.padding(8.dp).size(18.dp))
                    }
                }
            }

            // جسم قابل للتمرير
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileFormLabel(Icons.Rounded.Person, "البيانات الأساسية", extra.protein)
                QiwamTextField(name, { name = it.take(40) }, "الاسم أو اللقب", Modifier.fillMaxWidth(), leadingIcon = Icons.Rounded.Person)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QiwamTextField(age, { age = it.filter(Char::isDigit).take(2) }, "العمر", Modifier.weight(1f), KeyboardType.Number, suffix = "سنة", leadingIcon = Icons.Rounded.CalendarMonth)
                    QiwamTextField(height, { height = filterDecimal(it, 5) }, "الطول", Modifier.weight(1f), KeyboardType.Decimal, suffix = "سم", leadingIcon = Icons.Rounded.Straighten)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QiwamTextField(weight, { weight = filterDecimal(it, 5) }, "الوزن الحالي", Modifier.weight(1f), KeyboardType.Decimal, suffix = "كغ", leadingIcon = Icons.Rounded.MonitorWeight)
                    QiwamTextField(target, { target = filterDecimal(it, 5) }, "الوزن المستهدف", Modifier.weight(1f), KeyboardType.Decimal, suffix = "كغ", leadingIcon = Icons.Rounded.MonitorWeight)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gender.entries.forEach { g ->
                        SelectChip(g.label, gender == g, { gender = g }, Modifier.weight(1f))
                    }
                }

                HorizontalDivider(color = extra.cardBorder, modifier = Modifier.padding(vertical = 2.dp))
                ProfileFormLabel(Icons.Rounded.Flag, "هدفك", extra.water)
                Goal.entries.forEach { g ->
                    SelectableGoalRow(
                        title = g.label, subtitle = g.description,
                        icon = when (g) {
                            Goal.LOSE -> Icons.Rounded.Insights
                            Goal.MAINTAIN -> Icons.Rounded.Flag
                            Goal.GAIN -> Icons.Rounded.Dining
                        },
                        color = when (g) {
                            Goal.LOSE -> extra.calorie
                            Goal.MAINTAIN -> extra.protein
                            Goal.GAIN -> extra.gold
                        },
                        selected = goal == g,
                        onClick = { goal = g }
                    )
                }
                if (goal != Goal.MAINTAIN) {
                    ProfileFormLabel(Icons.Rounded.Timer, "وتيرة التغيير", extra.water)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pace.entries.forEach { pc ->
                            SelectChip(pc.label, pace == pc, { pace = pc }, Modifier.weight(1f))
                        }
                    }
                    Text(
                        "≈ ${Fmt.double(pace.weeklyKg, 2)} كغ أسبوعياً — اختر وتيرة تناسب نمط حياتك.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = extra.cardBorder, modifier = Modifier.padding(vertical = 2.dp))
                ProfileFormLabel(Icons.Rounded.DirectionsWalk, "مستوى النشاط", extra.water)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActivityLevel.entries.forEach { lvl ->
                        SelectPill(lvl.label, activity == lvl, { activity = lvl })
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(extra.softSurfaceAlt).padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Info, null, tint = primary, modifier = Modifier.size(15.dp))
                    Text(activity.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }

                ProfileFormLabel(Icons.Rounded.Restaurant, "عدد الوجبات اليومية", extra.calorie)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 4, 5).forEach { n ->
                        SelectChip("$n وجبات", meals == n, { meals = n }, Modifier.weight(1f))
                    }
                }

                ProfileFormLabel(Icons.Rounded.FitnessCenter, "مكان التمرين", extra.gold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkoutPlace.entries.forEach { pl ->
                        SelectChip(pl.label, place == pl, { place = pl }, Modifier.weight(1f))
                    }
                }

                error?.let { msg ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                        Text(msg, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f), lineHeight = 17.sp)
                    }
                }
            }

            // تذييل ثابت
            Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = extra.cardBorder)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("إلغاء", onDismiss, Modifier.weight(1f))
                    PrimaryButton("حفظ التعديلات", {
                        val a = age.toIntOrNull(); val h = height.toDoubleOrNull(); val w = weight.toDoubleOrNull(); val t = target.toDoubleOrNull()
                        if (name.isBlank() || a == null || a !in 12..90 || h == null || h !in 120.0..230.0 || w == null || w !in 35.0..300.0 || t == null || t !in 35.0..300.0) {
                            error = "راجع الاسم والعمر (12–90) والطول (120–230) والأوزان (35–300)"
                        } else {
                            onSave(UserProfile(
                                name = name.trim(), gender = gender, age = a, heightCm = h, weightKg = w, targetWeightKg = t,
                                activityLevel = activity, goal = goal, pace = pace, mealsPerDay = meals,
                                favorites = emptySet(), workoutPlace = place
                            ))
                        }
                    }, Modifier.weight(1.25f), icon = Icons.Rounded.CheckCircle)
                }
            }
        }
    }
}

@Composable
private fun ProfileFormLabel(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val bg by animateColorAsState(if (selected) primary else MaterialTheme.colorScheme.surface, label = "selBg")
    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, label = "selFg")
    val border by animateColorAsState(if (selected) primary else QiwamColors.extra.cardBorder, label = "selBorder")
    Surface(modifier = modifier, shape = RoundedCornerShape(14.dp), color = bg, border = BorderStroke(1.2.dp, border), onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun SelectPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val bg by animateColorAsState(if (selected) primary else MaterialTheme.colorScheme.surface, label = "pillBg")
    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, label = "pillFg")
    val border by animateColorAsState(if (selected) primary else QiwamColors.extra.cardBorder, label = "pillBorder")
    Surface(shape = RoundedCornerShape(50), color = bg, border = BorderStroke(1.2.dp, border), onClick = onClick) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (selected) Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(13.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun SelectableGoalRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(if (selected) color.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface, label = "goalBg")
    val border by animateColorAsState(if (selected) color.copy(alpha = 0.75f) else QiwamColors.extra.cardBorder, label = "goalBorder")
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = bg, border = BorderStroke(if (selected) 1.5.dp else 1.dp, border), onClick = onClick) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(icon, color, color.copy(alpha = 0.14f), size = 34.dp, iconSize = 18.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp)
            }
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(if (selected) color else Color.Transparent)
                    .border(1.4.dp, if (selected) color else MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}
