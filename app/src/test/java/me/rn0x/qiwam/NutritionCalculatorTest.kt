package me.rn0x.qiwam

import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

class NutritionCalculatorTest {

    private val base = UserProfile(
        name = "ريان", gender = Gender.MALE, age = 30, heightCm = 180.0, weightKg = 90.0,
        targetWeightKg = 80.0, activityLevel = ActivityLevel.MODERATE, goal = Goal.LOSE, pace = Pace.MODERATE
    )

    @Test fun `mifflin bmr male and female match reference`() {
        assertEquals(1880.0, NutritionCalculator.bmr(Gender.MALE, 90.0, 180.0, 30), 0.01)
        assertEquals(1420.25, NutritionCalculator.bmr(Gender.FEMALE, 70.0, 165.0, 30), 0.01)
    }

    @Test fun `tdee multiplies bmr by activity factor`() {
        assertEquals(1850.0 * 1.55, NutritionCalculator.tdee(1850.0, ActivityLevel.MODERATE), 0.01)
        assertEquals(1850.0 * 1.2, NutritionCalculator.tdee(1850.0, ActivityLevel.SEDENTARY), 0.01)
    }

    @Test fun `moderate loss produces safe deficit and macros sum to target`() {
        val plan = NutritionCalculator.calculate(base, LocalDate.of(2026, 12, 18))
        assertEquals(plan.tdee - plan.targetCalories, plan.calorieDelta)
        assertTrue("العجز يجب أن يكون بين 400 و800", plan.calorieDelta in 400..800)
        assertTrue(plan.targetCalories >= 1500)
        val macroKcal = plan.proteinG * 4 + plan.carbsG * 4 + plan.fatG * 9
        assertTrue("فارق الماكروز عن السعرات كبير: $macroKcal vs ${plan.targetCalories}", abs(macroKcal - plan.targetCalories) <= 45)
        assertEquals(Goal.LOSE, plan.effectiveGoal)
        assertTrue(plan.weeklyChangeKg in 0.3..0.8)
        assertNotNull(plan.targetDate)
        assertTrue(plan.targetDate!!.isAfter(LocalDate.of(2026, 12, 18)))
    }

    @Test fun `female minimum calories never below 1200`() {
        val p = UserProfile(gender = Gender.FEMALE, age = 55, heightCm = 150.0, weightKg = 55.0, targetWeightKg = 50.0,
            activityLevel = ActivityLevel.SEDENTARY, goal = Goal.LOSE, pace = Pace.FAST)
        val plan = NutritionCalculator.calculate(p)
        assertTrue(plan.targetCalories >= 1200)
    }

    @Test fun `male minimum calories never below 1500`() {
        val p = UserProfile(gender = Gender.MALE, age = 60, heightCm = 160.0, weightKg = 62.0, targetWeightKg = 58.0,
            activityLevel = ActivityLevel.SEDENTARY, goal = Goal.LOSE, pace = Pace.FAST)
        val plan = NutritionCalculator.calculate(p)
        assertTrue(plan.targetCalories >= 1500)
        assertTrue(plan.calorieDelta <= (plan.tdee * 0.25).toInt() + 1)
    }

    @Test fun `underweight user is not advised to lose weight`() {
        val p = base.copy(weightKg = 50.0, targetWeightKg = 45.0, heightCm = 175.0, goal = Goal.LOSE)
        val plan = NutritionCalculator.calculate(p)
        assertEquals(Goal.MAINTAIN, plan.effectiveGoal)
        assertTrue(plan.notes.any { it.contains("18.5") })
        assertEquals(plan.tdee, plan.targetCalories)
    }

    @Test fun `gain goal adds surplus and high protein`() {
        val p = base.copy(weightKg = 65.0, targetWeightKg = 72.0, goal = Goal.GAIN, pace = Pace.MODERATE)
        val plan = NutritionCalculator.calculate(p)
        assertEquals(Goal.GAIN, plan.effectiveGoal)
        assertTrue(plan.targetCalories > plan.tdee)
        assertTrue(plan.proteinG >= 110)
        assertTrue(plan.weeklyChangeKg > 0.2)
    }

    @Test fun `maintain goal has zero delta and no target date`() {
        val plan = NutritionCalculator.calculate(base.copy(goal = Goal.MAINTAIN))
        assertEquals(Goal.MAINTAIN, plan.effectiveGoal)
        assertEquals(0, plan.calorieDelta)
        assertEquals(0.0, plan.weeklyChangeKg, 0.001)
        assertEquals(null, plan.targetDate)
    }

