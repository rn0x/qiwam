package me.rn0x.qiwam.domain.ai

import me.rn0x.qiwam.domain.model.Food
import java.util.Locale

/**
 * مكتبة المكوّنات الموحّدة: تبحث في قاعدة الغذاء الكاملة (9,141 عنصراً من nutrition_db.json)
 * بدلاً من قائمة Room المحدودة. تعرض تصنيفات موحّدة بسيطة (بدون أقسام إقليمية)، تدعم البحث
 * العربي والإنجليزي والمرادفات العربية المدمجة في القاعدة، وتدمج الأطعمة المخصّصة للمستخدم.
 * خالص JVM وقابل للاختبار.
 */
object IngredientLibrary {

    data class Category(val key: String, val labelAr: String)

    data class SearchResult(
        val items: List<NutritionFood>,
        /** عدد العناصر المطابقة للاستعلام/التصنيف قبل حدّ العرض. */
        val totalMatches: Int,
        /** إجمالي عناصر المكتبة (قاعدة الغذاء + المخصّص). */
        val totalLibrary: Int
    )

    /** التصنيفات الموحّدة البسيطة — لا أقسام إقليمية. */
    val categories: List<Category> = listOf(
        Category("protein", "بروتين"),
        Category("vegetable", "خضار"),
        Category("fruit", "فواكه"),
        Category("dairy", "ألبان"),
        Category("carb", "نشويات"),
        Category("fat", "دهون"),
        Category("drink", "مشروبات"),
        Category("spice", "بهارات وصلصات"),
        Category("snack", "سناكس"),
        Category("dessert", "حلويات"),
        Category("dish", "أطباق"),
        Category("other", "أخرى")
    )

    private val CATEGORY_KEYS = categories.map { it.key }.toSet()
    private val CATEGORY_LABELS = categories.associate { it.key to it.labelAr }

    /** تصنيف موحّد للعناصر القادمة من مصادر قديمة/مخصّصة. */
    fun normalizeCategory(raw: String): String {
        val c = raw.trim().lowercase(Locale.ROOT)
        return when {
            c in CATEGORY_KEYS -> c
            c in setOf("grain", "cereal", "bread", "pasta", "rice", "baking") -> "carb"
            c in setOf("condiment", "sauce", "herb", "spices", "seasoning") -> "spice"
            c in setOf("main", "breakfast", "meal", "meals") -> "dish"
            c in setOf("legume", "legumes") -> "protein"
            c == "nuts" -> "fat"
            else -> "other"
        }
    }

    fun categoryLabel(category: String): String = CATEGORY_LABELS[category] ?: "أخرى"

    /** تحويل طعام مخصّص من Room إلى عنصر مكتبة/خطة موحّد. */
    fun fromFood(food: Food): NutritionFood {
        val group = normalizeCategory(food.category)
        return NutritionFood(
            id = food.id,
            nameEn = food.nameEn.ifBlank { food.nameAr },
            nameAr = food.nameAr,
            category = group,
            state = "",
            servingG = food.servingGrams.coerceAtLeast(1.0),
            kcal100 = food.calories,
            protein100 = food.protein,
            carb100 = food.carbs,
            fat100 = food.fat,
            fiber100 = food.fiber,
            sodiumMg100 = 0.0,
            source = "custom",
            sourceRef = "",
            aliases = listOf(food.nameAr, food.nameEn).filter { it.isNotBlank() },
            planGroup = group,
            mealTypes = food.mealTypes.map { it.name.lowercase(Locale.ROOT) },
            allergens = food.allergens.map { it.lowercase(Locale.ROOT) },
            healthTags = food.healthTags.toList(),
            priceTier = food.priceTier.coerceIn(1, 3),
            servingName = food.servingName.ifBlank { "حصة" },
            planEligible = group !in setOf("spice", "drink", "dessert", "other"),
            mealRole = when (group) {
                "protein" -> "other_protein"
                "dish" -> "mixed"
                "carb" -> "grains"
                "dairy" -> "other_dairy"
                "fat" -> "nuts"
                "vegetable" -> "vegetable"
                "fruit" -> "fruit"
                "snack" -> "snack"
                else -> "other"
            },
            dishStyle = if (group == "dish") "other" else "",
            sideRole = if (group == "vegetable") "cooked" else ""
        )
    }

