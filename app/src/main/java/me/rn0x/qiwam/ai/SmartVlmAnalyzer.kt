package me.rn0x.qiwam.ai

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.io.FileOutputStream

enum class PortionSizeChoice(val key: String, val labelAr: String, val factor: Double) {
    SMALL("small", "صغير", 0.7), MEDIUM("medium", "وسط", 1.0), LARGE("large", "كبير", 1.4)
}

data class AnalyzeOptions(
    val weightHintG: Double? = null,
    val sizeChoice: PortionSizeChoice = PortionSizeChoice.MEDIUM,
    val userText: String = "",
    /** غير مستخدم في Phase 23 (احتُفظ به للتوافق مع شاشة التحليل). */
    val topCandidates: List<String> = emptyList(),
    val retryHint: String? = null
)

/** مكوّن ظاهر من Gemma 4 E2B: [name, unit, count, method, confidence]. */
data class VlmVisible(
    val nameEn: String, val unit: String, val count: Double,
    val method: String, val confidence: Float
)

/** مكوّن محتمل غير مرئي (زيت/سمن/زبدة/سكر/ملح/بهارات...): [name, confidence]. */
data class VlmHidden(val nameEn: String, val confidence: Float)

data class VlmRawResult(
    val isFood: Boolean,
    /** اسم الطبق من Gemma — سياق مساعد للعرض فقط ولا يدخل في أي حساب سعرات. */
    val dishHint: String,
    val visible: List<VlmVisible>,
    val hidden: List<VlmHidden>,
    val jsonValid: Boolean,
    val attempts: Int,
    val rawMs: Long,
    val rawModel: String = ""
)

/**
 * مطالبة Gemma 4 E2B + مخطط JSON المضغوط (Phase 23):
 * {"f":1,"d":"dish (context only)","v":[["name","unit",count,"method",conf]],"h":[["hidden",conf]]}
 * - v: المكوّنات المرئية فقط (حد أقصى 8)؛ h: مكوّنات محتملة غير مرئية من قائمة مغلقة (حد أقصى 4).
 * - لا غرامات ولا سعرات من النموذج؛ الكميات تُقدّر في QuantityEstimator والسعرات من قاعدة البيانات.
 * - قواعد GBNF في الجسر الأصلي (bridge 2.0) تفرض نفس المخطط والوحدات/الطرق المغلقة.
 */
object VlmPrompt {
    const val SYSTEM_TEMPLATE =
        "You are a food vision analyzer. Output ONE JSON object only, matching the required schema exactly.\n" +
            "Schema: {\"f\":1,\"d\":\"dish\",\"v\":[[\"name\",\"unit\",count,\"method\",conf]],\"h\":[[\"hidden\",conf]]}\n" +
            "f=1 for a real food photo. f=0 for non-food, people, animals, drawings, cartoons, illustrations, screenshots or menus: {\"f\":0,\"d\":\"\",\"v\":[],\"h\":[]}.\n" +
            "v = ONLY edible food components you can actually SEE (1-8), each a separate item. Never use layers as items: use short specific English ingredient names such as white rice, bread, burger bun, pizza crust, beef patty, meatball, chicken breast, chicken thigh, fish, egg, cheese, tomato, tomato sauce, ketchup, onion, lettuce, cucumber, pepper, potato, french fries, beans, lentils, salad, apple, banana, orange, dates, milk, cola, juice, tea, coffee, yogurt, soup, pasta, hummus, falafel.\n" +
            "Do NOT list oil, butter, sugar, salt, spices or water in v; put plausible ones in h. Do not invent food. Do not repeat a component. Do not include calories, grams or nutrition.\n" +
            "unit MUST be one of: piece (whole countable item), slice (flat cut portion), cup or bowl (rice, pasta, soup, salad, yogurt, beans, cereal), glass, can or bottle (drinks), tbsp or tsp (sauce, ketchup, oil, dressing). count = visible number of units (0.5-12).\n" +
            "method MUST be one of: raw, boiled, steamed, grilled, fried, roasted, baked, toasted, cooked, unknown. Use: toasted for buns and bread, grilled for patties/steak/chicken, baked for pizza/crust/cake, boiled for eggs/pasta, fried for fries/fried food, cooked for rice/sauces/soup, raw for fresh salad/vegetables/fruit.\n" +
            "h = cooking ingredients likely used but NOT visible, from the allowed list only: oil, olive oil, butter, ghee, sugar, salt, spices, honey, flour, milk, cream, sesame oil, tomato paste, mayonnaise, sauce, vinegar, oil and spices. Only if plausible from the dish; max 4; otherwise [].\n" +
            "d = short dish name for context only; never used to calculate calories.\n" +
            "Break mixed dishes into visible components (burger = burger bun + beef patty + cheese + ketchup; pizza = pizza crust + cheese + tomato sauce; kabsa = white rice + chicken + tomato sauce). If a single food, name that food.\n" +
            "Examples: {\"f\":1,\"d\":\"burger\",\"v\":[[\"burger bun\",\"piece\",1,\"toasted\",0.95],[\"beef patty\",\"piece\",1,\"grilled\",0.9],[\"cheese\",\"slice\",1,\"cooked\",0.85],[\"ketchup\",\"tbsp\",1,\"cooked\",0.6]],\"h\":[[\"oil\",0.3]]}\n" +
            "user note: {user_text} | weight_g: {weight_hint} | portion: {size_choice}"
    const val USER_DEFAULT = "Analyze the image and return JSON only."

