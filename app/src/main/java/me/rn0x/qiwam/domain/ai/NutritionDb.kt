package me.rn0x.qiwam.domain.ai

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import me.rn0x.qiwam.domain.model.Food
import me.rn0x.qiwam.domain.model.MealType
import java.util.Locale

/**
 * Phase 23 — قاعدة الغذاء الموحّدة المدمجة (nutrition_db.json):
 * دمج USDA FDC (SR Legacy + Foundation) + CoFID 2021 + AFCD R3 + WAFCT 2019 + Egyptian + SFCT
 * في ملف واحد؛ لكل عنصر اسم إنجليزي وعربي (حقل الترجمة العربية من نموذج ترجمة محلي وقت البناء)
 * ومرادفات وقيم لكل 100غ. خالص JVM وقابل للاختبار.
 *
 * حقول الخطة والمدرب (v3): planGroup, mealTypes, allergens, healthTags, priceTier, servingName, planEligible
 * مشتقة وقت البناء بقواعد محافظة في tools/nutritiondb/finalize_db.py.
 */
data class NutritionFood(
    @SerializedName("id") val id: String,
    @SerializedName("en") val nameEn: String,
    @SerializedName("ar") val nameAr: String,
    @SerializedName("cat") val category: String = "",
    @SerializedName("state") val state: String = "",
    @SerializedName("serv") val servingG: Double = 100.0,
    @SerializedName("k") val kcal100: Double = 0.0,
    @SerializedName("p") val protein100: Double = 0.0,
    @SerializedName("c") val carb100: Double = 0.0,
    @SerializedName("f") val fat100: Double = 0.0,
    @SerializedName("fb") val fiber100: Double = 0.0,
    @SerializedName("na") val sodiumMg100: Double = 0.0,
    @SerializedName("src") val source: String = "",
    @SerializedName("ref") val sourceRef: String = "",
    @SerializedName("al") val aliases: List<String> = emptyList(),
    @SerializedName("planGroup") val planGroup: String = "",
    @SerializedName("mealTypes") val mealTypes: List<String> = emptyList(),
    @SerializedName("allergens") val allergens: List<String> = emptyList(),
    @SerializedName("healthTags") val healthTags: List<String> = emptyList(),
    @SerializedName("priceTier") val priceTier: Int = 2,
    @SerializedName("servingName") val servingName: String = "حصة",
    @SerializedName("planEligible") val planEligible: Boolean = true,
    @SerializedName("mealRole") val mealRole: String = "",
    @SerializedName("dishStyle") val dishStyle: String = "",
    @SerializedName("sideRole") val sideRole: String = ""
) {
    val displayAr: String get() = FoodDisplayNames.shortAr(nameAr).ifBlank { nameAr.trim() }

    /** دور العنصر في مخطّط الوجبات (فئة موحّدة للخطة) — يرجع للتصنيف الموحّد للعناصر القديمة/المخصصة. */
    val effectivePlanGroup: String get() = planGroup.ifBlank { IngredientLibrary.normalizeCategory(category) }

    val effectiveServingName: String get() = servingName.ifBlank { "حصة" }

    /** دور الطعام داخل الوجبة (بيض/بقول/خبز/أرز/لبن/مكسرات…) لبناء وجبات مترابطة. */
    val effectiveMealRole: String
        get() = mealRole.ifBlank {
            when (effectivePlanGroup) {
                "protein" -> "other_protein"
                "dish" -> "mixed"
                "carb" -> "grains"
                "dairy" -> "other_dairy"
                "fat" -> "nuts"
                "vegetable" -> "vegetable"
                "fruit" -> "fruit"
                "snack" -> "snack"
                else -> "other"
            }
        }

    /** نمط الطبق: soup/salad/rice_dish/pasta_dish/stew/grill_dish/breakfast_dish/sandwich/other. */
    val effectiveDishStyle: String
        get() = if (effectivePlanGroup == "dish") dishStyle.ifBlank { "other" } else ""

    /** للخضار: salad (سلطة/طازج) أو cooked (مطبوخ كطبق جانبي) أو aromatic (للفلفل الحار/الرومي كتوابل وتحضير فقط). */
    val effectiveSideRole: String
        get() = if (effectivePlanGroup == "vegetable") sideRole.ifBlank { "cooked" } else ""

    val mealTypeSet: Set<MealType>
        get() = mealTypes.mapNotNull { n -> MealType.entries.firstOrNull { it.name.equals(n, true) } }.toSet()

    /** حساب حتمي من القاعدة فقط: القيم لكل 100غ × الوزن. */
    fun facts(grams: Double): NutritionFacts {
        val g = grams.coerceAtLeast(0.0) / 100.0
        return NutritionFacts(
            kcal = kcal100 * g, protein = protein100 * g, carb = carb100 * g, fat = fat100 * g
        )
    }

    /** تحويل موحّد للنموذج المستخدم في اليوميات/المكتبة (بما فيه الأطعمة المخصصة القادمة من Room). */
    fun toFood(isCustom: Boolean = false): Food = Food(
        id = id, nameAr = displayAr, nameEn = nameEn, category = effectivePlanGroup,
        mealTypes = mealTypeSet, calories = kcal100, protein = protein100, carbs = carb100, fat = fat100,
        fiber = fiber100, servingName = effectiveServingName, servingGrams = servingG, priceTier = priceTier,
        allergens = allergens.map { it.lowercase(Locale.ROOT) }.toSet(), healthTags = healthTags.toSet(),
        isCustom = isCustom
    )

    /** أولوية العناصر المنسّقة يدوياً/المطابقة المباشرة عند تساوي التطابق. */
    val priority: Float
        get() = when {
            id.startsWith("curated_") -> 1.0f
            source == "curated_common" -> 0.95f
            source == "saudi_fct_2026" -> 0.8f
            source == "kaggle_egyptian" -> 0.65f
            source == "usda_fdc" -> 0.5f
            else -> 0.45f
        }
}

