package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.core.util.ArabicDates
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.core.util.ShareUtils
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.PrimaryButton
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamLogo
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.components.SecondaryButton
import me.rn0x.qiwam.ui.theme.QiwamColors
import me.rn0x.qiwam.ui.theme.Tajawal
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(vm: QiwamViewModel, onBack: () -> Unit) {
    val reportFile by vm.reportFile.collectAsStateWithLifecycle()
    val generating by vm.reportGenerating.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val gamification by vm.gamification.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    val context = LocalContext.current
    val files = remember(reportFile) {
        File(context.filesDir, "reports").listFiles()?.filter { it.isFile && it.extension == "pdf" }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(title = "التقارير الاحترافية", subtitle = "PDF من 4 صفحات بهوية قِوام", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // غلاف تعريفي
            item {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            QiwamLogo(size = 58.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("تقرير التقدم الصحي", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, fontFamily = Tajawal)
                                Text("${profile?.name?.ifBlank { "صديق قِوام" } ?: "صديق قِوام"}  •  ${ArabicDates.full(java.time.LocalDate.now())}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text("تقرير منسّق بالكامل بالعربية واتجاه RTL، يتضمن رسوماً بيانية وهوية قِوام، ويُنشأ محلياً على جهازك.", color = Color.White.copy(alpha = 0.88f), style = MaterialTheme.typography.bodySmall)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReportFeature("الصفحة 1", "الملخص التنفيذي: الوزن، السعرات، الالتزام، منحنى الوزن وتوقعه")
                            ReportFeature("الصفحة 2", "التغذية: سعرات آخر 7 أيام، الماكروز، وجبات اليوم والخطة المقترحة")
                            ReportFeature("الصفحة 3", "النشاط: الخطوات، التمارين، القياسات، وقراءة النتائج")
                            ReportFeature("الصفحة 4", "الإنجازات، تحديات الأسبوع، توصيات مخصصة وبيانات التواصل")
                        }
                    }
                }
            }
            item {
                PrimaryButton(
                    if (generating) "جارٍ تجهيز التقرير…" else "توليد تقرير PDF الآن",
                    { vm.generateReport() }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Description, loading = generating
                )
            }
            if (reportFile != null) {
                item {
                    QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                IconBadge(Icons.Rounded.CheckCircle, extra.success, extra.success.copy(alpha = 0.14f), size = 42.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("التقرير جاهز", style = MaterialTheme.typography.titleMedium)
                                    Text("${reportFile!!.name} • ${Fmt.int(reportFile!!.length() / 1024)} كيلوبايت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PrimaryButton("فتح التقرير", { if (!ShareUtils.openFile(context, reportFile!!, "application/pdf")) vm.showMessage("لا يوجد تطبيق لعرض PDF على هذا الجهاز — يمكنك مشاركة الملف") }, Modifier.weight(1f), icon = Icons.Rounded.OpenInNew)
                                SecondaryButton("مشاركة", { ShareUtils.shareFile(context, reportFile!!, "application/pdf", "شارك تقرير قِوام") }, Modifier.weight(0.7f), icon = Icons.Rounded.Share)
                            }
                        }
                    }
                }
            }
            // تقارير سابقة
            if (files.isNotEmpty()) {
                item {
                    Text("التقارير المحفوظة (${files.size})", style = MaterialTheme.typography.titleMedium)
                }
                item {
                    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            files.forEachIndexed { idx, file ->
                                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(extra.cardBorder))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconBadge(Icons.Rounded.Description, extra.calorie, extra.calorie.copy(alpha = 0.13f), size = 36.dp, iconSize = 19.dp)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(file.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${Fmt.int(file.length() / 1024)} كيلوبايت • ${SimpleDateFormat("d MMM yyyy HH:mm", Locale.US).format(Date(file.lastModified()))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { ShareUtils.openFile(context, file, "application/pdf") }, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.OpenInNew, "فتح", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                                    IconButton(onClick = { ShareUtils.shareFile(context, file, "application/pdf", "شارك تقرير قِوام") }, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.Share, "مشاركة", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                                }
                            }
                        }
                    }
                }
            }
            // بطاقات المشاركة
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("بطاقات المشاركة", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "بطاقات أنيقة بمقاس 4:5 تحمل شعار قِوام وملخّص تقدمك — خطواتك، وزنك، أو أحد إنجازاتك — جاهزة للحفظ والمشاركة مع من تحب.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShareQuick("الخطوات", Icons.Rounded.DirectionsWalk, extra.water, Modifier.weight(1f)) { vm.shareStepsCard() }
                            ShareQuick("الوزن", Icons.Rounded.MonitorWeight, extra.protein, Modifier.weight(1f)) { vm.shareWeightCard() }
                            ShareQuick("الإنجاز", Icons.Rounded.EmojiEvents, extra.gold, Modifier.weight(1f)) {
                                val ach = gamification?.achievements?.lastOrNull { it.unlocked }
                                if (ach != null) vm.shareAchievementCard(ach) else vm.showMessage("أكمل أول إنجاز لتتمكن من مشاركته")
                            }
                        }
                        Text("مشاركة الوجبات متاحة من زر المشاركة في يوميات التغذية أو من نتيجة تحليل الصورة.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                InfoBanner("تُحفظ التقارير داخل مساحة التطبيق الخاصة وتُشارك عبر FileProvider الآمن. آخر 5 تقارير تُحفظ تلقائياً. التقرير إرشادي وليس تشخيصاً طبياً.", icon = Icons.Rounded.CheckCircle)
            }
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("قِوام — الإصدار ${me.rn0x.qiwam.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("تُولَّد التقارير والبطاقات محلياً دون إنترنت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun ReportFeature(page: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.16f)) {
            Text(page, color = Color(0xFFC7F36B), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
        }
        Text(text, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ShareQuick(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    QiwamCard(modifier, onClick = onClick, contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("إنشاء بطاقة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
