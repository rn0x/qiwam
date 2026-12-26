# أصول متجر Google Play — قِوام (QIWAM) 1.0.0

> جميع أصول المتجر جاهزة ومطابقة لمواصفات Google Play، ومُولَّدة من مصدر واحد: `tools/store/generate_store_assets.py`.

## 1) ملخص الأصول

| الأصل | المسار | الأبعاد | الصيغة | الحجم | حد Google Play |
|---|---|---|---|---|---|
| أيقونة المتجر | `store/play/icon-512.png` | 512×512 | PNG (RGB، 24-bit) | 138,285 بايت (135 KB) | ≤ 1 MB · 512×512 |
| الرسم المميز | `store/play/feature-graphic-1024x500.png` | 1024×500 | PNG (RGB) | 413,751 بايت (404 KB) | ≤ 15 MB · 1024×500 |
| لقطات الشاشة | `store/play/screenshots/01..20-*.jpg` | 1080×1920 (9:16) | JPEG (RGB، 4:4:4) | 269–366 KB لكل لقطة (الإجمالي 5.91 MB) | ≤ 8 MB · 16:9 أو 9:16 · كل ضلع 320–3840 |

- **الأيقونة:** مربعة كاملة (full-bleed) بخلفية زمردية متدرّجة وشعار قِوام، دون شفافية أو زوايا مستديرة (Google Play يطبّق القناع). المصدر: `docs/brand/logo.svg`.
- **الرسم المميز:** هوية قِوام على خلفية زمردية، شعار + عبارة «جسمك… في أفضل قِوام» + ثلاث شارات + هاتف يعرض الشاشة الرئيسية.
- **اللقطات:** قالب تسويقي موحّد (خلفية زمردية + شعار + عنوان كبير + وصف + 3 شارات + هاتف يعرض الشاشة الفعلية + بطاقتان عائمتان). الخط Tajawal المرخّص OFL المستخدم داخل التطبيق.

## 2) اللقطات العشرون

| # | الملف | العنوان على اللقطة | الشاشة المصدر (`store/play/sources/`) |
|---|---|---|---|
| 01 | `01-onboarding-welcome.jpg` | ابدأ رحلتك في دقيقة | `phase52_welcome_emulator_dark.png` |
| 02 | `02-profile-bmi.jpg` | خطتك على مقاسك | `phase52_profile_emulator_light.png` |
| 03 | `03-goal-lifestyle.jpg` | هدفك ونمط حياتك بخطوات بسيطة | `phase52_lifestyle_emulator_light.png` |
| 04 | `04-personal-plan.jpg` | خطتك التقديرية جاهزة | `phase52_finish_emulator_dark.png` |
| 05 | `05-home-dashboard.jpg` | يومك كله في شاشة واحدة | `phase36_home_phone.png` |
| 06 | `06-add-meal.jpg` | أضف وجبتك بأي طريقة | `phase41_add_meal_intro_phone.png` |
| 07 | `07-ai-meal-analysis.jpg` | حلّل وجبتك بالذكاء المحلي | `phase44_gemma_text_result_phone.png` |
| 08 | `08-ai-coach.jpg` | مدرب ذكي خاص بجهازك | `phase34_coach_ui_phone.png` |
| 09 | `09-local-models.jpg` | ذكاء محلي بلا إنترنت | `phase47_models_top_phone.png` |
| 10 | `10-barcode-scanner.jpg` | امسح الباركود واعرف ما تأكل | `phase49_barcode_scan_emulator.png` |
| 11 | `11-product-library.jpg` | أكثر من 518 ألف منتج غذائي | `phase49_library_top_emulator.png` |
| 12 | `12-meals-distribution.jpg` | وجباتك موزّعة بذكاء | `phase39_meals_3_phone.png` |
| 13 | `13-weekly-plan.jpg` | خطة أسبوعية متكاملة | `phase26_plan_emulator.png` |
| 14 | `14-training-hub.jpg` | تمارين لكل عضلة | `phase33_training_hub_phone.png` |
| 15 | `15-training-session.jpg` | جلسات تمرين باحتراف | `phase33_training_session_phone.png` |
| 16 | `16-exercise-guide.jpg` | دليل التمارين بالتفصيل | `phase33_training_exercise_detail_phone.png` |
| 17 | `17-progress.jpg` | تقدّمك بالأرقام | `phase45_progress_dark_phone.png` |
| 18 | `18-share-card.jpg` | احتفل بإنجازك وشاركه | `phase45_share_steps_card_phone.png` |
| 19 | `19-reminders.jpg` | تذكيرات تلازمك | `phase47_reminders_emulator.png` |
| 20 | `20-privacy.jpg` | بياناتك على جهازك | `phase47_about_end_emulator.png` |

