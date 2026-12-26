package me.rn0x.qiwam.ai

import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.training.PlanScheduleDay
import me.rn0x.qiwam.domain.training.TrainingProgramInfo
import java.util.Locale
import kotlin.math.roundToInt

/** تطبيع عربي/لاتيني خفيف مشترك للمدرب الذكي (حروف، تشكيل، رموز). */
internal fun coachNormalize(text: String): String =
    text.lowercase(Locale.ROOT)
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ى', 'ي').replace('ة', 'ه').replace('ؤ', 'و').replace('ئ', 'ي')
        .replace(Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]"), "")
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

/** تجريد «ال» التعريف من الكلمة لمطابقة أسماء الأطعمة/العضلات. */
internal fun coachCanonToken(token: String): String {
    val t = token.trim()
    if (t.length >= 4 && t.startsWith("ال")) return t.substring(2)
    return t
}

internal fun coachFmtInt(v: Int): String = String.format(Locale.US, "%,d", v)
internal fun coachFmt0(v: Double): String = String.format(Locale.US, "%,.0f", v)
internal fun coachFmt1(v: Double): String = String.format(Locale.US, "%.1f", v)

/** حزمة سياق المستخدم والمعرفة المسترجعة المقدَّمة لنموذج Gemma (أو للوضع الحتمي). */
data class CoachContextBundle(
    val userCard: String,
    val retrieval: List<String>,
    val foodMatches: List<NutritionFood>,
    val quickFacts: List<String>
) {
    val retrievalText: String get() = retrieval.joinToString("\n")
}

/**
 * بحث الأطعمة للأسئلة المباشرة («كم سعرة في كبسة؟»، «كم بروتين في صدر الدجاج؟»):
 * كل الأرقام من قاعدة الغذاء المحلية فقط (NutritionFood لكل 100غ + الحصة القياسية).
 */
object CoachFoodLookup {
    private val triggers = listOf(
        "سعره", "سعرة", "سعرات", "كالوري", "كالوريز", "بروتين", "كارب", "كربوهيدرات",
        "دهون", "قيمه غذائيه", "قيمة غذائية", "calories", "protein", "carbs", "fat"
    )

    private val removeWords = setOf(
        "كم", "سعره", "سعرة", "سعرات", "سعر", "كالوري", "كالوريز", "بروتين", "كارب", "كاربس",
        "كربوهيدرات", "دهون", "في", "من", "على", "عن", "هل", "ما", "وش", "ايش", "يحتوي", "تحتوي",
        "قيمه", "قيمة", "غذائيه", "غذائية", "كميه", "كمية", "جرام", "غرام", "جم", "غ", "كوب", "صحن",
        "طبق", "حبه", "حبة", "قطعه", "قطعة", "ملعقه", "ملعقة", "واحد", "واحده", "واحدة", "نص", "نصف",
        "احتاج", "يحتاج", "احتياج", "احتياجي", "يوميا", "يومي", "وجبه", "وجبة", "اكل", "أكل", "اخذ",
        "آخذ", "استخدم", "افضل", "أفضل", "انواع", "انوع", "مع", "بدون", "سوا", "اسوي", "فيه", "فيها",
        "calories", "calorie", "protein", "carbs", "fat", "how", "much", "in", "of", "the", "a", "an",
        "cup", "gram", "grams", "g", "100", "per"
    )

    fun looksLikeFoodQuestion(question: String): Boolean {
        val n = coachNormalize(question)
        if (n.isBlank()) return false
        return triggers.any { n.contains(coachNormalize(it)) }
    }

    /** اسم الطعام المرشّح بعد إزالة كلمات السؤال/الوحدات؛ null إن لم يتبقَّ اسم. */
    fun candidate(question: String): String? {
        val tokens = coachNormalize(question).split(" ").filter { it.isNotBlank() }
        val kept = tokens.filter { t ->
            t !in removeWords && !t.matches(Regex("\\d+([.,]\\d+)?")) && t.toDoubleOrNull() == null && t.length >= 2
        }
        return kept.joinToString(" ").takeIf { it.isNotBlank() }
    }

