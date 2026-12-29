# قائمة توافق Google Play — تطبيق قِوام

> مرجع للمالك عند رفع التطبيق أو تحديثه على Google Play: ما هو مطبّق في الكود، وما يلزم إعلانه في Play Console.

## 1) التوافق التقني (في الكود)
- `minSdk = 26` (أندرويد 8.0) و`targetSdk = 36` (أندرويد 16) و`compileSdk = 36` — يغطي نطاقاً واسعاً من الأجهزة ويلبي متطلب استهداف أحدث إصدار.
- الصلاحيات الخطرة تُطلب في سياق الاستخدام فقط مع شرح:
  - `ACTIVITY_RECOGNITION`: **إفصاح بارز** داخل التطبيق قبل نافذة الصلاحية، والرفض لا يعطّل التطبيق (مشي يدوي + Health Connect).
  - `POST_NOTIFICATIONS`: يُطلب عند تفعيل الإشعارات مع توضيح الفائدة، والرفض لا يمنع التتبع.
  - `CAMERA` و`RECORD_AUDIO`: عند الاستخدام مع بدائل (المعرض/الوصف النصي).
  - `health.READ_STEPS` (Health Connect): اختيارية مع شاشة سبب خاصة (`ACTION_SHOW_PERMISSIONS_RATIONALE`).
- الخدمة الأمامية `StepCounterService` بنوع `health`:
  - `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_HEALTH` معلنة، و`ServiceCompat.startForeground` يمرّر النوع على أندرويد 10+.
  - إشعار دائم Ongoing/صامت يوضح النشاط ويتحدّث تلقائياً، وزر «إيقاف التتبع» يوقف الخدمة ويمسح التفضيل.
  - توقف آمن عند سحب الصلاحية أو فشل بدء الخدمة من الخلفية (أندرويد 12+).
  - إشعار RemoteViews مخصص مُتحقَّق من فئات مسموحة + رجوع نصي تلقائي.
- لا تتبّع للمستخدم، لا إعلانات، لا تحليلات، لا خوادم؛ البيانات محلية (Room/DataStore/ملفات داخلية). الإنترنت اختياري فقط لتنزيل النماذج الاختيارية.
- `allowBackup=false`، `PendingIntent` غير قابل للتغيير، `FileProvider` آمن للمشاركة، لا صلاحيات موقع/جهات اتصال.
- الفحوص آلية في `testDebugUnitTest` (190 اختباراً) و`verify-model.ps1`.

## 2) ما يجب إعلانه في Play Console (إجراء من المالك)
- **Data safety:** لا بيانات تُجمع أو تُشارك مع خوادم (التطبيق محلي بالكامل).
- **Health apps declaration:** إعلان تطبيق صحة/لياقة (خطوات ونشاط وتغذية)؛ التطبيق إرشادي وليس جهازاً طبياً ولا يقدّم تشخيصاً — يُذكر في الوصف وسياسة الخصوصية.
- **Foreground service types:** اختيار `Health` واستخدامه مع وصف: «تتبع خطوات المستخدم محلياً وعرضها في إشعار دائم».
- **Activity recognition disclosure:** النافذة جاهزة داخل التطبيق — يُذكر نصها في سياسة الخصوصية.
- **سياسة الخصوصية:** صفحة عامة تشرح أن الخطوات تُحسب على الجهاز، وأن الصور والصوت يُعالجان محلياً، ولا تُرسل بيانات صحية لأي خادم.
- **وصف المتجر:** عربي عادي بلا كلمات تسويقية أو ادعاءات طبية أو وعود وزن؛ ذكر أن التطبيق إرشادي وليس بديلاً عن استشارة طبيب/أخصائي تغذية.

