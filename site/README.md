# الموقع الرسمي الثابت لتطبيق «قِوام» (QIWAM)

موقع تعريفي ثابت (HTML + CSS + JS خفيف بلا أي مكتبات خارجية أو تتبّع) داخل المجلد `site/`، جاهز للنشر على **GitHub Pages** أو أي استضافة مواقع ثابتة (Cloudflare Pages، Netlify، Vercel، Firebase Hosting، أو رفع مباشر).

- **الرابط الرسمي:** `https://qiwam.i8x.net/` (GitHub Pages عبر النطاق المخصص `site/CNAME`، والمستودع عام الآن). رابط GitHub Pages البديل `https://rn0x.github.io/qiwam/` يحوّل إلى النطاق الرسمي.
- **اللغة والاتجاه:** الصفحة الرئيسية عربية بالكامل RTL، وسياسة الخصوصية متاحة **بالعربية والإنجليزية** (`privacy.html` و`privacy-en.html`).

## 1) الصفحات والملفات

| المسار | المحتوى |
|---|---|
| `index.html` | الصفحة الرئيسية: الهيرو مع هاتف دوّار، شريط المزايا المتحرك، 12 بطاقة مزايا، قسم الذكاء المحلي، الإحصائيات المتحركة، معرض 20 لقطة مع Lightbox، الخصوصية والصلاحيات، التحميل وبصمة SHA-256، التقنيات، 9 أسئلة شائعة، التذييل |
| `privacy.html` | سياسة الخصوصية بالعربية (11 قسماً + فهرس جانبي + جدول صلاحيات متجاوب) |
| `privacy-en.html` | Privacy Policy in English (11 sections, LTR, full translation matching `docs/PRIVACY_POLICY_EN.md`) |
| `404.html` | صفحة 404 عربية مستقلة التنسيق |
| `robots.txt` | السماح بالزحف + رابط `sitemap.xml` |
| `sitemap.xml` | 3 روابط مع `lastmod` وروابط `hreflang` |
| `manifest.webmanifest` | بيانات PWA (الاسم، الأيقونات 192/512، الألوان) |
| `.nojekyll` | تعطيل معالجة Jekyll على GitHub Pages |
| `favicon.ico` / `favicon.svg` | أيقونات المتصفح |
| `assets/css/main.css` | كل الأنماط (هوية قِوام: زمردي + ليموني + Tajawal + RTL) |
| `assets/js/main.js` | تفاعلات بلا مكتبات: الهيدر، قائمة الجوال، Scrollspy، ظهور العناصر، العدّادات، الهاتف الدوّار، Lightbox بلوحة المفاتيح واللمس، نسخ البصمة |
| `assets/fonts/` | خط Tajawal مستضاف محلياً (4 أوزان) — بلا طلبات لطرف ثالث |
| `assets/brand/` | الشعار المتجهي `logo.svg` |
| `assets/icons/` | 12 أيقونة SVG للمزايا على ثيم التطبيق |
| `assets/img/` | صورة المشاركة `og-image.jpg` (1200×630)، `icon-512.png`، `icon-192.png`، `apple-touch-icon.png`، `favicon-32.png`، `feature-graphic.webp` |
| `assets/app/` | 6 لقطات داخلية للهاتف الدوّار في الهيرو (WebP 720×1600) |
| `assets/shots/` | 20 لقطة تسويقية بثلاثة أحجام WebP لكل لقطة (`-450` للبطاقات، `-900` للشاشات عالية الكثافة، `-1080` لعرض Lightbox) |

## 2) إعادة توليد الأصول

كل الأصول البصرية (باستثناء HTML/CSS/JS) مولّدة من مصادر المشروع عبر:

```powershell
python -X utf8 tools\site\build_site_assets.py
```

- **المصادر:** `store/play/screenshots/NN-*.jpg` (اللقطات التسويقية 1080×1920)، `store/play/sources/*.png` (اللقطات الخام للهاتف)، `store/play/icon-512.png`، `store/play/feature-graphic-1024x500.png`، `docs/brand/logo.svg`، `docs/assets/icons/feature-*.svg`، `app/src/main/res/font/tajawal_*.ttf`.
- **المتطلبات:** Python 3 + Pillow + Chrome/Chromium/Edge (لتصيير صورة OG بخط Tajawal؛ مرّر `--chrome` عند الحاجة).
- **التحقق الآلي:** 60 ملف WebP للقطات (20×3) + 6 للهاتف + `og-image.jpg` 1200×630 + الأيقونات والخطوط، وإجمالي الأصول نحو 4.4 MB.
- إن غيّرت اللقطات أو ترقيمها: عدّل `SHOTS`/`APP_SHOTS` في المولّد ثم حدّث `assets/shots` ومراجعها في `index.html` و`README.md`.

