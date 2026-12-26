# المرحلة 52 — رحلة التهيئة الأولى الاحترافية، استئناف التقدم، وتجهيز النموذج الصوتي (26 ديسمبر 2026)

> **طلب المالك:** تحسين شاشات البداية عند أول تحميل للتطبيق (الاستقبال، الإعدادات والإدخالات، تحميل النماذج) وإضافة تحميل نموذج الصوت (Whisper) لشاشة النماذج — تصميم جميل جداً وأيقونات احترافية وتأثيرات ورسومات تفاعلية تجذب المستخدم من أول دخول؛ ولو خرج من التطبيق وأغلقه ثم عاد يكمل من حيث توقف، ولا يعمل التطبيق إلا بعد اكتمال كل الإعدادات (الصلاحيات، إدخالات الملف الشخصي، تنزيل النماذج...).

## 1) الخلاصة
- **رحلة موحّدة من 6 خطوات** مع خلفية أورورا متحركة وانتقالات ناعمة: الاستقبال ← الصلاحيات ← بياناتك ← هدفك ونمط حياتك ← تجهيز النماذج (Gemma + FoodSeg + Whisper) ← الجاهزية.
- **حفظ واستئناف:** الخطوة الحالية ومسودة كل الحقول محفوظة محلياً (DataStore) وتُستعاد عند إعادة الفتح؛ واكتمال النماذج أثناء الغياب ينقل مباشرة لخطوة الجاهزية.
- **بوابة إكمال:** `MainActivity` لا يفتح `MainScaffold` إلا عند `onboardingDone && setupCompleted`، وزر «متابعة» في خطوة النماذج لا يتفعّل قبل اكتمال Whisper وGemma (أو ثبوت عدم دعم الجهاز لـGemma).
- **نموذج الصوت Whisper** أصبح جزءاً من خطوة النماذج (وشاشة التجهيز الداخلية) بتنزيل تلقائي وتقدّم وإيقاف مؤقت/استئناف آمن (Range + `.part`) وإعادة محاولة.

## 2) الملفات الجديدة
| الملف | الدور |
|---|---|
| `app/src/main/java/me/rn0x/qiwam/domain/onboarding/SetupFlow.kt` | `SetupStep` (6 خطوات + DONE)، `SetupDraft` (تحقق/تحويل/BMI)، `SetupDraftCodec` (JSON متحمّل للتلف)، `SetupFlow` (استئناف/بوابة/اكتمال) — JVM خالص. |
| `app/src/main/java/me/rn0x/qiwam/ui/components/OnboardingVisuals.kt` | `OnboardingBackdrop`، `PulsingHalo`، `GlowRingProgress`، `RevealOnEnter`، `ConfettiLayer`، `FeatureOrb`. |
| `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingWelcomeStep.kt` | الاستقبال: Hero متدرّج + شعار بهالة + `HorizontalPager` (4 شرائح تتقدّم تلقائياً) + نقاط + «رحلة البداية» + إخلاء مسؤولية. |
| `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingPermissionsStep.kt` | الصلاحيات: الإشعارات/النشاط/الكاميرا/الميكروفون بسياقها وبديلها + طلب فعلي + تحديث عند العودة + عدّاد حلقي + فتح الإعدادات. |
| `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingProfileStep.kt` | البيانات (حقول بأيقونات، جنس، BMI حيّ بشريط ومؤشر متحرك) + الهدف ونمط الحياة (بطاقات هدف، وتيرة، نشاط بمعامل ×، وجبات، مكان تمرين). |
| `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingModelsStep.kt` | `ModelSetupPanel` المشتركة: بطاقة تقدّم بحلقة متوهّجة وسرعة/وقت متبقٍ، Gemma مع «غير مطلوب» للأجهزة الأقل من 6GB، FoodSeg المدمج، Whisper الصوتي بتقدّم/إيقاف/متابعة/إعادة محاولة، Wi-Fi فقط والذاكرة والمساحة. |
| `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingFinishStep.kt` | الجاهزية: كونفيتي وكأس، ملخص «كل شيء في مكانه» ✓، بطاقة الخطة (سعرات + عجز/فائض صحيح + ماكروز + ماء + BMI) وتنبيه إرشادي. |
| `app/src/test/java/me/rn0x/qiwam/OnboardingFlowTest.kt` | 22 اختبار وحدة لمنطق الرحلة والاستئناف والبوابة. |

