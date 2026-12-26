package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.model.Goal
import me.rn0x.qiwam.domain.nutrition.MealGoal
import me.rn0x.qiwam.domain.nutrition.MealNutrition
import me.rn0x.qiwam.domain.nutrition.MealTableMeal
import me.rn0x.qiwam.domain.nutrition.MealTableVariation
import me.rn0x.qiwam.domain.nutrition.MealTablesData
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.EmptyState
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.parseHexColor
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.util.Locale
import kotlin.math.roundToInt

/** رابط أصل التطبيق لصور الوجبات المضمّنة في assets (تعمل دون إنترنت). */
fun mealAssetUrl(path: String): String = "file:///android_asset/$path"

private fun goalIcon(id: String): ImageVector = when (id) {
    "cut" -> Icons.Rounded.Whatshot
    "bulk" -> Icons.Rounded.AutoGraph
    else -> Icons.Rounded.Insights
}

private fun defaultCaloriesFor(goal: MealGoal): Int = when (goal.id) {
    "cut" -> 2000
    "maintain" -> 2500
    "bulk" -> 3000
    else -> goal.recommendedCalories.firstOrNull() ?: 2000
}

private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)

private fun fmtInt1(v: Double): String {
    val r = (v * 10).roundToInt() / 10.0
    return if (r == r.toInt().toDouble()) Fmt.int(r.toInt()) else String.format(Locale.US, "%.1f", r)
}

/**
 * شاشة «جداول التغذية»: 3 أهداف (تنشيف/محافظة/تضخيم) × 5 مستويات سعرات (1600–3500)
 * × 3 قوائم يومية لكل جدول، مع 4 وجبات لكل قائمة: صورة حقيقية + مكوّنات + ماكروز وفحص كامل للمعادن والفيتامينات.
 */
