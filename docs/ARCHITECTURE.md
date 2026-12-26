# معمارية «قِوام» — المراحل 23–35 (24 ديسمبر 2026)

> تطبيق أندرويد أصلي: Kotlin 2.2.0 + Jetpack Compose (BOM 2025.06.01) + Room 2.7.2 (KAPT) + DataStore + WorkManager + CameraX 1.4.1 + ZXing 3.5.4 + Coil + ONNX Runtime Android 1.32.0 + SnakeYAML 2.2 + JNI (llama.cpp b13435 + libmtmd). الحزمة `me.rn0x.qiwam`. عربي فقط وRTL كامل. يعمل دون إنترنت بعد إعداد أول واحد.

## 1) هيكل الكود

```
app/src/main/java/me/rn0x/qiwam/
├── QiwamApp.kt / MainActivity.kt      نقطة الدخول، RTL، الثيم، التنقل
├── core/
│   ├── AppContainer.kt                حاوية التبعيات: NutritionDb, ModelDownloadManager, MealAnalysisEngine
│   ├── brand/                         الشعار 3.0 (Canvas/Vector/Adaptive)
│   └── util/                          Format, ImageStore, ArabicDates, ShareUtils
├── data/
│   ├── nutrition/                    MealTablesCatalog (تحميل meal_tables.json من assets مرة واحدة)
│   ├── local/                         Room Entities/DAO/Database/SeedLoader (foods = المخصصة فقط، exercises, plans, products, diaries…)
│   ├── preferences/                   PreferencesManager (DataStore): onboardingDone, setupCompleted, setupSkipped, wifiOnlyDownloads…
│   ├── backup/                        BackupManager (JSON + صور Base64)
│   └── repository/                    QiwamRepository (المصدر الوحيد للحقيقة لليوميات والملف والخطط)
├── domain/
│   ├── ai/
│   │   ├── ArabicText.kt              تطبيع عربي حتمي (تشكيل/تطويل/همزات/ة/ى/أرقام/ال)
│   │   ├── NutritionDb.kt             قاعدة الغذاء الموحّدة v3 (9,038 عنصراً: en/ar/مرادفات/قيم/حقول الخطة/mealRole/dishStyle/sideRole) + فهارس alias/token
│   │   ├── FoodMatcher.kt             L3: مطابقة مباشرة/مرادفات/رموز + أولوية المنسّق + تسامح جمع/مفرد إنجليزي
│   │   ├── SegClasses.kt              أصناف FoodSeg103 الـ104 (اسم عربي/استعلام/وزن كثافة)
│   │   ├── QuantityEstimator.kt       L4: الوحدة×العدد → غرامات + سقوف + دمج مساحات التقسيم + تقدير المكوّنات المحتملة غير المرئية
│   │   ├── IngredientPolicy.kt        استبعاد الأدوات/الحشو + فصل الإضافات الخالصة عن المكوّنات الظاهرة + قائمة h المسموحة + سقوف
│   │   ├── DishNames.kt               FoodDisplayNames: أسماء عربية قصيرة + عنوان وصفي حتمي من المكوّنات (اختياري)
│   │   ├── PortionEstimator.kt        عمليات الوجبة المحلية (إعادة تحجيم/إضافة/حذف) + MealEstimate/EstimatedIngredient
│   │   └── IngredientLibrary.kt       بحث المكتبة الموحّدة (9,038 + المخصصة) بتصنيفات 12 نوعاً بلا تكرار أسماء
│   ├── nutrition/                     MealTables (نماذج الجداول: أهداف/جداول/تشكيلات/وجبات/مكوّنات/قيم + toDiaryEntry)، DietPlanner (على NutritionFood + المخصصة، قوالب + تحقق أفكار + توليد هجين)، HybridPlanAdvisor (مطالبة/تحليل/مطابقة/تحقق بدون نموذج)، NutritionCalculator
│   ├── nutrition/ body/ gamification/ model/   حسابات التغذية، الخطط، التحليلات، الإنجازات
├── ai/
│   ├── VlmTier.kt                     نموذج واحد: AnalysisModel.GEMMA4 + كتالوج Gemma 4 E2B (ملفان GGUF) + DeviceAdvisor (6GB+)
│   ├── ModelManifest.kt               مانيفست unified (r5): مشترك=FoodSeg103 المدمج + نموذج=Gemma llm/mmproj
│   ├── ModelDownloadManager.kt        تنزيل Range/استئناف + SHA-256 + Wi-Fi فقط + تجهيز FoodSeg من assets + حذف آثار النظام القديم
│   ├── VlmBridge.kt                   جسر JNI لـ llama.cpp b13435 + libmtmd (bridge 2.2: analyze رؤية + generate نصي + generateChat بأخذ عينات)
│   ├── GemmaMealSuggester.kt          توليد أفكار الوجبات نصياً لكل نوع وجبة عبر VlmBridge.generate (تقدم/إلغاء)
│   ├── SmartVlmAnalyzer.kt            L1: مطالبة Gemma + مخطط {f,d,v,h} + محلّل JSON + إعادة محاولة واحدة + إدخال 640px/280 توكن
│   ├── FoodSegAnalyzer.kt             L2: ONNX Runtime Android لأقنعة FoodSeg103 int8 + نسب المساحات والصناديق
│   ├── ImageAuthenticityChecker.kt    L0-ب: رفض الرسومات/الصور الاصطناعية قبل النماذج
│   ├── ImageQualityChecker.kt         L0: تباين لابلاسيان + إضاءة + دقة
│   ├── MealAnalysisEngine.kt          المنسّق L0–L6: Gemma → FoodSeg → مطابقة → تقدير كمية → حساب من القاعدة → تقرير + ذاكرة تصحيحات
│   ├── MealAnalysisContract.kt        عقد JSON النهائي + MealReportMath (مجموع/نطاق 90%)
│   ├── KnowledgeBase.kt               RAG عربي خفيف (92 موضوعاً: 31 غذائي + 61 رياضي) + تطبيع وتوحيد
│   ├── CoachDataContext.kt            بطاقة المستخدم الكاملة (ملف/خطة/يوم/سجل/قياسات) + استرجاع (غذاء/عضلة/تمرين/برنامج/مصطلح/إحماء/نصيحة)
│   └── GemmaCoach.kt                  المنسّق الهجين: تفكير داخلي ← رد Gemma عربي، تنظيف، سلامة، ورجوع حتمي لـ CoachEngine
├── services/                          ModelDownloadService (تنزيل أمامي) + تذكيرات/خطوات/Health Connect
├── reports/                           PdfReportGenerator, ShareCardGenerator (بطاقات المشاركة)، DietPlanCardGenerator (بطاقة يوم مستقلة PNG 1080×1080 بأيقونات الماكروز)
└── ui/
    ├── QiwamViewModel.kt              analysisState, hybridPlanState (تقدّم/تقرير التحسين)، shareCard، setupState + أفعال التطبيق
    ├── screens/                       Splash/Onboarding/FirstRunSetup/Models/MealScan/Settings/Home/Nutrition (مُعاد تصميمها: بطاقة يوم زمردية + بوابة الجداول)/MealTables (جداول التغذية المحسوبة)/…
    └── components/ theme/             مكوّنات التصميم والهوية (Tajawal، زمردي/ليموني)
```

