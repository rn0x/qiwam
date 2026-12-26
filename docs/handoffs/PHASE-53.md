# المرحلة 53 — إصدار GitHub 1.0.0 وأصول متجر Google Play والـREADME الاحترافي (26 ديسمبر 2026)

> **طلب المالك:** تجهيز لقطات شاشة لكل المميزات (15 لقطة أو أكثر) بتصميم جميل ووسوم للمميزات لـGoogle Play، وإنشاء رسم مميز (1024×500) وأيقونة متجر (512×512)، ثم إعادة كتابة `README.md` بأفضل الممارسات بلا حشو ولا إيموجي مع أيقونات على ثيم التطبيق وشعاره وأزرار تحميل من GitHub وGoogle Play، وتوثيق المشروع كاملاً باللقطات والصور والأيقونات، ثم إنشاء Release للإصدار 1.0.0 ورفع APK الموقّع ونشره على GitHub بحساب `RN0X` — مع إبقاء المستودع **خاصاً (Private)** حتى رفع الإصدار على Google Play وقبوله، ثم تحويله إلى عام.

## 1) الخلاصة

- **20 لقطة تسويقية** جاهزة لـGoogle Play بأسلوب هوية قِوام (1080×1920، 9:16، JPEG، 269–366 KB لكل لقطة) في `store/play/screenshots/`.
- **أيقونة متجر** 512×512 (PNG، 135 KB) و**رسم مميز** 1024×500 (PNG، 404 KB) في `store/play/`.
- **APK إصدار موقّع** 1.0.0 بحجم 204.8 MB جاهز على GitHub Releases، و**AAB محدَّث** بكود المرحلة 52 جاهز لرفعه على Play Console.
- **README.md جديد** بهوية بصرية كاملة (بانر، شارات، زرا تحميل GitHub وGoogle Play، أيقونات مزايا SVG، معرض لقطات، فهرس توثيق) بلا إيموجي.
- **مستودع GitHub خاص** `rn0x/qiwam` مع وسم `v1.0.0` وإصدار «قِوام 1.0.0 — الإصدار الأول» يحمل `qiwam-1.0.0.apk`؛ يُحوَّل إلى عام بعد قبول Google Play.

## 2) أصول المتجر (`store/play/`)

| الأصل | الملف | المقاس | الحجم | حد Google Play |
|---|---|---|---|---|
| أيقونة المتجر | `icon-512.png` | 512×512 PNG (RGB) | 138,285 بايت | ≤ 1 MB |
| الرسم المميز | `feature-graphic-1024x500.png` | 1024×500 PNG | 413,751 بايت | ≤ 15 MB |
| اللقطات (20) | `screenshots/01..20-*.jpg` | 1080×1920 (9:16) JPEG | 269–366 KB لكل لقطة (5.91 MB إجمالاً) | ≤ 8 MB لكل لقطة |

- **اللقطات (بالترتيب):** 01 onboarding-welcome، 02 profile-bmi، 03 goal-lifestyle، 04 personal-plan، 05 home-dashboard، 06 add-meal، 07 ai-meal-analysis، 08 ai-coach، 09 local-models، 10 barcode-scanner، 11 product-library، 12 meals-distribution، 13 weekly-plan، 14 training-hub، 15 training-session، 16 exercise-guide، 17 progress، 18 share-card، 19 reminders، 20 privacy.
- **أفضل 8 لـPlay Console (الحد الأقصى 8 لشاشة الهاتف):** 01، 05، 07، 08، 09، 11، 14، 17 (التفاصيل في `store/play/listing-ar.md`).
- **نصوص الصفحة:** `store/play/listing-ar.md` — الاسم «قِوام — صحتك بذكاء» (18 حرفاً)، الوصف القصير 59 حرفاً، الوصف الكامل 1,843 حرفاً، ملاحظات الإصدار 315 حرفاً.
- **المولّد:** `tools/store/generate_store_assets.py` — يبني كل الأصول عبر Chrome Headless وخط Tajawal، ويتحقق آلياً من الأبعاد والصيغ والأحجام (`STORE ASSETS OK — screenshots: 20 | icon: 138285 B | feature: 413751 B`).
- **قرارات تصميمية:** استُبعدت اللقطات القديمة التي تُظهر خصائص أُزيلت لاحقاً (مثل خطة phase25 التي تعرض «مقاس/حساسية/ميزانية» أو تفاصيل المنتج بعدّاد 506,757 القديم)، واستُخدمت لقطات حالية تُطابق الإصدار 1.0.0. اللقطة 08 استُبدلت بصياغة عربية سليمة الاتجاه (بلا «و» ملتصقة بأسماء لاتينية تكسر BiDi).
- **أصول README (`docs/assets/`):** `banner.png` (1280×420)، `badges/github-release.png` و`badges/google-play.png` (1200×328 بجودة 2x)، 6 شارات `badges/fact-*.png` (612×140)، و12 أيقونة `icons/feature-*.svg` (64×64).
- **تحسين الشارات (ملاحظة المالك):** أُعيد تصميم شارات المزايا بخلفية زمردية **مصمتة** ونص **أبيض** بخط Tajawal وأيقونة ليمونية داخل مربع، وزرّا GitHub وGoogle Play بخلفية زمردية غنية ونص أبيض وأيقونة تحميل — فأصبحت واضحة على الوضعين الفاتح والداكن (بدل الخلفية الشفافة والنص الغامق سابقاً).

