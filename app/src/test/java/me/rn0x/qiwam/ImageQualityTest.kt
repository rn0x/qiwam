package me.rn0x.qiwam

import me.rn0x.qiwam.ai.ImageQualityChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class ImageQualityTest {
    private fun synthetic(w: Int, h: Int, amplitude: Int, base: Int = 128): IntArray {
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val checker = ((x / 8 + y / 8) % 2) * amplitude
            out[y * w + x] = (base + checker + (amplitude * 0.3 * sin(x * 0.5 + y * 0.3)).toInt()).coerceIn(0, 255)
        }
        return out
    }

    @Test fun `sharp well lit image passes quality checks`() {
        val w = 256; val h = 256
        val q = ImageQualityChecker.analyzeGray(w, h, synthetic(w, h, 100, 128))
        assertTrue("جودة: $q", q.ok)
        assertTrue(q.blurVariance >= ImageQualityChecker.MIN_BLUR_VARIANCE)
        assertTrue(q.issuesAr.isEmpty())
        assertTrue(q.hintAr.isBlank())
    }

    @Test fun `blurred flat image is rejected with retry hint`() {
        val w = 256; val h = 256
        val flat = IntArray(w * h) { 130 }
        val q = ImageQualityChecker.analyzeGray(w, h, flat)
        assertFalse(q.ok)
        assertTrue(q.blurVariance < ImageQualityChecker.MIN_BLUR_VARIANCE)
        assertTrue(q.issuesAr.any { it.contains("غير واضحة") })
        assertTrue(q.hintAr.contains("أعد التقاط"))
    }

    @Test fun `dark overexposed and tiny images are flagged`() {
        val w = 200; val h = 200
        val dark = ImageQualityChecker.analyzeGray(w, h, IntArray(w * h) { 10 + (it % 3) })
        assertFalse(dark.ok)
        assertTrue(dark.issuesAr.any { it.contains("داكنة") })
        val bright = ImageQualityChecker.analyzeGray(w, h, IntArray(w * h) { 250 - (it % 3) })
        assertFalse(bright.ok)
        assertTrue(bright.issuesAr.any { it.contains("ساطعة") })
        val tiny = ImageQualityChecker.analyzeGray(32, 32, synthetic(32, 32, 100))
        assertFalse(tiny.ok)
        assertTrue(tiny.issuesAr.any { it.contains("دقة") })
    }
}
