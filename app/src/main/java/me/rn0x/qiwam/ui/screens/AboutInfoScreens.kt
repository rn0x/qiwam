package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.InfoBanner
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.components.BottomNavPadding
import me.rn0x.qiwam.ui.theme.QiwamColors

// =====================================================================
// سياسة الخصوصية
// =====================================================================

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val extra = QiwamColors.extra
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(title = "سياسة الخصوصية", subtitle = "بياناتك تبقى على جهازك — دائماً", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InfoHero(
                    icon = Icons.Rounded.Shield,
                    title = "خصوصيتك أولاً",
                    text = "قِوام تطبيق يعمل على جهازك: لا يجمع بياناتك ولا يرسلها إلى أي خادم، ولا يحتاج حساباً ولا اتصالاً بالإنترنت للاستخدام اليومي."
                )
            }

            item {
                PolicyCard(Icons.Rounded.Lock, "ما البيانات التي يحفظها التطبيق؟", extra.protein) {
                    PolicyBullet("الملف الشخصي: الاسم والجنس والعمر والطول والوزن والهدف ومستوى النشاط وتفضيلات الوجبات.")
                    PolicyBullet("سجلاتك: الوجبات والماء والخطوات والتمارين والقياسات الجسمية وصور التقدّم.")
                    PolicyBullet("محتواك: الخطة الغذائية، محادثات المدرب الذكي، المنتجات المخصصة، والإعدادات.")
                    PolicyText("تُحفظ كلها في قاعدة بيانات التطبيق وملفاته الخاصة داخل جهازك فقط — لا تُرفع إلى أي خدمة سحابية.")
                }
            }

            item {
                PolicyCard(Icons.Rounded.PhotoCamera, "الصلاحيات: ما نطلبه ولماذا", extra.water) {
                    PermissionInfo(Icons.Rounded.PhotoCamera, "الكاميرا", "تصوير الوجبات ومسح الباركود ضوئياً. اختيارية — يمكنك الإدخال يدوياً والبحث في قاعدة الأطعمة.", extra.calorie)
                    PermissionInfo(Icons.Rounded.DirectionsWalk, "النشاط البدني", "قراءة حساس الخطوات لعدّ خطواتك وتحديث الإشعار الدائم. اختيارية — يمكنك تسجيل المشي يدوياً.", extra.water)
                    PermissionInfo(Icons.Rounded.Notifications, "الإشعارات", "تذكيرك بالماء والوجبات والحركة والتمرين والنوم، والإشعار الدائم لنشاط اليوم. اختيارية.", extra.gold)
                    PermissionInfo(Icons.Rounded.Mic, "الميكروفون", "تسجيل وصف الوجبة صوتياً عند تنزيل نموذج الصوت. اختياري — يمكنك كتابة الوصف نصاً.", extra.fat)
                    PermissionInfo(Icons.Rounded.MonitorHeart, "Health Connect", "قراءة خطوات اليوم فقط عند منحك صلاحية قراءة الخطوات، وتُستخدم داخل التطبيق لمزامنة نشاطك.", extra.success)
                    HorizontalDivider(color = extra.cardBorder, modifier = Modifier.padding(vertical = 4.dp))
                    PolicyBullet("لا يطلب قِوام أبداً: الموقع، جهات الاتصال، الرسائل، سجل المكالمات، أو التخزين الخارجي.")
                    PolicyBullet("اختيار الصور يتم عبر منتقي الصور الرسمي في أندرويد دون صلاحيات إضافية.")
                    PolicyBullet("يمكنك سحب أي صلاحية في أي وقت من إعدادات التطبيق أو إعدادات النظام، وتبقى البدائل اليدوية متاحة.")
                }
            }

            item {
                PolicyCard(Icons.Rounded.MonitorHeart, "Health Connect", extra.success) {
                    PolicyText("إذا منحت صلاحية قراءة الخطوات من Health Connect، يقرأ قِوام مجموع خطوات اليوم لعرضه ومزامنته داخل التطبيق فقط.")
                    PolicyBullet("لا تُرسل بيانات Health Connect إلى أي خادم، ولا تُشارك مع أي طرف ثالث، ولا تُستخدم للإعلان.")
                    PolicyBullet("لا تُكتب بيانات صحية من التطبيق إلى Health Connect دون إذنك.")
                    PolicyBullet("يمكنك سحب الصلاحية في أي وقت من إعدادات Health Connect أو إعدادات التطبيق، ويظل تسجيل المشي اليدوي متاحاً.")
                }
            }

            item {
                PolicyCard(Icons.Rounded.CloudDownload, "الإنترنت والنماذج المحلية", extra.fat) {
                    PolicyText("التطبيق يعمل دون إنترنت: قاعدة الغذاء ومكتبة المنتجات بالباركود والتمارين والخطط والمعرفة والنماذج المدمجة كلها داخل التطبيق.")
                    PolicyBullet("مكتبة المنتجات الغذائية بالباركود (518,251 منتجاً — منها 32,974 منتجاً عربياً) مدمجة محلياً — البحث بالباركود وتصفّح الفئات يتمّان على جهازك دون أي طلب شبكة.")
                    PolicyBullet("الاتصال يُستخدم فقط عند اختيارك تجهيز نماذج الذكاء الكبيرة (Gemma 4 E2B و Whisper Small): تُجلب من حِزَم متجر جوجل بلاي إن كان التطبيق مثبتاً من المتجر، أو تُنزَّل من روابط Hugging Face الرسمية ومرآتها البديلة.")
                    PolicyBullet("لا تُرسل أي بيانات شخصية أو صور أو نصوص أثناء التنزيل أو بعده — التحليل كله يتم على جهازك.")
                }
            }

            item {
                PolicyCard(Icons.Rounded.Description, "النسخ الاحتياطي والمشاركة", extra.water) {
                    PolicyText("ملف النسخة الاحتياطية (JSON) ينشئه التطبيق على جهازك متى شئت، وأنت وحدك من يختار مكان حفظه أو مشاركته. لا يرفعه التطبيق إلى أي مكان.")
                    PolicyBullet("التقارير وبطاقات المشاركة تُنشأ محلياً، ولا تُرسل إلا إذا اخترت أنت مشاركتها.")
                    PolicyBullet("بعد استعادة نسخة احتياطية تُستبدل البيانات الحالية بمحتوى الملف الذي اخترته.")
                }
            }

            item {
                PolicyCard(Icons.Rounded.Lock, "حذف البيانات والتحكم بها", extra.protein) {
                    PolicyBullet("يمكنك تعديل بياناتك أو حذف كل شيء من: الإعدادات ← إعادة ضبط البيانات.")
                    PolicyBullet("حذف التطبيق يزيل بياناته من الجهاز (قد تحتاج أيضاً إلى حذف بيانات التطبيق من إعدادات النظام لإزالة النماذج المنزَّلة).")
                    PolicyBullet("الحذف نهائي ولا يمكن التراجع عنه؛ ننصح بتصدير نسخة احتياطية قبل الحذف إن رغبت.")
                }
            }

            item {
                PolicyCard(Icons.Rounded.Shield, "الإعلانات والتحليلات والأطفال", extra.gold) {
                    PolicyBullet("لا إعلانات، ولا أدوات تتبّع، ولا إحصاءات استخدام، ولا بيع بيانات.")
                    PolicyBullet("التطبيق موجّه للاستخدام الشخصي للبالغين، ولا يجمع بيانات الأطفال دون 13 عاماً.")
                    PolicyBullet("أي تحديث لهذه السياسة يظهر في هذه الصفحة مع تحديث التطبيق.")
                }
            }

            item {
                InfoBanner(
                    "قِوام أداة إرشادية للتوعية والمتابعة الشخصية، وليست جهازاً طبياً ولا بديلاً عن استشارة طبيب أو أخصائي تغذية.",
                    icon = Icons.Rounded.Shield
                )
            }

            item {
                PolicyFooterLine("آخر تحديث: 28 ديسمبر 2026  •  الإصدار ${me.rn0x.qiwam.BuildConfig.VERSION_NAME}")
            }
        }
    }
}

