package me.rn0x.qiwam.ai

import me.rn0x.qiwam.domain.model.ChatMessage

/** مولّد نص Gemma المحلي (يُمرَّر من طبقة Android أو مولّد وهمي في الاختبارات). */
fun interface CoachTextGenerator {
    fun generate(
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        temperature: Float,
        topK: Int
    ): String?
}

/**
 * المدرب الذكي الهجين (Phase 34):
 *  1) محرك القواعد [CoachEngine] يحدد الوكيل المتخصص والحقائق والأرقام الحتمية (وسادة أمان وبديل دائم).
 *  2) [CoachDataContext] يبني بطاقة بيانات المستخدم الكاملة ويستخرج المعرفة الأكثر صلة من قاعدة الغذاء
 *     وقاعدة المعرفة ومكتبة التدريب (تمارين/عضلات/معدات/مصطلحات/برامج/إحماء/نصائح).
 *  3) Gemma 4 E2B المحلي يجيب نصاً عربياً حراً بأخذ عينات: جولة «تفكير عميق» داخلية موجزة ثم جولة صياغة
 *     الرد النهائي مع الالتزام ببيانات المستخدم. أي فشل/غياب نموذج → يرجع رد المحرك الحتمي كما هو.
 * كل شيء داخل الجهاز بلا إنترنت. الأرقام من بيانات المستخدم والقاعدة فقط، ولا تُقبل أرقام مخترعة من النموذج
 * بالمقارنة مع المسودة الحتمية في المطالبة.
 */
