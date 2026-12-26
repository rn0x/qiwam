#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""مولّد أصول الموقع الثابت لتطبيق «قِوام» (QIWAM).

المخرجات داخل site/assets/:
- fonts/tajawal-*.ttf            خط Tajawal (4 أوزان)
- brand/logo.svg, favicon.svg    الشعار المتجهي
- icons/feature-*.svg           أيقونات المزايا الـ12
- img/icon-*.png, apple-touch-icon.png, favicon-32.png, favicon.ico
- img/og-image.jpg              صورة المشاركة 1200x630
- img/feature-graphic.webp      الرسم المميز 1024x500
- shots/NN-slug-450.webp        450x800 لبطاقات المعرض
- shots/NN-slug-900.webp        900x1600 لشاشات عالية الكثافة
- shots/NN-slug-1080.webp       1080x1920 لعرض Lightbox

المتطلبات: Python 3 + Pillow + Chrome/Chromium/Edge.
الاستخدام: python -X utf8 tools/site/build_site_assets.py
"""
from __future__ import annotations

import argparse
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from string import Template

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SITE = ROOT / "site"
ASSETS = SITE / "assets"
FONT_SRC = ROOT / "app" / "src" / "main" / "res" / "font"
LOGO_SRC = ROOT / "docs" / "brand" / "logo.svg"
ICONS_SRC = ROOT / "docs" / "assets" / "icons"
PLAY = ROOT / "store" / "play"
SHOTS_SRC = PLAY / "screenshots"
BUILD = Path(tempfile.gettempdir()) / "opencode" / "qiwam_site_build"

FONT_FILES = {
    "tajawal-regular.ttf": "tajawal_regular.ttf",
    "tajawal-medium.ttf": "tajawal_medium.ttf",
    "tajawal-bold.ttf": "tajawal_bold.ttf",
    "tajawal-extrabold.ttf": "tajawal_extrabold.ttf",
}

APP_SHOTS = {
    "home": "phase36_home_phone.png",
    "analysis": "phase44_gemma_text_result_phone.png",
    "coach": "phase34_coach_ui_phone.png",
    "library": "phase49_library_top_emulator.png",
    "training": "phase33_training_hub_phone.png",
    "welcome": "phase52_welcome_emulator_dark.png",
}

FEATURE_ICONS = [
    "feature-models.svg", "feature-coach.svg", "feature-nutrition.svg", "feature-plan.svg",
    "feature-scanner.svg", "feature-library.svg", "feature-training.svg", "feature-water.svg",
    "feature-progress.svg", "feature-reports.svg", "feature-share.svg", "feature-privacy.svg",
]

SIZES = {
    "450": (450, 800, 80),
    "900": (900, 1600, 82),
    "1080": (1080, 1920, 84),
}


def find_chrome(explicit: str | None = None) -> str:
    candidates = [
        explicit, os.environ.get("CHROME"),
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
    ]
    for c in candidates:
        if c and Path(c).is_file():
            return str(c)
    raise SystemExit("لم يُعثر على Chrome/Chromium/Edge. مرّر --chrome أو اضبط CHROME.")


def copy_static() -> None:
    fonts_dir = ASSETS / "fonts"
    brand_dir = ASSETS / "brand"
    icons_dir = ASSETS / "icons"
    for d in (fonts_dir, brand_dir, icons_dir, ASSETS / "img", ASSETS / "shots"):
        d.mkdir(parents=True, exist_ok=True)
    for out_name, src_name in FONT_FILES.items():
        shutil.copyfile(FONT_SRC / src_name, fonts_dir / out_name)
    shutil.copyfile(LOGO_SRC, brand_dir / "logo.svg")
    shutil.copyfile(LOGO_SRC, SITE / "favicon.svg")
    for name in FEATURE_ICONS:
        shutil.copyfile(ICONS_SRC / name, icons_dir / name)


def build_icons() -> None:
    img = ASSETS / "img"
    src = PLAY / "icon-512.png"
    with Image.open(src) as im:
        im = im.convert("RGB")
        if im.size != (512, 512):
            im = im.resize((512, 512), Image.LANCZOS)
        im.save(img / "icon-512.png", optimize=True)
        for size, name in [(192, "icon-192.png"), (180, "apple-touch-icon.png"), (32, "favicon-32.png"), (48, "favicon-48.png")]:
            im.resize((size, size), Image.LANCZOS).save(img / name, optimize=True)
        ico = im.resize((64, 64), Image.LANCZOS)
        ico.save(SITE / "favicon.ico", sizes=[(16, 16), (32, 32), (48, 48), (64, 64)])
    with Image.open(PLAY / "feature-graphic-1024x500.png") as fg:
        fg.convert("RGB").save(img / "feature-graphic.webp", "WEBP", quality=88, method=6)


def build_shots() -> None:
    out = ASSETS / "shots"
    srcs = sorted(SHOTS_SRC.glob("*.jpg"))
    if len(srcs) != 20:
        raise SystemExit(f"المتوقع 20 لقطة في {SHOTS_SRC} ووُجد {len(srcs)}")
    valid: set[str] = set()
    for i, src in enumerate(srcs, 1):
        if not src.name.startswith(f"{i:02d}-"):
            raise SystemExit(f"ترقيم اللقطات غير متطابق: {src.name}")
        stem = src.stem
        with Image.open(src) as im:
            im = im.convert("RGB")
            for suffix, (w, h, q) in SIZES.items():
                name = f"{stem}-{suffix}.webp"
                valid.add(name)
                dest = out / name
                im.resize((w, h), Image.LANCZOS).save(dest, "WEBP", quality=q, method=6)
                print(f"  {name}  {dest.stat().st_size / 1024:.0f} KB")
    for old in out.glob("*.webp"):
        if old.name not in valid:
            old.unlink()


OG_TEMPLATE = Template(
    """<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<style>
