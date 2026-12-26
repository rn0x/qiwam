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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.rn0x.qiwam.Routes
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.core.util.ShareUtils
import me.rn0x.qiwam.domain.model.PlanDay
import me.rn0x.qiwam.domain.model.PlanItem
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.training.TrainingCatalogData
import me.rn0x.qiwam.domain.training.TrainingExtras
import me.rn0x.qiwam.domain.training.WarmupRoutine
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.AccentBadge
import me.rn0x.qiwam.ui.components.EmptyState
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SectionTitle
import me.rn0x.qiwam.ui.components.StatTile
import me.rn0x.qiwam.ui.components.TrainingImage
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.net.URLEncoder

private val PROGRAM_CATEGORY_ORDER = listOf("first_day", "split_3", "split_4", "split_5", "split_6", "home")

// ======================= قائمة البرامج =======================
@Composable
fun ProgramsScreen(
    vm: QiwamViewModel,
    initialCategory: String?,
    onBack: () -> Unit,
    onOpenProgram: (String) -> Unit
) {
    val plans by vm.plans.collectAsStateWithLifecycle()
    val catalog by vm.training.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    var categoryFilter by rememberSaveable(initialCategory) {
        mutableStateOf(initialCategory?.takeIf { it in PROGRAM_CATEGORY_ORDER } ?: "all")
    }
    val sorted = remember(plans, catalog) { sortedPlansForDisplay(plans, catalog) }
    val filtered = remember(sorted, categoryFilter, catalog) {
        if (categoryFilter == "all") sorted else sorted.filter { catalog.program(it.id)?.category == categoryFilter }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "برامج التدريب",
            subtitle = "${plans.size} برنامج جاهز • اختر ما يناسب أيامك ومكانك",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("كل البرامج", categoryFilter == "all", { categoryFilter = "all" })
                    PROGRAM_CATEGORY_ORDER.forEach { cat ->
                        val label = when (cat) {
                            "first_day" -> "أول يوم"
                            "split_3" -> "3 أيام"
                            "split_4" -> "4 أيام"
                            "split_5" -> "5 أيام"
                            "split_6" -> "6 أيام"
                            else -> "منزل"
                        }
                        PillChip(label, categoryFilter == cat, { categoryFilter = cat })
                    }
                }
            }
            if (!catalog.loaded && plans.isEmpty()) {
                item { EmptyState(Icons.Rounded.FitnessCenter, "جارٍ تجهيز البرامج…", "ستظهر البرامج خلال لحظات.", modifier = Modifier.padding(top = 24.dp)) }
            } else if (filtered.isEmpty()) {
                item { EmptyState(Icons.Rounded.FitnessCenter, "لا توجد برامج في هذه الفئة", "اختر فئة أخرى أو اعرض كل البرامج.", actionLabel = "كل البرامج", onAction = { categoryFilter = "all" }) }
            } else {
                items(filtered, key = { it.id }) { plan ->
                    ProgramFullCard(plan = plan, catalog = catalog, onClick = { onOpenProgram(plan.id) })
                }
            }
            item {
                InfoBanner("اختر البرنامج حسب عدد الأيام المتاحة لك أسبوعياً ومكان التدريب، والتزم به 6–8 أسابيع قبل تغييره. البرامج إرشادية وتتطلب إحماءً قبل كل جلسة.", icon = Icons.Rounded.CheckCircle)
            }
        }
    }
}

