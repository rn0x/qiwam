# المرحلة 56 — إصلاح انهيار APK الإصدار 1.0.0 (ClassCastException) وإصدار 1.0.1

> **التاريخ:** 28 ديسمبر 2026  
> **المالك:** ريان المالكي (rn0x)  
> **الحالة:** أُصلح السبب الجذري وبُنيت نسخة 1.0.1 (versionCode 3) واختُبرت فعلياً على الهاتف والمحاكي — 0 FATAL.

## 1) طلب المالك
«ظهرت لي المشكلة ذي وش السبب ويطلع من التطبيق مباشرة … ابدأ بكل شي ونفذ كل الي قلته».

## 2) الشكل الظاهر والسبب الجذري (بدليل)
- **المشكلة:** بعد تثبيت نسخة الإصدار 1.0.0 المنشورة (GitHub/Play) كان التطبيق ينهار فوراً عند فتح الرئيسية برسالة `java.lang.ClassCastException` مع إطارات مموّهة (R8).
- **إعادة الإنتاج:** ثُبّتت نسخة 1.0.0 (versionCode 1) على الهاتف `733a49a8` وأُعيد إنتاج نفس الانهيار في `logcat -b crash`:
  `FATAL EXCEPTION: main / Process: me.rn0x.qiwam / java.lang.ClassCastException / at x5.u0.b(SourceFile:977)`.
- **فك التمويه (retrace):** الإطار الأول يعود إلى `HomeScreen.kt:430`:
  `val firstDay = recommendedPlan.days.firstOrNull()` — أي أن عناصر `recommendedPlan.days` ليست كائنات `PlanDay` بل `LinkedTreeMap`.
- **السبب الحقيقي:** `app/proguard-rules.pro` لم يحتوِ قواعد إبقاء (keep) لنماذج Gson ولا `-keepattributes Signature`.
  في بناء release (`isMinifyEnabled = true`) قام R8 بـ:
  - دمج/حذف `PlanDay` و`PlanItem` (غير موجودين أصلاً كتعريفات في `mapping.txt` قبل الإصلاح).
  - إعادة تسمية حقول النماذج (`WorkoutPlan.id -> a`، `name -> b` …) وثوابت enums (`WorkoutPlace.HOME -> M` …).
  - بالتالي Gson (الذي يعتمد على الانعكاس وأسماء الحقول) يقرأ JSON المخزّن في Room/التفضيلات كعناصر Map بدل الكلاسات، فينهار التطبيق فور فتح الرئيسية.
- **الأثر الأشمل الذي كان سيصيب نفس النسخة:** الخطة الغذائية (DietPlan)، كتالوج التدريب (TrainingCatalog)، مسودة الإعداد (SetupDraft — كانت تُفقد بصمت)، النسخ الاحتياطي (BackupPayload)، قاعدة الغذاء (NutritionDb)، تصنيفات التقسيم (SegClasses)، معرفة المدرب (KnowledgeBase)، سجل الوجبات المحللة (AnalyzedMealItemsCodec)، وذاكرة التصحيحات (CorrectionStore).
- **دليل الفحص:** `docs/benchmarks/phase56_retrace.txt` (الأثر بعد retrace) و`docs/benchmarks/phase56_verify.txt` (ملخص التحقق الكامل).

## 3) الإصلاحات المنفّذة

### أ) قواعد R8/Gson — `app/proguard-rules.pro`
- `-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,AnnotationDefault,Exceptions`.
- `-keep class ... { *; }` لكل نماذج JSON:
  - `me.rn0x.qiwam.domain.model.**`
  - `me.rn0x.qiwam.domain.nutrition.**`
  - `me.rn0x.qiwam.domain.onboarding.**`
  - `me.rn0x.qiwam.domain.training.**`
  - `me.rn0x.qiwam.data.training.**`
  - `me.rn0x.qiwam.data.backup.**`
  - `me.rn0x.qiwam.data.nutrition.**`
  - `domain.ai`: `NutritionFood`, `NutritionFacts`, `FoodMatch`, `NutritionDb$*`, `SegClassInfo`, `SegClasses$*`
  - `ai`: `KnowledgeEntry`, `KnowledgeBase$*`, `CorrectionStore`, `CorrectionStore$*`
