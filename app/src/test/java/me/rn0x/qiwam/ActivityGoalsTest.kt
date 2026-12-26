package me.rn0x.qiwam

import me.rn0x.qiwam.domain.body.ActivityGoals
import me.rn0x.qiwam.domain.body.ActivityInsights
import me.rn0x.qiwam.domain.model.DailyActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ActivityGoalsTest {

    private val today = LocalDate.of(2026, 12, 25)

    @Test fun `normalizeGoal uses default for non-positive and clamps range`() {
        assertEquals(8000, ActivityGoals.normalizeGoal(0))
        assertEquals(8000, ActivityGoals.normalizeGoal(-50))
        assertEquals(1000, ActivityGoals.normalizeGoal(10))
        assertEquals(50000, ActivityGoals.normalizeGoal(999999))
        assertEquals(12000, ActivityGoals.normalizeGoal(12000))
    }

    @Test fun `goal calories match user weight formula`() {
        // 8000 × 80 × 0.00045 = 288
        assertEquals(288, ActivityGoals.goalCalories(8000, 80.0))
        // 8000 × 85 × 0.00045 = 306
        assertEquals(306, ActivityGoals.goalCalories(8000, 85.0))
        // 10000 × 70 × 0.00045 = 315
        assertEquals(315, ActivityGoals.goalCalories(10000, 70.0))
    }

    @Test fun `goal calories fall back to safe weight when weight invalid`() {
        // وزن غير صالح → 75 كغ: 8000 × 75 × 0.00045 = 270
        assertEquals(270, ActivityGoals.goalCalories(8000, 0.0))
        assertEquals(270, ActivityGoals.goalCalories(8000, -10.0))
        assertEquals(270, ActivityGoals.goalCalories(8000, Double.NaN))
    }

    @Test fun `goal distance and minutes derive from height and step goal`() {
        assertEquals(5.644, ActivityGoals.goalDistanceKm(8000, 170.0), 0.0001)
        assertEquals(80, ActivityGoals.goalMinutes(8000))
        assertEquals(100, ActivityGoals.goalMinutes(10000))
        assertEquals(10, ActivityGoals.goalMinutes(10)) // يُطبَّع للحد الأدنى 1000 → 10 دقائق
    }

    @Test fun `steps for calories is inverse of burn formula`() {
        // 300 / (80 × 0.00045) = 8333.33 → 8333
        assertEquals(8333, ActivityGoals.stepsForCalories(300, 80.0))
        assertEquals(0, ActivityGoals.stepsForCalories(0, 80.0))
        assertEquals(0, ActivityGoals.stepsForCalories(-100, 80.0))
        assertEquals(83, ActivityGoals.minutesForCalories(300, 80.0))
    }

    @Test fun `goal streak counts consecutive achieved days including today`() {
        val activities = listOf(
            DailyActivity(date = today.toString(), steps = 9000),
            DailyActivity(date = today.minusDays(1).toString(), steps = 8000),
            DailyActivity(date = today.minusDays(2).toString(), steps = 8500),
            DailyActivity(date = today.minusDays(3).toString(), steps = 3000),
            DailyActivity(date = today.minusDays(5).toString(), steps = 12000)
        )
        assertEquals(3, ActivityInsights.goalStreak(activities, 8000, today))
    }

    @Test fun `goal streak starts yesterday when today not yet achieved`() {
        val activities = listOf(
            DailyActivity(date = today.minusDays(1).toString(), steps = 8000),
            DailyActivity(date = today.minusDays(2).toString(), steps = 9000),
            DailyActivity(date = today.minusDays(3).toString(), steps = 1000)
        )
        assertEquals(2, ActivityInsights.goalStreak(activities, 8000, today))
        assertEquals(0, ActivityInsights.goalStreak(emptyList(), 8000, today))
    }

    @Test fun `series fills missing days oldest first with zeros`() {
        val activities = listOf(
            DailyActivity(date = today.toString(), steps = 5000, distanceKm = 3.0, activeMinutes = 50, caloriesBurned = 180, source = "sensor"),
            DailyActivity(date = today.minusDays(2).toString(), steps = 9000, distanceKm = 5.4, activeMinutes = 90, caloriesBurned = 324, source = "sensor")
        )
        val series = ActivityInsights.series(activities, today, 7, 8000, 170.0, 80.0)
        assertEquals(7, series.size)
        assertEquals(today.minusDays(6), series.first().date)
        assertEquals(today, series.last().date)
        assertEquals(0, series.first().steps)
        assertEquals(9000, series[4].steps)
        assertTrue(series[4].achieved)
        assertEquals(5000, series.last().steps)
        assertFalse(series.last().achieved)
        assertEquals(3000, series.last().remainingSteps)
    }

    @Test fun `pointFor recomputes missing stored values from profile`() {
        val a = DailyActivity(date = today.toString(), steps = 1000, source = "sensor")
        val p = ActivityInsights.pointFor(a, today, 8000, 165.0, 80.0)
        assertEquals(1000, p.steps)
        assertEquals(0.68475, p.distanceKm, 0.0001)
        assertEquals(10, p.activeMinutes)
        assertEquals(36, p.caloriesBurned)
        assertEquals(0.125f, p.progress, 0.001f)
        assertEquals(7000, p.remainingSteps)
        assertFalse(p.achieved)
        assertEquals(12, p.progressPercent) // 12.5% → 12
    }

    @Test fun `pointFor keeps stored values when present`() {
        val a = DailyActivity(date = today.toString(), steps = 10000, distanceKm = 7.1, activeMinutes = 95, caloriesBurned = 400, source = "sensor")
        val p = ActivityInsights.pointFor(a, today, 8000, 170.0, 80.0)
        assertEquals(7.1, p.distanceKm, 0.0001)
        assertEquals(95, p.activeMinutes)
        assertEquals(400, p.caloriesBurned)
        assertTrue(p.achieved)
        assertEquals(0, p.remainingSteps)
        assertEquals(1f, p.progress, 0.001f)
        assertEquals(125, p.progressPercent)
    }

    @Test fun `pointFor handles missing activity and non-positive steps`() {
        val none = ActivityInsights.pointFor(null, today, 8000, 170.0, 80.0)
        assertEquals(0, none.steps)
        assertEquals("none", none.source)
        assertFalse(none.hasActivity)
        val zero = ActivityInsights.pointFor(DailyActivity(date = today.toString(), steps = 0, source = "manual"), today, 8000, 170.0, 80.0)
        assertEquals(0, zero.steps)
        assertEquals("manual", zero.source)
        assertTrue(zero.hasActivity)
    }

    @Test fun `history filters empty days and sorts newest first`() {
        val activities = listOf(
            DailyActivity(date = today.minusDays(3).toString(), steps = 0, source = "none"),
            DailyActivity(date = today.minusDays(2).toString(), steps = 4200, source = "sensor"),
            DailyActivity(date = today.minusDays(1).toString(), steps = 0, source = "manual"),
            DailyActivity(date = today.toString(), steps = 9100, source = "sensor")
        )
        val history = ActivityInsights.history(activities, 8000, 170.0, 80.0)
        assertEquals(3, history.size)
        assertEquals(today, history.first().date)
        assertEquals(today.minusDays(2), history.last().date)
        assertTrue(history.first().achieved)
    }

    @Test fun `summarize computes totals averages goal days and best day`() {
        val activities = listOf(
            DailyActivity(date = today.toString(), steps = 10000, caloriesBurned = 360, distanceKm = 6.8, activeMinutes = 100, source = "sensor"),
            DailyActivity(date = today.minusDays(1).toString(), steps = 4000, caloriesBurned = 144, distanceKm = 2.7, activeMinutes = 40, source = "sensor"),
            DailyActivity(date = today.minusDays(2).toString(), steps = 8500, caloriesBurned = 306, distanceKm = 5.8, activeMinutes = 85, source = "sensor")
        )
        val series = ActivityInsights.series(activities, today, 3, 8000, 170.0, 80.0)
        val summary = ActivityInsights.summarize(series, activities, 8000, today)
        assertEquals(3, summary.days)
        assertEquals(22500, summary.totalSteps)
        assertEquals(7500, summary.averageSteps)
        assertEquals(810, summary.totalCalories)
        assertEquals(270, summary.averageCalories)
        assertEquals(2, summary.goalDays)
        assertEquals(1, summary.streakDays) // اليوم محقق لكن أمس لم يحقق الهدف → سلسلة يوم واحد
        assertNotNull(summary.bestDay)
        assertEquals(10000, summary.bestDay!!.steps)
        assertEquals(today, summary.bestDay!!.date)
    }

    @Test fun `summarize with empty activity does not divide by zero`() {
        val series = ActivityInsights.series(emptyList(), today, 7, 8000, 170.0, 80.0)
        val summary = ActivityInsights.summarize(series, emptyList(), 8000, today)
        assertEquals(0, summary.totalSteps)
        assertEquals(0, summary.averageSteps)
        assertEquals(0, summary.goalDays)
        assertNull(summary.bestDay)
        assertEquals(0, summary.streakDays)
    }

    @Test fun `period delta percent compares current to previous period`() {
        assertNull(ActivityInsights.periodDeltaPercent(5000, 0))
        assertEquals(50, ActivityInsights.periodDeltaPercent(15000, 10000))
        assertEquals(-25, ActivityInsights.periodDeltaPercent(7500, 10000))
        assertEquals(0, ActivityInsights.periodDeltaPercent(10000, 10000))
    }

    @Test fun `source labels are arabic`() {
        assertEquals("حساس الجهاز", ActivityInsights.sourceLabel("sensor"))
        assertEquals("تسجيل يدوي", ActivityInsights.sourceLabel("manual"))
        assertEquals("Health Connect", ActivityInsights.sourceLabel("health"))
        assertEquals("لم يبدأ التتبع", ActivityInsights.sourceLabel("none"))
        assertEquals("مصدر آخر", ActivityInsights.sourceLabel("other"))
    }
}
