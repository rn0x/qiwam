package me.rn0x.qiwam.domain.ai

import kotlin.math.min

/**
 * Phase 23 — طبقة تقدير الكمية (Quantity Estimation):
 *  1) وزن أساسي من «الوحدة + العدد» القادمين من Gemma 4 E2B (قطعة/شريحة/كوب/ملعقة...) عبر جدول أوزان قياسية لكل صنف.
 *  2) دمج نسبي مع مساحة كل مكوّن من قناع التقسيم (FoodSeg103) مع وزن كثافة/سمك لكل صنف
 *     (fuseWithSegmentation) — يحافظ على الكتلة الكلية ويصحّح النِسب النسبية بصرياً.
 *  3) تقدير كميات المكوّنات المحتملة غير المرئية (زيت/زبدة/سمن/سكر/ملح/بهارات...) بحدود صغيرة حسب الثقة.
 * كل الأوزان تقديرية وقابلة للتعديل، والسعرات تُحسب في طبقة الحساب من قاعدة البيانات فقط.
 * خالص JVM وقابل للاختبار.
 */
object QuantityEstimator {

    val UNITS: Set<String> = linkedSetOf("piece", "slice", "cup", "bowl", "glass", "can", "bottle", "tbsp", "tsp", "g")

    fun canonicalUnit(raw: String): String {
        val u = raw.trim().lowercase()
        return when (u) {
            "piece", "pieces", "pc", "pcs", "unit", "units", "item", "items", "whole" -> "piece"
            "slice", "slices" -> "slice"
            "cup", "cups" -> "cup"
            "bowl", "bowls" -> "bowl"
            "glass", "glasses" -> "glass"
            "can", "cans" -> "can"
            "bottle", "bottles" -> "bottle"
            "tbsp", "tablespoon", "tablespoons" -> "tbsp"
            "tsp", "teaspoon", "teaspoons" -> "tsp"
            "g", "gram", "grams", "gm" -> "g"
            else -> "g"
        }
    }

    fun gramsFor(food: NutritionFood, unitRaw: String, count: Double, fallbackGrams: Double = 0.0): Double {
        val unit = canonicalUnit(unitRaw)
        if (unit == "g") {
            val base = when {
                fallbackGrams > 0.0 -> fallbackGrams
                food.servingG in 20.0..450.0 -> food.servingG
                else -> 100.0
            }
            return roundPortion(base.coerceIn(2.0, 2500.0))
        }
        val c = if (count > 0.0) count.coerceIn(0.25, 8.0) else 1.0
        val per = perUnitGrams(food, unit)
        val capped = (per * c).coerceIn(1.0, maxGrams(food, unit))
        return roundPortion(capped)
    }