    @Test fun `bmi categories are labeled correctly`() {
        assertEquals(27.78, NutritionCalculator.bmi(90.0, 180.0), 0.05)
        assertEquals("نقص وزن", NutritionCalculator.bmiLabel(17.0))
        assertEquals("وزن مثالي", NutritionCalculator.bmiLabel(22.0))
        assertEquals("زيادة وزن", NutritionCalculator.bmiLabel(27.5))
        assertEquals("سمنة", NutritionCalculator.bmiLabel(32.0))
    }

    @Test fun `water target follows 30-35 ml per kg plus exercise bonus`() {
        // 90 كغ / 180 سم (BMI 27.8 < 30) → الوزن المرجعي = الوزن الفعلي:
        // خامل = 30 مل/كغ = 2700 مل؛ متوسط = 33 مل/كغ = 2970 ≈ 2950 مل
        assertEquals(2700, NutritionCalculator.calculate(base.copy(activityLevel = ActivityLevel.SEDENTARY)).waterMl)
        assertEquals(2950, NutritionCalculator.calculate(base.copy(activityLevel = ActivityLevel.MODERATE)).waterMl)
        assertEquals(3150, NutritionCalculator.calculate(base.copy(activityLevel = ActivityLevel.VERY_ACTIVE)).waterMl)
        assertEquals(0, NutritionCalculator.exerciseWaterBonus(0))
        assertEquals(450, NutritionCalculator.exerciseWaterBonus(30))
        assertEquals(900, NutritionCalculator.exerciseWaterBonus(60))
        assertEquals(1500, NutritionCalculator.exerciseWaterBonus(600))
    }

    @Test fun `obesity water and protein use reference weight not actual weight`() {
        // ملف واقعي: ذكر 32 سنة، 170 سم، 139 كغ، خامل، خسارة وزن متوازنة.
        val p = UserProfile(
            name = "ريان", gender = Gender.MALE, age = 32, heightCm = 170.0, weightKg = 139.0,
            targetWeightKg = 80.0, activityLevel = ActivityLevel.SEDENTARY, goal = Goal.LOSE, pace = Pace.MODERATE
        )
        val ref = NutritionCalculator.referenceWeightKg(p.weightKg, p.heightCm)
        assertEquals(93.75, ref, 0.05)
        val plan = NutritionCalculator.calculate(p)
        // Mifflin-St Jeor: BMR 2297.5 → TDEE 2757 → عجز 550 → 2207 سعرة، BMI 48.1.
        assertEquals(2298, plan.bmr)
        assertEquals(2757, plan.tdee)
        assertEquals(2207, plan.targetCalories)
        assertEquals(48.1, plan.bmi, 0.05)
        // الماء: 93.75 × 30 = 2812.5 ≈ 2800 مل (وليس 139 × 30 = 4150 مل).
        assertEquals(2800, plan.waterMl)
        assertTrue("الماء يجب ألا يتجاوز 35 مل/كغ من الوزن المرجعي", plan.waterMl <= 3310)
        // البروتين: 1.5 × 93.75 = 140.6 ≈ 141 غ (25–30% من السعرات).
        assertEquals(141, plan.proteinG)
        val proteinShare = plan.proteinG * 4.0 / plan.targetCalories
        assertTrue("نسبة البروتين $proteinShare خارج 25–30%", proteinShare in 0.25..0.30)
        // بقية الماكروز متوازنة مع السعرات (±2 سعرة) مع احترام حد الدهون الأدنى 0.7 غ/كغ مرجعي.
        val macroKcal = plan.proteinG * 4 + plan.carbsG * 4 + plan.fatG * 9
        assertTrue("فارق الماكروز عن السعرات: ${plan.targetCalories} vs $macroKcal", abs(macroKcal - plan.targetCalories) <= 2)
        assertEquals(67, plan.fatG)
        assertEquals(260, plan.carbsG)
        assertTrue("دهون أقل من 0.7 غ/كغ مرجعي", plan.fatG >= (ref * 0.7).toInt())
        assertTrue(plan.fatG * 9.0 / plan.targetCalories in 0.25..0.30)
        // الوزن الفعلي لا يُستخدم مباشرة في الماء/البروتين عند السمنة.
        assertTrue(plan.waterMl < (p.weightKg * 30).toInt())
        assertTrue(plan.proteinG < (p.weightKg * 1.5).toInt())
    }