@Composable
fun MealTablesScreen(
    vm: QiwamViewModel,
    onBack: () -> Unit,
    initialGoal: String? = null,
    initialCalories: Int? = null,
    initialVariation: Int = 0,
    initialMealDialog: Int = -1,
    initialShowMethod: Boolean = false
) {
    val data = vm.mealTables
    val profile by vm.profile.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra

    if (data.goals.isEmpty() || data.cells.isEmpty()) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            QiwamTopBar(title = "جداول التغذية", subtitle = "محسوبة السعرات والماكروز", onBack = onBack)
            EmptyState(
                icon = Icons.Rounded.RestaurantMenu,
                title = "تعذّر تحميل الجداول",
                text = "ملف الجداول الغذائية غير متوفر في التطبيق. أعد تثبيت النسخة للتأكد من سلامة الملفات.",
                modifier = Modifier.fillMaxWidth().padding(24.dp)
            )
        }
        return
    }

    val goals = data.goals
    val initialGoalId = remember {
        initialGoal?.takeIf { id -> goals.any { it.id == id } }
            ?: when (profile?.goal) {
                Goal.LOSE -> "cut"
                Goal.MAINTAIN -> "maintain"
                Goal.GAIN -> "bulk"
                null -> "cut"
            }
    }
    var goalId by rememberSaveable { mutableStateOf(initialGoalId) }
    val goal = goals.firstOrNull { it.id == goalId } ?: goals.first()
    val goalColor = parseHexColor(goal.color, MaterialTheme.colorScheme.primary)
    val levels = data.calorieLevels.ifEmpty { listOf(1600, 2000, 2500, 3000, 3500) }
    var calories by rememberSaveable {
        mutableIntStateOf((initialCalories ?: defaultCaloriesFor(goal)).coerceIn(levels.min(), levels.max()))
    }
    var variationIndex by rememberSaveable { mutableIntStateOf(initialVariation) }
    val cell = data.cells.firstOrNull { it.goal == goal.id && it.targetCalories == calories }
        ?: data.cells.firstOrNull { it.goal == goal.id && it.targetCalories == defaultCaloriesFor(goal) }
        ?: data.cells.firstOrNull { it.goal == goal.id }
        ?: data.cells.first()
    val variation = cell.variations.getOrNull(variationIndex) ?: cell.variations.firstOrNull()
    var detailMeal by remember { mutableStateOf<MealTableMeal?>(null) }
    var showMethod by remember { mutableStateOf(initialShowMethod) }

    LaunchedEffect(Unit) {
        if (initialMealDialog >= 0) {
            detailMeal = cell.variations.getOrNull(variationIndex.coerceAtLeast(0))?.meals?.getOrNull(initialMealDialog)
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "جداول التغذية",
            subtitle = "محسوبة السعرات والماكروز • دون إنترنت",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showMethod = true }) {
                    Icon(Icons.Rounded.Info, "كيف تُحسب الجداول", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp, end = 20.dp, top = 6.dp,
                bottom = BottomNavPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1) اختيار الهدف
            item(key = "goal_picker") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("اختر هدفك", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text("3 أهداف غذائية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        goals.forEach { g ->
                            val selected = g.id == goal.id
                            val c = parseHexColor(g.color, MaterialTheme.colorScheme.primary)
                            Surface(
                                onClick = {
                                    if (g.id != goal.id) {
                                        goalId = g.id
                                        calories = defaultCaloriesFor(g)
                                        variationIndex = 0
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) c.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) c else extra.cardBorder)
                            ) {
                                Column(
                                    Modifier.padding(horizontal = 6.dp, vertical = 11.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    IconBadge(goalIcon(g.id), c, c.copy(alpha = 0.16f), size = 34.dp, iconSize = 18.dp)
                                    Text(g.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = if (selected) c else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                    Text(
                                        "${g.proteinRatio}/${g.carbsRatio}/${g.fatRatio}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2) وصف الهدف ونسب الماكروز
            item(key = "goal_desc") {
                QiwamCard(
                    Modifier.fillMaxWidth(),
                    containerColor = goalColor.copy(alpha = 0.08f),
                    border = false,
                    contentPadding = PaddingValues(14.dp),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(goal.subtitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = goalColor, modifier = Modifier.weight(1f))
                            RatioBadge("بروتين ${goal.proteinRatio}%", extra.protein)
                            RatioBadge("كارب ${goal.carbsRatio}%", extra.carbs)
                            RatioBadge("دهون ${goal.fatRatio}%", extra.fat)
                        }
                        Text(goal.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                    }
                }
            }

            // 3) مستويات السعرات
            item(key = "calorie_picker") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("السعرات اليومية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(goalColor))
                            Text("النقطة = مستوى موصى به لهدفك", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        levels.forEach { cal ->
                            val selected = cal == calories
                            val recommended = cal in goal.recommendedCalories
                            Surface(
                                onClick = { calories = cal; variationIndex = 0 },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) goalColor else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (selected) goalColor else extra.cardBorder)
                            ) {
                                Column(
                                    Modifier.padding(vertical = 9.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        Fmt.int(cal),
                                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 18.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        "سعرة",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                                        color = if (selected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Box(
                                        Modifier.padding(top = 2.dp).size(5.dp).clip(CircleShape)
                                            .background(
                                                when {
                                                    selected && recommended -> extra.lime
                                                    selected -> Color.Transparent
                                                    recommended -> goalColor
                                                    else -> Color.Transparent
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4) رأس الجدول المختار
            item(key = "table_header_${cell.id}") {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(15.dp), shape = RoundedCornerShape(24.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconBadge(Icons.Rounded.RestaurantMenu, goalColor, goalColor.copy(alpha = 0.14f), size = 42.dp, iconSize = 22.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(cell.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "${cell.variations.size} قوائم يومية • ${cell.variations.sumOf { it.meals.size }} وجبة جاهزة • محسوبة لكل وجبة",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (cell.recommended) {
                                Surface(shape = RoundedCornerShape(50), color = goalColor.copy(alpha = 0.14f)) {
                                    Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = goalColor, modifier = Modifier.size(13.dp))
                                        Text("موصى به", style = MaterialTheme.typography.labelSmall, color = goalColor, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Text(cell.levelNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TargetTile("السعرات", Fmt.int(cell.target.calories), "سعرة", goalColor, Modifier.weight(1f))
                            TargetTile("بروتين", Fmt.int(cell.target.proteinG.roundToInt()), "غ • ${cell.target.proteinPct}%", extra.protein, Modifier.weight(1f))
                            TargetTile("كارب", Fmt.int(cell.target.carbsG.roundToInt()), "غ • ${cell.target.carbsPct}%", extra.carbs, Modifier.weight(1f))
                            TargetTile("دهون", Fmt.int(cell.target.fatG.roundToInt()), "غ • ${cell.target.fatPct}%", extra.fat, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallInfoPill(Icons.Rounded.WaterDrop, "ماء ${Fmt.int(cell.target.waterMl)} مل", extra.water, Modifier.weight(1f))
                            SmallInfoPill(Icons.Rounded.Restaurant, "ألياف ${cell.target.fiberG} غ", extra.protein, Modifier.weight(1f))
                        }
                    }
                }
            }

            // 5) اختيار قائمة اليوم
            item(key = "variation_picker") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("قوائم اليوم", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text("${cell.variations.size} قوائم مختلفة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        cell.variations.forEachIndexed { idx, v ->
                            val selected = idx == variationIndex
                            Surface(
                                onClick = { variationIndex = idx },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) goalColor.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) goalColor else extra.cardBorder)
                            ) {
                                Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        v.name,
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 15.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selected) goalColor else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center, maxLines = 2
                                    )
                                    Text(
                                        v.theme,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(shape = RoundedCornerShape(50), color = if (selected) goalColor else extra.softSurface) {
                                        Text(
                                            "${Fmt.int(v.totals.kcal)} سعرة",
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6) ملخص قائمة اليوم المختارة
            if (variation != null) {
                item(key = "variation_summary_${variation.id}") {
                    VariationSummaryCard(variation = variation, goalColor = goalColor)
                }

                // 7) الوجبات
                itemsIndexed(variation.meals, key = { _, meal -> meal.id }) { index, meal ->
                    MealTableCard(
                        index = index,
                        meal = meal,
                        accent = goalColor,
                        onOpenDetails = { detailMeal = meal },
                        onAdd = { vm.addMealTableMealToDiary(meal) }
                    )
                }

                // 8) إضافة اليوم كاملاً
                item(key = "variation_add_${variation.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Surface(
                            onClick = { vm.addMealTableVariationToDiary(variation, cell.title) },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = goalColor
                        ) {
                            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("أضف اليوم كاملاً إلى يومياتي", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Text(
                            "${variation.name} — ${variation.theme} • ${variation.meals.size} وجبات بإجمالي ${Fmt.int(variation.totals.kcal)} سعرة — تُضاف كلها دفعة واحدة إلى يومياتك.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 9) نصائح الهدف والملاحظة العلمية
            item(key = "tips_card") {
                QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(15.dp), shape = RoundedCornerShape(24.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconBadge(Icons.Rounded.Lightbulb, goalColor, goalColor.copy(alpha = 0.14f), size = 34.dp, iconSize = 18.dp)
                            Text("نصائح لهدف ${goal.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        }
                        cell.tips.forEach { tip ->
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Box(Modifier.padding(top = 7.dp).size(4.dp).clip(CircleShape).background(goalColor))
                                Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item(key = "method_footer") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(onClick = { showMethod = true }, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Description, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(15.dp))
                            Text("كيف تُحسب هذه الجداول؟", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(data.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, lineHeight = 16.sp)
                }
            }
        }
    }

    detailMeal?.let { meal ->
        MealDetailsDialog(
            meal = meal,
            accent = goalColor,
            onDismiss = { detailMeal = null },
            onAdd = {
                vm.addMealTableMealToDiary(meal)
                detailMeal = null
            }
        )
    }

    if (showMethod) {
        MealTablesMethodDialog(data = data, onDismiss = { showMethod = false })
    }
}

@Composable
private fun RatioBadge(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.14f)) {
        Text(
            text, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = color, fontWeight = FontWeight.Bold, maxLines = 1
        )
    }
}

@Composable
private fun TargetTile(label: String, value: String, sub: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.09f)).padding(vertical = 9.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 21.sp), color = color, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun SmallInfoPill(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.10f)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun VariationSummaryCard(variation: MealTableVariation, goalColor: Color) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(15.dp), shape = RoundedCornerShape(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${variation.name} — ${variation.theme}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(variation.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MacroCell(Fmt.int(variation.totals.kcal), "سعرة", goalColor, Modifier.weight(1f))
                MacroCell(fmtInt1(variation.totals.protein), "بروتين غ", extra.protein, Modifier.weight(1f))
                MacroCell(fmtInt1(variation.totals.carbs), "كارب غ", extra.carbs, Modifier.weight(1f))
                MacroCell(fmtInt1(variation.totals.fat), "دهون غ", extra.fat, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "ألياف ${fmtInt1(variation.totals.fiber)} غ • سكريات ${fmtInt1(variation.totals.sugar)} غ • صوديوم ${Fmt.int(variation.totals.sodium.roundToInt())} ملغ",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                val pct = (variation.totals.kcal * 100.0 / variation.target.calories.coerceAtLeast(1)).roundToInt()
                Surface(shape = RoundedCornerShape(50), color = goalColor.copy(alpha = 0.14f)) {
                    Text("$pct% من الهدف", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = goalColor, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MacroCell(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(15.dp)).background(color.copy(alpha = 0.11f)).padding(vertical = 8.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, lineHeight = 19.sp), color = color, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun MealTableCard(
    index: Int,
    meal: MealTableMeal,
    accent: Color,
    onOpenDetails: () -> Unit,
    onAdd: () -> Unit
) {
    val extra = QiwamColors.extra
    val typeColor = when (meal.mealType.name) {
        "BREAKFAST" -> extra.gold
        "LUNCH" -> extra.protein
        "DINNER" -> extra.fat
        else -> extra.carbs
    }
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), shape = RoundedCornerShape(26.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // رأس الوجبة: صورة حقيقية + وصف + وقت
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // صورة حقيقية للوجبة: تملأ الإطار بحواف دائرية دون خلفية شفافة
                Box(
                    Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)).background(accent.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (meal.image.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(mealAssetUrl(meal.image)).crossfade(200).build(),
                            contentDescription = meal.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.Restaurant, null, tint = accent.copy(alpha = 0.5f), modifier = Modifier.size(34.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = typeColor.copy(alpha = 0.14f)) {
                            Text(
                                "${index + 1}. ${meal.mealType.label}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = typeColor, fontWeight = FontWeight.ExtraBold, maxLines = 1
                            )
                        }
                        if (meal.time.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Rounded.AccessTime, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(11.dp))
                                Text(meal.time, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                    Text(meal.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp), fontWeight = FontWeight.ExtraBold)
                    if (meal.description.isNotBlank()) {
                        Text(meal.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp)
                    }
                }
            }

            // ماكروز الوجبة
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MacroCell(Fmt.int(meal.nutrition.kcal), "سعرة", accent, Modifier.weight(1f))
                MacroCell("${fmt1(meal.nutrition.protein)} غ", "بروتين", extra.protein, Modifier.weight(1f))
                MacroCell("${fmt1(meal.nutrition.carbs)} غ", "كارب", extra.carbs, Modifier.weight(1f))
                MacroCell("${fmt1(meal.nutrition.fat)} غ", "دهون", extra.fat, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "ألياف ${fmt1(meal.nutrition.fiber)} غ • سكريات ${fmt1(meal.nutrition.sugar)} غ • صوديوم ${Fmt.int(meal.nutrition.sodium.roundToInt())} ملغ",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "الوزن ≈ ${Fmt.int(meal.totalGrams)} غ",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, maxLines = 1
                )
            }

            Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))

            // المكوّنات
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Restaurant, null, tint = accent, modifier = Modifier.size(15.dp))
                Text("المكوّنات (${meal.ingredients.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                if (meal.note.isNotBlank()) {
                    Spacer(Modifier.weight(1f))
                    Text(meal.note, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                meal.ingredients.forEach { ing ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.padding(top = 6.dp).size(5.dp).clip(CircleShape).background(accent.copy(alpha = 0.65f)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(ing.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(ing.amount, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            "${Fmt.int(ing.kcal)} سعرة",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, maxLines = 1
                        )
                    }
                }
            }

            // أزرار الوجبة
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onAdd,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = accent
                ) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("أضف ليومياتي", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
                Surface(
                    onClick = onOpenDetails,
                    modifier = Modifier.weight(0.82f).height(42.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Rounded.Info, null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("التفاصيل والفيتامينات", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun MealDetailsDialog(
    meal: MealTableMeal,
    accent: Color,
    onDismiss: () -> Unit,
    onAdd: () -> Unit
) {
    val extra = QiwamColors.extra
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(
            Modifier.fillMaxWidth().fillMaxHeight(0.88f),
            containerColor = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(0.dp),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(Modifier.fillMaxSize()) {
                // رأس ثابت
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)).background(accent.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                            if (meal.image.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current).data(mealAssetUrl(meal.image)).build(),
                                    contentDescription = meal.name, contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.Restaurant, null, tint = accent.copy(alpha = 0.5f), modifier = Modifier.size(28.dp))
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${meal.mealType.label} • ${meal.time}".trim(' ', '•'), style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                            Text(meal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                    }
                    if (meal.description.isNotBlank()) Text(meal.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                // محتوى قابل للتمرير
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // الماكروز الرئيسية
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MacroCell(Fmt.int(meal.nutrition.kcal), "سعرة", accent, Modifier.weight(1f))
                        MacroCell("${fmt1(meal.nutrition.protein)} غ", "بروتين", extra.protein, Modifier.weight(1f))
                        MacroCell("${fmt1(meal.nutrition.carbs)} غ", "كارب", extra.carbs, Modifier.weight(1f))
                        MacroCell("${fmt1(meal.nutrition.fat)} غ", "دهون", extra.fat, Modifier.weight(1f))
                    }

                    // المكوّنات وقيمها
                    DetailSectionTitle("المكوّنات والقيم لكل مكوّن")
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        meal.ingredients.forEach { ing ->
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(extra.softSurface).padding(horizontal = 11.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(ing.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(ing.amount, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                Text(
                                    "${Fmt.int(ing.kcal)} سعرة • بروتين ${fmt1(ing.protein)} غ • كارب ${fmt1(ing.carbs)} غ • دهون ${fmt1(ing.fat)} غ",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // المعادن والفيتامينات
                    DetailSectionTitle("المعادن والفيتامينات (لكل وجبة)")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val rows = listOf(
                            Triple("ألياف", meal.nutrition.fiber, "غ"),
                            Triple("سكريات", meal.nutrition.sugar, "غ"),
                            Triple("دهون مشبعة", meal.nutrition.satFat, "غ"),
                            Triple("صوديوم", meal.nutrition.sodium, "ملغ"),
                            Triple("بوتاسيوم", meal.nutrition.potassium, "ملغ"),
                            Triple("كالسيوم", meal.nutrition.calcium, "ملغ"),
                            Triple("حديد", meal.nutrition.iron, "ملغ"),
                            Triple("مغنيسيوم", meal.nutrition.magnesium, "ملغ"),
                            Triple("زنك", meal.nutrition.zinc, "ملغ"),
                            Triple("فيتامين C", meal.nutrition.vitC, "ملغ"),
                            Triple("فيتامين D", meal.nutrition.vitD, "مكغ"),
                            Triple("فيتامين B12", meal.nutrition.vitB12, "مكغ"),
                            Triple("فيتامين A", meal.nutrition.vitA, "مكغ"),
                        )
                        rows.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                pair.forEach { (label, value, unit) ->
                                    Row(
                                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(extra.softSurface).padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        Text("${fmtInt1(value)} $unit", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    Text(
                        "القيم محسوبة من مجموع المكوّنات وفق USDA SR Legacy لكل 100غ؛ الأرقام تقديرية وقد تختلف بحسب الماركة وطريقة الطهي.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp
                    )
                }
                // زر الإضافة الثابت
                Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)) {
                    Surface(onClick = onAdd, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp), color = accent) {
                        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("أضف الوجبة إلى ${meal.mealType.label}", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailSectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun MealTablesMethodDialog(data: MealTablesData, onDismiss: () -> Unit) {
    val extra = QiwamColors.extra
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(
            Modifier.fillMaxWidth().fillMaxHeight(0.86f),
            containerColor = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(0.dp),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Description, MaterialTheme.colorScheme.primary, extra.softSurface, size = 40.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("كيف تُحسب الجداول؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text("منهجية علمية محلية دون إنترنت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    MethodParagraph(
                        "1) حساب المكوّنات",
                        "تُحسب سعرات وبروتين وكارب ودهون كل وجبة من مجموع مكوّناتها بالغرام وفق قاعدة USDA FoodData Central (SR Legacy) لكل 100غ، ثم تُجمع المعادن والفيتامينات (ألياف، سكريات، صوديوم، دهون مشبعة، بوتاسيوم، كالسيوم، حديد، مغنيسيوم، زنك، فيتامين C وD وB12 وA) بنفس الطريقة."
                    )
                    MethodParagraph(
                        "2) مطابقة السعرات والماكروز",
                        "تُضبط حصص كل قائمة لتطابق مستوى السعرات المعلن (1600/2000/2500/3000/3500) بهامش ±1%، وتُوازن نسب الماكروز حسب الهدف: تنشيف 30/40/30، محافظة 25/45/30، تضخيم 25/50/25 (بروتين/كارب/دهون)."
                    )
                    MethodParagraph(
                        "3) الوجبات والقوائم",
                        "لكل جدول 3 قوائم يومية مختلفة الأطباق والمكوّنات، وكل قائمة 4 وجبات (فطور، غداء، عشاء، سناك) بصور طعام حقيقية ووصف ومكوّنات كاملة. نفس القائمة تتدرّج حصصها بين مستويات السعرات."
                    )
                    MethodParagraph(
                        "4) الماء والألياف",
                        "إرشاد الماء 30–35 مل لكل كغ من الوزن المرجعي (وزنك الفعلي للوزن الطبيعي، ووزن معدّل عند السمنة)؛ تُعرض قيم تقريبية 2000–4000 مل حسب المستوى. الألياف المستهدفة 14غ لكل 1000 سعرة. أضف الماء والخطوات من الشاشة الرئيسية."
                    )
                    MethodParagraph(
                        "5) ملاحظات صحية",
                        data.disclaimer
                    )
                    QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(12.dp), shape = RoundedCornerShape(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("المصادر والصور", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("• القيم الغذائية: USDA FoodData Central — SR Legacy (2018).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("• صور الوجبات: صور فوتوغرافية حقيقية من Wikimedia Commons (رخص CC0 وCC BY وCC BY-SA) وFoodiesFeed (CC0) مع قصّ وتصغير وضغط إلى WebP.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("• رقم إصدار البيانات: ${data.version} • آخر تحديث: ${data.updated}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Surface(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primary) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("فهمت، شكراً", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MethodParagraph(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
    }
}
