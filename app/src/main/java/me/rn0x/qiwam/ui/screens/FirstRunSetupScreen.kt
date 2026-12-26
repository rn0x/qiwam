package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.ai.DownloadStatus
import me.rn0x.qiwam.ai.SpeechModelStatus
import me.rn0x.qiwam.domain.onboarding.SetupFlow
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors

/**
 * شاشة «تجهيز الذكاء المحلي» (المرحلة 52): نسخة داخل التطبيق من لوحة تجهيز النماذج
 * (Gemma 4 E2B + FoodSeg103 المدمج + Whisper للصوت). تُفتح من مسار Routes.SETUP مع زر رجوع،
 * وتعرض نفس البطاقات والتقدم والتحكم الموجودة في خطوة النماذج ضمن رحلة التهيئة.
 */
@Composable
fun FirstRunSetupScreen(
    vm: QiwamViewModel,
    onDone: () -> Unit,
    onSkip: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    val setup by vm.setupState.collectAsStateWithLifecycle()
    val files by vm.modelFileStates.collectAsStateWithLifecycle()
    val speech by vm.speechModelState.collectAsStateWithLifecycle()
    val finishing by vm.finishingSetup.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra

    val gemmaSupported = setup.advice.supported
    val gemmaReady = setup.allDone && setup.totalBytes > 0
    val modelsReady = SetupFlow.requiredModelsReady(gemmaSupported, gemmaReady, speech.ready)
    val anyActive = setup.busy || speech.status == SpeechModelStatus.DOWNLOADING ||
        files.any { it.status == DownloadStatus.PREPARING || it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.VERIFYING }
    val hasFailed = setup.storageError != null || speech.status == SpeechModelStatus.ERROR ||
        files.any { it.status == DownloadStatus.FAILED }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).navigationBarsPadding()
    ) {
        if (onBack != null) {
            QiwamTopBar(
                title = "تجهيز الذكاء المحلي",
                subtitle = "نماذج قِوام المحلية — على جهازك",
                onBack = onBack
            )
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                me.rn0x.qiwam.ui.components.QiwamWordmark(logoSize = 40.dp, subtitle = true)
            }
        }

        Box(Modifier.weight(1f)) {
            ModelSetupPanel(vm = vm, autoStart = true, showHeader = onBack == null)
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                modelsReady -> {
                    PrimaryButton(
                        text = if (onBack != null) "جاهز — العودة إلى التطبيق" else "ابدأ استخدام قِوام",
                        onClick = { vm.finishOnboarding(); onDone() },
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.CheckCircle,
                        container = extra.success,
                        loading = finishing
                    )
                }
                anyActive -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("إيقاف مؤقت", { vm.pauseOnboardingModels() }, Modifier.weight(1f), icon = Icons.Rounded.Pause)
                        if (onSkip != null && onBack == null) {
                            SecondaryButton("لاحقاً", { onSkip() }, Modifier.weight(1f))
                        }
                    }
                }
                else -> {
                    PrimaryButton(
                        text = if (hasFailed) "إعادة المحاولة" else "متابعة التنزيل",
                        onClick = { vm.startOnboardingModels() },
                        modifier = Modifier.fillMaxWidth(),
                        icon = if (hasFailed) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow
                    )
                    if (onSkip != null && onBack == null) {
                        SecondaryButton("لاحقاً — أكمل من الإعدادات", onSkip, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
