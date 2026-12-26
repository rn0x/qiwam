package me.rn0x.qiwam

import me.rn0x.qiwam.domain.body.StepPedometer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class StepPedometerTest {

    /** يمشي بعدد خطوات بتردد معيّن (هرتز) وسعة تسارع (م/ث²) ويعيد ما اكتشفه العدّاد. */
    private fun walk(steps: Int, cadenceHz: Double, amplitude: Double, dtMs: Long = 50L): Int {
        val p = StepPedometer()
        val start = 1_000_000L
        var detected = p.onSample(start, 0f, 0f, 9.81f)
        val totalMs = ((steps / cadenceHz) * 1000.0).toLong() + 600L
        var now = 0L
        while (now <= totalMs) {
            val seconds = now / 1000.0
            val z = (9.81 + amplitude * sin(2.0 * PI * cadenceHz * seconds)).toFloat()
            detected += p.onSample(start + now, 0f, 0f, z)
            now += dtMs
        }
        return detected
    }

    /** خطوات بفواصل زمنية غير منتظمة (نبضات نصف جيبية بارتفاع 320 مللي) — أقرب للمشي الواقعي. */
    private fun irregularWalk(intervalsMs: List<Long>, amplitude: Double = 2.6, dtMs: Long = 40L): Int {
        val p = StepPedometer()
        val start = 1_000_000L
        var detected = p.onSample(start, 0f, 0f, 9.81f)
        val stepTimes = ArrayList<Long>()
        var acc = 1000L
        for (iv in intervalsMs) {
            stepTimes.add(start + acc)
            acc += iv
        }
        val end = acc + 900L
        var now = 0L
        while (now <= end) {
            val abs = start + now
            var z = 9.81
            for (st in stepTimes) {
                val rel = abs - st
                if (rel in 0..320) z += (amplitude * sin(PI * rel / 320.0)).toFloat()
            }
            detected += p.onSample(abs, 0f, 0f, z.toFloat())
            now += dtMs
        }
        return detected
    }

    @Test fun `normal walking at 2 Hz counts nearly every step`() {
        val count = walk(steps = 100, cadenceHz = 2.0, amplitude = 2.6)
        assertTrue("count=$count", count in 92..101)
    }

    @Test fun `gentle walking with low amplitude still counts`() {
        val count = walk(steps = 60, cadenceHz = 1.6, amplitude = 1.8)
        assertTrue("count=$count", count in 54..62)
    }

    @Test fun `slow walking at 11 Hz counts`() {
        val count = walk(steps = 30, cadenceHz = 1.1, amplitude = 2.4)
        assertTrue("count=$count", count in 26..32)
    }

    @Test fun `brisk walking at 26 Hz counts`() {
        val count = walk(steps = 80, cadenceHz = 2.6, amplitude = 2.8)
        assertTrue("count=$count", count in 72..83)
    }

    @Test fun `still phone with sensor noise counts nothing`() {
        val p = StepPedometer()
        val start = 1_000_000L
        var detected = p.onSample(start, 0f, 0f, 9.81f)
        var now = 0L
        while (now <= 30_000L) {
            val t = now / 1000.0
            val z = (9.81 + 0.08 * sin(2 * PI * 7.0 * t) + 0.05 * sin(2 * PI * 0.3 * t)).toFloat()
            detected += p.onSample(start + now, 0f, 0f, z)
            now += 50L
        }
        assertEquals(0, detected)
    }

    @Test fun `small high frequency vibration is rejected`() {
        val p = StepPedometer()
        val start = 1_000_000L
        var detected = p.onSample(start, 0f, 0f, 9.81f)
        var now = 0L
        while (now <= 15_000L) {
            val t = now / 1000.0
            val z = (9.81 + 0.5 * sin(2 * PI * 8.0 * t)).toFloat()
            detected += p.onSample(start + now, 0f, 0f, z)
            now += 33L
        }
        assertEquals(0, detected)
    }

    @Test fun `slow tilt changes gravity without counting steps`() {
        val p = StepPedometer()
        val start = 1_000_000L
        var detected = p.onSample(start, 0f, 0f, 9.81f)
        var now = 0L
        while (now <= 20_000L) {
            val t = now / 1000.0
            val z = (9.81 + 0.25 * sin(2 * PI * 0.5 * t)).toFloat()
            detected += p.onSample(start + now, 0f, 0f, z)
            now += 50L
        }
        assertEquals(0, detected)
    }

    @Test fun `irregular cadence counts each real step`() {
        val pattern = listOf(400L, 520L, 640L, 380L, 700L, 460L)
        val intervals = (0 until 80).map { pattern[it % pattern.size] }
        val count = irregularWalk(intervals)
        assertTrue("count=$count", count in 72..82)
    }

    @Test fun `two walks separated by rest count only walking parts`() {
        val intervals = (0 until 30).map { 500L } + listOf(12_000L) + (0 until 25).map { 520L }
        val count = irregularWalk(intervals)
        assertTrue("count=$count", count in 48..58)
    }

    @Test fun `reset clears state and first sample acts as baseline`() {
        val p = StepPedometer()
        walk(20, 2.0, 2.6)
        p.reset()
        // عيّنة ثابتة عالية (خط أساس) لا تُحتسب
        assertEquals(0, p.onSample(1_000_000L, 0f, 0f, 9.81f))
        var detected = 0
        var now = 0L
        val start = 1_000_000L
        while (now <= 10_000L) {
            val t = now / 1000.0
            detected += p.onSample(start + now, 0f, 0f, (9.81 + 2.5 * sin(2 * PI * 2.0 * t)).toFloat())
            now += 50L
        }
        assertTrue("count=$detected", detected in 16..22)
    }

    @Test fun `invalid samples are ignored safely`() {
        val p = StepPedometer()
        assertEquals(0, p.onSample(1000L, Float.NaN, 0f, 9.81f))
        assertEquals(0, p.onSample(1050L, 0f, 0f, Float.POSITIVE_INFINITY))
        assertEquals(0, p.onSample(1100L, 0f, 0f, 9.81f))
    }
}
