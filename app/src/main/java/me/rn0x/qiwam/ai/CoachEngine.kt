package me.rn0x.qiwam.ai

import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.ai.PortionEstimator
import me.rn0x.qiwam.domain.body.WeightForecast
import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.domain.model.ChatMessage
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.domain.model.Exercise
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.model.NutritionPlan
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WorkoutLog
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.nutrition.DietPlan
import me.rn0x.qiwam.domain.nutrition.DietPlanner
import me.rn0x.qiwam.domain.nutrition.DietRequest
import me.rn0x.qiwam.domain.training.TrainingCatalogData
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class CoachAgent(val label: String, val iconKey: String) {
    NUTRITION("خبيرة التغذية", "nutrition"),
    WORKOUT("مدرّب التمارين", "workout"),
    WELLNESS("مدرّب العافية", "wellness"),
    GENERAL("مساعد قِوام", "general")
}

/** مصدر الرد: محرك القواعد الحتمي أو Gemma المحلي (بجولة أو بجولتي تفكير عميق). */
enum class CoachReplySource { RULES, GEMMA, GEMMA_DEEP }

data class CoachReply(
    val agent: CoachAgent,
    val text: String,
    val suggestions: List<String> = emptyList(),
    val source: CoachReplySource = CoachReplySource.RULES,
    /** تفكير داخلي موجز من Gemma (لا يُعرض للمستخدم؛ للتشخيص والاختبار). */
    val thinking: String = "",
    val latencyMs: Long = 0L
)

data class CoachSnapshot(
    val profile: UserProfile,
    val plan: NutritionPlan,
    val date: LocalDate = LocalDate.now(),
    val hour: Int = 12,
    val meals: List<MealEntry> = emptyList(),
    val waterMl: Int = 0,
    val activity: DailyActivity? = null,
    val latestBody: BodyMetric? = null,
    val forecast: WeightForecast? = null,
    val dietPlan: DietPlan? = null,
    val exercises: List<Exercise> = emptyList(),
    val plans: List<WorkoutPlan> = emptyList(),
    val foods: List<NutritionFood> = emptyList(),
    val streak: Int = 0,
    val points: Int = 0,
    val todayWorkouts: List<WorkoutLog> = emptyList(),
    /** مكتبة التدريب المرجعية (تمارين/عضلات/معدات/مصطلحات/إحماء/نصائح/برامج) — من assets دون إنترنت. */
    val training: TrainingCatalogData = TrainingCatalogData(),
    /** سجل جلسات التمرين (للأسئلة عن التقدم والاستشفاء). */
    val workoutHistory: List<WorkoutLog> = emptyList(),
    /** سجل القياسات الجسدية (وزن/خصر/صور). */
    val bodyHistory: List<BodyMetric> = emptyList(),
    /** وجبات آخر 7 أيام (عدا اليوم) لتحليل الأنماط. */
    val recentMeals: List<MealEntry> = emptyList(),
    /** آخر رسائل المحادثة (قبل السؤال الحالي) لفهم السياق. */
    val chatHistory: List<ChatMessage> = emptyList(),
    /** عناوين الوجبات المحلّلة بالصور مؤخراً. */
    val recentAnalyzedTitles: List<String> = emptyList()
)

/**
 * المدرب الذكي المحلي: يوجّه السؤال لوكيل متخصص (تغذية / تمارين / عافية / عام)
 * ويعتمد على بيانات المستخدم الفعلية + قاعدة معرفة عربية محلية. لا شبكة ولا نموذج سحابي.
 */
class CoachEngine(private val knowledgeBase: KnowledgeBase) {

