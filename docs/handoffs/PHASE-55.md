# المرحلة 55 — نشر الموقع على GitHub Pages وفتح المستودع وربط النطاق qiwam.i8x.net

> **التاريخ:** 27 ديسمبر 2026  
> **المالك:** ريان المالكي (rn0x)  
> **الحالة:** تم النشر والربط والتحقق الحي — الموقع يعمل على `https://qiwam.i8x.net/` والمستودع عام.

## 1) طلب المالك
«ممتاز خلاص، انشر الموقع وافتح المستودع خليه عام، طبعاً اربط الدومين `qiwam.i8x.net`».

## 2) ما نُفّذ

### أ) المستودع أصبح عاماً
- `rn0x/qiwam` حُوِّل من **Private** إلى **Public**ผ่าน GitHub CLI (`gh repo edit --visibility public --accept-visibility-change-consequences`).
- تأكيد عبر API: `private=false` و`visibility=public`.
- إصدار `v1.0.0` وأصله `qiwam-1.0.0.apk` (214,748,879 بايت) و`qiwam-1.0.0.apk.sha256` متاحة الآن للعامة، وروابط الموقع (GitHub Releases + دليل المستخدم + التوقيع والرفع) تعمل.
- فحص الأسرار قبل الفتح: `build.json` و`qiwam.keystore` و`barcode_catalog.db` (192MB) وملفات الحِزَم لم تكن يوماً ضمن Git (`.gitignore`)؛ لا مفاتيح ولا أسرار في التاريخ المرفوع.
- حقل **Homepage** للمستودع حُدِّث إلى `https://qiwam.i8x.net/`.

### ب) GitHub Pages
- أُنشئ موقع Pages للمستودع بـ`build_type=workflow` (API) والنطاق المخصص `qiwam.i8x.net`.
- سير العمل `.github/workflows/pages.yml` عمل كاملاً: `checkout` ← `configure-pages` ← `upload-pages-artifact` (مجلد `site`) ← `deploy-pages` (تشغيل `52021183369`، 26 ديسمبر 2026 22:55:25 UTC).
- `https://rn0x.github.io/qiwam/` يعيد 301 إلى النطاق الرسمي.

### ج) ربط النطاق `qiwam.i8x.net`
- أُضيف `site/CNAME` بمحتوى `qiwam.i8x.net`.
- استُبدلت جميع الروابط المطلقة من `https://rn0x.github.io/qiwam` إلى `https://qiwam.i8x.net`:
  - `site/index.html` (25 موضعاً)، `site/privacy.html` (14)، `site/privacy-en.html` (14): `canonical`، `hreflang`، `og:url`، `og:image`، `twitter:image`، وJSON-LD (`@id`/`url`/`image`/`screenshot`/`downloadUrl`… إلخ).
  - `site/sitemap.xml` (11 موضعاً)، `site/robots.txt` (سطر `Sitemap`).
  - الوثائق: `site/README.md`، `docs/PLAY_COMPLIANCE.md` (قسم 9 جديد)، `store/play/listing-ar.md` (روابط Play الرسمية)، `docs/PRIVACY_POLICY_EN.md`، `docs/handoffs/PHASE-54.md`.
- أُضيف تحويل فوري من `http` إلى `https` داخل الصفحات الثلاث (لأن Cloudflare لا يعيد التوجيه حالياً).
- **DNS:** نطاق `i8x.net` على Cloudflare (NS: `george.ns.cloudflare.com` و`violet.ns.cloudflare.com`)؛ `qiwam.i8x.net` يُحل إلى عناوين Cloudflare (سجل مُفعَّل عليه Proxy) ويعيد المحتوى من GitHub Pages. الموقع يعمل بالفعل عبر شهادة Cloudflare Universal SSL (`*.i8x.net` من Google Trust Services).

### د) حالة HTTPS (نقطة المتابعة الوحيدة)
- بسبب **Proxy البرتقالي** على Cloudflare لم يُصدر GitHub Pages شهادة Let's Encrypt خاصة بـ`qiwam.i8x.net` بعد (`https_certificate = null`، و`https_enforced = false`؛ محاولة التفعيل ترجع `The certificate does not exist yet`).
- النتيجة الحالية: `https://qiwam.i8x.net/` يعمل بشهادة Cloudflare، و`http://qiwam.i8x.net/` يصل 200 ثم يحوّل من داخل الصفحة إلى HTTPS؛ و`sitemap`/`canonical` كلها HTTPS.
- **لإكمال إعداد GitHub (موصى به):** في Cloudflare ← DNS ← سجل `qiwam`: اجعل Proxy **DNS only** (CNAME إلى `rn0x.github.io`) ← انتظر دقائق حتى تصدر شهادة GitHub ← GitHub ← Settings ← Pages ← احفظ بجوار النطاق ثم فعّل **Enforce HTTPS**. (أو أبقِ Proxy وفعّل **Always Use HTTPS** من Cloudflare ← SSL/TLS ← Edge Certificates).
- لا توجد بيانات دخول Cloudflare في بيئة التطوير/الأدوات (فُحص المتصفح المدمج: شاشة تسجيل الدخول، ولا متغيرات `CLOUDFLARE_API_TOKEN`)، لذلك هذه الخطوة تحتاج المالك أو تزويدنا بـAPI Token بصلاحية DNS/Zone Settings.

