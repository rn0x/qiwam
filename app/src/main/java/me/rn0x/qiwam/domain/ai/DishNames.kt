package me.rn0x.qiwam.domain.ai

import java.util.Locale

/**
 * أسماء المكوّنات للعرض: قاعدة المعرفة تستخدم أسماء USDA الطويلة
 * (مثل «أرز أبيض، لزج، غير مخصب، مطبوخ» أو «طماطم، حمراء، ناضجة، مطبوخة»).
 * هنا نختصرها إلى اسم واحد قصير ومفهوم («أرز أبيض»، «طماط»).
 * كما نبني اسم الوجبة حتمياً من المكوّنات الفعلية فقط (لا من تخمين اسم طبق).
 * خالص JVM وقابل للاختبار.
 */
object FoodDisplayNames {

    private val PARENS = Regex("\\([^)]*\\)")
    private val MULTI_SPACE = Regex("\\s+")

    /** رؤوس عامة لا تفيد المستخدم — يُستبدل بها أول وصف أكثر تحديداً. */
    private val GENERIC_HEADS = setOf(
        "وجبات خفيفه", "وجبه خفيفه", "مشروبات", "حبوب", "حبوب جاهزه للاكل",
        "طعام الاطفال", "وجبات سريعه", "اسماك", "بذور", "مكسرات", "حلوي",
        "معجنات", "دهون والزيوت", "منتجات الالبان", "اغذيه", "توابل", "بهارات"
    )

    /** صيغ خليجية شائعة أقرب للمستخدم من صيغ المعجم. */
    private val SYNONYMS = mapOf(
        "طماطم" to "طماط",
        "طماطه" to "طماط",
        "بندوره" to "طماط",
        "بطاطا" to "بطاطس",
        "فراخ" to "دجاج"
    )

