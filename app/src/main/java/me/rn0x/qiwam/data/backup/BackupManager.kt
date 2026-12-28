package me.rn0x.qiwam.data.backup

import android.content.Context
import android.util.Base64
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.data.local.ActivityEntity
import me.rn0x.qiwam.data.local.AnalyzedMealEntity
import me.rn0x.qiwam.data.local.BodyMetricEntity
import me.rn0x.qiwam.data.local.ChatMessageEntity
import me.rn0x.qiwam.data.local.DietPlanEntity
import me.rn0x.qiwam.data.local.ExerciseEntity
import me.rn0x.qiwam.data.local.FoodEntity
import me.rn0x.qiwam.data.local.MealEntryEntity
import me.rn0x.qiwam.data.local.ProductEntity
import me.rn0x.qiwam.data.local.QiwamDatabase
import me.rn0x.qiwam.data.local.UserProfileEntity
import me.rn0x.qiwam.data.local.WaterLogEntity
import me.rn0x.qiwam.data.local.WorkoutLogEntity
import me.rn0x.qiwam.data.local.WorkoutPlanEntity
import me.rn0x.qiwam.data.local.WorkoutSetEntity
import me.rn0x.qiwam.data.preferences.AppSettings
import me.rn0x.qiwam.data.preferences.PreferencesManager
import java.io.File

