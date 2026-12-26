# PHASE-28 — إصلاح بطاقة مشاركة الوجبة ومنع تكرار إضافة وجبات الخطة

**التاريخ:** 24 ديسمبر 2026
**المالك:** ريان المالكي (rn0x)

## الملاحظات
1. زر المشاركة بجانب كل عنصر في اليوميات كان يولّد بطاقة مشاركة وجبة شبه فارغة (خلفية متدرجة فقط + عنوان «خطة خفيفة» قريب من الحافة + شريط ماكروز)، ولا تعرض المكوّنات إطلاقاً.
2. زر «أضف وجبات اليوم 1 إلى يومياتي» كان يضيف الوجبات في كل ضغطة، ما سبّب تكرار عناصر «لبنة» وغيرها في اليوميات.

## ما نُفِّذ
### 1) بطاقة مشاركة الوجبة (`ShareCardGenerator.createMealCard`)
- أُعيد بناء `createMealCard` بالكامل كبطاقة PNG **1080×1350 (4:5)** بهوية قِوام:
  - خلفية زمردية متدرجة مع توهّجات وحلقات زخرفية وظلال.
  - رأس: شعار قِوام + «قِوام / QIWAM» يميناً، وتاريخ في كبسولة زجاجية بأيقونة تقويم يساراً، وفاصل متدرج.
  - «مشاركة وجبة» + اسم الوجبة (سطر إلى سطرين).
  - لوحة زجاجية للسعرات والماكروز (4 خلايا: سعرة/بروتين/كارب/دهون) بأيقونات غذائية واضحة داخل شارات ملوّنة (لهب/بيضة/سنبلة قمح/أفوكادو).
  - لوحة بصرية كبيرة: صورة الوجبة إن وُجدت (`drawMealImage`) أو رسمة طبق صحية زخرفية بألوان الهوية (`drawMealArtPanel`).
  - **بطاقة المكوّنات**: صف لكل مكوّن يعرض الاسم (يميناً) والوزن تحته و«N سعرة» (يساراً) مع فواصل، وعدّاد المكوّنات، وتُختصر تلقائياً إلى «+N مكوّنات أخرى» عند ضيق المساحة.
  - توزيع رأسي متوازن للوحة البصرية وبطاقة المكوّنات بين الملخص والتذييل، وتذييل بسطرين (الهوية + تنبيه إرشادي) لكل بطاقات المشاركة.
- أُضيفت أداة QA (debug فقط): `DebugShareCardActivity` لتوليد بطاقة مشاركة نموذجية (`am start -n me.rn0x.qiwam/.debug.DebugShareCardActivity`).

### 2) منع تكرار إضافة وجبات الخطة (`DietPlanScreen` + `QiwamViewModel` + `QiwamRepository`)
- `QiwamRepository.addedPlanDays(planGeneratedAt)` و`markPlanDayAdded(planGeneratedAt, dayIndex)`: حفظ أيام الخطة المضافة في `SharedPreferences` باسم `qiwam_plan_added_days` بمفتاح `plan_<generatedAt>`؛ الخطة الجديدة/المعاد توليدها لها طابع جديد فتبدأ حالة مستقلة.
- `QiwamViewModel.addedPlanDays: StateFlow<Set<Int>>` يُحدَّث تلقائياً مع تغيّر الخطة.
- `DietPlanScreen`: بعد الإضافة يتحوّل الزر إلى **«تمت إضافة وجبات اليوم X إلى يومياتي»** بأيقونة صح ومعطّل (`enabled=false`).
- `QiwamViewModel.addDietDayToDiary`: فحص إضافي للعناصر الموجودة أصلاً في يوميات اليوم من مصدر الخطة بمفتاح (نوع الوجبة + الاسم + الوزن)؛ لا تُضاف العناصر المكررة، وإن لم يبقَ جديد تظهر رسالة «مضافة مسبقاً» ويُسجّل اليوم كمضاف.

## الملفات
- `app/src/main/java/me/rn0x/qiwam/reports/ShareCardGenerator.kt` (إعادة بناء `createMealCard` + `drawMealArtPanel` + لوحة الملخص + التذييل)
- `app/src/main/java/me/rn0x/qiwam/data/repository/QiwamRepository.kt` (`addedPlanDays` / `markPlanDayAdded`)
- `app/src/main/java/me/rn0x/qiwam/ui/QiwamViewModel.kt` (`addedPlanDays` + حماية `addDietDayToDiary`)
- `app/src/main/java/me/rn0x/qiwam/ui/screens/DietPlanScreen.kt` (زر الإضافة المعطّل بعد الإضافة)
- `app/src/debug/java/me/rn0x/qiwam/debug/DebugShareCardActivity.kt` و`app/src/debug/AndroidManifest.xml`
- التوثيق: `README.md`، `Plan.md`، `docs/DELIVERY.md`، `docs/TESTING.md`، `docs/USER_GUIDE.md`، وهذا الملف.

## التحقق
- **الاختبارات:** `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain` = **113/113 في 18 فئة، 0 فشل**.
- **`tools/verify-model.ps1`:** `VERIFY OK`.
- **بطاقة مشاركة الوجبة (الهاتف `733a49a8`):** `DebugShareCardActivity` -> **PNG 1080×1350، 416,548 بايت** — `docs/benchmarks/phase27_share_meal_card.png` (عنوان «خطة وجبة خفيفة»، لوحة سعرات/ماكروز، لوحة طبق، بطاقة «المكوّنات — 3 مكوّن»: لبنة 100غ/160 سعرة، لوز 10غ/60 سعرة، مانجو 185غ/111 سعرة، إجمالي 331 سعرة، وتذييل إرشادي).
- **منع التكرار (المحاكي `emulator-5554`):** قبل الضغط 5 عناصر في `meal_entries`؛ بعد الضغط مرة واحدة على «أضف وجبات اليوم 1 إلى يومياتي» أصبحت **20** وكُتب `plan_1798053471958 -> {0}` في `qiwam_plan_added_days.xml`؛ بعد إعادة فتح الشاشة ظهر الزر معطّلاً بنص **«تمت إضافة وجبات اليوم 1 إلى يومياتي»** (`uiautomator dump`) وبقيت العدّة **20** — `docs/benchmarks/phase28_plan_day_added_emulator.png`.
- **APK:** **167,004,335 بايت**؛ الهاتف `733a49a8` (lastUpdateTime **00:30**) والمحاكي `emulator-5554` (00:31).

## ملاحظات
- العناصر المكررة الموجودة أصلاً في يوميات المستخدم من الضغطات السابقة لم تُحذف تلقائياً؛ يمكن حذفها يدوياً بزر الحذف. أي إضافة لاحقة لن تكرر شيئاً.
- حالة الإضافة مربوطة بطابع توليد الخطة (`generatedAt`)؛ إعادة توليد الخطة تسمح بإضافة وجبات الخطة الجديدة إلى اليوميات مرة أخرى.
- **تحديث لاحق (المرحلة 29):** أُزيل زر المشاركة من قائمة اليوميات وحُذفت `shareDiaryMeal`؛ بطاقة مشاركة الوجبة بقيت فقط لنتيجة تحليل صورة الوجبة بالذكاء الاصطناعي (`shareAnalysisCard` + `MealScanScreen`) ولتصدير بطاقة اليوم من خطتي الغذائية.
