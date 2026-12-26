package me.rn0x.qiwam.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.rn0x.qiwam.ai.DownloadStatus
import me.rn0x.qiwam.ai.ModelFileState
import me.rn0x.qiwam.ai.SetupState
import me.rn0x.qiwam.ai.VlmModelSpec
import me.rn0x.qiwam.ui.theme.QiwamColors
import me.rn0x.qiwam.ui.theme.QiwamExtraColors

/** بطاقة نموذج التحليل (Gemma 4 E2B) — مشتركة بين الإعداد الأول ومركز النماذج. */
@Composable
fun ModelPickerCard(
    spec: VlmModelSpec,
    selected: Boolean,
    supported: Boolean,
    states: List<ModelFileState>,
    busy: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val extra = QiwamColors.extra
    val downloaded = states.isNotEmpty() && states.all { it.status == DownloadStatus.COMPLETED }
    val percent = averagePercent(states)
    val desc = "يفهم صورة الطعام ويحدد المكوّنات الظاهرة والمحتملة غير المرئية — مع FoodSeg103 للتقسيم"
    val statusText: String
    val statusColor: Color
    when {
        !supported -> { statusText = "غير مدعوم — يتطلب ذاكرة ${spec.minRamGb}GB فأكثر"; statusColor = MaterialTheme.colorScheme.onSurfaceVariant }
        downloaded && selected -> { statusText = "مفعّل ✓"; statusColor = extra.success }
        downloaded -> { statusText = "جاهز — اضغط للتبديل"; statusColor = extra.success }
        selected && states.any { it.status == DownloadStatus.PREPARING } -> { statusText = "جارٍ تجهيز الملفات المدمجة $percent%"; statusColor = primary }
        selected && (busy || states.any { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.VERIFYING || it.status == DownloadStatus.QUEUED }) -> {
            statusText = "جارٍ التنزيل $percent%"; statusColor = primary
        }
        selected && states.any { it.status == DownloadStatus.WAITING_WIFI } -> { statusText = "بانتظار Wi-Fi"; statusColor = extra.warning }
        selected && states.any { it.status == DownloadStatus.PAUSED } -> { statusText = "متوقف — اضغط للمتابعة"; statusColor = extra.warning }
        selected && states.any { it.status == DownloadStatus.FAILED } -> { statusText = "فشل — اضغط للإعادة"; statusColor = extra.calorie }
        else -> { statusText = "غير منزَّل • ${spec.sizeLabel}"; statusColor = MaterialTheme.colorScheme.onSurfaceVariant }
    }
    QiwamCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        containerColor = if (selected) primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(
                    Icons.Rounded.Memory,
                    if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    (if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.12f),
                    size = 40.dp, iconSize = 21.dp
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(spec.model.titleAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    Text(
                        if (downloaded && selected) "${spec.sizeLabel} • $statusText" else statusText,
                        style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.Bold
                    )
                }
                RadioButton(
                    selected = selected, onClick = null, enabled = supported,
                    colors = RadioButtonDefaults.colors(selectedColor = primary)
                )
            }
            if (selected && !downloaded && states.any { it.status != DownloadStatus.NOT_DOWNLOADED }) {
                LinearProgressIndicator(
                    progress = { (percent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                    color = statusColor, trackColor = statusColor.copy(alpha = 0.14f)
                )
            }
        }
    }
}

/** بطاقة تقدّم التنزيل الكلي للفئة المختارة مع إيقاف/متابعة. */
@Composable
fun DownloadProgressCard(setup: SetupState, onPause: () -> Unit, onResume: () -> Unit) {
    val extra = QiwamColors.extra
    val title = when {
        setup.storageError != null -> "المساحة غير كافية"
        setup.waitingForWifi -> "بانتظار اتصال Wi-Fi"
        setup.preparing -> "جارٍ تجهيز النماذج المدمجة…"
        setup.busy -> "جارٍ تنزيل النموذج…"
        else -> "التنزيل متوقف"
    }
    QiwamCard(
        Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp),
        containerColor = if (setup.busy) MaterialTheme.colorScheme.primary.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${setup.percent}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            LinearProgressIndicator(
                progress = { (setup.percent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            )
            Text(
                "${setup.downloadedLabel} / ${setup.totalLabel}" +
                    (if (setup.busy && setup.speedLabel.isNotBlank()) " • ${setup.speedLabel}" else "") +
                    (if (setup.busy && setup.etaLabel.isNotBlank()) " • ${setup.etaLabel}" else ""),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            setup.storageError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = extra.calorie) }
            if (setup.busy || setup.waitingForWifi) {
                SecondaryButton("إيقاف مؤقت", onPause, Modifier.fillMaxWidth(), icon = Icons.Rounded.Pause)
            } else {
                PrimaryButton("متابعة التنزيل", onResume, Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow)
            }
        }
    }
}

fun averagePercent(states: List<ModelFileState>): Int {
    if (states.isEmpty()) return 0
    val total = states.sumOf { it.totalBytes }.coerceAtLeast(1L)
    val done = states.sumOf { if (it.status == DownloadStatus.COMPLETED) it.totalBytes else it.downloadedBytes.coerceIn(0L, it.totalBytes) }
    return ((done * 100) / total).toInt().coerceIn(0, 100)
}
