# حِزَم أصول Play Asset Delivery — المرحلة 51

> **لا تُدمج أي نماذج GGUF/Whisper داخل APK.** النماذج الكبيرة تُستضاف في متجر Google Play كحِزَم أصول (Asset Packs) وتُنزَّل تلقائياً، مع روابط HTTP ومرايا كبديل للتثبيت اليدوي.

## الحِزَم

| الحزمة | النموذج | النوع | الحجم | حد Play |
|---|---|---|---|---|
| `whisper_small` | Whisper Small `ggml-small-q5_1.bin` | `fast-follow` (تلقائي بعد التثبيت) | 190MB | ≤ 1.5GB |
| `gemma_mmproj` | الإسقاط البصري `mmproj-…Q8_0.gguf` | `on-demand` | 557MB | ≤ 1.5GB |
| `gemma_llm_1` | Gemma 4 E2B — الجزء 1 | `on-demand` | 1.40GB | ≤ 1.5GB |
| `gemma_llm_2` | Gemma 4 E2B — الجزء 2 | `on-demand` | 1.40GB | ≤ 1.5GB |
| `gemma_llm_3` | Gemma 4 E2B — الجزء 3 | `on-demand` | 549.5MB | ≤ 1.5GB |

نموذج Gemma LLM (3.35GB) أكبر من حد Play للحزمة الواحدة (1.5GB) لذلك يُقسَّم 3 أجزاء بايتية؛
التطبيق (`ai/AssetPackDelivery.kt`) يجمعها بالترتيب ويتحقق من بصمة SHA-256 الكاملة ثم يحذف الحِزَم لتحرير المساحة.
التفاصيل الكاملة في `docs/handoffs/PHASE-51.md`.

## كيف تُجهَّز الملفات؟

الملفات ليست داخل المستودع. شغّل:

```powershell
python -X utf8 tools\models\prepare_asset_packs.py
```

ينزّل النماذج من Hugging Face (أو مرآة `hf-mirror.com` عند الفشل)، يتحقق من البصمات، ويضع كل ملف في
`assetpacks\<اسم الحزمة>\src\main\assets\<اسم الملف>` حسب `app/src/main/assets/data/asset_packs.json`.

## النشر على Play

```powershell
.\gradlew.bat bundleRelease
# ارفع app/build/outputs/bundle/release/app-release.aab على Google Play (وليس APK)
```

- متجر Play يستضيف الحِزَم؛ المستخدم لا يحتاج أي رابط خارجي.
- على التثبيت اليدوي (APK من adb/ملف) لا تتوفر حِزَم Play، فيرجع التطبيق تلقائياً إلى روابط HTTP والمرايا
  (`model_manifest.json` + `URLS` في `SpeechModelManager.kt`).
- لاختبار حِزَم Play محلياً: `bundletool build-apks --local-testing` ثم فعّل المفتاح التجريبي لنسخة debug
  (`qiwam_debug_asset_packs/force_asset_packs=true`) عبر:
  `adb shell "run-as me.rn0x.qiwam sh -c 'mkdir -p shared_prefs && ...'"` أو من نشاط debug.
