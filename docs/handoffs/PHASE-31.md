# PHASE-31 — «سجل الوجبات»: حفظ الوجبات المحلّلة وصورها والرجوع إليها ومشاركتها

**التاريخ:** 24 ديسمبر 2026
**المالك:** ريان المالكي (rn0x)

## الطلب
«أبي الآن مكان لحفظ الوجبات الي تم تحليلها … والتاريخ … في حال حاب الشخص يرجع لوجباته وصوره في أي وقت … ويرجع يشاركها».

## ما نُفِّذ
### 1) تخزين محلي دائم (Room 2→3)
- كيان جديد `AnalyzedMealEntity` (جدول `analyzed_meals` + فهرس `createdAt`):
  `id` (autoincrement)، `createdAt`، `dateKey`، `mealType`، `dishName`، `imagePath`، `calories`، `protein`، `carbs`، `fat`، `confidence`، `sourceLabel`، `itemsJson`، `savedToDiary`.
- `MIGRATION_2_3` ينشئ الجدول والفهرس فقط دون المساس بأي جدول قائم؛ المخطط المُصدَّر `app/schemas/.../3.json`.
- `AnalyzedMeal` / `AnalyzedMealItem` + قواعد `MealHistory` + `AnalyzedMealItemsCodec` في `domain/model/AnalyzedMeal.kt` (منطق نقي قابل للاختبار): `recordFromAnalysis` (يرفض NOT_FOOD/UNCERTAIN/بلا مكوّنات)، `itemsOf`، `sourceLabelFor`، `diaryEntries`.
- DAO + Repository: `observeAnalyzedMeals`، `addAnalyzedMeal`، `getAnalyzedMeal`، `getAllAnalyzedMeals`، `updateAnalyzedMealContent`، `markAnalyzedMealAdded`، `deleteAnalyzedMeal`.
- `BackupManager`: حقل `analyzedMeals` في `BackupPayload` (تصدير/استيراد) + `clearAnalyzedMeals` في الاستيراد وإعادة الضبط + عدّاد في `BackupSummary`.

### 2) الحفظ التلقائي والمزامنة (QiwamViewModel)
- `analyzeMealImage`: بعد نجاح التحليل يُحفظ السجل تلقائياً مع الصورة والتاريخ (اليوم) ونوع الوجبة التقديري واسم الطبق والإجماليات والماكروز والثقة/المصدر والمكوّنات، ويُعاد `historyId` ضمن `MealAnalysisUiState`.
- `syncHistoryWithState` (بقفل Mutex): أي تعديل على النتيجة (تسمية، وزن/إضافة/حذف مكوّن، إرفاق صورة) يُحدّث السجل فوراً.
- `saveAnalysisToDiary`: يحدّث `savedToDiary` ونوع الوجبة للوجبة المحفوظة تلقائياً، أو ينشئ سجلاً للوجبة اليدوية عند حفظها في اليوميات.
- `shareAnalyzedMeal(id, style)`: يعيد استخدام `ShareCardGenerator.createMealCard` بالتصاميم الثلاثة (الصورة كاملة/مربعة/مفصّلة) من بيانات السجل.
- `addAnalyzedMealToDiary(id, mealType)`: يحوّل المكوّنات المحفوظة إلى عناصر يوميات اليوم (مع «(محتمل)» للتقديرية) ويسجّل `savedToDiary`.
- `deleteAnalyzedMeal(id)`: يحذف السجل ويحذف ملف الصورة إن لم يعد مستخدماً في أي عنصر يوميات.

### 3) الواجهة
- **`MealHistoryScreen`** (`ui/screens/MealHistoryScreen.kt`): قائمة مجمّعة حسب التاريخ («اليوم»/«أمس»/التاريخ الكامل)، بطاقة تعريفية، بطاقات وجبات (صورة مصغّرة + الاسم + نوع الوجبة/الوقت + السعرات/عدد المكوّنات + الماكروز + علامة «مضافة إلى اليوميات» + زر مشاركة سريع)، حالة فراغ مع «تحليل وجبة الآن»، ونافذة اختيار تصميم المشاركة (`MealShareStyleDialog`).
- **`MealHistoryDetailScreen`**: الصورة كاملة بدون قص (Fit) مع تكبير بملء الشاشة، شارات النوع/المصدر/الإضافة، بطاقة السعرات والماكروز، قائمة المكوّنات (شارة «محتمل»)، زرّا «مشاركة» و«إضافة لليوميات» عبر `MealResultActionButton` الموحّد (56dp، وزن 1:1)، وحذف مع تأكيد، ونافذة اختيار نوع الوجبة للإضافة.
- **المداخل:** بطاقة «سجل الوجبات المحلّلة» في `NutritionScreen` (مع عدد الوجبات) + عنصر «سجل الوجبات» في `MoreScreen`؛ المسارات `meal_history` و`meal_history/{mealId}` في `MainActivity`.
- **QA (debug فقط):** `DebugMealHistoryActivity` — يزرع وجبتين تجريبيتين إن كان السجل فارغاً، ويدعم `--es mode list|detail|share` و`--ez clean true` لحذف بيانات المعاينة.

