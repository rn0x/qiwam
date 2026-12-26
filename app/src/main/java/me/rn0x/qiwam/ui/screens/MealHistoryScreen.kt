package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.ai.PortionEstimator
import me.rn0x.qiwam.domain.model.AnalyzedMeal
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.EmptyState
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

private fun historyDefaultMealType(): MealType {
    val h = LocalTime.now().hour
    return when {
        h < 11 -> MealType.BREAKFAST
        h < 16 -> MealType.LUNCH
        h < 21 -> MealType.DINNER
        else -> MealType.SNACK
    }
}

/**
 * «سجل الوجبات»: كل وجبة محلّلة تُحفظ هنا تلقائياً مع صورتها وتاريخها وسعراتها ومكوّناتها،
 * ليرجع إليها المستخدم في أي وقت، يفتح تفاصيلها، يعيد مشاركتها، أو يضيفها مجدداً إلى يومياته.
 */
@Composable
fun MealHistoryScreen(
    vm: QiwamViewModel,
    onBack: () -> Unit,
    onOpenMeal: (Long) -> Unit,
    onNewAnalysis: () -> Unit
) {
    val meals by vm.analyzedMeals.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    var shareTarget by remember { mutableStateOf<AnalyzedMeal?>(null) }
    val groups = remember(meals) { meals.groupBy { it.dateKey } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "سجل الوجبات",
            subtitle = if (meals.isEmpty()) "وجباتك المحلّلة تُحفظ هنا تلقائياً" else "${meals.size} وجبة محفوظة • صورها وتفاصيلها ومشاركتها",
            onBack = onBack,
            actions = {
                IconButton(onClick = onNewAnalysis) {
                    Icon(Icons.Rounded.PhotoCamera, "تحليل وجبة جديدة", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        if (meals.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.History,
                title = "لا توجد وجبات محفوظة بعد",
                text = "عند تحليل صورة وجبة نحفظها هنا تلقائياً مع صورتها وتاريخها وسعراتها ومكوّناتها، لترجع إليها وتشاركها في أي وقت.",
                actionLabel = "تحليل وجبة الآن",
                onAction = onNewAnalysis,
                modifier = Modifier.fillMaxSize().padding(bottom = 40.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, top = 6.dp,
                    bottom = BottomNavPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "history_header") {
                    QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconBadge(
                                Icons.Rounded.History, MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), size = 44.dp, iconSize = 22.dp
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("وجباتك المحلّلة محفوظة هنا", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "اضغط أي وجبة لعرض صورتها وتفاصيلها، أو زر المشاركة لإرسال بطاقتها.",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                groups.forEach { (dateKey, dayMeals) ->
                    item(key = "hdr_$dateKey") {
                        val date = DateKeys.parse(dateKey)
                        val label = date?.let { ArabicDates.relativeDay(it) } ?: dateKey
                        Row(
                            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(
                                if (dayMeals.size == 1) "وجبة واحدة" else "${dayMeals.size} وجبات",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(dayMeals, key = { it.id }) { meal ->
                        HistoryMealCard(
                            meal = meal,
                            onOpen = { onOpenMeal(meal.id) },
                            onShare = { shareTarget = meal }
                        )
                    }
                }
            }
        }
    }

    shareTarget?.let { meal ->
        MealShareStyleDialog(
            onDismiss = { shareTarget = null },
            onSelect = { style ->
                shareTarget = null
                vm.shareAnalyzedMeal(meal.id, style)
            }
        )
    }
}

@Composable
private fun HistoryMealCard(meal: AnalyzedMeal, onOpen: () -> Unit, onShare: () -> Unit) {
    val extra = QiwamColors.extra
    QiwamCard(
        Modifier.fillMaxWidth(), onClick = onOpen, contentPadding = PaddingValues(12.dp),
        shape = RoundedCornerShape(22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(84.dp).clip(RoundedCornerShape(18.dp)).background(extra.softSurface),
                contentAlignment = Alignment.Center
            ) {
                val path = meal.imagePath
                if (!path.isNullOrBlank() && File(path).exists()) {
                    AsyncImage(
                        model = File(path), contentDescription = "صورة ${meal.dishName}",
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Rounded.RestaurantMenu, null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        meal.dishName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                    )
                    if (meal.savedToDiary) {
                        Icon(Icons.Rounded.CheckCircle, "مضافة إلى اليوميات", tint = extra.success, modifier = Modifier.size(15.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(mealIcon(meal.mealType), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text(
                        "${meal.mealType.label} • ${Fmt.timeOfDay(meal.createdAt)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = extra.calorie, modifier = Modifier.size(15.dp))
                    Text(
                        "${Fmt.kcal(meal.calories)} سعرة", style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold, color = extra.calorie
                    )
                    Text(
                        "• ${meal.items.size} ${if (meal.items.size == 1) "مكوّن" else "مكوّنات"}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "بروتين ${meal.protein.roundToInt()} غ • كارب ${meal.carbs.roundToInt()} غ • دهون ${meal.fat.roundToInt()} غ",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Surface(shape = CircleShape, color = extra.softSurface, onClick = onShare) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Share, "مشاركة ${meal.dishName}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

/** تفاصيل وجبة محفوظة في السجل: الصورة كاملة، السعرات والماكروز، المكوّنات، والمشاركة/الإضافة/الحذف. */
@Composable
fun MealHistoryDetailScreen(vm: QiwamViewModel, mealId: Long, onBack: () -> Unit) {
    val meals by vm.analyzedMeals.collectAsStateWithLifecycle()
    val meal = meals.firstOrNull { it.id == mealId }
    val extra = QiwamColors.extra
    var showShareStyle by remember { mutableStateOf(false) }
    var showAddToDiary by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showFullPhoto by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = meal?.dishName ?: "تفاصيل الوجبة",
            subtitle = meal?.let { m ->
                val date = DateKeys.parse(m.dateKey)
                val day = date?.let { ArabicDates.relativeDay(it) } ?: m.dateKey
                "$day • ${Fmt.timeOfDay(m.createdAt)}"
            },
            onBack = onBack,
            actions = {
                if (meal != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Rounded.DeleteOutline, "حذف من السجل",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        )
        if (meal == null) {
            EmptyState(
                icon = Icons.Rounded.RestaurantMenu,
                title = "الوجبة غير متاحة",
                text = "لم نعثر على هذه الوجبة في السجل — ربما حُذفت.",
                actionLabel = "رجوع",
                onAction = onBack,
                modifier = Modifier.fillMaxSize().padding(bottom = 40.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, top = 6.dp,
                    bottom = BottomNavPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val imagePath = meal.imagePath
                if (!imagePath.isNullOrBlank() && File(imagePath).exists()) {
                    item(key = "photo") {
                        Box(
                            Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(26.dp))
                                .background(Color(0xFF0B1F1A)).clickable { showFullPhoto = true },
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = File(imagePath), contentDescription = "صورة ${meal.dishName}",
                                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Fullscreen, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text("تكبير الصورة", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }
                }
                item(key = "chips") {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MealInfoChip(mealIcon(meal.mealType), meal.mealType.label)
                        if (meal.sourceLabel.isNotBlank()) MealInfoChip(Icons.Rounded.Psychology, meal.sourceLabel)
                        if (meal.savedToDiary) MealInfoChip(Icons.Rounded.CheckCircle, "مضافة إلى اليوميات", extra.success)
                    }
                }
                item(key = "macros") { HistoryMacrosCard(meal) }
                item(key = "ingredients") { HistoryIngredientsCard(meal) }
                item(key = "actions") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MealResultActionButton(
                            text = "مشاركة", icon = Icons.Rounded.Share, primary = true,
                            onClick = { showShareStyle = true }, modifier = Modifier.weight(1f)
                        )
                        MealResultActionButton(
                            text = "إضافة لليوميات", icon = Icons.Rounded.Add, primary = false,
                            onClick = { showAddToDiary = true }, modifier = Modifier.weight(1f),
                            enabled = meal.items.isNotEmpty()
                        )
                    }
                }
                item(key = "note") {
                    Text(
                        "التقدير آلي وقد يختلف عن الوزن الفعلي. التطبيق إرشادي وليس بديلاً عن استشارة أخصائي تغذية.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }

    if (showShareStyle && meal != null) {
        MealShareStyleDialog(
            onDismiss = { showShareStyle = false },
            onSelect = { style ->
                showShareStyle = false
                vm.shareAnalyzedMeal(meal.id, style)
            }
        )
    }
    if (showAddToDiary && meal != null) {
        AddHistoryMealToDiaryDialog(
            meal = meal,
            onDismiss = { showAddToDiary = false },
            onConfirm = { type ->
                showAddToDiary = false
                vm.addAnalyzedMealToDiary(meal.id, type)
            }
        )
    }
    if (showDeleteConfirm && meal != null) {
        DeleteHistoryMealDialog(
            meal = meal,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                vm.deleteAnalyzedMeal(meal.id)
                onBack()
            }
        )
    }
    if (showFullPhoto) {
        meal?.imagePath?.takeIf { it.isNotBlank() }?.let { path ->
            FullPhotoDialog(path = path, onDismiss = { showFullPhoto = false })
        }
    }
}

@Composable
private fun MealInfoChip(icon: ImageVector, text: String, tint: Color = MaterialTheme.colorScheme.primary) {
    Surface(shape = RoundedCornerShape(50), color = tint.copy(alpha = 0.12f)) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun HistoryMacrosCard(meal: AnalyzedMeal) {
    val extra = QiwamColors.extra
    val proteinKcal = meal.protein * 4.0
    val carbKcal = meal.carbs * 4.0
    val fatKcal = meal.fat * 9.0
    val macrosKcal = proteinKcal + carbKcal + fatKcal
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), containerColor = extra.softSurface, border = false) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Rounded.LocalFireDepartment, extra.calorie, extra.calorie.copy(alpha = 0.16f), size = 48.dp, iconSize = 26.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("السعرات", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Fmt.kcal(meal.calories), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(6.dp))
                        Text("سعرة", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
            }
            if (macrosKcal > 0.5) {
                Row(
                    Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface)
                ) {
                    if (proteinKcal > 0.0) Box(Modifier.weight(proteinKcal.toFloat()).height(8.dp).background(extra.protein))
                    if (carbKcal > 0.0) Box(Modifier.weight(carbKcal.toFloat()).height(8.dp).background(extra.carbs))
                    if (fatKcal > 0.0) Box(Modifier.weight(fatKcal.toFloat()).height(8.dp).background(extra.fat))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryMacroStat("بروتين", "${meal.protein.roundToInt()} غ", Icons.Rounded.FitnessCenter, extra.protein, Modifier.weight(1f))
                HistoryMacroStat("كارب", "${meal.carbs.roundToInt()} غ", Icons.Rounded.Grain, extra.carbs, Modifier.weight(1f))
                HistoryMacroStat("دهون", "${meal.fat.roundToInt()} غ", Icons.Rounded.WaterDrop, extra.fat, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HistoryMacroStat(label: String, value: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HistoryIngredientsCard(meal: AnalyzedMeal) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.RestaurantMenu, MaterialTheme.colorScheme.primary, extra.softSurface, size = 38.dp, iconSize = 19.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("المكوّنات", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (meal.items.isEmpty()) "لا توجد مكوّنات محفوظة"
                        else "${meal.items.size} ${if (meal.items.size == 1) "مكوّن" else "مكوّنات"} • ${PortionEstimator.displayGrams(meal.items.sumOf { it.grams })}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (meal.items.isEmpty()) {
                Text("لم تُحفظ مكوّنات لهذه الوجبة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                meal.items.forEachIndexed { idx, item ->
                    if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    item.nameAr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                                )
                                if (item.isEstimated) {
                                    Surface(shape = RoundedCornerShape(50), color = extra.warning.copy(alpha = 0.16f)) {
                                        Text(
                                            "محتمل", modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall, color = extra.warning, fontWeight = FontWeight.Bold, maxLines = 1
                                        )
                                    }
                                }
                            }
                            Text(
                                "${PortionEstimator.displayGrams(item.grams)} • بروتين ${item.protein.roundToInt()} غ • كارب ${item.carbs.roundToInt()} غ • دهون ${item.fat.roundToInt()} غ",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${item.calories.roundToInt()}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (item.isEstimated) extra.warning else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold, maxLines = 1
                            )
                            Text("سعرة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddHistoryMealToDiaryDialog(meal: AnalyzedMeal, onDismiss: () -> Unit, onConfirm: (MealType) -> Unit) {
    var selected by remember { mutableStateOf(historyDefaultMealType()) }
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("إضافة إلى يوميات اليوم", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${meal.dishName} • ${Fmt.kcal(meal.calories)} سعرة",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                }
                Text("اختر نوع الوجبة:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MealType.entries.chunked(2).forEach { rowTypes ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowTypes.forEach { type ->
                            PillChip(type.label, selected == type, { selected = type }, Modifier.weight(1f))
                        }
                    }
                }
                PrimaryButton(
                    text = "أضف إلى ${selected.label}",
                    onClick = { onConfirm(selected) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = meal.items.isNotEmpty(),
                    icon = Icons.Rounded.Add
                )
            }
        }
    }
}

@Composable
private fun DeleteHistoryMealDialog(meal: AnalyzedMeal, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconBadge(
                        Icons.Rounded.DeleteOutline, MaterialTheme.colorScheme.error,
                        MaterialTheme.colorScheme.error.copy(alpha = 0.13f), size = 42.dp, iconSize = 21.dp
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("حذف الوجبة من السجل؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "«${meal.dishName}» — لن تتأثر عناصر يومياتك.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    "ستُحذف الوجبة المحفوظة وصورتها من «سجل الوجبات» نهائياً، ولا يمكن التراجع عن ذلك.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("إلغاء", onDismiss, Modifier.weight(1f))
                    PrimaryButton(
                        "حذف", onConfirm, Modifier.weight(1f),
                        container = MaterialTheme.colorScheme.error, contentColor = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun FullPhotoDialog(path: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.96f)).clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = File(path), contentDescription = "صورة الوجبة كاملة",
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(10.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
            ) {
                Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White)
            }
        }
    }
}
