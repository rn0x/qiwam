package me.rn0x.qiwam.data.repository

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.data.local.ActivityEntity
import me.rn0x.qiwam.data.local.BodyMetricEntity
import me.rn0x.qiwam.data.local.ChatMessageEntity
import me.rn0x.qiwam.data.local.DietPlanEntity
import me.rn0x.qiwam.data.local.MealEntryEntity
import me.rn0x.qiwam.data.local.QiwamDao
import me.rn0x.qiwam.data.local.QiwamDatabase
import me.rn0x.qiwam.data.local.SeedLoader
import me.rn0x.qiwam.data.local.WaterLogEntity
import me.rn0x.qiwam.data.local.WorkoutLogEntity
import me.rn0x.qiwam.data.local.WorkoutSetEntity
import me.rn0x.qiwam.data.local.toDomain
import me.rn0x.qiwam.data.local.toEntity
import me.rn0x.qiwam.data.preferences.AppSettings
import me.rn0x.qiwam.data.preferences.PreferencesManager
import me.rn0x.qiwam.domain.body.BodyAnalytics
import me.rn0x.qiwam.domain.model.AnalyzedMeal
import me.rn0x.qiwam.domain.model.AnalyzedMealItem
import me.rn0x.qiwam.domain.model.AnalyzedMealItemsCodec
import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.domain.model.ChatMessage
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.domain.model.Exercise
import me.rn0x.qiwam.domain.model.Food
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.model.PlanDay
import me.rn0x.qiwam.domain.model.Product
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WaterLog
import me.rn0x.qiwam.domain.model.WorkoutLog
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.model.WorkoutSet
import me.rn0x.qiwam.domain.nutrition.DietPlan
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * المصدر الوحيد للحقيقة للتطبيق: Room + DataStore + ملفات داخلية.
 * كل الدوال الحاجبة تعمل على Dispatchers.IO.
 */