## 3) المعاينة المحلية

```powershell
python -m http.server 8765 --bind 127.0.0.1 --directory site
# ثم افتح http://127.0.0.1:8765/
```

## 4) النشر على GitHub Pages

### أ) تلقائياً عبر GitHub Actions (مُعدّ سلفاً)

سير العمل `.github/workflows/pages.yml` يرفع محتوى `site/` عند أي دفعة تعدّل `site/**`:

1. في GitHub: **Settings ← Pages ← Build and deployment ← Source:** اختر **GitHub Actions**.
2. ادفع إلى `main` (أو شغّل يدوياً من Actions ← Deploy static site to GitHub Pages ← Run workflow).
3. الرابط الرسمي: `https://qiwam.i8x.net/` (ورابط GitHub Pages `https://rn0x.github.io/qiwam/` يحوّل إليه).

> **الحالة:** المستودع `rn0x/qiwam` عام، وPages مُفعَّل بمصدر **GitHub Actions** والنطاق المخصص `qiwam.i8x.net` مربوط (ملف `site/CNAME` + إعدادات Pages + DNS على Cloudflare). أي دفع يعدّل `site/**` يعيد النشر تلقائياً.

### ب) نشر يدوي سريع (بدون إعداد)

ارفع محتويات مجلد `site/` كما هي إلى أي استضافة ثابتة:

| الاستضافة | الإعداد |
|---|---|
| **Cloudflare Pages** | Framework preset: None · Build command: (فارغ) · Output directory: `site` |
| **Netlify** | Build command: (فارغ) · Publish directory: `site` |
| **Vercel** | Framework preset: Other · Output directory: `site` · بدون Build |
| **Firebase Hosting** | `firebase init hosting` ← public: `site` ← `firebase deploy` |
| **استضافة مشتركة / cPanel** | انسخ محتوى `site/` إلى `public_html` |

## 5) النطاق المخصص وتغييره لاحقاً

النطاق الحالي `https://qiwam.i8x.net` مكتوب في الوسوم المطلقة (canonical، hreflang، Open Graph، JSON-LD، `sitemap.xml`، `robots.txt`) وفي `site/CNAME`، ومربوط في GitHub Pages (Settings ← Pages ← Custom domain) مع DNS على Cloudflare (سجل `qiwam` → GitHub Pages). عند تغيير النطاق لاحقاً:

1. استبدل كل `https://qiwam.i8x.net` بالنطاق الجديد في: `site/index.html`، `site/privacy.html`، `site/privacy-en.html`، `site/sitemap.xml`، `site/robots.txt`.
2. حدّث `site/CNAME` والنطاق في GitHub Pages (Settings ← Pages ← Custom domain) واضبط DNS (سجل `CNAME` إلى `rn0x.github.io` للنطاق الفرعي، أو سجلات `A` لنطاق جذر). مع Cloudflare استخدم Proxy «DNS only» أثناء إصدار الشهادة أو SSL/TLS = Full.
3. حدّث روابط الموقع في: `store/play/listing-ar.md` (حقل Website وسياسة الخصوصية)، `docs/PLAY_COMPLIANCE.md`، و`README.md`.

```powershell
# عرض كل المواضع التي تحتوي الرابط الأساسي
Select-String -Path site\* -Pattern 'qiwam\.i8x\.net' -Recurse
```

## 6) ما المضمّن في تحسين محركات البحث (SEO)

- **وسوم أساسية:** `title` (56 حرفاً)، `meta description` (155–159 حرفاً)، `keywords`، `author`، `robots` مع `max-image-preview:large`، `theme-color`، `color-scheme`.
- **الروابط القانونية:** `canonical` + `hreflang` (`ar` / `en` / `x-default`) للصفحات الثلاث.
- **Open Graph وTwitter:** `og:type/site_name/locale/title/description/url/image` بصورة **1200×630** (`og-image.jpg`، 101 KB) و`twitter:card=summary_large_image` — تعمل المعاينات على واتساب وتيليجرام وإكس ولينكدإن وفيسبوك.
- **بيانات منظمة JSON-LD (Schema.org):**
  - `WebSite` + `Person` (المطوّر) كعقد مشتركة.
  - `MobileApplication` (مع `operatingSystem`، `applicationCategory=HealthApplication`، `softwareVersion`، `fileSize`، `downloadUrl`، `installUrl`، `screenshot`، `featureList`، `offers` مجاني، `privacyPolicy`، `softwareRequirements`/`memoryRequirements`/`storageRequirements`/`permissions`، `releaseNotes`).
  - `FAQPage` بتسع أسئلة مطابقة تماماً للأسئلة الظاهرة في الصفحة (يمكن أن تظهر كأسئلة منسدلة في نتائج البحث).
  - `WebPage` + `BreadcrumbList` في صفحتي الخصوصية.
