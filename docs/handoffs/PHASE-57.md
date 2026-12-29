# المرحلة 57 — العمل في الخلفية وتجهيز النماذج أثناء الاستخدام وإصدار 1.0.2

> **التاريخ:** 29 ديسمبر 2026
> **المطوّر:** ريان المالكي (rn0x)
> **الحالة:** نُفّذت الميزة واختُبرت على المحاكي، وبُني إصدار 1.0.2 (versionCode 4) APK وAAB واختُبرا موقّعين.

## 1) الطلب
- إضافة طلب صلاحية العمل في الخلفية (استثناء تحسين البطارية) في صفحة الصلاحيات بخطوة الإعداد الأولي.
- جعل تجهيز/تنزيل النماذج المحلية (Gemma 4 E2B + FoodSeg103 + Whisper) يعمل في الخلفية مع إمكانية إكمال الإعداد وتصفّح التطبيق.
- مؤشر عائم صغير أعلى الشاشة يعرض التقدّم والمتبقي بتصميم احترافي.

## 2) ما تم تنفيذه
1. **صلاحية العمل في الخلفية والبطارية:**
   - إضافة `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` إلى `AndroidManifest.xml` مع تعليق يوضّح الغرض.
   - بطاقة خامسة (`key = "battery"`) في `permissionSpecs` بعنوان «العمل في الخلفية والبطارية»، تعرض الحالة من `PowerManager.isIgnoringBatteryOptimizations` بعد العودة من إعدادات النظام.
   - فتح `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` عند الضغط على «السماح»، مع مسار بديل إلى `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` ثم إعدادات التطبيق عند تعذّر ذلك.
2. **ملخّص موحّد للتجهيز:** `ai/ModelSetupProgress.kt` (`ModelSetupSummary` + `ModelSetupProgress.summarize`) يحسب الإجمالي والمنزَّل والمتبقي والنسبة والسرعة والوقت المتبقي وحالة كل نموذج، ويحدّد ظهور المؤشر ورسالة الحالة.
3. **خدمة أمامية موحّدة `ModelDownloadService`:**
   - دعم مهام متعددة (`TASK_MODELS` و`TASK_SPEECH`) عبر `startTask`/`updateTask`/`stopTask` مع دمج التقدّم في إشعار واحد (`NOTIF_ID=7301`، قناة `qiwam_model_downloads`).
   - إرسال حجم المتبقي في نص الإشعار، وإيقاف المهمة عند الفشل أو الاكتمال أو الإيقاف المؤقت.
4. **استمرار التجهيز بعد تجاوز خطوة النماذج:**
   - السماح بالمتابعة من خطوة `MODELS` دائماً («متابعة في الخلفية» أثناء التنزيل)، والانتقال إلى خطوة الجاهزية ثم الرئيسية دون انتظار اكتمال النماذج.
   - تحديث خطوة `FINISH` لتعرض حالة «التنزيل يكمل في الخلفية» بدلاً من منع المتابعة.
   - استئناف تلقائي للتجهيز في `QiwamViewModel.init` عند إعادة فتح التطبيق إذا كان الإعداد مكتملاً والنماذج ناقصة، ورسالة `finishOnboarding` حسب جاهزية النماذج.
5. **المؤشر العائم `ui/components/ModelDownloadPill.kt`:**
   - يظهر أعلى الشاشة في خطوات الإعداد (عدا خطوة النماذج ذات اللوحة الكاملة) وفي `MainScaffold`.
   - مضغوط افتراضياً (حلقة تقدّم + النسبة + المتبقي)، وبالضغط يتوسّع لعرض الشريط والنسبة والمنزَّل/الإجمالي والسرعة والوقت المتبقي وحالة Gemma وFoodSeg وWhisper وأزرار الإيقاف المؤقت/المتابعة.
   - يدعم السحب رأسياً للأسفل، ويختفي تلقائياً عند الاكتمال مع رسالة اكتمال مؤقتة (3.8 ثانية).
6. **الإصدار:** رفع `versionCode` إلى 4 و`versionName` إلى `"1.0.2"` في `app/build.gradle.kts`.

## 3) الملفات
- `app/src/main/java/me/rn0x/qiwam/ai/ModelSetupProgress.kt` (جديد)
- `app/src/main/java/me/rn0x/qiwam/ui/components/ModelDownloadPill.kt` (جديد)
- `app/src/test/java/me/rn0x/qiwam/ModelSetupProgressTest.kt` (جديد — 5 اختبارات)
- `app/src/main/java/me/rn0x/qiwam/services/ModelDownloadService.kt`
- `app/src/main/java/me/rn0x/qiwam/ai/ModelDownloadManager.kt`
- `app/src/main/java/me/rn0x/qiwam/ai/SpeechModelManager.kt`
- `app/src/main/java/me/rn0x/qiwam/ui/QiwamViewModel.kt`
- `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingPermissionsStep.kt`
- `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingScreen.kt`
- `app/src/main/java/me/rn0x/qiwam/ui/screens/OnboardingFinishStep.kt`
- `app/src/main/java/me/rn0x/qiwam/MainActivity.kt`
- `app/src/main/AndroidManifest.xml`
- `app/build.gradle.kts`
- `README.md`، `site/*`، `store/play/listing-ar.md`، `docs/TESTING.md`، `docs/PLAY_COMPLIANCE.md`، `Plan.md`
- `docs/benchmarks/phase57_verify.txt` (أدلة البناء والتحقق)

