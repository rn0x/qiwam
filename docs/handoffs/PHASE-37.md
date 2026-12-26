# PHASE-37 — صور وجبات حقيقية لجداول التغذية (بدل الصور المركّبة/الشفافة)

**التاريخ:** 25 ديسمبر 2026 (بعد منتصف الليل)
**المالك:** ريان المالكي (rn0x)

## 0) طلب المالك
> «جداول التغذية كل شي تمام لكن فيه مشكلة وحدة الي هي صور الوجبة غير احترافية يعني مولدة وشكلها غبي. لازم تبحث عن صور جاهزة لنفس الوجبة حقيقية وليست مولدة.»

## 1) ما تم
- استُبدلت 27 صورة WebP شفافة (كانت مركّبة من قصاصات Mint 3D + Soft Studio على طبق مرسوم) بـ **27 صورة فوتوغرافية حقيقية** لمصوّرين: مربعة **512×512** WebP جودة 82، بلا شفافية، بإجمالي **1,058KB** في `app/src/main/assets/data/nutrition/meals/`.
- **المصادر:**
  - **Wikimedia Commons** — 26 صورة: CC0 (6)، CC BY 4.0/2.0 (5)، CC BY-SA 4.0/2.0 (15).
  - **FoodiesFeed** — صورة واحدة (دجاج مشوي مع بطاطا، المصوّر Danish Rehman) برخصة مكافئة لـ CC0.
- **استبعاد الصور المولّدة:** أثناء البحث ظهر أن مكتبة FoodiesFeed تحتوي صوراً مولّدة بالذكاء الاصطناعي موسومة بوسم `ai food photography` (مثل shakshuka وtomato-omelette وpeanut-butter-toast)؛ رُفضت كلها واستُبدلت بصور فوتوغرافية حقيقية من Wikimedia Commons.
- **ملفات المصادر والإسناد:**
  - `tools/meal_tables/meal_photos_sources.json` — 27 مدخلاً: الملف، العنوان الأصلي، المؤلف، الرخصة ورابطها، رابط الصفحة، رابط التنزيل، إزاحة القص.
  - `app/src/main/assets/licenses/MEAL_IMAGES_CREDITS.md` — جدول الإسناد الكامل بالعربية + ملاحظات الرخص (CC BY وCC BY-SA تتطلب الإسناد؛ النسخ المقصوصة من CC BY-SA تبقى تحت الرخصة نفسها).
- **البناء:** `tools/meal_tables/build_meal_photos.py` (جديد) ينزّل الأصل إن لم يكن في الذاكرة المؤقتة، يقصّ مربعاً 512×512 من المركز أو وفق إزاحة (`crop`)، ويعيد الترميز WebP جودة 82. حُذف `tools/meal_tables/build_meal_images.py` القديم (لم يعد مستخدماً).
- **الواجهة:**
  - `MealTablesScreen.kt`: صورة وجبة الوجبة تملأ الإطار (`ContentScale.Crop`) بحواف دائرية 24dp (96dp) وبلا خلفية شفافة ولا حشوة؛ نافذة التفاصيل 72dp بحواف 20dp و`Crop`؛ تحديث نصوص المنهجية («صور طعام حقيقية»؛ المصادر: Wikimedia Commons + FoodiesFeed) وإزالة ذكر Mint/Soft Studio.
  - `NutritionScreen.kt`: بطاقة «جداول تغذية محسوبة» تعرض صورة الكبسة الحقيقية 82dp بحواف 22dp و`Crop` بلا حشوة.
  - `MealTablesTest.kt`: اختبار جديد `meal photos are 512 square opaque webp files with sane size` (27 صورة فريدة، حاوية RIFF/WEBP، 512×512 من ترويسة VP8/VP8X، بلا قناة ألفا، حجم 5KB–250KB).
  - `tools/verify-model.ps1`: تحديث فحوص الصور (27 صورة WebP حقيقية 512×512، سجل الحقوق يتضمن Wikimedia Commons وCC0 وCC BY-SA 4.0، السكربت والمصادر محفوظة).