@Composable
private fun ProgramFullCard(plan: WorkoutPlan, catalog: TrainingCatalogData, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    val meta = catalog.program(plan.id)
    val accent = when (plan.place.name) {
        "HOME" -> extra.protein
        "GYM" -> extra.water
        else -> extra.carbs
    }
    QiwamCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(26.dp)) {
        Column {
            Box(Modifier.fillMaxWidth().height(148.dp)) {
                TrainingImage(path = planHeroImage(plan, catalog), contentDescription = plan.name, modifier = Modifier.fillMaxSize(), corner = 26.dp, contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp)).background(Brush.verticalGradient(listOf(Color(0x22000000), Color(0x11000000), Color(0xCC071613)))))
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.94f), modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    Text(
                        meta?.categoryAr ?: "${plan.daysPerWeek} أيام", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall, color = Color(0xFF0A3B2F), fontWeight = FontWeight.ExtraBold
                    )
                }
                AccentBadge(
                    text = plan.level, background = accent, contentColor = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                )
                Column(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(plan.name, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${plan.daysPerWeek} ${if (plan.daysPerWeek == 1) "جلسة" else "جلسات"} أسبوعياً • ${plan.durationMin} دقيقة • ${plan.goal}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(plan.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp)
                if (meta != null && meta.schedule.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        meta.schedule.forEach { s ->
                            Surface(shape = RoundedCornerShape(14.dp), color = extra.softSurface) {
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(s.dayAr, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.ExtraBold)
                                    Text(s.focusAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("عرض جدول البرنامج", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                    Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// ======================= تفاصيل البرنامج =======================
@Composable
fun ProgramDetailScreen(
    vm: QiwamViewModel,
    planId: String,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onStartSession: (Int) -> Unit
) {
    val plans by vm.plans.collectAsStateWithLifecycle()
    val catalog by vm.training.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val extra = QiwamColors.extra
    val plan = plans.firstOrNull { it.id == planId }
    val meta = catalog.program(planId)
    var selectedDay by rememberSaveable(planId) { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = plan?.name ?: "البرنامج",
            subtitle = plan?.let { "${meta?.categoryAr ?: ""} • ${it.level} • ${it.daysPerWeek} ${if (it.daysPerWeek == 1) "جلسة" else "جلسات"} أسبوعياً" } ?: "جارٍ التحميل…",
            onBack = onBack
        )
        if (plan == null) {
            if (!catalog.loaded || plans.isEmpty()) {
                EmptyState(Icons.Rounded.FitnessCenter, "جارٍ تجهيز البرنامج…", "ستظهر التفاصيل خلال لحظات.", modifier = Modifier.padding(top = 40.dp))
            } else {
                EmptyState(Icons.Rounded.FitnessCenter, "البرنامج غير موجود", "ارجع لقائمة البرامج واختر برنامجاً آخر.")
            }
            return@Column
        }
        val safeDay = selectedDay.coerceIn(0, (plan.days.size - 1).coerceAtLeast(0))
        val day: PlanDay? = plan.days.getOrNull(safeDay)
        val accent = when (plan.place.name) {
            "HOME" -> extra.protein
            "GYM" -> extra.water
            else -> extra.carbs
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // صورة غلاف + عنوان
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp), border = false, shape = RoundedCornerShape(28.dp)) {
                    Box(Modifier.fillMaxWidth().height(170.dp)) {
                        TrainingImage(path = planHeroImage(plan, catalog), contentDescription = plan.name, modifier = Modifier.fillMaxSize(), corner = 22.dp)
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(Color(0x11000000), Color(0xCC071613)))))
                        Column(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AccentBadge(text = meta?.categoryAr ?: "${plan.daysPerWeek} أيام", background = extra.lime, contentColor = extra.onLime)
                            Text(plan.name, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(plan.goal, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
                        }
                    }
                }
            }
            item { Text(plan.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 23.sp) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("أيام الأسبوع", "${plan.daysPerWeek}", Modifier.weight(1f), icon = Icons.Rounded.CalendarMonth, tint = extra.protein)
                    StatTile("مدة الجلسة", "${plan.durationMin} د", Modifier.weight(1f), icon = Icons.Rounded.AccessTime, tint = extra.water)
                    StatTile("حرق تقديري", "${plan.caloriesEst}", Modifier.weight(1f), icon = Icons.Rounded.LocalFireDepartment, tint = extra.calorie, sub = "سعرة/جلسة")
                }
            }
            if (meta != null && meta.schedule.isNotEmpty()) {
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconBadge(Icons.Rounded.CalendarMonth, accent, accent.copy(alpha = 0.14f), size = 34.dp, iconSize = 18.dp)
                                Text("جدول الأسبوع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            meta.schedule.forEach { s ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.width(74.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.13f)).padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                        Text(s.dayAr, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                    }
                                    Text(s.focusAr, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
            if (meta != null && meta.tipsAr.isNotEmpty()) {
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconBadge(Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), size = 34.dp, iconSize = 18.dp)
                                Text("نصائح قبل البدء", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            meta.tipsAr.forEach { tip ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                    Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), lineHeight = 20.sp)
                                }
                            }
                        }
                    }
                }
            }
            // اختيار اليوم
            if (plan.days.size > 1) {
                item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        plan.days.forEachIndexed { idx, d ->
                            PillChip(
                                text = (if (d.weekday.isNotBlank()) "${d.weekday} • " else "اليوم ${idx + 1} • ") + (d.focus.ifBlank { d.title }),
                                selected = idx == safeDay,
                                onClick = { selectedDay = idx }
                            )
                        }
                    }
                }
            }
            if (day != null) {
                item {
                    val title = buildString {
                        if (day.weekday.isNotBlank()) append(day.weekday).append(" — ")
                        append(day.title)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${day.exerciseIds.size} تمارين • ${day.focus.ifBlank { "جلسة كاملة" }} • اضغط على أي تمرين لصورته وخطواته",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val prescribed: List<PlanItem> = day.items.ifEmpty { day.exerciseIds.map { PlanItem(exerciseId = it) } }
                itemsIndexed(prescribed, key = { idx, it -> "${safeDay}_${idx}_${it.exerciseId}" }) { idx, item ->
                    val ex = catalog.exercise(item.exerciseId)
                    ProgramExerciseRow(
                        index = idx + 1,
                        item = item,
                        exercise = ex,
                        catalog = catalog,
                        accent = accent,
                        onClick = { if (ex != null) onOpenExercise(ex.id) },
                        onVideo = {
                            val q = ex?.youtubeQuery ?: item.exerciseId
                            ShareUtils.openUrl(context, "https://www.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8"))
                        }
                    )
                }
                item {
                    PrimaryButton("ابدأ ${day.weekday.ifBlank { "هذا اليوم" }} الآن", { onStartSession(safeDay) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow)
                }
            }
            item { InfoBanner("ابدأ بوزن خفيف في أول أسبوعين لتتقن الأداء، ثم أضف وزناً أو تكراراً تدريجياً. خذ راحة 60–120 ثانية بين المجموعات حسب التمرين.", icon = Icons.Rounded.CheckCircle) }
            item { InfoBanner("توقف عند أي ألم حاد أو دوخة. البرنامج إرشادي وليس بديلاً عن استشارة مختص، خصوصاً إذا كانت لديك إصابة أو حالة صحية.", icon = Icons.Rounded.PlayCircle) }
        }
    }
}

