package me.rn0x.qiwam.domain.nutrition

import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.MealType
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class PlannedItem(
    val foodId: String,
    val nameAr: String,
    val grams: Double,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double
)

data class PlannedMeal(
    val type: MealType,
    val title: String,
    val subtitle: String,
    val items: List<PlannedItem>,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val note: String
)

data class DayPlan(
    val dayIndex: Int,
    val meals: List<PlannedMeal>,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double
)

data class DietPlan(
    val days: List<DayPlan>,
    val targetCalories: Int,
    val targetProtein: Int,
    val notes: List<String>,
    val generatedAt: Long = System.currentTimeMillis()
) {
    val isEmpty: Boolean get() = days.isEmpty()
    val totalsNote: String get() = "خطة ${days.size} أيام • هدف $targetCalories سعرة • بروتين $targetProtein غ"
}

data class DietRequest(
    val foods: List<NutritionFood>,
    val targetCalories: Int,
    val targetProteinG: Int,
    val mealsPerDay: Int = 4,
    val favorites: Set<String> = emptySet(),
    val goal: Goal = Goal.LOSE,
    val days: Int = 7,
    val seed: Long = 42L
)

/** خانة وجبة داخل اليوم (نوعها وعنوانها ونصيبها من سعرات اليوم). */
data class MealSlot(
    val type: MealType,
    val title: String,
    val subtitle: String,
    val calorieShare: Double
)

/**
 * مولّد خطة غذائية محلي يعمل مباشرة على قاعدة الغذاء الموحّدة (nutrition_db.json v3: 9,038 عنصراً،
 * 2,476 عنصراً صالحاً للخطة) + الأطعمة المخصصة للمستخدم.
 *
 * بدلاً من اختيار كل عنصر بمعزل عن الآخر، تُبنى كل وجبة من **قوالب وجبات مترابطة**:
 *  - فطور بيض + خبز + خضار طازج، فول/فلافل/شكشوكة + خبز + خضار، شوفان/حبوب + حليب/زبادي + فاكهة،
 *    لبنة/جبن + خبز + خضار + زيتون.
 *  - غداء/عشاء: طبق أرز كامل + سلطة + زبادي/طحينة، بروتين + أرز + خضار/سلطة + زبادي/طحينة،
 *    خبز + طبق/بروتين + سلطة/خضار + جبن/زيتون، مكرونة + سلطة + جبن، شوربة + خبز + سلطة + لبنة/جبن،
 *    مشوي + خضار وسلطة (عشاء خفيف).
 *  - سناك: فاكهة + مكسرات/بذور، أو زبادي + فاكهة + مكسرات.
 * لا يُقدَّم الحليب مع الغداء/العشاء، ولا تُخلط الفاكهة مع البيض، ولا يُضاف أرز فوق طبق أرز جاهز.
 * يحترم تفضيلات المستخدم (المفضلات والهدف) ولا يعتمد على إنترنت أو نموذج لغوي.
 */
object DietPlanner {

    private val PLAN_GROUPS = setOf("protein", "dish", "carb", "vegetable", "fruit", "dairy", "fat", "snack")

    private data class SlotSpec(
        val share: Double,
        val optional: Boolean = false,
        val preferHighProtein: Boolean = false,
        /** يسمح بأكثر من عنصر في الخانة نفسها (مثل طماطم + خيار، أو نوعين من المكسرات) وتُقسَّم الحصة بينها. */
        val multi: Boolean = false,
        val accept: (NutritionFood) -> Boolean
    )

    private data class MealTemplate(
        val key: String,
        val mealTypes: Set<MealType>,
        val slots: List<SlotSpec>
    )

    // ===================== أدوات تصنيف الطعام للوجبات المترابطة =====================
    private fun NutritionFood.g() = effectivePlanGroup
    private fun NutritionFood.r() = effectiveMealRole
    private fun NutritionFood.style() = effectiveDishStyle

    private val FRESH_BREAKFAST_VEG = listOf(
        "cucumber", "tomato", "lettuce", "radish", "carrot", "watercress", "rocket", "arugula"
    )
    private val STARCHY_SALAD_WORDS = listOf(
        "rice", "pasta", "macaroni", "noodle", "quinoa", "couscous", "bulgur", "potato", "bread", "chickpea", "beans",
        "lentil", "freekeh", "vermicelli"
    )

    private fun isBread(f: NutritionFood) = f.g() == "carb" && f.r() == "bread"
    private fun isRiceCarb(f: NutritionFood) = f.g() == "carb" && f.r() == "rice"
    private fun isFruit(f: NutritionFood) = f.g() == "fruit"

    /** خضار صالح كطبق جانبي فعلي (سلطة أو مطبوخ)، وليس فلفل رومي/حار يُستخدم للتحضير فقط. */
    private fun isSideVeg(f: NutritionFood) =
        f.g() == "vegetable" && f.effectiveSideRole in setOf("salad", "cooked")

    private fun isAnyVeg(f: NutritionFood) = isSideVeg(f)
    private fun isAnyCarb(f: NutritionFood) = f.g() == "carb"

    /** طبق جانبي مناسب: خضار بسيط أو سلطة خضراء/بروتينية خفيفة (لا سلطة أرز/مكرونة/بطاطس لأنها نشويات مكررة). */
    private fun isSide(f: NutritionFood): Boolean {
        if (isSideVeg(f)) return true
        if (f.g() == "dish" && f.style() == "salad") {
            val n = f.nameEn.lowercase(Locale.ROOT)
            return STARCHY_SALAD_WORDS.none { n.contains(it) }
        }
        return false
    }

    private fun isBreakfastVeg(f: NutritionFood): Boolean {
        if (!isSideVeg(f) || f.effectiveSideRole != "salad") return false
        val n = f.nameEn.lowercase(Locale.ROOT)
        return FRESH_BREAKFAST_VEG.any { n.contains(it) }
    }

