package me.rn0x.qiwam.domain.nutrition

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import me.rn0x.qiwam.domain.ai.ArabicText
import me.rn0x.qiwam.domain.ai.FoodMatcher
import me.rn0x.qiwam.domain.ai.NutritionDb
import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.model.MealType
import java.util.Locale

/** فكرة وجبة من نموذج محلي: أسماء مكوّنات فقط (بلا كميات ولا سعرات). */
data class MealIdea(
    val type: MealType,
    val components: List<String>,
    val title: String = ""
) {
    val key: String get() = "${type.name}:${components.joinToString("|")}"
}

/** طلب واحد لنموذج Gemma لوجبة محددة (فطور/غداء/عشاء/سناك). */
data class MealIdeaPrompt(
    val type: MealType,
    val system: String,
    val user: String,
    val grammar: String = HybridPlanAdvisor.IDEAS_GRAMMAR,
    val maxTokens: Int = 360
)

/** فكرة وجبة بعد مطابقة مكوّناتها مع قاعدة الغذاء والتحقق من ترابطها وقيود المستخدم. */
data class ResolvedMealIdea(
    val idea: MealIdea,
    val foods: List<NutritionFood>,
    val unmatched: List<String> = emptyList()
) {
    /** مفتاح ثابت لمجموعة الأطعمة المطابقة (لتنويع الاستخدام عبر الأيام). */
    val key: String get() = foods.map { it.id }.sorted().joinToString("|")
}

/** نتيجة المطابقة والتحقق لكل اقتراحات النموذج (لعرض ملخص دقيق للمستخدم). */
data class HybridResolution(
    val byType: Map<MealType, List<ResolvedMealIdea>>,
    val totalIdeas: Int,
    val acceptedIdeas: Int,
    val rejectedIdeas: Int,
    val matchedComponents: Int,
    val unmatchedComponents: List<String>
) {
    val summaryAr: String
        get() = "اقتراحات الذكاء المحلي: قُبلت $acceptedIdeas من $totalIdeas وجبة بعد التحقق من قاعدة الغذاء"
}

/**
 * الطبقة الهجينة (Phase 25) — الجزء الحتمي الخالص (JVM، قابل للاختبار بلا نموذج):
 *
 * 1) [buildPrompt]: يبني لكل نوع وجبة طلباً مستقلاً لـ Gemma (فطور ← قائمة أفكار فطور، غداء ← قائمة غداء…)
 *    يحتوي بيانات المستخدم (الهدف/السعرات/البروتين/المفضلات) +
 *    **قائمة أسماء مكوّنات مسموحة ومطبوعة من قاعدة الغذاء نفسها** (grounded vocabulary) + قواعد الترابط.
 *    النموذج يُطلب منه أسماء فقط في مخطط JSON مغلق بقواعد GBNF، بلا أي أرقام أو كميات أو سعرات.
 *
 * 2) [parseIdeas]: استخراج الأفكار من مخرج النموذج وتنظيف الأسماء (إزالة أي كميات/أرقام/زخارف).
 *
 * 3) [resolveAll]: مطابقة كل اسم مع عناصر مسموحة من قاعدة الغذاء (الاسم العربي/الإنجليزي/المرادفات ثم
 *    ترجمة وصفية ثم تشابه رموز)، ثم التحقق الحتمي عبر قوالب [DietPlanner] (ترابط الوجبة وسلامة تركيبها).
 *    ما لا يُطابق أو لا يترابط يُرفض، والباقي يُبنى ويُحسب في [DietPlanner.generateHybrid].
 *
 * لا يثق هذا الملف بأي رقم من النموذج؛ كل السعرات والماكروز من قاعدة الغذاء فقط.
 */
object HybridPlanAdvisor {

    /** قواعد GBNF: كائن JSON فيه meals، كل وجبة 2–5 أسماء، بلا حقول أرقام. */
    const val IDEAS_GRAMMAR = """
root ::= "{" "\"meals\":" meals "}"
meals ::= "[" (meal ("," meal){0,7})? "]"
meal ::= "[" str ("," str){1,4} "]"
str ::= "\"" [^"\\\x7F\x00-\x1F]{1,40} "\""
"""

    const val SYSTEM_PROMPT =
        "أنت خبير تغذية عربي محلي. تلتزم بقواعد الوجبات والقائمة المتاحة، ولا تخترع أطعمة غير موجودة، " +
            "وتعيد كائن JSON واحداً فقط بالمخطط المطلوب بلا أي شرح."

