package me.rn0x.qiwam

import com.google.gson.Gson
import me.rn0x.qiwam.ai.CoachAgent
import me.rn0x.qiwam.ai.CoachDataContext
import me.rn0x.qiwam.ai.CoachEngine
import me.rn0x.qiwam.ai.CoachFoodLookup
import me.rn0x.qiwam.ai.CoachReply
import me.rn0x.qiwam.ai.CoachReplySource
import me.rn0x.qiwam.ai.CoachSnapshot
import me.rn0x.qiwam.ai.CoachTextGenerator
import me.rn0x.qiwam.ai.GemmaCoach
import me.rn0x.qiwam.ai.KnowledgeBase
import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.BodyMetric
import me.rn0x.qiwam.domain.model.ChatMessage
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.PlanDay
import me.rn0x.qiwam.domain.model.PlanItem
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.model.WorkoutLog
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import me.rn0x.qiwam.domain.training.EquipmentInfo as TrainEquipment
import me.rn0x.qiwam.domain.training.GlossaryTerm
import me.rn0x.qiwam.domain.training.MuscleInfo
import me.rn0x.qiwam.domain.training.TrainingCatalogData
import me.rn0x.qiwam.domain.training.TrainingExercise
import me.rn0x.qiwam.domain.training.TrainingProgramInfo
import me.rn0x.qiwam.domain.training.WarmupRoutine
import me.rn0x.qiwam.domain.training.WorkoutTip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/**
 * اختبارات المرحلة 34 — المدرب الذكي الهجين:
 * قاعدة المعارف الرياضية، سياق المستخدم الكامل، الاسترجاع من مكتبة التدريب وقاعدة الغذاء،
 * مسار Gemma (تفكير عميق → رد)، التنظيف، الرجوع الحتمي عند الفشل، والسلامة.
 */
class CoachGemmaTest {

    private val gson = Gson()

    // ==== تغليفات قراءة أصول التدريب (نفس مخطط TrainingCatalog) ====
    private data class MusclesFile(val muscles: List<MuscleInfo> = emptyList())
    private data class EquipmentFile(val equipment: List<TrainEquipment> = emptyList())
    private data class ExercisesFile(val exercises: List<TrainingExercise> = emptyList())
    private data class GlossaryFile(val terms: List<GlossaryTerm> = emptyList())
    private data class WarmupFile(val routines: List<WarmupRoutine> = emptyList())
    private data class TipsFile(val tips: List<WorkoutTip> = emptyList())
    private data class ProgramsFile(val plans: List<TrainingProgramInfo> = emptyList())

    private data class SeedItem(val exerciseId: String = "", val sets: Int = 3, val reps: String = "", val restSec: Int = 60, val note: String = "")
    private data class SeedDay(val day: Int = 1, val title: String = "", val exerciseIds: List<String> = emptyList(), val rounds: Int = 3,
                               val focus: String = "", val weekday: String = "", val items: List<SeedItem> = emptyList())
    private data class SeedPlan(val id: String = "", val name: String = "", val description: String = "", val place: String = "home",
                                val level: String = "مبتدئ", val goal: String = "", val daysPerWeek: Int = 3, val durationMin: Int = 45,
                                val caloriesEst: Int = 250, val days: List<SeedDay> = emptyList())
    private data class PlansFile(val plans: List<SeedPlan> = emptyList())

    private fun read(path: String) = TestData.readAsset(path)

    private val training: TrainingCatalogData by lazy {
        TrainingCatalogData(
            loaded = true,
            muscles = gson.fromJson(read("data/training/muscles.json"), MusclesFile::class.java).muscles,
            equipment = gson.fromJson(read("data/training/equipment.json"), EquipmentFile::class.java).equipment,
            exercises = gson.fromJson(read("data/exercises.json"), ExercisesFile::class.java).exercises,
            glossary = gson.fromJson(read("data/training/glossary.json"), GlossaryFile::class.java).terms,
            warmup = gson.fromJson(read("data/training/warmup.json"), WarmupFile::class.java).routines,
            tips = gson.fromJson(read("data/training/tips.json"), TipsFile::class.java).tips,
            programs = gson.fromJson(read("data/workout_plans.json"), ProgramsFile::class.java).plans
        )
    }