    private fun isYogurt(f: NutritionFood) = f.g() == "dairy" && f.r() == "yogurt"
    private fun isCheese(f: NutritionFood) = f.g() == "dairy" && f.r() == "cheese"
    private fun isTahini(f: NutritionFood) = f.g() == "fat" && f.r() == "tahini"

    /** جانبان مناسبـان مع طبق الأرز: زبادي/لبنة أو طحينة (لا حليب ولا كريمة ولا جبن)]. */
    private fun isRiceSideDairyOrFat(f: NutritionFood) = isYogurt(f) || isTahini(f)

    /** جانبان مناسبـان مع الخبز/الطبق: زبادي/جبن/طحينة/زيتون/أفوكادو. */
    private fun isBreadPlateSide(f: NutritionFood) =
        isYogurt(f) || isCheese(f) || isTahini(f) || (f.g() == "fat" && f.r() in setOf("olives", "avocado"))

    private fun isEggMain(f: NutritionFood): Boolean =
        (f.g() == "protein" && f.r() == "egg") ||
            (f.g() == "dish" && f.style() == "breakfast_dish" && f.r() == "egg")

    private fun isBreakfastDish(f: NutritionFood) = f.g() == "dish" && f.style() == "breakfast_dish"

    private fun isRiceDish(f: NutritionFood) = f.g() == "dish" && f.style() == "rice_dish"
    private fun isPastaDish(f: NutritionFood) = f.g() == "dish" && f.style() == "pasta_dish"
    private fun isSoupDish(f: NutritionFood) = f.g() == "dish" && f.style() == "soup"

    /** الطبق الرئيسي المناسب مع الأرز: بروتين أو طبق يخنة/مشوي/طبق مركّب (لا أرز مكرر ولا مكرونة ولا شوربة/سلطة). */
    private fun isRiceMain(f: NutritionFood): Boolean {
        if (f.g() == "protein") return f.r() in setOf("poultry", "red_meat", "fish", "seafood", "legume", "egg", "other_protein")
        if (f.g() != "dish") return false
        if (f.style() !in setOf("stew", "grill_dish", "other")) return false
        return f.r() in setOf("poultry", "red_meat", "fish", "seafood", "legume", "mixed", "vegetable")
    }

    /** الطبق الرئيسي المناسب مع الخبز: بروتين أو يخنة/مشوي/فطور/طبق مركّب (بدون أرز/مكرونة/سندوتش/شوربة/سلطة). */
    private fun isBreadMain(f: NutritionFood): Boolean {
        if (f.g() == "protein") return f.r() in setOf("poultry", "red_meat", "fish", "seafood", "egg", "legume", "other_protein")
        if (f.g() != "dish") return false
        if (f.style() !in setOf("stew", "grill_dish", "other", "breakfast_dish")) return false
        return f.r() in setOf("poultry", "red_meat", "fish", "seafood", "egg", "legume", "vegetable", "mixed")
    }

    /** البروتين الرئيسي للمشوي/الطبق الخفيف. */
    private fun isGrillMain(f: NutritionFood): Boolean {
        if (f.g() == "protein") return f.r() in setOf("poultry", "red_meat", "fish", "seafood", "egg", "legume", "other_protein")
        return f.g() == "dish" && f.style() == "grill_dish"
    }

    // ===================== قوالب الوجبات =====================
    private val breakfastTemplates = listOf(
        MealTemplate(
            "bf_eggs_bread_veg", setOf(MealType.BREAKFAST), listOf(
                SlotSpec(0.42, preferHighProtein = true) { isEggMain(it) },
                SlotSpec(0.33) { isBread(it) },
                SlotSpec(0.25, multi = true) { isBreakfastVeg(it) },
                SlotSpec(0.12, optional = true) { isBreadPlateSide(it) }
            )
        ),
        MealTemplate(
            "bf_breakfast_dish_bread_veg", setOf(MealType.BREAKFAST), listOf(
                SlotSpec(0.42, preferHighProtein = true) { isBreakfastDish(it) },
                SlotSpec(0.33) { isBread(it) },
                SlotSpec(0.25, multi = true) { isBreakfastVeg(it) },
                SlotSpec(0.12, optional = true) { isBreadPlateSide(it) }
            )
        ),
        MealTemplate(
            "bf_oats_milk_fruit", setOf(MealType.BREAKFAST), listOf(
                SlotSpec(0.36) { f -> f.g() == "carb" && f.r() in setOf("oats", "cereal") },
                SlotSpec(0.27, preferHighProtein = true) { it.g() == "dairy" && it.r() in setOf("milk", "yogurt") },
                SlotSpec(0.25) { isFruit(it) },
                SlotSpec(0.12, optional = true, multi = true) { it.g() == "fat" && it.r() in setOf("nuts", "seeds") }
            )
        ),
        MealTemplate(
            "bf_labneh_bread_veg", setOf(MealType.BREAKFAST), listOf(
                SlotSpec(0.35, preferHighProtein = true) { it.g() == "dairy" && it.r() in setOf("yogurt", "cheese") },
                SlotSpec(0.32) { isBread(it) },
                SlotSpec(0.21, multi = true) { isBreakfastVeg(it) },
                SlotSpec(0.12, optional = true) { it.g() == "fat" && it.r() in setOf("olives", "avocado") }
            )
        ),
        // قالب احتياطي: طبق متوازن بسيط
        MealTemplate(
            "bf_savory_bowl", setOf(MealType.BREAKFAST), listOf(
                SlotSpec(0.40, preferHighProtein = true) { isGrillMain(it) },
                SlotSpec(0.35) { isAnyCarb(it) },
                SlotSpec(0.25, multi = true) { isSide(it) }
            )
        )
    )