    private const val ASK_MEALS = 6
    private const val MAX_IDEAS = 8
    private const val MIN_COMPONENTS = 2
    private const val MAX_COMPONENTS = 6

    // ===================== بناء طلب النموذج لكل نوع وجبة =====================

    /**
     * طلب مستقل لنوع وجبة واحد. القائمة المطبوعة للنموذج تُشتق من الأطعمة الصالحة للخطة،
     * ويُتحقق أن كل اسم معروض قابل للمطابقة في قاعدة الغذاء.
     */
    fun buildPrompt(
        db: NutritionDb,
        request: DietRequest,
        allowed: List<NutritionFood>,
        type: MealType,
        mealCalories: Int,
        dislikedNames: List<String> = emptyList()
    ): MealIdeaPrompt {
        val index = AllowedIndex(allowed)
        val usedIds = HashSet<String>()
        val catalogLines = ArrayList<String>()
        val availableLabels = LinkedHashSet<String>()
        for ((section, labels) in sectionsFor(type)) {
            val names = groundLabels(db, index, labels, usedIds)
            if (names.isNotEmpty()) {
                catalogLines += "- $section: " + names.joinToString("، ")
                availableLabels.addAll(names)
            }
        }
        val liked = request.favorites
            .mapNotNull { id -> allowed.firstOrNull { it.id == id }?.displayAr }
            .distinct().take(5)
        val lines = ArrayList<String>()
        lines += "الوجبة المطلوبة: ${mealLabel(type)} (حوالي $mealCalories سعرة)."
        lines += "الهدف: ${request.goal.label}. السعرات اليومية: ${request.targetCalories} سعرة. " +
            "البروتين اليومي: ${request.targetProteinG} غ. عدد الوجبات: ${request.mealsPerDay}."
        if (liked.isNotEmpty()) lines += "يفضّل المستخدم: ${liked.joinToString("، ")}."
        if (dislikedNames.isNotEmpty()) lines += "يتجنب المستخدم: ${dislikedNames.take(8).joinToString("، ")}."
        lines += rulesFor(type)
        if (catalogLines.isNotEmpty()) {
            lines += "أسماء المكونات المتاحة (استخدم أسماء منها حرفياً):"
            lines.addAll(catalogLines)
        }
        lines += "أعد $ASK_MEALS وجبات مختلفة كلياً. أعد JSON فقط بهذا الشكل (مثال للشكل فقط):"
        lines += exampleJsonFor(type, availableLabels)
        lines += "كل وجبة مصفوفة من $MIN_COMPONENTS إلى 5 أسماء مكونات بسيطة من القائمة أعلاه، " +
            "بلا تكرار داخل الوجبة، وبلا أرقام أو كميات أو سعرات أو شرح، واجعل الوجبات مختلفة عن بعضها."
        return MealIdeaPrompt(
            type = type,
            system = SYSTEM_PROMPT,
            user = lines.joinToString("\n"),
            grammar = IDEAS_GRAMMAR,
            maxTokens = 360
        )
    }

    /** مثال JSON للشكل فقط، يُختار من أسماء متاحة فعلاً في القائمة المطبوعة للنموذج. */
    private fun exampleJsonFor(type: MealType, names: Set<String>): String {
        fun has(vararg req: String) = req.all { it in names }
        val placeholder = listOf(
            listOf("المكوّن الأول", "المكوّن الثاني", "المكوّن الثالث"),
            listOf("المكوّن الرابع", "المكوّن الخامس")
        )
        val meals: List<List<String>> = when (type) {
            MealType.BREAKFAST -> when {
                has("فول مدمس", "خبز أبيض", "طماطم", "خيار") ->
                    listOf(listOf("فول مدمس", "خبز أبيض", "طماطم", "خيار"), listOf("شوفان", "حليب كامل الدسم", "موز"))
                        .filter { meal -> meal.all { it in names } }
                has("شوفان", "حليب كامل الدسم", "موز") -> listOf(listOf("شوفان", "حليب كامل الدسم", "موز"))
                else -> placeholder
            }
            MealType.LUNCH, MealType.DINNER -> when {
                has("كبسة دجاج", "سلطة فتوش", "زبادي") -> listOf(listOf("كبسة دجاج", "سلطة فتوش", "زبادي"))
                has("صدر دجاج مشوي", "أرز أبيض مطبوخ", "طماطم", "خيار") ->
                    listOf(listOf("صدر دجاج مشوي", "أرز أبيض مطبوخ", "طماطم", "خيار"))
                else -> placeholder
            }
            MealType.SNACK -> if (has("تفاح", "لوز")) listOf(listOf("تفاح", "لوز")) else placeholder
        }
        val json = meals.joinToString(",") { meal -> "[" + meal.joinToString(",") { "\"$it\"" } + "]" }
        return "{\"meals\":[$json]}"
    }