data class NutritionFacts(val kcal: Double, val protein: Double, val carb: Double, val fat: Double)

/** نتيجة مطابقة اسم مكوّن حرّ مع قاعدة الغذاء الموحّدة. */
data class FoodMatch(
    val food: NutritionFood,
    val score: Float,
    val exact: Boolean,
    val method: String,
    val candidates: List<NutritionFood> = emptyList()
)

class NutritionDb(
    val foods: List<NutritionFood>,
    val version: Int = 3,
    val generatedAt: String = "",
    val sources: List<String> = emptyList()
) {
    val byId: Map<String, NutritionFood> = foods.associateBy { it.id }

    /** فهرس تطبيع الاسم → عناصر (للمطابقة المباشرة). */
    val aliasIndex: Map<String, List<NutritionFood>> = buildMap {
        val tmp = HashMap<String, MutableList<NutritionFood>>()
        fun add(key: String, f: NutritionFood) {
            val k = ArabicText.normalize(key)
            if (k.isBlank() || k.length > 80) return
            val list = tmp.getOrPut(k) { ArrayList(2) }
            if (list.none { it.id == f.id }) list.add(f)
        }
        for (f in foods) {
            add(f.nameEn, f)
            add(f.nameAr, f)
            add(f.displayAr, f)
            val headEn = f.nameEn.substringBefore(',').trim()
            if (headEn.length >= 3) add(headEn, f)
            for (a in f.aliases) {
                val al = a.trim()
                if (al.isEmpty() || al.length > 70) continue
                // تجاهل المرادفات الطويلة جداً (وصفات USDA) في الفهرس المباشر.
                if (al.count { it == ' ' } > 6) continue
                add(al, f)
            }
        }
        // ادمج خريطة قابلة للقراءة فقط
        for ((k, v) in tmp) put(k, v.toList())
    }

    /** فهرس معكوس: رمز → معرّفات عناصر (للمطابقة التقريبية). */
    val tokenIndex: Map<String, List<String>> = buildMap {
        val tmp = HashMap<String, MutableSet<String>>()
        fun addText(text: String, id: String) {
            for (t in FoodMatcher.tokens(text)) {
                if (t.length < 2) continue
                tmp.getOrPut(t) { HashSet(2) }.add(id)
            }
        }
        for (f in foods) {
            addText(f.nameEn, f.id)
            addText(f.nameAr, f.id)
            val head = f.nameEn.substringBefore(',').trim()
            if (head.isNotBlank()) addText(head, f.id)
            f.aliases.take(12).forEach { addText(it, f.id) }
        }
        for ((t, ids) in tmp) put(t, ids.toList())
    }

    fun food(id: String): NutritionFood? = byId[id]

    fun exact(query: String): List<NutritionFood> {
        val n = ArabicText.normalize(query)
        if (n.isBlank()) return emptyList()
        val direct = aliasIndex[n]
        if (!direct.isNullOrEmpty()) return direct
        // صيغة الجمع/المفرد الإنجليزية
        for (alt in FoodMatcher.englishSingularPlural(n)) {
            val hit = aliasIndex[alt]
            if (!hit.isNullOrEmpty()) return hit
        }
        return emptyList()
    }

    /** بحث سريع لعرض المرشحين للمستخدم (أسماء عربية/إنجليزية). */
    fun search(query: String, limit: Int = 8): List<NutritionFood> {
        val q = ArabicText.normalize(query)
        if (q.isBlank()) return emptyList()
        val out = LinkedHashMap<String, NutritionFood>()
        exact(query).forEach { out[it.id] = it }
        if (out.size >= limit) return out.values.take(limit)
        val qt = FoodMatcher.tokens(query)
        val ids = HashSet<String>()
        for (t in qt) tokenIndex[t]?.let { ids.addAll(it) }
        for (id in ids) {
            val f = byId[id] ?: continue
            out.putIfAbsent(f.id, f)
            if (out.size >= limit * 3) break
        }
        return out.values.take(limit)
    }

    companion object {
        private val gson = Gson()
        private data class DbFile(
            val version: Int = 3, val generatedAt: String = "", val sources: List<String> = emptyList(),
            val foods: List<NutritionFood> = emptyList()
        )

        fun fromJson(json: String): NutritionDb {
            val db = gson.fromJson(json, DbFile::class.java) ?: DbFile()
            return NutritionDb(db.foods, db.version, db.generatedAt, db.sources)
        }

        fun empty(): NutritionDb = NutritionDb(emptyList(), 3, "", emptyList())
    }
}