    private val lunchDinnerTemplates = listOf(
        MealTemplate(
            "rice_plate", setOf(MealType.LUNCH, MealType.DINNER), listOf(
                SlotSpec(0.42, preferHighProtein = true) { isRiceMain(it) },
                SlotSpec(0.25) { isRiceCarb(it) },
                SlotSpec(0.21, multi = true) { isSide(it) },
                SlotSpec(0.12) { isRiceSideDairyOrFat(it) }
            )
        ),
        MealTemplate(
            "complete_rice", setOf(MealType.LUNCH, MealType.DINNER), listOf(
                SlotSpec(0.58, preferHighProtein = true) { isRiceDish(it) },
                SlotSpec(0.25, multi = true) { isSide(it) },
                SlotSpec(0.17) { isRiceSideDairyOrFat(it) }
            )
        ),
        MealTemplate(
            "bread_plate", setOf(MealType.LUNCH, MealType.DINNER), listOf(
                SlotSpec(0.42, preferHighProtein = true) { isBreadMain(it) },
                SlotSpec(0.25) { isBread(it) },
                SlotSpec(0.21, multi = true) { isSide(it) },
                SlotSpec(0.12, multi = true) { isBreadPlateSide(it) }
            )
        ),
        MealTemplate(
            "pasta_plate", setOf(MealType.LUNCH, MealType.DINNER), listOf(
                SlotSpec(0.60, preferHighProtein = true) { isPastaDish(it) },
                SlotSpec(0.25, multi = true) { isSide(it) },
                SlotSpec(0.15, optional = true) { isCheese(it) }
            )
        ),
        MealTemplate(
            "soup_supper", setOf(MealType.LUNCH, MealType.DINNER), listOf(
                SlotSpec(0.42) { isSoupDish(it) },
                SlotSpec(0.24) { isBread(it) },
                SlotSpec(0.20, multi = true) { isSide(it) },
                SlotSpec(0.14, preferHighProtein = true) { isYogurt(it) || isCheese(it) }
            )
        ),
        MealTemplate(
            "grill_lowcarb", setOf(MealType.LUNCH, MealType.DINNER), listOf(
                SlotSpec(0.48, preferHighProtein = true) { isGrillMain(it) },
                SlotSpec(0.27, multi = true) { isSide(it) },
                SlotSpec(0.15, multi = true) { isAnyVeg(it) },
                SlotSpec(0.10, optional = true, multi = true) { it.g() == "fat" && it.r() in setOf("avocado", "olives", "tahini") }
            )
        )
    )

    private val snackTemplates = listOf(
        MealTemplate(
            "snack_fruit_nuts", setOf(MealType.SNACK), listOf(
                SlotSpec(0.55) { isFruit(it) },
                SlotSpec(0.45, multi = true) { it.g() == "fat" && it.r() in setOf("nuts", "seeds") }
            )
        ),
        MealTemplate(
            "snack_yogurt_fruit_nuts", setOf(MealType.SNACK), listOf(
                SlotSpec(0.50, preferHighProtein = true) { isYogurt(it) },
                SlotSpec(0.35) { isFruit(it) },
                SlotSpec(0.15, optional = true, multi = true) { it.g() == "fat" && it.r() in setOf("nuts", "seeds") }
            )
        )
    )

    private fun templatesFor(type: MealType): List<MealTemplate> = when (type) {
        MealType.BREAKFAST -> breakfastTemplates
        MealType.SNACK -> snackTemplates
        MealType.LUNCH, MealType.DINNER -> lunchDinnerTemplates
    }

    private fun feasibleTemplates(type: MealType, allowed: List<NutritionFood>): List<MealTemplate> {
        val templates = templatesFor(type)
        val feasible = templates.filter { t ->
            t.slots.filter { !it.optional }.all { spec -> allowed.any { spec.accept(it) } }
        }
        // القالب الاحتياطي للفطور يُستخدم فقط إذا لم يتوفر أي قالب فطور حقيقي (بيض/فول/شوفان/لبنة)
        if (type == MealType.BREAKFAST) {
            val regular = feasible.filter { it.key != "bf_savory_bowl" }
            if (regular.isNotEmpty()) return regular
        }
        return feasible
    }

    // ===================== القيود والسماح =====================
    /** الأطعمة الصالحة للخطة من القاعدة الموحّدة (دون أي استبعاد حسب السعر أو الوسوم الصحية). */
    fun allowedFoods(request: DietRequest): List<NutritionFood> =
        request.foods.filter { food ->
            food.planEligible &&
                food.kcal100 >= 0.0 &&
                food.servingG >= 10.0 &&
                food.effectivePlanGroup in PLAN_GROUPS &&
                food.mealTypes.isNotEmpty()
        }

    fun mealSlots(mealsPerDay: Int): List<MealSlot> {
        val count = mealsPerDay.coerceIn(3, 5)
        return when (count) {
            3 -> listOf(
                MealSlot(MealType.BREAKFAST, "الفطور", "ابدأ يومك بطاقة متوازنة", 0.30),
                MealSlot(MealType.LUNCH, "الغداء", "وجبتك الرئيسية الأغنى", 0.40),
                MealSlot(MealType.DINNER, "العشاء", "خفيف ومشبع", 0.30)
            )
            4 -> listOf(
                MealSlot(MealType.BREAKFAST, "الفطور", "ابدأ يومك بطاقة متوازنة", 0.25),
                MealSlot(MealType.LUNCH, "الغداء", "وجبتك الرئيسية الأغنى", 0.35),
                MealSlot(MealType.DINNER, "العشاء", "خفيف ومشبع", 0.25),
                MealSlot(MealType.SNACK, "وجبة خفيفة", "وجبة خفيفة بين الوجبات", 0.15)
            )
            else -> listOf(
                MealSlot(MealType.BREAKFAST, "الفطور", "ابدأ يومك بطاقة متوازنة", 0.22),
                MealSlot(MealType.LUNCH, "الغداء", "وجبتك الرئيسية الأغنى", 0.31),
                MealSlot(MealType.DINNER, "العشاء", "خفيف ومشبع", 0.22),
                MealSlot(MealType.SNACK, "وجبة خفيفة ١", "سناك صباحي", 0.125),
                MealSlot(MealType.SNACK, "وجبة خفيفة ٢", "سناك مسائي", 0.125)
            )
        }
    }