    private fun mealLabel(type: MealType): String = when (type) {
        MealType.BREAKFAST -> "الفطور"
        MealType.LUNCH -> "الغداء"
        MealType.DINNER -> "العشاء"
        MealType.SNACK -> "وجبة خفيفة (سناك)"
    }

    private fun rulesFor(type: MealType): String = when (type) {
        MealType.BREAKFAST ->
            "قواعد الفطور: اختر نمطاً واحداً فقط لكل وجبة: " +
                "(أ) بروتين فطور (بيض/فول مدمس/طعمية/لبنة/جبن) + خبز + خضار طازجة (طماطم/خيار/خس). " +
                "(ب) شوفان أو حبوب إفطار + حليب أو زبادي + فاكهة (+ مكسرات). " +
                "ممنوع خلط الفاكهة مع البيض أو الفول أو الطعمية، وممنوع الفلفل الرومي أو الحار أو الأعشاب كطبق جانبي."
        MealType.LUNCH ->
            "قواعد الغداء: نمط واحد لكل وجبة: " +
                "(أ) طبق أرز جاهز (كبسة/كشري/مقلوبة/منسف) + سلطة أو خضار + زبادي أو طحينة. " +
                "(ب) بروتين أو يخنة أو مشوي + أرز أبيض + خضار + طحينة أو زبادي. " +
                "(ج) خبز + بروتين أو طبق + سلطة أو خضار + جبنة. " +
                "(د) شوربة + خبز + سلطة + لبنة أو جبنة. (هـ) مكرونة بشاميل + سلطة. " +
                "ممنوع الحليب والفاكهة، وممنوع أكثر من نوع نشويات واحد (لا تجمع أرزاً مع خبز أو مكرونة أو بطاطس)، " +
                "وممنوع الفلفل الرومي أو الحار أو الأعشاب كطبق جانبي."
        MealType.DINNER ->
            "قواعد العشاء: مثل الغداء لكن أخف: " +
                "(أ) شوربة + خبز + سلطة أو خضار + لبنة أو جبنة. " +
                "(ب) بروتين مشوي + خضار وسلطة + زبادي أو طحينة. " +
                "(ج) طبق خفيف (فول/حمص/ملوخية) + خبز + سلطة. " +
                "ممنوع الحليب والفاكهة، وممنوع أكثر من نوع نشويات واحد، وممنوع الفلفل الرومي أو الحار أو الأعشاب كطبق جانبي."
        MealType.SNACK ->
            "قواعد السناك: إما فاكهة + مكسرات أو بذور، وإما زبادي أو لبنة + فاكهة (+ مكسرات). " +
                "ممنوع الخبز والأرز واللحوم والحلويات."
    }

