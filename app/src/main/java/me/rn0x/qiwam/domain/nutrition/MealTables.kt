package me.rn0x.qiwam.domain.nutrition

import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealType

/** نموذج «جداول التغذية المحسوبة» — يُقرأ من assets/data/nutrition/meal_tables.json (محلي بالكامل). */
data class MealTablesData(
    val version: Int = 1,
    val updated: String = "",
    val source: String = "",
    val disclaimer: String = "",
    val goals: List<MealGoal> = emptyList(),
    val calorieLevels: List<Int> = emptyList(),
    val cells: List<MealTableCell> = emptyList()
)

data class MealGoal(
    val id: String = "",
    val name: String = "",
    val subtitle: String = "",
    val description: String = "",
    val color: String = "#1F9D6B",
    val proteinRatio: Int = 0,
    val carbsRatio: Int = 0,
    val fatRatio: Int = 0,
    val recommendedCalories: List<Int> = emptyList(),
    val tips: List<String> = emptyList()
)

data class MealTableCell(
    val id: String = "",
    val goal: String = "",
    val goalName: String = "",
    val targetCalories: Int = 0,
    val title: String = "",
    val subtitle: String = "",
    val recommended: Boolean = false,
    val levelNote: String = "",
    val target: MealTarget = MealTarget(),
    val tips: List<String> = emptyList(),
    val variations: List<MealTableVariation> = emptyList()
)

data class MealTarget(
    val calories: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val proteinPct: Int = 0,
    val carbsPct: Int = 0,
    val fatPct: Int = 0,
    val fiberG: Int = 0,
    val waterMl: Int = 0
)

data class MealTableVariation(
    val id: String = "",
    val name: String = "",
    val theme: String = "",
    val description: String = "",
    val totals: MealNutrition = MealNutrition(),
    val target: MealTarget = MealTarget(),
    val meals: List<MealTableMeal> = emptyList()
)

data class MealTableMeal(
    val id: String = "",
    val type: String = "",
    val name: String = "",
    val description: String = "",
    val note: String = "",
    val time: String = "",
    val image: String = "",
    val ingredients: List<MealTableIngredient> = emptyList(),
    val nutrition: MealNutrition = MealNutrition()
) {
    val mealType: MealType
        get() = when (type.uppercase()) {
            "BREAKFAST" -> MealType.BREAKFAST
            "LUNCH" -> MealType.LUNCH
            "DINNER" -> MealType.DINNER
            else -> MealType.SNACK
        }

    val totalGrams: Int get() = ingredients.sumOf { it.grams }.coerceAtLeast(1)

    /** تحويل الوجبة الجاهزة إلى عنصر يوميات (سطر واحد بالوجبة كاملة بأرقامها المحسوبة). */
    fun toDiaryEntry(date: String, groupName: String = "جدول تغذية"): MealEntry = MealEntry(
        date = date, mealType = mealType, foodId = null, name = name,
        grams = totalGrams.toDouble(), calories = nutrition.kcal.toDouble(),
        protein = nutrition.protein, carbs = nutrition.carbs, fat = nutrition.fat,
        groupName = groupName, source = "table"
    )
}

data class MealTableIngredient(
    val key: String = "",
    val name: String = "",
    val amount: String = "",
    val grams: Int = 0,
    val kcal: Int = 0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0
)

/** قيم غذائية محسوبة: الماكروز + الألياف والسكريات والصوديوم والدهون المشبعة + المعادن والفيتامينات. */
data class MealNutrition(
    val kcal: Int = 0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
    val satFat: Double = 0.0,
    val potassium: Double = 0.0,
    val calcium: Double = 0.0,
    val iron: Double = 0.0,
    val magnesium: Double = 0.0,
    val zinc: Double = 0.0,
    val vitC: Double = 0.0,
    val vitD: Double = 0.0,
    val vitB12: Double = 0.0,
    val vitA: Double = 0.0
)