    fun systemPrompt(options: AnalyzeOptions): String {
        val weight = options.weightHintG?.let { it.toInt().toString() } ?: "none"
        val text = options.userText.trim().ifBlank { "none" }
        var base = SYSTEM_TEMPLATE
            .replace("{user_text}", text)
            .replace("{weight_hint}", weight)
            .replace("{size_choice}", options.sizeChoice.key)
        if (!options.retryHint.isNullOrBlank()) base += "\n" + options.retryHint
        return base
    }
}

/** محلّل Gemma 4 E2B (L1): يستدعي الجسر الأصلي، يفرض JSON، ويعيد المحاولة مرة واحدة عند فشل التحليل. */
class SmartVlmAnalyzer(context: Context) {
    private val appContext = context.applicationContext

    fun analyze(
        bitmap: Bitmap,
        options: AnalyzeOptions,
        spec: VlmModelSpec,
        modelFile: File,
        mmprojFile: File
    ): VlmRawResult? {
        if (!VlmBridge.isAvailable() || !modelFile.exists() || !mmprojFile.exists()) return null
        val t0 = SystemClock.elapsedRealtime()
        val maxDim = 640
        var scaled: Bitmap? = null
        var tmp: File? = null
        return try {
            val w = bitmap.width
            val h = bitmap.height
            val s = maxDim.toFloat() / maxOf(w, h).toFloat()
            val sent = if (s < 1f) {
                Bitmap.createScaledBitmap(bitmap, (w * s).toInt().coerceAtLeast(32), (h * s).toInt().coerceAtLeast(32), true)
                    .also { scaled = it }
            } else bitmap
            tmp = File(appContext.cacheDir, "qiwam_gemma_${System.nanoTime()}.jpg")
            FileOutputStream(tmp).use { out -> sent.compress(Bitmap.CompressFormat.JPEG, 88, out) }
            val sys = VlmPrompt.systemPrompt(options)
            val threads = preferredThreads()
            val imgTokens = imageMaxTokens(spec)
            val raw = VlmBridge.analyze(
                modelFile.absolutePath, mmprojFile.absolutePath, tmp.absolutePath,
                sys, VlmPrompt.USER_DEFAULT, spec.maxTokens, threads, imgTokens
            )
            var parsed = parseRaw(raw, spec.familyAr)
            if (parsed == null || !parsed.jsonValid) {
                // مدقّق JSON: إعادة توليد تلقائية مرة واحدة فقط عند الفشل/فراغ المكوّنات
                val repairSys = sys + "\nReturn the corrected JSON object matching the schema exactly."
                val raw2 = VlmBridge.analyze(
                    modelFile.absolutePath, mmprojFile.absolutePath, tmp.absolutePath,
                    repairSys, VlmPrompt.USER_DEFAULT, spec.maxTokens, threads, imgTokens
                )
                val parsed2 = parseRaw(raw2, spec.familyAr)
                if (parsed2 != null && parsed2.jsonValid) parsed = parsed2.copy(attempts = 2)
            }
            parsed?.copy(rawMs = SystemClock.elapsedRealtime() - t0)
        } catch (t: Throwable) {
            Log.w("QiwamSmartVlm", "Gemma analysis failed: ${t.javaClass.simpleName}: ${t.message}")
            null
        } finally {
            runCatching { tmp?.delete() }
            runCatching { scaled?.recycle() }
        }
    }

