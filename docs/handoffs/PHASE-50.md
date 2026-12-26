# PHASE-50 — نافذة تأكيد الخروج + زر تقييم التطبيق على متجر جوجل بلاي

**التاريخ:** 26 ديسمبر 2026  
**المالك:** ريان المالكي (rn0x)  
**الحالة:** منفّذة ومُتحقَّق منها (اختبارات + `VERIFY OK` + تثبيت على الهاتف `733a49a8` + تحقق تدفق زر الرجوع على المحاكي `emulator-5554`)  

## 0) طلب المالك
> «ابي اذا ضغطت اخر زر رجوع يعني يطلع لي نافذه قبل الخروج مكتوب فيها هل تريد الخروج؟ وزرين مثل تقييم التطبيق و زر خروج ونص يعني وصف مع شعار التطبيق مثل تقييمك يساعدنا على جعل التطبيق افضل خ الخ عباره محبوكه صح. زر التقيم يودي الى تقييم على قوقل بلاي.»

## 1) ما تم تنفيذه
- **آخر زر رجوع = نافذة قبل الخروج (`MainActivity.kt` / `MainScaffold`):**
  - `val atRoot = currentBackStackEntry != null && navController.previousBackStackEntry == null`
  - `BackHandler(enabled = atRoot) { showExitDialog = true }`
  - في أي صفحة فرعية (الإعدادات، تفاصيل منتج، المكتبة، جلسة تمرين...) زر الرجوع يعمل كما كان (يرجع للصفحة السابقة دون نافذة)؛ وعند جذر التطبيق (الرئيسية بلا صفحة سابقة) لا يُغلق التطبيق مباشرة بل تُفتح النافذة.
  - متوافق مع Predictive Back (`enableOnBackInvokedCallback="true"` في Manifest + `BackHandler` من activity-compose 1.10.1).
- **النافذة (`ui/components/ExitDialog.kt`):**
  - شعار **قِوام 3.0** (`QiwamLogo` 78dp) داخل هالة دائرية بلون `primaryContainer`.
  - العنوان: **«هل تريد الخروج؟»** (ExtraBold 21sp).
  - العبارة المحبوكة على نسق توقيع البراند «جسمك… في أفضل قِوام»: **«رأيك يهمّنا… تقييمك يساعدنا على جعل التطبيق أفضل»**.
  - زر أساسي زمردي: **«تقييم التطبيق»** بأيقونة نجمة `Icons.Rounded.StarRate` ← يفتح صفحة التطبيق في متجر جوجل بلاي.
  - زر ثانوي محدد: **«خروج»** بأيقونة `Icons.AutoMirrored.Rounded.Logout` ← ينهي النشاط (`finish()`) فيُغلق التطبيق.
  - الإغلاق بزر الرجوع أو اللمس خارج البطاقة = إلغاء الخروج والعودة للتطبيق.
  - نصوص عربية فقط بلا إيموجي ولا حروف لاتينية، وتعمل بالوضعين النهاري والليلي (`ExitDialogCopy` مصدر واحد للنصوص).
- **فتح متجر جوجل بلاي (`core/util/RateApp.kt`):**
  - `market://details?id=me.rn0x.qiwam` (صفحة التقييم في متجر Play).
  - عند غياب المتجر: بديل تلقائي `https://play.google.com/store/apps/details?id=me.rn0x.qiwam` عبر المتصفّح.
  - عند فشل الفتح: رسالة Snackbar «تعذّر فتح متجر جوجل بلاي — تحقّق من وجود المتجر على جهازك».
  - `Context.findActivity()` (tailrec) لإنهاء النشاط من سياق Compose، دون صلاحيات أو SDK إضافي.
- **معاينة QA (debug فقط):** `app/src/debug/java/me/rn0x/qiwam/debug/DebugExitDialogActivity.kt` + تسجيلها في `app/src/debug/AndroidManifest.xml` لدعم `--es theme light|dark` (استُخدمت للتقاط النافذة على الهاتف لأن HONOR يمنع حقن اللمس/الأزرار عبر adb).

