# -*- coding: utf-8 -*-
"""
بناء صور الوجبات الحقيقية لجداول التغذية (WebP 512×512) — المرحلة 37.

كل صورة ملفوتوغرافية حقيقية (وليست مولّدة) من مصادر مفتوحة الرخصة:
  - Wikimedia Commons (CC0 / CC BY / CC BY-SA) — 26 صورة
  - FoodiesFeed (CC0-equivalent) — صورة واحدة (دجاج مشوي مع بطاطا)

الملفات الناتجة: app/src/main/assets/data/nutrition/meals/<file>.webp (27 صورة).
المصادر والإسنادات في: tools/meal_tables/meal_photos_sources.json
وسجل الحقوق في: app/src/main/assets/licenses/MEAL_IMAGES_CREDITS.md

الاستخدام: python tools/meal_tables/build_meal_photos.py [--out <dir>]
يعيد تنزيل الأصل إلى ذاكرة مؤقتة إن لم يكن موجوداً ثم يقصّ المربع الأوسط ويعيد الترميز WebP.
"""
import argparse, io, json, os, sys, time, urllib.request
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
SRC_JSON = os.path.join(HERE, "meal_photos_sources.json")
DEFAULT_OUT = os.path.join(ROOT, "app", "src", "main", "assets", "data", "nutrition", "meals")
CACHE = os.environ.get("QIWAM_PHOTO_CACHE") or os.path.join(os.environ.get("TEMP", "/tmp"), "opencode", "qiwam_meal_photos_raw")
UA_COMMONS = "QiwamApp/1.0 (https://rn0x.me; rn0x.me@gmail.com)"
UA_FF = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"
SIZE = 512

def download(url, dest, ua):
    req = urllib.request.Request(url, headers={"User-Agent": ua})
    with urllib.request.urlopen(req, timeout=120) as r:
        data = r.read()
    with open(dest, "wb") as f:
        f.write(data)

def build(out_dir=DEFAULT_OUT, only=None):
    os.makedirs(CACHE, exist_ok=True)
    os.makedirs(out_dir, exist_ok=True)
    sources = json.load(io.open(SRC_JSON, encoding="utf-8"))
    total = 0
    for e in sources:
        meal, fn = e["meal"], e["file"]
        if only and meal not in only:
            continue
        raw = os.path.join(CACHE, meal + ".img")
        if not os.path.exists(raw) or os.path.getsize(raw) < 2000:
            ua = UA_FF if e["source"] == "FoodiesFeed" else UA_COMMONS
            download(e["direct_url"], raw, ua)
            time.sleep(0.4)
        im = Image.open(raw)
        if im.mode in ("RGBA", "LA", "P"):
            im = im.convert("RGBA")
            bg = Image.new("RGB", im.size, (255, 255, 255))
            bg.paste(im, mask=im.split()[-1])
            im = bg
        else:
            im = im.convert("RGB")
        w, h = im.size
        side = min(w, h)
        ox, oy = (e.get("crop") or [0.5, 0.5])[:2]
        cx, cy = ox * w, oy * h
        l = int(max(0, min(w - side, cx - side / 2.0)))
        t = int(max(0, min(h - side, cy - side / 2.0)))
        sq = im.crop((l, t, l + side, t + side)).resize((SIZE, SIZE), Image.LANCZOS)
        out = os.path.join(out_dir, fn)
        sq.save(out, "WEBP", quality=82, method=6)
        total += os.path.getsize(out)
        print(f"OK  {fn:32s} {os.path.getsize(out)//1024:4d} KB  <- {e['source']} | {e['title'][:58]}")
    print(f"TOTAL {total//1024} KB")

if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=DEFAULT_OUT)
    ap.add_argument("--only", default="")
    args = ap.parse_args()
    build(args.out, set(x.strip() for x in args.only.split(",") if x.strip()))
