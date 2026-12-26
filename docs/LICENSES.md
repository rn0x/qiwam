# التراخيص والمصادر — تطبيق «قِوام» (QIWAM)

> **آخر تحديث:** 26 ديسمبر 2026 — يطابق صفحة «التراخيص والمصادر» داخل التطبيق (المرحلة 48: أُضيفت مكتبة المنتجات الغذائية بالباركود).

## 1. نماذج الذكاء المحلية

| النموذج | الملف/المكوّنات | المصدر | الحجم | الترخيص | التضمين |
|---|---|---|---|---|---|
| Gemma 4 E2B (QAT Q4_0 + مشفّر بصري mmproj Q8_0) | `gemma-4-E2B_q4_0-it.gguf` + `mmproj-gemma-4-E2B-it-Q8_0.gguf` | Hugging Face: `google/gemma-4-E2B-it-qat-q4_0-gguf` + `ggml-org/gemma-4-E2B-it-GGUF` | 3.91 GB | Apache-2.0 | يُنزَّل مرة واحدة باختيار المستخدم |
| FoodSeg103 — DeepLabV3+ ResNet50 (int8) | `foodseg_deeplab_r50_int8.onnx` (104 أصناف) | `mawiie/foodseg103-deeplabv3plus-resnet50` | 27.6 MB | MIT | **مدمج داخل التطبيق** |
| Whisper Small — ggml-small-q5_1 | `ggml-small-q5_1.bin` | Hugging Face: `ggerganov/whisper.cpp` | 190 MB | MIT | يُنزَّل مرة واحدة باختيار المستخدم |
| محركا التشغيل | `libqiwam_vlm*.so` + `libqiwam_whisper*.so` | llama.cpp + whisper.cpp | — | MIT | مدمجان داخل التطبيق |

- التفاصيل الكاملة للمعمارية والتقييم: `docs/AI_MODELS.md`.
- بصمات SHA-256 للملفات مثبتة في `app/src/main/assets/data/model_manifest.json` و`SpeechModelManager.kt`.

## 2. قاعدة الغذاء الموحّدة (9,038 عنصراً — الإصدار 3)
الملف: `app/src/main/assets/data/nutrition/nutrition_db.json` (4,775,687 بايت، SHA-256 `0d165901604fe6ecea9d6c23596da921d5ceab34f1569facab2abb12d3e58abe`).

