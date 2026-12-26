package me.rn0x.qiwam.domain.ai

import java.util.Locale

/**
 * سياسة المكوّنات (Phase 23):
 * - المكوّنات الظاهرة (v) هي فقط ما يُرى فعلاً في الصورة. الإضافات الخالصة (زيت/زبدة/سكر/ملح/بهارات)
 *   لا تُقبل كمكوّن ظاهر؛ تصل من Gemma في القائمة المنفصلة h (مكوّنات محتملة غير مرئية).
 * - تُقبل المكوّنات المحتملة غير المرئية فقط من قائمة الأنواع المسموحة المحددة أدناه.
 * - أسماء الحشو/الأدوات (toppings, fork, ملعقة...) تُستبعد بلا ملاحظة.
 * - سقوف واقعية لبعض الأوزان (جبنة/صلصات/خبز) عند عدم إدخال وزن المستخدم.
 * خالص JVM وقابل للاختبار.
 */
object IngredientPolicy {

    private val EN_ADDITIVE_TOKENS = setOf(
        "oil", "butter", "ghee", "margarine", "lard", "shortening", "sugar",
        "honey", "syrup", "molasses", "jaggery", "sweetener", "glucose", "fructose"
    )
    private val EN_FOOD_EXCEPTIONS = setOf("peanut", "almond", "cashew", "apple", "beans", "peas", "snap", "snow")
    private val AR_ADDITIVE_TOKENS = setOf(
        "زيت", "زيوت", "زبده", "زبدة", "سمن", "سمنه", "سمنة", "سكر", "عسل", "دبس", "مربي",
        "مارجرين", "شحم", "شراب", "جلوكوز", "فركتوز", "مستخلص", "ستيفيا"
    )
    private val EN_PLACEHOLDERS = setOf(
        "topping", "toppings", "garnish", "garnishes", "extra", "extras", "addition", "additions",
        "additive", "additives", "ingredient", "ingredients", "food", "meal", "dish", "side",
        "misc", "mixed", "variety", "assorted", "shellfish", "seafood"
    )
    private val AR_PLACEHOLDERS = setOf(
        "اضافات", "اضافه", "مكونات", "مكون", "طعام", "وجبه", "طبق", "متنوعات", "اخري", "جانبي", "محار", "ثمار بحريه"
    )
    /** أدوات المائدة والأواني/الأشياء غير الغذائية التي قد يذكرها النموذج سهواً (fork، ملعقة، صحن…). */
    private val EN_NON_FOOD = setOf(
        "fork", "spoon", "knife", "chopsticks", "utensil", "utensils", "cutlery", "plate", "tray", "napkin", "tissue",
        "table", "placemat", "straw", "cup", "glass", "bottle", "bowl", "mug", "container", "wrapper", "packaging", "hands", "hand"
    )
    private val AR_NON_FOOD = setOf(
        "شوكه", "شوك", "ملعقه", "ملاعق", "سكين", "سكينه", "سكاكين", "صحن", "اطباق", "صينيه", "منديل", "مناديل",
        "كوب", "كاس", "زجاجه", "قنينه", "وعاء", "طاوله", "مفرش", "مصاصه", "علبه", "غلاف"
    )

    /** الأنواع المسموحة للمكوّنات المحتملة غير المرئية (h) — مطابقة لقواعد GBNF. */
    val ALLOWED_HIDDEN: Set<String> = setOf(
        "oil", "olive oil", "butter", "ghee", "sugar", "salt", "spices", "honey", "flour", "milk", "cream",
        "sesame oil", "tomato paste", "mayonnaise", "sauce", "vinegar", "oil and spices"
    )

