package me.rn0x.qiwam.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.domain.onboarding.SetupDraft
import me.rn0x.qiwam.domain.onboarding.SetupFlow
import me.rn0x.qiwam.domain.onboarding.SetupStep
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.ModelDownloadPill
import me.rn0x.qiwam.ui.components.OnboardingBackdrop
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamWordmark
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors

/**
 * رحلة التهيئة الأولى (المرحلة 52): شاشة واحدة متكاملة من 6 خطوات:
 * الاستقبال ← الصلاحيات ← بياناتك ← هدفك ونمط حياتك ← تجهيز النماذج (Gemma + FoodSeg + Whisper) ← الجاهزية.
 *
 * - تُحفظ الخطوة الحالية ومسودة الإدخال محلياً (DataStore) فيكمل المستخدم من حيث توقف بعد إغلاق التطبيق.
 * - لا يدخل المستخدم التطبيق الرئيسي (MainScaffold) إلا بعد اكتمال الإعداد: الملف الشخصي + الصلاحيات + النماذج.
 * - لا يمكن تجاوز خطوة النماذج قبل اكتمال Whisper وGemma (أو تعذّر Gemma على جهاز بذاكرة أقل من 6GB).
 */
@Composable
fun OnboardingScreen(vm: QiwamViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val setup by vm.setupState.collectAsStateWithLifecycle()
    val speech by vm.speechModelState.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val finishing by vm.finishingSetup.collectAsStateWithLifecycle()

    val gemmaSupported = setup.advice.supported
    val gemmaReady = setup.allDone && setup.totalBytes > 0
    val modelsReady = SetupFlow.requiredModelsReady(gemmaSupported, gemmaReady, speech.ready)

    val savedProfile = profile
    val initialDraft = remember {
        settings.setupDraft ?: savedProfile?.let { SetupDraft.fromProfile(it) } ?: SetupDraft()
    }
    var draft by remember { mutableStateOf(initialDraft) }
    val initialStep = remember {
        SetupFlow.resolveStartStep(
            savedStep = settings.setupStep,
            onboardingDone = settings.onboardingDone,
            setupCompleted = settings.setupCompleted,
            modelsReady = modelsReady,
            hasDraftProfile = initialDraft.toProfileOrNull() != null
        ) ?: SetupStep.WELCOME
    }
    var step by rememberSaveable { mutableStateOf(initialStep) }
    var error by remember { mutableStateOf<String?>(null) }
    var savingProfile by remember { mutableStateOf(false) }

    // حفظ المسودة تلقائياً أثناء الكتابة (مع مهلة قصيرة داخل ViewModel)
    LaunchedEffect(draft) {
        if (step == SetupStep.PROFILE || step == SetupStep.LIFESTYLE || step == SetupStep.MODELS) {
            vm.saveSetupDraftDebounced(draft)
        }
    }
    // استكمال المسودة من الملف الشخصي المحفوظ (لمن كان في خطوة النماذج من نسخة سابقة)
    LaunchedEffect(profile) {
        val saved = profile
        if (saved != null && draft.toProfileOrNull() == null) {
            draft = SetupDraft.fromProfile(saved)
        }
    }
    LaunchedEffect(step) { error = null }

    fun persistStep(next: Int) {
        error = null
        step = next
        vm.saveSetupDraftNow(draft)
        vm.setSetupStep(next)
    }
    fun goBack() {
        if (step > SetupStep.WELCOME) persistStep(step - 1)
    }
    BackHandler(enabled = step > SetupStep.WELCOME) { goBack() }

    val hasBack = step > SetupStep.WELCOME
    val state = CommunityUiState(
        hasBack = hasBack,
        nextLabel = when (step) {
            SetupStep.WELCOME -> "ابدأ رحلتي"
            SetupStep.PERMISSIONS -> "متابعة"
            SetupStep.PROFILE -> "التالي"
            SetupStep.LIFESTYLE -> "حفظ والمتابعة"
            SetupStep.MODELS -> if (modelsReady) "متابعة" else "متابعة في الخلفية"
            else -> "ابدأ رحلتي الآن"
        },
        nextIcon = when (step) {
            SetupStep.WELCOME -> Icons.AutoMirrored.Rounded.ArrowForward
            SetupStep.FINISH -> Icons.Rounded.AutoAwesome
            else -> null
        },
        nextEnabled = when (step) {
            SetupStep.LIFESTYLE -> !savingProfile
            else -> true
        },
        loading = savingProfile || (step == SetupStep.FINISH && finishing),
        note = when {
            step == SetupStep.MODELS && !modelsReady ->
                "يمكنك المتابعة الآن واستخدام قِوام مباشرة — يستمر تجهيز النماذج في الخلفية مع مؤشر تقدّم عائم أعلى الشاشة، وتقدمك محفوظ تلقائياً."
            step == SetupStep.MODELS ->
                "كل النماذج جاهزة — اضغط «متابعة» لإكمال رحلتك."
            step == SetupStep.FINISH -> "بالضغط على الزر تُنشأ خطتك الغذائية وتُحفظ بياناتك، ثم تنتقل إلى قِوام."
            else -> null
        },
        onNext = onNext@{
            when (step) {
                SetupStep.WELCOME -> persistStep(SetupStep.PERMISSIONS)
                SetupStep.PERMISSIONS -> persistStep(SetupStep.PROFILE)
                SetupStep.PROFILE -> {
                    val msg = draft.validateBasics()
                    if (msg != null) error = msg else persistStep(SetupStep.LIFESTYLE)
                }
                SetupStep.LIFESTYLE -> {
                    val msg = draft.validateAll()
                    val p = draft.toProfileOrNull()
                    if (msg != null || p == null) {
                        error = msg ?: "راجع بياناتك ثم أعد المحاولة"
                    } else if (!savingProfile) {
                        error = null
                        savingProfile = true
                        vm.saveOnboardingProfile(p, draft, onSaved = {
                            savingProfile = false
                            persistStep(SetupStep.MODELS)
                        }, onFailed = { failed ->
                            savingProfile = false
                            error = failed
                        })
                    }
                }
                SetupStep.MODELS -> {
                    // يُسمح بالمتابعة أثناء التنزيل — يستمر التجهيز في الخلفية ويظهر المؤشر العائم.
                    persistStep(SetupStep.FINISH)
                }
                SetupStep.FINISH -> {
                    if (draft.toProfileOrNull() == null && profile == null) {
                        error = "أكمل بياناتك الشخصية أولاً"
                    } else if (!finishing) {
                        vm.finishOnboarding()
                    }
                }
            }
        }
    )

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        OnboardingBackdrop(Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            OnboardingHeader(step = step)

            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally(tween(320)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally(tween(230)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(170)))
                    },
                    label = "onboardingStep"
                ) { current ->
                    when (current) {
                        SetupStep.WELCOME -> OnboardingWelcomeStep()
                        SetupStep.PERMISSIONS -> OnboardingPermissionsStep()
                        SetupStep.PROFILE -> OnboardingProfileStep(draft) { draft = it }
                        SetupStep.LIFESTYLE -> OnboardingLifestyleStep(draft) { draft = it }
                        SetupStep.MODELS -> OnboardingModelsStep(vm)
                        SetupStep.FINISH -> OnboardingFinishStep(
                            profile = profile, draft = draft, gemmaSupported = gemmaSupported,
                            modelsReady = modelsReady
                        )
                        else -> Unit
                    }
                }
            }

            OnboardingFooter(
                hasBack = hasBack,
                error = error,
                state = state,
                onBack = { goBack() }
            )
        }
        // مؤشر عائم صغير يظهر أثناء تجهيز النماذج في الخلفية (خطوة النماذج نفسها تعرض اللوحة الكاملة)
        if (step != SetupStep.MODELS) {
            ModelDownloadPill(
                vm = vm,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 2.dp)
            )
        }
    }
}