    /** أعلى 3 أطعمة مطابقة من القاعدة (تطابق اسم/رمز مع مرونة «ال» التعريف). */
    fun search(foods: List<NutritionFood>, query: String, limit: Int = 3): List<NutritionFood> {
        val q = coachNormalize(query)
        if (q.length < 2) return emptyList()
        val qTokens = q.split(" ").filter { it.length >= 2 }.map { coachCanonToken(it) }.distinct()
        if (qTokens.isEmpty()) return emptyList()
        val scored = ArrayList<Pair<NutritionFood, Double>>()
        for (f in foods) {
            val ar = coachNormalize(f.nameAr)
            val dis = coachNormalize(f.displayAr)
            val en = coachNormalize(f.nameEn)
            var score = 0.0
            if (ar == q || dis == q || en == q) score += 14.0
            else if (ar.startsWith(q) || dis.startsWith(q) || en.startsWith(q)) score += 9.0
            else if (q.length >= 3 && (ar.contains(q) || dis.contains(q) || en.contains(q))) score += 6.0
            if (score == 0.0) {
                val nameTokens = ((ar + " " + dis + " " + en).split(" ").filter { it.length >= 2 }.map { coachCanonToken(it) }).toSet()
                if (nameTokens.isEmpty()) continue
                var hits = 0
                for (t in qTokens) {
                    if (t in nameTokens) { hits++; continue }
                    if (t.length >= 3 && nameTokens.any { nt -> nt.length >= 3 && (nt.startsWith(t.take(3)) || t.startsWith(nt.take(3))) }) hits++
                }
                if (hits == 0) continue
                score = hits * 3.0 + if (hits == qTokens.size) 2.5 else 0.0
                val extra = (nameTokens.size - hits).coerceAtLeast(0)
                score -= minOf(extra, 6) * 0.15
            }
            scored += f to (score + f.priority * 0.6)
        }
        return scored
            .sortedWith(compareByDescending<Pair<NutritionFood, Double>> { it.second }.thenBy { it.first.nameAr.length })
            .take(limit)
            .filter { it.second >= 4.2 }
            .map { it.first }
    }

    /** بطاقة غذائية عربية من القاعدة: لكل 100غ + الحصة القياسية بكل الماكروز (حتى لا يخلط النموذج بينهما). */
    fun card(food: NutritionFood): String {
        val serv = food.servingG.coerceIn(1.0, 2000.0)
        val k = serv / 100.0
        return "غذاء: ${food.displayAr} (${food.nameEn.take(50)}) — لكل 100غ: " +
            "${coachFmt0(food.kcal100)} سعرة، بروتين ${coachFmt1(food.protein100)}غ، كارب ${coachFmt1(food.carb100)}غ، دهون ${coachFmt1(food.fat100)}غ. " +
            "الحصة القياسية (${food.effectiveServingName} ${coachFmt0(serv)}غ): " +
            "${coachFmt0(food.kcal100 * k)} سعرة، بروتين ${coachFmt1(food.protein100 * k)}غ، كارب ${coachFmt1(food.carb100 * k)}غ، دهون ${coachFmt1(food.fat100 * k)}غ."
    }
}

/**
 * بناء سياق المستخدم الكامل (الملف، الخطة، اليوم، السجل، التقدم) واسترجاع المعرفة الأكثر صلة بالسؤال
 * من: قاعدة الغذاء، قاعدة المعرفة (تغذية + رياضة)، مكتبة التدريب (تمارين/عضلات/معدات/مصطلحات/برامج/إحماء/نصائح).
 * كل البيانات محلية على الجهاز ولا تغادر الهاتف.
 */
object CoachDataContext {

    private val questionStopWords = setOf(
        "كيف", "اسوي", "أسوي", "طريقه", "طريقة", "تمرين", "تمارين", "اريد", "أريد", "عطني", "اعطني",
        "افضل", "أفضل", "ما", "وش", "ايش", "هل", "عن", "في", "من", "على", "لي", "لك", "هذا", "هذه",
        "كم", "متى", "لماذا", "ليش", "اي", "أي", "ضروري", "ممكن", "عندي", "انا", "أنا", "ابي", "أبي",
        "وش", "شرح", "اشرح", "قولي", "كيفيه", "كيفية", "كل", "شي", "شيء", "عن", "بس", "الحين", "اليوم"
    )