## 3) تحديث المرحلة 47 — صفحات السياسة والتراخيص داخل التطبيق
- أُضيفت صفحتا **سياسة الخصوصية** و**التراخيص والمصادر** داخل التطبيق (من `عن قِوام` ← السياسات والمصادر، ومن `الإعدادات` ← عن التطبيق والمصادر).
- النص المرجعي للسياسة جاهز في `docs/PRIVACY_POLICY.md` (يشمل: البيانات المحفوظة محلياً، جدول الصلاحيات وبدائل الرفض، Health Connect وعدم المشاركة، الإنترنت والنماذج الاختيارية، النسخ الاحتياطي والمشاركة، الحذف، الإعلانات والأطفال، إخلاء طبي، التواصل) — انشره على رابط عام في Play Console.
- `docs/LICENSES.md` يجمع تراخيص النماذج (Apache-2.0 / MIT)، ومحرّكات التشغيل (MIT)، ومصادر قاعدة الغذاء (CC0/OGL/CC BY 3.0 AU/إسناد FAO/ODbL)، وبيانات التمارين (Unlicense) والصور (Wikimedia/FoodiesFeed) والخط (OFL 1.1) والمكتبات (Apache-2.0/MIT/EPL).
- **حجم الحزمة:** النماذج الثقيلة (Gemma 3.91GB + Whisper 190MB) تبقى تنزيلاً اختيارياً (لا تُحزم في APK)؛ FoodSeg103 المدمج 27.6MB فقط داخل الحزمة — متوافق مع حدود Play للحزمة الأساسية.

## 4) تحديث المرحلة 48 — مكتبة المنتجات بالباركود
- **حجم الحزمة:** قاعدة `barcode_catalog.db` (518,251 منتجاً) بحجم 192.1 م.ب خام داخل assets (مضغوطة داخل APK) — لا يزال النموذجان الثقيلان (Gemma وWhisper) تنزيلاً اختيارياً خارج الحزمة. حجم APK الحالي 256,083,345 بايت.
- **الخصوصية:** البحث بالباركود وتصفّح المكتبة يتمّان محلياً بالكامل ولا يُرسل أي باركود أو استعلام إلى الإنترنت؛ المكتبة مدمجة من مصدرين مفتوحين: Open Food Facts (ODbL) وUSDA Branded Foods (CC0) — موثّقان في `docs/LICENSES.md` وصفحة «التراخيص والمصادر».
- **سلامة البيانات:** المكتبة معلومات عامة عن المنتجات والعلامات التجارية ملك لأصحابها، والقيم تقريبية حسب الملصق، مع تنبيه إرشادي في صفحة تفاصيل المنتج.

## 5) تحديث المرحلة 50 — تقييم التطبيق من داخل التطبيق
- زر **«تقييم التطبيق»** في نافذة تأكيد الخروج يفتح صفحة التطبيق في متجر Google Play عبر `market://details?id=me.rn0x.qiwam`، ومع غياب المتجر يفتح `https://play.google.com/store/apps/details?id=me.rn0x.qiwam` في المتصفّح.
- لا يُضاف أي SDK تقييم أو تحليلات ولا يُرسل التطبيق أي بيانات؛ العملية مجرد `Intent` نظام إلى المتجر/المتصفّح.
- النافذة لا تظهر بشكل مفاجئ أو متكرر: تظهر فقط عند آخر زر رجوع (جذر التطبيق) قبل الخروج، ويمكن إلغاؤها بزر الرجوع أو اللمس خارجها.
- لا صلاحيات جديدة ولا تغيير في سياسة الخصوصية أو Data safety.