- إبقاء أي كلاس فرعي من `com.google.gson.reflect.TypeToken`.
- إبقاء `me.rn0x.qiwam.ai.WhisperBridge { *; }` (جسر JNI يحتاج اسم الكلاس الكامل `Java_me_rn0x_qiwam_ai_WhisperBridge_*`) بجانب `VlmBridge` الموجود.

### ب) حماية البيانات القديمة/التالفة
- `data/local/SeedLoader.kt`: رفع `TRAINING_SEED_VERSION` إلى **3** لإعادة بذر مكتبة التمارين والبرامج (وبالتالي `daysJson`) تلقائياً على الأجهزة القادمة من نسخة 1.0.0 المعطوبة دون مساس ببيانات المستخدم.
- `data/repository/QiwamRepository.kt` (`parsePlanDays`): فلترة عناصر JSON القديمة/التالفة التي لا تحتوي `title` و`exerciseIds` قبل تحويلها إلى `PlanDay` (تعيد قائمة فارغة بأمان بدل كائنات بحقول null).
- `ai/MealAnalysisEngine.kt` (`CorrectionStore.all`): تجاهل مدخلات التصحيحات القديمة/التالفة التي لا تحتوي `dishNorm`/`entries`/`count`.

### ج) الإصدار ونصوص الواجهة
- `app/build.gradle.kts`: `versionCode = 3` و`versionName = "1.0.1"`.
- استبدال كل نصوص الإصدار الثابتة `1.0.0` بنصوص ديناميكية من `BuildConfig.VERSION_NAME` في:
  `SplashScreen.kt`، `HomeScreen.kt`، `MoreScreen.kt`، `SettingsScreen.kt`، `AboutScreen.kt`، `AboutInfoScreens.kt`، `ReportsScreen.kt`، و`BackupManager.kt` (قيمة `appVersion` في النسخة الاحتياطية).
- تحديث تاريخ «آخر تحديث» في صفحتي الخصوصية داخل التطبيق إلى 28 ديسمبر 2026.

## 4) البناء والاختبارات
- `.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --console=plain` ← **BUILD SUCCESSFUL in 7m 17s**.
- اختبارات الوحدة: **269/269 في 33 فئة** (0 فشل، 0 أخطاء، 0 تخطّي).
- APK Debug: 248,691,135 بايت.
- APK Release: **214,830,803 بايت** (28 ديسمبر 2026 18:16:57) — SHA-256:
  `07d5b5ef9970e9052c187f0a5fe41c8134ee4a9c4506abd95999e277a1bfff37`.
- `apksigner verify`: `Verifies` — APK Signature Scheme v2: true — شهادة SHA-256:
  `37ac798436e39dc96c7389d5a6e54ac04fb5d95c3f548e1fb813af1a23bebb2b`.
- `aapt2 dump badging`: `package: name='me.rn0x.qiwam' versionCode='3' versionName='1.0.1'` — `targetSdkVersion 36` — `native-code: arm64-v8a, x86_64`.
- فحص `mapping.txt` بعد الإصلاح: `PlanDay` و`PlanItem` و`WorkoutPlan` (بحقولها الأصلية) و`DietPlan`/`DayPlan` و`BackupPayload` و`AnalyzedMealItem` و`WhisperBridge` و`TrainingCatalog$*` كلها محفوظة بأسمائها الأصلية.
- النسخة الجاهزة محلياً: `dist/qiwam-1.0.1.apk` + `dist/qiwam-1.0.1.apk.sha256` (لم تُستبدل `qiwam-1.0.0.apk`).