    /** العناصر الشائعة المعروضة أولاً عند فتح المكتبة بدون بحث (معرّفات منسّقة موجودة في القاعدة). */
    private val PREFERRED_IDS = listOf(
        "curated_core_rice", "curated_core_bread", "curated_egg_boiled", "curated_core_chicken",
        "curated_beef_steak", "curated_beef_patty", "curated_tuna_canned", "curated_core_milk",
        "curated_labneh", "curated_core_cheese", "curated_core_olive_oil", "curated_core_oil",
        "curated_core_ghee", "curated_core_butter", "curated_tahini", "curated_core_mayonnaise",
        "curated_core_sugar", "curated_core_honey", "curated_core_salt", "curated_core_spices",
        "curated_core_tomato_sauce", "curated_core_tomato_paste", "curated_core_vinegar",
        "curated_core_flour", "curated_baked_beans", "curated_green_peas", "curated_green_beans",
        "curated_zucchini", "curated_cauliflower", "curated_broccoli", "curated_salad_green",
        "curated_bell_pepper", "curated_mushroom", "curated_spinach", "curated_avocado",
        "curated_mango", "curated_egg_fried", "curated_core_cream", "curated_core_sesame_oil",
        "curated_core_french_fries"
    )
    private val PREFERRED_RANK: Map<String, Int> = PREFERRED_IDS.withIndex().associate { (i, id) -> id to i }

    /** عائلات المكوّنات لترتيب العناصر غير المنسّقة عند التصفح بدون بحث. */
    private val FAMILY_KEYWORDS = listOf(
        "أرز", "خبز", "دجاج", "لحم", "سمك", "تونة", "بيض",
        "حليب", "لبن", "زبادي", "جبن", "بطاطس", "طماطم", "خيار", "جزر", "بصل", "ثوم", "خس", "فلفل",
        "باذنجان", "كوسا", "فاصوليا", "عدس", "حمص", "فول", "تفاح", "موز", "برتقال", "تمر", "عنب",
        "بطيخ", "فراولة", "مانجو", "ليمون", "زيت", "سمن", "زبدة", "طحينة", "سكر", "عسل", "دبس",
        "مربى", "ملح", "معكرونة", "شوفان", "كينوا", "برغل", "فريكة", "ذرة", "بازلاء", "ماء", "شاي",
        "قهوة", "عصير"
    ).map { ArabicText.normalize(it) }

    private data class Indexed(
        val food: NutritionFood,
        val display: String,
        val displayNorm: String,
        val arNorm: String,
        val enLower: String,
        val aliasArNorm: String,
        val aliasEnLower: String,
        val category: String,
        val preferredRank: Int,
        val familyRank: Int
    )

    private val lock = Any()
    private var cachedDb: NutritionDb? = null
    private var cachedIndex: List<Indexed> = emptyList()

    /** تسخين الفهرس مرة واحدة (يُستدعى من IO قبل فتح الشاشة). */
    fun warmUp(db: NutritionDb) {
        indexOf(db)
    }

    private fun indexOf(db: NutritionDb): List<Indexed> = synchronized(lock) {
        if (cachedDb === db) return cachedIndex
        val built = db.foods.map { indexFood(it) }
        cachedDb = db
        cachedIndex = built
        built
    }

    private fun indexFood(food: NutritionFood): Indexed {
        val display = food.displayAr.ifBlank { food.nameAr.trim() }
        val displayNorm = ArabicText.normalize(display)
        val arNorm = ArabicText.normalize(food.nameAr)
        val aliasAr = StringBuilder()
        val aliasEn = StringBuilder()
        for (a in food.aliases) {
            val t = a.trim()
            if (t.isEmpty()) continue
            if (ArabicText.containsArabic(t)) {
                if (aliasAr.isNotEmpty()) aliasAr.append('\n')
                aliasAr.append(ArabicText.normalize(t))
            } else {
                if (aliasEn.isNotEmpty()) aliasEn.append('\n')
                aliasEn.append(t.lowercase(Locale.ROOT))
            }
        }
        val category = normalizeCategory(food.category)
        val pref = PREFERRED_RANK[food.id] ?: Int.MAX_VALUE
        val fam = FAMILY_KEYWORDS.indexOfFirst { kw -> kw.isNotEmpty() && (displayNorm == kw || displayNorm.startsWith("$kw ")) }
            .let { if (it >= 0) it else 999 }
        return Indexed(
            food = food, display = display, displayNorm = displayNorm, arNorm = arNorm,
            enLower = food.nameEn.lowercase(Locale.ROOT),
            aliasArNorm = aliasAr.toString(), aliasEnLower = aliasEn.toString(),
            category = category, preferredRank = pref, familyRank = fam
        )
    }

