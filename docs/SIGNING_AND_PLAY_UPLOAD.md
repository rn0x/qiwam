# التوقيع والنشر على Google Play — دليل عملي (المرحلة 51)

> هذا الدليل يجيب: **ماذا أرفع بالضبط؟ هل أرفع الحِزَم؟ ما علاقة التوقيع؟**

**الحالة الآن (26 ديسمبر 2026):** ✅ النماذج منزَّلة ومقسّمة داخل الحِزَم (--check = OK) و✅ الـAAB النهائي الموقّع جاهز في pp\\build\\outputs\\bundle\\release\\app-release.aab (3,840,447,708 بايت) — **المتبقي: رفعه في Play Console فقط.**\n\n## 0) الخلاصة في 4 أسطر

1. **لا ترفع سوى ملف واحد:** `app\build\outputs\bundle\release\app-release.aab` في Play Console (قسم الإصدارات).
2. **حِزَم الأصول (Whisper + Gemma) داخل الـAAB نفسه** — جوجل بلاي يفكّها ويستضيفها على خوادمه تلقائياً؛ **لا توجد رفع منفصل للحِزَم ولا حاجة لمرآة خاصة**.
3. **مفتاح التوقيع `qiwam.keystore` + كلماته في `build.json` لا يُرفعان أبداً** لأي مكان (GitHub/شات/سحابة عامة)؛ `build.example.json` هو القالب الوحيد القابل للمشاركة.
4. قبل بناء الـAAB شغّل أداة تجهيز الحِزَم (مرة واحدة، تنزّل 4.1GB): `python -X utf8 tools\models\prepare_asset_packs.py` ثم `.\gradlew.bat bundleRelease`.

---

## 1) ملفات التوقيع في جذر المشروع

| الملف | المحتوى | النشر على GitHub/غيره |
|---|---|---|
| `qiwam.keystore` | مفتاح الرفع (PKCS12، RSA 4096، SHA256withRSA، Alias: `qiwam`، صالح حتى 2054-05-13) | **ممنوع تماماً** (مُستبعد في `.gitignore`) |
| `build.json` | `storeFile` + `storePassword` + `keyAlias` + `keyPassword` (كلمة مرور عشوائية 28 حرفاً) | **ممنوع تماماً** (مُستبعد في `.gitignore`) |
| `build.example.json` | نفس البنية بقيم مكانية `PUT_...` — للمشاركة/النسخ | آمن (هذا وحده يُنشر) |

- **بصمة الشهادة (SHA-256) للمفتاح:** `37:AC:79:84:36:E3:9D:C9:6C:73:89:D5:A6:E5:4A:C0:4F:B5:D9:5C:3F:54:8E:1F:B8:13:AF:1A:23:BE:BB:2B`
- **`.gitignore`** يتجاهل: `build.json` و`qiwam.keystore` و`*.keystore` و`*.jks` و`*.p12` و`*.pepk`، وكذلك ملفات النماذج الكبيرة ومخزن التنزيل `tools/models/.cache/`.
- **احتفظ بنسختين احتياطيتين** من `qiwam.keystore` و`build.json` (قرص/USB/مدير كلمات مرور). مع **Play App Signing** (المفعل افتراضياً لأي تطبيق جديد) يكون `qiwam.keystore` هو **مفتاح الرفع** فقط، ومفتاح توقيع التطبيق النهائي تحتفظ به جوجل؛ ولو ضاع مفتاح الرفع يمكن طلب إعادة تعيينه من Play Console.
- **لا يتضمن APK/AAB** أي من هذه الملفات (هي في جذر المشروع لا في `app/src`).

### كيف تم إنشاء المفتاح؟ (الأمر المرجعي — لا تعِده إذا الملف موجود)

```powershell
& "C:\Android\jdk-17\bin\keytool.exe" -genkeypair -v -keystore qiwam.keystore -storetype PKCS12 -alias qiwam -keyalg RSA -keysize 4096 -sigalg SHA256withRSA -validity 10000 -dname "CN=Qiwam, OU=Mobile, O=rn0x, L=Riyadh, C=SA"
```

