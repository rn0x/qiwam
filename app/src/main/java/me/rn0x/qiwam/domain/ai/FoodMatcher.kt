package me.rn0x.qiwam.domain.ai

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Phase 23 — مطابقة أسماء المكوّنات (من Gemma أو من تصنيف التقسيم أو من المستخدم) مع قاعدة الغذاء الموحّدة.
 * لا يستخدم أي نموذج embedding أو إنترنت: قاموس مرادفات مطبّع + فهرس رموز معكوس + ترتيب أولوية
 * (العناصر المنسّقة أولاً ثم USDA/المصادر). خالص JVM وقابل للاختبار.
 */
object FoodMatcher {

    /** كلمات لا تحمل هوية المكوّن (وحدات/أشكال/طرق تجهيز تُعالج كإشارة تحسين لا كشرط مطابقة). */
    private val METHOD_WORDS = setOf(
        "raw", "cooked", "boiled", "steamed", "grilled", "fried", "roasted", "baked", "toasted", "unknown",
        "مشوي", "مقلي", "مسلوق", "مطبوخ", "خام", "مخبوز", "محمر", "محمص", "مطهو", "مبخر", "غير", "معروف"
    )
    private val STOP = METHOD_WORDS + setOf(
        "a", "an", "the", "of", "and", "or", "with", "without", "in", "on", "for", "to", "from",
        "piece", "pieces", "slice", "slices", "whole", "chopped", "diced", "cut", "shredded", "serving",
        "fresh", "large", "medium", "small", "plain", "regular", "mixed", "assorted",
        "قطعه", "قطع", "شريحه", "شرائح", "طازج", "كبير", "صغير", "وسط"
    )

    /** تطبيع رمز واحد: وحدات الجمع الإنجليزية → المفرد، وتجاهل رموز قصيرة. */
    fun canonToken(raw: String): String {
        val t = raw.lowercase(Locale.ROOT)
        if (t.length < 2) return ""
        if (t.any { it in '\u0600'..'\u06FF' }) return t
        if (t.length > 3 && t.all { it in 'a'..'z' }) {
            return when {
                t.endsWith("ies") && t.length > 4 -> t.dropLast(3) + "y"
                t.endsWith("oes") && t.length > 4 -> t.dropLast(2)          // tomatoes -> tomato
                t.endsWith("ches") || t.endsWith("shes") || t.endsWith("xes") || t.endsWith("zes") -> t.dropLast(2)
                t.endsWith("ss") || t.endsWith("us") || t.endsWith("is") -> t
                t.endsWith("s") -> t.dropLast(1)                            // eggs -> egg, fries -> fry? (fries handled -> fry)
                else -> t
            }
        }
        return t
    }

    fun tokens(text: String): List<String> =
        ArabicText.normalize(text).split(' ').map { canonToken(it) }.filter { it.length >= 2 && it !in STOP }.distinct()

    fun englishSingularPlural(norm: String): List<String> {
        if (norm.isEmpty() || !norm.all { it in 'a'..'z' || it == ' ' }) return emptyList()
        val words = norm.split(' ').toMutableList()
        val last = words.last()
        val alts = ArrayList<String>(4)
        if (last.length > 3) {
            when {
                last.endsWith("ies") -> alts.add(last.dropLast(3) + "y")
                last.endsWith("oes") -> alts.add(last.dropLast(2))
                last.endsWith("es") -> { alts.add(last.dropLast(1)); alts.add(last.dropLast(2)) }
                last.endsWith("ss") || last.endsWith("us") || last.endsWith("is") -> {}
                last.endsWith("s") -> alts.add(last.dropLast(1))
            }
            if (!last.endsWith("s") && !last.endsWith("ss") && !last.endsWith("us") && !last.endsWith("is")) alts.add(last + "s")
        }
        return alts.map { (words.dropLast(1) + it).joinToString(" ") }
    }

    private fun methodMatches(food: NutritionFood, methodRaw: String): Boolean {
        val m = canonToken(methodRaw.trim().lowercase(Locale.ROOT))
        if (m.isBlank() || m == "unknown") return false
        val hay = (food.nameEn + " " + food.nameAr + " " + food.state + " " + food.aliases.joinToString(" ")).lowercase(Locale.ROOT)
        val syn = when (m) {
            "grilled" -> listOf("grill", "مشوي", "مشويه")
            "fried" -> listOf("fried", "مقلي", "مقليه", "محمر")
            "boiled" -> listOf("boil", "مسلوق", "مسلوقه", "سلق")
            "steamed" -> listOf("steam", "مبخر", "بخار")
            "baked" -> listOf("baked", "bake", "مخبوز", "مخبوزه")
            "roasted" -> listOf("roast", "محمص", "محمر", "مشوي")
            "toasted" -> listOf("toast", "محمص", "توست")
            "raw" -> listOf("raw", "نيء", "خام")
            "cooked" -> listOf("cooked", "مطبوخ", "طبخ")
            else -> listOf(m)
        }
        return syn.any { hay.contains(it) }
    }

