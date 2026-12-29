package me.rn0x.qiwam.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.rn0x.qiwam.ai.ModelSetupProgress
import me.rn0x.qiwam.ai.ModelSetupSummary
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.theme.QiwamColors
import kotlin.math.roundToInt

/**
 * مؤشر عائم صغير أعلى الشاشة (تحت شريط النظام مباشرة) يعرض تقدّم تجهيز النماذج المحلية والمتبقي:
 * - يظهر في كل شاشات التطبيق أثناء التنزيل في الخلفية، ويختفي تلقائياً عند اكتمال النماذج.
 * - مضغوط افتراضياً (حلقة تقدّم + النسبة + المتبقي)، وبالضغط يتوسّع لعرض التفاصيل وأزرار الإيقاف/المتابعة.
 * - يمكن سحبه رأسياً للأسفل إذا أراد المستخدم إبعاده عن المحتوى.
 */
@Composable
fun ModelDownloadPill(vm: QiwamViewModel, modifier: Modifier = Modifier) {
    val setup by vm.setupState.collectAsStateWithLifecycle()
    val files by vm.modelFileStates.collectAsStateWithLifecycle()
    val speech by vm.speechModelState.collectAsStateWithLifecycle()
    val summary = remember(setup, files, speech) {
        ModelSetupProgress.summarize(setup, files, speech)
    }

    var expanded by rememberSaveable { mutableStateOf(false) }
    var showCompleted by remember { mutableStateOf(false) }
    var hadPending by remember { mutableStateOf(false) }

    LaunchedEffect(summary.modelsReady, summary.shouldShowFloating) {
        if (!summary.modelsReady && summary.shouldShowFloating) hadPending = true
        if (summary.modelsReady && hadPending) {
            hadPending = false
            expanded = false
            showCompleted = true
            delay(3_800)
            showCompleted = false
        }
    }

    val pendingVisible = !summary.modelsReady && summary.shouldShowFloating
    val visible = pendingVisible || showCompleted

    val density = LocalDensity.current
    val maxDragPx = with(density) { 300.dp.toPx() }
    var dragY by rememberSaveable { mutableStateOf(0f) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(tween(320)) { -it } + scaleIn(tween(260), initialScale = 0.92f),
        exit = fadeOut(tween(200)) + slideOutVertically(tween(240)) { -it } + scaleOut(tween(200), targetScale = 0.94f),
        modifier = modifier
    ) {
        val dragModifier = Modifier
            .offset { IntOffset(0, dragY.roundToInt()) }
            .pointerInput(maxDragPx) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    dragY = (dragY + dragAmount.y).coerceIn(0f, maxDragPx)
                }
            }
        if (showCompleted) {
            CompletedPill(dragModifier)
        } else {
            Box(dragModifier) {
                if (expanded) {
                    ExpandedDownloadCard(
                        summary = summary,
                        onCollapse = { expanded = false },
                        onPause = { vm.pauseOnboardingModels() },
                        onResume = { vm.startOnboardingModels() }
                    )
                } else {
                    CompactDownloadPill(summary = summary, onClick = { expanded = true })
                }
            }
        }
    }
}

