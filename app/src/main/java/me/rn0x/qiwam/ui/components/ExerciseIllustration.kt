package me.rn0x.qiwam.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import me.rn0x.qiwam.ui.theme.QiwamColors

/**
 * رسوم توضيحية متجهية (Canvas) لحركات التمارين — 12 نمطاً أنثروبومتروياً مبسطاً
 * تُرسم محلياً دون صور خارجية، مع أسهم حركة توضح اتجاه الأداء.
 */
@Composable
fun ExerciseIllustration(illustrationKey: String, modifier: Modifier = Modifier, aspectRatio: Float = 1.55f) {
    val extra = QiwamColors.extra
    val primary = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val bg = extra.softSurface
    val ink = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    Canvas(modifier = modifier.aspectRatio(aspectRatio)) {
        val s = minOf(size.width, size.height)
        val ox = (size.width - s) / 2f
        val oy = (size.height - s) / 2f
        drawRoundRect(bg, size = size, cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()))
        // دوائر خلفية زخرفية
        drawCircle(primary.copy(alpha = 0.07f), radius = s * 0.33f, center = Offset(ox + s * 0.82f, oy + s * 0.20f))
        drawCircle(extra.lime.copy(alpha = 0.16f), radius = s * 0.2f, center = Offset(ox + s * 0.16f, oy + s * 0.84f))

        fun p(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
        val body = Stroke(width = s * 0.052f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thin = Stroke(width = s * 0.036f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val limb = s * 0.05f
        val accent = Stroke(width = s * 0.026f, cap = StrokeCap.Round)
        fun head(x: Float, y: Float, r: Float = 0.062f) { drawCircle(ink, radius = s * r, center = p(x, y)) }
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = ink, w: Float = limb) =
            drawLine(color, p(x1, y1), p(x2, y2), strokeWidth = w, cap = StrokeCap.Round)
        fun arrow(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = extra.calorie) {
            drawLine(color, p(x1, y1), p(x2, y2), strokeWidth = s * 0.026f, cap = StrokeCap.Round)
            val dx = x2 - x1; val dy = y2 - y1
            val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val ux = dx / len; val uy = dy / len
            val px = -uy; val py = ux
            val bob = 0.045f
            drawLine(color, p(x2, y2), p(x2 - ux * bob + px * bob * 0.7f, y2 - uy * bob + py * bob * 0.7f), strokeWidth = s * 0.026f, cap = StrokeCap.Round)
            drawLine(color, p(x2, y2), p(x2 - ux * bob - px * bob * 0.7f, y2 - uy * bob - py * bob * 0.7f), strokeWidth = s * 0.026f, cap = StrokeCap.Round)
        }
        fun ground(y: Float = 0.84f) = drawLine(ink.copy(alpha = 0.16f), p(0.08f, y), p(0.92f, y), strokeWidth = s * 0.014f, cap = StrokeCap.Round)
        fun dumbbell(x: Float, y: Float, horizontal: Boolean = true, color: Color = primary) {
            if (horizontal) {
                drawLine(color, p(x - 0.055f, y), p(x + 0.055f, y), strokeWidth = s * 0.045f, cap = StrokeCap.Round)
                drawLine(ink, p(x - 0.065f, y - 0.03f), p(x - 0.065f, y + 0.03f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
                drawLine(ink, p(x + 0.065f, y - 0.03f), p(x + 0.065f, y + 0.03f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
            } else {
                drawLine(color, p(x, y - 0.05f), p(x, y + 0.05f), strokeWidth = s * 0.045f, cap = StrokeCap.Round)
                drawLine(ink, p(x - 0.03f, y - 0.06f), p(x + 0.03f, y - 0.06f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
                drawLine(ink, p(x - 0.03f, y + 0.06f), p(x + 0.03f, y + 0.06f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
            }
        }

        when (illustrationKey) {
            "pushup" -> {
                ground(0.80f)
                line(0.24f, 0.74f, 0.42f, 0.56f); line(0.42f, 0.56f, 0.62f, 0.55f)
                head(0.71f, 0.49f)
                line(0.60f, 0.56f, 0.62f, 0.76f); line(0.62f, 0.76f, 0.70f, 0.78f)
                line(0.24f, 0.74f, 0.20f, 0.80f)
                arrow(0.76f, 0.42f, 0.76f, 0.58f)
            }
            "plank" -> {
                ground(0.80f)
                line(0.24f, 0.76f, 0.43f, 0.58f); line(0.43f, 0.58f, 0.63f, 0.58f)
                head(0.72f, 0.52f)
                line(0.61f, 0.59f, 0.62f, 0.78f); line(0.62f, 0.78f, 0.70f, 0.80f)
                line(0.22f, 0.80f, 0.24f, 0.76f)
                drawLine(primary.copy(alpha = 0.6f), p(0.26f, 0.52f), p(0.70f, 0.52f), strokeWidth = s * 0.02f, cap = StrokeCap.Round, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            }
            "squat" -> {
                ground(0.84f)
                head(0.50f, 0.25f)
                line(0.50f, 0.32f, 0.48f, 0.54f)
                line(0.48f, 0.54f, 0.33f, 0.64f); line(0.33f, 0.64f, 0.36f, 0.82f)
                line(0.48f, 0.54f, 0.65f, 0.64f); line(0.65f, 0.64f, 0.62f, 0.82f)
                line(0.50f, 0.36f, 0.70f, 0.42f); line(0.50f, 0.36f, 0.30f, 0.42f)
                line(0.36f, 0.82f, 0.42f, 0.84f); line(0.62f, 0.82f, 0.56f, 0.84f)
                arrow(0.80f, 0.40f, 0.80f, 0.60f)
                drawCircle(primary.copy(alpha = 0.22f), radius = s * 0.16f, center = p(0.50f, 0.62f), style = Stroke(s * 0.018f))
            }
            "lunge" -> {
                ground(0.84f)
                head(0.52f, 0.22f)
                line(0.52f, 0.29f, 0.50f, 0.50f)
                line(0.50f, 0.50f, 0.68f, 0.58f); line(0.68f, 0.58f, 0.68f, 0.82f)
                line(0.50f, 0.50f, 0.34f, 0.70f); line(0.34f, 0.70f, 0.22f, 0.80f)
                line(0.52f, 0.34f, 0.66f, 0.44f); line(0.52f, 0.34f, 0.38f, 0.42f)
                arrow(0.84f, 0.42f, 0.84f, 0.62f)
            }
            "deadlift" -> {
                ground(0.84f)
                head(0.68f, 0.28f)
                line(0.66f, 0.34f, 0.48f, 0.48f) // torso bent
                line(0.48f, 0.48f, 0.42f, 0.66f); line(0.42f, 0.66f, 0.44f, 0.83f)
                line(0.48f, 0.48f, 0.58f, 0.62f); line(0.58f, 0.62f, 0.56f, 0.83f)
                line(0.62f, 0.38f, 0.54f, 0.62f); line(0.54f, 0.62f, 0.46f, 0.68f)
                drawLine(primary, p(0.34f, 0.68f), p(0.68f, 0.68f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
                drawCircle(ink, s * 0.065f, p(0.35f, 0.68f)); drawCircle(ink, s * 0.065f, p(0.67f, 0.68f))
                drawCircle(primary, s * 0.035f, p(0.35f, 0.68f)); drawCircle(primary, s * 0.035f, p(0.67f, 0.68f))
                arrow(0.82f, 0.66f, 0.82f, 0.44f)
            }
            "row" -> {
                ground(0.84f)
                head(0.68f, 0.26f)
                line(0.66f, 0.32f, 0.46f, 0.46f)
                line(0.46f, 0.46f, 0.38f, 0.64f); line(0.38f, 0.64f, 0.38f, 0.83f)
                line(0.46f, 0.46f, 0.56f, 0.62f); line(0.56f, 0.62f, 0.54f, 0.83f)
                line(0.62f, 0.38f, 0.56f, 0.56f); line(0.56f, 0.56f, 0.48f, 0.48f)
                dumbbell(0.47f, 0.48f, horizontal = true)
                arrow(0.32f, 0.58f, 0.32f, 0.42f)
            }
            "pullup" -> {
                // بار أفقي
                drawLine(primary, p(0.20f, 0.16f), p(0.80f, 0.16f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
                drawLine(primary.copy(alpha = 0.5f), p(0.24f, 0.16f), p(0.24f, 0.28f), strokeWidth = s * 0.028f, cap = StrokeCap.Round)
                drawLine(primary.copy(alpha = 0.5f), p(0.76f, 0.16f), p(0.76f, 0.28f), strokeWidth = s * 0.028f, cap = StrokeCap.Round)
                head(0.50f, 0.42f)
                line(0.50f, 0.49f, 0.50f, 0.68f)
                line(0.50f, 0.52f, 0.36f, 0.42f); line(0.36f, 0.42f, 0.34f, 0.17f)
                line(0.50f, 0.52f, 0.64f, 0.42f); line(0.64f, 0.42f, 0.66f, 0.17f)
                line(0.50f, 0.68f, 0.42f, 0.82f); line(0.42f, 0.82f, 0.44f, 0.94f)
                line(0.50f, 0.68f, 0.58f, 0.82f); line(0.58f, 0.82f, 0.56f, 0.94f)
                arrow(0.82f, 0.62f, 0.82f, 0.36f)
            }
            "crunch" -> {
                ground(0.84f)
                line(0.22f, 0.80f, 0.42f, 0.80f); line(0.42f, 0.80f, 0.50f, 0.64f)
                line(0.50f, 0.64f, 0.42f, 0.48f); line(0.42f, 0.48f, 0.54f, 0.40f)
                head(0.60f, 0.36f)
                line(0.56f, 0.42f, 0.60f, 0.34f)
                line(0.50f, 0.64f, 0.44f, 0.62f)
                arrow(0.28f, 0.62f, 0.42f, 0.48f)
                drawCircle(primary.copy(alpha = 0.2f), radius = s * 0.15f, center = p(0.56f, 0.60f), style = Stroke(s * 0.018f))
            }
            "glute_bridge" -> {
                ground(0.84f)
                line(0.20f, 0.80f, 0.44f, 0.80f)
                line(0.44f, 0.80f, 0.50f, 0.60f); line(0.50f, 0.60f, 0.66f, 0.80f)
                head(0.28f, 0.72f, 0.055f)
                line(0.34f, 0.72f, 0.48f, 0.62f)
                line(0.46f, 0.62f, 0.40f, 0.78f)
                arrow(0.62f, 0.68f, 0.62f, 0.50f)
                drawCircle(extra.calorie.copy(alpha = 0.18f), radius = s * 0.15f, center = p(0.56f, 0.66f))
            }
            "bicep_curl" -> {
                ground(0.84f)
                head(0.50f, 0.21f)
                line(0.50f, 0.28f, 0.50f, 0.56f)
                line(0.50f, 0.56f, 0.42f, 0.82f); line(0.50f, 0.56f, 0.58f, 0.82f)
                line(0.42f, 0.82f, 0.38f, 0.84f); line(0.58f, 0.82f, 0.62f, 0.84f)
                line(0.50f, 0.34f, 0.67f, 0.44f); line(0.67f, 0.44f, 0.56f, 0.34f)
                line(0.50f, 0.34f, 0.33f, 0.44f); line(0.33f, 0.44f, 0.44f, 0.34f)
                dumbbell(0.55f, 0.33f, horizontal = false); dumbbell(0.45f, 0.33f, horizontal = false)
                arrow(0.74f, 0.56f, 0.74f, 0.38f)
                drawArc(
                    color = extra.lime, startAngle = -70f, sweepAngle = 90f, useCenter = false,
                    topLeft = p(0.63f, 0.48f) - Offset(s * 0.12f, s * 0.12f), size = Size(s * 0.24f, s * 0.24f), style = accent
                )
            }
            "shoulder_press" -> {
                ground(0.84f)
                head(0.50f, 0.36f)
                line(0.50f, 0.43f, 0.50f, 0.62f)
                line(0.50f, 0.62f, 0.42f, 0.84f); line(0.50f, 0.62f, 0.58f, 0.84f)
                line(0.50f, 0.47f, 0.34f, 0.34f); line(0.34f, 0.34f, 0.34f, 0.18f)
                line(0.50f, 0.47f, 0.66f, 0.34f); line(0.66f, 0.34f, 0.66f, 0.18f)
                dumbbell(0.34f, 0.16f, horizontal = true); dumbbell(0.66f, 0.16f, horizontal = true)
                arrow(0.84f, 0.46f, 0.84f, 0.26f)
            }
            "lateral_raise" -> {
                ground(0.84f)
                head(0.50f, 0.25f)
                line(0.50f, 0.32f, 0.50f, 0.58f)
                line(0.50f, 0.58f, 0.42f, 0.84f); line(0.50f, 0.58f, 0.58f, 0.84f)
                line(0.50f, 0.38f, 0.28f, 0.38f); line(0.50f, 0.38f, 0.72f, 0.38f)
                dumbbell(0.24f, 0.38f, horizontal = false); dumbbell(0.76f, 0.38f, horizontal = false)
                arrow(0.18f, 0.62f, 0.22f, 0.44f); arrow(0.82f, 0.62f, 0.78f, 0.44f)
            }
            "triceps_extension" -> {
                ground(0.84f)
                head(0.50f, 0.32f)
                line(0.50f, 0.39f, 0.50f, 0.62f)
                line(0.50f, 0.62f, 0.42f, 0.84f); line(0.50f, 0.62f, 0.58f, 0.84f)
                line(0.50f, 0.44f, 0.66f, 0.30f); line(0.66f, 0.30f, 0.58f, 0.16f)
                line(0.50f, 0.44f, 0.34f, 0.30f); line(0.34f, 0.30f, 0.42f, 0.16f)
                dumbbell(0.50f, 0.14f, horizontal = true)
                arrow(0.78f, 0.22f, 0.78f, 0.38f)
            }
            "jumping_jack" -> {
                ground(0.86f)
                head(0.50f, 0.24f)
                line(0.50f, 0.31f, 0.50f, 0.58f)
                line(0.50f, 0.58f, 0.32f, 0.80f); line(0.50f, 0.58f, 0.68f, 0.80f)
                line(0.50f, 0.37f, 0.28f, 0.22f); line(0.50f, 0.37f, 0.72f, 0.22f)
                drawCircle(extra.lime.copy(alpha = 0.5f), radius = s * 0.035f, center = p(0.24f, 0.20f))
                drawCircle(extra.lime.copy(alpha = 0.5f), radius = s * 0.035f, center = p(0.76f, 0.20f))
                arrow(0.18f, 0.52f, 0.12f, 0.34f); arrow(0.82f, 0.52f, 0.88f, 0.34f)
            }
            "running" -> {
                ground(0.86f)
                head(0.56f, 0.22f)
                line(0.56f, 0.29f, 0.48f, 0.52f)
                line(0.48f, 0.52f, 0.66f, 0.64f); line(0.66f, 0.64f, 0.60f, 0.82f)
                line(0.48f, 0.52f, 0.30f, 0.62f); line(0.30f, 0.62f, 0.22f, 0.76f)
                line(0.54f, 0.36f, 0.70f, 0.44f); line(0.70f, 0.44f, 0.62f, 0.34f)
                line(0.54f, 0.36f, 0.38f, 0.42f); line(0.38f, 0.42f, 0.30f, 0.52f)
                drawLine(extra.calorie.copy(alpha = 0.6f), p(0.08f, 0.50f), p(0.20f, 0.50f), strokeWidth = s * 0.02f, cap = StrokeCap.Round)
                drawLine(extra.calorie.copy(alpha = 0.4f), p(0.10f, 0.58f), p(0.18f, 0.58f), strokeWidth = s * 0.02f, cap = StrokeCap.Round)
            }
            "calf_raise" -> {
                ground(0.86f)
                head(0.50f, 0.22f)
                line(0.50f, 0.29f, 0.50f, 0.58f)
                line(0.50f, 0.58f, 0.43f, 0.82f); line(0.43f, 0.82f, 0.42f, 0.86f)
                line(0.50f, 0.58f, 0.57f, 0.82f); line(0.57f, 0.82f, 0.58f, 0.86f)
                line(0.50f, 0.36f, 0.66f, 0.32f); line(0.66f, 0.32f, 0.72f, 0.26f)
                line(0.50f, 0.36f, 0.34f, 0.32f); line(0.34f, 0.32f, 0.28f, 0.26f)
                arrow(0.80f, 0.72f, 0.80f, 0.52f)
            }
            "stretching" -> {
                ground(0.84f)
                head(0.70f, 0.38f)
                line(0.66f, 0.44f, 0.52f, 0.58f)
                line(0.52f, 0.58f, 0.20f, 0.68f); line(0.20f, 0.68f, 0.16f, 0.72f)
                line(0.52f, 0.58f, 0.54f, 0.78f); line(0.54f, 0.78f, 0.68f, 0.80f)
                line(0.62f, 0.48f, 0.36f, 0.64f)
                drawLine(extra.lime.copy(alpha = 0.6f), p(0.22f, 0.86f), p(0.76f, 0.86f), strokeWidth = s * 0.035f, cap = StrokeCap.Round)
                arrow(0.30f, 0.48f, 0.46f, 0.56f)
            }
            else -> {
                ground(0.84f)
                head(0.50f, 0.24f); line(0.50f, 0.31f, 0.50f, 0.58f)
                line(0.50f, 0.58f, 0.40f, 0.84f); line(0.50f, 0.58f, 0.60f, 0.84f)
                line(0.50f, 0.36f, 0.34f, 0.48f); line(0.50f, 0.36f, 0.66f, 0.48f)
                dumbbell(0.32f, 0.50f, false); dumbbell(0.68f, 0.50f, false)
            }
        }
    }
}
