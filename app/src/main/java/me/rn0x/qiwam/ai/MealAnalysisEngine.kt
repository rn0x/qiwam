package me.rn0x.qiwam.ai

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import me.rn0x.qiwam.domain.ai.ArabicText
import me.rn0x.qiwam.domain.ai.EstimatedIngredient
import me.rn0x.qiwam.domain.ai.FoodDisplayNames
import me.rn0x.qiwam.domain.ai.FoodMatch
import me.rn0x.qiwam.domain.ai.FoodMatcher
import me.rn0x.qiwam.domain.ai.IngredientPolicy
import me.rn0x.qiwam.domain.ai.MealEstimate
import me.rn0x.qiwam.domain.ai.NutritionDb
import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.ai.QuantityEstimator
import me.rn0x.qiwam.domain.ai.SegClasses
import kotlin.math.roundToInt

/**
 * ذاكرة التصحيحات المحلية (L6 — بلا تدريب): عند حفظ المستخدم لوجبة معدّلة نخزّن أوزان المكوّنات
 * حسب عنوان الوجبة المطبَّع؛ وفي التحليل التالي لنفس العنوان نطبّق التصحيح تلقائياً كمصدر user_correction.
 */
class CorrectionStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("qiwam_corrections", Context.MODE_PRIVATE)

    data class Entry(val ontologyId: String, val nameAr: String, val grams: Double)
    data class DishCorrection(val dishNorm: String, val dishName: String, val entries: List<Entry>, val count: Int)

    private val gson = Gson()

    fun all(): Map<String, DishCorrection> {
        val raw = prefs.getString("corrections", "{}") ?: "{}"
        return runCatching {
            val type = object : TypeToken<Map<String, DishCorrection>>() {}.type
            // تجاهل أي تصحيحات قديمة/تالفة لا تحتوي الحقول المتوقعة (مثل بيانات كُتبت قبل إصلاح R8)
            val root = com.google.gson.JsonParser.parseString(raw).asJsonObject
            val clean = root.entrySet()
                .filter { (_, v) ->
                    v.isJsonObject && v.asJsonObject.get("dishNorm")?.isJsonPrimitive == true &&
                        v.asJsonObject.get("entries")?.isJsonArray == true &&
                        v.asJsonObject.get("count")?.isJsonPrimitive == true
                }
                .associate { (k, v) -> k to v }
            gson.fromJson<Map<String, DishCorrection>>(gson.toJson(clean), type) ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    fun find(dishName: String): DishCorrection? {
        val key = ArabicText.normalize(dishName)
        if (key.isEmpty()) return null
        return all()[key]
    }

    fun save(dishName: String, entries: List<Entry>) {
        val key = ArabicText.normalize(dishName)
        if (key.isEmpty() || entries.isEmpty()) return
        val map = all().toMutableMap()
        val prev = map[key]
        map[key] = DishCorrection(key, dishName, entries, (prev?.count ?: 0) + 1)
        runCatching { prefs.edit().putString("corrections", gson.toJson(map)).apply() }
    }

    fun clear() {
        runCatching { prefs.edit().remove("corrections").apply() }
    }
}

/**
 * المحرك الرئيسي — نظام طبقات 23 (محلي بالكامل بعد اكتمال تنزيل Gemma 4 E2B):
 *   L0 فحص الجودة وحقيقية الصورة (رفض الرسومات) ←
 *   L1 Gemma 4 E2B: فهم الصورة → JSON {f,d,v,h} (مكوّنات مرئية + مكوّنات محتملة غير مرئية + اسم الطبق كسياق مساعد) ←
 *   L2 FoodSeg103 DeepLabV3+ (int8 ONNX): فصل مناطق المكوّنات ونسب مساحاتها ←
 *   L3 المطابقة مع قاعدة الغذاء الموحّدة (قاموس/رموز/أولوية) ←
 *   L4 تقدير الكمية (وحدات/عدد + دمج مساحات الأقنعة + كميات صغيرة للمكوّنات المحتملة غير المرئية) ←
 *   L5 حساب السعرات والماكروز لكل مكوّن ثم الإجمالي من قاعدة البيانات فقط ←
 *   L6 تقرير JSON + نطاق 90% + أسباب عدم اليقين + عنوان وصفي اختياري + تصحيحات المستخدم.
 * قاعدة ذهبية: لا سعرات ولا غرامات من النموذج؛ كل رقم غذائي من NutritionDb فقط.
 */
class MealAnalysisEngine(
    context: Context,
    private val db: NutritionDb,
    private val downloads: ModelDownloadManager
) {
    private val appContext = context.applicationContext
    private val vlm = SmartVlmAnalyzer(appContext)
    private val segAnalyzer = FoodSegAnalyzer(appContext)
    private val corrections = CorrectionStore(appContext)
    val qualityChecker = ImageQualityChecker

    private data class SegMapped(val region: SegRegion, val match: FoodMatch?)
    private data class GroundedRow(
        val raw: VlmVisible?, val match: FoodMatch, val seg: SegMapped? = null, val fromSegOnly: Boolean = false
    )

    suspend fun analyze(bitmap: Bitmap, options: AnalyzeOptions = AnalyzeOptions(), onStage: (String) -> Unit = {}): FoodAnalysis {
        val t0 = SystemClock.elapsedRealtime()
        val ready = downloads.readyForAnalysis() ?: return missingModelsResult()
        val spec = ready.spec
        onStage("فحص جودة الصورة…")

        // ===== L0: فحص الجودة =====
        val q = qualityChecker.check(bitmap)
        if (!q.ok) {
            val ms = SystemClock.elapsedRealtime() - t0
            val report = MealAnalysisReport(
                dishName = "", dishNameEn = "", items = emptyList(), hiddenAdjustments = emptyList(),
                totals = Totals(0.0, 0.0, 0.0, 0.0, 0.0), range90 = Range90(0.0, 0.0),
                uncertaintyReasons = listOf(MealAnalysisReport.REASON_IMAGE_QUALITY),
                action = MealAnalysisReport.ACTION_RETRY_IMAGE, question = q.hintAr,
                meta = AnalysisMeta(spec.model.key, spec.modelId, ms, emptyList(), jsonValid = true, layers = mapOf("total_ms" to ms))
            )
            return FoodAnalysis(
                vision = VisionResult(
                    status = VisionStatus.UNCERTAIN, dishNameAr = "", confidence = 0f,
                    source = "فحص جودة الصورة", inferenceMs = ms, modelId = spec.modelId, note = q.hintAr
                ),
                estimate = null, report = report
            )
        }

        // ===== L0-ب: رفض الرسومات التوضيحية/الصور غير الحقيقية قبل أي استدعاء للنموذج =====
        val authenticity = ImageAuthenticityChecker.check(bitmap)
        if (authenticity.looksIllustration) {
            val ms = SystemClock.elapsedRealtime() - t0
            val hint = authenticity.hintAr
            val report = MealAnalysisReport(
                dishName = "", dishNameEn = "", items = emptyList(), hiddenAdjustments = emptyList(),
                totals = Totals(0.0, 0.0, 0.0, 0.0, 0.0), range90 = Range90(0.0, 0.0),
                uncertaintyReasons = listOf(MealAnalysisReport.REASON_IMAGE_QUALITY),
                action = MealAnalysisReport.ACTION_RETRY_IMAGE, question = hint,
                meta = AnalysisMeta(spec.model.key, spec.modelId, ms, emptyList(), jsonValid = true, layers = mapOf("total_ms" to ms))
            )
            return FoodAnalysis(
                vision = VisionResult(
                    status = VisionStatus.NOT_FOOD, dishNameAr = "", confidence = 0f, source = "فحص حقيقية الصورة",
                    inferenceMs = ms, modelId = spec.modelId, note = hint, rejectionReasonAr = hint
                ),
                estimate = null, report = report
            )
        }

        // ===== L1: Gemma 4 E2B — فهم الصورة وإخراج JSON =====
        onStage("فهم الصورة والتعرّف على المكوّنات (Gemma 4 E2B)…")
        val raw0 = vlm.analyze(bitmap, options, spec, ready.modelFile, ready.mmprojFile)
        if (raw0 == null) {
            val ms = SystemClock.elapsedRealtime() - t0
            val report = MealAnalysisReport(
                dishName = "", dishNameEn = "", items = emptyList(), hiddenAdjustments = emptyList(),
                totals = Totals(0.0, 0.0, 0.0, 0.0, 0.0), range90 = Range90(0.0, 0.0),
                uncertaintyReasons = listOf(MealAnalysisReport.REASON_IMAGE_QUALITY),
                action = MealAnalysisReport.ACTION_RETRY_IMAGE,
                question = "تعذّر تشغيل نموذج Gemma 4 E2B المحلي لهذه الصورة. أعد المحاولة أو استخدم الإدخال اليدوي.",
                meta = AnalysisMeta(spec.model.key, spec.modelId, ms, emptyList(), jsonValid = false, layers = mapOf("total_ms" to ms))
            )
            return FoodAnalysis(
                vision = VisionResult(
                    status = VisionStatus.UNCERTAIN, confidence = 0f, source = spec.sourceAr,
                    inferenceMs = ms, modelId = spec.modelId, note = "تعذّر تشغيل النموذج المحلي — جرّب صورة أصغر أو أعد المحاولة."
                ),
                estimate = null, report = report
            )
        }
        if (!raw0.isFood) {
            val ms = SystemClock.elapsedRealtime() - t0
            return FoodAnalysis(
                vision = VisionResult(
                    status = VisionStatus.NOT_FOOD, confidence = 0f, source = spec.sourceAr,
                    usedOnnx = true, inferenceMs = ms, modelId = spec.modelId,
                    note = "تحقق النموذج المحلي أن الصورة ليست طعاماً — لم نخترع وجبة.",
                    rejectionReasonAr = "لا يظهر في الصورة طعام واضح. صوّر الطبق من الأعلى وبإضاءة جيدة."
                ),
                estimate = null,
                report = MealAnalysisReport(
                    dishName = "", dishNameEn = "", items = emptyList(), hiddenAdjustments = emptyList(),
                    totals = Totals(0.0, 0.0, 0.0, 0.0, 0.0), range90 = Range90(0.0, 0.0),
                    uncertaintyReasons = emptyList(), action = MealAnalysisReport.ACTION_RETRY_IMAGE, question = null,
                    meta = AnalysisMeta(spec.model.key, spec.modelId, ms, emptyList(), raw0.jsonValid, raw0.attempts,
                        layers = mapOf("gemma_ms" to raw0.rawMs, "total_ms" to ms))
                )
            )
        }
        val raw = raw0

        // المكوّنات الظاهرة فقط: استبعاد أدوات المائدة والحشو؛ والإضافات الخالصة التي قد يضعها النموذج في v تُنقل إلى h
        val additiveLeak = raw.visible.filter { IngredientPolicy.isPureAdditive(it.nameEn, "") }
        val visibleItems = raw.visible.filterNot {
            IngredientPolicy.isGenericPlaceholder(it.nameEn, "") || IngredientPolicy.isPureAdditive(it.nameEn, "")
        }
        val hiddenFromVisible = additiveLeak.mapNotNull { v ->
            val canon = IngredientPolicy.canonicalHidden(v.nameEn) ?: return@mapNotNull null
            VlmHidden(canon, v.confidence)
        }
        if (visibleItems.isEmpty()) return noComponentsResult(raw, spec, options, t0)

        // ===== L2: تقسيم مناطق المكوّنات (FoodSeg103) =====
        onStage("تحديد مناطق المكوّنات (FoodSeg103)…")
        val tSeg = SystemClock.elapsedRealtime()
        val segResult = runCatching { segAnalyzer.analyze(bitmap, ready.segmentationFile) }.getOrNull()
        val segMs = SystemClock.elapsedRealtime() - tSeg
        val segClasses: SegClasses = if (segResult != null) segAnalyzer.segClasses() else SegClasses.empty()
        val segMapped: List<SegMapped> = segResult?.regions.orEmpty().mapNotNull { r ->
            if (r.query.isBlank()) return@mapNotNull null
            val m = FoodMatcher.matchSegQuery(db, r.query)
            SegMapped(r, m)
        }

        // ===== L3: المطابقة الغذائية (قاموس + رموز) مع إنقاذ من أصناف التقسيم =====
        onStage("مطابقة المكوّنات مع قاعدة الغذاء الموحّدة…")
        val grounded = ArrayList<GroundedRow>()
        val unresolved = ArrayList<VlmVisible>()
        val reasons = LinkedHashSet<String>()
        for (v in visibleItems) {
            var m = FoodMatcher.match(db, v.nameEn, "", v.method)
            var segHit: SegMapped? = null
            if (m == null) {
                // إنقاذ: إن رأى التقسيم صنفاً يشارك كلمات المكوّن، استخدم مطابقته
                val vTokens = FoodMatcher.tokens(v.nameEn).toSet()
                val rescue = segMapped
                    .filter { it.match != null && FoodMatcher.tokens(it.region.labelEn + " " + it.region.query).any { t -> t in vTokens } }
                    .maxByOrNull { it.region.share }
                if (rescue?.match != null) {
                    m = rescue.match.copy(score = minOf(0.70f, rescue.match.score.coerceAtLeast(0.56f)), method = "segmentation_rescue")
                    segHit = rescue
                }
            }
            if (m != null) grounded.add(GroundedRow(v, m, segHit)) else unresolved.add(v)
        }

        // ربط كل مكوّن مؤرَّض بمنطقة التقسيم إن وُجدت (تطابق الرموز أو نفس الطعام)
        val usedRegions = HashSet<Int>()
        val rowSeg = arrayOfNulls<SegMapped>(grounded.size)
        for ((i, row) in grounded.withIndex()) {
            if (row.seg != null) { rowSeg[i] = row.seg; usedRegions.add(row.seg.region.classId); continue }
            val vTokens = FoodMatcher.tokens((row.raw?.nameEn ?: "") + " " + row.match.food.nameEn).toSet()
            val hit = segMapped
                .filter { it.region.classId !in usedRegions && it.match != null }
                .filter { sm ->
                    val smMatch = sm.match ?: return@filter false
                    smMatch.food.id == row.match.food.id ||
                        FoodMatcher.tokens(sm.region.labelEn + " " + sm.region.query).any { it in vTokens }
                }
                .maxByOrNull { it.region.share }
            if (hit != null) { rowSeg[i] = hit; usedRegions.add(hit.region.classId) }
        }

        // إنقاذ كامل من التقسيم إذا لم يتعرّف النموذج على أي مكوّن
        if (grounded.isEmpty()) {
            val rescue = segMapped.filter { it.match != null && it.region.share >= 0.06f }.take(4)
            if (rescue.isNotEmpty()) {
                for (sm in rescue) {
                    grounded.add(GroundedRow(null, sm.match!!, sm, fromSegOnly = true))
                }
                usedRegions.addAll(rescue.map { it.region.classId })
            }
        }
        if (grounded.isEmpty()) {
            val ms = SystemClock.elapsedRealtime() - t0
            val question = "لم نتمكن من مطابقة مكوّنات الوجبة مع قاعدة الغذاء. أعد المحاولة أو أضف المكوّنات يدوياً."
            val report = MealAnalysisReport(
                dishName = "", dishNameEn = "", items = emptyList(), hiddenAdjustments = emptyList(),
                totals = Totals(0.0, 0.0, 0.0, 0.0, 0.0), range90 = Range90(0.0, 0.0),
                uncertaintyReasons = listOf(MealAnalysisReport.REASON_DATABASE_MATCH_LOW),
                action = MealAnalysisReport.ACTION_ASK_USER_CHOICE, question = question,
                meta = AnalysisMeta(spec.model.key, spec.modelId, ms, emptyList(), raw.jsonValid, raw.attempts,
                    segmentation = segDescription(segResult), segMs = segMs, dishHint = raw.dishHint,
                    layers = mapOf("gemma_ms" to raw.rawMs, "seg_ms" to segMs, "total_ms" to ms))
            )
            return FoodAnalysis(
                vision = VisionResult(
                    status = VisionStatus.UNCERTAIN, dishNameAr = "", confidence = 0.35f,
                    topCandidates = emptyList(), source = spec.sourceAr, usedOnnx = true,
                    inferenceMs = ms, modelId = spec.modelId, note = question
                ),
                estimate = null, report = report
            )
        }

        // إضافة مكوّن رئيسي ظهر في التقسيم ولم يذكره النموذج (متحفّظ: للأطباق البسيطة 1–2 مكوّن فقط، وليس أصنافاً مركّبة)
        val groundedFoodIds = grounded.map { it.match.food.id }.toSet()
        val compositeSegQueries = setOf("pie", "pizza", "hamburg", "soup", "salad", "sauce", "cake", "ice cream")
        var segExtrasAdded = 0
        if (grounded.size <= 2) {
            for (sm in segMapped) {
                if (segExtrasAdded >= 1) break
                if (sm.region.classId in usedRegions || sm.region.share < 0.15) continue
                if (sm.region.query.lowercase() in compositeSegQueries) continue
                val m = sm.match ?: continue
                if (m.food.id in groundedFoodIds) continue
                grounded.add(GroundedRow(null, m, sm, fromSegOnly = true))
                usedRegions.add(sm.region.classId)
                segExtrasAdded++
            }
        }
        val segForRow = ArrayList<SegMapped?>(grounded.size)
        for (i in grounded.indices) {
            // rowSeg بُني قبل إضافة الإضافات؛ للإضافات نأخذ seg من الصف نفسه
            val existing = rowSeg.getOrNull(i)
            segForRow.add(if (existing != null) existing else grounded[i].seg)
        }
        // ===== L4: تقدير الكمية =====
        onStage("تقدير كميات المكوّنات…")
        val bases = grounded.map { row ->
            val food = row.match.food
            val v = row.raw
            if (row.fromSegOnly || v == null) {
                food.servingG.takeIf { it in 40.0..300.0 } ?: 120.0
            } else {
                QuantityEstimator.gramsFor(food, v.unit, v.count, food.servingG)
            }
        }.toMutableList()
        val areaShares = List(grounded.size) { i -> segForRow[i]?.region?.share }
        val densityWeights = List(grounded.size) { i -> segForRow[i]?.region?.densityWeight ?: 1.0 }
        val fused = QuantityEstimator.fuseWithSegmentation(bases, areaShares, densityWeights, alpha = 0.30)
        var fusedChanged = false
        for (i in bases.indices) {
            if (kotlin.math.abs(fused[i] - bases[i]) > 0.01) fusedChanged = true
            bases[i] = fused[i]
        }
        val factor = options.sizeChoice.factor
        val weightHint = options.weightHintG?.takeIf { it > 0 }
        val gramsRaw = if (weightHint != null) {
            val sum = bases.sum()
            if (sum > 1.0) bases.map { it * weightHint / sum } else bases
        } else {
            bases.map { it * factor }
        }

        // عنوان مؤقت لمطابقة ذاكرة التصحيحات (ليس اسم طبق مُخمَّنًا)
        val provisionalTitle = FoodDisplayNames.composeDishTitle(
            grounded.mapIndexed { idx, g -> g.match.food.displayAr to gramsRaw[idx] }
        )
        val memory = corrections.find(provisionalTitle)

        val items = ArrayList<AnalysisItem>()
        val dbSources = LinkedHashSet<String>()
        var corrected = false
        for ((idx, row) in grounded.withIndex()) {
            val food = row.match.food
            val seg = segForRow[idx]
            var grams = roundGrams(gramsRaw[idx].coerceIn(2.0, 2500.0))
            val clamp = IngredientPolicy.clampPortionGrams(food.nameEn, food.nameAr, grams)
            if (weightHint == null) grams = roundGrams(clamp)
            val mem = memory?.entries?.firstOrNull { it.ontologyId == food.id }
            var gramsSource = when {
                mem != null && mem.grams > 0 -> { grams = mem.grams; corrected = true; "user_correction" }
                weightHint != null -> "user_weight"
                row.fromSegOnly -> "segment_estimate"
                fusedChanged && seg != null -> "unit_estimate+seg"
                else -> "unit_estimate"
            }
            val facts = food.facts(grams)
            if (food.source.isNotBlank()) dbSources.add(food.source)
            val rawConf = row.raw?.confidence ?: 0.45f
            val segBoost = if (seg != null) 0.05f else 0f
            val itemConf = (rawConf * 0.55f + row.match.score * 0.45f + segBoost).coerceIn(0.35f, 0.99f).toDouble()
            val segLabel = seg?.region?.labelEn
            items.add(
                AnalysisItem(
                    nameEn = row.raw?.nameEn?.ifBlank { food.nameEn } ?: food.nameEn,
                    nameAr = food.displayAr,
                    ontologyId = food.id,
                    cookingMethod = row.raw?.method ?: "unknown",
                    grams = grams, gramsSource = gramsSource,
                    kcal = round1(facts.kcal), proteinG = round1(facts.protein),
                    carbG = round1(facts.carb), fatG = round1(facts.fat),
                    confidence = itemConf, status = "verified",
                    source = when {
                        row.fromSegOnly -> "segmentation"
                        seg != null -> "db_grounded+seg"
                        else -> "db_grounded"
                    },
                    segmentShare = seg?.region?.share,
                    segmentClass = segLabel
                )
            )
        }
        if (items.isEmpty()) return missingModelsResult()

        // ===== L4-ب: المكوّنات المحتملة غير المرئية (h) — كميات صغيرة محدودة حسب النوع والثقة =====
        val hiddenCandidates = (raw.hidden + hiddenFromVisible).distinctBy { it.nameEn }.take(4)
        val hidden = ArrayList<HiddenAdjustment>()
        for (h in hiddenCandidates) {
            val canon = IngredientPolicy.canonicalHidden(h.nameEn) ?: continue
            val m = FoodMatcher.match(db, canon, "", "") ?: continue
            val food: NutritionFood = m.food
            val grams = QuantityEstimator.hiddenGrams(food, canon, h.confidence)
            val facts = food.facts(grams)
            if (grams < 0.5) continue
            if (facts.kcal <= 0.05 && !canon.contains("salt") && !canon.contains("spice")) continue
            if (food.source.isNotBlank()) dbSources.add(food.source)
            hidden.add(
                HiddenAdjustment(
                    name = food.displayAr, grams = grams, kcal = round1(facts.kcal), isEstimated = true,
                    proteinG = round1(facts.protein), carbG = round1(facts.carb), fatG = round1(facts.fat)
                )
            )
        }
        if (hidden.isNotEmpty()) reasons.add(MealAnalysisReport.REASON_HIDDEN_INGREDIENTS)
        if (grounded.any { it.fromSegOnly }) reasons.add(MealAnalysisReport.REASON_PORTION_UNKNOWN)

        // فحص اتساق الماكروز
        for (it in items) {
            if (MealReportMath.macroRatio(it.kcal, it.proteinG, it.carbG, it.fatG) > 0.18 + 1e-6) {
                reasons.add(MealAnalysisReport.REASON_MACRO_INCONSISTENCY)
            }
        }

        // ===== L5: الحساب — السعرات والماكروز من قاعدة البيانات فقط =====
        onStage("حساب السعرات والماكروز من قاعدة البيانات…")
        val action = MealAnalysisReport.ACTION_ACCEPT
        var question: String? = null
        if (unresolved.isNotEmpty()) {
            reasons.add(MealAnalysisReport.REASON_DATABASE_MATCH_LOW)
            val n = unresolved.size
            question = if (n == 1) "لم نتعرف على مكوّن واحد في الصورة — أضفه يدوياً إن رغبت."
            else "لم نتعرف على $n من المكوّنات في الصورة — أضفها يدوياً إن رغبت."
        }
        val candidateMap = LinkedHashMap<String, List<String>>()
        for (u in unresolved) {
            val m = FoodMatcher.match(db, u.nameEn, "", u.method)
            val cands = (m?.candidates?.map { it.displayAr } ?: m?.let { listOf(it.food.displayAr) } ?: emptyList()).take(3)
            candidateMap["مكوّن غير معروف"] = cands
        }

        val ms = SystemClock.elapsedRealtime() - t0
        val segDesc = segDescription(segResult)
        // اسم وجبة قصير للعرض فقط (من سياق اسم الطبق المساعد إن عُرف، وإلا من أكبر مكوّنين ظاهرين)؛ لا يدخل في حساب السعرات.
        val dishAr = FoodDisplayNames.composeDishName(raw.dishHint, items.map { it.nameAr to it.grams })
        val mainItem = items.maxByOrNull { it.grams }
        val dishEn = raw.dishHint.ifBlank { mainItem?.nameEn ?: "" }
        val meta = AnalysisMeta(
            tier = spec.model.key, vlm = spec.modelId, latencyMs = ms, dbSources = dbSources.toList(),
            jsonValid = raw.jsonValid, vlmAttempts = raw.attempts, crops = 0, correctedFromMemory = corrected,
            segmentation = segDesc,
            segClasses = segResult?.regions?.map { "${it.labelEn} ${Math.round(it.share * 100)}%" } ?: emptyList(),
            segMs = segMs, dishHint = raw.dishHint,
            layers = linkedMapOf("gemma_ms" to raw.rawMs, "seg_ms" to segMs, "total_ms" to ms)
        )
        val totals = MealReportMath.sums(items, hidden)
        val range = MealReportMath.range(
            totals.kcal, action, hidden.isNotEmpty(), reasons.contains(MealAnalysisReport.REASON_IDENTITY_AMBIGUOUS)
        )
        val report = MealAnalysisReport(
            dishName = dishAr, dishNameEn = dishEn, items = items, hiddenAdjustments = hidden,
            totals = totals, range90 = range, uncertaintyReasons = reasons.toList(), action = action,
            question = question, meta = meta, resolvedCandidates = candidateMap
        )
        val note = noteFor()
        val est = MealReportMath.estimateFromReport(report, spec.sourceAr).copy(note = note)
        val vision = VisionResult(
            status = VisionStatus.RECOGNIZED, dishKey = null, dishNameAr = dishAr,
            confidence = est.confidence, topCandidates = emptyList(), source = spec.sourceAr,
            usedOnnx = true, usedNnapi = false, inferenceMs = ms, note = note, modelId = spec.modelId
        )
        return FoodAnalysis(vision, est, report)
    }

    private fun segDescription(seg: SegmentationResult?): String =
        if (seg == null) "" else "FoodSeg103 DeepLabV3+ ResNet50 int8 (${seg.regions.size} regions)"

    private fun noteFor(): String =
        "تحليل محلي بالذكاء الاصطناعي: Gemma 4 E2B لفهم الصورة + FoodSeg103 للتقسيم + تقدير كميات + قاعدة غذائية موحّدة. الأوزان تقديرية؛ راجع المكوّنات وعدّلها قبل الحفظ."

    private fun roundGrams(g: Double): Double =
        if (g < 20.0) (g * 2).roundToInt() / 2.0 else (g / 5.0).roundToInt() * 5.0

    private fun round1(v: Double): Double = MealAnalysisReport.round1(v)

    /** لا مكوّنات ظاهرة استخرجها النموذج: لا نختلق وجبة ولا نحسب سعرات. */
    private fun noComponentsResult(raw: VlmRawResult, spec: VlmModelSpec, options: AnalyzeOptions, t0: Long): FoodAnalysis {
        val ms = SystemClock.elapsedRealtime() - t0
        val question = "لم نتمكن من تحديد مكوّنات ظاهرة للوجبة من الصورة. أعد التصوير من الأعلى وبإضاءة أوضح، أو أضف المكوّنات يدوياً."
        val report = MealAnalysisReport(
            dishName = "", dishNameEn = "", items = emptyList(), hiddenAdjustments = emptyList(),
            totals = Totals(0.0, 0.0, 0.0, 0.0, 0.0), range90 = Range90(0.0, 0.0),
            uncertaintyReasons = listOf(MealAnalysisReport.REASON_PORTION_UNKNOWN),
            action = MealAnalysisReport.ACTION_RETRY_IMAGE, question = question,
            meta = AnalysisMeta(spec.model.key, spec.modelId, ms, emptyList(), raw.jsonValid, raw.attempts,
                dishHint = raw.dishHint, layers = mapOf("gemma_ms" to raw.rawMs, "total_ms" to ms))
        )
        return FoodAnalysis(
            vision = VisionResult(
                status = VisionStatus.UNCERTAIN, dishNameAr = "", confidence = 0.3f,
                topCandidates = emptyList(), source = spec.sourceAr, usedOnnx = true,
                inferenceMs = ms, modelId = spec.modelId, note = question
            ),
            estimate = null, report = report
        )
    }

    private fun missingModelsResult(): FoodAnalysis {
        val note = "لم يكتمل تنزيل نموذج Gemma 4 E2B بعد. افتح «إعداد الذكاء المحلي» لتنزيله (يعمل بعدها دون إنترنت)، أو استخدم الإدخال اليدوي."
        return FoodAnalysis(
            vision = VisionResult(
                status = VisionStatus.UNCERTAIN, confidence = 0f, source = "الإعداد غير مكتمل", note = note
            ),
            estimate = null, report = null
        )
    }

    // ===== الاختيار اليدوي =====

    fun manualMeal(): FoodAnalysis {
        val vision = VisionResult(
            status = VisionStatus.RECOGNIZED, dishKey = null, dishNameAr = "", confidence = 1f, topCandidates = emptyList(),
            source = "إنشاء يدوي", note = "أضف المكوّنات وسمِّ الوجبة."
        )
        val estimate = MealEstimate(
            dishKey = "custom", dishNameAr = "", confidence = 1f, ingredients = emptyList(), source = "إنشاء يدوي"
        )
        return FoodAnalysis(vision, estimate)
    }

    /** حفظ تصحيح المستخدم محلياً لاستخدامه في المرات القادمة لنفس الوجبة (بلا تدريب). */
    fun rememberCorrection(dishName: String, ingredients: List<EstimatedIngredient>) {
        val entries = ingredients.mapNotNull { ing ->
            val oid = ing.ontologyId ?: return@mapNotNull null
            if (oid.startsWith("hidden_")) return@mapNotNull null
            CorrectionStore.Entry(oid, ing.nameAr, ing.grams)
        }
        if (entries.isNotEmpty()) corrections.save(dishName, entries)
    }
}