    private val plans: List<WorkoutPlan> by lazy {
        gson.fromJson(read("data/workout_plans.json"), PlansFile::class.java).plans.map { p ->
            val place = when (p.place) { "home" -> WorkoutPlace.HOME; "gym" -> WorkoutPlace.GYM; else -> WorkoutPlace.BOTH }
            WorkoutPlan(
                p.id, p.name, p.description, place, p.level, p.goal, p.daysPerWeek, p.durationMin, p.caloriesEst,
                p.days.map { d ->
                    PlanDay(
                        day = d.day, title = d.title, exerciseIds = d.exerciseIds, rounds = d.rounds,
                        focus = d.focus, weekday = d.weekday,
                        items = d.items.map { PlanItem(it.exerciseId, it.sets, it.reps, it.restSec, it.note) }
                    )
                }
            )
        }
    }

    private val profile = UserProfile(
        name = "ريان", gender = Gender.MALE, age = 30, heightCm = 180.0, weightKg = 90.0,
        targetWeightKg = 80.0, activityLevel = ActivityLevel.LIGHT, goal = Goal.LOSE, pace = Pace.MODERATE,
        workoutPlace = WorkoutPlace.BOTH
    )
    private val plan = NutritionCalculator.calculate(profile, LocalDate.of(2026, 12, 18))

    private val kb: KnowledgeBase by lazy {
        KnowledgeBase.fromEntries(
            KnowledgeBase.entriesFromJson(TestData.kbJson) +
                KnowledgeBase.entriesFromJson(read("data/training/coach_kb.json"))
        )
    }
    private val coach = CoachEngine(kb)
    private val gemma = GemmaCoach(coach, kb)

    private fun mealsToday(): List<MealEntry> = listOf(
        MealEntry(date = "2026-12-18", mealType = MealType.BREAKFAST, name = "شوفان بالحليب", grams = 250.0, calories = 240.0, protein = 12.0, carbs = 40.0, fat = 6.0),
        MealEntry(date = "2026-12-18", mealType = MealType.LUNCH, name = "كبسة دجاج", grams = 350.0, calories = 580.0, protein = 38.0, carbs = 70.0, fat = 18.0)
    )

    private fun snapshot(
        meals: List<MealEntry> = mealsToday(),
        hour: Int = 14,
        deep: Boolean = true
    ): CoachSnapshot = CoachSnapshot(
        profile = profile, plan = plan, date = LocalDate.of(2026, 12, 18), hour = hour,
        meals = meals, waterMl = 750,
        activity = DailyActivity(date = "2026-12-18", steps = 3200, activeMinutes = 25, caloriesBurned = 130),
        latestBody = BodyMetric(id = 2, date = "2026-12-17", weightKg = 88.6, waistCm = 96.0),
        exercises = emptyList(), plans = plans, foods = TestData.nutritionFoods,
        streak = 5, points = 320,
        todayWorkouts = listOf(WorkoutLog(id = 3, date = "2026-12-18", planName = "برنامج 3 أيام — دفع / سحب / أرجل", durationMin = 40, caloriesBurned = 260, exercisesCount = 5, totalSets = 15)),
        training = training,
        workoutHistory = listOf(
            WorkoutLog(id = 1, date = "2026-12-14", planName = "برنامج 3 أيام — دفع / سحب / أرجل", durationMin = 48, caloriesBurned = 300, exercisesCount = 6, totalSets = 18),
            WorkoutLog(id = 2, date = "2026-12-16", planName = "برنامج 3 أيام — دفع / سحب / أرجل", durationMin = 42, caloriesBurned = 255, exercisesCount = 5, totalSets = 15),
            WorkoutLog(id = 3, date = "2026-12-18", planName = "برنامج 3 أيام — دفع / سحب / أرجل", durationMin = 40, caloriesBurned = 260, exercisesCount = 5, totalSets = 15)
        ),
        bodyHistory = listOf(
            BodyMetric(id = 1, date = "2026-12-01", weightKg = 90.2, waistCm = 99.0),
            BodyMetric(id = 2, date = "2026-12-17", weightKg = 88.6, waistCm = 96.0)
        ),
        recentMeals = listOf(
            MealEntry(date = "2026-12-17", mealType = MealType.LUNCH, name = "كبسة دجاج", grams = 350.0, calories = 580.0, protein = 38.0, carbs = 70.0, fat = 18.0),
            MealEntry(date = "2026-12-17", mealType = MealType.DINNER, name = "بيض مسلوق", grams = 150.0, calories = 230.0, protein = 18.0, carbs = 2.0, fat = 16.0),
            MealEntry(date = "2026-12-16", mealType = MealType.LUNCH, name = "أرز ودجاج", grams = 400.0, calories = 610.0, protein = 40.0, carbs = 75.0, fat = 14.0)
        ),
        chatHistory = listOf(
            ChatMessage(id = 10, role = "user", agent = "", text = "كيف ألتزم بالتمرين؟"),
            ChatMessage(id = 11, role = "assistant", agent = "WELLNESS", text = "ابدأ بخطوة صغيرة اليوم.")
        ),
        recentAnalyzedTitles = listOf("برجر لحم (576 سعرة)")
    )