    private val workoutKeywords = listOf(
        "تمرين", "تمارين", "رياضه", "رياضة", "جيم", "نادي", "عضلات", "عضله", "عضل", "كارديو", "سكوات",
        "قرفصاء", "بلانك", "بطن", "صدر", "ظهر", "ارجل", "أرجل", "اكتاف", "أكتاف", "ذراع", "بايسبس",
        "ترايسبس", "جلوتس", "مشي", "جري", "دفع", "سحب", "عقله", "لياقه", "لياقة", "برنامج", "برامج",
        "منزلي", "بالبيت", "تضخيم", "تنشيف", "مبتدئ", "مبتدئين", "اوزان", "أوزان", "دمبل", "حديد",
        "ديدليفت", "بنش", "جلسه", "جلسة", "rpe", "rir", "1rm", "doms", "تسخين", "احماء", "إحماء"
    )
    private val nutritionKeywords = listOf(
        "سعره", "سعرة", "سعرات", "اكل", "أكل", "وجبه", "وجبة", "وجبات", "فطور", "افطار", "إفطار", "غداء",
        "عشاء", "سناك", "بروتين", "كارب", "كربوهيدرات", "دهون", "دايت", "حميه", "حمية", "نظام غذائي",
        "خساره", "خسارة", "زياده", "زيادة", "جوع", "شبع", "سكري", "قولون", "كبد", "مكمل", "مكملات",
        "صيام", "قهوه", "قهوة", "شاي", "تمر", "عسل", "ملح", "الياف", "ألياف", "حاسبتي", "سعر", "اكلت", "أكلت"
    )
    private val wellnessKeywords = listOf(
        "ماء", "مياه", "مويه", "ماي", "اشرب", "أشرب", "عطش", "نوم", "انام", "أنام", "سهر", "كسل",
        "تحفيز", "حماس", "التزام", "انجاز", "إنجاز", "نقاط", "سلسله", "سلسلة", "تعب", "توتر", "قلق",
        "عاطفي", "ملل", "راحه", "راحة", "استشفاء", "نفسيه", "نفسية", "زهقت", "فتور",
        "حفزني", "حمسني", "شجعني", "كسلان", "زهقان", "تحمس", "ملتزم", "ألتزم", "حفز", "حمس", "شجع"
    )
    private val greetingWords = listOf("مرحبا", "هلا", "السلام عليكم", "اهلا", "أهلا", "صباح الخير", "مساء الخير", "هاي")

    fun reply(question: String, snapshot: CoachSnapshot): CoachReply {
        val q = knowledgeBase.normalize(question)
        if (q.isBlank()) return generalHelp(snapshot)
        val agent = classify(q)
        return when (agent) {
            CoachAgent.NUTRITION -> nutritionReply(q, question, snapshot)
            CoachAgent.WORKOUT -> workoutReply(q, snapshot)
            CoachAgent.WELLNESS -> wellnessReply(q, question, snapshot)
            CoachAgent.GENERAL -> generalReply(q, question, snapshot)
        }
    }

    fun classify(normalizedQuestion: String): CoachAgent {
        if (normalizedQuestion.isBlank()) return CoachAgent.GENERAL
        if (greetingWords.any { normalizedQuestion.contains(knowledgeBase.normalize(it)) } && normalizedQuestion.length < 30) {
            return CoachAgent.GENERAL
        }
        if (normalizedQuestion.contains("من انت") || normalizedQuestion.contains("وش تسوي") || normalizedQuestion.contains("ما هي مهامك")) {
            return CoachAgent.GENERAL
        }
        // أسئلة الغذاء الصريحة («برنامج غذائي»، «نظام غذائي»، «خطة غذائية») أولوية لوكيل التغذية
        if (normalizedQuestion.contains("غذائي") || normalizedQuestion.contains("غذائيه") ||
            normalizedQuestion.contains("تخسيس") || normalizedQuestion.contains("دايت")
        ) return CoachAgent.NUTRITION
        val w = workoutKeywords.count { normalizedQuestion.contains(knowledgeBase.normalize(it)) }
        val n = nutritionKeywords.count { normalizedQuestion.contains(knowledgeBase.normalize(it)) }
        val h = wellnessKeywords.count { normalizedQuestion.contains(knowledgeBase.normalize(it)) }
        // أسئلة الحاسبة والملخص اليومي أولوية للتغذية
        if (normalizedQuestion.contains("حاسبتي") || normalizedQuestion.contains("متبقي") ||
            normalizedQuestion.contains("لخص") || normalizedQuestion.contains("ملخص") || normalizedQuestion.contains("يومي")
        ) return CoachAgent.NUTRITION
        if (normalizedQuestion.contains("ماء") || normalizedQuestion.contains("مويه") || normalizedQuestion.contains("نوم")) {
            if (w <= h) return CoachAgent.WELLNESS
        }
        return when {
            w == 0 && n == 0 && h == 0 -> CoachAgent.GENERAL
            w >= n && w >= h -> CoachAgent.WORKOUT
            h > n -> CoachAgent.WELLNESS
            else -> CoachAgent.NUTRITION
        }
    }

