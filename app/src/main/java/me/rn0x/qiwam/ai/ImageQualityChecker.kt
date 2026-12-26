package me.rn0x.qiwam.ai

import android.graphics.Bitmap

data class ImageQuality(
    val ok: Boolean,
    val blurVariance: Double,
    val brightness: Double,
    val issuesAr: List<String>,
    val hintAr: String
)

/**
 * L0 — فحص جودة الصورة قبل إرسالها للنموذج: الحدة (تباين لابلاسيان على تدرّج رمادي)، الإضاءة، والدقة.
 * خالص الحساب (يعمل على مصفوفة رمادية) وقابل للاختبار دون أندرويد.
 */
object ImageQualityChecker {

    const val MIN_BLUR_VARIANCE = 16.0
    const val MIN_BRIGHTNESS = 32.0
    const val MAX_BRIGHTNESS = 238.0
    const val MIN_DIMENSION = 120

    fun analyzeGray(width: Int, height: Int, gray: IntArray): ImageQuality {
        val issues = ArrayList<String>()
        if (width < MIN_DIMENSION || height < MIN_DIMENSION) {
            issues.add("دقة الصورة منخفضة جداً (${width}×${height})")
        }
        var sum = 0.0
        for (g in gray) sum += g
        val brightness = if (gray.isEmpty()) 0.0 else sum / gray.size
        if (brightness < MIN_BRIGHTNESS) issues.add("الصورة داكنة جداً")
        if (brightness > MAX_BRIGHTNESS) issues.add("الصورة ساطعة جداً (إضاءة زائدة)")
        // لابلاسيان 4-جوار على البكسلات الداخلية
        var lapSum = 0.0
        var lapSq = 0.0
        var count = 0
        if (width >= 3 && height >= 3) {
            for (y in 1 until height - 1) {
                val row = y * width
                for (x in 1 until width - 1) {
                    val i = row + x
                    val lap = 4.0 * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - width] - gray[i + width]
                    lapSum += lap
                    lapSq += lap * lap
                    count++
                }
            }
        }
        val mean = if (count > 0) lapSum / count else 0.0
        val variance = if (count > 0) (lapSq / count - mean * mean).coerceAtLeast(0.0) else 0.0
        if (count > 0 && variance < MIN_BLUR_VARIANCE) issues.add("الصورة غير واضحة (مهزوزة أو خارج التركيز)")
        val ok = issues.isEmpty()
        val hint = if (ok) "" else "أعد التقاط الصورة بثبات وبإضاءة جيدة، من الأعلى مع إظهار الطبق كاملاً. " + issues.joinToString("، ")
        return ImageQuality(ok, variance, brightness, issues, hint)
    }

    /** يفحص Bitmap حقيقياً عبر تصغيره إلى 128 بكسل رمادية (سريع وقليل الذاكرة). */
    fun check(bitmap: Bitmap): ImageQuality {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return ImageQuality(false, 0.0, 0.0, listOf("صورة فارغة"), "اختر صورة واضحة للطبق.")
        // 256px: يحافظ على نسبة الأبعاد مع بقاء الضلع الأقصر ≥120px للصور الاعتيادية (4:3 و16:9)
        val maxDim = 256
        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
        var scaled: Bitmap? = null
        return try {
            val sw = if (scale < 1f) (w * scale).toInt().coerceAtLeast(3) else w
            val sh = if (scale < 1f) (h * scale).toInt().coerceAtLeast(3) else h
            val src = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, sw, sh, true).also { scaled = it } else bitmap
            val pixels = IntArray(sw * sh)
            src.getPixels(pixels, 0, sw, 0, 0, sw, sh)
            val gray = IntArray(sw * sh) { i ->
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                (0.299 * r + 0.587 * g + 0.114 * b).toInt().coerceIn(0, 255)
            }
            analyzeGray(sw, sh, gray)
        } finally {
            runCatching { scaled?.recycle() }
        }
    }
}
