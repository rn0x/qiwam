package me.rn0x.qiwam.domain.ai

import me.rn0x.qiwam.domain.model.MealType
import java.util.Locale

/**
 * Phase 41 — فهم وصف الوجبة المكتوب بالعربية أو الناتج عن تحويل الصوت إلى نص:
 * «رز 30 جرام دجاج مشوي 100 جرام» ← مكوّنات مطابقة من قاعدة الغذاء مع أوزان وحساب حتمي للسعرات والماكروز.
 *
 * - يعمل محلياً 100% بلا نموذج لغوي: قواعد لغوية عربية + مرادفات + ترتيب قاعدة الغذاء الموحّدة.
 * - يدعم: الأرقام اللاتينية والعربية، الأرقام المكتوبة («ثلاثين»، «مية»، «نص»، «ربع»)، الوحدات
 *   (جرام/كجم/كوب/صحن/ملعقة كبيرة وصغيرة/حبة/قطعة/شريحة/علبة/بطل)، وحدات معروفة عند المكوّنات،
 *   والعطف «و» الملتصق أو المنفصل، وطرق التجهيز (مشوي/مقلي/مسلوق…)، واستنتاج نوع الوجبة من النص
 *   (فطور/غداء/عشاء/سناك).
 * - لا يخترع قيماً: كل سعرة/ماكروز تُحسب من `NutritionFood.facts()` بعد المطابقة. المكوّن غير المعروف
 *   يعود في `unmatched` لعرضه للمستخدم وإضافته يدوياً.
 * - الك quantità تُقدَّر عبر [QuantityEstimator] حسب Food + الوحدة.
 * خالص JVM وقابل للاختبار.
 */
data class ParsedMealItem(
    /** الاسم كما ذُكر في نص المستخدم (بعد التطبيع). */
    val query: String,
    val food: NutritionFood,
    /** طريقة التجهيز المستنتجة (grilled/fried/…) أو فراغ. */
    val method: String,
    val grams: Double,
    /** «وزن صريح» أو «وحدة» أو «حصة افتراضية». */
    val gramsSource: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double
)

data class ParsedMeal(
    val text: String,
    val items: List<ParsedMealItem>,
    /** عبارات لم نتعرف عليها من قاعدة الغذاء — تُعرض للمستخدم ليضيفها يدوياً. */
    val unmatched: List<String>,
    /** نوع الوجبة إن ذُكر صراحةً في النص («فطوري»، «الغداء»…). */
    val mealTypeHint: MealType? = null
) {
    val totalKcal: Double get() = items.sumOf { it.kcal }
    val totalProtein: Double get() = items.sumOf { it.protein }
    val totalCarbs: Double get() = items.sumOf { it.carbs }
    val totalFat: Double get() = items.sumOf { it.fat }
    val totalGrams: Double get() = items.sumOf { it.grams }
    val isEmpty: Boolean get() = items.isEmpty()
}

object MealTextParser {

    const val SOURCE_TEXT = "وصف نصي"
    const val SOURCE_VOICE = "تسجيل صوتي"
    const val GRAMS_EXPLICIT = "وزن صريح"
    const val GRAMS_UNIT = "وحدة"
    const val GRAMS_DEFAULT = "حصة افتراضية"

    // ===== أرقام مكتوبة (بعد التطبيع: ة→ه، أ/إ/آ→ا) =====
    private val NUM_WORDS: Map<String, Double> = mapOf(
        "نص" to 0.5, "نصف" to 0.5, "ربع" to 0.25, "ثلث" to 1.0 / 3.0, "ثلاث ارباع" to 0.75,
        "واحد" to 1.0, "واحده" to 1.0, "اثنين" to 2.0, "اثنان" to 2.0, "ثنتين" to 2.0, "اثنتين" to 2.0,
        "حبتين" to 2.0, "حبه وحده" to 1.0, "ثنتين" to 2.0, "زوج" to 2.0,
        "ثلاث" to 3.0, "ثلاثه" to 3.0, "اربع" to 4.0, "اربعه" to 4.0, "خمس" to 5.0, "خمسه" to 5.0,
        "ست" to 6.0, "سته" to 6.0, "سبع" to 7.0, "سبعه" to 7.0, "ثمان" to 8.0, "ثمانيه" to 8.0,
        "تسع" to 9.0, "تسعه" to 9.0, "عشر" to 10.0, "عشره" to 10.0,
        "عشرين" to 20.0, "ثلاثين" to 30.0, "اربعين" to 40.0, "خمسين" to 50.0,
        "ستين" to 60.0, "سبعين" to 70.0, "ثمانين" to 80.0, "تسعين" to 90.0,
        "ميتين" to 200.0, "ميه" to 100.0, "ثلاثميه" to 300.0, "ربعميه" to 400.0, "خمسميه" to 500.0
    )
    // ملاحظة: «ميه» = 100 عندما يليها جرام/كيلو فقط، وإلا فهي «ماء» بالعامية (انظر parse).