@Composable
private fun ProgramExerciseRow(
    index: Int,
    item: PlanItem,
    exercise: me.rn0x.qiwam.domain.training.TrainingExercise?,
    catalog: TrainingCatalogData,
    accent: Color,
    onClick: () -> Unit,
    onVideo: () -> Unit
) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(10.dp), shape = RoundedCornerShape(22.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box {
                    TrainingImage(
                        path = exercise?.firstImage.orEmpty(), contentDescription = exercise?.nameAr,
                        modifier = Modifier.width(92.dp).height(74.dp), corner = 15.dp, contentScale = ContentScale.Crop
                    )
                    Box(Modifier.align(Alignment.TopStart).padding(5.dp).size(22.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                        Text("$index", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(exercise?.nameAr ?: item.exerciseId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        AccentBadge(text = catalog.muscleName(exercise?.primaryMuscle ?: ""), background = accent.copy(alpha = 0.13f), contentColor = accent)
                        AccentBadge(text = exercise?.nameEn?.take(26) ?: "", background = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text("${item.sets} مجموعات × ${item.reps.ifBlank { exercise?.reps ?: "" }}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Timer, null, tint = extra.muted, modifier = Modifier.size(13.dp))
                        Text("راحة ${item.restSec} ثانية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(shape = CircleShape, color = Color(0xFFFF3B30).copy(alpha = 0.10f), onClick = onVideo) {
                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = "فيديو التمرين", tint = Color(0xFFFF3B30), modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (item.note.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top, modifier = Modifier.padding(horizontal = 2.dp)) {
                    Icon(Icons.Rounded.SelfImprovement, null, tint = accent, modifier = Modifier.size(15.dp))
                    Text(item.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), lineHeight = 17.sp)
                }
            }
        }
    }
}

// ======================= الإحماء =======================
@Composable
fun WarmupScreen(vm: QiwamViewModel, onBack: () -> Unit, onOpenExercise: (String) -> Unit) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    var routineId by rememberSaveable { mutableStateOf("general_warmup") }
    val routine: WarmupRoutine? = catalog.warmup.firstOrNull { it.id == routineId } ?: catalog.warmup.firstOrNull()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "الإحماء قبل التمرين",
            subtitle = "${catalog.warmup.size} روتينات • ${catalog.warmup.sumOf { it.items.size }} حركة بصور حقيقية",
            onBack = onBack
        )
        if (catalog.warmup.isEmpty()) {
            EmptyState(Icons.Rounded.SelfImprovement, if (catalog.loaded) "لا توجد روتينات إحماء" else "جارٍ تجهيز الإحماء…", "ستظهر الروتينات خلال لحظات.", modifier = Modifier.padding(top = 40.dp))
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    catalog.warmup.forEach { r ->
                        PillChip("${r.nameAr} • ${r.minutes} د", routine?.id == r.id, { routineId = r.id })
                    }
                }
            }
            if (routine != null) {
                item {
                    WarmupTimerCard(routine = routine)
                }
                item {
                    InfoBanner(
                        "الإحماء يهيّئ العضلات والمفاصل للحركة القادمة ويقلل خطر التشنج والإصابة. نفّذ الحركات ببطء وتحكم دون ألم، وخصّص حركات الجزء الذي ستدرّبه.",
                        icon = Icons.Rounded.CheckCircle, container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    )
                }
                item {
                    SectionTitle(title = routine.nameAr, subtitle = routine.summaryAr)
                }
                itemsIndexed(routine.items, key = { idx, it -> "${routine.id}_${idx}_${it.exerciseId}" }) { idx, it ->
                    val ex = catalog.exercise(it.exerciseId)
                    WarmupStepCard(index = idx + 1, item = it, exercise = ex, catalog = catalog, onClick = { if (ex != null) onOpenExercise(ex.id) })
                }
                item { InfoBanner("إذا شعرت بألم حاد أو دوخة أثناء الإحماء فتوقف فوراً. الإحماء ليس تمريناً شاقاً؛ الهدف رفع النبض قليلاً وتحريك المفاصل بسلاسة.", icon = Icons.Rounded.PlayCircle) }
            }
        }
    }
}

