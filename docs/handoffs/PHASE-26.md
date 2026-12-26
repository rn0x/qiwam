# PHASE-26 — إزالة الميزانية والحساسية والحالات الصحية بالكامل

**التاريخ:** 23 ديسمبر 2026
**المالك:** ريان المالكي (rn0x)

## الهدف
بناءً على طلب المالك أُزيلت خيارات **الميزانية** و**الحساسية الغذائية** و**الحالات الصحية** (القولون العصبي، الكبد الدهني، السكري، ارتفاع الضغط) **بالكامل** من التطبيق — وليست مخفية فقط — مع الحفاظ على بيانات المستخدم الحالية عبر ترقية قاعدة البيانات.

## القرارات
- الميزانية والحساسية والحالات الصحية **لم تعد موجودة** في النموذج (`Budget`/`Allergy`/`HealthCondition` محذوفة من `Models.kt`) ولا في `UserProfile` ولا في جدول `profile`.
- `DietPlanner` صار يعمل بلا أي استبعاد حسب السعر أو الوسوم الصحية: **كل عنصر صالح للخطة (2,476 عنصراً)** من مستويات الأسعار 1/2/3 متاح، مع بقاء منطق قوالب الترابط والهدف والسعرات والبروتين وعدد الوجبات والمفضلات.
- طلب Gemma (الطبقة الهجينة) لم يعد يحتوي سطور الميزانية/الحساسيات/الحالات، و`HybridPlanAdvisor` يرفض فقط الاسم غير المطابق/غير الصالح للخطة والوجبة غير المترابطة.
- `nutrition_db.json` **لم يُمس** (4,775,687 بايت، SHA-256 `0d165901604fe6ecea9d6c23596da921d5ceab34f1569facab2abb12d3e58abe`، 9,038 عنصراً، 2,476 صالحاً للخطة، الإصدار 3)؛ حقول `allergens/healthTags/priceTier` تبقى بيانات وصفية فقط.
- ترقية Room **1→2** عبر `MIGRATION_1_2` تعيد إنشاء جدول `profile` وتنسخ كل الأعمدة المتبقية ثم تحذف `budget/allergies/conditions`؛ لا فقدان للخطة المحفوظة أو الملف الشخصي.

## الملفات المتغيرة
- `app/src/main/java/me/rn0x/qiwam/domain/model/Models.kt`: حذف `Budget` و`Allergy` و`HealthCondition` وحقول `UserProfile` الثلاثة.
- `app/src/main/java/me/rn0x/qiwam/data/local/Entities.kt` و`Mappers.kt`: حذف الأعمدة والمحوّلات.
- `app/src/main/java/me/rn0x/qiwam/data/local/QiwamDatabase.kt`: `version = 2` + `MIGRATION_1_2` + `addMigrations(...)`.
- `app/schemas/me.rn0x.qiwam.data.local.QiwamDatabase/2.json`: مخطط Room الجديد (مُولَّد).
- `app/src/main/java/me/rn0x/qiwam/domain/nutrition/DietPlanner.kt`: تبسيط `DietRequest` و`allowedFoods` (بلا فلاتر ميزانية/حساسية/حالات)، حذف `isFoodAllowed` و`neededHealthTags` و`baseNotes` ووسوم «اقتصادي/لطيف على القولون…» وتحديث الملاحظات.
- `app/src/main/java/me/rn0x/qiwam/domain/nutrition/HybridPlanAdvisor.kt`: تبسيط المطالبة والتحقق والتعليقات.
- `app/src/main/java/me/rn0x/qiwam/ui/QiwamViewModel.kt` و`ai/CoachEngine.kt`: عدم تمرير الحقول المحذوفة وتحديث نصوص المدرب.
- `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingScreen.kt`: الخطوة 3 أصبحت «تقديرك الغذائي المبدئي» (بلا أقسام ميزانية/حساسية).
- `app/src/main/java/me/rn0x/qiwam/ui/screens/SettingsScreen.kt`: ملخص الملف والزر «تعديل الملف الشخصي» ونافذة التعديل بلا أقسام الميزانية/الحساسية/الحالات.
- `app/src/main/java/me/rn0x/qiwam/ui/screens/DietPlanScreen.kt`: شريحة «X وجبات يومياً» فقط + نصوص محدّثة.
- `app/src/main/java/me/rn0x/qiwam/reports/DietPlanCardGenerator.kt`: `createDayCard(plan, dayIndex)` بلا `profile`؛ الشرائح صارت «X وجبات يومياً» و«ذكاء محلي + تحقق من القاعدة» فقط.
- `app/src/main/java/me/rn0x/qiwam/reports/PdfReportGenerator.kt`: رأس «ملف التغذية الشخصي» بلا ميزانية/حساسيات.
- `app/src/main/java/me/rn0x/qiwam/ui/screens/BarcodeScreen.kt`: إزالة اختيار «مسببات الحساسية» من المنتج المخصص (وعرض وسوم المنتج بنص عربي).
- `app/src/main/java/me/rn0x/qiwam/ui/screens/AboutScreen.kt` و`MoreScreen.kt`: نصوص محدّثة.
- الاختبارات: `DietPlannerTest.kt` (113 إجمالاً)، `HybridPlanAdvisorTest.kt`، `PortionAndCoachTest.kt` (حُذفت اختبارات الميزانية/الحساسية/الحالات واستُبدلت باختبارات إتاحة كل الأطعمة الصالحة وكل مستويات الأسعار وخلوّ طلب Gemma من الكلمات المحذوفة).
- التوثيق: `README.md`، `Plan.md`، `docs/DELIVERY.md`، `docs/TESTING.md`، `docs/AI_MODELS.md`، `docs/USER_GUIDE.md`، `docs/handoffs/PHASE-25.md`.