## 2) تدفّق البيانات

```
UI → QiwamViewModel → ModelDownloadManager (تنزيل Gemma 4 E2B + تجهيز FoodSeg103)
                     → MealAnalysisEngine → L0 جودة/أصالة
                                          → L1 Gemma 4 E2B (JNI) → {f,d,v,h}
                                          → L2 FoodSeg103 ONNX → مناطق + نسب مساحة
                                          → L3 FoodMatcher → عناصر قاعدة الغذاء
                                          → L4 QuantityEstimator → غرامات + hidden
                                          → L5 NutritionDb.facts → سعرات/ماكروز
                                          → L6 MealAnalysisReport + MealEstimate
```

`AppContainer.start()` يزرع Room، يهيّئ مدير التنزيل، ويسخّن `NutritionDb` على `Dispatchers.IO`.

### تدفّق الخطة الهجينة وتصدير الصورة (المرحلة 25)

```
UI (DietPlanScreen) → QiwamViewModel.improveDietPlanWithGemma()
  → DietPlanner.allowedFoods(request) → HybridPlanAdvisor.buildPrompt(type) لكل نوع وجبة (فطور/غداء/عشاء/سناك)
  → GemmaMealSuggester.suggest (Dispatchers.Default) → VlmBridge.generate → JNI nativeGenerate (Gemma 4 E2B نصياً، GBNF {meals:[[أسماء]]})
  → HybridPlanAdvisor.parseIdeas → resolveAll (مطابقة حتمية مع المسموح + DietPlanner.validateIdea للترابط) → HybridResolution
  → DietPlanner.generateHybrid (أفكار مقبولة أولاً + إكمال حتمي + معايرة يوم + تعويض) → DietPlan → Room
  عند غياب النموذج/فشله: rebuildDietPlan(p) حتمي كامل مع رسالة عربية.

UI (زر تصدير صورة اليوم) → QiwamViewModel.exportDietPlanImage(dayIndex) → DietPlanCardGenerator.createDayCard (Canvas محلي، PNG 1080×1080 بأيقونات الماكروز)
  → ShareCardUi → SharePreviewDialog (معاينة مصغّرة + مشاركة FileProvider).
```



### تدفّق جداول التغذية المحسوبة (المرحلة 35)

```
NutritionScreen (بطاقة «جداول تغذية محسوبة») → Routes.MEAL_TABLES → MealTablesScreen
  → MealTablesData (AppContainer.mealTables ← MealTablesCatalog.load ← assets/data/nutrition/meal_tables.json)
  → اختيار الهدف (3) × مستوى السعرات (5) × التشكيلة (3) → بطاقات الوجبات (صور طعام حقيقية مربعة من assets/data/nutrition/meals/*.webp)
  → «أضف ليومياتي» → QiwamViewModel.addMealTableMealToDiary → MealTableMeal.toDiaryEntry → MealEntry(source="table") → Room
  → «أضف التشكيلة كاملة» → addMealTableVariationToDiary → 4 MealEntry (فطور/غداء/عشاء/سناك) → Room
```

بيانات الجداول تُولَّد مسبقاً في `tools/meal_tables/generate_meal_tables.py` من `ingredients.json` (USDA SR Legacy، 64 مكوّناً)؛
تُضبط الحصص آلياً لمطابقة السعرات ونِسب الهدف ثم تُحسب كل القيم تراكمياً من المكوّنات. الصور صور فوتوغرافية حقيقية تُبنى بـ
`tools/meal_tables/build_meal_photos.py` من `meal_photos_sources.json` (26 صورة Wikimedia Commons برخص CC0/CC BY/CC BY-SA +
صورة FoodiesFeed CC0) وتُحفظ WebP مربعة 512×512 بلا شفافية. لا اتصال شبكي ولا تعديل على مخطط Room (`user_version=3`).


### تدفّق احتياج الماء والبروتين (المرحلة 36)

```
UserProfile (وزن/طول/نشاط/هدف)
  → referenceWeightKg = الوزن الفعلي (BMI < 30) أو IBW + 0.4×(الوزن − IBW) عند BMI ≥ 30
  → baselineWaterMl = 30–35 مل/كغ × الوزن المرجعي (حد 1500–4000) + 450 مل/30 دقيقة تمرين (حد 1500)
  → proteinG = (Lose 1.5 / Maintain 1.2 / Gain 1.8 غ/كغ) × الوزن المرجعي (سقف 35% من السعرات، حد 40 غ)
  → fatG = 27% من السعرات مع حد أدنى 0.7 غ/كغ مرجعي → balanceCarbsAndFat يحترم الحد ويطابق السعرات (±2)
```

### تدفّق واجهة الصفحة الرئيسية (المرحلة 36)

```
HomeScreen → TintedCard (تدرّج لوني + حد + دائرة زخرفية) لكل قسم
  → HeroCard زمردي (هالة حلقة + لوحة ماكروز زجاجية) → QuickAction ×3 متساوية 96dp → TintedCard للخطوات/الماء (IntrinsicSize.Max) → رحلة الوزن → تمرين اليوم → خطة اليوم → مدرب زمردي متدرّج → التحفيز الذهبي
```

## 3) محركات الذكاء المحلي