    /** أنواع الوجبات المطلوبة لعدد الوجبات اليومي مع نصيب كل نوع من سعرات اليوم (للطلب من Gemma). */
    fun mealTypesFor(mealsPerDay: Int): Map<MealType, Double> {
        val out = LinkedHashMap<MealType, Double>()
        for (slot in mealSlots(mealsPerDay)) out[slot.type] = (out[slot.type] ?: 0.0) + slot.calorieShare
        return out
    }

    // ===================== التوليد =====================
    private fun emptyPlan(request: DietRequest, notes: List<String>): DietPlan = DietPlan(
        days = emptyList(),
        targetCalories = request.targetCalories,
        targetProtein = request.targetProteinG,
        notes = notes + "الخيارات المتاحة قليلة جداً بعد تطبيق القيود."
    )

    /**
     * معايرة اليوم: إن ابتعد مجموع السعرات عن الهدف بأكثر من 10% نعيد ضبط حصص وجبات اليوم بنسبة واحدة،
     * ثم نكمل النقص البسيط بمكسرات/بذور ضمن القيود (بدون تضخيم الحصص).
     */
    private fun calibrateDayMeals(
        rawMeals: List<PlannedMeal>,
        foodById: Map<String, NutritionFood>,
        request: DietRequest,
        allowed: List<NutritionFood>,
        usage: MutableMap<String, Int>,
        dayIndex: Int
    ): List<PlannedMeal> {
        val rawTotal = rawMeals.sumOf { it.calories }
        val ratio = if (rawTotal > 1.0 && request.targetCalories > 0) request.targetCalories / rawTotal else 1.0
        val meals = if (abs(ratio - 1.0) > 0.10) {
            val r = ratio.coerceIn(0.70, 1.35)
            rawMeals.map { meal ->
                val items = meal.items.map { item ->
                    val food = foodById[item.foodId]
                    val newGrams = if (food != null) {
                        roundGrams((item.grams * r).coerceIn(minGrams(food), maxGrams(food)))
                    } else {
                        roundGrams((item.grams * r).coerceIn(maxOf(5.0, item.grams * 0.6), minOf(1500.0, item.grams * 1.5)))
                    }
                    val f = if (item.grams > 0.0) newGrams / item.grams else 1.0
                    item.copy(
                        grams = newGrams, calories = item.calories * f, protein = item.protein * f,
                        carbs = item.carbs * f, fat = item.fat * f
                    )
                }
                meal.copy(
                    items = items, calories = items.sumOf { it.calories }, protein = items.sumOf { it.protein },
                    carbs = items.sumOf { it.carbs }, fat = items.sumOf { it.fat }
                )
            }
        } else rawMeals
        return topUpDayIfNeeded(request, allowed, meals.toMutableList(), usage, dayIndex)
    }

    private fun dayPlan(dayIndex: Int, calibrated: List<PlannedMeal>): DayPlan = DayPlan(
        dayIndex = dayIndex,
        meals = calibrated,
        calories = calibrated.sumOf { it.calories },
        protein = calibrated.sumOf { it.protein },
        carbs = calibrated.sumOf { it.carbs },
        fat = calibrated.sumOf { it.fat }
    )

    fun generate(request: DietRequest): DietPlan {
        val allowed = allowedFoods(request)
        val notes = mutableListOf<String>()
        if (allowed.size < 6) return emptyPlan(request, notes)
        val slots = mealSlots(request.mealsPerDay)
        val usage = mutableMapOf<String, Int>()
        val foodById = request.foods.associateBy { it.id }
        val days = (0 until request.days.coerceIn(1, 14)).map { dayIndex ->
            val rawMeals = slots.mapIndexed { slotIndex, slot ->
                generateMeal(request, allowed, slot, slotIndex, dayIndex, usage)
            }
            val calibrated = calibrateDayMeals(rawMeals, foodById, request, allowed, usage, dayIndex)
            dayPlan(dayIndex, calibrated)
        }
        val avg = days.map { it.calories }.average().roundToInt()
        notes += "متوسط السعرات اليومي ${avg} سعرة (الهدف ${request.targetCalories})."
        notes += "الخطة مبنية على قاعدة الغذاء الموحّدة (${request.foods.size} عنصراً) وتُراعي هدفك وتفضيلاتك."
        notes += "هذه الخطة إرشادية وليست بديلاً عن استشارة طبيب أو أخصائي تغذية."
        return DietPlan(days, request.targetCalories, request.targetProteinG, notes)
    }

    // ===================== التوليد الهجين (اقتراحات Gemma + تحقق حتمي) =====================

    private data class IdeaAssignment(val template: MealTemplate, val slotOfFood: List<Int>)

