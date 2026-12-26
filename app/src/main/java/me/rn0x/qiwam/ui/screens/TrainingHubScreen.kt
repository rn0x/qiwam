package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.Routes
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.model.PlanDay
import me.rn0x.qiwam.domain.model.WorkoutPlan
import me.rn0x.qiwam.domain.training.TrainingCatalogData
import me.rn0x.qiwam.domain.training.TrainingExercise
import me.rn0x.qiwam.domain.training.TrainingExtras
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.AccentBadge
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.SectionTitle
import me.rn0x.qiwam.ui.components.TrainingImage
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.time.LocalDate

/** ترتيب عرض البرامج: أول يوم في النادي ثم التقسيمات تصاعدياً ثم برامج المنزل. */
fun sortedPlansForDisplay(plans: List<WorkoutPlan>, catalog: TrainingCatalogData): List<WorkoutPlan> {
    val order = listOf("first_day", "split_3", "split_4", "split_5", "split_6", "home")
    return plans.sortedWith(compareBy<WorkoutPlan> { plan ->
        val idx = order.indexOf(catalog.program(plan.id)?.category)
        if (idx < 0) 9 else idx
    }.thenBy { it.daysPerWeek }.thenBy { it.name })
}

fun planHeroImage(plan: WorkoutPlan?, catalog: TrainingCatalogData): String {
    val preferred = when (plan?.id) {
        "gym_first_day" -> "leg_press"
        "split_3days_ppl" -> "barbell_bench_press"
        "split_4days_upper_lower" -> "barbell_squat"
        "split_5days_ppl_ul" -> "dumbbell_shoulder_press"
        "split_6days_ppl" -> "deadlift"
        "home_no_equipment" -> "pushup"
        "home_no_equipment_plus" -> "jump_squat"
        "home_dumbbell" -> "dumbbell_lunge"
        else -> null
    }
    preferred?.let { id -> catalog.exercise(id)?.firstImage?.let { return it } }
    val day = plan?.days?.firstOrNull() ?: return "data/training/images/hero_body.png"
    val exId = day.exerciseIds.firstOrNull() ?: return "data/training/images/hero_body.png"
    return catalog.exercise(exId)?.firstImage ?: "data/training/images/hero_body.png"
}

