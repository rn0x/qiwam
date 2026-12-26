package me.rn0x.qiwam.ai

import android.os.SystemClock
import android.util.Log
import com.google.gson.JsonParser
import java.util.Locale

/** مكوّن مقترح من Gemma قبل التحقق من قاعدة الغذاء (الاسم + الكمية + الوحدة فقط، بلا أي أرقام غذائية). */
data class SuggestedMealItem(
    val name: String,
    val value: Double,
    val unit: String
)

data class MealTextSuggestion(
    val items: List<SuggestedMealItem>,
    val raw: String,
    val elapsedMs: Long
)

/**
 * Phase 44 — الفهم الأدق لوصف الوجبة (نصاً أو صوتاً) بدمج Gemma 4 E2B المحلي:
 * - Gemma تحوّل النص العربي الحر (بعامية أو أخطاء إملائية أو أطباق مركّبة) إلى قائمة مكوّنات بالاسم والكمية والوحدة
 *   وفق مخطط JSON مغلق بقواعد GBNF (بلا سعرات ولا ماكروزات إطلاقاً).
 * - ثم يتحقق [me.rn0x.qiwam.domain.ai.MealTextParser] من كل اسم مقابل قاعدة الغذاء الموحّدة ويحسب الوزن والسعرات
 *   والماكروز حتمياً من القاعدة فقط. أي مكوّن لا يُطابق يُهمل ولا تُخترع له قيم.
 * - عند غياب النموذج/أي فشل يعمل الفهم الحتمي في MealTextParser كما هو دون تعطّل.
 */
class GemmaMealTextAdvisor {

    fun suggest(
        ready: AnalysisReady,
        text: String,
        onStage: (String) -> Unit = {},
        shouldCancel: () -> Boolean = { false }
    ): MealTextSuggestion {
        val t0 = SystemClock.elapsedRealtime()
        onStage("يفهم Gemma وصف الوجبة محلياً…")
        if (shouldCancel()) return MealTextSuggestion(emptyList(), "", 0L)
        val raw = VlmBridge.generate(
            modelPath = ready.modelFile.absolutePath,
            mmprojPath = ready.mmprojFile.absolutePath,
            systemPrompt = SYSTEM_PROMPT,
            userPrompt = buildUserPrompt(text),
            grammar = ITEMS_GRAMMAR,
            maxTokens = 160,
            threads = SmartVlmAnalyzer.preferredThreads()
        )
        val elapsed = SystemClock.elapsedRealtime() - t0
        if (raw.isNullOrBlank()) {
            Log.w(TAG, "gold text suggestion failed (${elapsed}ms)")
            return MealTextSuggestion(emptyList(), "", elapsed)
        }
        val items = parseItems(raw)
        Log.i(TAG, "suggested items=${items.size} ms=$elapsed raw=${raw.replace('\n', ' ').take(800)}")
        return MealTextSuggestion(items, raw, elapsed)
    }