    fun build(
        question: String,
        snapshot: CoachSnapshot,
        baseReply: CoachReply?,
        knowledgeBase: KnowledgeBase
    ): CoachContextBundle {
        val qNorm = coachNormalize(question)
        val qTokens = qNorm.split(" ").filter { it.length >= 2 }
        val qMeaning = qTokens.filter { it.length >= 3 && it !in questionStopWords }.map { coachCanonToken(it) }.distinct()

        val userCard = buildUserCard(snapshot)

        val retrieval = ArrayList<String>()
        val foodMatches = ArrayList<NutritionFood>()

        // 1) أسئلة الطعام المباشرة (كم سعرة/بروتين في ...)
        if (CoachFoodLookup.looksLikeFoodQuestion(question)) {
            val cand = CoachFoodLookup.candidate(question)
            if (cand != null) {
                val matches = CoachFoodLookup.search(snapshot.foods, cand, 3)
                if (matches.isNotEmpty()) {
                    foodMatches.addAll(matches)
                    matches.forEach { retrieval += CoachFoodLookup.card(it) }
                }
            }
        }

        // 2) قاعدة المعرفة (تغذية + رياضة/استشفاء/مكملات)
        val kbHits = knowledgeBase.search(question, 4).filter { it.score >= 1.5 }.take(3)
        kbHits.forEach { hit ->
            retrieval += "معلومة (${hit.entry.title}): ${hit.entry.content.take(330)}"
        }

        // 3) مكتبة التدريب: مصطلحات، عضلات، أدوات، تمارين، برامج، إحماء، نصائح
        val training = snapshot.training
        if (training.loaded) {
            retrieval += glossaryMatches(qNorm, qTokens, qMeaning, snapshot)
            retrieval += muscleMatches(qNorm, qTokens, qMeaning, snapshot)
            retrieval += equipmentMatches(qNorm, qTokens, qMeaning, snapshot)
            retrieval += exerciseMatches(qNorm, qMeaning, snapshot)
            retrieval += programMatches(qNorm, qTokens, qMeaning, snapshot)
            retrieval += warmupMatches(qNorm, snapshot)
            retrieval += tipMatches(qNorm, qMeaning, snapshot)
        } else if (snapshot.exercises.isNotEmpty()) {
            // قاعدة تدريب Room فقط (قبل اكتمال تحميل الكتالوج)
            val muscle = detectMuscleAr(qNorm)
            if (muscle != null) {
                val list = snapshot.exercises.filter { it.muscleGroup == muscle }.take(4)
                if (list.isNotEmpty()) {
                    retrieval += "تمارين $muscle: " + list.joinToString("؛ ") { "${it.nameAr} (${it.sets}×${it.reps})" }
                }
            }
        }

        // مرجع سريع متاح في التطبيق عند الأسئلة التدريبية
        if (baseReply?.agent == CoachAgent.WORKOUT || qNorm.contains("تمرين") || qNorm.contains("برنامج") || qNorm.contains("عضل")) {
            if (training.loaded) {
                retrieval.add(
                    0,
                    "مكتبة التدريب في التطبيق: ${training.exercises.size} تمريناً • ${training.muscles.size} عضلة • " +
                        "${training.equipment.size} أداة • ${training.glossary.size} مصطلحاً • ${training.warmup.size} روتينات إحماء (${training.warmupItemCount()} حركة) • " +
                        "${snapshot.plans.size} برامج: " + snapshot.plans.joinToString("، ") { p -> "${p.name} (${p.daysPerWeek} ${if (p.daysPerWeek == 1) "جلسة" else "أيام"})" }.take(420)
                )
            }
        }

        val quickFacts = buildQuickFacts(snapshot, baseReply)
        return CoachContextBundle(
            userCard = userCard,
            retrieval = limitRetrieval(retrieval, 1650),
            foodMatches = foodMatches,
            quickFacts = quickFacts
        )
    }

    // ===================== بطاقة المستخدم =====================

