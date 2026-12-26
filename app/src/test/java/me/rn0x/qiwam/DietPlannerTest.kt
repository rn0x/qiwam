package me.rn0x.qiwam

import me.rn0x.qiwam.domain.ai.IngredientLibrary
import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.model.Food
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.nutrition.DietPlanner
import me.rn0x.qiwam.domain.nutrition.DietRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DietPlannerTest {

    private fun request(
        target: Int = 2000, meals: Int = 4,
        favorites: Set<String> = emptySet(), seed: Long = 42L, foods: List<NutritionFood> = TestData.nutritionFoods
    ) = DietRequest(
        foods = foods, targetCalories = target, targetProteinG = 140, mealsPerDay = meals,
        favorites = favorites, goal = Goal.LOSE, days = 7, seed = seed
    )

    private fun assertPlanRespects(foodsById: Map<String, NutritionFood>, request: DietRequest) {
        val plan = DietPlanner.generate(request)
        assertFalse("يجب ألا تكون الخطة فارغة", plan.isEmpty)
        assertEquals(7, plan.days.size)
        plan.days.forEachIndexed { index, day ->
            assertEquals("اليوم ${index + 1}", request.mealsPerDay, day.meals.size)
            assertTrue(
                "سعرات اليوم ${index + 1} بعيدة جداً عن الهدف: ${day.calories}",
                abs(day.calories - request.targetCalories) <= request.targetCalories * 0.18
            )
            assertTrue("بروتين اليوم ${index + 1} منخفض: ${day.protein}", day.protein > 40)
            day.meals.forEach { meal ->
                assertTrue("وجبة فارغة في اليوم ${index + 1}", meal.items.isNotEmpty())
                assertTrue("وجبة بلا نوع صحيح: ${meal.title}", meal.type in MealType.entries)
                meal.items.forEach { item ->
                    val food = foodsById[item.foodId] ?: error("طعام غير موجود في nutrition_db: ${item.foodId}")
                    assertTrue("طعام غير صالح للخطة: ${food.nameEn}", food.planEligible)
                    assertTrue("وزن غير منطقي: ${item.grams}", item.grams >= 5.0 && item.grams <= 1500.0)
                    val expectedKcal = food.kcal100 * item.grams / 100.0
                    assertTrue(
                        "سعرات العنصر لا تطابق القاعدة: ${food.nameEn} ${item.calories} vs $expectedKcal",
                        abs(item.calories - expectedKcal) <= 0.05
                    )
                    assertTrue("نوع وجبة فارغ للعنصر: ${food.nameEn}", food.mealTypes.isNotEmpty())
                }
            }
        }
    }

    @Test fun `default plan has 7 days four meals and valid macros`() {
        val req = request()
        assertPlanRespects(TestData.nutritionDb.byId, req)
        val plan = DietPlanner.generate(req)
        plan.days.forEach { day ->
            val kcal = day.protein * 4 + day.carbs * 4 + day.fat * 9
            // قيم السعرات في قاعدة الغذاء تشمل تقريب الألياف والكحوليات السكرية؛ نسمح بفارق 12%
            assertTrue(
                "فارق كبير بين الماكروز والسعرات: $kcal vs ${day.calories}",
                abs(kcal - day.calories) <= maxOf(80.0, day.calories * 0.12)
            )
            val types = day.meals.map { it.type }.toSet()
            assertEquals(setOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK), types)
        }
    }

    @Test fun `three and five meal plans produce matching meal counts`() {
        assertPlanRespects(TestData.nutritionDb.byId, request(meals = 3))
        assertPlanRespects(TestData.nutritionDb.byId, request(meals = 5))
        val five = DietPlanner.generate(request(meals = 5))
        assertEquals(2, five.days.first().meals.count { it.type == MealType.SNACK })
    }

    @Test fun `all plan eligible foods are allowed without budget or health filters`() {
        val req = request()
        val allowed = DietPlanner.allowedFoods(req)
        assertTrue("يجب إتاحة كل أطعمة الخطة الصالحة: ${allowed.size}", allowed.size >= 2400)
        assertTrue(
            "كل المرشحين يجب أن يكونوا صالحين للخطة فقط",
            allowed.all { it.planEligible && it.servingG >= 10.0 && it.kcal100 >= 0.0 && it.mealTypes.isNotEmpty() }
        )
        // كل مستويات الأسعار متاحة (لم تعد هناك تصفية بميزانية)
        assertEquals(setOf(1, 2, 3), allowed.map { it.priceTier }.toSet())
        // ولا استبعاد حسب الوسوم الصحية (لم تعد هناك حالات صحية)
        assertTrue(
            "يجب ألا يُستبعد طعام بسبب وسوم صحية",
            allowed.any { it.healthTags.isEmpty() } && allowed.any { it.allergens.isNotEmpty() }
        )
    }

    @Test fun `favorite foods are prioritized in plan`() {
        val favorites = setOf("curated_core_chicken", "curated_core_rice")
        val plan = DietPlanner.generate(request(favorites = favorites, seed = 7))
        val chosen = plan.days.flatMap { it.meals }.flatMap { it.items }.map { it.foodId }.toSet()
        assertTrue("يجب أن يظهر أحد المفضلين على الأقل", favorites.any { it in chosen })
    }

    @Test fun `different seeds produce varied plans`() {
        val a = DietPlanner.generate(request(seed = 1)).days.first().meals.flatMap { m -> m.items.map { it.foodId } }
        val b = DietPlanner.generate(request(seed = 999)).days.first().meals.flatMap { m -> m.items.map { it.foodId } }
        assertTrue(a != b)
    }

    @Test fun `large unified database produces broad variety across seven days`() {
        val plan = DietPlanner.generate(request(seed = 123))
        val ids = plan.days.flatMap { it.meals }.flatMap { it.items }.map { it.foodId }
        assertTrue("عدد العناصر في الخطة كبير: ${ids.size}", ids.size >= 60)
        val unique = ids.toSet()
        assertTrue("تنوع الأطعمة عبر الأسبوع يجب أن يكون واسعاً: ${unique.size}", unique.size >= 25)
        val groups = unique.mapNotNull { TestData.nutritionDb.byId[it]?.effectivePlanGroup }.toSet()
        assertTrue("يجب أن تشمل الخطة مجموعات متنوعة: $groups", groups.size >= 6)
        assertTrue("يجب أن تختلف وجبات يومين متتاليين", plan.days[0].meals != plan.days[1].meals)
    }

    @Test fun `meal templates keep pairings coherent across plans`() {
        val byId = TestData.nutritionDb.byId
        val configs = listOf(
            request(seed = 42),
            request(seed = 7),
            request(seed = 123, target = 1800),
            request(seed = 99, target = 2600, meals = 5)
        )
        configs.forEach { req ->
            val plan = DietPlanner.generate(req)
            assertFalse("الخطة فارغة", plan.isEmpty)
            plan.days.forEachIndexed { dayIdx, day ->
                day.meals.forEach { meal ->
                    val foods = meal.items.map { byId[it.foodId] ?: error("طعام مفقود: ${it.foodId}") }
                    val groups = foods.map { it.effectivePlanGroup }
                    val roles = foods.map { it.effectiveMealRole }
                    assertTrue("وجبة أقل من عنصرين (يوم ${dayIdx + 1} ${meal.title}): ${meal.items.map { it.nameAr }}", foods.size >= 2)
                    assertTrue(
                        "لا تُستخدم الخضار العطرية (فلفل رومي/حار) كطبق جانبي: ${foods.map { it.nameAr }}",
                        foods.none { it.effectivePlanGroup == "vegetable" && it.sideRole == "aromatic" }
                    )
                    assertTrue(
                        "لا يجوز أكثر من عنصر نشويات واحد في الوجبة: ${foods.map { it.nameEn }}",
                        groups.count { it == "carb" } <= 1
                    )
                    when (meal.type) {
                        MealType.BREAKFAST -> {
                            if ("egg" in roles) {
                                assertTrue("لا تُقدَّم الفاكهة مع البيض: ${foods.map { it.nameAr }}", "fruit" !in groups)
                            }
                            if ("fruit" in groups) {
                                assertTrue(
                                    "الفاكهة في الفطور تُقدَّم مع الشوفان/الحبوب والحليب أو الزبادي: ${foods.map { it.nameAr }}",
                                    "fruit" in groups && foods.any { it.effectivePlanGroup == "carb" && it.effectiveMealRole in setOf("oats", "cereal") } &&
                                        foods.any { it.effectivePlanGroup == "dairy" && it.effectiveMealRole in setOf("milk", "yogurt") }
                                )
                            }
                        }
                        MealType.LUNCH, MealType.DINNER -> {
                            assertTrue("لا يُقدَّم الحليب مع الغداء/العشاء: ${foods.map { it.nameAr }}", roles.none { it == "milk" })
                            assertTrue("لا تُقدَّم الفاكهة مع الغداء/العشاء: ${foods.map { it.nameAr }}", "fruit" !in groups)
                        }
                        MealType.SNACK -> {
                            assertTrue(
                                "السناك من الفاكهة/الزبادي/المكسرات فقط: ${foods.map { it.nameAr }}",
                                groups.all { it in setOf("fruit", "dairy", "fat", "snack") } &&
                                    foods.none { it.effectivePlanGroup == "dairy" && it.effectiveMealRole != "yogurt" }
                            )
                        }
                    }
                }
            }
        }
    }

    @Test fun `custom user food is merged into planner catalog`() {
        val customFood = Food(
            id = "custom_test_plan", nameAr = "طبق اختبار مخصص", category = "dish",
            mealTypes = MealType.entries.toSet(), calories = 150.0, protein = 12.0, carbs = 18.0, fat = 3.0,
            fiber = 2.0, servingName = "طبق", servingGrams = 200.0, priceTier = 1, isCustom = true
        )
        val custom = IngredientLibrary.fromFood(customFood)
        val foods = TestData.nutritionFoods + custom
        val req = request(foods = foods, favorites = setOf(custom.id), seed = 5)
        val plan = DietPlanner.generate(req)
        assertFalse(plan.isEmpty)
        val chosen = plan.days.flatMap { it.meals }.flatMap { it.items }.map { it.foodId }.toSet()
        assertTrue("الطعام المخصص المفضل يجب أن يظهر في الخطة", custom.id in chosen)
    }

    @Test fun `unsuitable catalog returns empty plan with explanation`() {
        val req = DietRequest(
            foods = TestData.nutritionFoods.filter { it.planGroup == "dessert" }, targetCalories = 2000, targetProteinG = 120,
            mealsPerDay = 4
        )
        val plan = DietPlanner.generate(req)
        assertTrue("الحلويات وحدها غير صالحة لتكوين خطة كاملة", plan.isEmpty)
        assertTrue(plan.notes.any { it.contains("الخيارات") || it.contains("قليلة") })
    }

    @Test fun `plan notes mention safety disclaimer`() {
        val plan = DietPlanner.generate(request())
        assertTrue(plan.notes.any { it.contains("إرشادية") })
    }
}
