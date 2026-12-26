# المرحلة 54 — الموقع التعريفي الثابت وسياسة الخصوصية ثنائية اللغة

> **التاريخ:** 27 ديسمبر 2026  
> **المالك:** ريان المالكي (rn0x)  
> **الحالة:** مكتملة ومُتحقَّق منها — جاهزة للنشر على GitHub Pages أو أي استضافة ثابتة.

## 1) طلب المالك
«قم ببناء موقع ثابت للتطبيق فيه كل البيانات والتحميل والمميزات وكل شيء، تصميم احترافي جداً وتأثيرات ورسومات متحركة وما شابه، اهتم جداً في مسألة SEO، بحيث أقدر أرفعه على GitHub Pages أو أي استضافة مواقع ثابتة» — ثم: «أيضاً سياسة الخصوصية إنجليزي وعربي».

## 2) ما أُنجز

### الموقع (`site/`) — عربي RTL بالكامل
- **`index.html`** — صفحة هبوط احترافية بهوية قِوام (زمردي + ليموني + Tajawal) تضم:
  1. **هيدر ثابت** شفاف يتحول لزجاجي عند التمرير + قائمة جوال + Scrollspy (`aria-current`).
  2. **هيرو:** شعار لفظي، شارة الإصدار 1.0.0، عنوان «جسمك… في أفضل قِوام»، وصف، زرّا التحميل (GitHub مفعّل، Google Play بحالة «قريباً»)، ملاحظات الإصدار والحجم والتوقيع، 4 مؤشرات ثقة، وهاتف دوّار يعرض 6 شاشات فعلية من `store/play/sources/` مع بطاقتين عائمتين وحلقات وتوهّج، ونقاط تحكم.
  3. **شريط متحرك (Ticker)** بخصائص التطبيق (يتوقف عند التمرير وعند `prefers-reduced-motion`).
  4. **المزايا:** 12 بطاقة بأيقونات SVG من الهوية (الذكاء المحلي، المدرب الذكي، التغذية، الوجبات، الباركود، المكتبة، التدريب، التقدّم، الماء والحركة، تقارير PDF، بطاقات المشاركة، الخصوصية).
  5. **الذكاء المحلي:** 4 خطوات للتحليل المحلي + 3 بطاقات نماذج (Gemma 4 E2B 3.91GB، Whisper Small 190MB، FoodSeg103 INT8 27.6MB) + ملاحظة التهيئة الأولى.
  6. **قِوام بالأرقام:** لوحة بعدّادات متحركة (518,251 منتجاً، 32,974 عربياً، 9,038 عنصراً، 177 تمريناً، 16 عضلة، 39 مصطلحاً، 8 برامج، 45 قائمة) + 5 شرائح إضافية.
  7. **اللقطات:** معرض كامل للقطات العشرين (5 أعمدة ديسكتوب / 2 جوال) مع Lightbox كامل: عدّاد، تسمية، أسهم، لوحة مفاتيح (`Escape`، `ArrowLeft`=التالي في RTL، `ArrowRight`=السابق، `Home`/`End`، حصر تركيز)، سحب لمسي، إغلاق بالخلفية، استعادة التركيز، وتحميل مسبق للصور المجاورة.
  8. **الخصوصية:** 4 ركائز + تنبيه إرشادي + بطاقة الصلاحيات الاختيارية الخمس وبدائلها + روابط سياسة الخصوصية بالعربية والإنجليزية.
  9. **التحميل:** بطاقة CTA كبيرة، الإصدار 1.0.0، الحزمة `me.rn0x.qiwam`، الحجم 204.8 MB، Android 8.0+، arm64-v8a/x86_64، بصمة APK كاملة مع زر نسخ (واجهة «تم النسخ» + بديل احتياطي)، رابط ملف `.sha256`، ملاحظات التثبيت اليدوي والنماذج الكبيرة.
  10. **التقنيات:** 6 بطاقات (Kotlin 2.2.0، Compose، Room 2.7.2، DataStore، ONNX Runtime 1.32.0، llama.cpp، whisper.cpp، Play Asset Delivery 2.3.0، CameraX 1.4.1، ZXing 3.5.4، Health Connect 1.1.0، PdfDocument، Coil، 269 اختبار وحدة في 33 فئة).
  11. **الأسئلة الشائعة:** 9 أسئلة قابلة للفتح (إنترنت، بيانات وحساب، الحجم، المتطلبات، التثبيت، ليس بديلاً طبياً، الإعلانات، اللغات، التواصل).
  12. **التذييل:** الهوية، روابط الأقسام والسياسات والمستندات، بيانات المطوّر (ريان المالكي — واتساب — البريد)، التنبيه الإرشادي، الحقوق.