## الملفات
- جديد: `app/src/main/java/me/rn0x/qiwam/domain/model/AnalyzedMeal.kt`، `app/src/main/java/me/rn0x/qiwam/ui/screens/MealHistoryScreen.kt`، `app/src/debug/java/me/rn0x/qiwam/debug/DebugMealHistoryActivity.kt`، `app/src/test/java/me/rn0x/qiwam/MealHistoryTest.kt`، `app/schemas/.../3.json`.
- معدّل: `Entities.kt`، `QiwamDao.kt`، `QiwamDatabase.kt` (v3 + `MIGRATION_2_3`)، `Mappers.kt`، `QiwamRepository.kt`، `BackupManager.kt`، `QiwamViewModel.kt`، `MealScanScreen.kt` (فتح `MealShareStyleDialog` و`MealResultActionButton` للاستخدام المشترك)، `MainActivity.kt`، `NutritionScreen.kt`، `MoreScreen.kt`، `Format.kt` (`relativeDay`/`timeOfDay`)، `app/src/debug/AndroidManifest.xml`، الوثائق.

## التحقق
- **الاختبارات:** `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain` = **121/121 اختباراً في 19 فئة، 0 فشل**؛ `verify-model.ps1` = `VERIFY OK`.
- **الهاتف `733a49a8`:**
  - ترقية `qiwam.db` من 2 إلى 3: `user_version=3`، جدول `analyzed_meals` + فهرسه موجودان، 51 عنصر يوميات و15 عموداً في `profile` محفوظة.
  - لقطة تفاصيل وجبة محفوظة: `docs/benchmarks/phase31_meal_history_detail_phone.png` (1080×2400، 340,076 بايت).
  - بطاقة مشاركة مولّدة من وجبة محفوظة في السجل (تصميم الصورة كاملة): `docs/benchmarks/phase31_history_share_card.jpg` (960×1280، 355,709 بايت) — الصورة الأصلية كاملة دون قص + شعار قِوام + شريط 38 دهون/65 كارب/42 بروتين/534 سعرة.
  - تنظيف بيانات المعاينة بعد الاختبار: `analyzed_meals = 0` مع بقاء اليوميات (51) والملف الشخصي.
  - APK **167,004,335 بايت** مثبت (lastUpdateTime 2026-12-24 02:08:12).
- **المحاكي `emulator-5554`:**
  - لقطة قائمة السجل (مجموعتا اليوم/أمس والبطاقات والصور المصغّرة): `docs/benchmarks/phase31_meal_history_list.png` (1080×2400، 245,401 بايت).
  - APK **167,004,335 بايت** مثبت (lastUpdateTime 2026-12-24 02:10:05).

## ملاحظات ومخاطر
- المحاكي بطيء جداً في بدء التطبيق (ظهرت نوافذ ANR أثناء معاينة debug؛ ليست من منطق الميزة)؛ الاعتماد الأساسي في التحقق على الهاتف `733a49a8`.
- عند حذف وجبة من السجل يُحذف ملف الصورة فقط إن لم يكن `imagePath` ما زال مستخدماً في أي عنصر يوميات.
- الصور المستوردة من المعرض/الكاميرا تُحفظ أصلاً داخل `files/images` بمجلد التطبيق، لذا تبقى متاحة للسجل ما لم تُحذف الوجبة/تُعد إعادة ضبط البيانات.
- لا يُوجد بعد تحرير مباشر لوجبة محفوظة من شاشة السجل (التعديل متاح أثناء شاشة التحليل قبل المغادرة، ويُزامَن تلقائياً).
