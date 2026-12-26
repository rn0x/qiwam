package me.rn0x.qiwam.ai

/**
 * Phase 42 — جسر JNI إلى whisper.cpp v1.9.6 المحلي (تحويل الكلام العربي إلى نص دون إنترنت).
 * المكتبة الأصلية `libqiwam_whisper.so` مضمّنة لمعماريتي arm64-v8a (عام + dotprod) وx86_64 (المحاكي).
 * النموذج `ggml-small-q5_1.bin` يُنزَّل مرة واحدة عبر [SpeechModelManager] ثم يعمل دون اتصال.
 */
object WhisperBridge {

    /** هل يدعم المعالج Armv8.2+ dotprod/fp16 (نسخة أسرع)؟ */
    val hasDotProdFp16: Boolean by lazy {
        runCatching {
            val text = java.io.File("/proc/cpuinfo").takeIf { it.canRead() }?.readText().orEmpty()
            text.contains("asimddp") && (text.contains("fphp") || text.contains("asimdhp"))
        }.getOrDefault(false)
    }

    private val loadedLib: String = run {
        if (hasDotProdFp16) {
            val ok = runCatching { System.loadLibrary("qiwam_whisper_dotprod"); true }.getOrDefault(false)
            if (ok) return@run "qiwam_whisper_dotprod"
        }
        if (runCatching { System.loadLibrary("qiwam_whisper"); true }.getOrDefault(false)) "qiwam_whisper" else ""
    }
    private val loaded: Boolean = loadedLib.isNotEmpty()

    fun isAvailable(): Boolean = loaded

    /** اسم المكتبة الأصلية المحمّلة فعلاً (qiwam_whisper_dotprod أو qiwam_whisper أو فراغ). */
    fun loadedLibrary(): String = loadedLib

    private external fun nativeInit(modelPath: String): Long
    private external fun nativeTranscribe(handle: Long, pcm: FloatArray, language: String, prompt: String, threads: Int, maxTokens: Int): String
    private external fun nativeRelease(handle: Long)
    private external fun nativeVersion(): String

    /** برومبت عربي قصير يوجّه النموذج لمفردات الوجبات والكميات (يُمرّر كـinitial_prompt فقط). */
    const val DEFAULT_PROMPT =
        "وجبة: أرز، دجاج مشوي، خبز، بيض، حليب، تمر، لحم، سمك، سلطة، جبن، شوفان، موز، تفاح، بطاطس، معكرونة، زيت زيتون، زبادي، جرام."

    /**
     * 4 خيوط كحدّ أعلى: على المعالجات غير المتجانسة (big.LITTLE) تسبّب 6 خيوط في هذا المحرك
     * تنافساً حادّاً على الحواجز (قيس فعلياً: 4 خيوط ≈ 8.9 ث مقابل >200 ث مع 6 على هاتف الاختبار).
     */
    fun defaultThreads(): Int = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

    /** جلسة تحويل صوتي مفتوحة (تُغلق بعد الاستخدام لتحرير الذاكرة). */
    class Session internal constructor(private var handle: Long) : AutoCloseable {
        val isOpen: Boolean get() = handle != 0L

        /**
         * يحوّل PCM أحادي float 16kHz (قيم بين -1 و1) إلى نص عربي.
         * @return النص المنظّف أو null عند فشل المحرك.
         */
        fun transcribe(
            pcm: FloatArray,
            language: String = "ar",
            prompt: String = DEFAULT_PROMPT,
            threads: Int = defaultThreads(),
            maxTokens: Int = 128
        ): String? {
            val h = handle
            if (h == 0L || pcm.isEmpty()) return null
            val raw = runCatching { nativeTranscribe(h, pcm, language, prompt, threads, maxTokens) }.getOrNull() ?: return null
            return cleanTranscript(raw)
        }

        override fun close() {
            val h = handle
            if (h != 0L) {
                handle = 0L
                runCatching { nativeRelease(h) }
            }
        }
    }

    /** يفتح جلسة تحويل على ملف نموذج GGML — يعيد null إذا لم تتوفر المكتبة أو فشل التحميل. */
    fun open(modelPath: String): Session? {
        if (!loaded) return null
        val handle = runCatching { nativeInit(modelPath) }.getOrDefault(0L)
        return if (handle != 0L) Session(handle) else null
    }

    fun version(): String? = if (loaded) runCatching { nativeVersion() }.getOrNull() else null

    /** تنظيف مخرجات whisper: إزالة وسوم مثل [BLANK_AUDIO] والأقواس والمسافات الزائدة. */
    fun cleanTranscript(raw: String): String {
        var s = raw.replace(Regex("\\[[^\\]]*\\]"), " ")
            .replace(Regex("\\([^\\)]*\\)"), " ")
            .replace(Regex("[ \\t\\u00A0]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        // وسوم شائعة يخرجها النموذج على الصمت
        val junk = setOf("...", "..", ".", "-", "؟", "?", "شكرا", "شكراً", "Thank you", "Thank you.", "شكرًا")
        if (s in junk) return ""
        // إزالة تكرار العبارات القصيرة الملتصقة (حلقات النماذج الصغيرة)
        s = dedupeRepeats(s)
        return s
    }

    private fun dedupeRepeats(text: String): String {
        var words = text.split(' ').filter { it.isNotEmpty() }
        var changed = true
        var guard = 0
        while (changed && guard++ < 5) {
            changed = false
            val out = ArrayList<String>(words.size)
            var i = 0
            while (i < words.size) {
                var skipped = false
                for (len in 1..8) {
                    if (i + len * 2 <= words.size && words.subList(i, i + len) == words.subList(i + len, i + len * 2)) {
                        // تخطَّ التكرار واحتفظ بالنسخة الأولى
                        out.addAll(words.subList(i, i + len))
                        i += len * 2
                        changed = true
                        skipped = true
                        break
                    }
                }
                if (!skipped) {
                    out.add(words[i])
                    i++
                }
            }
            words = out
        }
        return words.joinToString(" ")
    }
}