    /**
     * بحث/تصفح المكتبة الموحّدة.
     * @param category مفتاح تصنيف موحّد (protein/vegetable/…) أو null للكل.
     * @param extras عناصر إضافية مخصّصة للمستخدم تُدمج في البحث.
     * @param limit أقصى عدد نتائج معروض.
     */
    fun search(
        db: NutritionDb,
        query: String,
        category: String? = null,
        extras: List<NutritionFood> = emptyList(),
        limit: Int = 200
    ): SearchResult {
        val base = indexOf(db)
        val all = if (extras.isEmpty()) base else base + extras.map { indexFood(it) }
        val q = query.trim()
        val qNorm = ArabicText.normalize(q)
        val qLower = q.lowercase(Locale.ROOT)
        val hasArabic = ArabicText.containsArabic(q)
        val cat = category?.takeIf { it.isNotBlank() && it != "all" && it in CATEGORY_KEYS }
        val pool = if (cat == null) all else all.filter { it.category == cat }

        if (q.isEmpty() && qNorm.isEmpty()) {
            // التصفح الافتراضي: عناصر شائعة/مكوّنات أساسية؛ الأطباق تظهر عند اختيار تصنيف «أطباق» أو البحث.
            val browse = if (cat == null) pool.filter { it.category != "dish" } else pool
            val sorted = browse.sortedWith(DEFAULT_ORDER)
            val items = diversify(sorted, limit)
            return SearchResult(items.map { it.food }, pool.size, all.size)
        }

        val matched = ArrayList<Pair<Indexed, Int>>()
        for (ix in pool) {
            val score = matchScore(ix, qNorm, qLower, hasArabic) ?: continue
            matched.add(ix to score)
        }
        matched.sortWith(
            compareByDescending<Pair<Indexed, Int>> { it.second }
                .thenBy { it.first.preferredRank }
                .thenBy { if (it.first.category == "dish") 1 else 0 }
                .thenBy { -it.first.food.priority }
                .thenBy { it.first.display.length }
                .thenBy { it.first.food.id }
        )
        // إزالة التكرار: عناصر كثيرة من مصادر مختلفة تشترك في نفس الاسم العربي المعروض
        // (مثل عشرات «دجاج» أو «كبدة دجاج» بنفس الاسم) — نُبقي الأفضل ترتيباً فقط.
        val unique = dedupByDisplay(matched.map { it.first })
        val items = unique.take(limit).map { it.food }
        return SearchResult(items, unique.size, all.size)
    }

    private fun aliasExact(blob: String, query: String): Boolean {
        if (blob.isEmpty() || query.isEmpty()) return false
        return blob == query || blob.startsWith("$query\n") || blob.endsWith("\n$query") || "\n$query\n" in blob
    }

    private fun matchScore(ix: Indexed, qNorm: String, qLower: String, hasArabic: Boolean): Int? {
        if (hasArabic) {
            if (qNorm.isEmpty()) return null
            return when {
                ix.arNorm == qNorm || ix.displayNorm == qNorm -> 100
                aliasExact(ix.aliasArNorm, qNorm) -> 95
                ix.arNorm.startsWith(qNorm) || ix.displayNorm.startsWith(qNorm) -> 85
                qNorm in ix.arNorm || qNorm in ix.displayNorm -> 72
                ix.aliasArNorm.isNotEmpty() && qNorm in ix.aliasArNorm -> 62
                qNorm.split(' ').all { t -> t.isNotEmpty() && (t in ix.arNorm || t in ix.displayNorm || t in ix.aliasArNorm) } -> 48
                else -> null
            }
        }
        if (qLower.isEmpty()) return null
        return when {
            ix.enLower == qLower -> 100
            aliasExact(ix.aliasEnLower, qLower) -> 95
            ix.enLower.startsWith(qLower) -> 85
            qLower in ix.enLower -> 72
            ix.aliasEnLower.isNotEmpty() && qLower in ix.aliasEnLower -> 62
            qLower.split(' ').all { t -> t.isNotEmpty() && (t in ix.enLower || t in ix.aliasEnLower) } -> 48
            else -> null
        }
    }

    private val DEFAULT_ORDER: Comparator<Indexed> =
        compareBy<Indexed> { it.preferredRank }
            .thenBy { it.familyRank }
            .thenBy { -it.food.priority }
            .thenBy { it.displayNorm }
            .thenBy { it.food.id }

    private fun dedupByDisplay(list: List<Indexed>): List<Indexed> {
        val seen = HashSet<String>()
        val out = ArrayList<Indexed>(list.size)
        for (ix in list) {
            val key = ix.displayNorm.ifEmpty { ix.food.id }
            if (seen.add(key)) out.add(ix)
        }
        return out
    }

    private fun diversify(sorted: List<Indexed>, limit: Int): List<Indexed> {
        val out = ArrayList<Indexed>(limit)
        val perGroup = HashMap<Int, Int>()
        val seenNames = HashSet<String>()
        for (ix in sorted) {
            val key = ix.displayNorm.ifEmpty { ix.food.id }
            if (key in seenNames) continue
            val isPreferred = ix.preferredRank < Int.MAX_VALUE
            val group = if (isPreferred) ix.preferredRank else 1000 + ix.familyRank
            val cap = if (isPreferred) 1 else 2
            val c = perGroup[group] ?: 0
            if (c >= cap) continue
            perGroup[group] = c + 1
            seenNames.add(key)
            out.add(ix)
            if (out.size >= limit) break
        }
        if (out.size < limit) {
            val seenIds = out.mapTo(HashSet()) { it.food.id }
            for (ix in sorted) {
                if (!seenIds.add(ix.food.id)) continue
                if (!seenNames.add(ix.displayNorm.ifEmpty { ix.food.id })) continue
                out.add(ix)
                if (out.size >= limit) break
            }
        }
        return out
    }
}
