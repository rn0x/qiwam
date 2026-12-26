# قاعدة بيانات التدريب في «قِوام»

كل بيانات التدريب مضمّنة داخل التطبيق في `app/src/main/assets/data/` وتعمل **دون إنترنت**. لا توجد أي صور مولّدة بالذكاء الاصطناعي؛ كل الصور حقيقية من مصادر مفتوحة الترخيص.

## الملفات
| الملف | الوصف |
|---|---|
| `data/exercises.json` | مكتبة التمارين (الإصدار 2): 177 تمريناً، لكل تمرين صورتان (`training/images/exercises/<id>_0.jpg` و`<id>_1.jpg`) |
| `data/workout_plans.json` | البرامج التدريبية (الإصدار 2): 8 برامج (أول يوم، 3/4/5/6 أيام، منزل بدون أجهزة، منزل بالدمبل) |
| `data/training/muscles.json` | 16 مجموعة عضلية مع صور تشريحية (`training/images/muscles/<id>.png`) |
| `data/training/equipment.json` | 21 أداة/معدّة مع صور حقيقية (`training/images/equipment/<id>.jpg`) |
| `data/training/glossary.json` | 39 مصطلحاً في 6 فئات (عربي/إنجليزي) |
| `data/training/warmup.json` | 4 روتينات إحماء (34 حركة مرتبطة بتمارين المكتبة) |
| `data/training/tips.json` | 21 نصيحة في 4 فئات (عربي/إنجليزي) |
| `data/training/images/hero_body.png` | خريطة عضلات الجسم للبطاقة الرئيسية |
| `licenses/TRAINING_DATA_CREDITS.md` | إسناد وتراخيص صور ويكيميديا كومنز + free-exercise-db |

## مخطط التمرين (Exercise)
```json
{
  "id": "barbell_bench_press",
  "nameAr": "الضغط على البنش بالبار",
  "nameEn": "Barbell Bench Press - Medium Grip",
  "primaryMuscle": "chest",
  "secondaryMuscles": ["shoulders", "triceps"],
  "muscleGroup": "الصدر",
  "category": "strength",
  "equipment": "barbell",
  "equipmentAr": "بار حديد",
  "place": "gym",
  "level": "متوسط",
  "levelEn": "intermediate",
  "mechanic": "compound",
  "force": "push",
  "sets": 4,
  "reps": "6–10 تكرار",
  "restSec": 90,
  "met": 5.5,
  "instructions": ["...3 خطوات عربية..."],
  "instructionsEn": ["...original English steps..."],
  "tips": "نصيحة أداء عربية",
  "youtubeQuery": "Barbell Bench Press - Medium Grip الضغط على البنش بالبار",
  "images": ["data/training/images/exercises/barbell_bench_press_0.jpg", "data/training/images/exercises/barbell_bench_press_1.jpg"],
  "illustrationKey": "bench_press",
  "sourceId": "Barbell_Bench_Press_-_Medium_Grip",
  "isWarmup": false
}
```
- `primaryMuscle` / `secondaryMuscles` / `equipment` تشير إلى معرّفات في `muscles.json` / `equipment.json`.
- `muscleGroup` هو الاسم العربي للعضلة الأساسية (يطابق `nameAr` في `muscles.json`).
- `place`: `home` أو `gym` أو `both`. `level`: `مبتدئ` / `متوسط` / `متقدم`.