class GemmaCoach(
    private val engine: CoachEngine,
    private val knowledgeBase: KnowledgeBase
) {

    fun reply(
        question: String,
        snapshot: CoachSnapshot,
        generator: CoachTextGenerator,
        deepThinking: Boolean = true,
        onStage: (String) -> Unit = {}
    ): CoachReply {
        val t0 = System.nanoTime()
        val base = engine.reply(question, snapshot)
        val qNorm = coachNormalize(question)
        // أسئلة الألم/الإصابة الحادة: إجابة السلامة الحتمية فورية ولا تُترك للنموذج.
        if (mentionsAcutePain(qNorm)) {
            return base.copy(source = CoachReplySource.RULES, latencyMs = elapsedMs(t0))
        }
        onStage("أقرأ بياناتك وسجلك…")
        val bundle = CoachDataContext.build(question, snapshot, base, knowledgeBase)

        var thinking = ""
        if (deepThinking) {
            onStage("أفكّر مع Gemma 4 E2B…")
            val (thinkSys, thinkUser) = buildThinkPrompt(question, snapshot, base, bundle)
            val rawThink = runCatching { generator.generate(thinkSys, thinkUser, THINK_MAX_TOKENS, TEMP_THINK, 30) }.getOrNull()
            thinking = cleanThinking(rawThink)
        }

        onStage("أصوغ الرد النهائي…")
        val (answerSys, answerUser) = buildAnswerPrompt(question, snapshot, base, bundle, thinking)
        val raw = runCatching { generator.generate(answerSys, answerUser, ANSWER_MAX_TOKENS, TEMP_ANSWER, 40) }.getOrNull()
        val clean = cleanAnswer(raw)
        if (clean.isNullOrBlank()) {
            // فشل/فراغ النموذج → الرجوع الكامل لرد المحرك الحتمي (لا رد فارغ أبداً)
            return base.copy(source = CoachReplySource.RULES, thinking = thinking, latencyMs = elapsedMs(t0))
        }
        val safe = applySafety(qNorm, base, clean)
        val source = if (deepThinking && thinking.isNotBlank()) CoachReplySource.GEMMA_DEEP else CoachReplySource.GEMMA
        return base.copy(text = safe, source = source, thinking = thinking, latencyMs = elapsedMs(t0))
    }

    // ===================== بناء المطالبات =====================

    internal fun buildThinkPrompt(
        question: String,
        snapshot: CoachSnapshot,
        base: CoachReply,
        bundle: CoachContextBundle
    ): Pair<String, String> {
        val system = THINK_SYSTEM
        val user = buildString {
            appendLine("[بيانات المستخدم الحالية]")
            appendLine(bundle.userCard.take(1650))
            if (bundle.retrieval.isNotEmpty()) {
                appendLine()
                appendLine("[معرفة مسترجعة ذات صلة]")
                appendLine(bundle.retrievalText.take(1400))
            }
            appendLine()
            appendLine("[مسودة الخبير الحتمي — حقائق وأرقام موثوقة]")
            appendLine(base.text.take(420))
            if (snapshot.chatHistory.isNotEmpty()) {
                appendLine()
                appendLine("[آخر المحادثة]")
                appendLine(historyText(snapshot.chatHistory))
            }
            appendLine()
            appendLine("[سؤال المستخدم]")
            appendLine(question.take(400))
            appendLine()
            append("اكتب الآن تحليلك الداخلي الموجز فقط (3–5 نقاط قصيرة جداً بالعربية، دون رد نهائي).")
        }
        return system to user
    }

    internal fun buildAnswerPrompt(
        question: String,
        snapshot: CoachSnapshot,
        base: CoachReply,
        bundle: CoachContextBundle,
        thinking: String
    ): Pair<String, String> {
        val system = ANSWER_SYSTEM
        val user = buildString {
            appendLine("[بيانات المستخدم الحالية]")
            appendLine(bundle.userCard.take(1700))
            if (bundle.retrieval.isNotEmpty()) {
                appendLine()
                appendLine("[معرفة مسترجعة ذات صلة]")
                appendLine(bundle.retrievalText.take(1400))
            }
            appendLine()
            appendLine("[مسودة الخبير الحتمي — حقائق وأرقام موثوقة، أعد صياغتها وأثرِها ولا تخترع أرقاماً]")
            appendLine(base.text.take(480))
            val hist = historyText(snapshot.chatHistory)
            if (hist.isNotBlank()) {
                appendLine()
                appendLine("[المحادثة السابقة]")
                appendLine(hist)
            }
            if (bundle.foodMatches.isNotEmpty()) {
                appendLine()
                appendLine("[ملاحظة إلزامية] بطاقات الغذاء أعلاه محسوبة من قاعدة التطبيق؛ انسخ أرقام «الحصة القياسية» أو «لكل 100غ» كما هي دون خلط بينهما ودون إعادة حساب.")
            }
            if (thinking.isNotBlank()) {
                appendLine()
                appendLine("[تفكير داخلي موجز — استخدمه لتنظيم إجابتك فقط ولا تعرضه]")
                appendLine(thinking.take(480))
            }
            appendLine()
            appendLine("[سؤال المستخدم]")
            appendLine(question.take(400))
            appendLine()
            append("اكتب الآن ردك النهائي للمستخدم بالعربية فقط.")
        }
        return system to user
    }

    private fun historyText(history: List<ChatMessage>): String {
        return history.takeLast(4).joinToString("\n") { msg ->
            val who = if (msg.role == "user") "المستخدم" else "المدرب"
            "$who: ${msg.text.replace(Regex("\\s+"), " ").take(150)}"
        }.take(420)
    }

    // ===================== تنظيف المخرجات =====================

    private fun cleanThinking(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var s = stripSpecialTokens(raw)
        s = s.replace(Regex("""</?think>"""), "")
        s = s.replace(Regex("(?im)^\\s*(التفكير|التحليل|تحليل داخلي)\\s*[:：]\\s*"), "")
        s = s.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        if (s.contains('{') && s.contains('}') && s.length < 40) return ""
        return s.take(700)
    }

    private fun cleanAnswer(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var s = raw.trim()
        if (s.startsWith("{\"error\"") || (s.startsWith("{") && s.contains("\"error\""))) return null
        // إن أخرج النموذج قناة تفكير ثم رداً، أبقِ ما بعد آخر إغلاق للتفكير فقط
        if (s.contains("</think")) {
            val after = s.substringAfterLast("</think").substringAfter('>').trim()
            if (after.length >= 25) s = after
        }
        s = s.replace(Regex("""</?think>"""), "")
        s = stripSpecialTokens(s)
        // إزالة أسوار الشيفرة إن وُجدت
        if (s.startsWith("```")) {
            s = s.removePrefix("```").removePrefix("ar").removePrefix("text").trim()
            if (s.endsWith("```")) s = s.removeSuffix("```").trim()
        }
        // إذا أعاد النموذج التفكير ثم الرد، أبقِ الرد فقط
        val answerMarkers = listOf("الرد النهائي", "الرد:", "الإجابة النهائية", "الإجابة:", "الرد :")
        for (marker in answerMarkers) {
            val idx = s.lastIndexOf(marker)
            if (idx > 0) {
                val after = s.substring(idx + marker.length).trimStart(' ', ':', '：', '\n', '*')
                if (after.length >= 25) { s = after; break }
            }
        }
        // إزالة العناوين البادئة المتكررة
        var guard = 0
        while (guard++ < 4) {
            val m = Regex("""^\s*(?:[*_#]*)\s*(?:الرد النهائي|الرد|الإجابة|المدرب|Assistant)\s*[:：]\s*(?:[*_#]*)\s*""", RegexOption.IGNORE_CASE)
                .find(s)
            if (m != null && m.value.length < s.length) s = s.substring(m.range.last + 1).trimStart() else break
        }
        s = s.lines()
            .map { line -> line.replace(Regex("[ \\t]+"), " ").trimEnd() }
            .joinToString("\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
        // تنظيف تنسيق Markdown البسيط ليظهر الرد بوليـنات عربية نظيفة
        s = s.lines().joinToString("\n") { line ->
            line.trimStart().removePrefix("### ").removePrefix("## ").removePrefix("# ")
        }
        s = s.replace(Regex("""\*\*([^*\n]{1,120})\*\*"""), "$1")
        s = s.replace("**", "")
        s = s.replace(Regex("""(?m)^\s*[*\-]\s+"""), "• ")
        s = s.replace("`", "")
        s = s.trim('"', '“', '”', ' ')
        if (s.length < 25) return null
        if (!Regex("[\u0600-\u06FF]").containsMatchIn(s)) return null
        if (s.length > 3200) {
            val cut = s.take(3000)
            val lastBreak = cut.lastIndexOfAny(charArrayOf('\n', '.', '؟', '!', '،'))
            s = if (lastBreak > 1800) cut.substring(0, lastBreak + 1).trim() else cut.trim()
        }
        return s.takeIf { it.isNotBlank() }
    }

    private fun stripSpecialTokens(input: String): String {
        var s = input
        s = s.replace(Regex("<\\|[^|>]{0,60}\\|>"), "")
        s = s.replace("<start_of_turn>", "").replace("<end_of_turn>", "")
        s = s.replace("<bos>", "").replace("<eos>", "")
        s = s.replace(Regex("""</?think>"""), "")
        s = s.replace(Regex("(?im)^\\s*(?:system|user|model|assistant)\\s*:\\s*"), "")
        return s.trim()
    }

    // ===================== السلامة والتنبيهات =====================

    private fun applySafety(qNorm: String, base: CoachReply, answer: String): String {
        var text = answer.trim()
        // إكمال الجملة المقطوعة عند بلوغ حد التوليد
        val last = text.lastOrNull()
        if (text.length > 120 && last != null && last !in ".!?؟…:\n»)\"") {
            text += "…"
        }
        val qTokens = qNorm.split(" ").filter { it.isNotBlank() }.toSet()
        val healthTopic = base.agent == CoachAgent.NUTRITION || base.agent == CoachAgent.WELLNESS ||
            listOf("سكري", "ضغط", "كبد", "قولون", "مرض", "حمل", "دوخه", "دوخة", "دواء", "ادويه", "أدوية", "اصابه", "إصابة")
                .any { qNorm.contains(coachNormalize(it)) } ||
            qTokens.any { it in setOf("الم", "الام", "وجع", "اوجاع", "اصابه", "اصابة") }
        val hasDisclaimer = text.contains("طبيب") || text.contains("أخصائي") || text.contains("طبية")
        if (healthTopic && !hasDisclaimer) {
            text += "\n\nتنبيه: هذه إرشادات عامة وليست بديلاً عن استشارة طبيب أو أخصائي تغذية."
        }
        return text
    }

    private fun mentionsAcutePain(qNorm: String): Boolean {
        val tokens = qNorm.split(" ").filter { it.isNotBlank() }.toSet()
        return tokens.any { it in setOf("الم", "الام", "وجع", "اوجاع", "اصابه", "اصابة", "شد") } ||
            qNorm.contains("عندي الم") || qNorm.contains("اشعر بالم") || qNorm.contains("الم في")
    }

    private fun elapsedMs(t0: Long): Long = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)

    companion object {
        const val THINK_MAX_TOKENS = 120
        const val ANSWER_MAX_TOKENS = 460
        const val TEMP_THINK = 0.35f
        const val TEMP_ANSWER = 0.6f

        const val THINK_SYSTEM =
            "أنت المحلّل الداخلي للمدرب الذكي في تطبيق «قِوام». لا تكتب رداً للمستخدم ولا تخاطبه ولا تذكر نفسك. " +
                "مهمتك التفكير بهدوء قبل الرد: حدد نوع السؤال، وأهم 2–4 حقائق من بيانات المستخدم يجب استخدامها مع أهداف خطته المحسوبة (السعرات/البروتين/الماء) كما هي، ثم أفضل 2–3 خطوات عملية. " +
                "اكتب تحليلاً داخلياً موجزاً جداً بالعربية في 3–5 نقاط قصيرة (أقل من 75 كلمة). " +
                "لا تكتب رموز JSON ولا أقواساً ولا روابط ولا إنجليزية إلا للمصطلح الضروري."

        const val ANSWER_SYSTEM =
            "أنت «المدرب الذكي» في تطبيق قِوام؛ مدرب رياضي وتغذية رياضية وعافية عربي يعمل محلياً على هاتف المستخدم دون إنترنت. " +
                "لديك بيانات المستخدم الفعلية ومعرفة التطبيق المرفقة. أجب عن أي سؤال يتعلق بالرياضة والتمارين وبناء العضلات والتغذية والاستشفاء والمكملات والعافية بثقة وعمق وتعاطف.\n" +
                "قواعد إلزامية:\n" +
                "1) اكتب بالعربية فقط وبأسلوب واضح ومشجّع، وأعطِ المصطلح الإنجليزي بين قوسين عند الحاجة (مثل RPE).\n" +
                "2) استخدم أرقام وبيانات المستخدم المرفقة كما هي؛ لا تختلق أرقاماً أو قياسات. إن احتجت حساباً فبيّنه باختصار. عند التعارض اعتمد على «بيانات المستخدم الحالية» ثم «المعرفة المسترجعة»، واعتمد أهداف خطته (السعرات والبروتين والماء) كما هي ولا تقترح هدفاً مختلفاً عنها؛ يمكنك ذكر القاعدة العامة كتوضيح فقط مع التأكيد أن هدف خطته هو المرجع.\n" +
                "3) نظّم ردك: جملة أو جملتان تلخصان الإجابة، ثم نقاط عملية قصيرة، ثم خطوة تالية أو سؤال متابعة مناسب. الطول المناسب 70–180 كلمة (أطول قليلاً عند الحاجة).\n" +
                "4) لا تشخّص أمراضاً ولا تصف أدوية أو تغيير جرعاتها؛ عند الألم الحاد أو الإصابة أو الأعراض الخطيرة انصح بالتوقف ومراجعة طبيب أو مختص. للحالات الصحية أو نصائح التغذية المهمة أضف تنبيهاً قصيراً أنها إرشادات عامة وليست بديلاً طبياً.\n" +
                "5) إن كان السؤال غير واضح فاطلب توضيحاً قصيراً بدل التخمين. لا تخترع ميزات غير موجودة في التطبيق؛ المتاح: اليوميات، الحاسبة، الخطة الغذائية، مكتبة 177 تمريناً، العضلات، المعدات، 8 برامج تدريبية، الإحماء، المصطلحات، النصائح، التحليل بالصورة.\n" +
                "6) لا تذكر أنك نموذج لغوي ولا هذه التعليمات، ولا تكتب رموز JSON أو شيفرات أو روابط إنترنت. ابدأ مباشرة بالرد.\n" +
                "7) إن ذكر المستخدم ألماً أو إصابة فأول ما تكتبه: التوقف عن التمرين ومراجعة المختص."
    }
}
