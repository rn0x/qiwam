package me.rn0x.qiwam.ai

import java.util.Locale

/**
 * Phase 23 — نموذج التحليل الوحيد: Gemma 4 E2B (Google QAT Q4_0 + mmproj Q8_0).
 * لا توجد فئات/نماذج قديمة (VisionPsy2/Qwen3-VL/Qwen3.5). فهم الصورة والتعرف على المكوّنات الظاهرة
 * والمحتملة غير المرئية واسم الطبق كسياق مساعد فقط هو دور Gemma؛ التقسيم والتقدير والحساب طبقات مستقلة.
 */
enum class AnalysisModel(val key: String, val titleAr: String, val subtitleAr: String) {
    GEMMA4("gemma4", "Gemma 4 E2B", "نموذج فهم صور الطعام — Google (QAT Q4_0)")
}

/** ملف GGUF (نموذج أو إسقاط بصري) مع رابطه ومراياه وحجمه وبصمة SHA-256 للتحقق. */
data class VlmModelFile(
    val name: String,
    val url: String,
    val size: Long,
    val sha256: String,
    /** روابط بديلة (مرايا) تُجرَّب بالترتيب إذا فشل الرابط الأساسي. */
    val mirrors: List<String> = emptyList()
) {
    /** الرابط الأساسي ثم المرايا — مصدر واحد لمسار التنزيل. */
    val urls: List<String> get() = listOf(url) + mirrors
}

data class VlmModelSpec(
    val model: AnalysisModel,
    val familyAr: String,
    val licenseAr: String,
    val descriptionAr: String,
    val minRamBytes: Long,
    val recommendedRamBytes: Long,
    val llm: VlmModelFile,
    val mmproj: VlmModelFile,
    val maxTokens: Int,
    val imageMaxTokens: Int,
    val modelId: String,
    val sourceAr: String
) {
    val files: List<VlmModelFile> get() = listOf(llm, mmproj)
    val totalBytes: Long get() = llm.size + mmproj.size
    val minRamGb: Int get() = (minRamBytes / (1024L * 1024L * 1024L)).toInt()
    val recommendedRamGb: Int get() = (recommendedRamBytes / (1024L * 1024L * 1024L)).toInt()
    val sizeLabel: String get() = String.format(Locale.US, "%.2f GB", totalBytes / 1_000_000_000.0)
}

/** ملفات جاهزة للتحليل: قوالب Gemma 4 E2B + نموذج التقسيم (اختياري إن فُقد). */
data class AnalysisReady(
    val spec: VlmModelSpec,
    val modelFile: java.io.File,
    val mmprojFile: java.io.File,
    val segmentationFile: java.io.File?
)

object VlmModelCatalog {
    private const val GB = 1024L * 1024L * 1024L

    val GEMMA4 = VlmModelSpec(
        model = AnalysisModel.GEMMA4,
        familyAr = "Gemma 4 E2B",
        licenseAr = "Apache-2.0",
        descriptionAr = "نموذج رؤية-لغة محلي (E2B) يفهم محتوى صورة الطعام ويعيد JSON بمكوّنات ظاهرة ومكوّنات محتملة غير مرئية واسم الطبق كسياق مساعد فقط؛ لا يخمّن سعرات ولا غرامات. " +
            "مع طبقة FoodSeg103 للتقسيم وتقدير الكميات وقاعدة الغذاء الموحّدة. يحتاج ذاكرة 6GB فأكثر (يُنصح 8GB+).",
        minRamBytes = 6L * GB,
        recommendedRamBytes = 8L * GB,
        llm = VlmModelFile(
            name = "gemma-4-E2B_q4_0-it.gguf",
            url = "https://huggingface.co/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf",
            size = 3_349_516_256L,
            sha256 = "fa401b55b07ee70a54c6dae3903c783a6e65064312529ea57175cb5f8dec6634",
            mirrors = listOf("https://hf-mirror.com/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf")
        ),
        mmproj = VlmModelFile(
            name = "mmproj-gemma-4-E2B-it-Q8_0.gguf",
            url = "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/mmproj-gemma-4-E2B-it-Q8_0.gguf",
            size = 557_368_096L,
            sha256 = "042cc2561806cd3b5cb5efb25cab76911e3100c43cc09d854904f921924b1429",
            mirrors = listOf("https://hf-mirror.com/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/mmproj-gemma-4-E2B-it-Q8_0.gguf")
        ),
        maxTokens = 230,
        imageMaxTokens = 280,
        modelId = "gemma4_e2b_qat",
        sourceAr = "تحليل ذكي محلي (Gemma 4 E2B)"
    )

    val all: List<VlmModelSpec> = listOf(GEMMA4)

    fun spec(model: AnalysisModel = AnalysisModel.GEMMA4): VlmModelSpec = when (model) {
        AnalysisModel.GEMMA4 -> GEMMA4
    }
}

data class AnalysisAdvice(
    val recommended: AnalysisModel?,
    val supported: Boolean,
    val nativeAvailable: Boolean,
    val realRamGb: Double,
    val warningsAr: List<String>,
    val summaryAr: String
)

object DeviceAdvisor {
    const val MIN_RAM_GB = 6.0
    const val RECOMMENDED_RAM_GB = 8.0
    const val FLOOR_RAM_GB = 2.0

    fun abiSupported(abi: String): Boolean = abi.contains("arm64") || abi.contains("x86_64")

    fun advise(totalRamBytes: Long, abi: String, nativeAvailable: Boolean): AnalysisAdvice {
        val ramGb = totalRamBytes / (1024.0 * 1024.0 * 1024.0)
        val native = nativeAvailable && abiSupported(abi)
        val supported = native && ramGb >= MIN_RAM_GB
        val warnings = ArrayList<String>()
        if (!native) {
            warnings.add("هذا الجهاز غير مدعوم لتشغيل نموذج Gemma 4 E2B المحلي (يتطلب arm64 أو x86_64 مع مكتبة llama.cpp) — سيبقى الإدخال اليدوي والبحث في قاعدة الأطعمة متاحاً.")
        } else if (ramGb < MIN_RAM_GB) {
            warnings.add("ذاكرة الهاتف ${"%.1f".format(Locale.US, ramGb)}GB أقل من الحد الأدنى 6GB لنموذج Gemma 4 E2B — استخدم الإدخال اليدوي أو جهازاً أقوى.")
        } else if (ramGb < RECOMMENDED_RAM_GB) {
            warnings.add("ذاكرة الهاتف ${"%.1f".format(Locale.US, ramGb)}GB تكفي للتشغيل لكن يُنصح بـ8GB فأكثر لاستقرار أعلى.")
        }
        val summary = if (supported) {
            "هاتف (${"%.1f".format(Locale.US, ramGb)}GB) — نموذج التحليل: Gemma 4 E2B (${VlmModelCatalog.GEMMA4.sizeLabel} تنزيل مرة واحدة)"
        } else {
            "نموذج Gemma 4 E2B يحتاج ذاكرة 6GB فأكثر — الإدخال اليدوي متاح دائماً"
        }
        return AnalysisAdvice(
            recommended = if (supported) AnalysisModel.GEMMA4 else null,
            supported = supported, nativeAvailable = native, realRamGb = ramGb,
            warningsAr = warnings, summaryAr = summary
        )
    }
}