    // ===== الوحدات =====
    private val UNITS: Map<String, String> = mapOf(
        "جرام" to "g", "جرامات" to "g", "جم" to "g", "غ" to "g", "g" to "g", "gm" to "g",
        "gms" to "g", "gram" to "g", "grams" to "g", "قرام" to "g",
        "كيلو" to "kg", "كجم" to "kg", "kg" to "kg", "كيلوغرام" to "kg", "كيلوجرام" to "kg",
        "حبه" to "piece", "حبات" to "piece", "قطعه" to "piece", "قطع" to "piece",
        "وحده" to "piece", "وحدات" to "piece", "عدد" to "piece", "piece" to "piece",
        "pieces" to "piece", "pc" to "piece", "pcs" to "piece",
        "شريحه" to "slice", "شرايح" to "slice", "شرائح" to "slice", "slice" to "slice", "slices" to "slice",
        "كوب" to "cup", "اكواب" to "cup", "كاس" to "cup", "كاسه" to "cup", "كوبايه" to "cup",
        "cup" to "cup", "cups" to "cup",
        "صحن" to "bowl", "طبـق" to "bowl", "طبق" to "bowl", "اطباق" to "bowl", "سلطانيه" to "bowl",
        "زبديه" to "bowl", "bowl" to "bowl", "bowls" to "bowl",
        "ملعقه" to "tbsp", "ملاعق" to "tbsp", "tbsp" to "tbsp", "tablespoon" to "tbsp", "tablespoons" to "tbsp",
        "tsp" to "tsp", "teaspoon" to "tsp", "teaspoons" to "tsp",
        "علبه" to "can", "علب" to "can", "can" to "can", "cans" to "can",
        "بطل" to "bottle", "قاروره" to "bottle", "bottle" to "bottle", "bottles" to "bottle"
    )
    private val QUAL_BIG = setOf("كبيره", "كبير", "كبار")
    private val QUAL_SMALL = setOf("صغيره", "صغير", "صغار")

    // ===== طرق التجهيز =====
    private val METHOD_WORDS: Set<String> = setOf(
        "مشوي", "مشويه", "مشويات", "مقلي", "مقليه", "مسلوق", "مسلوقه",
        "مطبوخ", "مطبوخه", "خام", "نيء", "نيي", "مخبوز", "مخبوزه", "محمر", "محمص", "مبخر",
        "بالفرن", "بالقلايه", "مشوح", "مشوحه"
    )
    private val METHOD_CANONICAL: Map<String, String> = mapOf(
        "مشوي" to "grilled", "مشويه" to "grilled", "مشويات" to "grilled", "مشوح" to "grilled", "مشوحه" to "grilled",
        "مقلي" to "fried", "مقليه" to "fried", "بالقلايه" to "fried",
        "مسلوق" to "boiled", "مسلوقه" to "boiled",
        "مطبوخ" to "cooked", "مطبوخه" to "cooked", "بالفرن" to "baked",
        "مخبوز" to "baked", "مخبوزه" to "baked", "محمر" to "roasted", "محمص" to "roasted",
        "مبخر" to "steamed",
        "خام" to "raw", "نيء" to "raw", "نيي" to "raw"
    )