    fun perUnitGrams(food: NutritionFood, unitRaw: String): Double {
        val unit = canonicalUnit(unitRaw)
        val en = food.nameEn.lowercase()
        val enTokens = TOKEN.findAll(en).map { it.value }.toSet()
        val ar = ArabicText.normalize(food.nameAr)
        val arVars = arabicVariants(ar)
        fun has(vararg keys: String): Boolean = keys.any { matchKey(en, enTokens, ar, arVars, it) }
        return when (unit) {
            "piece" -> when {
                has("fried egg", "omelet", "omelette") -> 100.0
                has("boiled egg", "egg", "بيض") && !has("eggplant", "باذنجان") -> 50.0
                has("date", "تمر") && !has("aseedah", "عصيده") -> 15.0
                has("burger bun", "hamburger bun") -> 75.0
                has("bun", "صمون") -> 70.0
                has("pizza crust") -> 95.0
                has("pizza") -> 120.0
                has("pita", "بيتا", "خبز عربي") -> 60.0
                has("bread", "toast", "خبز", "توست") -> 35.0
                has("pancake", "بان كيك", "بانكيك", "فطائر") -> 50.0
                has("croissant") -> 60.0
                has("meatball", "kofta", "كفته", "كفتة") -> 30.0
                has("falafel", "فلافل", "طعميه", "طعمية") -> 18.0
                has("sausage", "سجق", "نقاق") -> 45.0
                has("chicken thigh", "chicken leg", "drumstick", "فخذ دجاج", "ساق دجاج") -> 100.0
                has("chicken breast") || has("chicken", "دجاج") -> 120.0
                has("steak", "ستيك") -> 170.0
                has("fish", "سمك") -> 130.0
                has("shrimp", "جمبري", "روبيان") -> 12.0
                has("beef", "patty", "meat", "لحم") -> 100.0
                has("tuna", "تونه", "تونة") -> 60.0
                has("olive", "زيتون") -> 5.0
                has("nut", "almond", "peanut", "cashew", "walnut", "pistachio", "مكسرات", "لوز", "فول سوداني", "كاجو", "جوز", "فستق") -> 20.0
                has("parsley", "basil", "cilantro", "mint", "بقدونس", "ريحان", "كزبره", "نعناع") -> 5.0
                has("banana", "موز") -> 118.0
                has("apple", "تفاح") -> 160.0
                has("orange", "برتقال") -> 140.0
                has("mango", "مانجو") -> 150.0
                has("avocado", "افوكادو") -> 150.0
                has("strawberr", "فراوله") -> 15.0
                has("grape", "عنب") -> 90.0
                has("watermelon", "بطيخ") -> 250.0
                has("pomegranate", "رمان") -> 160.0
                has("fig", "تين") -> 50.0
                has("fries", "فرايز", "بطاطس محمره") -> 150.0
                has("potato", "بطاطس") -> 150.0
                has("tomato", "طماط") -> 100.0
                has("cucumber", "خيار") -> 100.0
                has("carrot", "جزر") -> 70.0
                has("onion", "بصل") -> 100.0
                has("pepper", "فلفل") -> 100.0
                has("lettuce", "خس") -> 150.0
                has("salad", "سلطه") -> 150.0
                has("cheese", "جبن") -> 30.0
                has("cookie", "كوكيز", "بسكويت") -> 25.0
                has("chocolate", "شوكولاته") -> 35.0
                has("cake", "كيك", "كعكه") -> 90.0
                has("ice cream", "ايس كريم", "مثلجات") -> 100.0
                has("samosa", "sambusa", "سمبوس") -> 40.0
                has("rice", "ارز", "رز") -> 180.0
                has("pasta", "معكرونه", "مكرونه", "سباغيتي") -> 180.0
                else -> food.servingG.takeIf { it in 30.0..250.0 } ?: 100.0
            }
            "slice" -> when {
                has("pizza crust") -> 95.0
                has("pizza") -> 120.0
                has("cheese", "جبن") -> 22.0
                has("bread", "toast", "خبز", "توست") -> 35.0
                has("pita", "بيتا") -> 60.0
                has("cake", "كيك", "كعكه") -> 90.0
                has("pie") -> 100.0
                has("tomato", "طماط") -> 20.0
                has("cucumber", "خيار") -> 10.0
                has("onion", "بصل") -> 15.0
                has("pepper", "فلفل") -> 15.0
                has("lemon", "ليمون") -> 10.0
                has("carrot", "جزر") -> 8.0
                has("avocado", "افوكادو") -> 30.0
                has("egg") && !has("eggplant") -> 50.0
                has("sausage", "سجق") -> 30.0
                has("beef", "steak", "meat", "لحم") -> 80.0
                has("chicken", "دجاج") -> 60.0
                has("fish", "سمك") -> 80.0
                else -> food.servingG.takeIf { it in 15.0..80.0 } ?: 35.0
            }
            "cup" -> when {
                has("rice", "ارز", "رز") -> 180.0
                has("pasta", "noodle", "معكرونه", "مكرونه", "سباغيتي") -> 150.0
                has("soup", "شوربه") -> 240.0
                has("salad", "سلطه") -> 60.0
                has("lettuce", "خس") -> 50.0
                has("beans", "lentil", "chickpea", "فاصوليا", "عدس", "حمص") -> 180.0
                has("sauce", "ketchup", "mayonnaise", "tahini", "dressing", "salsa", "صوص", "صلصه", "كاتشب", "مايونيز", "طحينه") -> 240.0
                has("yogurt", "زبادي", "لبنه") -> 245.0
                has("milk", "حليب", "لبن") -> 245.0
                has("ice cream", "ايس كريم") -> 135.0
                has("nut", "almond", "peanut", "cashew", "walnut", "pistachio", "مكسرات", "لوز", "فول سوداني", "كاجو", "جوز", "فستق") -> 130.0
                has("fruit", "fruit juice") -> 150.0
                has("strawberr", "فراوله") -> 150.0
                has("grape", "عنب") -> 150.0
                has("blueberr") -> 150.0
                has("tomato", "طماط") -> 180.0
                has("cucumber", "خيار") -> 120.0
                has("carrot", "جزر") -> 128.0
                has("corn", "ذره") -> 150.0
                has("peas", "بازلاء", "بسله", "بازيلا") -> 150.0
                has("fruit") -> 150.0
                has("vegetable", "خضار") -> 120.0
                has("oat", "cereal", "شوفان") -> 80.0
                else -> 150.0
            }
            "bowl" -> when {
                has("soup", "شوربه") -> 350.0
                has("rice", "ارز", "رز") -> 300.0
                has("pasta", "noodle", "معكرونه", "مكرونه", "سباغيتي") -> 300.0
                has("salad", "سلطه") -> 200.0
                has("yogurt", "زبادي") -> 250.0
                has("cereal", "oat", "شوفان") -> 250.0
                has("beans", "lentil", "chickpea", "فاصوليا", "عدس", "حمص") -> 250.0
                has("onion", "pepper", "tomato", "vegetable", "بصل", "فلفل", "طماط", "خضار") -> 120.0
                else -> 300.0
            }
            "glass" -> 240.0
            "can" -> 330.0
            "bottle" -> 500.0
            "tbsp" -> 15.0
            "tsp" -> 5.0
            else -> food.servingG.takeIf { it in 20.0..400.0 } ?: 100.0
        }
    }