    private fun buildUserCard(s: CoachSnapshot): String {
        val p = s.profile
        val plan = s.plan
        val b = StringBuilder()
        b.appendLine("الملف: ${p.name.ifBlank { "بدون اسم" }} • ${p.gender.label} • ${p.age} سنة • الطول ${coachFmt0(p.heightCm)} سم • الوزن ${coachFmt1(p.weightKg)} كغ • الهدف ${coachFmt1(p.targetWeightKg)} كغ • BMI ${coachFmt1(plan.bmi)} (${plan.bmiLabel})")
        b.appendLine("الهدف: ${p.goal.label} • النشاط: ${p.activityLevel.label} • مكان التمرين: ${p.workoutPlace.label} • الوجبات اليومية: ${p.mealsPerDay}")
        b.appendLine("خطة اليوم (محسوبة آلياً): ${coachFmtInt(plan.targetCalories)} سعرة • بروتين ${plan.proteinG}غ • كارب ${plan.carbsG}غ • دهون ${plan.fatG}غ • ألياف ${plan.fiberG}غ • ماء ${coachFmtInt(plan.waterMl)} مل • تغير الطاقة ${coachFmtInt(plan.calorieDelta)} سعرة • توقع أسبوعي ${String.format(Locale.US, "%.2f", plan.weeklyChangeKg)} كغ")

        val kcal = s.meals.sumOf { it.calories }.roundToInt()
        val protein = s.meals.sumOf { it.protein }
        val carbs = s.meals.sumOf { it.carbs }
        val fat = s.meals.sumOf { it.fat }
        val left = plan.targetCalories - kcal
        b.appendLine("اليوم ${s.date} (الساعة ${s.hour}): مستهلك ${coachFmtInt(kcal)} سعرة (بروتين ${coachFmt1(protein)}غ، كارب ${coachFmt1(carbs)}غ، دهون ${coachFmt1(fat)}غ) — المتبقي ${coachFmtInt(left)} سعرة.")
        if (s.meals.isNotEmpty()) {
            val list = s.meals.sortedBy { it.createdAt }.joinToString("؛ ") { m ->
                "${m.mealType.label}: ${m.name} ${coachFmt0(m.grams)}غ (${m.calories.roundToInt()} سعرة)"
            }
            b.appendLine("وجبات اليوم: ${list.take(300)}")
        } else {
            b.appendLine("لم تُسجّل وجبات اليوم بعد.")
        }
        b.appendLine("الماء اليوم: ${coachFmtInt(s.waterMl)} / ${coachFmtInt(plan.waterMl)} مل • الخطوات: ${coachFmtInt(s.activity?.steps ?: 0)} • دقائق النشاط: ${s.activity?.activeMinutes ?: 0}")
        if (s.todayWorkouts.isNotEmpty()) {
            b.appendLine("تمارين اليوم: " + s.todayWorkouts.joinToString("؛ ") { w ->
                "${w.planName} (${w.durationMin} دقيقة، ${w.caloriesBurned} سعرة، ${w.exercisesCount} تمرين)"
            }.take(200))
        } else {
            b.appendLine("لا يوجد تمرين مسجّل اليوم.")
        }
        b.appendLine("التقدم: سلسلة الالتزام ${s.streak} يوم • النقاط ${s.points}")

        val body = s.bodyHistory.ifEmpty { listOfNotNull(s.latestBody) }
        if (body.isNotEmpty()) {
            val latest = body.lastOrNull()
            val first = body.firstOrNull()
            val change = if (body.size >= 2 && latest?.weightKg != null && first?.weightKg != null) latest.weightKg - first.weightKg else null
            b.appendLine(
                "القياسات: آخر وزن ${latest?.weightKg?.let { coachFmt1(it) + " كغ" } ?: "غير مسجل"} (${latest?.date ?: "—"})" +
                    (change?.let { " • التغير منذ أول قياس ${String.format(Locale.US, "%+.1f", it)} كغ" } ?: "") +
                    (latest?.waistCm?.let { " • الخصر ${coachFmt1(it)} سم" } ?: "")
            )
        }
        val fc = s.forecast
        if (fc != null) {
            b.appendLine("توقع الوصول للهدف: ${fc.estimatedDate ?: "غير محدد"} (تغير أسبوعي متوقع ${String.format(Locale.US, "%+.2f", fc.weeklyRateKg)} كغ)")
        }
        if (s.recentMeals.isNotEmpty()) {
            val todayStr = s.date.toString()
            val byDate = s.recentMeals.filter { it.date != todayStr }.groupBy { it.date }
            if (byDate.isNotEmpty()) {
                val last = byDate.toSortedMap(reverseOrder()).entries.take(3).joinToString("؛ ") { (d, list) ->
                    "$d: ${coachFmtInt(list.sumOf { it.calories }.roundToInt())} سعرة (${list.size} عنصر)"
                }
                val avg = byDate.values.sumOf { list -> list.sumOf { it.calories } } / byDate.size
                b.appendLine("سجل آخر ${byDate.size} يوم: متوسط ${coachFmtInt(avg.roundToInt())} سعرة/يوم؛ أحدث الأيام: $last")
            }
        }
        if (s.workoutHistory.isNotEmpty()) {
            val last = s.workoutHistory.sortedByDescending { it.date }.take(4).joinToString("؛ ") { w ->
                "${w.date}: ${w.planName} (${w.durationMin} دقيقة، ${w.caloriesBurned} سعرة)"
            }
            b.appendLine("آخر التمارين المسجلة (إجمالي ${s.workoutHistory.size} جلسة): ${last.take(280)}")
        }
        val dp = s.dietPlan
        if (dp != null && dp.days.isNotEmpty()) {
            val firstMeals = dp.days.first().meals.joinToString("، ") { "${it.type.label} (${it.calories.roundToInt()} سعرة)" }
            b.appendLine("خطة غذائية محفوظة: ${dp.days.size} أيام • هدف ${coachFmtInt(dp.targetCalories)} سعرة وبروتين ${dp.targetProtein}غ • وجبات اليوم الأول: ${firstMeals.take(140)}")
        }
        if (p.favorites.isNotEmpty()) {
            val names = p.favorites.mapNotNull { id -> s.foods.firstOrNull { it.id == id }?.displayAr }.take(5)
            if (names.isNotEmpty()) b.appendLine("أطعمة مفضلة: ${names.joinToString("، ")}")
        }
        val mem = s.recentAnalyzedTitles.take(4)
        if (mem.isNotEmpty()) b.appendLine("وجبات محلّلة بالصورة مؤخراً: ${mem.joinToString("، ").take(160)}")
        return b.toString().trim().take(1850)
    }

