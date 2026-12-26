package me.rn0x.qiwam.ai

import android.os.SystemClock
import android.util.Log
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.nutrition.HybridPlanAdvisor
import me.rn0x.qiwam.domain.nutrition.MealIdea
import me.rn0x.qiwam.domain.nutrition.MealIdeaPrompt

/** نتيجة جلسة اقتراحات الوجبات من Gemma لكل نوع وجبة (مع النص الخام للتشخيص). */
data class MealIdeasResult(
    val ideas: Map<MealType, List<MealIdea>>,
    val raw: Map<MealType, String>,
    val failedTypes: List<MealType>,
    val elapsedMs: Long
)

/**
 * الطبقة التوليدية الهجينة (Phase 25): تستدعي Gemma 4 E2B نصياً (بدون صورة) بطلب واحد لكل نوع وجبة
 * (فطور، غداء، عشاء، سناك) وتعده بأسماء مكوّنات فقط وفق مخطط JSON مغلق بقواعد GBNF.
 * لا تُحسب هنا أي سعرات؛ التحليل والمطابقة والتحقق في [HybridPlanAdvisor] و[DietPlanner].
 */
class GemmaMealSuggester {

    fun suggest(
        ready: AnalysisReady,
        prompts: List<MealIdeaPrompt>,
        onProgress: (done: Int, total: Int, stage: String) -> Unit = { _, _, _ -> },
        shouldCancel: () -> Boolean = { false }
    ): MealIdeasResult {
        val t0 = SystemClock.elapsedRealtime()
        val out = LinkedHashMap<MealType, List<MealIdea>>()
        val raw = LinkedHashMap<MealType, String>()
        val failed = ArrayList<MealType>()
        val total = prompts.size
        val threads = SmartVlmAnalyzer.preferredThreads()
        prompts.forEachIndexed { idx, prompt ->
            if (shouldCancel()) return@forEachIndexed
            val label = mealLabelAr(prompt.type)
            onProgress(idx, total, "يسأل Gemma عن $label (${idx + 1} من $total)…")
            val started = SystemClock.elapsedRealtime()
            val text = VlmBridge.generate(
                modelPath = ready.modelFile.absolutePath,
                mmprojPath = ready.mmprojFile.absolutePath,
                systemPrompt = prompt.system,
                userPrompt = prompt.user,
                grammar = prompt.grammar,
                maxTokens = prompt.maxTokens,
                threads = threads
            )
            val ms = SystemClock.elapsedRealtime() - started
            if (text.isNullOrBlank()) {
                failed += prompt.type
                Log.w(TAG, "text generation failed for ${prompt.type} (${ms}ms)")
                onProgress(idx + 1, total, "تعذّر اقتراح $label — سيُستخدم المولّد الحتمي")
                return@forEachIndexed
            }
            raw[prompt.type] = text
            val parsed = HybridPlanAdvisor.parseIdeas(prompt.type, text)
            if (parsed.isEmpty()) failed += prompt.type
            out[prompt.type] = parsed
            Log.i(
                TAG,
                "meal ideas ${prompt.type.name}: parsed=${parsed.size} ms=$ms raw=${text.replace('\n', ' ').take(1200)}"
            )
            onProgress(idx + 1, total, "تم استلام أفكار $label (${parsed.size} وجبات)")
        }
        return MealIdeasResult(out, raw, failed, SystemClock.elapsedRealtime() - t0)
    }

    companion object {
        private const val TAG = "QiwamHybrid"

        fun mealLabelAr(type: MealType): String = when (type) {
            MealType.BREAKFAST -> "الفطور"
            MealType.LUNCH -> "الغداء"
            MealType.DINNER -> "العشاء"
            MealType.SNACK -> "وجبة خفيفة"
        }
    }
}
