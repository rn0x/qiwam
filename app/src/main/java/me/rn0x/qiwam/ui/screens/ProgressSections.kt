package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.body.ActivityGoals
import me.rn0x.qiwam.domain.body.ActivityInsights
import me.rn0x.qiwam.domain.body.DayActivityPoint
import me.rn0x.qiwam.domain.model.DailyActivity
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InteractiveBarChart
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.RingProgress
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.components.SwitchRow
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

// ==================== بطاقة نشاط اليوم البطولية ====================
@Composable
internal fun ActivityHeroCard(
    steps: Int,
    goal: Int,
    caloriesBurned: Int,
    distanceKm: Double,
    activeMinutes: Int,
    onEditGoal: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = QiwamColors.extra
    val safeGoal = ActivityGoals.normalizeGoal(goal)
    val safeSteps = steps.coerceAtLeast(0)
    val remaining = (safeGoal - safeSteps).coerceAtLeast(0)
    val achieved = safeSteps >= safeGoal
    val progress = (safeSteps.toFloat() / safeGoal).coerceIn(0f, 1f)
    val heroShape = RoundedCornerShape(28.dp)
    Box(
        modifier.fillMaxWidth().clip(heroShape)
            .background(
                Brush.linearGradient(
                    listOf(extra.heroStart, Color(0xFF0B7A64), extra.heroEnd),
                    start = Offset.Zero, end = Offset(1000f, 700f)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), heroShape)
    ) {
        // توهّجان زخرفيان ناعمان
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 38.dp, y = (-48).dp).size(150.dp)
                .clip(CircleShape).background(extra.lime.copy(alpha = 0.13f))
        )
        Box(
            Modifier.align(Alignment.BottomStart).offset(x = (-42).dp, y = 64.dp).size(130.dp)
                .clip(CircleShape).background(extra.water.copy(alpha = 0.14f))
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("نشاط اليوم", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(ArabicDates.full(LocalDate.now()), color = Color.White.copy(alpha = 0.76f), style = MaterialTheme.typography.labelSmall)
                }
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.16f), onClick = onEditGoal) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Edit, null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Text("عدّل الهدف", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = extra.lime, onClick = onShare) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Share, null, tint = extra.onLime, modifier = Modifier.size(13.dp))
                        Text("مشاركة", color = extra.onLime, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // الحلقة: كل قيم التقدم داخل الدائرة بخطوط مضغوطة تتكيّف مع عدد الأرقام (لا تخرج عن الحلقة)
                val stepsText = Fmt.int(safeSteps)
                val goalText = Fmt.int(safeGoal)
                val stepsFont = when {
                    stepsText.length >= 7 -> 14.sp
                    stepsText.length >= 6 -> 16.sp
                    stepsText.length >= 5 -> 19.sp
                    else -> 23.sp
                }
                val goalFont = when {
                    goalText.length >= 5 -> 7.5.sp
                    goalText.length >= 4 -> 8.5.sp
                    else -> 9.5.sp
                }
                Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(128.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.07f)))
                    RingProgress(
                        progress = progress, modifier = Modifier.size(116.dp),
                        color = extra.lime, trackColor = Color.White.copy(alpha = 0.16f), strokeWidth = 9.dp
                    ) {
                        // القطر الداخلي للحلقة ≈ 98dp؛ نقيّد العمود بـ 82dp مع محاذاة وسط وهامش آمن
                        Column(
                            modifier = Modifier.width(82.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            Text(
                                stepsText, color = Color.White, fontSize = stepsFont, lineHeight = stepsFont * 1.15f,
                                fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "من $goalText", color = Color.White.copy(alpha = 0.82f), fontSize = goalFont, lineHeight = goalFont * 1.35f,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "${(progress * 100).roundToInt()}%", color = extra.lime, fontSize = 10.5.sp, lineHeight = 13.sp,
                                fontWeight = FontWeight.ExtraBold, maxLines = 1, textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeroMetricRow(Icons.Rounded.LocalFireDepartment, "الحرق", "${Fmt.int(caloriesBurned)} سعرة", extra.lime)
                    HeroMetricRow(Icons.Rounded.DirectionsWalk, "المسافة", "${Fmt.double(distanceKm, 2)} كم", Color.White)
                    HeroMetricRow(Icons.Rounded.AccessTime, "وقت الحركة", "$activeMinutes دقيقة", Color.White)
                }
            }
            // المتبقي وشريط التقدم
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        if (achieved) Icons.Rounded.CheckCircle else Icons.Rounded.DirectionsWalk, null,
                        tint = extra.lime, modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (achieved) "أحسنت! أنجزت هدف اليوم (${Fmt.int(safeGoal)} خطوة)"
                        else "بقي ${Fmt.int(remaining)} خطوة لتحقيق هدفك اليومي",
                        color = Color.White, style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))) {
                    Box(
                        Modifier.fillMaxWidth(progress.coerceAtLeast(if (safeSteps > 0) 0.03f else 0f)).height(8.dp)
                            .clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(extra.lime, Color(0xFF8FE8C7))))
                    )
                }
            }
            Text(
                "الحرق محسوب تلقائياً وفق وزنك وطولك المسجّلين في ملفك الشخصي.",
                color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun HeroMetricRow(icon: ImageVector, label: String, value: String, valueColor: Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
        Text(label, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1)
        Text(value, color = valueColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

// ==================== بطاقة هدف المشي اليومي وحاسبة السعرات ====================
@Composable
internal fun GoalWalkCard(
    goal: Int,
    weightKg: Double,
    heightCm: Double,
    onSelectGoal: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onEditGoal: (() -> Unit)? = null
) {
    val extra = QiwamColors.extra
    val safeGoal = ActivityGoals.normalizeGoal(goal)
    val w = if (weightKg > 0.0) weightKg else 75.0
    val h = if (heightCm > 0.0) heightCm else 170.0
    val expectedKcal = ActivityGoals.goalCalories(safeGoal, w)
    val expectedKm = ActivityGoals.goalDistanceKm(safeGoal, h)
    val expectedMin = ActivityGoals.goalMinutes(safeGoal)
    var targetCal by rememberSaveable { mutableStateOf(300) }
    QiwamCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.Flag, extra.protein, extra.protein.copy(alpha = 0.13f), size = 42.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("هدف المشي اليومي", style = MaterialTheme.typography.titleMedium)
                    Text("كم سعرة يفترض أن تمشي يومياً؟ حسب وزنك وهدفك", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onEditGoal != null) {
                    IconButton(onClick = onEditGoal, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Edit, "تعديل هدف الخطوات", tint = extra.protein, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val all = (ActivityGoals.PRESETS + if (safeGoal !in ActivityGoals.PRESETS) listOf(safeGoal) else emptyList()).sorted()
                all.forEach { preset ->
                    PillChip(Fmt.int(preset), selected = preset == safeGoal, onClick = { onSelectGoal(preset) })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoalMiniStat("حرق متوقع", "${Fmt.int(expectedKcal)} سعرة", "يومياً من المشي", extra.calorie, Modifier.weight(1f))
                GoalMiniStat("المسافة", "${Fmt.double(expectedKm, 1)} كم", "$expectedMin دقيقة مشي", extra.water, Modifier.weight(1f))
                GoalMiniStat("الهدف", Fmt.int(safeGoal), "خطوة يومياً", extra.protein, Modifier.weight(1f))
            }
            // حاسبة «كم خطوة لحرق سعرات معيّنة»
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.softSurface).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = extra.calorie, modifier = Modifier.size(16.dp))
                    Text("كم خطوة أحتاج لحرق سعرات معيّنة؟", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(150, 300, 500).forEach { cal ->
                        PillChip("$cal سعرة", selected = targetCal == cal, onClick = { targetCal = cal })
                    }
                }
                val needSteps = ActivityGoals.stepsForCalories(targetCal, w)
                val needMin = ActivityGoals.minutesForCalories(targetCal, w)
                Text(
                    "لحرق ${Fmt.int(targetCal)} سعرة بالمشي تحتاج ≈ ${Fmt.int(needSteps)} خطوة (≈ $needMin دقيقة) حسب وزنك ${Fmt.double(w, 1)} كغ.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                "تقدير إرشادي وفق وزنك؛ يختلف الحرق الفعلي حسب سرعة المشي وطبيعة الطريق.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GoalMiniStat(label: String, value: String, sub: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.10f)).padding(horizontal = 9.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ==================== بطاقة التحليل والرسوم التفاعلية ====================
@Composable
internal fun ActivityInsightsCard(
    activities: List<DailyActivity>,
    goal: Int,
    heightCm: Double,
    weightKg: Double,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now()
) {
    val extra = QiwamColors.extra
    val safeGoal = ActivityGoals.normalizeGoal(goal)
    val h = if (heightCm > 0.0) heightCm else 170.0
    val w = if (weightKg > 0.0) weightKg else 75.0
    var period by rememberSaveable { mutableStateOf(7) }
    var selectedRaw by rememberSaveable { mutableStateOf(-1) }
    val series = remember(activities, period, safeGoal, today, h, w) {
        ActivityInsights.series(activities, today, period, safeGoal, h, w)
    }
    val summary = remember(series, activities, safeGoal, today) {
        ActivityInsights.summarize(series, activities, safeGoal, today)
    }
    val prevTotal = remember(activities, period, today, safeGoal, h, w) {
        ActivityInsights.series(activities, today.minusDays(period.toLong()), period, safeGoal, h, w).sumOf { it.steps }
    }
    val deltaPct = ActivityInsights.periodDeltaPercent(summary.totalSteps, prevTotal)
    val selected = selectedRaw.takeIf { it in series.indices } ?: series.lastIndex
    LaunchedEffect(period) { selectedRaw = -1 }
    val point = series.getOrNull(selected) ?: return

    QiwamCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.Insights, extra.water, extra.water.copy(alpha = 0.13f), size = 42.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("تحليل النشاط والحرق", style = MaterialTheme.typography.titleMedium)
                    Text("اضغط على أي عمود لعرض تفاصيل اليوم", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (summary.streakDays > 0) {
                    Surface(shape = RoundedCornerShape(50), color = extra.calorie.copy(alpha = 0.14f)) {
                        Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.LocalFireDepartment, null, tint = extra.calorie, modifier = Modifier.size(12.dp))
                            Text("${Fmt.int(summary.streakDays)} يوم هدف", style = MaterialTheme.typography.labelSmall, color = extra.calorie, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7 to "7 أيام", 14 to "14 يوم", 30 to "30 يوم").forEach { (d, label) ->
                    PillChip(label, selected = period == d, onClick = { period = d; selectedRaw = -1 })
                }
            }
            InteractiveBarChart(
                values = series.map { it.steps.toFloat() },
                labels = chartLabels(series, today),
                selectedIndex = selected,
                onSelect = { selectedRaw = it },
                modifier = Modifier.fillMaxWidth().height(176.dp),
                color = MaterialTheme.colorScheme.primary,
                highlightColor = extra.lime,
                goal = safeGoal.toFloat(),
                achievedFlags = series.map { it.achieved },
                goalLineColor = extra.calorie
            )
            // تفاصيل اليوم المحدد
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.softSurface).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (point.date == today) "اليوم" else "${ArabicDates.weekdayShort(point.date)}، ${ArabicDates.medium(point.date)}",
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                    )
                    if (point.achieved) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = extra.success, modifier = Modifier.size(15.dp))
                            Text("تحقق الهدف", style = MaterialTheme.typography.labelSmall, color = extra.success, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            if (point.steps == 0) "لا خطوات مسجّلة" else "بقي ${Fmt.int(point.remainingSteps)} خطوة",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailCell("الخطوات", Fmt.int(point.steps), extra.protein, Modifier.weight(1f))
                    DetailCell("الحرق", "${Fmt.int(point.caloriesBurned)} سعرة", extra.calorie, Modifier.weight(1f))
                    DetailCell("المسافة", "${Fmt.double(point.distanceKm, 2)} كم", extra.water, Modifier.weight(1f))
                    DetailCell("الحركة", "${point.activeMinutes} د", extra.fat, Modifier.weight(1f))
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(extra.cardBorder)) {
                    Box(
                        Modifier.fillMaxWidth(point.progress.coerceAtLeast(if (point.steps > 0) 0.03f else 0f)).height(6.dp)
                            .clip(RoundedCornerShape(50)).background(if (point.achieved) extra.success else extra.protein)
                    )
                }
            }
            // ملخص الفترة
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PeriodStat("المتوسط اليومي", "${Fmt.int(summary.averageSteps)} خطوة", deltaText(deltaPct), extra.protein, Modifier.weight(1f))
                PeriodStat("إجمالي الحرق", "${Fmt.int(summary.totalCalories)} سعرة", "خلال ${summary.days} يوم", extra.calorie, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PeriodStat(
                    "أيام تحقيق الهدف", "${summary.goalDays} من ${summary.days}",
                    "بنسبة ${((summary.goalDays.toFloat() / summary.days) * 100).roundToInt()}%", extra.success, Modifier.weight(1f)
                )
                PeriodStat(
                    "أفضل يوم", summary.bestDay?.let { Fmt.int(it.steps) } ?: "—",
                    summary.bestDay?.let { if (it.date == today) "اليوم" else ArabicDates.medium(it.date) } ?: "لا نشاط بعد",
                    extra.water, Modifier.weight(1f)
                )
            }
        }
    }
}

