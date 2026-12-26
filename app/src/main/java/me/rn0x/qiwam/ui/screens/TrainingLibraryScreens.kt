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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.core.util.ShareUtils
import me.rn0x.qiwam.domain.training.EquipmentInfo
import me.rn0x.qiwam.domain.training.MuscleInfo
import me.rn0x.qiwam.domain.training.TrainingCatalogData
import me.rn0x.qiwam.domain.training.TrainingExercise
import me.rn0x.qiwam.domain.training.TrainingExtras
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.AccentBadge
import me.rn0x.qiwam.ui.components.AnimatedExerciseImage
import me.rn0x.qiwam.ui.components.EmptyState
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SectionTitle
import me.rn0x.qiwam.ui.components.StatTile
import me.rn0x.qiwam.ui.components.TrainingImage
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.net.URLEncoder

/** تطبيع عربي مبسّط للبحث (إزالة التشكيل وتوحيد الألف والهمزة والتاء المربوطة). */
fun normalizeTrainingText(text: String): String {
    val sb = StringBuilder()
    for (ch in text.trim().lowercase()) {
        when (ch) {
            'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
            'ى' -> sb.append('ي')
            'ة' -> sb.append('ه')
            'ؤ' -> sb.append('و')
            'ئ' -> sb.append('ي')
            'ـ' -> {}
            in '\u064B'..'\u065F' -> {}
            else -> if (ch.isLetterOrDigit() || ch == ' ') sb.append(ch)
        }
    }
    return sb.toString().replace(Regex("\\s+"), " ").trim()
}

// ======================= مكتبة التمارين =======================
@Composable
fun ExerciseLibraryScreen(
    vm: QiwamViewModel,
    initialMuscle: String?,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit
) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    var query by rememberSaveable { mutableStateOf("") }
    var muscleFilter by rememberSaveable(initialMuscle) {
        mutableStateOf(initialMuscle?.ifBlank { null } ?: "all")
    }
    var placeFilter by rememberSaveable { mutableStateOf("all") }
    var levelFilter by rememberSaveable { mutableStateOf("all") }

    val filtered = remember(catalog, query, muscleFilter, placeFilter, levelFilter) {
        val q = normalizeTrainingText(query)
        catalog.exercises.filter { ex ->
            val muscleOk = muscleFilter == "all" || ex.primaryMuscle == muscleFilter || muscleFilter in ex.secondaryMuscles
            val placeOk = when (placeFilter) {
                "home" -> ex.place == "home" || ex.place == "both"
                "gym" -> ex.place == "gym" || ex.place == "both"
                else -> true
            }
            val levelOk = levelFilter == "all" || ex.level == levelFilter
            val searchOk = q.isBlank() || normalizeTrainingText(ex.nameAr).contains(q) ||
                normalizeTrainingText(ex.nameEn).contains(q) ||
                normalizeTrainingText(catalog.muscleName(ex.primaryMuscle)).contains(q) ||
                normalizeTrainingText(ex.equipmentAr).contains(q)
            muscleOk && placeOk && levelOk && searchOk
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "مكتبة التمارين",
            subtitle = "${catalog.exercises.size} تمرين بصور حقيقية وشرح عربي وإنجليزي",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                QiwamTextField(query, { query = it }, "ابحث بالعربي أو الإنجليزي…", Modifier.fillMaxWidth())
            }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("كل العضلات", muscleFilter == "all", { muscleFilter = "all" })
                    catalog.muscles.forEach { m ->
                        PillChip(m.nameAr, muscleFilter == m.id, { muscleFilter = m.id })
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("كل الأماكن", placeFilter == "all", { placeFilter = "all" })
                    PillChip("منزل", placeFilter == "home", { placeFilter = "home" })
                    PillChip("جيم", placeFilter == "gym", { placeFilter = "gym" })
                }
            }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("كل المستويات", levelFilter == "all", { levelFilter = "all" })
                    listOf("مبتدئ", "متوسط", "متقدم").forEach { lv ->
                        PillChip(lv, levelFilter == lv, { levelFilter = lv })
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("النتائج", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${filtered.size} من ${catalog.exercises.size} تمرين", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!catalog.loaded) {
                item { EmptyState(Icons.Rounded.FitnessCenter, "جارٍ تجهيز مكتبة التمارين…", "ستظهر التمارين خلال لحظات.", modifier = Modifier.padding(top = 24.dp)) }
            } else if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Rounded.Search, "لا توجد تمارين مطابقة", "جرّب كلمة بحث أخرى أو غيّر العضلة/المكان/المستوى.",
                        actionLabel = "إعادة ضبط التصفية",
                        onAction = { query = ""; muscleFilter = "all"; placeFilter = "all"; levelFilter = "all" }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { ex ->
                    ExerciseRowCard(ex = ex, catalog = catalog, onClick = { onOpenExercise(ex.id) })
                }
            }
        }
    }
}

