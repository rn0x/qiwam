package me.rn0x.qiwam.domain.gamification

import me.rn0x.qiwam.domain.model.Achievement
import me.rn0x.qiwam.domain.model.GamificationState
import me.rn0x.qiwam.domain.model.WeeklyChallenge
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.min

data class DailyAggregate(
    val date: String,
    val mealsCount: Int = 0,
    val waterMl: Int = 0,
    val steps: Int = 0,
    val workoutCount: Int = 0,
    val bodyMetricCount: Int = 0,
    val hasPhoto: Boolean = false
)

data class GamificationInput(
    val daily: List<DailyAggregate>,
    val totalMeals: Int,
    val totalWorkouts: Int,
    val totalBodyMetrics: Int,
    val photosCount: Int,
    val planGenerated: Boolean,
    val userChatMessages: Int,
    val today: LocalDate = LocalDate.now()
)

object Gamification {

    private val levelThresholds = listOf(
        0 to "بداية الطريق",
        150 to "ناشئ",
        350 to "منتظم",
        650 to "ملتزم",
        1000 to "نشيط",
        1500 to "قوي",
        2200 to "محترف",
        3000 to "بطل",
        4000 to "أسطورة",
        5200 to "رمز قِوام"
    )

    fun calculateStreak(daily: List<DailyAggregate>, today: LocalDate = LocalDate.now()): Int {
        val activeDates = daily.filter { day ->
            day.mealsCount > 0 || day.waterMl >= 1000 || day.steps >= 3000 ||
                day.workoutCount > 0 || day.bodyMetricCount > 0
        }.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.toSet()
        if (activeDates.isEmpty()) return 0
        var cursor = if (today in activeDates) today else today.minusDays(1)
        if (cursor !in activeDates) return 0
        var streak = 0
        while (cursor in activeDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun activityPoints(daily: List<DailyAggregate>): Int = daily.sumOf { day ->
        var p = 0
        p += min(day.mealsCount, 5) * 8
        p += min(day.waterMl / 250, 16) * 2
        p += when {
            day.steps >= 8000 -> 30
            day.steps >= 4000 -> 20
            day.steps >= 2000 -> 10
            else -> 0
        }
        if (day.workoutCount > 0) p += 35
        if (day.bodyMetricCount > 0) p += 15
        if (day.mealsCount in 1..5 && day.waterMl >= 1500 && day.steps >= 4000) p += 10
        p
    }

    private fun levelFor(points: Int): Triple<Int, String, Pair<Int, Int>?> {
        var index = 0
        for (i in levelThresholds.indices) {
            if (points >= levelThresholds[i].first) index = i
        }
        val (start, title) = levelThresholds[index]
        val next = levelThresholds.getOrNull(index + 1)?.first
        return Triple(index, title, next?.let { start to it })
    }

    fun achievements(input: GamificationInput): List<Achievement> {
        val daily = input.daily
        val maxWater = daily.maxOfOrNull { it.waterMl } ?: 0
        val hydrationDays = daily.count { it.waterMl >= 2000 }
        val maxSteps = daily.maxOfOrNull { it.steps } ?: 0
        val totalSteps = daily.sumOf { it.steps }
        val workoutsInData = daily.sumOf { it.workoutCount }
        val workouts = maxOf(input.totalWorkouts, workoutsInData)
        val streak = calculateStreak(daily, input.today)

        return listOf(
            Achievement("first_meal", "أول وجبة", "سجّل أول وجبة لك في يوميات قِوام", "restaurant", input.totalMeals, 1, 10),
            Achievement("meals_25", "منتظم في الطعام", "سجّل 25 وجبة", "restaurant_menu", input.totalMeals, 25, 40),
            Achievement("meals_100", "خبير التغذية", "سجّل 100 وجبة", "dining", input.totalMeals, 100, 100),
            Achievement("water_day", "يوم مروي", "اشرب 2000 مل ماء في يوم واحد", "water_drop", maxWater, 2000, 20),
            Achievement("water_week", "أسبوع الترطيب", "اشرب 2000 مل في 5 أيام مختلفة", "local_drink", hydrationDays, 5, 60),
            Achievement("steps_10k", "عشرة آلاف خطوة", "حقق 10,000 خطوة في يوم واحد", "directions_walk", maxSteps, 10000, 30),
            Achievement("steps_100k", "مشّاء محترف", "اجمع 100,000 خطوة", "hiking", totalSteps, 100000, 100),
            Achievement("workout_first", "أول تمرين", "أكمل أول جلسة تمرين", "fitness_center", workouts, 1, 20),
            Achievement("workouts_10", "رياضي منتظم", "أكمل 10 جلسات تمرين", "sports_gymnastics", workouts, 10, 80),
            Achievement("body_first", "بداية المتابعة", "سجّل أول قياس للجسم", "monitor_weight", input.totalBodyMetrics, 1, 15),
            Achievement("body_5", "متتبع دقيق", "سجّل 5 قياسات للجسم", "straighten", input.totalBodyMetrics, 5, 40),
            Achievement("streak_3", "ثلاثة أيام متتالية", "حافظ على نشاطك 3 أيام متتالية", "local_fire_department", streak, 3, 30),
            Achievement("streak_7", "أسبوع بلا انقطاع", "حافظ على نشاطك 7 أيام متتالية", "whatshot", streak, 7, 70),
            Achievement("plan_generated", "خطة ذكية", "ولّد خطتك الغذائية المخصصة", "auto_awesome", if (input.planGenerated) 1 else 0, 1, 20),
            Achievement("coach_first", "سؤال جيد", "ابدأ محادثة مع المدرب الذكي", "psychology", input.userChatMessages, 1, 15),
            Achievement("photo_progress", "توثيق التحول", "أضف 3 صور لتقدمك", "photo_camera", input.photosCount, 3, 40)
        )
    }

    fun weeklyChallenges(input: GamificationInput): List<WeeklyChallenge> {
        val weekStart = input.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))
        val weekDays = input.daily.mapNotNull { day ->
            runCatching { LocalDate.parse(day.date) }.getOrNull()?.let { it to day }
        }.filter { (date, _) -> !date.isBefore(weekStart) && !date.isAfter(input.today) }
        val mealDays = weekDays.count { (_, d) -> d.mealsCount >= 3 }
        val waterDays = weekDays.count { (_, d) -> d.waterMl >= 2000 }
        val stepDays = weekDays.count { (_, d) -> d.steps >= 8000 }
        val workouts = weekDays.sumOf { it.second.workoutCount }
        val measures = weekDays.count { it.second.bodyMetricCount > 0 }
        return listOf(
            WeeklyChallenge("meals5", "أسبوع الالتزام", "سجّل 3 وجبات على الأقل في 5 أيام", "restaurant", mealDays, 5, 40, "يوم"),
            WeeklyChallenge("water4", "ترطيب يومي", "اشرب 2000 مل في 4 أيام", "water_drop", waterDays, 4, 30, "يوم"),
            WeeklyChallenge("steps3", "تحرّك أكثر", "حقق 8000 خطوة في 3 أيام", "directions_walk", stepDays, 3, 40, "يوم"),
            WeeklyChallenge("workouts3", "ثلاث تمارين", "أكمل 3 جلسات تمرين هذا الأسبوع", "fitness_center", workouts, 3, 50, "تمرين"),
            WeeklyChallenge("measure2", "راقب تقدمك", "سجّل قياس الجسم مرتين هذا الأسبوع", "monitor_weight", measures, 2, 25, "قياس")
        )
    }

    fun evaluate(input: GamificationInput): GamificationState {
        val ach = achievements(input)
        val challenges = weeklyChallenges(input)
        val activity = activityPoints(input.daily)
        val achievementPoints = ach.filter { it.unlocked }.sumOf { it.points }
        var points = activity + achievementPoints
        // مكافآت التحديات المكتملة هذا الأسبوع
        points += challenges.filter { it.completed }.sumOf { it.rewardPoints }
        val (levelIndex, title, range) = levelFor(points)
        val progress = if (range == null) 1f else {
            ((points - range.first).toFloat() / (range.second - range.first).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
        val toNext = range?.let { (it.second - points).coerceAtLeast(0) } ?: 0
        return GamificationState(
            points = points,
            level = levelIndex + 1,
            levelTitle = title,
            levelProgress = progress,
            pointsToNext = toNext,
            streak = calculateStreak(input.daily, input.today),
            achievements = ach,
            challenges = challenges,
            unlockedCount = ach.count { it.unlocked }
        )
    }
}