    companion object {
        val ALLOWED_UNITS = setOf("piece", "slice", "cup", "bowl", "glass", "can", "bottle", "tbsp", "tsp")
        val ALLOWED_METHODS = setOf("raw", "boiled", "steamed", "grilled", "fried", "roasted", "baked", "toasted", "cooked", "unknown")
        val ALLOWED_HIDDEN = setOf(
            "oil", "olive oil", "butter", "ghee", "sugar", "salt", "spices", "honey", "flour", "milk", "cream",
            "sesame oil", "tomato paste", "mayonnaise", "sauce", "vinegar", "oil and spices"
        )

        fun imageMaxTokens(spec: VlmModelSpec): Int = spec.imageMaxTokens

        /** خيوط النوى الكبيرة فقط (2–4) كما في Phase 22 لتجنب إبطاء النوى الصغيرة. */
        fun preferredThreads(): Int {
            val cores = Runtime.getRuntime().availableProcessors()
            var big = 0
            runCatching {
                val dir = File("/sys/devices/system/cpu")
                val freqs = dir.listFiles { f -> Regex("cpu[0-9]+").matches(f.name) }
                    ?.mapNotNull { cpu ->
                        runCatching { File(cpu, "cpufreq/cpuinfo_max_freq").readText().trim().toLong() }.getOrNull()
                    } ?: emptyList()
                val max = freqs.maxOrNull() ?: 0L
                if (max > 0L) big = freqs.count { it >= max * 88 / 100 }
            }
            return if (big in 1..8) big.coerceIn(2, 4) else cores.coerceIn(2, 4)
        }

        private fun arrGet(a: JsonArray, i: Int): JsonElement? = if (i >= 0 && i < a.size()) a.get(i) else null

        private fun elemDouble(e: JsonElement?): Double {
            if (e == null || e.isJsonNull || !e.isJsonPrimitive) return Double.NaN
            val p = e.asJsonPrimitive
            return when {
                p.isNumber -> p.asDouble
                p.isString -> p.asString.toDoubleOrNull() ?: Double.NaN
                else -> Double.NaN
            }
        }

        private fun elemString(e: JsonElement?): String {
            if (e == null || e.isJsonNull || !e.isJsonPrimitive) return ""
            return if (e.asJsonPrimitive.isString) e.asString else ""
        }

        private fun extractJsonObject(raw: String): String? {
            if (raw.isBlank()) return null
            var s = raw.trim()
            if (s.contains("```")) s = s.replace(Regex("```(?:json)?", RegexOption.IGNORE_CASE), "").trim()
            val a = s.indexOf('{')
            if (a < 0) return null
            val b = s.lastIndexOf('}')
            if (b > a) {
                val candidate = s.substring(a, b + 1)
                if (runCatching { JsonParser.parseString(candidate).isJsonObject }.getOrDefault(false)) return candidate
            }
            // إنقاذ: أول كائن JSON متوازن الأقواس
            var depth = 0; var inStr = false; var esc = false; var lastBalanced = -1
            for (i in a until s.length) {
                val c = s[i]
                if (inStr) {
                    if (esc) esc = false else if (c == '\\') esc = true else if (c == '"') inStr = false
                } else {
                    when (c) {
                        '"' -> inStr = true
                        '{' -> depth++
                        '}' -> { depth--; if (depth == 0) { lastBalanced = i; break } }
                    }
                }
            }
            if (lastBalanced > a) {
                val candidate = s.substring(a, lastBalanced + 1)
                if (runCatching { JsonParser.parseString(candidate).isJsonObject }.getOrDefault(false)) return candidate
            }
            return null
        }

        /**
         * يحلّل مخرج Gemma الخام {f,d,v,h}. يعيد null إذا لم يكن JSON صالحاً على الإطلاق
         * أو كانت رسالة خطأ من الجسر ({"error":...}). لا يثق بأي سعرات (غير موجودة في المخطط أصلاً).
         */
        fun parseRaw(raw: String?, modelName: String = ""): VlmRawResult? {
            if (raw.isNullOrBlank()) return null
            val json = extractJsonObject(raw) ?: return null
            val obj = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
            if (obj.has("error") && !obj.has("f") && !obj.has("v")) return null
            val fEl = obj.get("f") ?: return null
            if (fEl.isJsonNull || !fEl.isJsonPrimitive) return null
            val fp = fEl.asJsonPrimitive
            val isFood = when {
                fp.isBoolean -> fp.asBoolean
                fp.isNumber -> fp.asDouble != 0.0
                fp.isString -> fp.asString.trim().lowercase() in setOf("1", "true", "yes")
                else -> return null
            }
            val dish = elemString(obj.get("d")).trim().take(60)
            val vArr = obj.get("v")?.takeIf { it.isJsonArray }?.asJsonArray
            val hArr = obj.get("h")?.takeIf { it.isJsonArray }?.asJsonArray
            if (vArr == null || hArr == null) {
                return VlmRawResult(isFood, dish, emptyList(), emptyList(), false, 1, 0L, modelName)
            }
            val vis = ArrayList<VlmVisible>()
            for (el in vArr) {
                if (!el.isJsonArray) continue
                val a = el.asJsonArray
                val name = elemString(arrGet(a, 0)).trim().lowercase().replace(Regex("\\s+"), " ")
                if (name.isBlank() || name.length > 40) continue
                val rawUnit = elemString(arrGet(a, 1)).trim().lowercase()
                val unit = if (rawUnit in ALLOWED_UNITS) rawUnit else "piece"
                val countRaw = elemDouble(arrGet(a, 2))
                val count = if (countRaw.isNaN() || countRaw <= 0) 1.0 else countRaw.coerceIn(0.5, 12.0)
                val rawMethod = elemString(arrGet(a, 3)).trim().lowercase()
                val method = if (rawMethod in ALLOWED_METHODS) rawMethod else "unknown"
                val confRaw = elemDouble(arrGet(a, 4))
                val conf = if (confRaw.isNaN()) 0.75f else confRaw.coerceIn(0.0, 1.0).toFloat()
                vis.add(VlmVisible(name, unit, count, method, conf))
            }
            val hid = ArrayList<VlmHidden>()
            for (el in hArr) {
                if (!el.isJsonArray) continue
                val a = el.asJsonArray
                val name = elemString(arrGet(a, 0)).trim().lowercase().replace(Regex("\\s+"), " ")
                if (name.isBlank() || name !in ALLOWED_HIDDEN) continue
                val confRaw = elemDouble(arrGet(a, 1))
                val conf = if (confRaw.isNaN()) 0.4f else confRaw.coerceIn(0.0, 1.0).toFloat()
                hid.add(VlmHidden(name, conf))
            }
            val mergedVis = mergeVisible(vis)
            val mergedHid = mergeHidden(hid)
            val valid = if (isFood) mergedVis.isNotEmpty() else mergedVis.isEmpty()
            return VlmRawResult(
                isFood = isFood, dishHint = dish, visible = mergedVis, hidden = mergedHid,
                jsonValid = valid, attempts = 1, rawMs = 0L, rawModel = modelName
            )
        }

        /** دمج تكرار المكوّن نفسه بالوحدة نفسها بأكبر عدد (يمنع حلقات النماذج الصغيرة من تضخيم النتيجة). */
        private fun mergeVisible(input: List<VlmVisible>): List<VlmVisible> {
            val out = ArrayList<VlmVisible>(input.size)
            for (item in input) {
                val idx = out.indexOfFirst { it.nameEn == item.nameEn && it.unit == item.unit }
                if (idx >= 0) {
                    val old = out[idx]
                    out[idx] = old.copy(
                        count = maxOf(old.count, item.count).coerceAtMost(12.0),
                        confidence = maxOf(old.confidence, item.confidence)
                    )
                } else {
                    out.add(item)
                }
            }
            return out.take(8)
        }

        private fun mergeHidden(input: List<VlmHidden>): List<VlmHidden> {
            val map = LinkedHashMap<String, VlmHidden>()
            for (h in input) {
                val old = map[h.nameEn]
                map[h.nameEn] = if (old == null) h else h.copy(confidence = maxOf(old.confidence, h.confidence))
            }
            return map.values.sortedByDescending { it.confidence }.take(4)
        }
    }
}