    fun isGenericPlaceholder(nameEn: String, nameAr: String): Boolean {
        val en = nameEn.lowercase(Locale.ROOT).trim()
        if (en.isNotBlank()) {
            val toks = en.replace(Regex("[^a-z]+"), " ").trim().split(' ').filter { it.isNotBlank() }
            val filler = { t: String -> t == "and" || t == "or" || t == "of" }
            if (toks.isNotEmpty() && toks.all { it in EN_PLACEHOLDERS || filler(it) }) return true
            if (toks.isNotEmpty() && toks.all { it in EN_NON_FOOD || filler(it) }) return true
        }
        val arNorm = ArabicText.normalize(nameAr).trim()
        if (arNorm.isNotBlank()) {
            val toks = arNorm.split(' ').filter { it.isNotBlank() }
            val single = toks.filter { it != "و" && it != "او" && it != "or" }
            if (single.isNotEmpty() && single.all { it in AR_PLACEHOLDERS }) return true
            if (single.isNotEmpty() && single.all { it in AR_NON_FOOD }) return true
        }
        return false
    }

    /** هل الاسم الغذائي إضافة/دهن/سكر خالص (لا يظهر عادةً كمكوّن مرئي مستقل)؟ */
    fun isPureAdditive(nameEn: String, nameAr: String): Boolean {
        val en = nameEn.lowercase(Locale.ROOT).trim()
        val arNorm = ArabicText.normalize(nameAr)
        if (en.isNotBlank()) {
            val toks = en.replace(Regex("[^a-z]+"), " ").trim().split(' ').filter { it.isNotBlank() }
            if (toks.any { it in EN_ADDITIVE_TOKENS } && toks.none { it in EN_FOOD_EXCEPTIONS }) return true
            if (en.endsWith(" oil") || en == "oil" || en == "cooking oil") return true
        }
        if (arNorm.isNotBlank()) {
            val toks = arNorm.split(' ').filter { it.isNotBlank() }
            val arToks = toks.map { if (it.startsWith("و") && it.length > 2) it.substring(1) else it }
            if (arToks.any { it in AR_ADDITIVE_TOKENS }) {
                if (arNorm.contains("فول سوداني") && arNorm.contains("زبده")) return false
                return true
            }
        }
        return false
    }

    /** توحيد اسم المكوّن المحتمل غير المرئي إلى إحدى القيم المسموحة (أو null إن لم يكن مسموحاً). */
    fun canonicalHidden(rawName: String): String? {
        val n = rawName.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z ]"), " ").replace(Regex("\\s+"), " ").trim()
        if (n in ALLOWED_HIDDEN) return n
        return when {
            n == "vegetable oil" || n == "sunflower oil" || n == "corn oil" || n == "canola oil" || n == "cooking oil" || n == "frying oil" -> "oil"
            n == "extra virgin olive oil" || n == "virgin olive oil" -> "olive oil"
            n == "clarified butter" || n == "samneh" || n == "samna" -> "ghee"
            n == "white sugar" || n == "granulated sugar" || n == "brown sugar" || n == "added sugar" -> "sugar"
            n == "table salt" || n == "sea salt" -> "salt"
            n == "spice" || n == "seasoning" || n == "seasonings" || n == "herbs and spices" || n == "pepper" -> "spices"
            n == "wheat flour" || n == "all purpose flour" -> "flour"
            n == "whole milk" || n == "fresh milk" -> "milk"
            n == "heavy cream" || n == "whipping cream" || n == "cream cheese" -> "cream"
            n == "tomato sauce" || n == "sauce" || n == "cooking sauce" -> "sauce"
            n == "toasted sesame oil" -> "sesame oil"
            n == "mayo" -> "mayonnaise"
            else -> null
        }
    }

    fun clampPortionGrams(nameEn: String, nameAr: String, grams: Double): Double {
        if (grams <= 0.0) return grams
        val en = nameEn.lowercase(Locale.ROOT)
        val ar = ArabicText.normalize(nameAr)
        fun has(vararg keys: String) = keys.any { en.contains(it) || ar.contains(it) }
        val cap = when {
            has("cheese", "cheddar", "mozzarella", "جبن", "جبنه") -> 60.0
            has("sauce", "ketchup", "mayonnaise", "mustard", "dressing", "tahini", "صلصه", "صوص", "كاتشب", "مايونيز", "طحينه") -> 80.0
            has("bread", "bun", "toast", "baguette", "خبز", "صمون", "توست") -> 150.0
            else -> return grams
        }
        return minOf(grams, cap)
    }
}
