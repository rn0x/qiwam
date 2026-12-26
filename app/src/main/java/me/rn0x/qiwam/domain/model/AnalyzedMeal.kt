package me.rn0x.qiwam.domain.model

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import me.rn0x.qiwam.ai.FoodAnalysis
import me.rn0x.qiwam.ai.VisionStatus
import kotlin.math.roundToInt

/** مكوّن محفوظ داخل سجل الوجبة المحلّلة (الاسم والوزن والقيم الغذائية). */
data class AnalyzedMealItem(
    val foodId: String? = null,
    val nameAr: String,
    val grams: Double,
    val calories: Double,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val isEstimated: Boolean = false
)

/**
 * وجبة محلّلة محفوظة في «سجل الوجبات» مع صورتها وتاريخها وقيمها الغذائية ومكوّناتها،
 * ليرجع إليها المستخدم في أي وقت ويعيد مشاركتها أو إضافتها إلى يومياته.
 */
data class AnalyzedMeal(
    val id: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val dateKey: String,
    val mealType: MealType = MealType.SNACK,
    val dishName: String,
    val imagePath: String? = null,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val confidence: Double? = null,
    val sourceLabel: String = "",
    val items: List<AnalyzedMealItem> = emptyList(),
    val savedToDiary: Boolean = false
)

/** قواعد تحويل نتيجة التحليل إلى سجل محفوظ والعكس (منطق نقي قابل للاختبار). */
object MealHistory {
    const val MANUAL_SOURCE = "إنشاء يدوي"

    fun itemsOf(analysis: FoodAnalysis?): List<AnalyzedMealItem> =
        analysis?.estimate?.ingredients?.map { ing ->
            AnalyzedMealItem(
                foodId = ing.foodId,
                nameAr = ing.nameAr,
                grams = ing.grams,
                calories = ing.calories,
                protein = ing.protein,
                carbs = ing.carbs,
                fat = ing.fat,
                isEstimated = ing.isEstimated
            )
        }.orEmpty()

    fun sourceLabelFor(analysis: FoodAnalysis): String {
        val vision = analysis.vision
        return when (vision.source) {
            MANUAL_SOURCE -> "إنشاء يدوي"
            "وصف نصي" -> "وصف نصي"
            "تسجيل صوتي" -> "تسجيل صوتي"
            else -> "تحليل ذكي محلي • ${(vision.confidence.coerceIn(0f, 1f) * 100).roundToInt()}%"
        }
    }

    /** يبني سجل وجبة محلّلة من نتيجة تحليل ناجحة فقط؛ يرجع null للنتائج غير الصالحة أو بلا مكوّنات. */
    fun recordFromAnalysis(
        analysis: FoodAnalysis,
        imagePath: String?,
        dateKey: String,
        createdAt: Long,
        mealType: MealType
    ): AnalyzedMeal? {
        val est = analysis.estimate ?: return null
        val vision = analysis.vision
        if (vision.status == VisionStatus.NOT_FOOD || vision.status == VisionStatus.UNCERTAIN) return null
        if (est.ingredients.isEmpty()) return null
        return AnalyzedMeal(
            createdAt = createdAt,
            dateKey = dateKey,
            mealType = mealType,
            dishName = est.dishNameAr.trim().ifBlank { "وجبة مخصصة" },
            imagePath = imagePath,
            calories = est.totalCalories,
            protein = est.totalProtein,
            carbs = est.totalCarbs,
            fat = est.totalFat,
            confidence = vision.confidence.toDouble(),
            sourceLabel = sourceLabelFor(analysis),
            items = itemsOf(analysis),
            savedToDiary = false
        )
    }

    /** يحوّل الوجبة المحفوظة إلى عناصر يوميات (اليوم الحالي) بنفس تفاصيل المكوّنات. */
    fun diaryEntries(
        meal: AnalyzedMeal,
        dateKey: String,
        mealType: MealType,
        createdAt: Long = System.currentTimeMillis()
    ): List<MealEntry> = meal.items.map { item ->
        MealEntry(
            date = dateKey,
            mealType = mealType,
            foodId = item.foodId,
            name = if (item.isEstimated) "${item.nameAr} (محتمل)" else item.nameAr,
            grams = item.grams,
            calories = item.calories,
            protein = item.protein,
            carbs = item.carbs,
            fat = item.fat,
            groupName = meal.dishName,
            source = "ai",
            imagePath = meal.imagePath,
            confidence = meal.confidence,
            createdAt = createdAt
        )
    }
}

/** ترميز/فك ترميز مكوّنات الوجبة المحفوظة في السجل (JSON محلي داخل قاعدة البيانات). */
object AnalyzedMealItemsCodec {
    private val gson = Gson()
    private val type = object : TypeToken<List<AnalyzedMealItem>>() {}.type

    fun encode(items: List<AnalyzedMealItem>): String = runCatching { gson.toJson(items) }.getOrDefault("[]")

    fun decode(json: String?): List<AnalyzedMealItem> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            gson.fromJson<List<AnalyzedMealItem>>(json, type).orEmpty().filter { !it.nameAr.isNullOrBlank() }
        }.getOrDefault(emptyList())
    }
}