- سيطلب كلمة مرور للمخزن (وأعدها للمفتاح) — ثم انسخ `build.example.json` إلى `build.json` واكتب نفس الكلمة فيه (`storePassword` و`keyPassword`).
- ⚠️ بعد أول رفع ناجح على Play **لا تُنشئ مفتاحاً جديداً**؛ كل التحديثات المستقبلية تُوقَّع بنفس `qiwam.keystore`.

### كيف يقرؤه Gradle؟

`app/build.gradle.kts` يقرأ `build.json` من جذر المشروع تلقائياً ويهيّئ `signingConfigs.release` ← `release` (تفعيل توقيع `bundleRelease`/`assembleRelease`)؛ وإذا شغّلت مهمة Release بدون `build.json` أو بدون ملف المفتاح يتوقف البناء برسالة واضحة. البناء التجريبي `assembleDebug` لا يتأثر (يبقى بمفتاح debug).

**تم التحقق فعلياً:**
- `.\gradlew.bat :app:signingReport`: `Variant: release → Config: release → Store: ...\qiwam.keystore → Alias: qiwam → SHA-256: 37:AC:79:...:2B`.
- `.\gradlew.bat bundleRelease`: `BUILD SUCCESSFUL` (7د 22ث) وأُنتج **الـAAB النهائي الجاهز للرفع** بتاريخ 2026-12-26 15:22:35:
  - الملف: `app\build\outputs\bundle\release\app-release.aab` — **3,840,447,708 بايت (3.58GB)**.
  - يحتوي `base` + الحِزَم الخمس الكاملة بملفات نماذجها (`TOTAL_PACK_MODEL_BYTES = 4,096,969,839`) ولا يحتوي `build.json` ولا `qiwam.keystore` ولا أي ملف توقيع.
  - المضغوط داخل الـAAB: `base` 142.6MB (حد Play 500MB)؛ `gemma_llm_2` 1,339.0MB؛ `gemma_llm_1` 1,324.7MB؛ `gemma_llm_3` 526.2MB؛ `gemma_mmproj` 318.2MB؛ `whisper_small` 184.1MB — كلها تحت حد Play 1.5GB للحزمة الواحدة.
  - التوقيع مُتحقَّق: `keytool -printcert -jarfile app-release.aab` = `Owner: CN=Qiwam, OU=Mobile, O=rn0x, L=Riyadh, C=SA` و`SHA256: 37:AC:79:84:…:BE:BB:2B` (مطابق لـ`qiwam.keystore`). السجل: `docs/benchmarks/phase51_bundle_release.txt`.

---

## 2) خطوات الرفع بالترتيب

### الخطوة أ — تجهيز الحِزَم (مرة واحدة، 4.1GB تنزيل) — ✅ تمت في 26 ديسمبر 2026

```powershell
cd "C:\Users\rn0x\Documents\Default Project\app-2"
python -X utf8 tools\models\prepare_asset_packs.py
python -X utf8 tools\models\prepare_asset_packs.py --check
```