    /**
     * يبحث عن أفضل قالب وجبة يمكن أن تستوعب كل المكوّنات المقترحة: كل مكوّن يُسند إلى خانة تقبله،
     * والخانات العادية تتسع لعنصر واحد بينما خانات الخضار/الدهون/المكسرات (multi) تتسع لأكثر من عنصر
     * (مثل طماطم + خيار معاً). الخانات الناقصة غير الاختيارية تُكمَل تلقائياً لاحقاً من المسموح.
     */
    private fun bestIdeaAssignment(
        type: MealType,
        foods: List<NutritionFood>,
        templates: List<MealTemplate>
    ): IdeaAssignment? {
        val unique = foods.distinctBy { it.id }.take(6)
        if (unique.isEmpty()) return null
        var best: IdeaAssignment? = null
        var bestScore = Double.NEGATIVE_INFINITY
        for (t in templates) {
            val slots = t.slots
            val counts = IntArray(slots.size)
            val assignment = IntArray(unique.size) { -1 }
            var localBest: IntArray? = null
            var localMissing = Int.MAX_VALUE
            fun bt(i: Int) {
                if (i == unique.size) {
                    val missing = slots.indices.count { counts[it] == 0 && !slots[it].optional }
                    if (missing < localMissing) {
                        localMissing = missing
                        localBest = assignment.copyOf()
                    }
                    return
                }
                val f = unique[i]
                for (s in slots.indices) {
                    if (!slots[s].accept(f)) continue
                    if (counts[s] > 0 && !slots[s].multi) continue
                    counts[s]++
                    assignment[i] = s
                    bt(i + 1)
                    counts[s]--
                    assignment[i] = -1
                }
            }
            bt(0)
            val chosen = localBest ?: continue
            var score = unique.size * 2.5 - localMissing * 1.2
            when (type) {
                MealType.LUNCH -> {
                    if (t.key in setOf("rice_plate", "complete_rice", "bread_plate", "pasta_plate")) score += 0.6
                    if (t.key == "soup_supper") score -= 0.4
                }
                MealType.DINNER -> {
                    if (t.key in setOf("soup_supper", "grill_lowcarb", "bread_plate")) score += 1.2
                    if (t.key in setOf("complete_rice", "rice_plate", "pasta_plate")) score -= 0.6
                }
                MealType.BREAKFAST -> if (t.key == "bf_savory_bowl") score -= 6.0
                MealType.SNACK -> Unit
            }
            if (score > bestScore) {
                bestScore = score
                best = IdeaAssignment(t, chosen.toList())
            }
        }
        return best
    }

    /** هل يمكن بناء وجبة مترابطة كاملة من هذه المكوّنات ضمن قيود المستخدم؟ (تحقق حتمي بلا أرقام من النموذج). */
    fun validateIdea(request: DietRequest, type: MealType, foods: List<NutritionFood>): Boolean =
        validateIdea(request, allowedFoods(request), type, foods)

    fun validateIdea(request: DietRequest, allowed: List<NutritionFood>, type: MealType, foods: List<NutritionFood>): Boolean {
        if (foods.isEmpty()) return false
        val allowedById = allowed.associateBy { it.id }
        if (foods.any { it.id !in allowedById }) return false
        val feasible = feasibleTemplates(type, allowed)
        if (feasible.isEmpty()) return false
        val assignment = bestIdeaAssignment(type, foods, feasible) ?: return false
        val counts = IntArray(assignment.template.slots.size)
        assignment.slotOfFood.forEach { counts[it]++ }
        val assignedIds = foods.distinctBy { it.id }.mapTo(HashSet()) { it.id }
        for ((i, spec) in assignment.template.slots.withIndex()) {
            if (counts[i] == 0 && !spec.optional) {
                if (allowed.none { spec.accept(it) && it.id !in assignedIds }) return false
            }
        }
        return true
    }

    /**
     * يبني وجبة من مكوّنات مقترحة بعد التحقق: يوزّعها على قالب مترابط، يكمل الخانات الناقصة حتمياً،
     * ثم يحسب الحصص والسعرات من قاعدة الغذاء فقط. يعيد null إن لم يتوافق الاقتراح مع أي قالب.
     */
    private fun buildMealFromIdea(
        request: DietRequest,
        allowed: List<NutritionFood>,
        slot: MealSlot,
        type: MealType,
        foods: List<NutritionFood>,
        mealTarget: Double,
        usage: MutableMap<String, Int>,
        rng: Random
    ): PlannedMeal? {
        val feasible = feasibleTemplates(type, allowed)
        if (feasible.isEmpty()) return null
        val assignment = bestIdeaAssignment(type, foods, feasible) ?: return null
        val template = assignment.template
        val unique = foods.distinctBy { it.id }.take(6)
        val bySlot = Array(template.slots.size) { ArrayList<NutritionFood>(2) }
        unique.forEachIndexed { i, f -> bySlot[assignment.slotOfFood[i]] += f }
        val pickedIds = unique.mapTo(HashSet()) { it.id }
        val chosen = mutableListOf<Pair<NutritionFood, Double>>()
        for ((i, spec) in template.slots.withIndex()) {
            val given = bySlot[i]
            if (given.isNotEmpty()) {
                // إن شارك أكثر من مكوّن الخانة نفسها (طماطم + خيار) تُقسَّم حصة الخانة بينهما
                val share = spec.share / given.size
                for (f in given) chosen += f to portionGrams(f, mealTarget * share)
                continue
            }
            val candidates = allowed.filter { spec.accept(it) && it.id !in pickedIds }
            if (candidates.isEmpty()) {
                if (spec.optional) continue
                return null
            }
            val pick = candidates.maxByOrNull { scoreFood(it, request, usage, spec.preferHighProtein, rng) } ?: return null
            pickedIds += pick.id
            chosen += pick to portionGrams(pick, mealTarget * spec.share)
        }
        if (chosen.isEmpty()) return null
        for ((f, _) in chosen) {
            usage["id:${f.id}"] = (usage["id:${f.id}"] ?: 0) + 1
            usage["name:${f.displayAr}"] = (usage["name:${f.displayAr}"] ?: 0) + 1
        }
        usage["tpl:${type.name}:${template.key}"] = (usage["tpl:${type.name}:${template.key}"] ?: 0) + 1
        return buildMeal(slot, chosen, request, mealTarget)
    }

