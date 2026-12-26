# PHASE-51 — حِزَم أصول Play Asset Delivery + مرايا التنزيل (بلا دمج نماذج في التطبيق)

**التاريخ:** 26 ديسمبر 2026  
**المالك:** ريان المالكي (rn0x)  
**الحالة:** منفّذة ومُتحقَّق منها (اختبارات + `VERIFY OK` + تثبيت على الهاتف `733a49a8` والمحاكي `emulator-5554`)  

## 0) طلب المالك
> «كليهمها أبي أصول + مرايا تنزيل لا تدمج شي» — أي: بلا دمج النماذج داخل التطبيق؛ نريد حِزَم أصول (Play Asset Delivery) + مرايا تنزيل.

## 1) ما تم تنفيذه
- **Gradle ووحدات الأصول (لا نماذج داخل APK):**
  - `build.gradle.kts`: `id("com.android.asset-pack") version "8.11.1" apply false`.
  - `app/build.gradle.kts`: `implementation("com.google.android.play:asset-delivery:2.3.0")` + `assetPacks.addAll(listOf(":assetpacks:whisper_small", ":assetpacks:gemma_mmproj", ":assetpacks:gemma_llm_1", ":assetpacks:gemma_llm_2", ":assetpacks:gemma_llm_3"))`.
  - `settings.gradle.kts`: تضمين الوحدات الخمس.
  - `assetpacks/whisper_small/build.gradle.kts` → `packName = "whisper_small"`، `deliveryType = "fast-follow"` (190MB، تُنزَّل تلقائياً بعد التثبيت من Play).
  - `assetpacks/gemma_mmproj/build.gradle.kts` → `gemma_mmproj`، `on-demand` (557MB).
  - `assetpacks/gemma_llm_1` و`gemma_llm_2` → `on-demand` (1,400,000,000 بايت لكل منهما — تحت حد Play 1.5GB للحزمة الواحدة).
  - `assetpacks/gemma_llm_3` → `on-demand` (549,516,256 بايت؛ مجموع الأجزاء = 3,349,516,256 = حجم نموذج Gemma LLM بالضبط).
  - مجلدات `src/main/assets/` تحتوي `.keep` فقط حالياً — ملفات النماذج (4.1GB) تُوضع لاحقاً بأداة التحضير قبل `bundleRelease`. **APK لا يتغير حجمه بسببها** (الحِزَم تُحزَّم فقط في AAB).
- **`app/src/main/assets/data/asset_packs.json` (جديد):** وصف الحِزَم الخمسة (packName, target, delivery, fileName, sizeBytes, sha256، وpartIndex/عنوان جزئي لـLLM) — المصدر الواحد الذي يقرؤه `AssetPackCatalog` وتطابقه الاختبارات مع Gradle والمانيفست.
- **`app/src/main/java/me/rn0x/qiwam/ai/AssetPackDelivery.kt` (جديد):**
  - `AssetPackCatalog`: تحميل/تحليل الوصف + احتياط مطابق + ثابت `PLAY_PACK_LIMIT_BYTES = 1_500_000_000`.
  - `AssetPackPolicy.shouldEnable(installerPackage, forceDebug)`: التفعيل فقط عند التثبيت من متجر Play (`com.android.vending`) أو مفتاح debug (`qiwam_debug_asset_packs/force_asset_packs`) لاختبار bundletool؛ `forPlay()` يسجّل `play asset packs: enabled=… installer=… forceDebug=… packs=5`.
  - `PlayAssetPackSource`: `AssetPackManagerFactory.getInstance` → `fetch(listOf(pack))` مع `AssetPackStateUpdateListener` للتقدم + `getPackLocation(pack).assetsPath()` (انتظار قصير للاستخراج) + `removePack(packName)`؛ كل الأخطاء مُلتقطة.
  - `AssetPackDelivery.deliver(target, destDir, destFileName, expectedSize, expectedSha256, fetchIfMissing, onProgress)`: يفحص المساحة (نسخة الهدف + حِزَم غير المنزَّلة + 150MB)، ملف مفرد يُنسخ ويتحقق SHA-256، أو 3 أجزاء Gemma تُجمع بالترتيب 1→2→3 في `*.packpart` وتُتحقق البصمة الكاملة ثم تُعاد التسمية إلى المسار المحلي المعتاد، وتُحذف كل حزمة بعد نسخها (تحرير المساحة)؛ أي فشل → `false` فيرجع المتصل تلقائياً إلى HTTP.
