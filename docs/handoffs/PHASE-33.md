# PHASE-33 — إعادة بناء صفحة التدريب: مكتبة تمارين وعضلات ومعدات وإحماء ومصطلحات ونصائح وبرامج

**التاريخ:** 24 ديسمبر 2026
**المالك:** ريان المالكي (rn0x)

## الطلب
تحسين صفحة التدريب وإضافة أقسام وفئات جميلة واحترافية:
- أسماء العضلات وتقسيماتها بصور منسّقة وتوضيح، بأسماء عربية وإنجليزية ووصف (وقاعدة بيانات قابلة للتوسّع بلغات مستقبلية).
- أدوات الجيم بصور وأسماء عربية/إنجليزية.
- مصطلحات التدريب (المجموعات، التكرار، الحمل التدريجي…) بشرح عربي/إنجليزي.
- تمارين إحماء قبل التمرين (اسم، مدة/تكرار، وصف، رابط فيديو/صورة).
- جدول «أول يوم في النادي».
- برامج 3 أيام (دفع/سحب/أرجل)، 4 أيام، 5 أيام، 6 أيام أسبوعياً.
- برنامج منزل بدون أجهزة.
- مكتبة تمارين كبيرة مقسّمة (صدر، ظهر، أكتاف، بايسبس، ترايسبس…).
- نصائح لبناء العضلات.
- **قيود مهمة:** صور حقيقية فقط (لا صور مولّدة)، مصادر من GitHub/قواعد بيانات منشورة، وكل الملفات مدمجة داخل التطبيق.

## ما نُفِّذ
### 1) البيانات (مضمّنة في `app/src/main/assets/data/`)
| الملف | المحتوى | العدد |
|---|---|---|
| `exercises.json` (v2) | اسم عربي/إنجليزي، عضلة أساسية ومساعدة، معدات (id + عربي)، مكان، مستوى، فئة، مركّب/معزول، مجموعات/تكرارات/راحة، MET، خطوات أداء عربية وإنجليزية، نصيحة، استعلام يوتيوب، صورتان حقيقيتان لكل تمرين | **177 تمريناً** (354 صورة JPG) |
| `training/muscles.json` | اسم عربي/إنجليزي/علمي، نبذة، وظيفة، صورة تشريحية، لون، نصائح | **16 عضلة** |
| `training/equipment.json` | اسم عربي/إنجليزي، وصف، صورة حقيقية، استخدامات، نصائح، تمارين مرتبطة | **21 أداة** |
| `training/glossary.json` | مصطلح عربي/إنجليزي، فئة، تعريف، مثال (عربي/إنجليزي) | **39 مصطلحاً** في 6 فئات |
| `training/warmup.json` | روتينات إحماء (شامل 8د، علوي 5د، سفلي 6د، تهدئة 5د) بحركات مرتبطة بتمارين حقيقية | **4 روتينات / 34 حركة** |
| `training/tips.json` | نصائح تدريب/تغذية/استشفاء/استمرارية عربي/إنجليزي | **21 نصيحة** |
| `workout_plans.json` (v2) | 8 برامج مع `schedule` و`tipsAr` و`items` لكل يوم (مجموعات/تكرارات/راحة/ملاحظة) | **8 برامج** |

البرامج: `gym_first_day` (جلسة واحدة 10 محطات)، `split_3days_ppl` (السبت دفع/الاثنين سحب/الخميس أرجل)، `split_4days_upper_lower`، `split_5days_ppl_ul`، `split_6days_ppl`، `home_no_equipment` (3 أيام)، `home_no_equipment_plus` (4 أيام)، `home_dumbbell` (3 أيام).

