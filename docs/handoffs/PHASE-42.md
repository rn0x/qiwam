# PHASE-42 — التسجيل الصوتي المحلي: whisper.cpp (MIT) + نموذج ggml-small-q5_1 (190MB)

**التاريخ:** 25 ديسمبر 2026
**المالك:** ريان المالكي (rn0x)

## 0) طلب المالك
> «أو بتسجيل صوتي… كل شيء محلي لا يعتمد على إنترنت… مثل تحويل الصوت إلى نص… أفضل شيء أتوقع Jais-3-0.9B-i1-Q4_0.gguf أو إذا فيه شيء أفضل استعمله.»

## 1) القرار الفني (بحث موثّق في `docs/reports/stt_ar_research.md`)
- **Jais-3-0.9B نصي فقط ولا يحوّل الصوت إلى نص** (تحقق فعلي: `inception42/Jais-3-0.9B` = `text-generation`؛ GGUF لدى `mradermacher/Jais-3-0.9B-i1-GGUF` 636,446,176 بايت Apache-2.0). لا يُستخدم للصوت.
- **المعتمد: whisper.cpp v1.9.6 (MIT)** + النموذج الرسمي **`ggml-small-q5_1.bin`** (190,085,487 بايت، SHA-256 `ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb`) من `ggerganov/whisper.cpp` (MIT) على Hugging Face. يُنزَّل مرة واحدة ثم يعمل دون إنترنت.
- بدائل موثّقة: base q5_1 (59.7MB — جُرّب: سريع 2.6 ث لكن دقته العربية ضعيفة: «أرزو فلاثين… أميات»)، small q8_0 (264MB — نفس الدقة والبصمة، سرعته مماثلة)، turbo q5_0 (574MB — احتياط أدق مستقبلاً)، sherpa-onnx AAR 2.0.4 (بديل غير معتمد)، Vosk (لا يوجد فصحى صغير).

## 2) ما تم
- **جسر JNI جديد `tools/whisper_android/`:** `CMakeLists.txt` + `qiwam_whisper.cpp` (nativeInit/nativeTranscribe/nativeRelease/nativeVersion + تحويل سجلات whisper إلى logcat + `whisper_print_timings`) + `build_android.ps1`. بُني وأُضيف إلى `app/src/main/jniLibs/`:
  - `arm64-v8a/libqiwam_whisper.so` (عام armv8-a) — 1,758,152 بايت
  - `arm64-v8a/libqiwam_whisper_dotprod.so` (armv8.2-a+dotprod+fp16) — 1,751,592 بايت
  - `x86_64/libqiwam_whisper.so` — 2,061,808 بايت
- **`ai/WhisperBridge.kt`:** تحميل المكتبة المناسبة (dotprod إن دعمها المعالج وإلا العامة)، `Session` (فتح/تحويل/إغلاق)، برومبت عربي لمفردات الوجبات، تنظيف المخرجات (`[BLANK_AUDIO]`، الأقواس، حلقات التكرار).
  - **قياس مهم:** 4 خيوط كحد أعلى (`defaultThreads = cores.coerceIn(2,4)`). على هاتف الاختبار (2×X4 + 6×A720): 6 خيوط استغرقت **~201–205 ثانية** لنفس العيّنة، بينما 4 خيوط **7.9–8.9 ثانية** (تنافس حواجز ggml على النوى غير المتجانسة).