    private fun buildQuickFacts(s: CoachSnapshot, baseReply: CoachReply?): List<String> {
        val out = ArrayList<String>()
        val kcal = s.meals.sumOf { it.calories }.roundToInt()
        val left = s.plan.targetCalories - kcal
        out += "السعرات المتبقية اليوم: ${coachFmtInt(left)} من ${coachFmtInt(s.plan.targetCalories)}"
        out += "الماء: ${coachFmtInt(s.waterMl)} من ${coachFmtInt(s.plan.waterMl)} مل"
        out += "البروتين المستهلك: ${coachFmt1(s.meals.sumOf { it.protein })} من ${s.plan.proteinG} غ"
        if (baseReply != null) out += "تصنيف الوكيل الحتمي: ${baseReply.agent.label}"
        return out
    }

    // ===================== استرجاع مكتبة التدريب =====================

    private fun glossaryMatches(qNorm: String, qTokens: List<String>, qMeaning: List<String>, s: CoachSnapshot): List<String> {
        val hits = s.training.glossary.mapNotNull { g ->
            val ar = coachNormalize(g.termAr)
            val en = coachNormalize(g.termEn)
            var sc = 0.0
            if (ar.length >= 3 && qNorm.contains(ar)) sc += 6.0
            if (en.length >= 2 && en.any { it.isLetter() } &&
                Regex("(?<![a-z0-9])" + Regex.escape(en) + "(?![a-z0-9])").containsMatchIn(qNorm)
            ) sc += 6.0
            val titleTokens = (ar + " " + en).split(" ").filter { it.length >= 3 }.map { coachCanonToken(it) }
            for (t in qMeaning) {
                if (titleTokens.any { tt -> tt == t || (tt.length >= 4 && t.length >= 4 && (tt.startsWith(t.take(4)) || t.startsWith(tt.take(4)))) }) sc += 2.0
            }
            if (sc >= 4.0) g to sc else null
        }.sortedByDescending { it.second }.take(2)
        return hits.map { (g, _) ->
            "مصطلح تدريبي — ${g.termAr} (${g.termEn}): ${g.definitionAr}" +
                if (g.exampleAr.isNotBlank()) " مثال: ${g.exampleAr.take(120)}" else ""
        }
    }

    private fun muscleMatches(qNorm: String, qTokens: List<String>, qMeaning: List<String>, s: CoachSnapshot): List<String> {
        val tr = s.training
        val muscle = tr.muscles.mapNotNull { m ->
            val keys = (listOf(m.nameAr, m.nameEn, m.id) + m.aliases).map { coachNormalize(it) }.filter { it.length >= 3 }
            var best = 0
            for (k in keys) {
                val hit = qNorm.contains(k) ||
                    qMeaning.any { t -> t.length >= 4 && (k.contains(t) || t.contains(k)) } ||
                    (k.split(" ").any { kt -> kt.length >= 4 && qMeaning.any { it == kt || it.startsWith(kt.take(4)) } })
                if (hit) best = maxOf(best, k.length)
            }
            if (best > 0) m to best else null
        }.sortedByDescending { it.second }.firstOrNull()?.first ?: return emptyList()
        val out = ArrayList<String>()
        out += "عضلة ${muscle.nameAr} (${muscle.nameEn}${if (muscle.scientificName.isNotBlank()) " — ${muscle.scientificName}" else ""}): ${muscle.summaryAr.take(180)} الوظيفة: ${muscle.functionAr.take(120)}"
        val exs = tr.exercisesForMuscle(muscle.id).take(4)
        if (exs.isNotEmpty()) {
            out += "تمارين ${muscle.nameAr} من مكتبة التطبيق: " + exs.joinToString("؛ ") { e ->
                "${e.nameAr} (${e.sets} مجموعات × ${e.reps}، راحة ${e.restSec} ثانية)"
            }
        }
        if (muscle.tipsAr.isNotEmpty()) out += "نصيحة ${muscle.nameAr}: ${muscle.tipsAr.first().take(130)}"
        return out
    }

