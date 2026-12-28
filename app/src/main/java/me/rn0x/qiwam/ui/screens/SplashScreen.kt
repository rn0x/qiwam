package me.rn0x.qiwam.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import me.rn0x.qiwam.ui.components.QiwamLogo
import me.rn0x.qiwam.ui.theme.Tajawal
import kotlin.math.roundToInt

/** مدة شاشة البداية (تتزامن معها حركة شريط التقدّم في SplashScreen). */
const val SPLASH_DURATION_MS = 1900L

@Composable
fun SplashScreen(durationMs: Long = SPLASH_DURATION_MS) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(80); visible = true }
    val scale by animateFloatAsState(if (visible) 1f else 0.82f, tween(700), label = "logoScale")
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(700), label = "logoAlpha")
    // تقدّم حقيقي من 0% إلى 100% مرة واحدة يتزامن مع مدة شاشة البداية (لا يرتد للخلف ولا يعيد نفسه)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(durationMs) {
        delay(60)
        progress.animateTo(
            1f,
            tween(durationMillis = (durationMs - 120L).coerceAtLeast(200L).toInt(), easing = FastOutSlowInEasing)
        )
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF11A582), Color(0xFF0A715B), Color(0xFF063E34), Color(0xFF04241F)),
                start = Offset.Zero, end = Offset(1200f, 2400f)
            )
        )
    ) {
        // دوائر ونبض زخرفي
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color(0xFFC7F36B).copy(alpha = 0.13f), radius = size.width * 0.55f, center = Offset(size.width * 1.02f, size.height * 0.08f))
            drawCircle(Color.White.copy(alpha = 0.06f), radius = size.width * 0.38f, center = Offset(size.width * 0.05f, size.height * 0.30f))
            drawCircle(Color.White.copy(alpha = 0.05f), radius = size.width * 0.5f, center = Offset(size.width * 0.75f, size.height * 0.92f))
            drawCircle(Color(0xFFC7F36B).copy(alpha = 0.10f), radius = size.width * 0.22f, center = Offset(size.width * 0.12f, size.height * 0.86f))
            // شبكة نقاط
            for (r in 0..4) for (c in 0..4) {
                drawCircle(Color.White.copy(alpha = 0.12f), radius = 2.2.dp.toPx(), center = Offset(size.width - 36.dp.toPx() - c * 22.dp.toPx(), 140.dp.toPx() + r * 22.dp.toPx()))
            }
        }

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.7f))
            Box(Modifier.scale(scale).alpha(alpha)) {
                QiwamLogo(size = 126.dp)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "قِوام", color = Color.White, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold,
                fontSize = 62.sp, lineHeight = 70.sp, modifier = Modifier.alpha(alpha)
            )
            Text(
                "QIWAM", color = Color(0xFFC7F36B), fontFamily = Tajawal, fontWeight = FontWeight.Bold,
                fontSize = 16.sp, letterSpacing = 7.sp, modifier = Modifier.alpha(alpha)
            )
            Spacer(Modifier.height(18.dp))
            // خط نبض
            Canvas(Modifier.width(170.dp).height(22.dp).alpha(alpha)) {
                val w = size.width; val h = size.height; val mid = h / 2f
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, mid); lineTo(w * 0.26f, mid); lineTo(w * 0.34f, mid - h * 0.34f)
                    lineTo(w * 0.42f, mid + h * 0.3f); lineTo(w * 0.50f, mid - h * 0.18f)
                    lineTo(w * 0.58f, mid); lineTo(w, mid)
                }
                drawPath(path, Color(0xFFC7F36B), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "جسمك… في أفضل قِوام", color = Color.White.copy(alpha = 0.94f), fontFamily = Tajawal,
                fontWeight = FontWeight.Medium, fontSize = 22.sp, textAlign = TextAlign.Center,
                modifier = Modifier.alpha(alpha)
            )
            Spacer(Modifier.height(26.dp))
            Row(
                Modifier.background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ذكاء اصطناعي محلي", color = Color.White, fontFamily = Tajawal, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("•", color = Color(0xFFC7F36B), fontSize = 13.sp)
                Text("خصوصية كاملة", color = Color.White, fontFamily = Tajawal, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("•", color = Color(0xFFC7F36B), fontSize = 13.sp)
                Text("دون إنترنت", color = Color.White, fontFamily = Tajawal, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.weight(1f))
            val shownProgress = progress.value.coerceIn(0f, 1f)
            Column(Modifier.width(220.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "جارٍ تجهيز تجربتك المحلية",
                        color = Color.White.copy(alpha = 0.80f), fontFamily = Tajawal,
                        fontSize = 12.sp, fontWeight = FontWeight.Medium
                    )
                    Text(
                        "${(shownProgress * 100).roundToInt()}%",
                        color = Color(0xFFC7F36B), fontFamily = Tajawal,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                // مسار الشريط + تعبئة متدرجة تكبر من البداية إلى النهاية مرة واحدة فقط
                Box(
                    Modifier.fillMaxWidth().height(6.dp)
                        .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                ) {
                    Box(
                        Modifier.fillMaxWidth(shownProgress).height(6.dp)
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFFC7F36B), Color(0xFFE9FFB0))),
                                RoundedCornerShape(50)
                            )
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "الإصدار ${me.rn0x.qiwam.BuildConfig.VERSION_NAME}  •  محلي بالكامل",
                color = Color.White.copy(alpha = 0.62f), fontFamily = Tajawal, fontSize = 12.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
