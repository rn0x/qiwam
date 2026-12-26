package me.rn0x.qiwam.domain.body

import me.rn0x.qiwam.domain.model.DailyActivity
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * أهداف المشي اليومي والقيم المشتقة منها وفق بيانات المستخدم (خالص JVM — قابل للاختبار):
 * - الهدف اليومي للخطوات قابل للتعديل ويُخزَّن في الإعدادات (افتراضي 8,000).
 * - السعرات المتوقعة من المشي اليومي = خطوات الهدف × وزن المستخدم × 0.00045 (نفس معادلة BodyAnalytics).
 * - عكس المعادلة: كم خطوة/دقيقة مشي تلزم لحرق عدد سعرات معيّن حسب وزن المستخدم.
 */
object ActivityGoals {
    const val DEFAULT_STEP_GOAL = 8000
    const val MIN_STEP_GOAL = 1000
    const val MAX_STEP_GOAL = 50000
    const val WALK_STEPS_PER_MINUTE = 100
    val PRESETS = listOf(5000, 8000, 10000, 12000, 15000)

    fun normalizeGoal(raw: Int): Int = if (raw <= 0) DEFAULT_STEP_GOAL else raw.coerceIn(MIN_STEP_GOAL, MAX_STEP_GOAL)

    private fun safeWeight(weightKg: Double): Double = if (weightKg.isNaN() || weightKg <= 0.0) 75.0 else weightKg.coerceIn(30.0, 300.0)

    private fun safeHeight(heightCm: Double): Double = if (heightCm.isNaN() || heightCm <= 0.0) 170.0 else heightCm.coerceIn(100.0, 250.0)

    /** السعرات المتوقعة يومياً من المشي عند تحقيق هدف الخطوات حسب وزن المستخدم. */
    fun goalCalories(goalSteps: Int, weightKg: Double): Int =
        BodyAnalytics.stepCalories(normalizeGoal(goalSteps), safeWeight(weightKg))

    /** المسافة المتوقعة لهدف الخطوات حسب طول المستخدم. */
    fun goalDistanceKm(goalSteps: Int, heightCm: Double): Double =
        BodyAnalytics.distanceKm(normalizeGoal(goalSteps), safeHeight(heightCm))

    /** دقائق المشي المتوقعة لهدف الخطوات (~100 خطوة/دقيقة). */
    fun goalMinutes(goalSteps: Int): Int = (normalizeGoal(goalSteps) / WALK_STEPS_PER_MINUTE).coerceAtLeast(1)

    /** عدد الخطوات اللازمة لحرق عدد سعرات معيّن بالمشي حسب وزن المستخدم. */
    fun stepsForCalories(calories: Int, weightKg: Double): Int {
        if (calories <= 0) return 0
        return (calories / (safeWeight(weightKg) * 0.00045)).roundToInt().coerceAtLeast(1)
    }

    /** دقائق المشي اللازمة لحرق عدد سعرات معيّن (~100 خطوة/دقيقة). */
    fun minutesForCalories(calories: Int, weightKg: Double): Int =
        (stepsForCalories(calories, weightKg) / WALK_STEPS_PER_MINUTE).coerceAtLeast(1)
}

/** يوم واحد من النشاط مع هدف الخطوات وقت العرض. */
data class DayActivityPoint(
    val date: LocalDate,
    val dateKey: String,
    val steps: Int,
    val distanceKm: Double,
    val activeMinutes: Int,
    val caloriesBurned: Int,
    val source: String,
    val goal: Int
) {
    val progress: Float get() = if (goal <= 0) 0f else (steps.toFloat() / goal).coerceIn(0f, 1f)
    val achieved: Boolean get() = goal > 0 && steps >= goal
    val remainingSteps: Int get() = (goal - steps).coerceAtLeast(0)
    val hasActivity: Boolean get() = steps > 0 || (source.isNotBlank() && source != "none")
    val progressPercent: Int get() = ((steps.toDouble() / goal.coerceAtLeast(1)) * 100.0).toInt().coerceAtLeast(if (steps > 0) 1 else 0)
}

/** ملخص فترة (7/14/30 يوماً) للعرض في البطاقات والرسوم. */
data class ActivityPeriodSummary(
    val days: Int,
    val totalSteps: Int,
    val totalCalories: Int,
    val totalDistanceKm: Double,
    val totalActiveMinutes: Int,
    val averageSteps: Int,
    val averageCalories: Int,
    val goalDays: Int,
    val bestDay: DayActivityPoint?,
    val streakDays: Int,
    val goal: Int
)

/** حسابات سجل النشاط والخطوات — كلها حتمية وقابلة للاختبار. */
object ActivityInsights {

    fun sourceLabel(source: String): String = when (source) {
        "sensor" -> "حساس الجهاز"
        "manual" -> "تسجيل يدوي"
        "health" -> "Health Connect"
        "none" -> "لم يبدأ التتبع"
        else -> "مصدر آخر"
    }

