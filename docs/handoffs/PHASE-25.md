# Handoff — Phase 25 (الخطة الغذائية الهجينة + تصديرها كصورة + تعديل القيود المباشر)

- **التاريخ:** 22 ديسمبر 2026
- **المالك:** ريان المالكي (rn0x) — واتساب +966553556010 — rn0x.me@gmail.com
- **النطاق:** طبقة هجينة اختيارية لخطة الغذاء (Gemma 4 E2B نصياً لكل نوع وجبة + تحقق وحساب حتمي من قاعدة الغذاء)، تصدير **صورة مستقلة لكل يوم** (1080×1080 بأيقونات الماكروز)، ربط زر «تعديل القيود» بنافذة تعديل الملف الشخصي، وإصلاح شريط تقدّم شاشة البداية.

## القرارات
- **Gemma تقترح أسماء فقط، والنظام الحتمي هو المرجع:** لا تُقبل أي سعرات/غرامات/كميات من النموذج؛ كل رقم من `nutrition_db.json` عبر `DietPlanner`.
- **طلب مستقل لكل نوع وجبة** (فطور، غداء، عشاء، سناك) بدل طلب واحد، مع GBNF مغلق `k_meal_ideas_grammar` (`{"meals":[[أسماء]]}`؛ 2–5 أسماء لكل وجبة، 1–8 وجبات، بلا أرقام).
- **قائمة أسماء مطبوعة من المسموح فعلاً** (grounded vocabulary) تُشتق بعد الحساسيات/الحالات/الميزانية؛ لا تظهر ألبان في قائمة من لديه حساسية ألبان ولا يظهر فلفل/أعشاب عطرية كخضار جانبية.
- **صرامة المطابقة:** أي اسم لا يُطابق طعاماً مسموحاً يرفض الفكرة كاملة (لا استبدال صامت)؛ يُسجَّل في ملخص الخطة.
- **تحقق الترابط عبر قوالب `DietPlanner`:** `validateIdea` بإسناد Backtracking على الخانات، مع دعم `multi` لخانات الخضار/الدهون/المكسرات (طماطم+خيار مثلاً) وتقسيم الحصة، وخانة جانبية اختيارية للبنة/الجبن في قوالب الفطور (بيض/فول)، والتحقق يمنع الحليب في الغداء/العشاء والفاكهة مع البيض والنشويات المكررة والخضار العطرية.
- **إكمال ورجوع حتميان:** `generateHybrid` يستخدم الأفكار المقبولة أولاً (الأقل استخداماً ثم الدوران) ويكمل أي خانة/وجبة بالمولّد الحتمي؛ غياب النموذج أو فشله → خطة حتمية كاملة مع رسالة واضحة.
- **الجسر النصي:** `bridge 2.1` يضيف `nativeGenerate` لنفس مكتبة llama.cpp/nموذج Gemma 4 E2B مع تنسيق Gemma اليدوي؛ أُعيد بناء `.so` الثلاث (arm64 generic/dotprod + x86_64).
- **تصدير الصورة:** `DietPlanCardGenerator.createDayCard(plan, dayIndex, profile)` يرسم **بطاقة مستقلة لليوم المحدد فقط** PNG 1080×1080 (تمتد تلقائياً عند الحاجة) بهوية قِوام: عنوان «اليوم X من Y»، شرائح السياق، 4 بطاقات ماكروز بأيقونات (`ic_macro_calories/protein/carbs/fat`)، بطاقة وجبات اليوم (لون لكل وجبة + أيقونة سعرات + شارة «ذكي» للوجبات المبنية من Gemma + المكوّنات بكمياتها)، تذييل إرشادي مثبّت أسفل البطاقة؛ ويُعرض في `SharePreviewDialog`.
- **شاشة البداية (Splash):** الشريط القديم كان زخرفياً يتحرك 20%↔80% بـ`RepeatMode.Reverse` فبدا كأنه يرتد للمنتصف. استُبدل بشريط تقدّم حقيقي `Animatable(0f→1f)` مرة واحدة خلال `SPLASH_DURATION_MS=1900ms` (ثابت مشترك مع `MainActivity`) مع نص «جارٍ تجهيز تجربتك المحلية» ونسبة مئوية وتعبئة متدرجة تنمو RTL؛ أُزيلت الحركة اللانهائية غير المستخدمة.
- **تعديل القيود:** مسار `Routes.SETTINGS_EDIT` يعرض `SettingsScreen(autoOpenEdit = true)` فتفتح نافذة «تعديل الملف الشخصي» مباشرة؛ الحفظ يستدعي `updateProfile` ويعيد توليد الخطة. إلغاء أي مهمة تحسين جارية عند تغيير الملف/الوزن/إعادة التوليد.

