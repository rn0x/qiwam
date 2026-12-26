package me.rn0x.qiwam.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.rn0x.qiwam.ui.theme.QiwamColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * خلفية رحلة التهيئة (المرحلة 52): توهّجات زمردية/ليمونية/مائية تتحرك ببطء خلف المحتوى
 * مع شبكة نقاط خفيفة — تعطي إحساساً حيّاً واحترافياً دون تشتيت أو استهلاك كبير.
 */
@Composable
fun OnboardingBackdrop(modifier: Modifier = Modifier) {
    val extra = QiwamColors.extra
    val primary = MaterialTheme.colorScheme.primary
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dot = MaterialTheme.colorScheme.onBackground
    val transition = rememberInfiniteTransition(label = "onboardingBackdrop")
    val t by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse),
        label = "backdropDrift"
    )
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val glow = if (dark) 0.24f else 0.13f

        val c1 = Offset(w * (0.88f - 0.16f * t), h * (0.06f + 0.05f * t))
        drawCircle(
            brush = Brush.radialGradient(listOf(primary.copy(alpha = glow), Color.Transparent), center = c1, radius = w * 0.95f),
            radius = w * 0.95f, center = c1
        )
        val c2 = Offset(w * (0.04f + 0.18f * t), h * (0.40f - 0.06f * t))
        drawCircle(
            brush = Brush.radialGradient(listOf(extra.lime.copy(alpha = glow * 0.55f), Color.Transparent), center = c2, radius = w * 0.80f),
            radius = w * 0.80f, center = c2
        )
        val c3 = Offset(w * (0.74f - 0.10f * t), h * (0.93f - 0.05f * t))
        drawCircle(
            brush = Brush.radialGradient(listOf(extra.water.copy(alpha = glow * 0.50f), Color.Transparent), center = c3, radius = w * 0.85f),
            radius = w * 0.85f, center = c3
        )

        val dotAlpha = if (dark) 0.07f else 0.05f
        for (r in 0..5) for (c in 0..3) {
            drawCircle(
                color = dot.copy(alpha = dotAlpha),
                radius = 1.7.dp.toPx(),
                center = Offset(w - 26.dp.toPx() - c * 19.dp.toPx(), 104.dp.toPx() + r * 19.dp.toPx())
            )
        }
        for (r in 0..3) for (c in 0..2) {
            drawCircle(
                color = dot.copy(alpha = dotAlpha * 0.8f),
                radius = 1.5.dp.toPx(),
                center = Offset(24.dp.toPx() + c * 19.dp.toPx(), h - 118.dp.toPx() - r * 19.dp.toPx())
            )
        }
    }
}

/** هالة نابضة ناعمة خلف الشعار أو الأيقونات البطولية. */
@Composable
fun PulsingHalo(
    modifier: Modifier = Modifier,
    color: Color = QiwamColors.extra.lime,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "pulsingHalo")
    val p by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2300, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "haloPulse"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val maxR = size.minDimension * 0.5f
            val r = maxR * (0.62f + 0.38f * p)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(color.copy(alpha = 0.30f * (1f - p)), Color.Transparent),
                    center = center, radius = r
                ),
                radius = r, center = center
            )
            drawCircle(
                color = color.copy(alpha = 0.20f * (1f - p) + 0.03f),
                radius = maxR * (0.56f + 0.10f * p),
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
        content()
    }
}

/** حلقة تقدّم متدرّجة متوهّجة مع نقطة نهاية نابضة — تُستخدم لتقدّم تجهيز النماذج. */
@Composable
fun GlowRingProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    accent: Color = QiwamColors.extra.lime,
    trackColor: Color = color.copy(alpha = 0.15f),
    strokeWidth: Dp = 11.dp,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(750, easing = FastOutSlowInEasing),
        label = "glowRingProgress"
    )
    val transition = rememberInfiniteTransition(label = "glowRingPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.78f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ringPulse"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (animated > 0.001f) {
                val brush = Brush.sweepGradient(listOf(color, accent, color))
                drawArc(
                    brush = brush, startAngle = -90f, sweepAngle = 360f * animated, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize, alpha = 0.30f,
                    style = Stroke(width = stroke * 2.1f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = brush, startAngle = -90f, sweepAngle = 360f * animated, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                if (animated < 0.998f) {
                    val ang = Math.toRadians((-90f + 360f * animated).toDouble())
                    val r = arcSize.width / 2f
                    val cx = size.width / 2f + (r * cos(ang)).toFloat()
                    val cy = size.height / 2f + (r * sin(ang)).toFloat()
                    drawCircle(accent.copy(alpha = 0.32f * pulse), radius = stroke * 1.6f, center = Offset(cx, cy))
                    drawCircle(Color.White, radius = stroke * 0.36f, center = Offset(cx, cy))
                }
            }
        }
        content()
    }
}

