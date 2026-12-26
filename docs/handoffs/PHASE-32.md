# PHASE-32 — زر «تفريغ» لحذف كل عناصر الوجبة دفعة واحدة

**التاريخ:** 24 ديسمبر 2026
**المالك:** ريان المالكي (rn0x)

## الطلب
«في صفحة التغذية … فطور أو غداء … ما أبي أجلس كل شوي أحذف مكوّن … أبي شي سريع تفريغ يحذف كل المكوّنات … بدل حذف كل مكوّن حبة حبة».

## ما نُفِّذ
- **البيانات:** `QiwamDao.deleteMealsByDateAndType(date, mealType): Int` → `QiwamRepository.deleteMealsByType(date, mealType): Int` → `QiwamViewModel.clearMeal(type)` (رسالة «تم تفريغ العشاء (4 عناصر)» أو «لا توجد عناصر…»). الحذف مقيّد بيوميات اليوم ونوع الوجبة المحدد فقط.
- **الواجهة (`NutritionScreen`):** زر **«تفريغ»** (أيقونة `DeleteSweep`، بلون الخطأ `error`) بجانب زر «إضافة» في رأس كل بطاقة وجبة، يظهر فقط عند وجود عناصر. الضغط يفتح `ClearMealDialog` للتأكيد: عنوان «تفريغ <الوجبة>؟»، عدد العناصر ومجموع السعرات، وزرّا «إلغاء» و**«تفريغ الكل»** (أحمر). بعد التأكيد تُحذف العناصر ويُحدَّث الملخص والبطاقات فوراً.
- **توحيد حجم الزرّين (تحديث بعد ملاحظة المالك):** استُبدل زرّا «إضافة» و«تفريغ» بمكوّن واحد `MealHeaderActionButton` بعرض ثابت **88dp** وارتفاع **40dp** وأيقونة 16dp ومسافات مركزية متطابقة، مع تباعد رأس البطاقة 8dp وقص سطر «N عنصر • السعرات» بسطر واحد — فأصبح الزرّان متطابقين تماماً.
- الحذف الفردي لكل عنصر بقي كما هو.
- **QA (debug فقط):** `DebugNutritionClearActivity` (manifest debug): preview يعرض `NutritionScreen` ويضيف 3 عناصر تجريبية للوجبة الخفيفة، `--es mode auto` ينفّذ `deleteMealsByType` ويكتب النتيجة في `files/clear_test.txt`، و`--ez cleanup true` يحذف العناصر التجريبية فقط.

## الملفات
- `app/src/main/java/me/rn0x/qiwam/data/local/QiwamDao.kt`، `QiwamRepository.kt`، `ui/QiwamViewModel.kt`، `ui/screens/NutritionScreen.kt` (`ClearMealDialog` + زر تفريغ).
- `app/src/debug/java/me/rn0x/qiwam/debug/DebugNutritionClearActivity.kt` + `app/src/debug/AndroidManifest.xml`.
- الوثائق: `README.md`، `Plan.md`، `docs/DELIVERY.md`، `docs/TESTING.md`، `docs/USER_GUIDE.md`، وهذا الملف.

## التحقق
- **الاختبارات:** `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain` = **121/121 اختباراً في 19 فئة، 0 فشل**؛ `verify-model.ps1` = `VERIFY OK`.
- **المحاكي `emulator-5554`:** `DebugNutritionClearActivity --es mode auto` → `clear_test.txt`: **`before=6 deleted=6 after=0`** (حُذفت كل عناصر الوجبة الخفيفة لليوم دفعة واحدة).
- **الهاتف `733a49a8`:** APK الأخير مثبت (lastUpdateTime **2026-12-24 02:38:19**) ولقطة صفحة التغذية الفعلية تُظهر زرّي «تفريغ» و«إضافة» **بنفس الحجم والشكل** في بطاقة العشاء — `docs/benchmarks/phase32_meal_clear_button_phone.png` (1080×2400، 239,883 بايت). جرّب المالك التفريغ على هاتفه مباشرة وظهرت وجبات فارغة (0 عنصر) بعد الحذف. لم يُجرَ اختبار حذف آلي على بيانات الهاتف الحقيقية حفاظاً عليها.
- **APK:** **167,004,335 بايت** على الهاتف (02:38:19) والمحاكي (02:24:45).

## ملاحظات
- لقطة نافذة التأكيد لم تُلتقط على الجهاز (المحاكي بطيء جداً في بدء الشاشة، والهاتف لا يُحقن فيه لمس)؛ النافذة مبنية بنفس نمط نوافذ التأكيد في التطبيق وتُعرض عند الضغط على «تفريغ».
- تفريغ وجبة لا يؤثر على «سجل الوجبات» ولا على خطة اليوم المضافة سابقاً (أزرار منع التكرار في الخطة تبقى كما هي).