// ======================= تفاصيل التمرين =======================
@Composable
fun ExerciseDetailScreen(
    vm: QiwamViewModel,
    exerciseId: String,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onOpenExercise: (String) -> Unit
) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    val ex = catalog.exercise(exerciseId)
    val context = LocalContext.current
    val extra = QiwamColors.extra
    var showEnglish by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = ex?.nameAr ?: "تفاصيل التمرين",
            subtitle = ex?.let { "${catalog.muscleName(it.primaryMuscle)} • ${it.equipmentAr} • ${it.level}" } ?: "جارٍ التحميل…",
            onBack = onBack
        )
        if (ex == null) {
            if (!catalog.loaded) {
                EmptyState(Icons.Rounded.FitnessCenter, "جارٍ تجهيز التمرين…", "ستظهر التفاصيل خلال لحظات.", modifier = Modifier.padding(top = 40.dp))
            } else {
                EmptyState(Icons.Rounded.FitnessCenter, "التمرين غير موجود", "قد يكون التمرين غير متوفر في المكتبة الحالية.")
            }
            return@Column
        }
        val accent = parseHexColorCompat(catalog.muscleAccent(ex.primaryMuscle))
        val muscle = catalog.muscle(ex.primaryMuscle)
        val equipment = catalog.equipment(ex.equipment)
        val related = remember(catalog, ex) { catalog.exercises.filter { it.primaryMuscle == ex.primaryMuscle && it.id != ex.id }.take(5) }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // الصورة الحقيقية المتحركة (إطارا البداية والنهاية)
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp), border = false, shape = RoundedCornerShape(28.dp)) {
                    Box {
                        AnimatedExerciseImage(
                            images = ex.images, contentDescription = ex.nameAr,
                            modifier = Modifier.fillMaxWidth(), corner = 22.dp, aspectRatio = 1.32f
                        )
                        AccentBadge(
                            text = "عرض توضيحي حقيقي", background = Color(0xCC071613), contentColor = Color.White,
                            modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                        )
                    }
                }
            }
            // الاسم بالعربية والإنجليزية
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(ex.nameAr, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text(ex.nameEn, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AccentBadge(text = catalog.muscleName(ex.primaryMuscle), background = accent.copy(alpha = 0.15f), contentColor = accent)
                        AccentBadge(text = ex.equipmentAr, background = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                        AccentBadge(text = ex.level, background = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                        AccentBadge(text = TrainingExtras.placeLabel(ex.place), background = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                        AccentBadge(text = TrainingExtras.categoryLabel(ex.category), background = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                        AccentBadge(
                            text = if (ex.mechanic == "compound") "تمرين مركّب" else "تمرين معزول",
                            background = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            // أرقام سريعة
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("المجموعات", "${ex.sets}", Modifier.weight(1f), icon = Icons.Rounded.FitnessCenter, tint = extra.protein)
                    StatTile("التكرارات", ex.reps, Modifier.weight(1.25f), icon = Icons.Rounded.Speed, tint = extra.water)
                    StatTile("الراحة", "${ex.restSec} ث", Modifier.weight(1f), icon = Icons.Rounded.Timer, tint = extra.carbs)
                }
            }
            // العضلات المستهدفة
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("العضلات المستهدفة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TrainingImage(
                                path = muscle?.image.orEmpty(), contentDescription = muscle?.nameAr,
                                modifier = Modifier.size(64.dp), corner = 16.dp, contentScale = ContentScale.Fit, background = Color.White
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("العضلة الأساسية", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                                Text(muscle?.nameAr ?: ex.muscleGroup, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text("${muscle?.nameEn.orEmpty()} • ${muscle?.scientificName.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (ex.secondaryMuscles.isNotEmpty()) {
                            Text("عضلات مساعدة", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ex.secondaryMuscles.forEach { id ->
                                    val m = catalog.muscle(id)
                                    Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = {}) {
                                        Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            TrainingImage(path = m?.image.orEmpty(), contentDescription = m?.nameAr, modifier = Modifier.size(22.dp), corner = 7.dp, contentScale = ContentScale.Fit, background = Color.White)
                                            Text(m?.nameAr ?: id, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        if (equipment != null) {
                            Surface(shape = RoundedCornerShape(16.dp), color = extra.softSurfaceAlt, onClick = {}) {
                                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TrainingImage(path = equipment.image, contentDescription = equipment.nameAr, modifier = Modifier.size(46.dp), corner = 12.dp)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text("الأداة المطلوبة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        Text("${equipment.nameAr} • ${equipment.nameEn}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // خطوات الأداء
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("خطوات الأداء الصحيح", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ex.instructions.forEachIndexed { i, step ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                                    Text("${i + 1}", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                                }
                                Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), lineHeight = 23.sp)
                            }
                        }
                        if (ex.instructionsEn.isNotEmpty()) {
                            Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = { showEnglish = !showEnglish }) {
                                Text(
                                    if (showEnglish) "إخفاء الشرح الإنجليزي" else "عرض الشرح الإنجليزي",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                                )
                            }
                            if (showEnglish) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ex.instructionsEn.forEachIndexed { i, step ->
                                        Text("${i + 1}. $step", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (ex.tips.isNotBlank()) {
                item { InfoBanner("نصيحة الأداء: ${ex.tips}", icon = Icons.Rounded.CheckCircle) }
            }
            // فيديو الشرح
            item {
                QiwamCard(Modifier.fillMaxWidth(), onClick = {
                    val url = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(ex.youtubeQuery, "UTF-8")
                    ShareUtils.openUrl(context, url)
                }, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBadge(Icons.Rounded.PlayCircle, Color(0xFFFF3B30), Color(0xFFFF3B30).copy(alpha = 0.12f), size = 44.dp, iconSize = 24.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("فيديو الشرح على يوتيوب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("«${ex.youtubeQuery}» — يفتح في تطبيق يوتيوب أو المتصفح", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.PlayCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    }
                }
            }
            // تمارين ذات صلة
            if (related.isNotEmpty()) {
                item {
                    SectionTitle(title = "تمارين لنفس العضلة", subtitle = "نوّع زواياك وحركاتك")
                }
                items(related, key = { "rel_${it.id}" }) { r ->
                    ExerciseRowCard(ex = r, catalog = catalog, onClick = { onOpenExercise(r.id) })
                }
            }
            item { InfoBanner("توقف فوراً إذا شعرت بألم حاد أو دوخة، واستشر مختصاً قبل العودة للتمرين. المحتوى إرشادي وليس استشارة طبية.", icon = Icons.Rounded.Info) }
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 76.dp)) {
            PrimaryButton("ابدأ التمرين الآن", onStart, Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow)
        }
    }
}

// ======================= العضلات =======================
@Composable
fun MuscleGroupsScreen(vm: QiwamViewModel, onBack: () -> Unit, onOpenMuscle: (String) -> Unit) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "مجموعات العضلات",
            subtitle = "${catalog.muscles.size} عضلة • صورة تشريحية وشرح مبسّط",
            onBack = onBack
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(2) }) {
                InfoBanner("اضغط على أي عضلة لتشاهد موقعها في الجسم ووظيفتها وأهم التمارين التي تستهدفها. الصور تشريحية حقيقية ومجانية الترخيص.", icon = Icons.Rounded.AccessibilityNew)
            }
            items(catalog.muscles, key = { it.id }) { m ->
                MuscleGridCard(muscle = m, count = catalog.exercises.count { it.primaryMuscle == m.id }, onClick = { onOpenMuscle(m.id) })
            }
        }
    }
}

@Composable
private fun MuscleGridCard(muscle: MuscleInfo, count: Int, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    val accent = parseHexColorCompat(muscle.accent)
    Surface(
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extra.cardBorder), onClick = onClick
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(132.dp).background(Color.White)) {
                TrainingImage(
                    path = muscle.image, contentDescription = muscle.nameAr, modifier = Modifier.fillMaxSize(),
                    corner = 24.dp, contentScale = ContentScale.Fit, background = Color.White
                )
                AccentBadge(
                    text = "${count} تمرين", background = accent.copy(alpha = 0.16f), contentColor = accent,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                )
                Box(Modifier.align(Alignment.BottomStart).padding(8.dp).size(34.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.94f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.ChevronLeft, null, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(muscle.nameAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(muscle.nameEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun MuscleDetailScreen(
    vm: QiwamViewModel,
    muscleId: String,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit
) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    val muscle = catalog.muscle(muscleId)
    val extra = QiwamColors.extra
    var showEnglish by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = muscle?.nameAr ?: "العضلة",
            subtitle = muscle?.let { "${it.nameEn} • ${it.scientificName}" } ?: "جارٍ التحميل…",
            onBack = onBack
        )
        if (muscle == null) {
            if (!catalog.loaded) EmptyState(Icons.Rounded.AccessibilityNew, "جارٍ تجهيز بيانات العضلة…", "ستظهر خلال لحظات.", modifier = Modifier.padding(top = 40.dp))
            else EmptyState(Icons.Rounded.AccessibilityNew, "العضلة غير موجودة", "ارجع لقائمة العضلات واختر مجموعة أخرى.")
            return@Column
        }
        val accent = parseHexColorCompat(muscle.accent)
        val primary = remember(catalog, muscleId) { catalog.exercises.filter { it.primaryMuscle == muscleId } }
        val secondary = remember(catalog, muscleId) { catalog.exercises.filter { it.primaryMuscle != muscleId && muscleId in it.secondaryMuscles }.take(8) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // الصورة التشريحية
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp), border = false, shape = RoundedCornerShape(28.dp)) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White)) {
                        TrainingImage(
                            path = muscle.image, contentDescription = muscle.nameAr,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1.18f), corner = 22.dp,
                            contentScale = ContentScale.Fit, background = Color.White
                        )
                        AccentBadge(
                            text = muscle.nameAr, background = accent, contentColor = Color.White,
                            modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                        )
                        AccentBadge(
                            text = "${primary.size} تمرين أساسي", background = Color(0xCC071613), contentColor = Color.White,
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                        )
                    }
                }
            }
            // نبذة ووظيفة
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(muscle.nameAr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Text("${muscle.nameEn} — ${muscle.scientificName}", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                        Text("نبذة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(muscle.summaryAr, style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                        Text("وظيفتها", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(muscle.functionAr, style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                        Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = { showEnglish = !showEnglish }) {
                            Text(
                                if (showEnglish) "إخفاء الإنجليزية" else "عرض الوصف الإنجليزي",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                            )
                        }
                        if (showEnglish) {
                            Text(muscle.summaryEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
                            Text(muscle.functionEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
                        }
                    }
                }
            }
            // نصائح
            if (muscle.tipsAr.isNotEmpty()) {
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("نصائح لتدريب ${muscle.nameAr}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            muscle.tipsAr.forEachIndexed { i, tip ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                    IconBadge(Icons.Rounded.AutoAwesome, accent, accent.copy(alpha = 0.13f), size = 28.dp, iconSize = 15.dp)
                                    Text(tip, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), lineHeight = 22.sp)
                                }
                            }
                        }
                    }
                }
            }
            // تمارين العضلة
            item {
                SectionTitle(title = "تمارين تستهدف ${muscle.nameAr}", subtitle = "${primary.size} تمرين أساسي — اضغط على أي تمرين لتفاصيله")
            }
            if (primary.isEmpty()) {
                item { InfoBanner("لا توجد تمارين أساسية مسجّلة لهذه العضلة حالياً؛ راجع التمارين المساعدة أدناه.", icon = Icons.Rounded.Info) }
            } else {
                items(primary, key = { "p_${it.id}" }) { ex ->
                    ExerciseRowCard(ex = ex, catalog = catalog, onClick = { onOpenExercise(ex.id) })
                }
            }
            if (secondary.isNotEmpty()) {
                item {
                    SectionTitle(title = "تمارين مساعدة", subtitle = "تشغّل ${muscle.nameAr} كعضلة ثانوية")
                }
                items(secondary, key = { "s_${it.id}" }) { ex ->
                    ExerciseRowCard(ex = ex, catalog = catalog, onClick = { onOpenExercise(ex.id) })
                }
            }
            item { InfoBanner("المعلومات التشريحية مبسّطة لأغراض التدريب ولا تُعد مرجعاً طبياً.", icon = Icons.Rounded.Info) }
        }
    }
}

