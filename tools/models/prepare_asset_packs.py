#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
المرحلة 51 — تجهيز ملفات حِزَم أصول Play Asset Delivery (fast-follow / on-demand).

لا تُدمج النماذج داخل APK؛ هذا السكربت يضع ملفات النماذج داخل مجلدات حِزَم الأصول:
  assetpacks/whisper_small/src/main/assets/ggml-small-q5_1.bin
  assetpacks/gemma_mmproj/src/main/assets/mmproj-gemma-4-E2B-it-Q8_0.gguf
  assetpacks/gemma_llm_1..3/src/main/assets/gemma-4-E2B_q4_0-it.gguf.part{1,2,3}

- يقرأ الأحجام والروابط والبصمات من: app/src/main/assets/data/asset_packs.json + model_manifest.json
  (ومرآة Whisper من SpeechModelManager.kt).
- ينزّل من الرابط الأساسي ثم المرايا (hf-mirror.com) عند الحاجة، ويتحقق من SHA-256.
- يقسّم نموذج Gemma LLM (3.35GB) إلى 3 أجزاء بايتية <= 1.4GB (حد Play: 1.5GB للحزمة الواحدة)،
  ويجمعها التطبيق لاحقاً ويتحقق من بصمتها الكاملة (راجع ai/AssetPackDelivery.kt).
- ثم: .\\gradlew.bat bundleRelease  (لا يُقبل APK للتطبيقات الجديدة على Play)
  وللاختبار المحلي: bundletool build-apks --local-testing ثم install-apks،
  أو فعّل المفتاح التجريبي لحِزَم Play في نسخة debug:
    adb shell run-as me.rn0x.qiwam ... (SharedPreferences: qiwam_debug_asset_packs/force_asset_packs=true)

الاستخدام:
  python -X utf8 tools/models/prepare_asset_packs.py            # تنزيل/تحقق/تجهيز الكل
  python -X utf8 tools/models/prepare_asset_packs.py --check    # تحقق فقط بلا تنزيل
  python -X utf8 tools/models/prepare_asset_packs.py --only whisper_small