- **بنية دلالية:** `header`/`nav`/`main`/`section`/`article`/`aside`/`footer`، عنوان `h1` واحد لكل صفحة، تسلسل عناوين سليم، نصوص بديلة عربية وصفية لكل الصور، أسماء ARIA للنماذج التفاعلية.
- **الأداء:** صفر طلبات لطرف ثالث، خطوط محلية مع `preload` و`font-display: swap`، صور WebP بأحجام متجاوبة و`srcset`/`sizes` و`loading="lazy"` و`width`/`height`، CSS/JS صغيران بلا أطر عمل.
- **الزحف:** `robots.txt` + `sitemap.xml` + `.nojekyll` + صفحة `404.html` عربية + `manifest.webmanifest`.
- **إمكانية الوصول والحركة:** `prefers-reduced-motion` (يوقف الحركات والعدّادات والدوران التلقائي)، تنقّل بلوحة المفاتيح، `:focus-visible`، رابط تجاوز، Lightbox بحصر تركيز وإغلاق بـ`Escape` وأسهم RTL.

### قائمة ما بعد النشر (خارج الكود)

1. **Google Search Console:** أضف الموقع (نطاق أو بادئة URL) ← تحقق ← أرسل `sitemap.xml` ← اطلب فهرسة `/` و`/privacy.html` و`/privacy-en.html`.
2. **Bing Webmaster Tools:** أضف الموقع واستورد من Search Console.
3. **Schema Markup Validator / Rich Results Test:** تأكد من `MobileApplication` و`FAQPage` بدون أخطاء.
4. **Facebook Sharing Debugger / X Card Validator / معاينة واتساب:** افحص `og-image.jpg` بعد النشر (قد تحتاج لتحديث الكاش).
5. **PageSpeed Insights:** قياس الأداء Core Web Vitals للموبايل والديسكتوب.
6. **Google Play Console:** في حقل Website ضع `https://qiwam.i8x.net/`، وفي حقل Privacy Policy ضع `https://qiwam.i8x.net/privacy.html` (والنسخة الإنجليزية `https://qiwam.i8x.net/privacy-en.html` متاحة أيضاً).
7. **GitHub:** حقل Homepage للمستودع مضبوط على `https://qiwam.i8x.net/` وموضّح الرابط في `README.md`.

## 7) ملاحظات مهمة

- **زر Google Play** يظهر بحالة «قريباً» (غير قابل للنقر) عن قصد حتى اعتماد النشر على المتجر، ثم عدّله إلى رابط `https://play.google.com/store/apps/details?id=me.rn0x.qiwam`.
- **روابط التحميل** تشير إلى `https://github.com/rn0x/qiwam/releases/latest` وتعمل الآن لأن المستودع عام (الإصدار `v1.0.1` مع `qiwam-1.0.1.apk`).
- **روابط GitHub في التذييل** (دليل المستخدم، التوقيع والرفع، المستودع) تعمل الآن أيضاً بعد جعل المستودع عاماً.
- **لا أسرار ولا تحليلات:** الموقع لا يحتوي أي سكربتات تتبّع (Google Analytics أو غيرهما) ولا مفاتيح ولا روابط خاصة — متوافق مع سياسة خصوصية التطبيق.
- **HTTPS وشهادة GitHub:** الموقع يعمل الآن على `https://qiwam.i8x.net/` بشهادة Cloudflare (لأن Proxy مفعّل على سجل `qiwam`). شهادة GitHub Pages للنطاق و«Enforce HTTPS» يتطلبان إيقاف Proxy مؤقتاً (DNS only) ثم إعادة حفظ النطاق من Settings ← Pages؛ أو يمكن إبقاء Proxy وتفعيل **Always Use HTTPS** من Cloudflare. الصفحات تتضمن تحويلاً فورياً من `http` إلى `https`. التفاصيل في `docs/handoffs/PHASE-55.md`.
- **تحديث سياسة الخصوصية:** حدّث المصدرين `docs/PRIVACY_POLICY.md` و`docs/PRIVACY_POLICY_EN.md` ثم انسخ التعديلات إلى `site/privacy.html` و`site/privacy-en.html` وحدّث تاريخ «آخر تحديث» و`dateModified` في JSON-LD و`sitemap.xml`.