    /**
     * اسم مختصر للعرض من اسم قاعدة البيانات:
     * يأخذ أول جزء قبل الفاصلة (مع تجاوز الرؤوس العامة)، يحذف الأقواس والوصف الزائد،
     * ويوحّد بعض الصيغ الشائعة. النتيجة قصيرة وحتمية وقابلة للتطبيق أكثر من مرة.
     */
    fun shortAr(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return ""
        // Phase 22: إزالة الأقواس قبل التقسيم على الفواصل حتى لا تنقسم أسماء USDA مثل
        // «حمص (حمص، بنغال جرام)، بذور…» أو «التفاح (يشمل …، …)، الخام» داخل القوس.
        s = PARENS.replace(s, " ").replace(',', '،').replace('؛', '،')
        val parts = s.split('،').map { it.replace(MULTI_SPACE, " ").trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return ""
        var head = parts[0]
        if (parts.size > 1 && isGenericHead(head)) {
            val alt = parts.drop(1).firstOrNull { it.isNotBlank() }
            if (alt != null) head = alt
        }
        head = PARENS.replace(head, " ").replace(MULTI_SPACE, " ").trim()
        head = head.trim(' ', '-', '–', '—', '؛', ';', ':', '.', '(', ')', '[', ']')
        if (head.isEmpty()) return ""
        // ترجمات حرفية طويلة مربوطة بالعطف: «الدجاج والطبخ واللحم والجلد» ← «الدجاج» ← «دجاج»
        if (head.length > 18) {
            val wa = head.indexOf(" وال")
            if (wa in 3..14) head = head.substring(0, wa).trim()
        }
        // أسماء USDA الوصفية الطويلة: «مايونيز قليل الدسم مع زيت الزيتون…» ← «مايونيز قليل الدسم»
        if (head.length > 28) {
            val cut = listOf(" مع ", " على ", " من ").map { head.indexOf(it) }.filter { it in 4 until head.length }.minOrNull()
            if (cut != null) head = head.substring(0, cut).trim()
        }
        val norm = ArabicText.normalize(head)
        // اسم USDA لخبز القمح الأبيض: «الخبز والقمح الأبيض» ← «خبز»
        if (head.startsWith("الخبز") && norm.contains("قمح")) return "خبز"
        // خلطات زيوت USDA الطويلة: «الزيت والذرة والفول السوداني والزيتون» ← «زيت»
        if ((head.startsWith("زيت") || head.startsWith("الزيت")) &&
            (norm.contains("ذره") || norm.contains("فول سوداني") || norm.contains("كانولا") ||
                norm.contains("والزيتون") || norm.contains("وزيتون"))
        ) return "زيت"
        // «سكريات، حبيبات» ← «سكر»
        if (norm.startsWith("سكريات")) return "سكر"
        // حذف «ال» من الكلمة المفردة: «الخبز» ← «خبز»، و«الزيت النباتي» ← «زيت نباتي»
        if (head.startsWith("الزيت ")) {
            head = "زيت " + head.removePrefix("الزيت ")
        } else if (head.startsWith("ال") && head.length >= 4 && !head.contains(' ')) {
            val stripped = head.substring(2)
            if (stripped.isNotBlank()) head = stripped
        }
        val key = ArabicText.normalize(head)
        SYNONYMS[key]?.let { return it }
        val cleaned = head.replace("فراخ", "دجاج").trim()
        // حدّ أقصى للأسماء الطويلة جداً: قصّ على حدود كلمة مع علامة حذف بدل الاقتطاع العشوائي.
        if (cleaned.length > 38) {
            val cut = cleaned.lastIndexOf(' ', 35).takeIf { it >= 18 } ?: 35
            return cleaned.substring(0, cut).trim().trimEnd('،', '-', '–', '—') + "…"
        }
        return cleaned
    }

    /**
     * اسم وجبة وصفي حتمي من المكوّنات الفعلية (اسم + غرامات): الأكبر وزناً أولاً،
     * ثم الثاني والثالث. هذا مجرد عنوان قابل للتعديل — لا تُستخدم الأسماء في حساب السعرات إطلاقاً.
     */
    fun composeDishTitle(components: List<Pair<String, Double>>): String {
        val names = orderedComponentNames(components)
        return when {
            names.isEmpty() -> "وجبة"
            names.size == 1 -> names[0]
            names.size == 2 -> "${names[0]} و${names[1]}"
            else -> "${names[0]} و${names[1]} و${names[2]}"
        }
    }

    /**
     * اسم وجبة قصير للعرض: يُفضّل اسم الطبق القادم من Gemma (سياق مساعد للعرض فقط،
     * لا يدخل في حساب السعرات إطلاقاً) إن عُرف في قاموس الأطباق الشائعة؛ وإلا يُبنى من أكبر مكوّنين.
     */
    fun composeDishName(dishHint: String, components: List<Pair<String, Double>>): String {
        mapDishHint(dishHint)?.let { return it }
        val names = orderedComponentNames(components)
        return when {
            names.isEmpty() -> "وجبة"
            names.size == 1 -> names[0]
            else -> "${names[0]} و${names[1]}"
        }
    }

    /** توحيد اسم الطبق المساعد (من Gemma) إلى اسم عربي قصير للعرض فقط. */
    fun mapDishHint(hint: String): String? {
        val raw = hint.trim()
        if (raw.isEmpty()) return null
        if (ArabicText.containsArabic(raw)) {
            return raw.replace(MULTI_SPACE, " ").take(40).trim().ifEmpty { null }
        }
        val low = raw.lowercase(Locale.ROOT)
        val tokens = low.split(NON_LETTERS).filter { it.isNotEmpty() }.toSet()
        // تركيبات شائعة (أرز + بروتين) قبل القواعد الأحادية حتى لا يختصر الاسم إلى مكوّن واحد.
        if ("rice" in tokens) {
            when {
                "chicken" in tokens -> return if ("grilled" in tokens) "أرز ودجاج مشوي" else "أرز ودجاج"
                tokens.any { it in setOf("beef", "steak", "lamb", "mutton", "meat") } -> return "أرز ولحم"
                "fish" in tokens -> return "أرز وسمك"
                "shrimp" in tokens -> return "أرز وروبيان"
                "beans" in tokens || "bean" in tokens -> return "أرز وفاصوليا"
            }
        }
        DISH_PHRASES.firstOrNull { it.regex.containsMatchIn(low) }?.let { return it.arabic }
        for (tok in tokens) DISH_WORDS[tok]?.let { return it }
        return null
    }

    private fun orderedComponentNames(components: List<Pair<String, Double>>): List<String> {
        val merged = LinkedHashMap<String, Double>()
        for ((rawName, grams) in components) {
            val name = shortAr(rawName)
            if (name.isBlank()) continue
            merged[name] = (merged[name] ?: 0.0) + grams.coerceAtLeast(0.0)
        }
        return merged.entries.sortedWith(
            compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key }
        ).map { it.key }
    }

    private data class DishHintRule(val regex: Regex, val arabic: String)
    private val NON_LETTERS = Regex("[^a-z]+")