    // ================= التغذية =================
    private fun nutritionReply(q: String, raw: String, s: CoachSnapshot): CoachReply {
        val summary = daySummary(s)
        val kcalLeft = s.plan.targetCalories - summary.kcal
        // أسئلة القيمة الغذائية لطعام محدد: «كم سعرة في كبسة؟» / «كم بروتين في صدر الدجاج؟»
        val foodCand = if (CoachFoodLookup.looksLikeFoodQuestion(raw)) CoachFoodLookup.candidate(raw) else null
        val foodMatches = foodCand?.let { CoachFoodLookup.search(s.foods, it, 2) }.orEmpty()
        val concreteFoodQuestion = foodMatches.isNotEmpty() &&
            !q.contains("متبقي") && !q.contains("لخص") && !q.contains("ملخص") && !q.contains("حاسبتي") && !q.contains("اكلت")
        val asksSummary = q.contains("متبقي") || q.contains("حاسبتي") || q.contains("لخص") ||
            q.contains("ملخص") || q.contains("يومي") || q.contains("سعراتي")
        val asksTodayIntake = (q.contains("كم") || q.contains("وش")) && q.contains("اكلت")
        val asksCaloriesGeneric = (q.contains("كم") || q.contains("وش")) && q.contains("سعر") && !concreteFoodQuestion
        if (asksSummary || asksTodayIntake || asksCaloriesGeneric) {
            val text = buildString {
                appendLine("ملخص يومك يا ${s.profile.name.ifBlank { "بطل" }}")
                appendLine("• استهلكت: ${fmt(summary.kcal)} سعرة من هدف ${fmt(s.plan.targetCalories)} سعرة.")
                appendLine("• المتبقي: ${fmt(kcalLeft)} سعرة.")
                appendLine("• البروتين: ${fmt(summary.protein)} / ${s.plan.proteinG} غ • الكارب: ${fmt(summary.carbs)} / ${s.plan.carbsG} غ • الدهون: ${fmt(summary.fat)} / ${s.plan.fatG} غ.")
                appendLine("• الماء: ${fmt(s.waterMl)} / ${fmt(s.plan.waterMl)} مل.")
                append("• الخطوات: ${fmt((s.activity?.steps ?: 0).toDouble())} خطوة.")
                if (kcalLeft < 0) {
                    appendLine()
                    append("تجاوزت هدفك بـ ${fmt(-kcalLeft)} سعرة اليوم؛ لا تقلق ولا تحرم نفسك غداً، فقط عُد لخطتك ولا تفوّت وجبة الفطور.")
                } else if (summary.protein < s.plan.proteinG * 0.6) {
                    appendLine()
                    append("نصيحة: بروتينك أقل من المطلوب حتى الآن، أضف مصدراً مثل صدر دجاج أو زبادي يوناني أو عدس.")
                }
            }
            return CoachReply(CoachAgent.NUTRITION, text, listOf("اقترح وجبة مناسبة للمتبقي", "كم بروتين أحتاج؟", "ملخص الماء"))
        }

        if (concreteFoodQuestion) {
            val text = buildString {
                appendLine("قيمة ${foodMatches.first().displayAr} من قاعدة الغذاء المحلية:")
                foodMatches.forEach { appendLine("• " + CoachFoodLookup.card(it).removePrefix("غذاء: ")) }
                append("الأرقام لكل 100 غرام وللحصة القياسية؛ إن أكلت كمية مختلفة فاضربها في الكمية.")
            }
            return CoachReply(CoachAgent.NUTRITION, text, listOf("اقترح وجبة مناسبة للمتبقي", "كم سعرة متبقية؟", "كم بروتين أحتاج؟"))
        }

        val mealType = detectMealType(q, s.hour)
        val wantsMeal = q.contains("اقترح") || q.contains("وجبه") || q.contains("فطور") || q.contains("غداء") ||
            q.contains("عشاء") || q.contains("سناك") || ((q.contains("وش") || q.contains("ماذا")) && q.contains("اكل"))
        if (wantsMeal) {
            val mealText = suggestMeal(s, mealType, kcalLeft)
            return CoachReply(CoachAgent.NUTRITION, mealText, listOf("كم سعرة متبقية؟", "اقترح وجبة خفيفة", "نصائح للقولون العصبي"))
        }

        val hits = knowledgeBase.search(raw, 1)
        val conditionHint = conditionDisclaimer(q)
        val kbText = hits.firstOrNull()?.takeIf { it.score >= 2.0 }?.entry?.content
        val text = buildString {
            if (kbText != null) {
                appendLine("من المكتبة المعرفية: ${hits.first().entry.title}")
                appendLine(kbText)
            } else {
                appendLine("إليك ملخصاً سريعاً يناسب هدفك (${s.plan.effectiveGoal.label}):")
                appendLine("• هدفك اليومي ${fmt(s.plan.targetCalories)} سعرة، بروتين ${s.plan.proteinG} غ، ماء ${s.plan.waterMl} مل.")
                appendLine("• ركّز على البروتين والألياف وقلّل السكريات المضافة، مع المشي اليومي.")
                append("• المتبقي من سعراتك اليوم ${fmt(kcalLeft)} سعرة.")
            }
            if (conditionHint.isNotBlank()) {
                appendLine()
                appendLine(conditionHint)
            }
            appendLine()
            append("تنبيه: هذه إرشادات عامة وليست بديلاً عن استشارة طبيب أو أخصائي تغذية.")
        }
        return CoachReply(CoachAgent.NUTRITION, text, listOf("اقترح وجبة", "كم سعرة متبقية؟", "كم أشرب ماء؟"))
    }

