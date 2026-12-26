package me.rn0x.qiwam.domain.body

import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.NutritionPlan
import me.rn0x.qiwam.domain.model.UserProfile
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class WeightForecast(
    val currentKg: Double,
    val targetKg: Double,
    val weeklyRateKg: Double,
    val estimatedDate: LocalDate?,
    val weeksRemaining: Double?,
    val projected30DaysKg: Double,
    val method: String,
    val message: String
)

data class ActivitySummary(
    val steps: Int,
    val distanceKm: Double,
    val activeMinutes: Int,
    val caloriesBurned: Int
)

object BodyAnalytics {

    const val STEPS_GOAL = 8000
    const val WEEKLY_WORKOUT_GOAL = 4

    fun distanceKm(steps: Int, heightCm: Double): Double =
        steps * 0.415 * heightCm / 100000.0

    fun stepCalories(steps: Int, weightKg: Double): Int =
        (steps * weightKg * 0.00045).roundToInt().coerceAtLeast(0)

    fun activitySummary(steps: Int, heightCm: Double, weightKg: Double, activeMinutesOverride: Int? = null): ActivitySummary {
        val safeSteps = steps.coerceAtLeast(0)
        return ActivitySummary(
            steps = safeSteps,
            distanceKm = distanceKm(safeSteps, heightCm),
            activeMinutes = activeMinutesOverride ?: (safeSteps / 100),
            caloriesBurned = stepCalories(safeSteps, weightKg)
        )
    }

    /**
     * انحدار خطي بسيط لآخر قياسات الوزن (آخر 14 قياساً على الأقل تاريخياً).
     * يعيد المعدل الأسبوعي (كغ/أسبوع) والإحداثيات للرسم.
     */
    fun linearTrend(points: List<Pair<LocalDate, Double>>): Pair<Double, Double>? {
        val clean = points.distinctBy { it.first }.sortedBy { it.first }
        if (clean.size < 2) return null
        val firstDate = clean.first().first
        val xs = clean.map { ChronoUnit.DAYS.between(firstDate, it.first).toDouble() }
        val ys = clean.map { it.second }
        val n = clean.size.toDouble()
        val meanX = xs.average()
        val meanY = ys.average()
        val denom = xs.sumOf { (it - meanX) * (it - meanX) }
        if (denom <= 0.0) return null
        val slope = xs.indices.sumOf { (xs[it] - meanX) * (ys[it] - meanY) } / denom
        val intercept = meanY - slope * meanX
        return slope to intercept
    }

    fun forecast(
        metrics: List<BodyMetric>,
        profile: UserProfile,
        plan: NutritionPlan,
        today: LocalDate = LocalDate.now()
    ): WeightForecast {
        val weightPoints = metrics.mapNotNull { m ->
            m.weightKg?.let { w ->
                runCatching { LocalDate.parse(m.date) }.getOrNull()?.let { d -> d to w }
            }
        }.groupBy { it.first }.map { it.value.last() }.sortedBy { it.first }.takeLast(30)

        val current = weightPoints.lastOrNull()?.second ?: profile.weightKg
        val target = profile.targetWeightKg
        val goal = plan.effectiveGoal
        val bmiValue = me.rn0x.qiwam.domain.nutrition.NutritionCalculator.bmi(current, profile.heightCm)

        val plannedWeekly = when (goal) {
            Goal.LOSE -> -plan.weeklyChangeKg
            Goal.GAIN -> plan.weeklyChangeKg
            Goal.MAINTAIN -> 0.0
        }

        // استخدم الاتجاه الفعلي فقط إذا كان هناك قياسان على الأقل بفارق 3 أيام أو أكثر ويتجه نحو الهدف
        val recent = weightPoints.filter { ChronoUnit.DAYS.between(it.first, today) in 0..60 }
        val trend = if (recent.size >= 2) linearTrend(recent) else null
        val spanDays = if (recent.size >= 2) ChronoUnit.DAYS.between(recent.first().first, recent.last().first) else 0
        val trendWeekly = trend?.first?.times(7.0)
        val useTrend = trendWeekly != null && spanDays >= 3 && when (goal) {
            Goal.LOSE -> trendWeekly < -0.05
            Goal.GAIN -> trendWeekly > 0.05
            Goal.MAINTAIN -> abs(trendWeekly) <= 0.5
        }

        val weeklyRate = if (useTrend) trendWeekly!! else plannedWeekly
        val towardsGoal = when (goal) {
            Goal.LOSE -> current > target
            Goal.GAIN -> current < target
            Goal.MAINTAIN -> false
        }
        val remainingKg = abs(current - target)

        val (estimatedDate, weeksRemaining) = if (goal != Goal.MAINTAIN && towardsGoal && abs(weeklyRate) > 0.02 && bmiValue >= 18.5) {
            val weeks = remainingKg / abs(weeklyRate)
            if (weeks > 260) null to null else {
                today.plusDays((weeks * 7).roundToLong()) to weeks
            }
        } else null to null

        val projected30 = if (goal == Goal.MAINTAIN) current
        else (current + weeklyRate * (30.0 / 7.0)).coerceAtLeast(35.0)

        val message = when {
            bmiValue < 18.5 -> "مؤشر كتلة الجسم أقل من 18.5 (نقص وزن)؛ لا يُنصح بخسارة وزن إضافية، والأفضل استشارة أخصائي تغذية لخطة زيادة صحية."
            goal == Goal.MAINTAIN && useTrend -> "وزنك مستقر بمعدل ${fmt(weeklyRate)} كغ أسبوعياً. حافظ على عاداتك."
            goal == Goal.MAINTAIN -> "هدفك الحفاظ على الوزن؛ استمر في التوازن بين الطعام والحركة."
            !towardsGoal -> if (goal == Goal.LOSE) "وزنك الحالي وصل هدفك بالفعل. يمكنك تحديث الهدف." else "وزنك الحالي وصل هدفك بالفعل."
            useTrend -> "بناءً على اتجاه قياساتك الفعلية (${fmt(weeklyRate)} كغ أسبوعياً)، المتوقع الوصول للهدف في ${estimatedDate?.let { arabicDate(it) } ?: "غير محدد"}."
            estimatedDate != null -> "بناءً على خطتك الحالية (${fmt(weeklyRate)} كغ أسبوعياً)، المتوقع الوصول للهدف في ${arabicDate(estimatedDate)}."
            else -> "أضف قياسين للوزن على مدى أيام قليلة للحصول على توقع أدق."
        }

        return WeightForecast(
            currentKg = current,
            targetKg = target,
            weeklyRateKg = weeklyRate,
            estimatedDate = estimatedDate,
            weeksRemaining = weeksRemaining,
            projected30DaysKg = projected30,
            method = if (useTrend) "اتجاه قياساتك الفعلية" else "خطة السعرات الحالية",
            message = message
        )
    }

    private fun fmt(value: Double): String = String.format(java.util.Locale.US, "%.2f", value)

    private fun arabicDate(date: LocalDate): String {
        val months = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
        return "${date.dayOfMonth} ${months[date.monthValue - 1]} ${date.year}"
    }

    /** متوسط آخر 7 أيام من النشاط اليومي */
    fun averageSteps(activities: List<DailyActivity>, days: Int = 7): Int {
        if (activities.isEmpty()) return 0
        return activities.takeLast(days).sumOf { it.steps } / max(1, minOf(days, activities.size))
    }
}
