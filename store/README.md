# أصول متجر Google Play

هذا المجلد يحتوي كل ما يلزم لصفحة التطبيق على Google Play:

```text
store/play/
  icon-512.png                    أيقونة المتجر (512×512، PNG، ≤ 1 MB)
  feature-graphic-1024x500.png    الرسم المميز (1024×500، PNG، ≤ 15 MB)
  screenshots/                    20 لقطة تسويقية (1080×1920، JPEG، 9:16)
  listing-ar.md                   نصوص الصفحة: الاسم، الوصف القصير والكامل، ملاحظات الإصدار، ترتيب اللقطات
```

- تفاصيل الأصول والمقاسات وترتيب الرفع: [`../docs/STORE_ASSETS.md`](../docs/STORE_ASSETS.md)
- إعادة التوليد: `python -X utf8 tools\store\generate_store_assets.py`