## 5) التحقق الفعلي على الأجهزة (0 FATAL)
### أ) الهاتف `733a49a8` (Android 16 — بيانات المستخدم القديمة محفوظة)
- تثبيت APK الإصدار النهائي فوق نسخة 1.0.0 بنجاح (`Success`)، `versionCode=3` / `versionName=1.0.1`.
- إقلاع بارد: `TotalTime=251ms`، بقاء التطبيق يعمل 8+ ثوانٍ بلا أي انهيار، `logcat -b crash` **فارغ**.
- الرئيسية ظهرت لصاحب البيانات «ابو عطيه» — لقطة: `docs/benchmarks/phase56_phone_home_after_fix.png`.
- فحص مسارات إضافية على الهاتف (إقلاع بارد لكل مسار عبر `--es route`): `diet_plan` ← «خطتي الغذائية الذكية»، `reports` ← «التقارير الاحترافية»، `models` ← «مركز النماذج المحلية»، `settings` ← «الإعدادات»، `about` ← «عن قِوام»، `barcode` ← «ماسح المنتجات الغذائية»، `meal_history` ← «سجل الوجبات» — كلها فُتحت دون أي انهيار (`logcat -b crash` فارغ).

### ب) المحاكي `emulator-5554` (Android 15 / API 35 — AVD `saudi_api35`)
- لاختبار شامل على بيانات موجودة مع نفس APK الإصدار المقلّم: أُعيد توقيع نفس الملف مؤقتاً بمفتاح debug للاختبار فقط وثُبّت فوق نسخة debug السابقة مع الحفاظ على بياناتها (الملف المنشور في `dist/` بقي بتوقيع release الأصلي).
- **الرئيسية بعد التمرير:** ظهرت بطاقة «تمرين اليوم المقترح — برنامج المنزل بدون أجهزة — 3 أيام — القرفصاء بوزن الجسم • تمرين الضغط • الطعن الأمامي المتحرك بوزن الجسم • جسر الأرداف» وبطاقة «خطة اليوم الغذائية — الفطور 536 • الغداء 499 • العشاء 433 • وجبة خفيفة 386 — إجمالي 1,854 سعرة • 120 غ بروتين» — أي أن `PlanDay` و`DietPlan` قُرئا بشكل صحيح من JSON في نسخة release؛ **لا انهيار**.
- **التدفقات المختبرة (uiautomator + لمس + تمرير):**
  - التغذية ← الخطة الغذائية (7 أيام، ملخص اليوم، 1,854 سعرة) — سليمة.
  - التدريب ← 177 تمريناً، 8 برامج، 16 عضلة، 21 أداة، 39 مصطلحاً (يثبت نجاح كتالوج التدريب JSON في release).
  - المدرب الذكي ← إرسال «اقترح وجبة» ← استجابة من قاعدة المعرفة باقتراح عشاء ~535 سعرة (يثبت نجاح NutritionDb/KnowledgeBase/history).
  - تقدّمي، المزيد، مركز النماذج المحلية، الإعدادات — سليمة.
  - التقارير ← توليد PDF = 132 كيلوبايت بنجاح.
  - ماسح المنتجات ← مكتبة 518,251 منتجاً تعمل دون إنترنت.
  - إضافة وجبة بالوصف النصي ← «رز 30 جرام دجاج مشوي 100 جرام» ← 204 سعرة/32غ بروتين ← حفظ في اليوميات ← سجل الوجبات يعرض الوجبة ← فتح التفاصيل يعرض المكوّنين (يثبت `AnalyzedMealItemsCodec` encode/decode في release).
  - الإعدادات ← تصدير نسخة احتياطية: حُفظ `qiwam_backup_2026-12-28.json` (211,054 بايت) بمفاتيح مقروءة (`format=qiwam-backup`, `version=1`, `profile`, `workoutPlans`/`daysJson`, `dietPlan`, …) ← استرجاع نفس الملف بنجاح وعادت البيانات (يثبت `BackupPayload` Gson في release).
  - «عن قِوام» يعرض «الإصدار 1.0.1» — لقطة: `docs/benchmarks/phase56_about_emulator.png`.
