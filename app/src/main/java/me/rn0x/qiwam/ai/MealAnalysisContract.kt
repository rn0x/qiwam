package me.rn0x.qiwam.ai

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import me.rn0x.qiwam.domain.ai.EstimatedIngredient
import me.rn0x.qiwam.domain.ai.MealEstimate

enum class VisionStatus { RECOGNIZED, UNCERTAIN, NOT_FOOD }

data class VisionCandidate(val dishKey: String, val dishNameAr: String, val probability: Float)

data class VisionResult(
    val status: VisionStatus,
    val dishKey: String? = null,
    val dishNameAr: String = "",
    val confidence: Float = 0f,
    val topCandidates: List<VisionCandidate> = emptyList(),
    val source: String = "",
    val usedOnnx: Boolean = false,
    val usedNnapi: Boolean = false,
    val inferenceMs: Long = 0,
    val note: String = "",
    val modelId: String? = null,
    val rejectionReasonAr: String? = null
)

data class FoodAnalysis(
    val vision: VisionResult,
    val estimate: MealEstimate? = null,
    val report: MealAnalysisReport? = null
)

/** عقد الإخراج النهائي L6 — بنية واحدة لنظام الطبقات الجديد. */
data class AnalysisItem(
    val nameEn: String,
    val nameAr: String,
    val ontologyId: String,
    val cookingMethod: String,
    val grams: Double,
    val gramsSource: String,
    val kcal: Double,
    val proteinG: Double,
    val carbG: Double,
    val fatG: Double,
    val confidence: Double,
    val status: String = "verified",
    val source: String = "db_grounded",
    /** نسبة مساحة المكوّن من إجمالي مناطق FoodSeg103 إن وُجدت (0..1). */
    val segmentShare: Double? = null,
    /** اسم صنف FoodSeg103 المطابق إن وُجد. */
    val segmentClass: String? = null
)

data class HiddenAdjustment(
    val name: String, val grams: Double, val kcal: Double, val isEstimated: Boolean = true,
    val proteinG: Double = 0.0, val carbG: Double = 0.0, val fatG: Double = 0.0
)

data class Totals(val grams: Double, val kcal: Double, val proteinG: Double, val carbG: Double, val fatG: Double)

data class Range90(val kcalLow: Double, val kcalHigh: Double)

data class AnalysisMeta(
    /** مفتاح النموذج (gemma4) — يُحفظ للتوافق مع JSON/السجلات. */
    val tier: String,
    val vlm: String,
    val latencyMs: Long,
    val dbSources: List<String>,
    val jsonValid: Boolean = true,
    val vlmAttempts: Int = 1,
    val crops: Int = 0,
    val correctedFromMemory: Boolean = false,
    /** وصف طبقة التقسيم (لا تُستخدم في حساب السعرات). */
    val segmentation: String = "",
    val segClasses: List<String> = emptyList(),
    val segMs: Long = 0L,
    /** اسم الطبق من Gemma — سياق مساعد فقط ولا يدخل في حساب السعرات. */
    val dishHint: String = "",
    val layers: Map<String, Long> = emptyMap()
)