- **`privacy.html`** — السياسة العربية (11 قسماً، فهرس جانبي لاصق يتحوّل لوسوم على الجوال، جدول صلاحيات متجاوب يتحوّل لبطاقات على الشاشات الصغيرة، زر طباعة عبر `@media print`).
- **`privacy-en.html`** — English translation كاملة (`lang="en" dir="ltr"`) مع فهرس وبطاقات الصلاحيات وتبديل اللغة.
- **`404.html`** — صفحة 404 عربية مستقلة التنسيق.
- **SEO:** `robots.txt`، `sitemap.xml` (3 روابط + hreflang)، `manifest.webmanifest`، `.nojekyll`، أيقونات (SVG/ICO/PNG/apple-touch)، `og-image.jpg` 1200×630.

### الأصول (`tools/site/build_site_assets.py`)
- 60 ملف WebP للقطات: لكل لقطة `-450` (450×800، 22–32KB)، `-900` (900×1600)، `-1080` (1080×1920 للـLightbox).
- 6 شاشات هاتف WebP (720×1600) للهيرو من `store/play/sources/`.
- `og-image.jpg` 1200×630 (103KB) مُصيَّر بـChrome Headless بخط Tajawal.
- أيقونات PWA ومتصفح من `store/play/icon-512.png`، و`feature-graphic.webp`، ونسخ الخطوط والشعار و12 أيقونة SVG.
- إجمالي الأصول ≈ 4.43 MB، مع تحقق آلي: `SITE ASSETS OK — shots=60 | og=103469 B | assets total=4.43 MB`.

### CSS/JS
- `site/assets/css/main.css`: متغيرات هوية، خلفية متحركة (كرات ضبابية + شبكة)، أنماط كل الأقسام والصفحات الفرعية، استجابة كاملة (980/920/900/820/760/680/640/600/560/390px)، `prefers-reduced-motion`، وطباعة.
- `site/assets/js/main.js`: بلا مكتبات — هيدر، قائمة جوال، Scrollspy، Reveal عبر IntersectionObserver، عدّادات بـ`requestAnimationFrame`، هاتف دوّار (إيقاف عند hover/focus/إخفاء التبويب)، Lightbox، ونسخ الحصن.
- خطوط محلية مستضافة، صفر طلبات خارجية، لا تحليلات ولا تتبّع.

### SEO التفصيلي
- **الصفحة الرئيسية:** `title` 56 حرفاً، `description` 155 حرفاً، `keywords`، `canonical`، `hreflang` (`ar` + `x-default`)، Open Graph كامل (1200×630)، Twitter `summary_large_image`، JSON-LD: `WebSite` + `Person` + `MobileApplication` (بما فيها `applicationCategory=HealthApplication`، `operatingSystem`، `softwareVersion`، `fileSize`، `downloadUrl`، `installUrl`، `screenshot`، `featureList`، `offers`، `privacyPolicy`، `softwareRequirements`، `memoryRequirements`، `storageRequirements`، `permissions`، `releaseNotes`) + `FAQPage` بتسع أسئلة مطابقة للظاهرة.
- **سياستا الخصوصية:** `title`/`description`/`canonical`/`hreflang` (ar/en/x-default)، `og:type=article` + `og:locale`، `WebPage` + `BreadcrumbList` + `dateModified` + `inLanguage`.
- **بنية:** `header/nav/main/section/article/aside/footer`، `h1` واحد لكل صفحة، عناوين متدرجة، `alt` عربي وصفي لكل الصور، `aria-label` للنماذج، `:focus-visible`، رابط تخطٍّ.

### النشر
- `.github/workflows/pages.yml`: نشر `site/` عبر `actions/configure-pages@v5` (مع `enablement: true`) + `upload-pages-artifact@v3` + `deploy-pages@v4` عند الدفع لـ`main` ضمن `site/**` أو يدوياً.
- `site/README.md`: دليل نشر شامل (GitHub Pages، Cloudflare Pages، Netlify، Vercel، Firebase، استضافة عادية)، تغيير النطاق، قائمة SEO بعد النشر، وملاحظات.

### التوثيق
- `docs/PRIVACY_POLICY_EN.md` (الترجمة الإنجليزية الرسمية)، تحديث `README.md` (جدول التوثيق)، `Plan.md` (المرحلة 54)، `docs/TESTING.md` (قسم 31)، `docs/PLAY_COMPLIANCE.md` (قسم 8)، وهذا الملف.

