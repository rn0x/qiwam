package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.Routes
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamLogo
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.theme.QiwamColors

private data class MoreTool(val title: String, val subtitle: String, val icon: ImageVector, val route: String, val color: Color)
private data class MoreSection(val title: String, val subtitle: String, val tools: List<MoreTool>)

/** صفحة «المزيد» (المرحلة 47) — أدوات قِوام مرتّبة في أقسام واضحة مع بطاقة ملف شخصي غنية. */
@Composable
fun MoreScreen(vm: QiwamViewModel, onNavigate: (String) -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val gamification by vm.gamification.collectAsStateWithLifecycle()
    val todayActivity by vm.todayActivity.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    val p = profile
    val g = gamification

    val sections = listOf(
        MoreSection(
            title = "الذكاء المحلي",
            subtitle = "أدوات تفهم بياناتك وتجيبك على جهازك",
            tools = listOf(
                MoreTool("المدرب الذكي", "محادثة محلية متخصصة في التغذية والتمارين والعافية", Icons.Rounded.Psychology, Routes.COACH, extra.protein),
                MoreTool("مركز النماذج المحلية", "نماذج الذكاء: المدمج والاختياري وحالة كل نموذج", Icons.Rounded.Memory, Routes.MODELS, extra.fat)
            )
        ),
        MoreSection(
            title = "التغذية والوجبات",
            subtitle = "خطط وأدوات لتنظيم أكلك اليومي",
            tools = listOf(
                MoreTool("الخطة الغذائية الذكية", "خطة 7 أيام حسب هدفك وسعراتك وتفضيلاتك", Icons.Rounded.RestaurantMenu, Routes.DIET_PLAN, extra.protein),
                MoreTool("إضافة وجبة", "صورة • وصف • صوت — تحليل محلي على جهازك", Icons.Rounded.CameraAlt, Routes.MEAL_SCAN, extra.calorie),
                MoreTool("سجل الوجبات", "وجباتك المحلّلة وصورها وقيمها الغذائية", Icons.Rounded.History, Routes.MEAL_HISTORY, extra.gold),
                MoreTool("جداول الوجبات", "أفكار وجبات جاهزة حسب هدفك ومستوى سعراتك", Icons.Rounded.LunchDining, Routes.MEAL_TABLES, extra.success),
                MoreTool("ماسح المنتجات", "باركود ومكتبة منتجات محلية دون إنترنت", Icons.Rounded.QrCodeScanner, Routes.BARCODE, extra.carbs)
            )
        ),
        MoreSection(
            title = "تقدّمي والتحفيز",
            subtitle = "تابع إنجازك واحتفل بخطواتك",
            tools = listOf(
                MoreTool("الإنجازات والتحديات", "نقاط ومستويات وسلسلة التزام وتحديات أسبوعية", Icons.Rounded.EmojiEvents, Routes.ACHIEVEMENTS, extra.gold),
                MoreTool("تقارير وبطاقات المشاركة", "تقارير PDF وبطاقات أنيقة بهوية قِوام", Icons.Rounded.Description, Routes.REPORTS, extra.water)
            )
        ),
        MoreSection(
            title = "التطبيق",
            subtitle = "الإعدادات والخصوصية والمصادر",
            tools = listOf(
                MoreTool("الإعدادات", "المظهر والملف والتذكيرات والصلاحيات والنسخ الاحتياطي", Icons.Rounded.Settings, Routes.SETTINGS, extra.water),
                MoreTool("عن قِوام", "المزايا والخصوصية والمصادر والتراخيص", Icons.Rounded.Info, Routes.ABOUT, extra.protein)
            )
        )
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(title = "المزيد", subtitle = "كل أدوات قِوام مرتّبة في مكان واحد")
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp, end = 20.dp, top = 4.dp,
                bottom = 92.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // بطاقة الملف الشخصي
            item {
                QiwamCard(
                    Modifier.fillMaxWidth(), onClick = { onNavigate(Routes.SETTINGS) }, border = false,
                    containerColor = extra.softSurface, contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            QiwamLogo(size = 56.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    p?.name?.ifBlank { "صديق قِوام" } ?: "صديق قِوام",
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (p != null && plan != null) "${p.goal.label} • ${p.age} سنة • ${p.heightCm.toInt()} سم • ${p.workoutPlace.label}" else "أكمل ملفك الشخصي",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                                )
                            }
                            Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                        if (g != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "المستوى ${g.level}: ${g.levelTitle}",
                                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${Fmt.int(g.points)} نقطة • ${g.streak} يوم",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(50))) {
                                Box(Modifier.fillMaxWidth(g.levelProgress.coerceAtLeast(0.04f)).height(8.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)))
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp)).padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
                        ) {
                            MoreStat("${g?.points?.let { Fmt.int(it) } ?: "0"}", "نقطة", extra.gold)
                            Box(Modifier.size(width = 1.dp, height = 30.dp).background(extra.cardBorder))
                            MoreStat("${g?.streak ?: 0} يوم", "سلسلة الالتزام", extra.calorie)
                            Box(Modifier.size(width = 1.dp, height = 30.dp).background(extra.cardBorder))
                            MoreStat(Fmt.int(todayActivity.steps), "خطوة اليوم", extra.water)
                        }
                    }
                }
            }

            // أقسام الأدوات
            sections.forEachIndexed { index, section ->
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(top = if (index == 0) 4.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(section.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                        Column {
                            section.tools.forEachIndexed { toolIndex, tool ->
                                MoreToolRow(tool, onClick = { onNavigate(tool.route) })
                                if (toolIndex < section.tools.lastIndex) {
                                    HorizontalDivider(color = extra.cardBorder, modifier = Modifier.padding(start = 56.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("قِوام — الإصدار ${me.rn0x.qiwam.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("يعمل محلياً دون إنترنت  •  خصوصية كاملة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun MoreStat(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MoreToolRow(tool: MoreTool, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(tool.icon, tool.color, tool.color.copy(alpha = 0.13f), size = 42.dp, iconSize = 22.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(tool.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp, maxLines = 2)
        }
        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
    }
}