- **الدمج في `ModelDownloadManager.kt`:** `assetDelivery = AssetPackDelivery.forPlay(appContext)`؛ قبل طلب HTTP لكل من `vlm_llm`/`vlm_mmproj` تُجرَّب الحزمة (`tryAssetPack` مع حالة `PREPARING/DOWNLOADING` وتحديث إشعار الخدمة والنسبة، ومقاييس `downloaded`)، وعند النجاح `COMPLETED`، وعند الفشل يُعاد الضبط ثم يكمل `downloadAndVerify`. `downloadAndVerify` يبني روابطه عبر `MirrorConfig.expand(spec.urls, spec.fileName, MirrorConfig.readEntries(appContext))`.
- **الدمج في `SpeechModelManager.kt`:** ثابت `URL_MIRROR = https://hf-mirror.com/ggerganov/whisper.cpp/resolve/main/$FILE_NAME` و`URLS = listOf(URL_MAIN, URL_MIRROR)`؛ عند الإقلاع تنسخ الخلفية حزمة Whisper المثبتة (fast-follow) بلا إنترنت لتكون جاهزة (`deliverFromPacks(fetchIfMissing = false)`)؛ `startDownload` تجرّب حزمة Play (`fetchIfMissing = true`) أولاً وإلا تنزّل عبر قائمة الروابط الموسّعة بـ`MirrorConfig` (محاولتان لكل رابط، انتقال فوري عند 404/403/401، استئناف Range، رسائل عربية كما هي).
- **المرايا (`VlmTier.kt` + `ModelManifest.kt` + `model_manifest.json` + `MirrorConfig.kt`):**
  - `VlmModelFile` صار فيه `mirrors: List<String> = emptyList()` و`val urls = listOf(url) + mirrors`؛ Gemma LLM وmmproj أضيف لهما `https://hf-mirror.com/...` بنفس المسار.
  - `model_manifest.json`: `urls` لكل ملف = رابط HF الأساسي ثم `hf-mirror.com`؛ تحديث `mirrorNote` يشرح حِزَم Play + المرايا.
  - `ModelManifest.fallback()` يستخدم `g.llm.urls` / `g.mmproj.urls`.
  - `MirrorConfig.kt` (جديد): ملف `smart_models/mirrors.txt` في مجلد التطبيق على الذاكرة (سطر لكل مدخل: نطاق مرآة يعكس مسار كل رابط أصلي، أو رابط مباشر لملف اسمه مطابق فقط؛ `#` تعليق؛ حد 20؛ بلا تكرار؛ الروابط الأصلية أولاً ثم مرايا المستخدم).
- **الأداة:** `tools/models/prepare_asset_packs.py` (جديد) + `assetpacks/README.md` (جديد): تنزيل/استئناف/تجربة الروابط والمرآة، تحقق SHA-256، تقسيم Gemma LLM إلى الأجزاء الثلاثة في `assetpacks/gemma_llm_1..3/src/main/assets/`، تحقق أن تجميع الأجزاء يطابق بصمة المانيفست، و`--check` للتحقق دون تنزيل.
- **النصوص (عربية فقط):** `AboutInfoScreens.kt` (بند سياسة الخصوصية «الإنترنت والنماذج المحلية» + سطرا التراخيص لـGemma وWhisper يذكران حِزَم متجر جوجل بلاي والمرايا)، `LocalModelGuide.kt` (متطلبات Gemma وWhisper تذكر حِزَم Play/التنزيل المباشر والمرايا). لا إيموجي ولا نصوص لاتينية زائدة.