    /**
     * خطة هجينة: تُجرَّب أفكار الوجبات المقترحة (المطابقة والمدققة سلفاً) لكل وجبة بالأولوية،
     * وإن لم تتوفر/تصلح يُستخدم المولّد الحتمي للقالب. ثم تُعاير سعرات اليوم وتُكمل الفجوات بنفس قواعد الخطة.
     */
    fun generateHybrid(
        request: DietRequest,
        resolution: HybridResolution,
        llmLabel: String = "Gemma 4 E2B",
        extraNotes: List<String> = emptyList()
    ): DietPlan {
        val allowed = allowedFoods(request)
        val notes = mutableListOf<String>()
        if (allowed.size < 6) return emptyPlan(request, notes)
        val slots = mealSlots(request.mealsPerDay)
        val usage = mutableMapOf<String, Int>()
        val ideaUse = mutableMapOf<String, Int>()
        val foodById = request.foods.associateBy { it.id }
        var ideasUsed = 0
        val days = (0 until request.days.coerceIn(1, 14)).map { dayIndex ->
            val rawMeals = slots.mapIndexed { slotIndex, slot ->
                val mealTarget = request.targetCalories * slot.calorieShare
                val pool = resolution.byType[slot.type].orEmpty()
                var picked: PlannedMeal? = null
                if (pool.isNotEmpty()) {
                    val ordered = pool.withIndex().sortedWith(
                        compareBy<IndexedValue<ResolvedMealIdea>> { ideaUse[it.value.key] ?: 0 }
                            .thenBy { Math.floorMod(it.index - dayIndex - slotIndex, pool.size) }
                    )
                    for (iv in ordered) {
                        val rng = Random(
                            request.seed + dayIndex * 7919L + slotIndex * 104729L + request.targetCalories + iv.index * 31L
                        )
                        val built = buildMealFromIdea(
                            request, allowed, slot, slot.type, iv.value.foods, mealTarget, usage, rng
                        )
                        if (built != null) {
                            picked = built
                            ideaUse[iv.value.key] = (ideaUse[iv.value.key] ?: 0) + 1
                            ideasUsed++
                            break
                        }
                    }
                }
                picked ?: generateMeal(request, allowed, slot, slotIndex, dayIndex, usage)
            }
            val calibrated = calibrateDayMeals(rawMeals, foodById, request, allowed, usage, dayIndex)
            dayPlan(dayIndex, calibrated)
        }
        val avg = days.map { it.calories }.average().roundToInt()
        notes += "متوسط السعرات اليومي ${avg} سعرة (الهدف ${request.targetCalories})."
        val totalMealSlots = slots.size * days.size
        notes += if (ideasUsed >= totalMealSlots) {
            "خطة هجينة بالذكاء المحلي ($llmLabel): ${resolution.acceptedIdeas} فكرة وجبة مقبولة من ${resolution.totalIdeas} " +
                "بعد التحقق من قاعدة الغذاء؛ بُنيت كل الوجبات ($totalMealSlots) من الاقتراحات المقبولة."
        } else {
            "خطة هجينة بالذكاء المحلي ($llmLabel): ${resolution.acceptedIdeas} فكرة وجبة مقبولة من ${resolution.totalIdeas} " +
                "بعد التحقق من قاعدة الغذاء؛ استُخدمت $ideasUsed وجبة من أصل $totalMealSlots واستُكمل الباقي بالمولّد الحتمي."
        }
        if (resolution.unmatchedComponents.isNotEmpty()) {
            notes += "مكوّنات لم تُطابق في القاعدة وتُجاهلت: " +
                resolution.unmatchedComponents.distinct().take(6).joinToString("، ")
        }
        notes += "كل السعرات والماكروز محسوبة حتمياً من قاعدة الغذاء (${request.foods.size} عنصراً)."
        notes += extraNotes
        notes += "هذه الخطة إرشادية وليست بديلاً عن استشارة طبيب أو أخصائي تغذية."
        return DietPlan(days, request.targetCalories, request.targetProteinG, notes)
    }

    private fun chooseTemplate(
        feasible: List<MealTemplate>,
        request: DietRequest,
        allowed: List<NutritionFood>,
        slot: MealSlot,
        dayIndex: Int,
        slotIndex: Int,
        usage: Map<String, Int>,
        rng: Random
    ): MealTemplate {
        val favoriteIds = request.favorites
        return feasible.maxByOrNull { t ->
            var score = rng.nextDouble() * 2.0
            score -= (usage["tpl:${slot.type.name}:${t.key}"] ?: 0) * 3.0
            when (slot.type) {
                MealType.LUNCH -> {
                    if (t.key in setOf("rice_plate", "complete_rice", "bread_plate", "pasta_plate")) score += 1.2
                    if (t.key == "soup_supper") score -= 0.6
                }
                MealType.DINNER -> {
                    if (t.key in setOf("soup_supper", "grill_lowcarb", "bread_plate")) score += 1.8
                    if (t.key in setOf("complete_rice", "rice_plate", "pasta_plate")) score -= 0.8
                }
                else -> Unit
            }
            // إن كان أحد المفضلات يناسب قالباً معيناً نفضّله حتى يظهر في الخطة
            if (favoriteIds.isNotEmpty() && t.slots.any { spec ->
                    allowed.any { it.id in favoriteIds && spec.accept(it) }
                }
            ) score += 1.6
            score
        } ?: feasible.first()
    }

