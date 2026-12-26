package me.rn0x.qiwam

import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.nutrition.DietPlanner
import me.rn0x.qiwam.domain.nutrition.DietRequest
import me.rn0x.qiwam.domain.nutrition.HybridPlanAdvisor
import me.rn0x.qiwam.domain.nutrition.MealIdea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Phase 25 — اختبارات الطبقة الهجينة الحتمية (بلا نموذج/إنترنت):
 * المطالبة المبنية على أطعمة صالحة للخطة، تحليل مخرج Gemma، المطابقة مع قاعدة الغذاء،
 * رفض الوجبات غير المترابطة/غير المطابقة، وبناء خطة هجينة كاملة.
 */
class HybridPlanAdvisorTest {

    private val db = TestData.nutritionDb
    private val foods = TestData.nutritionFoods

    private fun request(
        target: Int = 2000, meals: Int = 4,
        favorites: Set<String> = emptySet(), seed: Long = 42L
    ) = DietRequest(
        foods = foods, targetCalories = target, targetProteinG = 140, mealsPerDay = meals,
        favorites = favorites, goal = Goal.LOSE, days = 7, seed = seed
    )

    private fun catalogNames(promptUser: String): List<String> =
        promptUser.lines().filter { it.startsWith("- ") }
            .flatMap { it.substringAfter(": ").split("، ") }
            .map { it.trim() }.filter { it.isNotEmpty() }

    // ===================== تحليل مخرج النموذج =====================

    @Test fun `parser reads meals json and strips quantities`() {
        val raw = "هذه اقتراحاتي:\n```json\n{\"meals\":[[\"2 بيضة مسلوقة\",\"150 غ خبز أبيض\",\"طماطم (100 غ)\",\"خيار\"],[\"شوفان\",\"حليب كامل الدسم\",\"موز 1 حبة\"]]}\n```"
        val ideas = HybridPlanAdvisor.parseIdeas(MealType.BREAKFAST, raw)
        assertEquals(2, ideas.size)
        assertEquals(listOf("بيضة مسلوقة", "خبز أبيض", "طماطم", "خيار"), ideas[0].components)
        assertEquals(listOf("شوفان", "حليب كامل الدسم", "موز"), ideas[1].components)
        assertTrue(ideas.all { it.type == MealType.BREAKFAST })
    }

    @Test fun `parser accepts alternative shapes and rejects junk`() {
        val topLevel = HybridPlanAdvisor.parseIdeas(
            MealType.LUNCH,
            "[[\"كبسة دجاج\",\"سلطة فتوش\",\"زبادي\"],[\"فول مدمس + خبز أبيض + خيار\"]]"
        )
        assertEquals(2, topLevel.size)
        assertEquals(listOf("فول مدمس", "خبز أبيض", "خيار"), topLevel[1].components)

        val prefixed = HybridPlanAdvisor.parseIdeas(
            MealType.LUNCH, "{\"meals\":[[\">=كبسة دجاج\",\"سلطة فتوش\",\"زبادي\"]]}"
        )
        assertEquals("كبسة دجاج", prefixed[0].components[0])

        val objects = HybridPlanAdvisor.parseIdeas(
            MealType.DINNER,
            "{\"meals\":[{\"name\":\"عشاء خفيف\",\"items\":[\"شوربة عدس\",\"خبز أبيض\",\"سلطة جرجير\"]}]}"
        )
        assertEquals(1, objects.size)
        assertEquals("عشاء خفيف", objects[0].title)

        assertTrue(HybridPlanAdvisor.parseIdeas(MealType.SNACK, "{\"error\":\"oom\"}").isEmpty())
        assertTrue(HybridPlanAdvisor.parseIdeas(MealType.SNACK, "no json here").isEmpty())
        assertTrue(HybridPlanAdvisor.parseIdeas(MealType.SNACK, "{\"meals\":[[\"تفاح\"],[\"123\",\"456\"]]}").isEmpty())
        assertTrue(HybridPlanAdvisor.parseIdeas(MealType.SNACK, null).isEmpty())
    }

