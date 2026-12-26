package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.domain.ai.PortionEstimator
import me.rn0x.qiwam.ui.HybridPlanUiState
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.EmptyState
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.MacroBar
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DietPlanScreen(vm: QiwamViewModel, onBack: () -> Unit, onOpenDiary: () -> Unit, onEditConstraints: () -> Unit = onBack) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val dietPlan by vm.dietPlan.collectAsStateWithLifecycle()
    val addedPlanDays by vm.addedPlanDays.collectAsStateWithLifecycle()
    val hybrid by vm.hybridPlanState.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    var selectedDay by rememberSaveable { mutableIntStateOf(0) }
    val np = plan
    val diet = dietPlan
    val activeDayIndex = if (diet != null && !diet.isEmpty) selectedDay.coerceIn(0, diet.days.lastIndex) else 0

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "خطتي الغذائية الذكية", subtitle = "مولّدة محلياً حسب هدفك وتفضيلاتك", onBack = onBack,
            actions = {
                if (diet != null && !diet.isEmpty) {
                    IconButton(onClick = { vm.generateDietPlan() }) { Icon(Icons.Rounded.Refresh, "إعادة توليد", tint = MaterialTheme.colorScheme.primary) }
                    IconButton(onClick = { vm.exportDietPlanImage(activeDayIndex) }) {
                        Icon(Icons.Rounded.Image, "تصدير صورة اليوم", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        )
        if (diet == null || diet.isEmpty) {
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyState(
                    icon = Icons.Rounded.RestaurantMenu, title = "لم تُولّد خطتك الغذائية بعد",
                    text = "خطة 7 أيام تراعي هدفك وتفضيلاتك، بأطعمة سعودية وعربية وعالمية متوفرة محلياً.",
                    actionLabel = "ولّد الخطة الآن", onAction = { vm.generateDietPlan() }
                )
                HybridPlanControls(
                    state = hybrid, onImprove = { vm.improveDietPlanWithGemma() },
                    onCancel = { vm.cancelHybridPlan() }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
                if (diet != null && diet.notes.isNotEmpty()) {
                    QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            diet.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface) }
                        }
                    }
                }
            }
            return@Column
        }
        val dayIndex = selectedDay.coerceIn(0, diet.days.lastIndex)
        val day = diet.days[dayIndex]
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ملخص الخطة
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconBadge(Icons.Rounded.RestaurantMenu, MaterialTheme.colorScheme.primary, extra.softSurface, size = 42.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("خطة ${diet.days.size} أيام المخصصة لك", style = MaterialTheme.typography.titleMedium)
                                Text("هدف ${diet.targetCalories} سعرة • بروتين ${diet.targetProtein} غ يومياً", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val livePlan = np
                                if (livePlan != null && (diet.targetCalories != livePlan.targetCalories || diet.targetProtein != livePlan.proteinG)) {
                                    Text(
                                        "حُدّثت معادلة الاحتياج: هدفك الحالي ${livePlan.targetCalories} سعرة • بروتين ${livePlan.proteinG} غ. اضغط «إعادة توليد» لتحديث الخطة.",
                                        style = MaterialTheme.typography.labelSmall, color = extra.warning, fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PillChip("${diet.days.firstOrNull()?.meals?.size ?: 0} وجبات يومياً", false, {})
                        }
                        diet.notes.take(3).forEach { note ->
                            Text("• $note", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            // التحسين الهجين بالذكاء المحلي (Gemma يقترح والمولّد الحتمي يتحقق ويحسب)
            item {
                HybridPlanControls(
                    state = hybrid, onImprove = { vm.improveDietPlanWithGemma() },
                    onCancel = { vm.cancelHybridPlan() }, modifier = Modifier.fillMaxWidth()
                )
            }
            // أيام الأسبوع
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    diet.days.forEachIndexed { index, _ ->
                        PillChip("اليوم ${index + 1}", dayIndex == index, { selectedDay = index })
                    }
                }
            }
            // إجمالي اليوم
            item {
                QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("ملخص اليوم ${dayIndex + 1}", style = MaterialTheme.typography.titleMedium)
                                Text("${day.meals.size} وجبات • ${day.calories.roundToInt()} سعرة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SurfaceBadge("${(day.calories / diet.targetCalories.coerceAtLeast(1) * 100).roundToInt()}% من الهدف")
                        }
                        MacroBar("بروتين", day.protein, diet.targetProtein, extra.protein)
                        MacroBar("كارب", day.carbs, np?.carbsG ?: 220, extra.carbs)
                        MacroBar("دهون", day.fat, np?.fatG ?: 60, extra.fat)
                        if (abs(day.calories - diet.targetCalories) > diet.targetCalories * 0.12) {
                            Text(
                                "ملاحظة: إجمالي اليوم يختلف عن هدفك بنسبة ${(abs(day.calories - diet.targetCalories) / diet.targetCalories * 100).roundToInt()}% بسبب حدود الحصص الآمنة لكل طعام؛ يمكنك تعديل الكميات عند الإضافة.",
                                style = MaterialTheme.typography.labelSmall, color = extra.warning
                            )
                        }
                    }
                }
            }
            // وجبات اليوم (بقسم لكل وجبة + زر إضافة وجبة واحدة إلى اليوميات)
            day.meals.forEachIndexed { mealIdx, meal ->
                item(key = "${dayIndex}_${meal.type.name}_${meal.title}") {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(15.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                IconBadge(mealIcon(meal.type), MaterialTheme.colorScheme.primary, extra.softSurface, size = 38.dp, iconSize = 20.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(meal.title, style = MaterialTheme.typography.titleMedium)
                                    Text(meal.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${meal.calories.roundToInt()} سعرة", style = MaterialTheme.typography.titleSmall, color = extra.protein, fontWeight = FontWeight.ExtraBold)
                                    Text("${meal.protein.roundToInt()} غ بروتين", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            meal.items.forEachIndexed { idx, item ->
                                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(item.nameAr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${PortionEstimator.displayGrams(item.grams)} • بروتين ${item.protein.roundToInt()} غ • كارب ${item.carbs.roundToInt()} غ • دهون ${item.fat.roundToInt()} غ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("${item.calories.roundToInt()} سعرة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (meal.note.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                    Text(meal.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                    onClick = { vm.addDietMealToDiary(dayIndex, mealIdx) }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                        Text(
                                            "أضف هذه الوجبة ليومياتي",
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // إضافة اليوم (تُقفل بعد الإضافة لمنع التكرار)
            item {
                val dayAdded = dayIndex in addedPlanDays
                PrimaryButton(
                    if (dayAdded) "تمت إضافة وجبات اليوم ${dayIndex + 1} إلى يومياتي"
                    else "أضف وجبات اليوم ${dayIndex + 1} إلى يومياتي",
                    { if (!dayAdded) { vm.addDietDayToDiary(dayIndex); onOpenDiary() } },
                    Modifier.fillMaxWidth(),
                    enabled = !dayAdded,
                    icon = if (dayAdded) Icons.Rounded.CheckCircle else Icons.Rounded.Check
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("إعادة توليد الخطة", { vm.generateDietPlan() }, Modifier.weight(1f), icon = Icons.Rounded.Refresh)
                    SecondaryButton("تعديل القيود", onEditConstraints, Modifier.weight(1f))
                }
            }
            // تصدير صورة اليوم المحدد فقط (بطاقة 4:5 احترافية بأيقونات الماكروز)
            item {
                PrimaryButton(
                    "تصدير صورة اليوم ${dayIndex + 1}",
                    { vm.exportDietPlanImage(dayIndex) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Image
                )
            }
            item {
                InfoBanner("هذه الخطة إرشادية وليست بديلاً عن استشارة طبيب أو أخصائي تغذية، خاصة مع الأمراض المزمنة أو الحمل. راجع بياناتك من الإعدادات ثم أعد التوليد عند أي تغيير.")
            }
        }
    }
}

@Composable
private fun HybridPlanControls(
    state: HybridPlanUiState,
    onImprove: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    QiwamCard(modifier, containerColor = QiwamColors.extra.softSurface, border = false, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface, size = 38.dp, iconSize = 20.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("تحسين الخطة بالذكاء المحلي (Gemma)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Gemma يقترح أفكار وجبات لكل وجبة بالأسماء فقط، والتطبيق يطابقها مع قاعدة الغذاء ويتحقق من الترابط ويحسب السعرات حتمياً.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (state.running) {
                val fraction = if (state.totalRequests > 0) state.doneRequests.toFloat() / state.totalRequests else 0f
                LinearProgressIndicator(
                    progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "${state.stage.ifBlank { "جارٍ التحسين…" }} (${state.doneRequests}/${state.totalRequests.coerceAtLeast(1)})",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SecondaryButton("إلغاء التحسين", onCancel, Modifier.fillMaxWidth())
            } else {
                PrimaryButton(
                    if (state.usedHybrid) "إعادة التحسين بالذكاء المحلي" else "تحسين الخطة بالذكاء المحلي",
                    onImprove, Modifier.fillMaxWidth(), icon = Icons.Rounded.AutoAwesome
                )
                if (state.report.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        Text(state.report, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SurfaceBadge(text: String) {
    androidx.compose.material3.Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)) {
        Text(text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
    }
}