    private fun suggestMeal(s: CoachSnapshot, mealType: MealType, kcalLeft: Int): String {
        val rawLeft = kcalLeft
        if (rawLeft < 120) {
            return "متبقي لديك ${fmt(rawLeft.toDouble())} سعرة فقط اليوم. لا تحرم نفسك من العشاء، لكن اجعله خفيفاً جداً: سلطة خضراء أو خضار مطبوخة مع شاي أخضر بدون سكر، ويمكنك المشي 15 دقيقة بعدها. غداً نبدأ يومًا جديداً متوازناً."
        }
        val mealCap = when (mealType) {
            MealType.BREAKFAST -> 500
            MealType.LUNCH -> 750
            MealType.DINNER -> 650
            MealType.SNACK -> 350
        }
        val mealTarget = rawLeft.coerceIn(minOf(200, rawLeft), mealCap)
        val share = when (mealType) {
            MealType.BREAKFAST -> 0.25
            MealType.LUNCH -> 0.35
            MealType.DINNER -> 0.25
            MealType.SNACK -> 0.15
        }
        val dayTarget = (mealTarget / share).roundToInt().coerceIn(1000, 4500)
        val request = DietRequest(
            foods = s.foods,
            targetCalories = dayTarget,
            targetProteinG = (s.plan.proteinG * share).roundToInt().coerceAtLeast(15),
            mealsPerDay = s.profile.mealsPerDay,
            favorites = s.profile.favorites,
            goal = s.profile.goal,
            days = 1,
            seed = s.date.toEpochDay() * 31L + s.hour + mealType.ordinal
        )
        val plan = DietPlanner.generate(request)
        val meal = plan.days.firstOrNull()?.meals?.firstOrNull { it.type == mealType }
            ?: plan.days.firstOrNull()?.meals?.firstOrNull()
        if (meal == null || meal.items.isEmpty()) {
            return "لا أستطيع توليد اقتراح وجبة الآن لأن قائمة الأطعمة المتاحة للخطة فارغة."
        }
        val kcal = meal.calories.roundToInt()
        val text = buildString {
            appendLine("اقتراح ${meal.type.label} — حوالي ${fmt(kcal)} سعرة (المتبقي لديك ${fmt(maxOf(rawLeft, 0))} سعرة):")
            meal.items.forEach { item ->
                appendLine("• ${item.nameAr}: ${PortionEstimator.displayGrams(item.grams)} (${item.calories.roundToInt()} سعرة)")
            }
            appendLine("إجمالي الوجبة: ${fmt(meal.protein)} غ بروتين • ${fmt(meal.carbs)} غ كارب • ${fmt(meal.fat)} غ دهون.")
            if (meal.note.isNotBlank()) appendLine("الميزة: ${meal.note}.")
            if (kcal > rawLeft + 80) {
                appendLine("ملاحظة: الاقتراح أعلى قليلاً من المتبقي؛ يمكنك تقليل الكمية أو المشي 15–20 دقيقة لتعويض الفرق.")
            }
            append("يمكنك إضافتها لليوميات من شاشة الخطة الغذائية.")
        }
        val suggestions = listOf("كم سعرة متبقية؟", "اقترح وجبة خفيفة", "تمرين سريع")
        return text
    }

