package me.rn0x.qiwam.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.ai.AnalysisModel
import me.rn0x.qiwam.ai.DownloadStatus
import me.rn0x.qiwam.ai.ModelFileState
import me.rn0x.qiwam.ai.SetupState
import me.rn0x.qiwam.ai.SpeechModelManager
import me.rn0x.qiwam.ai.SpeechModelState
import me.rn0x.qiwam.ai.SpeechModelStatus
import me.rn0x.qiwam.domain.onboarding.SetupFlow
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.GlowRingProgress
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.SwitchRow
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.util.Locale

/** الخطوة 5: تجهيز النماذج المحلية في رحلة التهيئة (Gemma + FoodSeg + Whisper). */
@Composable
fun OnboardingModelsStep(vm: QiwamViewModel) {
    ModelSetupPanel(vm = vm, autoStart = true, showHeader = true)
}

/**
 * لوحة تجهيز النماذج المحلية المشتركة بين خطوة التهيئة وشاشة «تجهيز الذكاء المحلي» داخل التطبيق.
 * تعرض: التقدم الكلي، Gemma 4 E2B (نموذج + مشفّر بصري)، FoodSeg103 المدمج، Whisper للصوت،
 * إيقاف/متابعة، Wi-Fi فقط، وسعة التخزين — مع نص عربي فقط وأيقونات وتدرّجات متناسقة مع هوية قِوام.
 */