/** حالة شريط التنقل السفلي في شاشة التهيئة. */
private data class CommunityUiState(
    val hasBack: Boolean,
    val nextLabel: String,
    val nextIcon: androidx.compose.ui.graphics.vector.ImageVector?,
    val nextEnabled: Boolean,
    val loading: Boolean,
    val note: String?,
    val onNext: () -> Unit
)

@Composable
private fun OnboardingHeader(step: Int) {
    val extra = QiwamColors.extra
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            QiwamWordmark(logoSize = 38.dp, subtitle = false)
            if (step > SetupStep.WELCOME && step < SetupStep.DONE) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(extra.softSurface).padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    Text(
                        "الخطوة ${step + 1} من ${SetupStep.COUNT} • ${SetupStep.title(step)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (step > SetupStep.WELCOME) {
            Spacer(Modifier.height(12.dp))
            OnboardingStepBar(step = step)
        }
    }
}

@Composable
private fun OnboardingStepBar(step: Int) {
    val primary = MaterialTheme.colorScheme.primary
    val extra = QiwamColors.extra
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until SetupStep.COUNT) {
            val done = i < step
            val current = i == step
            val height = if (current) 8.dp else 6.dp
            Box(
                Modifier.weight(if (current) 1.6f else 1f).height(height).clip(RoundedCornerShape(50))
                    .background(
                        when {
                            done -> Brush.horizontalGradient(listOf(primary, primary.copy(alpha = 0.75f)))
                            current -> Brush.horizontalGradient(listOf(primary, extra.lime))
                            else -> Brush.horizontalGradient(listOf(extra.cardBorder, extra.cardBorder))
                        }
                    )
            )
        }
    }
}

@Composable
private fun OnboardingFooter(
    hasBack: Boolean,
    error: String?,
    state: CommunityUiState,
    onBack: () -> Unit
) {
    val extra = QiwamColors.extra
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        state.note?.let { note ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(RoundedCornerShape(14.dp))
                    .background(extra.softSurface).padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp, modifier = Modifier.weight(1f))
            }
        }
        error?.let { msg ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.10f)).padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f), lineHeight = 16.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (hasBack) {
                SecondaryButton(
                    text = "السابق",
                    onClick = onBack,
                    modifier = Modifier.weight(0.36f),
                    enabled = !state.loading
                )
            }
            PrimaryButton(
                text = state.nextLabel,
                onClick = state.onNext,
                modifier = Modifier.weight(1f),
                enabled = state.nextEnabled,
                icon = state.nextIcon,
                loading = state.loading
            )
        }
    }
}