    private fun generateMeal(
        request: DietRequest,
        allowed: List<NutritionFood>,
        slot: MealSlot,
        slotIndex: Int,
        dayIndex: Int,
        usage: MutableMap<String, Int>
    ): PlannedMeal {
        val rng = Random(request.seed + dayIndex * 7919L + slotIndex * 104729L + request.targetCalories)
        val mealTarget = request.targetCalories * slot.calorieShare
        val feasible = feasibleTemplates(slot.type, allowed)
        if (feasible.isEmpty()) {
            return generateFallbackMeal(request, allowed, slot, mealTarget, usage, rng)
        }
        val template = chooseTemplate(feasible, request, allowed, slot, dayIndex, slotIndex, usage, rng)
        usage["tpl:${slot.type.name}:${template.key}"] = (usage["tpl:${slot.type.name}:${template.key}"] ?: 0) + 1
        val chosen = mutableListOf<Pair<NutritionFood, Double>>()
        val chosenIds = mutableSetOf<String>()
        for (spec in template.slots) {
            val candidates = allowed.filter { spec.accept(it) && it.id !in chosenIds }
            if (candidates.isEmpty()) {
                if (spec.optional) continue
                // قالب شبه مكتمل: نتجاوز العنصر الناقص بدل إفساد الترابط بطعام غير مناسب
                continue
            }
            val pick = candidates.maxByOrNull { scoreFood(it, request, usage, spec.preferHighProtein, rng) } ?: continue
            val grams = portionGrams(pick, mealTarget * spec.share)
            chosen += pick to grams
            chosenIds += pick.id
            usage["id:${pick.id}"] = (usage["id:${pick.id}"] ?: 0) + 1
            usage["name:${pick.displayAr}"] = (usage["name:${pick.displayAr}"] ?: 0) + 1
        }
        if (chosen.isEmpty()) {
            return generateFallbackMeal(request, allowed, slot, mealTarget, usage, rng)
        }
        return buildMeal(slot, chosen, request, mealTarget)
    }

    /** قالب احتياطي عام (للقيود القصوى فقط): بروتين/طبق + نشويات + خضار/فاكهة/ألبان. */
    private fun generateFallbackMeal(
        request: DietRequest,
        allowed: List<NutritionFood>,
        slot: MealSlot,
        mealTarget: Double,
        usage: MutableMap<String, Int>,
        rng: Random
    ): PlannedMeal {
        val order = when (slot.type) {
            MealType.BREAKFAST -> listOf("protein", "dish", "carb", "dairy", "fruit", "vegetable", "fat", "snack")
            MealType.SNACK -> listOf("fruit", "dairy", "fat", "snack", "vegetable", "carb", "protein", "dish")
            else -> listOf("protein", "dish", "carb", "vegetable", "dairy", "fat", "fruit", "snack")
        }
        val shares = listOf(0.40, 0.35, 0.25)
        val chosen = mutableListOf<Pair<NutritionFood, Double>>()
        val chosenIds = mutableSetOf<String>()
        for ((idx, group) in order.take(3).withIndex()) {
            val candidates = allowed.filter { it.effectivePlanGroup == group && it.id !in chosenIds }
                .ifEmpty { allowed.filter { it.id !in chosenIds } }
            if (candidates.isEmpty()) continue
            val pick = candidates.maxByOrNull { scoreFood(it, request, usage, idx == 0, rng) } ?: continue
            val grams = portionGrams(pick, mealTarget * shares[idx])
            chosen += pick to grams
            chosenIds += pick.id
            usage["id:${pick.id}"] = (usage["id:${pick.id}"] ?: 0) + 1
            usage["name:${pick.displayAr}"] = (usage["name:${pick.displayAr}"] ?: 0) + 1
        }
        if (chosen.isEmpty()) {
            val pick = allowed[(usage["fallback:${slot.type.name}"] ?: 0) % allowed.size]
            usage["fallback:${slot.type.name}"] = (usage["fallback:${slot.type.name}"] ?: 0) + 1
            chosen += pick to portionGrams(pick, mealTarget)
        }
        return buildMeal(slot, chosen, request, mealTarget)
    }

    private fun buildMeal(
        slot: MealSlot,
        chosen: MutableList<Pair<NutritionFood, Double>>,
        request: DietRequest,
        mealTarget: Double
    ): PlannedMeal {
        // اضبط الحصة الكلية لتقترب من هدف الوجبة ضمن حدود معقولة
        val rawKcal = chosen.sumOf { (f, g) -> f.kcal100 * g / 100.0 }
        if (rawKcal > 1.0) {
            val ratio = (mealTarget / rawKcal).coerceIn(0.82, 1.18)
            if (abs(ratio - 1.0) > 0.03) {
                for (i in chosen.indices) {
                    val (food, grams) = chosen[i]
                    chosen[i] = food to roundGrams((grams * ratio).coerceIn(minGrams(food), maxGrams(food)))
                }
            }
        }
        val items = chosen.map { (food, grams) ->
            val scale = grams / 100.0
            PlannedItem(
                foodId = food.id,
                nameAr = food.displayAr,
                grams = grams,
                calories = food.kcal100 * scale,
                protein = food.protein100 * scale,
                carbs = food.carb100 * scale,
                fat = food.fat100 * scale
            )
        }
        val totalKcal = items.sumOf { it.calories }
        val totalProtein = items.sumOf { it.protein }
        val totalCarbs = items.sumOf { it.carbs }
        val totalFat = items.sumOf { it.fat }
        val note = buildNote(request, chosen.map { it.first }, totalProtein, totalKcal, slot.type)
        return PlannedMeal(
            type = slot.type,
            title = slot.title,
            subtitle = slot.subtitle,
            items = items,
            calories = totalKcal,
            protein = totalProtein,
            carbs = totalCarbs,
            fat = totalFat,
            note = note
        )
    }