class QiwamRepository(
    context: Context,
    val db: QiwamDatabase,
    val prefs: PreferencesManager,
    val catalog: me.rn0x.qiwam.data.catalog.ProductCatalog = me.rn0x.qiwam.data.catalog.ProductCatalog(context)
) {
    private val appContext = context.applicationContext
    private val dao: QiwamDao = db.qiwamDao()
    private val gson = Gson()

    val settings: Flow<AppSettings> = prefs.settings

    val profile: Flow<UserProfile?> = dao.observeProfile().map { it?.toDomain() }
    val foods: Flow<List<Food>> = dao.observeFoods().map { list -> list.map { it.toDomain() } }
    val exercises: Flow<List<Exercise>> = dao.observeExercises().map { list -> list.map { it.toDomain() } }
    val plans: Flow<List<WorkoutPlan>> = dao.observePlans().map { list ->
        list.map { e -> e.toDomain(parsePlanDays(e.daysJson)) }
    }

    private fun parsePlanDays(json: String): List<PlanDay> {
        val type = object : TypeToken<List<PlanDay>>() {}.type
        return runCatching {
            // فلترة العناصر التالفة/القديمة (مثل JSON الذي كُتب في نسخة 1.0.0 قبل إصلاح قواعد R8)
            // قبل التحويل إلى كائنات حتى لا تصل حقول null إلى أنواع Kotlin غير القابلة للفراغ.
            val arr = com.google.gson.JsonParser.parseString(json).asJsonArray
            val valid = arr.filter { el ->
                el.isJsonObject && el.asJsonObject.get("exerciseIds")?.isJsonArray == true &&
                    el.asJsonObject.get("title")?.isJsonPrimitive == true
            }
            if (valid.isEmpty()) emptyList()
            else gson.fromJson<List<PlanDay>>(gson.toJson(valid), type) ?: emptyList()
        }.getOrDefault(emptyList())
    }
    val products: Flow<List<Product>> = dao.observeProducts().map { list -> list.filter { it.isCustom }.map { it.toDomain() } }
    val meals: Flow<List<MealEntry>> = dao.observeAllMeals().map { list -> list.map { it.toDomain() } }
    val waterLogs: Flow<List<WaterLog>> = dao.observeAllWater().map { list -> list.map { it.toDomain() } }
    val activities: Flow<List<DailyActivity>> = dao.observeActivities().map { list -> list.map { it.toDomain() } }
    val bodyMetrics: Flow<List<BodyMetric>> = dao.observeBodyMetrics().map { list -> list.map { it.toDomain() } }
    val workoutLogs: Flow<List<WorkoutLog>> = dao.observeWorkoutLogs().map { list -> list.map { it.toDomain() } }
    val workoutSets: Flow<List<WorkoutSet>> = dao.observeAllWorkoutSets().map { list -> list.map { it.toDomain() } }
    val chat: Flow<List<ChatMessage>> = dao.observeChat().map { list -> list.map { it.toDomain() } }
    val dietPlan: Flow<DietPlan?> = dao.observeDietPlan().map { it?.let { e -> parseDietPlan(e.planJson) } }
    val analyzedMeals: Flow<List<AnalyzedMeal>> = dao.observeAnalyzedMeals().map { list -> list.map { it.toDomain() } }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        SeedLoader.seedIfNeeded(appContext, dao)
    }

    // ===== الملف الشخصي =====
    suspend fun saveProfile(profile: UserProfile) = withContext(Dispatchers.IO) {
        dao.upsertProfile(profile.toEntity())
    }

    // ===== الوجبات =====
    suspend fun addMeal(entry: MealEntry): Long = withContext(Dispatchers.IO) {
        dao.insertMeal(entry.toEntity())
    }

    suspend fun addMeals(entries: List<MealEntry>) = withContext(Dispatchers.IO) {
        dao.insertMeals(entries.map { it.toEntity() })
    }

    suspend fun deleteMeal(id: Long) = withContext(Dispatchers.IO) { dao.deleteMeal(id) }

    suspend fun deleteMealGroup(date: String, mealType: String, groupName: String) = withContext(Dispatchers.IO) {
        dao.deleteMealGroup(groupName, date, mealType)
    }

    /** تفريغ وجبة كاملة (كل عناصرها) في يوم معيّن — يرجع عدد العناصر المحذوفة. */
    suspend fun deleteMealsByType(date: String, mealType: MealType): Int = withContext(Dispatchers.IO) {
        dao.deleteMealsByDateAndType(date, mealType.name)
    }

    // ===== الماء =====
    suspend fun addWater(amountMl: Int, date: String = todayKey()) = withContext(Dispatchers.IO) {
        if (amountMl <= 0) return@withContext
        dao.insertWater(WaterLogEntity(date = date, amountMl = amountMl))
    }

    suspend fun deleteWater(id: Long) = withContext(Dispatchers.IO) { dao.deleteWater(id) }

    // ===== النشاط والخطوات =====
    suspend fun addStepsDelta(date: String, deltaSteps: Int, source: String, profile: UserProfile? = null): DailyActivity =
        withContext(Dispatchers.IO) {
            val p = profile ?: dao.getProfile()?.toDomain()
            val height = p?.heightCm ?: 170.0
            val weight = p?.weightKg ?: 75.0
            val existing = dao.getActivity(date)?.toDomain() ?: DailyActivity(date)
            val steps = (existing.steps + deltaSteps.coerceAtLeast(0)).coerceAtLeast(0)
            val summary = BodyAnalytics.activitySummary(steps, height, weight)
            val updated = DailyActivity(
                date = date, steps = steps, distanceKm = summary.distanceKm,
                activeMinutes = summary.activeMinutes, caloriesBurned = summary.caloriesBurned, source = source
            )
            dao.upsertActivity(
                ActivityEntity(
                    date = date, steps = updated.steps, distanceKm = updated.distanceKm,
                    activeMinutes = updated.activeMinutes, caloriesBurned = updated.caloriesBurned, source = source
                )
            )
            updated
        }

    suspend fun addManualWalk(minutes: Int, date: String = todayKey()): DailyActivity {
        val steps = (minutes.coerceIn(1, 300)) * 100
        return addStepsDelta(date, steps, "manual")
    }

    /** استيراد خطوات من Health Connect كإجمالي لليوم (يُستبدل إن كان أكبر من المسجل) */
    suspend fun importHealthSteps(date: String, totalSteps: Int): DailyActivity = withContext(Dispatchers.IO) {
        val p = dao.getProfile()?.toDomain()
        val height = p?.heightCm ?: 170.0
        val weight = p?.weightKg ?: 75.0
        val existing = dao.getActivity(date)?.toDomain() ?: DailyActivity(date)
        if (totalSteps <= existing.steps) return@withContext existing
        val summary = BodyAnalytics.activitySummary(totalSteps, height, weight)
        val updated = DailyActivity(date, totalSteps, summary.distanceKm, summary.activeMinutes, summary.caloriesBurned, "health")
        dao.upsertActivity(ActivityEntity(date, updated.steps, updated.distanceKm, updated.activeMinutes, updated.caloriesBurned, "health"))
        updated
    }

    // ===== الجسم =====
    suspend fun addBodyMetric(metric: BodyMetric): Long = withContext(Dispatchers.IO) {
        dao.insertBodyMetric(metric.toEntity())
    }

    suspend fun deleteBodyMetric(id: Long) = withContext(Dispatchers.IO) { dao.deleteBodyMetric(id) }

    // ===== التمارين =====
    suspend fun saveWorkout(log: WorkoutLog, sets: List<WorkoutSet>): Long = withContext(Dispatchers.IO) {
        val logId = dao.insertWorkoutLog(
            WorkoutLogEntity(
                date = log.date, planId = log.planId, planName = log.planName, durationMin = log.durationMin,
                caloriesBurned = log.caloriesBurned, exercisesCount = log.exercisesCount,
                totalSets = log.totalSets, createdAt = log.createdAt
            )
        )
        if (sets.isNotEmpty()) {
            dao.insertWorkoutSets(sets.map {
                WorkoutSetEntity(
                    logId = logId, exerciseId = it.exerciseId, exerciseName = it.exerciseName,
                    setNumber = it.setNumber, weightKg = it.weightKg, reps = it.reps, completed = it.completed
                )
            })
        }
        logId
    }

    // ===== المحادثة =====
    suspend fun addChatMessage(role: String, agent: String, text: String): Long = withContext(Dispatchers.IO) {
        dao.insertChat(ChatMessageEntity(role = role, agent = agent, text = text, createdAt = System.currentTimeMillis()))
    }

    suspend fun clearChat() = withContext(Dispatchers.IO) { dao.clearChat() }

    // ===== الخطة الغذائية =====
    private val planAddedPrefs by lazy {
        appContext.getSharedPreferences("qiwam_plan_added_days", Context.MODE_PRIVATE)
    }

    /** أيام الخطة الحالية التي أُضيفت إلى اليوميات (مخزّنة محلياً حسب طابع توليد الخطة). */
    fun addedPlanDays(planGeneratedAt: Long): Set<Int> =
        planAddedPrefs.getStringSet("plan_$planGeneratedAt", emptySet()).orEmpty()
            .mapNotNull { it.toIntOrNull() }.toSet()

    /** يسجّل إضافة يوم من الخطة ويمنع تكرار إضافته مرة أخرى. يعيد مجموعة الأيام المضافة المحدّثة. */
    fun markPlanDayAdded(planGeneratedAt: Long, dayIndex: Int): Set<Int> {
        val key = "plan_$planGeneratedAt"
        val updated = addedPlanDays(planGeneratedAt) + dayIndex
        planAddedPrefs.edit().putStringSet(key, updated.map { it.toString() }.toSet()).apply()
        return updated
    }

    suspend fun saveDietPlan(plan: DietPlan) = withContext(Dispatchers.IO) {
        dao.upsertDietPlan(DietPlanEntity(planJson = gson.toJson(plan), generatedAt = plan.generatedAt))
    }

    suspend fun clearDietPlan() = withContext(Dispatchers.IO) { dao.clearDietPlan() }

    fun parseDietPlan(json: String): DietPlan? = runCatching {
        sanitizeLegacyPlan(gson.fromJson(json, DietPlan::class.java))
    }.getOrNull()

    /**
     * تنظيف الخطط المحفوظة من نسخ أقدم: إزالة ملاحظات الميزانية/الحساسية/الحالات المحذوفة،
     * وإزالة عبارة «اقتراح ذكي» من ملاحظات الوجبات، دون تغيير الوجبات أو الأرقام المحفوظة.
     */
    private fun sanitizeLegacyPlan(plan: DietPlan): DietPlan {
        val stale = listOf("ميزانية:", "تم استبعاد:", "مراعاة:", "الحساسيات", "الحالات الصحية", "الميزانية")
        val notes = plan.notes.filterNot { line -> stale.any { line.contains(it) } }
        val days = plan.days.map { day ->
            day.copy(meals = day.meals.map { meal ->
                val subtitle = if (meal.subtitle.contains("ذكي")) "وجبة خفيفة بين الوجبات" else meal.subtitle
                val note = if (!meal.note.contains("ذكي")) meal.note else {
                    meal.note.replace(" • اقتراح ذكي", "").replace("اقتراح ذكي", "").trim(' ', '•').ifBlank { "متوازن" }
                }
                if (subtitle == meal.subtitle && note == meal.note) meal
                else meal.copy(subtitle = subtitle, note = note)
            })
        }
        return plan.copy(notes = notes, days = days)
    }

    // ===== سجل الوجبات المحلّلة =====
    suspend fun addAnalyzedMeal(meal: AnalyzedMeal): Long = withContext(Dispatchers.IO) {
        dao.insertAnalyzedMeal(meal.toEntity())
    }

    suspend fun getAnalyzedMeal(id: Long): AnalyzedMeal? = withContext(Dispatchers.IO) {
        dao.getAnalyzedMeal(id)?.toDomain()
    }

    suspend fun getAllAnalyzedMeals(): List<AnalyzedMeal> = withContext(Dispatchers.IO) {
        dao.getAllAnalyzedMeals().map { it.toDomain() }
    }

    /** تحديث محتوى وجبة محفوظة بعد تعديل الاسم/المكوّنات/الوزن أو حفظها في اليوميات. */
    suspend fun updateAnalyzedMealContent(
        id: Long,
        dishName: String,
        calories: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        items: List<AnalyzedMealItem>,
        imagePath: String? = null,
        mealType: MealType? = null,
        savedToDiary: Boolean? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = dao.getAnalyzedMeal(id) ?: return@withContext false
        val updated = existing.copy(
            dishName = dishName,
            calories = calories,
            protein = protein,
            carbs = carbs,
            fat = fat,
            itemsJson = AnalyzedMealItemsCodec.encode(items),
            imagePath = imagePath ?: existing.imagePath,
            mealType = mealType?.name ?: existing.mealType,
            savedToDiary = savedToDiary ?: existing.savedToDiary
        )
        dao.updateAnalyzedMeal(updated)
        true
    }

    /** تسجيل أن الوجبة المحفوظة أُضيفت إلى يوميات اليوم مع نوع الوجبة المختار. */
    suspend fun markAnalyzedMealAdded(id: Long, mealType: MealType) = withContext(Dispatchers.IO) {
        val existing = dao.getAnalyzedMeal(id) ?: return@withContext
        dao.updateAnalyzedMeal(existing.copy(savedToDiary = true, mealType = mealType.name))
    }

    suspend fun deleteAnalyzedMeal(id: Long) = withContext(Dispatchers.IO) { dao.deleteAnalyzedMeal(id) }

    // ===== الأطعمة المخصصة والمنتجات =====
    suspend fun addCustomFood(food: Food) = withContext(Dispatchers.IO) {
        dao.insertFood(food.copy(isCustom = true).toEntity().copy(isCustom = true))
    }

    suspend fun deleteCustomFood(id: String) = withContext(Dispatchers.IO) { dao.deleteCustomFood(id) }

    /** الأطعمة المخصصة فقط (جدول Room لم يعد يحتوي عناصر القاعدة المدمجة). */
    suspend fun getCustomFoods(): List<Food> = withContext(Dispatchers.IO) {
        dao.getAllFoods().filter { it.isCustom }.map { it.toDomain() }
    }

    suspend fun addOrUpdateProduct(product: Product) = withContext(Dispatchers.IO) {
        dao.insertProduct(product.toEntity())
    }

    suspend fun deleteCustomProduct(barcode: String) = withContext(Dispatchers.IO) { dao.deleteCustomProduct(barcode) }

    /** البحث عن منتج: أولاً منتجات المستخدم المحفوظة في Room ثم مكتبة الباركود المدمجة الضخمة. */
    suspend fun getProductByBarcode(barcode: String): Product? = withContext(Dispatchers.IO) {
        val raw = barcode.trim()
        val custom = dao.getProduct(raw)?.toDomain()
        if (custom != null && custom.isCustom) return@withContext custom
        val normalized = me.rn0x.qiwam.data.catalog.ProductCatalog.normalizeBarcode(raw)
        if (normalized != null && normalized != raw) {
            val byNorm = dao.getProduct(normalized)?.toDomain()
            if (byNorm != null && byNorm.isCustom) return@withContext byNorm
        }
        if (raw.length == 12) {
            val padded = dao.getProduct("0$raw")?.toDomain()
            if (padded != null && padded.isCustom) return@withContext padded
        }
        catalog.lookup(raw)
    }

    suspend fun catalogMeta(): me.rn0x.qiwam.data.catalog.CatalogMeta = catalog.meta()

    suspend fun catalogCategories(): List<me.rn0x.qiwam.data.catalog.CatalogCategory> = catalog.categories()

    suspend fun searchCatalog(categoryId: Int?, query: String, offset: Int, limit: Int): List<Product> =
        catalog.search(categoryId, query, offset, limit)

    suspend fun countCatalog(categoryId: Int?, query: String): Int = catalog.count(categoryId, query)

    suspend fun catalogAvailable(): Boolean = catalog.isAvailable()

    suspend fun warmCatalog(): Boolean = catalog.warmUp()

    // ===== قراءات مباشرة للـAI والخدمات =====
    suspend fun getProfile(): UserProfile? = withContext(Dispatchers.IO) { dao.getProfile()?.toDomain() }
    suspend fun getAllFoods(): List<Food> = withContext(Dispatchers.IO) { dao.getAllFoods().map { it.toDomain() } }
    suspend fun getAllExercises(): List<Exercise> = withContext(Dispatchers.IO) { dao.getAllExercises().map { it.toDomain() } }
    suspend fun getAllPlans(): List<WorkoutPlan> = withContext(Dispatchers.IO) {
        dao.getAllPlans().map { e -> e.toDomain(parsePlanDays(e.daysJson)) }
    }
    suspend fun getMealsByDate(date: String): List<MealEntry> = withContext(Dispatchers.IO) { dao.getMealsByDate(date).map { it.toDomain() } }
    suspend fun getAllMeals(): List<MealEntry> = withContext(Dispatchers.IO) { dao.getAllMeals().map { it.toDomain() } }
    suspend fun getWaterByDate(date: String): List<WaterLog> = withContext(Dispatchers.IO) { dao.getWaterByDate(date).map { it.toDomain() } }
    suspend fun getActivity(date: String): DailyActivity? = withContext(Dispatchers.IO) { dao.getActivity(date)?.toDomain() }
    suspend fun getBodyMetrics(): List<BodyMetric> = withContext(Dispatchers.IO) { dao.getAllBodyMetrics().map { it.toDomain() } }
    suspend fun getWorkoutLogs(): List<WorkoutLog> = withContext(Dispatchers.IO) { dao.getAllWorkoutLogs().map { it.toDomain() } }
    suspend fun getDietPlan(): DietPlan? = withContext(Dispatchers.IO) { dao.getDietPlan()?.let { parseDietPlan(it.planJson) } }
    suspend fun getChat(): List<ChatMessage> = withContext(Dispatchers.IO) { dao.getAllChat().map { it.toDomain() } }

    // ===== النسخ الاحتياطي =====
    suspend fun getAllForBackup() = withContext(Dispatchers.IO) {
        dao.getAllFoods() to dao.getAllExercises()
    }

    fun todayKey(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

    companion object {
        fun dateKey(date: LocalDate): String = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        fun parseDate(key: String): LocalDate? = runCatching { LocalDate.parse(key) }.getOrNull()
        fun filterPlansByPlace(plans: List<WorkoutPlan>, place: WorkoutPlace): List<WorkoutPlan> =
            plans.filter { it.place == place || it.place == WorkoutPlace.BOTH }
    }
}