## 2) الملفات
| الملف | التغيير |
|---|---|
| `app/src/main/java/me/rn0x/qiwam/MainActivity.kt` | `BackHandler(enabled = atRoot)` + حالة `showExitDialog` + عرض `ExitConfirmDialog` + فتح Play + إنهاء النشاط |
| `app/src/main/java/me/rn0x/qiwam/ui/components/ExitDialog.kt` | جديد: `ExitDialogCopy` + `ExitConfirmDialog` (الشعار، العنوان، العبارة، الزرّان) |
| `app/src/main/java/me/rn0x/qiwam/core/util/RateApp.kt` | جديد: `RateApp` (market/https + فتح المتجر) و`Context.findActivity()` |
| `app/src/debug/java/me/rn0x/qiwam/debug/DebugExitDialogActivity.kt` | جديد (debug فقط): معاينة النافذة نهاري/ليلي |
| `app/src/debug/AndroidManifest.xml` | تسجيل `DebugExitDialogActivity` |
| `app/src/test/java/me/rn0x/qiwam/RateAppTest.kt` | جديد: 7 اختبارات للروابط ونصوص النافذة والزرّين |
| `tools/verify-model.ps1` | فحوص المرحلة 50 (النافذة، سلوك الرجوع، روابط Play، الاختبارات، الأدلة، التوثيق) — بترميز UTF-8 مع BOM |
| `docs/handoffs/PHASE-50.md`، `Plan.md`، `docs/DELIVERY.md`، `docs/TESTING.md`، `docs/ARCHITECTURE.md`، `docs/USER_GUIDE.md`، `docs/PLAY_COMPLIANCE.md`، `README.md` | تحديث التوثيق |
| `docs/benchmarks/phase50_*` | الأدلة (لقطات الهاتف/المحاكي، سجل المحاكي، حالة الهاتف) |

## 3) الاختبارات
- **جديد `RateAppTest` (7 اختبارات):**
  1. `marketUri_targetsQiwamPlayStoreListing` — `market://details?id=me.rn0x.qiwam`.
  2. `webUri_isHttpsPlayStoreFallback` — `https://play.google.com/store/apps/details?id=me.rn0x.qiwam`.
  3. `packageName_matchesApplicationId` — `BuildConfig.APPLICATION_ID == me.rn0x.qiwam`.
  4. `exitDialogCopy_titleAsksExitQuestion` — «هل تريد الخروج؟» وينتهي بعلامة استفهام عربية.
  5. `exitDialogCopy_taglineIncludesRequestedRatingPhrase` — تحتوي «تقييمك يساعدنا على جعل التطبيق أفضل» و«رأيك يهمّنا».
  6. `exitDialogCopy_hasRateAndExitButtons` — «تقييم التطبيق» و«خروج».
  7. `exitDialogCopy_allTextsAreArabicWithoutLatinLetters` — كل نصوص النافذة بلا حروف لاتينية.
- **النتيجة:** **226/226 اختباراً في 30 فئة، 0 فشل**.
- **`tools/verify-model.ps1`:** `VERIFY OK` مع فحوص المرحلة 50.

## 4) التحقق الفعلي
- **البناء:** APK **256,083,345 بايت** بُني **26 ديسمبر 2026 06:04:02** (نفس حجم APK السابق 256,083,345 بايت — أُضيفت الفئات داخل نفس الصفحة/الحشوة المضغوطة).
- **الهاتف `733a49a8` (HONOR، Android 16):** ثُبّتت النسخة النهائية على الهاتف `733a49a8` (HONOR، Android 16) في **06:10:25** (Success خلال 12.3 ثانية) — `QiwamCatalog: ready copied=false size=201461760 in 1ms`، `selfcheck search(حليب)=15323 first=حليب جودة uht لتر lookupOk=true catsSum=518251 in 615ms`، بيانات المستخدم سليمة (27 وجبة، 19 ماء، 4 قياسات، تمرينان، 4 وجبات محلّلة، products=0، user_version=3)، `StepCounterService` أمامية والإشعار الدائم يعمل، 0 FATAL. هاتف HONOR يرفض حقن اللمس/الأزرار عبر adb (`INJECT_EVENTS SecurityException`)، لذلك عُرضت النافذة على الهاتف عبر نشاط المعاينة (debug فقط) والتُقطت `phase50_exit_dialog_phone.png` (نهاري) و`phase50_exit_dialog_dark_phone.png` (ليلي)، بينما تحقّق تدفق زر الرجوع الحقيقي على المحاكي.
  - السجل: `docs/benchmarks/phase50_phone_state.txt`.
