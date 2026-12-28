package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.core.util.ShareUtils
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamLogo
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.theme.QiwamColors
import me.rn0x.qiwam.ui.theme.Tajawal

private data class AboutFeature(
    val icon: ImageVector,
    val title: String,
    val text: String,
    val color: Color
)

/**
 * صفحة «عن قِوام» (المرحلة 47) — هوية، أرقام حقيقية، مزايا مصوّرة، مبادئ،
 * روابط الخصوصية والتراخيص والمصادر، وتواصل صغير جداً للدعم والاقتراحات.
 */
@Composable
fun AboutScreen(
    vm: QiwamViewModel,
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit = {},
    onOpenLicenses: () -> Unit = {}
) {
    val extra = QiwamColors.extra
    val context = LocalContext.current
    val catalogMeta by vm.catalogMeta.collectAsStateWithLifecycle()

    val features = listOf(
        AboutFeature(Icons.Rounded.CameraAlt, "تحليل الوجبات بالصور", "صوّر وجبتك؛ يحدد الذكاء المحلي المكوّنات والكميات، ثم تُحسب السعرات من قاعدة الغذاء.", extra.calorie),
        AboutFeature(Icons.Rounded.QrCodeScanner, "ماسح باركود ومكتبة ضخمة", "امسح باركود أي منتج غذائي؛ مكتبة مدمجة تضم مئات الآلاف من المنتجات من السعودية والخليج والعالم، مقسّمة حسب نوع المنتج.", extra.water),
        AboutFeature(Icons.Rounded.Restaurant, "تغذية ذكية ومخصصة", "خطة 7 أيام حسب هدفك وسعراتك وتفضيلاتك، مع 45 جدول وجبات جاهزاً.", extra.protein),
        AboutFeature(Icons.Rounded.FitnessCenter, "تمارين منزلية وجيم", "177 تمريناً بتعليمات عربية و8 خطط تدريب، مع تسجيل الأوزان ومتابعة التقدّم.", extra.water),
        AboutFeature(Icons.Rounded.Psychology, "مدرب ذكي محلي", "اسأل عن التغذية والتمارين والعافية — أجوبة من معرفة محلية على جهازك.", extra.fat),
        AboutFeature(Icons.Rounded.Insights, "متابعة شاملة", "الوزن والمحيطات والصور والماء والخطوات — رسوم تفاعلية وتقارير واضحة.", extra.gold),
        AboutFeature(Icons.Rounded.NotificationsActive, "تذكيرات ذكية", "تذكيرات الماء والوجبات والحركة والنوم، مع إشعار دائم لنشاط اليوم دون إنترنت.", extra.calorie),
        AboutFeature(Icons.Rounded.Description, "تقارير وبطاقات مشاركة", "تقارير PDF من 4 صفحات وبطاقات مشاركة أنيقة بشعار قِوام.", extra.success),
        AboutFeature(Icons.Rounded.Lock, "خصوصية كاملة", "لا حسابات ولا تتبّع ولا إعلانات — بياناتك تبقى على جهازك وحدك.", extra.fat),
        AboutFeature(Icons.Rounded.AutoAwesome, "يعمل دون إنترنت", "قاعدة الغذاء ومكتبة المنتجات والتمارين والخطط والنماذج المدمجة داخل التطبيق — في أي مكان.", extra.protein)
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(title = "عن قِوام", subtitle = "هويتنا، مبادئنا، وكل ما يقدّمه التطبيق", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ===== البطاقة التعريفية =====
            item {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)))
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        QiwamLogo(size = 88.dp)
                        Text("قِوام", color = Color.White, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 46.sp)
                        Text("QIWAM", color = extra.lime, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text("جسمك… في أفضل قِوام", color = Color.White.copy(alpha = 0.95f), style = MaterialTheme.typography.titleMedium, fontFamily = Tajawal)
                        Text(
                            "رفيقك الذكي للّياقة والتغذية؛ يحلّل وجباتك، يخطط لأكلك وتمرينك، ويتابع جسمك — محلياً وعلى جهازك.",
                            color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, lineHeight = 19.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            HeroChip("الإصدار ${me.rn0x.qiwam.BuildConfig.VERSION_NAME}")
                            HeroChip("يعمل دون إنترنت")
                            HeroChip("عربي بالكامل")
                        }
                    }
                }
            }

            // ===== أرقام حقيقية من التطبيق =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AboutStat("9,038", "عنصراً غذائياً", Icons.Rounded.Restaurant, extra.protein, Modifier.weight(1f).fillMaxHeight())
                        AboutStat(if (catalogMeta.total > 0) Fmt.int(catalogMeta.total) else "—", "منتجاً بالباركود", Icons.Rounded.QrCodeScanner, extra.water, Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AboutStat("177", "تمريناً", Icons.Rounded.FitnessCenter, extra.water, Modifier.weight(1f).fillMaxHeight())
                        AboutStat("8", "خطط تدريب", Icons.Rounded.Insights, extra.fat, Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AboutStat("3", "نماذج ذكاء محلية", Icons.Rounded.Psychology, extra.gold, Modifier.weight(1f).fillMaxHeight())
                        AboutStat("26", "فئة غذائية", Icons.Rounded.Category, extra.calorie, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }

            // ===== ماذا يقدّم قِوام؟ =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("ماذا يقدّم قِوام؟", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text("كل ما تحتاجه لمتابعة لياقتك وتغذيتك في تطبيق واحد — محلي وبلا حسابات.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    features.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { f ->
                                AboutFeatureCard(f, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                }
            }

            // ===== المبادئ =====
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp), containerColor = extra.softSurface, border = false) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("مبادئنا", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        AboutPrinciple(Icons.Rounded.Lock, "الخصوصية أولاً", "لا حساب ولا تتبّع ولا إعلانات — كل شيء يبقى على جهازك.", extra.success)
                        AboutPrinciple(Icons.Rounded.Shield, "بلا ادعاءات طبية", "أداة إرشادية للتوعية والمتابعة الشخصية، وليست بديلاً عن طبيب أو أخصائي تغذية.", extra.water)
                        AboutPrinciple(Icons.Rounded.AutoAwesome, "عربية أصيلة", "واجهة عربية كاملة باتجاه RTL وأرقام واضحة، بخط Tajawal وهوية زمردية.", extra.gold)
                    }
                }
            }

            item {
                InfoBanner(
                    "قِوام أداة إرشادية للتوعية والمتابعة الشخصية، وليست جهازاً طبياً ولا بديلاً عن استشارة طبيب أو أخصائي تغذية، خاصة مع الأمراض المزمنة أو الحمل أو الأدوية.",
                    icon = Icons.Rounded.Shield
                )
            }

            // ===== السياسات والمصادر =====
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("السياسات والمصادر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text("شفافية كاملة حول بياناتك والنماذج والبيانات المستخدمة.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    Column {
                        AboutLinkRow(
                            icon = Icons.Rounded.Shield, color = extra.water,
                            title = "سياسة الخصوصية",
                            subtitle = "كيف نتعامل مع بياناتك وصلاحياتك — باختصار: تبقى على جهازك",
                            onClick = onOpenPrivacy
                        )
                        androidx.compose.material3.HorizontalDivider(color = extra.cardBorder, modifier = Modifier.padding(start = 54.dp))
                        AboutLinkRow(
                            icon = Icons.Rounded.AutoStories, color = extra.gold,
                            title = "التراخيص والمصادر",
                            subtitle = "النماذج والمكتبات وقواعد البيانات وتراخيصها",
                            onClick = onOpenLicenses
                        )
                    }
                }
            }

            // ===== الدعم والاقتراحات (صغير ومختصر) =====
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), containerColor = extra.softSurface, border = false) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("الدعم والاقتراحات", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        Text(
                            "للإبلاغ عن مشكلة أو اقتراح تحسين: ريان المالكي (rn0x)",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SmallContactButton(Icons.Rounded.Call, "واتساب", Color(0xFF25D366)) {
                                if (!ShareUtils.openUrl(context, "https://wa.me/966553556010")) {
                                    vm.showMessage("تعذّر فتح واتساب — تأكد من وجود تطبيق مناسب")
                                }
                            }
                            SmallContactButton(Icons.Rounded.Email, "البريد", extra.water) {
                                if (!ShareUtils.openUrl(context, "mailto:rn0x.me@gmail.com")) {
                                    vm.showMessage("تعذّر فتح تطبيق البريد — تأكد من وجود تطبيق مناسب")
                                }
                            }
                        }
                        Spacer(Modifier.height(1.dp))
                        Text("© 2026 قِوام — جميع الحقوق محفوظة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.14f)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AboutStat(value: String, label: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    val extra = QiwamColors.extra
    QiwamCard(modifier, contentPadding = PaddingValues(12.dp), containerColor = extra.softSurface, border = false) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(icon, color, color.copy(alpha = 0.14f), size = 38.dp, iconSize = 20.dp)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun AboutFeatureCard(feature: AboutFeature, modifier: Modifier = Modifier) {
    QiwamCard(modifier, contentPadding = PaddingValues(13.dp), shape = RoundedCornerShape(22.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            IconBadge(feature.icon, feature.color, feature.color.copy(alpha = 0.13f), size = 38.dp, iconSize = 20.dp)
            Text(feature.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(feature.text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun AboutPrinciple(icon: ImageVector, title: String, text: String, color: Color) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBadge(icon, color, color.copy(alpha = 0.14f), size = 34.dp, iconSize = 18.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun AboutLinkRow(icon: ImageVector, color: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon, color, color.copy(alpha = 0.13f), size = 40.dp, iconSize = 21.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
        }
        Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SmallContactButton(icon: ImageVector, text: String, color: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, QiwamColors.extra.cardBorder),
        onClick = onClick
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
