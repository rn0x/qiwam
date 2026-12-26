# تجهيز بيئة OpenCode لمشروع «قِوام» — الدليل العملي

> تم إعداد هذا المشروع ليعمل بمنظومة وكلاء ومهارات وأوامر وأدوات جاهزة لدورة تطوير كاملة: تحليل → تصميم → بحث → برمجة → اختبار → مراجعة → توثيق → تسليم.

---

## 1. البيئة التي تم التحقق منها فعلياً
| العنصر | القيمة |
|---|---|
| نظام التشغيل | Windows (PowerShell 5.1) |
| Node / npm | v26.10.0 / 11.19.1 |
| Git | 2.55.0 |
| Python | 3.14.7 (مع pymupdf لفحص PDF، Pillow لفحص الصور) |
| Java | OpenJDK 17.0.21 (Corretto) |
| Gradle | 8.9 مثبت + Gradle Wrapper 8.13 في المشروع |
| Android SDK | `C:\Android\sdk` — platforms: android-35, android-36؛ build-tools 34.0.0, 35.0.0؛ NDK؛ CMake |
| ADB | `C:\Android\sdk\platform-tools\adb.exe` |
| المحاكي | `emulator-5554` — Android 15 (API 35)، x86_64، شاشة 1080×2400، كثافة 420dpi، ذاكرة ~2.5GB، بدون Google Play Services، به حساس accelerometer فقط (لا يوجد step counter) |
| OpenCode | OpenCode Desktop 2.4.4 (V2 config schema) |

### أدوات OpenCode المدمجة التي تم التحقق من عملها في هذه البيئة
| الأداة | الاستخدام في المشروع |
|---|---|
| `shell` (PowerShell) | Gradle، ADB، تثبيت APK، لقطات الشاشة، uiautomator dump، logcat، تشغيل سكربتات `tools/` |
| `read` / `write` / `edit` | قراءة وكتابة ملفات Kotlin/XML/JSON/التوثيق |
| `grep` / `glob` | البحث السريع في الشيفرة (مثل البحث عن مواضع توقيع المطوّر لإزالته من المخرجات) |
| `webfetch` / `websearch` | توثيق OpenCode V2، توثيق Health Connect، التحقق من النماذج والمكتبات |
| `subagent` | تشغيل باحث تقني مستقل (research-scout/general) لفحص نماذج الطعام وقياسها عملياً وإعداد تقرير |
| `skill` | تحميل مهارات المشروع تلقائياً (ظهرت 6 مهارات في قائمة المهارات المتاحة) |
| `execute` (Code Mode) | تنسيق استدعاءات الأدوات عند الحاجة |

---

## 2. ملفات إعداد OpenCode في المشروع
```text
opencode.json                     إعداد المشروع (V2 schema) + الأوامر + ضغط السياق + watcher
AGENTS.md                         دليل الوكلاء والحقائق التقنية وقواعد العمل
docs/PROJECT_RULES.md             قواعد مختصرة تُحمَّل تلقائياً
.opencode/
├── agents/                       9 وكلاء (المنسّق + 8 متخصصين)
│   ├── qiwam-lead.md             (Primary) المنسّق الرئيسي
│   ├── product-architect.md      المعمارية والمنتج
│   ├── ui-ux-designer.md         التصميم وتجربة المستخدم RTL
│   ├── android-engineer.md       تنفيذ Kotlin/Compose والبناء
│   ├── ai-engineer.md            النماذج المحلية وONNX والقياس
│   ├── nutrition-scientist.md    مراجعة التغذية والتمارين
│   ├── qa-reviewer.md            مراجعة مستقلة (بدون صلاحية تعديل)
│   ├── research-scout.md         بحث وتحقق من النماذج والمكتبات (بدون تعديل)
│   └── docs-writer.md            التوثيق وPlan وسجل التسليم
├── skills/                       6 مهارات (تُكتشف تلقائياً)
│   ├── android-compose-architecture/SKILL.md
│   ├── local-ai-models/SKILL.md
│   ├── nutrition-exercise-domain/SKILL.md
│   ├── qa-android-release/SKILL.md
│   ├── brand-qiwam/SKILL.md
│   └── context-handoff/SKILL.md
└── commands/                     (اختياري) الأوامر معرّفة في opencode.json
```

