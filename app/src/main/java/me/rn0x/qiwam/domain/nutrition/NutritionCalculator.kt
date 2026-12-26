package me.rn0x.qiwam.domain.nutrition

import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.NutritionPlan
import me.rn0x.qiwam.domain.model.UserProfile
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * حاسبة السعرات والماكروز — معادلات Mifflin-St Jeor وقواعد آمنة.
 * Kotlin خالص وقابل للاختبار بدون Android.
 */
object NutritionCalculator {

    fun bmr(gender: Gender, weightKg: Double, heightCm: Double, age: Int): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * age
        return max(0.0, base + if (gender == Gender.MALE) 5.0 else -161.0)
    }

    fun tdee(bmr: Double, level: ActivityLevel): Double = bmr * level.factor

    fun bmi(weightKg: Double, heightCm: Double): Double {
        if (heightCm <= 0.0) return 0.0
        val m = heightCm / 100.0
        return weightKg / (m * m)
    }

    fun bmiLabel(bmi: Double): String = when {
        bmi < 18.5 -> "نقص وزن"
        bmi < 25.0 -> "وزن مثالي"
        bmi < 30.0 -> "زيادة وزن"
        else -> "سمنة"
    }

    fun calculate(profile: UserProfile, today: LocalDate = LocalDate.now()): NutritionPlan {
        val bmr = bmr(profile.gender, profile.weightKg, profile.heightCm, profile.age)
        val tdee = tdee(bmr, profile.activityLevel)
        val bmiValue = bmi(profile.weightKg, profile.heightCm)
        val notes = mutableListOf<String>()

        val effectiveGoal = if (profile.goal == Goal.LOSE && bmiValue < 18.5) {
            notes += "مؤشر كتلة الجسم أقل من 18.5، لذا لا يُنصح بخسارة الوزن؛ تم ضبط الخطة على الحفاظ على الوزن."
            Goal.MAINTAIN
        } else profile.goal

        // العجز/الفائض المطلوب حسب الوتيرة
        val rawDelta = when (effectiveGoal) {
            Goal.LOSE -> profile.pace.weeklyKg * 7700.0 / 7.0
            Goal.GAIN -> when (profile.pace) {
                me.rn0x.qiwam.domain.model.Pace.GENTLE -> 200.0
                me.rn0x.qiwam.domain.model.Pace.MODERATE -> 300.0
                me.rn0x.qiwam.domain.model.Pace.FAST -> 400.0
            }
            Goal.MAINTAIN -> 0.0
        }

        var kcal = when (effectiveGoal) {
            Goal.LOSE -> tdee - rawDelta
            Goal.GAIN -> tdee + rawDelta
            Goal.MAINTAIN -> tdee
        }
        val floor = if (profile.gender == Gender.MALE) 1500.0 else 1200.0
        if (effectiveGoal == Goal.LOSE && kcal < floor) {
            kcal = floor
            notes += "تم تثبيت الحد الأدنى الآمن للسعرات (${floor.roundToInt()} سعرة)؛ الزيادة في النشاط أفضل من خفض الطعام أكثر."
        }
        if (effectiveGoal == Goal.LOSE) {
            val maxDeficit = tdee * 0.25
            if (tdee - kcal > maxDeficit) {
                kcal = tdee - maxDeficit
                notes += "تم تحديد العجز بحد أقصى 25% من احتياجك اليومي للحفاظ على الطاقة والعضلات."
            }
        }
        kcal = max(kcal, floor)
        val targetCalories = kcal.roundToInt().coerceAtLeast(1000)
        val delta = (tdee - targetCalories).roundToInt()

        // البروتين 1.2–1.5 غ/كغ مرجعي للخسارة (يتقاطع مع 25–30% من السعرات)،
        // 1.2 للمحافظة، 1.8 للتضخيم (المدى العلمي 1.6–2.2)، على الوزن المرجعي:
        // الوزن الفعلي عند الوزن الطبيعي/الزيادة البسيطة، ووزن مُعدّل (IBW + 40% من الزائد)
        // عند السمنة (BMI ≥ 30) لأن الوزن الفعلي يبالغ في تقدير الاحتياج.
        val proteinPerKg = when (effectiveGoal) {
            Goal.LOSE -> 1.5
            Goal.GAIN -> 1.8
            Goal.MAINTAIN -> 1.2
        }
        val weightBasis = referenceWeightKg(profile.weightKg, profile.heightCm)
        val maxProteinFromCalories = (targetCalories * 0.35 / 4.0).roundToInt()
        val proteinCap = maxOf(maxProteinFromCalories, 40)
        val proteinG = (weightBasis * proteinPerKg).roundToInt()
            .coerceAtMost(proteinCap)
            .coerceAtLeast(40)

        // الدهون 27% من السعرات (ضمن 25–30%) مع حد أدنى 0.7 غ/كغ من الوزن المرجعي
        val fatMax = (targetCalories * 0.30 / 9.0).roundToInt()
        val fatMin = (weightBasis * 0.7).roundToInt()
        val fatBase = (targetCalories * 0.27 / 9.0).roundToInt()
            .coerceIn(minOf(fatMin, fatMax), fatMax)
            .coerceAtLeast(20)

        // الكارب = الباقي بعد البروتين والدهون، ثم موازنة دقيقة مع السعرات
        val macros = balanceCarbsAndFat(
            targetCalories, proteinG, fatBase, minCarbs = 50, minFat = minOf(fatMin, fatMax)
        )
        val carbsG = macros.first
        val fatG = macros.second

        val fiberG = if (profile.gender == Gender.FEMALE) 25 else 32
        val waterMl = baselineWaterMl(profile.weightKg, profile.heightCm, profile.activityLevel)

        val weeklyChangeKg = when (effectiveGoal) {
            Goal.MAINTAIN -> 0.0
            else -> abs(tdee - targetCalories) * 7.0 / 7700.0
        }
        val diffToTarget = abs(profile.weightKg - profile.targetWeightKg)
        val needsDirection = when (effectiveGoal) {
            Goal.LOSE -> profile.weightKg > profile.targetWeightKg
            Goal.GAIN -> profile.weightKg < profile.targetWeightKg
            Goal.MAINTAIN -> false
        }
        val weeks: Double? = if (effectiveGoal != Goal.MAINTAIN && needsDirection && weeklyChangeKg > 0.01) {
            diffToTarget / weeklyChangeKg
        } else null
        val targetDate = weeks?.let { today.plusDays((it * 7.0).roundToLong()) }

        when (effectiveGoal) {
            Goal.LOSE -> notes += "خسارة متوقعة حوالي ${String.format(Locale.US, "%.2f", weeklyChangeKg)} كغ أسبوعياً بنظام غذائي متوازن ونشاط منتظم."
            Goal.GAIN -> notes += "زيادة متوقعة حوالي ${String.format(Locale.US, "%.2f", weeklyChangeKg)} كغ أسبوعياً مع تدريب مقاومة كافٍ وراحة."
            Goal.MAINTAIN -> notes += "خطة متوازنة للحفاظ على وزنك مع تحسين تركيب الجسم."
        }
        if (profile.weightKg <= profile.targetWeightKg && effectiveGoal == Goal.LOSE) {
            notes += "وزنك الحالي أقل من أو يساوي هدفك؛ يمكنك تعديل الهدف من الإعدادات."
        }
        if (profile.age < 18) {
            notes += "أنت أصغر من 18 عاماً؛ يُفضّل استشارة طبيب أو أخصائي تغذية قبل اتباع أي خطة."
        }

        return NutritionPlan(
            bmr = bmr.roundToInt(),
            tdee = tdee.roundToInt(),
            targetCalories = targetCalories,
            calorieDelta = delta,
            effectiveGoal = effectiveGoal,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            fiberG = fiberG,
            waterMl = waterMl,
            weeklyChangeKg = weeklyChangeKg,
            weeksToGoal = weeks,
            targetDate = targetDate,
            bmi = bmiValue,
            bmiLabel = bmiLabel(bmiValue),
            notes = notes
        )
    }

    /**
     * الوزن المرجعي لحساب البروتين والدهون:
     * الوزن الفعلي للوزن الطبيعي/الزيادة البسيطة، ووزن مُعدّل (وزن مثالي + 40% من الزائد)
     * عند السمنة (BMI ≥ 30) وفق ممارسات الحساب السريري.
     */
    fun referenceWeightKg(weightKg: Double, heightCm: Double): Double {
        val bmiValue = bmi(weightKg, heightCm)
        if (bmiValue < 30.0 || heightCm <= 0.0) return weightKg
        val meters = heightCm / 100.0
        val ideal = 22.0 * meters * meters
        return ideal + 0.4 * (weightKg - ideal).coerceAtLeast(0.0)
    }

    /**
     * موازنة الكارب والدهون بحيث لا يقل الكارب عن 50غ ولا تقل الدهون عن الحد الأدنى الآمن
     * (0.7 غ/كغ من الوزن المرجعي)، ويقترب مجموع 4×بروتين + 4×كارب + 9×دهون من هدف السعرات بأقل فرق ممكن (±2 سعرة).
     */
    private fun balanceCarbsAndFat(
        targetCalories: Int, proteinG: Int, fatBaseG: Int, minCarbs: Int, minFat: Int = 1
    ): Pair<Int, Int> {
        var bestCarbs = minCarbs
        var bestFat = fatBaseG
        var bestError = Int.MAX_VALUE
        for (deltaFat in -3..3) {
            val fat = (fatBaseG + deltaFat).coerceAtLeast(1)
            if (fat < minFat) continue
            val remaining = targetCalories - proteinG * 4 - fat * 9
            val carbs = (remaining / 4.0).roundToInt()
            if (carbs < minCarbs) continue
            val error = abs(proteinG * 4 + carbs * 4 + fat * 9 - targetCalories)
            if (error < bestError) {
                bestError = error
                bestCarbs = carbs
                bestFat = fat
            }
        }
        if (bestError == Int.MAX_VALUE) {
            // هدف منخفض جداً: التزم بالحد الأدنى للكارب والدهون معاً
            val remaining = targetCalories - proteinG * 4 - minCarbs * 4
            bestFat = max(minFat, (remaining / 9.0).roundToInt())
            bestCarbs = max(minCarbs, ((targetCalories - proteinG * 4 - bestFat * 9) / 4.0).roundToInt())
        }
        return bestCarbs to bestFat
    }

    /**
     * هدف الماء الأساسي: 30–35 مل/كغ من **الوزن المرجعي** حسب مستوى النشاط اليومي (بدون تمرين مسجّل).
     * عند السمنة (BMI ≥ 30) يُستخدم الوزن المرجعي (IBW + 40% من الزائد) لأن النسيج الدهني
     * لا يحتاج ماءً كالكتلة الخالية من الدهن؛ استخدام الوزن الفعلي يبالغ في الهدف
     * (مثال 139 كغ / 170 سم خامل: 2800 مل بالوزن المرجعي بدل 4150 مل بالوزن الفعلي،
     * ويتوافق مع صيغة AND للبالغين المصابين بالسمنة ≈ 3285 مل).
     * يُضاف إليه 450 مل لكل 30 دقيقة تمرين مسجّلة اليوم عبر [exerciseWaterBonus].
     */
    fun baselineWaterMl(weightKg: Double, heightCm: Double, level: ActivityLevel): Int {
        val mlPerKg = when (level) {
            ActivityLevel.SEDENTARY -> 30.0
            ActivityLevel.LIGHT -> 31.5
            ActivityLevel.MODERATE -> 33.0
            ActivityLevel.ACTIVE -> 34.5
            ActivityLevel.VERY_ACTIVE -> 35.0
        }
        val referenceWeight = referenceWeightKg(weightKg, heightCm)
        val raw = referenceWeight * mlPerKg
        return (((raw / 50.0).roundToInt() * 50).coerceIn(1500, 4000))
    }

    /** ماء إضافي للتمرين: 450 مل لكل 30 دقيقة (بحد أقصى 1500 مل يومياً) */
    fun exerciseWaterBonus(exerciseMinutes: Int): Int {
        if (exerciseMinutes <= 0) return 0
        val bonus = (exerciseMinutes / 30.0 * 450.0).roundToInt()
        return bonus.coerceIn(0, 1500)
    }

    /** احتياجات وجبة واحدة بناءً على عدد الوجبات */
    fun mealShares(mealsPerDay: Int): List<Double> = when (mealsPerDay.coerceIn(3, 5)) {
        3 -> listOf(0.30, 0.40, 0.30)
        4 -> listOf(0.25, 0.35, 0.25, 0.15)
        else -> listOf(0.22, 0.31, 0.22, 0.125, 0.125)
    }

    /** حرق السعرات التقريبي لنشاط بدني باستخدام MET */
    fun exerciseCalories(met: Double, weightKg: Double, minutes: Int): Int =
        (met * weightKg * (minutes / 60.0)).roundToInt().coerceAtLeast(1)
}