    // ===================== 1) قاعدة المعارف الرياضية =====================

    @Test fun `fitness knowledge base is bundled and retrieves sport topics`() {
        val entries = KnowledgeBase.entriesFromJson(read("data/training/coach_kb.json"))
        assertTrue("عدد مواضيع المدرب ${entries.size}", entries.size >= 55)
        assertEquals(entries.size, entries.map { it.id }.toSet().size)
        val arabic = Regex("[\u0600-\u06FF]")
        entries.forEach { e ->
            assertTrue("معرّف ${e.id}", e.id.isNotBlank())
            assertTrue("عنوان ${e.id}", e.title.isNotBlank() && arabic.containsMatchIn(e.title))
            assertTrue("محتوى ${e.id}", e.content.length >= 80 && arabic.containsMatchIn(e.content))
            assertTrue("كلمات مفتاحية ${e.id}", e.keywords.isNotEmpty())
        }
        val mergedSize = KnowledgeBase.entriesFromJson(TestData.kbJson).size + entries.size
        assertTrue("قاعدة المعرفة الموحدة $mergedSize", mergedSize >= 85)
        assertEquals("creatine", kb.search("هل الكرياتين آمن للعضلات؟", 1).first().entry.id)
        assertEquals("rpe_rir", kb.search("وش يعني RPE؟", 1).first().entry.id)
        assertEquals("doms", kb.search("عندي آلام العضلات المتأخرة DOMS", 1).first().entry.id)
        val gain = kb.search("كيف أزيد وزني وأبني عضلات؟", 3).map { it.entry.id }
        assertTrue("بناء العضلات: $gain", gain.any { it == "muscle_gain" || it == "surplus" || it == "protein_total" })
        val plateau = kb.search("وزني وقف ما ينزل وش الحل؟", 3).map { it.entry.id }
        assertTrue("ثبات الوزن: $plateau", plateau.any { it == "fat_loss" || it == "plateau_training" || it == "refeed_diet_break" })
        assertTrue(kb.search("كم أشرب ماء", 1).first().entry.id in setOf("water", "hydration_training"))
        assertTrue(kb.search("كم بروتين أحتاج", 1).first().entry.id in setOf("protein", "protein_total"))
    }