    // ===== استنتاج نوع الوجبة =====
    private val MEAL_HINTS: Map<String, MealType> = mapOf(
        "فطور" to MealType.BREAKFAST, "فطوري" to MealType.BREAKFAST, "الفطور" to MealType.BREAKFAST,
        "ريوق" to MealType.BREAKFAST, "الريوق" to MealType.BREAKFAST, "صباحي" to MealType.BREAKFAST,
        "غدا" to MealType.LUNCH, "غداء" to MealType.LUNCH, "الغداء" to MealType.LUNCH,
        "غدائي" to MealType.LUNCH, "غداي" to MealType.LUNCH,
        "عشا" to MealType.DINNER, "عشاء" to MealType.DINNER, "العشاء" to MealType.DINNER,
        "عشائي" to MealType.DINNER, "عشاي" to MealType.DINNER,
        "سناك" to MealType.SNACK, "السناك" to MealType.SNACK, "سناكس" to MealType.SNACK
    )

    // ===== كلمات لا تحمل اسم طعام (سرد/حشو) =====
    private val STOP_WORDS: Set<String> = setOf(
        "اكلت", "اكل", "شربت", "شرب", "اخذت", "اخذ", "تناولت", "تناول", "تعشيت", "تغديت", "فطرت",
        "كان", "كانت", "فيه", "فيها", "فيهم", "معي", "عندي", "علي", "لي", "بي", "حقي",
        "بس", "فقط", "تقريبا", "تقريب", "حوالي", "كمان", "ايضا", "بعد", "قبل", "ثم", "مع",
        "اليوم", "يوم", "الصبح", "صبح", "الصباح", "صباح", "الظهر", "ظهر", "الليل", "ليل", "اللي",
        "على", "من", "في", "الى", "عن",
        "هذا", "هذه", "هو", "هي", "هنا", "هناك", "يا", "او", "و", "وش", "اي", "ايش", "شي", "شيء",
        "شوي", "شويه", "كذا", "مره", "مرتين", "نوع", "حق", "طب", "يعني", "زي", "مثل", "عباره",
        "وجبه", "وجبات", "خفيف", "خفيفه", "الصحن", "الطبق", "طبق"
    )

    private val SYNONYMS: Map<String, String> = mapOf(
        "عيش" to "خبز", "بطاطا" to "بطاطس", "فراخ" to "دجاج", "بندوره" to "طماطم",
        "جبنه" to "جبن", "موزه" to "موز", "تفاحه" to "تفاح", "تمره" to "تمر", "بيضه" to "بيض",
        "دجاجه" to "دجاج", "سمكه" to "سمك", "لحمه" to "لحم", "مويه" to "ماء", "ميه" to "ماء",
        "غالبا" to "غالبا"
    )

    /** طرق التجهيز الإنجليزية (قد تخرج من Gemma): تُستخرج من العبارة وتُمرَّر لمطابقة طريقة التحضير. */
    private val METHOD_EN: Map<String, String> = mapOf(
        "grilled" to "grilled", "fried" to "fried", "boiled" to "boiled", "cooked" to "cooked",
        "baked" to "baked", "roasted" to "roasted", "steamed" to "steamed", "raw" to "raw", "toasted" to "toasted"
    )

    /** أسماء إنجليزية شائعة قد يخرجها Gemma ← مفتاح عربي مفضّل (لضمان مطابقة دقيقة من القاعدة). */
    private val EN_PREFERRED: Map<String, String> = mapOf(
        "rice" to "رز", "white rice" to "رز", "cooked rice" to "رز",
        "chicken" to "دجاج", "chicken breast" to "دجاج", "grilled chicken" to "دجاج", "chicken grilled" to "دجاج",
        "egg" to "بيض", "eggs" to "بيض", "boiled egg" to "بيض مسلوق", "fried egg" to "بيض مقلي",
        "bread" to "خبز", "white bread" to "خبز", "toast" to "خبز", "pita" to "خبز عربي", "pita bread" to "خبز عربي",
        "milk" to "حليب", "banana" to "موز", "apple" to "تفاح", "dates" to "تمر", "date" to "تمر",
        "oats" to "شوفان", "oil" to "زيت", "olive oil" to "زيت زيتون", "water" to "ماء",
        "yogurt" to "زبادي", "yoghurt" to "زبادي", "cheese" to "جبن", "tomato" to "طماطم",
        "cucumber" to "خيار", "potato" to "بطاطس", "salad" to "سلطة", "tuna" to "تونة",
        "beef" to "لحم", "steak" to "ستيك", "avocado" to "افوكادو", "pasta" to "معكرونه",
        "butter" to "زبده", "honey" to "عسل", "sugar" to "سكر", "almonds" to "لوز", "nuts" to "مكسرات",
        "orange" to "برتقال", "strawberry" to "فراوله", "strawberries" to "فراوله"
    )

