package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.ai.AnalysisModel
import me.rn0x.qiwam.ai.DownloadStatus
import me.rn0x.qiwam.ai.LocalModelCatalog
import me.rn0x.qiwam.ai.LocalModelGuide
import me.rn0x.qiwam.ai.ModelFileState
import me.rn0x.qiwam.ai.SetupState
import me.rn0x.qiwam.ai.SpeechModelState
import me.rn0x.qiwam.ai.SpeechModelStatus
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.components.SectionTitle
import me.rn0x.qiwam.ui.components.SwitchRow
import me.rn0x.qiwam.ui.components.averagePercent
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.util.Locale

/**
 * مركز النماذج المحلية (المرحلة 47) — صفحة مستقلة متكاملة تعرض:
 * 1) النماذج كوحدات مفهومة (وليس ملفات مكررة):
 *    - Gemma 4 E2B: نموذج واحد بمكوّنين (نموذج اللغة والرؤية + المشفّر البصري) يُنزَّلان معاً.
 *    - FoodSeg103: مدمج داخل التطبيق وجاهز تلقائياً دون تنزيل.
 *    - Whisper Small: اختياري لإدخال الوجبة بالصوت.
 * 2) حالة كل نموذج، ما يفعّله، حجمه وترخيصه ومتطلباته، وتقدّم التنزيل وسرعته والوقت المتبقي.
 * 3) إعدادات التنزيل (Wi-Fi فقط والمساحة الحرة) والمزايا التي تعمل دائماً دون أي تنزيل.
 */