## الحالة والتحقق
- **الاختبارات:** `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain` = **113/113 اختباراً في 18 فئة، 0 فشل** (BUILD SUCCESSFUL).
- **`tools/verify-model.ps1`:** `VERIFY OK` (قاعدة الغذاء لم تتغير: 9,038 عنصراً، 2,476 صالحة، SHA-256 كما هي).
- **APK:** **167,003,947 بايت** — `app/build/outputs/apk/debug/app-debug.apk` (ABI: arm64-v8a + x86_64)، مثبت على المحاكي `emulator-5554`.
- **ترقية قاعدة البيانات (تحقق فعلي على المحاكي):** `pragma user_version = 2`؛ جدول `profile` بـ15 عموداً بلا `budget/allergies/conditions`؛ الملف الشخصي السابق باقٍ (`1|Rayan|MALE|28|4||BOTH`). لا أخطاء Room في `logcat`.
- **الواجهة:** الإعدادات تعرض «خسارة الوزن (متوازن) • نشاط خفيف • 4 وجبات» وزر «تعديل الملف الشخصي»؛ النافذة تعرض حتى «مكان التمرين» ثم الحفظ بلا أقسام محذوفة — `docs/benchmarks/phase26_settings_profile_emulator.png` و`phase26_edit_profile_emulator.png`.
- **إعادة توليد الخطة:** `DebugPlanPreviewActivity --ez regenerate true --ez export true --ei day 2` → خطة 7 أيام بلا شرائح محذوفة، «4 وجبات يومياً»، ملاحظات محدّثة، متوسط **1,933 سعرة** مقابل هدف **1,937** — `docs/benchmarks/phase26_plan_emulator.png`.
- **بطاقة اليوم:** PNG **1080×1080، 242,033 بايت** — `docs/benchmarks/phase26_diet_day_card.png` (شريحة واحدة «4 وجبات يومياً»، بلا ميزانية/حساسيات/حالات).
- **الهاتف `733a49a8` (مثبت ومتحقق 23:25):** `adb -s 733a49a8 install -r app-debug.apk` = `Success`؛ بعد التشغيل: `user_version = 2`، أعمدة `profile` = 15 بلا `budget/allergies/conditions`، الملف الشخصي السابق باقٍ (`ريان المالكي|MALE|32|4|...|BOTH`) وخطة محفوظة واحدة باقية في `diet_plans`. التطبيق يعمل بوضع ليلي وحساب اليوم 2,154 / 2,207 سعرة — `docs/benchmarks/phase26_phone_after_update.png`. جولة Gemma الهجينة بالطلب الجديد لم تُعَد بعد.

## المخاطر والملاحظات
- إزالة الحساسية تعني أن التطبيق لم يعد يستبعد أطعمة حسب حساسية المستخدم؛ التنبيه الإرشادي العام باقٍ، والمستخدم مسؤول عن تجنّب ما يضره.
- النسخ الاحتياطية القديمة (JSON) تحتوي حقولاً محذوفة؛ Gson يتجاهلها عند الاستيراد (يُستحسن اختبار استيراد نسخة قديمة عند أول فرصة).
- المحاكي بطيء جداً بعد التثبيت (ANR عند بدء التشغيل)؛ هذا سلوك بيئة وليس من الكود، ويعود طبيعياً بعد استقرار الجهاز.

## الخطوة التالية
1. جولة Gemma الهجينة (4 طلبات) على الهاتف بالطلب الجديد (بلا سطور الميزانية/الحساسيات/الحالات) لتأكيد قبول الأفكار بعد إزالة القيود من الطلب.
2. اختياري: اختبار استيراد نسخة احتياطية قديمة للتأكد من تجاهل الحقول المحذوفة.
