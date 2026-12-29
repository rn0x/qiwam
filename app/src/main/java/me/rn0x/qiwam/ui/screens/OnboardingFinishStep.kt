package me.rn0x.qiwam.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.model.NutritionPlan
import me.rn0x.qiwam.domain.model.UserProfile
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import me.rn0x.qiwam.domain.onboarding.SetupDraft
import me.rn0x.qiwam.ui.components.ConfettiLayer
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PulsingHalo
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.theme.QiwamColors
import me.rn0x.qiwam.ui.theme.Tajawal
import kotlin.math.abs

/** الخطوة 6: الجاهزية — احتفال خفيف + ملخص الإعداد + معاينة الخطة التقديرية. */
@Composable
fun OnboardingFinishStep(
    profile: UserProfile?,
    draft: SetupDraft,
    gemmaSupported: Boolean,
    modelsReady: Boolean = true
) {
    val extra = QiwamColors.extra
    val p = profile ?: draft.toProfileOrNull()
    val savedName = p?.name.orEmpty()
    val plan = remember(p) { p?.let { NutritionCalculator.calculate(it) } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { FinishHeroCard(name = p?.name.orEmpty(), modelsReady = modelsReady) }

        item {
            QiwamCard(
                Modifier.fillMaxWidth(),
                containerColor = extra.softSurface,
                border = false,
                contentPadding = PaddingValues(14.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("كل شيء في مكانه", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    ChecklistRow(if (savedName.isNotBlank()) "ملفك الشخصي محفوظ — $savedName" else "ملفك الشخصي محفوظ")
                    ChecklistRow("الصلاحيات: اخترت ما يناسبك — ويمكنك تعديلها في أي وقت من الإعدادات")
                    if (modelsReady) {
                        ChecklistRow(
                            if (gemmaSupported) "النماذج المحلية جاهزة: Gemma 4 E2B + FoodSeg103 + Whisper"
                            else "النماذج المحلية جاهزة: FoodSeg103 + Whisper (Gemma يحتاج جهازاً بذاكرة 6GB فأكثر)"
                        )
                    } else {
                        ChecklistRow(
                            "تجهيز النماذج المحلية يكمل في الخلفية — استخدم قِوام الآن وتابع التقدّم والمتبقي من المؤشر العائم أعلى الشاشة.",
                            done = false
                        )
                    }
                }
            }
        }

        if (plan != null) {
            item { PlanPreviewCard(plan = plan) }
        }

        item {
            InfoBanner(
                "قِوام أداة إرشادية وليست بديلاً عن استشارة طبيب أو أخصائي تغذية، خصوصاً مع الأمراض المزمنة أو الحمل. يمكنك تعديل بياناتك في أي وقت من الإعدادات.",
                icon = Icons.Rounded.Shield,
                container = extra.softSurface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FinishHeroCard(name: String, modelsReady: Boolean) {
    val extra = QiwamColors.extra
    val transition = rememberInfiniteTransition(label = "finishHero")
    val drift by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Reverse),
        label = "finishDrift"
    )
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier.fillMaxWidth().height(250.dp).clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF12A582), Color(0xFF0B7059), Color(0xFF073D33)),
                    start = Offset.Zero, end = Offset(900f, 900f)
                )
            )
    ) {
        Box(
            Modifier.align(Alignment.TopStart).size(170.dp).clip(CircleShape)
                .background(extra.lime.copy(alpha = 0.10f + 0.06f * drift))
        )
        Box(
            Modifier.align(Alignment.BottomEnd).size(150.dp).clip(CircleShape)
                .background(Color(0xFF6BB8F5).copy(alpha = 0.10f))
        )
        ConfettiLayer(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            PulsingHalo(Modifier.size(104.dp)) {
                Box(
                    Modifier.size(74.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = extra.lime, modifier = Modifier.size(40.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (name.isBlank()) "جاهز للانطلاق!" else "جاهز للانطلاق يا $name!",
                color = Color.White, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp, lineHeight = 31.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(5.dp))
            Text(
                if (modelsReady) "أكملت إعداد قِوام — خطتك الغذائية وذكاؤك المحلي جاهزان للعمل دون إنترنت."
                else "أكملت إعداد قِوام — خطتك الغذائية جاهزة الآن، وذكاؤك المحلي يكمل تجهيزه في الخلفية.",
                color = Color.White.copy(alpha = 0.90f), style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center, lineHeight = 20.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    if (modelsReady) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                    null, tint = extra.lime, modifier = Modifier.size(15.dp)
                )
                Text(
                    if (modelsReady) "الإعداد مكتمل • يعمل دون إنترنت" else "الإعداد مكتمل • التنزيل يكمل في الخلفية",
                    color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ChecklistRow(text: String, done: Boolean = true) {
    val tint = if (done) QiwamColors.extra.success else MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload, null, tint = tint, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), lineHeight = 19.sp)
    }
}

// ============================================================
// بطاقة «خطتك التقديرية» — نسخة محسّنة لخطوة الجاهزية
// ============================================================

@Composable
fun PlanPreviewCard(plan: NutritionPlan) {
    val extra = QiwamColors.extra
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val deltaText = when {
        // calorieDelta = TDEE - target: الموجب عجز حراري (خسارة)، السالب فائض (زيادة)
        plan.calorieDelta > 0 -> "عجز ${Fmt.int(plan.calorieDelta)} سعرة/يوم"
        plan.calorieDelta < 0 -> "فائض ${Fmt.int(abs(plan.calorieDelta))} سعرة/يوم"
        else -> "توازن حراري"
    }
    val deltaColor = when {
        plan.calorieDelta > 0 -> extra.success
        plan.calorieDelta < 0 -> extra.water
        else -> extra.protein
    }
    QiwamCard(
        Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false,
        contentPadding = PaddingValues(16.dp), shape = RoundedCornerShape(28.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.AutoGraph, MaterialTheme.colorScheme.primary, extra.lime.copy(alpha = 0.30f), size = 40.dp, iconSize = 21.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("خطتك التقديرية", style = MaterialTheme.typography.titleMedium, color = onSurface, fontWeight = FontWeight.ExtraBold)
                    Text("تتقدّم تلقائياً مع بياناتك", style = MaterialTheme.typography.labelSmall, color = muted)
                }
                Box(Modifier.clip(RoundedCornerShape(50)).background(extra.lime.copy(alpha = 0.32f)).padding(horizontal = 10.dp, vertical = 5.dp)) {
                    Text(plan.effectiveGoal.label, style = MaterialTheme.typography.labelSmall, color = onSurface, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconBadge(Icons.Rounded.LocalFireDepartment, extra.calorie, extra.calorie.copy(alpha = 0.16f), size = 46.dp, iconSize = 24.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("السعرات اليومية المستهدفة", style = MaterialTheme.typography.labelSmall, color = muted)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Fmt.int(plan.targetCalories), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), color = onSurface)
                        Spacer(Modifier.width(5.dp))
                        Text("سعرة / يوم", style = MaterialTheme.typography.labelMedium, color = muted, modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
                Box(Modifier.clip(RoundedCornerShape(50)).background(deltaColor.copy(alpha = 0.13f)).padding(horizontal = 9.dp, vertical = 5.dp)) {
                    Text(deltaText, style = MaterialTheme.typography.labelSmall, color = deltaColor, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MacroTile("بروتين", plan.proteinG, extra.protein, Modifier.weight(1f))
                MacroTile("كارب", plan.carbsG, extra.carbs, Modifier.weight(1f))
                MacroTile("دهون", plan.fatG, extra.fat, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanInfoTile(Icons.Rounded.WaterDrop, "الماء اليومي", "${Fmt.int(plan.waterMl)} مل", extra.water, Modifier.weight(1f))
                PlanInfoTile(Icons.Rounded.MonitorWeight, "كتلة الجسم", "${Fmt.double(plan.bmi, 1)} · ${plan.bmiLabel}", extra.protein, Modifier.weight(1f))
            }
            Text(
                "قيم تقديرية محسوبة من بياناتك؛ عند تغيّر وزنك أو نشاطك تتحدّث الخطة تلقائياً.",
                style = MaterialTheme.typography.labelSmall, color = muted, lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun MacroTile(label: String, grams: Int, color: Color, modifier: Modifier = Modifier) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 10.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(label, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$grams", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = onSurface)
            Spacer(Modifier.width(3.dp))
            Text("غ", style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.padding(bottom = 3.dp))
        }
        Box(Modifier.width(24.dp).height(3.dp).clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
private fun PlanInfoTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconBadge(icon, color, color.copy(alpha = 0.16f), size = 32.dp, iconSize = 17.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