- **ترتيب Play Console:** الحد الأقصى **8 لقطات** لشاشة الهاتف لكل لغة. الترتيب المقترح للأفضل ثمانٍ: `01` ← `05` ← `07` ← `08` ← `09` ← `11` ← `14` ← `17`. بقية اللقطات جاهزة للتدوير أو للتحديثات أو لأنواع الأجهزة الأخرى.
- **لماذا لم تُستخدم بعض اللقطات القديمة؟** لقطات مثل `phase25_hybrid_plan_phone.png` و`phase25_export_preview_emulator.png` تعود لمراحل سابقة وتُظهر خصائص أُزيلت لاحقاً (الحساسية/الميزانية)، ولقطة تفاصيل المنتج تعرض عدّاداً قديماً (506,757) بدل 518,251؛ لذلك استُبعدت من مواد المتجر.

## 3) أصول README

| الأصل | المسار | الأبعاد | الاستخدام |
|---|---|---|---|
| بانر الهوية | `docs/assets/banner.png` | 1280×420 | أعلى ملف README |
| زر GitHub | `docs/assets/badges/github-release.png` | 1200×328 (2x) | رابط أحدث إصدار على GitHub Releases |
| زر Google Play | `docs/assets/badges/google-play.png` | 1200×328 (2x) | رابط صفحة التطبيق على Google Play |
| شارات المزايا (6) | `docs/assets/badges/fact-*.png` | 612×140 (2x) | يعمل دون إنترنت، عربي بالكامل، ذكاء محلي، بدون حسابات، بدون إعلانات، أندرويد 8.0 فأحدث |
| أيقونات المزايا (12) | `docs/assets/icons/feature-*.svg` | 64×64 | جدول المزايا في README |

## 4) إعادة التوليد والتحقق

```powershell
# توليد كل الأصول (لقطات + رسم مميز + أيقونة + أصول README)
python -X utf8 tools\store\generate_store_assets.py

# توليد جزء محدد فقط
python -X utf8 tools\store\generate_store_assets.py --only shots
python -X utf8 tools\store\generate_store_assets.py --only fg
python -X utf8 tools\store\generate_store_assets.py --only icon
python -X utf8 tools\store\generate_store_assets.py --only readme
```

- **المتطلبات:** Python 3 + Pillow، وChrome أو Edge (يُكتشف تلقائياً، أو مرّر `--chrome` أو اضبط `CHROME`)، وخطوط Tajawal من `app/src/main/res/font/`.
- **التحقق الآلي في نهاية المولّد:** أبعاد الأيقونة والرسم المميز واللقطات، وصيغة RGB، وحدود الأحجام (≤1 MB للأيقونة، ≤15 MB للرسم المميز، ≤8 MB للقطعة) — أي إخفاق يوقف السكربت برسالة واضحة.
- **قبل أي تحديث:** عدّل نصوص/مصادر اللقطات في قائمة `SHOTS` داخل المولّد، ثم أعد التشغيل وحدّث جدول اللقطات و`store/play/listing-ar.md` إن تغيّرت الأسماء أو الترتيب.

## 5) لقطات المصدر

اللقطات الخام العشرون المستخدمة في التوليد محفوظة في `store/play/sources/` (بأسماء `phase*.png`) حتى يعمل المولّد من أي نسخة جديدة من المستودع دون الحاجة إلى أرشيف الأدلة الكامل في `docs/benchmarks/`. أرشيف الأدلة الضخم (`docs/benchmarks/*.png` و`docs/screens/`) مستبعد من Git ويبقى محلياً على جهاز التطوير.