## 4) التحقق
### أ) الاختبارات والبناء
- `.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease bundleRelease --console=plain` ← `BUILD SUCCESSFUL`.
- **274/274 اختبار وحدة ناجح في 34 فئة**، منها 5 اختبارات جديدة في `ModelSetupProgressTest`.
- **APK الإصدار:** `dist/qiwam-1.0.2.apk` — 214,847,227 بايت (204.9 MB) — SHA-256 `932fba175f55f69f452ce22ad9cef390569bfba920f1ea03b6d261281c848325`.
- **AAB الإنتاج:** `dist/qiwam-1.0.2.aab` — 3,840,849,838 بايت — SHA-256 `685f049620c5a5336208b60ae2188e09284251a60869550798227cd915464000` — `versionCode 4` / `versionName 1.0.2` — موقّع (`jarsigner -verify`: `jar verified`, exit 0) — يتضمن `base` + 5 حزم Play Asset Delivery (`gemma_llm_1`، `gemma_llm_2`، `gemma_llm_3`، `gemma_mmproj`، `whisper_small`) ولا يتضمن `build.json`/`qiwam.keystore`.
- **تشغيل APK الإصدار:** ثُبّت `dist/qiwam-1.0.2.apk` على `emulator-5554` بعد إزالة نسخة debug، وظهر `versionCode=4 versionName=1.0.2` وأقلع `MainActivity` دون أي انهيار (`logcat -b crash` فارغ).

### ب) الفحص الفعلي على المحاكي `emulator-5554` (Android 15 / API 35)
- صفحة الصلاحيات عرضت 5 صلاحيات منها بطاقة «العمل في الخلفية والبطارية»، والضغط على «السماح» فتح حوار النظام «هل تريد السماح بتشغيل التطبيق في الخلفية دائمًا؟»، وبعد الموافقة أصبحت الحالة «مسموح / مفعّلة».
- خطوة النماذج أثناء تنزيل Whisper عرضت «متابعة في الخلفية»، والانتقال لخطوة الجاهزية ثم الرئيسية أظهر المؤشر العائم المضغوط («النسبة • متبقٍ …») مع استمرار التنزيل في الخدمة الأمامية (`isForeground=true foregroundId=7301`).
- توسيع المؤشر أظهر النسبة والمنزَّل/الإجمالي والسرعة والوقت المتبقي وحالة النماذج، و«إيقاف مؤقت» أوقف التنزيل و«متابعة التنزيل» استأنفه.
- بعد `am force-stop` وإعادة التشغيل استُؤنف التجهيز تلقائياً وظهر المؤشر على الرئيسية، وبقي ظاهراً عند الانتقال إلى تبويب التغذية.
- لقطات الميزة الجديدة (6) أُضيفت إلى GitHub Release v1.0.2 فقط حسب طلب المالك، ولم تُضف إلى المستودع أو الموقع.

### ج) التحقق من ملف الإصدار
- `apksigner verify --print-certs` ← موقّع بشهادة `CN=Qiwam` (`37ac7984…23bebb2b`).
- `aapt2 dump badging` ← `versionCode='4' versionName='1.0.2'` — `minSdk 26` / `targetSdk 36` — `arm64-v8a` و`x86_64`.
- فحص الأسرار: لا يتضمن `build.json` ولا `qiwam.keystore` ولا أي مفاتيح.

## 5) ملاحظات توافق Google Play
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` صلاحية وصول خاص مقيّدة في سياسات Google Play؛ التطبيق يطلبها اختيارياً في سياق خطوة الصلاحيات بشرح واضح ويوفّر مساراً بديلاً لإعدادات النظام. قد تطلب Play Console تبريراً/إقراراً عند مراجعة الإصدار.
- لا جمع بيانات جديد ولا تغيير في Data safety؛ طلب الصلاحية محلي بالكامل.

## 6) النشر
- الكوميتات المدفوعة إلى `main`: `0c4b2c7` (الميزة + رفع الإصدار إلى 1.0.2) و`e6df060` (تحديث الوثائق والموقع والـREADME وملاحظات الإصدار إلى 1.0.2) — `git ls-remote origin refs/heads/main` = `e6df0604b424b359a44ab41a83f8e75b159513bf`.
- GitHub Release: https://github.com/rn0x/qiwam/releases/tag/v1.0.2 — منشور كأحدث إصدار (`releases/latest` يحوّل إليه) ومستهدف على `e6df060`؛ الأصول (8): `qiwam-1.0.2.apk` (214,847,227 بايت، بصمة GitHub `sha256:932fba175f55f69f452ce22ad9cef390569bfba920f1ea03b6d261281c848325` مطابقة)، `qiwam-1.0.2.apk.sha256`، و6 لقطات للميزة الجديدة (`01-battery-permission-card.png` … `06-home-background-download.png`). روابط الإصدار والأصول العامة = HTTP 200 دون مصادقة.
- **الموقع:** سير عمل `Deploy static site to GitHub Pages` نجح للم commit `e6df060` ونُشرت نسخة الموقع 1.0.2.
- **المتبقي على المالك:** رفع `dist/qiwam-1.0.2.aab` إلى Google Play Console (المسار: الإنتاج ← إنشاء إصدار جديد) مع ملاحظات الإصدار من `store/play/listing-ar.md` القسم 3.2.