## 3) README.md

- بنية عملية بلا حشو: بانر + شارات + زرا تحميل → تعريف موجز → جدول المزايا بأيقونات الهوية → معرض لقطات → جدول التحميل والتثبيت (الحجم والبصمات) → البناء من المصدر والتوقيع → البنية والتقنيات → فهرس التوثيق → الخصوصية → المطوّر والحقوق.
- لا يحتوي أي إيموجي؛ كل الرموز أيقونات SVG/PNG من هوية التطبيق.
- يحتفظ بالروابط التي يتحقق منها `tools/verify-model.ps1`: `docs/SIGNING_AND_PLAY_UPLOAD.md` وذكر «المرحلة 52».
- روابط التحميل: GitHub Releases (`https://github.com/rn0x/qiwam/releases/latest`) وGoogle Play (`https://play.google.com/store/apps/details?id=me.rn0x.qiwam` — تعمل بعد النشر).

## 4) الإصدار والتوقيع

| البند | القيمة |
|---|---|
| الإصدار | `1.0.0` — `versionCode 1` |
| APK الموقّع | `app/build/outputs/apk/release/app-release.apk` ونسخته `dist/qiwam-1.0.0.apk` |
| حجم APK | 214,748,879 بايت (204.8 MB) — 26 ديسمبر 2026 17:12:23 |
| SHA-256 للـAPK | `432503430e51085056ce6cbb25f9303a745947de1a38c751b5a14043973b022a` |
| التوقيع | APK Signature Scheme v2 (يكفي لـminSdk 26) · `apksigner verify` = Verifies · `zipalign -c 4` = Successful |
| شهادة التوقيع | `CN=Qiwam, OU=Mobile, O=rn0x, L=Riyadh, C=SA` · RSA 4096 |
| SHA-256 للشهادة | `37:AC:79:84:36:E3:9D:C9:6C:73:89:D5:A6:E5:4A:C0:4F:B5:D9:5C:3F:54:8E:1F:B8:13:AF:1A:23:BE:BB:2B` |
| AAB المحدَّث | `app/build/outputs/bundle/release/app-release.aab` — 3,840,650,437 بايت — 26 ديسمبر 2026 17:27:56 |
| محتوى AAB | `base` + `whisper_small` + `gemma_mmproj` + `gemma_llm_1..3`، بلا `build.json` أو `qiwam.keystore` |
| SHA-256 للـAAB | `82b81966c409133902394791ed5749bc27b8c2b93f8d746624e548e90d3494c2` |

- **لماذا APK بحجم 204.8 MB؟** يشمل قاعدة المنتجات `barcode_catalog.db` (192.1 MB خام، 518,251 منتجاً) ونموذج FoodSeg103 المدمج (27.6 MB) والمكتبات الأصلية؛ أما Gemma 4 E2B (3.91 GB) وWhisper (190 MB) فلا تُحزم في APK/APK الأساسي وتُنزَّل عند التهيئة عبر Play Asset Delivery أو الروابط/المرايا.
- **لم يُغيَّر أي كود تطبيق في هذه المرحلة؛** `versionCode` بقي 1 لأن الإصدار الأول لم يُرفع بعد إلى Play.

## 5) GitHub