    @Test fun `coach routes fitness vocabulary and glossary to workout agent`() {
        assertEquals(CoachAgent.WORKOUT, coach.classify(kb.normalize("أعطني برنامج منزلي بدون أدوات للمبتدئين")))
        assertEquals(CoachAgent.WORKOUT, coach.classify(kb.normalize("وش يعني RPE وكيف أستخدمه؟")))
        assertEquals(CoachAgent.NUTRITION, coach.classify(kb.normalize("أريد برنامج غذائي لخسارة الوزن")))
        val program = coach.reply("أعطني برنامج منزلي بدون أدوات للمبتدئين", snapshot())
        assertEquals(CoachAgent.WORKOUT, program.agent)
        assertTrue("خطة التدريب المنزلية: ${program.text}", program.text.contains("برنامج") || program.text.contains("خطة"))
        assertTrue("ذِكر الأيام أو الدقائق: ${program.text}", program.text.contains("دقيقة") || program.text.contains("أيام"))
    }

    // ===================== 2) سياق المستخدم الكامل =====================

    @Test fun `context builder includes profile plan today progress workouts and body history`() {
        val s = snapshot()
        val base = coach.reply("لخّص يومي", s)
        val bundle = CoachDataContext.build("حلّل يومي وأعطني نصائح", s, base, kb)
        val card = bundle.userCard
        assertTrue("الاسم", card.contains("ريان"))
        assertTrue("هدف السعرات", card.contains(String.format(Locale.US, "%,d", plan.targetCalories)))
        assertTrue("الماء", card.contains("الماء اليوم: 750"))
        assertTrue("الخطوات", card.contains("الخطوات: 3,200"))
        assertTrue("المتبقي", card.contains("المتبقي"))
        assertTrue("ملخص السلسلة", card.contains("سلسلة الالتزام 5"))
        assertTrue("وجبة اليوم", card.contains("كبسة دجاج"))
        assertTrue("تمرين اليوم", card.contains("برنامج 3 أيام"))
        assertTrue("آخر التمارين", card.contains("آخر التمارين المسجلة"))
        assertTrue("تغير الوزن", card.contains("التغير منذ أول قياس") && card.contains("-1.6"))
        assertTrue("متوسط الأيام", card.contains("متوسط") && card.contains("سعرة/يوم"))
        assertTrue("وجبة محللة", card.contains("برجر لحم"))
        assertTrue("مسترجعات غير فارغة", bundle.retrieval.isNotEmpty())
        assertTrue("حقائق سريعة", bundle.quickFacts.any { it.contains("السعرات المتبقية") })
        assertTrue("بطاقة ضمن الميزانية", card.length <= 1850)
    }

    // ===================== 3) الاسترجاع من مكتبة التدريب والغذاء =====================

    @Test fun `retrieval grounds exercises muscles glossary programs warmup and tips`() {
        val s = snapshot()
        fun retrievalFor(q: String): String =
            CoachDataContext.build(q, s, coach.reply(q, s), kb).retrievalText

        val squat = retrievalFor("كيف أسوي سكوات؟")
        assertTrue("شرح السكوات: $squat", squat.contains("القرفصاء") && squat.contains("مجموعات"))

        val chest = retrievalFor("أعطني تمارين الصدر")
        assertTrue("عضلة الصدر: $chest", chest.contains("عضلة الصدر"))
        assertTrue("تمارين الصدر: $chest", chest.contains("الضغط على البنش") || chest.contains("الصدر"))

        val rpe = retrievalFor("وش يعني RPE؟")
        assertTrue("مصطلح RPE: $rpe", rpe.contains("مقياس الجهد المدرك"))

        val program = retrievalFor("أبي برنامج 4 أيام")
        assertTrue("برنامج 4 أيام: $program", program.contains("برنامج 4 أيام"))
        assertTrue("جدول البرنامج: $program", program.contains("السبت") && program.contains("علوي"))

        val warmup = retrievalFor("كيف أسوي إحماء قبل التمرين؟")
        assertTrue("الإحماء: $warmup", warmup.contains("روتين") && warmup.contains("دقائق"))

        val sleep = retrievalFor("نصائح للنوم والتعافي")
        assertTrue("نوم: $sleep", sleep.contains("نوم") || sleep.contains("النوم"))

        val dumbbell = retrievalFor("تمارين الدمبل")
        assertTrue("الدمبل: $dumbbell", dumbbell.contains("الدمبل") || dumbbell.contains("دمبل"))

        val kbQ = retrievalFor("هل الكرياتين آمن؟")
        assertTrue("الكرياتين: $kbQ", kbQ.contains("الكرياتين"))
    }