| المحرك | الملفات/الواجهة | التفصيل |
|---|---|---|
| فهم الصورة L1 | `SmartVlmAnalyzer` + `VlmBridge` + JNI bridge 2.1 | **Gemma 4 E2B QAT Q4_0** (3.35GB) + mmproj Q8_0 (0.56GB) Apache-2.0؛ JSON `{f,d,v,h}` بقواعد GBNF تفرض ≤8 مكوّنات مرئية و≤4 محتملة غير مرئية بدون غرامات/سعرات؛ تنسيق Gemma يدوي في C++ |
| تقسيم المناطق L2 | `FoodSegAnalyzer` + `assets/models/foodseg_deeplab_r50_int8.onnx` | FoodSeg103 DeepLabV3+ ResNet50 (MIT) int8 27.5MB؛ مدخل 320×320 ومخرج 160×160×104؛ إخفاقه لا يعطّل التحليل |
| قاعدة الغذاء + المطابقة L3 | `NutritionDb` + `FoodMatcher` | 9,038 عنصراً مدمجاً (v3) من USDA/CoFID/AFCD/WAFCT/Egyptian/SFDA/OFF + منسّق؛ حقول خطة/مدرب مشتقة؛ مطابقة مباشرة/رموز بدون embedding أو إنترنت |
| تقدير الكمية L4 | `QuantityEstimator` | وحدات×عدد + سقوف + دمج مساحات التقسيم (α=0.30 مع الحفاظ على الكتلة) + كميات صغيرة للإضافات المحتملة حسب النوع والثقة |
| الحساب L5/L6 | `MealAnalysisEngine` + `MealReportMath` | الحساب من `NutritionDb` فقط؛ نطاق 90%؛ عنوان وصفي اختياري؛ ذاكرة تصحيحات محلية |
| إدارة النماذج | `ModelDownloadManager` + `ModelManifest` + `ModelDownloadService` | تنزيل Gemma 4 E2B مرة واحدة إلى `smart_models/gemma4/`؛ FoodSeg المدمج يُنسخ إلى `smart_models/shared/` بالتحقق من SHA-256؛ حذف تلقائي لآثار النظام القديم (light/strong/pro/e5/food101/caloriek)؛ لا حذف للملفات المكتملة |
| المدرب الذكي | `CoachEngine` + `CoachDataContext` + `GemmaCoach` + `KnowledgeBase` | 4 وكلاء متخصصين + 92 موضوعاً + بطاقة المستخدم الكاملة + Gemma 4 E2B (تفكير عميق ← رد) مع رجوع حتمي |
| الوجبة اليدوية | `PortionEstimator` + `IngredientLibrary` | قاعدة الغذاء الموحّدة (9,038 عنصراً + المخصصة) + مكوّن مخصص + صورة اختيارية |
| مولّد الخطة والمدرب | `DietPlanner` + `CoachEngine`/`CoachSnapshot` | 2,476 عنصراً صالحاً للخطة من نفس القاعدة؛ **قوالب وجبات مترابطة** (فطور/غداء/عشاء/سناك) وفق mealRole/dishStyle/sideRole، حساسيات/حالات صحية/ميزانية/هدف/مفضلات، سقوف حصص وتعويض طاقة؛ لا `foods.json` |
| الخطة الهجينة (اختيارية) | `HybridPlanAdvisor` + `GemmaMealSuggester` + `Gemma 4 E2B` (نصي) + `DietPlanner.generateHybrid` | طلب مستقل لكل وجبة يعيد أسماء فقط ضمن GBNF من كتالوج أطعمة مسموحة فعلاً؛ مطابقة حتمية ورفض أي اسم غير مطابق/غير مسموح؛ تحقق ترابط عبر قوالب `DietPlanner`؛ السعرات والماكروز من القاعدة فقط؛ إكمال/رجوع حتمي كامل عند الفشل |
| تصدير صورة اليوم | `DietPlanCardGenerator` + `SharePreviewDialog` | بطاقة مستقلة لليوم المحدد فقط PNG 1080×1080 (تمتد تلقائياً عند الحاجة): هوية قِوام + شرائح السياق + 4 بطاقات ماكروز بأيقونات (سعرات/بروتين/كارب/دهون) + وجبات اليوم ومكوّناتها + تذييل إرشادي؛ معاينة ومشاركة محلية |

## 4) التخزين والصلاحيات والذاكرة

- **Room**: جدول `foods` مخصص فقط للأطعمة المخصصة (`isCustom=1`)؛ `SeedLoader` يحذف أي عناصر مدمجة قديمة (`isCustom=0`)، و`BackupManager` يُصدّر/يستورد المخصصة فقط. **Room** لليوميات والملف والتمارين والمنتجات؛ **DataStore** للإعدادات؛ **ملفات التطبيق**: `externalFilesDir/smart_models/{gemma4,shared}` للنماذج (لا GGUF داخل APK)، `cacheDir` لصور VLM المؤقتة، `filesDir` للصور والتقارير.
- **الصلاحيات:** INTERNET/ACCESS_NETWORK_STATE (تنزيل النماذج فقط)، POST_NOTIFICATIONS، CAMERA، ACTIVITY_RECOGNITION، FOREGROUND_SERVICE + DATA_SYNC، HEALTH، RECEIVE_BOOT_COMPLETED، VIBRATE، READ_STEPS. لا تُستخدم الشبكة وقت التحليل.
- **الذاكرة:** جلسة ONNX Runtime واحدة للتقسيم تُغلق عبر `close()`، إعادة تدوير كل Bitmap وسيط، لا Context في كائنات طويلة العمر، عمليات القرص/التنزيل على `Dispatchers.IO`، ومخرجات VLM/ONNX لا تحتفظ بصور كاملة.
- **الخصوصية:** لا حسابات ولا تتبّع؛ الصور والتحليل على الجهاز فقط؛ HTTPS لتنزيل النماذج.

## 5) التوسّع