    // ===== مفاتيح مفضّلة (تطبيع عربي → معرّف قاعدة الغذاء) للأطعمة الشائعة الملتبسة =====
    private val PREFERRED_IDS: Map<String, String> = mapOf(
        "بيض مقلي" to "curated_egg_fried", "بيض مسلوق" to "curated_egg_boiled",
        "حليب" to "curated_core_milk", "لبن" to "curated_core_milk",
        "موز" to "usda_173944", "تفاح" to "usda_171688", "فراوله" to "usda_167762", "فراول" to "usda_167762",
        "بطيخ" to "usda_167765", "خيار" to "usda_168409", "بصل" to "usda_170000",
        "شوفان" to "afcd_F006136", "زبادي" to "usda_171284",
        "ما" to "afcd_F008377", "ماء" to "afcd_F008377", "مويه" to "afcd_F008377", "ميه" to "afcd_F008377",
        "جبن" to "curated_core_cheese",
        "خبز" to "curated_core_bread", "توست" to "curated_core_bread", "عيش" to "curated_core_bread",
        "خبز عربي" to "usda_172816", "بيتا" to "usda_172816", "رغيف" to "curated_core_bread",
        "بيض" to "curated_egg_boiled",
        "دجاج" to "curated_core_chicken", "صدر دجاج" to "curated_core_chicken",
        "لحم" to "curated_beef_steak", "لحم بقري" to "curated_beef_steak",
        "رز" to "curated_core_rice", "ارز" to "curated_core_rice",
        "ارز ابيض" to "curated_core_rice", "رز ابيض" to "curated_core_rice", "ارز مطبوخ" to "curated_core_rice",
        "تونة" to "curated_tuna_canned", "تونه" to "curated_tuna_canned",
        "سلطه" to "curated_salad_green", "سلطة" to "curated_salad_green",
        "زيت" to "curated_core_oil", "زيت زيتون" to "curated_core_olive_oil",
        "زبده" to "curated_core_butter", "زبدة" to "curated_core_butter",
        "سمنه" to "curated_core_ghee", "قشطه" to "curated_core_cream", "قشطة" to "curated_core_cream",
        "عسل" to "curated_core_honey", "سكر" to "curated_core_sugar", "ملح" to "curated_core_salt",
        "دقيق" to "curated_core_flour", "طحين" to "curated_core_flour",
        "طحينه" to "curated_tahini", "طحينة" to "curated_tahini",
        "مايونيز" to "curated_core_mayonnaise",
        "فاصوليا" to "curated_baked_beans", "فاصولياء" to "curated_baked_beans",
        "بازلاء" to "curated_green_peas", "بسله" to "curated_green_peas", "بازيلا" to "curated_green_peas",
        "ذره" to "curated_sweet_corn", "كوسه" to "curated_zucchini", "كوسا" to "curated_zucchini",
        "قرنبيط" to "curated_cauliflower", "بروكلي" to "curated_broccoli", "سبانخ" to "curated_spinach",
        "مانجو" to "curated_mango", "افوكادو" to "curated_avocado",
        "معكرونه" to "usda_169737", "مكرونه" to "usda_169737", "باستا" to "usda_169737", "مكرونة" to "usda_169737",
        "شاي" to "curated_tea_black", "قهوه" to "curated_coffee_black", "قهوة" to "curated_coffee_black",
        "عصير" to "curated_fruit_juice",
        "فول" to "eg_45", "فول مدمس" to "eg_45", "عدس" to "afcd_F005177",
        "تمر" to "usda_168191",
        "طماطم" to "afcd_F009190", "طماط" to "afcd_F009190", "بندوره" to "afcd_F009190",
        "بطاطس" to "cofid_13_489", "سمك" to "usda_175177", "لوز" to "cofid_14_870",
        "مكسرات" to "cofid_14_880", "تونه معلبه" to "curated_tuna_canned",
        "ستيك" to "curated_beef_steak", "لحم مشوي" to "curated_beef_steak"
    )