## 2) الملفات
| الملف | التغيير |
|---|---|
| `build.gradle.kts` | `com.android.asset-pack` 8.11.1 |
| `settings.gradle.kts` | تضمين 5 وحدات `:assetpacks:*` |
| `app/build.gradle.kts` | `asset-delivery:2.3.0` + `assetPacks.addAll(...)` |
| `assetpacks/<5 packs>/build.gradle.kts` + `src/main/assets/.keep` | وحدات الحِزَم (fast-follow/on-demand) |
| `app/src/main/assets/data/asset_packs.json` | جديد: وصف الحِزَم |
| `app/src/main/assets/data/model_manifest.json` | مرايا `hf-mirror.com` لكل ملفات Gemma + شرح |
| `app/src/main/java/me/rn0x/qiwam/ai/AssetPackDelivery.kt` | جديد: الكتالوج/السياسة/مصدر Play/التسليم والتجميع والتحقق |
| `app/src/main/java/me/rn0x/qiwam/ai/MirrorConfig.kt` | جديد: مرايا المستخدم من `smart_models/mirrors.txt` |
| `app/src/main/java/me/rn0x/qiwam/ai/VlmTier.kt` | `VlmModelFile.mirrors` و`urls` + مرآة Gemma/الرؤية |
| `app/src/main/java/me/rn0x/qiwam/ai/ModelManifest.kt` | الاحتياط يستخدم `urls` |
| `app/src/main/java/me/rn0x/qiwam/ai/ModelDownloadManager.kt` | تجربة حِزَم Play قبل HTTP + `MirrorConfig.expand` |
| `app/src/main/java/me/rn0x/qiwam/ai/SpeechModelManager.kt` | حزمة Whisper fast-follow + `URL_MIRROR`/`URLS` + `MirrorConfig` |
| `app/src/main/java/me/rn0x/qiwam/ai/LocalModelGuide.kt` | نصوص المتطلبات |
| `app/src/main/java/me/rn0x/qiwam/ui/screens/AboutInfoScreens.kt` | الخصوصية + التراخيص (بلا تغيير تصميم) |
| `app/src/test/java/me/rn0x/qiwam/AssetPackTest.kt` | جديد: 14 اختباراً |
| `app/src/test/java/me/rn0x/qiwam/MirrorConfigTest.kt` | جديد: 7 اختبارات |
| `tools/models/prepare_asset_packs.py` + `assetpacks/README.md` | جديد: أداة تجهيز الحِزَم وتوثيقها |
| `tools/verify-model.ps1` | 16 فحصاً للمرحلة 51 (UTF-8 مع BOM) |
| التوثيق: `README.md`، `Plan.md`، `docs/DELIVERY.md`، `docs/TESTING.md`، `docs/ARCHITECTURE.md`، `docs/USER_GUIDE.md`، `docs/PLAY_COMPLIANCE.md`، `docs/LICENSES.md` | تحديث |
| `docs/benchmarks/phase51_phone_logs.txt`، `phase51_emulator_logs.txt` | الأدلة |