### 2) المصادر والتراخيص
- **free-exercise-db** — https://github.com/yuhonas/free-exercise-db — **Unlicense**: بيانات 177 تمريناً + 354 صورة إطارين (البطاقة الأولى/النهاية) أُعيد تحجيمها إلى 440px JPEG 76 (6.85MB).
- **Wikimedia Commons** — 16 صورة عضلات (Anatomography/Gray/etc.) + 21 صورة معدات حقيقية (بعضها CC BY-SA/CC BY/CC0/PD) + خريطة الجسم؛ الإسناد الكامل والتراخيص في `app/src/main/assets/licenses/TRAINING_DATA_CREDITS.md`.
- الصور المعدودة اليدويّة للتمارين التي لا تتوفر لها صور في المصدر (`jumping_jacks`, `high_knees`, `butt_kicks`, `burpees`) استُخدمت لها إطارات حقيقية من تمارين مماثلة في المصدر نفسه.
- مولّد البيانات قابل لإعادة التشغيل: `python tools/training/build_training_data.py --json --images` (سكربتات في `tools/training/`: `catalog.py`, `content.py`, `build_training_data.py`).

### 3) الكود
- **نماذج/مكتبة:** `domain/training/TrainingModels.kt` (`MuscleInfo`, `EquipmentInfo`, `TrainingExercise`, `GlossaryTerm`, `WarmupRoutine`, `WorkoutTip`, `TrainingProgramInfo`, `TrainingCatalogData`)، `data/training/TrainingCatalog.kt` (تحميل من assets على IO)، `QiwamViewModel.training`.
- **Room/البذر:** لا ترقية Room (بقي `user_version=3`). `SeedLoader.TRAINING_SEED_VERSION = 2` مع SharedPreferences `qiwam_seed_meta` لاستبدال التمارين/البرامج القديمة تلقائياً على الأجهزة القائمة دون المساس بجداول المستخدم. `PlanDay` صار يحمل `focus`, `weekday`, `items: List<PlanItem>`؛ `Models.kt` أضاف `PlanItem`.
- **واجهة:** `ui/components/TrainingComponents.kt` (`TrainingImage`, `AnimatedExerciseImage` بإطارين متناوبين، `AccentBadge`)؛
  - `TrainingHubScreen.kt` (الصفحة الرئيسية + بطاقات المعاينة + `planHeroImage` + `ExerciseRowCard`).
  - `TrainingLibraryScreens.kt` (المكتبة، تفاصيل التمرين، العضلات، تفاصيل عضلة، المعدات، تفاصيل أداة).
  - `TrainingProgramScreens.kt` (البرامج، تفاصيل البرنامج مع أيامه، الإحماء والمؤقت).
  - `TrainingLearnScreens.kt` (المصطلحات، النصائح).
  - `TrainingScreens.kt` (جلسة التمرين: تعرض الصورة الحقيقية المتحركة، وتلتزم بمجموعات/تكرارات/راحة اليوم من `PlanItem`).
- **التنقل:** مسارات جديدة في `MainActivity`: `training/library?muscle=`, `training/muscles`, `training/muscle/{id}`, `training/equipment`, `training/equipment/{id}`, `training/programs?category=`, `training/program/{id}`, `training/warmup`, `training/glossary`, `training/tips`؛ و`ExerciseDetailScreen` صار يستقبل `onOpenExercise` للتمارين ذات الصلة.
- **المدرب:** `CoachEngine.detectMuscle` يطابق تسميات العضلات الجديدة (الصدر، الظهر، الأكتاف، البايسبس، الترايسبس، البطن، الأرداف، أمامية/خلفية الفخذ، السمانة، الكارديو…).
- **QA (debug فقط):** `app/src/debug/java/me/rn0x/qiwam/debug/DebugTrainingActivity.kt` + تسجيله في `app/src/debug/AndroidManifest.xml`: `am start -n me.rn0x.qiwam/.debug.DebugTrainingActivity --es screen hub|library|muscles|muscle|equipment|equipment_detail|programs|program|warmup|glossary|tips|exercise|session [--es arg …]` لالتقاط أي شاشة دون لمس بيانات المستخدم.
- **الاختبارات:** `app/src/test/java/me/rn0x/qiwam/TrainingCatalogTest.kt` (8 اختبارات) + تحديث `SeedDataTest` (تسميات العضلات وعدد البرامج/التمارين) و`CoachEngine`.