// =====================================================================
// التراخيص والمصادر
// =====================================================================

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val extra = QiwamColors.extra
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        QiwamTopBar(title = "التراخيص والمصادر", subtitle = "شفافية كاملة عن النماذج والبيانات والمكتبات", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = BottomNavPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InfoHero(
                    icon = Icons.Rounded.AutoStories,
                    title = "مصادر موثوقة وتراخيص واضحة",
                    text = "نستخدم نماذج وبيانات ومكتبات مفتوحة المصدر بتراخيص معلنة، ونذكر هنا كل مصدر وترخيصه."
                )
            }

            // ===== نماذج الذكاء =====
            item { LicensesSectionTitle("نماذج الذكاء المحلية", "النماذج التي تعمل داخل التطبيق على جهازك") }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LicenseItem(
                            title = "Gemma 4 E2B (QAT Q4_0 + mmproj Q8_0)",
                            subtitle = "Google / ggml-org — حِزَم متجر جوجل بلاي أو Hugging Face ومرآتها • 3.91 GB • يُنزَّل مرة واحدة",
                            license = "Apache-2.0",
                            color = extra.protein
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "FoodSeg103 — DeepLabV3+ ResNet50 (int8)",
                            subtitle = "mawiie/foodseg103-deeplabv3plus-resnet50 • 27.6 MB • مدمج داخل التطبيق",
                            license = "MIT",
                            color = extra.water
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "Whisper Small — ggml-small-q5_1",
                            subtitle = "OpenAI / ggerganov whisper.cpp — حِزَم متجر جوجل بلاي أو Hugging Face ومرآتها • 190 MB • اختياري",
                            license = "MIT",
                            color = extra.fat
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "محركا التشغيل المحليان: llama.cpp و whisper.cpp",
                            subtitle = "التشغيل على المعالج داخل التطبيق دون أي خدمة خارجية",
                            license = "MIT",
                            color = extra.gold
                        )
                    }
                }
            }

            // ===== قاعدة الغذاء =====
            item { LicensesSectionTitle("قاعدة الغذاء الموحّدة", "9,038 عنصراً مدمجاً داخل التطبيق — الإصدار 3") }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        DataSourceRow("USDA FoodData Central — SR Legacy + Foundation", "2,947", "ملك عام أمريكي (CC0)")
                        DataSourceRow("UK CoFID 2021 (McCance & Widdowson's)", "2,630", "Open Government Licence v3")
                        DataSourceRow("Australia AFCD Release 3 (FSANZ)", "1,538", "CC BY 3.0 AU")
                        DataSourceRow("FAO/INFOODS WAFCT 2019", "1,012", "إسناد FAO")
                        DataSourceRow("Kaggle Egyptian Food & Drinks", "754", "CC0")
                        DataSourceRow("SFDA Saudi Food Composition Tables 2026", "93", "إسناد")
                        DataSourceRow("Open Food Facts (منتجات عربية)", "8", "ODbL")
                        DataSourceRow("عناصر قِوام المنسّقة (أساسية وشائعة)", "56", "داخلية")
                        Text(
                            "تُدمج الأسماء العربية والمرادفات وحقول الخطة محلياً وقت البناء؛ لا تُرسل قاعدة الغذاء إلى أي جهة.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                        )
                    }
                }
            }

            // ===== مكتبة المنتجات الغذائية بالباركود =====
            item { LicensesSectionTitle("مكتبة المنتجات الغذائية بالباركود", "518,251 منتجاً مدمجاً داخل التطبيق (منها 32,974 منتجاً عربياً) — تعمل دون إنترنت") }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LicenseItem(
                            title = "Open Food Facts — قاعدة المنتجات الغذائية العالمية",
                            subtitle = "world.openfoodfacts.org • 142,529 منتجاً (السعودية والخليج والدول العربية + الأسماء العربية + المنتجات العالمية الشائعة) • ملفات المنتجات والتغذية والمكوّنات",
                            license = "ODbL / DbCL",
                            color = extra.protein
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "USDA FoodData Central — Branded Foods",
                            subtitle = "fdc.nal.usda.gov • إصدار أكتوبر 2026 • 375,722 منتجاً أمريكياً وعالمياً بالباركود والقيم الغذائية والمكوّنات",
                            license = "ملك عام أمريكي (CC0)",
                            color = extra.water
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "تصنيف وتطبيع عربي محلي",
                            subtitle = "26 فئة حسب نوع المنتج (لا حسب البلد) • تطبيع الهمزات والتشكيل والبحث العربي • دمج وإزالة تكرار حسب الباركود",
                            license = "داخل المشروع",
                            color = extra.gold
                        )
                        Text(
                            "تُخزَّن المكتبة كقاعدة قراءة فقط داخل التطبيق (184.2 ميجابايت)، ولا يُرسل أي باركود أو بحث إلى الإنترنت. العلامات التجارية ملك لأصحابها والقيم تقريبية حسب ملصق المنتج.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                        )
                    }
                }
            }

            // ===== التمارين والصور =====
            item { LicensesSectionTitle("بيانات التمارين والصور", "محتوى مرخّص يُستخدم داخل التطبيق") }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LicenseItem(
                            title = "free-exercise-db — 177 تمريناً",
                            subtitle = "yuhonas/free-exercise-db • ترجمة وتصنيف عربي وإطارات توضيحية",
                            license = "Unlicense",
                            color = extra.protein
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "صور العضلات والمعدات (Wikimedia Commons)",
                            subtitle = "16 عضلة و21 معدة — إسناد تفصيلي مرفق مع أصول التطبيق",
                            license = "CC BY-SA / CC0 / PD",
                            color = extra.water
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "صور الوجبات — 27 صورة",
                            subtitle = "Wikimedia Commons + FoodiesFeed — إسناد تفصيلي مرفق مع أصول التطبيق",
                            license = "CC0 / CC BY / CC BY-SA",
                            color = extra.calorie
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "جداول الوجبات (45 جدولاً) ووصفاتها",
                            subtitle = "مولّدة محلياً من قاعدة الغذاء الموحّدة داخل المشروع",
                            license = "داخلية",
                            color = extra.gold
                        )
                    }
                }
            }

            // ===== الخطوط والأيقونات =====
            item { LicensesSectionTitle("الخطوط والأيقونات", "هوية قِوام البصرية") }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        LicenseItem(
                            title = "خط Tajawal (Regular / Medium / Bold / ExtraBold)",
                            subtitle = "Google Fonts — مضمّن داخل التطبيق",
                            license = "SIL OFL 1.1",
                            color = extra.protein
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        LicenseItem(
                            title = "أيقونات Material Symbols",
                            subtitle = "Google — مضمّنة داخل التطبيق",
                            license = "Apache-2.0",
                            color = extra.fat
                        )
                    }
                }
            }

            // ===== المكتبات =====
            item { LicensesSectionTitle("المكتبات البرمجية مفتوحة المصدر", "الأدوات التي بُني بها التطبيق") }
            item {
                QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        LibraryRow("Kotlin و Coroutines", "JetBrains", "Apache-2.0")
                        LibraryRow("Jetpack Compose و Material 3", "Android / Google", "Apache-2.0")
                        LibraryRow("Room و DataStore و WorkManager", "AndroidX", "Apache-2.0")
                        LibraryRow("CameraX و Navigation و Lifecycle", "AndroidX", "Apache-2.0")
                        LibraryRow("Health Connect Client", "AndroidX", "Apache-2.0")
                        LibraryRow("ONNX Runtime Android", "Microsoft", "MIT")
                        LibraryRow("Coil (تحميل الصور)", "Coil", "Apache-2.0")
                        LibraryRow("ZXing Core (الباركود)", "ZXing", "Apache-2.0")
                        LibraryRow("Gson و Guava ListenableFuture و SnakeYAML", "Google / SnakeYAML", "Apache-2.0")
                        LibraryRow("JUnit (اختبارات التطوير فقط)", "JUnit", "EPL 1.0")
                    }
                }
            }

            // ===== إخلاء مسؤولية =====
            item {
                InfoBanner(
                    "جميع العلامات التجارية والأسماء المذكورة ملك لأصحابها. لا يتبع قِوام أي جهة من مزوّدي البيانات أو النماذج، ولا يضمنهم بأي شكل. قِوام أداة إرشادية وليس بديلاً عن استشارة طبية.",
                    icon = Icons.Rounded.Shield
                )
            }
            item { PolicyFooterLine("آخر تحديث: 28 ديسمبر 2026  •  الإصدار ${me.rn0x.qiwam.BuildConfig.VERSION_NAME}") }
        }
    }
}