    /**
     * إن ظل مجموع اليوم أقل من الهدف بعد سقوف الحصص الواقعية (مثلاً اختيار طبق خفيف + خضار كثير)،
     * نضيف عنصراً مغذّياً مكمّلاً (مكسرات/بذور) ضمن نفس قيود الخطة بدل تضخيم الكميات.
     */
    private fun topUpDayIfNeeded(
        request: DietRequest,
        allowed: List<NutritionFood>,
        meals: MutableList<PlannedMeal>,
        usage: MutableMap<String, Int>,
        dayIndex: Int
    ): List<PlannedMeal> {
        val target = request.targetCalories.toDouble()
        if (target <= 0.0 || meals.isEmpty()) return meals
        val usedIds = meals.flatMap { it.items }.map { it.foodId }.toMutableSet()
        val rng = Random(request.seed + dayIndex * 3571L + 17)
        var total = meals.sumOf { it.calories }
        repeat(2) {
            if (total >= target * 0.95) return meals
            val remaining = target - total
            val candidates = allowed.filter {
                it.id !in usedIds && it.effectivePlanGroup == "fat" &&
                    it.effectiveMealRole in setOf("nuts", "seeds") && it.kcal100 >= 100.0
            }
            val pick = candidates.maxByOrNull {
                scoreFood(it, request, usage, false, rng) + (it.kcal100 / 100.0).coerceAtMost(4.0) * 0.25
            } ?: return meals
            val grams = portionGrams(pick, remaining)
            if (grams < 5.0) return meals
            val scale = grams / 100.0
            val extra = PlannedItem(
                foodId = pick.id, nameAr = pick.displayAr, grams = grams, calories = pick.kcal100 * scale,
                protein = pick.protein100 * scale, carbs = pick.carb100 * scale, fat = pick.fat100 * scale
            )
            val lastIndex = meals.lastIndex
            val last = meals[lastIndex]
            val items = last.items + extra
            meals[lastIndex] = last.copy(
                items = items, calories = items.sumOf { it.calories }, protein = items.sumOf { it.protein },
                carbs = items.sumOf { it.carbs }, fat = items.sumOf { it.fat }
            )
            usedIds += pick.id
            usage["id:${pick.id}"] = (usage["id:${pick.id}"] ?: 0) + 1
            usage["name:${pick.displayAr}"] = (usage["name:${pick.displayAr}"] ?: 0) + 1
            total = meals.sumOf { it.calories }
        }
        return meals
    }

    private fun scoreFood(
        food: NutritionFood,
        request: DietRequest,
        usage: Map<String, Int>,
        preferHighProtein: Boolean,
        rng: Random
    ): Double {
        var score = rng.nextDouble() * 0.9
        val timesUsed = usage["id:${food.id}"] ?: 0
        val timesName = usage["name:${food.displayAr}"] ?: 0
        score += 2.3 / (1.0 + timesUsed)
        score += 0.8 / (1.0 + timesName)
        if (food.id in request.favorites) score += 3.5
        // تفضيل واضح للعناصر المنسّقة والأطباق المحلية ثم الأساسيات المألوفة
        score += food.priority * 2.2
        if (preferHighProtein) {
            val proteinShare = food.protein100 * 4.0 / maxOf(food.kcal100, 1.0)
            score += (proteinShare * 4.0).coerceIn(0.0, 2.2)
        }
        val density = food.kcal100 / 100.0
        when (request.goal) {
            Goal.LOSE -> score += (1.15 - density).coerceIn(-0.4, 0.6)
            Goal.GAIN -> score += (density - 0.6).coerceIn(-0.4, 0.8)
            else -> Unit
        }
        return score
    }

    /** حد أدنى معقول للحصة (35% من الحصة المعتادة مع سقف الحصة القصوى). */
    private fun minGrams(food: NutritionFood): Double = minOf(maxOf(5.0, food.servingG * 0.35), maxGrams(food))

    /** سقف الحصة لكل مجموعة حتى لا تنتج الخطة كميات غير واقعية (مثل 1 كغ خضار أو 6 بيضات). */
    private fun maxGrams(food: NutritionFood): Double {
        val cap = when (food.effectivePlanGroup) {
            "protein" -> if (food.nameEn.contains("egg", ignoreCase = true)) 180.0 else 250.0
            "dish" -> if (food.style() == "salad") 300.0 else 450.0
            "carb" -> 300.0
            "vegetable" -> if (food.effectiveSideRole == "salad") 200.0 else 250.0
            "fruit" -> 250.0
            "dairy" -> when {
                food.effectiveMealRole == "cheese" -> 60.0
                food.effectiveMealRole == "cream" || food.fat100 >= 25.0 -> 60.0
                food.kcal100 < 100.0 -> 300.0
                else -> 250.0
            }
            "fat" -> if (food.fat100 >= 45.0) 45.0 else 120.0
            "snack" -> 60.0
            else -> 300.0
        }
        return maxOf(5.0, cap)
    }

    private fun portionGrams(food: NutritionFood, desiredKcal: Double): Double {
        if (food.kcal100 <= 0.0) return minOf(maxGrams(food), maxOf(5.0, food.servingG))
        val kcalPerGram = food.kcal100 / 100.0
        val raw = desiredKcal / kcalPerGram
        val maxFactor = if (food.kcal100 < 30.0) 4.0 else 2.8
        val lo = minGrams(food)
        val hi = maxOf(lo, minOf(maxGrams(food), food.servingG * maxFactor))
        return roundGrams(raw.coerceIn(lo, hi))
    }

    private fun roundGrams(g: Double): Double = if (g < 20) (g * 2).roundToInt() / 2.0 else (g / 5.0).roundToInt() * 5.0

    private fun buildNote(
        request: DietRequest,
        foods: List<NutritionFood>,
        mealProtein: Double,
        kcal: Double,
        type: MealType
    ): String {
        val tags = mutableListOf<String>()
        val proteinKcal = mealProtein * 4.0
        if (kcal > 0 && proteinKcal / kcal >= 0.22) tags += "غني بالبروتين"
        if (foods.any { it.id in request.favorites }) tags += "من مفضلاتك"
        if (tags.isEmpty()) tags += when (type) {
            MealType.BREAKFAST -> "بداية متوازنة"
            MealType.LUNCH -> "متوازن ومشبع"
            MealType.DINNER -> "خفيف ومريح"
            MealType.SNACK -> "طاقة سريعة"
        }
        return tags.distinct().take(2).joinToString(" • ")
    }
}