## 2) الصور المختارة (27)
| الملف | الوجبة | العنوان الأصلي | المؤلف | الرخصة | المصدر |
|---|---|---|---|---|---|
| `apple_nuts.webp` | تفاح مع زبدة الفول السوداني والجوز | Liat Portal for Foodie Disorder - Healthy snack plate with fruit and nuts.jpg | Liat Portal (Foodie Disorder) | CC BY-SA 4.0 | Wikimedia Commons |
| `avocado_toast_egg.webp` | توست أفوكادو مع البيض والفيتا | Avocado and Egg Toast (Unsplash).jpg | Joseph Gonzalez (miracletwentyone) — عبر Unsplash | CC0 | Wikimedia Commons |
| `banana_dates_milk.webp` | موز وتمر مع حليب (سناك الموز بالحليب) | Mango Banana Smoothie.jpg | Irma Sakul | CC BY-SA 4.0 | Wikimedia Commons |
| `banana_peanut_toast.webp` | توست بزبدة الفول السوداني والموز مع حليب | Peanut butter and banana on toasted homemade bread - Massachusetts.jpg | Daderot | CC0 | Wikimedia Commons |
| `beef_pasta.webp` | مكرونة باللحم المفروم والموزاريلا | La Pasta II (8229776678).jpg | Carlos Lopes | CC BY-SA 2.0 | Wikimedia Commons |
| `cheese_omelette_milk.webp` | ثلاث بيضات بالجبن مع توست وحليب | Mushroom, pepper and cheese omelette.jpg | Mike Peel (www.mikepeel.net) | CC BY-SA 4.0 | Wikimedia Commons |
| `chicken_bulgur_salad.webp` | سلطة برغل بالدجاج المشوي والحمص | Tavuk, bulgur and spoon salad.jpg | E4024 | CC BY-SA 4.0 | Wikimedia Commons |
| `chicken_pasta.webp` | مكرونة بالدجاج المشوي وصلصة الطماطم | POLLO PESTO PRIMAVERA (27230443866).jpg | Prayitno | CC BY 2.0 | Wikimedia Commons |
| `chicken_rice_salad.webp` | صدر دجاج مشوي مع أرز بسمتي وسلطة | Liat Portal for Foodie Disorder - Homemade grilled chicken thighs with rice and Israeli salad.jpg | Liat Portal (Foodie Disorder) | CC BY-SA 4.0 | Wikimedia Commons |
| `chicken_sandwich.webp` | ساندويتش دجاج مشوي بخبز أسمر مع سلطة | Cranberry chicken breast sandwich.jpg | 에그란 (Egran) | CC BY 4.0 | Wikimedia Commons |
| `eggs_toast.webp` | بيض مخفوق بالخضار مع توست أسمر | Scrambled eggs on toast - Joe's Cafe 2024-04-14.jpg | Andy Li | CC0 | Wikimedia Commons |
| `foul_eggs.webp` | فول مدمس مع بيض مسلوق وخبز عربي أسمر | Ful Medames.JPG | Miansari66 | CC0 | Wikimedia Commons |
| `kabsa_chicken.webp` | كبسة دجاج بالأرز والزبيب واللوز | Kabseh.jpg | براء | CC BY-SA 4.0 | Wikimedia Commons |
| `lentil_soup_tuna.webp` | شوربة عدس دافئة مع تونة وتوست أسمر | Lentil soup 1 2024-02-02.jpg | Fastily | CC BY-SA 4.0 | Wikimedia Commons |
| `lentil_stew_toast.webp` | يخنة عدس بالخضار مع خبز عربي وزبادي | Indian Curry Platter with Pulao, Naan, and Dal Tadka.jpg | Sannidhishetty | CC BY-SA 4.0 | Wikimedia Commons |
| `oatmeal_banana.webp` | شوفان بالحليب والموز واللوز | Banana oatmeal 2.jpg | Shisma | CC BY 4.0 | Wikimedia Commons |
| `oatmeal_berries.webp` | شوفان بالحليب والتوت والموز | Oatmeal porridge with fruits.jpg | Shisma | CC BY 4.0 | Wikimedia Commons |
| `omelette_toast.webp` | عجة بياض البيض بالسبانخ والجبن مع توست | Egg and spinach breakfast omelet.jpg | Kurt Kaiser | CC0 | Wikimedia Commons |
| `orange_almonds.webp` | برتقال مع اللوز والتمر | Dried fruits and nuts (30652200547).jpg | pelican (طوكيو) | CC BY-SA 2.0 | Wikimedia Commons |
| `roast_chicken_potato.webp` | دجاج مشوي مع بطاطا وخبز وخضار | Grilled fried roast chicken tobacco white plate with potato kitchen table | Danish Rehman (FoodiesFeed) | CC0 (FoodiesFeed) | FoodiesFeed |
| `shakshuka.webp` | شكشوكة البيض بالطماطم مع خبز عربي أسمر | SHAKSHUKA & FETA - The Meeting Place 2025-06-28.jpg | Andy Li | CC0 | Wikimedia Commons |
| `steak_potato.webp` | ستيك لحم مشوي مع بطاطا مشوية وبروكلي/فاصوليا | Prime Steakhouse - October 2022 - Sarah Stierch 07.jpg | Sarah Stierch (Missvain) | CC BY 4.0 | Wikimedia Commons |
| `trail_mix_yogurt.webp` | زبادي يوناني بالموز والتمر والمكسرات والعسل | Seattle in July 2024 - 08.jpg | Another Believer | CC BY-SA 4.0 | Wikimedia Commons |
| `tuna_pasta.webp` | مكرونة بالتونة وصلصة الطماطم/الموزاريلا | Pasta with Tuna (4690353672).jpg | Katrin Gilger | CC BY-SA 2.0 | Wikimedia Commons |
| `tuna_salad_toast.webp` | تونة مع سلطة أفوكادو وتوست أسمر | Liat Portal for Foodie Disorder - Open tuna salad sandwich with fresh salad.jpg | Liat Portal (Foodie Disorder) | CC BY-SA 4.0 | Wikimedia Commons |
| `yogurt_berries.webp` | زبادي يوناني بالفراولة والتوت واللوز | Berry Parfait, Chick-fil‐A, Northern Blvd.jpg | Elyaqim Mosheh Adam | CC BY-SA 4.0 | Wikimedia Commons |
| `yogurt_cucumber_toast.webp` | زبادي يوناني بالخيار مع توست أسمر | Yogurt with cucumber; Yogur con pepino (Las Siete Orillas project).jpg | El Mono Español | CC BY-SA 4.0 | Wikimedia Commons |