    private fun equipmentMatches(qNorm: String, qTokens: List<String>, qMeaning: List<String>, s: CoachSnapshot): List<String> {
        val tr = s.training
        val equip = tr.equipment.mapNotNull { e ->
            val keys = (listOf(e.nameAr, e.nameEn, e.id) + e.aliases).map { coachNormalize(it) }.filter { it.length >= 3 }
            var best = 0
            for (k in keys) {
                val hit = qNorm.contains(k) || qMeaning.any { t -> t.length >= 4 && (k.contains(t) || t.contains(k)) }
                if (hit) best = maxOf(best, k.length)
            }
            if (best > 0) e to best else null
        }.sortedByDescending { it.second }.firstOrNull()?.first ?: return emptyList()
        val out = ArrayList<String>()
        out += "أداة تدريب — ${equip.nameAr} (${equip.nameEn}): ${equip.summaryAr.take(180)}"
        if (equip.usesAr.isNotEmpty()) out += "استخدامات ${equip.nameAr}: ${equip.usesAr.take(2).joinToString("؛ ").take(170)}"
        val exs = tr.exercisesForEquipment(equip.id).take(3)
        if (exs.isNotEmpty()) out += "تمارين بـ${equip.nameAr}: " + exs.joinToString("؛ ") { it.nameAr }
        return out
    }

    private fun exerciseMatches(qNorm: String, qMeaning: List<String>, s: CoachSnapshot): List<String> {
        if (qMeaning.isEmpty()) return emptyList()
        val tr = s.training
        val scored = tr.exercises.mapNotNull { ex ->
            val ar = coachNormalize(ex.nameAr)
            val en = coachNormalize(ex.nameEn)
            val nameTokens = (ar + " " + en).split(" ").filter { it.length >= 2 }.map { coachCanonToken(it) }.toSet()
            var sc = 0.0
            for (t in qMeaning) {
                if (t in nameTokens) { sc += 3.0; continue }
                if (t.length >= 3 && nameTokens.any { nt -> nt.length >= 3 && (nt == t || nt.startsWith(t.take(3)) && t.length >= 4 || t.startsWith(nt.take(4)) && nt.length >= 4) }) sc += 2.0
            }
            if (sc == 0.0) return@mapNotNull null
            // تعزيز إذا ذكرت العضلة أو الأداة مع التمرين
            val muscleAr = coachNormalize(ex.muscleGroup)
            if (qNorm.contains(muscleAr)) sc += 1.2
            if (qNorm.contains(coachNormalize(ex.equipmentAr))) sc += 0.8
            ex to sc
        }.sortedByDescending { it.second }.take(3)
        return scored.map { (ex, _) ->
            val steps = ex.instructions.take(2).joinToString(" ثم ")
            "تمرين — ${ex.nameAr} (${ex.nameEn}): عضلة ${ex.muscleGroup}${if (ex.secondaryMuscles.isNotEmpty()) " + مساعدة" else ""} • ${ex.equipmentAr} • ${ex.level} • ${ex.sets} مجموعات × ${ex.reps} • راحة ${ex.restSec} ثانية" +
                (if (steps.isNotBlank()) ". الخطوات: ${steps.take(220)}" else "") +
                (if (ex.tips.isNotBlank()) ". نصيحة: ${ex.tips.take(110)}" else "")
        }
    }