    /** قاموس أسماء الأطباق الشائعة للعرض فقط (لا يُستخدم في المطابقة أو الحساب الغذائي). */
    private val DISH_HINT_ENTRIES: List<Pair<String, String>> = listOf(
        "chicken kabsa" to "كبسة دجاج", "chicken and rice" to "أرز ودجاج", "rice and chicken" to "أرز ودجاج",
        "chicken rice" to "أرز ودجاج", "grilled chicken" to "دجاج مشوي", "fried chicken" to "دجاج مقلي",
        "roast chicken" to "دجاج محمر", "chicken shawarma" to "شاورما دجاج", "meat shawarma" to "شاورما لحم",
        "stuffed grape leaves" to "ورق عنب", "lentil soup" to "شوربة عدس", "french fries" to "بطاطس مقلية",
        "baked beans" to "فاصوليا مطبوخة", "ice cream" to "آيس كريم", "baba ganoush" to "بابا غنوج",
        "chicken" to "دجاج", "kabsa" to "كبسة", "machboos" to "مكبوس", "mandi" to "مندي",
        "biryani" to "برياني", "maqluba" to "مقلوبة", "mansaf" to "منسف", "jareesh" to "جريش",
        "mutabbaq" to "مطبق", "mutabbak" to "مطبق", "shawarma" to "شاورما", "falafel" to "فلافل",
        "hummus" to "حمص", "foul" to "فول", "fava beans" to "فول", "shakshuka" to "شكشوكة",
        "kebab" to "كباب", "kabab" to "كباب", "tikka" to "تكا", "burger" to "برجر",
        "hamburger" to "برجر", "cheeseburger" to "برجر", "pizza" to "بيتزا", "sandwich" to "ساندويتش",
        "wrap" to "شاورما", "salad" to "سلطة", "soup" to "شوربة", "pasta" to "معكرونة",
        "spaghetti" to "معكرونة", "macaroni" to "معكرونة", "rice" to "أرز", "fries" to "بطاطس مقلية",
        "beans" to "فاصوليا مطبوخة", "eggplant" to "باذنجان", "omelette" to "أومليت", "omelet" to "أومليت",
        "eggs" to "بيض", "egg" to "بيض", "breakfast" to "فطور", "dates" to "تمر",
        "kunafa" to "كنافة", "knafeh" to "كنافة", "luqaimat" to "لقيمات", "samosa" to "سمبوسة",
        "sambusa" to "سمبوسة", "dolma" to "محشي", "fatteh" to "فتة", "tabbouleh" to "تبولة",
        "fattoush" to "فتوش", "moussaka" to "مسقعة", "okra" to "بامية", "couscous" to "كسكسي",
        "tagine" to "طاجن", "pancakes" to "فطائر", "pancake" to "فطائر", "cake" to "كيك",
        "yogurt" to "زبادي", "milk" to "حليب", "coffee" to "قهوة", "tea" to "شاي",
        "juice" to "عصير", "bread" to "خبز", "cheese" to "جبنة", "steak" to "ستيك",
        "beef" to "لحم بقري", "lamb" to "لحم غنم", "mutton" to "لحم غنم", "fish" to "سمك",
        "shrimp" to "روبيان", "apple" to "تفاح", "banana" to "موز", "orange" to "برتقال",
        "fruit" to "فواكه", "vegetables" to "خضار", "stew" to "يخنة", "curry" to "كاري"
    )

    /** عبارات متعددة الكلمات — الأطول أولاً حتى تُطابق «grilled chicken» قبل «chicken». */
    private val DISH_PHRASES: List<DishHintRule> = DISH_HINT_ENTRIES
        .filter { it.first.contains(' ') }
        .sortedByDescending { it.first.length }
        .map { (key, arabic) ->
            DishHintRule(Regex("(^|[^a-z])" + Regex.escape(key) + "([^a-z]|$)"), arabic)
        }

    /** كلمات مفردة — مطابقة تامة للرمز (فلا تُطابق «egg» داخل «eggplant»). */
    private val DISH_WORDS: Map<String, String> = DISH_HINT_ENTRIES
        .filterNot { it.first.contains(' ') }
        .associate { it }

    private fun isGenericHead(head: String): Boolean {
        val norm = ArabicText.normalize(head)
        if (norm in GENERIC_HEADS) return true
        return norm == "وجبات خفيفه" || norm == "وجبات سريعه" || norm == "حبوب جاهزه للاكل"
    }
}
