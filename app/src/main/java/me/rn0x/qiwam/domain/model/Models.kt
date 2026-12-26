package me.rn0x.qiwam.domain.model

import java.time.LocalDate

enum class Gender(val label: String) { MALE("ذكر"), FEMALE("أنثى") }

enum class ActivityLevel(val label: String, val factor: Double, val description: String) {
    SEDENTARY("خامل", 1.2, "عمل مكتبي وحركة قليلة جداً"),
    LIGHT("نشاط خفيف", 1.375, "تمارين خفيفة 1–3 أيام أسبوعياً"),
    MODERATE("نشاط متوسط", 1.55, "تمارين 3–5 أيام أسبوعياً"),
    ACTIVE("نشط", 1.725, "تمارين 6–7 أيام أسبوعياً"),
    VERY_ACTIVE("نشط جداً", 1.9, "عمل بدني شاق أو تدريب يومي مكثف")
}

enum class Goal(val label: String, val description: String) {
    LOSE("خسارة الوزن", "عجز حراري آمن مع بروتين مرتفع للحفاظ على العضلات"),
    MAINTAIN("الحفاظ على الوزن", "توازن السعرات مع عادات صحية مستدامة"),
    GAIN("زيادة الوزن", "فائض حراري نظيف لبناء العضلات أو زيادة الوزن")
}

enum class Pace(val label: String, val weeklyKg: Double) {
    GENTLE("تدريجي", 0.25),
    MODERATE("متوازن", 0.5),
    FAST("مكثّف", 0.75)
}

enum class MealType(val label: String, val title: String) {
    BREAKFAST("الفطور", "ابدأ يومك بطاقة متوازنة"),
    LUNCH("الغداء", "وجبتك الرئيسية الأغنى"),
    DINNER("العشاء", "خفيف ومشبع"),
    SNACK("وجبة خفيفة", "وجبة خفيفة بين الوجبات")
}

enum class ProductOrigin(val label: String) {
    SAUDI("سعودي"), ARAB("عربي"), GLOBAL("عالمي")
}

enum class WorkoutPlace(val label: String) {
    HOME("منزل"), GYM("جيم"), BOTH("منزل وجيم")
}

data class UserProfile(
    val name: String = "",
    val gender: Gender = Gender.MALE,
    val age: Int = 28,
    val heightCm: Double = 175.0,
    val weightKg: Double = 85.0,
    val targetWeightKg: Double = 75.0,
    val activityLevel: ActivityLevel = ActivityLevel.LIGHT,
    val goal: Goal = Goal.LOSE,
    val pace: Pace = Pace.MODERATE,
    val mealsPerDay: Int = 4,
    val favorites: Set<String> = emptySet(),
    val workoutPlace: WorkoutPlace = WorkoutPlace.BOTH
)

data class Food(
    val id: String,
    val nameAr: String,
    val nameEn: String = "",
    val category: String,
    val mealTypes: Set<MealType>,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double = 0.0,
    val servingName: String,
    val servingGrams: Double,
    val priceTier: Int = 2,
    val allergens: Set<String> = emptySet(),
    val healthTags: Set<String> = emptySet(),
    val isSaudi: Boolean = false,
    val isCustom: Boolean = false
) {
    val proteinPer100: Double get() = protein
    fun nutritionFor(grams: Double): NutritionFacts {
        val f = grams / 100.0
        return NutritionFacts(calories * f, protein * f, carbs * f, fat * f, fiber * f)
    }
}

data class NutritionFacts(
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0
) {
    operator fun plus(other: NutritionFacts) = NutritionFacts(
        calories + other.calories, protein + other.protein, carbs + other.carbs,
        fat + other.fat, fiber + other.fiber
    )
    operator fun times(factor: Double) = NutritionFacts(
        calories * factor, protein * factor, carbs * factor, fat * factor, fiber * factor
    )
    companion object { val ZERO = NutritionFacts() }
}

data class NutritionPlan(
    val bmr: Int,
    val tdee: Int,
    val targetCalories: Int,
    val calorieDelta: Int,
    val effectiveGoal: Goal,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fiberG: Int,
    val waterMl: Int,
    val weeklyChangeKg: Double,
    val weeksToGoal: Double?,
    val targetDate: LocalDate?,
    val bmi: Double,
    val bmiLabel: String,
    val notes: List<String>
)

data class Exercise(
    val id: String,
    val nameAr: String,
    val muscleGroup: String,
    val place: WorkoutPlace,
    val level: String,
    val equipment: String,
    val sets: Int,
    val reps: String,
    val restSec: Int,
    val met: Double,
    val instructions: List<String>,
    val tips: String,
    val youtubeQuery: String,
    val illustrationKey: String
)

data class PlanItem(
    val exerciseId: String,
    val sets: Int = 3,
    val reps: String = "",
    val restSec: Int = 60,
    val note: String = ""
)

