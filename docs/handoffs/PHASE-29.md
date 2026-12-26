# PHASE-29 — إزالة المشاركة من قائمة اليوميات والإبقاء على بطاقة تحليل الصورة

**التاريخ:** 24 ديسمبر 2026
**المالك:** ريان المالكي (rn0x)

## الطلب
- إزالة زر المشاركة من جانب كل عنصر في قائمة اليوميات (لا مشاركة للقائمة ولا زر بجانب كل مكوّن).
- **عدم إزالة بطاقة المشاركة من شاشة تحليل الصورة بالذكاء الاصطناعي** — تبقى متاحة كما هي.
- تبقى أيضاً مشاركة «تصدير صورة اليوم» من خطتي الغذائية (وبطاقات الخطوات/الوزن/الإنجاز والتقارير).

## ما نُفِّذ
- **أُزيل من قائمة اليوميات:**
  - أيقونة/زر المشاركة من `NutritionScreen.DiaryEntryRow` (بقي زر الحذف فقط)، وحُذف وسيط `onShare`.
  - دالة `QiwamViewModel.shareDiaryMeal(entry)` نهائياً.
  - استيراد أيقونة `Share` من `NutritionScreen`.
- **بقي كما هو في تحليل الصورة بالذكاء الاصطناعي:**
  - زر «مشاركة» في `MealScanScreen.SaveMealCard` (بجانب «احفظ في اليوميات»/«تحليل صورة جديدة») ويستدعي `vm.shareAnalysisCard()`.
  - `QiwamViewModel.shareAnalysisCard()` ودوال `ShareMealData/ShareMealItem` و`ShareCardGenerator.createMealCard` والرسم المرافق (بطاقة 1080×1350: الاسم، لوحة السعرات والماكروز، لوحة الصورة/الطبق، قائمة المكوّنات، التذييل) — أُعيدت بعد أن كانت حُذفت خطأً.
  - نصوص شاشة التحليل المتعلقة بالصورة والمشاركة.
- **لم يُمس:** بطاقة اليوم «خطتي الغذائية» وتصديرها، بطاقات الخطوات/الوزن/الإنجاز، تقارير PDF، `SharePreviewDialog`.

## الملفات
- `app/src/main/java/me/rn0x/qiwam/ui/screens/NutritionScreen.kt` (إزالة زر المشاركة من صف اليوميات)
- `app/src/main/java/me/rn0x/qiwam/ui/screens/MealScanScreen.kt` (الإبقاء على زر المشاركة في تحليل الصورة)
- `app/src/main/java/me/rn0x/qiwam/ui/QiwamViewModel.kt` (حذف `shareDiaryMeal` والإبقاء على `shareAnalysisCard`)
- `app/src/main/java/me/rn0x/qiwam/reports/ShareCardGenerator.kt` (بطاقة `createMealCard` + `ShareMealData/ShareMealItem` لتحليل الصورة)
- `app/src/debug/java/me/rn0x/qiwam/debug/DebugShareCardActivity.kt` و`app/src/debug/AndroidManifest.xml` (أداة QA debug فقط)
- التوثيق: `README.md`، `Plan.md`، `docs/DELIVERY.md`، `docs/TESTING.md`، `docs/USER_GUIDE.md`، `docs/handoffs/PHASE-28.md`، وهذا الملف.

## التحقق
- **الاختبارات:** `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain` = **113/113 في 18 فئة، 0 فشل**.
- **`tools/verify-model.ps1`:** `VERIFY OK`.
- **فحص المصدر:** `NutritionScreen.kt` لا يحتوي `rounded.Share` ولا `onShare` ولا `shareDiaryMeal`؛ `MealScanScreen.kt` يحتوي زر «مشاركة» مع `vm.shareAnalysisCard()` و«احفظ في اليوميات».
- **بطاقة تحليل الصورة:** عبر `DebugShareCardActivity` (debug) على الهاتف `733a49a8` -> **PNG 1080×1350، 416,548 بايت** (توليد ناجح؛ نفس البطاقة المعتمدة في `docs/benchmarks/phase27_share_meal_card.png`).
- **APK:** **167,004,335 بايت** — الهاتف `733a49a8` (lastUpdateTime 00:56) والمحاكي `emulator-5554` (lastUpdateTime 00:56:36).

## ملاحظة
- بطاقة مشاركة الوجبة أصبحت مخصصة لنتيجة تحليل الصورة بالذكاء الاصطناعي فقط؛ لا يمكن فتحها من قائمة اليوميات.
- إصلاح تكرار «أضف وجبات اليوم X إلى يومياتي» من المرحلة 28 ما زال فعّالاً.