- **المحاكي `emulator-5554` (Android 15/API 35، 1080×2400):** تثبيت `emulator-5554` (Android 15/API 35) في 06:11 (Success خلال 2.1 ثانية)؛ `QiwamCatalog: ready copied=false size=201461760 in 4ms` والفحص الذاتي `selfcheck search(حليب)=15323 first=حليب جودة uht لتر lookupOk=true catsSum=518251 in 1099ms`؛ **BACK على الرئيسية** ← ظهرت نافذة «هل تريد الخروج؟» فوق الرئيسية و`MainActivity` ما زال `topResumed` (لقطة `phase50_back_dialog_emulator.png`)؛ **BACK مرة ثانية** ← أُغلقت النافذة وعادت الرئيسية والتطبيق مفتوح (لقطة مطابقة للرئيسية بايتاً: 851,315، `phase50_back_dismissed_emulator.png`)؛ **صفحة فرعية** (route=settings ثم BACK) ← رجعت للرئيسية بلا نافذة (نفس لقطة الرئيسية)؛ **BACK ثم «تقييم التطبيق»** ← `START ... dat=market://details/...` أعاد result -91 لغياب متجر Play على المحاكي، فتحوّل تلقائياً إلى `https://play.google.com/store/apps/details?id=me.rn0x.qiwam` عبر المتصفح (لقطة `phase50_rate_store_emulator.png`، وسجل النية في `phase50_emulator_logs.txt`)؛ **BACK ثم «خروج»** ← أُغلقت مهمة التطبيق: `Transition ... type = CLOSE ... taskId=1504 ... numActivities=0` ثم عاد النظام للمهمة السابقة (لقطة `phase50_exited_emulator.png`).
  - السجل: `docs/benchmarks/phase50_emulator_logs.txt`.
- **الأدلة:** `docs/benchmarks/phase50_exit_dialog_phone.png`، `phase50_exit_dialog_dark_phone.png`، `phase50_back_dialog_emulator.png`، `phase50_back_dismissed_emulator.png`، `phase50_rate_store_emulator.png`، `phase50_exited_emulator.png`، `phase50_emulator_logs.txt`، `phase50_phone_state.txt`.

## 5) ملاحظات
- **HONOR يمنع حقن اللمس/الأزرار عبر adb** (`INJECT_EVENTS SecurityException`)؛ لذلك التُقطت نافذة الهاتف عبر نشاط المعاينة (debug)، بينما تحقّق تدفق زر الرجوع الحقيقي (فتح النافذة، الإلغاء، الرجوع من صفحة فرعية، فتح Play، الخروج) على المحاكي حيث حقن الأزرار متاح.
- **المحاكي:** لم يكن متجر Play مثبتاً عليه، لذلك جرّب التطبيق `market://` أولاً (رفضه النظام `result code=-91`) ثم انتقل تلقائياً إلى رابط الويب `https://play.google.com/store/apps/details?id=me.rn0x.qiwam` في المتصفح — وهذا يثبت عمل البديل. على هاتف به متجر Play يُفتح المتجر مباشرة.
- **بيانات المستخدم:** لم تُمس (27 وجبة، 19 ماء، 4 قياسات، تمرينان، 4 وجبات محلّلة، products=0، user_version=3)، وقاعدة المكتبة لم تتغير (الإصدار `2026-12-26.2`).
- **ملاحظة تشغيلية:** أثناء التحقق ظهرت على المحاكي `emulator-5554` مهمة اختبار تطبيق آخر (`com.rn0x.altaqwaa.debug`) بعد انتهاء تدفقنا؛ لم نتدخل فيها ولم نُغلق المحاكي.

## 6) الخطوات التالية
1. تجربة المالك على هاتفه: اضغط الرجوع من الرئيسية ← تظهر النافذة؛ «تقييم التطبيق» يفتح صفحة قِوام في متجر Play (بعد النشر على Play ستظهر صفحة التقييم الحقيقية)؛ «خروج» يغلق التطبيق؛ الرجوع مرة أخرى يلغي النافذة.
2. عند رغبة المالك تعديل صياغة العبارة أو ترتيب/تسمية الزرّين: تعديل `ExitDialogCopy` و`ExitConfirmDialog` في `ui/components/ExitDialog.kt` فقط.
3. الرابط يستخدم `context.packageName` تلقائياً فلا يحتاج تغييراً عند النشر على Play.
