package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.Routes
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.body.ActivityGoals
import me.rn0x.qiwam.domain.body.BodyAnalytics
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.MiniLineChart
import me.rn0x.qiwam.ui.components.RingProgress
import me.rn0x.qiwam.ui.components.SectionTitle
import me.rn0x.qiwam.ui.theme.QiwamColors
import me.rn0x.qiwam.ui.theme.Tajawal
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun HomeScreen(vm: QiwamViewModel, onNavigate: (String) -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val todayMeals by vm.todayMeals.collectAsStateWithLifecycle()
    val todayWater by vm.todayWater.collectAsStateWithLifecycle()
    val todayWaterGoal by vm.todayWaterGoal.collectAsStateWithLifecycle()
    val todayActivity by vm.todayActivity.collectAsStateWithLifecycle()
    val bodyMetrics by vm.bodyMetrics.collectAsStateWithLifecycle()
    val forecast by vm.forecast.collectAsStateWithLifecycle()
    val workoutLogs by vm.workoutLogs.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val dietPlan by vm.dietPlan.collectAsStateWithLifecycle()
    val gamification by vm.gamification.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val p = profile
    val nutritionPlan = plan
    if (p == null || nutritionPlan == null) {
        return
    }
    val extra = QiwamColors.extra
    val today = LocalDate.now()
    val consumed = todayMeals.sumOf { it.calories }.roundToInt()
    val protein = todayMeals.sumOf { it.protein }
    val carbs = todayMeals.sumOf { it.carbs }
    val fat = todayMeals.sumOf { it.fat }
    val remaining = nutritionPlan.targetCalories - consumed
    val calorieProgress = (consumed.toFloat() / nutritionPlan.targetCalories.coerceAtLeast(1)).coerceIn(0f, 1.25f)
    val waterMl = todayWater.sumOf { it.amountMl }
    val effectiveWaterGoal = todayWaterGoal.coerceAtLeast(1)
    val waterProgress = (waterMl.toFloat() / effectiveWaterGoal).coerceIn(0f, 1f)
    val steps = todayActivity.steps
    val stepGoal = ActivityGoals.normalizeGoal(settings.stepGoal)
    val stepsProgress = (steps.toFloat() / stepGoal).coerceIn(0f, 1f)
    val activitySummary = BodyAnalytics.activitySummary(steps, p.heightCm, p.weightKg)
    val burnedKcal = todayActivity.caloriesBurned.takeIf { it > 0 } ?: activitySummary.caloriesBurned
    val distanceKm = todayActivity.distanceKm.takeIf { it > 0.0 } ?: activitySummary.distanceKm
    val activeMinutes = todayActivity.activeMinutes.takeIf { it > 0 } ?: activitySummary.activeMinutes
    val remainingSteps = (stepGoal - steps).coerceAtLeast(0)

    val weightPoints = bodyMetrics.mapNotNull { m -> m.weightKg?.let { w -> me.rn0x.qiwam.core.util.DateKeys.parse(m.date)?.let { it to w } } }
        .groupBy { it.first }.map { it.value.last() }.sortedBy { it.first }
    val currentWeight = weightPoints.lastOrNull()?.second ?: p.weightKg
    val startWeight = weightPoints.firstOrNull()?.second ?: currentWeight
    val weightProgress: Float = if (kotlin.math.abs(startWeight - p.targetWeightKg) < 0.1) 1f else {
        (1.0 - kotlin.math.abs(currentWeight - p.targetWeightKg) / kotlin.math.abs(startWeight - p.targetWeightKg)).coerceIn(0.0, 1.0).toFloat()
    }
    val g = gamification
    val hour = LocalTime.now().hour
    val tip = remember(consumed, waterMl, steps, protein.roundToInt(), hour, effectiveWaterGoal) {
        homeTip(consumed, nutritionPlan.targetCalories, protein, nutritionPlan.proteinG, waterMl, effectiveWaterGoal, steps)
    }
    val recommendedPlan = remember(plans, p.workoutPlace, p.goal, p.activityLevel) { pickPlan(plans, p.workoutPlace, p.activityLevel.name, p.goal.name) }
    val todayLogs = workoutLogs.filter { it.date == today.toString() }
    val planDay0 = dietPlan?.days?.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 92.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ===== الترحيب =====
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(Fmt.greeting(p.name, hour), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text("${ArabicDates.full(today)}  •  ${nutritionPlan.effectiveGoal.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // ===== لافتة إكمال تنزيل نماذج التحليل (لاحقاً / إعداد غير مكتمل) =====
        if (!settings.setupCompleted) {
            item {
                Surface(
                    onClick = { onNavigate(Routes.SETUP) },
                    shape = RoundedCornerShape(20.dp),
                    color = extra.warning.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Psychology, null, tint = extra.warning, modifier = Modifier.size(22.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("أكمل إعداد التحليل الذكي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("نزّل نماذج التحليل المحلي مرة واحدة لتعمل ميزة تحليل الصور دون إنترنت. اضغط لإكمال التنزيل.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = extra.warning)
                    }
                }
            }
        }

        // ===== بطاقة السعرات الرئيسية (مدمجة) =====
        item {
            val heroShape = RoundedCornerShape(28.dp)
            Box(
                Modifier.fillMaxWidth().clip(heroShape)
                    .background(
                        Brush.linearGradient(
                            listOf(extra.heroStart, Color(0xFF0B7A64), extra.heroEnd),
                            start = androidx.compose.ui.geometry.Offset.Zero,
                            end = androidx.compose.ui.geometry.Offset(1000f, 600f)
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.12f), heroShape)
            ) {
                // توهّجان زخرفيان ناعمان لا يزيدان ارتفاع البطاقة
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = (-50).dp)
                        .size(150.dp).clip(CircleShape).background(extra.lime.copy(alpha = 0.12f))
                )
                Box(
                    Modifier.align(Alignment.BottomStart).offset(x = (-44).dp, y = 54.dp)
                        .size(130.dp).clip(CircleShape).background(extra.water.copy(alpha = 0.13f))
                )
                Column(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // حلقة المتبقي المدمجة مع هالة خارجية ناعمة
                        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(104.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.07f)))
                            Box(Modifier.size(94.dp).clip(CircleShape).background(extra.heroEnd.copy(alpha = 0.55f)))
                            RingProgress(
                                progress = calorieProgress, modifier = Modifier.size(96.dp),
                                color = extra.lime, trackColor = Color.White.copy(alpha = 0.16f), strokeWidth = 10.dp
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(if (remaining >= 0) "المتبقي" else "تجاوزت", color = Color.White.copy(alpha = 0.80f), fontSize = 10.sp, fontFamily = Tajawal)
                                    Text(Fmt.int(kotlin.math.abs(remaining)), color = Color.White, fontSize = 22.sp, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, lineHeight = 25.sp)
                                    Text("سعرة", color = Color.White.copy(alpha = 0.80f), fontSize = 10.sp, fontFamily = Tajawal)
                                }
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    Modifier.size(22.dp).clip(RoundedCornerShape(8.dp)).background(extra.lime.copy(alpha = 0.20f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = extra.lime, modifier = Modifier.size(14.dp))
                                }
                                Text("سعرات اليوم", color = Color.White.copy(alpha = 0.90f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(Fmt.int(consumed), color = Color.White, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 31.sp)
                                Text(" / ${Fmt.int(nutritionPlan.targetCalories)}", color = Color.White.copy(alpha = 0.74f), fontFamily = Tajawal, fontSize = 14.sp, modifier = Modifier.padding(bottom = 3.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(50), color = extra.lime, onClick = { onNavigate(Routes.NUTRITION) },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(Icons.Rounded.Restaurant, null, tint = extra.onLime, modifier = Modifier.size(14.dp))
                                    Text("أضف وجبة", color = extra.onLime, style = MaterialTheme.typography.labelSmall, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                    // شريط الماكروز المضغوط: 3 خلايا جنباً إلى جنب
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroMacroCell("بروتين", protein, nutritionPlan.proteinG, extra.lime, Modifier.weight(1f))
                        HeroMacroCell("كارب", carbs, nutritionPlan.carbsG, extra.carbs, Modifier.weight(1f))
                        HeroMacroCell("دهون", fat, nutritionPlan.fatG, Color(0xFFD7CFFF), Modifier.weight(1f))
                    }
                    // شريط النشاط داخل البطاقة العلوية: الخطوات • الحرق • المتبقي
                    Surface(
                        shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        modifier = Modifier.fillMaxWidth(), onClick = { onNavigate(Routes.PROGRESS) }
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HeroActivityCell(Icons.Rounded.DirectionsWalk, Fmt.int(steps), "خطوة", extra.lime, Modifier.weight(1f))
                                Box(Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.16f)))
                                HeroActivityCell(Icons.Rounded.LocalFireDepartment, Fmt.int(burnedKcal), "سعرة", extra.lime, Modifier.weight(1f))
                                Box(Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.16f)))
                                HeroActivityCell(
                                    Icons.Rounded.DirectionsWalk,
                                    if (steps >= stepGoal) "مكتمل" else Fmt.int(remainingSteps),
                                    if (steps >= stepGoal) "الهدف" else "متبقٍ", Color.White, Modifier.weight(1f)
                                )
                            }
                            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))) {
                                Box(
                                    Modifier.fillMaxWidth(stepsProgress.coerceAtLeast(if (steps > 0) 0.03f else 0f)).height(5.dp)
                                        .clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(extra.lime, Color(0xFF8FE8C7))))
                                )
                            }
                            Text(
                                "الهدف ${Fmt.int(stepGoal)} خطوة • اضغط لعرض التفاصيل والتحكم بالتتبع",
                                color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (todayMeals.isEmpty()) "لم تسجّل وجبات اليوم بعد" else "${todayMeals.size} عناصر مسجلة • ${Fmt.int(protein.roundToInt())} غ بروتين",
                            color = Color.White.copy(alpha = 0.84f), style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1
                        )
                        Text(
                            "${(calorieProgress.coerceAtMost(1f) * 100).roundToInt()}% من الهدف",
                            color = extra.lime, fontSize = 10.5.sp, fontFamily = Tajawal, fontWeight = FontWeight.Bold, maxLines = 1
                        )
                    }
                }
            }
        }

        // ===== اختصارات سريعة =====
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction("أضف وجبتك", Icons.Rounded.CameraAlt, extra.calorie, Modifier.weight(1f)) { onNavigate(Routes.MEAL_SCAN) }
                QuickAction("ابدأ تمرين", Icons.Rounded.FitnessCenter, extra.protein, Modifier.weight(1f)) { onNavigate(Routes.TRAINING) }
                QuickAction("الماسح", Icons.Rounded.QrCodeScanner, extra.fat, Modifier.weight(1f)) { onNavigate(Routes.BARCODE) }
            }
        }

        // ===== النشاط والماء =====
        item {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // الخطوات
                TintedCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    accent = extra.protein,
                    onClick = { onNavigate(Routes.PROGRESS) },
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconBadge(Icons.Rounded.DirectionsWalk, extra.protein, extra.protein.copy(alpha = 0.16f), size = 32.dp, iconSize = 18.dp)
                            Text("الخطوات", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Rounded.Share, "مشاركة الخطوات", tint = extra.protein, modifier = Modifier.size(17.dp).clickable { vm.shareStepsCard() })
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(Fmt.int(steps), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                            Text(" / ${Fmt.int(stepGoal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                        }
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(extra.protein.copy(alpha = 0.16f))) {
                            Box(Modifier.fillMaxWidth(stepsProgress.coerceAtLeast(if (steps > 0) 0.04f else 0f)).height(8.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(extra.protein, extra.lime))))
                        }
                        Text("${Fmt.double(distanceKm, 2)} كم • ${activeMinutes} دقيقة حركة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Text("${Fmt.int(burnedKcal)} سعرة محروقة تقديرياً", style = MaterialTheme.typography.labelSmall, color = extra.protein, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                // الماء
                TintedCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    accent = extra.water,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconBadge(Icons.Rounded.WaterDrop, extra.water, extra.water.copy(alpha = 0.16f), size = 32.dp, iconSize = 18.dp)
                            Text("الماء", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.weight(1f))
                            Surface(shape = RoundedCornerShape(50), color = extra.water.copy(alpha = 0.16f)) {
                                Text(
                                    "${(waterProgress * 100).roundToInt()}%",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall, color = extra.water, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(Fmt.int(waterMl), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = extra.water)
                            Text(" / ${Fmt.int(effectiveWaterGoal)} مل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            val filledUnits = (waterProgress * 8).roundToInt().coerceIn(0, 8)
                            for (i in 0 until 8) {
                                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)).background(if (i < filledUnits) extra.water else extra.water.copy(alpha = 0.16f)))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(50), color = extra.water.copy(alpha = 0.18f), onClick = { vm.addWater(250) }) {
                                Text("+ 250 مل", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium, color = extra.water, fontWeight = FontWeight.Bold)
                            }
                            if (todayWater.isNotEmpty()) {
                                Text("تراجع", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { vm.removeWaterLog(todayWater.last().id) })
                            }
                        }
                    }
                }
            }
        }

        // ===== الوزن والتوقع =====
        item {
            TintedCard(
                modifier = Modifier.fillMaxWidth(),
                accent = extra.protein,
                onClick = { onNavigate(Routes.PROGRESS) },
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconBadge(Icons.Rounded.MonitorWeight, extra.protein, extra.protein.copy(alpha = 0.16f), size = 42.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("رحلة الوزن", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text("من ${Fmt.kg(startWeight)} إلى ${Fmt.kg(p.targetWeightKg)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(Fmt.double(currentWeight, 1), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = extra.protein)
                            Surface(shape = RoundedCornerShape(50), color = extra.protein.copy(alpha = 0.15f)) {
                                Text(
                                    "${(weightProgress * 100).roundToInt()}% من الرحلة",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall, color = extra.protein, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(extra.protein.copy(alpha = 0.16f))) {
                        Box(Modifier.fillMaxWidth(weightProgress.coerceAtLeast(if (weightProgress > 0f) 0.04f else 0f)).height(10.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(extra.protein, extra.lime))))
                    }
                    if (weightPoints.size >= 2) {
                        MiniLineChart(
                            values = weightPoints.takeLast(14).map { it.second.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(72.dp), color = extra.protein,
                            target = p.targetWeightKg.toFloat()
                        )
                    }
                    Text(
                        forecast?.message ?: "أضف قياساتك لمشاهدة توقع الوصول لهدفك.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(50), color = extra.protein.copy(alpha = 0.15f), onClick = { vm.shareWeightCard() }) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Rounded.Share, null, tint = extra.protein, modifier = Modifier.size(14.dp))
                                Text("شارك تقدمك", style = MaterialTheme.typography.labelSmall, color = extra.protein, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("وزنك الحالي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // ===== تمرين اليوم =====
        item {
            if (recommendedPlan != null) {
                val firstDay = recommendedPlan.days.firstOrNull()
                val exById = remember(exercises) { exercises.associateBy { it.id } }
                TintedCard(
                    modifier = Modifier.fillMaxWidth(),
                    accent = extra.calorie,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconBadge(Icons.Rounded.FitnessCenter, extra.calorie, extra.calorie.copy(alpha = 0.16f), size = 42.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("تمرين اليوم المقترح", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(recommendedPlan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (todayLogs.isNotEmpty()) {
                                Surface(shape = CircleShape, color = extra.success.copy(alpha = 0.16f)) {
                                    Icon(Icons.Rounded.CheckCircle, "تم التمرين", tint = extra.success, modifier = Modifier.padding(6.dp).size(22.dp))
                                }
                            }
                        }
                        Text(
                            "${recommendedPlan.daysPerWeek} أيام أسبوعياً • ${recommendedPlan.durationMin} دقيقة • ~${recommendedPlan.caloriesEst} سعرة" +
                                if (todayLogs.isNotEmpty()) " • أنجزت ${todayLogs.size} جلسة اليوم" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (firstDay != null) {
                            Text(
                                firstDay.exerciseIds.take(4).mapNotNull { exById[it]?.nameAr }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary, onClick = { onNavigate(Routes.session(recommendedPlan.id, 0)) }) {
                                Text("ابدأ الجلسة", modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                            }
                            Surface(shape = RoundedCornerShape(50), color = extra.calorie.copy(alpha = 0.16f), onClick = { onNavigate(Routes.TRAINING) }) {
                                Text("كل الخطط", modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), style = MaterialTheme.typography.labelMedium, color = extra.calorie, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // ===== الخطة الغذائية =====
        if (planDay0 != null) {
            item {
                TintedCard(
                    modifier = Modifier.fillMaxWidth(),
                    accent = extra.carbs,
                    onClick = { onNavigate(Routes.DIET_PLAN) },
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBadge(Icons.Rounded.Restaurant, extra.carbs, extra.carbs.copy(alpha = 0.18f), size = 44.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("خطة اليوم الغذائية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text(
                                planDay0.meals.joinToString(" • ") { "${it.title} ${it.calories.roundToInt()}" },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Text("إجمالي ${Fmt.kcal(planDay0.calories)} سعرة • ${planDay0.protein.roundToInt()} غ بروتين", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Icon(Icons.Rounded.RestaurantMenu, null, tint = extra.carbs, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // ===== المدرب الذكي =====
        item {
            val coachShape = RoundedCornerShape(26.dp)
            Box(
                Modifier.fillMaxWidth().clip(coachShape)
                    .background(
                        Brush.linearGradient(
                            listOf(extra.heroStart, extra.heroEnd),
                            start = androidx.compose.ui.geometry.Offset.Zero,
                            end = androidx.compose.ui.geometry.Offset(900f, 600f)
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.10f), coachShape)
                    .padding(16.dp)
            ) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 26.dp, y = (-26).dp)
                        .size(120.dp).clip(CircleShape).background(extra.lime.copy(alpha = 0.12f))
                )
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconBadge(Icons.Rounded.Psychology, extra.lime, Color.White.copy(alpha = 0.14f), size = 42.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("مدرب قِوام الذكي", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text("محلي • دون إنترنت • يفهم بياناتك", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.80f))
                        }
                        Surface(shape = RoundedCornerShape(50), color = extra.lime.copy(alpha = 0.18f)) {
                            Text(
                                "ذكاء محلي",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall, color = extra.lime, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(tip, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.95f), lineHeight = 22.sp)
                    Surface(shape = RoundedCornerShape(50), color = extra.lime, onClick = { onNavigate(Routes.COACH) }) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Psychology, null, tint = extra.onLime, modifier = Modifier.size(16.dp))
                            Text("اسأل المدرب", style = MaterialTheme.typography.labelMedium, color = extra.onLime, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        // ===== التحفيز =====
        if (g != null) {
            item {
                TintedCard(
                    modifier = Modifier.fillMaxWidth(),
                    accent = extra.gold,
                    onClick = { onNavigate(Routes.ACHIEVEMENTS) },
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            MiniStat(Icons.Rounded.LocalFireDepartment, "${g.streak} يوم", "سلسلة الالتزام", extra.calorie, Modifier.weight(1f))
                            MiniStat(Icons.Rounded.WorkspacePremium, Fmt.int(g.points), "نقطة", extra.gold, Modifier.weight(1f))
                            MiniStat(Icons.Rounded.MilitaryTech, "المستوى ${g.level}", g.levelTitle, extra.protein, Modifier.weight(1f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)).background(extra.gold.copy(alpha = 0.22f))) {
                                Box(Modifier.fillMaxWidth(g.levelProgress.coerceAtLeast(0.04f)).height(8.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(extra.gold, extra.lime))))
                            }
                            Text(if (g.pointsToNext > 0) "باقي ${g.pointsToNext} نقطة للمستوى التالي" else "أعلى مستوى!", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // ===== توقيع =====
        item {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("قِوام v${me.rn0x.qiwam.BuildConfig.VERSION_NAME}  •  يعمل محلياً دون إنترنت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun HeroActivityCell(icon: ImageVector, value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, tint = color.copy(alpha = 0.92f), modifier = Modifier.size(14.dp))
        Text(value, color = color, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, color = Color.White.copy(alpha = 0.72f), fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HeroMacroCell(label: String, value: Double, target: Int, color: Color, modifier: Modifier = Modifier) {
    val progress = if (target <= 0) 0f else (value / target).toFloat().coerceIn(0f, 1f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(color))
                Text(label, color = Color.White.copy(alpha = 0.86f), fontSize = 10.sp, fontFamily = Tajawal, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Text("${value.roundToInt()}/$target", color = Color.White, fontSize = 10.sp, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))) {
                Box(
                    Modifier.fillMaxWidth(progress.coerceAtLeast(if (value > 0) 0.04f else 0f)).height(5.dp).clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.70f), color)))
                )
            }
        }
    }
}

/** بطاقة الرئيسية بلون مميز ناعم: تدرّج من لون الأداة إلى سطح البطاقة مع حدّ ملوّن رقيق. */
@Composable
private fun TintedCard(
    modifier: Modifier = Modifier,
    accent: Color,
    onClick: (() -> Unit)? = null,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    val base = modifier
        .clip(shape)
        .background(
            Brush.linearGradient(
                listOf(
                    accent.copy(alpha = 0.22f),
                    accent.copy(alpha = 0.08f),
                    MaterialTheme.colorScheme.surface
                )
            )
        )
        .border(1.dp, accent.copy(alpha = 0.30f), shape)
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    Box(base) {
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 22.dp, y = (-22).dp)
                .size(86.dp).clip(CircleShape).background(accent.copy(alpha = 0.10f))
        )
        Box(Modifier.padding(contentPadding)) { content() }
    }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(96.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        color.copy(alpha = 0.30f),
                        color.copy(alpha = 0.12f),
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .border(1.dp, color.copy(alpha = 0.38f), shape)
            .clickable { onClick() }
    ) {
        // لمسة زخرفية دائرية بلون الأداة
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 18.dp, y = (-18).dp)
                .size(60.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.14f))
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.42f), color.copy(alpha = 0.16f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(7.dp))
            Text(
                label, style = MaterialTheme.typography.labelSmall, fontSize = 10.5.sp,
                textAlign = TextAlign.Center, maxLines = 1, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MiniStat(icon: ImageVector, value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(17.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, textAlign = TextAlign.Center)
    }
}

private fun homeTip(consumed: Int, target: Int, protein: Double, proteinTarget: Int, waterMl: Int, waterTarget: Int, steps: Int): String {
    return when {
        consumed == 0 -> "لم تسجّل وجبات اليوم بعد. ابدأ بفطور غني بالبروتين (بيض أو لبنة أو شوفان) ليوم متوازن."
        protein < proteinTarget * 0.55 -> "بروتينك حتى الآن ${protein.roundToInt()} غ من هدف $proteinTarget غ. أضف مصدراً مثل صدر دجاج أو زبادي يوناني أو عدس في وجبتك القادمة."
        waterMl < waterTarget * 0.5 -> "شربت ${waterMl} مل من أصل $waterTarget مل. املأ كوباً الآن — الترطيب يحسّن التركيز والشبع."
        steps < 4000 -> "خطواتك $steps حتى الآن. 15 دقيقة مشي بعد الوجبة القادمة تقرّبك من هدف 8,000 خطوة."
        consumed > target -> "تجاوزت هدف السعرات قليلاً اليوم؛ لا تقلق، عُد لخطتك في الوجبة القادمة وأضف مشياً خفيفاً."
        else -> "أداؤك اليوم متوازن: ${consumed} سعرة من $target، وماء ${waterMl} مل، وخطوات $steps. استمر على هذا الإيقاع!"
    }
}

private fun pickPlan(plans: List<WorkoutPlan>, place: WorkoutPlace, activity: String, goalName: String): WorkoutPlan? {
    val preferredPlace = if (place == WorkoutPlace.GYM) WorkoutPlace.GYM else WorkoutPlace.HOME
    val byPlace = plans.filter { it.place == preferredPlace }.ifEmpty { plans }
    val wantFatBurn = goalName == "LOSE"
    val level = when (activity) { "SEDENTARY", "LIGHT" -> "مبتدئ"; "MODERATE" -> "متوسط"; else -> "متقدم" }
    return byPlace.firstOrNull { it.level == level && (!wantFatBurn || it.id.contains("fat") || true) }
        ?: byPlace.firstOrNull { it.level == "مبتدئ" }
        ?: byPlace.firstOrNull()
        ?: plans.firstOrNull()
}