- **`ai/SpeechModelManager.kt`:** تنزيل `ggml-small-q5_1.bin` إلى `smart_models/whisper/` مع استئناف Range، تقدّم/سرعة، تحقق الحجم + SHA-256 (علامة تحقق دائمة)، فحص المساحة الحرة، إعادة المحاولة 3 مرات، حالات `NOT_DOWNLOADED/DOWNLOADING/READY/ERROR`. النموذج اختياري؛ بدونه كل شيء آخر يعمل.
- **`ai/VoiceRecorder.kt`:** تسجيل `AudioRecord` 16kHz أحادي PCM16 (100 مللي/شريحة)، مؤشر مستوى، إيقاف تلقائي عند 25 ثانية، قصّ الصمت الطرفي بهامش 100 مللي، رفض العيّنات الصامتة (<500 مللي أو RMS<350)، تحرير الميكروفون دائماً.
- **`ai/WavPcm.kt`:** قراءة WAV PCM16/تحويل العيّنة إلى 16kHz (للاختبارات).
- **الواجهة (`MealScanScreen`):** بطاقة الوصف تعرض: زر «تنزيل نموذج الصوت (190 MB)» مع شريط تقدّم/سرعة/استئناف عند عدم الجاهزية؛ وعند الجاهزية زر ميكروفون دائري + مؤشر مستوى + مؤقّت + «جارٍ تحويل الصوت إلى نص محلياً…»؛ رسائل أخطاء واضحة قابلة للإغلاق. صلاحية `RECORD_AUDIO` تُطلب في السياق (`RequestPermission`)؛ الرفض يعرض رسالة ويبقي الوصف النصي متاحاً. أُضيفت الصلاحية إلى `AndroidManifest.xml` (وتُذكر صلاحية الميكروفون فقط عند الاستخدام).
- **`QiwamViewModel`:** `startVoiceRecording/stopVoiceRecording/finishVoiceRecording/transcribeWithWhisper/cancelVoice/downloadSpeechModel/refreshSpeechModel/dismissSpeechError` + `SpeechUiState` + جلسة Whisper مُعادة الاستخدام مع Mutex وتُغلق في `onCleared`؛ التفريغ الصوتي يشغّل `analyzeMealText(text, source="تسجيل صوتي")` تلقائياً. نوع الوجبة يُستنتج من النص («تغديت…» = غداء مثلاً) عبر المحلّل.
- **نشاط تصحيح (debug فقط):** `DebugVoiceActivity` — يقرأ `voice_test_ar.wav` من debug assets (تسجيل TTS عربي 4.75 ثانية 16kHz: «أرز ثلاثين جرام، دجاج مشوي مئة جرام»)، يشغّل الجسر على النموذج المنزَّل، يمرّر الناتج على `MealTextParser`، ويكتب التقرير في `files/voice_test_result.txt` (لا يلمس بيانات المستخدم). النموذج نُقل إلى الهاتف عبر adb في `smart_models/whisper/` (190,085,487 بايت، تحقق SHA-256 مطابق).

## 3) التحقق الفعلي على الهاتف `733a49a8` (HONOR 24030PN60G — Android 16)
- `whisperAvailable=true version=1.9.6 dotprod=true lib=qiwam_whisper_dotprod threads=4`
- **التحويل:** `transcribeMs=7,851–9,143` (≈8–9 ثوانٍ لعيّنة 4.75 ث) — `transcript=أرز 30 جرام، دجاج مشوي 100 جرام.` (نص صحيح 100%).
- **التحليل:** `parsedItems=2 unmatched=[] totalKcal=204.0` — أرز أبيض مطبوخ 30غ (39.0 سعرة) + صدر دجاج مشوي 100غ (165.0 سعرة) + 0.8غ بروتين… إلخ (كل القيم من القاعدة).
- **مقارنة نموذج base (تشخيصي):** `transcribeMs=2,563` لكن النص «أرزو فلاثين جرام، دجاج مشوي أميات جرام» ← رفضناه لدقة العربية.
- **السجل الكامل:** `docs/benchmarks/phase42_voice_gemma_phone.txt` (وهو يشمل أيضاً اختبار Gemma للمرحلة 44).
- **الاختبارات الوحدوية `SpeechToolsTest` (8/8):** تنظيف نصوص Whisper/الأقواس/الشكر/الحلقات، قصّ الصمت، RMS، حالة النموذج (نسبة/تسميات/ثوابت URL+SHA+الحجم)، قراءة مكوّنات Gemma، الوحدات والبرومبت، فك ترميز WAV.
