package me.rn0x.qiwam.core

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import me.rn0x.qiwam.ai.CoachEngine
import me.rn0x.qiwam.ai.GemmaCoach
import me.rn0x.qiwam.ai.GemmaMealSuggester
import me.rn0x.qiwam.ai.GemmaMealTextAdvisor
import me.rn0x.qiwam.ai.KnowledgeBase
import me.rn0x.qiwam.ai.MealAnalysisEngine
import me.rn0x.qiwam.ai.ModelDownloadManager
import me.rn0x.qiwam.data.backup.BackupManager
import me.rn0x.qiwam.data.local.QiwamDatabase
import me.rn0x.qiwam.data.preferences.PreferencesManager
import me.rn0x.qiwam.data.repository.QiwamRepository
import me.rn0x.qiwam.domain.ai.IngredientLibrary
import me.rn0x.qiwam.domain.ai.NutritionDb
import me.rn0x.qiwam.reports.DietPlanCardGenerator
import me.rn0x.qiwam.reports.PdfReportGenerator
import me.rn0x.qiwam.reports.ShareCardGenerator
import me.rn0x.qiwam.services.HealthConnectManager
import me.rn0x.qiwam.services.NotificationHelper
import me.rn0x.qiwam.services.ReminderScheduler

/**
 * حاوية التبعيات اليدوية الخفيفة (بدون Hilt) — نقطة تجميع كل الوحدات.
 * تسهّل استبدال أي محرك أو إضافة ميزة جديدة.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: QiwamDatabase = QiwamDatabase.build(appContext)
    val prefs: PreferencesManager = PreferencesManager(appContext)
    /** مكتبة المنتجات الغذائية المدمجة بالباركود (SQLite جاهزة تُنسخ مرة واحدة وتُقرأ للقراءة فقط). */
    val productCatalog: me.rn0x.qiwam.data.catalog.ProductCatalog = me.rn0x.qiwam.data.catalog.ProductCatalog(appContext)
    val repository: QiwamRepository = QiwamRepository(appContext, database, prefs, productCatalog)

    /** قاعدة الغذاء الموحّدة المدمجة (دمج USDA/CoFID/AFCD/WAFCT + Arabic + مرادفات + قيم/100غ). تُحمّل مرة على IO. */
    val nutritionDb: NutritionDb by lazy { loadNutritionDb(appContext) }

    /** جداول التغذية المحسوبة (15 جدولاً × 3 قوائم يومية × 4 وجبات) — تُقرأ مرة واحدة من assets. */
    val mealTables: me.rn0x.qiwam.domain.nutrition.MealTablesData by lazy {
        me.rn0x.qiwam.data.nutrition.MealTablesCatalog.load(appContext)
    }

    /** مدير تنزيل نموذج تحويل الصوت المحلي (Whisper Small — ~190MB، يُنزَّل مرة واحدة دون إنترنت بعده). */
    val speechModelManager: me.rn0x.qiwam.ai.SpeechModelManager = me.rn0x.qiwam.ai.SpeechModelManager(appContext)

    /** مدير التنزيل الموحّد: Gemma 4 E2B + نموذج تقسيم FoodSeg103 المدمج. */
    val modelDownloadManager: ModelDownloadManager = ModelDownloadManager(appContext, prefs)

    /** طبقة الاقتراحات الهجينة: Gemma تقترح أسماء وجبات والمولّد الحتمي يتحقق ويحسب من القاعدة. */
    val gemmaMealSuggester: GemmaMealSuggester = GemmaMealSuggester()

    /** الفهم الأدق لوصف الوجبة نصاً/صوتاً: Gemma تقترح المكوّنات والكميات وMealTextParser يتحقق ويحسب من القاعدة. */
    val gemmaMealTextAdvisor: GemmaMealTextAdvisor = GemmaMealTextAdvisor()

    /** محرك التحليل الطبقي الجديد (L0–L6). */
    val analysisEngine: MealAnalysisEngine by lazy { MealAnalysisEngine(appContext, nutritionDb, modelDownloadManager) }

    /** قاعدة معرفة موحّدة: 31 موضوعاً غذائياً + 61 موضوعاً رياضياً/رياضياً-غذائياً من assets (بدون إنترنت). */
    val knowledgeBase: KnowledgeBase by lazy {
        fun read(path: String): String = runCatching {
            appContext.assets.open(path).bufferedReader().use { it.readText() }
        }.getOrDefault("")
        val nutrition = KnowledgeBase.entriesFromJson(read("data/nutrition_kb.json"))
        val coach = KnowledgeBase.entriesFromJson(read("data/training/coach_kb.json"))
        KnowledgeBase.fromEntries(nutrition + coach)
    }
    val coachEngine: CoachEngine by lazy { CoachEngine(knowledgeBase) }
    val gemmaCoach: GemmaCoach by lazy { GemmaCoach(coachEngine, knowledgeBase) }
    val backupManager: BackupManager = BackupManager(appContext, database, prefs)
    val shareCardGenerator: ShareCardGenerator = ShareCardGenerator(appContext)
    /** مصدّر الخطة الغذائية كصورة احترافية (ملصق أسبوعي 1080px). */
    val dietPlanCardGenerator: DietPlanCardGenerator = DietPlanCardGenerator(appContext)
    val pdfReportGenerator: PdfReportGenerator = PdfReportGenerator(appContext)
    val healthConnectManager: HealthConnectManager = HealthConnectManager(appContext)

    fun start() {
        NotificationHelper.createChannels(appContext)
        scope.launch {
            runCatching {
                repository.ensureSeeded()
                productCatalog.warmUp()
                modelDownloadManager.refresh()
                // تسخين قاعدة الغذاء الموحّدة وفهرس مكتبة المكوّنات مبكراً حتى لا يتأخر أول تحليل أو فتح المكتبة
                runCatching { IngredientLibrary.warmUp(nutritionDb) }
                val settings = prefs.current()
                if (settings.onboardingDone) {
                    ReminderScheduler.rescheduleAll(appContext, settings.reminders)
                }
                // تتبع الخطوات في الخلفية «دائماً»: يُستأنف تلقائياً عند فتح التطبيق إن كان مفعّلاً والصلاحية ممنوحة
                if (settings.stepsTrackingEnabled) {
                    runCatching { me.rn0x.qiwam.services.StepCounterService.startIfPermitted(appContext) }
                }
            }
        }
    }

    companion object {
        fun loadNutritionDb(context: Context): NutritionDb {
            val a = context.applicationContext.assets
            val json = a.open("data/nutrition/nutrition_db.json").bufferedReader().use { it.readText() }
            return NutritionDb.fromJson(json)
        }
    }
}