private fun deltaText(deltaPct: Int?): String = when {
    deltaPct == null -> "لا بيانات للفترة السابقة"
    deltaPct > 0 -> "▲ +$deltaPct% عن الفترة السابقة"
    deltaPct < 0 -> "▼ ${abs(deltaPct)}% عن الفترة السابقة"
    else -> "مطابق للفترة السابقة"
}

private fun chartLabels(series: List<DayActivityPoint>, today: LocalDate): List<String> {
    val n = series.size
    if (n == 0) return emptyList()
    val dense = n <= 7
    val every = when { n <= 7 -> 1; n <= 14 -> 2; else -> 5 }
    return series.mapIndexed { i, p ->
        val fromEnd = n - 1 - i
        when {
            p.date == today -> "اليوم"
            dense -> ArabicDates.weekdayShort(p.date)
            fromEnd % every == 0 -> if (n > 14) "${p.date.dayOfMonth}" else ArabicDates.weekdayShort(p.date)
            else -> ""
        }
    }
}

@Composable
private fun DetailCell(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
    }
}

@Composable
private fun PeriodStat(label: String, value: String, sub: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.09f)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ==================== سجل الخطوات والحرق الكامل ====================
@Composable
internal fun ActivityLogCard(
    history: List<DayActivityPoint>,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = false
) {
    val extra = QiwamColors.extra
    var expanded by rememberSaveable { mutableStateOf(initialExpanded) }
    val today = LocalDate.now()
    QiwamCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.History, extra.water, extra.water.copy(alpha = 0.13f), size = 42.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("سجل الخطوات والحرق", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (history.isEmpty()) "كل الأيام التي سجّلت فيها نشاطاً"
                        else "${Fmt.int(history.size)} يوماً مسجّلاً • الأحدث أولاً",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (history.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.softSurface).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.DirectionsWalk, null, tint = extra.protein, modifier = Modifier.size(22.dp))
                    Text(
                        "لا يوجد نشاط مسجّل بعد. فعّل تتبع الخطوات في الخلفية أو سجّل مشياً يدوياً ليظهر سجلك الكامل هنا.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)
                    )
                }
            } else {
                val shown = if (expanded) history else history.take(5)
                shown.forEachIndexed { idx, p ->
                    if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                    ActivityLogRow(p, today)
                }
                if (history.size > 5) {
                    Surface(
                        shape = RoundedCornerShape(50), color = extra.softSurface,
                        onClick = { expanded = !expanded }, modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            if (expanded) "طي السجل" else "عرض السجل الكامل (${Fmt.int(history.size)} يوم)",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLogRow(p: DayActivityPoint, today: LocalDate) {
    val extra = QiwamColors.extra
    val dateTitle = when (p.date) {
        today -> "اليوم"
        today.minusDays(1) -> "أمس"
        else -> ArabicDates.medium(p.date)
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.width(58.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(dateTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(ArabicDates.weekdayShort(p.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${Fmt.int(p.steps)} خطوة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), maxLines = 1)
                Text("${Fmt.int(p.caloriesBurned)} سعرة", style = MaterialTheme.typography.labelMedium, color = extra.calorie, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(extra.cardBorder)) {
                Box(
                    Modifier.fillMaxWidth(p.progress.coerceAtLeast(if (p.steps > 0) 0.03f else 0f)).height(6.dp)
                        .clip(RoundedCornerShape(50)).background(if (p.achieved) extra.success else extra.protein)
                )
            }
            Text(
                "${Fmt.double(p.distanceKm, 2)} كم • ${p.activeMinutes} دقيقة • ${ActivityInsights.sourceLabel(p.source)}",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.width(44.dp)) {
            if (p.achieved) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(extra.success.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, null, tint = extra.success, modifier = Modifier.size(14.dp))
                }
                Text("الهدف", style = MaterialTheme.typography.labelSmall, color = extra.success, fontWeight = FontWeight.Bold)
            } else {
                Text("${p.progressPercent}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                Text("من الهدف", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ==================== بطاقة التحكم بتتبع الخطوات والصلاحيات ====================
@Composable
internal fun TrackingControlCard(
    trackingEnabled: Boolean,
    activityPermission: Boolean,
    notificationsEnabled: Boolean,
    serviceActive: Boolean = false,
    showSettingsLink: Boolean = false,
    usingHardwareStepSensor: Boolean = true,
    onToggle: (Boolean) -> Unit,
    onRequestActivityPermission: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = QiwamColors.extra
    val working = trackingEnabled && activityPermission
    QiwamCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SwitchRow(
                title = "تتبع الخطوات في الخلفية دائماً",
                subtitle = when {
                    !activityPermission -> "يحتاج صلاحية النشاط البدني لعدّ خطواتك تلقائياً حتى مع إغلاق التطبيق"
                    trackingEnabled -> "الخدمة تعمل الآن — تعدّ خطواتك وتحدّث الإشعار الدائم تلقائياً"
                    else -> "الصلاحية ممنوحة لكن التتبع متوقف — شغّله ليعمل في الخلفية"
                },
                checked = working,
                onCheckedChange = { enabled ->
                    if (enabled && !activityPermission) onRequestActivityPermission() else onToggle(enabled)
                },
                icon = Icons.Rounded.DirectionsWalk, iconTint = extra.protein
            )
            if (!activityPermission) {
                StatusNote(
                    icon = Icons.Rounded.Warning,
                    text = "لم تُمنح صلاحية «النشاط البدني» بعد. بدونها يتوقف العدّ التلقائي، ويبقى تسجيل المشي اليدوي وHealth Connect متاحين دائماً.",
                    tint = extra.warning
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("منح الصلاحية", onRequestActivityPermission, Modifier.weight(1f), icon = Icons.Rounded.DirectionsWalk)
                    if (showSettingsLink) {
                        SecondaryButton("الإعدادات", onOpenSettings, Modifier.weight(1f), icon = Icons.Rounded.Settings)
                    }
                }
            } else if (!notificationsEnabled) {
                StatusNote(
                    icon = Icons.Rounded.NotificationsOff,
                    text = "الإشعار الدائم يحتاج صلاحية الإشعارات ليظهر في قائمة الإشعارات بخطواتك وسعراتك المحروقة والمتبقي لهدفك.",
                    tint = extra.warning
                )
                SecondaryButton("تفعيل الإشعارات", onRequestNotifications, Modifier.fillMaxWidth(), icon = Icons.Rounded.NotificationsActive)
            } else if (working) {
                StatusNote(
                    icon = Icons.Rounded.NotificationsActive,
                    text = if (serviceActive) "الإشعار الدائم يعمل الآن: الخطوات • السعرات المحروقة • المتبقي لهدفك — ويتحدّث تلقائياً."
                    else "سيبدأ العدّاد تلقائياً خلال لحظات، وسيظهر الإشعار الدائم في قائمة الإشعارات.",
                    tint = extra.success
                )
                StatusNote(
                    icon = if (usingHardwareStepSensor) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                    text = if (usingHardwareStepSensor) "مصدر العدّ: حساس الخطوات المدمج في الجهاز — نفس مصدر تطبيقات الصحة الكبرى (دقة عالية)."
                    else "لا يوجد حساس خطوات مدمج في هذا الجهاز: يُستخدم مقياس التسارع بعدّاد مشي محسّن (دقة تقديرية).",
                    tint = if (usingHardwareStepSensor) extra.protein else extra.warning
                )
            } else {
                StatusNote(
                    icon = Icons.Rounded.Info,
                    text = "الصلاحية ممنوحة. فعّل المفتاح أعلاه لبدء العدّ التلقائي في الخلفية.",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (showSettingsLink && activityPermission) {
                SecondaryButton("فتح إعدادات التطبيق", onOpenSettings, Modifier.fillMaxWidth(), icon = Icons.Rounded.Settings)
            }
            Text(
                "التتبع محلي بالكامل: يُستخدم حساس الخطوات (أو مقياس التسارع تقديرياً) ويُخزَّن النشاط على جهازك فقط. عند رفض أي صلاحية تبقى الطرق البديلة متاحة.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusNote(icon: ImageVector, text: String, tint: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.10f)).padding(11.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

// ==================== بطاقة تسجيل المشي اليدوي ====================
@Composable
internal fun ManualWalkCard(onAddMinutes: (Int) -> Unit, modifier: Modifier = Modifier) {
    val extra = QiwamColors.extra
    QiwamCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.DirectionsWalk, extra.calorie, extra.calorie.copy(alpha = 0.13f), size = 42.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("تسجيل مشي يدوي", style = MaterialTheme.typography.titleMedium)
                    Text("أضف دقائق مشي إلى نشاط اليوم (الدقيقة ≈ 100 خطوة)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 15, 20, 30, 45, 60).forEach { min ->
                    Surface(shape = RoundedCornerShape(50), color = extra.water.copy(alpha = 0.13f), onClick = { onAddMinutes(min) }) {
                        Text(
                            "+$min دقيقة", modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium, color = extra.water, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ==================== نافذة تعديل هدف الخطوات ====================
@Composable
internal fun ActivityGoalDialog(
    currentGoal: Int,
    weightKg: Double,
    heightCm: Double,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val extra = QiwamColors.extra
    val safeCurrent = ActivityGoals.normalizeGoal(currentGoal)
    var text by remember { mutableStateOf(safeCurrent.toString()) }
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed in ActivityGoals.MIN_STEP_GOAL..ActivityGoals.MAX_STEP_GOAL
    val preview = if (valid) parsed ?: safeCurrent else safeCurrent
    val w = if (weightKg > 0.0) weightKg else 75.0
    val h = if (heightCm > 0.0) heightCm else 170.0
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("هدف الخطوات اليومي", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                }
                Text("اختر هدفاً واقعياً يناسب يومك؛ يمكنك تعديله في أي وقت.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityGoals.PRESETS.forEach { preset ->
                        PillChip(Fmt.int(preset), selected = parsed == preset, onClick = { text = preset.toString() })
                    }
                }
                QiwamTextField(
                    text, { input -> text = input.filter { it.isDigit() }.take(5) },
                    "هدف مخصص", Modifier.fillMaxWidth(), KeyboardType.Number, suffix = "خطوة"
                )
                if (!valid) {
                    Text(
                        "أدخل رقماً بين ${Fmt.int(ActivityGoals.MIN_STEP_GOAL)} و ${Fmt.int(ActivityGoals.MAX_STEP_GOAL)} خطوة.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error
                    )
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.softSurface).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("مع هذا الهدف (بوزنك ${Fmt.double(w, 1)} كغ):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "≈ ${Fmt.int(ActivityGoals.goalCalories(preview, w))} سعرة يومياً من المشي • ${Fmt.double(ActivityGoals.goalDistanceKm(preview, h), 1)} كم • ${ActivityGoals.goalMinutes(preview)} دقيقة",
                        style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("إلغاء", onDismiss, Modifier.weight(1f))
                    PrimaryButton("احفظ الهدف", { parsed?.let(onConfirm) }, Modifier.weight(1f), enabled = valid, icon = Icons.Rounded.Check)
                }
            }
        }
    }
}

// مسافات مفيدة للاستيراد دون تحذيرات (نُبقيها عامة للاستخدام في الشاشة)
@Suppress("unused")
@Composable
private fun SectionSpacer() = Spacer(Modifier.height(2.dp))
