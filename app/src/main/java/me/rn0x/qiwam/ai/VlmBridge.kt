package me.rn0x.qiwam.ai

/**
 * جسر JNI إلى نموذج Gemma 4 E2B المحلي (llama.cpp b13435 + libmtmd؛ GGUF).
 * المكتبة الأصلية مضمّنة لمعماريتي arm64-v8a (الأجهزة) وx86_64 (المحاكي).
 */
object VlmBridge {
    /** هل يدعم المعالج Armv8.2+ dotprod و fp16 (لتسريع prefill ~2.4x)؟ يقرأ خصائص /proc/cpuinfo. */
    val hasDotProdFp16: Boolean by lazy {
        runCatching {
            val text = java.io.File("/proc/cpuinfo").takeIf { it.canRead() }?.readText().orEmpty()
            text.contains("asimddp") && (text.contains("fphp") || text.contains("asimdhp"))
        }.getOrDefault(false)
    }

    /** يُحمَّل libqiwam_vlm_dotprod.so على المعالجات الحديثة، وإلا libqiwam_vlm.so العام (armv8-a) للتوافق. */
    private val loaded: Boolean = runCatching {
        if (hasDotProdFp16) runCatching { System.loadLibrary("qiwam_vlm_dotprod"); true }.getOrDefault(false) else false
    }.getOrDefault(false) || runCatching { System.loadLibrary("qiwam_vlm"); true }.getOrDefault(false)

    fun isAvailable(): Boolean = loaded

    private external fun nativeAnalyze(
        modelPath: String,
        mmprojPath: String,
        imagePath: String,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        threads: Int,
        imageMaxTokens: Int
    ): String

    private external fun nativeRelease(): String

    private external fun nativeVersion(): String

    /** توليد نص حرّ محلياً (بدون صورة) بنفس نموذج Gemma 4 E2B وبقواعد GBNF اختيارية. */
    private external fun nativeGenerate(
        modelPath: String,
        mmprojPath: String,
        systemPrompt: String,
        userPrompt: String,
        grammar: String,
        maxTokens: Int,
        threads: Int
    ): String

    /** توليد نص حرّ بأخذ عينات (Phase 34): حرارة/top-k/top-p/بذرة — للردود الحوارية للمدرب الذكي. */
    private external fun nativeGenerateSampled(
        modelPath: String,
        mmprojPath: String,
        systemPrompt: String,
        userPrompt: String,
        grammar: String,
        maxTokens: Int,
        threads: Int,
        temperature: Float,
        topP: Float,
        topK: Int,
        seed: Long
    ): String

    /** يعيد النص الخام من النموذج (JSON أو {"error":...})، أو null عند تعذّر التشغيل. */
    fun analyze(
        modelPath: String,
        mmprojPath: String,
        imagePath: String,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 300,
        threads: Int = 6,
        imageMaxTokens: Int = 256
    ): String? {
        if (!loaded) return null
        return runCatching {
            nativeAnalyze(modelPath, mmprojPath, imagePath, systemPrompt, userPrompt, maxTokens, threads, imageMaxTokens)
        }.getOrNull()
    }

    /**
     * توليد نصّي محلي (Phase 25): يستخدم النموذج نفسه لقاعدة المعرفة في اقتراح أفكار الوجبات.
     * @param grammar قواعد GBNF اختيارية (تُرسل فارغة عند التوليد الحرّ).
     * @return النص الخام أو null إذا كانت المكتبة الأصلية غير متاحة/فشل الاستدعاء.
     */
    fun generate(
        modelPath: String,
        mmprojPath: String,
        systemPrompt: String,
        userPrompt: String,
        grammar: String = "",
        maxTokens: Int = 320,
        threads: Int = 4
    ): String? {
        if (!loaded) return null
        return runCatching {
            nativeGenerate(modelPath, mmprojPath, systemPrompt, userPrompt, grammar, maxTokens, threads)
        }.getOrNull()
    }

    /**
     * توليد حوارّي بأخذ عينات للمدرب الذكي (Phase 34): نص عربي حرّ من Gemma 4 E2B بنفس الجسر،
     * مع إيقاف عند نهاية الدور وتقليل حدّ التوليد تلقائياً إن طال الطلب. يعيد null عند أي فشل/نقص المكتبة.
     */
    fun generateChat(
        modelPath: String,
        mmprojPath: String,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 360,
        threads: Int = 4,
        temperature: Float = 0.6f,
        topP: Float = 0.9f,
        topK: Int = 40,
        seed: Long = System.currentTimeMillis()
    ): String? {
        if (!loaded) return null
        val raw = runCatching {
            nativeGenerateSampled(
                modelPath, mmprojPath, systemPrompt, userPrompt, "", maxTokens, threads,
                temperature, topP, topK, seed
            )
        }.getOrNull() ?: return null
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("{\"error\"")) return null
        return trimmed
    }

    fun release() {
        if (loaded) runCatching { nativeRelease() }
    }

    fun version(): String? = if (loaded) runCatching { nativeVersion() }.getOrNull() else null
}