- إضافة نموذج: سجل في `assets/data/model_manifest.json` + معالج `kind` في `ModelDownloadManager`/المحرك.
- إضافة أطعمة: وسّع `tools/nutritiondb` ثم أعد البناء (`build_nutrition_db.py` → `translate_heads.py` → `finalize_db.py`).
- إضافة شاشة: مسار في `Routes` و`NavHost` في `MainActivity.kt`.
- إضافة جدول/وصفة تغذية: عدّل `tools/meal_tables/generate_meal_tables.py` وأعد تشغيله؛ الصور الحقيقية تُبنى بـ`tools/meal_tables/build_meal_photos.py`.
## تحديث المعمارية — المراحل 41–44: نظام إضافة الوجبات (نص/صوت/Gemma هجين/خطة/جداول) (25 ديسمبر 2026)
- **`domain/ai/MealTextParser.kt`:** محلّل وصف الوجبة العربي الحتمي (خالص JVM): تقطيع/تطبيع → عناصر كمية (رقم+وحدة أو وحدة أو عدد) → إسناد للعبارات الغذائية → مطابقة (`PREFERRED_IDS` + `IngredientLibrary.search` + `FoodMatcher`) → وزن (`QuantityEstimator` أو غرام صريح) → قيم من `NutritionFood.facts()` فقط. يُرجع `ParsedMeal(items, unmatched, mealTypeHint)`.
- **`ai/GemmaMealTextAdvisor.kt`:** طبقة توليدية نصية عبر `VlmBridge.generate` بقواعد GBNF (`{"items":[[name,value,unit]]}`) بلا سعرات؛ الناتج يُتحقق حتمياً عبر `MealTextParser` (نفس عقد التوليد-ثم-التحقق في `HybridPlanAdvisor`).
- **`ai/WhisperBridge.kt` + `tools/whisper_android/`:** جسر JNI إلى whisper.cpp v1.9.6 (مكتبات `qiwam_whisper` و`qiwam_whisper_dotprod` arm64 + x86_64). `ai/SpeechModelManager.kt` ينزّل `ggml-small-q5_1.bin` إلى `smart_models/whisper/` ويتحقق SHA-256؛ `ai/VoiceRecorder.kt` (AudioRecord 16kHz)؛ `ai/WavPcm.kt`. التوصية: **4 خيوط كحد أقصى** للمعالجات غير المتجانسة.
- **`AppContainer`:** `speechModelManager`، `gemmaMealTextAdvisor` (إلى جانب `modelDownloadManager`، `analysisEngine`، `gemmaMealSuggester`).
- **`QiwamViewModel`:** `analyzeMealText` / `refineMealTextWithGemma` / `verifyGemmaSuggestion` / `analysisFromParsed` / `lastMealText` / `textRefineState`؛ الصوت: `startVoiceRecording/stopVoiceRecording/transcribeWithWhisper/cancelVoice`؛ الخطة: `addDietMealToDiary`؛ `prepareAddMeal/consumePendingAddMeal`.
- **الشاشات:** `MealScanScreen` = «إضافة وجبة» (بطاقة `TextMealEntryCard` + `QuickAddLinks` + نتيجة موحّدة + `TextRefineNotice`)؛ `DietPlanScreen` زر إضافة وجبة فردية؛ `NutritionScreen`/`FoodPickerSheet`/`HomeScreen`/`MoreScreen` نقاط دخول موحّدة.
- **الأذونات:** `RECORD_AUDIO` (طلب سياقي عبر `RequestPermission`؛ الرفض يبقي الإدخال النصي).
- **QA (debug فقط):** `DebugVoiceActivity` (تشغيل Whisper/Gemma على WAV تجريبي وكتابة النتيجة في `files/`) و`DebugAddMealActivity` (لقطات شاشة الإضافة/النتيجة دون لمس بيانات المستخدم). أصل الاختبار `app/src/debug/assets/voice_test_ar.wav`.

## تحديث المعمارية — المرحلة 45: صفحة «تقدّمي» والخطوات والإشعار الدائم (25 ديسمبر 2026)
- **المجال:** `domain/body/ActivityGoals.kt` (خالص JVM): `ActivityGoals` (هدف الخطوات 1,000–50,000، `goalCalories`، `goalDistanceKm`، `goalMinutes`، `stepsForCalories`، `minutesForCalories`)، `DayActivityPoint`، `ActivityPeriodSummary`، `ActivityInsights` (`pointFor`، `series`، `history`، `summarize`، `goalStreak`، `periodDeltaPercent`، `sourceLabel`).
- **التخزين:** `PreferencesManager`: `stepGoal` (DataStore) + `stepsTrackingEnabled` افتراضي true. لا تغيير في مخطط Room (`activity_daily` كما هو، `user_version=3`).
- **الخدمة:** `StepCounterService` (FGS `health`) — حفظ آخر قراءة حساس في `qiwam_steps_state` SharedPreferences، دفعات كتابة عبر `writeMutex` + `syncAndPublish`، إشعار RemoteViews يتحدّث بكبح 1.5 ثانية، فحص كل 30 ثانية (`tick`) يتضمّن `activeNotifications` لاكتشاف اختفاء الإشعار، إيقاف آمن واحترام تفضيل المستخدم عند إعادة تشغيل النظام. `StepNotificationDismissReceiver` (غير مُصدَّر) يعيد نشر الإشعار عند `deleteIntent`.
- **الإشعارات:** `NotificationHelper`: `ActivityNotificationData`، `buildActivityCustomViews` (RemoteViews مطوي/موسّع)، `customViewsAllowed` (تحقق من قائمة فئات RemoteViews المسموحة + رجوع BigText)، `updateActivityNotification`، `notificationsEnabled`، `ACTION_ACTIVITY_DISMISSED`.
- **الواجهة:** `ui/components/ActivityComponents.kt` (`InteractiveBarChart` مع `detectTapGestures` وتنشيط بالحركة)؛ `ui/screens/ProgressSections.kt` (بطاقات نشاط/هدف/تحليلات/سجل/تتبع/مشي يدوي/نافذة هدف) و`ProgressScreen.kt` (تنسيق كامل مع الصلاحيات والإفصاح البارز وعارض الصور)؛ `AchievementsScreen.kt` (فلاتر وتصميم جديد)؛ `HomeScreen.kt` (شريط نشاط داخل البطاقة العلوية).
- **التنقّل:** `MainActivity`: `routeRequest` StateFlow + `routeFromIntent` يتعامل مع `route` في `onCreate`/`onNewIntent` ويفتح `progress/achievements/reports/...` (يُستخدم من الإشعار الدائم ومن اختبار adb).
- **الاختبارات:** `ActivityGoalsTest` (16)؛ `verify-model.ps1` موسّع؛ Debug: `DebugProgressPreviewActivity` (أوضاع cards/notif/dismiss/drop + أقسام hero/goal/charts/log/tools/denied).