    private fun programMatches(qNorm: String, qTokens: List<String>, qMeaning: List<String>, s: CoachSnapshot): List<String> {
        val trainingTriggers = listOf("برنامج", "خطه", "خطة", "تقسيم", "نادي", "جيم", "منزل", "بيت", "دفع", "سحب", "ارجل", "أرجل", "علوي", "سفلي", "اول يوم", "أول يوم", "مبتدئ", "ايام", "أيام")
        if (trainingTriggers.none { qNorm.contains(coachNormalize(it)) }) return emptyList()
        val dayNum = Regex("([1-6])\\s*(يوم|ايام|أيام)").find(qNorm)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: when {
                qNorm.contains("ثلاث") -> 3
                qNorm.contains("اربع") || qNorm.contains("أربع") -> 4
                qNorm.contains("خمس") -> 5
                qNorm.contains("ست") -> 6
                else -> null
            }
        val infos = s.training.programs.associateBy { it.id }
        val scored = s.plans.mapNotNull { plan ->
            val info = infos[plan.id]
            val text = coachNormalize(listOf(plan.name, plan.description, info?.categoryAr.orEmpty(), info?.tagline.orEmpty()).joinToString(" "))
            var sc = 0.0
            if (qNorm.contains("اول يوم") || qNorm.contains("أول يوم")) {
                if (plan.id == "gym_first_day" || info?.category == "first_day") sc += 9.0
            }
            if (qNorm.contains("منزل") || qNorm.contains("بيت")) {
                if (plan.place == WorkoutPlace.HOME) sc += 6.0
            } else if (qNorm.contains("جيم") || qNorm.contains("نادي")) {
                if (plan.place == WorkoutPlace.GYM) sc += 4.0
            }
            if (dayNum != null && plan.daysPerWeek == dayNum) sc += 6.0
            for (t in qMeaning) {
                if (t in setOf("برنامج", "خطه", "خطة", "تقسيم", "ايام", "أيام", "يوم")) continue
                if (text.contains(t)) sc += 2.0
            }
            if (qNorm.contains("دفع") && (text.contains("دفع") || text.contains("push"))) sc += 1.5
            if (qNorm.contains("سحب") && (text.contains("سحب") || text.contains("pull"))) sc += 1.5
            if (qNorm.contains("ارجل") && (text.contains("ارجل") || text.contains("أرجل"))) sc += 1.5
            if (sc >= 3.0) plan to sc else null
        }.sortedByDescending { it.second }.take(2)
        if (scored.isEmpty()) return emptyList()
        val exNames = s.training.exercises.associate { it.id to it.nameAr }
        return scored.map { (plan, _) ->
            val info: TrainingProgramInfo? = infos[plan.id]
            val schedule = info?.schedule.orEmpty().ifEmpty { plan.days.map { PlanScheduleDay(it.weekday, it.title) } }
            val scheduleText = schedule.joinToString("؛ ") { "${it.dayAr}: ${it.focusAr}" }
            val dayIdx = pickDayIndex(plan, qNorm)
            val day = plan.days.getOrNull(dayIdx) ?: plan.days.firstOrNull()
            val itemsText = day?.let { d ->
                if (d.items.isNotEmpty()) {
                    d.items.take(6).joinToString("؛ ") { item ->
                        val name = exNames[item.exerciseId] ?: item.exerciseId
                        "$name ${item.sets}×${item.reps} (راحة ${item.restSec}ث)"
                    }
                } else d.exerciseIds.take(6).joinToString("؛ ") { exNames[it] ?: it }
            }.orEmpty()
            "برنامج — ${plan.name} (${plan.daysPerWeek} ${if (plan.daysPerWeek == 1) "جلسة" else "أيام"} أسبوعياً • ${plan.durationMin} دقيقة • ${plan.level} • ${plan.place.label}): ${plan.description.take(150)} " +
                "الجدول: ${scheduleText.take(260)}. " +
                (if (day != null) "اليوم المقترح (${day.title}): $itemsText. " else "") +
                (info?.tipsAr?.firstOrNull()?.let { "نصيحة البرنامج: ${it.take(110)}" } ?: "")
        }
    }

    private fun pickDayIndex(plan: me.rn0x.qiwam.domain.model.WorkoutPlan, qNorm: String): Int {
        val wanted = when {
            qNorm.contains("دفع") -> listOf("دفع", "push")
            qNorm.contains("سحب") -> listOf("سحب", "pull")
            qNorm.contains("ارجل") || qNorm.contains("أرجل") -> listOf("أرجل", "ارجل", "legs")
            qNorm.contains("علوي") -> listOf("علوي", "upper")
            qNorm.contains("سفلي") -> listOf("سفلي", "lower")
            else -> emptyList()
        }
        if (wanted.isEmpty()) return 0
        val idx = plan.days.indexOfFirst { d ->
            val t = coachNormalize(d.title + " " + d.focus)
            wanted.any { t.contains(coachNormalize(it)) }
        }
        return if (idx >= 0) idx else 0
    }

    private fun warmupMatches(qNorm: String, s: CoachSnapshot): List<String> {
        val triggers = listOf("احماء", "إحماء", "تسخين", "تهدئه", "تهدئة", "اطاله", "إطالة", "تمدد", "ستريتشينج", "cool down", "warmup")
        if (triggers.none { qNorm.contains(coachNormalize(it)) }) return emptyList()
        val routines = s.training.warmup
        if (routines.isEmpty()) return emptyList()
        val wantedId = when {
            qNorm.contains("علوي") || qNorm.contains("اعلى") -> "upper_warmup"
            qNorm.contains("سفلي") || qNorm.contains("ارجل") || qNorm.contains("أرجل") -> "lower_warmup"
            qNorm.contains("تهدئ") || qNorm.contains("تهدئة") || qNorm.contains("اطاله") || qNorm.contains("إطالة") -> "cool_down"
            else -> "general_warmup"
        }
        val exNames = s.training.exercises.associate { it.id to it.nameAr }
        val picked = (listOfNotNull(routines.firstOrNull { it.id == wantedId }) + routines.take(1)).distinctBy { it.id }.take(2)
        return picked.map { r ->
            val items = r.items.take(8).joinToString("، ") { it ->
                val name = exNames[it.exerciseId] ?: it.exerciseId
                "$name (${it.amountLabel})"
            }
            "روتين ${r.nameAr} (${r.minutes} دقائق): ${r.summaryAr.take(120)} الحركات: $items"
        }
    }