    // ================= التمارين =================
    private fun workoutReply(q: String, s: CoachSnapshot): CoachReply {
        val tokens = q.split(" ").filter { it.isNotBlank() }.toSet()
        val mentionsPain = tokens.any { it in setOf("الم", "الام", "وجع", "اوجاع", "اصابه", "اصابة", "شد") } ||
            q.contains("عندي الم") || q.contains("اشعر بالم") || q.contains("الم في")
        if (mentionsPain) {
            return CoachReply(
                CoachAgent.WORKOUT,
                "إذا شعرت بألم حاد أو مستمر أثناء التمرين فتوقف فوراً ولا تكمل، وضع ثلجاً 15 دقيقة واستشر طبيباً أو أخصائي علاج طبيعي قبل العودة. لا تتجاهل الألم مهما كان التمرين مهماً.",
                listOf("تمرين منزلي سريع", "تمارين الإطالة")
            )
        }
        val wantsHome = q.contains("منزل") || q.contains("بيت") || q.contains("بدون اوزان") || q.contains("بدون معدات")
        val wantsGym = q.contains("جيم") || q.contains("نادي") || q.contains("حديد")
        val preferredPlace = when {
            wantsHome -> WorkoutPlace.HOME
            wantsGym -> WorkoutPlace.GYM
            s.profile.workoutPlace == WorkoutPlace.GYM -> WorkoutPlace.GYM
            else -> WorkoutPlace.HOME
        }
        val muscle = detectMuscle(q)
        if (muscle != null) {
            val list = s.exercises.filter { it.muscleGroup == muscle && (it.place == preferredPlace || it.place == WorkoutPlace.BOTH) }
                .ifEmpty { s.exercises.filter { it.muscleGroup == muscle } }
                .sortedBy { levelOrder(it.level) }
                .take(4)
            if (list.isNotEmpty()) {
                val kcal = (list.sumOf { it.met } * s.profile.weightKg * 0.06).roundToInt().coerceAtLeast(40)
                val text = buildString {
                    appendLine("جلسة ${muscleLabel(muscle)} (${preferredPlace.label}) — حوالي $kcal سعرة:")
                    list.forEachIndexed { i, ex ->
                        appendLine("${i + 1}. ${ex.nameAr}: ${ex.sets} مجموعات × ${ex.reps}، راحة ${ex.restSec} ثانية.")
                    }
                    appendLine("ابدأ بإحماء 5 دقائق، وحافظ على الأداء الصحيح، وارتاح 48 ساعة قبل تدريب نفس العضلة.")
                    append("افتح تبويب «التدريب» ثم التمرين لبدء الجلسة مع المؤقت وتسجيل الأوزان.")
                }
                return CoachReply(CoachAgent.WORKOUT, text, listOf("خطة منزلية للمبتدئين", "تمرين سريع", "تمارين الإطالة"))
            }
        }
        val plan = pickPlan(s, preferredPlace, q)
        if (plan != null && plan.days.isNotEmpty()) {
            val exById = s.exercises.associateBy { it.id }
            val day = plan.days.first()
            val text = buildString {
                appendLine("خطة «${plan.name}» — ${plan.daysPerWeek} أيام أسبوعياً، ${plan.durationMin} دقيقة، حوالي ${plan.caloriesEst} سعرة للجلسة.")
                appendLine(plan.description)
                appendLine("أول جلسة: ${day.title} (${day.rounds} دورات):")
                day.exerciseIds.mapNotNull { exById[it] }.forEachIndexed { i, ex ->
                    appendLine("${i + 1}. ${ex.nameAr}: ${ex.sets} × ${ex.reps} • راحة ${ex.restSec} ثانية")
                }
                if (preferredPlace == WorkoutPlace.HOME && s.profile.workoutPlace == WorkoutPlace.BOTH) {
                    appendLine("يمكنك أيضاً اختيار خطة الجيم من تبويب التدريب.")
                }
                append("ابدأ اليوم من شاشة التدريب، وسجّل الأوزان والتكرارات لتتبع تقدمك.")
            }
            return CoachReply(CoachAgent.WORKOUT, text, listOf("تمرين منزلي سريع", "تمارين البطن", "تمارين الإطالة"))
        }
        val text = "لا توجد تمارين كافية في المكتبة المحلية حالياً. افتح تبويب التدريب لاستعراض المكتبة والخطط."
        return CoachReply(CoachAgent.WORKOUT, text, emptyList())
    }