    companion object {
        private const val TAG = "QiwamMealText"

        /** قواعد GBNF: كائن JSON فيه items؛ كل عنصر [name, value, unit] بلا أي حقول أخرى. */
        const val ITEMS_GRAMMAR = """
root ::= "{" "\"items\":" items "}"
items ::= "[" (item ("," item){0,9})? "]"
item ::= "[" str "," num "," unit "]"
str ::= "\"" [^"\\\x7F\x00-\x1F]{1,32} "\""
num ::= [0-9]{1,4} ("." [0-9]{1,2})?
unit ::= "\"g\"" | "\"kg\"" | "\"piece\"" | "\"slice\"" | "\"cup\"" | "\"bowl\"" | "\"tbsp\"" | "\"tsp\"" | "\"can\"" | "\"bottle\""
"""

        const val SYSTEM_PROMPT =
            "أنت محلّل وجبات عربي محلي يعمل دون إنترنت. حوّل وصف الوجبة إلى مكوّنات بسيطة مع الكميات فقط. " +
                "لكل مكوّن: name باسم عربي فصيح بسيط من أسماء الأطعمة الشائعة (مثل: أرز أبيض، دجاج مشوي، بيضة مسلوقة، خبز أبيض، حليب كامل الدسم، تمر، موز، تفاح، بطاطس، سلطة، جبن، زيت زيتون)، " +
                "value رقم الكمية كما ذُكر (وإن لم تُذكر فقدر حصة معتادة بلا مبالغة)، " +
                "unit من: g للغرام، kg للكيلو، piece للحبة أو القطعة، slice للشريحة، cup للكوب، bowl للصحن، tbsp للملعقة الكبيرة، tsp للملعقة الصغيرة، can للعلبة، bottle للبطل. " +
                "لا تكتب السعرات ولا الماكروزات ولا أي شرح. لا تخترع أطعمة لم تُذكر. " +
                "إن ذكر النص طعاماً فلا تُرجع items فارغة. أعد JSON فقط بالمخطط."

        val ALLOWED_UNITS = setOf("g", "kg", "piece", "slice", "cup", "bowl", "tbsp", "tsp", "can", "bottle")

        fun buildUserPrompt(text: String): String {
            val clean = text.replace('"', '\'').replace('«', ' ').replace('»', ' ').replace(Regex("\\s+"), " ").trim().take(300)
            // مثال للشكل فقط (لا يُنسخ حرفياً) — يمنع إرجاع items فارغة من النماذج الصغيرة
            return "النص: «$clean»\n" +
                "استخرج المكوّنات والكميات المذكورة فقط. أعد JSON فقط بهذا الشكل (مثال للشكل فقط):\n" +
                "{\"items\":[[\"أرز أبيض\",100,\"g\"],[\"دجاج مشوي\",120,\"g\"]]}\n" +
                "لا سعرات ولا شرح. إن لم يذكر النص أي طعام فأعد {\"items\":[]}."
        }

        /** قراءة مكوّنات Gemma من JSON مع تنقية صارمة (اسم 2..40 حرفاً، كمية 0.1..5000، وحدة من القائمة). */
        fun parseItems(raw: String?): List<SuggestedMealItem> {
            val text = raw?.trim().orEmpty()
            if (text.isEmpty()) return emptyList()
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) return emptyList()
            val root = runCatching { JsonParser.parseString(text.substring(start, end + 1)).asJsonObject }.getOrNull()
                ?: return emptyList()
            val arr = root.get("items")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
            val out = ArrayList<SuggestedMealItem>()
            for (el in arr) {
                val a = el.takeIf { it.isJsonArray }?.asJsonArray ?: continue
                if (a.size() < 3) continue
                val name = runCatching { a.get(0).asString }.getOrNull()?.trim().orEmpty()
                val value = runCatching { a.get(1).asDouble }.getOrNull() ?: continue
                val unitRaw = runCatching { a.get(2).asString }.getOrNull()?.trim()?.lowercase(Locale.ROOT).orEmpty()
                val unit = normalizeUnit(unitRaw) ?: continue
                if (name.length !in 2..40) continue
                if (!name.any { it.isLetter() }) continue
                if (value <= 0.0 || value > 5000.0) continue
                out.add(SuggestedMealItem(name, value, unit))
            }
            return out.take(12)
        }

        fun normalizeUnit(raw: String): String? = when (raw.trim().lowercase(Locale.ROOT)) {
            in ALLOWED_UNITS -> raw.trim().lowercase(Locale.ROOT)
            "gram", "grams", "gm", "gms" -> "g"
            "kilo" -> "kg"
            "pieces", "pc", "pcs" -> "piece"
            "slices" -> "slice"
            "cups" -> "cup"
            "bowls" -> "bowl"
            "tablespoon", "tablespoons" -> "tbsp"
            "teaspoon", "teaspoons" -> "tsp"
            "cans" -> "can"
            "bottles" -> "bottle"
            else -> null
        }
    }
}