    fun maxGrams(food: NutritionFood, unitRaw: String): Double {
        val unit = canonicalUnit(unitRaw)
        if (unit == "tbsp" || unit == "tsp") return 120.0
        val en = food.nameEn.lowercase()
        val enTokens = TOKEN.findAll(en).map { it.value }.toSet()
        val ar = ArabicText.normalize(food.nameAr)
        val arVars = arabicVariants(ar)
        fun has(vararg keys: String): Boolean = keys.any { matchKey(en, enTokens, ar, arVars, it) }
        return when {
            has("cola", "juice", "milk", "tea", "coffee", "water", "drink", "كولا", "عصير", "حليب", "قهوه", "شاي") -> 1000.0
            has("pizza crust", "pizza") -> 480.0
            has("bun") -> 225.0
            has("rice", "pasta", "noodle", "ارز", "رز", "معكرونه", "مكرونه", "باستا") -> 450.0
            has("sauce", "ketchup", "mayonnaise", "tahini", "dressing", "dip", "صلصه", "كاتشب", "مايونيز", "طحينه") -> 120.0
            has("cheese", "جبن") -> 120.0
            has("bread", "toast", "خبز", "توست") -> 210.0
            has("chicken", "beef", "meat", "steak", "fish", "lamb", "patty", "دجاج", "لحم", "سمك", "ستيك") -> 350.0
            has("nut", "almond", "peanut", "cashew", "walnut", "pistachio", "مكسرات", "لوز", "فول سوداني") -> 150.0
            unit == "piece" || unit == "slice" || unit == "cup" || unit == "bowl" -> 450.0
            else -> 600.0
        }
    }