    private fun pickPlan(s: CoachSnapshot, place: WorkoutPlace, q: String): WorkoutPlan? {
        val byPlace = s.plans.filter { it.place == place || it.place == WorkoutPlace.BOTH }
        val wantedLevel = when {
            q.contains("متقدم") -> "متقدم"
            q.contains("متوسط") -> "متوسط"
            q.contains("مبتدئ") || q.contains("بدايه") || q.contains("بداية") -> "مبتدئ"
            else -> null
        }
        val level = wantedLevel ?: if (s.profile.activityLevel.name in listOf("SEDENTARY", "LIGHT")) "مبتدئ" else "متوسط"
        return byPlace.firstOrNull { it.level == level }
            ?: byPlace.firstOrNull { it.level == "مبتدئ" }
            ?: byPlace.firstOrNull()
            ?: s.plans.firstOrNull()
    }

    // ================= العافية =================
    private fun wellnessReply(q: String, raw: String, s: CoachSnapshot): CoachReply {
        val waterLeft = (s.plan.waterMl - s.waterMl).coerceAtLeast(0)
        val glasses = ceil(waterLeft / 250.0).toInt()
        if (q.contains("ماء") || q.contains("مويه") || q.contains("ماي") || q.contains("اشرب") || q.contains("عطش")) {
            val text = buildString {
                appendLine("هدف الماء اليوم ${fmt(s.plan.waterMl.toDouble())} مل، وشربت ${fmt(s.waterMl.toDouble())} مل.")
                if (waterLeft > 0) {
                    appendLine("المتبقي $waterLeft مل، أي حوالي $glasses ${if (glasses == 1) "كوب" else "أكواب"} من 250 مل.")
                    append("وزّعها على فترات ولا تنتظر العطش؛ ويمكنك تسجيل كل كوب من بطاقة الماء في الرئيسية.")
                } else {
                    append("أحسنت! أكملت هدف الماء اليوم. استمر على هذا الإيقاع.")
                }
            }
            return CoachReply(CoachAgent.WELLNESS, text, listOf("نصائح للنوم", "حفّزني", "لخّص يومي"))
        }
        val kb = knowledgeBase.search(raw, 1).firstOrNull()?.takeIf { it.score >= 1.5 }?.entry
        if (q.contains("تحفيز") || q.contains("حماس") || q.contains("كسل") || q.contains("فتور") || q.contains("زهقت") || q.contains("ملل")) {
            val progressText = when {
                s.streak >= 3 -> "سلسلة التزامك ${s.streak} أيام متتالية، لا تكسرها اليوم!"
                (s.forecast?.estimatedDate != null) -> "خطتك الحالية تضعك في طريقك للوصول لهدفك بتاريخ ${s.forecast.estimatedDate}."
                else -> "كل يوم تسجّل فيه وجبة أو تشرب ماء أو تمشي خطوة هو يوم أقرب لهدفك."
            }
            val text = buildString {
                appendLine("${s.profile.name.ifBlank { "بطل" }}، تذكّر أن الاستمرارية أهم من الكمال.")
                appendLine(progressText)
                appendLine("اختر الآن خطوة صغيرة واحدة: 10 دقائق مشي، كوب ماء، أو تسجيل وجبتك القادمة. ابدأ بها فقط.")
                append("نقاطك الحالية ${s.points} — افتح شاشة الإنجازات لترى تحديات هذا الأسبوع.")
            }
            return CoachReply(CoachAgent.WELLNESS, text, listOf("كم أشرب ماء؟", "تمرين سريع", "اقترح وجبة"))
        }
        if (kb != null) {
            val text = buildString {
                appendLine(kb.title)
                appendLine(kb.content)
                if (s.streak > 0) {
                    appendLine()
                    append("سلسلة التزامك الحالية ${s.streak} ${if (s.streak in 3..10) "أيام" else "يوم"} — استمر!")
                }
            }
            return CoachReply(CoachAgent.WELLNESS, text, listOf("كم أشرب ماء؟", "نصائح للنوم", "حفّزني"))
        }
        val text = "هدف الماء ${fmt(s.plan.waterMl.toDouble())} مل يومياً، والنوم 7–9 ساعات، والمشي 30 دقيقة؛ هذه الأساسات الثلاثة تصنع فرقاً كبيراً. شربت حتى الآن ${fmt(s.waterMl.toDouble())} مل وسلسلة التزامك ${s.streak} يوم."
        return CoachReply(CoachAgent.WELLNESS, text, listOf("كم أشرب ماء؟", "نصائح للنوم", "حفّزني"))
    }