    /** أقسام القائمة المطبوعة لكل نوع وجبة (أسماء شائعة تُطابق فعلياً عناصر مسموحة في القاعدة). */
    private fun sectionsFor(type: MealType): List<Pair<String, List<String>>> = when (type) {
        MealType.BREAKFAST -> listOf(
            "بروتين وأطباق الفطور" to listOf(
                "فول مدمس", "طعمية", "شكشوكة", "عجة بالخضار", "بيض مسلوق", "لبنة", "جبنة شيدر", "جبن"
            ),
            "نشويات الفطور" to listOf("خبز أبيض", "شوفان", "حبوب إفطار"),
            "خضار طازجة" to listOf("طماطم", "خيار", "خس", "جزر", "فجل"),
            "فواكه وألبان ودهون" to listOf(
                "موز", "تفاح", "تمر", "مانجو", "برتقال", "فراولة", "عنب",
                "حليب كامل الدسم", "زبادي", "لوز", "جوز", "بذور", "أفوكادو", "زيتون"
            )
        )
        MealType.LUNCH, MealType.DINNER -> listOf(
            "أطباق وبروتينات رئيسية" to listOf(
                "صدر دجاج مشوي", "فخذ دجاج", "كفتة مشوية", "سمك مشوي", "كبسة دجاج", "كبسة لحم",
                "كشري", "مقلوبة", "منسف", "ملوخية", "مسقعة", "شوربة عدس", "شوربة طماطم",
                "شوربة خضار", "مكرونة بشاميل", "حمص", "فول مدمس"
            ),
            "نشويات (واحد فقط)" to listOf("أرز أبيض مطبوخ", "خبز أبيض"),
            "خضار وسلطات" to listOf(
                "سلطة فتوش", "سلطة تبولة", "سلطة جرجير", "طماطم", "خيار", "خس",
                "كوسة", "بروكلي", "قرنبيط", "سبانخ", "فاصوليا خضراء", "بازلاء", "فطر"
            ),
            "ألبان ودهون" to listOf("زبادي", "لبنة", "جبنة شيدر", "جبن", "طحينة", "زيتون", "أفوكادو")
        )
        MealType.SNACK -> listOf(
            "فواكه" to listOf("تفاح", "موز", "تمر", "برتقال", "مانجو", "عنب", "فراولة", "بطيخ"),
            "مكسرات وبذور" to listOf("لوز", "جوز", "كاجو", "فستق", "بذور"),
            "ألبان" to listOf("زبادي", "لبنة")
        )
    }

    private fun groundLabels(
        db: NutritionDb,
        index: AllowedIndex,
        labels: List<String>,
        usedIds: MutableSet<String>
    ): List<String> {
        val out = ArrayList<String>()
        for (label in labels) {
            val food = matchComponent(db, index, label) ?: continue
            if (!usedIds.add(food.id)) continue
            out += label
        }
        return out
    }

    // ===================== تحليل مخرج النموذج =====================

    /**
     * يحلّل مخرج Gemma (JSON متوقع) إلى أفكار وجبات نظيفة. يتسامح مع الأسوار/النصوص المحيطة،
     * ويقبل الأشكال: {"meals":[["أ","ب"],...]} أو [["أ","ب"],...] أو كائنات فيها items/components.
     */
    fun parseIdeas(type: MealType, raw: String?): List<MealIdea> {
        val root = extractJson(raw) ?: return emptyList()
        val rawMeals = readMealEntries(root)
        val out = ArrayList<MealIdea>()
        val seen = HashSet<String>()
        for ((title, compsRaw) in rawMeals) {
            if (out.size >= MAX_IDEAS) break
            val comps = ArrayList<String>()
            val compSeen = HashSet<String>()
            for (c in compsRaw) {
                for (piece in splitComponentText(c)) {
                    val cleaned = cleanComponent(piece)
                    if (!isUsableComponent(cleaned)) continue
                    val norm = ArabicText.normalize(cleaned)
                    if (compSeen.add(norm)) comps += cleaned
                    if (comps.size >= MAX_COMPONENTS) break
                }
                if (comps.size >= MAX_COMPONENTS) break
            }
            if (comps.size < MIN_COMPONENTS) continue
            val sig = comps.map { ArabicText.normalize(it) }.joinToString("|")
            if (!seen.add(sig)) continue
            out += MealIdea(type, comps, cleanTitle(title))
        }
        return out
    }