@Composable
fun ModelSetupPanel(
    vm: QiwamViewModel,
    autoStart: Boolean = true,
    showHeader: Boolean = true
) {
    val setup by vm.setupState.collectAsStateWithLifecycle()
    val files by vm.modelFileStates.collectAsStateWithLifecycle()
    val speech by vm.speechModelState.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra

    if (autoStart) {
        LaunchedEffect(Unit) { runCatching { vm.startOnboardingModels() } }
    }

    val gemmaFiles = files.filter { it.spec.model == AnalysisModel.GEMMA4 }
    val segFile = files.firstOrNull { it.spec.kind == "segmentation" }
    val gemmaSupported = setup.advice.supported
    val gemmaReady = setup.allDone && setup.totalBytes > 0
    val segReady = segFile?.status == DownloadStatus.COMPLETED
    val speechReady = speech.ready
    val modelsReady = SetupFlow.requiredModelsReady(gemmaSupported, gemmaReady, speechReady)

    val requiredFiles = if (gemmaSupported) files.filter { it.spec.model == AnalysisModel.GEMMA4 || it.spec.kind == "segmentation" }
    else files.filter { it.spec.kind == "segmentation" }
    fun doneOf(st: ModelFileState): Long =
        if (st.status == DownloadStatus.COMPLETED) st.spec.sizeBytes else st.downloadedBytes.coerceIn(0L, st.spec.sizeBytes)
    val gemmaPartDone = requiredFiles.sumOf { doneOf(it) }
    val gemmaPartTotal = requiredFiles.sumOf { it.spec.sizeBytes }
    val speechDone = if (speechReady) SpeechModelManager.SIZE_BYTES else speech.downloadedBytes.coerceIn(0L, SpeechModelManager.SIZE_BYTES)
    val totalBytes = (gemmaPartTotal + SpeechModelManager.SIZE_BYTES).coerceAtLeast(1L)
    val doneBytes = (gemmaPartDone + speechDone).coerceIn(0L, totalBytes)
    val percent = ((doneBytes * 100) / totalBytes).toInt().coerceIn(0, 100)

    val activeStatuses = setOf(DownloadStatus.PREPARING, DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING, DownloadStatus.QUEUED)
    val gemmaActive = gemmaSupported && (setup.busy || gemmaFiles.any { it.status in activeStatuses })
    val speechDownloading = speech.status == SpeechModelStatus.DOWNLOADING
    val anyActive = gemmaActive || speechDownloading
    val waitingWifi = setup.waitingForWifi || gemmaFiles.any { it.status == DownloadStatus.WAITING_WIFI }
    val failed = setup.storageError != null || gemmaFiles.any { it.status == DownloadStatus.FAILED } ||
        speech.status == SpeechModelStatus.ERROR || segFile?.status == DownloadStatus.FAILED
    val paused = !anyActive && !modelsReady && !failed && !waitingWifi &&
        (gemmaFiles.any { it.status == DownloadStatus.PAUSED } || speech.status == SpeechModelStatus.PAUSED || doneBytes > 0L)

    val totalSpeed = (if (gemmaActive) setup.speedBps else 0L) + (if (speechDownloading) speech.speedBps else 0L)
    val speedText = if (totalSpeed > 2048L) "${ModelFileState.mbLabel(totalSpeed)}/ث" else ""
    val remainingBytes = (totalBytes - doneBytes).coerceAtLeast(0L)
    val etaText = if (totalSpeed > 2048L && remainingBytes > 0L) {
        val sec = (remainingBytes / totalSpeed).coerceAtMost(86_400L).toInt()
        when {
            sec < 60 -> "متبقٍ $sec ث"
            else -> "متبقٍ ${sec / 60} د ${sec % 60} ث"
        }
    } else ""

    val neededCount = if (gemmaSupported) 3 else 2
    val doneNeeded = (if (gemmaSupported && gemmaReady) 1 else 0) + (if (segReady) 1 else 0) + (if (speechReady) 1 else 0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showHeader) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("نجهّز ذكاءك المحلي", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "مرة واحدة فقط — بعدها يعمل تحليل الصور والصوت والمدرب الذكي دون إنترنت.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 22.sp
                    )
                }
            }
        }

        item {
            SetupHeroCard(
                modelsReady = modelsReady,
                percent = percent,
                doneBytes = doneBytes,
                totalBytes = totalBytes,
                anyActive = anyActive,
                waitingWifi = waitingWifi,
                failed = failed,
                paused = paused,
                speedText = speedText,
                etaText = etaText,
                doneNeeded = doneNeeded,
                neededCount = neededCount,
                gemmaState = when { !gemmaSupported -> PillState.SKIP; gemmaReady -> PillState.DONE; gemmaActive -> PillState.ACTIVE; else -> PillState.WAIT },
                segState = when { segReady -> PillState.DONE; segFile?.status == DownloadStatus.FAILED -> PillState.ERROR; else -> PillState.ACTIVE },
                whisperState = when { speechReady -> PillState.DONE; speechDownloading -> PillState.ACTIVE; speech.status == SpeechModelStatus.ERROR -> PillState.ERROR; else -> PillState.WAIT },
                storageError = setup.storageError,
                onPause = { vm.pauseOnboardingModels() },
                onResume = { vm.startOnboardingModels() }
            )
        }

        item {
            GemmaSetupCard(
                supported = gemmaSupported,
                ready = gemmaReady,
                states = gemmaFiles,
                setup = setup,
                ramGb = setup.advice.realRamGb
            )
        }

        item {
            SegSetupCard(state = segFile, onRetry = { vm.retryBundledModels() })
        }

        item {
            WhisperSetupCard(speech = speech, onStart = { vm.startOnboardingModels() })
        }

        item {
            QiwamCard(
                Modifier.fillMaxWidth(),
                containerColor = extra.softSurface,
                border = false,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column {
                    SwitchRow(
                        title = "تنزيل Gemma عبر Wi-Fi فقط",
                        subtitle = "لحماية بيانات هاتفك مع النموذج الكبير (3.91 GB). نموذج الصوت (190 MB) يُنزَّل بأي اتصال.",
                        checked = setup.wifiOnly,
                        onCheckedChange = { vm.setWifiOnly(it) },
                        icon = Icons.Rounded.Wifi,
                        iconTint = extra.water
                    )
                    HorizontalDivider(color = extra.cardBorder)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Memory, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                        Text(
                            "ذاكرة الهاتف ${String.format(Locale.US, "%.1f", setup.advice.realRamGb)} GB" +
                                " • المساحة الحرة ${String.format(Locale.US, "%.1f", setup.freeSpaceGb)} GB" +
                                " • تقدمك محفوظ تلقائياً",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    "تنزيل النماذج يحتاج اتصالاً مرة واحدة فقط. بعدها يعمل التحليل والمدرب الذكي محلياً دون إنترنت، ولا تُرسل صورك أو نصوصك إلى أي خادم. التطبيق إرشادي وليس بديلاً عن طبيب أو أخصائي تغذية.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private enum class PillState { DONE, ACTIVE, WAIT, ERROR, SKIP }

@Composable
private fun SetupHeroCard(
    modelsReady: Boolean,
    percent: Int,
    doneBytes: Long,
    totalBytes: Long,
    anyActive: Boolean,
    waitingWifi: Boolean,
    failed: Boolean,
    paused: Boolean,
    speedText: String,
    etaText: String,
    doneNeeded: Int,
    neededCount: Int,
    gemmaState: PillState,
    segState: PillState,
    whisperState: PillState,
    storageError: String?,
    onPause: () -> Unit,
    onResume: () -> Unit
) {
    val extra = QiwamColors.extra
    val shape = RoundedCornerShape(30.dp)
    val headline = when {
        modelsReady -> "كل النماذج جاهزة"
        waitingWifi -> "بانتظار اتصال Wi-Fi"
        anyActive -> "جارٍ تجهيز النماذج المحلية"
        failed -> "تعذّر إكمال بعض التنزيلات"
        paused -> "التجهيز متوقف مؤقتاً"
        else -> "جاهز لبدء التجهيز"
    }
    val sub = when {
        modelsReady -> "اكتمل التجهيز — يعمل الذكاء المحلي على جهازك الآن دون إنترنت."
        waitingWifi -> "خيار «Wi-Fi فقط» مفعّل — سيبدأ التنزيل تلقائياً فور الاتصال بشبكة Wi-Fi."
        anyActive -> "تنزيل آمن مع استئناف تلقائي — يمكنك إغلاق التطبيق والعودة لإكماله من حيث توقفت."
        failed -> storageError ?: "راجع التفاصيل أدناه ثم اضغط إعادة المحاولة."
        paused -> "اضغط «متابعة التنزيل» لاستكمال ما تبقّى من النماذج."
        else -> "اضغط «بدء التجهيز» لتنزيل النماذج المطلوبة مرة واحدة."
    }
    Box(
        Modifier.fillMaxWidth().clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        if (modelsReady) extra.success else extra.heroStart,
                        if (modelsReady) Color(0xFF0E8F72) else Color(0xFF0B7A64),
                        if (modelsReady) Color(0xFF075445) else extra.heroEnd
                    ),
                    start = Offset.Zero, end = Offset(900f, 900f)
                )
            )
    ) {
        // توهّجان زخرفيان ثابتان لا يؤثران على التخطيط
        Box(
            Modifier.align(Alignment.TopEnd).size(150.dp).clip(CircleShape)
                .background(extra.lime.copy(alpha = 0.12f))
        )
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlowRingProgress(
                    progress = if (modelsReady) 1f else percent / 100f,
                    modifier = Modifier.size(118.dp),
                    color = Color.White.copy(alpha = 0.55f),
                    accent = extra.lime,
                    trackColor = Color.White.copy(alpha = 0.16f),
                    strokeWidth = 10.dp
                ) {
                    AnimatedContent(
                        targetState = modelsReady,
                        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(160)) },
                        label = "heroRingCenter"
                    ) { ready ->
                        if (ready) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = extra.lime, modifier = Modifier.size(38.dp))
                                Text("جاهز", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text("$percent", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("%", color = extra.lime, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                                }
                                Text("$doneNeeded من $neededCount نماذج", color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(headline, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, lineHeight = 23.sp)
                    Text(sub, color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.labelSmall, lineHeight = 17.sp)
                    if (!modelsReady && (speedText.isNotBlank() || etaText.isNotBlank())) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (speedText.isNotBlank()) HeroInfoChip(Icons.Rounded.CloudDownload, speedText, extra.lime)
                            if (etaText.isNotBlank()) HeroInfoChip(Icons.Rounded.PlayArrow, etaText, Color.White)
                        }
                    }
                }
            }

            // مؤشرات النماذج الثلاثة باختصار
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroModelPill("Gemma 4 E2B", gemmaState, Modifier.weight(1f))
                HeroModelPill("FoodSeg103", segState, Modifier.weight(1f))
                HeroModelPill("Whisper", whisperState, Modifier.weight(1f))
            }

            if (!modelsReady) {
                if (anyActive) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        HeroGlassButton("إيقاف مؤقت", Icons.Rounded.Pause, onPause, Modifier.weight(1f))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${ModelFileState.mbLabel(doneBytes)} من ${ModelFileState.mbLabel(totalBytes)}",
                                color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold
                            )
                            Text(
                                "التقدم محفوظ تلقائياً",
                                color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        HeroGlassButton(
                            text = when {
                                failed -> "إعادة المحاولة"
                                paused -> "متابعة التنزيل"
                                waitingWifi -> "إعادة المحاولة"
                                else -> "بدء التجهيز"
                            },
                            icon = if (failed) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                            onClick = onResume,
                            modifier = Modifier.weight(1f)
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${ModelFileState.mbLabel(doneBytes)} من ${ModelFileState.mbLabel(totalBytes)}",
                                color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (waitingWifi) "بانتظار Wi-Fi" else "جاهز للاستئناف",
                                color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.13f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = extra.lime, modifier = Modifier.size(18.dp))
                    Text(
                        "كل النماذج جاهزة ومُتحقَّق منها — اضغط «متابعة» لإكمال رحلتك.",
                        color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f), lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroInfoChip(icon: ImageVector, text: String, tint: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(12.dp))
        Text(text, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun HeroGlassButton(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick, modifier = modifier, shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.16f), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
private fun HeroModelPill(name: String, state: PillState, modifier: Modifier = Modifier) {
    val extra = QiwamColors.extra
    val (icon, label, color) = when (state) {
        PillState.DONE -> Triple(Icons.Rounded.CheckCircle, "جاهز", extra.lime)
        PillState.ACTIVE -> Triple(Icons.Rounded.CloudDownload, "جارٍ التجهيز", Color.White)
        PillState.WAIT -> Triple(Icons.Rounded.CloudDownload, "في الانتظار", Color.White.copy(alpha = 0.80f))
        PillState.ERROR -> Triple(Icons.Rounded.ErrorOutline, "يحتاج إعادة", Color(0xFFFFB4AB))
        PillState.SKIP -> Triple(Icons.Rounded.Info, "غير مطلوب", Color.White.copy(alpha = 0.75f))
    }
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(name, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(12.dp))
            Text(label, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun ModelChip(text: String, color: Color, icon: ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ModelHeader(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBadge(icon, color, color.copy(alpha = 0.14f), size = 46.dp, iconSize = 23.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, lineHeight = 20.sp)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp)
        }
        trailing()
    }
}

@Composable
private fun SetupProgressBar(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(500), label = "setupBar")
    Box(modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f))) {
        Box(
            Modifier.fillMaxWidth(animated.coerceAtLeast(0.02f)).height(7.dp).clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(color, QiwamColors.extra.lime)))
        )
    }
}