data class PlanDay(
    val day: Int,
    val title: String,
    val exerciseIds: List<String>,
    val rounds: Int = 3,
    val focus: String = "",
    val weekday: String = "",
    val items: List<PlanItem> = emptyList()
) {
    /** وصفة الأداء لكل تمرين في اليوم (مجموعات/تكرارات/راحة) مع الرجوع لقيم التمرين الافتراضية. */
    fun itemFor(exerciseId: String): PlanItem? = items.firstOrNull { it.exerciseId == exerciseId }
}

data class WorkoutPlan(
    val id: String,
    val name: String,
    val description: String,
    val place: WorkoutPlace,
    val level: String,
    val goal: String,
    val daysPerWeek: Int,
    val durationMin: Int,
    val caloriesEst: Int,
    val days: List<PlanDay>
)

data class MealEntry(
    val id: Long = 0,
    val date: String,
    val mealType: MealType,
    val foodId: String? = null,
    val name: String,
    val grams: Double,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val groupName: String? = null,
    val source: String = "manual",
    val imagePath: String? = null,
    val confidence: Double? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class WaterLog(
    val id: Long = 0,
    val date: String,
    val amountMl: Int,
    val createdAt: Long = System.currentTimeMillis()
)

data class BodyMetric(
    val id: Long = 0,
    val date: String,
    val weightKg: Double? = null,
    val waistCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val hipCm: Double? = null,
    val note: String = "",
    val photoPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class DailyActivity(
    val date: String,
    val steps: Int = 0,
    val distanceKm: Double = 0.0,
    val activeMinutes: Int = 0,
    val caloriesBurned: Int = 0,
    val source: String = "none"
)

data class WorkoutLog(
    val id: Long = 0,
    val date: String,
    val planId: String? = null,
    val planName: String,
    val durationMin: Int,
    val caloriesBurned: Int,
    val exercisesCount: Int,
    val totalSets: Int,
    val createdAt: Long = System.currentTimeMillis()
)

data class WorkoutSet(
    val id: Long = 0,
    val logId: Long,
    val exerciseId: String,
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean = true
)

data class Product(
    val barcode: String,
    val name: String,
    val brand: String = "",
    val origin: ProductOrigin = ProductOrigin.SAUDI,
    val category: String = "عام",
    val servingSize: Double = 100.0,
    val servingUnit: String = "غ",
    val caloriesPer100: Double,
    val proteinPer100: Double,
    val carbsPer100: Double,
    val fatPer100: Double,
    val fiberPer100: Double = 0.0,
    val sugarPer100: Double = 0.0,
    val sodiumPer100: Double = 0.0,
    val ingredients: String = "",
    val allergens: Set<String> = emptySet(),
    val isCustom: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun nutritionFor(grams: Double): NutritionFacts {
        val f = grams / 100.0
        return NutritionFacts(caloriesPer100 * f, proteinPer100 * f, carbsPer100 * f, fatPer100 * f, fiberPer100 * f)
    }
    /** درجة تغذية تقريبية من 100 محلياً (بدون شبكة) */
    val nutritionScore: Int get() {
        var score = 62.0
        val p = proteinPer100 * 4 / maxOf(caloriesPer100, 1.0)
        if (p > 0.18) score += 12 else if (p > 0.10) score += 5
        if (fiberPer100 >= 4) score += 14 else if (fiberPer100 >= 2) score += 7
        if (sugarPer100 > 15) score -= 18 else if (sugarPer100 > 8) score -= 8
        if (fatPer100 > 20) score -= 10
        if (sodiumPer100 > 600) score -= 12 else if (sodiumPer100 > 300) score -= 5
        return score.coerceIn(0.0, 100.0).toInt()
    }
}

data class ChatMessage(
    val id: Long = 0,
    val role: String,
    val agent: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val icon: String,
    val progress: Int,
    val target: Int,
    val points: Int
) {
    val unlocked: Boolean get() = progress >= target
    val fraction: Float get() = if (target <= 0) 0f else (progress.toFloat() / target).coerceIn(0f, 1f)
}

data class WeeklyChallenge(
    val id: String,
    val title: String,
    val description: String,
    val icon: String,
    val progress: Int,
    val target: Int,
    val rewardPoints: Int,
    val unit: String
) {
    val completed: Boolean get() = progress >= target
    val fraction: Float get() = if (target <= 0) 0f else (progress.toFloat() / target).coerceIn(0f, 1f)
}

data class GamificationState(
    val points: Int,
    val level: Int,
    val levelTitle: String,
    val levelProgress: Float,
    val pointsToNext: Int,
    val streak: Int,
    val achievements: List<Achievement>,
    val challenges: List<WeeklyChallenge>,
    val unlockedCount: Int
)