## 3) التحقق
- `python -X utf8 tools\site\build_site_assets.py` ← `SITE ASSETS OK — shots=60 | og=103469 B | assets total=4.43 MB`.
- `check_site.py` ← `SITE CHECK OK`: كل الروابط المحلية موجودة (91 مرجعاً في الرئيسية + 13 لكل صفحة خصوصية + 5 لـ404)، JSON-LD صالح، lang/dir صحيح، 3 روابط sitemap وأيقونات manifest.
- Playwright + Chrome Headless (1440×900، 1024×800، 390×844، DPR 2 للجوال):
  - لا أخطاء `console`/`pageerror`/طلبات فاشلة (0)؛ لا تمرير أفقي على كل المقاسات.
  - الهاتف الدوّار، قائمة الجوال (فتح/إغلاق عند اختيار رابط)، Lightbox (فتح 03 → `ArrowLeft` 04 → `ArrowRight` 03 → `Escape` وإعادة التركيز)، زر النسخ («تم النسخ»)، وفتح الأسئلة الشائعة — كلها ناجحة.
  - صفحات الخصوصية: 11 قسماً لكل لغة، `overflow=0` على الجوال، جدول الصلاحيات يتحول لبطاقات، والنسخة الإنجليزية LTR.
  - مراجعة بصرية لكل الأقسام (لقطات في `%TEMP%\opencode\qiwam_site_build\pw`): الهيرو ديسكتوب/تابلت/موبايل، المزايا، الذكاء، الأرقام، المعرض، الخصوصية، التحميل، الأسئلة، التذييل، الخصوصية عربي/إنجليزي، 404، القائمة والـLightbox على الجوال.
- `tools\verify-model.ps1` ← `VERIFY OK` (لم يُعدَّل كود التطبيق). اختبارات الوحدة 269/269 في 33 فئة (سابقة، غير متأثرة).

## 4) القرارات
- **استضافة الخطوط والشعارات والصور محلياً** بالكامل: لا طلبات لطرف ثالث، اتساق مع «بلا تتبّع»، وسرعة أعلى.
- **الموقع منفصل في `site/`** بدل `docs/` حتى لا يختلط مع وثائق Markdown ولا يتأثر بمعالجة Jekyll (`.nojekyll`).
- **الرابط الأساسي** `https://rn0x.github.io/qiwam/` مضبوط في الوسوم المطلقة، وموثّق كيف يُستبدل عند النطاق المخصص.
- **زر Google Play «قريباً»** غير مفعّل حتى اعتماد النشر (صدق مع الزائر وصفر روابط ميتة)، ويتحول لرابط Play عند الإتاحة.
- **الهاتف في الهيرو يعرض شاشات التطبيق الخام** (`store/play/sources/`) داخل إطار CSS وليس اللقطات التسويقية (لتفادي ازدواج إطار الهاتف).
- **إزالة `data-reveal` عن بطاقة السياسة** حتى تظهر فوراً دون انتظار التمرير (محتوى قانوني يجب أن يكون مقروءاً مباشرة).
- **جدول الصلاحيات** يتحوّل إلى بطاقات على الجوال بدل التمرير الأفقي.

## 5) الملفات
- `site/index.html`، `site/privacy.html`، `site/privacy-en.html`، `site/404.html`، `site/README.md`، `site/robots.txt`، `site/sitemap.xml`، `site/manifest.webmanifest`، `site/.nojekyll`، `site/favicon.ico`، `site/favicon.svg`
- `site/assets/css/main.css`، `site/assets/js/main.js`
- `site/assets/fonts/*`، `site/assets/brand/*`، `site/assets/icons/*`، `site/assets/img/*`، `site/assets/app/*`، `site/assets/shots/*` (60 WebP)
- `tools/site/build_site_assets.py`
- `.github/workflows/pages.yml`
- `docs/PRIVACY_POLICY_EN.md`
- تحديثات: `README.md`، `Plan.md`، `docs/TESTING.md`، `docs/PLAY_COMPLIANCE.md`، `docs/handoffs/PHASE-54.md`

## 6) الخطوات التالية (للمالك)
1. **نشر سريع الآن (اختياري):** Cloudflare Pages / Netlify ← اربط المستودع الخاص ← Output directory: `site` ← بدون build ← يصبح الموقع وسياسة الخصوصية عامين فوراً.
2. **أو GitHub Pages:** بعد تحويل المستودع إلى عام: Settings ← Pages ← Source: **GitHub Actions** ← شغّل `Deploy static site to GitHub Pages` (أو ادفع تعديلاً في `site/`). الرابط: `https://rn0x.github.io/qiwam/`.
3. **Play Console:** ضع رابط سياسة الخصوصية `https://<الرابط>/privacy.html` (والإنجليزية `privacy-en.html`) وحقل Website `https://<الرابط>/`.
4. **SEO بعد النشر:** Search Console (+ `sitemap.xml`)، Rich Results Test للبيانات المنظمة، معاينة OG على واتساب/إكس، PageSpeed Insights.
5. **نطاق مخصص (اختياري):** اتبع القسم 5 في `site/README.md` (استبدال الرابط الأساسي + `CNAME` + DNS).
6. **تحديث الروابط لاحقاً:** عند نشر Play فعّل زر Google Play؛ وعند تغيير اللقطات أعد التوليد عبر `python -X utf8 tools\site\build_site_assets.py`.