data class BackupPayload(
    val format: String = "qiwam-backup",
    val version: Int = 1,
    val appVersion: String = me.rn0x.qiwam.BuildConfig.VERSION_NAME,
    val exportedAt: Long = System.currentTimeMillis(),
    val profile: UserProfileEntity? = null,
    val foods: List<FoodEntity> = emptyList(),
    val mealEntries: List<MealEntryEntity> = emptyList(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val workoutPlans: List<WorkoutPlanEntity> = emptyList(),
    val workoutLogs: List<WorkoutLogEntity> = emptyList(),
    val workoutSets: List<WorkoutSetEntity> = emptyList(),
    val bodyMetrics: List<BodyMetricEntity> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val activities: List<ActivityEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val chatMessages: List<ChatMessageEntity> = emptyList(),
    val dietPlan: DietPlanEntity? = null,
    val analyzedMeals: List<AnalyzedMealEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val images: Map<String, String> = emptyMap()
)

data class BackupSummary(
    val meals: Int,
    val waterLogs: Int,
    val bodyMetrics: Int,
    val workouts: Int,
    val foods: Int,
    val products: Int,
    val images: Int,
    val hasProfile: Boolean,
    val analyzedMeals: Int = 0
)

/**
 * نسخ احتياطي واسترجاع كامل لكل تفاصيل التطبيق في ملف JSON واحد
 * (الجداول + الإعدادات + الصور الداخلية بترميز Base64).
 */
class BackupManager(
    context: Context,
    private val db: QiwamDatabase,
    private val prefs: PreferencesManager
) {
    private val appContext = context.applicationContext
    private val gson = GsonBuilder().serializeNulls().create()
    private val dao = db.qiwamDao()
    private val imagesDir: File get() = File(appContext.filesDir, "images")

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val images = mutableMapOf<String, String>()
        val dir = imagesDir
        if (dir.exists()) {
            dir.listFiles()?.filter { it.isFile && it.length() < 8 * 1024 * 1024 }?.forEach { file ->
                images[file.name] = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            }
        }
        val customFoods = dao.getAllFoods().filter { it.isCustom }
        // منتجات الباركود المدمجة لم تعد تُنسخ في النسخة الاحتياطية؛ نصدّر منتجات المستخدم المخصصة فقط.
        val payload = BackupPayload(
            profile = dao.getProfile(),
            foods = customFoods,
            mealEntries = dao.getAllMeals(),
            exercises = dao.getAllExercises(),
            workoutPlans = dao.getAllPlans(),
            workoutLogs = dao.getAllWorkoutLogs(),
            workoutSets = dao.getAllWorkoutSets(),
            bodyMetrics = dao.getAllBodyMetrics(),
            waterLogs = dao.getAllWater(),
            activities = dao.getAllActivities(),
            products = dao.getAllProducts().filter { it.isCustom },
            chatMessages = dao.getAllChat(),
            dietPlan = dao.getDietPlan(),
            analyzedMeals = dao.getAllAnalyzedMeals(),
            settings = prefs.current(),
            images = images
        )
        gson.toJson(payload)
    }

    suspend fun importJson(json: String): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = gson.fromJson(json, BackupPayload::class.java)
                ?: error("ملف النسخة الاحتياطية غير صالح")
            require(payload.format == "qiwam-backup") { "هذا الملف ليس نسخة احتياطية من قِوام" }
            require(payload.version in 1..1) { "إصدار النسخة الاحتياطية غير مدعوم" }

            // الجداول
            dao.clearMeals(); dao.clearWater(); dao.clearBodyMetrics()
            dao.clearWorkoutSets(); dao.clearWorkoutLogs(); dao.clearActivities()
            dao.clearChat(); dao.clearDietPlan(); dao.clearProfile()
            dao.clearAnalyzedMeals()
            dao.clearFoods(); dao.clearExercises(); dao.clearPlans(); dao.clearProducts()

            payload.profile?.let { dao.upsertProfile(it.copy(id = 1)) }
            // نحتفظ فقط بالأطعمة المخصصة من النسخ القديمة (نتجاهل عناصر foods.json المدمجة القديمة)
            val customFoods = payload.foods
                .filter { it.isCustom || it.id.startsWith("custom_") }
                .map { it.copy(isCustom = true) }
            if (customFoods.isNotEmpty()) dao.insertFoods(customFoods)
            if (payload.mealEntries.isNotEmpty()) dao.insertMeals(payload.mealEntries)
            if (payload.exercises.isNotEmpty()) dao.insertExercises(payload.exercises)
            if (payload.workoutPlans.isNotEmpty()) dao.insertPlans(payload.workoutPlans)
            if (payload.workoutLogs.isNotEmpty()) {
                // نحافظ على المعرفات لربطها بالمجموعات
                payload.workoutLogs.forEach { log -> dao.insertWorkoutLog(log) }
            }
            if (payload.workoutSets.isNotEmpty()) dao.insertWorkoutSets(payload.workoutSets)
            if (payload.bodyMetrics.isNotEmpty()) payload.bodyMetrics.forEach { dao.insertBodyMetric(it) }
            if (payload.waterLogs.isNotEmpty()) payload.waterLogs.forEach { dao.insertWater(it) }
            if (payload.activities.isNotEmpty()) payload.activities.forEach { dao.upsertActivity(it) }
            // منتجات الباركود المدمجة (آلاف المنتجات) لم تعد تُخزَّن في Room؛ نستعيد فقط منتجات المستخدم المخصصة.
            val customProducts = payload.products.filter { it.isCustom }.map { it.copy(isCustom = true) }
            if (customProducts.isNotEmpty()) dao.insertProducts(customProducts)
            if (payload.chatMessages.isNotEmpty()) payload.chatMessages.forEach { dao.insertChat(it) }
            payload.dietPlan?.let { dao.upsertDietPlan(it) }
            if (payload.analyzedMeals.isNotEmpty()) payload.analyzedMeals.forEach { dao.insertAnalyzedMeal(it) }

            // الصور
            val dir = imagesDir
            if (dir.exists()) dir.listFiles()?.forEach { it.delete() }
            dir.mkdirs()
            payload.images.forEach { (name, base64) ->
                val safeName = File(name).name
                if (safeName.isNotBlank()) {
                    runCatching {
                        File(dir, safeName).writeBytes(Base64.decode(base64, Base64.NO_WRAP))
                    }
                }
            }

            // الإعدادات
            prefs.restore(payload.settings)

            // نعيد البذور الناقصة (تمارين/خطط/منتجات) وننظّف أي عناصر غذائية مدمجة قديمة
            // إعادة بذر مكتبة التمارين والبرامج من النسخة الحالية للتطبيق (بيانات مرجعية غير قابلة للتعديل من المستخدم)
            me.rn0x.qiwam.data.local.SeedLoader.seedIfNeeded(appContext, dao, force = true)

            BackupSummary(
                meals = payload.mealEntries.size,
                waterLogs = payload.waterLogs.size,
                bodyMetrics = payload.bodyMetrics.size,
                workouts = payload.workoutLogs.size,
                foods = customFoods.size,
                products = customProducts.size,
                images = payload.images.size,
                hasProfile = payload.profile != null,
                analyzedMeals = payload.analyzedMeals.size
            )
        }
    }

    suspend fun resetAllData() = withContext(Dispatchers.IO) {
        dao.clearMeals(); dao.clearWater(); dao.clearBodyMetrics()
        dao.clearWorkoutSets(); dao.clearWorkoutLogs(); dao.clearActivities()
        dao.clearChat(); dao.clearDietPlan(); dao.clearProfile()
        dao.clearAnalyzedMeals()
        dao.clearCustomFoods(); dao.clearCustomProducts()
        imagesDir.listFiles()?.forEach { it.delete() }
    }
}