    @Test fun `food questions are answered from the local food database`() {
        assertEquals("كبسه", CoachFoodLookup.candidate("كم سعرة في كبسة؟"))
        assertTrue(CoachFoodLookup.looksLikeFoodQuestion("كم بروتين في صدر الدجاج؟"))
        assertFalse(CoachFoodLookup.looksLikeFoodQuestion("كيف أتمرن في المنزل؟"))
        val kabsa = CoachFoodLookup.search(TestData.nutritionFoods, "كبسة دجاج", 3)
        assertTrue("نتائج الكبسة", kabsa.isNotEmpty())
        assertTrue(kabsa.first().nameAr.contains("كبسة دجاج"))
        assertTrue(CoachFoodLookup.card(kabsa.first()).contains("162"))
        assertTrue(CoachFoodLookup.search(TestData.nutritionFoods, "كبسة", 2).isNotEmpty())

        val s = snapshot()
        val reply = coach.reply("كم سعرة في كبسة دجاج؟", s)
        assertEquals(CoachAgent.NUTRITION, reply.agent)
        assertTrue("رد السعرات: ${reply.text}", reply.text.contains("كبسة دجاج") && reply.text.contains("162"))
        val generic = coach.reply("كم سعرة في كبسة؟", s)
        assertTrue("رد الكبسة العامة: ${generic.text}", generic.text.contains("كبسة") && generic.text.contains("سعرة"))
        // سؤال الملخص ما زال يعمل
        val summary = coach.reply("كم سعرة متبقية؟", s)
        assertTrue(summary.text.contains("المتبقي"))
        // سياق الطعام يُرفق مع الاسترجاع
        val bundle = CoachDataContext.build("كم سعرة في كبسة دجاج؟", s, reply, kb)
        assertTrue("سياق الطعام", bundle.foodMatches.isNotEmpty() && bundle.retrievalText.contains("162"))
    }

    // ===================== 4) مسار Gemma + التفكير العميق =====================

    private class FakeGen(private val answers: List<String?>) : CoachTextGenerator {
        val calls = ArrayList<Triple<String, String, Int>>()
        val extras = ArrayList<Pair<Float, Int>>()
        override fun generate(systemPrompt: String, userPrompt: String, maxTokens: Int, temperature: Float, topK: Int): String? {
            calls += Triple(systemPrompt, userPrompt, maxTokens)
            extras += temperature to topK
            val idx = calls.size - 1
            return answers.getOrNull(idx)
        }
    }

