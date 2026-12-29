package me.rn0x.qiwam.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import me.rn0x.qiwam.ui.components.GlowRingProgress
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.theme.QiwamColors

private data class PermissionSpec(
    val key: String,
    val title: String,
    val desc: String,
    val fallback: String,
    val icon: ImageVector,
    val color: Color,
    val permission: String,
    val minApi: Int = 1
)

private val permissionSpecs = listOf(
    PermissionSpec(
        key = "notifications",
        title = "الإشعارات",
        desc = "تذكيرك بالماء والوجبات، وإشعار النشاط اليومي الدائم أثناء المشي.",
        fallback = "يمكنك تسجيل الماء والوجبات يدوياً دون إشعارات.",
        icon = Icons.Rounded.Notifications,
        color = Color(0xFFE3942B),
        permission = Manifest.permission.POST_NOTIFICATIONS,
        minApi = 33
    ),
    PermissionSpec(
        key = "activity",
        title = "النشاط البدني",
        desc = "عدّ خطواتك تلقائياً وحساب السعرات المحروقة خلال اليوم.",
        fallback = "يمكنك تسجيل مشيك وتمارينك يدوياً في أي وقت.",
        icon = Icons.Rounded.DirectionsWalk,
        color = Color(0xFF3D9BE9),
        permission = Manifest.permission.ACTIVITY_RECOGNITION,
        minApi = 29
    ),
    PermissionSpec(
        key = "camera",
        title = "الكاميرا",
        desc = "تصوير وجبتك لتحليلها بالذكاء المحلي، ومسح الباركود للمنتجات.",
        fallback = "يمكنك رفع صورة من المعرض أو إدخال الوجبة والباركود يدوياً.",
        icon = Icons.Rounded.PhotoCamera,
        color = Color(0xFF12B58C),
        permission = Manifest.permission.CAMERA
    ),
    PermissionSpec(
        key = "microphone",
        title = "الميكروفون",
        desc = "وصف وجبتك بصوتك وتحويله إلى نص محلياً عبر نموذج Whisper.",
        fallback = "يمكنك كتابة وصف وجبتك نصاً بدلاً من الصوت.",
        icon = Icons.Rounded.Mic,
        color = Color(0xFF8E7CF5),
        permission = Manifest.permission.RECORD_AUDIO
    ),
    PermissionSpec(
        key = "battery",
        title = "العمل في الخلفية والبطارية",
        desc = "استثناء قِوام من تحسين البطارية حتى يستمر عدّ خطواتك وتجهيز النماذج في الخلفية دون انقطاع.",
        fallback = "بدون الاستثناء قد يوقف النظام عدّ الخطوات أو التنزيل عند إغلاق الشاشة — يمكنك تفعيله لاحقاً من إعدادات النظام.",
        icon = Icons.Rounded.BatteryChargingFull,
        color = Color(0xFF0E8F72),
        permission = Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
    )
)

private fun ignoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
}

private fun grantedNow(context: Context, spec: PermissionSpec): Boolean {
    if (spec.key == "battery") return ignoringBatteryOptimizations(context)
    if (Build.VERSION.SDK_INT < spec.minApi) return true
    val permOk = ContextCompat.checkSelfPermission(context, spec.permission) == PackageManager.PERMISSION_GRANTED
    return if (spec.key == "notifications") permOk && NotificationManagerCompat.from(context).areNotificationsEnabled() else permOk
}

private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/**
 * يفتح نافذة طلب استثناء قِوام من تحسين البطارية (ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)،
 * وإن لم تتوفر على الجهاز يفتح قائمة تحسين البطارية العامة، ثم إعدادات التطبيق كحل أخير.
 */
private fun openBatteryOptimizationSettings(context: Context) {
    if (ignoringBatteryOptimizations(context)) return
    val direct = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(direct) }.isSuccess ||
        runCatching { context.startActivity(list) }.isSuccess
    if (!opened) openAppSettings(context)
}