@Composable
private fun WarmupTimerCard(routine: WarmupRoutine) {
    val extra = QiwamColors.extra
    val total = routine.minutes.coerceAtLeast(1) * 60
    var remaining by rememberSaveable(routine.id) { mutableIntStateOf(total) }
    var running by rememberSaveable(routine.id) { mutableStateOf(false) }
    LaunchedEffect(running, routine.id) {
        while (running && remaining > 0) {
            delay(1000)
            remaining -= 1
        }
        if (remaining <= 0) running = false
    }
    LaunchedEffect(routine.id) {
        running = false
        remaining = total
    }
    QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), border = false, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Rounded.Timer, MaterialTheme.colorScheme.primary, Color.White.copy(alpha = 0.7f), size = 46.dp, iconSize = 24.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("مؤقت الإحماء", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(Fmt.clock(remaining), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("${routine.items.size} حركة • إجمالي ${routine.minutes} دقائق", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, onClick = { if (remaining <= 0) remaining = total; running = !running }) {
                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                    Icon(if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (running) "إيقاف مؤقت" else "ابدأ الإحماء", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                }
            }
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.75f), onClick = { running = false; remaining = total }) {
                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "إعادة ضبط", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(21.dp))
                }
            }
        }
    }
}

@Composable
private fun WarmupStepCard(
    index: Int,
    item: me.rn0x.qiwam.domain.training.WarmupItem,
    exercise: me.rn0x.qiwam.domain.training.TrainingExercise?,
    catalog: TrainingCatalogData,
    onClick: () -> Unit
) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(10.dp), shape = RoundedCornerShape(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box {
                TrainingImage(path = exercise?.firstImage.orEmpty(), contentDescription = exercise?.nameAr, modifier = Modifier.width(96.dp).height(80.dp), corner = 16.dp, contentScale = ContentScale.Crop)
                Box(Modifier.align(Alignment.TopStart).padding(5.dp).size(23.dp).clip(CircleShape).background(extra.lime), contentAlignment = Alignment.Center) {
                    Text("$index", style = MaterialTheme.typography.labelSmall, color = extra.onLime, fontWeight = FontWeight.ExtraBold)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccentBadge(text = item.phase, background = extra.softSurface, contentColor = MaterialTheme.colorScheme.primary)
                    if (item.amountLabel.isNotBlank()) {
                        AccentBadge(text = item.amountLabel, background = extra.lime.copy(alpha = 0.35f), contentColor = extra.onLime)
                    }
                }
                Text(exercise?.nameAr ?: item.exerciseId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    exercise?.let { "${it.nameEn} • ${catalog.muscleName(it.primaryMuscle)}" } ?: "",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (item.noteAr.isNotBlank()) {
                    Text(item.noteAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
                }
            }
            Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
        }
    }
}

// ======================= مساعد: عدد أيام البرنامج =======================
@Suppress("unused")
private fun planTimesPerWeek(plan: WorkoutPlan): String = "${plan.daysPerWeek} أيام"
