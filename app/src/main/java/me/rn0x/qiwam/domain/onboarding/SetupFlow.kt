package me.rn0x.qiwam.domain.onboarding

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WorkoutPlace

/**
 * خطوات رحلة التهيئة الأولى (المرحلة 52):
 * استقبال ← صلاحيات ← بياناتك ← هدفك ونمط حياتك ← تجهيز الذكاء المحلي (Gemma + FoodSeg + Whisper) ← الجاهزية.
 * تُحفظ الخطوة الحالية ومسودة الإدخال محلياً ليكمل المستخدم من حيث توقف حتى بعد إغلاق التطبيق.
 */
object SetupStep {
    const val WELCOME = 0
    const val PERMISSIONS = 1
    const val PROFILE = 2
    const val LIFESTYLE = 3
    const val MODELS = 4
    const val FINISH = 5
    const val DONE = 6

    /** عدد الخطوات المرئية في شريط التقدم (0..5). */
    const val COUNT = 6

    fun coerce(step: Int): Int = step.coerceIn(WELCOME, DONE)

    fun title(step: Int): String = when (coerce(step)) {
        WELCOME -> "الاستقبال"
        PERMISSIONS -> "الصلاحيات"
        PROFILE -> "بياناتك"
        LIFESTYLE -> "هدفك"
        MODELS -> "تجهيز الذكاء"
        FINISH -> "الجاهزية"
        else -> "اكتمل"
    }
}

/** مسودة إعداد المستخدم — تُحفظ تلقائياً أثناء الكتابة وتُستعاد عند إعادة فتح التطبيق. */
data class SetupDraft(
    val name: String = "",
    val gender: Gender = Gender.MALE,
    val age: String = "28",
    val height: String = "175",
    val weight: String = "85",
    val targetWeight: String = "75",
    val activity: ActivityLevel = ActivityLevel.LIGHT,
    val goal: Goal = Goal.LOSE,
    val pace: Pace = Pace.MODERATE,
    val mealsPerDay: Int = 4,
    val workoutPlace: WorkoutPlace = WorkoutPlace.BOTH
) {
    /** تحقق الخطوة الأولى (البيانات الأساسية) مع رسالة عربية واضحة أو null. */
    fun validateBasics(): String? = when {
        name.isBlank() -> "أدخل اسمك أولاً"
        (age.toIntOrNull() ?: 0) !in 12..90 -> "العمر يجب أن يكون بين 12 و90 سنة"
        (height.toDoubleOrNull() ?: 0.0) !in 120.0..230.0 -> "الطول يجب أن يكون بين 120 و230 سم"
        (weight.toDoubleOrNull() ?: 0.0) !in 35.0..300.0 -> "الوزن الحالي يجب أن يكون بين 35 و300 كغ"
        (targetWeight.toDoubleOrNull() ?: 0.0) !in 35.0..300.0 -> "الوزن المستهدف يجب أن يكون بين 35 و300 كغ"
        else -> null
    }

    /** تحقق نهائي قبل حفظ الملف الشخصي. */
    fun validateAll(): String? = validateBasics() ?: when {
        mealsPerDay !in 3..5 -> "عدد الوجبات يجب أن يكون بين 3 و5"
        else -> null
    }

    fun toProfileOrNull(): UserProfile? {
        if (validateAll() != null) return null
        val a = age.toIntOrNull() ?: return null
        val h = height.toDoubleOrNull() ?: return null
        val w = weight.toDoubleOrNull() ?: return null
        val t = targetWeight.toDoubleOrNull() ?: return null
        return UserProfile(
            name = name.trim().take(40), gender = gender, age = a, heightCm = h, weightKg = w,
            targetWeightKg = t, activityLevel = activity, goal = goal, pace = pace,
            mealsPerDay = mealsPerDay, workoutPlace = workoutPlace
        )
    }

    fun bmiOrNull(): Double? {
        val w = weight.toDoubleOrNull() ?: return null
        val h = height.toDoubleOrNull() ?: return null
        if (w <= 0.0 || h <= 0.0) return null
        return me.rn0x.qiwam.domain.nutrition.NutritionCalculator.bmi(w, h)
    }

    companion object {
        fun fromProfile(p: UserProfile): SetupDraft = SetupDraft(
            name = p.name, gender = p.gender, age = p.age.toString(), height = formatNum(p.heightCm),
            weight = formatNum(p.weightKg), targetWeight = formatNum(p.targetWeightKg),
            activity = p.activityLevel, goal = p.goal, pace = p.pace,
            mealsPerDay = p.mealsPerDay, workoutPlace = p.workoutPlace
        )

        private fun formatNum(v: Double): String =
            if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
    }
}