    /**
     * دمج مساحات الأقنعة (FoodSeg103) مع الكتل الأساسية:
     * العناصر التي لها قناع فقط تُدمج نِسبها مع الكتل الأساسية داخل مجموعها (alpha=0.30)؛
     * لا يتغيّر إجمالي وزن المجموعة، وتُصحّح النسب النسبية بصرياً.
     * @param baseGrams الكتل الأساسية بالغرام لكل مكوّن
     * @param areaShare نسبة مساحة القناع من إجمالي بكسلات الطعام (null إذا لم يُطابق المكوّن)
     * @param densityWeight وزن الكثافة/السمك النسبي للصنف من seg_classes.json
     */
    fun fuseWithSegmentation(
        baseGrams: List<Double>, areaShare: List<Double?>, densityWeight: List<Double>, alpha: Double = 0.30
    ): List<Double> {
        val n = baseGrams.size
        if (n == 0 || areaShare.size != n || densityWeight.size != n) return baseGrams
        val idx = (0 until n).filter { (areaShare[it] ?: 0.0) > 0.0 }
        if (idx.size < 2) return baseGrams
        val groupTotal = idx.sumOf { baseGrams[it].coerceAtLeast(0.0) }
        if (groupTotal <= 0.0) return baseGrams
        val visual = idx.map { (areaShare[it] ?: 0.0) * densityWeight[it].coerceAtLeast(0.05) }
        val sumV = visual.sum()
        if (sumV <= 0.0) return baseGrams
        val baseSum = idx.sumOf { baseGrams[it].coerceAtLeast(0.0) }
        val out = baseGrams.toMutableList()
        for ((k, i) in idx.withIndex()) {
            val bShare = baseGrams[i].coerceAtLeast(0.0) / baseSum
            val vShare = visual[k] / sumV
            out[i] = groupTotal * ((1.0 - alpha) * bShare + alpha * vShare)
        }
        return out
    }

    /** كميات صغيرة للمكوّنات المحتملة غير المرئية (تُذكر في h من Gemma) حسب النوع والثقة. */
    fun hiddenGrams(food: NutritionFood, rawNameEn: String, confidence: Float): Double {
        val id = food.id
        val n = rawNameEn.lowercase()
        val base = when {
            id == "curated_oil" || id == "curated_olive_oil" || id == "curated_sesame_oil" || id == "curated_oil_spices" -> 5.0
            id == "curated_ghee" || id == "curated_butter" -> 5.0
            id == "curated_sugar" || id == "curated_honey" -> 7.0
            id == "curated_salt" -> 1.0
            id == "curated_spices" -> 1.5
            id == "curated_flour" -> 10.0
            id == "curated_milk" || id == "curated_cream" -> 15.0
            id == "curated_mayonnaise" || id == "curated_tomato_paste" || id == "curated_vinegar" || id == "curated_tomato_sauce" -> 8.0
            n.contains("oil") -> 5.0
            n.contains("butter") || n.contains("ghee") -> 5.0
            n.contains("sugar") || n.contains("honey") -> 7.0
            n.contains("salt") -> 1.0
            n.contains("spice") || n.contains("pepper") -> 1.5
            n.contains("flour") -> 10.0
            n.contains("milk") || n.contains("cream") -> 15.0
            else -> 5.0
        }
        val conf = confidence.coerceIn(0.0f, 1.0f)
        val factor = 0.6 + 0.8 * conf
        val cap = when {
            id == "curated_salt" || id == "curated_spices" || id == "curated_oil_spices" -> 3.0
            n.contains("sugar") || n.contains("honey") -> 12.0
            n.contains("oil") || n.contains("ghee") || n.contains("butter") -> 12.0
            else -> 25.0
        }
        return roundPortion((base * factor).coerceIn(0.5, cap))
    }

    fun roundPortion(grams: Double): Double =
        if (grams < 20.0) Math.round(grams * 2.0) / 2.0 else Math.round(grams / 5.0) * 5.0

    private val TOKEN = Regex("[a-z]+")

    private fun arabicVariants(ar: String): Set<String> {
        val out = HashSet<String>()
        for (tok in ar.split(' ')) {
            if (tok.isEmpty()) continue
            var cur = tok
            out.add(cur)
            var guard = 0
            while (guard++ < 2 && cur.length > 2 && cur[0] in "وبكلف") {
                cur = cur.substring(1)
                if (cur.length > 3 && cur.startsWith("ال")) cur = cur.substring(2)
                out.add(cur)
            }
            if (cur.length > 3 && cur.startsWith("ال")) out.add(cur.substring(2))
        }
        return out
    }

    private fun matchKey(en: String, enTokens: Set<String>, ar: String, arVars: Set<String>, key: String): Boolean {
        val k = key.lowercase()
        if (k.any { it in '\u0600'..'\u06FF' }) {
            val n = ArabicText.normalize(k)
            if (n.isEmpty()) return false
            return if (n.contains(' ')) ar.contains(n) else n in arVars
        }
        if (k.contains(' ')) return en.contains(k)
        if (k.length >= 5) return en.contains(k)
        return k in enTokens
    }
}