@Composable
private fun GemmaSetupCard(
    supported: Boolean,
    ready: Boolean,
    states: List<ModelFileState>,
    setup: SetupState,
    ramGb: Double
) {
    val extra = QiwamColors.extra
    val primary = MaterialTheme.colorScheme.primary
    val total = states.sumOf { it.spec.sizeBytes }
    val done = states.sumOf { if (it.status == DownloadStatus.COMPLETED) it.spec.sizeBytes else it.downloadedBytes.coerceIn(0L, it.spec.sizeBytes) }
    val percent = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
    val active = setup.busy || states.any { it.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING, DownloadStatus.PREPARING, DownloadStatus.QUEUED) }
    val failed = states.any { it.status == DownloadStatus.FAILED } || setup.storageError != null
    val paused = states.any { it.status == DownloadStatus.PAUSED }
    val waitingWifi = setup.waitingForWifi || states.any { it.status == DownloadStatus.WAITING_WIFI }
    val errorText = setup.storageError ?: states.firstNotNullOfOrNull { it.error }

    QiwamCard(
        Modifier.fillMaxWidth(),
        containerColor = if (ready) extra.success.copy(alpha = 0.055f) else MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(14.dp),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ModelHeader(
                icon = Icons.Rounded.Psychology, color = extra.protein,
                title = "Gemma 4 E2B — فهم صور الطعام والنصوص",
                subtitle = "Google • Apache-2.0 • 3.91 GB"
            ) {
                when {
                    !supported -> ModelChip("غير مطلوب", extra.warning, Icons.Rounded.Info)
                    ready -> ModelChip("جاهز", extra.success, Icons.Rounded.CheckCircle)
                    failed -> ModelChip("تعذّر", MaterialTheme.colorScheme.error, Icons.Rounded.ErrorOutline)
                    waitingWifi -> ModelChip("بانتظار Wi-Fi", extra.warning, Icons.Rounded.Wifi)
                    active -> ModelChip("$percent%", primary, Icons.Rounded.CloudDownload)
                    paused -> ModelChip("متوقف", extra.warning, Icons.Rounded.Pause)
                    else -> ModelChip("في الانتظار", MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (!supported) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(extra.warning.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Info, null, tint = extra.warning, modifier = Modifier.size(17.dp))
                    Text(
                        "ذاكرة هاتفك ${String.format(Locale.US, "%.1f", ramGb)} GB — نموذج Gemma يحتاج 6GB فأكثر، لذلك لن يُنزَّل على هذا الجهاز. " +
                            "ستعمل الخطة الغذائية والإدخال اليدوي والوصف النصي والمدرب المعرفي ونموذج الصوت بشكل طبيعي.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp, modifier = Modifier.weight(1f)
                    )
                }
            } else {
                if (!ready) {
                    SetupProgressBar(progress = percent / 100f, color = if (failed) MaterialTheme.colorScheme.error else primary)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${ModelFileState.mbLabel(done)} من ${ModelFileState.mbLabel(total)}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        val detail = listOfNotNull(
                            setup.speedLabel.takeIf { active && it.isNotBlank() },
                            setup.etaLabel.takeIf { active && it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(
                            detail.ifBlank { if (ready) "مكتمل" else "$percent%" },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (failed) MaterialTheme.colorScheme.error else primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                // مكوّنات النموذج (نموذج اللغة + المشفّر البصري)
                states.forEach { st ->
                    val isDone = st.status == DownloadStatus.COMPLETED
                    val label = if (st.spec.kind == "vlm_mmproj") "المشفّر البصري (mmproj)" else "نموذج اللغة والرؤية"
                    val color = when (st.status) {
                        DownloadStatus.COMPLETED -> extra.success
                        DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                        DownloadStatus.PAUSED, DownloadStatus.WAITING_WIFI -> extra.warning
                        else -> primary
                    }
                    val stateLabel = when (st.status) {
                        DownloadStatus.COMPLETED -> "جاهز"
                        DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING -> "${st.percent}%"
                        DownloadStatus.PREPARING -> "تجهيز ${st.percent}%"
                        DownloadStatus.QUEUED -> "في الانتظار"
                        DownloadStatus.PAUSED -> "متوقف ${st.percent}%"
                        DownloadStatus.WAITING_WIFI -> "بانتظار Wi-Fi"
                        DownloadStatus.FAILED -> "فشل"
                        else -> if (st.downloadedBytes > 0) "جزئي ${st.percent}%" else "غير منزَّل"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload, null, tint = color, modifier = Modifier.size(14.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Text("${ModelFileState.mbLabel(st.spec.sizeBytes)} • $stateLabel", style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
                        }
                        if (st.status == DownloadStatus.DOWNLOADING || st.status == DownloadStatus.VERIFYING || st.status == DownloadStatus.PAUSED) {
                            SetupProgressBar(progress = st.progress, color = color)
                        }
                    }
                }
                if (failed && !errorText.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                        Text(errorText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f), lineHeight = 16.sp)
                    }
                }
                if (waitingWifi && !ready) {
                    Text(
                        "خيار «Wi-Fi فقط» مفعّل — سيبدأ التنزيل تلقائياً فور الاتصال بشبكة Wi-Fi.",
                        style = MaterialTheme.typography.labelSmall, color = extra.warning, lineHeight = 16.sp
                    )
                }
                if (!ready && !failed && !waitingWifi && !active && paused) {
                    Text(
                        "يمكنك متابعة التنزيل في أي وقت — الجزء المنزَّل محفوظ ولن يُعاد تحميله.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SegSetupCard(state: ModelFileState?, onRetry: () -> Unit) {
    val extra = QiwamColors.extra
    val ready = state?.status == DownloadStatus.COMPLETED
    val failed = state?.status == DownloadStatus.FAILED
    QiwamCard(
        Modifier.fillMaxWidth(),
        containerColor = if (ready) extra.success.copy(alpha = 0.055f) else MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(14.dp),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ModelHeader(
                icon = Icons.Rounded.GridView, color = extra.water,
                title = "FoodSeg103 — تقسيم مناطق الطعام",
                subtitle = "مدمج داخل التطبيق • 27.6 MB • لا يحتاج تنزيلاً"
            ) {
                when {
                    ready -> ModelChip("جاهز", extra.success, Icons.Rounded.CheckCircle)
                    failed -> ModelChip("تعذّر", MaterialTheme.colorScheme.error, Icons.Rounded.ErrorOutline)
                    else -> ModelChip("يُجهَّز تلقائياً", MaterialTheme.colorScheme.primary)
                }
            }
            when {
                ready -> Text(
                    "يُفعّل تقسيم مناطق الطعام تلقائياً في تحليل الصور — جاهز من أول تشغيل دون إنترنت.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                )
                failed -> {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                        Text(state?.error ?: "تعذّر تجهيز النموذج المدمج.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f), lineHeight = 16.sp)
                    }
                    Surface(onClick = onRetry, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Rounded.Refresh, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text("إعادة محاولة التجهيز", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                else -> {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    )
                    Text(
                        "جارٍ نسخ النموذج المدمج إلى مساحة التطبيق — لمرة واحدة فقط دون إنترنت.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun WhisperSetupCard(speech: SpeechModelState, onStart: () -> Unit) {
    val extra = QiwamColors.extra
    val primary = MaterialTheme.colorScheme.primary
    val ready = speech.ready
    val downloading = speech.status == SpeechModelStatus.DOWNLOADING
    val failed = speech.status == SpeechModelStatus.ERROR
    val paused = speech.status == SpeechModelStatus.PAUSED
    val partial = !ready && !downloading && speech.downloadedBytes > 0L
    val statusColor by animateColorAsState(
        when {
            ready -> extra.success
            failed -> MaterialTheme.colorScheme.error
            paused -> extra.warning
            else -> primary
        }, tween(300), label = "whisperStatusColor"
    )
    QiwamCard(
        Modifier.fillMaxWidth(),
        containerColor = if (ready) extra.success.copy(alpha = 0.055f) else MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(14.dp),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ModelHeader(
                icon = Icons.Rounded.Mic, color = extra.fat,
                title = "Whisper Small — تحويل الصوت إلى نص",
                subtitle = "OpenAI whisper.cpp • MIT • 190 MB"
            ) {
                when {
                    ready -> ModelChip("جاهز", extra.success, Icons.Rounded.CheckCircle)
                    downloading -> ModelChip("${speech.percent}%", primary, Icons.Rounded.CloudDownload)
                    failed -> ModelChip("تعذّر", MaterialTheme.colorScheme.error, Icons.Rounded.ErrorOutline)
                    paused || partial -> ModelChip("متوقف", extra.warning, Icons.Rounded.Pause)
                    else -> ModelChip("في الانتظار", MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (ready) {
                Text(
                    "الإدخال الصوتي مفعّل الآن — اضغط الميكروفون في «إضافة وجبة» وتحدّث براحتك.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                )
            } else {
                if (downloading || partial) {
                    SetupProgressBar(progress = speech.progress, color = statusColor)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${speech.downloadedLabel} من ${speech.totalLabel}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            listOfNotNull(speech.speedLabel.takeIf { downloading && it.isNotBlank() }, "${speech.percent}%").joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (failed && !speech.error.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                        Text(speech.error ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f), lineHeight = 16.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "190 MB فقط — يفعّل وصف وجبتك بالصوت محلياً ودون إنترنت، ويُستأنف تلقائياً عند إعادة الفتح.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp, modifier = Modifier.weight(1f)
                    )
                    if (!downloading) {
                        Surface(
                            onClick = onStart,
                            shape = RoundedCornerShape(50),
                            color = if (failed) MaterialTheme.colorScheme.error.copy(alpha = 0.12f) else primary.copy(alpha = 0.12f)
                        ) {
                            Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(if (failed) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow, null, tint = if (failed) MaterialTheme.colorScheme.error else primary, modifier = Modifier.size(14.dp))
                                Text(
                                    when {
                                        failed -> "إعادة المحاولة"
                                        paused || partial -> "متابعة"
                                        else -> "تنزيل الآن"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (failed) MaterialTheme.colorScheme.error else primary,
                                    fontWeight = FontWeight.Bold, maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