## الملفات الرئيسية
- `tools/vlm_android/qiwam_vlm.cpp`: `k_meal_ideas_grammar` + `generate_locked` + JNI `nativeGenerate` (bridge 2.1).
- `app/src/main/jniLibs/arm64-v8a/libqiwam_vlm.so` (7,295,216)، `libqiwam_vlm_dotprod.so` (7,290,560)، `x86_64/libqiwam_vlm.so` (8,205,560).
- `app/src/main/java/me/rn0x/qiwam/ai/VlmBridge.kt`: `nativeGenerate` + `generate(...)`.
- `app/src/main/java/me/rn0x/qiwam/ai/GemmaMealSuggester.kt`: استدعاء نصي متسلسل لكل وجبة مع تقدّم/إلغاء.
- `app/src/main/java/me/rn0x/qiwam/domain/nutrition/HybridPlanAdvisor.kt`: بناء المطالبات، تحليل JSON وتنظيفه، فهرس المسموح والمطابقة، `resolveAll`، `HybridResolution`.
- `app/src/main/java/me/rn0x/qiwam/domain/nutrition/DietPlanner.kt`: `MealSlot` عام، `mealTypesFor`، `SlotSpec.multi`، خانة اللبنة/الجبن الاختيارية للفطور، `validateIdea`/`bestIdeaAssignment`/`buildMealFromIdea`/`generateHybrid`، سقف سلطات الأطباق 300غ، `calibrateDayMeals`.
- `app/src/main/java/me/rn0x/qiwam/reports/DietPlanCardGenerator.kt`: بطاقة اليوم المستقلة PNG 1080×1080 بأيقونات الماكروز.
- `app/src/main/java/me/rn0x/qiwam/core/AppContainer.kt`: `gemmaMealSuggester`، `dietPlanCardGenerator`.
- `app/src/main/java/me/rn0x/qiwam/ui/QiwamViewModel.kt`: `hybridPlanState`، `improveDietPlanWithGemma()`، `cancelHybridPlan()`، `exportDietPlanImage()`، `buildDietRequest`، إلغاء التحسين عند تغيير الملف/الوزن/إعادة التوليد.
- `app/src/main/java/me/rn0x/qiwam/ui/screens/DietPlanScreen.kt`: بطاقة «تحسين الخطة بالذكاء المحلي» بشريط تقدّم/إلغاء/تقرير، زر وأيقونة «تصدير صورة اليوم X» لليوم المحدد فقط، زر «تعديل القيود» → `onEditConstraints`.
- `app/src/main/java/me/rn0x/qiwam/ui/screens/SplashScreen.kt`: شريط تقدّم حقيقي 0→100% مرة واحدة + نسبة مئوية + معامل `durationMs` للاختبار.
- `app/src/debug/java/me/rn0x/qiwam/debug/DebugSplashActivity.kt`: معاينة Splash بمدة موسّعة (debug فقط، مسجّلة في مانيفست debug).
- `app/src/main/java/me/rn0x/qiwam/ui/components/Components.kt`: `SharePreviewDialog` بمعاينة بارتفاع محدود (430dp) وعبارة توضيحية وعنوان مشاركة عام.
- `app/src/main/java/me/rn0x/qiwam/domain/ai/DishNames.kt`: تنظيف الأقواس البادئة/الخلفية في الأسماء المعروضة («خيار (» ← «خيار»).
- `app/src/main/java/me/rn0x/qiwam/MainActivity.kt`: `Routes.SETTINGS_EDIT` وربط `onEditConstraints`.
- `app/src/main/java/me/rn0x/qiwam/ui/screens/SettingsScreen.kt`: `autoOpenEdit`.
- `app/src/debug/java/me/rn0x/qiwam/debug/DebugPlanPreviewActivity.kt`: خيارات QA `--ez hybrid true` و`--ez export true`.
- `app/src/test/java/me/rn0x/qiwam/HybridPlanAdvisorTest.kt` (14 اختباراً)، `DishNamesTest.kt` (حالة «خيار (»)، `tools/verify-model.ps1` (فحوص bridge 2.1 + الملفات الجديدة).
- `app/proguard-rules.pro`: الإبقاء على `me.rn0x.qiwam.ai.VlmBridge`.
- التوثيق: `README.md`، `Plan.md`، `docs/AI_MODELS.md`، `docs/ARCHITECTURE.md`، `docs/TESTING.md`، `docs/DELIVERY.md`، `docs/USER_GUIDE.md`، وهذا الملف.

## الحالة والتحقق
- **الاختبارات:** `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain` = **117/117 اختباراً في 18 فئة، 0 فشل** (عند تسليم المرحلة 25؛ أصبحت 113/113 في المرحلة 26 بعد إزالة اختبارات الميزانية/الحساسية/الحالات).
- **`tools/verify-model.ps1`:** `VERIFY OK` (يشمل فحوص `nativeGenerate` و`k_meal_ideas_grammar` وملفات المرحلة الجديدة؛ قاعدة الغذاء كما هي: 9,038 عنصراً، 2,476 صالحة، 4,775,687 بايت، SHA-256 `0d165901604fe6ecea9d6c23596da921d5ceab34f1569facab2abb12d3e58abe`).
- **APK:** **167,003,947 بايت** (`app/build/outputs/apk/debug/app-debug.apk`)، مثبت على الهاتف `733a49a8` (lastUpdateTime 19:14) والمحاكي `emulator-5554` (19:14:24).
- **الهاتف `733a49a8` (Gemma 4 E2B منزَّل):**
  - الطلبات الأربعة نصياً: 22.6 ث فطور + 20.5 غداء + 18.5 عشاء + 9.3 سناك = **71.0 ث**.
  - 24 فكرة (6 لكل نوع)، 77 مكوّناً كلها طابقت أطعمة مسموحة (`unmatched=[]`)، **22 فكرة مقبولة من 24** في أول تشغيل فعلي (المرفوضتان بسبب قالب الفطور قبل إضافة خانة اللبنة/الجبن الاختيارية؛ الاختبار الجديد يثبت قبول «فول مدمس + خبز أبيض + خيار + لبنة» و«بيض مسلوق + خبز + طماطم + جبنة شيدر»).
  - الخطة: 7 أيام × 4 وجبات، **28 وجبة** بُنيت من الاقتراحات المقبولة، متوسط **2,233 سعرة** مقابل هدف **2,207** (يوم 1: 2,167 = 98%). اللقطة: `docs/benchmarks/phase25_hybrid_plan_phone.png`.
  - ملاحظة: أُعيد بناء القالب بعد هذه القياسات؛ لم تُعَد جولة Gemma الكاملة على الهاتف بعد التعديل (انشغل الهاتف بانتقال المستخدم لتطبيق آخر أثناء المحاولة الثالثة)، والتحقق من القالب الجديد عبر اختبارات الوحدة + بناء APK.
- **تصدير صورة اليوم (على المحاكي):** اليوم 2 من خطة محفوظة (هدف 1937) عبر `DebugPlanPreviewActivity --ez export true --ei day 2` -> PNG **1080×1080، 248,972 بايت** بأربع بطاقات ماكروز بأيقونات وبطاقة وجبات — `docs/benchmarks/phase25_diet_day_card.png`؛ واليوم 1 أيضاً 1080×1080. نافذة المعاينة/المشاركة بالبطاقة المربعة ظهرت في `MainActivity` على المحاكي — `phase25_export_preview_emulator.png`.
- **شاشة البداية (Splash):** `DebugSplashActivity --el durationMs 6000` + `screenrecord`/`ffmpeg` أظهرت التقدّم 0% ← 83% ← 92% ثم 100% (بلا رجوع للخلف) — `phase25_splash_progress_frames.png` و`phase25_splash_final_emulator.png`؛ ولقطة من `MainActivity` الفعلي أثناء الإقلاع عند 90% — `phase25_splash_main_emulator.png`.
- **زر «تعديل القيود»:** على المحاكي من شاشة الخطة في `MainActivity` فتح الإعدادات مع نافذة «تعديل الملف الشخصي» مفتوحة (تحقق عبر uiautomator dump + لقطة) — `phase25_edit_constraints_emulator.png`. لا يخرج من التطبيق.

## المخاطر/الملاحظات
- زمن التوليد النصي على الهاتف ≈ 70 ث لأربعة طلبات (يعتمد على المعالج/الحرارة)؛ الواجهة تُظهر مرحلة وتقدّماً وزر إلغاء، والإلغاء يتوقف بين الطلبات (لا يمكن قطع استدعاء JNI الجاري).
- النموذج الصغير قد يخرج رموزاً بادئة غريبة (`>=`) أو أسماء غير موجودة؛ التحليل ينظّف الرموز/الكميات، والمطابقة الصارمة ترفض غير المطابق وتُكمل حتمياً.
- قائمة الأسماء المطبوعة محدودة عمداً بأسماء شائعة قابلة للمطابقة؛ يمكن توسيعها في `sectionsFor` مع اختبارات.
- `HybridPlanAdvisor` يرفض الفكرة إن غاب أي مكوّن، لذا قد تنخفض نسبة القبول مع قيود قصوى؛ الرجوع الحتمي يضمن خطة كاملة دائماً.
- بطاقة اليوم 1080×1080 قد تمتد لأعلى قليلاً إذا كانت الوجبات 5 أو المكوّنات كثيرة (مقصود لمنع القطع). المعاينة في النافذة مصغّرة والملف المُشارك بكامل الدقة.
- لقطة `phase25_hybrid_plan_phone.png` من تشغيل APK قبل إضافة زر التصدير/تعديل القيود؛ لقطات المحاكي `phase25_*` من البناء الأحدث.

## الخطوة التالية
1. إعادة جولة Gemma الكاملة على الهاتف بالبناء النهائي لتأكيد قبول 24/24 بعد قالب الفطور الجديد وتحديث اللقطة.
2. (منجز) تصدير اليوم المحدد كبطاقة مستقلة 1080×1080 بأيقونات الماكروز بدل الملصق الأسبوعي الطويل.
3. إضافة حقول تفضيلات/استبعادات نصية للمستخدم (مثل «لا أحب الفلفل/الطماطم») تُمرَّر إلى `dislikedNames` في `buildPrompt` وبفلترة في `allowedFoods`.
4. اختبار واجهة/آلة إضافي (instrumentation) لشاشة الخطة والتصدير على أجهزة مختلفة.
