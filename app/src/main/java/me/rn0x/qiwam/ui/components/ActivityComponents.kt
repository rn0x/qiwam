package me.rn0x.qiwam.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * مخطط أعمدة تفاعلي (RTL):
 * - يعرض القيم من الأحدث (يسار) إلى الأقدم (يمين) بترتيب محاذٍ لصف التسميات.
 * - الضغط على أي عمود يحدّد اليوم (onSelect) وتُبرَز قيمته في بطاقة التفاصيل أسفل المخطط.
 * - الأعمدة التي حققت الهدف تتدرّج باللون الليموني/الزُمردي مع خط هدف متقطّع.
 * - تنمو الأعمدة بحركة سلسة عند تغيّر البيانات.
 */
@Composable
fun InteractiveBarChart(
    values: List<Float>,
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    highlightColor: Color = MaterialTheme.colorScheme.tertiary,
    goal: Float? = null,
    achievedFlags: List<Boolean>? = null,
    goalLineColor: Color = highlightColor
) {
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val key = remember(values, goal) { values.fold(17) { acc, v -> acc * 31 + v.toRawBits() } + (goal?.toRawBits() ?: 0) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(key) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
    }
    val count = values.size
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().weight(1f).pointerInput(count) {
                detectTapGestures { offset ->
                    if (values.isEmpty()) return@detectTapGestures
                    val slot = size.width.toFloat() / values.size
                    val idx = ((size.width - offset.x) / slot).toInt().coerceIn(0, values.lastIndex)
                    onSelect(idx)
                }
            }
        ) {
            if (values.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val n = values.size
            val slot = w / n
            val maxV = max(values.maxOrNull() ?: 1f, goal ?: 0f).coerceAtLeast(1f) * 1.18f
            val barW = min(slot * 0.5f, 26.dp.toPx())
            // خطوط إرشادية أفقية متقطّعة
            for (i in 1..3) {
                val y = h * (1f - i / 4f)
                drawLine(
                    textColor.copy(alpha = 0.10f), Offset(0f, y), Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f))
                )
            }
            // خط الهدف
            if (goal != null && goal > 0f) {
                val gy = h * (1f - goal / maxV)
                drawLine(
                    goalLineColor.copy(alpha = 0.85f), Offset(0f, gy), Offset(w, gy),
                    strokeWidth = 1.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                )
            }
            val anim = grow.value
            values.forEachIndexed { i, v ->
                val cx = w - slot * i - slot / 2f
                val selected = i == selectedIndex
                val achieved = achievedFlags?.getOrNull(i) ?: (goal != null && goal > 0f && v >= goal)
                if (v <= 0f) {
                    drawRoundRect(
                        color = color.copy(alpha = 0.18f),
                        topLeft = Offset(cx - barW / 2f, h - 3.dp.toPx()),
                        size = Size(barW, 3.dp.toPx()),
                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                    )
                    return@forEachIndexed
                }
                val bh = ((v / maxV) * h * anim).coerceAtLeast(4.dp.toPx() * anim.coerceAtLeast(0.25f))
                val top = (h - bh).coerceAtLeast(0f)
                val barColor = if (achieved) highlightColor else color
                if (selected) {
                    val pad = 3.dp.toPx()
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.20f),
                        topLeft = Offset(cx - barW / 2f - pad, (top - pad).coerceAtLeast(0f)),
                        size = Size(barW + pad * 2f, (bh + pad).coerceAtMost(h)),
                        cornerRadius = CornerRadius(barW / 2f + pad, barW / 2f + pad)
                    )
                }
                val brush = when {
                    achieved && selected -> Brush.verticalGradient(listOf(highlightColor, color.copy(alpha = 0.92f)))
                    achieved -> Brush.verticalGradient(listOf(highlightColor.copy(alpha = 0.95f), color.copy(alpha = 0.78f)))
                    selected -> Brush.verticalGradient(listOf(color, color.copy(alpha = 0.72f)))
                    else -> Brush.verticalGradient(listOf(color.copy(alpha = 0.80f), color.copy(alpha = 0.42f)))
                }
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(cx - barW / 2f, top),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
                if (selected) {
                    drawCircle(
                        color = highlightColor,
                        radius = 3.2.dp.toPx(),
                        center = Offset(cx, (top - 8.dp.toPx()).coerceAtLeast(3.5.dp.toPx()))
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, label ->
                val selected = i == selectedIndex
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) color else textColor,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}
