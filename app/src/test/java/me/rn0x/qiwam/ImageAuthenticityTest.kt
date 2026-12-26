package me.rn0x.qiwam

import me.rn0x.qiwam.ai.ImageAuthenticityChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageAuthenticityTest {

    /** رسم توضيحي مسطح: خلفية بلون واحد + أشكال ببضع كلمات لونية ثابتة. */
    private fun flatIllustration(w: Int = 160, h: Int = 160): IntArray {
        val bg = 0xFFC69A68.toInt()
        val plate = 0xFFF5F5EB.toInt()
        val rice = 0xFFE8D096.toInt()
        val chicken = 0xFF96603A.toInt()
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x - w / 2.0
            val dy = y - h / 2.0
            val r = kotlin.math.sqrt(dx * dx + dy * dy)
            out[y * w + x] = when {
                r < w * 0.42 && r > w * 0.34 -> 0xFFDDDDD2.toInt()
                r <= w * 0.34 -> plate
                x in (w * 0.42).toInt()..(w * 0.58).toInt() && y in (h * 0.35).toInt()..(h * 0.58).toInt() -> rice
                x in (w * 0.2).toInt()..(w * 0.36).toInt() && y in (h * 0.3).toInt()..(h * 0.46).toInt() -> chicken
                else -> bg
            }
        }
        return out
    }

    /** صورة فوتوغرافية تقريبية: تدرّجات + ضوضاء لونية خفيفة (ألوان فريدة كثيرة). */
    private fun photoLike(w: Int = 160, h: Int = 160): IntArray {
        val out = IntArray(w * h)
        var seed = 123456789L
        fun next(): Int {
            seed = (seed * 1103515245L + 12345L) and 0x7FFFFFFFL
            return (seed shr 16).toInt() and 0xFF
        }
        for (y in 0 until h) for (x in 0 until w) {
            val r = (80 + x * 100 / w + next() % 32).coerceIn(0, 255)
            val g = (60 + y * 100 / h + next() % 32).coerceIn(0, 255)
            val b = (40 + (x + y) * 60 / (w + h) + next() % 32).coerceIn(0, 255)
            out[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    @Test fun `flat cartoon illustration is rejected before any model call`() {
        val r = ImageAuthenticityChecker.analyze(160, 160, flatIllustration())
        assertTrue("يجب رفض الرسم التوضيحي: $r", r.looksIllustration)
        assertTrue(r.hintAr.contains("رسم"))
        assertTrue(r.uniqueColors <= 110)
    }

    @Test fun `photo like image with many colors and texture passes`() {
        val r = ImageAuthenticityChecker.analyze(160, 160, photoLike())
        assertFalse("يجب قبول صورة بألوان وضوضاء طبيعية: $r", r.looksIllustration)
        assertTrue(r.uniqueColors > 180)
    }
}