@Composable
fun OnboardingPermissionsStep() {
    val context = LocalContext.current
    val extra = QiwamColors.extra
    var refresh by remember { mutableIntStateOf(0) }
    val grants = remember(refresh) { permissionSpecs.map { grantedNow(context, it) } }
    val grantedCount = grants.count { it }
    var lastDeniedKey by remember { mutableStateOf<String?>(null) }
    var pendingKey by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingKey?.let { key -> lastDeniedKey = if (!granted) key else null }
        pendingKey = null
        refresh++
    }

    // عند العودة من إعدادات النظام نعيد قراءة حالة الصلاحيات دون أي طلب تلقائي
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "صلاحيات بسيطة… لتجربة كاملة",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "نطلب كل صلاحية في سياقها بوضوح. يمكنك المتابعة حتى لو رفضت — لكل ميزة بديل يعمل دائماً، ويمكنك تغيير قرارك لاحقاً من الإعدادات.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            }
        }

        item {
            PermissionsSummaryCard(grantedCount = grantedCount, total = permissionSpecs.size)
        }

        items(permissionSpecs.size, key = { permissionSpecs[it].key }) { index ->
            val spec = permissionSpecs[index]
            val granted = grants[index]
            val showSettings = !granted && (lastDeniedKey == spec.key)
            PermissionCard(
                spec = spec,
                granted = granted,
                showSettings = showSettings,
                onAllow = {
                    pendingKey = spec.key
                    lastDeniedKey = null
                    if (spec.key == "battery") {
                        pendingKey = null
                        openBatteryOptimizationSettings(context)
                    } else if (Build.VERSION.SDK_INT >= spec.minApi) {
                        runCatching { launcher.launch(spec.permission) }.onFailure {
                            lastDeniedKey = spec.key
                            openAppSettings(context)
                        }
                    } else if (spec.key == "notifications") {
                        openAppSettings(context)
                    }
                    refresh++
                },
                onOpenSettings = { openAppSettings(context) }
            )
        }

        item {
            QiwamCard(
                Modifier.fillMaxWidth(),
                containerColor = extra.softSurface,
                border = false,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconBadge(Icons.Rounded.Shield, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0.13f), size = 38.dp, iconSize = 19.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("خصوصيتك خط أحمر", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "لا نستخدم أي صلاحية إلا لخدمتك داخل التطبيق: لا تتبّع، لا إعلانات، ولا إرسال لصورك أو بياناتك إلى أي خادم.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsSummaryCard(grantedCount: Int, total: Int) {
    val extra = QiwamColors.extra
    val fraction = (grantedCount.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animated by animateFloatAsState(fraction, tween(600), label = "permSummary")
    val allGranted = grantedCount >= total
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(extra.heroStart, Color(0xFF0B7A64), extra.heroEnd)))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GlowRingProgress(
                progress = animated,
                modifier = Modifier.size(78.dp),
                color = Color.White.copy(alpha = 0.55f),
                accent = extra.lime,
                trackColor = Color.White.copy(alpha = 0.18f),
                strokeWidth = 7.dp
            ) {
                AnimatedContent(
                    targetState = grantedCount,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    label = "permCount"
                ) { n ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$n", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text("من $total", color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (allGranted) "كل الصلاحيات مفعّلة" else "فعّل ما يناسبك — الباقي له بديل",
                    color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold
                )
                Text(
                    if (allGranted) "تجربة قِوام كاملة من أول لحظة: صور، صوت، خطوات وتذكيرات."
                    else "كل صلاحية تفتح ميزة إضافية، والتطبيق يعمل دائماً بالمسارات البديلة دون تعطّل.",
                    color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    spec: PermissionSpec,
    granted: Boolean,
    showSettings: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val extra = QiwamColors.extra
    QiwamCard(
        Modifier.fillMaxWidth(),
        containerColor = if (granted) spec.color.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(14.dp),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(spec.icon, spec.color, spec.color.copy(alpha = 0.14f), size = 46.dp, iconSize = 23.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(spec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text(spec.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                }
                AnimatedContent(
                    targetState = granted,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                    label = "permState"
                ) { ok ->
                    if (ok) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "مسموح", tint = extra.success, modifier = Modifier.size(26.dp))
                            Text("مسموح", style = MaterialTheme.typography.labelSmall, color = extra.success, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Surface(
                            onClick = onAllow,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                "السماح",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            AnimatedContent(
                targetState = granted,
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(160)) },
                label = "permNote"
            ) { ok ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background((if (ok) spec.color else extra.warning).copy(alpha = 0.09f))
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                        null,
                        tint = if (ok) spec.color else extra.warning,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        if (ok) "مفعّلة — الميزة جاهزة للعمل دون إنترنت." else spec.fallback,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        lineHeight = 16.sp
                    )
                    if (!ok) {
                        Surface(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(50),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, (if (showSettings) spec.color else extra.cardBorder))
                        ) {
                            Row(
                                Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Settings, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                Text("الإعدادات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