## 6) تحديث المرحلة 51 — توصيل النماذج عبر Play Asset Delivery (بلا نماذج مدمجة في APK)
- **عدم الدمج:** APK/AAB لا يحتوي أي ملف GGUF أو Whisper؛ النماذج الكبيرة تُسلَّم كحِزَم أصول Play Asset Delivery: `whisper_small` (fast-follow، 190MB) و`gemma_mmproj` (on-demand، 557MB) و`gemma_llm_1..3` (on-demand، 1.40GB/1.40GB/549.5MB) — كل حزمة أقل من حد Play 1.5GB، والمجموع الكلي أقل من حد 30GB لحِزَم on-demand/fast-follow.
- **الاستضافة والتحكم:** الحِزَم يستضيفها Google Play وتُنزَّل وفق إعدادات بيانات المستخدم في المتجر؛ يظل خيار «Wi-Fi فقط» في التطبيق يحكم مسار HTTP المباشر، وتُوقف/تُلغى الحِزَم عند إيقاف التجهيز.
- **الأجهزة غير المدعومة:** حِزَم Gemma on-demand فلا تُنزَّل إلا عند اختيار المستخدم بدء تجهيز الذكاء المحلي وعلى الأجهزة المدعومة (6GB+ RAM)؛ من لا يستخدمها لا يتحمّل حجمها.
- **تراخيص المصادر كما هي:** Gemma 4 E2B (Apache-2.0) وWhisper (MIT) مع تحقق SHA-256؛ إضافة مكتبة `com.google.android.play:asset-delivery:2.3.0` تخضع لشروط Google Play Core SDK.
- **الخصوصية:** لا يتغير شيء في Data safety: لا حسابات ولا تتبّع ولا إرسال بيانات؛ الاتصال فقط لتنزيل ملفات النماذج من متجر Play أو Hugging Face/المرايا.

## 7) تحديث المرحلة 53 — أزرار المتجر وREADME والإصدار 1.0.0 (26 ديسمبر 2026)
- **أصول المتجر جاهزة في `store/play/`:** أيقونة 512×512 (PNG 24-bit، مربعة كاملة بلا شفافية، 135 KB)؛ رسم مميز 1024×500 (PNG، 404 KB)؛ 20 لقطة 1080×1920 (9:16، JPEG 24-bit، 269–366 KB لكل لقطة) — كلها داخل حدود Google Play. التفاصيل في `docs/STORE_ASSETS.md`.
- **حد اللقطات:** Play Console يسمح بحد أقصى 8 لقطات لشاشة الهاتف لكل لغة؛ الترتيب المقترح في `store/play/listing-ar.md` (01، 05، 07، 08، 09، 11، 14، 17) وبقية اللقطات (20) جاهزة للتدوير/التحديثات.
- **نصوص الصفحة:** `store/play/listing-ar.md` — الاسم «قِوام — صحتك بذكاء» (18 حرفاً)، وصف قصير 59 حرفاً، وصف كامل 1,843 حرفاً يتضمن التنبيه الإرشادي وذكر الحاجة لإنترنت للتهيئة الأولى، وملاحظات إصدار 315 حرفاً.
- **الإصدار:** APK موقّع 1.0.0 (204.8 MB) على GitHub Releases، وAAB محدَّث 3,840,650,437 بايت لرفع Play (26 ديسمبر 2026 17:27:56) يتضمن المرحلة 52 وحِزَم Play Asset Delivery الخمس ولا يتضمن أي أسرار توقيع.
- **الخصوصية:** لا تغيير في سلوك البيانات؛ يلزم فقط نشر `docs/PRIVACY_POLICY.md` على رابط عام قبل الإرسال للمراجعة.
- **المستودع:** `rn0x/qiwam` خاص (Private) حتى قبول النشر على Google Play ثم يُحوَّل إلى عام؛ `build.json` و`qiwam.keystore` و`barcode_catalog.db` وملفات الحِزَم مستبعدة عبر `.gitignore`.

## 8) تحديث المرحلة 54 — الموقع الثابت وسياسة الخصوصية ثنائية اللغة (27 ديسمبر 2026)
- **روابط سياسة الخصوصية جاهزة للنشر:** `site/privacy.html` (العربية — المطابق لـ`docs/PRIVACY_POLICY.md`) و`site/privacy-en.html` (English — المطابق لـ`docs/PRIVACY_POLICY_EN.md`). بعد نشر الموقع على GitHub Pages أو أي استضافة تصبح الروابط:
  - العربية: `https://qiwam.i8x.net/privacy.html`
  - English: `https://qiwam.i8x.net/privacy-en.html`
  - ضع الرابط في Play Console ← Store presence ← Store listing ← Privacy Policy، وفي حقل Website ضع `https://qiwam.i8x.net/`.