/** ترميز/فك ترميز المسودة إلى JSON محلي (تحمّل أي JSON تالف أو قيم قديمة بأمان). */
object SetupDraftCodec {
    private val gson = Gson()

    fun encode(draft: SetupDraft): String = gson.toJson(draft)

    fun decode(json: String?): SetupDraft? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val o = JsonParser.parseString(json).asJsonObject
            SetupDraft(
                name = o.str("name").take(40),
                gender = enumOrDefault(o.str("gender"), Gender.MALE),
                age = o.str("age").filter { it.isDigit() || it == '.' }.take(5).ifBlank { "28" },
                height = o.str("height").filter { it.isDigit() || it == '.' }.take(5).ifBlank { "175" },
                weight = o.str("weight").filter { it.isDigit() || it == '.' }.take(5).ifBlank { "85" },
                targetWeight = o.str("targetWeight").filter { it.isDigit() || it == '.' }.take(5).ifBlank { "75" },
                activity = enumOrDefault(o.str("activity"), ActivityLevel.LIGHT),
                goal = enumOrDefault(o.str("goal"), Goal.LOSE),
                pace = enumOrDefault(o.str("pace"), Pace.MODERATE),
                mealsPerDay = o.str("mealsPerDay").toIntOrNull()?.coerceIn(3, 5) ?: 4,
                workoutPlace = enumOrDefault(o.str("workoutPlace"), WorkoutPlace.BOTH)
            )
        }.getOrNull()
    }

    private fun JsonObject.str(key: String): String = get(key)?.takeIf { it.isJsonPrimitive }?.asString ?: ""

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, def: T): T =
        runCatching { if (name.isBlank()) def else enumValueOf<T>(name) }.getOrDefault(def)
}

/** منطق استئناف رحلة التهيئة — خالص وقابل للاختبار. */
object SetupFlow {
    /** هل يحتاج المستخدم إلى رحلة التهيئة؟ التطبيق لا يدخل إلا بعد اكتمال الملف الشخصي والنماذج. */
    fun needsOnboarding(onboardingDone: Boolean, setupCompleted: Boolean): Boolean =
        !onboardingDone || !setupCompleted

    /**
     * الخطوة التي يُستأنف منها عند فتح التطبيق:
     * - اكتمل كل شيء ← null (التطبيق الرئيسي).
     * - الملف الشخصي محفوظ (onboardingDone) والنماذج ناقصة ← خطوة النماذج (أو الجاهزية إن كانت جاهزة).
     * - لم يكتمل الملف الشخصي ← نستأنف من الخطوة المحفوظة، ولا نتخطى أبداً خطوة البيانات.
     */
    fun resolveStartStep(
        savedStep: Int,
        onboardingDone: Boolean,
        setupCompleted: Boolean,
        modelsReady: Boolean,
        hasDraftProfile: Boolean
    ): Int? {
        if (!needsOnboarding(onboardingDone, setupCompleted)) return null
        val saved = SetupStep.coerce(savedStep)
        if (onboardingDone) {
            return if (modelsReady) SetupStep.FINISH else SetupStep.MODELS
        }
        return when (saved) {
            SetupStep.WELCOME -> SetupStep.WELCOME
            SetupStep.PERMISSIONS -> SetupStep.PERMISSIONS
            SetupStep.PROFILE -> SetupStep.PROFILE
            SetupStep.LIFESTYLE -> SetupStep.LIFESTYLE
            else -> if (hasDraftProfile) SetupStep.LIFESTYLE else SetupStep.PROFILE
        }
    }

    /** زر الإنهاء في خطوة الجاهزية لا يتفعّل إلا بوجود ملف شخصي ونماذج جاهزة. */
    fun canFinish(hasProfile: Boolean, modelsReady: Boolean): Boolean = hasProfile && modelsReady

    /** هل اكتملت كل النماذج المطلوبة لإكمال الإعداد؟ */
    fun requiredModelsReady(gemmaSupported: Boolean, gemmaFilesReady: Boolean, whisperReady: Boolean): Boolean =
        (gemmaFilesReady || !gemmaSupported) && whisperReady
}
