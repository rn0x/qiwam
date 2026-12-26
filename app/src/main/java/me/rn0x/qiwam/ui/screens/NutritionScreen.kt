package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import me.rn0x.qiwam.Routes
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.ai.IngredientLibrary
import me.rn0x.qiwam.domain.ai.NutritionFood
import me.rn0x.qiwam.domain.model.MealEntry
import me.rn0x.qiwam.domain.model.MealType
import me.rn0x.qiwam.domain.nutrition.DietPlanner
import me.rn0x.qiwam.domain.nutrition.MealSlot
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.RingProgress
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

fun mealIcon(type: MealType): ImageVector = when (type) {
    MealType.BREAKFAST -> Icons.Rounded.FreeBreakfast
    MealType.LUNCH -> Icons.Rounded.LunchDining
    MealType.DINNER -> Icons.Rounded.DinnerDining
    MealType.SNACK -> Icons.Rounded.Cookie
}

private fun itemsCountLabel(n: Int): String = when {
    n == 0 -> "لا عناصر"
    n == 1 -> "عنصر واحد"
    n == 2 -> "عنصران"
    n in 3..10 -> "$n عناصر"
    else -> "$n عنصراً"
}

@Composable
private fun mealAccent(type: MealType): Color = when (type) {
    MealType.BREAKFAST -> QiwamColors.extra.gold
    MealType.LUNCH -> QiwamColors.extra.protein
    MealType.DINNER -> QiwamColors.extra.fat
    MealType.SNACK -> QiwamColors.extra.water
}