data class MealAnalysisReport(
    val dishName: String,
    val dishNameEn: String,
    val items: List<AnalysisItem>,
    val hiddenAdjustments: List<HiddenAdjustment>,
    val totals: Totals,
    val range90: Range90,
    val uncertaintyReasons: List<String>,
    val action: String,
    val question: String?,
    val meta: AnalysisMeta,
    val resolvedCandidates: Map<String, List<String>> = emptyMap()
) {
    /** JSON النهائي المطابق للعقد (بدون حقول داخلية إضافية). */
    fun toJson(): String {
        val root = JsonObject()
        root.addProperty("dish_name", dishName)
        root.addProperty("dish_name_en", dishNameEn)
        val arr = JsonArray()
        for (i in items) {
            val o = JsonObject()
            o.addProperty("name_en", i.nameEn)
            o.addProperty("name_ar", i.nameAr)
            o.addProperty("ontology_id", i.ontologyId)
            o.addProperty("cooking_method", i.cookingMethod)
            o.addProperty("grams", round1(i.grams))
            o.addProperty("grams_source", i.gramsSource)
            o.addProperty("kcal", round1(i.kcal))
            o.addProperty("protein_g", round1(i.proteinG))
            o.addProperty("carb_g", round1(i.carbG))
            o.addProperty("fat_g", round1(i.fatG))
            o.addProperty("confidence", (Math.round(i.confidence * 100.0) / 100.0))
            o.addProperty("status", i.status)
            o.addProperty("source", i.source)
            if (i.segmentShare != null) o.addProperty("segment_share", Math.round(i.segmentShare * 1000.0) / 1000.0)
            if (i.segmentClass != null) o.addProperty("segment_class", i.segmentClass)
            arr.add(o)
        }
        root.add("items", arr)
        val adj = JsonArray()
        for (a in hiddenAdjustments) {
            val o = JsonObject()
            o.addProperty("name", a.name)
            o.addProperty("grams", round1(a.grams))
            o.addProperty("kcal", round1(a.kcal))
            o.addProperty("protein_g", round1(a.proteinG))
            o.addProperty("carb_g", round1(a.carbG))
            o.addProperty("fat_g", round1(a.fatG))
            o.addProperty("is_estimated", a.isEstimated)
            adj.add(o)
        }
        root.add("hidden_adjustments", adj)
        val t = JsonObject()
        t.addProperty("grams", round1(totals.grams))
        t.addProperty("kcal", round1(totals.kcal))
        t.addProperty("protein_g", round1(totals.proteinG))
        t.addProperty("carb_g", round1(totals.carbG))
        t.addProperty("fat_g", round1(totals.fatG))
        root.add("totals", t)
        val r = JsonObject()
        val range = JsonArray()
        range.add(round1(range90.kcalLow)); range.add(round1(range90.kcalHigh))
        r.add("kcal", range)
        root.add("range_90", r)
        val reasons = JsonArray()
        uncertaintyReasons.forEach { reasons.add(it) }
        root.add("uncertainty_reasons", reasons)
        root.addProperty("action", action)
        if (question != null) root.addProperty("question", question) else root.add("question", com.google.gson.JsonNull.INSTANCE)
        val m = JsonObject()
        m.addProperty("tier", meta.tier)
        m.addProperty("vlm", meta.vlm)
        m.addProperty("latency_ms", meta.latencyMs)
        val src = JsonArray()
        meta.dbSources.forEach { src.add(it) }
        m.add("db_sources", src)
        m.addProperty("json_valid", meta.jsonValid)
        m.addProperty("vlm_attempts", meta.vlmAttempts)
        m.addProperty("crops", meta.crops)
        m.addProperty("memory_correction", meta.correctedFromMemory)
        if (meta.segmentation.isNotBlank()) m.addProperty("segmentation", meta.segmentation)
        if (meta.segClasses.isNotEmpty()) {
            val sc = JsonArray(); meta.segClasses.forEach { sc.add(it) }; m.add("segment_classes", sc)
        }
        if (meta.segMs > 0L) m.addProperty("segmentation_ms", meta.segMs)
        if (meta.dishHint.isNotBlank()) m.addProperty("dish_hint", meta.dishHint)
        if (meta.layers.isNotEmpty()) {
            val lo = JsonObject(); meta.layers.forEach { (k, v) -> lo.addProperty(k, v) }; m.add("layers_ms", lo)
        }
        root.add("meta", m)
        return GSON.toJson(root)
    }

    companion object {
        private val GSON: Gson = GsonBuilder().disableHtmlEscaping().serializeNulls().create()
        const val ACTION_ACCEPT = "accept"
        const val ACTION_ASK_USER_CHOICE = "ask_user_choice"
        const val ACTION_RETRY_IMAGE = "retry_image"

        const val REASON_IMAGE_QUALITY = "image_quality"
        const val REASON_IDENTITY_AMBIGUOUS = "identity_ambiguous"
        const val REASON_PORTION_UNKNOWN = "portion_unknown"
        const val REASON_PREPARATION_UNKNOWN = "preparation_unknown"
        const val REASON_HIDDEN_INGREDIENTS = "hidden_ingredients"
        const val REASON_DATABASE_MATCH_LOW = "database_match_low"
        const val REASON_MACRO_INCONSISTENCY = "macro_inconsistency"

        fun round1(v: Double): Double = Math.round(v * 10.0) / 10.0
    }
}

/** حسابات نقية قابلة للاختبار لدمج الإجماليات والتحقق من الاتساق. */
object MealReportMath {

    fun round1(v: Double): Double = Math.round(v * 10.0) / 10.0

    /** تحقق الماكروز لعنصر: |4P+4C+9F − kcal|/kcal ≤ 0.18 */
    fun macroRatio(kcal: Double, protein: Double, carb: Double, fat: Double): Double {
        if (kcal <= 1.0) return 0.0
        return kotlin.math.abs(4.0 * protein + 4.0 * carb + 9.0 * fat - kcal) / kcal
    }

    fun sums(items: List<AnalysisItem>, hidden: List<HiddenAdjustment>): Totals {
        val itemKcal = items.sumOf { it.kcal }
        val hiddenKcal = hidden.sumOf { it.kcal }
        return Totals(
            grams = round1(items.sumOf { it.grams } + hidden.sumOf { it.grams }),
            kcal = round1(itemKcal + hiddenKcal),
            proteinG = round1(items.sumOf { it.proteinG } + hidden.sumOf { it.proteinG }),
            carbG = round1(items.sumOf { it.carbG } + hidden.sumOf { it.carbG }),
            fatG = round1(items.sumOf { it.fatG } + hidden.sumOf { it.fatG })
        )
    }

    fun range(kcal: Double, action: String, hasHidden: Boolean, ambiguous: Boolean): Range90 {
        if (kcal <= 0.0) return Range90(0.0, 0.0)
        var pct = 0.12
        if (hasHidden) pct += 0.05
        if (ambiguous) pct += 0.05
        if (action == MealAnalysisReport.ACTION_ASK_USER_CHOICE) pct = maxOf(pct, 0.25)
        val radius = (kcal * pct).coerceAtLeast(25.0)
        return Range90(Math.max(0.0, kcal - radius), kcal + radius)
    }

    fun estimateFromReport(report: MealAnalysisReport, source: String): MealEstimate {
        val ingredients = ArrayList<EstimatedIngredient>()
        for (i in report.items) {
            ingredients.add(
                EstimatedIngredient(
                    foodId = null, nameAr = i.nameAr, grams = i.grams, calories = i.kcal,
                    protein = i.proteinG, carbs = i.carbG, fat = i.fatG, ontologyId = i.ontologyId
                )
            )
        }
        for (h in report.hiddenAdjustments) {
            ingredients.add(
                EstimatedIngredient(
                    foodId = null, nameAr = h.name, grams = h.grams, calories = h.kcal,
                    protein = h.proteinG, carbs = h.carbG, fat = h.fatG,
                    ontologyId = "hidden_${h.name.hashCode()}", isEstimated = true
                )
            )
        }
        val conf = if (report.items.isEmpty()) 0f else report.items.map { it.confidence }.average().toFloat().coerceIn(0.45f, 0.97f)
        return MealEstimate(
            dishKey = "vlm_grounded",
            dishNameAr = report.dishName,
            confidence = conf,
            ingredients = ingredients,
            source = source,
            note = ""
        )
    }
}