- **تغطية المتطلبات:** الصفحتان تتضمنان: الخلاصة، البيانات المحفوظة محلياً، جدول الصلاحيات الاختيارية وبدائلها، Health Connect، الإنترنت والنماذج المحلية، النسخ الاحتياطي والمشاركة، الحذف والتحكم، الإعلانات والأطفال، الأمن، إخلاء المسؤولية الطبي، التغييرات، والتواصل — بصيغة قابلة للطباعة (`@media print`) وعلى الجوال بلا تمرير أفقي.
- **الموقع التعريفي:** `site/index.html` — كل البيانات والمزايا واللقطات العشرين والتحميل وبصمة SHA-256 والأسئلة الشائعة والتقنيات، بلا أي أدوات تتبّع أو طلبات خارجية، ومتوافق مع هوية قِوام العربية RTL.
- **ملاحظة نشر:** GitHub Pages للمستودعات الخاصة يتطلب خطة مدفوعة؛ يمكن النشر فوراً على Cloudflare Pages/Netlify من المستودع الخاص، أو بعد تحويل المستودع إلى عام. التفاصيل في `site/README.md`.

## 9) النشر العلني وربط النطاق qiwam.i8x.net (27 ديسمبر 2026)
- **المستودع عام (Public):** `rn0x/qiwam` — الإصدار `v1.0.0` والأصل `qiwam-1.0.0.apk` وملف البصمة متاحون للعامة (روابط التحميل في الموقع تعمل)، و`build.json`/`qiwam.keystore`/`barcode_catalog.db`/ملفات الحِزَم تبقى مستبعدة عبر `.gitignore` ولم تُرفع.
- **GitHub Pages:** مُفعَّل بمصدر GitHub Actions؛ سير العمل `.github/workflows/pages.yml` نجح (تشغيل `52021183369`، 26 ديسمبر 2026 22:55 UTC) ونشر `site/` كاملاً.
- **النطاق المخصص:** `https://qiwam.i8x.net/` مربوط (ملف `site/CNAME` + إعداد Pages + DNS على Cloudflare) — الصفحة الرئيسية وسياسة الخصوصية بالعربية والإنجليزية و`sitemap.xml` و`robots.txt` و`og-image.jpg` و404 العربية تعمل على النطاق الرسمي، و`https://rn0x.github.io/qiwam/` يحوّل إلى النطاق الرسمي.
- **شهادة HTTPS:** الموقع يُقدَّم حالياً عبر Cloudflare مع شهادة Edge صالحة (`*.i8x.net` من Google Trust Services). لأن سجل Cloudflare مُفعَّل عليه Proxy (برتقالي)، لم يصدر GitHub Pages شهادة Let's Encrypt للنطاق بعد، لذا `https_enforced` على GitHub = `false` (طلبات `http://` تصل 200 مع تحويل فوري من داخل الصفحة إلى HTTPS). لإكمال التطابق: اجعل سجل `qiwam` في Cloudflare **DNS only** (أو أوقف Proxy) ثم من GitHub ← Settings ← Pages اضغط Save بجوار النطاق ثم **Enforce HTTPS**؛ أو أبقِ Proxy وشغّل **Always Use HTTPS** في Cloudflare.
- **الروابط الجاهزة في Play Console:** Website: `https://qiwam.i8x.net/` · Privacy Policy: `https://qiwam.i8x.net/privacy.html` (والنسخة الإنجليزية `https://qiwam.i8x.net/privacy-en.html`).
- **SEO بعد النشر:** أرسل `https://qiwam.i8x.net/sitemap.xml` في Google Search Console وBing، وافحص البيانات المنظمة ومعاينة OG على النطاق الرسمي. جميع الوسوم المطلقة (canonical/hreflang/OG/JSON-LD/sitemap/robots) محدّثة إلى `https://qiwam.i8x.net`.