@Composable
fun TrainingScreen(vm: QiwamViewModel, onNavigate: (String) -> Unit) {
    val plans by vm.plans.collectAsStateWithLifecycle()
    val catalog by vm.training.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val workoutLogs by vm.workoutLogs.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra

    val weekStart = remember { LocalDate.now().minusDays(6).toString() }
    val weekLogs = remember(workoutLogs, weekStart) { workoutLogs.filter { it.date >= weekStart } }
    val sortedPlans = remember(plans, catalog) { sortedPlansForDisplay(plans, catalog) }
    val featuredExercises = remember(catalog) {
        listOf("barbell_bench_press", "barbell_squat", "deadlift", "lat_pulldown", "dumbbell_shoulder_press", "dumbbell_bicep_curl", "plank", "pullup")
            .mapNotNull { catalog.exercise(it) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "التدريب",
            subtitle = if (profile != null) "برامج منزلية وجيم • ${profile!!.workoutPlace.label}" else "خطط، عضلات، معدات ومكتبة تمارين"
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ===== البطاقة الرئيسية =====
            item { TrainingHero(vm = vm, catalog = catalog, onOpenPrograms = { onNavigate(Routes.TRAINING_PROGRAMS) }) }

            // ===== استكشف التدريب =====
            item {
                SectionTitle(
                    title = "استكشف التدريب",
                    subtitle = "${Fmt.int(catalog.exercises.size)} تمرين • ${catalog.muscles.size} عضلة • ${catalog.equipment.size} أداة",
                    actionText = "البرامج",
                    onAction = { onNavigate(Routes.TRAINING_PROGRAMS) }
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExploreTile(
                            title = "مكتبة التمارين", subtitle = "${catalog.exercises.size} تمرين", icon = Icons.Rounded.FitnessCenter,
                            image = catalog.exercise("barbell_bench_press")?.firstImage ?: "data/training/images/hero_body.png",
                            modifier = Modifier.weight(1f), onClick = { onNavigate(Routes.trainingLibrary()) }
                        )
                        ExploreTile(
                            title = "برامج التدريب", subtitle = "${plans.size} برنامج", icon = Icons.Rounded.SportsGymnastics,
                            image = catalog.exercise("barbell_squat")?.firstImage ?: "",
                            modifier = Modifier.weight(1f), onClick = { onNavigate(Routes.TRAINING_PROGRAMS) }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExploreTile(
                            title = "العضلات", subtitle = "${catalog.muscles.size} مجموعة عضلية", icon = Icons.Rounded.SelfImprovement,
                            image = catalog.muscle("chest")?.image ?: "", imageIsAnatomy = true,
                            modifier = Modifier.weight(1f), onClick = { onNavigate(Routes.TRAINING_MUSCLES) }
                        )
                        ExploreTile(
                            title = "المعدات", subtitle = "${catalog.equipment.size} أداة", icon = Icons.Rounded.FitnessCenter,
                            image = catalog.equipment("dumbbell")?.image ?: "",
                            modifier = Modifier.weight(1f), onClick = { onNavigate(Routes.TRAINING_EQUIPMENT) }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExploreTile(
                            title = "الإحماء", subtitle = "${catalog.warmup.size} روتينات", icon = Icons.Rounded.Timer,
                            image = catalog.exercise("jumping_jacks")?.firstImage ?: "",
                            modifier = Modifier.weight(1f), onClick = { onNavigate(Routes.TRAINING_WARMUP) }
                        )
                        ExploreTile(
                            title = "المصطلحات", subtitle = "${catalog.glossary.size} مصطلح", icon = Icons.Rounded.AutoStories,
                            image = catalog.exercise("barbell_row")?.firstImage ?: "",
                            modifier = Modifier.weight(1f), onClick = { onNavigate(Routes.TRAINING_GLOSSARY) }
                        )
                    }
                }
            }

            // ===== أول يوم في النادي =====
            item {
                val firstDayPlan = plans.firstOrNull { it.id == "gym_first_day" }
                FirstDayBanner(plan = firstDayPlan, catalog = catalog, onClick = {
                    onNavigate(Routes.trainingProgram(firstDayPlan?.id ?: "gym_first_day"))
                })
            }

            // ===== البرامج =====
            if (sortedPlans.isNotEmpty()) {
                item {
                    SectionTitle(
                        title = "برامج التدريب", subtitle = "أول يوم • 3 • 4 • 5 • 6 أيام • منزل بدون أجهزة",
                        actionText = "عرض الكل", onAction = { onNavigate(Routes.TRAINING_PROGRAMS) }
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(sortedPlans, key = { it.id }) { plan ->
                            ProgramPreviewCard(plan = plan, catalog = catalog, onClick = { onNavigate(Routes.trainingProgram(plan.id)) })
                        }
                    }
                }
            }

            // ===== تصفّح حسب العضلة =====
            if (catalog.muscles.isNotEmpty()) {
                item {
                    SectionTitle(
                        title = "تصفّح حسب العضلة", subtitle = "اختر العضلة لعرض تمارينها وشرحها وصورها",
                        actionText = "كل العضلات", onAction = { onNavigate(Routes.TRAINING_MUSCLES) }
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(catalog.muscles, key = { it.id }) { m ->
                            Surface(
                                shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, extra.cardBorder),
                                onClick = { onNavigate(Routes.trainingLibrary(muscle = m.id)) }
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TrainingImage(path = m.image, contentDescription = m.nameAr, modifier = Modifier.size(38.dp), corner = 12.dp, background = Color.White)
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(m.nameAr, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text("${catalog.exercises.count { it.primaryMuscle == m.id }} تمرين", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ===== تمارين مختارة =====
            if (featuredExercises.isNotEmpty()) {
                item {
                    SectionTitle(
                        title = "تمارين أساسية", subtitle = "أهم التمارين بصور حقيقية وخطوات أداء عربية",
                        actionText = "المكتبة", onAction = { onNavigate(Routes.trainingLibrary()) }
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(featuredExercises, key = { it.id }) { ex ->
                            HubExerciseCard(ex = ex, catalog = catalog, onClick = { onNavigate(Routes.exercise(ex.id)) })
                        }
                    }
                }
            }

            // ===== نصائح =====
            if (catalog.tips.isNotEmpty()) {
                item {
                    SectionTitle(
                        title = "نصائح لبناء العضلات", subtitle = "أساسيات الإحماء والتغذية والاستشفاء",
                        actionText = "كل النصائح", onAction = { onNavigate(Routes.TRAINING_TIPS) }
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(catalog.tips.take(5), key = { it.id }) { tip ->
                            Surface(
                                shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, extra.cardBorder),
                                onClick = { onNavigate(Routes.TRAINING_TIPS) },
                                modifier = Modifier.width(240.dp)
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconBadge(Icons.Rounded.Lightbulb, extra.lime, extra.lime.copy(alpha = 0.22f), size = 36.dp, iconSize = 19.dp)
                                    Text(tip.titleAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tip.bodyAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // ===== تنبيه =====
            item {
                InfoBanner(
                    "المحتوى التدريبي إرشادي لبناء اللياقة والعضلات ولا يُعد استشارة طبية. توقف عند أي ألم حاد أو دوخة أو ألم صدر، واستشر مختصاً إذا كانت لديك حالة صحية أو كنت مبتدئاً في استخدام الأوزان الثقيلة.",
                    icon = Icons.Rounded.Info
                )
            }
        }
    }
}

@Composable
private fun TrainingHero(vm: QiwamViewModel, catalog: TrainingCatalogData, onOpenPrograms: () -> Unit) {
    val extra = QiwamColors.extra
    val workoutLogs by vm.workoutLogs.collectAsStateWithLifecycle()
    val weekStart = remember { LocalDate.now().minusDays(6).toString() }
    val weekLogs = remember(workoutLogs, weekStart) { workoutLogs.filter { it.date >= weekStart } }
    val minutes = weekLogs.sumOf { it.durationMin }
    val kcal = weekLogs.sumOf { it.caloriesBurned }

    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)))
    ) {
        // زخارف ناعمة
        Box(Modifier.align(Alignment.TopEnd).size(150.dp).clip(RoundedCornerShape(80.dp)).background(Color.White.copy(alpha = 0.06f)))
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("جسمك… في أفضل قِوام", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text("خطة تدريب واضحة + شرح لكل عضلة وأداة + صور حقيقية لكل تمرين", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.86f), lineHeight = 19.sp)
                }
                TrainingImage(
                    path = "data/training/images/hero_body.png", contentDescription = "خريطة عضلات الجسم",
                    modifier = Modifier.size(86.dp), corner = 22.dp, contentScale = ContentScale.Fit,
                    background = Color.White.copy(alpha = 0.94f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroStat("جلسات", Fmt.int(weekLogs.size), Icons.Rounded.FitnessCenter, Modifier.weight(1f))
                HeroStat("دقائق", Fmt.int(minutes), Icons.Rounded.AccessTime, Modifier.weight(1f))
                HeroStat("سعرات", Fmt.int(kcal), Icons.Rounded.LocalFireDepartment, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(50), color = extra.lime, onClick = onOpenPrograms) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = extra.onLime, modifier = Modifier.size(17.dp))
                        Text("ابدأ برنامجاً", style = MaterialTheme.typography.labelMedium, color = extra.onLime, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Text(
                    "${catalog.exercises.size} تمرين • ${catalog.muscles.size} عضلة • ${catalog.glossary.size} مصطلح",
                    style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, tint = QiwamColors.extra.lime, modifier = Modifier.size(13.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun ExploreTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    image: String,
    modifier: Modifier = Modifier,
    imageIsAnatomy: Boolean = false,
    onClick: () -> Unit
) {
    val extra = QiwamColors.extra
    Box(
        modifier.height(116.dp).clip(RoundedCornerShape(22.dp)).background(extra.softSurface).then(
            Modifier.clickableNoRipple(onClick)
        )
    ) {
        if (image.isNotBlank()) {
            TrainingImage(
                path = image, contentDescription = title, modifier = Modifier.fillMaxSize(), corner = 22.dp,
                contentScale = if (imageIsAnatomy) ContentScale.Crop else ContentScale.Crop,
                background = if (imageIsAnatomy) Color.White else extra.softSurface
            )
        }
        // طبقة تظليل سفلية لقراءة النص
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x33000000), Color(0x22000000), Color(0xCC071613)))
            )
        )
        Row(
            Modifier.align(Alignment.TopStart).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.92f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color(0xFF0E8F72), modifier = Modifier.size(17.dp))
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronLeft, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(18.dp))
    }
}

/** نقر بدون تأثير مموّج (للخلفيات المركّبة). */
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(
    interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource(),
    indication = null,
    onClick = onClick
)

@Composable
private fun FirstDayBanner(plan: WorkoutPlan?, catalog: TrainingCatalogData, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(26.dp), border = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrainingImage(
                path = planHeroImage(plan, catalog), contentDescription = "أول يوم في النادي",
                modifier = Modifier.width(118.dp).height(138.dp), corner = 0.dp
            )
            Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconBadge(Icons.Rounded.TipsAndUpdates, extra.calorie, extra.calorie.copy(alpha = 0.16f), size = 28.dp, iconSize = 15.dp)
                    Text("مميز • لأول مرة في النادي", style = MaterialTheme.typography.labelSmall, color = extra.calorie, fontWeight = FontWeight.ExtraBold)
                }
                Text("أول يوم في النادي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "جلسة تعريفية كاملة على الأجهزة الأساسية بوزن خفيف: 10 محطات تغطي الجسم كله وتعلّمك الأداء الصحيح.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("افتح الجدول", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                    Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun ProgramPreviewCard(plan: WorkoutPlan, catalog: TrainingCatalogData, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    val meta = catalog.program(plan.id)
    val accent = when {
        plan.place.name == "HOME" -> extra.protein
        plan.place.name == "GYM" -> extra.water
        else -> extra.carbs
    }
    Surface(
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, extra.cardBorder),
        onClick = onClick, modifier = Modifier.width(256.dp)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(128.dp)) {
                TrainingImage(path = planHeroImage(plan, catalog), contentDescription = plan.name, modifier = Modifier.fillMaxSize(), corner = 24.dp, contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA071613)))).clip(RoundedCornerShape(24.dp)))
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.92f), modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                    Text(
                        meta?.categoryAr ?: "${plan.daysPerWeek} أيام", modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall, color = Color(0xFF0A3B2F), fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    plan.level, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.92f)).padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(plan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MetaPill(plan.goal.take(18), accent)
                    MetaPill("${plan.durationMin} دقيقة", extra.muted)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("عرض الجدول", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                    Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
fun MetaPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun HubExerciseCard(ex: TrainingExercise, catalog: TrainingCatalogData, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    Surface(
        shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, extra.cardBorder),
        onClick = onClick, modifier = Modifier.width(164.dp)
    ) {
        Column {
            TrainingImage(path = ex.firstImage, contentDescription = ex.nameAr, modifier = Modifier.fillMaxWidth().height(108.dp), corner = 22.dp, contentScale = ContentScale.Crop)
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ex.nameAr, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
                Text("${catalog.muscleName(ex.primaryMuscle)} • ${ex.equipmentAr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** بطاقة تمرين أفقية بصورة حقيقية — تُستخدم في المكتبة والشاشات الفرعية. */
@Composable
fun ExerciseRowCard(
    ex: TrainingExercise,
    catalog: TrainingCatalogData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDetails: Boolean = true
) {
    val extra = QiwamColors.extra
    val accent = parseHexColorCompat(catalog.muscleAccent(ex.primaryMuscle))
    QiwamCard(modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(10.dp), shape = RoundedCornerShape(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box {
                TrainingImage(path = ex.firstImage, contentDescription = ex.nameAr, modifier = Modifier.width(104.dp).height(82.dp), corner = 16.dp, contentScale = ContentScale.Crop)
                AccentBadge(
                    text = ex.level, background = Color(0xCC071613), contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ex.nameAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ex.nameEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccentBadge(text = catalog.muscleName(ex.primaryMuscle), background = accent.copy(alpha = 0.14f), contentColor = accent)
                    AccentBadge(text = ex.equipmentAr, background = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showDetails) {
                    Text(
                        "${ex.sets} مجموعات × ${ex.reps} • ${TrainingExtras.placeLabel(ex.place)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
        }
    }
}

fun parseHexColorCompat(hex: String): Color = runCatching {
    val clean = hex.trim().removePrefix("#")
    val value = clean.toLong(16)
    if (clean.length == 6) Color(0xFF000000 or value) else Color(value)
}.getOrDefault(Color(0xFF0E8F72))