## الملفات الرئيسية
- `tools/training/catalog.py`، `content.py`، `build_training_data.py`، `work/training/…` (مصدر free-exercise-db + credits).
- `app/src/main/assets/data/exercises.json`، `workout_plans.json`، `training/*.json`، `training/images/**`، `licenses/TRAINING_DATA_CREDITS.md`.
- `app/src/main/java/me/rn0x/qiwam/domain/training/TrainingModels.kt`، `data/training/TrainingCatalog.kt`، `domain/model/Models.kt`، `data/local/SeedLoader.kt`، `data/backup/BackupManager.kt`، `ai/CoachEngine.kt`، `ui/QiwamViewModel.kt`، `ui/components/TrainingComponents.kt`، `ui/screens/Training*.kt`، `MainActivity.kt`.
- `app/src/debug/.../DebugTrainingActivity.kt` + `app/src/debug/AndroidManifest.xml`.
- `docs/training/README.md`، `docs/handoffs/PHASE-33.md`، وتحديث `README.md`، `Plan.md`، `docs/DELIVERY.md`، `docs/TESTING.md`، `docs/USER_GUIDE.md`.
- **أدلة بصرية:** 13 لقطة 1080×2400 في `docs/benchmarks/phase33_training_*_phone.png`.

## التحقق
- **الاختبارات:** `.\\gradlew.bat testDebugUnitTest assembleDebug --console=plain` = **129/129 اختباراً في 20 فئة، 0 فشل**؛ `verify-model.ps1` = `VERIFY OK`.
- **الهاتف `733a49a8` (بيانات المستخدم حقيقية):** APK **172,297,187 بايت** مثبت (lastUpdateTime 2026-12-24 07:02:50) وشُغّل التطبيق دون أخطاء؛ `qiwam.db` بقيت `user_version=3` و`exercises=177` و`workout_plans=8` مع بقاء `meal_entries=24` و`analyzed_meals=1`؛ `training_seed_version=2`.
- **المحاكي `emulator-5554`:** APK الجديد مثبت (lastUpdateTime 07:06:06). (المحاكي كان مشغولاً بتطبيق آخر أثناء محاولة التصوير فاعتُمدت لقطات الهاتف.)
- **اللقطات الملتقطة على الهاتف:** الرئيسية، المكتبة، تفاصيل التمرين، العضلات، تفاصيل الصدر، المعدات، تفاصيل الدمبل، البرامج، تفاصيل برنامج 3 أيام، الإحماء، المصطلحات (مفتوحة على «المجموعة»)، النصائح، الجلسة.

## ملاحظات ومخاطر
- صور free-exercise-db تُظهر متدرباً حقيقياً في صالة؛ بعضها بإضاءة داكنة أو خلفيات مختلفة، وقد استُبدلت صور معدات رديئة الجودة (الدمبل، المشاية، القرفصاء…) بصور أوضح من ويكيميديا كومنز.
- تراخيص ويكيميديا: معظم الصور CC BY-SA (تتطلب الإسناد ومشاركة المشتقات بالترخيص نفسه عند إعادة توزيع الصور) — الإسناد موثّق في ملف الاعتمادات داخل التطبيق.
- صور بعض المعدات عامة (مثل «المشاية» لقطة قريبة من لوحة التحكم، و«الجهاز» صورة جهاز سحب عالي) وتُستبدل لاحقاً بصور أوضح عند الحاجة.
- لم تُختبر بعد جولات Gemma الهجينة مع البيانات الجديدة؛ لا علاقة مباشرة بينها وبين التغييرات (النماذج/الخطة الغذائية لم تُمس).
- «المرحلة 32» وما قبلها من الوثائق بقيت كما هي؛ أُضيفت المرحلة 33 بشكل إضافي.