    private fun rankExact(cands: List<NutritionFood>, method: String): NutritionFood? {
        if (cands.isEmpty()) return null
        return cands.maxWithOrNull(
            compareBy<NutritionFood> { it.priority }
                .thenBy { if (methodMatches(it, method)) 1 else 0 }
                .thenBy { -(it.nameEn.count { ch -> ch == ',' }) } // names with fewer descriptors first
                .thenBy { -it.nameEn.length }
        )
    }

    /**
     * مطابقة اسم حرّ. تُجرَّب أولاً المطابقة المباشرة (en/ar)، ثم إزالة كلمات طريقة التجهيز، ثم تشابه الرموز.
     * @return null إذا لم يوجد مرشح معقول (تغطية أقل من 50%).
     */
    fun match(db: NutritionDb, nameEn: String, nameAr: String = "", method: String = ""): FoodMatch? {
        val queries = listOf(nameEn.trim(), nameAr.trim()).filter { it.isNotBlank() }
        if (queries.isEmpty()) return null
        // 1) مباشر
        for (q in queries) {
            val exact = db.exact(q)
            if (exact.isNotEmpty()) {
                val best = rankExact(exact, method) ?: continue
                val cands = exact.sortedWith(compareByDescending<NutritionFood> { it.priority }.thenBy { it.nameEn.length }).take(4)
                return FoodMatch(best, 1.0f, true, "alias_exact", cands)
            }
        }
        // 2) إزالة طريقة التجهيز / كلمات عامة من المكوّن ثم مطابقة مباشرة
        val cleaned = queries.joinToString(" ") { q ->
            ArabicText.normalize(q).split(' ').filter { it.isNotBlank() && canonToken(it) !in STOP }.joinToString(" ")
        }
        if (cleaned.isNotBlank()) {
            val exact2 = db.exact(cleaned)
            if (exact2.isNotEmpty()) {
                val best = rankExact(exact2, method) ?: exact2.first()
                return FoodMatch(best, 0.97f, true, "alias_cleaned", exact2.take(4))
            }
        }
        // 3) تشابه رموز عبر الفهرس المعكوس
        val qTokens = queries.flatMap { tokens(it) }.distinct()
        if (qTokens.isEmpty()) return null
        val scores = HashMap<String, Int>()
        for (t in qTokens) {
            db.tokenIndex[t]?.forEach { id -> scores[id] = (scores[id] ?: 0) + 1 }
        }
        if (scores.isEmpty()) return null
        val scored = ArrayList<Triple<NutritionFood, Float, Boolean>>(scores.size)
        for ((id, matched) in scores) {
            val f = db.byId[id] ?: continue
            val coverage = matched.toFloat() / qTokens.size
            if (coverage < 0.49f) continue
            val candTokens = (tokens(f.nameEn) + tokens(f.nameAr) + f.aliases.take(8).flatMap { tokens(it) }).toSet()
            val matchedCand = qTokens.count { it in candTokens }
            val precision = if (candTokens.isEmpty()) 0f else matchedCand.toFloat() / candTokens.size.coerceAtLeast(qTokens.size)
            val methodHit = methodMatches(f, method)
            val score = (0.66f * coverage + 0.16f * min(1f, precision) + 0.10f * f.priority + (if (methodHit) 0.06f else 0f))
                .coerceIn(0f, 0.99f)
            scored.add(Triple(f, score, methodHit))
        }
        if (scored.isEmpty()) return null
        scored.sortWith(
            compareByDescending<Triple<NutritionFood, Float, Boolean>> { it.second }
                .thenByDescending { it.first.priority }
                .thenBy { it.first.nameEn.length }
        )
        val (best, score, _) = scored.first()
        if (score < 0.50f) return null
        return FoodMatch(best, score, false, "token_match", scored.take(4).map { it.first })
    }

    /** أفضل مرشح من قائمة تصنيف التقسيم (استعلام مختصر مثل "rice" أو "tomato"). */
    fun matchSegQuery(db: NutritionDb, query: String): FoodMatch? = match(db, query, "", "")
}
