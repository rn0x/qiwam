package me.rn0x.qiwam.ai

import android.graphics.Bitmap
import kotlin.math.max

data class ImageAuthenticity(
    val looksIllustration: Boolean,
    val uniqueColors: Int,
    val dominantCoverage: Float,
    val flatFraction: Float,
    val hintAr: String = ""
)

/**
 * فحص حقيقية الصورة (L0-ب): يرفض الرسومات التوضيحية/الكارتونية/الصور الاصطناعية المسطحة
 * قبل تشغيل نموذج الرؤية، حتى لا تُنتج «نتيجة» لطبق غير حقيقي.
 * يعتمد على إحصاءات ألوان بسيطة على نسخة مصغّرة:
 * - عدد الألوان الفريدة بعد التكميم (الصور الحقيقية غنية بالألوان/الضوضاء، الرسوم قليلة جداً)
 * - تغطية أكثر 8 ألوان (الرسوم تغطيها مساحات مسطحة كبيرة)
 * - نسبة الأزواج المتجاورة المتطابقة تقريباً (سطوح مسطحة = رسم)
 * خالص الحساب وقابل للاختبار.
 */
object ImageAuthenticityChecker {

    const val MAX_SIDE = 160

    fun analyze(width: Int, height: Int, argb: IntArray): ImageAuthenticity {
        val n = width * height
        if (width < 4 || height < 4 || argb.size < n) {
            return ImageAuthenticity(false, 0, 0f, 0f)
        }
        // عدد الألوان الفريدة بعد تكميم 4 بت لكل قناة + أكثر 8 ألوان
        val counts = HashMap<Int, Int>(1024)
        val gray = IntArray(n)
        for (i in 0 until n) {
            val p = argb[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val key = (r shr 4 shl 8) or (g shr 4 shl 4) or (b shr 4)
            counts[key] = (counts[key] ?: 0) + 1
            gray[i] = ((299 * r + 587 * g + 114 * b) / 1000).coerceIn(0, 255)
        }
        val unique = counts.size
        val topCounts = counts.values.sortedDescending()
        val top8 = topCounts.take(8).sum().toFloat() / n
        // نسبة الحواف المسطحة (فرق سطوع ≤ 1 بين الجيران)
        var flat = 0
        var pairs = 0
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val v = gray[row + x]
                if (x + 1 < width) {
                    if (kotlin.math.abs(v - gray[row + x + 1]) <= 1) flat++
                    pairs++
                }
                if (y + 1 < height) {
                    if (kotlin.math.abs(v - gray[row + width + x]) <= 1) flat++
                    pairs++
                }
            }
        }
        val flatFraction = if (pairs > 0) flat.toFloat() / pairs else 0f
        val looksSynthetic =
            unique <= 110 ||
                (unique <= 180 && top8 >= 0.58f) ||
                (unique <= 420 && top8 >= 0.72f && flatFraction >= 0.50f)
        val hint = if (looksSynthetic) {
            "هذه الصورة تبدو رسمًا توضيحيًا أو غير حقيقية. صوّر الطبق الحقيقي بالكاميرا للحصول على تحليل موثوق."
        } else ""
        return ImageAuthenticity(looksSynthetic, unique, top8, flatFraction, hint)
    }

    /** يفحص Bitmap حقيقياً عبر تصغيره إلى ≤160px (سريع وقليل الذاكرة). */
    fun check(bitmap: Bitmap): ImageAuthenticity {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return ImageAuthenticity(false, 0, 0f, 0f)
        val scale = MAX_SIDE.toFloat() / max(w, h).toFloat()
        var scaled: Bitmap? = null
        return try {
            val sw = if (scale < 1f) (w * scale).toInt().coerceAtLeast(4) else w
            val sh = if (scale < 1f) (h * scale).toInt().coerceAtLeast(4) else h
            val src = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, sw, sh, true).also { scaled = it } else bitmap
            val pixels = IntArray(sw * sh)
            src.getPixels(pixels, 0, sw, 0, 0, sw, sh)
            analyze(sw, sh, pixels)
        } finally {
            runCatching { scaled?.recycle() }
        }
    }
}