    @Test fun `gemma runs deep thinking then final answer with data and keeps specialist agent`() {
        val s = snapshot()
        val base = coach.reply("كيف أسوي سكوات؟", s)
        val gen = FakeGen(listOf(
            "نوع السؤال: شرح تمرين\n- المستخدم وزنه 90 وهدفه خسارة الوزن\n- أذكر الخطوات الصحيحة وأبدأ بوزن خفيف",
            "أهلاً ريان! السكوات تمرين ممتاز للأرجل.\n\n- ثبّت قدميك بعرض الكتفين وشدّ بطنك.\n- انزل ببطء حتى تقارب الموازي ثم ادفع الأرض بكعبيك.\n- ابدأ بوزن خفيف وزده تدريجياً.\n\nنصيحة: جرّب 3 مجموعات × 10 تكرارات هذا الأسبوع."
        ))
        val reply = gemma.reply("كيف أسوي سكوات؟", s, gen, deepThinking = true)
        assertEquals(2, gen.calls.size)
        assertEquals(GemmaCoach.THINK_MAX_TOKENS, gen.calls[0].third)
        assertEquals(GemmaCoach.ANSWER_MAX_TOKENS, gen.calls[1].third)
        assertEquals(CoachAgent.WORKOUT, reply.agent)
        assertEquals(CoachReplySource.GEMMA_DEEP, reply.source)
        assertTrue(reply.thinking.contains("شرح تمرين"))
        assertTrue(reply.text.startsWith("أهلاً ريان"))
        assertFalse("لا يُعرض التفكير الداخلي في الرد", reply.text.contains("نوع السؤال"))
        // سياق البيانات موجود في مطالبة الرد النهائي
        val finalPrompt = gen.calls[1].second
        assertTrue(finalPrompt.contains("ريان") && finalPrompt.contains("90.0"))
        assertTrue(finalPrompt.contains("القرفصاء") || finalPrompt.contains("تمارين"))
        assertTrue(finalPrompt.contains("شرح تمرين"))
        assertTrue(finalPrompt.contains("كيف أسوي سكوات؟"))
        assertTrue("ذاكرة المحادثة: $finalPrompt", finalPrompt.contains("المحادثة السابقة") && finalPrompt.contains("كيف ألتزم بالتمرين"))
        // اقتراحات الوكيل محفوظة
        assertTrue(reply.suggestions.isNotEmpty())
    }

    @Test fun `quick mode does a single gemma pass`() {
        val s = snapshot()
        val gen = FakeGen(listOf("أهلاً ريان! هذا رد سريع ومباشر عن السؤال.\n\n- نقطة أولى عملية.\n- نقطة ثانية."))
        val reply = gemma.reply("وش أفضل تمرين صدر؟", s, gen, deepThinking = false)
        assertEquals(1, gen.calls.size)
        assertEquals(CoachReplySource.GEMMA, reply.source)
        assertTrue(reply.thinking.isBlank())
        assertTrue(reply.text.contains("رد سريع"))
    }

    @Test fun `gemma failure or garbage falls back to deterministic reply`() {
        val s = snapshot()
        val question = "أريد تمرين بطن في المنزل"
        val base = coach.reply(question, s)
        // null
        val r1 = gemma.reply(question, s, FakeGen(listOf(null, null)), deepThinking = true)
        assertEquals(CoachReplySource.RULES, r1.source)
        assertEquals(base.text, r1.text)
        assertEquals(base.agent, r1.agent)
        // نص بلا عربية / قصير جداً
        val r2 = gemma.reply(question, s, FakeGen(listOf("ok", "hello world this is not arabic at all, just noise 12345")), deepThinking = false)
        assertEquals(CoachReplySource.RULES, r2.source)
        assertEquals(base.text, r2.text)
        // استثناء من المولّد
        val throwing = CoachTextGenerator { _, _, _, _, _ -> throw IllegalStateException("native crash") }
        val r3 = gemma.reply(question, s, throwing, deepThinking = true)
        assertEquals(CoachReplySource.RULES, r3.source)
        assertEquals(base.text, r3.text)
        // رسالة خطأ JSON من الجسر
        val r4 = gemma.reply(question, s, FakeGen(listOf("{\"error\":\"prompt too long\"}", "{\"error\":\"prompt too long\"}")), deepThinking = false)
        assertEquals(CoachReplySource.RULES, r4.source)
        assertEquals(base.text, r4.text)
    }