> ملاحظة: الصور تُمثّل الوجبة تمثيلاً بصرياً قريباً (قد يختلف الطبق قليلاً عن الوصفة الدقيقة)؛ مثال: «موز وتمر مع حليب» استُخدمت لها صورة سموذي الموز بالحليب (Mango Banana Smoothie) لعدم توفر صورة مطابقة تماماً برخصة مناسبة.

## 3) التحقق
- **الاختبارات:** `testDebugUnitTest` → **152/152 اختباراً في 22 فئة، 0 فشل** (`MealTablesTest` = 10 اختبارات، منها اختبار الصور الجديد).
- **`tools/verify-model.ps1`:** `VERIFY OK` (منها: `meal images: 27 real WebP photos 512x512 count=27 totalKB=1058`).
- **APK:** `app/build/outputs/apk/debug/app-debug.apk` — **186,159,965 بايت** (بُني 25 ديسمبر 2026 02:25:56)، وتأكّد أن الصور الـ27 داخل الـAPK مطابقة بايتاً لبايت لملفات assets.
- **الهاتف `733a49a8`:** التثبيت `Success` (lastUpdateTime 02:27:38)، التطبيق يعمل بلا انهيار، وبيانات المستخدم سليمة (`user_version=3`؛ 177 تمريناً، 8 برامج، 25 عنصر يوميات — أضاف المالك عنصر إفطار من الجداول أثناء الاستخدام — 1 وجبة محلّلة، قياس وزن، سجل تمرين، 18 سجل ماء).
- **المحاكي `emulator-5554`:** تثبيت وفحص بصري مع تمرير (صور الوجبات الأربع في تشكيلة «سعودية يومية» لجدول تنشيف 2000، وبطاقة «جداول تغذية محسوبة» في صفحة التغذية).
- **اللقطات (`docs/benchmarks/`):**
  - `phase37_meal_photos_sheet.jpg` — لوحة الصور الـ27 النهائية (512×512).
  - `phase37_tables_phone.png` — جداول التغذية على الهاتف (بطاقة الفطور بصورة البيض والتوست الحقيقية).
  - `phase37_dialog_phone.png` — نافذة «التفاصيل والفيتامينات» (صورة 72dp).
  - `phase37_method_phone.png` — نافذة «كيف تُحسب هذه الجداول؟» بالنص المحدّث.
  - `phase37_tables_emulator.png` (الفطور + الغداء)، `phase37_tables_dinner_emulator.png` (شوربة العدس)، `phase37_tables_snack_emulator.png` (زبادي بالتوت).
  - `phase37_nutrition_banner_emulator.png` — صفحة التغذية وبطاقة الجداول بصورة الكبسة الحقيقية.

## 4) ملفات
- معدّلة: `app/src/main/assets/data/nutrition/meals/*.webp` (27)، `app/src/main/java/me/rn0x/qiwam/ui/screens/MealTablesScreen.kt`، `app/src/main/java/me/rn0x/qiwam/ui/screens/NutritionScreen.kt`، `app/src/test/java/me/rn0x/qiwam/MealTablesTest.kt`، `app/src/main/assets/licenses/MEAL_IMAGES_CREDITS.md`، `tools/verify-model.ps1`، `docs/nutrition-tables/README.md`، `docs/ARCHITECTURE.md`، `docs/USER_GUIDE.md`، `README.md`، `Plan.md`، `docs/DELIVERY.md`، `docs/TESTING.md`.
- جديدة: `tools/meal_tables/build_meal_photos.py`، `tools/meal_tables/meal_photos_sources.json`، `docs/handoffs/PHASE-37.md`، لقطات `docs/benchmarks/phase37_*`.
- محذوفة: `tools/meal_tables/build_meal_images.py`.

## 5) ملاحظات ومخاطر
- رخص CC BY (5 صور) وCC BY-SA (15 صورة) تتطلب الإسناد؛ الإسناد الكامل موجود في `MEAL_IMAGES_CREDITS.md` وداخل نافذة المنهجية. قبل أي إطلاق عام يبقى الاحتفاظ بهذا الملف مطلوباً.
- `nutrition_db.json` لم يُمس (SHA-256 كما هو)، ولا تغيير في مخطط Room (`user_version=3`) ولا في `meal_tables.json`.
- الصور مربعة 512×512 وتُعرض بـ`ContentScale.Crop`؛ إن رغب المالك لاحقاً في تكبير الصورة في نافذة التفاصيل يمكن إضافة صورة أكبر.