## تحديث المعمارية — المرحلة 46: دقة عدّ الخطوات (25 ديسمبر 2026)
- `domain/body/StepPedometer.kt`: عدّاد مشي خالص JVM (مرشّح جاذبية α=0.10، عتبة تكيّفية 0.85–2.2 م/ث² عند ~55% من الذروة، هيستيريسيس 0.35، حدّ 260 مللي، تجاهل NaN/Inf) — يُختبر في `StepPedometerTest`.
- `services/StepCounterService.kt`: اختيار المصدر `TYPE_STEP_COUNTER` → `TYPE_STEP_DETECTOR` → `StepPedometer` على مقياس التسارع؛ جدولة `rolloverRunnable` بعد منتصف الليل بـ 750 مللي (`scheduleMidnightRollover`/`onMidnightRollover`)؛ السجل `source=...registered=...`.
- `ui/QiwamViewModel.kt`: `autoSyncHealthConnect(force)` — قراءة خطوات اليوم من Health Connect عند العودة (≥15 ث) وكل دقيقتين، واستبدال القيمة فقط إن كانت أكبر (`importHealthSteps`) ثم تحديث الإشعار.
- `ui/screens/ProgressSections.kt` + `ProgressScreen.kt`: معامل `usingHardwareStepSensor` يحدّده وجود `TYPE_STEP_COUNTER`، وعرض سطر جودة المصدر داخل بطاقة التتبع.

## تحديث المعمارية — المرحلة 47: الصفحات الذكية + الشريط الموحّد الثابت (26 ديسمبر 2026)
- `ai/LocalModelGuide.kt`: `LocalModelGuide` (بيانات وصفية) + `LocalModelCatalog` (GEMMA بمكوّني `vlm_llm`/`vlm_mmproj`، FOODSEG `segmentation`، WHISPER خارج المانيفست، `alwaysAvailableAr`، `byKind/byId`) — خالص JVM، يُختبر في `LocalModelGuideTest`.
- `ai/ModelDownloadManager.kt`: `retryBundled()` لإعادة تجهيز النموذج المدمج عند الفشل؛ `QiwamViewModel.retryBundledModels()`.
- `data/preferences/PreferencesManager.kt`: `AppSettings.showSplash` (افتراضي true) + `setShowSplash` + الحفظ/الاستعادة؛ `QiwamViewModel.setShowSplash`؛ `QiwamRoot` يحترم الإخفاء.
- `ui/screens/ModelsScreen.kt`: ثلاث بطاقات نماذج (Gemma بوحدتين مجمّعتين + تقدّم/سرعة/ETA/إيقاف/متابعة/إعادة محاولة، FoodSeg103 المدمج، Whisper بحالة `speechModelState`)، بطاقة جاهزية علوية، إعدادات Wi-Fi والمساحة، والمزايا الدائمة.
- `ui/screens/SettingsScreen.kt`: أقسام برؤوس `SettingsHeader`، Hero للملف الشخصي (`ProfileHeroStat`/`ProfileGlassChip`)، `ThemeTile` بمعاينة ألوان، بطاقات تذكير `ReminderCard` (حركة `AnimatedVisibility`، مفتاح بلون النوع) + `TimeField`/`SingleTimeRow` + شرائح التكرار + ملخص يومي، ونافذة `ProfileEditDialog` برأس متدرّج و`SelectChip`/`SelectPill`/`SelectableGoalRow` (تلوين `animateColorAsState`) وتذييل ثابت. لا تعرض أي قائمة ملفات نماذج (ملخص + رابط المركز).
- `ui/screens/MoreScreen.kt`: `MoreSection` + `MoreToolRow` + شريط إحصاءات (نقاط/سلسلة/خطوات اليوم) + مدخل جداول الوجبات.
- `ui/screens/AboutScreen.kt` + `AboutInfoScreens.kt`: أرقام حقيقية، شبكة مزايا، مبادئ، `PrivacyPolicyScreen`، `LicensesScreen`، ودعم صغير (بدون «مالك التطبيق»).
- `ui/components/Components.kt`: `QiwamTextField(leadingIcon)` + `BottomNavPadding()` = 92dp + ارتفاع أزرار النظام (موحّدة لكل القوائم الفرعية).
- `MainActivity.kt`: `activeTabRoute` (إضاءة تبويب الأب لكل صفحة فرعية)؛ `NavHost` بملء الشاشة (المحتوى خلف الشريط)؛ طبقة سفلية موحّدة: تدرّج `systemNavBottom + 128dp` خلف أزرار النظام (خلفية صلبة) + حاوية `windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))` تحمل الشريط (وتدرّجاً إضافياً عند ظهور `imeVisible` فوق لوحة المفاتيح)؛ مسارات adb الجديدة `models/settings/settings_edit/about/privacy/licenses`؛ `FirstRunSetupScreen` (وضع المسار) و`CoachScreen` و`WorkoutSessionScreen`/`ExerciseDetailScreen` تحجز مساحة فوق الشريط.
- لا تغيير في `user_version=3` ولا في `nutrition_db.json`.

- **ملحق المرحلة 47 (لون شريط النظام):** `MainActivity.onCreate` يستدعي `enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT), navigationBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT))`؛ و`SideEffect` في `QiwamRoot` يضبط `window.isNavigationBarContrastEnforced = false` (API 29+) و`navigationBarColor/statusBarColor = TRANSPARENT` (API 26+) مع `isAppearanceLightStatusBars/NavigationBars = !dark`. بذلك تعرض منطقة أزرار النظام خلفية التطبيق نفسها (`#F4F7F2`/`#071613`).