// ======================= المعدات =======================
@Composable
fun EquipmentScreen(vm: QiwamViewModel, onBack: () -> Unit, onOpenEquipment: (String) -> Unit) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "معدات وأدوات الجيم",
            subtitle = "${catalog.equipment.size} أداة بصور حقيقية وشرح عربي وإنجليزي",
            onBack = onBack
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(2) }) {
                InfoBanner("تعرّف على كل أداة قبل استخدامها: صورتها الحقيقية، استخداماتها، ونصائح الأمان عند التدريب بها.", icon = Icons.Rounded.FitnessCenter)
            }
            items(catalog.equipment, key = { it.id }) { eq ->
                EquipmentGridCard(eq = eq, count = catalog.exercisesForEquipment(eq.id).size, onClick = { onOpenEquipment(eq.id) })
            }
        }
    }
}

@Composable
private fun EquipmentGridCard(eq: EquipmentInfo, count: Int, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    Surface(
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extra.cardBorder), onClick = onClick
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(110.dp)) {
                TrainingImage(path = eq.image, contentDescription = eq.nameAr, modifier = Modifier.fillMaxSize(), corner = 24.dp, contentScale = ContentScale.Crop)
                if (count > 0) {
                    AccentBadge(
                        text = "$count تمرين", background = Color(0xCC071613), contentColor = Color.White,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    )
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(eq.nameAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(eq.nameEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(eq.summaryAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            }
        }
    }
}

@Composable
fun EquipmentDetailScreen(
    vm: QiwamViewModel,
    equipmentId: String,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit
) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    val eq = catalog.equipment(equipmentId)
    val extra = QiwamColors.extra

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(title = eq?.nameAr ?: "المعدة", subtitle = eq?.let { "${it.nameEn} • دليل الاستخدام" } ?: "جارٍ التحميل…", onBack = onBack)
        if (eq == null) {
            if (!catalog.loaded) EmptyState(Icons.Rounded.FitnessCenter, "جارٍ تجهيز بيانات المعدة…", "ستظهر خلال لحظات.", modifier = Modifier.padding(top = 40.dp))
            else EmptyState(Icons.Rounded.FitnessCenter, "المعدة غير موجودة", "ارجع لقائمة المعدات واختر أداة أخرى.")
            return@Column
        }
        val related = remember(catalog, equipmentId) { catalog.exercisesForEquipment(equipmentId) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp), border = false, shape = RoundedCornerShape(28.dp)) {
                    TrainingImage(path = eq.image, contentDescription = eq.nameAr, modifier = Modifier.fillMaxWidth().aspectRatio(1.5f), corner = 22.dp, contentScale = ContentScale.Crop)
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(eq.nameAr, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text(eq.nameEn, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                }
            }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ما هي؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(eq.summaryAr, style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                        Text(eq.summaryEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
                    }
                }
            }
            if (eq.usesAr.isNotEmpty()) {
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("استخدامات شائعة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            eq.usesAr.forEach { use ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.padding(top = 7.dp).size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                    Text(use, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), lineHeight = 22.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (eq.tipsAr.isNotEmpty()) {
                item { InfoBanner("نصائح الاستخدام: ${eq.tipsAr.joinToString(" ")}", icon = Icons.Rounded.CheckCircle) }
            }
            if (related.isNotEmpty()) {
                item { SectionTitle(title = "تمارين تستخدم ${eq.nameAr}", subtitle = "${related.size} تمرين") }
                items(related, key = { "eq_${it.id}" }) { ex ->
                    ExerciseRowCard(ex = ex, catalog = catalog, onClick = { onOpenExercise(ex.id) })
                }
            }
            item { InfoBanner("تأكد من ضبط الجهاز وسلامة الأدوات قبل الاستخدام، واسأل مدرب النادي إذا لم تكن متأكداً من طريقة التشغيل.", icon = Icons.Rounded.Info) }
        }
    }
}

/** أيقونة مساعدة للاستخدام الداخلي. */
@Suppress("unused")
private val unusedTrainingIcon: ImageVector = Icons.Rounded.PlayCircle
