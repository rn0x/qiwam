package me.rn0x.qiwam

import com.google.gson.Gson
import me.rn0x.qiwam.domain.ai.NutritionDb
import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.model.Food

/** بيانات الاختبار تُقرأ من ملفات البذور الحقيقية داخل assets لضمان اختبار البيانات الفعلية */
object TestData {
    private val gson = Gson()

    data class ExerciseSeed(
        val id: String, val nameAr: String, val muscleGroup: String, val place: String, val level: String,
        val equipment: String, val sets: Int, val reps: String, val restSec: Int, val met: Double,
        val instructions: List<String> = emptyList(), val tips: String = "", val youtubeQuery: String = "",
        val illustrationKey: String = ""
    )
    data class ExerciseFile(val exercises: List<ExerciseSeed> = emptyList())

    data class PlanDaySeed(val day: Int, val title: String, val exerciseIds: List<String>, val rounds: Int = 3)
    data class PlanSeed(
        val id: String, val name: String, val description: String, val place: String, val level: String,
        val goal: String, val daysPerWeek: Int, val durationMin: Int, val caloriesEst: Int,
        val days: List<PlanDaySeed> = emptyList()
    )
    data class PlanFile(val plans: List<PlanSeed> = emptyList())

    fun readAsset(name: String): String = java.io.File("src/main/assets/$name").readText(Charsets.UTF_8)

    /** القاعدة الغذائية الموحّدة الوحيدة (nutrition_db.json) — لم يعد هناك foods.json. */
    val nutritionDb: NutritionDb by lazy {
        NutritionDb.fromJson(readAsset("data/nutrition/nutrition_db.json"))
    }
    val nutritionFoods: List<NutritionFood> get() = nutritionDb.foods
    val foods: List<Food> by lazy { nutritionDb.foods.map { it.toFood() } }

    val exercises get() = gson.fromJson(readAsset("data/exercises.json"), ExerciseFile::class.java).exercises
    val plans get() = gson.fromJson(readAsset("data/workout_plans.json"), PlanFile::class.java).plans
    val kbJson get() = readAsset("data/nutrition_kb.json")
    val gsonInstance: Gson get() = gson
}
