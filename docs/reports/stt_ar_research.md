# تقرير بحثي — تحويل الكلام العربي إلى نص محلياً على أندرويد (ديسمبر 2026)

> الغرض: اختيار نموذج/محرك ASR عربي يعمل **محلياً بالكامل** (دون إنترنت وقت التشغيل، ودون Google Play Services)
> لتحويل تسجيل صوتي قصير (وصف وجبة مثل «رز ثلاثين جرام دجاج مشوي مية جرام») إلى نص يُغذّي محرك فهم الوصف
> في «قِوام». المالك اقترح `Jais-3-0.9B-i1-Q4_0.gguf` كخيار، وهنا نتيجة التحقق الفعلي.

## 1) هل يصلح Jais-3-0.9B لتحويل الصوت إلى نص؟

**لا.** التحقق من Hugging Face API:

- النموذج الأصلي: `inception42/Jais-3-0.9B` — `pipeline_tag: text-generation`، رخصة Apache-2.0، معماريّة `K2HorizonForCausalLM`، عربي/إنجليزي، **نصي فقط ولا يقبل صوتاً**.
- GGUF: `mradermacher/Jais-3-0.9B-i1-GGUF` → الملف `Jais-3-0.9B.i1-Q4_0.gguf`
  - الحجم: **636,446,176 بايت** (HTTP 200)
  - SHA-256: `72d57ae4ec2d483f29b3d44da1953e31610474510d84aa6c47fff30be37f2ab9`
  - الترخيص: Apache-2.0 (مشتق من النموذج الأصلي)
  - الرابط: `https://huggingface.co/mradermacher/Jais-3-0.9B-i1-GGUF/resolve/main/Jais-3-0.9B.i1-Q4_0.gguf`
- يوجد أيضاً `IFM/Jais-3-0.9B-GGUF` (Q4_K_M = 666,192,384 بايت).
- الخلاصة: Jais-3-0.9B نموذج **لغوي نصي** (مناسب للمحادثة/الفهم النصي)، لكنه **لا يحوّل الصوت إلى نص**.

## 2) الخيار المعتمد: whisper.cpp v1.9.6 + ggml-small-q5_1

- المستودع: `ggml-org/whisper.cpp` — الإصدار **v1.9.6** (2026-11-23) — ترخيص MIT. يعمل عبر CMake/JNI على أندرويد (arm64-v8a وx86_64).
- النماذج الرسمية على Hugging Face: `ggerganov/whisper.cpp` (MIT)، متعددة اللغات (تدعم العربية):
  | الملف | الحجم (بايت) | SHA-256 | ملاحظة |
  |---|---|---|---|
  | `ggml-tiny-q5_1.bin` | 32,152,673 | — | دقة عربية ضعيفة |
  | `ggml-base-q5_1.bin` | 59,707,625 | `422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898` | خفيف |
  | **`ggml-small-q5_1.bin`** | **190,085,487** | **`ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb`** | **المعتمد** |
  | `ggml-small-q8_0.bin` | 264,464,607 | `49c8fb02b65e6049d5fa6c04f81f53b867b5ec9540406812c643f177317f779f` | أدق قليلاً وأثقل |
  | `ggml-large-v3-turbo-q5_0.bin` | 574,041,195 | `394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2` | الأفضل دقة لكن أثقل (~574MB) |
  - الرابط: `https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin` (تم التحقق HEAD: HTTP 200 والحجم 190,085,487).
  - ملاحظة: نسخ `.en` إنجليزية فقط ولا تصلح للعربية.

## 3) بدائل تم فحصها

| الخيار | الحجم | الترخيص | الحالة |
|---|---|---|---|
| **sherpa-onnx 2.0.4 (AAR رسمي من GitHub Releases)** | AAR 58,117,176 بايت | Apache-2.0 | ليس على Maven Central؛ AAR رسمي جاهز؛ نماذج Whisper ONNX int8: tiny≈103MB، base≈160MB، small≈375MB؛ SenseVoice لا يدعم العربية |
| Vosk (`com.alphacephei:vosk-android:0.3.75`) | — | Apache-2.0 | لا يوجد نموذج فصحى صغير؛ المتاح: تونسي صغير 158MB (small-ar-tn-0.1-linto)، MGB-2 318MB، LINTO 1.3GB (AGPL) |
| IFM/Jais-ASR (أكتوبر 2026) | ≈3.5GB (Q4_K_M + mmproj) | Apache-2.0 | مبني على Jais-3-4B؛ غير عملي للهاتف |
| CohereLabs/cohere-transcribe-arabic-07-2026 | fp32 ≈4.13GB | Apache-2.0 (gated) | يحتاج تسجيل دخول HF وموافقة؛ ثقيل جداً |
| Qwen3-ASR-0.6B | ≈1.1GB (Q8 + mmproj) | Apache-2.0 | يعمل عبر llama.cpp لا whisper.cpp؛ يحتاج تقييماً إضافياً |
| oddadmix/Nawah-ASR-60M-Max-Arabic-ONNX | ≈72MB int8 | غير معلن | يحتاج فك ترميز TDT خاصاً + ترخيص غير واضح |
| Fanar-Aura-STT / SILMA-ASR | — | — | لم يُتحقق من توفرهما على HF بهذه الأسماء |

## 4) القرار

- **المحرك:** whisper.cpp v1.9.6 عبر جسر JNI خاص `libqiwam_whisper.so` (arm64 generic + arm64 dotprod/fp16 + x86_64)، على غرار جسر Gemma الموجود.
- **النموذج:** `ggml-small-q5_1.bin` (190MB) يُنزَّل مرة واحدة عبر `SpeechModelManager` من Hugging Face مع استئناف + تحقق SHA-256، ثم يعمل **دون إنترنت بالكامل**. بدونه يبقى الوصف النصي والصور والجداول تعمل.
- **بديل أدق مستقبلاً:** `ggml-large-v3-turbo-q5_0.bin` (574MB) إن أثبت small أخطاءً على العامية؛ يُضاف كخيار ثانٍ بدون تغيير المعمارية.
- **Jais-3-0.9B:** لا يُستخدم للصوت؛ إن رغب المالك لاحقاً في فهم نصي أعمق للعامية يمكن إضافته كنموذج نصي عبر llama.cpp (أو استخدام Gemma 4 E2B الموجود أصلاً).
- **الجودة الفعلية:** تُقاس في اختبار الجهاز عبر `DebugVoiceActivity` على تسجيل عربي حقيقي (TTS: «أرز ثلاثين جرام، دجاج مشوي مئة جرام») ثم `MealTextParser` ← النتائج تُسجَّل في `docs/handoffs/PHASE-42.md`.