/** دخول لطيف مع حركة انزلاق وشفافية لأي عنصر في شاشات التهيئة. */
@Composable
fun RevealOnEnter(modifier: Modifier = Modifier, delayMs: Int = 0, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMs > 0) delay(delayMs.toLong())
        shown = true
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(420), label = "revealAlpha")
    val ty by animateFloatAsState(if (shown) 0f else 22f, tween(500, easing = FastOutSlowInEasing), label = "revealSlide")
    Box(modifier.graphicsLayer { this.alpha = alpha; translationY = ty }) { content() }
}

/** شريط احتفالي خفيف (كونفيتي) يظهر خلف بطاقة الجاهزية في خطوة الإنهاء. */
@Composable
fun ConfettiLayer(
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(
        Color(0xFFC7F36B), Color(0xFF12B58C), Color(0xFFFFD166), Color(0xFF6BB8F5), Color(0xFFFF8FA3)
    )
) {
    val transition = rememberInfiniteTransition(label = "confetti")
    val t by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "confettiFall"
    )
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        for (i in 0 until 26) {
            val seed = i * 7919
            val x0 = ((seed % 100) / 100f) * w
            val start = ((seed / 100 % 100) / 100f)
            // إزاحة دورية لكل جسيم حتى يظل الاحتفال ممتلئاً في كل لحظة
            val local = (t + start) % 1f
            if (local <= 0.03f || local >= 0.97f) continue
            val y = -24.dp.toPx() + local * (h + 48.dp.toPx())
            val x = (x0 + sin((local * 6f + i).toDouble()).toFloat() * 20.dp.toPx()).coerceIn(4.dp.toPx(), w - 4.dp.toPx())
            val alpha = (if (local < 0.12f) local / 0.12f else ((1f - local) / 0.28f).coerceAtMost(1f)).coerceIn(0f, 1f)
            val c = colors[i % colors.size].copy(alpha = alpha * 0.8f)
            if (i % 3 == 0) {
                drawCircle(c, radius = 2.6.dp.toPx(), center = Offset(x, y))
            } else {
                val angle = (local * 360f * (1 + i % 3) + i * 37f) % 360f
                rotate(angle, pivot = Offset(x, y)) {
                    drawRoundRect(
                        color = c,
                        topLeft = Offset(x - 4.5.dp.toPx(), y - 2.2.dp.toPx()),
                        size = Size(9.dp.toPx(), 4.4.dp.toPx()),
                        cornerRadius = CornerRadius(1.6.dp.toPx())
                    )
                }
            }
        }
    }
}

/** كرة أيقونة متوهّجة تدور حولها حلقة متدرّجة — لشرائح الاستقبال التفاعلية. */
@Composable
fun FeatureOrb(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 108.dp) {
    val extra = QiwamColors.extra
    val transition = rememberInfiniteTransition(label = "featureOrb")
    val angle by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbSpin"
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val inset = stroke
            rotate(angle) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, color.copy(alpha = 0.85f), extra.lime, Color.Transparent)),
                    startAngle = 0f, sweepAngle = 300f, useCenter = false,
                    topLeft = Offset(inset, inset), size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0.08f), Color.Transparent),
                    center = center, radius = this.size.minDimension * 0.5f
                ),
                radius = this.size.minDimension * 0.5f, center = center
            )
        }
        Box(
            Modifier.size(size * 0.62f).clip(CircleShape)
                .background(Brush.linearGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.62f), extra.heroEnd.copy(alpha = 0.9f)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.31f))
        }
    }
}