- **اختبار جهاز نظيف:** بعد `pm clear` على المحاكي، إقلاع نسخة 1.0.1 من الصفر عرض شاشة الاستقبال «أهلاً بك في قِوام» كاملة دون انهيار — لقطة: `docs/benchmarks/phase56_fresh_welcome_emulator.png`.
- `logcat -b crash` بقي **فارغاً** بعد جميع الخطوات.

## 6) الملفات المعدّلة/الجديدة
- `app/proguard-rules.pro` (قواعد R8/Gson/JNI)
- `app/build.gradle.kts` (versionCode 3 / versionName 1.0.1)
- `app/src/main/java/me/rn0x/qiwam/data/local/SeedLoader.kt` (نسخة البذر 3)
- `app/src/main/java/me/rn0x/qiwam/data/repository/QiwamRepository.kt` (فلترة PlanDay القديمة)
- `app/src/main/java/me/rn0x/qiwam/ai/MealAnalysisEngine.kt` (فلترة CorrectionStore القديمة)
- `app/src/main/java/me/rn0x/qiwam/data/backup/BackupManager.kt` (appVersion من BuildConfig)
- `app/src/main/java/me/rn0x/qiwam/ui/screens/{SplashScreen,HomeScreen,MoreScreen,SettingsScreen,AboutScreen,AboutInfoScreens,ReportsScreen}.kt` (نص الإصدار الديناميكي)
- `dist/qiwam-1.0.1.apk`، `dist/qiwam-1.0.1.apk.sha256` (جديد)
- `docs/benchmarks/phase56_*` (5 ملفات أدلة)
- `docs/handoffs/PHASE-56.md` (هذا الملف)، `Plan.md`، `docs/TESTING.md` (قسم 33)

## 7) النشر والرفع — تم (28 ديسمبر 2026)
1. **رفع التغييرات إلى GitHub:** دُفعت كوميتات `main` إلى `origin` (`490a02c` الإصلاح + `1770b2c` تحديث README والموقع إلى 1.0.1).
2. **نشر GitHub Release v1.0.1:** `https://github.com/rn0x/qiwam/releases/tag/v1.0.1` — منشور كأحدث إصدار (`releases/latest` يحوّل إليه) ومستهدف على كوميت `1770b2c`:
   - `qiwam-1.0.1.apk` — 214,830,803 بايت — SHA-256 `07d5b5ef9970e9052c187f0a5fe41c8134ee4a9c4506abd95999e277a1bfff37` (GitHub digest مطابق).
   - `qiwam-1.0.1.apk.sha256` — 64 بايت.
   - تحقق عام دون مصادقة: `HEAD` للـAPK = 200 و`Content-Length` = 214,830,803؛ وملف البصمة العام مطابق.
   - سير عمل GitHub Pages نجح بعد الدفع وظهر الإصدار 1.0.1 والبصمة الجديدة على `https://qiwam.i8x.net/`.
3. **AAB الإنتاج (جاهز للرفع على Google Play):**
   - `dist/qiwam-1.0.1.aab` (نسخة من `app/build/outputs/bundle/release/app-release.aab`) + `dist/qiwam-1.0.1.aab.sha256`.
   - الحجم 3,840,804,248 بايت — SHA-256 `787cf6bcbc57019ab419189d4f9ade61aa02da1dd7da23108c8974893367ad2b`.
   - `versionCode 3` / `versionName 1.0.1` — موقّع بمفتاح الإصدار (`jarsigner -verify`: `jar verified`) — يتضمن `base` + 5 حزم Play Asset Delivery — خالٍ من `build.json`/`qiwam.keystore`.
   - **المتبقي على المالك:** رفع `qiwam-1.0.1.aab` في Play Console (المسار: الإنتاج → إنشاء إصدار جديد) مع ملاحظات الإصدار من `store/play/listing-ar.md` القسم 3.1.
4. **للمستقبل:** الالتزام بقواعد keep عند إضافة أي نموذج يُقرأ/يُكتب بـ Gson أو عبر JNI، واختبار APK الإصدار (لا debug فقط) قبل النشر.