    // ================= العام =================
    private fun generalReply(q: String, raw: String, s: CoachSnapshot): CoachReply {
        if (greetingWords.any { q.contains(knowledgeBase.normalize(it)) }) {
            val consumed = s.meals.sumOf { it.calories }.roundToInt()
            val text = "أهلاً ${s.profile.name.ifBlank { "بك" }} في قِوام!\nسجّلت اليوم $consumed سعرة من هدف ${s.plan.targetCalories} سعرة، وشربت ${s.waterMl} مل ماء.\nاسألني عن وجبة، تمرين، ماء، نوم، أو أي معلومة غذائية — كل شيء يعمل محلياً على جهازك."
            return CoachReply(CoachAgent.GENERAL, text, defaultSuggestions())
        }
        if (q.contains("من انت") || q.contains("وش تسوي") || q.contains("مهامك")) {
            val text = "أنا مدرب قِوام الذكي المحلي\nأعمل دون إنترنت وأقرأ بياناتك المحفوظة على جهازك فقط. بداخلي وكلاء متخصصون: خبيرة تغذية تحسب سعراتك وتقترح وجبات مناسبة لهدفك، مدرّب تمارين يبني جلسات منزلية وجيم، ومدرّب عافية للماء والنوم والتحفيز.\nلا أرسل بياناتك لأي خادم، ولا أقدّم تشخيصاً طبياً."
            return CoachReply(CoachAgent.GENERAL, text, defaultSuggestions())
        }
        val hits = knowledgeBase.search(raw, 1).firstOrNull()?.takeIf { it.score >= 2.0 }
        if (hits != null) {
            return CoachReply(
                CoachAgent.GENERAL,
                "${hits.entry.title}\n${hits.entry.content}\n\nهل تريد أن أطبّق هذا على خطتك؟ اسألني مثلاً: «اقترح وجبة» أو «لخّص يومي».",
                defaultSuggestions()
            )
        }
        val summary = daySummary(s)
        val text = "لست متأكداً من سؤالك تماماً، لكن إليك أهم ما في يومك:\n• السعرات: ${fmt(summary.kcal)} / ${s.plan.targetCalories}\n• الماء: ${fmt(s.waterMl.toDouble())} / ${s.plan.waterMl} مل\n• الخطوات: ${s.activity?.steps ?: 0}\n\nجرّب أن تسألني عن وجبة، تمرين، ماء، نوم، أو حاسبة السعرات."
        return CoachReply(CoachAgent.GENERAL, text, defaultSuggestions())
    }

    private fun generalHelp(s: CoachSnapshot) = CoachReply(
        CoachAgent.GENERAL,
        "أهلاً ${s.profile.name.ifBlank { "بك" }}! اسألني عن وجبة مناسبة، تمرين، كمية الماء، أو نصائح للنوم والتحفيز.",
        defaultSuggestions()
    )

