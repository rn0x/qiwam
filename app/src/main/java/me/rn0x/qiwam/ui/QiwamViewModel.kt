package me.rn0x.qiwam.ui

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.QiwamApp
import me.rn0x.qiwam.ai.AnalyzeOptions
import me.rn0x.qiwam.ai.CoachAgent
import me.rn0x.qiwam.ai.CoachEngine
import me.rn0x.qiwam.ai.CoachSnapshot
import me.rn0x.qiwam.ai.CoachTextGenerator
import me.rn0x.qiwam.ai.FoodAnalysis
import me.rn0x.qiwam.ai.ModelDownloadManager
import me.rn0x.qiwam.ai.ModelFileState
import me.rn0x.qiwam.ai.PortionSizeChoice
import me.rn0x.qiwam.ai.SetupState
import me.rn0x.qiwam.ai.SpeechModelManager
import me.rn0x.qiwam.ai.SpeechModelState
import me.rn0x.qiwam.ai.SpeechModelStatus
import me.rn0x.qiwam.ai.VisionResult
import me.rn0x.qiwam.ai.VisionStatus
import me.rn0x.qiwam.ai.VlmBridge
import me.rn0x.qiwam.ai.VoiceRecorder
import me.rn0x.qiwam.ai.WhisperBridge
import me.rn0x.qiwam.domain.ai.MealTextParser
import me.rn0x.qiwam.domain.ai.ParsedMeal
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.core.util.ImageStore
import me.rn0x.qiwam.data.preferences.ReminderSettings
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.domain.ai.IngredientLibrary
import me.rn0x.qiwam.domain.ai.MealEstimate
import me.rn0x.qiwam.domain.ai.NutritionDb
import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.ai.PortionEstimator
import me.rn0x.qiwam.domain.body.ActivityGoals
import me.rn0x.qiwam.domain.body.BodyAnalytics
import me.rn0x.qiwam.domain.body.WeightForecast
import me.rn0x.qiwam.domain.gamification.DailyAggregate
import me.rn0x.qiwam.domain.gamification.Gamification
import me.rn0x.qiwam.domain.gamification.GamificationInput
import me.rn0x.qiwam.domain.model.Achievement
import me.rn0x.qiwam.domain.model.AnalyzedMeal
import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.domain.model.ChatMessage
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.domain.model.Exercise
import me.rn0x.qiwam.domain.model.Food
import me.rn0x.qiwam.domain.model.GamificationState
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealHistory
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.model.NutritionPlan
import me.rn0x.qiwam.domain.model.Product
import me.rn0x.qiwam.domain.model.ProductOrigin
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WaterLog
import me.rn0x.qiwam.domain.model.WorkoutLog
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.model.WorkoutSet
import me.rn0x.qiwam.domain.nutrition.DietPlanner
import me.rn0x.qiwam.domain.nutrition.DietRequest
import me.rn0x.qiwam.domain.nutrition.HybridPlanAdvisor
import me.rn0x.qiwam.domain.nutrition.MealTableMeal
import me.rn0x.qiwam.domain.nutrition.MealTableVariation
import me.rn0x.qiwam.domain.nutrition.MealTablesData
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import me.rn0x.qiwam.domain.onboarding.SetupDraft
import me.rn0x.qiwam.domain.onboarding.SetupFlow
import me.rn0x.qiwam.domain.onboarding.SetupStep
import me.rn0x.qiwam.reports.DayCardTargets
import me.rn0x.qiwam.reports.MealShareStyle
import me.rn0x.qiwam.reports.PdfReportData
import me.rn0x.qiwam.reports.ReportDay
import me.rn0x.qiwam.reports.ShareAchievementData
import me.rn0x.qiwam.reports.ShareMealData
import me.rn0x.qiwam.reports.ShareMealItem
import me.rn0x.qiwam.reports.ShareStepsData
import me.rn0x.qiwam.reports.ShareWeightData
import me.rn0x.qiwam.services.ActivityNotificationData
import me.rn0x.qiwam.services.NotificationHelper
import me.rn0x.qiwam.services.ReminderScheduler
import me.rn0x.qiwam.services.StepCounterService
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
}

data class ShareCardUi(val file: File, val title: String)

data class MealAnalysisUiState(
    val analyzing: Boolean = false,
    val imagePath: String? = null,
    val analysis: FoodAnalysis? = null,
    val error: String? = null,
    val saved: Boolean = false,
    val needsSetup: Boolean = false,
    val stage: String = "",
    val elapsedMs: Long = 0L,
    /** معرّف الوجبة في «سجل الوجبات» إن كانت محفوظة (يُحدَّث تلقائياً عند تعديل النتيجة). */
    val historyId: Long? = null,
    /** نوع الوجبة المقترح من نص المستخدم/الصوت (مثل «فطوري…») — null للصور. */
    val mealTypeHint: MealType? = null
)

/** حالة إدخال الوجبة بالصوت (Phase 42): التسجيل ثم التحويل المحلي إلى نص. */
data class SpeechUiState(
    val recording: Boolean = false,
    val transcribing: Boolean = false,
    val elapsedMs: Long = 0L,
    val level: Float = 0f,
    val lastTranscript: String = "",
    val error: String? = null
)

/** حالة الفهم الأدق لوصف الوجبة بـ Gemma المحلي (Phase 44). */
data class TextRefineUiState(
    val running: Boolean = false,
    val stage: String = "",
    val lastInfo: String = ""
)

data class HybridPlanUiState(
    val running: Boolean = false,
    val stage: String = "",
    val doneRequests: Int = 0,
    val totalRequests: Int = 0,
    val report: String = "",
    val usedHybrid: Boolean = false
)

data class WorkoutSetInput(val weightKg: Double, val reps: Int, val completed: Boolean)
data class WorkoutExerciseInput(val exerciseId: String, val name: String, val met: Double, val sets: List<WorkoutSetInput>)

/** نتيجة صفحة من مكتبة المنتجات المدمجة: العناصر + الإجمالي (عند أول صفحة) + علم الفشل. */
data class CatalogPage(
    val items: List<Product> = emptyList(),
    val total: Int = -1,
    val failed: Boolean = false
)

private data class DailyCore(val meals: List<MealEntry>, val water: List<WaterLog>, val activities: List<DailyActivity>)
private data class DailyExtras(val workouts: List<WorkoutLog>, val body: List<BodyMetric>, val plan: me.rn0x.qiwam.domain.nutrition.DietPlan?, val chat: List<ChatMessage>)

class QiwamViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as QiwamApp
    private val container = app.container
    private val repo = container.repository
    val modelDownloadManager: ModelDownloadManager = container.modelDownloadManager
    val setupState: StateFlow<SetupState> = container.modelDownloadManager.setup
    val modelFileStates: StateFlow<List<ModelFileState>> = container.modelDownloadManager.fileStates
    val healthManager = container.healthConnectManager

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val settings = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, me.rn0x.qiwam.data.preferences.AppSettings())
    /** هدف الخطوات اليومي المُعدَّل من صفحة «تقدّمي» (1,000–50,000، افتراضي 8,000). */
    val stepGoal: StateFlow<Int> = repo.settings
        .map { ActivityGoals.normalizeGoal(it.stepGoal) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ActivityGoals.DEFAULT_STEP_GOAL)
    val profile: StateFlow<UserProfile?> = repo.profile.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val foods: StateFlow<List<Food>> = repo.foods.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val exercises: StateFlow<List<Exercise>> = repo.exercises.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val plans: StateFlow<List<WorkoutPlan>> = repo.plans.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val products: StateFlow<List<Product>> = repo.products.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** معلومات مكتبة المنتجات الغذائية المدمجة (العدد الإجمالي والفئات وأعدادها). */
    val catalogMeta = MutableStateFlow(me.rn0x.qiwam.data.catalog.CatalogMeta())
    val catalogCategories = MutableStateFlow<List<me.rn0x.qiwam.data.catalog.CatalogCategory>>(emptyList())
    val catalogAvailable = MutableStateFlow(true)
    val meals: StateFlow<List<MealEntry>> = repo.meals.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val waterLogs: StateFlow<List<WaterLog>> = repo.waterLogs.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val activities: StateFlow<List<DailyActivity>> = repo.activities.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val bodyMetrics: StateFlow<List<BodyMetric>> = repo.bodyMetrics.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val workoutLogs: StateFlow<List<WorkoutLog>> = repo.workoutLogs.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val workoutSets: StateFlow<List<WorkoutSet>> = repo.workoutSets.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val chat: StateFlow<List<ChatMessage>> = repo.chat.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val dietPlan = repo.dietPlan.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** سجل الوجبات المحلّلة المحفوظة (مع الصور والتاريخ) — الأحدث أولاً. */
    val analyzedMeals: StateFlow<List<AnalyzedMeal>> =
        repo.analyzedMeals.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** مكتبة التدريب المرجعية (العضلات، المعدات، التمارين، المصطلحات، الإحماء، النصائح) — من assets دون إنترنت. */
    private val _training = MutableStateFlow(me.rn0x.qiwam.domain.training.TrainingCatalogData())
    val training: StateFlow<me.rn0x.qiwam.domain.training.TrainingCatalogData> = _training.asStateFlow()

    /** أيام الخطة الحالية التي سبق إضافتها إلى يوميات اليوم (لمنع التكرار). */
    private val _addedPlanDays = MutableStateFlow<Set<Int>>(emptySet())
    val addedPlanDays: StateFlow<Set<Int>> = _addedPlanDays.asStateFlow()

    val todayKey = MutableStateFlow(DateKeys.today())

    val plan: StateFlow<NutritionPlan?> = profile
        .combine(MutableStateFlow(Unit)) { p, _ -> p?.let { NutritionCalculator.calculate(it) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val todayMeals: StateFlow<List<MealEntry>> = meals.combine(todayKey) { list, key -> list.filter { it.date == key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val todayWater: StateFlow<List<WaterLog>> = waterLogs.combine(todayKey) { list, key -> list.filter { it.date == key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val todayActivity: StateFlow<DailyActivity> = activities.combine(todayKey) { list, key -> list.firstOrNull { it.date == key } ?: DailyActivity(key) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DailyActivity(DateKeys.today()))
    val todayWorkouts: StateFlow<List<WorkoutLog>> = workoutLogs.combine(todayKey) { list, key -> list.filter { it.date == key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** هدف الماء اليومي = الماء الأساسي حسب الوزن والنشاط + ماء التمارين المسجّلة اليوم */
    val todayWaterGoal: StateFlow<Int> = combine(plan, todayWorkouts) { pl, workouts ->
        if (pl == null) 2500
        else pl.waterMl + NutritionCalculator.exerciseWaterBonus(workouts.sumOf { it.durationMin.coerceAtLeast(0) })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 2500)

    val forecast: StateFlow<WeightForecast?> = combine(bodyMetrics, profile, plan) { metrics, p, pl ->
        if (p != null && pl != null) BodyAnalytics.forecast(metrics, p, pl) else null
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val gamification: StateFlow<GamificationState?> = combine(
        combine(meals, waterLogs, activities) { m, w, a -> DailyCore(m, w, a) },
        combine(workoutLogs, bodyMetrics, dietPlan, chat) { wl, bm, dp, ch -> DailyExtras(wl, bm, dp, ch) }
    ) { core, extra ->
        val dates = buildSet {
            core.meals.forEach { add(it.date) }; core.water.forEach { add(it.date) }
            core.activities.forEach { add(it.date) }; extra.workouts.forEach { add(it.date) }
            extra.body.forEach { add(it.date) }
        }
        val daily = dates.map { date ->
            DailyAggregate(
                date = date,
                mealsCount = core.meals.count { it.date == date },
                waterMl = core.water.filter { it.date == date }.sumOf { it.amountMl },
                steps = core.activities.firstOrNull { it.date == date }?.steps ?: 0,
                workoutCount = extra.workouts.count { it.date == date },
                bodyMetricCount = extra.body.count { it.date == date },
                hasPhoto = extra.body.any { it.date == date && it.photoPath != null }
            )
        }
        Gamification.evaluate(
            GamificationInput(
                daily = daily,
                totalMeals = core.meals.size,
                totalWorkouts = extra.workouts.size,
                totalBodyMetrics = extra.body.size,
                photosCount = extra.body.count { it.photoPath != null },
                planGenerated = extra.plan != null,
                userChatMessages = extra.chat.count { it.role == "user" }
            )
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val analysisState = MutableStateFlow(MealAnalysisUiState())
    private var analysisJob: Job? = null
    val analysisOptions = MutableStateFlow(AnalyzeOptions())

    // ===== إدخال الوجبة بالوصف النصي والصوت (Phase 41/42) =====
    /** مدير تنزيل نموذج تحويل الصوت المحلي (Whisper Small — يُنزَّل مرة واحدة). */
    val speechModel: SpeechModelManager = container.speechModelManager
    val speechModelState: StateFlow<SpeechModelState> = container.speechModelManager.state
    private val _speechState = MutableStateFlow(SpeechUiState())
    val speechState: StateFlow<SpeechUiState> = _speechState.asStateFlow()
    private var voiceRecorder: VoiceRecorder? = null
    private var voiceTicker: Job? = null
    private var voiceTranscribeJob: Job? = null
    private var whisperSession: WhisperBridge.Session? = null
    private val whisperMutex = Mutex()
    private val _pendingAddMeal = MutableStateFlow<MealType?>(null)
    val pendingAddMeal: StateFlow<MealType?> = _pendingAddMeal.asStateFlow()
    private val _textRefineState = MutableStateFlow(TextRefineUiState())
    val textRefineState: StateFlow<TextRefineUiState> = _textRefineState.asStateFlow()
    private var textRefineJob: Job? = null
    /** آخر نص وصف استُخدم لتحليل وجبة (نصاً أو بعد تفريغ الصوت) — لتحسين الفهم لاحقاً بـ Gemma. */
    private val _lastMealText = MutableStateFlow("")
    val lastMealText: StateFlow<String> = _lastMealText.asStateFlow()

    /** حالة التحسين الهجين بالذكاء المحلي (Gemma يقترح أسماء والمولّد الحتمي يتحقق ويحسب). */
    private val _hybridPlanState = MutableStateFlow(HybridPlanUiState())
    val hybridPlanState: StateFlow<HybridPlanUiState> = _hybridPlanState.asStateFlow()
    private var hybridJob: Job? = null

    /** قاعدة الغذاء الموحّدة (9,141 عنصراً) لمكتبة إضافة المكوّنات — تُحمّل وتُفهرس في الخلفية. */
    private val _nutritionDb = MutableStateFlow<NutritionDb?>(null)
    val nutritionDb: StateFlow<NutritionDb?> = _nutritionDb.asStateFlow()

    /** جداول التغذية المحسوبة (ثابتة من assets — قراءة فقط، تعمل دون إنترنت). */
    val mealTables: MealTablesData get() = container.mealTables
    val shareCard = MutableStateFlow<ShareCardUi?>(null)
    val reportFile = MutableStateFlow<File?>(null)
    val reportGenerating = MutableStateFlow(false)
    val coachTyping = MutableStateFlow(false)
    /** مرحلة المدرب الذكي أثناء الرد («أقرأ بياناتك…»، «أفكّر مع Gemma…»). */
    val coachStage = MutableStateFlow("")
    /** وضع التفكير العميق (جولتان: تحليل داخلي ثم صياغة الرد) — افتراضي مفعّل عند توفر Gemma. */
    val coachDeepThinking = MutableStateFlow(true)
    /** هل نموذج Gemma 4 E2B المحلي مكتمل وجاهز للردود الذكية؟ */
    val coachGemmaReady = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            runCatching { repo.ensureSeeded(); modelDownloadManager.refresh() }
        }
        // استئناف تجهيز النماذج تلقائياً في الخلفية عند إعادة فتح التطبيق (بعد حفظ الملف الشخصي)
        // إذا لم تكن جاهزة بعد — حتى لو أكمل المستخدم الإعداد وتصفّح التطبيق أثناء التنزيل.
        viewModelScope.launch {
            runCatching {
                val s = repo.settings.first()
                if ((s.onboardingDone || s.setupCompleted) && !modelsReadyNow()) {
                    startOnboardingModels()
                }
            }
        }
        refreshCatalogInfo()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val db = container.nutritionDb
                IngredientLibrary.warmUp(db)
                db
            }.onSuccess { _nutritionDb.value = it }
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { me.rn0x.qiwam.data.training.TrainingCatalog.load(app) }
                .onSuccess { _training.value = it }
        }
        viewModelScope.launch(Dispatchers.IO) { refreshCoachStatusNow() }
        viewModelScope.launch {
            dietPlan.collect { plan ->
                _addedPlanDays.value = if (plan == null) emptySet() else withContext(Dispatchers.IO) { repo.addedPlanDays(plan.generatedAt) }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(30_000)
                val key = DateKeys.today()
                if (todayKey.value != key) todayKey.value = key
            }
        }
        // مزامنة تلقائية صامتة مع Health Connect (إن كانت الصلاحية ممنوحة) لمطابقة تطبيقات الصحة الكبرى
        // وتعويض أي خطوات فُقدت أثناء توقف الخدمة — لا تفعل شيئاً عند غياب الخدمة أو الصلاحية.
        viewModelScope.launch {
            delay(2_500)
            autoSyncHealthConnect(force = true)
            while (isActive) {
                delay(120_000)
                autoSyncHealthConnect()
            }
        }
    }

    private var lastHealthAutoSyncAt = 0L

    /**
     * مزامنة صامتة مع Health Connect: تقرأ مجموع خطوات اليوم من النظام وتستبدل المسجّل فقط إن كان أكبر
     * (نفس سلوك زر المزامنة اليدوي) — فلا تكرار ولا نقص. مُقيّدة بفاصل زمني لتفادي القراءات المتكررة.
     */
    fun autoSyncHealthConnect(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastHealthAutoSyncAt < HEALTH_SYNC_MIN_INTERVAL_MS) return
        lastHealthAutoSyncAt = now
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (!healthManager.isAvailable()) return@runCatching
                val granted = healthManager.grantedPermissions()
                if (healthManager.readStepsPermission !in granted) return@runCatching
                val steps = healthManager.readTodaySteps() ?: return@runCatching
                if (steps <= 0) return@runCatching
                val date = todayKey.value
                val existing = repo.getActivity(date)?.steps ?: 0
                if (steps > existing) {
                    repo.importHealthSteps(date, steps)
                    publishActivityNotification()
                }
            }
        }
    }

    fun refreshToday() {
        val key = DateKeys.today()
        val changed = todayKey.value != key
        if (changed) {
            todayKey.value = key
            lastHealthAutoSyncAt = 0L
        }
        // عند العودة للتطبيق: مزامنة سريعة مع Health Connect (مقيّدة بفاصل زمني)
        autoSyncHealthConnect(force = changed)
    }

    companion object {
        private const val HEALTH_SYNC_MIN_INTERVAL_MS = 15_000L
    }

    private suspend fun message(text: String) { _events.send(UiEvent.Message(text)) }
    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }.onFailure { message("حدث خطأ: ${it.message ?: "غير معروف"}") }
        }
    }

    // ================= رحلة التهيئة: حفظ التقدم والاستئناف (المرحلة 52) =================
    private var draftSaveJob: Job? = null
    private val _finishingSetup = MutableStateFlow(false)
    val finishingSetup: StateFlow<Boolean> = _finishingSetup.asStateFlow()

    /** حفظ خطوة التهيئة الحالية محلياً ليكمل المستخدم من حيث توقف. */
    fun setSetupStep(step: Int) {
        viewModelScope.launch { runCatching { prefs().setSetupStep(step) } }
    }

    /** حفظ مسودة الإدخال بعد مهلة قصيرة من آخر تغيير حتى لا نُغرق التخزين بكل حرف. */
    fun saveSetupDraftDebounced(draft: SetupDraft) {
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            delay(300)
            runCatching { prefs().saveSetupDraft(draft) }
        }
    }

    /** حفظ فوري للمسودة (عند الانتقال بين الخطوات أو مغادرة الشاشة). */
    fun saveSetupDraftNow(draft: SetupDraft) {
        draftSaveJob?.cancel()
        draftSaveJob = null
        viewModelScope.launch { runCatching { prefs().saveSetupDraft(draft) } }
    }

    private suspend fun persistProfileAndPlan(profile: UserProfile) {
        hybridJob?.cancel()
        repo.ensureSeeded()
        repo.saveProfile(profile)
        if (repo.getBodyMetrics().isEmpty()) {
            repo.addBodyMetric(BodyMetric(date = todayKey.value, weightKg = profile.weightKg))
        }
        val plan = NutritionCalculator.calculate(profile)
        rebuildDietPlan(profile)
        if (repo.getChat().isEmpty()) {
            repo.addChatMessage(
                "assistant", CoachAgent.GENERAL.name,
                "أهلاً ${profile.name.ifBlank { "بك" }} في قِوام!\nأنا مدربك الذكي المحلي. حسبت احتياجك اليومي: ${plan.targetCalories} سعرة، وبروتين ${plan.proteinG} غ، وماء ${plan.waterMl} مل.\nجرّب أن تسألني: «اقترح وجبة» أو «تمرين منزلي سريع» أو «لخّص يومي»."
            )
        }
        prefs().setOnboardingDone(true)
        ReminderScheduler.rescheduleAll(app, prefs().current().reminders)
    }

    // ================= الملف الشخصي والبدء =================
    fun completeOnboarding(profile: UserProfile) = launchAction {
        persistProfileAndPlan(profile)
        prefs().setSetupStep(SetupStep.MODELS)
        message("تم حفظ ملفك الشخصي — أكمل تجهيز النماذج المحلية")
    }

    /** حفظ الملف الشخصي من رحلة التهيئة ثم الانتقال لخطوة النماذج (مع حفظ المسودة للاستئناف). */
    fun saveOnboardingProfile(profile: UserProfile, draft: SetupDraft, onSaved: () -> Unit, onFailed: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                persistProfileAndPlan(profile)
                prefs().saveSetupDraft(draft)
                prefs().setSetupStep(SetupStep.MODELS)
            }.onSuccess { onSaved() }
                .onFailure {
                    val text = "تعذّر حفظ بياناتك: ${it.message ?: "خطأ غير معروف"}"
                    message(text)
                    onFailed(text)
                }
        }
    }

    /** بدء/استكمال تجهيز كل نماذج الإعداد: Gemma (إن كان الجهاز يدعمه) + FoodSeg المدمج + Whisper الصوتي. */
    fun startOnboardingModels() {
        runCatching { refreshSetup() }
        runCatching { refreshSpeechModel() }
        val st = setupState.value
        if (st.advice.supported && !modelDownloadManager.isAllDone()) {
            runCatching { modelDownloadManager.startSetup() }
        }
        val sp = speechModelState.value
        if (!sp.ready && sp.status != SpeechModelStatus.DOWNLOADING) {
            runCatching { container.speechModelManager.startDownload() }
        }
    }

    /** إيقاف مؤقت لكل تنزيلات النماذج (يبقى الجزء المنزَّل للاستئناف). */
    fun pauseOnboardingModels() {
        runCatching { modelDownloadManager.pauseAll() }
        runCatching { container.speechModelManager.pauseDownload() }
    }

    /** هل كل النماذج المطلوبة جاهزة الآن (Gemma إن كان مدعوماً + FoodSeg + Whisper)؟ */
    private fun modelsReadyNow(): Boolean {
        val st = setupState.value
        val sp = speechModelState.value
        return SetupFlow.requiredModelsReady(
            gemmaSupported = st.advice.supported,
            gemmaFilesReady = st.allDone && st.totalBytes > 0,
            whisperReady = sp.ready
        )
    }

    /**
     * إنهاء رحلة التهيئة: يُعلن اكتمال الإعداد ويدخل التطبيق الرئيسي.
     * إن كانت النماذج ما تزال تُنزَّل فيكمل تنزيلها في الخلفية مع المؤشر العائم.
     */
    fun finishOnboarding() {
        if (_finishingSetup.value) return
        _finishingSetup.value = true
        viewModelScope.launch {
            runCatching {
                prefs().setOnboardingDone(true)
                prefs().setSetupCompleted(true)
                prefs().setSetupSkipped(false)
                prefs().setSetupStep(SetupStep.DONE)
                prefs().clearSetupDraft()
                ReminderScheduler.rescheduleAll(app, prefs().current().reminders)
            }.onSuccess {
                message(
                    if (modelsReadyNow()) "تم إنشاء خطتك المخصصة بنجاح — رحلة سعيدة مع قِوام"
                    else "تم إنشاء خطتك المخصصة — وتجهيز الذكاء المحلي يكمل في الخلفية"
                )
                _finishingSetup.value = false
            }.onFailure {
                _finishingSetup.value = false
                message("تعذّر إكمال الإعداد: ${it.message ?: "خطأ غير معروف"}")
            }
        }
    }

    fun updateProfile(profile: UserProfile) = launchAction {
        hybridJob?.cancel()
        repo.saveProfile(profile)
        rebuildDietPlan(profile)
        message("تم تحديث ملفك وخطتك الغذائية")
    }

    /** كتالوج الخطة الموحّد: قاعدة الغذاء الكاملة + الأطعمة المخصصة للمستخدم. */
    private suspend fun plannerFoods(): List<NutritionFood> {
        val custom = repo.getCustomFoods().map { IngredientLibrary.fromFood(it) }
        return container.nutritionDb.foods + custom
    }

    private fun buildDietRequest(
        profile: UserProfile, plan: NutritionPlan, foodsAll: List<NutritionFood>, seed: Long
    ): DietRequest = DietRequest(
        foods = foodsAll, targetCalories = plan.targetCalories, targetProteinG = plan.proteinG,
        mealsPerDay = profile.mealsPerDay, favorites = profile.favorites, goal = plan.effectiveGoal,
        days = 7, seed = seed
    )

    /** يولّد خطة 7 أيام حتمية من ملف المستخدم ويحفظها محلياً (يُعاد استخدامها عند تغيّر الوزن أو القيود). */
    private suspend fun rebuildDietPlan(profile: UserProfile, seed: Long = LocalDate.now().toEpochDay() * 17 + 5): Boolean {
        _hybridPlanState.value = HybridPlanUiState()
        val plan = NutritionCalculator.calculate(profile)
        val foodsAll = plannerFoods()
        if (foodsAll.isEmpty()) return false
        val diet = withContext(Dispatchers.Default) {
            DietPlanner.generate(buildDietRequest(profile, plan, foodsAll, seed))
        }
        if (!diet.isEmpty) repo.saveDietPlan(diet)
        return !diet.isEmpty
    }

    /**
     * التحسين الهجين (Phase 25): Gemma تقترح لكل نوع وجبة قائمة أفكار (أسماء مكوّنات فقط)،
     * ثم تُطابق حتمياً مع أطعمة مسموحة من قاعدة الغذاء وتُتحقق من الترابط والقيود وتُحسب السعرات منها.
     * أي فشل/غياب للنموذج يعيد خطة حتمية كاملة بلا تعطّل.
     */
    fun improveDietPlanWithGemma() {
        hybridJob?.cancel()
        hybridJob = viewModelScope.launch {
            try {
                val p = repo.getProfile()
                if (p == null) {
                    message("أكمل ملفك الشخصي أولاً")
                    return@launch
                }
                val ready = modelDownloadManager.readyForAnalysis()
                if (ready == null || !VlmBridge.isAvailable()) {
                    val ok = rebuildDietPlan(p, seed = LocalDate.now().toEpochDay() * 31 + (System.currentTimeMillis() % 997))
                    _hybridPlanState.value = HybridPlanUiState(
                        report = if (ok) "نموذج Gemma غير جاهز؛ الخطة الحالية حتمية 100% من قاعدة الغذاء." else ""
                    )
                    message(
                        if (ok) "نموذج Gemma غير جاهز بعد؛ وُلّدت خطة حتمية دقيقة من قاعدة الغذاء. نزّل النموذج من «النماذج المحلية» لتفعيل الاقتراحات الذكية."
                        else "الخيارات المتاحة قليلة جداً بعد تطبيق القيود"
                    )
                    return@launch
                }
                val plan = NutritionCalculator.calculate(p)
                val foodsAll = plannerFoods()
                if (foodsAll.isEmpty()) {
                    message("قاعدة الغذاء غير جاهزة")
                    return@launch
                }
                val seed = LocalDate.now().toEpochDay() * 31 + (System.currentTimeMillis() % 997)
                val request = buildDietRequest(p, plan, foodsAll, seed)
                val db = container.nutritionDb
                val allowed = withContext(Dispatchers.Default) { DietPlanner.allowedFoods(request) }
                if (allowed.size < 6) {
                    message("الخيارات المتاحة قليلة جداً بعد تطبيق القيود")
                    return@launch
                }
                val typeShares = DietPlanner.mealTypesFor(p.mealsPerDay)
                val prompts = withContext(Dispatchers.Default) {
                    typeShares.map { (type, share) ->
                        HybridPlanAdvisor.buildPrompt(
                            db, request, allowed, type, (plan.targetCalories * share).roundToInt()
                        )
                    }
                }
                val total = prompts.size
                _hybridPlanState.value = HybridPlanUiState(
                    running = true, stage = "تجهيز طلبات اقتراحات الوجبات…", totalRequests = total
                )
                val ideasResult = withContext(Dispatchers.Default) {
                    container.gemmaMealSuggester.suggest(
                        ready, prompts,
                        onProgress = { done, tot, stage ->
                            _hybridPlanState.value = HybridPlanUiState(
                                running = true, stage = stage, doneRequests = done, totalRequests = tot
                            )
                        },
                        shouldCancel = { !isActive }
                    )
                }
                _hybridPlanState.value = HybridPlanUiState(
                    running = true, stage = "التحقق من الاقتراحات وحساب السعرات من قاعدة الغذاء…",
                    doneRequests = total, totalRequests = total
                )
                val resolution = withContext(Dispatchers.Default) {
                    HybridPlanAdvisor.resolveAll(db, request, allowed, ideasResult.ideas)
                }
                android.util.Log.i(
                    "QiwamHybrid",
                    "resolution ideas=${resolution.totalIdeas} accepted=${resolution.acceptedIdeas} rejected=${resolution.rejectedIdeas} " +
                        "matchedComponents=${resolution.matchedComponents} unmatched=${resolution.unmatchedComponents.take(8)} " +
                        "failedTypes=${ideasResult.failedTypes} llmMs=${ideasResult.elapsedMs}"
                )
                val hybrid = withContext(Dispatchers.Default) {
                    DietPlanner.generateHybrid(request, resolution, llmLabel = "Gemma 4 E2B")
                }
                if (hybrid.isEmpty) {
                    val ok = rebuildDietPlan(p, seed = seed)
                    _hybridPlanState.value = HybridPlanUiState(
                        report = if (ok) "لم تُقبل اقتراحات كافية؛ الخطة حتمية من قاعدة الغذاء." else ""
                    )
                    message(
                        if (ok) "لم تُقبل اقتراحات كافية من النموذج؛ وُلّدت خطة حتمية كاملة من قاعدة الغذاء."
                        else "تعذّر توليد خطة بالقيود الحالية"
                    )
                    return@launch
                }
                repo.saveDietPlan(hybrid)
                _hybridPlanState.value = HybridPlanUiState(
                    running = false, stage = "", doneRequests = total, totalRequests = total,
                    report = resolution.summaryAr, usedHybrid = true
                )
                message("تم تحسين خطتك بالذكاء المحلي (${resolution.acceptedIdeas} فكرة مقبولة من ${resolution.totalIdeas}) مع تحقق كامل من قاعدة الغذاء")
            } catch (ce: CancellationException) {
                _hybridPlanState.value = HybridPlanUiState()
                throw ce
            } catch (t: Throwable) {
                _hybridPlanState.value = HybridPlanUiState()
                message("تعذّر التحسين بالذكاء المحلي: ${t.message ?: "خطأ غير معروف"}")
            }
        }
    }

    fun cancelHybridPlan() {
        if (hybridJob?.isActive == true) {
            hybridJob?.cancel()
            _hybridPlanState.value = HybridPlanUiState()
            viewModelScope.launch { message("تم إلغاء التحسين الذكي") }
        }
    }

    private fun prefs() = container.prefs

    fun setTheme(mode: ThemeMode) = launchAction { prefs().setThemeMode(mode) }

    /** عرض/إخفاء شاشة البداية عند تشغيل التطبيق. */
    fun setShowSplash(enabled: Boolean) = launchAction { prefs().setShowSplash(enabled) }

    fun setStepsTrackingPreference(enabled: Boolean) = launchAction {
        prefs().setStepsTrackingEnabled(enabled)
        if (enabled) {
            StepCounterService.startIfPermitted(app)
        } else {
            StepCounterService.stop(app)
        }
        publishActivityNotification()
    }

    /** تعيين هدف الخطوات اليومي (قابل للتعديل في أي وقت) وتحديث الإشعار الدائم فوراً. */
    fun setStepGoal(goal: Int) = launchAction {
        val normalized = ActivityGoals.normalizeGoal(goal)
        prefs().setStepGoal(normalized)
        publishActivityNotification()
        message("تم تعيين هدف الخطوات اليومي: ${Fmt.int(normalized)} خطوة")
    }

    /**
     * يحدّث الإشعار الدائم لنشاط اليوم من أحدث بيانات القاعدة (الخطوات، الهدف، الوزن/الطول).
     * يُستدعى بعد أي تغيير يؤثر في الأرقام (هدف الخطوات، مشي يدوي، مزامنة صحية، تحديث الوزن).
     */
    fun refreshActivityNotification() {
        viewModelScope.launch(Dispatchers.IO) { runCatching { publishActivityNotification() } }
    }

    private suspend fun publishActivityNotification() = withContext(Dispatchers.IO) {
        runCatching {
            val date = todayKey.value
            val activity = repo.getActivity(date) ?: DailyActivity(date)
            val goal = ActivityGoals.normalizeGoal(prefs().current().stepGoal)
            val p = repo.getProfile()
            val data = ActivityNotificationData.from(
                activity, goal, p?.heightCm ?: 170.0, p?.weightKg ?: 75.0
            )
            NotificationHelper.updateActivityNotification(app, data)
        }
    }

    // ================= التغذية =================
    fun addFoodToDiary(food: Food, grams: Double, mealType: MealType, date: String = todayKey.value) = launchAction {
        if (grams <= 0) { message("أدخل وزناً صحيحاً"); return@launchAction }
        val facts = food.nutritionFor(grams)
        repo.addMeal(MealEntry(
            date = date, mealType = mealType, foodId = food.id, name = food.nameAr, grams = grams,
            calories = facts.calories, protein = facts.protein, carbs = facts.carbs, fat = facts.fat, source = "manual"
        ))
        message("تمت إضافة ${food.nameAr} إلى ${mealType.label}")
    }

    /** إضافة عنصر من قاعدة الغذاء الموحّدة (9,141 عنصراً) إلى يوميات التغذية. */
    fun addNutritionFoodToDiary(food: NutritionFood, grams: Double, mealType: MealType, date: String = todayKey.value) = launchAction {
        if (grams <= 0) { message("أدخل وزناً صحيحاً"); return@launchAction }
        val facts = food.facts(grams)
        repo.addMeal(MealEntry(
            date = date, mealType = mealType, foodId = food.id, name = food.displayAr, grams = grams,
            calories = facts.kcal, protein = facts.protein, carbs = facts.carb, fat = facts.fat, source = "manual"
        ))
        message("تمت إضافة ${food.displayAr} إلى ${mealType.label}")
    }

    fun addProductToDiary(product: Product, grams: Double, mealType: MealType) = launchAction {
        if (grams <= 0) { message("أدخل وزناً صحيحاً"); return@launchAction }
        val facts = product.nutritionFor(grams)
        repo.addMeal(MealEntry(
            date = todayKey.value, mealType = mealType, foodId = null,
            name = buildString { append(product.name); if (product.brand.isNotBlank()) append(" — ${product.brand}") },
            grams = grams, calories = facts.calories, protein = facts.protein, carbs = facts.carbs, fat = facts.fat,
            groupName = product.name, source = "barcode"
        ))
        message("تمت إضافة المنتج إلى ${mealType.label}")
    }

    fun deleteMeal(id: Long) = launchAction {
        repo.deleteMeal(id)
        message("تم حذف العنصر من اليوميات")
    }

    /** تفريغ وجبة كاملة (الفطور/الغداء/العشاء/الخفيفة) من عناصر يوميات اليوم دفعة واحدة. */
    fun clearMeal(type: MealType) = launchAction {
        val count = repo.deleteMealsByType(todayKey.value, type)
        if (count <= 0) message("لا توجد عناصر في ${type.label} لتفريغها")
        else message("تم تفريغ ${type.label} ($count ${if (count == 1) "عنصر" else "عناصر"})")
    }

    fun generateDietPlan() {
        hybridJob?.cancel()
        _hybridPlanState.value = HybridPlanUiState()
        launchAction {
            val p = repo.getProfile() ?: run { message("أكمل ملفك الشخصي أولاً"); return@launchAction }
            val ok = rebuildDietPlan(p, seed = LocalDate.now().toEpochDay() * 31 + (System.currentTimeMillis() % 997))
            message(if (!ok) "الخيارات المتاحة قليلة بعد القيود الحالية" else "تم توليد خطة غذائية جديدة لـ 7 أيام")
        }
    }

    fun addDietDayToDiary(dayIndex: Int) = launchAction {
        val diet = repo.getDietPlan() ?: run { message("ولّد الخطة الغذائية أولاً"); return@launchAction }
        val day = diet.days.getOrNull(dayIndex) ?: return@launchAction
        val entries = day.meals.flatMap { meal ->
            meal.items.map { item ->
                MealEntry(
                    date = todayKey.value, mealType = meal.type, foodId = item.foodId, name = item.nameAr,
                    grams = item.grams, calories = item.calories, protein = item.protein, carbs = item.carbs,
                    fat = item.fat, groupName = "خطة ${meal.title}", source = "plan"
                )
            }
        }
        if (entries.isEmpty()) { message("لا توجد وجبات في هذه الخطة"); return@launchAction }

        // منع التكرار: قارن العناصر المطلوبة بما أُضيف اليوم من الخطة (النوع + الاسم + الوزن)
        fun keyOf(mealType: String, name: String, grams: Double): String =
            "$mealType|$name|${Math.round(grams * 10)}"
        val existing = meals.value
            .filter { it.date == todayKey.value && it.source == "plan" }
            .map { keyOf(it.mealType.name, it.name, it.grams) }
            .toSet()
        val toAdd = entries.filterNot { keyOf(it.mealType.name, it.name, it.grams) in existing }
        val updatedAdded = repo.markPlanDayAdded(diet.generatedAt, dayIndex)
        _addedPlanDays.value = updatedAdded
        if (toAdd.isEmpty()) {
            message("وجبات اليوم ${dayIndex + 1} مضافة مسبقاً إلى يومياتك")
            return@launchAction
        }
        repo.addMeals(toAdd)
        message("تمت إضافة وجبات اليوم ${dayIndex + 1} إلى يوميات اليوم")
    }

    /** Phase 43 — إضافة وجبة واحدة من الخطة الغذائية (7 أيام) إلى يوميات اليوم مع منع التكرار. */
    fun addDietMealToDiary(dayIndex: Int, mealIndex: Int) = launchAction {
        val diet = repo.getDietPlan() ?: run { message("ولّد الخطة الغذائية أولاً"); return@launchAction }
        val day = diet.days.getOrNull(dayIndex) ?: return@launchAction
        val meal = day.meals.getOrNull(mealIndex) ?: return@launchAction
        val entries = meal.items.map { item ->
            MealEntry(
                date = todayKey.value, mealType = meal.type, foodId = item.foodId, name = item.nameAr,
                grams = item.grams, calories = item.calories, protein = item.protein, carbs = item.carbs,
                fat = item.fat, groupName = "خطة ${meal.title}", source = "plan"
            )
        }
        if (entries.isEmpty()) { message("لا توجد مكوّنات لهذه الوجبة"); return@launchAction }
        fun keyOf(mealType: String, name: String, grams: Double): String =
            "$mealType|$name|${Math.round(grams * 10)}"
        val existing = meals.value
            .filter { it.date == todayKey.value && it.source == "plan" }
            .map { keyOf(it.mealType.name, it.name, it.grams) }
            .toSet()
        val toAdd = entries.filterNot { keyOf(it.mealType.name, it.name, it.grams) in existing }
        if (toAdd.isEmpty()) {
            message("«${meal.title}» مضافة مسبقاً إلى يومياتك")
            return@launchAction
        }
        repo.addMeals(toAdd)
        message("تمت إضافة «${meal.title}» إلى ${meal.type.label} (${Fmt.int(meal.calories)} سعرة)")
    }

    /** إضافة وجبة واحدة من «جداول التغذية» إلى يوميات اليوم (سطر واحد بالوجبة كاملة بأرقامها المحسوبة). */
    fun addMealTableMealToDiary(meal: MealTableMeal) = launchAction {
        repo.addMeal(meal.toDiaryEntry(todayKey.value))
        message("تمت إضافة «${meal.name}» إلى ${meal.mealType.label} (${Fmt.int(meal.nutrition.kcal)} سعرة)")
    }

    /** إضافة قائمة يوم كاملة (كل وجباتها) من «جداول التغذية» إلى يوميات اليوم. */
    fun addMealTableVariationToDiary(variation: MealTableVariation, tableLabel: String) = launchAction {
        if (variation.meals.isEmpty()) { message("لا توجد وجبات في هذه القائمة"); return@launchAction }
        val group = "جدول تغذية • ${variation.theme}".trim()
        repo.addMeals(variation.meals.map { it.toDiaryEntry(todayKey.value, group) })
        message("تمت إضافة «${variation.name} — ${variation.theme}» ($tableLabel • ${Fmt.int(variation.totals.kcal)} سعرة) إلى يوميات اليوم")
    }

    // ================= تحليل الصور (L0–L5) =================
    fun updateAnalysisOptions(weightHintG: Double?, size: PortionSizeChoice, userText: String) {
        analysisOptions.value = analysisOptions.value.copy(
            weightHintG = weightHintG?.takeIf { it > 0 }, sizeChoice = size, userText = userText.take(120)
        )
    }

    fun analyzeMealImage(path: String) {
        analysisJob?.cancel()
        analysisState.value = MealAnalysisUiState(analyzing = true, imagePath = path, stage = "فحص جودة الصورة…")
        analysisJob = viewModelScope.launch {
            if (modelDownloadManager.readyForAnalysis() == null) {
                analysisState.value = MealAnalysisUiState(
                    imagePath = path, needsSetup = true,
                    error = "لم يكتمل تنزيل نماذج التحليل المحلي بعد. افتح «إعداد الذكاء المحلي» لتنزيل النماذج (تعمل بعدها دون إنترنت)، أو استخدم الإدخال اليدوي."
                )
                return@launch
            }
            val started = SystemClock.elapsedRealtime()
            val ticker = launch {
                while (isActive) {
                    val cur = analysisState.value
                    if (cur.analyzing) {
                        analysisState.value = cur.copy(elapsedMs = SystemClock.elapsedRealtime() - started)
                    }
                    delay(100)
                }
            }
            try {
                val bitmap = withContext(Dispatchers.IO) { ImageStore.decodeFile(File(path), 1600) }
                    ?: error("تعذّر قراءة الصورة")
                try {
                    val analysis = withContext(Dispatchers.Default) {
                        container.analysisEngine.analyze(bitmap, analysisOptions.value) { stage ->
                            val cur = analysisState.value
                            if (cur.analyzing) analysisState.value = cur.copy(stage = stage)
                        }
                    }
                    // حفظ تلقائي في «سجل الوجبات» مع الصورة والتاريخ ليرجع إليها المستخدم لاحقاً
                    val historyId = recordAnalysisInHistory(path, analysis)
                    if (isActive) {
                        analysisState.value = MealAnalysisUiState(imagePath = path, analysis = analysis, historyId = historyId)
                    }
                } finally {
                    runCatching { bitmap.recycle() }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (error: Throwable) {
                analysisState.value = MealAnalysisUiState(imagePath = path, error = error.message ?: "تعذّر تحليل الصورة")
            } finally {
                ticker.cancel()
            }
        }
    }

    /** إغلاق التحليل الحالي وإلغاء أي تحليل جارٍ (يُستدعى عند مغادرة/دخول شاشة التحليل أو «صورة جديدة»). */
    fun clearAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
        textRefineJob?.cancel()
        textRefineJob = null
        _textRefineState.value = TextRefineUiState()
        _lastMealText.value = ""
        cancelVoice()
        analysisState.value = MealAnalysisUiState()
    }

    /** تحديد نوع الوجبة مسبقاً عند فتح «إضافة وجبة» من بطاقة وجبة معيّنة في صفحة التغذية. */
    fun prepareAddMeal(type: MealType?) {
        _pendingAddMeal.value = type
    }

    /** قراءة نوع الوجبة المطلوب مسبقاً مرة واحدة (ثم يُصفَّر). */
    fun consumePendingAddMeal(): MealType? {
        val t = _pendingAddMeal.value
        _pendingAddMeal.value = null
        return t
    }

    /**
     * Phase 41 — تحليل وصف وجبة نصي/ناتج عن الصوت إلى مكوّنات مطابقة من قاعدة الغذاء.
     * يحسب الأوزان والسعرات حتمياً من القاعدة، ويعرض النتيجة في نفس شاشة نتيجة الوجبة (تعديل/إضافة/حفظ).
     */
    fun analyzeMealText(text: String, mealTypeHint: MealType? = null, source: String = MealTextParser.SOURCE_TEXT) {
        val clean = text.trim()
        if (clean.length < 2) {
            showMessage("اكتب وصف الوجبة أولاً — مثال: رز 100 جرام دجاج مشوي 120 جرام")
            return
        }
        _lastMealText.value = clean
        analysisJob?.cancel()
        textRefineJob?.cancel()
        _textRefineState.value = TextRefineUiState()
        val db = _nutritionDb.value ?: container.nutritionDb
        val parsed: ParsedMeal = MealTextParser.parse(db, clean)
        val gemmaReady = gemmaTextReady()
        if (parsed.items.isEmpty()) {
            if (gemmaReady) {
                // الفهم الحتمي لم يتعرّف على شيء: نستعين بـ Gemma المحلي (إن كان جاهزاً) مع التحقق من القاعدة
                refineMealTextWithGemma(clean, mealTypeHint, source, auto = true, fromEmpty = true)
            } else {
                val detail = if (parsed.unmatched.isNotEmpty()) "لم نتعرف على: ${parsed.unmatched.joinToString("، ").take(80)}"
                else "لم نتعرف على مكوّنات في الوصف"
                showMessage("$detail — مثال: رز 100 جرام دجاج مشوي 120 جرام")
            }
            return
        }
        val analysis = analysisFromParsed(parsed, source)
        analysisState.value = MealAnalysisUiState(
            analysis = analysis,
            mealTypeHint = mealTypeHint ?: parsed.mealTypeHint ?: defaultMealTypeNow()
        )
        if (parsed.unmatched.isNotEmpty()) {
            if (gemmaReady) {
                // توجد كلمات لم تُطابق قاعدة الغذاء: نطلب من Gemma فهماً أدق للمكوّنات ثم نتحقق منها حتمياً
                refineMealTextWithGemma(
                    clean, mealTypeHint, source, auto = true, baseAnalysis = analysis
                )
            } else {
                showMessage("تعرفنا على ${parsed.items.size} مكوّن • لم نتعرف على: ${parsed.unmatched.joinToString("، ").take(60)}")
            }
        }
    }

    private fun gemmaTextReady(): Boolean =
        modelDownloadManager.readyForAnalysis() != null && VlmBridge.isAvailable()

    private fun fmtQty(v: Double): String =
        if (v % 1.0 == 0.0) v.toInt().toString()
        else String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

    private fun analysisFromParsed(parsed: ParsedMeal, source: String): FoodAnalysis {
        val title = me.rn0x.qiwam.domain.ai.FoodDisplayNames
            .composeDishTitle(parsed.items.map { it.food.displayAr to it.grams })
            .ifBlank { "وجبة" }
        val note = if (parsed.unmatched.isEmpty()) "" else "لم نتعرف على: ${parsed.unmatched.joinToString("، ")} — أضفها يدوياً عبر «إضافة»"
        val ingredients = parsed.items.map { PortionEstimator.fromNutritionFood(it.food, it.grams) }
        val est = MealEstimate(
            dishKey = "text_parse", dishNameAr = title, confidence = 0.95f,
            ingredients = ingredients, source = source, note = note
        )
        val vision = VisionResult(
            status = VisionStatus.RECOGNIZED, dishNameAr = title, confidence = 0.95f,
            source = source, note = note
        )
        return FoodAnalysis(vision = vision, estimate = est, report = null)
    }

    /** التحقق من مكوّنات Gemma واحداً واحداً عبر MealTextParser وقاعدة الغذاء؛ يُهمل ما لا يُطابق ولا تُخترع قيم. */
    private fun verifyGemmaSuggestion(db: NutritionDb, suggestion: me.rn0x.qiwam.ai.MealTextSuggestion): ParsedMeal? {
        if (suggestion.items.isEmpty()) return null
        val kept = ArrayList<me.rn0x.qiwam.domain.ai.ParsedMealItem>()
        for (s in suggestion.items) {
            val one = MealTextParser.parse(db, "${s.name} ${fmtQty(s.value)} ${s.unit}")
            val item = one.items.firstOrNull() ?: continue
            kept.add(item)
        }
        if (kept.isEmpty()) return null
        return ParsedMeal(
            text = "",
            items = kept.distinctBy { it.food.id to Math.round(it.grams * 10) },
            unmatched = emptyList(),
            mealTypeHint = null
        )
    }

    /**
     * Phase 44 — الفهم الأدق لوصف الوجبة بدمج Gemma 4 E2B المحلي (هجين):
     * Gemma تقترح المكوّنات والكميات وفق GBNF ← التحقق والمطابقة والحساب من قاعدة الغذاء فقط.
     * عند التشغيل التلقائي تُستبدل النتيجة الحتمية فقط إذا كانت نتيجة Gemma أفضل (مكوّنات أكثر) وبقيم معقولة
     * ولم يعدّل المستخدم النتيجة. وعند الفشل/غياب النموذج يبقى الفهم الحتمي كما هو.
     */
    fun refineMealTextWithGemma(
        text: String,
        mealTypeHint: MealType? = null,
        source: String = MealTextParser.SOURCE_TEXT,
        auto: Boolean = false,
        fromEmpty: Boolean = false,
        baseAnalysis: FoodAnalysis? = null
    ) {
        val clean = text.trim()
        if (clean.length < 2) {
            if (!auto) showMessage("اكتب وصف الوجبة أولاً — مثال: رز 100 جرام دجاج مشوي 120 جرام")
            return
        }
        val ready = modelDownloadManager.readyForAnalysis()
        if (ready == null || !VlmBridge.isAvailable()) {
            if (!auto) showMessage("نموذج Gemma المحلي غير جاهز بعد — نزّله من «النماذج المحلية» لتفعيل الفهم الأدق. الفهم الحتمي من قاعدة الغذاء يعمل دائماً.")
            return
        }
        textRefineJob?.cancel()
        val base = baseAnalysis ?: if (fromEmpty) null else analysisState.value.analysis
        textRefineJob = viewModelScope.launch {
            try {
                _textRefineState.value = TextRefineUiState(running = true, stage = "يفهم Gemma وصف الوجبة محلياً…")
                val db = container.nutritionDb
                val t0 = System.currentTimeMillis()
                val suggestion = withContext(Dispatchers.Default) {
                    container.gemmaMealTextAdvisor.suggest(
                        ready, clean,
                        onStage = { st -> _textRefineState.value = TextRefineUiState(running = true, stage = st) },
                        shouldCancel = { !isActive }
                    )
                }
                if (!isActive) return@launch
                _textRefineState.value = TextRefineUiState(running = true, stage = "التحقق من المكوّنات وحساب القيم من قاعدة الغذاء…")
                val verified = withContext(Dispatchers.Default) { verifyGemmaSuggestion(db, suggestion) }
                if (verified == null || verified.items.isEmpty()) {
                    _textRefineState.value = if (auto && !fromEmpty) TextRefineUiState()
                    else TextRefineUiState(lastInfo = "لم نستفد من اقتراح Gemma — أبقينا الفهم الحتمي من قاعدة الغذاء")
                    if (fromEmpty) showMessage("لم نتعرف على الوصف — جرّب صيغة أوضح مثل: رز 100 جرام دجاج مشوي 120 جرام")
                    return@launch
                }
                val current = analysisState.value
                if (base != null) {
                    if (current.analysis != base || current.saved) {
                        _textRefineState.value = TextRefineUiState()
                        return@launch
                    }
                } else if (current.analysis != null || current.analyzing) {
                    _textRefineState.value = TextRefineUiState()
                    return@launch
                }
                val baseCount = base?.estimate?.ingredients?.size ?: 0
                val baseKcal = base?.estimate?.totalCalories ?: 0.0
                val newKcal = verified.totalKcal
                val sane = base == null || baseKcal <= 0.0 || (newKcal >= baseKcal * 0.35 && newKcal <= baseKcal * 2.8)
                val better = base == null || !auto || verified.items.size > baseCount
                if (!sane) {
                    _textRefineState.value = TextRefineUiState(lastInfo = "اقتراح Gemma بعيد عن وصفك — أبقينا الفهم الحتمي من قاعدة الغذاء")
                    return@launch
                }
                if (!better) {
                    _textRefineState.value = TextRefineUiState(lastInfo = "الفهم الحتمي من قاعدة الغذاء كافٍ — لم نغيّره")
                    return@launch
                }
                val newAnalysis = analysisFromParsed(verified, source)
                val prev = analysisState.value
                analysisState.value = prev.copy(
                    analysis = newAnalysis, saved = false,
                    mealTypeHint = prev.mealTypeHint ?: mealTypeHint ?: verified.mealTypeHint
                )
                val ms = System.currentTimeMillis() - t0
                _textRefineState.value = TextRefineUiState(
                    running = false,
                    lastInfo = "فهم أدق بـ Gemma (${verified.items.size} مكوّنات • ${ms / 1000} ث) — القيم محسوبة من قاعدة الغذاء"
                )
                showMessage("تم تحسين فهم الوصف بـ Gemma محلياً — السعرات محسوبة من قاعدة الغذاء")
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                android.util.Log.w("QiwamMealText", "gemma text refine failed: ${t.message}")
                _textRefineState.value = if (auto && !fromEmpty) TextRefineUiState()
                else TextRefineUiState(lastInfo = "تعذّر استخدام Gemma الآن — أبقينا الفهم الحتمي")
            }
        }
    }

    // ===== Phase 42 — التسجيل الصوتي المحلي (Whisper) =====

    fun refreshSpeechModel() = container.speechModelManager.refresh()

    fun downloadSpeechModel() {
        container.speechModelManager.startDownload()
        showMessage("جارٍ تنزيل نموذج تحويل الصوت (${SpeechModelManager.SIZE_LABEL}) — يعمل بعد اكتماله دون إنترنت")
    }

    fun dismissSpeechError() {
        if (_speechState.value.error != null) _speechState.value = _speechState.value.copy(error = null)
    }

    /** بدء تسجيل صوتي قصير (يتطلب صلاحية الميكروفون + نموذج الصوت المنزَّل). */
    fun startVoiceRecording() {
        val st = _speechState.value
        if (st.recording || st.transcribing) return
        if (container.speechModelManager.readyModelFile() == null) {
            showMessage("نزّل نموذج الصوت أولاً (${SpeechModelManager.SIZE_LABEL}) ثم أعد المحاولة — أو اكتب وصف وجبتك نصاً.")
            return
        }
        if (!WhisperBridge.isAvailable()) {
            showMessage("محرك تحويل الصوت غير متاح على هذا الجهاز — اكتب وصف وجبتك نصاً.")
            return
        }
        voiceTicker?.cancel()
        voiceTranscribeJob?.cancel()
        voiceRecorder?.cancel()
        val rec = VoiceRecorder()
        if (!rec.start()) {
            _speechState.value = SpeechUiState(error = "تعذّر بدء التسجيل — تأكّد من صلاحية الميكروفون")
            showMessage("تعذّر بدء التسجيل — تأكّد من صلاحية الميكروفون")
            return
        }
        voiceRecorder = rec
        _speechState.value = SpeechUiState(recording = true)
        voiceTicker = viewModelScope.launch {
            while (isActive && _speechState.value.recording) {
                val r = voiceRecorder ?: break
                if (!r.isRecording) {
                    // إيقاف تلقائي عند بلوغ 25 ثانية
                    finishVoiceRecording()
                    break
                }
                _speechState.value = _speechState.value.copy(elapsedMs = r.elapsedMs, level = r.level)
                delay(80)
            }
        }
    }

    /** إيقاف التسجيل ثم تحويله محلياً إلى نص عبر Whisper وتشغيل تحليل الوصف تلقائياً. */
    fun stopVoiceRecording() {
        if (!_speechState.value.recording) return
        _speechState.value = _speechState.value.copy(recording = false)
        voiceTicker?.cancel()
        voiceTicker = null
        finishVoiceRecording()
    }

    private fun finishVoiceRecording() {
        val rec = voiceRecorder ?: return
        voiceRecorder = null
        voiceTicker?.cancel()
        voiceTicker = null
        val recording = rec.stop()
        if (recording == null || recording.pcm.isEmpty() || recording.durationMs < VoiceRecorder.MIN_SPEECH_MS || recording.peakRms < 350) {
            _speechState.value = SpeechUiState(error = "لم نسمع صوتاً واضحاً — اضغط الميكروفون وتحدّث قريباً منه")
            showMessage("لم نسمع صوتاً واضحاً — أعد المحاولة")
            return
        }
        _speechState.value = SpeechUiState(transcribing = true, elapsedMs = recording.durationMs)
        voiceTranscribeJob?.cancel()
        voiceTranscribeJob = viewModelScope.launch(Dispatchers.Default) {
            val text = runCatching { transcribeWithWhisper(recording.pcm) }.getOrNull()
            withContext(Dispatchers.Main) {
                if (text.isNullOrBlank()) {
                    _speechState.value = SpeechUiState(error = "لم نتمكّن من تحويل الصوت إلى نص — أعد المحاولة أو اكتب الوصف")
                    showMessage("تعذّر تحويل الصوت إلى نص — جرّب مرة أخرى")
                } else {
                    _speechState.value = SpeechUiState(lastTranscript = text)
                    analyzeMealText(text, source = MealTextParser.SOURCE_VOICE)
                }
            }
        }
    }

    private suspend fun transcribeWithWhisper(pcm: FloatArray): String? = whisperMutex.withLock {
        val model = container.speechModelManager.readyModelFile() ?: return@withLock null
        var session = whisperSession
        if (session == null || !session.isOpen) {
            session = WhisperBridge.open(model.absolutePath) ?: return@withLock null
            whisperSession = session
        }
        session.transcribe(pcm)
    }

    /** إلغاء أي تسجيل/تحويل جارٍ وتصفير حالة الصوت. */
    fun cancelVoice() {
        voiceTicker?.cancel()
        voiceTicker = null
        voiceTranscribeJob?.cancel()
        voiceTranscribeJob = null
        voiceRecorder?.cancel()
        voiceRecorder = null
        val st = _speechState.value
        if (st.recording || st.transcribing) _speechState.value = SpeechUiState()
    }

    override fun onCleared() {
        runCatching { cancelVoice() }
        runCatching { whisperSession?.close() }
        whisperSession = null
        super.onCleared()
    }

    /** إرفاق صورة بالوجبة اليدوية دون إعادة تحليل (اختياري). */
    fun setAnalysisImage(path: String) {
        val state = analysisState.value
        if (state.analysis == null || state.analyzing) return
        val updated = state.copy(imagePath = path, saved = false)
        analysisState.value = updated
        syncHistoryWithState(updated)
    }

    private fun defaultMealTypeNow(): MealType {
        val h = LocalTime.now().hour
        return when {
            h < 11 -> MealType.BREAKFAST
            h < 16 -> MealType.LUNCH
            h < 21 -> MealType.DINNER
            else -> MealType.SNACK
        }
    }

    /** حفظ تلقائي لنتيجة التحليل الناجحة في «سجل الوجبات» مع الصورة والتاريخ (يرجع معرّف السجل). */
    private suspend fun recordAnalysisInHistory(path: String?, analysis: FoodAnalysis): Long? {
        val record = MealHistory.recordFromAnalysis(
            analysis = analysis, imagePath = path, dateKey = DateKeys.today(),
            createdAt = System.currentTimeMillis(), mealType = defaultMealTypeNow()
        ) ?: return null
        return runCatching { repo.addAnalyzedMeal(record) }.getOrNull()
    }

    private val historyMutex = Mutex()

    /** مزامنة أي تعديل على نتيجة التحليل (اسم/مكوّنات/أوزان/صورة) مع وجبتها في السجل. */
    private fun syncHistoryWithState(state: MealAnalysisUiState = analysisState.value) {
        val id = state.historyId ?: return
        val est = state.analysis?.estimate ?: return
        val title = mealTitle(est)
        val calories = est.totalCalories
        val protein = est.totalProtein
        val carbs = est.totalCarbs
        val fat = est.totalFat
        val items = MealHistory.itemsOf(state.analysis)
        val imagePath = state.imagePath
        viewModelScope.launch {
            historyMutex.withLock {
                runCatching {
                    repo.updateAnalyzedMealContent(
                        id = id, dishName = title, calories = calories, protein = protein,
                        carbs = carbs, fat = fat, items = items, imagePath = imagePath
                    )
                }
            }
        }
    }

    private suspend fun recordSavedHistory(
        state: MealAnalysisUiState, analysis: FoodAnalysis, est: MealEstimate, mealType: MealType
    ): Long? {
        val record = AnalyzedMeal(
            createdAt = System.currentTimeMillis(), dateKey = todayKey.value, mealType = mealType,
            dishName = mealTitle(est), imagePath = state.imagePath, calories = est.totalCalories,
            protein = est.totalProtein, carbs = est.totalCarbs, fat = est.totalFat,
            confidence = analysis.vision.confidence.toDouble(),
            sourceLabel = MealHistory.sourceLabelFor(analysis),
            items = MealHistory.itemsOf(analysis), savedToDiary = true
        )
        return runCatching { repo.addAnalyzedMeal(record) }.getOrNull()
    }

    // ===== إعداد النماذج والتنزيل الموحّد (Gemma 4 E2B + FoodSeg103) =====
    fun refreshSetup() = modelDownloadManager.refresh()

    /** إعادة محاولة تجهيز النموذج المدمج (FoodSeg103) إن فشل. */
    fun retryBundledModels() = modelDownloadManager.retryBundled()

    fun startSetup(): Boolean {
        val ok = modelDownloadManager.startSetup()
        if (!ok) {
            val adv = modelDownloadManager.advice()
            val msg = when {
                !adv.supported -> adv.summaryAr
                else -> modelDownloadManager.setup.value.storageError ?: "تعذّر بدء التنزيل"
            }
            showMessage(msg)
        }
        return ok
    }

    fun pauseSetup() = modelDownloadManager.pauseAll()
    fun resumeSetup() { modelDownloadManager.resume() }
    fun skipSetup() = modelDownloadManager.skipSetup()
    fun clearSetupSkip() = modelDownloadManager.clearSkip()
    fun setWifiOnly(enabled: Boolean) = modelDownloadManager.setWifiOnly(enabled)

    /** بدء/استكمال تنزيل نموذج Gemma 4 E2B إن كان الجهاز مدعوماً. */
    fun chooseModel() {
        val adv = modelDownloadManager.advice()
        if (!adv.supported) {
            showMessage(adv.summaryAr)
            return
        }
        if (!modelDownloadManager.isAllDone()) modelDownloadManager.startSetup() else modelDownloadManager.refresh()
    }

    /** إنشاء وجبة جديدة يدوياً (مع الاحتفاظ بالصورة الحالية إن وُجدت) لتكوين الوجبة ومكوّناتها بنفسك */
    fun startManualMeal() {
        val state = analysisState.value
        val analysis = container.analysisEngine.manualMeal()
        analysisState.value = state.copy(analysis = analysis, error = null, analyzing = false, saved = false, needsSetup = false)
    }

    /** تسمية الوجبة (أو إعادة تسميتها) — يُحفظ الاسم مع الوجبة في اليوميات وفي التقرير */
    fun renameAnalysisMeal(name: String) {
        val state = analysisState.value
        val analysis = state.analysis ?: return
        val est = analysis.estimate ?: return
        val clean = name.trim().take(60)
        if (clean.isBlank()) return
        val updatedReport = analysis.report?.copy(dishName = clean)
        val updatedVision = analysis.vision.copy(dishNameAr = clean)
        val updated = state.copy(
            analysis = analysis.copy(
                vision = updatedVision,
                estimate = est.copy(dishNameAr = clean),
                report = updatedReport
            ),
            saved = false
        )
        analysisState.value = updated
        syncHistoryWithState(updated)
    }

    private fun mealTitle(est: me.rn0x.qiwam.domain.ai.MealEstimate): String =
        est.dishNameAr.ifBlank { "وجبة مخصصة" }

    fun rescaleIngredient(index: Int, grams: Double) {
        val state = analysisState.value
        val analysis = state.analysis ?: return
        val est = analysis.estimate ?: return
        val updated = est.ingredients.mapIndexed { i, ing -> if (i == index) PortionEstimator.rescale(ing, grams) else ing }
        val next = state.copy(analysis = analysis.copy(estimate = est.copy(ingredients = updated)), saved = false)
        analysisState.value = next
        syncHistoryWithState(next)
    }

    fun removeAnalysisIngredient(index: Int) {
        val state = analysisState.value
        val analysis = state.analysis ?: return
        val est = analysis.estimate ?: return
        val updated = est.ingredients.filterIndexed { i, _ -> i != index }
        val next = state.copy(analysis = analysis.copy(estimate = est.copy(ingredients = updated)), saved = false)
        analysisState.value = next
        syncHistoryWithState(next)
    }

    /** إضافة مكوّن من قاعدة الغذاء الموحّدة (9,141 عنصراً) إلى وجبة التحليل الحالية. */
    fun addAnalysisIngredient(food: NutritionFood, grams: Double) {
        val state = analysisState.value
        val analysis = state.analysis ?: return
        val est = analysis.estimate ?: return
        if (grams <= 0) return
        val updated = est.copy(ingredients = est.ingredients + PortionEstimator.fromNutritionFood(food, grams))
        val next = state.copy(analysis = analysis.copy(estimate = updated), saved = false)
        analysisState.value = next
        syncHistoryWithState(next)
    }

    fun addCustomAnalysisIngredient(name: String, grams: Double, kcalPer100: Double, proteinPer100: Double, carbsPer100: Double, fatPer100: Double) {
        val state = analysisState.value
        val analysis = state.analysis ?: return
        val est = analysis.estimate ?: return
        if (name.isBlank() || grams <= 0) return
        val ing = PortionEstimator.fromCustom(name.trim(), grams, kcalPer100.coerceAtLeast(0.0), proteinPer100.coerceAtLeast(0.0), carbsPer100.coerceAtLeast(0.0), fatPer100.coerceAtLeast(0.0))
        val next = state.copy(analysis = analysis.copy(estimate = est.copy(ingredients = est.ingredients + ing)), saved = false)
        analysisState.value = next
        syncHistoryWithState(next)
    }

    fun saveAnalysisToDiary(mealType: MealType) = launchAction {
        val state = analysisState.value
        val analysis = state.analysis ?: run { message("لا يوجد تحليل للحفظ"); return@launchAction }
        if (state.saved) { message("هذه الوجبة محفوظة بالفعل"); return@launchAction }
        val est = analysis.estimate ?: run { message("اختر الطبق أولاً قبل الحفظ"); return@launchAction }
        if (est.ingredients.isEmpty()) { message("أضف مكوّناً واحداً على الأقل"); return@launchAction }
        val title = mealTitle(est)
        val entries = est.ingredients.map { ing ->
            MealEntry(
                date = todayKey.value, mealType = mealType, foodId = ing.foodId,
                name = if (ing.isEstimated) "${ing.nameAr} (محتمل)" else ing.nameAr, grams = ing.grams,
                calories = ing.calories, protein = ing.protein, carbs = ing.carbs, fat = ing.fat,
                groupName = title, source = "ai", imagePath = state.imagePath,
                confidence = analysis.vision.confidence.toDouble()
            )
        }
        repo.addMeals(entries)
        if (analysis.report != null) {
            // مفتاح التصحيحات يبقى مبنياً على وصف المكوّنات الثابت (لا على اسم الطبق المساعد المتغيّر).
            val correctionKey = me.rn0x.qiwam.domain.ai.FoodDisplayNames.composeDishTitle(
                est.ingredients.filter { !it.isEstimated }.map { it.nameAr to it.grams }
            )
            runCatching { container.analysisEngine.rememberCorrection(correctionKey, est.ingredients) }
        }
        // السجل: إن كانت الوجبة محفوظة تلقائياً نحدّث حالتها ونوعها، وإلا (وجبة يدوية) نضيفها للسجل الآن
        val historyId = state.historyId ?: recordSavedHistory(state, analysis, est, mealType)
        if (state.historyId != null && historyId != null) {
            historyMutex.withLock {
                repo.updateAnalyzedMealContent(
                    id = historyId, dishName = title, calories = est.totalCalories, protein = est.totalProtein,
                    carbs = est.totalCarbs, fat = est.totalFat, items = MealHistory.itemsOf(analysis),
                    imagePath = state.imagePath, mealType = mealType, savedToDiary = true
                )
            }
        }
        analysisState.value = state.copy(saved = true, historyId = historyId ?: state.historyId)
        message("تم حفظ $title في ${mealType.label}")
    }

    /** مشاركة وجبة محفوظة في السجل بأحد تصاميم البطاقة الثلاثة (الصورة كاملة دون قص). */
    fun shareAnalyzedMeal(id: Long, style: MealShareStyle = MealShareStyle.FULL_PHOTO) = launchAction {
        val meal = analyzedMeals.value.firstOrNull { it.id == id } ?: repo.getAnalyzedMeal(id)
            ?: run { message("لم نعثر على الوجبة في السجل"); return@launchAction }
        val dateLabel = DateKeys.parse(meal.dateKey)?.let { ArabicDates.full(it) } ?: meal.dateKey
        val data = ShareMealData(
            dishName = meal.dishName,
            items = meal.items.map {
                ShareMealItem(if (it.isEstimated) "${it.nameAr} (محتمل)" else it.nameAr, it.grams, it.calories)
            },
            calories = meal.calories, protein = meal.protein, carbs = meal.carbs, fat = meal.fat,
            dateLabel = dateLabel, imagePath = meal.imagePath, sourceLabel = meal.sourceLabel
        )
        val file = container.shareCardGenerator.createMealCard(data, style) ?: error("تعذّر إنشاء صورة المشاركة")
        shareCard.value = ShareCardUi(file, "مشاركة الوجبة")
    }

    /** إعادة إضافة وجبة محفوظة في السجل إلى يوميات اليوم مع اختيار نوع الوجبة. */
    fun addAnalyzedMealToDiary(id: Long, mealType: MealType) = launchAction {
        val meal = analyzedMeals.value.firstOrNull { it.id == id } ?: repo.getAnalyzedMeal(id)
            ?: run { message("لم نعثر على الوجبة في السجل"); return@launchAction }
        if (meal.items.isEmpty()) { message("لا توجد مكوّنات لهذه الوجبة"); return@launchAction }
        repo.addMeals(MealHistory.diaryEntries(meal, todayKey.value, mealType))
        repo.markAnalyzedMealAdded(id, mealType)
        message("تمت إضافة ${meal.dishName} إلى ${mealType.label}")
    }

    /** حذف وجبة من «سجل الوجبات» مع صورة ملفها إن لم تعد مستخدمة في اليوميات. */
    fun deleteAnalyzedMeal(id: Long) = launchAction {
        val meal = repo.getAnalyzedMeal(id) ?: run { message("لم نعثر على الوجبة في السجل"); return@launchAction }
        repo.deleteAnalyzedMeal(id)
        val path = meal.imagePath
        if (!path.isNullOrBlank() && meals.value.none { it.imagePath == path }) ImageStore.deleteFile(path)
        if (analysisState.value.historyId == id) {
            analysisState.value = analysisState.value.copy(historyId = null)
        }
        message("تم حذف ${meal.dishName} من السجل")
    }

    /** مشاركة بطاقة وجبة نتيجة تحليل الصورة بالذكاء الاصطناعي بأحد التصاميم الثلاثة (الصورة كاملة دون قص). */
    fun shareAnalysisCard(style: MealShareStyle = MealShareStyle.FULL_PHOTO) = launchAction {
        val state = analysisState.value
        val analysis = state.analysis ?: return@launchAction
        val est = analysis.estimate ?: return@launchAction
        val data = ShareMealData(
            dishName = mealTitle(est),
            items = est.ingredients.map {
                ShareMealItem(if (it.isEstimated) "${it.nameAr} (محتمل)" else it.nameAr, it.grams, it.calories)
            },
            calories = est.totalCalories, protein = est.totalProtein, carbs = est.totalCarbs, fat = est.totalFat,
            dateLabel = ArabicDates.full(LocalDate.now()), imagePath = state.imagePath,
            sourceLabel = "تحليل ذكي محلي • ${(analysis.vision.confidence.coerceIn(0f, 1f) * 100).roundToInt()}%"
        )
        val file = container.shareCardGenerator.createMealCard(data, style) ?: error("تعذّر إنشاء صورة المشاركة")
        shareCard.value = ShareCardUi(file, "مشاركة الوجبة")
    }

    fun shareStepsCard() = launchAction {
        val activity = todayActivity.value
        val p = profile.value
        val height = p?.heightCm ?: 170.0
        val weight = p?.weightKg ?: 75.0
        val goal = ActivityGoals.normalizeGoal(stepGoal.value)
        val summary = BodyAnalytics.activitySummary(activity.steps, height, weight)
        val data = ShareStepsData(
            steps = activity.steps, goal = goal,
            distanceKm = activity.distanceKm.takeIf { it > 0.0 } ?: summary.distanceKm,
            activeMinutes = activity.activeMinutes.takeIf { it > 0 } ?: summary.activeMinutes,
            caloriesBurned = activity.caloriesBurned.takeIf { it > 0 } ?: summary.caloriesBurned,
            dateLabel = ArabicDates.full(LocalDate.now())
        )
        val file = container.shareCardGenerator.createStepsCard(data) ?: error("تعذّر إنشاء بطاقة المشاركة")
        shareCard.value = ShareCardUi(file, "بطاقة الخطوات")
    }

    fun shareWeightCard() = launchAction {
        val p = profile.value ?: run { message("أكمل ملفك أولاً"); return@launchAction }
        val metrics = bodyMetrics.value
        val weightPoints = metrics.mapNotNull { m -> m.weightKg?.let { w -> DateKeys.parse(m.date)?.let { it to w } } }
            .groupBy { it.first }.map { it.value.last() }.sortedBy { it.first }
        val current = weightPoints.lastOrNull()?.second ?: p.weightKg
        val f = forecast.value ?: BodyAnalytics.forecast(metrics, p, NutritionCalculator.calculate(p))
        val data = ShareWeightData(
            currentKg = current, targetKg = p.targetWeightKg, startKg = weightPoints.firstOrNull()?.second,
            points = weightPoints.takeLast(14).map { ArabicDates.short(it.first) to it.second },
            forecastDateLabel = f.estimatedDate?.let { ArabicDates.full(it) }, dateLabel = ArabicDates.full(LocalDate.now())
        )
        val file = container.shareCardGenerator.createWeightCard(data) ?: error("تعذّر إنشاء بطاقة المشاركة")
        shareCard.value = ShareCardUi(file, "بطاقة الوزن")
    }

    fun shareAchievementCard(achievement: Achievement) = launchAction {
        val g = gamification.value
        val p = profile.value
        val data = ShareAchievementData(
            title = achievement.title, description = achievement.description, points = achievement.points,
            levelLabel = g?.let { "المستوى ${it.level}" } ?: "المستوى 1", streak = g?.streak ?: 0,
            userName = p?.name ?: "صديق قِوام", dateLabel = ArabicDates.full(LocalDate.now())
        )
        val file = container.shareCardGenerator.createAchievementCard(data) ?: error("تعذّر إنشاء بطاقة المشاركة")
        shareCard.value = ShareCardUi(file, "بطاقة الإنجاز")
    }

    /** تصدير يوم واحد من الخطة الغذائية (اليوم المحدد) كبطاقة صورة احترافية بها أيقونات الماكروز. */
    fun exportDietPlanImage(dayIndex: Int = 0) = launchAction {
        val diet = repo.getDietPlan() ?: run { message("ولّد الخطة الغذائية أولاً"); return@launchAction }
        if (diet.isEmpty) {
            message("ولّد الخطة الغذائية أولاً")
            return@launchAction
        }
        val idx = dayIndex.coerceIn(0, diet.days.lastIndex)
        val targets = repo.getProfile()?.let { profile ->
            val nutrition = NutritionCalculator.calculate(profile)
            DayCardTargets(nutrition.proteinG, nutrition.carbsG, nutrition.fatG)
        }
        val file = withContext(Dispatchers.IO) {
            container.dietPlanCardGenerator.createDayCard(diet, idx, targets)
        } ?: error("تعذّر إنشاء صورة اليوم")
        shareCard.value = ShareCardUi(file, "بطاقة اليوم ${idx + 1} من خطتي الغذائية")
    }

    fun dismissShareCard() { shareCard.value = null }

    // ================= الماء والنشاط والجسم =================
    fun addWater(amountMl: Int = 250) = launchAction {
        repo.addWater(amountMl, todayKey.value)
        message("تم تسجيل $amountMl مل ماء")
    }

    fun removeWaterLog(id: Long) = launchAction { repo.deleteWater(id) }

    fun addManualWalk(minutes: Int) = launchAction {
        if (minutes <= 0) { message("أدخل مدة صحيحة"); return@launchAction }
        repo.addManualWalk(minutes, todayKey.value)
        publishActivityNotification()
        message("تم تسجيل مشي $minutes دقيقة")
    }

    fun syncHealthConnect() = launchAction {
        if (!healthManager.isAvailable()) {
            message("Health Connect غير متاح على هذا الجهاز — استخدم تسجيل المشي اليدوي.")
            return@launchAction
        }
        val steps = healthManager.readTodaySteps()
        if (steps == null) {
            message("لم تُمنح صلاحية قراءة الخطوات من Health Connect.")
            return@launchAction
        }
        val before = todayActivity.value.steps
        repo.importHealthSteps(todayKey.value, steps)
        publishActivityNotification()
        message(if (steps > before) "تمت مزامنة $steps خطوة من Health Connect" else "خطواتك في Health Connect ($steps) لا تتجاوز المسجل حالياً.")
    }

    fun saveBodyMetric(weightKg: Double?, waist: Double?, chest: Double?, arm: Double?, hip: Double?, note: String, photoPath: String?) = launchAction {
        if (weightKg == null && waist == null && chest == null && arm == null && hip == null && photoPath == null) {
            message("أدخل قياساً واحداً على الأقل أو أضف صورة"); return@launchAction
        }
        repo.addBodyMetric(BodyMetric(
            date = todayKey.value, weightKg = weightKg, waistCm = waist, chestCm = chest, armCm = arm, hipCm = hip,
            note = note.trim(), photoPath = photoPath
        ))
        if (weightKg != null) {
            val p = repo.getProfile()
            if (p != null && abs(p.weightKg - weightKg) > 0.01) {
                hybridJob?.cancel()
                val updated = p.copy(weightKg = weightKg)
                repo.saveProfile(updated)
                rebuildDietPlan(updated)
            }
        }
        publishActivityNotification()
        message("تم حفظ القياس")
    }

    fun deleteBodyMetric(id: Long) = launchAction {
        val metric = bodyMetrics.value.firstOrNull { it.id == id }
        repo.deleteBodyMetric(id)
        metric?.photoPath?.let { ImageStore.deleteFile(it) }
        message("تم حذف القياس")
    }

    // ================= التمارين =================
    fun saveWorkoutSession(planId: String?, planName: String, exercisesDone: List<WorkoutExerciseInput>, durationSeconds: Int) = launchAction {
        val completed = exercisesDone.filter { ex -> ex.sets.any { it.completed } }
        val totalSets = completed.sumOf { ex -> ex.sets.count { it.completed } }
        if (totalSets == 0) { message("أكمل مجموعة واحدة على الأقل قبل إنهاء الجلسة"); return@launchAction }
        val weight = repo.getProfile()?.weightKg ?: 70.0
        val minutes = ceil(durationSeconds / 60.0).toInt().coerceAtLeast(1)
        val avgMet = completed.map { it.met }.average().takeIf { !it.isNaN() } ?: 4.0
        val calories = NutritionCalculator.exerciseCalories(avgMet, weight, minutes).coerceAtLeast(15)
        val log = WorkoutLog(
            date = todayKey.value, planId = planId, planName = planName, durationMin = minutes,
            caloriesBurned = calories, exercisesCount = completed.size, totalSets = totalSets
        )
        val sets = completed.flatMap { ex ->
            ex.sets.filter { it.completed }.mapIndexed { i, s ->
                WorkoutSet(logId = 0, exerciseId = ex.exerciseId, exerciseName = ex.name, setNumber = i + 1, weightKg = s.weightKg, reps = s.reps, completed = true)
            }
        }
        repo.saveWorkout(log, sets)
        message("تم حفظ الجلسة! أحرقت حوالي $calories سعرة")
    }

    // ================= المدرب الذكي (Gemma 4 E2B المحلي + المحرك الحتمي) =================
    fun refreshCoachStatus() {
        viewModelScope.launch(Dispatchers.IO) { refreshCoachStatusNow() }
    }

    private fun refreshCoachStatusNow() {
        val ready = runCatching {
            VlmBridge.isAvailable() && modelDownloadManager.readyForAnalysis() != null
        }.getOrDefault(false)
        coachGemmaReady.value = ready
    }

    fun setCoachDeepThinking(enabled: Boolean) {
        coachDeepThinking.value = enabled
    }

    fun sendCoachMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || coachTyping.value) return
        viewModelScope.launch {
            repo.addChatMessage("user", "", trimmed)
            coachTyping.value = true
            coachStage.value = "أقرأ بياناتك…"
            try {
                val snapshot = buildCoachSnapshot()
                if (snapshot == null) {
                    repo.addChatMessage("assistant", CoachAgent.GENERAL.name, "أكمل ملفك الشخصي أولاً حتى أستطيع مساعدتك ببياناتك.")
                } else {
                    val deep = coachDeepThinking.value
                    val reply = withContext(Dispatchers.Default) {
                        val ready = runCatching {
                            if (VlmBridge.isAvailable()) modelDownloadManager.readyForAnalysis() else null
                        }.getOrNull()
                        if (ready != null) {
                            coachGemmaReady.value = true
                            val threads = me.rn0x.qiwam.ai.SmartVlmAnalyzer.preferredThreads()
                            val modelPath = ready.modelFile.absolutePath
                            val mmprojPath = ready.mmprojFile.absolutePath
                            val generator = CoachTextGenerator { sys, user, maxTokens, temperature, topK ->
                                VlmBridge.generateChat(
                                    modelPath = modelPath,
                                    mmprojPath = mmprojPath,
                                    systemPrompt = sys,
                                    userPrompt = user,
                                    maxTokens = maxTokens,
                                    threads = threads,
                                    temperature = temperature,
                                    topP = 0.9f,
                                    topK = topK
                                )
                            }
                            container.gemmaCoach.reply(
                                question = trimmed,
                                snapshot = snapshot,
                                generator = generator,
                                deepThinking = deep,
                                onStage = { stage -> coachStage.value = stage }
                            )
                        } else {
                            coachGemmaReady.value = false
                            container.coachEngine.reply(trimmed, snapshot)
                        }
                    }
                    repo.addChatMessage("assistant", reply.agent.name, reply.text)
                    Log.i(
                        "QiwamCoach",
                        "source=${reply.source} agent=${reply.agent} deep=$deep latencyMs=${reply.latencyMs} chars=${reply.text.length}"
                    )
                }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                repo.addChatMessage("assistant", CoachAgent.GENERAL.name, "تعذّر إكمال الرد الآن: ${t.message ?: "خطأ غير معروف"}. حاول مرة أخرى.")
            } finally {
                coachTyping.value = false
                coachStage.value = ""
            }
        }
    }

    fun clearCoachChat() = launchAction {
        repo.clearChat()
        repo.addChatMessage("assistant", CoachAgent.GENERAL.name, "بدأنا محادثة جديدة! اسألني عن وجبة، تمرين، ماء، أو أي نصيحة صحية.")
    }

    private suspend fun buildCoachSnapshot(): CoachSnapshot? {
        val p = repo.getProfile() ?: return null
        val key = DateKeys.today()
        val date = DateKeys.parse(key) ?: LocalDate.now()
        val allWorkouts = repo.getWorkoutLogs()
        val todayWorkoutLogs = allWorkouts.filter { it.date == key }
        val bonus = NutritionCalculator.exerciseWaterBonus(todayWorkoutLogs.sumOf { it.durationMin.coerceAtLeast(0) })
        val basePlan = NutritionCalculator.calculate(p)
        val plan = basePlan.copy(waterMl = basePlan.waterMl + bonus)
        val metrics = repo.getBodyMetrics()
        val g = gamification.value
        val todayMeals = repo.getMealsByDate(key)
        val weekStart = date.minusDays(6).toString()
        val recentMeals = runCatching {
            repo.getAllMeals().filter { it.date >= weekStart && it.date != key }
        }.getOrDefault(todayMeals)
        val chatHistory = runCatching {
            repo.getChat().let { list ->
                val withoutCurrent = if (list.lastOrNull()?.role == "user") list.dropLast(1) else list
                withoutCurrent.takeLast(6)
            }
        }.getOrDefault(emptyList())
        val analyzedTitles = analyzedMeals.value.sortedByDescending { it.createdAt }.take(4).map {
            "${it.dishName} (${it.calories.roundToInt()} سعرة)"
        }
        return CoachSnapshot(
            profile = p, plan = plan, date = date, hour = LocalTime.now().hour,
            meals = todayMeals, waterMl = repo.getWaterByDate(key).sumOf { it.amountMl },
            activity = repo.getActivity(key), latestBody = metrics.lastOrNull(),
            forecast = BodyAnalytics.forecast(metrics, p, plan), dietPlan = repo.getDietPlan(),
            exercises = repo.getAllExercises(), plans = repo.getAllPlans(), foods = plannerFoods(),
            streak = g?.streak ?: 0, points = g?.points ?: 0, todayWorkouts = todayWorkoutLogs,
            training = _training.value,
            workoutHistory = allWorkouts,
            bodyHistory = metrics,
            recentMeals = recentMeals,
            chatHistory = chatHistory,
            recentAnalyzedTitles = analyzedTitles
        )
    }

    // ================= المنتجات والأطعمة المخصصة =================
    fun lookupBarcode(barcode: String, onResult: (Product?) -> Unit) {
        viewModelScope.launch {
            val product = runCatching { repo.getProductByBarcode(barcode.trim()) }.getOrNull()
            onResult(product)
        }
    }

    /** تحميل بيانات مكتبة المنتجات المدمجة (العدد، الفئات) في الخلفية. */
    fun refreshCatalogInfo() {
        viewModelScope.launch {
            val available = runCatching { repo.catalogAvailable() }.getOrDefault(false)
            catalogAvailable.value = available
            if (!available) return@launch
            runCatching { repo.catalogMeta() }.getOrNull()?.let { if (it.total > 0) catalogMeta.value = it }
            runCatching { repo.catalogCategories() }.getOrNull()?.let { if (it.isNotEmpty()) catalogCategories.value = it }
        }
    }

    /** صفحة من مكتبة المنتجات المدمجة (بحث/تصفح حسب الفئة) مع حالة فشل واضحة. */
    suspend fun loadCatalogPage(categoryId: Int?, query: String, offset: Int, limit: Int): CatalogPage = runCatching {
        val items = repo.searchCatalog(categoryId, query, offset, limit)
        val total = if (offset == 0) repo.countCatalog(categoryId, query) else -1
        CatalogPage(items = items, total = total, failed = false)
    }.getOrElse { CatalogPage(failed = true) }

    suspend fun countCatalog(categoryId: Int?, query: String): Int =
        runCatching { repo.countCatalog(categoryId, query) }.getOrDefault(0)

    fun saveProduct(product: Product) = launchAction {
        if (product.barcode.isBlank() || product.name.isBlank()) { message("أدخل اسماً وباركود صحيحين"); return@launchAction }
        repo.addOrUpdateProduct(product.copy(isCustom = true, createdAt = System.currentTimeMillis()))
        message("تم حفظ المنتج محلياً")
    }

    fun deleteCustomProduct(barcode: String) = launchAction {
        repo.deleteCustomProduct(barcode)
        message("تم حذف المنتج")
    }

    fun addCustomFood(name: String, servingName: String, servingGrams: Double, kcalPer100: Double, proteinPer100: Double, carbsPer100: Double, fatPer100: Double, fiberPer100: Double) = launchAction {
        if (name.isBlank() || kcalPer100 < 0 || servingGrams <= 0) { message("أدخل بيانات غذائية صحيحة"); return@launchAction }
        val food = Food(
            id = "custom_${System.currentTimeMillis()}", nameAr = name.trim(), category = "dish",
            mealTypes = MealType.entries.toSet(), calories = kcalPer100, protein = proteinPer100.coerceAtLeast(0.0),
            carbs = carbsPer100.coerceAtLeast(0.0), fat = fatPer100.coerceAtLeast(0.0), fiber = fiberPer100.coerceAtLeast(0.0),
            servingName = servingName.ifBlank { "حصة" }, servingGrams = servingGrams.coerceIn(5.0, 2000.0),
            priceTier = 2, isCustom = true
        )
        repo.addCustomFood(food)
        message("تمت إضافة الطعام المخصص إلى المكتبة")
    }

    // ================= الإشعارات =================
    fun updateReminders(transform: (ReminderSettings) -> ReminderSettings) = launchAction {
        prefs().updateReminders(transform)
        ReminderScheduler.rescheduleAll(app, prefs().current().reminders)
    }

    fun sendTestReminder() {
        ReminderScheduler.scheduleTest(app, 3)
        viewModelScope.launch { message("سيصل إشعار تجريبي خلال 3 ثوانٍ — يمكنك مغادرة التطبيق لرؤيته في شريط الإشعارات") }
    }

    // ================= التقارير والنسخ الاحتياطي =================
    fun generateReport() {
        viewModelScope.launch {
            reportGenerating.value = true
            runCatching {
                val data = buildReportData()
                container.pdfReportGenerator.generate(data).getOrThrow()
            }.onSuccess { file ->
                reportFile.value = file
                message("تم إنشاء تقرير PDF احترافي من 4 صفحات")
            }.onFailure { message("تعذّر إنشاء التقرير: ${it.message ?: "خطأ غير معروف"}") }
            reportGenerating.value = false
        }
    }

    private suspend fun buildReportData(): PdfReportData {
        val p = repo.getProfile() ?: error("أكمل ملفك الشخصي أولاً")
        val plan = NutritionCalculator.calculate(p)
        val today = LocalDate.now()
        val todayKeyStr = DateKeys.of(today)
        val logs = repo.getWorkoutLogs()
        val metrics = repo.getBodyMetrics()
        val days = (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val key = DateKeys.of(date)
            val dayMeals = repo.getMealsByDate(key)
            val activity = repo.getActivity(key)
            ReportDay(
                date = date, kcal = dayMeals.sumOf { it.calories }.roundToInt(),
                protein = dayMeals.sumOf { it.protein }, waterMl = repo.getWaterByDate(key).sumOf { it.amountMl },
                steps = activity?.steps ?: 0, workouts = logs.count { it.date == key }
            )
        }
        val acts = days.mapNotNull { repo.getActivity(DateKeys.of(it.date)) }
        val g = gamification.value ?: Gamification.evaluate(GamificationInput(emptyList(), 0, 0, 0, 0, false, 0, today))
        val diet = repo.getDietPlan()
        val counts = (container.nutritionDb.foods.size + repo.getCustomFoods().size) to repo.getAllExercises().size
        return PdfReportData(
            profile = p, plan = plan, generatedDate = today, days = days,
            todayMeals = repo.getMealsByDate(todayKeyStr), waterTodayMl = repo.getWaterByDate(todayKeyStr).sumOf { it.amountMl },
            latestBody = metrics.lastOrNull { it.weightKg != null } ?: metrics.lastOrNull(), bodyMetrics = metrics,
            forecast = BodyAnalytics.forecast(metrics, p, plan), workoutLogs = logs, activities = acts,
            dietPlan = diet, gamification = g, foodsCount = counts.first, exercisesCount = counts.second
        )
    }

    suspend fun exportBackup(): Result<String> = runCatching { container.backupManager.exportJson() }

    fun restoreBackup(json: String) {
        viewModelScope.launch {
            container.backupManager.importJson(json).onSuccess { s ->
                ReminderScheduler.rescheduleAll(app, prefs().current().reminders)
                message("تمت الاستعادة بنجاح: ${s.meals} وجبة، ${s.bodyMetrics} قياس، ${s.workouts} تمرين، ${s.images} صورة، ${s.analyzedMeals} في سجل الوجبات")
            }.onFailure { message("فشل الاستيراد: ${it.message ?: "ملف غير صالح"}") }
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            runCatching {
                StepCounterService.stop(app)
                prefs().setStepsTrackingEnabled(false)
                container.backupManager.resetAllData()
                prefs().resetSetupProgress()
                _finishingSetup.value = false
                ReminderScheduler.rescheduleAll(app, ReminderSettings(masterEnabled = false))
            }.onSuccess { message("تمت إعادة ضبط بياناتك") }.onFailure { message("تعذّر الحذف: ${it.message}") }
        }
    }

    fun showMessage(text: String) {
        viewModelScope.launch { message(text) }
    }
}