    // ===== الأنواع الداخلية =====
    private sealed interface Tok {
        data class Num(val v: Double) : Tok
        data class UnitT(val u: String) : Tok
        data class W(val t: String) : Tok
        object Sep : Tok
    }

    private sealed interface Elem {
        data class Qty(val value: Double, val unit: String, val explicitUnit: Boolean) : Elem
        data class Words(val text: String) : Elem
    }

    private data class Found(val food: NutritionFood, val method: String)

    private val DIGITS = Regex("^\\d+(?:\\.\\d+)?$")
    private val LEAD_DIGITS = Regex("^(\\d+(?:\\.\\d+)?)([\\p{L}].*)$")

    /** تحليل الوصف النصي إلى مكوّنات مطابقة من قاعدة الغذاء مع الأوزان والقيم المحسوبة. */
    fun parse(db: NutritionDb, text: String): ParsedMeal {
        val raw = text.trim()
        if (raw.isEmpty()) return ParsedMeal(raw, emptyList(), emptyList(), null)
        val toks = tokenize(raw, db)

        // استخراج نوع الوجبة وإزالة كلمات الحشو
        var hint: MealType? = null
        val cleaned = ArrayList<Tok>(toks.size)
        var i = 0
        while (i < toks.size) {
            val t = toks[i]
            if (t is Tok.W) {
                if (t.t == "وجبه" || t.t == "وجبات") {
                    val nxt = toks.getOrNull(i + 1) as? Tok.W
                    if (nxt != null && (nxt.t == "خفيفه" || nxt.t == "خفيف")) {
                        if (hint == null) hint = MealType.SNACK
                        i += 2
                        continue
                    }
                }
                val h = MEAL_HINTS[t.t]
                if (h != null) {
                    if (hint == null) hint = h
                    i++
                    continue
                }
                if (t.t in STOP_WORDS) {
                    i++
                    continue
                }
            }
            cleaned.add(t)
            i++
        }

        // تقسيم إلى عبارات مفصولة بفواصل/عطف
        val clauses = ArrayList<List<Tok>>()
        var cur = ArrayList<Tok>()
        for (t in cleaned) {
            if (t is Tok.Sep) {
                if (cur.isNotEmpty()) { clauses.add(cur); cur = ArrayList() }
            } else cur.add(t)
        }
        if (cur.isNotEmpty()) clauses.add(cur)

        val items = ArrayList<ParsedMealItem>()
        val unmatched = ArrayList<String>()
        for (clause in clauses) {
            val elements = parseElements(clause)
            val runIdx = elements.indices.filter { elements[it] is Elem.Words }
            if (runIdx.isEmpty()) continue
            val usedRuns = HashSet<Int>()
            val assigned = HashMap<Int, Elem.Qty>()
            for ((idx, el) in elements.withIndex()) {
                if (el !is Elem.Qty) continue
                val prev = runIdx.lastOrNull { it < idx && it !in usedRuns }
                val next = runIdx.firstOrNull { it > idx && it !in usedRuns }
                val preferPrev = el.unit == "g" || el.unit == "kg" || !el.explicitUnit && el.value >= 15.0
                val target = if (preferPrev) (prev ?: next) else (next ?: prev)
                if (target != null) {
                    usedRuns.add(target)
                    assigned[target] = el
                }
            }
            for (ri in runIdx) {
                val phrase = (elements[ri] as Elem.Words).text.trim()
                if (phrase.isEmpty()) continue
                val found = resolve(db, phrase)
                if (found == null) {
                    unmatched.add(phrase)
                    continue
                }
                val qty = assigned[ri]
                val (grams, source) = if (qty != null) gramsFor(found.food, qty) else defaultGrams(found.food)
                if (grams <= 0.0) continue
                val facts = found.food.facts(grams)
                items.add(
                    ParsedMealItem(
                        query = phrase, food = found.food, method = found.method, grams = grams,
                        gramsSource = source, kcal = facts.kcal, protein = facts.protein,
                        carbs = facts.carb, fat = facts.fat
                    )
                )
            }
        }
        return ParsedMeal(raw, items.distinctBy { it.food.id to Math.round(it.grams * 10) }, unmatched, hint)
    }

