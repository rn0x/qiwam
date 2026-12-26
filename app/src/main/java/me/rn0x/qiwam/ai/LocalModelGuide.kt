package me.rn0x.qiwam.ai

/**
 * الدليل التعريفي الموحّد لنماذج الذكاء المحلي في «قِوام» (المرحلة 47):
 * يعرض كل نموذج كوحدة واحدة مفهومة (وليس ملفات متناثرة)، مع توضيح:
 * - هل هو مدمج داخل التطبيق أم يُنزَّل مرة واحدة؟
 * - ما المزايا التي يُفعّلها؟
 * - ترخيصه ومصدره ومتطلباته.
 *
 * خالص JVM وقابل للاختبار (تُختبر اتساقه مع مانيفست النماذج في `LocalModelGuideTest`).
 */
data class LocalModelGuide(
    /** معرّف ثابت للواجهة والاختبارات. */
    val id: String,
    val titleAr: String,
    val vendorAr: String,
    val licenseAr: String,
    val sizeLabelAr: String,
    /** مدمج داخل APK (يُجهَّز محلياً دون إنترنت). */
    val bundled: Boolean,
    val summaryAr: String,
    /** المزايا المرتبطة به داخل التطبيق. */
    val enablesAr: List<String>,
    val requirementsAr: String,
    val sourceAr: String,
    /** أنواع الملفات في مانيفست النماذج التي تُجمَّع تحت هذا النموذج (فارغ = يُدار خارج المانيفست). */
    val manifestKinds: List<String>
)

object LocalModelCatalog {
    const val ID_GEMMA = "gemma"
    const val ID_FOODSEG = "foodseg"
    const val ID_WHISPER = "whisper"

    val GEMMA = LocalModelGuide(
        id = ID_GEMMA,
        titleAr = "Gemma 4 E2B — فهم صور الطعام والنصوص",
        vendorAr = "Google",
        licenseAr = "Apache-2.0",
        sizeLabelAr = "3.91 GB",
        bundled = false,
        summaryAr = "نموذج رؤية ولغة محلي (QAT Q4_0 + مشفّر بصري mmproj Q8_0) يفهم صورة الطعام والوصف العربي " +
            "ويقترح أسماء المكوّنات والمكوّنات المحتملة — وكل رقم غذائي يُحسب من قاعدة الغذاء.",
        enablesAr = listOf(
            "تحليل صور الوجبات وتعرّف المكوّنات",
            "فهم أدق لوصف الوجبة نصاً",
            "المدرب الذكي بردود Gemma المحلية",
            "اقتراحات هجينة للخطة الغذائية"
        ),
        requirementsAr = "ذاكرة 6GB فأكثر (يُنصح 8GB) • arm64-v8a أو x86_64 • مساحة حرة 3.91GB • عبر حِزَم متجر جوجل بلاي أو التنزيل المباشر ومراياه",
        sourceAr = "Hugging Face — google/gemma-4-E2B-it-qat-q4_0-gguf + ggml-org/gemma-4-E2B-it-GGUF",
        manifestKinds = listOf("vlm_llm", "vlm_mmproj")
    )

    val FOODSEG = LocalModelGuide(
        id = ID_FOODSEG,
        titleAr = "FoodSeg103 — تقسيم مناطق الطعام",
        vendorAr = "FoodSeg103",
        licenseAr = "MIT",
        sizeLabelAr = "27.6 MB",
        bundled = true,
        summaryAr = "نموذج DeepLabV3+ ResNet50 بمعايرة int8 (104 أصناف) يحدد مناطق الطعام في الصورة " +
            "ويساهم في تقدير الكميات ومطابقة المكوّنات — مدمج داخل التطبيق ويعمل فور أول تشغيل دون إنترنت.",
        enablesAr = listOf(
            "تقسيم مناطق الطعام تلقائياً في الصورة",
            "تحسين تقدير كميات المكوّنات"
        ),
        requirementsAr = "مدمج داخل التطبيق — لا يحتاج تنزيلاً ولا مساحة إضافية",
        sourceAr = "mawiie/foodseg103-deeplabv3plus-resnet50",
        manifestKinds = listOf("segmentation")
    )

    val WHISPER = LocalModelGuide(
        id = ID_WHISPER,
        titleAr = "Whisper Small — تحويل الصوت إلى نص",
        vendorAr = "OpenAI / ggerganov whisper.cpp",
        licenseAr = "MIT",
        sizeLabelAr = "190 MB",
        bundled = false,
        summaryAr = "نموذج ggml-small-q5_1 يدعم العربية: يسجّل وصف وجبتك صوتياً ثم يحوّله إلى نص على جهازك " +
            "ليُحلَّل من قاعدة الغذاء — اختياري بالكامل، ويمكنك كتابة الوصف نصاً بدلاً عنه.",
        enablesAr = listOf("إدخال وصف الوجبة بالصوت"),
        requirementsAr = "مساحة حرة 190MB • يُجهَّز عبر حِزَم متجر جوجل بلاي أو التنزيل المباشر ومراياه • يعمل دون إنترنت بعد التجهيز",
        sourceAr = "Hugging Face — ggerganov/whisper.cpp",
        manifestKinds = emptyList()
    )

    val all: List<LocalModelGuide> = listOf(GEMMA, FOODSEG, WHISPER)

    /** مزايا تعمل دائماً دون أي تنزيل (مدمجة في التطبيق). */
    val alwaysAvailableAr: List<String> = listOf(
        "الإدخال اليدوي للوجبات والبحث في 9,038 عنصراً غذائياً",
        "حساب السعرات والماكروز حتمياً من قاعدة الغذاء",
        "الخطة الغذائية الأسبوعية وجداول الوجبات الجاهزة",
        "مكتبة 177 تمريناً و8 خطط تدريب والمدرب المعرفي المحلي",
        "تتبّع الوزن والماء والخطوات والتقارير وبطاقات المشاركة"
    )

    /** النموذج الذي يملك الملف المحدد في مانيفست النماذج (أو null للملفات غير المذكورة). */
    fun byKind(kind: String): LocalModelGuide? = all.firstOrNull { kind in it.manifestKinds }

    fun byId(id: String): LocalModelGuide? = all.firstOrNull { it.id == id }
}
