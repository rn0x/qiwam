package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.model.Exercise
import me.rn0x.qiwam.domain.model.PlanItem
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.WorkoutExerciseInput
import me.rn0x.qiwam.ui.WorkoutSetInput
import me.rn0x.qiwam.ui.components.AnimatedExerciseImage
import me.rn0x.qiwam.ui.components.EmptyState
import me.rn0x.qiwam.ui.components.ExerciseIllustration
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors
import kotlin.math.roundToInt

// ================= جلسة التمرين =================
private data class SessionSetState(val weightKg: Double, val reps: Int, val done: Boolean)
private data class SessionExerciseState(
    val exercise: Exercise,
    val sets: List<SessionSetState>,
    val restSec: Int = 60,
    val repsLabel: String = ""
)

private fun defaultReps(reps: String): Int =
    Regex("\\d+").find(reps)?.value?.toIntOrNull()?.coerceIn(1, 60) ?: 10

@Composable
fun WorkoutSessionScreen(vm: QiwamViewModel, planId: String?, dayIndex: Int, singleExerciseId: String?, onBack: () -> Unit) {
    val plans by vm.plans.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val catalog by vm.training.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    val session = remember { mutableStateListOf<SessionExerciseState>() }
    var initialized by remember { mutableStateOf(false) }
    var sessionTitle by remember { mutableStateOf("جلسة تمرين") }
    var activeIndex by remember { mutableIntStateOf(0) }
    var elapsed by remember { mutableIntStateOf(0) }
    var restRemaining by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var savedSummary by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) } // duration, sets, exercises

    LaunchedEffect(plans, exercises) {
        if (initialized || exercises.isEmpty()) return@LaunchedEffect
        val exById = exercises.associateBy { it.id }
        val chosen: List<SessionExerciseState>
        if (singleExerciseId != null) {
            val ex = exById[singleExerciseId] ?: return@LaunchedEffect
            chosen = listOf(
                SessionExerciseState(
                    exercise = ex,
                    sets = List(ex.sets.coerceIn(1, 8)) { SessionSetState(0.0, defaultReps(ex.reps), false) },
                    restSec = ex.restSec, repsLabel = ex.reps
                )
            )
            sessionTitle = ex.nameAr
        } else if (planId != null) {
            val plan = plans.firstOrNull { it.id == planId } ?: return@LaunchedEffect
            val day = plan.days.getOrNull(dayIndex) ?: plan.days.firstOrNull() ?: return@LaunchedEffect
            val prescriptions = day.items.ifEmpty { day.exerciseIds.map { PlanItem(exerciseId = it) } }
            val states = prescriptions.mapNotNull { item ->
                val ex = exById[item.exerciseId] ?: return@mapNotNull null
                val setsCount = (if (item.sets > 0) item.sets else ex.sets).coerceIn(1, 8)
                val repsText = item.reps.ifBlank { ex.reps }
                val repsDefault = defaultReps(repsText)
                SessionExerciseState(
                    exercise = ex,
                    sets = List(setsCount) { SessionSetState(0.0, repsDefault, false) },
                    restSec = if (item.restSec > 0) item.restSec else ex.restSec,
                    repsLabel = repsText
                )
            }
            chosen = states
            if (day.weekday.isNotBlank()) {
                sessionTitle = "${if (day.focus.isNotBlank()) day.focus else day.title} — ${day.weekday}"
            } else {
                sessionTitle = "${plan.name} — ${day.title}"
            }
        } else {
            return@LaunchedEffect
        }
        if (chosen.isEmpty()) return@LaunchedEffect
        session.clear()
        session.addAll(chosen)
        initialized = true
    }

    LaunchedEffect(finished) {
        while (!finished) {
            delay(1000)
            elapsed += 1
            if (restRemaining > 0) restRemaining -= 1
        }
    }

    val totalSets = session.sumOf { it.sets.size }
    val doneSets = session.sumOf { ex -> ex.sets.count { it.done } }
    val doneExercises = session.count { ex -> ex.sets.all { it.done } && ex.sets.isNotEmpty() }
    fun allCompleted() = totalSets > 0 && doneSets == totalSets

    fun toggleSet(exIdx: Int, setIdx: Int) {
        if (exIdx !in session.indices) return
        val exState = session[exIdx]
        val set = exState.sets.getOrNull(setIdx) ?: return
        val newDone = !set.done
        val updatedSets = exState.sets.toMutableList().also { it[setIdx] = set.copy(done = newDone) }
        session[exIdx] = exState.copy(sets = updatedSets)
        if (newDone) {
            restRemaining = exState.restSec.coerceAtLeast(15)
            if (updatedSets.all { it.done }) {
                val next = session.indexOfFirst { s -> s.sets.any { !it.done } }
                if (next >= 0) activeIndex = next
            }
        }
    }

    fun updateSet(exIdx: Int, setIdx: Int, transform: (SessionSetState) -> SessionSetState) {
        if (exIdx !in session.indices) return
        val exState = session[exIdx]
        val sets = exState.sets.toMutableList()
        val cur = sets.getOrNull(setIdx) ?: return
        sets[setIdx] = transform(cur)
        session[exIdx] = exState.copy(sets = sets)
    }

    fun finishSession() {
        val inputs = session.map { exState ->
            WorkoutExerciseInput(
                exerciseId = exState.exercise.id, name = exState.exercise.nameAr, met = exState.exercise.met,
                sets = exState.sets.map { WorkoutSetInput(it.weightKg, it.reps, it.done) }
            )
        }
        vm.saveWorkoutSession(planId, sessionTitle, inputs, elapsed)
        savedSummary = Triple(elapsed.coerceAtLeast(1), doneSets, doneExercises)
        finished = true
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = sessionTitle,
            subtitle = if (initialized) "الجلسة جارية • ${Fmt.clock(elapsed)} • $doneSets/$totalSets مجموعة" else "جارٍ تجهيز الجلسة…",
            onBack = { if (initialized && doneSets > 0) showExitConfirm = true else onBack() }
        )
        if (!initialized) {
            EmptyState(Icons.Rounded.FitnessCenter, "جارٍ تحميل التمرين…", "إن استمرت المشكلة ارجع لشاشة التدريب واختر الجلسة من جديد.", modifier = Modifier.padding(top = 60.dp))
        } else {
            val active = session.getOrNull(activeIndex) ?: session.first()
            val exIdx = session.indexOf(active).coerceAtLeast(0)
            val catalogEx = catalog.exercise(active.exercise.id)
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // شريط التقدم
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconBadge(Icons.Rounded.Timer, extra.protein, extra.protein.copy(alpha = 0.13f), size = 36.dp, iconSize = 19.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("تقدم الجلسة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("$doneSets من $totalSets مجموعة • $doneExercises من ${session.size} تمرين", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(Fmt.clock(elapsed), style = MaterialTheme.typography.titleLarge, color = extra.protein, fontWeight = FontWeight.ExtraBold)
                            }
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(extra.protein.copy(alpha = 0.15f))) {
                                Box(Modifier.fillMaxWidth((doneSets.toFloat() / totalSets.coerceAtLeast(1)).coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(50)).background(extra.protein))
                            }
                        }
                    }
                }
                // مؤقت الراحة
                if (restRemaining > 0) {
                    item {
                        QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f), border = false, contentPadding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Timer, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(26.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("وقت الراحة بين المجموعات", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(Fmt.clock(restRemaining), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary, onClick = { restRemaining = 0 }) {
                                    Text("تخطي الراحة", modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                // اختيار التمرين
                if (session.size > 1) {
                    item {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            session.forEachIndexed { idx, st ->
                                val completed = st.sets.all { it.done }
                                PillChip(
                                    "${idx + 1}. ${st.exercise.nameAr}",
                                    idx == exIdx, { activeIndex = idx },
                                    leading = if (completed) Icons.Rounded.CheckCircle else null
                                )
                            }
                        }
                    }
                }
                // التمرين النشط بصورته الحقيقية المتحركة
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp), border = false, shape = RoundedCornerShape(26.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val images = catalogEx?.images.orEmpty()
                            if (images.isNotEmpty()) {
                                AnimatedExerciseImage(
                                    images = images, contentDescription = active.exercise.nameAr,
                                    modifier = Modifier.fillMaxWidth(), corner = 20.dp, aspectRatio = 1.55f
                                )
                            } else {
                                ExerciseIllustration(illustrationKey = active.exercise.illustrationKey, modifier = Modifier.fillMaxWidth(), aspectRatio = 1.8f)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(active.exercise.nameAr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                    if (catalogEx != null) {
                                        Text(catalogEx.nameEn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        "${active.exercise.muscleGroup} • ${active.sets.size} مجموعات × ${active.repsLabel.ifBlank { active.exercise.reps }} • راحة ${active.restSec} ثانية",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (catalogEx != null && catalogEx.tips.isNotBlank()) {
                                InfoBanner(catalogEx.tips, icon = Icons.Rounded.CheckCircle)
                            }
                        }
                    }
                }
                // المجموعات
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("سجّل مجموعاتك", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text("الوزن (كغ) • التكرارات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            active.sets.forEachIndexed { setIdx, set ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        Modifier.size(34.dp).clip(CircleShape)
                                            .background(if (set.done) extra.protein else extra.softSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${setIdx + 1}", style = MaterialTheme.typography.labelMedium, color = if (set.done) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                    }
                                    var weightText by remember(exIdx, setIdx, session.size) { mutableStateOf(if (set.weightKg == 0.0) "" else if (set.weightKg % 1.0 == 0.0) set.weightKg.toInt().toString() else set.weightKg.toString()) }
                                    var repsText by remember(exIdx, setIdx, session.size) { mutableStateOf(set.reps.toString()) }
                                    QiwamTextField(
                                        weightText, { input ->
                                            weightText = filterDecimal(input, 5)
                                            updateSet(exIdx, setIdx) { it.copy(weightKg = weightText.toDoubleOrNull() ?: 0.0) }
                                        },
                                        "الوزن", Modifier.weight(1f), KeyboardType.Decimal, suffix = "كغ"
                                    )
                                    QiwamTextField(
                                        repsText, { input ->
                                            repsText = input.filter(Char::isDigit).take(3)
                                            updateSet(exIdx, setIdx) { it.copy(reps = repsText.toIntOrNull() ?: 0) }
                                        },
                                        "التكرار", Modifier.weight(1f), KeyboardType.Number
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (set.done) extra.protein else MaterialTheme.colorScheme.surface,
                                        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (set.done) extra.protein else extra.cardBorder),
                                        onClick = { toggleSet(exIdx, setIdx) }
                                    ) {
                                        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Check, if (set.done) "تمت المجموعة" else "إكمال المجموعة", tint = if (set.done) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (doneExercises > 0 || profile != null) {
                    item {
                        val p = profile
                        val kcalEstimate = if (p != null) me.rn0x.qiwam.domain.nutrition.NutritionCalculator.exerciseCalories(active.exercise.met, p.weightKg, (elapsed.coerceAtLeast(60) / 60)) else 0
                        InfoBanner("قدّرنا حرقاً تقريبياً ${Fmt.int(kcalEstimate)} سعرة لهذه الجلسة حتى الآن (حسب وزنك ومدة التمرين). اضغط زر الإتمام بعد كل مجموعة ليبدأ مؤقت الراحة تلقائياً.", icon = Icons.Rounded.LocalFireDepartment, container = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 76.dp)) {
                PrimaryButton(
                    if (allCompleted()) "أنهِ الجلسة واحفظها" else "إنهاء وحفظ الجلسة",
                    { finishSession() }, Modifier.fillMaxWidth(), enabled = doneSets > 0, icon = Icons.Rounded.Check
                )
            }
        }
    }

    if (showExitConfirm) {
        Dialog(onDismissRequest = { showExitConfirm = false }) {
            QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("إنهاء الجلسة دون حفظ؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("سيتم فقدان المجموعات التي سجلتها في هذه الجلسة ($doneSets مجموعة).", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("متابعة التمرين", { showExitConfirm = false }, Modifier.weight(1f))
                        PrimaryButton("خروج", onBack, Modifier.weight(0.6f), container = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
                    }
                }
            }
        }
    }
    savedSummary?.let { (duration, sets, exs) ->
        Dialog(onDismissRequest = {}) {
            QiwamCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(20.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(70.dp).clip(CircleShape).background(extra.lime), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, null, tint = extra.onLime, modifier = Modifier.size(38.dp))
                    }
                    Text("أحسنت! تم حفظ جلستك", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    Text("المدة ${Fmt.clock(duration)}  •  $sets مجموعة  •  $exs تمرين", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Text("ستظهر الجلسة في سجل التدريب وتُحتسب ضمن نقاطك وتحديات هذا الأسبوع.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    PrimaryButton("العودة للتدريب", onBack, Modifier.fillMaxWidth(), icon = Icons.Rounded.FitnessCenter)
                }
            }
        }
    }
}

@Suppress("unused")
private fun roundInt(value: Double): Int = value.roundToInt()
