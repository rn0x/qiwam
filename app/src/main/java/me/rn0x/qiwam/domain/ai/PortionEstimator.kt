package me.rn0x.qiwam.domain.ai

import me.rn0x.qiwam.domain.model.Food
import java.util.Locale
import kotlin.math.roundToInt

data class EstimatedIngredient(
    val foodId: String?,
    val nameAr: String,
    val grams: Double,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    /** معرّف الأونتولوجيا في حزمة المعرفة (للتتبّع من قاعدة البيانات). */
    val ontologyId: String? = null,
    /** مكوّن محتمل غير ظاهر في الصورة (زيت/ملح/سكر…) أُضيف بكمية تقديرية صغيرة. */
    val isEstimated: Boolean = false
) {
    val shareOfDish: Float get() = 0f
}

data class MealEstimate(
    val dishKey: String,
    val dishNameAr: String,
    val confidence: Float,
    val ingredients: List<EstimatedIngredient>,
    val source: String,
    val note: String = ""
) {
    val totalCalories: Double get() = ingredients.sumOf { it.calories }
    val totalProtein: Double get() = ingredients.sumOf { it.protein }
    val totalCarbs: Double get() = ingredients.sumOf { it.carbs }
    val totalFat: Double get() = ingredients.sumOf { it.fat }
    val totalGrams: Double get() = ingredients.sumOf { it.grams }
}

/**
 * عمليات عرض/تعديل الوجبات المحلية (وجبة يدوية / إضافة وحذف / إعادة تحجيم):
 * لا تحسب قيماً غذائية من نفسها بل تستخدم قيم Food المحلية أو القيم المدخلة يدوياً.
 */
object PortionEstimator {

    fun fromFood(food: Food, grams: Double): EstimatedIngredient {
        val facts = food.nutritionFor(grams)
        return EstimatedIngredient(food.id, food.nameAr, grams, facts.calories, facts.protein, facts.carbs, facts.fat)
    }

    fun fromCustom(nameAr: String, grams: Double, kcalPer100: Double, proteinPer100: Double, carbsPer100: Double, fatPer100: Double): EstimatedIngredient =
        EstimatedIngredient(null, nameAr, grams, kcalPer100 * grams / 100.0, proteinPer100 * grams / 100.0, carbsPer100 * grams / 100.0, fatPer100 * grams / 100.0)

    /** إضافة مكوّن من قاعدة الغذاء الموحّدة (9,141 عنصراً) إلى وجبة التحليل/الاستخدام اليدوي. */
    fun fromNutritionFood(food: NutritionFood, grams: Double): EstimatedIngredient {
        val facts = food.facts(grams)
        return EstimatedIngredient(
            foodId = food.id, nameAr = food.displayAr, grams = grams,
            calories = facts.kcal, protein = facts.protein, carbs = facts.carb, fat = facts.fat,
            ontologyId = food.id
        )
    }

    /** إعادة حساب المكوّن عند تعديل الوزن مع الحفاظ على كثافة السعرات الأصلية */
    fun rescale(ingredient: EstimatedIngredient, newGrams: Double): EstimatedIngredient {
        val g = newGrams.coerceIn(1.0, 2000.0)
        if (ingredient.grams <= 0.0) return ingredient.copy(grams = g)
        val r = g / ingredient.grams
        return ingredient.copy(
            grams = g,
            calories = ingredient.calories * r,
            protein = ingredient.protein * r,
            carbs = ingredient.carbs * r,
            fat = ingredient.fat * r
        )
    }

    fun addIngredient(estimate: MealEstimate, ingredient: EstimatedIngredient): MealEstimate =
        estimate.copy(ingredients = estimate.ingredients + ingredient)

    fun removeIngredient(estimate: MealEstimate, index: Int): MealEstimate =
        estimate.copy(ingredients = estimate.ingredients.filterIndexed { i, _ -> i != index })

    fun roundGrams(g: Double): Double =
        if (g < 20.0) (g * 2).roundToInt() / 2.0 else (g / 5.0).roundToInt() * 5.0

    fun displayGrams(grams: Double): String =
        if (grams % 1.0 == 0.0) "${grams.toInt()} غ" else String.format(Locale.US, "%.1f غ", grams)
}