// =====================================================================
// عناصر مشتركة
// =====================================================================

@Composable
private fun InfoHero(icon: ImageVector, title: String, text: String) {
    val extra = QiwamColors.extra
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = extra.lime, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(text, color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp)
            }
        }
    }
}

@Composable
private fun PolicyCard(icon: ImageVector, title: String, color: Color, content: @Composable () -> Unit) {
    QiwamCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(icon, color, color.copy(alpha = 0.13f), size = 38.dp, iconSize = 20.dp)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            content()
        }
    }
}

@Composable
private fun PolicyText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
}

@Composable
private fun PolicyBullet(text: String) {
    val extra = QiwamColors.extra
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Icon(Icons.Rounded.CheckCircle, null, tint = extra.success, modifier = Modifier.size(15.dp).padding(top = 2.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PermissionInfo(icon: ImageVector, title: String, text: String, color: Color) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBadge(icon, color, color.copy(alpha = 0.13f), size = 34.dp, iconSize = 18.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun PolicyFooterLine(text: String) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LicensesSectionTitle(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LicenseItem(title: String, subtitle: String, license: String, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.12f)) {
                Text(
                    license,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold
                )
            }
        }
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
    }
}

@Composable
private fun DataSourceRow(name: String, count: String, license: String) {
    val extra = QiwamColors.extra
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.Restaurant, null, tint = extra.protein, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, lineHeight = 17.sp)
            Text("$license • $count عنصراً", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LibraryRow(name: String, owner: String, license: String) {
    val extra = QiwamColors.extra
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(owner, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(license, style = MaterialTheme.typography.labelSmall, color = extra.water, fontWeight = FontWeight.Bold)
    }
}