    @Test fun `gemma output is cleaned from control tokens labels and code fences`() {
        val s = snapshot()
        val raw = "<start_of_turn>model\nالرد النهائي: <|channel|>أهلاً ريان! هذه إجابة نظيفة عن السؤال.\n\n- نقطة أولى.\n- نقطة ثانية.<end_of_turn>"
        val r1 = gemma.reply("نصائح للتمرين", s, FakeGen(listOf(raw)), deepThinking = false)
        assertFalse(r1.text.contains("<|channel|>"))
        assertEquals(CoachReplySource.GEMMA, r1.source)
        assertFalse(r1.text.contains("<start_of_turn>"))
        assertFalse(r1.text.contains("<end_of_turn>"))
        assertFalse(r1.text.contains("الرد النهائي:"))
        assertTrue(r1.text.startsWith("أهلاً ريان"))
        val fenced = "```\nأهلاً ريان! هذه إجابة داخل أسوار شيفرة ويجب تنظيفها.\n- نصيحة عملية.\n```"
        val r2 = gemma.reply("نصائح للتمرين", s, FakeGen(listOf(fenced)), deepThinking = false)
        assertTrue(r2.text.startsWith("أهلاً ريان"))
        assertFalse(r2.text.contains("```"))
        val withThink = "أفكر بهدوء في السؤال...\n</think>\nأهلاً ريان! هذه الإجابة بعد قناة التفكير.\n- خطوة عملية."
        val r3 = gemma.reply("نصائح للتمرين", s, FakeGen(listOf(withThink)), deepThinking = false)
        assertTrue(r3.text.startsWith("أهلاً ريان"))
        assertFalse(r3.text.contains("أفكر بهدوء"))
    }

    // ===================== 5) السلامة والتنبيهات =====================

    @Test fun `pain questions stay on deterministic safety path without calling gemma`() {
        val s = snapshot()
        val gen = FakeGen(listOf("نص طويل بما يكفي ليكون إجابة عربية لكنه لن يُستخدم أبداً في حالة الألم"))
        val reply = gemma.reply("عندي ألم في ظهري أثناء التمرين", s, gen, deepThinking = true)
        assertEquals(CoachReplySource.RULES, reply.source)
        assertEquals(0, gen.calls.size)
        assertTrue("يجب النصح بالتوقف: ${reply.text}", reply.text.contains("توقف") || reply.text.contains("توقّف"))
        assertEquals(CoachAgent.WORKOUT, reply.agent)
    }

    @Test fun `nutrition answers get a medical disclaimer when missing`() {
        val s = snapshot()
        val gen = FakeGen(listOf(
            "أنت تحتاج حوالي 160 غراماً من البروتين يومياً موزعة على أربع وجبات.\n\n- وزّع البروتين على الوجبات.\n- اختر مصادر متنوعة.",
            "أنت تحتاج حوالي 160 غراماً من البروتين يومياً موزعة على أربع وجبات.\n\n- وزّع البروتين على الوجبات.\n- اختر مصادر متنوعة."
        ))
        val reply = gemma.reply("كم بروتين أحتاج؟", s, gen, deepThinking = true)
        assertEquals(CoachReplySource.GEMMA_DEEP, reply.source)
        assertTrue("تنبيه طبي: ${reply.text}", reply.text.contains("تنبيه") && reply.text.contains("طبيب"))
    }

    @Test fun `answer prompt remains within native context char budget`() {
        val s = snapshot()
        val longQ = "أريد برنامجاً منزلياً بدون أدوات لبناء عضلات الصدر والبطن وأعاني من ضعف اللياقة وأتمرن 3 أيام فقط في الأسبوع مع تفاصيل التكرارات والراحة والتغذية المناسبة وأريد نصائح للنوم والماء والتحفيز ".repeat(3)
        val base = coach.reply(longQ.take(500), s)
        val bundle = CoachDataContext.build(longQ.take(500), s, base, kb)
        val (sys, user) = gemma.buildAnswerPrompt(longQ.take(500), s, base, bundle, "تفكير ".repeat(80))
        assertTrue("مطالبة الرد ${user.length}", user.length <= 5600)
        assertTrue(sys.length in 200..2400)
        assertEquals(1, Regex("\\[بيانات المستخدم الحالية]").findAll(user).count())
        val (_, thinkUser) = gemma.buildThinkPrompt(longQ.take(500), s, base, bundle)
        assertTrue("مطالبة التفكير ${thinkUser.length}", thinkUser.length <= 4800)
        assertNotNull(base.suggestions.firstOrNull())
    }
}