$fonts
*{box-sizing:border-box;margin:0;padding:0}
html,body{width:1200px;height:630px;overflow:hidden}
body{font-family:'Tajawal',sans-serif;color:#EEFAF5;background:#04140F}
.stage{position:relative;width:1200px;height:630px;overflow:hidden;
 background:
  radial-gradient(700px 520px at 88% -10%, rgba(18,201,135,.55), rgba(18,201,135,0) 62%),
  radial-gradient(620px 560px at 4% 110%, rgba(199,243,107,.22), rgba(199,243,107,0) 62%),
  linear-gradient(155deg,#03130F 0%,#062A22 42%,#0A4F40 78%,#0D6B55 100%);}
.grid{position:absolute;inset:0;background-image:linear-gradient(rgba(255,255,255,.05) 1px,transparent 1px),linear-gradient(90deg,rgba(255,255,255,.05) 1px,transparent 1px);background-size:56px 56px;-webkit-mask-image:radial-gradient(ellipse 80% 80% at 40% 40%,#000,transparent 78%);opacity:.55}
.ring{position:absolute;border-radius:50%;border:1.5px solid rgba(199,243,107,.16)}
.r1{width:620px;height:620px;left:-90px;top:40px}
.r2{width:460px;height:460px;left:-10px;top:120px;border-color:rgba(255,255,255,.08)}
.glow{position:absolute;left:120px;top:150px;width:420px;height:420px;border-radius:50%;background:radial-gradient(closest-side,rgba(199,243,107,.30),rgba(18,201,135,.12) 55%,transparent 76%);filter:blur(10px)}
.phone{position:absolute;left:158px;top:56px;width:240px;height:488px;padding:9px;border-radius:40px;background:linear-gradient(160deg,#11261F,#03100C);box-shadow:0 30px 70px rgba(0,0,0,.55),0 0 0 1.5px rgba(199,243,107,.35);transform:rotate(-5deg)}
.phone img{display:block;width:100%;height:100%;object-fit:cover;border-radius:32px}
.badge{position:absolute;left:34px;top:452px;display:flex;align-items:center;gap:10px;padding:12px 16px;border-radius:16px;background:linear-gradient(150deg,rgba(10,48,41,.94),rgba(5,26,22,.96));border:1.5px solid rgba(199,243,107,.42);box-shadow:0 16px 36px rgba(0,0,0,.45);direction:rtl}
.badge .ic{width:38px;height:38px;border-radius:11px;background:rgba(199,243,107,.16);display:flex;align-items:center;justify-content:center;color:#C7F36B}
.badge .ic svg{width:21px;height:21px}
.badge b{display:block;font-size:20px;font-weight:800;line-height:1.1;color:#fff}
.badge span{display:block;font-size:13px;font-weight:500;color:#BFE0D4;margin-top:2px}
.content{position:absolute;right:52px;top:44px;width:780px;text-align:right}
.brand{display:flex;align-items:center;gap:14px;margin-bottom:20px}
.brand img{width:62px;height:62px;display:block;filter:drop-shadow(0 8px 18px rgba(0,0,0,.4))}
.brandname{font-size:37px;font-weight:800;line-height:1}
.brandsub{font-size:14px;font-weight:700;letter-spacing:5px;color:#C7F36B;margin-top:4px}
.kicker{display:inline-flex;align-items:center;gap:9px;padding:7px 16px;border-radius:999px;background:rgba(255,255,255,.08);border:1.5px solid rgba(255,255,255,.16);font-size:19px;font-weight:700;color:#EAF8F3;margin-bottom:12px}
.kicker i{width:9px;height:9px;border-radius:50%;background:#C7F36B;display:block}
h1{font-size:64px;font-weight:800;line-height:1.16;letter-spacing:-.5px;white-space:nowrap}
h1 em{font-style:normal;color:#C7F36B}
.sub{margin-top:12px;font-size:25px;font-weight:500;line-height:1.48;color:#CFE8DE;max-width:680px}
.chips{margin-top:18px;display:flex;gap:10px}
.chip{display:inline-flex;align-items:center;gap:8px;height:40px;padding:0 14px 0 16px;border-radius:999px;background:rgba(255,255,255,.09);border:1.5px solid rgba(255,255,255,.16);font-size:18px;font-weight:700;color:#F2FBF7;white-space:nowrap}
.chip svg{width:19px;height:19px;color:#C7F36B}
.foot{position:absolute;right:52px;bottom:30px;display:flex;align-items:center;gap:14px;font-size:18px;font-weight:500;color:#9FC4B8}
.foot b{color:#DDF3EB;font-weight:700}
.foot i{width:4px;height:4px;border-radius:50%;background:#C7F36B;display:block}
</style>
</head>
<body>
<div class="stage">
  <div class="grid"></div>
  <div class="ring r1"></div><div class="ring r2"></div>
  <div class="glow"></div>
  <div class="phone"><img src="$shot"></div>
  <div class="badge"><div class="ic">$ico_lock</div><div><b>ذكاء على جهازك</b><span>لا تُرسل صورك أو محادثاتك إلى أي خادم</span></div></div>
  <div class="content">
    <div class="brand"><img src="$logo" alt=""><div><div class="brandname">قِوام</div><div class="brandsub">QIWAM</div></div></div>
    <div class="kicker"><i></i>تطبيق أندرويد عربي · الإصدار 1.0.0</div>
    <h1>جسمك… في <em>أفضل قِوام</em></h1>
    <p class="sub">تغذية وتدريب ومدرب ذكي محلي — يعمل دون إنترنت، وبياناتك تبقى على جهازك.</p>
    <div class="chips">
      <span class="chip">$ico_wifi<span>بدون إنترنت</span></span>
      <span class="chip">$ico_shield<span>بدون حساب</span></span>
      <span class="chip">$ico_spark<span>ذكاء محلي</span></span>
      <span class="chip">$ico_heart<span>بدون إعلانات</span></span>
    </div>
  </div>
  <div class="foot"><b>Android 8.0 فأحدث</b><i></i><span>تغذية</span><i></i><span>تدريب</span><i></i><span>مدرب ذكي</span><i></i><span>تقارير PDF</span></div>
</div>
</body>
</html>
"""
)

SVG_ICON = (
    '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" '
    'stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">{}</svg>'
)
OG_ICONS = {
    "wifi": '<path d="M2 2l20 20"/><path d="M8.5 16.5a5 5 0 0 1 7 0"/><path d="M5 12.5a10 10 0 0 1 4.2-2.4"/><path d="M10.5 8.3A14 14 0 0 1 21 9.5"/><path d="M8.5 5.8A17 17 0 0 1 22 6.5"/><circle cx="12" cy="20" r="1" fill="currentColor" stroke="none"/>',
    "shield": '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="M9 12l2 2 4-4"/>',
    "spark": '<path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9L12 3z"/><path d="M19 15l.9 2.1L22 18l-2.1.9L19 21l-.9-2.1L16 18l2.1-.9L19 15z"/>',
    "heart": '<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.6l-1-1a5.5 5.5 0 0 0-7.8 7.8l1 1L12 21l7.8-7.6 1-1a5.5 5.5 0 0 0 0-7.8z"/>',
    "lock": '<rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>',
}


def build_app_shots() -> None:
    out = ASSETS / "app"
    out.mkdir(parents=True, exist_ok=True)
    for slug, filename in APP_SHOTS.items():
        src = PLAY / "sources" / filename
        if not src.is_file():
            raise SystemExit(f"missing source {src}")
        with Image.open(src) as im:
            im = im.convert("RGB")
            if im.size != (1080, 2400):
                im = im.resize((1080, 2400), Image.LANCZOS)
            dest = out / f"{slug}.webp"
            im.resize((720, 1600), Image.LANCZOS).save(dest, "WEBP", quality=82, method=6)
            print(f"  app/{dest.name}  {dest.stat().st_size / 1024:.0f} KB")


def build_og(chrome: str) -> None:
    build = BUILD
    build.mkdir(parents=True, exist_ok=True)
    font_css = "\n".join(
        f"@font-face{{font-family:'Tajawal';src:url('{(ASSETS / 'fonts' / name).as_uri()}') format('truetype');"
        f"font-weight:{weight};font-style:normal;font-display:block}}"
        for name, weight in [("tajawal-regular.ttf", 400), ("tajawal-medium.ttf", 500),
                             ("tajawal-bold.ttf", 700), ("tajawal-extrabold.ttf", 800)]
    )
    html = OG_TEMPLATE.substitute(
        fonts=font_css,
        logo=(ASSETS / "brand" / "logo.svg").as_uri(),
        shot=(ASSETS / "shots" / "05-home-dashboard-900.webp").as_uri(),
        ico_lock=SVG_ICON.format(OG_ICONS["lock"]),
        ico_wifi=SVG_ICON.format(OG_ICONS["wifi"]),
        ico_shield=SVG_ICON.format(OG_ICONS["shield"]),
        ico_spark=SVG_ICON.format(OG_ICONS["spark"]),
        ico_heart=SVG_ICON.format(OG_ICONS["heart"]),
    )
    html_path = build / "og.html"
    png_path = build / "og.png"
    html_path.write_text(html, encoding="utf-8")
    for p in (png_path,):
        if p.exists():
            p.unlink()
    cmd = [
        chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--no-first-run",
        "--no-default-browser-check", "--disable-extensions", "--allow-file-access-from-files",
        f"--user-data-dir={build / 'chrome-profile'}", "--virtual-time-budget=3500",
        "--force-device-scale-factor=1", "--window-size=1200,630",
        f"--screenshot={png_path}", html_path.as_uri(),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
    if not png_path.exists():
        raise RuntimeError(f"فشل تصيير صورة OG: {res.stderr[-400:]}")
    with Image.open(png_path) as im:
        im = im.convert("RGB")
        if im.size != (1200, 630):
            im = im.resize((1200, 630), Image.LANCZOS)
        im.save(ASSETS / "img" / "og-image.jpg", "JPEG", quality=90, optimize=True, progressive=True)


def verify() -> list[str]:
    errs: list[str] = []
    shots = sorted((ASSETS / "shots").glob("*.webp"))
    if len(shots) != 60:
        errs.append(f"expected 60 webp shots, found {len(shots)}")
    with Image.open(ASSETS / "img" / "og-image.jpg") as og:
        if og.size != (1200, 630):
            errs.append(f"og size {og.size}")
    for p in [ASSETS / "img" / "icon-512.png", ASSETS / "img" / "icon-192.png",
              ASSETS / "img" / "apple-touch-icon.png", SITE / "favicon.ico",
              ASSETS / "img" / "og-image.jpg", ASSETS / "img" / "feature-graphic.webp"]:
        if not p.is_file() or p.stat().st_size == 0:
            errs.append(f"missing {p}")
    apps = sorted((ASSETS / "app").glob("*.webp"))
    if len(apps) != len(APP_SHOTS):
        errs.append(f"expected {len(APP_SHOTS)} app webp, found {len(apps)}")
    for name in FEATURE_ICONS:
        if not (ASSETS / "icons" / name).is_file():
            errs.append(f"missing icon {name}")
    for name in FONT_FILES:
        if not (ASSETS / "fonts" / name).is_file():
            errs.append(f"missing font {name}")
    return errs


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--chrome")
    args = ap.parse_args()
    chrome = find_chrome(args.chrome)
    print("Chrome:", chrome)
    copy_static()
    build_icons()
    print("shots:")
    build_shots()
    build_app_shots()
    build_og(chrome)
    errs = verify()
    if errs:
        print("VERIFY FAILED:", *errs, sep="\n - ")
        return 1
    total = sum(p.stat().st_size for p in ASSETS.rglob("*") if p.is_file())
    og = (ASSETS / "img" / "og-image.jpg").stat().st_size
    print(f"SITE ASSETS OK — shots=60 | og={og} B | assets total={total / 1024 / 1024:.2f} MB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