## 3) التحقق الحي (بعد النشر)
- **HTTP:** الرئيسية 200 (111,149 بايت HTML؛ `Server: cloudflare`)؛ `privacy.html` 200 (29,005 بايت)؛ `privacy-en.html` 200 (24,622 بايت)؛ `sitemap.xml` 200 (3 روابط كلها `https://qiwam.i8x.net`…)؛ `robots.txt` 200؛ `manifest.webmanifest` 200؛ `og-image.jpg` 200 (103,469 بايت)؛ CSS/JS/خط Tajawal/لقطة WebP 200؛ مسار غير موجود = **404** بصفحة «الصفحة غير موجودة» العربية.
- **Playwright (Chrome Headless، 1440×900 و390×844):**
  - الرئيسية 200 والعنوان صحيح؛ 42 عنصر `<img>` تعمل عند التمرير (صورة الـLightbox المخفية بلا `src` قبل الفتح)؛ صفر أخطاء كونسول وصفر طلبات فاشلة واستجابات ≥400؛ لا تمرير أفقي.
  - Lightbox: فتح 07/20 ← `ArrowLeft` = 08/20 ← `Escape` يغلق؛ قائمة الجوال تفتح؛ صفحتا الخصوصية 11 قسماً لكل لغة بالاتجاه الصحيح.
- **GitHub العام:** روابط المستودع و`releases/latest` (يؤدي إلى `releases/tag/v1.0.0`) وملف APK المباشر تُرجع 200 دون مصادقة.
- **الوثائق:** `tools/verify-model.ps1` ← `VERIFY OK`؛ فحص روابط README/الوثائق سليم؛ `SITE CHECK OK` بعد تحديث الرابط الأساسي.

## 4) الملفات المعدّلة/الجديدة في هذه المرحلة
- `site/CNAME` (جديد)
- `site/index.html`، `site/privacy.html`، `site/privacy-en.html`، `site/sitemap.xml`، `site/robots.txt` (روابط النطاق + تحويل http→https)
- `site/README.md` (الحالة المنشورة والنطاق وملاحظة HTTPS)
- `README.md` (الموقع الرسمي + صفوف الوثائق)
- `store/play/listing-ar.md` (روابط الموقع وسياسة الخصوصية الرسمية + تحديث قائمة ما قبل الإرسال)
- `docs/PLAY_COMPLIANCE.md` (قسم 9: النشر العلني وربط النطاق)
- `docs/PRIVACY_POLICY_EN.md`، `docs/handoffs/PHASE-54.md` (الرابط الجديد)
- `Plan.md` (بند المرحلة 55)، `docs/TESTING.md` (قسم 32)
- `.github/workflows/pages.yml` (كان جاهزاً من المرحلة 54 وعمل بنجاح)
- `docs/handoffs/PHASE-55.md` (هذا الملف)

## 5) الخطوات التالية
1. **اختياري — شهادة GitHub وEnforce HTTPS:** كما في القسم (د) أعلاه (إيقاف Proxy مؤقتاً أو Always Use HTTPS في Cloudflare، أو تمرير Cloudflare API Token لإتمامها برمجياً).
2. **Play Console:** استخدم الآن:
   - Website: `https://qiwam.i8x.net/`
   - Privacy Policy: `https://qiwam.i8x.net/privacy.html` (والإنجليزية `https://qiwam.i8x.net/privacy-en.html`).
3. **SEO بعد النشر:** أضف `https://qiwam.i8x.net/` في Google Search Console وBing Webmaster Tools وأرسل `https://qiwam.i8x.net/sitemap.xml`، ثم افحص Rich Results (`MobileApplication` + `FAQPage`) وPageSpeed Insights.
4. **عند تحديث الموقع لاحقاً:** عدّل في `site/` ثم `git push` — سير العمل يعيد النشر تلقائياً؛ ولإعادة توليد الأصول `python -X utf8 tools\site\build_site_assets.py`.