## 3) الاختبارات
- **جديد `AssetPackTest` (14):** وصف الحِزَم ومطابقته للاحتياط المدمج؛ حد Play 1.5GB لكل حزمة؛ Whisper يطابق `SpeechModelManager`؛ mmproj يطابق المانيفست؛ أجزاء Gemma 1..3 ومجموعها 3,349,516,256؛ وحدات Gradle/الإعدادات/الربط؛ بوابة `AssetPackPolicy` (Play فقط + debug force)؛ مرايا المانيفست الأساسية+المرآة؛ قائمة Whisper `URLS`؛ نسخ ملف مفرد + تحقق + حذف الحزمة؛ تجميع 3 أجزاء بترتيب معكوس + تحقق SHA-256 + حذف الكل + تقدّم غير متناقص؛ رفض بصمة خاطئة بلا هدف/مؤقت؛ رفض خطأ الحجم/الغياب دون اتصال؛ تعطيل المصدر/هدف غير معروف.
- **جديد `MirrorConfigTest` (7):** ترتيب الأصلي بلا مرايا؛ نطاق مرآة يعكس مسارات HF؛ قاعدة بمسار بادئة؛ الروابط المباشرة لاسم الملف نفسه فقط؛ تجاهل التعليقات/غير http/التكرار؛ سقف المدخلات والقص؛ توسيع روابط Gemma الحقيقية من المانيفست إلى 3 روابط (HF ثم hf-mirror ثم مرآة المستخدم).
- **الإجمالي:** **247/247 اختباراً في 32 فئة، 0 فشل**.
- **`tools/verify-model.ps1`:** `VERIFY OK` مع فحوص المرحلة 51.

## 4) التحقق الفعلي
- **البناء:** APK **264,377,297 بايت** بُني **26 ديسمبر 2026 07:00:19** — **لا GGUF/Whisper داخله** (FoodSeg103 ONNX 27.6MB فقط في `assets/models`).
- **الهاتف `733a49a8` (Xiaomi 24030PN60G، Android 16):** ثُبّتت النسخة على الهاتف `733a49a8` (Xiaomi 24030PN60G، Android 16) في 07:01:45 (تثبيت يدوي عبر adb خلال 12.4 ثانية) — `QiwamModels: play asset packs: enabled=false installer=null forceDebug=false packs=5` (تثبيت يدوي فلا تُستدعى حِزَم Play إطلاقاً وبلا أي طلب شبكة)، `QiwamCatalog: selfcheck search(حليب)=15323 first=حليب جودة uht لتر lookupOk=true catsSum=518251 in 787ms`، بيانات المستخدم سليمة (27 وجبة، 19 ماء، 4 قياسات، تمرينان، 4 وجبات محلّلة، products=0، user_version=3، خطوات 2026-12-26 = 1,161/0.82كم/11د/72 سعرة)، `StepCounterService` أمامية والإشعار الدائم يعمل، 0 FATAL. APK على الجهاز 264,377,297 بايت ولا يحتوي أي GGUF/Whisper (فقط `foodseg_deeplab_r50_int8.onnx`).
  - السجل: `docs/benchmarks/phase51_phone_logs.txt`.
- **المحاكي `emulator-5554` (Android 15/API 35، 2.5GB RAM، بلا متجر Play):** ثُبّتت النسخة على `emulator-5554` (Android 15/API 35، 2.5GB RAM، بلا متجر Play) في 07:02:10 (Success)، `QiwamModels: play asset packs: enabled=false installer=null forceDebug=false packs=5`، `QiwamCatalog: selfcheck search(حليب)=15323 first=حليب جودة uht لتر lookupOk=true catsSum=518251 in 1029ms`، `MainActivity` في المقدمة، 0 FATAL.
  - السجل: `docs/benchmarks/phase51_emulator_logs.txt`.
- **أداة التحضير:** `python -X utf8 tools\models\prepare_asset_packs.py --check` قبل التنزيل = `CHECK: ناقص` لقائمة الحِزَم الخمس (متوقع؛ التنزيل 4.1GB يحدث عند التحضير للنشر على Play).
- **فحص المرايا:** `hf-mirror.com` أعاد 308 → `huggingface.co` من شبكة التطوير؛ لذلك المرايا المستقلة الفعلية هي حِزَم Play أو `mirrors.txt`.