| المصدر | عدد العناصر | الترخيص |
|---|---|---|
| USDA FoodData Central — SR Legacy + Foundation | 2,947 | ملك عام أمريكي (CC0) |
| UK CoFID 2021 (McCance & Widdowson's) | 2,630 | Open Government Licence v3 |
| Australia AFCD Release 3 (FSANZ) | 1,538 | CC BY 3.0 AU |
| FAO/INFOODS WAFCT 2019 | 1,012 | إسناد FAO |
| Kaggle Egyptian Food & Drinks (عربي/إنجليزي) | 754 | CC0 |
| SFDA Saudi Food Composition Tables 2026 (وصفات مستخرجة) | 93 | إسناد |
| Open Food Facts (منتجات عربية) | 8 | ODbL |
| عناصر قِوام المنسّقة (22 أساسياً + 34 شائعاً) | 56 | داخلية |
| **الإجمالي** | **9,038** | بعد إزالة 103 تكرارات حقيقية |

- تُدمج الأسماء العربية والمرادفات وحقول الخطة والوسوم محلياً وقت البناء؛ لا تُرسل قاعدة الغذاء لأي جهة.
- التقرير التفصيلي: `docs/reports/nutrition_db_report.json` و`docs/AI_MODELS.md`.

## 3. مكتبة المنتجات الغذائية بالباركود (518,251 منتجاً — الإصدار 2026-12-26.2)
الملف: `app/src/main/assets/data/barcode_catalog.db` (201,461,760 بايت ≈ 192.1 ميجابايت) + `barcode_catalog_meta.json` (وصف الفئات والعينات وإحصاءات المنتجات العربية `arabProducts` وبادئات GS1 `gs1PrefixCounts`).

| المصدر | عدد المنتجات بعد الدمج | الترخيص | ملاحظات |
|---|---|---|---|
| Open Food Facts — قاعدة المنتجات الغذائية العالمية (parquet `openfoodfacts/product-database`) | 142,529 | ODbL / DbCL (المحتوى) | منتجات السعودية والخليج والدول العربية (22 دولة عربية + بادئات GS1 العربية) + منتجات بأسماء عربية + المنتجات العالمية الشائعة (≥5 مسحات)؛ تشمل المشروبات غير الكحولية كاملة بعد إصلاح الاستبعاد الخاطئ، وتستبعد المشروبات الكحولية والمنتجات غير الغذائية |
| USDA FoodData Central — Branded Foods (إصدار 29 أكتوبر 2026) | 375,722 | ملك عام أمريكي (CC0) | منتجات أمريكية وعالمية بالباركود (GTIN/UPC) والقيم الغذائية والمكوّنات؛ بعد إزالة التكرار حسب الباركود |
| **الإجمالي المدمج** | **518,251** | — | **26 فئة حسب نوع المنتج (لا حسب البلد)** • **32,974 منتجاً عربياً** • 3,198 اسماً عربياً • 0 باركود غير صالح / 0 مكرر • يُقرأ محلياً دون إنترنت |

- **التصنيف حسب نوع المنتج:** ألبان وأجبان، بيض، مياه، مشروبات غازية وطاقة، عصائر ومشروبات، قهوة وشاي، مخبوزات، حلويات وشوكولاتة، بسكويت وكيك، مثلجات، وجبات خفيفة ومقرمشات، مكسرات وبذور، حبوب وإفطار، أرز ومكرونة وحبوب، زيوت وسمن، صلصات وتوابل، معلبات ومحفوظات، لحوم ودواجن، أسماك ومأكولات بحرية، فواكه وخضروات، تمور وعسل، وجبات جاهزة ومجمدة، أغذية الأطفال، مكملات غذائية وبروتين، بدائل نباتية، منتجات أخرى.
- **أداة البناء (قابلة للتكرار):** `tools/catalog/build_product_catalog.py` (تقرير البناء: `docs/benchmarks/phase48_catalog_build_report.json`): تتحقق من رقم التحقق للباركود (EAN/UPC/GTIN)، تنقّي القيم الغذائية غير المنطقية، تدمج المصدرين حسب الأفضلية (العربي/الخليجي ثم الأمريكي)، وتُطبّع النص العربي واللاتيني للبحث، وتضيف مرادفات بحث عربية (بيبسي/كوكاكولا/ميرندا/حليب/عصير... + أسماء العلامات والكلمات الشائعة) في عمود `search` فقط دون تغيير الأسماء المعروضة.
- **الاستخدام في التطبيق:** `data/catalog/ProductCatalog.kt` ينسخ القاعدة مرة واحدة إلى `filesDir/catalog/` ثم يفتحها للقراءة فقط (بحث فوري بالباركود، تصفّح حسب الفئة مع ترتيب حسب الشهرة، بحث عربي مُطبَّع). لا يُرسل أي باركود أو بحث إلى الإنترنت. العلامات التجارية والأسماء ملك لأصحابها، والقيم الغذائية تقريبية حسب ملصق المنتج.

## 4. بيانات التمارين والصور
- **free-exercise-db** — `github.com/yuhonas/free-exercise-db` — ترخيص **Unlicense** (ملكية عامة): 177 تمريناً مترجماً ومصنّفاً عربياً + إطارات توضيحية.
- **Wikimedia Commons** — صور العضلات (16) والمعدات (21) — بتراخيص CC BY-SA 3.0 / CC BY-SA 2.1 JP / CC BY / CC0 / Public Domain؛ الإسناد التفصيلي لكل صورة في `app/src/main/assets/licenses/TRAINING_DATA_CREDITS.md`.
- **صور الوجبات (27 صورة WebP 512×512)** — Wikimedia Commons + FoodiesFeed — CC0 / CC BY 4.0 / CC BY-SA 4.0؛ الإسناد التفصيلي في `app/src/main/assets/licenses/MEAL_IMAGES_CREDITS.md`.
- **جداول الوجبات (45 جدولاً × 4 وجبات)** — مولّدة محلياً من قاعدة الغذاء ومكوّنات USDA SR Legacy؛ أدوات التوليد في `tools/meal_tables/`.

## 5. الخطوط والأيقونات
- **خط Tajawal** (Regular / Medium / Bold / ExtraBold) — Google Fonts — **SIL Open Font License 1.1** — مضمّن داخل التطبيق.
- **أيقونات Material Symbols / Material Icons** — Google — **Apache-2.0** — مضمّنة عبر `material-icons-extended`.
- شعار قِوام 3.0 — عمل أصلي للمشروع (رسم متجهي وCompose/PDF/بطاقات مشاركة).

## 6. المكتبات البرمجية مفتوحة المصدر
| المكتبة | المالك | الترخيص |
|---|---|---|
| Kotlin و Kotlin Coroutines | JetBrains | Apache-2.0 |
| Jetpack Compose / Material 3 | Android / Google | Apache-2.0 |
| Room و DataStore و WorkManager | AndroidX | Apache-2.0 |
| CameraX و Navigation و Lifecycle | AndroidX | Apache-2.0 |
| Health Connect Client | AndroidX | Apache-2.0 |
| ONNX Runtime Android | Microsoft | MIT |
| Coil (تحميل الصور) | Coil | Apache-2.0 |
| ZXing Core (الباركود) | ZXing | Apache-2.0 |
| Gson و Guava ListenableFuture | Google | Apache-2.0 |
| SnakeYAML | SnakeYAML | Apache-2.0 |
| JUnit (اختبارات التطوير فقط) | JUnit | EPL 1.0 |
| Play Asset Delivery (توصيل حِزَم الأصول من متجر جوجل بلاي) | Google Play Core | Google Play Core SDK Terms |

## 7. ملاحظات
- جميع العلامات التجارية والأسماء ملك لأصحابها. لا يتبع قِوام أي جهة من مزوّدي البيانات أو النماذج ولا يضمنهم بأي شكل.
- قِوام أداة إرشادية للتوعية والمتابعة الشخصية وليست جهازاً طبياً ولا بديلاً عن استشارة طبيب أو أخصائي تغذية.
- للتواصل: **ريان المالكي (rn0x)** — واتساب +966553556010 — البريد rn0x.me@gmail.com.