@Composable
private fun CompactDownloadPill(summary: ModelSetupSummary, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    val shape = RoundedCornerShape(50)
    val statusText = when {
        summary.waitingWifi -> "بانتظار Wi-Fi"
        summary.failed -> "تعذّر التنزيل"
        summary.paused -> "متوقف • متبقٍ ${summary.remainingLabel}"
        else -> "متبقٍ ${summary.remainingLabel}"
    }
    Row(
        modifier = Modifier
            .shadow(12.dp, shape, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = extra.heroEnd.copy(alpha = 0.5f))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(extra.heroStart, Color(0xFF0B7A64), extra.heroEnd),
                    start = Offset.Zero, end = Offset(600f, 200f)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 13.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            RingProgress(
                progress = if (summary.active) summary.progress else 1f,
                modifier = Modifier.fillMaxSize(),
                color = extra.lime,
                trackColor = Color.White.copy(alpha = 0.18f),
                strokeWidth = 3.dp
            )
            Icon(
                imageVector = when {
                    summary.paused -> Icons.Rounded.Pause
                    summary.failed -> Icons.Rounded.CloudDownload
                    else -> Icons.Rounded.CloudDownload
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = if (summary.modelsReady) "مكتمل" else "${summary.percent}%",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Text(
            text = "•",
            color = Color.White.copy(alpha = 0.48f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = statusText,
            color = Color.White.copy(alpha = 0.94f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExpandedDownloadCard(
    summary: ModelSetupSummary,
    onCollapse: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit
) {
    val extra = QiwamColors.extra
    val shape = RoundedCornerShape(26.dp)
    val etaText = when {
        summary.etaSec < 0 -> ""
        summary.etaSec < 60 -> "متبقٍ ${summary.etaSec} ث"
        else -> "متبقٍ ${summary.etaSec / 60} د ${summary.etaSec % 60} ث"
    }
    Column(
        modifier = Modifier
            .widthIn(max = 342.dp)
            .fillMaxWidth()
            .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = extra.heroEnd.copy(alpha = 0.55f))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(extra.heroStart, Color(0xFF0A6E5A), extra.heroEnd),
                    start = Offset.Zero, end = Offset(800f, 700f)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(
                icon = Icons.Rounded.CloudDownload,
                tint = extra.lime,
                background = Color.White.copy(alpha = 0.14f),
                size = 36.dp,
                iconSize = 18.dp
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "تجهيز الذكاء المحلي",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = summary.statusLabelAr,
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
            Surface(
                onClick = onCollapse,
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.ExpandLess, contentDescription = "طي المؤشر", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }
        }

        // شريط التقدم الرئيسي
        Box(
            Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.18f))
        ) {
            Box(
                Modifier.fillMaxWidth(summary.progress.coerceAtLeast(0.02f)).height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(extra.lime, Color(0xFFEFFFB8))))
            )
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "${summary.percent}%",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${summary.doneLabel} من ${summary.totalLabel}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = if (summary.modelsReady) "اكتمل التجهيز" else "متبقٍ ${summary.remainingLabel}",
                    color = Color.White.copy(alpha = 0.84f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
            if (summary.active && (summary.speedLabel.isNotBlank() || etaText.isNotBlank())) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (summary.speedLabel.isNotBlank()) PillChip(summary.speedLabel, extra.lime)
                    if (etaText.isNotBlank()) PillChip(etaText, Color.White)
                }
            }
        }

        // حالة كل نموذج باختصار
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ModelMiniPill(
                name = "Gemma",
                text = when {
                    !summary.gemmaSupported -> "غير مطلوب"
                    summary.gemmaReady -> "جاهز"
                    summary.gemmaActive -> "جارٍ"
                    summary.failed -> "تعذّر"
                    summary.paused -> "متوقف"
                    else -> "بالانتظار"
                },
                done = summary.gemmaReady || !summary.gemmaSupported,
                modifier = Modifier.weight(1f)
            )
            ModelMiniPill(
                name = "FoodSeg",
                text = if (summary.segReady) "جاهز" else "يُجهَّز",
                done = summary.segReady,
                modifier = Modifier.weight(1f)
            )
            ModelMiniPill(
                name = "Whisper",
                text = when {
                    summary.speechReady -> "جاهز"
                    summary.speechDownloading -> "جارٍ"
                    summary.paused -> "متوقف"
                    summary.failed -> "تعذّر"
                    else -> "بالانتظار"
                },
                done = summary.speechReady,
                modifier = Modifier.weight(1f)
            )
        }

        // أزرار التحكم
        if (!summary.modelsReady) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (summary.active) {
                    GlassActionButton(
                        text = "إيقاف مؤقت",
                        icon = Icons.Rounded.Pause,
                        onClick = onPause,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    GlassActionButton(
                        text = if (summary.failed) "إعادة المحاولة" else "متابعة التنزيل",
                        icon = if (summary.failed) Icons.Rounded.CloudDownload else Icons.Rounded.PlayArrow,
                        onClick = onResume,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "التقدم محفوظ تلقائياً",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CompletedPill(modifier: Modifier = Modifier) {
    val extra = QiwamColors.extra
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .shadow(12.dp, shape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = extra.success.copy(alpha = 0.4f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(extra.success, Color(0xFF0E8F72), Color(0xFF075445))))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = extra.lime, modifier = Modifier.size(18.dp))
        Text(
            text = "اكتمل تجهيز النماذج المحلية",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun PillChip(text: String, tint: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = tint, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ModelMiniPill(name: String, text: String, done: Boolean, modifier: Modifier = Modifier) {
    val extra = QiwamColors.extra
    Column(
        modifier.clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.11f))
            .padding(horizontal = 5.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(name, color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), fontWeight = FontWeight.Bold, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (done) Icon(Icons.Rounded.CheckCircle, null, tint = extra.lime, modifier = Modifier.size(11.dp))
            Text(
                text = text,
                color = if (done) extra.lime else Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GlassActionButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}