## 5) ملاحظات
- **لماذا لا تُدمج النماذج في APK؟** Gemma 3.91GB + Whisper 190MB = 4.1GB > حدود Play (تثبيت وقت التثبيت 4GB إجمالاً مع الأساسية، و1.5GB للحزمة الواحدة)، وتجربة مستخدم سيئة لأجهزة <6GB؛ حِزَم Play تعطي نفس نتيجة «بلا تنزيل يدوي» وتستضيفها جوجل فلا رابط ينكسر.
- **قسمة Gemma LLM:** حزمة Play واحدة لا تتجاوز 1.5GB، لذلك 3 أجزاء بايتية ≤1.40GB تُجمع في التطبيق بترتيب `partIndex` وتُتحقق بصمتها الكاملة قبل الاستخدام؛ تُحذف الحِزَم بعد النسخ (ذروة المساحة أثناء التجهيز ≈ حجم الهدف + أكبر جزء ≈ 4.75GB، ويفحص `deliver` المساحة الحرة ويرجع إلى HTTP عند عدم كفايتها).
- **التفعيل على Play:** يعتمد `AssetPackPolicy` على `installerPackageName == com.android.vending`؛ في الاختبار المحلي عبر `bundletool --local-testing` أو AAB تجريبي يُستخدم المفتاح `qiwam_debug_asset_packs/force_asset_packs=true` (نسخ debug فقط).
- **نُزّلت ملفات النماذج (4.1GB) وفُعِّلت الحِزَم في 26 ديسمبر 2026** بأمر `python -X utf8 tools\models\prepare_asset_packs.py` (نجح `PREP_EXIT=0`؛ السرعة ≈10.7MB/ث، من Hugging Face الأساسي؛ أُصلح خطأ عدّ البايتات في أداة التحضير أولاً). الملفات الموضوعة في `assetpacks/*/src/main/assets/` (وتحقق `--check` = `CHECK: OK — كل الملفات جاهزة`):
  - `whisper_small/src/main/assets/ggml-small-q5_1.bin` — 190,085,487 بايت (SHA-256 مطابق لـ`SpeechModelManager.SHA256`).
  - `gemma_mmproj/src/main/assets/mmproj-gemma-4-E2B-it-Q8_0.gguf` — 557,368,096 بايت.
  - `gemma_llm_1/src/main/assets/gemma-4-E2B_q4_0-it.gguf.part1` — 1,400,000,000 بايت.
  - `gemma_llm_2/src/main/assets/gemma-4-E2B_q4_0-it.gguf.part2` — 1,400,000,000 بايت.
  - `gemma_llm_3/src/main/assets/gemma-4-E2B_q4_0-it.gguf.part3` — 549,516,256 بايت.
  - **الإجمالي:** 4,096,969,839 بايت؛ وأثبتت الأداة أن تجميع الأجزاء الثلاثة يطابق بصمة المانيفست `fa401b55…6634` (وأُزيلت نسخة المخزن المؤقت `.cache` بعد النجاح). السجل: `docs/benchmarks/phase51_prepare_asset_packs.txt`.
- **بيانات المستخدم لم تُمس** (انظر سجل الهاتف) وقاعدة المكتبة `2026-12-26.2` كما هي؛ مخطط Room لم يتغير (`user_version=3`).
- **APK debug بلا نماذج:** بما أن النماذج لم تكن مدمجة أصلاً، فالحجم المتوقع قريب من المرحلة 50 (يزيد قليلاً بمكتبة Play Core).

## 6) الخطوات التالية (عند النشر على Play)
1. ~~`python -X utf8 tools\models\prepare_asset_packs.py`~~ — **تمت في 26 ديسمبر 2026** (`--check` = OK؛ الملفات جاهزة داخل `assetpacks/*/src/main/assets/`، الإجمالي 4,096,969,839 بايت).
2. إنشاء توقيع إصدار + `gradlew bundleRelease` ثم رفع `app-release.aab` (وليس APK) على Play Console؛ الحِزَم الخمس تُستضاف تلقائياً.
3. اختبار داخلي (Internal testing) من Play للتأكد من `enabled=true installer=com.android.vending` وتنزيل `whisper_small` تلقائياً ثم حِزَم Gemma عند بدء تجهيز الذكاء المحلي.
4. إن رغب المالك بمرآة خاصة: رفع النسخ على نطاقه ووضع رابطه في `mirrors.txt` (أو إضافته في `model_manifest.json`/`VlmTier.kt`/`SpeechModelManager.kt` و`prepare_asset_packs.py` يقرأ المانيفست تلقائياً).