@Composable
fun ModelsScreen(vm: QiwamViewModel, onBack: () -> Unit) {
    val setup by vm.setupState.collectAsStateWithLifecycle()
    val files by vm.modelFileStates.collectAsStateWithLifecycle()
    val speech by vm.speechModelState.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra

    LaunchedEffect(Unit) {
        runCatching { vm.refreshSetup() }
        runCatching { vm.refreshSpeechModel() }
    }

    val gemmaFiles = files.filter { it.spec.model == AnalysisModel.GEMMA4 }
    val segFile = files.firstOrNull { it.spec.kind == "segmentation" }
    val gemmaReady = gemmaFiles.isNotEmpty() && gemmaFiles.all { it.status == DownloadStatus.COMPLETED }
    val gemmaPercent = averagePercent(gemmaFiles)
    val gemmaDownloaded = gemmaFiles.sumOf { if (it.status == DownloadStatus.COMPLETED) it.spec.sizeBytes else it.downloadedBytes.coerceIn(0L, it.spec.sizeBytes) }
    val gemmaTotal = gemmaFiles.sumOf { it.spec.sizeBytes }.coerceAtLeast(1L)
    val gemmaActive = gemmaFiles.any {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.VERIFYING ||
            it.status == DownloadStatus.PREPARING || it.status == DownloadStatus.QUEUED
    }
    val gemmaPaused = gemmaFiles.any { it.status == DownloadStatus.PAUSED }
    val gemmaFailed = gemmaFiles.any { it.status == DownloadStatus.FAILED }
    val gemmaWaitingWifi = setup.waitingForWifi || gemmaFiles.any { it.status == DownloadStatus.WAITING_WIFI }
    val gemmaError = setup.storageError ?: gemmaFiles.firstNotNullOfOrNull { it.error }
    val segReady = segFile?.status == DownloadStatus.COMPLETED

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "مركز النماذج المحلية",
            subtitle = "نماذج قِوام الذكية — على جهازك وبلا حسابات",
            onBack = onBack,
            actions = {
                IconButton(onClick = {
                    runCatching { vm.refreshSetup() }
                    runCatching { vm.refreshSpeechModel() }
                    vm.showMessage("تم تحديث حالة النماذج والمساحة المتاحة")
                }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث الحالة", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ModelsHero(setup, gemmaReady, gemmaPercent, segReady, speech) }

            if (setup.advice.warningsAr.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        setup.advice.warningsAr.forEach { warning ->
                            InfoBanner(
                                warning,
                                icon = Icons.Rounded.ErrorOutline,
                                container = extra.warning.copy(alpha = 0.12f),
                                contentColor = extra.warning
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle(
                    "نماذج الذكاء المحلي",
                    subtitle = "ثلاثة نماذج فقط — كل بطاقة توضّح حالتها وما تُفعّله لك"
                )
            }

            item {
                GemmaModelCard(
                    guide = LocalModelCatalog.GEMMA,
                    states = gemmaFiles,
                    setup = setup,
                    ready = gemmaReady,
                    percent = gemmaPercent,
                    downloadedBytes = gemmaDownloaded,
                    totalBytes = gemmaTotal,
                    active = gemmaActive,
                    paused = gemmaPaused,
                    failed = gemmaFailed,
                    waitingWifi = gemmaWaitingWifi,
                    error = gemmaError,
                    onStart = { vm.startSetup() },
                    onPause = { vm.pauseSetup() }
                )
            }

            item {
                BundledSegmentationCard(
                    guide = LocalModelCatalog.FOODSEG,
                    state = segFile,
                    onRetry = { vm.retryBundledModels() }
                )
            }

            item {
                WhisperModelCard(
                    guide = LocalModelCatalog.WHISPER,
                    speech = speech,
                    onDownload = { vm.downloadSpeechModel() },
                    onPause = { vm.pauseOnboardingModels() }
                )
            }

            item {
                SectionTitle("يعمل دائماً دون أي تنزيل", subtitle = "المزايا الأساسية مدمجة داخل التطبيق")
            }
            item { AlwaysAvailableCard() }

            item { SectionTitle("إعدادات التنزيل", subtitle = "التحكم في الشبكة والمساحة") }
            item {
                DownloadPrefsCard(
                    setup = setup,
                    onWifiOnly = { vm.setWifiOnly(it) }
                )
            }

            item {
                InfoBanner(
                    "النماذج تعمل محلياً على جهازك ولا تُرسل صورك أو نصوصك إلى أي خادم. تنزيل Gemma يحتاج اتصالاً مرة واحدة فقط، ثم يعمل كل شيء دون إنترنت. التطبيق إرشادي وليس بديلاً عن طبيب أو أخصائي تغذية.",
                    icon = Icons.Rounded.Info
                )
            }
        }
    }
}

// ================= البطاقة العلوية =================

@Composable
private fun ModelsHero(
    setup: SetupState,
    gemmaReady: Boolean,
    gemmaPercent: Int,
    segReady: Boolean,
    speech: SpeechModelState
) {
    val extra = QiwamColors.extra
    val allReady = setup.allDone
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)))
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Memory, null, tint = extra.lime, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (allReady) "جاهزة للعمل دون إنترنت" else "تجهيز الذكاء المحلي",
                        color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "تعمل النماذج على جهازك فقط — لا تُرسل صورك ولا نصوصك إلى أي خادم.",
                        color = Color.White.copy(alpha = 0.84f), style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroModelPill("FoodSeg103", segReady, null, "يُجهَّز", Modifier.weight(1f))
                HeroModelPill(
                    "Gemma 4 E2B", gemmaReady,
                    if (!gemmaReady && (setup.busy || setup.waitingForWifi)) "$gemmaPercent%" else null,
                    "غير منزَّل", Modifier.weight(1f)
                )
                HeroModelPill(
                    "Whisper", speech.ready,
                    if (!speech.ready && speech.status == SpeechModelStatus.DOWNLOADING) "${speech.percent}%" else null,
                    "اختياري", Modifier.weight(1f)
                )
            }

            if (!allReady && setup.totalBytes > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                setup.waitingForWifi -> "بانتظار اتصال Wi-Fi لإكمال التجهيز"
                                setup.busy -> "جارٍ تجهيز النماذج وتنزيلها"
                                setup.storageError != null -> "المساحة غير كافية لإكمال التنزيل"
                                else -> "تجهيز النماذج الأساسية"
                            },
                            color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${setup.percent}%", color = extra.lime, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))) {
                        Box(
                            Modifier.fillMaxWidth((setup.percent / 100f).coerceIn(0f, 1f)).height(7.dp)
                                .clip(RoundedCornerShape(50)).background(extra.lime)
                        )
                    }
                    Text(
                        "تجهيز FoodSeg103 المدمج فوري، ثم يُنزَّل Gemma 4 E2B (3.91 GB) مرة واحدة.",
                        color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall
                    )
                }
            } else if (allReady) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = extra.lime, modifier = Modifier.size(18.dp))
                    Text(
                        if (speech.ready) "كل النماذج جاهزة — تحليل الصور والصوت والمدرب الذكي تعمل الآن بلا إنترنت."
                        else "نماذج التحليل جاهزة — يمكنك إضافة نموذج الصوت الاختياري متى شئت.",
                        color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroModelPill(name: String, ready: Boolean, progress: String?, fallback: String, modifier: Modifier = Modifier) {
    val extra = QiwamColors.extra
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(name, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(
                if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload, null,
                tint = if (ready) extra.lime else Color.White.copy(alpha = 0.82f), modifier = Modifier.size(12.dp)
            )
            Text(
                when {
                    ready -> "جاهز"
                    progress != null -> progress
                    else -> fallback
                },
                color = if (ready) extra.lime else Color.White.copy(alpha = 0.86f),
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1
            )
        }
    }
}