## مخطط البرنامج (WorkoutPlan)
```json
{
  "id": "split_3days_ppl",
  "name": "برنامج 3 أيام — دفع / سحب / أرجل",
  "nameEn": "3-Day Push / Pull / Legs Split",
  "description": "...",
  "place": "gym",
  "level": "مبتدئ",
  "goal": "بناء عضلي متكامل بثلاث جلسات",
  "daysPerWeek": 3,
  "durationMin": 55,
  "caloriesEst": 320,
  "category": "split_3",
  "categoryAr": "تقسيم 3 أيام",
  "tagline": "دفع • سحب • أرجل",
  "equipmentAr": "أجهزة الجيم والبار والدمبل",
  "schedule": [{"dayAr": "السبت", "focusAr": "دفع: صدر + أكتاف + ترايسبس"}],
  "tipsAr": ["..."],
  "days": [
    {
      "day": 1,
      "title": "دفع: صدر + أكتاف + ترايسبس",
      "focus": "دفع",
      "weekday": "السبت",
      "rounds": 3,
      "exerciseIds": ["barbell_bench_press", "..."],
      "items": [
        {"exerciseId": "barbell_bench_press", "sets": 4, "reps": "6–10 تكرار", "restSec": 120, "note": "..."}
      ]
    }
  ]
}
```
- `category`: `first_day` / `split_3` / `split_4` / `split_5` / `split_6` / `home`.
- يُبذَر البرنامج في Room عند التشغيل (جدول `workout_plans`) عبر `SeedLoader`، وتُقرأ بياناته الإضافية (schedule/tips/category) مباشرة من الملف عبر `TrainingCatalog`.

## كيف تُعدّل/تضيف بيانات؟
1. عدّل `tools/training/catalog.py` (التمارين) و/أو `tools/training/content.py` (العضلات، المعدات، المصطلحات، الإحماء، النصائح، البرامج).
2. شغّل من جذر المشروع:
   ```powershell
   python tools\training\build_training_data.py --json --images
   ```
   - `--json` فقط: يعيد توليد ملفات JSON دون تنزيل صور.
   - `--images`: ينزّل صور free-exercise-db الناقصة (ويحتفظ بالموجودة)، ويعيد معالجة صور العضلات/المعدات من ويكيميديا كومنز، ويكتب ملف الاعتمادات.
   - مصدر free-exercise-db محفوظ محلياً في `tools/training/work/free_exercise_db.json` (897 تمريناً).
3. عند إضافة صور/تمارين جديدة من ويكيميديا كومنز أضف اسم الملف في `MUSCLE_FILES` أو `EQUIPMENT_FILES` داخل `build_training_data.py` وسيُدرج الإسناد والترخيص تلقائياً في `TRAINING_DATA_CREDITS.md`.
4. **إعادة البذر على الأجهزة القائمة:** ارفع `SeedLoader.TRAINING_SEED_VERSION` (مثلاً إلى 3) لتستبدل الأجهزة التمارين والبرامج تلقائياً عند أول تشغيل.
5. شغّل `.\gradlew.bat testDebugUnitTest assembleDebug` — اختبارات `TrainingCatalogTest` تتحقق من سلامة كل الملفات والصور والبرامج.

## إضافة لغات مستقبلية
- الحقول الحالية بصيغة `nameAr` / `nameEn` / `summaryAr` / `summaryEn` / `instructions` / `instructionsEn`.
- لإضافة لغة ثالثة (مثلاً الفرنسية) أضف حقولاً اختيارية بنفس النمط (`nameFr`, `summaryFr`, `instructionsFr`…) في ملفات JSON، ثم:
  - أضف الحقول إلى نماذج `TrainingModels.kt` (بقيم افتراضية فارغة) و`TrainingCatalog.kt` لن يكسره وجود حقول إضافية.
  - اجعل شاشة العرض تختار الحقل حسب اللغة المطلوبة (المفتاح الحالي `language: "ar"` في رأس كل ملف).
- لا تغيّر المعرّفات (`id`) أو مسارات الصور عند الترجمة حتى تبقى البرامج والمراجع صالحة.

## الترخيص
- بيانات وصور التمارين: **free-exercise-db** — Unlicense (ملكية عامة).
- صور العضلات والمعدات: **Wikimedia Commons** — تراخيص متعددة (CC BY-SA / CC BY / CC0 / Public Domain) مع الإسناد الكامل في `licenses/TRAINING_DATA_CREDITS.md`.
- الترجمة العربية والإرشادات والنصائح والبرامج: من إعداد مشروع «قِوام».
