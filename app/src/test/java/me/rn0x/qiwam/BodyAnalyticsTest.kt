package me.rn0x.qiwam

import me.rn0x.qiwam.domain.body.BodyAnalytics
import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BodyAnalyticsTest {

    private val profile = UserProfile(
        name = "ريم", gender = Gender.FEMALE, age = 30, heightCm = 165.0, weightKg = 80.0,
        targetWeightKg = 70.0, activityLevel = ActivityLevel.LIGHT, goal = Goal.LOSE, pace = Pace.MODERATE
    )

    @Test fun `step distance and calories match formulas`() {
        assertEquals(0.68475, BodyAnalytics.distanceKm(1000, 165.0), 0.0001)
        assertEquals(36, BodyAnalytics.stepCalories(1000, 80.0))
        val summary = BodyAnalytics.activitySummary(10000, 165.0, 80.0)
        assertEquals(10000, summary.steps)
        assertEquals(6.8475, summary.distanceKm, 0.001)
        assertEquals(100, summary.activeMinutes)
        assertEquals(360, summary.caloriesBurned)
    }

    @Test fun `linear trend computes slope and intercept`() {
        val start = LocalDate.of(2026, 12, 1)
        val pts = listOf(start to 80.0, start.plusDays(7) to 79.5, start.plusDays(14) to 79.0)
        val (slope, _) = BodyAnalytics.linearTrend(pts)!!
        assertEquals(-1.0 / 14.0, slope, 1e-6)
        assertNull(BodyAnalytics.linearTrend(listOf(start to 80.0)))
    }

    @Test fun `forecast without metrics uses plan rate and predicts target date`() {
        val plan = NutritionCalculator.calculate(profile, LocalDate.of(2026, 12, 18))
        val f = BodyAnalytics.forecast(emptyList(), profile, plan, LocalDate.of(2026, 12, 18))
        assertEquals(80.0, f.currentKg, 0.01)
        assertEquals(-plan.weeklyChangeKg, f.weeklyRateKg, 0.001)
        assertNotNull(f.estimatedDate)
        assertTrue(f.method.contains("خطة"))
        assertTrue(f.weeksRemaining!! > 10)
    }

    @Test fun `forecast uses real trend when losing toward goal`() {
        val today = LocalDate.of(2026, 12, 18)
        val metrics = listOf(
            BodyMetric(date = "2026-11-20", weightKg = 81.0),
            BodyMetric(date = "2026-11-27", weightKg = 80.4),
            BodyMetric(date = "2026-12-04", weightKg = 79.8),
            BodyMetric(date = "2026-12-11", weightKg = 79.2)
        )
        val plan = NutritionCalculator.calculate(profile.copy(weightKg = 79.2), today)
        val f = BodyAnalytics.forecast(metrics, profile.copy(weightKg = 79.2), plan, today)
        assertEquals(79.2, f.currentKg, 0.01)
        assertTrue("يجب استخدام اتجاه القياسات الفعلية", f.method.contains("قياساتك"))
        assertEquals(-0.6, f.weeklyRateKg, 0.05)
        assertNotNull(f.estimatedDate)
    }

    @Test fun `forecast does not recommend loss for underweight bmi below 18_5`() {
        val today = LocalDate.of(2026, 12, 18)
        val p = profile.copy(weightKg = 46.0, targetWeightKg = 42.0, heightCm = 170.0)
        val plan = NutritionCalculator.calculate(p, today)
        val metrics = listOf(
            BodyMetric(date = "2026-12-01", weightKg = 46.5),
            BodyMetric(date = "2026-12-10", weightKg = 46.0),
            BodyMetric(date = "2026-12-18", weightKg = 45.6)
        )
        val f = BodyAnalytics.forecast(metrics, p, plan, today)
        assertNull(f.estimatedDate)
        assertTrue(f.message.contains("18.5"))
    }

    @Test fun `forecast keeps last weight of same day`() {
        val today = LocalDate.of(2026, 12, 18)
        val metrics = listOf(
            BodyMetric(date = "2026-12-10", weightKg = 80.0, createdAt = 1),
            BodyMetric(date = "2026-12-10", weightKg = 79.5, createdAt = 2),
            BodyMetric(date = "2026-12-17", weightKg = 79.0, createdAt = 3)
        )
        val plan = NutritionCalculator.calculate(profile, today)
        val f = BodyAnalytics.forecast(metrics, profile, plan, today)
        assertEquals(79.0, f.currentKg, 0.01)
    }

    @Test fun `maintain goal forecasts stable weight`() {
        val today = LocalDate.of(2026, 12, 18)
        val p = profile.copy(goal = Goal.MAINTAIN, weightKg = 70.0, targetWeightKg = 70.0)
        val plan = NutritionCalculator.calculate(p, today)
        val f = BodyAnalytics.forecast(emptyList(), p, plan, today)
        assertEquals(0.0, f.weeklyRateKg, 0.001)
        assertEquals(70.0, f.projected30DaysKg, 0.01)
        assertNull(f.estimatedDate)
    }
}