- ينزّل: Whisper 190MB + mmproj 557MB + Gemma LLM 3.35GB (من Hugging Face أو `hf-mirror.com`)، يتحقق من SHA-256، يقسّم Gemma إلى 3 أجزاء ≤1.4GB، ويضع كل ملف داخل `assetpacks\<اسم الحزمة>\src\main\assets\`.
- ✅ **تم التنفيذ:** الملفات الخمسة الآن داخل `assetpacks/*/src/main/assets/` بإجمالي **4,096,969,839 بايت**، و`--check` يطبع `CHECK: OK — كل الملفات جاهزة`، وتجميع أجزاء Gemma يطابق SHA-256 للمانيفست. السجل: `docs/benchmarks/phase51_prepare_asset_packs.txt`.
- **بدون هذه الخطوة تكون الحِزَم فارغة والتطبيق المنزَّل من Play لن يجد النماذج** (لو استُنسخ المشروع على جهاز آخر بلا ملفات الحِزَم، أعد تشغيل الأمرين أعلاه).
- ملفات النماذج في `.gitignore` (لا تُرفع للمستودع).

### الخطوة ب — بناء الـAAB الموقّع

```powershell
.\gradlew.bat bundleRelease --console=plain
```

- الناتج: `app\build\outputs\bundle\release\app-release.aab` (يحتوي التطبيق + الحِزَم الخمس + توقيع `qiwam.keystore`).
- عند كل إصدار لاحق: ارفع `versionCode` (والـ`versionName` إن أردت) في `app/build.gradle.kts` داخل `defaultConfig` (حالياً `versionCode = 1`، `versionName = "1.0.0"`).

### الخطوة ج — Play Console (أول تطبيق)

1. حساب Google Play Console (رسوم تسجيل 25$ مرة واحدة) → **Create app**: الاسم «قِوام»، اللغة الافتراضية العربية، النوع تطبيق، مجاني.
2. املأ **Setup → App content**:
   - **Privacy policy**: رابط عام لصفحة سياسة الخصوصية (انشر نص `docs/PRIVACY_POLICY.md` على صفحة/موقع عام — Play يطلب رابط URL).
   - **Data safety**: لا يجمع التطبيق بيانات ولا يشاركها؛ البيانات مشفّرة أثناء النقل؛ يمكن للمستخدم حذف بياناته (الإعدادات ← إعادة ضبط البيانات / حذف التطبيق).
   - **Ads**: لا إعلانات. **Content rating**: املأ الاستبيان. **Target audience**: الفئة العمرية. **App access**: كل المزايا متاحة بلا تسجيل دخول. **Category**: Health & Fitness.
3. **Store listing**: وصف عربي، أيقونة 512×512، صورة مميزة 1024×500، لقطات شاشة هاتف.
4. **Testing → Internal testing → Create new release** ← ارفع `app-release.aab` فقط ← ملاحظات الإصدار ← Save ← Review release ← Start rollout. أضف بريدك في قائمة المختبِرين وثبّت من رابط الاختبار على هاتفك.
5. بعد نجاح الاختبار الداخلي انتقل إلى Closed/Open testing ثم Production بنفس الآلية (رفع AAB جديد فقط عند كل تغيير).

### الخطوة د — ماذا يحدث للحِزَم بعد الرفع؟

- الـAAB الذي رفعته يحتوي وحدات الحِزَم الخمس؛ **Play Console يعالجها تلقائياً** (يمكنك رؤيتها في Release → Setup → App bundle explorer / Asset delivery) ويستضيفها جوجل على خوادمه مجاناً.
- عند التثبيت من Play:
  - `whisper_small` (fast-follow، 190MB): يُنزَّل تلقائياً بعد التثبيت؛ التطبيق ينسخه محلياً فوراً بلا إنترنت ويكون جاهزاً لتسجيل الصوت.
  - `gemma_mmproj` + `gemma_llm_1..3` (on-demand): تُطلب من متجر Play عند بدء تجهيز الذكاء المحلي (أو من مركز النماذج)؛ التطبيق يجمع الأجزاء، يتحقق من SHA-256، ثم يحذف الحِزَم لتحرير المساحة.
- **لا تنزيل من Hugging Face للمستخدم المنزَّل من Play**؛ سجلات التشغيل ستُظهر `QiwamModels: play asset packs: enabled=true installer=com.android.vending forceDebug=false packs=5`.
- **المستخدم الذي ثبّت APK يدوياً** لا تملك حِزَم Play عنده فيعمل تلقائياً بمسار HTTP (Hugging Face ثم `hf-mirror.com`) — لا حاجة لأي مرآة خاصة منك؛ وإن أردت لاحقاً مرآة خاصة ضعها في `Android/data/me.rn0x.qiwam/files/smart_models/mirrors.txt`.

### قائمة تحقق سريعة قبل كل رفع

- [ ] `prepare_asset_packs.py --check` → `OK` (الحِزَم الخمس فيها ملفاتها).
- [ ] `build.json` و`qiwam.keystore` موجودان محلياً فقط وغير مرفوعين لأي مكان عام.
- [ ] `versionCode` جديد لكل رفع.
- [ ] `bundleRelease` نجح والملف `app-release.aab` حديث.
- [ ] اختبار Internal testing على هاتف: `QiwamModels … enabled=true installer=com.android.vending` + تجربة صوت + بدء تجهيز الذكاء المحلي.
