package me.rn0x.qiwam.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.training.GlossaryTerm
import me.rn0x.qiwam.domain.training.WorkoutTip
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.AccentBadge
import me.rn0x.qiwam.ui.components.EmptyState
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.theme.QiwamColors

// ======================= المصطلحات =======================
@Composable
fun GlossaryScreen(vm: QiwamViewModel, onBack: () -> Unit) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("all") }
    var expandedId by rememberSaveable { mutableStateOf<String?>("set") }

    val filtered = remember(catalog, query, category) {
        val q = normalizeTrainingText(query)
        catalog.glossary.filter { t ->
            val catOk = category == "all" || t.category == category
            val searchOk = q.isBlank() || normalizeTrainingText(t.termAr).contains(q) ||
                normalizeTrainingText(t.termEn).contains(q) ||
                normalizeTrainingText(t.definitionAr).contains(q)
            catOk && searchOk
        }
    }
    fun categoryName(id: String): String = catalog.glossaryCategories.firstOrNull { it.id == id }?.nameAr ?: "مصطلح"

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "مصطلحات التدريب",
            subtitle = "${catalog.glossary.size} مصطلح • عربي وإنجليزي بشرح مبسّط",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { QiwamTextField(query, { query = it }, "ابحث عن مصطلح… مثل: RPE، مجموعة، تضخيم", Modifier.fillMaxWidth()) }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("الكل (${catalog.glossary.size})", category == "all", { category = "all" })
                    catalog.glossaryCategories.forEach { c ->
                        PillChip(c.nameAr, category == c.id, { category = c.id })
                    }
                }
            }
            if (catalog.glossary.isEmpty() && !catalog.loaded) {
                item { EmptyState(Icons.Rounded.AutoStories, "جارٍ تجهيز المصطلحات…", "ستظهر خلال لحظات.", modifier = Modifier.padding(top = 24.dp)) }
            } else if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Rounded.Search, "لا توجد مصطلحات مطابقة", "جرّب كلمة أخرى أو اختر فئة مختلفة.",
                        actionLabel = "إعادة الضبط", onAction = { query = ""; category = "all" }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { term ->
                    GlossaryTermCard(
                        term = term, categoryName = categoryName(term.category),
                        expanded = expandedId == term.id,
                        onToggle = { expandedId = if (expandedId == term.id) null else term.id }
                    )
                }
            }
            item { InfoBanner("هذه المصطلحات شائعة في صالات التدريب والبرامج الرياضية، ومعرفتها تساعدك على فهم خطتك والتحدث مع المدرب بثقة.", icon = Icons.Rounded.AutoStories) }
        }
    }
}

@Composable
private fun GlossaryTermCard(term: GlossaryTerm, categoryName: String, expanded: Boolean, onToggle: () -> Unit) {
    val extra = QiwamColors.extra
    QiwamCard(Modifier.fillMaxWidth(), onClick = onToggle, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.AutoStories, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f), size = 38.dp, iconSize = 20.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(term.termAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        AccentBadge(text = categoryName, background = extra.softSurface, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(term.termEn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = if (expanded) "إخفاء" else "عرض", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(term.definitionAr, style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                    if (term.exampleAr.isNotBlank()) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(extra.softSurface).padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Rounded.Lightbulb, null, tint = extra.calorie, modifier = Modifier.size(17.dp))
                            Text("مثال: ${term.exampleAr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), lineHeight = 20.sp)
                        }
                    }
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(1.dp)).background(extra.cardBorder).padding(top = 1.dp))
                    Text("English: ${term.definitionEn}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                    if (term.exampleEn.isNotBlank()) {
                        Text("Example: ${term.exampleEn}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ======================= النصائح =======================
@Composable
fun TipsScreen(vm: QiwamViewModel, onBack: () -> Unit) {
    val catalog by vm.training.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    var category by rememberSaveable { mutableStateOf("all") }
    var showEnglish by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(catalog, category) {
        if (category == "all") catalog.tips else catalog.tips.filter { it.category == category }
    }
    fun categoryName(id: String): String = catalog.tipCategories.firstOrNull { it.id == id }?.nameAr ?: ""

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(
            title = "نصائح لبناء العضلات",
            subtitle = "${catalog.tips.size} نصيحة عملية • تدريب، تغذية، استشفاء واستمرارية",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("الكل", category == "all", { category = "all" })
                    catalog.tipCategories.forEach { c -> PillChip(c.nameAr, category == c.id, { category = c.id }) }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Surface(shape = RoundedCornerShape(50), color = extra.softSurface, onClick = { showEnglish = !showEnglish }) {
                        Text(
                            if (showEnglish) "إخفاء الترجمة الإنجليزية" else "إظهار الترجمة الإنجليزية",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (catalog.tips.isEmpty() && !catalog.loaded) {
                item { EmptyState(Icons.Rounded.Lightbulb, "جارٍ تجهيز النصائح…", "ستظهر خلال لحظات.", modifier = Modifier.padding(top = 24.dp)) }
            } else {
                items(filtered, key = { it.id }) { tip ->
                    TipCard(tip = tip, categoryName = categoryName(tip.category), showEnglish = showEnglish)
                }
            }
            item {
                InfoBanner("النصائح إرشادية عامة وليست استشارة طبية أو غذائية فردية. استشر مختصاً قبل بدء أي برنامج أو مكمّل، وخصوصاً مع الأمراض المزمنة أو الحمل.", icon = Icons.Rounded.CheckCircle)
            }
        }
    }
}

@Composable
private fun TipCard(tip: WorkoutTip, categoryName: String, showEnglish: Boolean) {
    val extra = QiwamColors.extra
    val accent = when (tip.category) {
        "nutrition" -> extra.carbs
        "recovery" -> extra.water
        "mindset" -> extra.lime
        else -> MaterialTheme.colorScheme.primary
    }
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(Icons.Rounded.Lightbulb, accent, accent.copy(alpha = 0.16f), size = 40.dp, iconSize = 21.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tip.titleAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(tip.titleEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (categoryName.isNotBlank()) AccentBadge(text = categoryName, background = accent.copy(alpha = 0.14f), contentColor = accent)
            }
            Text(tip.bodyAr, style = MaterialTheme.typography.bodyMedium, lineHeight = 24.sp)
            if (showEnglish) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(1.dp)).background(extra.cardBorder).padding(top = 1.dp))
                Text(tip.bodyEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
            }
        }
    }
}

@Suppress("unused")
private fun tipCountLabel(count: Int): String = Fmt.int(count)