    // ===== التقطيع والتصنيف =====

    private fun normalizeChars(raw: String): String {
        val sb = StringBuilder(raw.length + 8)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            val o = c.code
            when {
                o in 0x064B..0x065F || o == 0x0670 || o == 0x0640 || o in 0x06D6..0x06ED -> {}
                c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ' -> sb.append('ا')
                c == 'ى' || c == 'ی' -> sb.append('ي')
                c == 'ة' -> sb.append('ه')
                c == 'ؤ' -> sb.append('و')
                c == 'ئ' -> sb.append('ي')
                c == 'ء' -> sb.append(' ')
                o in 0x0660..0x0669 -> sb.append(('0'.code + (o - 0x0660)).toChar())
                o in 0x06F0..0x06F9 -> sb.append(('0'.code + (o - 0x06F0)).toChar())
                c == '،' || c == ',' || c == '؛' || c == ';' || c == '\n' || c == '\r' ||
                    c == '+' || c == '&' || c == '|' || c == '/' -> sb.append(" | ")
                c.isLetterOrDigit() -> sb.append(c.lowercaseChar())
                c == '.' -> sb.append(
                    if (i > 0 && i + 1 < raw.length && raw[i - 1].isDigit() && raw[i + 1].isDigit()) '.' else ' '
                )
                else -> sb.append(' ')
            }
            i++
        }
        return sb.toString()
    }

    private fun tokenize(raw: String, db: NutritionDb): List<Tok> {
        val words = normalizeChars(raw).split(' ').filter { it.isNotEmpty() }
        val pieces = ArrayList<String>(words.size + 8)
        for (w in words) {
            if (w == "|") { pieces.add("|"); continue }
            val m = LEAD_DIGITS.matchEntire(w)
            if (m != null && !DIGITS.matches(w)) {
                pieces.add(m.groupValues[1])
                pieces.add(m.groupValues[2])
                continue
            }
            pieces.add(w)
        }
        val out = ArrayList<Tok>(pieces.size + 4)
        for (p in pieces) {
            if (p == "|") { out.add(Tok.Sep); continue }
            if (p == "و") { out.add(Tok.Sep); continue }
            // «و» العطف الملتصقة: «ودجاج» أو «و2» ← «|» + الباقي إن كان معروفاً
            if (p.length >= 2 && p[0] == 'و' && p !in UNITS && p !in NUM_WORDS) {
                val rest = p.substring(1)
                if (looksLikeItem(rest, db)) {
                    out.add(Tok.Sep)
                    out.add(classify(rest))
                    continue
                }
            }
            out.add(classify(p))
        }
        return out
    }

    private fun classify(word: String): Tok {
        if (DIGITS.matches(word)) return Tok.Num(word.toDouble())
        val folded = foldWord(word)
        NUM_WORDS[folded]?.let { v ->
            if (folded != "ميه") return Tok.Num(v)
        }
        UNITS[folded]?.let { return Tok.UnitT(it) }
        return Tok.W(folded)
    }

    private fun foldWord(word: String): String {
        val w = word.trim().lowercase(Locale.ROOT)
        if (w.length > 3 && w.startsWith("ال") && w[2].isLetter()) return w.substring(2)
        return w
    }

    private fun stripTrailingHa(w: String): String =
        if (w.length > 2 && w.endsWith("ه")) w.dropLast(1) else w

    /** كلمات رأس/جزء طعام تُعتبر بداية مكوّن عند فصل «و» الملتصقة («وصدر دجاج» ← «و» + «صدر دجاج»). */
    private val FOOD_HEAD_WORDS = setOf("صدر", "فخذ", "ورك", "جناح", "لحم", "سمك", "رز", "ارز", "خبز", "دجاج", "فراخ", "كبد", "قلب", "راس")

    private fun looksLikeItem(rest: String, db: NutritionDb): Boolean {
        if (rest.isEmpty()) return false
        if (DIGITS.matches(rest)) return true
        val f = foldWord(rest)
        if (f in UNITS || f in NUM_WORDS || f in SYNONYMS || f in PREFERRED_IDS || f in FOOD_HEAD_WORDS) return true
        val stripped = stripTrailingHa(f)
        if (stripped != f && (stripped in SYNONYMS || stripped in PREFERRED_IDS || stripped in UNITS)) return true
        if (db.exact(f).isNotEmpty() || db.exact(stripped).isNotEmpty()) return true
        return false
    }

    private fun parseElements(clause: List<Tok>): List<Elem> {
        val elements = ArrayList<Elem>()
        var words = ArrayList<String>()
        fun flush() {
            if (words.isNotEmpty()) {
                elements.add(Elem.Words(words.joinToString(" ")))
                words = ArrayList()
            }
        }
        var j = 0
        while (j < clause.size) {
            when (val t = clause[j]) {
                is Tok.Num -> {
                    var unit: String? = null
                    var used = 1
                    val nxt = clause.getOrNull(j + 1)
                    if (nxt is Tok.UnitT) {
                        unit = nxt.u
                        used = 2
                        if (unit == "tbsp") {
                            val q = clause.getOrNull(j + 2) as? Tok.W
                            if (q != null && q.t in QUAL_SMALL) { unit = "tsp"; used = 3 }
                            else if (q != null && q.t in QUAL_BIG) { unit = "tbsp"; used = 3 }
                        }
                    }
                    flush()
                    if (unit != null) elements.add(Elem.Qty(t.v, unit, true))
                    else elements.add(Elem.Qty(t.v, "piece", false))
                    j += used
                }
                is Tok.UnitT -> {
                    var unit = t.u
                    var used = 1
                    if (unit == "tbsp") {
                        val q = clause.getOrNull(j + 1) as? Tok.W
                        if (q != null && q.t in QUAL_SMALL) { unit = "tsp"; used = 2 }
                        else if (q != null && q.t in QUAL_BIG) { unit = "tbsp"; used = 2 }
                    }
                    flush()
                    elements.add(Elem.Qty(1.0, unit, true))
                    j += used
                }
                is Tok.W -> {
                    val nxt = clause.getOrNull(j + 1)
                    if (t.t == "ميه" && nxt is Tok.UnitT) {
                        flush()
                        elements.add(Elem.Qty(100.0, nxt.u, true))
                        j += 2
                    } else {
                        words.add(t.t)
                        j++
                    }
                }
                Tok.Sep -> j++
            }
        }
        flush()
        return elements
    }

    // ===== مطابقة اسم المكوّن =====

    private fun resolve(db: NutritionDb, phraseRaw: String): Found? {
        val norm = ArabicText.normalize(phraseRaw)
        if (norm.isEmpty()) return null
        val words = norm.split(' ').filter { it.isNotEmpty() }
        val methodWord = words.firstOrNull { it in METHOD_WORDS }
        val methodEnWord = words.firstOrNull { it in METHOD_EN }
        val coreWords = words.filterNot { it in METHOD_WORDS || it in METHOD_EN }
        val core = if (coreWords.isEmpty()) norm else coreWords.joinToString(" ")
        val methodEn = methodWord?.let { METHOD_CANONICAL[it] } ?: methodEnWord?.let { METHOD_EN[it] } ?: ""

        val variants = LinkedHashSet<String>()
        variants.add(norm)
        variants.add(core)
        EN_PREFERRED[norm]?.let { variants.add(it) }
        EN_PREFERRED[core]?.let { variants.add(it) }
        val synCore = coreWords.joinToString(" ").let { toks ->
            toks.split(' ').joinToString(" ") { SYNONYMS[it] ?: it }
        }
        if (synCore.isNotBlank()) variants.add(synCore)
        EN_PREFERRED[synCore]?.let { variants.add(it) }
        for (base in variants.toList()) {
            val ws = base.split(' ').toMutableList()
            if (ws.isNotEmpty()) {
                val last = ws.last()
                val stripped = stripTrailingHa(last)
                if (stripped != last && stripped.length >= 2) {
                    ws[ws.size - 1] = stripped
                    variants.add(ws.joinToString(" "))
                }
            }
        }
        // جمع المؤنث السالم: «تمرات» ← «تمر»، «بيضات» ← «بيض»
        for (base in variants.toList()) {
            val ws = base.split(' ').toMutableList()
            if (ws.isNotEmpty()) {
                val last = ws.last()
                if (last.length > 3 && last.endsWith("ات")) {
                    ws[ws.size - 1] = last.dropLast(2)
                    variants.add(ws.joinToString(" "))
                }
            }
        }
        // إعادة محاولة المفاتيح المفضّلة بعد التنويعات (طريقة التجهيز من Gemma مثل «grilled chicken»)
        if (methodEn.isNotBlank()) {
            for (v in variants.toList()) {
                val withMethod = when (v) {
                    "دجاج" -> if (methodEn == "grilled") "دجاج مشوي" else null
                    "بيض" -> if (methodEn == "fried") "بيض مقلي" else if (methodEn == "boiled") "بيض مسلوق" else null
                    else -> null
                }
                if (withMethod != null) variants.add(withMethod)
            }
        }

        for (v in variants) preferredFood(db, v)?.let { return Found(it, methodEn) }

        for (v in variants) {
            val results = runCatching { IngredientLibrary.search(db, v, limit = 6).items }.getOrDefault(emptyList())
            val hit = results.firstOrNull { strongMatch(v, it) }
            if (hit != null) return Found(hit, methodEn)
        }
        for (v in variants) {
            val fm = runCatching { FoodMatcher.match(db, nameEn = "", nameAr = v, method = methodEn) }.getOrNull()
            if (fm != null) return Found(fm.food, methodEn)
        }
        return null
    }

    private fun preferredFood(db: NutritionDb, key: String): NutritionFood? {
        val id = PREFERRED_IDS[key] ?: return null
        return db.food(id)
    }

    private fun strongMatch(core: String, food: NutritionFood): Boolean {
        val q = ArabicText.normalize(core)
        if (q.isEmpty()) return false
        val qTokens = q.split(' ').filter { it.length >= 2 }
        val fields = ArrayList<String>(4 + food.aliases.size)
        fields.add(food.nameAr); fields.add(food.nameEn); fields.add(food.displayAr)
        fields.addAll(food.aliases)
        val normFields = fields.map { raw ->
            if (ArabicText.containsArabic(raw)) ArabicText.normalize(raw) else raw.trim().lowercase(Locale.ROOT)
        }.filter { it.isNotEmpty() }
        for (n in normFields) {
            if (n == q) return true
            if (n.startsWith("$q ")) return true
            if (q.length >= 4 && n.contains(q)) return true
        }
        if (food.nameEn.lowercase(Locale.ROOT).startsWith(q) && q.length >= 3) return true
        val blob = normFields.joinToString(" ")
        return qTokens.isNotEmpty() && qTokens.all { it.length >= 3 && it in blob }
    }

    // ===== الوزن =====

    private fun isTuna(food: NutritionFood): Boolean =
        food.id == "curated_tuna_canned" || food.nameEn.contains("tuna", ignoreCase = true)

    private fun gramsFor(food: NutritionFood, qty: Elem.Qty): Pair<Double, String> {
        return when {
            qty.unit == "g" -> qty.value.coerceIn(1.0, 3000.0) to GRAMS_EXPLICIT
            qty.unit == "kg" -> (qty.value * 1000.0).coerceIn(1.0, 5000.0) to GRAMS_EXPLICIT
            // «رز 30» بلا وحدة: العدد الكبير يعني غرامات (اختصار شائع في الوصف الصوتي)
            !qty.explicitUnit && qty.unit == "piece" && qty.value >= 15.0 ->
                qty.value.coerceIn(1.0, 3000.0) to GRAMS_EXPLICIT
            qty.unit == "can" && isTuna(food) -> 140.0 to GRAMS_UNIT
            else -> QuantityEstimator.gramsFor(food, qty.unit, qty.value) to GRAMS_UNIT
        }
    }

    private fun defaultGrams(food: NutritionFood): Pair<Double, String> {
        val g = food.servingG.takeIf { it in 15.0..450.0 } ?: 100.0
        return g to GRAMS_DEFAULT
    }
}