    @Test fun `parser removes duplicates and respects limits`() {
        val raw = "{\"meals\":[[" +
            "\"تفاح\",\"تفاح\",\"لوز\"" + "]," +
            "[\"موز\",\"جوز\",\"بذور\",\"تمر\",\"كيوي\",\"أناناس\",\"فراولة\"]," +
            "[\"تفاح\",\"لوز\"]]}"
        val ideas = HybridPlanAdvisor.parseIdeas(MealType.SNACK, raw)
        assertEquals(2, ideas.size)
        assertEquals(listOf("تفاح", "لوز"), ideas[0].components)
        assertEquals(6, ideas[1].components.size)
    }

    // ===================== بناء الطلب (المطالبة) =====================

    @Test fun `prompts are per meal type and use only allowed grounded names`() {
        val req = request(target = 1800, meals = 4)
        val allowed = DietPlanner.allowedFoods(req)
        val allowedIds = allowed.map { it.id }.toSet()
        for (type in listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK)) {
            val prompt = HybridPlanAdvisor.buildPrompt(db, req, allowed, type, 500)
            assertTrue(prompt.user.contains("1800"))
            assertTrue(prompt.user.contains("JSON"))
            assertTrue(prompt.user.contains("meals"))
            assertFalse("يجب ألا تظهر الميزانية في الطلب", prompt.user.contains("الميزانية"))
            assertFalse("يجب ألا تظهر الحساسيات في الطلب", prompt.user.contains("الحساسيات"))
            assertFalse("يجب ألا تظهر الحالات الصحية في الطلب", prompt.user.contains("الحالات الصحية"))
            assertEquals(HybridPlanAdvisor.IDEAS_GRAMMAR, prompt.grammar)
            assertTrue(prompt.modelTokensEnough())

            val names = catalogNames(prompt.user)
            assertTrue("لا توجد قائمة مطبوعة للنموذج لنوع $type", names.size >= 4)
            for (name in names) {
                val food = HybridPlanAdvisor.matchComponentName(db, allowed, name)
                assertNotNull("اسم غير مطابق في القائمة: $name", food)
                assertTrue(food!!.id in allowedIds)
            }
            assertFalse("الفلفل الرومي/الحار لا يُعرض كخضار جانبية", prompt.user.contains("فلفل أخضر"))
            assertFalse(prompt.user.contains("فلفل رومي"))
        }
        // الطلبات مختلفة حسب نوع الوجبة
        val breakfast = HybridPlanAdvisor.buildPrompt(db, req, allowed, MealType.BREAKFAST, 450)
        val lunch = HybridPlanAdvisor.buildPrompt(db, req, allowed, MealType.LUNCH, 700)
        assertTrue(lunch.user.contains("الغداء"))
        assertTrue(breakfast.user.contains("الفطور"))
    }

    @Test fun `prompt catalog covers every allowed food group without budget or health filtering`() {
        val req = request(target = 1800, meals = 3, seed = 99)
        val allowed = DietPlanner.allowedFoods(req)
        assertTrue("كل أطعمة الخطة الصالحة متاحة", allowed.size >= 2400)
        assertTrue("الأطعمة ذات السعر الأعلى (المستوى 3) متاحة أيضاً", allowed.any { it.priceTier == 3 })
        val allowedIds = allowed.map { it.id }.toSet()
        for (type in listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER)) {
            val prompt = HybridPlanAdvisor.buildPrompt(db, req, allowed, type, 600)
            val names = catalogNames(prompt.user)
            assertTrue(names.isNotEmpty())
            for (name in names) {
                val f = HybridPlanAdvisor.matchComponentName(db, allowed, name)
                assertNotNull("اسم غير مطابق: $name", f)
                assertTrue("اسم غير متاح في المسموح: $name", f!!.id in allowedIds)
            }
        }
    }

    @Test fun `prompt includes goal calories protein and favorites`() {
        val favorites = setOf("curated_core_chicken", "curated_core_rice")
        val req = request(favorites = favorites, target = 2200, meals = 5)
        val allowed = DietPlanner.allowedFoods(req)
        val prompt = HybridPlanAdvisor.buildPrompt(db, req, allowed, MealType.LUNCH, 700)
        assertTrue(prompt.user.contains("2200"))
        assertTrue(prompt.user.contains("140"))
        assertTrue(prompt.user.contains("5"))
        assertTrue(prompt.user.contains("المفضلة") || prompt.user.contains("يفضّل المستخدم"))
        assertTrue(prompt.user.contains("صدر دجاج مشوي"))
        assertTrue(prompt.user.contains("أرز أبيض مطبوخ"))
        assertTrue(prompt.user.contains("خسارة الوزن"))
    }

    // ===================== المطابقة مع قاعدة الغذاء =====================

    @Test fun `component names resolve to grounded allowed foods`() {
        val req = request()
        val allowed = DietPlanner.allowedFoods(req)
        fun match(q: String) = HybridPlanAdvisor.matchComponentName(db, allowed, q)

        assertEquals("eg_45", match("فول مدمس")?.id)
        assertEquals("curated_core_bread", match("خبز أبيض")?.id)
        assertEquals("curated_egg_boiled", match("بيض")?.id)
        assertEquals("curated_core_rice", match("أرز أبيض مطبوخ")?.id)
        assertEquals("curated_core_chicken", match("صدر دجاج مشوي")?.id)
        assertEquals("curated_labneh", match("لبنة")?.id)

        val cucumber = match("خيار")
        assertNotNull(cucumber)
        assertEquals("vegetable", cucumber!!.effectivePlanGroup)
        assertEquals("salad", cucumber.effectiveSideRole)

        val yogurt = match("زبادي")
        assertNotNull(yogurt)
        assertEquals("dairy", yogurt!!.effectivePlanGroup)
        assertEquals("yogurt", yogurt.effectiveMealRole)

        val apple = match("تفاح")
        assertNotNull(apple)
        assertEquals("fruit", apple!!.effectivePlanGroup)

        val brownBread = match("خبز أسمر")
        assertNotNull(brownBread)
        assertEquals("carb", brownBread!!.effectivePlanGroup)
        assertEquals("bread", brownBread.effectiveMealRole)

        // أسماء ملفوفة بكميات تُنظّف ثم تطابق
        assertEquals("curated_core_bread", match("150 غ خبز أبيض")?.id)

        assertNull(match("سحري فضائي"))
    }

    // ===================== التحقق من الترابط والرفض =====================

    @Test fun `resolver keeps coherent meals and rejects unsafe or incoherent ones`() {
        val req = request()
        val allowed = DietPlanner.allowedFoods(req)
        val proposals = mapOf(
            MealType.BREAKFAST to listOf(
                MealIdea(MealType.BREAKFAST, listOf("فول مدمس", "خبز أبيض", "طماطم", "خيار")),
                MealIdea(MealType.BREAKFAST, listOf("بيض مسلوق", "موز")),
                MealIdea(MealType.BREAKFAST, listOf("شوفان", "حليب كامل الدسم", "موز", "لوز"))
            ),
            MealType.LUNCH to listOf(
                MealIdea(MealType.LUNCH, listOf("كبسة دجاج", "سلطة فتوش", "زبادي")),
                MealIdea(MealType.LUNCH, listOf("حليب كامل الدسم", "خبز أبيض")),
                MealIdea(MealType.LUNCH, listOf("كبسة دجاج", "أرز أبيض مطبوخ", "خبز أبيض", "زبادي"))
            ),
            MealType.DINNER to listOf(
                MealIdea(MealType.DINNER, listOf("شوربة عدس", "خبز أبيض", "خيار", "لبنة")),
                MealIdea(MealType.DINNER, listOf("كبسة دجاج", "فلفل أخضر", "زبادي"))
            ),
            MealType.SNACK to listOf(
                MealIdea(MealType.SNACK, listOf("تفاح", "لوز")),
                MealIdea(MealType.SNACK, listOf("خبز أبيض", "جبنة شيدر"))
            )
        )
        val res = HybridPlanAdvisor.resolveAll(db, req, allowed, proposals)
        assertEquals(10, res.totalIdeas)
        assertEquals(5, res.acceptedIdeas)
        assertEquals(5, res.rejectedIdeas)
        assertEquals(listOf(2, 1, 1, 1), listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK).map { res.byType[it]!!.size })

        val breakfast = res.byType[MealType.BREAKFAST]!!
        assertTrue(breakfast[0].foods.any { it.id == "eg_45" })
        assertTrue(breakfast[0].foods.any { it.id == "curated_core_bread" })
        assertTrue(breakfast[0].foods.any { it.effectivePlanGroup == "vegetable" })
        assertTrue(breakfast[1].foods.any { it.id == "curated_core_milk" })
        // لا فلفل رومي/حار ضمن أي فكرة مقبولة
        val allAccepted = res.byType.values.flatten().flatMap { it.foods }
        assertTrue(allAccepted.none { it.effectivePlanGroup == "vegetable" && it.effectiveSideRole == "aromatic" })
        val lunchDinnerFoods = (res.byType[MealType.LUNCH].orEmpty() + res.byType[MealType.DINNER].orEmpty())
            .flatMap { it.foods }
        assertTrue("لا حليب في أفكار الغداء/العشاء المقبولة", lunchDinnerFoods.none { it.effectiveMealRole == "milk" })
        assertTrue("لا فاكهة في أفكار الغداء/العشاء المقبولة", lunchDinnerFoods.none { it.effectivePlanGroup == "fruit" })
    }

    @Test fun `unknown custom components reject ideas while valid ones are accepted`() {
        val req = request()
        val allowed = DietPlanner.allowedFoods(req)
        val proposals = mapOf(
            MealType.BREAKFAST to listOf(
                MealIdea(MealType.BREAKFAST, listOf("شوفان", "حليب كامل الدسم", "موز")),
                MealIdea(MealType.BREAKFAST, listOf("شوفان", "موز", "سحري فضائي")),
                MealIdea(MealType.BREAKFAST, listOf("فول مدمس", "خبز أبيض", "طماطم"))
            )
        )
        val res = HybridPlanAdvisor.resolveAll(db, req, allowed, proposals)
        assertEquals(2, res.acceptedIdeas)
        assertEquals(2, res.byType[MealType.BREAKFAST]!!.size)
        assertTrue(res.unmatchedComponents.any { it.contains("سحري") })
    }

    // ===================== الخطة الهجينة الكاملة =====================

    @Test fun `breakfast dish with bread vegetables and dairy side is coherent`() {
        val req = request()
        val allowed = DietPlanner.allowedFoods(req)
        val ideas = mapOf(
            MealType.BREAKFAST to listOf(
                MealIdea(MealType.BREAKFAST, listOf("فول مدمس", "خبز أبيض", "خيار", "لبنة")),
                MealIdea(MealType.BREAKFAST, listOf("بيض مسلوق", "خبز أبيض", "طماطم", "جبنة شيدر"))
            )
        )
        val res = HybridPlanAdvisor.resolveAll(db, req, allowed, ideas)
        assertEquals("الفطور مع اللبنة/الجبن يجب أن يُقبل", 2, res.acceptedIdeas)
        val plan = DietPlanner.generateHybrid(req, res)
        assertFalse(plan.isEmpty)
        val byId = db.byId
        plan.days.forEach { day ->
            val breakfast = day.meals.first { it.type == MealType.BREAKFAST }
            val foods = breakfast.items.map { byId[it.foodId] ?: error("طعام مفقود") }
            assertTrue(foods.size >= 4)
            assertTrue(foods.any { it.effectivePlanGroup == "dairy" })
            assertTrue(foods.none { it.effectivePlanGroup == "fruit" })
        }
    }

    @Test fun `hybrid planner uses accepted ideas and keeps all coherence rules`() {
        val req = request(seed = 11)
        val allowed = DietPlanner.allowedFoods(req)
        val proposals = mapOf(
            MealType.BREAKFAST to listOf(
                MealIdea(MealType.BREAKFAST, listOf("فول مدمس", "خبز أبيض", "طماطم", "خيار")),
                MealIdea(MealType.BREAKFAST, listOf("شوفان", "حليب كامل الدسم", "موز", "لوز")),
                MealIdea(MealType.BREAKFAST, listOf("لبنة", "خبز أبيض", "خيار"))
            ),
            MealType.LUNCH to listOf(
                MealIdea(MealType.LUNCH, listOf("كبسة دجاج", "سلطة فتوش", "زبادي")),
                MealIdea(MealType.LUNCH, listOf("صدر دجاج مشوي", "أرز أبيض مطبوخ", "خيار", "طماطم", "زبادي")),
                MealIdea(MealType.LUNCH, listOf("شوربة عدس", "خبز أبيض", "سلطة جرجير", "لبنة"))
            ),
            MealType.DINNER to listOf(
                MealIdea(MealType.DINNER, listOf("شوربة عدس", "خبز أبيض", "خيار", "لبنة")),
                MealIdea(MealType.DINNER, listOf("صدر دجاج مشوي", "سلطة فتوش", "كوسة", "زبادي"))
            ),
            MealType.SNACK to listOf(
                MealIdea(MealType.SNACK, listOf("تفاح", "لوز")),
                MealIdea(MealType.SNACK, listOf("زبادي", "موز", "جوز"))
            )
        )
        val res = HybridPlanAdvisor.resolveAll(db, req, allowed, proposals)
        assertTrue("يجب قبول أفكار كافية: ${res.summaryAr}", res.acceptedIdeas >= 8)

        val plan = DietPlanner.generateHybrid(req, res)
        assertFalse(plan.isEmpty)
        assertEquals(7, plan.days.size)
        assertTrue(plan.notes.any { it.contains("هجينة") })
        assertTrue(plan.notes.any { it.contains("إرشادية") })
        assertTrue(plan.notes.any { it.contains("${res.acceptedIdeas}") })

        val byId = db.byId
        val proposedIds = res.byType.values.flatten().flatMap { it.foods }.map { it.id }.toSet()
        val usedIds = plan.days.flatMap { it.meals }.flatMap { it.items }.map { it.foodId }.toSet()
        assertTrue("يجب أن تظهر مكوّنات من الأفكار المقبولة", usedIds.intersect(proposedIds).size >= 5)
        listOf("eg_45", "curated_core_bread", "curated_core_milk", "curated_core_chicken").forEach { id ->
            assertTrue("العنصر المقترح $id يجب أن يظهر في الخطة", id in usedIds)
        }

        plan.days.forEachIndexed { dayIdx, day ->
            assertTrue(
                "سعرات اليوم ${dayIdx + 1} بعيدة عن الهدف: ${day.calories}",
                abs(day.calories - req.targetCalories) <= req.targetCalories * 0.18
            )
            assertEquals(4, day.meals.size)
            day.meals.forEach { meal ->
                val mealFoods = meal.items.map { byId[it.foodId] ?: error("طعام مفقود: ${it.foodId}") }
                assertTrue("وجبة أقل من عنصرين", mealFoods.size >= 2)
                assertTrue(
                    "خضار عطرية في وجبة: ${mealFoods.map { it.nameAr }}",
                    mealFoods.none { it.effectivePlanGroup == "vegetable" && it.effectiveSideRole == "aromatic" }
                )
                assertTrue(
                    "أكثر من نشويات في وجبة: ${mealFoods.map { it.nameAr }}",
                    mealFoods.count { it.effectivePlanGroup == "carb" } <= 1
                )
                assertTrue("طعام غير صالح للخطة", mealFoods.all { it.planEligible })
                when (meal.type) {
                    MealType.BREAKFAST -> {
                        if (mealFoods.any { it.effectiveMealRole == "egg" }) {
                            assertTrue("فاكهة مع البيض", mealFoods.none { it.effectivePlanGroup == "fruit" })
                        }
                        if (mealFoods.any { it.effectivePlanGroup == "fruit" }) {
                            assertTrue(
                                "فاكهة الفطور بلا شوفان/حبوب وحليب/زبادي",
                                mealFoods.any { it.effectivePlanGroup == "carb" && it.effectiveMealRole in setOf("oats", "cereal") } &&
                                    mealFoods.any { it.effectivePlanGroup == "dairy" && it.effectiveMealRole in setOf("milk", "yogurt") }
                            )
                        }
                    }
                    MealType.LUNCH, MealType.DINNER -> {
                        assertTrue("حليب مع الغداء/العشاء", mealFoods.none { it.effectiveMealRole == "milk" })
                        assertTrue("فاكهة مع الغداء/العشاء", mealFoods.none { it.effectivePlanGroup == "fruit" })
                    }
                    MealType.SNACK -> assertTrue(
                        "سناك غير مناسب: ${mealFoods.map { it.nameAr }}",
                        mealFoods.all { it.effectivePlanGroup in setOf("fruit", "dairy", "fat", "snack") } &&
                            mealFoods.none { it.effectivePlanGroup == "dairy" && it.effectiveMealRole != "yogurt" }
                    )
                }
            }
        }
        assertTrue("ملاحظات الوجبات لا يجب أن تذكر الذكاء الاصطناعي", plan.days.flatMap { it.meals }.none { it.note.contains("ذكي") })
    }

    @Test fun `hybrid falls back to deterministic plan when all ideas are rejected`() {
        val req = request(target = 1800, seed = 5)
        val allowed = DietPlanner.allowedFoods(req)
        val junk = mapOf(
            MealType.BREAKFAST to listOf(
                MealIdea(MealType.BREAKFAST, listOf("سحري فضائي", "كوكب")),
                MealIdea(MealType.BREAKFAST, listOf("بيض مسلوق", "موز"))
            ),
            MealType.LUNCH to listOf(MealIdea(MealType.LUNCH, listOf("حليب كامل الدسم", "موز"))),
            MealType.DINNER to listOf(MealIdea(MealType.DINNER, listOf("حليب كامل الدسم", "تفاح"))),
            MealType.SNACK to listOf(MealIdea(MealType.SNACK, listOf("خبز أبيض", "جبنة شيدر")))
        )
        val res = HybridPlanAdvisor.resolveAll(db, req, allowed, junk)
        assertEquals("كل الأفكار المخالفة يجب أن تُرفض", 0, res.acceptedIdeas)

        val plan = DietPlanner.generateHybrid(req, res)
        assertFalse(plan.isEmpty)
        assertEquals(7, plan.days.size)
        val byId = db.byId
        plan.days.flatMap { it.meals }.flatMap { it.items }.forEach { item ->
            val f = byId[item.foodId] ?: error("طعام مفقود")
            assertTrue(f.planEligible)
        }
        assertTrue(plan.notes.any { it.contains("هجينة") })
        assertTrue(plan.days.flatMap { it.meals }.none { it.note.contains("ذكي") })
    }

    @Test fun `hybrid plan with empty ideas equals a complete deterministic plan`() {
        val req = request(seed = 77)
        val res = HybridPlanAdvisor.resolveAll(db, req, DietPlanner.allowedFoods(req), emptyMap())
        assertEquals(0, res.totalIdeas)
        assertEquals(0, res.acceptedIdeas)
        val hybrid = DietPlanner.generateHybrid(req, res, extraNotes = listOf("ملاحظة إضافية"))
        assertFalse(hybrid.isEmpty)
        assertEquals(7, hybrid.days.size)
        assertEquals(4, hybrid.days[0].meals.size)
        assertTrue(hybrid.notes.any { it.contains("ملاحظة إضافية") })
        assertTrue(hybrid.notes.any { it.contains("إرشادية") })
    }

    @Test fun `deterministic fallback covers all price tiers without restrictions`() {
        val req = request(target = 1900, seed = 21)
        val allowed = DietPlanner.allowedFoods(req)
        assertEquals(setOf(1, 2, 3), allowed.map { it.priceTier }.toSet())
        val res = HybridPlanAdvisor.resolveAll(db, req, allowed, emptyMap())
        assertEquals(0, res.acceptedIdeas)
        val plan = DietPlanner.generateHybrid(req, res)
        assertFalse(plan.isEmpty)
        val usedTiers = plan.days.flatMap { it.meals }.flatMap { it.items }
            .mapNotNull { db.byId[it.foodId]?.priceTier }.toSet()
        assertTrue("الخطة الحتمية لا تستبعد أي مستوى سعري: $usedTiers", 3 in usedTiers)
    }
}

/** فحص مساعد: المطالبة ليست فارغة وحدّ التوليد معقول. */
private fun me.rn0x.qiwam.domain.nutrition.MealIdeaPrompt.modelTokensEnough(): Boolean =
    system.isNotBlank() && user.length > 150 && maxTokens in 200..600