    @Test fun `goal protein rates follow evidence for loss maintain and gain`() {
        val lose = NutritionCalculator.calculate(base.copy(goal = Goal.LOSE, activityLevel = ActivityLevel.SEDENTARY))
        val maintain = NutritionCalculator.calculate(base.copy(goal = Goal.MAINTAIN, activityLevel = ActivityLevel.SEDENTARY))
        val gain = NutritionCalculator.calculate(base.copy(goal = Goal.GAIN, activityLevel = ActivityLevel.SEDENTARY))
        val ref = NutritionCalculator.referenceWeightKg(base.weightKg, base.heightCm)
        assertEquals((ref * 1.5).roundToInt(), lose.proteinG)
        assertEquals((ref * 1.2).roundToInt(), maintain.proteinG)
        assertEquals((ref * 1.8).roundToInt(), gain.proteinG)
        assertTrue(maintain.proteinG < lose.proteinG && lose.proteinG < gain.proteinG)
    }

    @Test fun `macros match target calories within two kcal for varied profiles`() {
        val profiles = listOf(
            base,
            base.copy(gender = Gender.FEMALE, age = 25, heightCm = 160.0, weightKg = 60.0, targetWeightKg = 55.0, activityLevel = ActivityLevel.LIGHT),
            base.copy(age = 45, weightKg = 120.0, targetWeightKg = 95.0, heightCm = 170.0, activityLevel = ActivityLevel.SEDENTARY),
            base.copy(goal = Goal.GAIN, weightKg = 55.0, targetWeightKg = 62.0, heightCm = 175.0, pace = Pace.FAST),
            base.copy(goal = Goal.MAINTAIN, activityLevel = ActivityLevel.VERY_ACTIVE)
        )
        profiles.forEach { p ->
            val plan = NutritionCalculator.calculate(p)
            val macroKcal = plan.proteinG * 4 + plan.carbsG * 4 + plan.fatG * 9
            assertTrue("فارق الماكروز ${plan.targetCalories} vs $macroKcal", abs(macroKcal - plan.targetCalories) <= 2)
            assertTrue(plan.proteinG >= 40)
            assertTrue(plan.carbsG >= 50)
            assertTrue(plan.fatG >= 20)
            val proteinShare = plan.proteinG * 4.0 / plan.targetCalories
            assertTrue("نسبة البروتين مرتفعة جداً: $proteinShare", proteinShare <= 0.36)
            val fatShare = plan.fatG * 9.0 / plan.targetCalories
            assertTrue("نسبة الدهون خارج المدى: $fatShare", fatShare in 0.22..0.33)
        }
    }

    @Test fun `protein for obesity uses adjusted reference weight`() {
        val p = base.copy(weightKg = 120.0, heightCm = 170.0, targetWeightKg = 95.0, activityLevel = ActivityLevel.SEDENTARY)
        val ref = NutritionCalculator.referenceWeightKg(p.weightKg, p.heightCm)
        assertTrue("الوزن المرجعي يجب أن يكون أقل من الفعلي", ref in 70.0..100.0)
        val plan = NutritionCalculator.calculate(p)
        assertTrue("البروتين ${plan.proteinG} يجب ألا يُحسب على 120 كغ كاملة", plan.proteinG < 1.8 * p.weightKg * 0.9)
        assertTrue(plan.proteinG >= (ref * 1.2).toInt())
        // الوزن الطبيعي لا يتغير مرجعه
        assertEquals(70.0, NutritionCalculator.referenceWeightKg(70.0, 175.0), 0.001)
    }

    @Test fun `very low calorie target still yields at least 50g carbs`() {
        val p = UserProfile(gender = Gender.FEMALE, age = 60, heightCm = 145.0, weightKg = 45.0, targetWeightKg = 44.0,
            activityLevel = ActivityLevel.SEDENTARY, goal = Goal.LOSE, pace = Pace.FAST)
        val plan = NutritionCalculator.calculate(p)
        assertTrue(plan.carbsG >= 50)
        assertTrue(plan.proteinG >= 40)
        assertTrue(plan.fatG >= 20)
    }

    @Test fun `exercise calories use met formula`() {
        assertEquals(222, NutritionCalculator.exerciseCalories(6.0, 74.0, 30))
        assertEquals(1, NutritionCalculator.exerciseCalories(0.1, 40.0, 1))
    }

    @Test fun `minor note is added for users under 18`() {
        val plan = NutritionCalculator.calculate(base.copy(age = 16, goal = Goal.MAINTAIN))
        assertTrue(plan.notes.any { it.contains("18") })
        assertFalse(plan.notes.isEmpty())
    }
}
