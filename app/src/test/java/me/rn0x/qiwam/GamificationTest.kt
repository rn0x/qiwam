package me.rn0x.qiwam

import me.rn0x.qiwam.domain.gamification.DailyAggregate
import me.rn0x.qiwam.domain.gamification.Gamification
import me.rn0x.qiwam.domain.gamification.GamificationInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GamificationTest {

    private val today = LocalDate.of(2026, 12, 18) // الجمعة

    private fun daily(date: LocalDate, meals: Int = 0, water: Int = 0, steps: Int = 0, workouts: Int = 0, body: Int = 0) =
        DailyAggregate(date = date.toString(), mealsCount = meals, waterMl = water, steps = steps, workoutCount = workouts, bodyMetricCount = body)

    @Test fun `streak counts consecutive active days ending today`() {
        val daily = listOf(
            daily(today, meals = 2), daily(today.minusDays(1), water = 1500),
            daily(today.minusDays(2), steps = 5000), daily(today.minusDays(3), workouts = 1),
            daily(today.minusDays(5), meals = 1), daily(today.minusDays(4))
        )
        assertEquals(4, Gamification.calculateStreak(daily, today))
    }

    @Test fun `streak survives if today not yet active and counts through yesterday`() {
        val daily = listOf(daily(today.minusDays(1), meals = 1), daily(today.minusDays(2), meals = 1), daily(today.minusDays(3), meals = 1))
        assertEquals(3, Gamification.calculateStreak(daily, today))
    }

    @Test fun `streak is zero for empty or stale activity`() {
        assertEquals(0, Gamification.calculateStreak(emptyList(), today))
        assertEquals(0, Gamification.calculateStreak(listOf(daily(today.minusDays(2), meals = 2)), today))
    }

    @Test fun `activity points reward logging and stay bounded`() {
        val p = Gamification.activityPoints(listOf(daily(today, meals = 4, water = 3000, steps = 10000, workouts = 1, body = 1)))
        assertEquals(32 + 24 + 30 + 35 + 15 + 10, p)
        val zero = Gamification.activityPoints(listOf(daily(today)))
        assertEquals(0, zero)
    }

    @Test fun `achievements unlock based on real progress`() {
        val input = GamificationInput(
            daily = listOf(daily(today, meals = 3, water = 2250, steps = 12000)),
            totalMeals = 25, totalWorkouts = 1, totalBodyMetrics = 1, photosCount = 0,
            planGenerated = true, userChatMessages = 1, today = today
        )
        val state = Gamification.evaluate(input)
        val byId = state.achievements.associateBy { it.id }
        assertTrue(byId.getValue("first_meal").unlocked)
        assertTrue(byId.getValue("meals_25").unlocked)
        assertFalse(byId.getValue("meals_100").unlocked)
        assertTrue(byId.getValue("water_day").unlocked)
        assertTrue(byId.getValue("steps_10k").unlocked)
        assertTrue(byId.getValue("workout_first").unlocked)
        assertTrue(byId.getValue("plan_generated").unlocked)
        assertTrue(byId.getValue("coach_first").unlocked)
        assertFalse(byId.getValue("streak_3").unlocked)
        assertEquals(16, state.achievements.size)
        assertTrue(state.points > 100)
        assertTrue(state.level >= 1)
        assertTrue(state.levelProgress in 0f..1f)
    }

    @Test fun `weekly challenges aggregate within saturday-to-friday week`() {
        // الأسبوع يبدأ السبت 12 ديسمبر 2026
        val saturday = LocalDate.of(2026, 12, 12)
        val daily = listOf(
            daily(saturday, meals = 3, water = 2100, steps = 8500),
            daily(saturday.plusDays(1), meals = 4, water = 2000, steps = 9000, workouts = 1, body = 1),
            daily(saturday.plusDays(2), meals = 3, water = 2500, steps = 3000, workouts = 1),
            daily(saturday.plusDays(3), meals = 2, water = 1000, steps = 8200),
            daily(saturday.plusDays(5), meals = 3, water = 2000, steps = 8100, workouts = 1),
            // يوم من الأسبوع السابق يجب ألا يُحسب
            daily(saturday.minusDays(2), meals = 3, water = 3000, steps = 12000, workouts = 2)
        )
        val input = GamificationInput(daily, 19, 5, 2, 0, true, 1, today)
        val challenges = Gamification.weeklyChallenges(input).associateBy { it.id }
        assertEquals(4, challenges.getValue("meals5").progress)
        assertEquals(5, challenges.getValue("meals5").target)
        assertTrue(challenges.getValue("water4").completed)
        assertTrue(challenges.getValue("steps3").completed)
        assertTrue(challenges.getValue("workouts3").completed)
        assertEquals(1, challenges.getValue("measure2").progress)
    }
}
