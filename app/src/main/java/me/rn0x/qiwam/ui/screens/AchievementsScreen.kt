package me.rn0x.qiwam.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.domain.model.Achievement
import me.rn0x.qiwam.domain.model.GamificationState
import me.rn0x.qiwam.domain.model.WeeklyChallenge
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.LoadingScreen
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SectionTitle
import me.rn0x.qiwam.ui.components.qiwamIcon
import me.rn0x.qiwam.ui.theme.QiwamColors

@Composable
fun AchievementsScreen(vm: QiwamViewModel, onBack: () -> Unit) {
    val gamification by vm.gamification.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    val g = gamification
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(title = "الإنجازات والتحفيز", subtitle = "نقاط • مستويات • تحديات أسبوعية", onBack = onBack)
        if (g == null) {
            LoadingScreen("جارٍ حساب إنجازاتك…")
            return@Column
        }
        val shareTarget = g.achievements.lastOrNull { it.unlocked }
        val unlockedCount = g.achievements.count { it.unlocked }
        val lockedCount = g.achievements.size - unlockedCount
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ===== بطاقة المستوى البطولية =====
            item {
                LevelHeroCard(
                    g = g, shareEnabled = shareTarget != null,
                    onShare = {
                        if (shareTarget != null) vm.shareAchievementCard(shareTarget)
                        else vm.showMessage("أكمل أول إنجاز لتتمكن من مشاركته")
                    }
                )
            }

            // ===== تحديات الأسبوع =====
            item {
                SectionTitle("تحديات هذا الأسبوع", subtitle = "تتجدد كل يوم سبت — أكمل التحدي لتحصل على نقاطه")
            }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        g.challenges.forEachIndexed { idx, ch ->
                            if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                            ChallengeRow(ch)
                        }
                    }
                }
            }

            // ===== الإنجازات =====
            item {
                var filter by rememberSaveable { mutableStateOf(0) }
                val list = when (filter) {
                    1 -> g.achievements.filter { it.unlocked }
                    2 -> g.achievements.filter { !it.unlocked }
                    else -> g.achievements
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(
                        "الإنجازات", subtitle = "$unlockedCount مفتوحة من ${g.achievements.size} • اضغط على إنجاز مفتوح لمشاركته"
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillChip("الكل (${g.achievements.size})", selected = filter == 0, onClick = { filter = 0 })
                        PillChip("مفتوحة ($unlockedCount)", selected = filter == 1, onClick = { filter = 1 })
                        PillChip("قيد الإنجاز ($lockedCount)", selected = filter == 2, onClick = { filter = 2 })
                    }
                }
                list.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { ach ->
                            AchievementCard(
                                ach = ach, modifier = Modifier.weight(1f),
                                onClick = {
                                    if (ach.unlocked) vm.shareAchievementCard(ach)
                                    else vm.showMessage("أكمل: ${ach.description}")
                                }
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            item {
                InfoBanner(
                    "اكسب النقاط بتسجيل الوجبات (+8 لكل وجبة)، شرب الماء (+2 لكل 250 مل)، تحقيق الخطوات (+30 عند الوصول لهدفك اليومي)، إتمام التمارين (+35)، وقياس الجسم (+15). الإنجازات المفتوحة تمنحك نقاطاً إضافية.",
                    icon = Icons.Rounded.EmojiEvents
                )
            }
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "قِوام — التحفيز بطريقة صحية ومستدامة",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelHeroCard(g: GamificationState, shareEnabled: Boolean, onShare: () -> Unit) {
    val extra = QiwamColors.extra
    val animatedProgress by animateFloatAsState(targetValue = g.levelProgress.coerceIn(0f, 1f), animationSpec = tween(900), label = "levelProgress")
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(extra.heroStart, Color(0xFF0B7A64), extra.heroEnd),
                    start = Offset.Zero, end = Offset(1000f, 700f)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.dp))
    ) {
        Box(Modifier.align(Alignment.TopEnd).offset(x = 36.dp, y = (-44).dp).size(150.dp).clip(CircleShape).background(extra.lime.copy(alpha = 0.13f)))
        Box(Modifier.align(Alignment.BottomStart).offset(x = (-40).dp, y = 56.dp).size(130.dp).clip(CircleShape).background(extra.water.copy(alpha = 0.14f)))
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)))
                    Box(Modifier.size(60.dp).clip(CircleShape).background(extra.lime), contentAlignment = Alignment.Center) {
                        Text("${g.level}", style = MaterialTheme.typography.headlineMedium, color = extra.onLime, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("المستوى ${g.level} • ${g.levelTitle}", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text("${Fmt.int(g.points)} نقطة  •  ${unlockedText(g)}", color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroStat(Icons.Rounded.LocalFireDepartment, "${g.streak}", "يوم التزام", extra.lime, Modifier.weight(1f))
                HeroStat(Icons.Rounded.WorkspacePremium, Fmt.int(g.points), "نقطة", Color.White, Modifier.weight(1f))
                HeroStat(Icons.Rounded.EmojiEvents, "${g.unlockedCount}", "إنجازاً", extra.gold, Modifier.weight(1f))
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))) {
                    Box(
                        Modifier.fillMaxWidth(animatedProgress.coerceAtLeast(if (g.levelProgress > 0f) 0.04f else 0f)).height(10.dp)
                            .clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(extra.lime, Color(0xFF8FE8C7))))
                    )
                }
                Text(
                    if (g.pointsToNext > 0) "متبقٍ ${Fmt.int(g.pointsToNext)} نقطة للوصول للمستوى ${g.level + 1} (${(g.levelProgress * 100).toInt().coerceIn(0, 100)}%)" else "وصلت إلى أعلى مستوى — رمز قِوام!",
                    color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.labelSmall
                )
            }
            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.16f), onClick = onShare) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Share, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text("شارك إنجازك", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun unlockedText(g: GamificationState): String = "${g.unlockedCount} من ${g.achievements.size} إنجازاً"

@Composable
private fun HeroStat(icon: ImageVector, value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.10f)).padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
            Text(value, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        }
        Text(label, color = Color.White.copy(alpha = 0.74f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ChallengeRow(ch: WeeklyChallenge) {
    val extra = QiwamColors.extra
    val animated by animateFloatAsState(targetValue = ch.fraction.coerceIn(0f, 1f), animationSpec = tween(800), label = "challenge")
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(
                qiwamIcon(ch.icon),
                if (ch.completed) extra.success else extra.protein,
                if (ch.completed) extra.success.copy(alpha = 0.15f) else extra.protein.copy(alpha = 0.12f),
                size = 40.dp, iconSize = 20.dp
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(ch.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (ch.completed) Icon(Icons.Rounded.CheckCircle, "مكتمل", tint = extra.success, modifier = Modifier.size(15.dp))
                }
                Text(ch.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(shape = RoundedCornerShape(50), color = if (ch.completed) extra.success.copy(alpha = 0.15f) else extra.softSurface) {
                Text(
                    "+${ch.rewardPoints}", modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall, color = if (ch.completed) extra.success else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(50)).background(extra.cardBorder)) {
                Box(
                    Modifier.fillMaxWidth(animated.coerceAtLeast(if (ch.progress > 0) 0.04f else 0f)).height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (ch.completed) Brush.horizontalGradient(listOf(extra.success, extra.success))
                            else Brush.horizontalGradient(listOf(extra.protein, extra.lime))
                        )
                )
            }
            Text(
                "${ch.progress.coerceAtMost(ch.target)}/${ch.target} ${ch.unit}",
                style = MaterialTheme.typography.labelSmall, color = if (ch.completed) extra.success else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AchievementCard(ach: Achievement, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val extra = QiwamColors.extra
    val unlocked = ach.unlocked
    val accent = if (unlocked) extra.protein else MaterialTheme.colorScheme.onSurfaceVariant
    val animated by animateFloatAsState(targetValue = ach.fraction.coerceIn(0f, 1f), animationSpec = tween(800), label = "ach")
    QiwamCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(13.dp),
        shape = RoundedCornerShape(22.dp),
        containerColor = if (unlocked) MaterialTheme.colorScheme.surface else extra.softSurface.copy(alpha = 0.62f),
        border = unlocked
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    qiwamIcon(ach.icon),
                    if (unlocked) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    if (unlocked) accent.copy(alpha = 0.14f) else extra.cardBorder.copy(alpha = 0.55f),
                    size = 40.dp, iconSize = 21.dp
                )
                Spacer(Modifier.weight(1f))
                if (unlocked) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(extra.success.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, null, tint = extra.success, modifier = Modifier.size(14.dp))
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
                        Text("+${ach.points}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                ach.title, style = MaterialTheme.typography.titleSmall,
                color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                ach.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp
            )
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(if (unlocked) extra.success.copy(alpha = 0.18f) else extra.cardBorder)) {
                Box(
                    Modifier.fillMaxWidth(animated.coerceAtLeast(if (ach.progress > 0) 0.04f else 0f)).height(6.dp)
                        .clip(RoundedCornerShape(50)).background(if (unlocked) extra.success else extra.protein.copy(alpha = 0.75f))
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${ach.progress.coerceAtMost(ach.target)} / ${Fmt.int(ach.target)}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (unlocked) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Share, null, tint = extra.protein, modifier = Modifier.size(12.dp))
                        Text("مشاركة", style = MaterialTheme.typography.labelSmall, color = extra.protein, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("${(ach.fraction.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
