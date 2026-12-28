package me.rn0x.qiwam.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rn0x.qiwam.domain.model.PlanDay
import java.io.BufferedReader

/**
 * تحميل بيانات البذور المحلية من assets/data إلى Room عند أول تشغيل.
 * كل البيانات مضمّنة داخل التطبيق وتعمل دون إنترنت.
 *
 * إصدار بذور التدريب [TRAINING_SEED_VERSION] يضمن تحديث مكتبة التمارين والبرامج
 * تلقائياً على الأجهزة التي سبق تثبيت الإصدارات القديمة عليها (دون مساس ببيانات المستخدم).
 */
object SeedLoader {

    // 3: إعادة بذر إجبارية بعد إصلاح قواعد R8/Gson في الإصدار 1.0.1 (كانت daysJson في نسخة 1.0.0 مشوّهة)
    const val TRAINING_SEED_VERSION = 3
    private const val META_PREFS = "qiwam_seed_meta"
    private const val KEY_TRAINING_VERSION = "training_seed_version"

    private val gson = Gson()

    private data class ExerciseSeed(
        val id: String, val nameAr: String, val muscleGroup: String, val place: String, val level: String,
        val equipment: String = "", val equipmentAr: String = "", val nameEn: String = "",
        val sets: Int, val reps: String, val restSec: Int, val met: Double,
        val instructions: List<String> = emptyList(), val tips: String = "", val youtubeQuery: String = "",
        val illustrationKey: String = "pushup"
    )
    private data class ExerciseSeedFile(val exercises: List<ExerciseSeed> = emptyList())

    private data class PlanSeed(
        val id: String, val name: String, val description: String, val place: String, val level: String,
        val goal: String, val daysPerWeek: Int, val durationMin: Int, val caloriesEst: Int,
        val days: List<PlanDay> = emptyList()
    )
    private data class PlanSeedFile(val plans: List<PlanSeed> = emptyList())

    suspend fun seedIfNeeded(context: Context, dao: QiwamDao, force: Boolean = false) = withContext(Dispatchers.IO) {
        // القاعدة الغذائية الموحّدة تُقرأ مباشرة من assets/data/nutrition/nutrition_db.json.
        // جدول foods في Room مخصّص الآن لأطعمة المستخدم المخصصة فقط؛ ننظّف أي عناصر مدمجة قديمة
        // (isCustom = 0) كانت تُحمَّل من foods.json في الإصدارات السابقة مع الإبقاء على المخصصة.
        dao.deleteBuiltInFoods()

        val meta = context.applicationContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
        val seededTraining = meta.getInt(KEY_TRAINING_VERSION, 1)
        val refreshTraining = force || seededTraining < TRAINING_SEED_VERSION ||
            dao.countExercises() == 0 || dao.countPlans() == 0

        if (refreshTraining) {
            if (dao.countExercises() > 0) dao.clearExercises()
            val parsed = gson.fromJson(readAsset(context, "data/exercises.json"), ExerciseSeedFile::class.java)
            dao.insertExercises(parsed.exercises.map { s ->
                ExerciseEntity(
                    id = s.id, nameAr = s.nameAr, muscleGroup = s.muscleGroup, place = s.place.uppercase(),
                    level = s.level, equipment = s.equipmentAr.ifBlank { s.equipment }, sets = s.sets, reps = s.reps,
                    restSec = s.restSec, met = s.met, instructions = s.instructions.joinToString("\n"),
                    tips = s.tips, youtubeQuery = s.youtubeQuery, illustrationKey = s.illustrationKey
                )
            })
            if (dao.countPlans() > 0) dao.clearPlans()
            val plans = gson.fromJson(readAsset(context, "data/workout_plans.json"), PlanSeedFile::class.java)
            dao.insertPlans(plans.plans.map { s ->
                WorkoutPlanEntity(
                    id = s.id, name = s.name, description = s.description, place = s.place.uppercase(),
                    level = s.level, goal = s.goal, daysPerWeek = s.daysPerWeek, durationMin = s.durationMin,
                    caloriesEst = s.caloriesEst, daysJson = gson.toJson(s.days)
                )
            })
            meta.edit().putInt(KEY_TRAINING_VERSION, TRAINING_SEED_VERSION).apply()
        }

        // مكتبة المنتجات بالباركود أصبحت قاعدة ضخمة مدمجة (assets/data/barcode_catalog.db) تُقرأ للقراءة فقط
        // عبر ProductCatalog. جدول products في Room مخصّص الآن لمنتجات المستخدم المخصصة فقط (isCustom = 1):
        // نحذف أي عناصر مدمجة قديمة كانت تُحمَّل من ملف البذور الصغير في الإصدارات السابقة مع الإبقاء على المخصصة.
        dao.deleteBuiltInProducts()
    }

    fun <T> parseList(json: String, typeToken: TypeToken<List<T>>): List<T> = gson.fromJson(json, typeToken.type) ?: emptyList()

    private fun readAsset(context: Context, path: String): String =
        context.assets.open(path).bufferedReader().use(BufferedReader::readText)
}