@Composable
fun NutritionScreen(vm: QiwamViewModel, onNavigate: (String) -> Unit) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val todayMeals by vm.todayMeals.collectAsStateWithLifecycle()
    val dietPlan by vm.dietPlan.collectAsStateWithLifecycle()
    val analyzedMeals by vm.analyzedMeals.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    val nutritionPlan = plan
    var pickerMeal by remember { mutableStateOf<MealType?>(null) }
    var clearTarget by remember { mutableStateOf<Pair<Int, MealSlot>?>(null) }

    val consumed = todayMeals.sumOf { it.calories }.roundToInt()
    val target = nutritionPlan?.targetCalories ?: 2000

    // أقسام الوجبات والميزانيات تتبع «عدد الوجبات اليومية» في الملف الشخصي (3 أو 4 أو 5)
    val mealsPerDay = (profile?.mealsPerDay ?: 4).coerceIn(3, 5)
    val slots = remember(mealsPerDay) { DietPlanner.mealSlots(mealsPerDay) }
    val shares = remember(mealsPerDay) { NutritionCalculator.mealShares(mealsPerDay) }
    val twoSnackMode = slots.size >= 5
    val snackHour: Map<Long, Int> = remember(todayMeals) {
        todayMeals.filter { it.mealType == MealType.SNACK }
            .associate { it.id to Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).hour }
    }
    // عناصر كل فتحة وجبة: عند 5 وجبات تُقسم الوجبات الخفيفة إلى صباحية (قبل 4 م) ومسائية (بعد 4 م)
    // وتُستخدم أولاً وسوم الخطة («وجبة خفيفة ١/٢») عند الإضافة من الخطة الأسبوعية.
    fun entriesFor(slotIndex: Int): List<MealEntry> {
        val slot = slots.getOrNull(slotIndex) ?: return emptyList()
        if (slot.type != MealType.SNACK || !twoSnackMode) return todayMeals.filter { it.mealType == slot.type }
        val snackIdx = slots.take(slotIndex).count { it.type == MealType.SNACK } // 0 = الأولى، 1 = الثانية
        return todayMeals.filter { e ->
            if (e.mealType != MealType.SNACK) return@filter false
            val g = e.groupName.orEmpty()
            val tagged = when {
                g.contains("خفيفة ٢") || g.contains("خفيفة 2") -> 1
                g.contains("خفيفة ١") || g.contains("خفيفة 1") -> 0
                else -> -1
            }
            if (tagged >= 0) tagged == snackIdx
            else ((snackHour[e.id] ?: 0) >= 16) == (snackIdx == 1)
        }
    }
    val kcalBySlot = slots.indices.map { i -> entriesFor(i).sumOf { it.calories }.roundToInt() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "التغذية", subtitle = ArabicDates.full(LocalDate.now()),
            actions = {
                IconButton(onClick = { onNavigate(Routes.MEAL_SCAN) }) { Icon(Icons.Rounded.CameraAlt, "إضافة وجبة", tint = MaterialTheme.colorScheme.primary) }
                IconButton(onClick = { onNavigate(Routes.BARCODE) }) { Icon(Icons.Rounded.QrCodeScanner, "ماسح الباركود", tint = MaterialTheme.colorScheme.primary) }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 92.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1) بطاقة «توزيع وجبات اليوم»: ميزانية كل وجبة من الهدف اليومي (بديل غير مكرر لبطاقة الرئيسية)
            item(key = "hero") {
                MealBudgetCard(
                    target = target,
                    consumed = consumed,
                    slots = slots,
                    shares = shares,
                    kcalBySlot = kcalBySlot
                )
            }

            // 2) بوابة «جداول التغذية المحسوبة» (الميزة الجديدة)
            item(key = "tables_banner") {
                MealTablesBanner { onNavigate(Routes.MEAL_TABLES) }
            }

            // 3) إجراءات سريعة
            item(key = "quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("أدوات سريعة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 2.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NutritionActionCard("إضافة وجبة", "صورة • وصف • صوت", Icons.Rounded.Add, extra.calorie, Modifier.weight(1f)) { onNavigate(Routes.MEAL_SCAN) }
                        NutritionActionCard("خطة غذائية", if (dietPlan == null) "ولّد خطتك" else "${dietPlan?.days?.size ?: 0} أيام جاهزة", Icons.Rounded.RestaurantMenu, extra.protein, Modifier.weight(1f)) { onNavigate(Routes.DIET_PLAN) }
                        NutritionActionCard("ماسح المنتجات", "باركود محلي", Icons.Rounded.QrCodeScanner, extra.fat, Modifier.weight(1f)) { onNavigate(Routes.BARCODE) }
                    }
                }
            }

            // 4) سجل الوجبات المحلّلة
            item(key = "meal_history") {
                QiwamCard(
                    Modifier.fillMaxWidth(), onClick = { onNavigate(Routes.MEAL_HISTORY) },
                    contentPadding = PaddingValues(14.dp), shape = RoundedCornerShape(22.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBadge(Icons.Rounded.History, extra.gold, extra.gold.copy(alpha = 0.15f), size = 44.dp, iconSize = 22.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("سجل الوجبات المحلّلة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text(
                                if (analyzedMeals.isEmpty()) "وجباتك المحلّلة وصورها تُحفظ هنا تلقائياً"
                                else "${analyzedMeals.size} وجبة محفوظة • صورها وتفاصيلها ومشاركتها في أي وقت",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // 5) عنوان وجبات اليوم
            item(key = "meals_title") {
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("وجبات اليوم", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text("${itemsCountLabel(todayMeals.size)} • ${Fmt.int(consumed)} سعرة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // 6) بطاقات الوجبات حسب «عدد الوجبات اليومية» في الملف الشخصي (3 أو 4 أو 5)
            itemsIndexed(slots, key = { idx, slot -> "${slot.type.name}_$idx" }) { slotIdx, slot ->
                val entries = entriesFor(slotIdx)
                val mealKcal = entries.sumOf { it.calories }.roundToInt()
                val mealProtein = entries.sumOf { it.protein }
                val mealCarbs = entries.sumOf { it.carbs }
                val mealFat = entries.sumOf { it.fat }
                val accent = mealAccent(slot.type)
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(15.dp), shape = RoundedCornerShape(24.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            IconBadge(mealIcon(slot.type), accent, accent.copy(alpha = 0.14f), size = 40.dp, iconSize = 20.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(slot.title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                Text(
                                    if (entries.isEmpty()) slot.subtitle else "${itemsCountLabel(entries.size)} • ${Fmt.int(mealKcal)} سعرة",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (entries.isNotEmpty()) {
                                MealHeaderActionButton(
                                    text = "تفريغ", icon = Icons.Rounded.DeleteSweep,
                                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                                    contentColor = MaterialTheme.colorScheme.error,
                                    onClick = { clearTarget = slotIdx to slot }
                                )
                            }
                            MealHeaderActionButton(
                                text = "إضافة", icon = Icons.Rounded.Add,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = { pickerMeal = slot.type }
                            )
                        }
                        if (entries.isEmpty()) {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.softSurfaceAlt).padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Restaurant, null, tint = accent.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                                Text(
                                    when (slot.type) {
                                        MealType.BREAKFAST -> "لم تسجّل الفطور بعد — ابدأ يومك ببروتين وشوفان أو بيض."
                                        MealType.LUNCH -> "أضف غداءك المتوازن: بروتين + نشويات + خضار."
                                        MealType.DINNER -> "عشاء خفيف غني بالبروتين يساعد على نوم أفضل."
                                        MealType.SNACK -> "سناك خفيف: فاكهة، زبادي، أو حفنة مكسرات."
                                    },
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp
                                )
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MealMacroPill("بروتين ${mealProtein.roundToInt()} غ", extra.protein, Modifier.weight(1f))
                                MealMacroPill("كارب ${mealCarbs.roundToInt()} غ", extra.carbs, Modifier.weight(1f))
                                MealMacroPill("دهون ${mealFat.roundToInt()} غ", extra.fat, Modifier.weight(1f))
                            }
                            entries.forEachIndexed { idx, entry ->
                                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                                DiaryEntryRow(entry, dotColor = accent, onDelete = { vm.deleteMeal(entry.id) })
                            }
                        }
                    }
                }
            }

            // 7) ملاحظة الخطة
            item(key = "footer_note") {
                QiwamCard(Modifier.fillMaxWidth(), onClick = { pickerMeal = MealType.SNACK }, containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(14.dp), shape = RoundedCornerShape(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = extra.protein, modifier = Modifier.size(18.dp))
                        Text(
                            "تبحث عن طعام غير موجود؟ أضف طعاماً مخصصاً من شاشة الإضافة، أو استعرض جداول التغذية المحسوبة من البطاقة أعلاه.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f), lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }

    pickerMeal?.let { meal ->
        FoodPickerSheet(
            vm = vm, initialMeal = meal, onDismiss = { pickerMeal = null },
            onOpenQuickAdd = { mealType ->
                pickerMeal = null
                vm.prepareAddMeal(mealType)
                onNavigate(Routes.MEAL_SCAN)
            }
        )
    }

    clearTarget?.let { (slotIdx, slot) ->
        val entries = entriesFor(slotIdx)
        ClearMealDialog(
            title = slot.title,
            count = entries.size,
            calories = entries.sumOf { it.calories }.roundToInt(),
            onDismiss = { clearTarget = null },
            onConfirm = {
                clearTarget = null
                // في وضع الـ5 وجبات يُفرَّغ السناك المحدد فقط؛ وفي غيره تُفرَّغ الوجبة كاملة كالمعتاد
                if (twoSnackMode && slot.type == MealType.SNACK) entries.forEach { vm.deleteMeal(it.id) }
                else vm.clearMeal(slot.type)
            }
        )
    }
}

// ================= مكوّنات صفحة التغذية =================

@Composable
private fun MealBudgetCard(
    target: Int, consumed: Int,
    slots: List<MealSlot>, shares: List<Double>, kcalBySlot: List<Int>
) {
    val extra = QiwamColors.extra
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(28.dp)
    val shortLabels = when (slots.size) {
        3 -> listOf("فطور", "غداء", "عشاء")
        4 -> listOf("فطور", "غداء", "عشاء", "سناك")
        else -> listOf("فطور", "غداء", "عشاء", "سناك ١", "سناك ٢")
    }
    val overallPct = if (target <= 0) 0 else ((consumed.toFloat() / target) * 100f).roundToInt()
    val totalLogged = kcalBySlot.sum()
    val gap = if (slots.size >= 5) 6.dp else 7.dp
    Box(
        Modifier.fillMaxWidth().clip(shape)
            .background(
                Brush.linearGradient(
                    if (dark) listOf(Color(0xFF16332B), Color(0xFF0D221D))
                    else listOf(Color(0xFFEDF8F1), Color(0xFFF8FCF9))
                )
            )
            .border(1.dp, if (dark) Color.White.copy(alpha = 0.08f) else extra.cardBorder, shape)
    ) {
        // لمسات زخرفية ناعمة (ذهبي أعلى + زمردي أسفل)
        Box(Modifier.align(Alignment.TopStart).offset(x = (-34).dp, y = (-44).dp).size(128.dp).clip(CircleShape).background(extra.gold.copy(alpha = if (dark) 0.10f else 0.14f)))
        Box(Modifier.align(Alignment.BottomEnd).offset(x = 34.dp, y = 44.dp).size(120.dp).clip(CircleShape).background(extra.protein.copy(alpha = if (dark) 0.16f else 0.09f)))

        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            // الرأس: أيقونة + العنوان + نسبة اليوم
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                IconBadge(Icons.Rounded.PieChart, extra.protein, extra.protein.copy(alpha = 0.14f), size = 36.dp, iconSize = 19.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("توزيع وجبات اليوم", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface, maxLines = 1)
                    Text("ميزانية ${slots.size} وجبات من هدفك اليومي", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = scheme.onSurfaceVariant, maxLines = 1)
                }
                Surface(shape = RoundedCornerShape(50), color = extra.protein.copy(alpha = if (dark) 0.24f else 0.13f)) {
                    Text(
                        "$overallPct% من الهدف",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (dark) extra.lime else scheme.primary, fontWeight = FontWeight.ExtraBold, maxLines = 1
                    )
                }
            }
            // شريط التوزيع المكدّس: جزء ملوّن لكل وجبة بحسب سعراتها، والباقي مساراً فاتحاً
            Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)).background(if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFFDCEBE2))) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    slots.forEachIndexed { idx, slot ->
                        val k = kcalBySlot.getOrElse(idx) { 0 }
                        if (k > 0) Box(Modifier.weight(k.toFloat()).fillMaxHeight().background(mealAccent(slot.type)))
                    }
                    val rest = target - totalLogged
                    if (rest > 0) Box(Modifier.weight(rest.toFloat()).fillMaxHeight())
                }
            }
            // خلايا الوجبات: المستهلك من ميزانية كل وجبة (الميزانية حسب عدد الوجبات في الملف الشخصي)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                slots.forEachIndexed { idx, slot ->
                    val accent = mealAccent(slot.type)
                    val kcal = kcalBySlot.getOrElse(idx) { 0 }
                    val budget = (target * shares.getOrElse(idx) { 0.0 }).roundToInt()
                    val overMeal = kcal > budget
                    val prog = if (budget <= 0) 0f else (kcal.toFloat() / budget).coerceIn(0f, 1f)
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(accent.copy(alpha = if (dark) 0.15f else 0.10f))
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.20f)), contentAlignment = Alignment.Center) {
                            Icon(mealIcon(slot.type), null, tint = accent, modifier = Modifier.size(15.dp))
                        }
                        Text(shortLabels.getOrElse(idx) { slot.title }, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), fontWeight = FontWeight.ExtraBold, color = scheme.onSurface, maxLines = 1)
                        Text(
                            if (kcal > 0) Fmt.int(kcal) else "—",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = if (slots.size >= 5) 14.sp else 15.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (overMeal) scheme.error else scheme.onSurface, maxLines = 1
                        )
                        Text("من ${Fmt.int(budget)}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = scheme.onSurfaceVariant, maxLines = 1)
                        Box(Modifier.padding(top = 2.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.20f))) {
                            Box(
                                Modifier.fillMaxWidth(prog.coerceAtLeast(if (kcal > 0) 0.06f else 0f)).height(4.dp).clip(RoundedCornerShape(50))
                                    .background(if (overMeal) scheme.error else accent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MealTablesBanner(onClick: () -> Unit) {
    val extra = QiwamColors.extra
    val ctx = LocalContext.current
    Surface(onClick = onClick, shape = RoundedCornerShape(26.dp), color = extra.softSurface) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(82.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(mealAssetUrl("data/nutrition/meals/kabsa_chicken.webp")).crossfade(220).build(),
                    contentDescription = "جداول تغذية محسوبة",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(50), color = extra.lime) {
                        Text("جديد", modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = extra.onLime, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                    Text("جداول تغذية محسوبة", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Text("15 جدولاً • 45 قائمة يومية • 180 وجبة بصور ومكوّنات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    BannerTag("1600–3500 سعرة")
                    BannerTag("3 أهداف")
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun BannerTag(text: String) {
    val tint = MaterialTheme.colorScheme.primary
    Surface(shape = RoundedCornerShape(50), color = tint.copy(alpha = 0.11f)) {
        Text(text, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = tint, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun MealMacroPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.10f)) {
        Text(text, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp), color = color, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** زر إجراء موحّد في رأس بطاقة الوجبة («إضافة» / «تفريغ»): نفس العرض الثابت والارتفاع والأيقونة والمسافات. */
@Composable
private fun MealHeaderActionButton(
    text: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(shape = RoundedCornerShape(50), color = containerColor, onClick = onClick) {
        Row(
            Modifier.width(88.dp).height(40.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text, style = MaterialTheme.typography.labelMedium, color = contentColor,
                fontWeight = FontWeight.Bold, maxLines = 1
            )
        }
    }
}

/** تأكيد تفريغ وجبة كاملة (كل عناصرها) من يوميات اليوم دفعة واحدة. */
@Composable
private fun ClearMealDialog(title: String, count: Int, calories: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconBadge(
                        Icons.Rounded.DeleteSweep, MaterialTheme.colorScheme.error,
                        MaterialTheme.colorScheme.error.copy(alpha = 0.13f), size = 42.dp, iconSize = 21.dp
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("تفريغ $title؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "حذف كل عناصر $title من يوميات اليوم دفعة واحدة.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    if (count == 1) "سيُحذف العنصر الوحيد (${Fmt.int(calories)} سعرة) من $title. يمكنك إضافته من جديد في أي وقت."
                    else "ستُحذف $count ${if (count <= 10) "عناصر" else "عنصراً"} (${Fmt.int(calories)} سعرة) من $title. يمكنك إضافة غيرها في أي وقت.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("إلغاء", onDismiss, Modifier.weight(1f))
                    PrimaryButton(
                        "تفريغ الكل", onConfirm, Modifier.weight(1f),
                        icon = Icons.Rounded.DeleteSweep,
                        container = MaterialTheme.colorScheme.error, contentColor = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun NutritionActionCard(title: String, sub: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    QiwamCard(modifier, onClick = onClick, contentPadding = PaddingValues(12.dp), shape = RoundedCornerShape(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.Start) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            }
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DiaryEntryRow(entry: MealEntry, dotColor: Color, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor.copy(alpha = 0.75f)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${me.rn0x.qiwam.domain.ai.PortionEstimator.displayGrams(entry.grams)} • ${Fmt.int(entry.calories.roundToInt())} سعرة • بروتين ${entry.protein.roundToInt()} غ",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f), onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, "حذف", tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f), modifier = Modifier.padding(7.dp).size(17.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodPickerSheet(
    vm: QiwamViewModel,
    initialMeal: MealType,
    onDismiss: () -> Unit,
    onOpenQuickAdd: (MealType) -> Unit = {}
) {
    val foods by vm.foods.collectAsStateWithLifecycle()
    val nutritionDb by vm.nutritionDb.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf(initialMeal) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var selectedFood by remember { mutableStateOf<NutritionFood?>(null) }
    var showCustomFood by remember { mutableStateOf(false) }
    val extra = QiwamColors.extra
    val customFoods = remember(foods) { foods.filter { it.isCustom }.map { IngredientLibrary.fromFood(it) } }

    val result = remember(nutritionDb, customFoods, query, categoryFilter) {
        nutritionDb?.let { IngredientLibrary.search(it, query, categoryFilter, customFoods, limit = 300) }
    }
    val filtered = result?.items.orEmpty()
    val dbTotal = result?.totalLibrary ?: 0

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background, dragHandle = null) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f).padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("أضف طعاماً", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = { showCustomFood = true }) {
                    Text("+ طعام مخصص", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
            }
            // مدخل سريع لوصف الوجبة نصاً أو صوتياً (تحليل ذكي محلي)
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = { onOpenQuickAdd(mealType) }) {
                    Row(
                        Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Text("وصف نصي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = { onOpenQuickAdd(mealType) }) {
                    Row(
                        Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Mic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Text("تسجيل صوتي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
            QiwamTextField(query, { query = it }, if (dbTotal > 0) "ابحث بالاسم… ($dbTotal عنصراً)" else "ابحث بالاسم…", Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MealType.entries.forEach { type ->
                    PillChip(type.label, mealType == type, { mealType = type }, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChip("الكل", categoryFilter == null, { categoryFilter = null })
                IngredientLibrary.categories.forEach { cat ->
                    PillChip(cat.labelAr, categoryFilter == cat.key, { categoryFilter = cat.key })
                }
            }
            Spacer(Modifier.height(8.dp))
            when {
                nutritionDb == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                filtered.isEmpty() -> Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                    Text("لا توجد نتائج مطابقة", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    Text("جرّب اسماً آخر أو أضف طعاماً مخصصاً.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                    items(filtered, key = { it.id }) { food ->
                        QiwamCard(Modifier.fillMaxWidth(), onClick = { selectedFood = food }, contentPadding = PaddingValues(12.dp), shape = RoundedCornerShape(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(extra.softSurface), contentAlignment = Alignment.Center) {
                                    Text(food.displayAr.take(1), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(food.displayAr, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${food.kcal100.roundToInt()} سعرة/100غ • بروتين ${food.protein100.roundToInt()} غ • ${IngredientLibrary.categoryLabel(food.category)}",
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                                    )
                                }
                                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    selectedFood?.let { food ->
        FoodQuantityDialog(food = food, initialMeal = mealType, onDismiss = { selectedFood = null }) { grams, chosenMeal ->
            vm.addNutritionFoodToDiary(food, grams, chosenMeal)
            selectedFood = null
            onDismiss()
        }
    }
    if (showCustomFood) {
        AddCustomFoodDialog(vm = vm, onDismiss = { showCustomFood = false })
    }
}

@Composable
private fun FoodQuantityDialog(food: NutritionFood, initialMeal: MealType, onDismiss: () -> Unit, onConfirm: (Double, MealType) -> Unit) {
    val defaultGrams = food.servingG.roundToInt().coerceAtLeast(1)
    var gramsText by remember { mutableStateOf(defaultGrams.toString()) }
    var mealType by remember { mutableStateOf(initialMeal) }
    val grams = gramsText.toDoubleOrNull() ?: 0.0
    val facts = food.facts(grams)
    val extra = QiwamColors.extra
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(food.displayAr, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("الحصة النموذجية ≈ ${food.servingG.roundToInt()} غ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                }
                QiwamTextField(gramsText, { gramsText = it.filter { c -> c.isDigit() || c == '.' }.take(6) }, "الكمية", Modifier.fillMaxWidth(), KeyboardType.Decimal, suffix = "غرام")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5, 1.0, 1.5, 2.0).forEach { factor ->
                        PillChip("×${if (factor == factor.toInt().toDouble()) factor.toInt() else factor}", kotlin.math.abs(grams - food.servingG * factor) < 0.6, {
                            gramsText = (food.servingG * factor).roundToInt().coerceAtLeast(1).toString()
                        }, Modifier.weight(1f))
                    }
                }
                QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("السعرات", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${facts.kcal.roundToInt()} سعرة", style = MaterialTheme.typography.titleSmall, color = extra.protein)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("بروتين • كارب • دهون", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${facts.protein.roundToInt()} غ • ${facts.carb.roundToInt()} غ • ${facts.fat.roundToInt()} غ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealType.entries.forEach { type -> PillChip(type.label, mealType == type, { mealType = type }, Modifier.weight(1f)) }
                }
                PrimaryButton("أضف إلى ${mealType.label}", { if (grams > 0) onConfirm(grams, mealType) }, Modifier.fillMaxWidth(), enabled = grams > 0, icon = Icons.Rounded.Add)
            }
        }
    }
}

@Composable
private fun AddCustomFoodDialog(vm: QiwamViewModel, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var servingName by remember { mutableStateOf("حصة") }
    var servingGrams by remember { mutableStateOf("100") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("إضافة طعام مخصص", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق") }
                }
                Text("القيم الغذائية لكل 100 غرام:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                QiwamTextField(name, { name = it.take(40) }, "اسم الطعام")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QiwamTextField(servingName, { servingName = it.take(20) }, "اسم الحصة", Modifier.weight(1f))
                    QiwamTextField(servingGrams, { servingGrams = filterDecimal(it, 5) }, "وزن الحصة", Modifier.weight(1f), KeyboardType.Decimal, suffix = "غ")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QiwamTextField(kcal, { kcal = filterDecimal(it, 5) }, "سعرات", Modifier.weight(1f), KeyboardType.Decimal)
                    QiwamTextField(protein, { protein = filterDecimal(it, 5) }, "بروتين", Modifier.weight(1f), KeyboardType.Decimal)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QiwamTextField(carbs, { carbs = filterDecimal(it, 5) }, "كارب", Modifier.weight(1f), KeyboardType.Decimal)
                    QiwamTextField(fat, { fat = filterDecimal(it, 5) }, "دهون", Modifier.weight(1f), KeyboardType.Decimal)
                }
                QiwamTextField(fiber, { fiber = filterDecimal(it, 5) }, "ألياف (اختياري)", Modifier.fillMaxWidth(), KeyboardType.Decimal)
                PrimaryButton("احفظ الطعام في المكتبة", {
                    vm.addCustomFood(
                        name = name, servingName = servingName.ifBlank { "حصة" },
                        servingGrams = servingGrams.toDoubleOrNull() ?: 100.0,
                        kcalPer100 = kcal.toDoubleOrNull() ?: 0.0,
                        proteinPer100 = protein.toDoubleOrNull() ?: 0.0,
                        carbsPer100 = carbs.toDoubleOrNull() ?: 0.0,
                        fatPer100 = fat.toDoubleOrNull() ?: 0.0,
                        fiberPer100 = fiber.toDoubleOrNull() ?: 0.0
                    )
                    onDismiss()
                }, Modifier.fillMaxWidth(), enabled = name.isNotBlank() && kcal.toDoubleOrNull() != null, icon = Icons.Rounded.Add)
            }
        }
    }
}

fun filterDecimal(input: String, maxLength: Int = 5): String =
    input.filter { it.isDigit() || it == '.' }.let { s ->
        val firstDot = s.indexOf('.')
        if (firstDot >= 0) s.substring(0, firstDot + 1) + s.substring(firstDot + 1).replace(".", "") else s
    }.take(maxLength)

fun normalizeArabic(text: String): String = text.lowercase()
    .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
    .replace(Regex("[\\u064B-\\u065F]"), "").trim()