## تحديث المعمارية — المرحلة 48: مكتبة المنتجات الغذائية بالباركود (26 ديسمبر 2026)
- **الأصل المدمج:** `app/src/main/assets/data/barcode_catalog.db` (SQLite، 192.1 م.ب، 518,251 صفاً) + `barcode_catalog_meta.json` (الإصدار، العدد، الفئات، المصادر، عينات، إحصاءات المنتجات العربية `arabProducts`/`arabCountryTagged` وبادئات GS1 العربية `gs1PrefixCounts`). جدول `products` (`WITHOUT ROWID`): barcode (PK)، name، search (نص مُطبَّع للبحث)، brand، category (int)، kcal/protein/carbs/fat/fiber/sugar/sodium لكل 100، serving_size/serving_unit (غ/مل)، ingredients، allergens (رموز مفصولة بفواصل)، popularity؛ فهارس `(category, popularity DESC, name)` و`(popularity DESC, name)`؛ جدولا `categories` و`meta`.
- **`data/catalog/ProductCatalog.kt`:** ينسخ القاعدة مرة واحدة (مع علامة إصدار `CATALOG_DB_VERSION` مطابقة لـ meta) إلى `filesDir/catalog/` ثم يفتحها `OPEN_READONLY`. الدوال: `warmUp/isAvailable/meta/categories/lookup/search/count` على `Dispatchers.IO`. تطبيع الباركود (`normalizeBarcode`) وتحقق EAN (`isValidEan`) وتطبيع البحث العربي/اللاتيني (`normalizeQuery` مطابق لدالة البناء)؛ البحث بـ `search LIKE ? ESCAPE` لكل كلمة (حتى 5 كلمات) مع ترتيب `popularity DESC, name ASC, barcode ASC` و`LIMIT/OFFSET`.
- **`domain/model/ProductCategories.kt`:** 26 فئة (id 0..25) حسب نوع المنتج و`LIQUID_IDS = {2,3,4,5}` لوحدة 100 مل؛ تطابق `CATEGORIES` في أداة البناء وجدول `categories`.
- **التكامل:** `AppContainer` ينشئ `ProductCatalog` ويمرّره لـ `QiwamRepository` ويستدعيه في `start()` للنسخ المبكر؛ `QiwamRepository.getProductByBarcode`: منتجات Room المخصصة أولاً ثم `catalog.lookup`؛ ودوال `searchCatalog/countCatalog/catalogMeta/catalogCategories/catalogAvailable/warmCatalog`. `QiwamViewModel`: حالات `catalogMeta/catalogCategories/catalogAvailable` + `refreshCatalogInfo()` (تُستدعى في `init`) + `loadCatalogPage()` (تُرجع `CatalogPage(items,total,failed)`) + `countCatalog()`. `BarcodeScreen`: تبويب المكتبة يعتمد هذه الدوال مع ترقيم صفحات 60 وبحث مؤجّل 260ms.
- **تنظيف البيانات القديمة:** `SeedLoader` لم يعد يقرأ `products.json` (محذوف) ويستدعي `QiwamDao.deleteBuiltInProducts()` (يحذف `isCustom = 0`)؛ `products` في Room = المخصصة فقط؛ `BackupManager` يصدّر/يستعيد `isCustom = 1` فقط. لا تغيير في مخطط Room (`user_version = 3`) ولا في `nutrition_db.json`.
- **أداة البناء:** `tools/catalog/build_product_catalog.py` (DuckDB لتصفية parquet الخاص بـ OFF + قراءة CSV الرسمية لـ USDA + مصنّف متعدد اللغات بقواعد مرتبة وقواعد مركّبة + دمج وتحقق + SQLite/VACUUM + meta/report).

## تحديث المعمارية — المرحلة 49: إثراء المنتجات العربية ومرادفات البحث (26 ديسمبر 2026)
- **إصلاح الاستبعاد الخاطئ للمشروبات:** `is_excluded_off` في أداة البناء كان يستبعد كل منتج يحمل الوسم `en:non-alcoholic-beverages` لأن النص «alcoholic-beverages» جزء منه؛ أصبح الفحص بالرموز (`OFF_EXCLUDE_TOKENS`) مع تخطي وسوم `non-alcoholic`/`alcohol-free`/`0.0` → عادت المشروبات الغازية والعصائر والمياه (بيبسي/كوكاكولا/ميرندا/سفن أب/فانتا...) إلى المكتبة.
- **توسيع النطاق العربي:** إضافة وسوم الدول (`palestinian-territories`، `state-of-palestine`، `iraqi-kurdistan`) وبادئات GS1 العربية (`ARAB_GS1_PREFIXES`: 528 لبنان، 608 البحرين، 611 المغرب، 613 الجزائر، 619 تونس، 621 سوريا، 622 مصر، 624 ليبيا، 625 الأردن، 627 الكويت، 628 السعودية، 629 الإمارات) ضمن استعلام OFF؛ النتيجة **32,974 منتجاً عربياً** (31,556 بوسم دولة عربية، 3,198 باسم عربي).
- **قيم المشروبات:** `parse_off_nutriments(nutriments, category_id)` للمشروبات (2/3/4) يعتبر البروتين/الدهون غير المذكورة على الملصق = 0 ويستنبط الكارب من السكر والسعرات من الماكروز عند غيابها (لا يُخترع أي رقم لغير المشروبات؛ المنتجات بلا قيم غذائية كاملة تبقى مستبعدة).
- **تصنيف أدق:** نقل قواعد `sweetened/fruit beverages` إلى الفئة 4 بعد الفئة 3، إضافة أسماء العلامات اللاتينية والعربية لقاعدة المشروبات الغازية (pepsi/mirinda/fanta/sprite/7up/coca cola/mountain dew/kinza/sting/red bull/schweppes...)، قواعد مياه أولى (`mineral water → 2`) قبل المكملات، و`protein milk → 0`؛ اسم بديل من العلامة عند غياب `product_name` (Mirinda/Pepsi...).
- **مرادفات البحث العربية (`SEARCH_ALIAS_GROUPS` / `search_aliases`):** تُلحق بعمود `search` فقط (دون تغيير `name`) لمن يحمل اسمه/علامته كلمات لاتينية — 313,937 منتجاً حصلوا على مرادفات عربية (علامات: بيبسي، كوكاكولا، ميرندا، سفن أب، فانتا، حمضيات، المراعي، نادك، لوزين، لونا، السعودية، الربيع، كينزا، فيمتو، راني، بربيكان، شويبس، ريد بول... + كلمات عامة: حليب، عصير، مياه، زبادي، جبن، تمر، شاي، قهوة، شوكولاتة، بسكويت...).
- **التحقق من الباركود ومنع التكرار:** كل صف يمر بـ `normalize_barcode` + `ean_valid` (EAN-8/UPC-A/EAN-13/GTIN-14)؛ إزالة التكرار حسب الباركود داخل كل مصدر وعند الدمج؛ البناء يفشل إذا وُجد أي باركود غير صالح أو مكرر — النتيجة **0 غير صالح و0 مكرر** في 518,251 صفاً.
- **الإصدار:** `CATALOG_VERSION` و`CATALOG_DB_VERSION` = `2026-12-26.2`؛ `meta` يضيف `arabProducts`/`arabCountryTagged`/`gs1PrefixCounts` والتقرير يضيف `invalidBarcodes`/`duplicateBarcodes`/`searchAliasProducts`.