## 3) الملفات المعدّلة
- **`ui/screens/OnboardingScreen.kt`:** أُعيدت كتابتها كمضيف موحّد للخطوات الست (رأس + شريحة خطوة + شريط تقدّم مقسّم + خلفية + انتقالات `AnimatedContent` + تذييل مع ملاحظة وخطأ)، وتحفظ التقدم وتستأنف وتمنع تجاوز خطوة النماذج.
- **`data/preferences/PreferencesManager.kt`:** `setupStep`/`setupDraft` في `AppSettings` + مفاتيح `setup_step`/`setup_draft` + `setSetupStep`/`saveSetupDraft`/`clearSetupDraft`/`resetSetupProgress`، و`restore` يشمل التقدم.
- **`ui/QiwamViewModel.kt`:** `finishingSetup`، `setSetupStep`، `saveSetupDraftDebounced/Now`، `persistProfileAndPlan`، `saveOnboardingProfile`، `startOnboardingModels`، `pauseOnboardingModels`، `finishOnboarding`، وتحديث `resetAllData` لإعادة ضبط تقدم التهيئة.
- **`MainActivity.kt`:** البوابة `!settings.onboardingDone || !settings.setupCompleted -> OnboardingScreen(vm)` (إزالة مسار `FirstRunSetupScreen` بلا رجوع ومنع التخطي).
- **`ai/ModelDownloadManager.kt`:** إزالة الإكمال التلقائي المبكر؛ `finishGemmaSetup()` يوقف الخدمة ويصفّر أخطاء المساحة فقط، والإكمال يتم في `finishOnboarding()` بعد Whisper.
- **`ai/SpeechModelManager.kt`:** `PAUSED` + `pauseDownload()` بعلم `AtomicBoolean` وفصل الاتصال وإبقاء `.part` للاستئناف، مع حماية من تداخل المهام.
- **`ui/screens/FirstRunSetupScreen.kt`:** إعادة استخدام `ModelSetupPanel` مع Whisper وإكمال الإعداد.
- **`ui/screens/ModelsScreen.kt`:** حالة Whisper المتوقف وزر «إيقاف مؤقت» (التنزيل عبر `downloadSpeechModel` والإيقاف عبر `pauseOnboardingModels`).

## 4) الاختبار والتحقق
- **الاختبارات:** 269/269 في 33 فئة، 0 فشل، 0 تخطٍّ (247 سابقة + 22 جديدة).
- **`tools/verify-model.ps1`:** `VERIFY OK` مع فحوص المرحلة 52.
- **البناء:** `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain` → `BUILD SUCCESSFUL`؛ APK **264,377,297 بايت** (26 ديسمبر 2026 16:44:59).
- **المحاكي `emulator-5554` (Android 15/API 35):** جولة كاملة من الصفر + 4 اختبارات استئناف بعد إغلاق قسري (الصلاحيات، البيانات والاسم `Rayan`، التحول التلقائي للجاهزية بعد اكتمال Whisper، الدخول المباشر للرئيسية بعد الإكمال) + إيقاف/استئناف Whisper (115,157,715 ← 123,722,347 ← 190,085,487 بايت) + منح الإشعارات فعلياً عبر حوار النظام (`POST_NOTIFICATIONS granted=true`) + جولة نهائية بالوضع الليلي بعد الإصلاحات؛ 0 FATAL. التفاصيل في `docs/benchmarks/phase52_emulator_flow.txt`.
- **الهاتف `733a49a8` (Xiaomi 24030PN60G، Android 16):** تثبيت ناجح 16:46:46، `Displayed +874ms`، شاشة الاستقبال الجديدة كاملة بالوضع الليلي على الجهاز الحقيقي، 0 FATAL (`docs/benchmarks/phase52_phone_regression.txt`).
- **إصلاحات اكتُشفت أثناء التحقق:** (1) وسم «عجز/فائض» في بطاقة الخطة كان معكوساً (موجب `calorieDelta` = عجز) فأُصلح؛ (2) جسيمات الاحتفال أصبحت بإزاحة دورية تظهر دائماً؛ (3) ضُغطت شاشة الاستقبال فأظهرت نقاط الشرائح وبطاقة «رحلة البداية» كاملة في شاشة واحدة؛ (4) صياغة نسب البايتات «س من ص»؛ (5) معالجة سباق إيقاف/استئناف Whisper بعلم إلغاء لكل مهمة.

## 5) الأدلة (docs/benchmarks)
- **لقطات (19):** `phase52_welcome_emulator_dark.png`، `phase52_permissions_emulator_light.png`، `phase52_permissions_emulator_dark.png`، `phase52_permission_dialog_emulator.png`، `phase52_permissions_granted_emulator.png`، `phase52_permissions_resume_emulator.png`، `phase52_profile_emulator_light.png`، `phase52_profile_emulator_dark.png`، `phase52_profile_resume_emulator.png`، `phase52_lifestyle_emulator_light.png`، `phase52_lifestyle_emulator_dark.png`، `phase52_models_downloading_emulator.png`، `phase52_models_paused_emulator.png`، `phase52_models_ready_emulator_dark.png`، `phase52_finish_emulator_dark.png`، `phase52_home_after_setup_emulator_light.png`، `phase52_relaunch_home_emulator_dark.png`، `phase52_phone_welcome.png`، `phase52_models_center_emulator_light.png` (بعد البناء النهائي: Whisper جاهز وFoodSeg جاهز وGemma غير منزَّل على المحاكي).
- **نصوص:** `phase52_emulator_flow.txt`، `phase52_phone_regression.txt`.

## 6) المخاطر/ملاحظات
- **Gemma على الأجهزة < 6GB:** لا تُنزَّل (كما في المحاكي 2.5GB) وتُستكمل الرحلة بـ Whisper+FoodSeg فقط مع إشعار واضح؛ هذا مقصود ومتوافق مع `DeviceAdvisor`.
- **بدون إنترنت أول مرة:** خطوة النماذج تنتظر الاتصال/إعادة المحاولة ولا تتخطى، والتقدم محفوظ (إغلاق التطبيق ثم العودة لاحقاً يكمل من نفس المكان).
- **لا تغيير** في مخطط Room (`user_version=3`) ولا `nutrition_db.json` ولا حِزَم Play ولا التوقيع ولا الأسرار.
- **`tools/verify-model.ps1`:** أُضيفت فحوص المرحلة 52 قبل فحص النهاية؛ يُشترط بقاء ملفات الأدلة أعلاه.
