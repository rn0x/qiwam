package me.rn0x.qiwam.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import me.rn0x.qiwam.ui.components.FeatureOrb
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.PulsingHalo
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamLogo
import me.rn0x.qiwam.ui.theme.QiwamColors
import me.rn0x.qiwam.ui.theme.Tajawal
import kotlin.math.sin

private data class FeatureSlide(
    val icon: ImageVector,
    val title: String,
    val text: String,
    val color: Color,
    val chip: String
)

private val featureSlides = listOf(
    FeatureSlide(
        icon = Icons.Rounded.CameraAlt,
        title = "حلّل وجبتك بالصورة",
        text = "ذكاء رؤية محلي يتعرّف على الطبق والمكوّنات، يقدّر الوزن والسعرات — وأنت تعدّل بدقة.",
        color = Color(0xFF12B58C),
        chip = "Gemma 4 E2B + FoodSeg103"
    ),
    FeatureSlide(
        icon = Icons.Rounded.Restaurant,
        title = "خطة غذائية على مقاسك",
        text = "تراعي هدفك وسعراتك وعدد وجباتك — من المطبخ السعودي والعربي والعالمي، وتحديث تلقائي مع تقدمك.",
        color = Color(0xFFE3942B),
        chip = "خطة 7 أيام • 9,038 عنصراً"
    ),
    FeatureSlide(
        icon = Icons.Rounded.FitnessCenter,
        title = "تمارين منزلية وجيم",
        text = "خطط للمبتدئين والمحترفين مع شرح مصوّر، وتسجيل للأوزان والتكرارات ومؤقت راحة ذكي.",
        color = Color(0xFF3D9BE9),
        chip = "177 تمريناً • 8 برامج"
    ),
    FeatureSlide(
        icon = Icons.Rounded.GraphicEq,
        title = "مدرب ذكي صوتي دون إنترنت",
        text = "اكتب أو تحدّث بوصف وجبتك، واسأل المدرب الذكي — وكل شيء يعمل محلياً على جهازك بلا حسابات.",
        color = Color(0xFF8E7CF5),
        chip = "Whisper • خصوصية كاملة"
    )
)

private data class JourneyStop(val icon: ImageVector, val label: String)

private val journeyStops = listOf(
    JourneyStop(Icons.Rounded.Notifications, "الصلاحيات"),
    JourneyStop(Icons.Rounded.Person, "بياناتك"),
    JourneyStop(Icons.Rounded.TrackChanges, "هدفك"),
    JourneyStop(Icons.Rounded.WorkspacePremium, "نماذجك"),
    JourneyStop(Icons.Rounded.GraphicEq, "جاهز")
)

@Composable
fun OnboardingWelcomeStep() {
    val extra = QiwamColors.extra
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { WelcomeHeroCard() }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(extra.lime))
                    Text(
                        "اسحب لتتعرّف على ما ينتظرك",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text("قِوام في سطور", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                FeatureCarousel()
            }
        }
        item { JourneyPreview() }
    }
}

@Composable
private fun WelcomeHeroCard() {
    val extra = QiwamColors.extra
    val transition = rememberInfiniteTransition(label = "welcomeHero")
    val drift by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse),
        label = "heroDrift"
    )
    val shape = RoundedCornerShape(32.dp)
    Box(
        Modifier.fillMaxWidth().clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF14A582), Color(0xFF0B7059), Color(0xFF073D33)),
                    start = Offset.Zero,
                    end = Offset(900f, 1100f)
                )
            )
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // موجات وتوهّجات زخرفية تتحرك بهدوء
            val c1 = Offset(w * (0.90f - 0.10f * drift), h * (0.06f + 0.06f * drift))
            drawCircle(extra.lime.copy(alpha = 0.16f), radius = w * 0.42f, center = c1)
            drawCircle(extra.lime.copy(alpha = 0.07f), radius = w * 0.60f, center = c1)
            val c2 = Offset(w * (0.02f + 0.08f * drift), h * (0.94f - 0.05f * drift))
            drawCircle(Color(0xFF6BB8F5).copy(alpha = 0.12f), radius = w * 0.38f, center = c2)
            // نقاط متلألئة
            for (i in 0 until 12) {
                val x = w * (0.08f + 0.84f * ((i * 37) % 100) / 100f)
                val y = h * (0.10f + 0.82f * ((i * 53) % 100) / 100f)
                val tw = 0.45f + 0.55f * sin((drift * 6.28f) + i.toFloat())
                drawCircle(Color.White.copy(alpha = 0.16f * tw), radius = (1.4f + (i % 3) * 0.7f).dp.toPx(), center = Offset(x, y))
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PulsingHalo(Modifier.size(122.dp)) {
                QiwamLogo(size = 80.dp)
            }
            Text(
                "أهلاً بك في قِوام",
                color = Color.White, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold,
                fontSize = 27.sp, lineHeight = 35.sp, textAlign = TextAlign.Center
            )
            Text(
                "جسمك… في أفضل قِوام",
                color = extra.lime, fontFamily = Tajawal, fontWeight = FontWeight.Bold,
                fontSize = 16.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "رفيقك الذكي للّياقة والتغذية: يحلّل وجباتك، يخطّط لأكلك وتمرينك، ويتابع جسمك — محلياً وعلى جهازك.",
                color = Color.White.copy(alpha = 0.90f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium, lineHeight = 21.sp
            )
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.13f)).padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(Icons.Rounded.Lock, null, tint = extra.lime, modifier = Modifier.size(15.dp))
                Text(
                    "بياناتك تبقى على جهازك — بلا حسابات ولا تتبّع",
                    color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun FeatureCarousel() {
    val pagerState = rememberPagerState(pageCount = { featureSlides.size })
    LaunchedEffect(pagerState) {
        while (true) {
            delay(3800)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % featureSlides.size
                pagerState.animateScrollToPage(next)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().height(174.dp),
            pageSpacing = 12.dp
        ) { page ->
            val slide = featureSlides[page]
            QiwamCard(
                Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(14.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeatureOrb(icon = slide.icon, color = slide.color, size = 64.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(slide.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Box(
                                Modifier.clip(RoundedCornerShape(50)).background(slide.color.copy(alpha = 0.14f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(slide.chip, style = MaterialTheme.typography.labelSmall, color = slide.color, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                    Text(
                        slide.text, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            featureSlides.indices.forEach { i ->
                val selected = pagerState.currentPage == i
                val width by animateDpAsState(if (selected) 24.dp else 7.dp, tween(260), label = "dotWidth")
                Box(
                    Modifier.padding(horizontal = 3.dp).height(7.dp).width(width).clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f))
                )
            }
        }
    }
}

@Composable
private fun JourneyPreview() {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WorkspacePremium, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    Text("رحلة البداية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text("مرة واحدة فقط — ونكمل من حيث توقفت إن أغلقت التطبيق", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                journeyStops.forEachIndexed { index, stop ->
                    if (index > 0) {
                        Box(
                            Modifier.weight(0.6f).padding(top = 17.dp).height(2.dp).clip(CircleShape)
                                .background(extra.cardBorder)
                        )
                    }
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        IconBadge(
                            stop.icon, MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                            size = 36.dp, iconSize = 18.dp
                        )
                        Text(
                            stop.label, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    "قِوام أداة إرشادية وليست بديلاً عن استشارة طبيب أو أخصائي تغذية، خصوصاً مع الأمراض المزمنة أو الحمل.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                )
            }
        }
    }
}