## تحديث المعمارية — المرحلة 50: نافذة تأكيد الخروج وتقييم التطبيق (26 ديسمبر 2026)
- **سياسة زر الرجوع:** في `MainActivity.kt` داخل `MainScaffold` أُضيف `BackHandler(enabled = atRoot) { showExitDialog = true }` حيث `atRoot = currentBackStackEntry != null && navController.previousBackStackEntry == null`؛ أي أن الرجوع من الصفحات الفرعية (الإعدادات، تفاصيل المنتج، المكتبة، جلسة التمرين...) يبقى Pop عادياً دون تدخّل، وعند جذر التنقّل (الرئيسية بلا صفحة سابقة) يُعرض تأكيد الخروج قبل الإنهاء بدل `finish()` المباشر. `enableOnBackInvokedCallback="true"` + `BackHandler` (activity-compose 1.10.1) يحافظان على سلوك Predictive Back على Android 13+.
- **نافذة الخروج (`ui/components/ExitDialog.kt`):** `ExitConfirmDialog(onDismiss, onRate, onExit)` = `Dialog` بعرض 86% + `QiwamCard` (سطح الثيم، زوايا 30dp) يضم: `QiwamLogo(78dp)` داخل هالة دائرية `primaryContainer`، العنوان «هل تريد الخروج؟»، العبارة «رأيك يهمّنا… تقييمك يساعدنا على جعل التطبيق أفضل» (على نسق علامة «جسمك… في أفضل قِوام»)، `PrimaryButton` «تقييم التطبيق» بأيقونة `Icons.Rounded.StarRate`، و`SecondaryButton` «خروج» بأيقونة `Icons.AutoMirrored.Rounded.Logout`. النصوص في `ExitDialogCopy` كمصدر واحد للواجهة والاختبارات. `onDismissRequest` (زر الرجوع أو اللمس خارج البطاقة) يغلق النافذة دون خروج.
- **تقييم متجر Play (`core/util/RateApp.kt`):** `RateApp.marketUri(pkg)` = `market://details?id=<pkg>` و`webUri(pkg)` = `https://play.google.com/store/apps/details?id=<pkg>`؛ `openPlayStore(context)` يحاول `ACTION_VIEW` مع `FLAG_ACTIVITY_NEW_TASK` وإن فشل (لا متجر على الجهاز) يفتح رابط الويب عبر `ShareUtils.openUrl`؛ عند فشل الاثنين يعرض `MainScaffold` رسالة `ExitDialogCopy.RATE_FAILED` عبر Snackbar. `Context.findActivity()` (tailrec على `ContextWrapper`) يُستخدم لإنهاء النشاط بزر «خروج». لا صلاحيات ولا شبكة إضافية ولا SDK تقييم.
- **المعاينة (debug فقط):** `app/src/debug/java/me/rn0x/qiwam/debug/DebugExitDialogActivity.kt` (مُسجّلة في `app/src/debug/AndroidManifest.xml`) تعرض النافذة فوق خلفية التطبيق مع `--es theme light|dark` للتحقق البصري على الأجهزة التي تمنع حقن اللمس عبر adb.

## تحديث المعمارية — المرحلة 51: حِزَم أصول Play Asset Delivery ومرايا التنزيل (26 ديسمبر 2026)
- **مبدأ:** النماذج الكبيرة (Gemma 4 E2B 3.91GB و Whisper Small 190MB) **ليست داخل APK**؛ تُوصَّل عبر قناتين بالترتيب: (1) **Play Asset Delivery** لحِزَم أصول يستضيفها متجر Google Play، (2) **تنزيل HTTP** من Hugging Face فمرآة مدمجة ثم مرايا المستخدم، مع تحقق SHA-256 دائم.
- **Gradle/الحِزَم:** `assetpacks/whisper_small` (`fast-follow`، 190MB)، `assetpacks/gemma_mmproj` (on-demand، 557MB)، و`assetpacks/gemma_llm_1..3` (on-demand، 1.40GB لكل من الأولين و549.5MB للثالث) — كل حزمة ≤ حد Play 1.5GB؛ سقف Play التراكمي 30GB لحِزَم on-demand/fast-follow و4GB للـinstall-time فلا مشكلة. المصدر الواحد للوصف: `assets/data/asset_packs.json` (تقرؤه `AssetPackCatalog` ويطابقه `AssetPackTest` مع Gradle والمانيفست).
- **بوابة التفعيل (`AssetPackPolicy`):** لا تُستدعى مكتبة Play إلا إذا كان مُثبِّت التطبيق `com.android.vending` (أو مفتاح debug `force_asset_packs` للاختبار المحلي)؛ على تثبيت adb/المحاكي تُتخطى الحِزَم فوراً بلا شبكة وتُسجَّل `play asset packs: enabled=false`.
- **`AssetPackDelivery`:** `PlayAssetPackSource` يغلّف `AssetPackManager` (fetch + listener للتقدم، getPackLocation، removePack)؛ `deliver` يفحص المساحة (نسخة الهدف + الأجزاء غير المنزَّلة + هامش 150MB)، يجلب/ينسخ الملف المفرد، أو يجمّع أجزاء Gemma LLM 1→2→3 في `*.partpart` (`.packpart`) ثم يتحقق من الحجم ومن SHA-256 الأصلية للمانيفست، يعيد التسمية إلى المسار المحلي المعتاد، ويحذف كل حزمة بعد نسخها؛ أي فشل = `false` فيكمل `ModelDownloadManager`/`SpeechModelManager` إلى HTTP. لا يتغير أي مسار لبقية المنظومة (نفس `smart_models/gemma4/*.gguf` و`smart_models/whisper/ggml-small-q5_1.bin`).
- **المرايا (`MirrorConfig`):** `VlmModelFile` صار له `mirrors` و`urls` (أساسي ثم مرآة)؛ `model_manifest.json` و`SpeechModelManager.URLS` يحتويان الرابط الأساسي ثم `hf-mirror.com`. `MirrorConfig.expand(urls, fileName, customLines)` يبني قائمة تجربة بلا تكرار: الروابط الأصلية ثم مدخلات `smart_models/mirrors.txt` (نطاق مرآة يعكس مسار كل رابط أصلي، أو رابط مباشر يطابق اسم الملف فقط)؛ `ModelDownloadManager` و`SpeechModelManager` يستخدمانها في حلقة المحاولات (2 لكل رابط، انتقال فوري للرابط التالي عند 404/403/401، استئناف HTTP Range للجزء المؤقت).
- **أمان:** لا أسرار ولا شبكة إلزامية؛ الحِزَم تُتحقق عبر SHA-256 الأصلية؛ عمر الملفات المؤقتة يُنظَّف عند الفشل/الإلغاء؛ حجم APK لم يتغير لأن الحِزَم لا تُدمج في APK.