"""
import argparse
import hashlib
import io
import json
import os
import shutil
import sys
import time
import urllib.request

sys.stdout.reconfigure(encoding="utf-8")
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
CACHE = os.path.join(ROOT, "tools", "models", ".cache")
CHUNK = 1024 * 1024


def sha256_file(path):
    h = hashlib.sha256()
    with io.open(path, "rb") as f:
        while True:
            b = f.read(CHUNK)
            if not b:
                break
            h.update(b)
    return h.hexdigest()


def load_json(rel):
    with io.open(os.path.join(ASSETS, rel), encoding="utf-8") as f:
        return json.load(f)


def whisper_mirror_url():
    """يستخرج رابط المرآة من SpeechModelManager.kt (URL_MIRROR = \"https://...\") لتفادي التكرار."""
    p = os.path.join(ROOT, "app", "src", "main", "java", "me", "rn0x", "qiwam", "ai", "SpeechModelManager.kt")
    text = io.open(p, encoding="utf-8").read()
    marker = 'const val URL_MIRROR = "'
    i = text.find(marker)
    if i < 0:
        return None
    j = text.find('"', i + len(marker))
    return text[i + len(marker):j] if j > 0 else None


def urls_for(target, packs, manifest):
    """روابط التنزيل بالترتيب لكل هدف: الأساسي ثم المرايا."""
    out = []
    if target == "whisper":
        for p in packs:
            if p["target"] == "whisper":
                out.append("https://huggingface.co/ggerganov/whisper.cpp/resolve/main/" + p["fileName"])
                wm = whisper_mirror_url()
                if wm:
                    out.append(wm)
    else:
        for item in manifest.get("model", []):
            if item.get("kind") == ("vlm_llm" if target == "gemma4_llm" else "vlm_mmproj"):
                out.extend(item.get("urls", []))
    seen = []
    for u in out:
        if u and u not in seen:
            seen.append(u)
    return seen


def download_with_resume(urls, dest, size, sha, label):
    """تنزيل مع استئناف Range وتجربة الروابط بالترتيب. يُرجع True عند النجاح."""
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    part = dest + ".part"
    for url in urls:
        for attempt in (1, 2):
            have = os.path.getsize(part) if os.path.exists(part) else 0
            if have > size:
                os.remove(part)
                have = 0
            if have == size:
                break
            print("  ↓ %s [%s] (%.0f%% سابق) محاولة %d" % (label, url.split('/')[2], 100.0 * have / size, attempt))
            try:
                req = urllib.request.Request(url, headers={"User-Agent": "Qiwam/1.0 (asset pack prep)"})
                if have:
                    req.add_header("Range", "bytes=%d-" % have)
                with urllib.request.urlopen(req, timeout=60) as resp:
                    code = resp.getcode()
                    if code not in (200, 206):
                        raise RuntimeError("HTTP %s" % code)
                    append = code == 206 and have > 0
                    total = have
                    t0 = time.time()
                    last = t0
                    with io.open(part, "ab" if append else "wb") as f:
                        while True:
                            b = resp.read(CHUNK)
                            if not b:
                                break
                            f.write(b)
                            total += len(b)
                            if time.time() - last > 10:
                                last = time.time()
                                mb = (total - have) / 1e6 / max(0.001, time.time() - t0)
                                print("    %.0f%% (%.1f MB/s)" % (100.0 * total / size, mb))
                if os.path.exists(part) and os.path.getsize(part) == size:
                    break
            except Exception as e:  # noqa: BLE001
                print("    فشل: %s" % e)
                time.sleep(1.0)
        if os.path.exists(part) and os.path.getsize(part) == size:
            break
    if not os.path.exists(part) or os.path.getsize(part) != size:
        print("  ✗ لم يكتمل تنزيل %s" % label)
        return False
    if sha:
        actual = sha256_file(part)
        if actual.lower() != sha.lower():
            print("  ✗ بصمة %s غير مطابقة (%s)" % (label, actual))
            os.remove(part)
            return False
    if os.path.exists(dest):
        os.remove(dest)
    os.replace(part, dest)
    print("  ✓ %s (%.2f GB)" % (label, size / 1e9))
    return True


def pack_assets_dir(pack_name):
    return os.path.join(ROOT, "assetpacks", pack_name, "src", "main", "assets")


def clean_pack_dir(pack_name):
    d = pack_assets_dir(pack_name)
    os.makedirs(d, exist_ok=True)
    for name in os.listdir(d):
        if name == ".keep":
            continue
        p = os.path.join(d, name)
        if os.path.isfile(p):
            os.remove(p)


def write_pack(pack_name, file_name, data_path, offset, length):
    d = pack_assets_dir(pack_name)
    os.makedirs(d, exist_ok=True)
    out = os.path.join(d, file_name)
    with io.open(data_path, "rb") as src, io.open(out, "wb") as dst:
        if offset:
            src.seek(offset)
        remaining = length
        while remaining > 0:
            b = src.read(min(CHUNK, remaining))
            if not b:
                raise RuntimeError("unexpected EOF while splitting")
            dst.write(b)
            remaining -= len(b)
    return out


def check_pack(pack_name, file_name, size):
    p = os.path.join(pack_assets_dir(pack_name), file_name)
    if not os.path.exists(p):
        return False, "مفقود"
    if os.path.getsize(p) != size:
        return False, "الحجم %d != %d" % (os.path.getsize(p), size)
    return True, "ok"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true", help="تحقق فقط من الملفات الموجودة بلا تنزيل")
    ap.add_argument("--only", default="", help="قائمة أهداف مفصولة بفاصلة: whisper,gemma_mmproj,gemma_llm")
    args = ap.parse_args()
    only = [x.strip() for x in args.only.split(",") if x.strip()]

    packs = load_json("data/asset_packs.json")["packs"]
    manifest = load_json("data/model_manifest.json")
    limit = 1_500_000_000
    for p in packs:
        if p["sizeBytes"] > limit:
            raise SystemExit("حزمة %s أكبر من حد Play (1.5GB): %d" % (p["packName"], p["sizeBytes"]))

    targets = ["whisper", "gemma_mmproj", "gemma_llm"]
    if only:
        targets = [t for t in targets if any(o == t or o == {"whisper": "whisper_small"}.get(o) for o in only)]

    # قيم مرجعية من المانيفست/الكود للتحقق النهائي
    manifest_model = {m["kind"]: m for m in manifest.get("model", [])}
    whisper = next(p for p in packs if p["target"] == "whisper")
    mmproj = next(p for p in packs if p["target"] == "gemma4_mmproj")
    llm_parts = sorted([p for p in packs if p["target"] == "gemma4_llm"], key=lambda x: x.get("partIndex", 0))
    llm_total = sum(p["sizeBytes"] for p in llm_parts)
    llm_sha = manifest_model["vlm_llm"]["sha256"]
    assert llm_total == manifest_model["vlm_llm"]["sizeBytes"], "parts do not sum to manifest size"

    ok_all = True

    # ---------- whisper ----------
    if "whisper" in targets:
        ok, why = check_pack(whisper["packName"], whisper["fileName"], whisper["sizeBytes"])
        if ok and not args.check and whisper.get("sha256"):
            ok = sha256_file(os.path.join(pack_assets_dir(whisper["packName"]), whisper["fileName"])).lower() == whisper["sha256"].lower()
            why = "بصمة" if not ok else "ok"
        print("[whisper] %s %s" % ("موجود" if ok else why, why if not ok else ""))
        if not ok and not args.check:
            cache = os.path.join(CACHE, whisper["fileName"])
            got = download_with_resume(urls_for("whisper", packs, manifest), cache, whisper["sizeBytes"], whisper.get("sha256", ""), "whisper")
            if got:
                clean_pack_dir(whisper["packName"])
                shutil.copyfile(cache, os.path.join(pack_assets_dir(whisper["packName"]), whisper["fileName"]))
            ok_all = ok_all and got
        elif not ok:
            ok_all = False

    # ---------- gemma mmproj ----------
    if "gemma_mmproj" in targets:
        ok, why = check_pack(mmproj["packName"], mmproj["fileName"], mmproj["sizeBytes"])
        if ok and not args.check and mmproj.get("sha256"):
            ok = sha256_file(os.path.join(pack_assets_dir(mmproj["packName"]), mmproj["fileName"])).lower() == mmproj["sha256"].lower()
            why = "بصمة" if not ok else "ok"
        print("[gemma_mmproj] %s" % ("موجود" if ok else why))
        if not ok and not args.check:
            cache = os.path.join(CACHE, mmproj["fileName"])
            got = download_with_resume(urls_for("gemma4_mmproj", packs, manifest), cache, mmproj["sizeBytes"], mmproj.get("sha256", ""), "gemma mmproj")
            if got:
                clean_pack_dir(mmproj["packName"])
                shutil.copyfile(cache, os.path.join(pack_assets_dir(mmproj["packName"]), mmproj["fileName"]))
            ok_all = ok_all and got
        elif not ok:
            ok_all = False

    # ---------- gemma llm (3 chunks) ----------
    if "gemma_llm" in targets:
        parts_ok = True
        for p in llm_parts:
            ok, why = check_pack(p["packName"], p["fileName"], p["sizeBytes"])
            print("[%s] %s" % (p["packName"], "موجود" if ok else why))
            if not ok:
                parts_ok = False
        if not parts_ok and not args.check:
            cache = os.path.join(CACHE, "gemma-4-E2B_q4_0-it.gguf")
            got = download_with_resume(urls_for("gemma4_llm", packs, manifest), cache, llm_total, llm_sha, "gemma llm")
            if got:
                offset = 0
                for p in llm_parts:
                    clean_pack_dir(p["packName"])
                    write_pack(p["packName"], p["fileName"], cache, offset, p["sizeBytes"])
                    offset += p["sizeBytes"]
                    print("  ✓ قُسّم %s (%d بايت)" % (p["packName"], p["sizeBytes"]))
                # تحقق من أن تجميع الأجزاء يعطي بصمة الملف الكاملة
                h = hashlib.sha256()
                for p in llm_parts:
                    with io.open(os.path.join(pack_assets_dir(p["packName"]), p["fileName"]), "rb") as f:
                        while True:
                            b = f.read(CHUNK)
                            if not b:
                                break
                            h.update(b)
                if h.hexdigest().lower() != llm_sha.lower():
                    print("  ✗ بصمة تجميع الأجزاء غير مطابقة!")
                    got = False
                else:
                    print("  ✓ تجميع الأجزاء يطابق بصمة المانيفست SHA-256")
            ok_all = ok_all and got
        elif not parts_ok:
            ok_all = False

    print("")
    if args.check:
        print("CHECK:", "OK — كل الملفات جاهزة" if ok_all else "ناقص — شغّل السكربت بلا --check للتنزيل والتجهيز")
    else:
        print("DONE — الملفات جاهزة" if ok_all else "INCOMPLETE — راجع الأخطاء أعلاه")
        print("التالي:  .\\gradlew.bat bundleRelease   (ثم ارفع AAB على Play؛ الحِزَم تُستضاف في المتجر ولا تُدمج في APK)")
    return 0 if ok_all else 1


if __name__ == "__main__":
    sys.exit(main())