## 10) دعم صفحات الذاكرة 16KB وتحديث الإصدار إلى versionCode 2 (27 ديسمبر 2026)
- **المشكلة:** أظهر Play Console عند رفع AAB الخطأ «لا يتوافق تطبيقك مع صفحات الذاكرة بحجم 16 كيلوبايت». الفحص أظهر أن `libqiwam_vlm.so` و`libqiwam_vlm_dotprod.so` (arm64-v8a) و`libqiwam_vlm.so` (x86_64) كانت مبنية بمحاذاة 4KB (`LOAD align = 0x1000`)، بينما مكتبات Whisper وONNX Runtime كانت 16KB مسبقاً (`0x4000`).
- **الإصلاح:** أُضيفت أعلام الرابط `-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384` إلى `tools/vlm_android/CMakeLists.txt` و`tools/whisper_android/CMakeLists.txt`، وأُعيد بناء مكتبات VLM الثلاث وتجريدها وتحديثها في `app/src/main/jniLibs/` (كل مقاطع LOAD الآن `0x4000` مع بقاء رموز JNI الخمسة في كل مكتبة).
- **الإصدار:** رُفع `versionCode` من 1 إلى 2 (مع الإبقاء على `versionName = "1.0.0"`) وأُعيد بناء `app/build/outputs/bundle/release/app-release.aab` (3,840,650,510 بايت، versionCode=2).
- **التحقق:** `.\gradlew.bat testDebugUnitTest bundleRelease` نجح؛ وتوليد APKs من الـAAB عبر bundletool ثم `zipalign -c -P 16 4` نجح لكل الحزم وكل مكتبة أصلية (arm64-v8a وx86_64) — الحزم غير المضغوطة محاذاة 16KB (libqiwam_vlm.so عند 36536320، libqiwam_whisper.so عند 51150848…).
- **سياق المراجعة:** الإصدار الأول (versionCode 1) أُرسل للمراجعة قبل الإصلاح بعد تجاوز تحذير Play Console بزر «المتابعة على أي حال»؛ الإصدار الجديد versionCode 2 جاهز للرفع فوراً إذا رفضت المراجعة أو طلبت دعم 16KB. لا تغيير في السلوك أو الصلاحيات أو Data safety.

## 11) تحديث 1.0.1 — إصلاح انهيار الإصدار ورفع AAB الإنتاج (28 ديسمبر 2026)
- **سبب التحديث:** إصلاح انهيار `java.lang.ClassCastException` في APK الإصدار 1.0.0 بسبب غياب قواعد keep/Library Gson في R8 (التفاصيل في `docs/handoffs/PHASE-56.md` و`docs/benchmarks/phase56_verify.txt`).
- **GitHub Release v1.0.1 (منشور):** `https://github.com/rn0x/qiwam/releases/tag/v1.0.1` — ويُعاد توجيه `releases/latest` إليه. الأصول:
  - `qiwam-1.0.1.apk` — 214,830,803 بايت (204.9 MB) — SHA-256 `07d5b5ef9970e9052c187f0a5fe41c8134ee4a9c4506abd95999e277a1bfff37` (GitHub asset digest مطابق) — موقّع v2 بنفس شهادة الإصدار (`37:AC:79:...:BB:2B`).
  - `qiwam-1.0.1.apk.sha256` — 64 بايت.
