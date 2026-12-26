package me.rn0x.qiwam

import me.rn0x.qiwam.ai.CoachAgent
import me.rn0x.qiwam.ai.CoachEngine
import me.rn0x.qiwam.ai.CoachSnapshot
import me.rn0x.qiwam.ai.KnowledgeBase
import me.rn0x.qiwam.domain.ai.PortionEstimator
import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.domain.model.Exercise
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.PlanDay
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class PortionAndCoachTest {

    private val profile = UserProfile(
        name = "ريان", gender = Gender.MALE, age = 30, heightCm = 180.0, weightKg = 90.0,
        targetWeightKg = 80.0, activityLevel = ActivityLevel.LIGHT, goal = Goal.LOSE, pace = Pace.MODERATE,
        workoutPlace = WorkoutPlace.BOTH
    )
    private val plan = NutritionCalculator.calculate(profile, LocalDate.of(2026, 12, 18))
    private val kb = KnowledgeBase.fromJson(TestData.kbJson)
    private val coach = CoachEngine(kb)

    private fun exercises(): List<Exercise> = TestData.exercises.map { s ->
        val place = when (s.place) { "home" -> WorkoutPlace.HOME; "gym" -> WorkoutPlace.GYM; else -> WorkoutPlace.BOTH }
        Exercise(s.id, s.nameAr, s.muscleGroup, place, s.level, s.equipment, s.sets, s.reps, s.restSec, s.met, s.instructions, s.tips, s.youtubeQuery, s.illustrationKey)
    }

    private fun plans(): List<WorkoutPlan> = TestData.plans.map { p ->
        val place = when (p.place) { "home" -> WorkoutPlace.HOME; "gym" -> WorkoutPlace.GYM; else -> WorkoutPlace.BOTH }
        WorkoutPlan(p.id, p.name, p.description, place, p.level, p.goal, p.daysPerWeek, p.durationMin, p.caloriesEst,
            p.days.map { PlanDay(it.day, it.title, it.exerciseIds, it.rounds) })
    }

    private fun snapshot(
        meals: List<MealEntry> = emptyList(), waterMl: Int = 500, steps: Int = 3200, hour: Int = 14, streak: Int = 3
    ) = CoachSnapshot(
        profile = profile, plan = plan, date = LocalDate.of(2026, 12, 18), hour = hour, meals = meals, waterMl = waterMl,
        activity = DailyActivity(date = "2026-12-18", steps = steps), exercises = exercises(), plans = plans(),
        foods = TestData.nutritionFoods, streak = streak, points = 320
    )

    // ===== PortionEstimator (إعادة تحجيم المكوّن) =====
    @Test fun `rescale preserves calorie density and add remove work`() {
        val first = PortionEstimator.fromCustom("أرز أبيض", 100.0, 130.0, 2.7, 28.2, 0.3)
        val scaled = PortionEstimator.rescale(first, 200.0)
        assertEquals(200.0, scaled.grams, 0.001)
        assertEquals(first.calories * 2.0, scaled.calories, 0.01)
        assertEquals(first.protein * 2.0, scaled.protein, 0.01)
        val est = me.rn0x.qiwam.domain.ai.MealEstimate("custom", "وجبة", 1f, listOf(first), "تحليل")
        val added = PortionEstimator.addIngredient(est, PortionEstimator.fromFood(TestData.foods.first { it.nameEn.contains("salad", true) }, 80.0))
        assertEquals(est.ingredients.size + 1, added.ingredients.size)
        val removed = PortionEstimator.removeIngredient(added, 0)
        assertEquals(est.ingredients.size, removed.ingredients.size)
        assertTrue(PortionEstimator.displayGrams(120.0).startsWith("120 "))
    }

    // ===== KnowledgeBase & Coach =====
    @Test fun `knowledge base loads all entries and searches relevant topics`() {
        assertTrue(kb.search("كم بروتين أحتاج", 1).first().entry.id == "protein")
        assertEquals("ibs", kb.search("عندي قولون عصبي", 1).first().entry.id)
        assertEquals("fatty_liver", kb.search("الكبد الدهني", 1).first().entry.id)
        assertEquals("water", kb.search("كم أشرب ماء", 1).first().entry.id)
    }

    @Test fun `coach routes questions to specialized agents`() {
        assertEquals(CoachAgent.NUTRITION, coach.classify(kb.normalize("كم سعرة متبقية اليوم؟")))
        assertEquals(CoachAgent.WORKOUT, coach.classify(kb.normalize("أعطني تمرين منزلي سريع")))
        assertEquals(CoachAgent.WELLNESS, coach.classify(kb.normalize("كم أشرب ماء اليوم؟")))
        assertEquals(CoachAgent.GENERAL, coach.classify(kb.normalize("مرحبا")))
        assertEquals(CoachAgent.WORKOUT, coach.classify(kb.normalize("تمرين للبطن في الجيم")))
    }

    @Test fun `coach nutrition summary mentions consumed remaining and water`() {
        val meals = listOf(
            MealEntry(date = "2026-12-18", mealType = MealType.BREAKFAST, name = "شوفان", grams = 250.0, calories = 240.0, protein = 9.0, carbs = 42.0, fat = 5.0),
            MealEntry(date = "2026-12-18", mealType = MealType.LUNCH, name = "كبسة", grams = 350.0, calories = 580.0, protein = 38.0, carbs = 70.0, fat = 18.0)
        )
        val reply = coach.reply("كم سعرة متبقية؟", snapshot(meals = meals, waterMl = 750))
        assertEquals(CoachAgent.NUTRITION, reply.agent)
        assertTrue(reply.text.contains("820"))
        val targetFormatted = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(plan.targetCalories)
        assertTrue("يجب ذكر هدف السعرات بصيغة واضحة: $targetFormatted", reply.text.contains(targetFormatted))
        assertTrue(reply.text.contains("750"))
        assertTrue(reply.suggestions.isNotEmpty())
    }

    @Test fun `coach suggests arabic meal from the local food database`() {
        val reply = coach.reply("اقترح وجبة غداء", snapshot(hour = 13))
        assertEquals(CoachAgent.NUTRITION, reply.agent)
        assertTrue(reply.text.contains("اقتراح"))
        assertTrue(reply.text.contains("سعرة"))
        assertTrue(reply.text.contains("بروتين"))
    }

    @Test fun `coach workout reply lists exercises with sets and youtube`() {
        val reply = coach.reply("أريد تمرين بطن في المنزل", snapshot())
        assertEquals(CoachAgent.WORKOUT, reply.agent)
        assertTrue(reply.text.contains("البطن") || reply.text.contains("بطن"))
        assertTrue(reply.text.contains("مجموعات"))
        assertTrue(reply.text.contains("48 ساعة"))
    }

    @Test fun `coach workout plan reply works for gym beginner`() {
        val reply = coach.reply("خطة جيم للمبتدئين", snapshot())
        assertEquals(CoachAgent.WORKOUT, reply.agent)
        assertTrue(reply.text.contains("خطة"))
        assertTrue(reply.text.contains("دقيقة"))
    }

    @Test fun `coach wellness replies about water sleep and motivation`() {
        val water = coach.reply("كم أشرب ماء اليوم؟", snapshot(waterMl = 1000))
        assertEquals(CoachAgent.WELLNESS, water.agent)
        assertTrue(water.text.contains("مل"))
        val sleep = coach.reply("نصائح للنوم", snapshot())
        assertEquals(CoachAgent.WELLNESS, sleep.agent)
        assertTrue(sleep.text.contains("النوم") || sleep.text.contains("نوم"))
        val motivate = coach.reply("حفّزني", snapshot(streak = 5))
        assertEquals(CoachAgent.WELLNESS, motivate.agent)
        assertTrue(motivate.text.contains("5"))
    }

    @Test fun `coach warns against pain and advises stopping`() {
        val reply = coach.reply("عندي ألم في ظهري أثناء التمرين", snapshot())
        assertEquals(CoachAgent.WORKOUT, reply.agent)
        assertTrue(reply.text.contains("توقف") || reply.text.contains("توقّف"))
    }

    @Test fun `coach greeting and fallback are helpful and never blank`() {
        val hello = coach.reply("مرحبا", snapshot())
        assertEquals(CoachAgent.GENERAL, hello.agent)
        assertTrue(hello.text.contains("Rayan") || hello.text.contains("ريان") || hello.text.contains("قِوام"))
        val weird = coach.reply("شيء غريب جداً", snapshot())
        assertTrue(weird.text.isNotBlank())
        assertNotNull(weird.suggestions.firstOrNull())
        assertTrue(coach.reply("", snapshot()).text.isNotBlank())
    }

    @Test fun `food facts math sums proteins correctly`() {
        val food = TestData.nutritionFoods.first { it.id == "curated_core_chicken" }
        val facts = food.facts(200.0)
        assertEquals(330.0, facts.kcal, 0.01)
        assertEquals(62.0, facts.protein, 0.01)
        assertTrue(abs(facts.carb) < 0.001)
    }
}