## تحديث المعمارية — المرحلة 52: رحلة التهيئة الأولى والاستئناف الذكي (26 ديسمبر 2026)
- **نموذج الحالة (`domain/onboarding/SetupFlow.kt`):** `SetupStep` (WELCOME=0، PERMISSIONS=1، PROFILE=2، LIFESTYLE=3، MODELS=4، FINISH=5، DONE=6، COUNT=6) + `SetupDraft` (مسودة الإدخال مع `validateBasics/validateAll/toProfileOrNull/bmiOrNull/fromProfile`) + `SetupDraftCodec` (Gson JSON يتحمّل التلف والقيم القديمة) + `SetupFlow` (`needsOnboarding`, `resolveStartStep`, `canFinish`, `requiredModelsReady`) — كلها JVM خالصة قابلة للاختبار.
- **الاستئناف (`PreferencesManager`):** مفاتيح `setup_step` و`setup_draft` ضمن `AppSettings` (`setupStep`, `setupDraft`)؛ `setSetupStep` يحفظ الخطوة الحالية عند كل انتقال، و`saveSetupDraft` يحفظ المسودة تلقائياً أثناء الكتابة (Debounce 300ms في `QiwamViewModel.saveSetupDraftDebounced`) وعند مغادرة الخطوة (`saveSetupDraftNow`)، و`clearSetupDraft` عند الإنهاء، و`resetSetupProgress` عند حذف كل البيانات، و`restore` يشمل التقدم. `resolveStartStep` يتجاهل أي خطوة محفوظة لما بعد البيانات إن لم يكن الملف الشخصي محفوظاً، ويحوّل المستخدم إلى النماذج أو الجاهزية بعد حفظ الملف الشخصي.
- **البوابة في `MainActivity`:** `QiwamRoot` لا يعرض `MainScaffold` إلا عندما `settings.onboardingDone && settings.setupCompleted`؛ غير ذلك يعرض `OnboardingScreen(vm)` (بعد شاشة البداية). أُزيل مسار `FirstRunSetupScreen` بلا رجوع كخطوة ثانية منفصلة، وبقيت `FirstRunSetupScreen` لمسار `Routes.SETUP` الداخلي (مع رجوع) وتعيد استخدام `ModelSetupPanel`.
- **واجهة التهيئة:** `OnboardingScreen` مضيف من 6 خطوات: رأس بالشعار وشريحة «الخطوة X من 6 • العنوان» وشريط تقدّم مقسّم بتدرّج، خلفية `OnboardingBackdrop`، انتقالات `AnimatedContent` أفقية، تذييل ثابت بزر رئيسي/ثانوي مع ملاحظة وشريط خطأ. الخطوات في ملفات مستقلة: `OnboardingWelcomeStep` (Hero متدرّج + `PulsingHalo` + `HorizontalPager` تفاعلي + نقاط + «رحلة البداية»)؛ `OnboardingPermissionsStep` (4 بطاقات صلاحيات بسياقها وبديلها + طلب فعلي + تحديث عند العودة + عدّاد حلقي)؛ `OnboardingProfileStep` (حقول بأيقونات، جنس، `BmiStatusCard` حيّ، ثم الهدف والوتيرة والنشاط والوجبات والمكان)؛ `OnboardingModelsStep` (`ModelSetupPanel` مع `GlowRingProgress`، بطاقات Gemma/FoodSeg/Whisper، تحكّم إيقاف/متابعة، Wi-Fi فقط والمساحة)؛ `OnboardingFinishStep` (احتفال `ConfettiLayer` + ملخص ✓ + `PlanPreviewCard` + إخلاء مسؤولية). مكوّنات بصرية مشتركة في `ui/components/OnboardingVisuals.kt`.
- **تنسيق الإكمال والتنزيل:** `ModelDownloadManager` لم يعد يكتب `setupCompleted` عند انتهاء Gemma (`finishGemmaSetup` يوقف الخدمة ويصفّر أخطاء المساحة فقط)؛ `QiwamViewModel.startOnboardingModels()` يشغّل Gemma (إن دعمها الجهاز) وFoodSeg المدمج وWhisper معاً، و`pauseOnboardingModels()` يوقف الاثنين؛ `finishOnboarding()` يكتب `onboardingDone=true` و`setupCompleted=true` و`setupStep=DONE` ويحذف المسودة ويعيد جدولة التذكيرات. `SetupFlow.requiredModelsReady(gemmaSupported, gemmaFilesReady, whisperReady)` = Whisper جاهز و(Gemma جاهز أو غير مدعوم)؛ زر «متابعة» في خطوة النماذج لا يتفعّل قبل ذلك.
- **Whisper القابل للإيقاف/الاستئناف:** `SpeechModelManager` أضاف `SpeechModelStatus.PAUSED` و`pauseDownload()`: علم إلغاء لكل مهمة (`AtomicBoolean` + `activeCancel` + `activeConn`/`activeConnFlag`)، تحرير القفل فوراً ليسمح بالاستئناف الفوري دون انتظار انتهاء المهمة القديمة، فصل الاتصال وإلغاء المهمة، إبقاء `ggml-small-q5_1.bin.part` لاستئناف HTTP Range، وحماية `finally`/`catch` من الكتابة فوق حالة مهمة جديدة. `ModelsScreen` تعرض «متوقف مؤقتاً» وزر «إيقاف مؤقت» (بدء/استكمال التنزيل عبر `downloadSpeechModel` والإيقاف عبر `pauseOnboardingModels`).
- **حدود:** لا تغيير في مخطط Room (`user_version=3`) ولا في `nutrition_db.json` ولا في حِزَم Play/التوقيع؛ كل النصوص عربية فقط مع RTL، والأرقام لاتينية بفواصل واضحة، والتنبيه الإرشادي الطبي ظاهر في الاستقبال والجاهزية وشاشة النماذج.
