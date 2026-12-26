package me.rn0x.qiwam.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Female
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Male
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.model.ActivityLevel
import me.rn0x.qiwam.domain.model.Gender
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.model.Pace
import me.rn0x.qiwam.domain.model.WorkoutPlace
import me.rn0x.qiwam.domain.onboarding.SetupDraft
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.theme.QiwamColors

// ============================================================
// الخطوة 3: البيانات الأساسية + مؤشر كتلة الجسم الحي
// ============================================================

@Composable
fun OnboardingProfileStep(draft: SetupDraft, onDraftChange: (SetupDraft) -> Unit) {
    val extra = QiwamColors.extra
    val bmi = draft.bmiOrNull()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("عرّفنا بنفسك", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    "نستخدم هذه البيانات لحساب احتياجك اليومي من السعرات والماكروز بدقة — وتبقى على جهازك فقط.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            }
        }

        item {
            QiwamTextField(
                value = draft.name,
                onValueChange = { onDraftChange(draft.copy(name = it.take(40))) },
                label = "الاسم أو اللقب",
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.Person
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الجنس", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GenderOption(
                        label = "ذكر", icon = Icons.Rounded.Male, color = extra.water,
                        selected = draft.gender == Gender.MALE,
                        onClick = { onDraftChange(draft.copy(gender = Gender.MALE)) },
                        modifier = Modifier.weight(1f)
                    )
                    GenderOption(
                        label = "أنثى", icon = Icons.Rounded.Female, color = extra.heart,
                        selected = draft.gender == Gender.FEMALE,
                        onClick = { onDraftChange(draft.copy(gender = Gender.FEMALE)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QiwamTextField(
                    draft.age, { v -> onDraftChange(draft.copy(age = v.filter(Char::isDigit).take(2))) },
                    "العمر", Modifier.weight(1f), KeyboardType.Number, suffix = "سنة",
                    leadingIcon = Icons.Rounded.CalendarMonth
                )
                QiwamTextField(
                    draft.height, { v -> onDraftChange(draft.copy(height = v.filter { it.isDigit() || it == '.' }.take(5))) },
                    "الطول", Modifier.weight(1f), KeyboardType.Decimal, suffix = "سم",
                    leadingIcon = Icons.Rounded.Straighten
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QiwamTextField(
                    draft.weight, { v -> onDraftChange(draft.copy(weight = v.filter { it.isDigit() || it == '.' }.take(5))) },
                    "الوزن الحالي", Modifier.weight(1f), KeyboardType.Decimal, suffix = "كغ",
                    leadingIcon = Icons.Rounded.MonitorWeight
                )
                QiwamTextField(
                    draft.targetWeight, { v -> onDraftChange(draft.copy(targetWeight = v.filter { it.isDigit() || it == '.' }.take(5))) },
                    "الوزن المستهدف", Modifier.weight(1f), KeyboardType.Decimal, suffix = "كغ",
                    leadingIcon = Icons.Rounded.Flag
                )
            }
        }

        item {
            AnimatedContent(
                targetState = bmi != null && bmi in 10.0..60.0,
                transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(150)) },
                label = "bmiCard"
            ) { valid ->
                if (valid && bmi != null) {
                    BmiStatusCard(bmi)
                } else {
                    QiwamCard(
                        Modifier.fillMaxWidth(),
                        containerColor = extra.softSurface,
                        border = false,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconBadge(Icons.Rounded.MonitorWeight, MaterialTheme.colorScheme.onSurfaceVariant, extra.cardBorder.copy(alpha = 0.5f), size = 38.dp, iconSize = 19.dp)
                            Text(
                                "أكمل الطول والوزن ليظهر مؤشر كتلة الجسم مباشرة أثناء الكتابة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenderOption(
    label: String,
    icon: ImageVector,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = QiwamColors.extra
    val shape = RoundedCornerShape(18.dp)
    val bg by animateColorAsState(
        if (selected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        tween(280), label = "genderBg"
    )
    val border by animateColorAsState(
        if (selected) color else extra.cardBorder,
        tween(280), label = "genderBorder"
    )
    Row(
        modifier.clip(shape).background(bg).border(if (selected) 1.6.dp else 1.dp, border, shape)
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconBadge(icon, if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant, (if (selected) color else extra.cardBorder).copy(alpha = 0.18f), size = 36.dp, iconSize = 19.dp)
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = color, modifier = Modifier.size(19.dp))
    }
}

// ============================================================
// الخطوة 4: الهدف ونمط الحياة
// ============================================================

@Composable
fun OnboardingLifestyleStep(draft: SetupDraft, onDraftChange: (SetupDraft) -> Unit) {
    val extra = QiwamColors.extra
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("ما هدفك ونمط حياتك؟", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    "نضبط سعراتك وبروتينك وتمارينك المقترحة وفق اختياراتك — ويمكنك تعديلها لاحقاً من الإعدادات.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                StepSectionLabel("هدفك الأساسي")
                Goal.entries.forEach { goal ->
                    val spec = goalSpec(goal)
                    SelectableOption(
                        title = goal.label,
                        subtitle = goal.description,
                        icon = spec.first,
                        color = spec.second,
                        selected = draft.goal == goal,
                        onClick = { onDraftChange(draft.copy(goal = goal)) }
                    )
                }
            }
        }

        if (draft.goal != Goal.MAINTAIN) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    StepSectionLabel(if (draft.goal == Goal.LOSE) "وتيرة الخسارة" else "وتيرة الزيادة")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pace.entries.forEach { pace ->
                            ChoicePill(
                                text = pace.label, selected = draft.pace == pace,
                                onClick = { onDraftChange(draft.copy(pace = pace)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = draft.pace,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                        label = "paceDesc"
                    ) { pace ->
                        val desc = when (pace) {
                            Pace.GENTLE -> "تغيير بطيء ومستدام يناسب المبتدئين"
                            Pace.MODERATE -> "الأكثر توازناً وأماناً لمعظم الناس"
                            Pace.FAST -> "أسرع لكن يتطلب التزاماً عالياً"
                        }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                "$desc • نحو ${Fmt.double(pace.weeklyKg, 2)} كغ أسبوعياً",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                StepSectionLabel("مستوى النشاط اليومي")
                ActivityLevel.entries.forEach { level ->
                    SelectableOption(
                        title = level.label,
                        subtitle = level.description,
                        icon = activityIcon(level),
                        color = MaterialTheme.colorScheme.primary,
                        selected = draft.activity == level,
                        onClick = { onDraftChange(draft.copy(activity = level)) },
                        trailing = "×${Fmt.double(level.factor, 3)}"
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                StepSectionLabel("عدد الوجبات اليومية")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 4, 5).forEach { n ->
                        ChoicePill(
                            text = "$n وجبات", selected = draft.mealsPerDay == n,
                            onClick = { onDraftChange(draft.copy(mealsPerDay = n)) },
                            modifier = Modifier.weight(1f),
                            leading = Icons.Rounded.Restaurant
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                StepSectionLabel("مكان التمرين المفضل")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkoutPlace.entries.forEach { place ->
                        ChoicePill(
                            text = place.label, selected = draft.workoutPlace == place,
                            onClick = { onDraftChange(draft.copy(workoutPlace = place)) },
                            modifier = Modifier.weight(1f),
                            leading = placeIcon(place)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepSectionLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(4.dp).height(16.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
    }
}

private fun goalSpec(goal: Goal): Pair<ImageVector, Color> = when (goal) {
    Goal.LOSE -> Icons.Rounded.TrendingDown to Color(0xFFFF8A5B)
    Goal.MAINTAIN -> Icons.Rounded.TrendingFlat to Color(0xFF1F9D6B)
    Goal.GAIN -> Icons.Rounded.TrendingUp to Color(0xFF3D9BE9)
}

private fun activityIcon(level: ActivityLevel): ImageVector = when (level) {
    ActivityLevel.SEDENTARY -> Icons.Rounded.EventSeat
    ActivityLevel.LIGHT -> Icons.Rounded.DirectionsWalk
    ActivityLevel.MODERATE -> Icons.Rounded.DirectionsRun
    ActivityLevel.ACTIVE -> Icons.Rounded.FitnessCenter
    ActivityLevel.VERY_ACTIVE -> Icons.Rounded.LocalFireDepartment
}

private fun placeIcon(place: WorkoutPlace): ImageVector = when (place) {
    WorkoutPlace.HOME -> Icons.Rounded.Home
    WorkoutPlace.GYM -> Icons.Rounded.FitnessCenter
    WorkoutPlace.BOTH -> Icons.Rounded.SyncAlt
}

@Composable
private fun SelectableOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: String? = null
) {
    val extra = QiwamColors.extra
    val shape = RoundedCornerShape(20.dp)
    val bg by animateColorAsState(
        if (selected) color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        tween(260), label = "optionBg"
    )
    val border by animateColorAsState(
        if (selected) color else extra.cardBorder,
        tween(260), label = "optionBorder"
    )
    Row(
        modifier.fillMaxWidth().clip(shape).background(bg).border(if (selected) 1.7.dp else 1.dp, border, shape)
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon, if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant, color.copy(alpha = if (selected) 0.20f else 0.10f), size = 42.dp, iconSize = 22.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
        }
        if (trailing != null) {
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(trailing, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
            }
        }
        if (selected) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = "محدد", tint = color, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun ChoicePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    val bg by animateColorAsState(if (selected) primary else MaterialTheme.colorScheme.surface, tween(240), label = "choiceBg")
    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, tween(240), label = "choiceFg")
    val border by animateColorAsState(if (selected) primary else QiwamColors.extra.cardBorder, tween(240), label = "choiceBorder")
    Surface(
        modifier = modifier, shape = RoundedCornerShape(50), color = bg,
        border = BorderStroke(1.dp, border), onClick = onClick
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
        ) {
            if (leading != null) {
                Icon(leading, null, tint = fg, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium, maxLines = 1)
        }
    }
}

// ============================================================
// مؤشر كتلة الجسم — بطاقة حيّة بشريط متدرّج ومؤشر متحرك
// ============================================================

private data class BmiBand(val from: Float, val to: Float, val color: Color, val label: String)

@Composable
fun BmiStatusCard(bmi: Double) {
    val extra = QiwamColors.extra
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val label: String
    val accent: Color
    val advice: String
    when {
        bmi < 18.5 -> {
            label = "نقص وزن"; accent = extra.water
            advice = "وزنك أقل من النطاق الصحي؛ نراعي ذلك في خطتك وننصح بزيادة متوازنة."
        }
        bmi < 25.0 -> {
            label = "وزن مثالي"; accent = extra.success
            advice = "وزنك ضمن النطاق الصحي المثالي؛ حافظ على نمطك المتوازن."
        }
        bmi < 30.0 -> {
            label = "زيادة وزن"; accent = extra.carbs
            advice = "لديك زيادة طفيفة في الوزن؛ خطتك ستركّز على عادات غذائية مستدامة."
        }
        else -> {
            label = "سمنة"; accent = extra.calorie
            advice = "مؤشر كتلة الجسم مرتفع؛ نراعي ذلك في خطتك وننصح بمتابعة مختص."
        }
    }
    QiwamCard(
        Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false,
        contentPadding = PaddingValues(16.dp), shape = RoundedCornerShape(26.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val animatedAccent by animateColorAsState(accent, tween(450), label = "bmiAccent")
                IconBadge(Icons.Rounded.MonitorWeight, animatedAccent, animatedAccent.copy(alpha = 0.16f), size = 44.dp, iconSize = 23.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("مؤشر كتلة الجسم", style = MaterialTheme.typography.labelMedium, color = muted)
                    AnimatedContent(
                        targetState = label,
                        transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
                        label = "bmiLabel"
                    ) { text ->
                        Text(text, style = MaterialTheme.typography.titleMedium, color = onSurface, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Fmt.double(bmi, 1), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), color = onSurface)
                    Spacer(Modifier.width(4.dp))
                    Text("كغ/م²", style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            BmiScaleBar(bmi = bmi, activeColor = accent)
            Text(advice, style = MaterialTheme.typography.bodySmall, color = muted, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun BmiScaleBar(bmi: Double, activeColor: Color) {
    val extra = QiwamColors.extra
    val minBmi = 14f
    val maxBmi = 40f
    val bands = listOf(
        BmiBand(14f, 18.5f, extra.water, "نقص"),
        BmiBand(18.5f, 25f, extra.success, "مثالي"),
        BmiBand(25f, 30f, extra.carbs, "زيادة"),
        BmiBand(30f, 40f, extra.calorie, "سمنة")
    )
    fun active(index: Int, band: BmiBand): Boolean =
        bmi >= band.from && (bmi < band.to || (index == bands.lastIndex && bmi >= band.to))
    val target = ((bmi.toFloat() - minBmi) / (maxBmi - minBmi)).coerceIn(0f, 1f)
    val animatedMarker by animateFloatAsState(target, tween(550), label = "bmiMarker")
    val animatedColor by animateColorAsState(activeColor, tween(450), label = "bmiBandColor")
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val w = size.width
            val barTop = 8.dp.toPx()
            val barH = 12.dp.toPx()
            val gap = 3.dp.toPx()
            val span = maxBmi - minBmi
            bands.forEachIndexed { index, band ->
                val isActive = active(index, band)
                val x0 = w * (band.from - minBmi) / span + if (index > 0) gap / 2f else 0f
                val x1 = w * (band.to - minBmi) / span - if (index < bands.lastIndex) gap / 2f else 0f
                drawRoundRect(
                    color = if (isActive) band.color else band.color.copy(alpha = 0.22f),
                    topLeft = Offset(x0, barTop),
                    size = Size((x1 - x0).coerceAtLeast(1f), barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                )
            }
            val inset = 9.dp.toPx()
            val cx = inset + (w - inset * 2f) * animatedMarker
            val cy = barTop + barH / 2f
            drawCircle(color = animatedColor.copy(alpha = 0.28f), radius = 13.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = animatedColor, radius = 8.5.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = Color.White, radius = 4.4.dp.toPx(), center = Offset(cx, cy))
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth()) {
                bands.forEachIndexed { index, band ->
                    Box(Modifier.weight(band.to - band.from), contentAlignment = Alignment.Center) {
                        Text(
                            band.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active(index, band)) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (active(index, band)) FontWeight.ExtraBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