// ================= بطاقة Gemma 4 E2B =================

@Composable
private fun GemmaModelCard(
    guide: LocalModelGuide,
    states: List<ModelFileState>,
    setup: SetupState,
    ready: Boolean,
    percent: Int,
    downloadedBytes: Long,
    totalBytes: Long,
    active: Boolean,
    paused: Boolean,
    failed: Boolean,
    waitingWifi: Boolean,
    error: String?,
    onStart: () -> Unit,
    onPause: () -> Unit
) {
    val extra = QiwamColors.extra
    val primary = MaterialTheme.colorScheme.primary
    val supported = setup.advice.supported
    val statusText: String
    val statusColor: Color
    when {
        ready -> { statusText = "جاهز"; statusColor = extra.success }
        failed -> { statusText = "تعذّر التنزيل"; statusColor = MaterialTheme.colorScheme.error }
        active -> { statusText = "قيد التنزيل $percent%"; statusColor = primary }
        waitingWifi -> { statusText = "بانتظار Wi-Fi"; statusColor = extra.warning }
        paused -> { statusText = "متوقف مؤقتاً"; statusColor = extra.warning }
        !supported -> { statusText = "غير مدعوم على هذا الجهاز"; statusColor = extra.warning }
        else -> { statusText = "غير منزَّل"; statusColor = MaterialTheme.colorScheme.onSurfaceVariant }
    }
    val speedText = setup.speedLabel.ifBlank {
        val s = states.sumOf { it.speedBps }
        if (s > 0) "${ModelFileState.mbLabel(s)}/ث" else ""
    }

    QiwamCard(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        containerColor = if (ready) extra.success.copy(alpha = 0.045f) else MaterialTheme.colorScheme.surface
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.Psychology, extra.protein, extra.protein.copy(alpha = 0.13f), size = 44.dp, iconSize = 23.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(guide.titleAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${guide.vendorAr} • ${guide.licenseAr} • ${guide.sizeLabelAr}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            StatusPill(statusText, statusColor)

            Text(guide.summaryAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
            EnabledFeatures(guide.enablesAr, extra.protein)

            if (!ready && supported && (active || paused || failed || waitingWifi || downloadedBytes > 0)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LinearProgressIndicator(
                        progress = { (percent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                        color = if (failed) MaterialTheme.colorScheme.error else primary,
                        trackColor = primary.copy(alpha = 0.12f)
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${ModelFileState.mbLabel(downloadedBytes)} / ${ModelFileState.mbLabel(totalBytes)}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        val detail = listOfNotNull(
                            speedText.takeIf { active && it.isNotBlank() },
                            setup.etaLabel.takeIf { active && it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(detail.ifBlank { "$percent%" }, style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (waitingWifi && !ready && supported) {
                Text(
                    "خيار التنزيل عبر Wi-Fi فقط مفعّل — سيبدأ التنزيل تلقائياً فور اتصالك بشبكة Wi-Fi.",
                    style = MaterialTheme.typography.labelSmall, color = extra.warning
                )
            }
            if (!ready && !error.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                }
            }
            if (!supported) {
                Text(setup.advice.summaryAr, style = MaterialTheme.typography.labelSmall, color = extra.warning)
            }

            if (states.isNotEmpty()) {
                HorizontalDivider(color = extra.cardBorder)
                Text("مكوّنات النموذج — تُنزَّل معاً", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                states.forEach { st -> GemmaComponentRow(st) }
            }

            Text(guide.requirementsAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            when {
                ready -> Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.success.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = extra.success, modifier = Modifier.size(18.dp))
                    Text(
                        "النموذج جاهز ويعمل دون إنترنت — لا تحتاج أي تنزيل آخر.",
                        style = MaterialTheme.typography.labelMedium, color = extra.success, fontWeight = FontWeight.Bold
                    )
                }
                !supported -> Unit
                active -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SecondaryButton("إيقاف مؤقت", onPause, Modifier.fillMaxWidth(), icon = Icons.Rounded.Pause)
                    Text(
                        "يمكنك مغادرة الصفحة — التنزيل يكمل في الخلفية ويستأنف تلقائياً عند عودة الاتصال.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> PrimaryButton(
                    text = when {
                        failed -> "إعادة المحاولة (${guide.sizeLabelAr})"
                        paused || downloadedBytes > 0 || percent > 0 -> "متابعة التنزيل (${guide.sizeLabelAr})"
                        else -> "تنزيل النموذج (${guide.sizeLabelAr})"
                    },
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                    icon = if (failed) Icons.Rounded.Refresh else Icons.Rounded.CloudDownload
                )
            }
        }
    }
}

@Composable
private fun GemmaComponentRow(st: ModelFileState) {
    val extra = QiwamColors.extra
    val primary = MaterialTheme.colorScheme.primary
    val (label, hint) = when (st.spec.kind) {
        "vlm_llm" -> "نموذج اللغة والرؤية" to "QAT Q4_0 • ${ModelFileState.mbLabel(st.spec.sizeBytes)}"
        "vlm_mmproj" -> "المشفّر البصري" to "mmproj Q8_0 • ${ModelFileState.mbLabel(st.spec.sizeBytes)}"
        else -> st.spec.titleAr to ModelFileState.mbLabel(st.spec.sizeBytes)
    }
    val (stateText, color) = when (st.status) {
        DownloadStatus.COMPLETED -> "جاهز" to extra.success
        DownloadStatus.DOWNLOADING -> "${st.percent}%" to primary
        DownloadStatus.VERIFYING -> "تحقق ${st.percent}%" to primary
        DownloadStatus.PREPARING -> "تجهيز ${st.percent}%" to primary
        DownloadStatus.QUEUED -> "في الانتظار" to primary
        DownloadStatus.PAUSED -> "متوقف ${st.percent}%" to extra.warning
        DownloadStatus.WAITING_WIFI -> "بانتظار Wi-Fi" to extra.warning
        DownloadStatus.FAILED -> "فشل" to MaterialTheme.colorScheme.error
        else -> if (st.downloadedBytes > 0) "جزئي ${st.percent}%" to extra.warning else "غير منزَّل" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                if (st.status == DownloadStatus.COMPLETED) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                null, tint = color, modifier = Modifier.size(16.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stateText, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        }
        if (st.status == DownloadStatus.DOWNLOADING || st.status == DownloadStatus.VERIFYING || st.status == DownloadStatus.PREPARING || st.status == DownloadStatus.PAUSED) {
            LinearProgressIndicator(
                progress = { st.progress },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                color = color, trackColor = color.copy(alpha = 0.12f)
            )
        }
        st.error?.takeIf { st.status == DownloadStatus.FAILED }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

// ================= بطاقة FoodSeg103 المدمج =================

@Composable
private fun BundledSegmentationCard(
    guide: LocalModelGuide,
    state: ModelFileState?,
    onRetry: () -> Unit
) {
    val extra = QiwamColors.extra
    val primary = MaterialTheme.colorScheme.primary
    val status = state?.status
    val ready = status == DownloadStatus.COMPLETED
    val failed = status == DownloadStatus.FAILED
    val preparing = !ready && !failed

    QiwamCard(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        containerColor = if (ready) extra.success.copy(alpha = 0.045f) else MaterialTheme.colorScheme.surface
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.GridView, extra.water, extra.water.copy(alpha = 0.13f), size = 44.dp, iconSize = 22.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(guide.titleAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${guide.vendorAr} • ${guide.licenseAr} • ${guide.sizeLabelAr}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    when {
                        ready -> "مدمج وجاهز"
                        failed -> "تعذّر التجهيز"
                        else -> "يُجهَّز تلقائياً"
                    },
                    when {
                        ready -> extra.success
                        failed -> MaterialTheme.colorScheme.error
                        else -> primary
                    }
                )
                StatusPill("لا يحتاج إنترنت", extra.water)
            }
            Text(guide.summaryAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
            EnabledFeatures(guide.enablesAr, extra.water)

            when {
                ready -> Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.success.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = extra.success, modifier = Modifier.size(18.dp))
                    Text(
                        "مضمّن داخل التطبيق ويعمل من أول تشغيل — لا تنزيل ولا مساحة إضافية.",
                        style = MaterialTheme.typography.labelMedium, color = extra.success, fontWeight = FontWeight.Bold
                    )
                }
                failed -> {
                    val err = state?.error ?: "تعذّر تجهيز النموذج المدمج."
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    }
                    SecondaryButton("إعادة محاولة التجهيز", onRetry, Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh)
                }
                preparing -> {
                    if ((state?.percent ?: 0) > 0) {
                        LinearProgressIndicator(
                            progress = { state?.progress ?: 0f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                            color = primary, trackColor = primary.copy(alpha = 0.12f)
                        )
                        Text(
                            "جارٍ تجهيز النموذج المدمج ${state?.percent ?: 0}% — لمرة واحدة فقط.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                            color = primary, trackColor = primary.copy(alpha = 0.12f)
                        )
                        Text(
                            "جارٍ تجهيز النموذج المدمج تلقائياً — لمرة واحدة فقط دون إنترنت.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(guide.requirementsAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ================= بطاقة Whisper =================

@Composable
private fun WhisperModelCard(
    guide: LocalModelGuide,
    speech: SpeechModelState,
    onDownload: () -> Unit,
    onPause: () -> Unit
) {
    val extra = QiwamColors.extra
    val primary = MaterialTheme.colorScheme.primary
    val ready = speech.ready
    val downloading = speech.status == SpeechModelStatus.DOWNLOADING
    val paused = speech.status == SpeechModelStatus.PAUSED
    val failed = speech.status == SpeechModelStatus.ERROR
    val partial = !ready && !downloading && speech.downloadedBytes > 0L
    val statusText: String
    val statusColor: Color
    when {
        ready -> { statusText = "جاهز"; statusColor = extra.success }
        downloading -> { statusText = "قيد التنزيل ${speech.percent}%"; statusColor = primary }
        failed -> { statusText = "تعذّر التنزيل"; statusColor = MaterialTheme.colorScheme.error }
        paused -> { statusText = "متوقف مؤقتاً ${speech.percent}%"; statusColor = extra.warning }
        partial -> { statusText = "تنزيل جزئي ${speech.percent}%"; statusColor = extra.warning }
        else -> { statusText = "غير منزَّل — اختياري"; statusColor = MaterialTheme.colorScheme.onSurfaceVariant }
    }

    QiwamCard(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        containerColor = if (ready) extra.success.copy(alpha = 0.045f) else MaterialTheme.colorScheme.surface
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.Mic, extra.fat, extra.fat.copy(alpha = 0.13f), size = 44.dp, iconSize = 22.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(guide.titleAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${guide.vendorAr} • ${guide.licenseAr} • ${guide.sizeLabelAr}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(statusText, statusColor)
                if (!ready) StatusPill("اختياري", extra.fat)
            }
            Text(guide.summaryAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
            EnabledFeatures(guide.enablesAr, extra.fat)

            if (downloading || partial) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LinearProgressIndicator(
                        progress = { speech.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                        color = primary, trackColor = primary.copy(alpha = 0.12f)
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${speech.percent}% • ${speech.downloadedLabel} / ${speech.totalLabel}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (speech.speedLabel.isNotBlank() && downloading) {
                            Text(speech.speedLabel, style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (downloading) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "يستمر التنزيل في الخلفية — يمكنك متابعة استخدام التطبيق، وسيعمل الإدخال الصوتي فور اكتماله.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SecondaryButton("إيقاف مؤقت", onPause, Modifier.fillMaxWidth(), icon = Icons.Rounded.Pause)
                }
            }
            if (failed && !speech.error.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(speech.error ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                }
            }

            Text(guide.requirementsAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            when {
                ready -> Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.success.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = extra.success, modifier = Modifier.size(18.dp))
                    Text(
                        "جاهز — الإدخال الصوتي مفعّل من صفحة «إضافة وجبة» دون إنترنت.",
                        style = MaterialTheme.typography.labelMedium, color = extra.success, fontWeight = FontWeight.Bold
                    )
                }
                downloading -> Unit
                else -> PrimaryButton(
                    text = when {
                        failed -> "إعادة المحاولة (${guide.sizeLabelAr})"
                        paused -> "متابعة تنزيل نموذج الصوت (${guide.sizeLabelAr})"
                        partial -> "متابعة تنزيل نموذج الصوت (${guide.sizeLabelAr})"
                        else -> "تنزيل نموذج الصوت (${guide.sizeLabelAr})"
                    },
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth(),
                    icon = if (failed) Icons.Rounded.Refresh else Icons.Rounded.CloudDownload
                )
            }
        }
    }
}

// ================= المزايا المتاحة دائماً =================

@Composable
private fun AlwaysAvailableCard() {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), containerColor = extra.softSurface, border = false) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LocalModelCatalog.alwaysAvailableAr.forEach { line ->
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = extra.success, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                    Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                }
            }
            Text(
                "قاعدة الغذاء (9,038 عنصراً) والتمارين والخطط والمعرفة كلها مدمجة داخل التطبيق — لا تحتاج إنترنت ولا تنزيلاً.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
            )
        }
    }
}

// ================= إعدادات التنزيل =================

@Composable
private fun DownloadPrefsCard(setup: SetupState, onWifiOnly: (Boolean) -> Unit) {
    val extra = QiwamColors.extra
    val freeGb = setup.freeSpaceGb
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SwitchRow(
                title = "تنزيل Gemma عبر Wi-Fi فقط",
                subtitle = "يمنع استهلاك بيانات الهاتف أثناء تنزيل النموذج الكبير (3.91 GB). نموذج الصوت الصغير (190 MB) يُنزَّل بأي اتصال.",
                checked = setup.wifiOnly,
                onCheckedChange = onWifiOnly,
                icon = Icons.Rounded.Wifi,
                iconTint = extra.water
            )
            HorizontalDivider(color = extra.cardBorder)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    if (freeGb in 0.01..5.0) Icons.Rounded.ErrorOutline else Icons.Rounded.AutoAwesome,
                    null,
                    tint = if (freeGb in 0.01..5.0) extra.warning else extra.success,
                    modifier = Modifier.size(18.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        if (freeGb > 0.0) "المساحة الحرة المتاحة: ${String.format(Locale.US, "%.1f", freeGb)} GB"
                        else "المساحة الحرة: غير معروفة",
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold
                    )
                    Text(
                        when {
                            freeGb in 0.01..5.0 -> "المساحة ضيقة — يلزم نحو 4.2 GB لتنزيل Gemma مع هامش أمان."
                            setup.allDone -> "النماذج منزَّلة ولا تحتاج مساحة إضافية."
                            else -> "تنزيل Gemma يحتاج نحو 4.2 GB (3.91 GB + هامش)."
                        },
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                setup.advice.summaryAr,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ================= عناصر صغيرة مشتركة =================

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.12f)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EnabledFeatures(features: List<String>, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("يُفعّل لك", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
        features.forEach { feature ->
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Rounded.CheckCircle, null, tint = color, modifier = Modifier.size(15.dp))
                Text(feature, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            }
        }
    }
}