- **المستودع:** `rn0x/qiwam` — **خاص (Private)** حتى إشعار آخر؛ الوصف: «قِوام (QIWAM) — تطبيق أندرويد عربي للتغذية والتدريب والمدرب الذكي المحلي، يعمل دون إنترنت (Kotlin + Jetpack Compose)».
- **سلسلة الالتزامات على `main`:** `419cb28` (المصدر والوثائق والأدوات، 15.3 MB) ← `826f40e` (أصول المتجر والمصادر والشارات، 17.1 MB) ← `e42ca24` (بيانات الغذاء والتمرين، 17.6 MB) ← `f7d1e1c` (نموذج FoodSeg103، 26.3 MB) ← `a0c1060` (مكتبات arm64-v8a، 17.3 MB) ← `822279a` (مكتبات x86_64 والبقية، 9.8 MB) — رفع تدريجي على دفعات لتجاوز مهلة GitHub (HTTP 408) التي حدثت عند محاولة رفع 152 MB دفعة واحدة.
- **الوسم والإصدار:** `v1.0.0` ← «قِوام 1.0.0 — الإصدار الأول» مع الأصل `qiwam-1.0.0.apk` (214,748,879 بايت) وملف البصمة `qiwam-1.0.0.apk.sha256`.
- **رابط الإصدار:** https://github.com/rn0x/qiwam/releases/tag/v1.0.0
- **الملفات المرفوعة:** 933 ملفاً (~103 MB) موزّعة على عدة التزامات (رفع تدريجي يتجنّب مهلة GitHub مع الملفات الكبيرة) تشمل الكود والاختبارات والوثائق وأصول المتجر ومصادر لقطاتها (20 صورة خام في `store/play/sources/`) و`barcode_catalog_meta.json` — **دون** أي أسرار أو ملفات ضخمة.
- **`.gitignore`:** يستبعد `build.json`، `qiwam.keystore`، `*.keystore/*.jks/*.p12/*.pepk`، `local.properties`، `app/src/main/assets/data/barcode_catalog.db` (192 MB)، `assetpacks/*/src/main/assets/*` (مع إبقاء `.keep`)، `tools/ai_models/work/`، `tools/nutritiondb/work/`، `tools/render/node_modules/`، `dist/`، وأرشيف الأدلة الضخم (`docs/benchmarks/*.png`، `docs/benchmarks/*.jpg`، `docs/screens/`)، ومخازن البناء والكاش — مع الإبقاء على الأنماط التي يتحقق منها `verify-model.ps1`.
- **فحص أمان ما قبل الرفع:** لا يحتوي أي ملف مُتتبَّع على كلمة مرور `build.json`، ولا يوجد `build.json`/`qiwam.keystore`/APK/AAB داخل الملفات المرفوعة.

## 6) التحقق

- **اختبارات الوحدة:** 269/269 في 33 فئة (0 فشل، 0 تخطٍّ).
- **`tools/verify-model.ps1`:** `VERIFY OK` بعد تحديث README والوثائق.
- **مولّد أصول المتجر:** `STORE ASSETS OK` مع تحقق آلي من الأبعاد (512×512، 1024×500، 1080×1920) والصيغ (RGB) والأحجام (≤1MB، ≤15MB، ≤8MB لكل لقطة).
- **مراجعة بصرية:** عُرضت اللقطات العشرون والأيقونة والرسم المميز والبانر والأزرار والشارات وتم تصحيح: اتجاه النص المختلط (BiDi) في لقطة النماذج المحلية، تصميم بطاقة «بدون إنترنت» في الرسم المميز، قياس شارات المزايا، واستبعاد اللقطات القديمة غير المطابقة.
- **التوقيع:** `apksigner verify --verbose --print-certs` و`zipalign -c 4` وحقن Badging عبر `aapt2 dump badging`.

## 7) المتبقي على المالك (Play ثم إعلان المستودع)

1. **رفع AAB المحدَّث** `app/build/outputs/bundle/release/app-release.aab` (3.84 GB، 17:27:56) في Play Console ← Internal testing أولاً (وليس الـAAB القديم 15:22:35 الخاص بالمرحلة 51).
2. **نشر سياسة الخصوصية** `docs/PRIVACY_POLICY.md` على رابط عام وإضافته في Play Console، ثم استكمال Data safety وContent rating وHealth apps declaration وفق `docs/PLAY_COMPLIANCE.md`.
3. **نصوص الصفحة واللقطات:** انسخ النصوص من `store/play/listing-ar.md`، وارفع الأيقونة والرسم المميز وأفضل 8 لقطات (01، 05، 07، 08، 09، 11، 14، 17) بالترتيب.
4. **بعد قبول النشر على Google Play:** حوّل المستودع إلى عام:
   ```powershell
   gh repo edit rn0x/qiwam --visibility public --accept-visibility-change-consequences
   ```
   فيصبح الإصدار والـAPK والـREADME روابط عامة تعمل أزرار التحميل فيها.
5. **الأسرار:** لا ترفع `build.json` أو `qiwam.keystore` لأي مكان عام، واحتفظ بنسخ احتياطية آمنة؛ لا تُنشئ مفتاحاً جديداً بعد أول رفع على Play.

## 8) الملفات الرئيسية

- `store/play/icon-512.png` · `store/play/feature-graphic-1024x500.png` · `store/play/screenshots/01..20-*.jpg` · `store/play/listing-ar.md` · `store/README.md`
- `tools/store/generate_store_assets.py`
- `docs/STORE_ASSETS.md` · `docs/assets/banner.png` · `docs/assets/badges/*` · `docs/assets/icons/*`
- `README.md` · `docs/TESTING.md` (قسم 30) · `docs/PLAY_COMPLIANCE.md` (قسم 7) · `Plan.md` (بند المرحلة 53)
- `app/build/outputs/apk/release/app-release.apk` · `dist/qiwam-1.0.0.apk` · `app/build/outputs/bundle/release/app-release.aab`
