package me.rn0x.qiwam.domain.body

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * عدّاد خطوات تقديري من مقياس التسارع (للأجهزة التي لا تحتوي حساس خطوات مدمجاً):
 * - مرشّح تمرير منخفض لفصل الجاذبية عن الحركة.
 * - عتبة تكيّفية مع هيستيريسيس (عتبة عليا لاكتشاف الخطوة، وعتبة سفلى لإعادة التسليح) لرفض الاهتزاز والضجيج.
 * - حدّ أدنى للفاصل بين الخطوات (~260 مللي ثانية) يمنع احتساب الاهتزازات السريعة.
 * - خالص JVM وقابل للاختبار بإشارات تسارع اصطناعية.
 */
class StepPedometer(
    private val gravityAlpha: Float = 0.10f,
    private val minStepIntervalMs: Long = 260L,
    private val minThreshold: Float = 0.85f,
    private val maxThreshold: Float = 2.2f,
    private val resetThreshold: Float = 0.35f
) {
    private var gravity = 9.81f
    private var initialized = false
    private var inStep = false
    private var lastStepAtMs = 0L
    private var threshold = 1.15f

    fun reset() {
        gravity = 9.81f
        initialized = false
        inStep = false
        lastStepAtMs = 0L
        threshold = 1.15f
    }

    /** يعيد 1 عند اكتشاف خطوة، و0 لغير ذلك. الطابع الزمني بالمللي ثانية. */
    fun onSample(timestampMs: Long, x: Float, y: Float, z: Float): Int {
        val magnitude = sqrt(x * x + y * y + z * z)
        if (!magnitude.isFinite()) return 0
        if (!initialized) {
            // أول عيّنة تؤسس خط الجاذبية دون احتساب أي خطوة
            gravity = magnitude
            initialized = true
            lastStepAtMs = timestampMs
            return 0
        }
        gravity += (magnitude - gravity) * gravityAlpha
        val linear = magnitude - gravity
        val high = threshold.coerceIn(minThreshold, maxThreshold)
        if (!inStep) {
            val since = timestampMs - lastStepAtMs
            if (linear > high) {
                if (since >= minStepIntervalMs || lastStepAtMs == 0L) {
                    inStep = true
                    lastStepAtMs = timestampMs
                    // تكييف العتبة باتجاه ~55% من ذروة الخطوة (مقيّدة بين الحدّين)
                    val target = (linear * 0.55f).coerceIn(minThreshold, maxThreshold)
                    threshold += (target - threshold) * 0.15f
                    return 1
                }
                // ذروة سريعة جداً (رجفة/اهتزاز) — لا تُحتسب
            }
        } else if (linear < resetThreshold) {
            inStep = false
        }
        return 0
    }

    /** هل العيّنة الحالية ضمن حركة نشطة (للاستخدام التشخيصي فقط). */
    fun isInStep(): Boolean = inStep

    fun absLinear(linear: Float): Float = abs(linear)
}