## 7) التوقيع والنشر على Google Play (إضافة 26 ديسمبر 2026)
- **ملفات أُنشئت:** `qiwam.keystore` (PKCS12، RSA 4096، SHA256withRSA، Alias `qiwam`، صالح 2026-12-26 → 2054-05-13، SHA-256 `37:AC:79:84:36:E3:9D:C9:6C:73:89:D5:A6:E5:4A:C0:4F:B5:D9:5C:3F:54:8E:1F:B8:13:AF:1A:23:BE:BB:2B`) + `build.json` (كلمة مرور عشوائية 28 حرفاً داخله فقط) + `build.example.json` (قالب بقيم مكانية، آمن للمشاركة). **`build.json` و`qiwam.keystore` ممنوعان من النشر** وأُضيفا مع `*.keystore/*.jks/*.p12/*.pepk` وملفات حِزَم النماذج ومخزن التنزيل إلى `.gitignore`.
- **`app/build.gradle.kts`:** قراءة `build.json` عبر `JsonSlurper` وإنشاء `signingConfigs.release` (storeFile/storePassword/keyAlias/keyPassword) وربطه بـ`buildTypes.release`؛ مهمات Release تتوقف برسالة واضحة إن غاب `build.json` أو ملف المفتاح؛ `assembleDebug` لا يتأثر.
- **التحقق الفعلي:** `gradlew :app:signingReport` = `Variant: release → Config: release → Store: …\qiwam.keystore → Alias: qiwam → SHA-256: 37:AC:79:…:2B`؛ `gradlew bundleRelease` = `BUILD SUCCESSFUL` (7د 4ث) وأنتج AAB موقّعاً 148,302,911 بايت يحتوي `base` + وحدات الحِزَم الخمس (`whisper_small`, `gemma_mmproj`, `gemma_llm_1..3`) ثم **حُذف الـAAB التجريبي** لأن الحِزَم كانت فارغة (`.keep` فقط) ولا يجب رفعه قبل تشغيل `prepare_asset_packs.py`.
- **الدليل الكامل للرفع:** `docs/SIGNING_AND_PLAY_UPLOAD.md` (تجهيز الحِزَم → bundleRelease → رفع AAB فقط → الحِزَم تُستضاف لدى Google → Internal testing → متطلبات Play Console → الأسرار والنسخ الاحتياطي).
- **بناء الـAAB النهائي بالحِزَم الكاملة (26 ديسمبر 2026 15:22:35):** `gradlew bundleRelease` = `BUILD SUCCESSFUL` في 7د 22ث؛ `app/build/outputs/bundle/release/app-release.aab` = **3,840,447,708 بايت (3.58GB)** وموقّع بمفتاح `qiwam` (SHA-256 `37:AC:79:…:2B`، `keytool -printcert -jarfile` = `CN=Qiwam, OU=Mobile, O=rn0x, L=Riyadh, C=SA`)؛ يحتوي `base` + الحِزَم الخمس بملفات نماذجها كاملة (`4,096,969,839` بايت) ولا يحتوي `build.json`/`qiwam.keystore`؛ المضغوط: base 142.6MB، whisper 184.1MB، mmproj 318.2MB، gemma_llm_1 1324.7MB، gemma_llm_2 1339.0MB، gemma_llm_3 526.2MB (كلها تحت حدود Play: 500MB للأساسية و1.5GB لكل حزمة). السجل: `docs/benchmarks/phase51_bundle_release.txt`. **الخطوة المتبقية للمالك: رفع هذا الملف في Play Console فقط.**