    private fun defaultSuggestions() = listOf("لخّص يومي", "اقترح وجبة", "تمرين منزلي سريع", "كم أشرب ماء؟")

    // ================= أدوات مساعدة =================
    private data class DaySummary(val kcal: Int, val protein: Double, val carbs: Double, val fat: Double)

    private fun daySummary(s: CoachSnapshot): DaySummary = DaySummary(
        kcal = s.meals.sumOf { it.calories }.roundToInt(),
        protein = s.meals.sumOf { it.protein },
        carbs = s.meals.sumOf { it.carbs },
        fat = s.meals.sumOf { it.fat }
    )

    private fun detectMealType(q: String, hour: Int): MealType = when {
        q.contains("فطور") || q.contains("افطار") || q.contains("إفطار") -> MealType.BREAKFAST
        q.contains("غداء") -> MealType.LUNCH
        q.contains("عشاء") -> MealType.DINNER
        q.contains("سناك") || q.contains("خفيفه") || q.contains("خفيفة") -> MealType.SNACK
        hour < 11 -> MealType.BREAKFAST
        hour < 16 -> MealType.LUNCH
        hour < 21 -> MealType.DINNER
        else -> MealType.SNACK
    }

    private fun detectMuscle(q: String): String? = when {
        q.contains("صدر") -> "الصدر"
        q.contains("ظهر") || q.contains("عقله") || q.contains("عقلة") -> "الظهر"
        q.contains("ترابيس") || q.contains("تربس") -> "الترابيس"
        q.contains("اكتاف") || q.contains("أكتاف") || q.contains("كتف") -> "الأكتاف"
        q.contains("بايسبس") || q.contains("باي") || q.contains("ذراع") -> "البايسبس"
        q.contains("ترايسبس") || q.contains("تراي") -> "الترايسبس"
        q.contains("ساعد") || q.contains("قبضه") || q.contains("قبضة") -> "الساعد"
        q.contains("بطن") || q.contains("كور") || q.contains("جذع") -> "البطن"
        q.contains("جلوتس") || q.contains("ارداف") || q.contains("أرداف") || q.contains("مؤخره") -> "الأرداف"
        q.contains("خلفيه") || q.contains("خلفية") || q.contains("همسترينج") || q.contains("اوتيار") -> "خلفية الفخذ"
        q.contains("سمانه") || q.contains("سمانة") || q.contains("بتل") -> "السمانة"
        q.contains("ارجل") || q.contains("أرجل") || q.contains("سكوات") || q.contains("قرفصاء") || q.contains("فخذ") -> "أمامية الفخذ"
        q.contains("كارديو") || q.contains("جري") || q.contains("مشاية") -> "الكارديو والقلب"
        q.contains("رقبه") || q.contains("رقبة") -> "الرقبة"
        else -> null
    }

    private fun muscleLabel(m: String): String = m

    private fun levelOrder(level: String): Int = when (level) {
        "مبتدئ" -> 0
        "متوسط" -> 1
        else -> 2
    }

    private fun conditionDisclaimer(q: String): String = when {
        q.contains("قولون") -> "لاحظت ذكر القولون العصبي: خطتك في قِوام تستبعد الأطعمة غير المناسبة وتفضّل الخيارات اللطيفة، وتجنّب البصل والثوم والبقوليات والألبان الغنية باللاكتوز قدر الإمكان."
        q.contains("سكري") || q.contains("سكر") -> "لاحظت ذكر السكري: ركّز على الحبوب الكاملة والألياف والبروتين مع كل وجبة، ولا تغيّر أدويتك دون طبيبك."
        q.contains("ضغط") -> "لاحظت ذكر الضغط: قلّل الملح والأطعمة المصنعة والمخللات، وأكثر من الخضار والفواكه."
        q.contains("كبد") -> "لاحظت ذكر الكبد الدهني: خسارة الوزن التدريجية وتقليل السكريات والمقليات من أهم الخطوات، مع متابعة طبية."
        else -> ""
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%,d", v.roundToInt())

    private fun fmt(v: Int): String = String.format(Locale.US, "%,d", v)
}