### الأوامر الجاهزة (اكتبها داخل OpenCode)
| الأمر | الوظيفة |
|---|---|
| `/phase-check <رقم المرحلة>` | التحقق من معايير قبول مرحلة في `Plan.md` وإصلاح أي فشل |
| `/handoff` | توليد ملخص تسليم مضغوط وفق قالب ضغط السياق |
| `/benchmark-models` | إعادة تشغيل مقارنة النماذج وتحديث `docs/AI_MODELS.md` |
| `/review-app` | مراجعة جودة شاملة وفق مهارة `qa-android-release` |

### ضبط ضغط السياق
في `opencode.json`:
```json
"compaction": { "auto": true, "keep": { "tokens": 15000 }, "buffer": "15%" }
```
مع بروتوكول Handoff في `.opencode/skills/context-handoff/SKILL.md` (ملخص ≤25 سطراً: القرارات، الملفات، الأدلة، المخاطر، الخطوة التالية).

---

## 3. أدوات المشروع (Scripts) وكيفية استخدامها
| الأداة | الأمر | الوظيفة |
|---|---|---|
| البناء والاختبار | `.\tools\build.ps1` | يشغّل `testDebugUnitTest assembleDebug` ويطبع مسار APK وحجمه |
| التثبيت والتشغيل | `.\tools\install-run.ps1` | يثبّت APK على المحاكي، يطلقه، ويفحص logcat من FATAL |
| فحص الدخان | `.\tools\qa-smoke.ps1 -Name smoke_home` | يلتقط لقطة شاشة + شجرة UI ويطبع النصوص الظاهرة ويفحص الأعطال |
| حالة المشروع | `.\tools\project-status.ps1` | عدد ملفات Kotlin، نتائج الاختبارات، حجم APK، عدد اللقطات، إحصاء البذور وبصمة النموذج |
| التحقق من النموذج | `.\tools\verify-model.ps1 -CheckRemote` | يتحقق من قاعدة الغذاء الموحّدة (9,141 عنصراً، 0 حقل عربي ناقص، sha مطابق للتقرير) ومن نموذج تقسيم FoodSeg103 int8 المدمج (27,553,815 بايت) ومن `model_manifest.json` r5 (Gemma 4 E2B llm/mmproj بالبصمات والأحجام الرسمية، إجمالي الإعداد 3,934,438,167 بايت) ومن غياب كل أصول النظام القديم (Food-101/CalorieK/e5/kb) ومن مكتبات الجسر 2.0 |
erify-model.ps1 -CheckRemote` | يتحقق من حزمة المعرفة (3,847 عنصراً/9,379 مرادفاً/420 قالباً/36 منسّقاً phase22) ومن كتالوج الفئات الثلاث (LIGHT 0.70GB، STRONG 1.67GB، PRO 3.23GB، 8 ملفات، r4) ومن وجود Food-101 المدمج وغياب CalorieK ومن مكتبات الجسر 1.2 |
| حزمة البيانات الآلية | `powershell -ExecutionPolicy Bypass -File tools\datapack\make.ps1 -Target data` | تنزيل المصادر (USDA/FoodOn/OFF/SFCT/Bahrain/FAO/Egyptian/IPNA/RACC/HF) ← تحويل ONNX (CalorieK/e5/Food-101) ← بناء `assets/data/kb` ← المانيفست ← التحقق الآلي (`docs/reports/datapack_report.json`) |
| تقييم النظام | `powershell -ExecutionPolicy Bypass -File tools\datapack\make.ps1 -Target eval` | تشغيل التقييم الآلي (CalorieBench/MM-Food-100K + مخرجات VLM المجمّدة) ← `docs/reports/eval_report.json` و`docs/benchmarks/phase16_eval_table.txt` |
| خادم النماذج المحلي | `python tools\datapack\serve_models.py` | اختياري للاختبار فقط؛ لم يعد مطلوباً للاستخدام العادي بعد تضمين Food-101 داخل APK (`assets/models/`) وإزالة CalorieK |


| توليد البذور | `python tools\generate_seed_data.py` | يعيد توليد ملفات `assets/data/*.json` الأساسية (تنبيه: لا يشمل إضافات foods.json الجديدة من build_vision_assets.py) |
| صور القياس | `tools/benchmark_images/` | 28 صورة Food-101 validation مستخدمة في التحقق من النماذج |

> ملاحظة: أدوات المشروع تغلّف أوامر ADB/Gradle القياسية ولا تحتاج أي تثبيت إضافي. يمكن للوكلاء استدعاؤها عبر أداة `shell` مباشرة.

### أوامر ADB/Gradle مباشرة
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug --console=plain
& C:\Android\sdk\platform-tools\adb.exe install -r app\build\outputs\apk\debug\app-debug.apk
& C:\Android\sdk\platform-tools\adb.exe shell am start -n me.rn0x.qiwam/.MainActivity
& C:\Android\sdk\platform-tools\adb.exe logcat -d -t 300 | Select-String "FATAL EXCEPTION"
```

---

## 4. كيف يتعاون الوكلاء؟
1. **المنسّق (`qiwam-lead`)** يقرأ `Plan.md` والحالة، يفكّك المهمة، ويستدعي الوكيل الأنسب عبر أداة `subagent` مع سياق مركّز (بدون لصق ملفات كاملة).
2. **دورة المرحلة:** تصميم/تحليل (`product-architect` أو `ui-ux-designer`) ← بحث إن لزم (`research-scout`) ← تنفيذ (`android-engineer` / `ai-engineer`) ← تحقق المجال (`nutrition-scientist`) ← مراجعة مستقلة (`qa-reviewer`) ← توثيق (`docs-writer`) ← قبول المنسّق.
3. **التسليم:** ملخص Handoff مضغوط؛ لا يُطلب من الوكيل إعادة قراءة الملفات المستقرة.
4. **المقاييس:** اختبارات وحدة 68/68 ناجحة، بناء Debug ناجح (183.9MB)، 0 FATAL في التدفقات المختبرة، 18/18 متطلباً موثقاً، لقطات شاشة في `docs/screens/`.

في هذا التنفيذ الفعلي:
- استُدعي وكيل بحث (`general`/باحث تقني) مستقل فحص Hugging Face وGitHub وMaven، ونزّل 9 نماذج مرشحة، واختبرها على 31 صورة Food-101، وفحص محتويات AAR، وأعاد تقريراً بالأرقام والروابط (موثق في `docs/AI_MODELS.md`).
- استُخدمت مهارة `opencode` للتحقق من مخطط V2، و`webfetch/websearch` لتوثيق Health Connect وحل مشكلة «App should support rationale intent».
- نُفّذت المراجعة العملية بالاختبارات وlogcat ولقطات الشاشة وتشغيل التدفقات على المحاكي.

---

## 5. التحقق من صحة الإعداد
- `opencode.json` صالح (JSON) ويشير إلى `AGENTS.md` و`docs/PROJECT_RULES.md`.
- بيئة OpenCode اكتشفت المهارات الستة وأظهرتها ضمن المهارات المتاحة أثناء الجلسة.
- ملفات الوكلاء التسعة تستخدم صيغة V2 (frontmatter: description/mode/permissions/steps).
- الأوامر الأربعة معرّفة في `opencode.json`.
- لا توجد أسرار أو مفاتيح API في الإعداد أو المشروع.

## 6. إعادة إنتاج الجلسة
```powershell
# من جذر المشروع
.\tools\project-status.ps1
.\tools\build.ps1
.\tools\install-run.ps1
```
ثم افتح OpenCode في المجلد واطلب مثلاً: «راجع المرحلة 10 عبر `/phase-check 10`» أو «استخدم qa-reviewer لمراجعة التطبيق».

## 7. أدوات التحليل الحالي (المرحلة 16 + جولة السرعة)

- **ONNX المدمج:** `app/src/main/assets/models/food101_fp16.onnx` فقط (غير مضغوط، `noCompress += "onnx"`) — ينسخه `ModelDownloadManager` إلى `smart_models/shared` عند أول تشغيل مع تحقق SHA-256. **CalorieK أُزيل نهائياً.** `tools/datapack/serve_models.py` يبقى مفيداً للاختبار فقط.
- **`tools/datapack/`**: بناء حزمة المعرفة والنماذج المساندة آلياً: `fetch_sources.py`، `export_onnx.py`، `build_pack.py`، `validate_pack.py`، `eval_pack.py`، `write_manifest.py`، `serve_models.py` (خادم محلي Range لملفات CalorieK/Food-101 مع `adb reverse`)، `make.ps1`، وسكربتات مساعدة. النواتج: `app/src/main/assets/data/kb/` (27.7MB) و`model_manifest.json` و`docs/reports/{datapack_report,eval_report}.json`.
- **`tools/vlm_android/`**: `qiwam_vlm.cpp` + `CMakeLists.txt` + `build_android.ps1` لبناء جسر llama.cpp b13435 + libmtmd. لبناء نسختي arm64:
  `powershell -File tools\vlm_android\build_android.ps1 -LlamaSource <llama.cpp-b13435> -Abi arm64-v8a` (العام)
  `powershell -File tools\vlm_android\build_android.ps1 -LlamaSource <llama.cpp-b13435> -Abi arm64-v8a -ArmArch "armv8.2-a+dotprod+fp16" -OutputName qiwam_vlm_dotprod -BuildRoot "$env:TEMP\qiwam_vlm_dotprod"`
  ثم x86_64 للمحاكي (`-Abi x86_64`). النواتج في `app/src/main/jniLibs/<abi>/` (لا تُدمج GGUF).
- **اختبار النموذج على الهاتف (debug فقط):**
  `adb shell am start -n me.rn0x.qiwam/.debug.DebugVlmActivity --es image /sdcard/Android/data/me.rn0x.qiwam/files/test.jpg --es mode vlm --es tier light|strong [--ei repeat 2]`
  ولمقارنة الخام: `--es mode vlmraw` مع اختياري `--ei threads 4 --ei img_tokens 128`. النتيجة في `/sdcard/Android/data/me.rn0x.qiwam/files/debug_vlm_result.txt` وسجلات `QiwamVlm` (prefill/decode ms). الملفات تحت `app/src/debug` ولا تدخل release.
- النتائج والجداول: `docs/AI_MODELS.md`، `docs/TESTING.md`، `docs/benchmarks/phase16_eval_table.txt` و`phase17_phone_*`، والتسليم: `docs/handoffs/PHASE-16.md`.

### تحديث phase22 — أدوات الدقة الجديدة
- **تقنين الأطعمة الشائعة:** `python tools\datapack\curate_common_foods.py` (idempotent) — يضيف 36 عنصراً أساسياً إلى `food_ontology.json`/`nutrients.json` ويستبدل 574 مصطلحاً/مرادفاً منسّقاً في `aliases_ar.json` ويكتب قواعد variant الآمنة (3 قواعد) ويحدّث `kb_manifest.json`. شغّله بعد أي إعادة بناء للحزمة، ثم حدّث `docs/reports/datapack_report.json`.
- **إعادة بناء جسر JNI (عند تغيير قواعد GBNF/الرسالة):** استخدم `tools\vlm_android\build_android.ps1` مع `-LlamaSource` لمجلد llama.cpp b13435، لثلاث معماريات: `arm64-v8a` عام (`qiwam_vlm`)، `arm64-v8a` مع `-ArmArch armv8.2-a+dotprod+fp16 -OutputName qiwam_vlm_dotprod`، و`x86_64` (`qiwam_vlm`). الإصدار الحالي: **bridge 1.2 (unit schema, max 6 items)**.
- **تقييم سطح المكتب للنماذج:** `C:\Users\rn0x\AppData\Local\Temp\opencode\qiwam_ai\phase22_eval.py` يستخدم `llama-mtmd-cli` مع نماذج `vlm_bench\models` (Qwen3-VL-2B + Qwen3.5-4B) على 12 صورة حقيقية ويكتب `docs/benchmarks/phase22_desktop_vlm_units.jsonl`. أضف `--grammar-file` لتجربة قواعد GBNF نفسها.
- **فئة PRO:** Qwen3.5-4B Q4_K_M (unsloth) + mmproj Q8_0 (ggml-org) — الملفان المحليان في `vlm_bench\models` مطابقان لبصمتي المانيفست؛ إجمالي الإعداد 3.226GB.