    /**
     * يحوّل سجل يوم ما إلى نقطة عرض. تعتمد القيم المحفوظة إن وُجدت،
     * وإلا تُحسب من الملف الشخصي (يدعم السجلات القديمة التي حُفظت خطواتها بلا سعرات).
     */
    fun pointFor(activity: DailyActivity?, date: LocalDate, goal: Int, heightCm: Double, weightKg: Double): DayActivityPoint {
        val g = ActivityGoals.normalizeGoal(goal)
        if (activity == null || activity.steps <= 0) {
            return DayActivityPoint(date, date.toString(), 0, 0.0, 0, 0, activity?.source ?: "none", g)
        }
        val steps = activity.steps.coerceAtLeast(0)
        val h = if (heightCm > 0.0) heightCm else 170.0
        val w = if (weightKg > 0.0) weightKg else 75.0
        val fallback = BodyAnalytics.activitySummary(steps, h, w)
        return DayActivityPoint(
            date = date, dateKey = date.toString(), steps = steps,
            distanceKm = if (activity.distanceKm > 0.0) activity.distanceKm else fallback.distanceKm,
            activeMinutes = if (activity.activeMinutes > 0) activity.activeMinutes else fallback.activeMinutes,
            caloriesBurned = if (activity.caloriesBurned > 0) activity.caloriesBurned else fallback.caloriesBurned,
            source = activity.source.ifBlank { "none" }, goal = g
        )
    }

    /** سلسلة الأيام المنتهية بـ endDate (الأقدم أولاً) بعدد days كحد أقصى 90 — لتغذية الرسوم. */
    fun series(
        activities: List<DailyActivity>, endDate: LocalDate, days: Int, goal: Int,
        heightCm: Double = 170.0, weightKg: Double = 75.0
    ): List<DayActivityPoint> {
        val map = activities.associateBy { it.date }
        val count = days.coerceIn(1, 90)
        return (count - 1 downTo 0).map { back ->
            val date = endDate.minusDays(back.toLong())
            pointFor(map[date.toString()], date, goal, heightCm, weightKg)
        }
    }

    /** سجل النشاط الكامل (الأيام التي فيها نشاط أو مصدر مسجَّل) — الأحدث أولاً. */
    fun history(
        activities: List<DailyActivity>, goal: Int,
        heightCm: Double = 170.0, weightKg: Double = 75.0
    ): List<DayActivityPoint> =
        activities.asSequence()
            .filter { it.steps > 0 || (it.source.isNotBlank() && it.source != "none") }
            .mapNotNull { a -> runCatching { LocalDate.parse(a.date) }.getOrNull()?.let { d -> pointFor(a, d, goal, heightCm, weightKg) } }
            .sortedByDescending { it.date }
            .toList()

    /** ملخص الفترة: المجاميع والمتوسطات وأيام تحقيق الهدف وأفضل يوم وسلسلة الهدف. */
    fun summarize(
        series: List<DayActivityPoint>, activities: List<DailyActivity>, goal: Int, today: LocalDate
    ): ActivityPeriodSummary {
        val g = ActivityGoals.normalizeGoal(goal)
        val count = series.size.coerceAtLeast(1)
        val totalSteps = series.sumOf { it.steps }
        val totalCalories = series.sumOf { it.caloriesBurned }
        return ActivityPeriodSummary(
            days = series.size,
            totalSteps = totalSteps,
            totalCalories = totalCalories,
            totalDistanceKm = series.sumOf { it.distanceKm },
            totalActiveMinutes = series.sumOf { it.activeMinutes },
            averageSteps = (totalSteps.toDouble() / count).roundToInt(),
            averageCalories = (totalCalories.toDouble() / count).roundToInt(),
            goalDays = series.count { it.achieved },
            bestDay = series.filter { it.steps > 0 }.maxByOrNull { it.steps },
            streakDays = goalStreak(activities, g, today),
            goal = g
        )
    }

    /** عدد الأيام المتتالية التي تحقق فيها هدف الخطوات (اليوم إن تحقق، وإلا يُبدأ من أمس). */
    fun goalStreak(activities: List<DailyActivity>, goal: Int, today: LocalDate): Int {
        val g = ActivityGoals.normalizeGoal(goal)
        val byDate = activities.associate { it.date to it.steps }
        var cursor = if ((byDate[today.toString()] ?: 0) >= g) today else today.minusDays(1)
        var streak = 0
        while ((byDate[cursor.toString()] ?: 0) >= g) {
            streak++
            cursor = cursor.minusDays(1)
            if (streak >= 3650) break
        }
        return streak
    }

    /** نسبة التغيّر بين مجموع فترة وفترة سابقة؛ null عند غياب بيانات سابقة للمقارنة. */
    fun periodDeltaPercent(currentTotal: Int, previousTotal: Int): Int? {
        if (previousTotal <= 0) return null
        return ((currentTotal - previousTotal).toDouble() / previousTotal * 100.0).roundToInt()
    }
}