    private fun tipMatches(qNorm: String, qMeaning: List<String>, s: CoachSnapshot): List<String> {
        val tipKeywords = mapOf(
            "warmup" to listOf("احماء", "إحماء", "تسخين"),
            "overload" to listOf("حمل تدريجي", "ازيد", "أزيد", "تقدم"),
            "form-first" to listOf("اداء", "أداء", "فورم", "اصابه", "إصابة"),
            "compound-first" to listOf("مركب", "عزل"),
            "rep-range" to listOf("تكرار", "مجموعات"),
            "rest" to listOf("راحه", "راحة", "بين المجموعات"),
            "log" to listOf("سجل", "تسجيل", "تتبع"),
            "warmup-sets" to listOf("مجموعات احماء", "مجموعات إحماء"),
            "pain" to listOf("الم", "ألم", "وجع", "توقف"),
            "sleep" to listOf("نوم", "انام", "سهر"),
            "protein" to listOf("بروتين"),
            "surplus" to listOf("فائض", "زيادة وزن", "تضخيم"),
            "carbs" to listOf("كارب", "كربوهيدرات", "نشويات"),
            "hydration" to listOf("ماء", "اشرب", "أشرب", "ترطيب"),
            "rest-days" to listOf("راحه", "راحة", "يوم راحة"),
            "doms" to listOf("doms", "شد عضلي", "وجع العضلات", "الم العضلات"),
            "deload" to listOf("ديلود", "تخفيف", "ارهاق", "إرهاق"),
            "supplements" to listOf("مكمل", "مكملات", "كرياتين", "بروتين بودرة"),
            "consistency" to listOf("انتظام", "التزام", "استمرار", "كسل", "حماس", "تحفيز"),
            "progress-photos" to listOf("صور", "قياس", "محيط", "تقدم"),
            "patience" to listOf("صبر", "وقت", "نتائج")
        )
        val hits = s.training.tips.mapNotNull { tip ->
            val titleTokens = coachNormalize(tip.titleAr).split(" ").filter { it.length >= 3 }.map { coachCanonToken(it) }
            var sc = 0.0
            for (t in qMeaning) {
                if (titleTokens.any { tt -> tt == t || (tt.length >= 4 && t.length >= 4 && tt.startsWith(t.take(4))) }) sc += 2.2
            }
            val kws = tipKeywords[tip.id].orEmpty()
            if (kws.any { qNorm.contains(coachNormalize(it)) }) sc += 3.5
            if (sc >= 2.2) tip to sc else null
        }.sortedByDescending { it.second }.take(2)
        return hits.map { (tip, _) -> "نصيحة (${tip.titleAr}): ${tip.bodyAr.take(250)}" }
    }

    private fun detectMuscleAr(qNorm: String): String? = when {
        qNorm.contains("صدر") -> "الصدر"
        qNorm.contains("ظهر") || qNorm.contains("عقله") || qNorm.contains("عقلة") -> "الظهر"
        qNorm.contains("ترابيس") || qNorm.contains("تربس") -> "الترابيس"
        qNorm.contains("اكتاف") || qNorm.contains("أكتاف") || qNorm.contains("كتف") -> "الأكتاف"
        qNorm.contains("بايسبس") || qNorm.contains("باي") || qNorm.contains("ذراع") -> "البايسبس"
        qNorm.contains("ترايسبس") || qNorm.contains("تراي") -> "الترايسبس"
        qNorm.contains("ساعد") || qNorm.contains("قبضه") || qNorm.contains("قبضة") -> "الساعد"
        qNorm.contains("بطن") || qNorm.contains("كور") || qNorm.contains("جذع") -> "البطن"
        qNorm.contains("جلوتس") || qNorm.contains("ارداف") || qNorm.contains("أرداف") || qNorm.contains("مؤخره") -> "الأرداف"
        qNorm.contains("خلفيه") || qNorm.contains("خلفية") || qNorm.contains("همسترينج") -> "خلفية الفخذ"
        qNorm.contains("سمانه") || qNorm.contains("سمانة") || qNorm.contains("بتل") -> "السمانة"
        qNorm.contains("ارجل") || qNorm.contains("أرجل") || qNorm.contains("سكوات") || qNorm.contains("قرفصاء") || qNorm.contains("فخذ") -> "أمامية الفخذ"
        qNorm.contains("كارديو") || qNorm.contains("جري") || qNorm.contains("مشايه") || qNorm.contains("مشاية") -> "الكارديو والقلب"
        qNorm.contains("رقبه") || qNorm.contains("رقبة") -> "الرقبة"
        else -> null
    }

    private fun limitRetrieval(items: List<String>, maxChars: Int): List<String> {
        val out = ArrayList<String>()
        var used = 0
        for (raw in items) {
            val t = raw.trim()
            if (t.isEmpty()) continue
            val remain = maxChars - used
            if (remain <= 40) break
            val piece = if (t.length <= remain) t else t.take(remain)
            out += piece
            used += piece.length
        }
        return out
    }
}