    private fun readMealEntries(root: JsonElement): List<Pair<String, List<String>>> {
        val arr: JsonArray = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject -> {
                val o = root.asJsonObject
                val e = o.get("meals") ?: o.get("m") ?: o.get("plan") ?: o.get("ideas")
                e?.takeIf { it.isJsonArray }?.asJsonArray
            }
            else -> null
        } ?: return emptyList()
        val out = ArrayList<Pair<String, List<String>>>()
        for (el in arr) {
            if (el.isJsonArray) {
                val comps = el.asJsonArray.mapNotNull { it.stringOrNull() }
                if (comps.isNotEmpty()) out += "" to comps
            } else if (el.isJsonObject) {
                val o = el.asJsonObject
                val title = o.get("name")?.stringOrNull() ?: o.get("n")?.stringOrNull()
                    ?: o.get("title")?.stringOrNull() ?: o.get("dish")?.stringOrNull() ?: ""
                val itemsEl = o.get("items") ?: o.get("components") ?: o.get("i") ?: o.get("m")
                val comps = ArrayList<String>()
                if (itemsEl != null && itemsEl.isJsonArray) {
                    for (it in itemsEl.asJsonArray) it.stringOrNull()?.let { s -> comps += s }
                } else {
                    itemsEl?.stringOrNull()?.let { comps += it }
                }
                if (comps.isEmpty()) {
                    // شكل بديل: {"name":"...","protein":"..."} غير متوقع — نتجاهله بأمان
                    continue
                }
                out += title to comps
            } else if (el.isJsonPrimitive && el.asJsonPrimitive.isString) {
                val comps = splitComponentText(el.asString)
                if (comps.isNotEmpty()) out += "" to comps
            }
        }
        return out
    }

    private fun JsonElement.stringOrNull(): String? =
        if (isJsonPrimitive && asJsonPrimitive.isString) asString else null

    private fun splitComponentText(raw: String): List<String> {
        val s = raw.trim()
        if (s.isEmpty()) return emptyList()
        val parts = s.split(Regex("\\s*[+،,;/]\\s*|\\s+مع\\s+"))
        return parts.map { it.trim() }.filter { it.isNotEmpty() }
    }

    /**
     * تنظيف اسم المكوّن من أي كميات/أرقام/أقواس/رموز قد يخرج بها النموذج رغم التعليمات،
     * مع الحفاظ على الاسم العربي/الإنجليزي كما هو للمطابقة.
     */
    fun cleanComponent(raw: String): String {
        var s = raw.replace('\u00A0', ' ').replace("\u0640", "").trim()
        // إزالة أي رموز/علامات بادئة (مثل ">=" التي قد يخرجها النموذج) قبل أول حرف
        s = s.replace(Regex("^[^\\p{L}]+"), "")
        s = s.replace(
            Regex(
                "^[\\d٠-٩]+(?:[.,][\\d٠-٩]+)?\\s*(?:غ|جم|جرام|كجم|كيلو|مل|ملل|لتر|كوب|أكواب|كأس|كاسات|" +
                    "ملعقة|ملاعق|حبة|حبات|قطعة|قطع|شريحة|شرائح|بيضة|بيضات|حفنة|علبة|كيس)\\s*"
            ),
            ""
        )
        s = s.replace(Regex("[\\(\\[\\]\\)]"), " ")
        s = s.replace(Regex("[\\d٠-٩]+"), " ")
        s = s.replace(
            Regex(
                "(^|\\s)(?:غ|جم|جرام|كجم|كيلو|مل|ملل|لتر|كوب|أكواب|كأس|كاسات|ملعقة|ملاعق|حبة|حبات|" +
                    "قطعة|قطع|شريحة|شرائح|حفنة|علبة|كيس|سعرة|سعرات|كالوري|kcal|grams?|kg|ml)(?=\\s|$)",
                RegexOption.IGNORE_CASE
            ),
            " "
        )
        s = s.replace(Regex("\\s+"), " ").trim(' ', '-', '–', '—', '،', ',', ':', '؛', ';', '•', '*')
        return s.take(40).trim()
    }

    private fun cleanTitle(raw: String?): String {
        val s = raw?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (s.isEmpty() || s.any { it.isDigit() }) return ""
        return s.take(40)
    }

    private fun isUsableComponent(s: String): Boolean {
        if (s.length < 2 || s.length > 40) return false
        if (!s.any { it.isLetter() }) return false
        val norm = ArabicText.normalize(s)
        if (norm.isBlank() || norm in JUNK_WORDS) return false
        if (s.count { it == ' ' } > 5) return false
        return true
    }

    private val JUNK_WORDS = setOf(
        "وجبه", "وجبة", "فطور", "غداء", "عشاء", "سناك", "اكل", "طعام", "شي", "لا يوجد", "بدون", "ماء", "مياه"
    )

    internal fun extractJson(raw: String?): JsonElement? {
        if (raw.isNullOrBlank()) return null
        var s = raw.trim()
        if (s.contains("```")) s = s.replace(Regex("```(?:json)?", RegexOption.IGNORE_CASE), "").trim()
        runCatching { JsonParser.parseString(s) }.getOrNull()?.let { el ->
            if (el.isJsonObject || el.isJsonArray) return el
        }
        val objStart = s.indexOf('{')
        if (objStart >= 0) {
            val end = balancedEnd(s, objStart, '{', '}')
            if (end > objStart) {
                runCatching { JsonParser.parseString(s.substring(objStart, end + 1)) }.getOrNull()?.let { el ->
                    if (el.isJsonObject) return el
                }
            }
        }
        val arrStart = s.indexOf('[')
        if (arrStart >= 0) {
            val end = balancedEnd(s, arrStart, '[', ']')
            if (end > arrStart) {
                runCatching { JsonParser.parseString(s.substring(arrStart, end + 1)) }.getOrNull()?.let { el ->
                    if (el.isJsonArray) return el
                }
            }
        }
        return null
    }

    private fun balancedEnd(s: String, start: Int, open: Char, close: Char): Int {
        var depth = 0
        var inStr = false
        var esc = false
        for (i in start until s.length) {
            val c = s[i]
            if (inStr) {
                if (esc) esc = false
                else if (c == '\\') esc = true
                else if (c == '"') inStr = false
            } else {
                when (c) {
                    '"' -> inStr = true
                    open -> depth++
                    close -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return -1
    }

    // ===================== المطابقة والتحقق الحتمي =====================

    /** فهرس بحث سريع داخل الأطعمة المسموحة فقط (يشمل الأطعمة المخصصة للمستخدم). */
    private class AllowedIndex(val allowed: List<NutritionFood>) {
        val ids: Set<String> = allowed.mapTo(HashSet()) { it.id }
        val exact: Map<String, List<NutritionFood>> = buildMap {
            val map = HashMap<String, MutableList<NutritionFood>>()
            fun add(raw: String, f: NutritionFood) {
                val n = ArabicText.normalize(raw)
                if (n.isBlank() || n.length > 70) return
                val list = map.getOrPut(n) { ArrayList(2) }
                if (list.none { it.id == f.id }) list.add(f)
            }
            for (f in allowed) {
                add(f.nameAr, f)
                add(f.displayAr, f)
                val head = f.nameEn.substringBefore(',').trim()
                if (head.length >= 3) add(head, f)
                for (a in f.aliases.take(40)) add(a, f)
            }
            map.mapValues { it.value.toList() }
        }

        fun lookup(norm: String): List<NutritionFood> = exact[norm].orEmpty()
    }

    /**
     * حلّل كل أفكار النموذج لكل نوع وجبة: مطابقة المكوّنات مع المسموح ثم تحقق الترابط عبر قوالب [DietPlanner].
     * الأفكار التي تفقد مكوّناً أساسياً أو تخالف الترابط تُرفض ولا تدخل الخطة.
     */
    fun resolveAll(
        db: NutritionDb,
        request: DietRequest,
        allowed: List<NutritionFood>,
        proposals: Map<MealType, List<MealIdea>>
    ): HybridResolution {
        val index = AllowedIndex(allowed)
        val byType = LinkedHashMap<MealType, List<ResolvedMealIdea>>()
        val unmatchedAll = ArrayList<String>()
        var total = 0
        var accepted = 0
        var matchedComponents = 0
        for (type in listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK)) {
            val resolved = ArrayList<ResolvedMealIdea>()
            val seenSignatures = HashSet<String>()
            for (idea in proposals[type].orEmpty()) {
                total++
                val matched = ArrayList<NutritionFood>()
                val unmatched = ArrayList<String>()
                for (c in idea.components) {
                    val food = matchComponent(db, index, c)
                    if (food == null) {
                        cleanComponent(c).takeIf { it.isNotBlank() }?.let { unmatched += it }
                    } else if (matched.none { it.id == food.id }) {
                        matched += food
                    }
                }
                matchedComponents += matched.size
                if (unmatched.isNotEmpty()) unmatchedAll += unmatched
                // صرامة كاملة: كل مكوّن اقترحه النموذج يجب أن يُطابق طعاماً صالحاً للخطة؛ أي اسم مجهول أو
                // غير صالح للخطة يرفض الفكرة كاملة ولا نستبدله صامتاً.
                if (matched.isEmpty() || unmatched.isNotEmpty()) continue
                // التحقق الحتمي: هل تُكوّن المكوّنات المطابقة وجبة مترابطة كاملة وفق قوالب الخطة؟
                // إن لا، تُرفض الفكرة كاملة.
                if (!DietPlanner.validateIdea(request, allowed, type, matched)) continue
                val sig = matched.map { it.id }.sorted().joinToString("|")
                if (!seenSignatures.add(sig)) continue
                val normalized = idea.copy(
                    components = matched.map { it.displayAr }.distinct(),
                    title = idea.title.ifBlank { matched.take(3).joinToString(" و ") { it.displayAr } }
                )
                resolved += ResolvedMealIdea(normalized, matched.toList(), unmatched)
                accepted++
            }
            byType[type] = resolved
        }
        return HybridResolution(
            byType = byType,
            totalIdeas = total,
            acceptedIdeas = accepted,
            rejectedIdeas = total - accepted,
            matchedComponents = matchedComponents,
            unmatchedComponents = unmatchedAll
        )
    }

    /** للاختبار والاستخدام المباشر: مطابقة اسم مكوّن واحد مع قائمة الأطعمة المسموحة. */
    fun matchComponentName(db: NutritionDb, allowed: List<NutritionFood>, raw: String): NutritionFood? =
        matchComponent(db, AllowedIndex(allowed), raw)

    private fun matchComponent(db: NutritionDb, index: AllowedIndex, raw: String): NutritionFood? {
        val cleaned = cleanComponent(raw)
        if (!isUsableComponent(cleaned)) return null
        val qn = ArabicText.normalize(cleaned)
        if (qn.isBlank()) return null

        // 1) مطابقة مباشرة (اسم/عرض/مرادفات) داخل المسموح فقط
        val exactPool = LinkedHashMap<String, NutritionFood>()
        index.lookup(qn).forEach { exactPool[it.id] = it }
        db.exact(qn).forEach { if (it.id in index.ids) exactPool[it.id] = it }
        if (exactPool.isNotEmpty()) return rankExact(qn, exactPool.values.toList())

        // 2) استعلام إنجليزي مترجم للوصفات (مثل «خبز أسمر» ← bread brown)
        val enQuery = translateToEnglish(qn)
        if (enQuery.isNotBlank()) {
            val enNorm = ArabicText.normalize(enQuery)
            val enExact = index.lookup(enNorm)
            if (enExact.isNotEmpty()) return rankExact(enNorm, enExact, fuzzy = true)
            val m = FoodMatcher.match(db, nameEn = enQuery)
            if (m != null) {
                val cands = (listOf(m.food) + m.candidates).filter { it.id in index.ids }.distinctBy { it.id }
                if (cands.isNotEmpty()) return rankExact(qn, cands, fuzzy = true)
            }
        }

        // 3) تشابه رموز مع الاستعلام العربي/الإنجليزي كما هو
        val arabic = ArabicText.containsArabic(qn)
        val m2 = FoodMatcher.match(db, nameEn = if (arabic) "" else qn, nameAr = if (arabic) qn else "")
        if (m2 != null) {
            val cands = (listOf(m2.food) + m2.candidates).filter { it.id in index.ids }.distinctBy { it.id }
            if (cands.isNotEmpty()) {
                return cands.maxWithOrNull(
                    compareBy<NutritionFood> { rankScore(it, qn, fuzzy = true) + if (it.id == m2.food.id) 0.1 else 0.0 }
                )
            }
        }

        // 4) بحث موسّع داخل المسموح
        val searched = db.search(qn, 16).filter { it.id in index.ids }
        if (searched.isNotEmpty()) return rankExact(qn, searched, fuzzy = true)
        return null
    }

    private fun rankExact(qn: String, cands: List<NutritionFood>, fuzzy: Boolean = false): NutritionFood? {
        if (cands.isEmpty()) return null
        return cands.maxWithOrNull(
            compareBy<NutritionFood> { rankScore(it, qn, fuzzy) }.thenBy { -it.nameAr.length }
        )
    }

    /**
     * ترتيب المرشحين: مطابقة الاسم/العرض ثم المرادف ثم الأولوية (المنسّق أولاً) مع تفضيل
     * الأطعمة المطبوخة على المجففة/النيئة الخام عند غياب وصف صريح، وعدم تفضيل طبق مركّب
     * عند البحث بكلمة واحدة بسيطة (مثل «خيار» ← خضار وليس «سلطة خيار بالزبادي»).
     */
    private fun rankScore(f: NutritionFood, qn: String, fuzzy: Boolean): Double {
        val ar = ArabicText.normalize(f.nameAr)
        val disp = ArabicText.normalize(f.displayAr)
        val nameHit = ar == qn || disp == qn
        val aliasHit = !nameHit && f.aliases.any { ArabicText.normalize(it) == qn }
        var s = when {
            nameHit -> 5.25
            aliasHit -> 5.0
            else -> 2.6
        }
        s += f.priority * 0.9
        val en = f.nameEn.lowercase(Locale.ROOT)
        val wantsRaw = RAW_HINTS.any { qn.contains(it) }
        val wantsDry = DRY_HINTS.any { qn.contains(it) }
        val dry = en.contains("dried") || en.contains("uncooked") || en.contains("dehydrated") || f.nameAr.contains("مجفف")
        val cooked = en.contains("boiled") || en.contains("cooked") || en.contains("steamed") ||
            en.contains("porridge") || en.contains("grilled") || en.contains("roasted") || en.contains("baked")
        if (dry && !wantsDry && !wantsRaw) s -= 0.45
        if (cooked && !wantsRaw) s += 0.2
        if (qn.split(' ').size == 1 && f.effectivePlanGroup == "dish" && !nameHit) s -= 0.55
        if (fuzzy) s -= 0.5
        s -= minOf(f.nameAr.length, 40) * 0.004
        return s
    }

    private val RAW_HINTS = listOf("نيء", "خام", "طازج", "raw", "fresh")
    private val DRY_HINTS = listOf("مجفف", "جاف", "dried")

    /** ترجمة رموز وصفية شائعة إلى الإنجليزية للاستفادة من فهرس القاعدة الإنجليزي (احتياطي فقط). */
    private fun translateToEnglish(qn: String): String {
        val mapped = qn.split(' ').mapNotNull { AR_EN[it] }
        if (mapped.isEmpty()) return ""
        return mapped.joinToString(" ")
    }

    private val AR_EN: Map<String, String> = mapOf(
        "ابيض" to "white", "اسمر" to "brown", "احمر" to "red", "اخضر" to "green",
        "مسلوق" to "boiled", "مشوي" to "grilled", "مقلي" to "fried", "مطبوخ" to "cooked",
        "طازج" to "raw", "خام" to "raw", "نيء" to "raw", "مجفف" to "dried", "مفروم" to "ground",
        "صدر" to "breast", "صدور" to "breast", "فخذ" to "thigh", "دجاج" to "chicken", "فراخ" to "chicken",
        "لحم" to "beef", "بقري" to "beef", "سمك" to "fish", "تونة" to "tuna", "جمبري" to "shrimp",
        "بيض" to "egg", "بيضة" to "egg", "حليب" to "milk", "زبادي" to "yogurt", "لبنة" to "labneh",
        "جبن" to "cheese", "جبنة" to "cheese", "طحينة" to "tahini",
        "خبز" to "bread", "توست" to "toast", "أرز" to "rice", "ارز" to "rice", "رز" to "rice",
        "معكرونة" to "pasta", "مكرونة" to "pasta", "شوفان" to "oats", "كسكس" to "couscous",
        "بطاطس" to "potato", "بطاطا" to "potato", "شعير" to "barley", "ذرة" to "corn",
        "طماطم" to "tomato", "طماط" to "tomato", "بندورة" to "tomato", "خيار" to "cucumber",
        "خس" to "lettuce", "جزر" to "carrot", "بصل" to "onion", "ثوم" to "garlic", "فجل" to "radish",
        "كوسة" to "zucchini", "كوسا" to "zucchini", "باذنجان" to "eggplant", "سبانخ" to "spinach",
        "بروكلي" to "broccoli", "قرنبيط" to "cauliflower", "ملفوف" to "cabbage", "كرنب" to "cabbage",
        "فطر" to "mushroom", "مشروم" to "mushroom", "بازلاء" to "peas", "بسلة" to "peas",
        "فاصوليا" to "beans", "عدس" to "lentil", "حمص" to "chickpea", "فول" to "beans",
        "ملوخية" to "molokhia", "بامية" to "okra",
        "موز" to "banana", "تفاح" to "apple", "برتقال" to "orange", "تمر" to "dates", "رطب" to "dates",
        "عنب" to "grapes", "مانجو" to "mango", "فراولة" to "strawberry", "بطيخ" to "watermelon",
        "رمان" to "pomegranate", "تين" to "fig", "خوخ" to "peach", "كمثرى" to "pear",
        "لوز" to "almond", "جوز" to "walnut", "كاجو" to "cashew", "فستق" to "pistachio",
        "بندق" to "hazelnut", "بذور" to "seed", "سمسم" to "sesame", "زيتون" to "olive",
        "أفوكادو" to "avocado", "افوكادو" to "avocado"
    )
}