- **تحديث الموقع والـREADME:** الإصدار 1.0.1، الحجم 204.9 MB، البصمة الجديدة، وروابط `releases/download/v1.0.1/qiwam-1.0.1.apk.sha256` على `site/index.html` و`site/privacy.html` و`site/privacy-en.html` و`site/sitemap.xml` (lastmod 2026-12-28) و`README.md`. سير عمل GitHub Pages (`Deploy static site to GitHub Pages`) نجح بعد الدفع وظهر الإصدار 1.0.1 على `https://qiwam.i8x.net/`.
- **AAB الإنتاج الجاهز لرفع Google Play:** `app/build/outputs/bundle/release/app-release.aab` (نسخة الرفع: `dist/qiwam-1.0.1.aab` + `dist/qiwam-1.0.1.aab.sha256`):
  - الحجم: **3,840,804,248 بايت** — SHA-256: `787cf6bcbc57019ab419189d4f9ade61aa02da1dd7da23108c8974893367ad2b`.
  - الإصدار: `versionCode 3` / `versionName 1.0.1` — `minSdk 26` / `targetSdk 36`.
  - موقّع بمفتاح الإصدار (`jarsigner -verify`: `jar verified`؛ `CN=Qiwam, OU=Mobile, O=rn0x, L=Riyadh, C=SA`).
  - المحتوى: `base` + 5 وحدات Play Asset Delivery (`whisper_small`، `gemma_mmproj`، `gemma_llm_1`، `gemma_llm_2`، `gemma_llm_3`) + مكتبات 16KB أصلية (`arm64-v8a` و`x86_64`)؛ ولا يتضمن `build.json` أو `qiwam.keystore` أو أي مفاتيح توقيع.
- **ملاحظات الإصدار في Play Console:** `store/play/listing-ar.md` القسم 3.1. لا تغيير في الصلاحيات أو Data safety (نفس صلاحيات 1.0.0).

## 12) تحديث 1.0.2 — صلاحية العمل في الخلفية وتجهيز النماذج في الخلفية (29 ديسمبر 2026)
- **سبب التحديث:** إضافة بطاقة «العمل في الخلفية والبطارية» (استثناء تحسين البطارية عبر `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) في خطوة الصلاحيات، وإتاحة إكمال الإعداد واستخدام التطبيق أثناء تجهيز النماذج المحلية في الخلفية مع مؤشر عائم أعلى الشاشة يعرض التقدّم والمتبقي والسرعة وحالة كل نموذج، واستئناف تلقائي عند إعادة فتح التطبيق. التفاصيل في `docs/handoffs/PHASE-57.md`.
- **الصلاحية وسياسة Google Play:** `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` صلاحية وصول خاص مقيّدة؛ تُطلب اختيارياً في سياق الإعداد بشرح واضح ويمكن للمستخدم تجاهلها، مع مسار بديل إلى قائمة تحسين البطارية/إعدادات التطبيق. قد تطلب Play Console إقراراً/تبريراً لهذه الصلاحية عند مراجعة الإصدار.
- **GitHub Release v1.0.2 (منشور):** https://github.com/rn0x/qiwam/releases/tag/v1.0.2 — الأصول: `qiwam-1.0.2.apk` (214,847,227 بايت — 204.9 MB — SHA-256 `932fba175f55f69f452ce22ad9cef390569bfba920f1ea03b6d261281c848325` — موقّع v2 بشهادة `CN=Qiwam`)، `qiwam-1.0.2.apk.sha256`، و6 لقطات للميزة الجديدة (`01-battery-permission-card.png` … `06-home-background-download.png`) أُضيفت إلى Releases فقط.
- **AAB الإنتاج الجاهز لرفع Google Play:** `dist/qiwam-1.0.2.aab` (3,840,849,838 بايت — SHA-256 `685f049620c5a5336208b60ae2188e09284251a60869550798227cd915464000`، versionCode 4/versionName 1.0.2) + `dist/qiwam-1.0.2.aab.sha256`؛ موقّع بمفتاح الإصدار (`jarsigner -verify`: `jar verified`) ويضم `base` + 5 حزم Play Asset Delivery، وخالٍ من `build.json`/`qiwam.keystore` وأي مفاتيح.
- **ملاحظات الإصدار في Play Console:** `store/play/listing-ar.md` القسم 3.2. لا جمع بيانات جديد ولا تغيير في Data safety؛ الصلاحية الجديدة محلية بالكامل.
- **الدفع والنشر:** `0c4b2c7` (الميزة + رفع الإصدار) و`e6df060` (الوثائق والموقع) مدفوعان إلى `main`، وGitHub Pages نُشر بنجاح من `e6df060`.

