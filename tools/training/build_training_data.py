# -*- coding: utf-8 -*-
"""
مولّد بيانات التدريب في «قِوام».
- يبني: data/exercises.json، data/workout_plans.json، data/training/*.json
- ينزّل ويعالج الصور الحقيقية (تمارين: free-exercise-db بترخيص Unlicense، عضلات ومعدات: Wikimedia Commons).
التشغيل:  python tools/training/build_training_data.py --json --images
"""
import argparse
import io
import json
import os
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

from PIL import Image, ImageOps

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
DATA = ASSETS / "data"
TRAINING_DIR = DATA / "training"
IMG_EX = TRAINING_DIR / "images" / "exercises"
IMG_MU = TRAINING_DIR / "images" / "muscles"
IMG_EQ = TRAINING_DIR / "images" / "equipment"
WORK = HERE / "work"

sys.path.insert(0, str(HERE))
import catalog as C  # noqa: E402
import content as K  # noqa: E402

UA = {"User-Agent": "qiwam-app-build/1.0 (https://rn0x.me; rn0x.me@gmail.com)"}
FEDB_RAW = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/"

# صور العضلات (Wikimedia Commons) — اسم الملف كما هو على كومنز
MUSCLE_FILES = {
    "chest": "Pectoralis major.png",
    "back": "Latissimus dorsi.png",
    "lower_back": "Spinalis.png",
    "traps": "Trapezius.png",
    "shoulders": "Deltoid muscle frontal.png",
    "biceps": "Biceps brachii.png",
    "triceps": "Triceps brachii.png",
    "forearms": "Brachioradialis.png",
    "abs": "Rectus abdominis.png",
    "glutes": "Gluteus maximus.png",
    "quads": "Quadriceps he.png",
    "hamstrings": "Hamstrings.gif",
    "calves": "Gastrocnemius.png",
    "adductors": "Adductor muscles of the thigh, anterior view, labeled.png",
    "neck": "Gray1216.svg",
    "cardio": "Heart normal.svg",
}

# صور المعدات (Wikimedia Commons)
EQUIPMENT_FILES = {
    "bodyweight": "Liegestuetz02 ani fcm.gif",
    "dumbbell": "Chrome dumbbells.jpg",
    "barbell": "Olympic barbell.jpg",
    "ez_bar": "Curl Bar weight.jpg",
    "kettlebell": "Competition kettlebells 8-24 kilos.jpg",
    "cable": "Székesfehérvár, Cutler Gym, Combined cable machine.jpg",
    "machine": "Lat Pull down Machine.jpg",
    "bands": "Red resistance tube.jpg",
    "pullup_bar": "Power Rack.JPG",
    "bench": "Incline bench for bench pressing.jpg",
    "squat_rack": "Power Rack.JPG",
    "smith_machine": "Smith machine.webp",
    "leg_press": "Leg Press Machine.jpg",
    "medicine_ball": "Medicine ball.jpg",
    "exercise_ball": "Black exercise ball.jpg",
    "foam_roller": "Wałek do masażu.jpg",
    "treadmill": "A woman is focused on starting her cardio workout on a treadmill at a gym.jpg",
    "stationary_bike": "Cyclette JK 254.jpg",
    "rowing_machine": "Rowing machine.jpg",
    "jump_rope": "Core Skipping ropeB.jpg",
    "other": "Weight plates in gym 20180112.jpg",
}

HERO_FILE = "Muscles front and back.svg"

DEFAULT_PLACE_BY_EQ = {
    "bodyweight": "home", "bands": "home", "exercise_ball": "home", "medicine_ball": "home",
    "foam_roller": "home", "jump_rope": "home",
    "barbell": "gym", "cable": "gym", "machine": "gym", "ez_bar": "gym",
    "treadmill": "gym", "stationary_bike": "gym", "rowing_machine": "gym",
    "smith_machine": "gym", "leg_press": "gym", "squat_rack": "gym",
    "dumbbell": "both", "kettlebell": "both", "pullup_bar": "both", "other": "both", "bench": "both",
}

ILLUSTRATION_FOR_PATTERN = {
    "pushup": "pushup", "incline_pushup": "pushup", "decline_pushup": "pushup",
    "bench_barbell": "bench_press", "bench_dumbbell": "bench_press", "fly_dumbbell": "chest_fly",
    "fly_cable": "chest_fly", "machine_press": "bench_press", "dips": "triceps_dip",
    "pullup": "pullup", "chinup": "pullup", "lat_pulldown": "lat_pulldown", "seated_row": "row",
    "barbell_row": "row", "dumbbell_row": "row", "machine_row": "row", "inverted_row": "row",
    "straight_arm": "lat_pulldown", "deadlift": "deadlift", "rdl": "deadlift",
    "good_morning": "deadlift", "squat_barbell": "squat", "front_squat": "squat",
    "squat_machine": "squat", "squat_bodyweight": "squat", "squat_goblet": "squat",
    "leg_press": "leg_press", "leg_extension": "squat", "leg_curl": "leg_press",
    "lunge": "lunge", "split_squat": "lunge", "step_up": "lunge", "hip_thrust": "glute_bridge",
    "glute_bridge": "glute_bridge", "glute_kickback": "glute_bridge", "pull_through": "deadlift",
    "hip_abduction": "squat", "hip_adduction": "squat", "calf_raise": "calf_raise",
    "shoulder_press_barbell": "shoulder_press", "shoulder_press_dumbbell": "shoulder_press",
    "arnold_press": "shoulder_press", "shoulder_press_machine": "shoulder_press",
    "lateral_raise": "lateral_raise", "front_raise": "lateral_raise", "rear_delt_fly": "lateral_raise",
    "face_pull": "row", "upright_row": "row", "shrug": "shoulder_press",
    "curl_barbell": "bicep_curl", "curl_dumbbell": "bicep_curl", "curl_cable": "bicep_curl",
    "curl_machine": "bicep_curl", "hammer_curl": "bicep_curl", "preacher_curl": "bicep_curl",
    "concentration_curl": "bicep_curl", "pushdown": "triceps_dip", "overhead_triceps": "triceps_extension",
    "skullcrusher": "triceps_extension", "close_grip_press": "bench_press",
    "kickback_triceps": "triceps_extension", "wrist_curl": "bicep_curl", "farmers_walk": "deadlift",
    "wrist_roller": "bicep_curl", "plank": "plank", "side_plank": "plank", "crunch": "crunch",
    "bicycle_crunch": "crunch", "reverse_crunch": "leg_raise", "leg_raise_lying": "leg_raise",
    "hanging_leg_raise": "leg_raise", "russian_twist": "crunch", "cable_crunch": "crunch",
    "ab_roller": "plank", "dead_bug": "plank", "pallof_press": "plank", "wood_chop": "crunch",
    "flutter_kicks": "leg_raise", "jackknife": "crunch", "jumping_jacks": "jumping_jack",
    "high_knees": "high_knees", "mountain_climber": "mountain_climber", "burpees": "burpee",
    "jump_rope": "jumping_jack", "treadmill_walk": "running", "treadmill_run": "running",
    "stationary_bike": "running", "elliptical": "running", "rowing_machine": "row",
    "step_mill": "running", "shadow_boxing": "jumping_jack", "butt_kicks": "high_knees",
    "kettlebell_swing": "deadlift", "trap_bar_deadlift": "deadlift", "glute_ham_raise": "deadlift",
    "stretch": "stretching",
}


def load_fedb():
    p = WORK / "free_exercise_db.json"
    if not p.exists():
        print("Downloading free-exercise-db ...")
        raw = http_get("https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json")
        p.write_bytes(raw)
    return {e["id"]: e for e in json.loads(p.read_text(encoding="utf-8"))}


def http_get(url, timeout=60, retries=3):
    last = None
    for i in range(retries):
        try:
            req = urllib.request.Request(url, headers=UA)
            return urllib.request.urlopen(req, timeout=timeout).read()
        except Exception as e:  # noqa: BLE001
            last = e
            time.sleep(1.5 * (i + 1))
    raise last


def build_exercises(fedb):
    out = []
    for e in C.EXERCISES:
        src = fedb.get(e["fedb"])
        if src is None:
            raise SystemExit("FEDB id not found: " + e["fedb"])
        eid = e["id"]
        pattern = e["pattern"]
        primary = e["primary"]
        eq = e.get("eq") or C.FEDB_EQUIPMENT_MAP.get(src["equipment"], "other")
        eq_ar = C.EQUIPMENT_AR[eq]
        place = e.get("place") or DEFAULT_PLACE_BY_EQ.get(eq, "both")
        if place == "home" and e.get("place") == "both":
            place = "both"
        lvl_en = e.get("lvl") or src["level"]
        cat = e.get("cat") or src.get("category") or "strength"
        if cat == "powerlifting":
            cat = "strength"
        if cat == "cardio" or primary == "cardio" and cat == "strength":
            cat = "cardio"

        # عضلات ثانوية
        sec = []
        for m in src.get("secondaryMuscles", []):
            mid = C.FEDB_MUSCLE_MAP.get(m)
            if mid and mid != primary and mid not in sec:
                sec.append(mid)
        for mid in e.get("sec", []):
            if mid != primary and mid not in sec:
                sec.append(mid)

        d_sets, d_reps, d_rest = C.PATTERN_DEFAULT[pattern]
        sets = e.get("sets", d_sets)
        reps = e.get("reps", d_reps)
        rest = e.get("rest", d_rest)
        met = e.get("met", C.PATTERN_MET[pattern])
        steps = e.get("steps") or C.PATTERN_STEPS[pattern]
        tip = e.get("tip") or C.PATTERN_TIPS[pattern]

        out.append({
            "id": eid,
            "nameAr": e["nameAr"],
            "nameEn": src["name"],
            "primaryMuscle": primary,
            "secondaryMuscles": sec,
            "muscleGroup": {m["id"]: m["nameAr"] for m in K.MUSCLES}.get(primary, C.MUSCLE_AR[primary]),
            "category": cat,
            "equipment": eq,
            "equipmentAr": eq_ar,
            "place": place,
            "level": C.AR_LEVEL[lvl_en],
            "levelEn": lvl_en,
            "mechanic": src.get("mechanic", "compound"),
            "force": src.get("force", "push") or "static",
            "sets": sets,
            "reps": reps,
            "restSec": rest,
            "met": met,
            "instructions": steps,
            "instructionsEn": src.get("instructions", []),
            "tips": tip,
            "youtubeQuery": "{} {}".format(src["name"], e["nameAr"]),
            "images": ["data/training/images/exercises/{}_0.jpg".format(eid),
                       "data/training/images/exercises/{}_1.jpg".format(eid)],
            "illustrationKey": ILLUSTRATION_FOR_PATTERN.get(pattern, "pushup"),
            "sourceId": e["fedb"],
            "isWarmup": cat in ("stretching",),
        })
    return out


def build_programs(exercises):
    ids = {e["id"] for e in exercises}
    plans = []
    for p in K.PLANS:
        for d in p["days"]:
            for it in d["items"]:
                if it["exerciseId"] not in ids:
                    raise SystemExit("Program {} references unknown exercise {}".format(p["id"], it["exerciseId"]))
        p2 = dict(p)
        p2["days"] = [dict(d, exerciseIds=[i["exerciseId"] for i in d["items"]]) for d in p["days"]]
        plans.append(p2)
    return plans


def write_json(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=1), encoding="utf-8")
    print("wrote", path.relative_to(ROOT), "({:,} bytes)".format(path.stat().st_size))


def build_json():
    fedb = load_fedb()
    exercises = build_exercises(fedb)
    programs = build_programs(exercises)

    # التحقق من الإحماء
    ex_ids = {e["id"] for e in exercises}
    for r in K.WARMUP_ROUTINES:
        for it in r["items"]:
            if it["exerciseId"] not in ex_ids:
                raise SystemExit("Warmup {} references unknown exercise {}".format(r["id"], it["exerciseId"]))
    # التحقق من العضلات والمعدات
    muscle_ids = {m["id"] for m in K.MUSCLES}
    eq_ids = {q["id"] for q in K.EQUIPMENT}
    for e in exercises:
        if e["primaryMuscle"] not in muscle_ids:
            raise SystemExit("Unknown muscle " + e["primaryMuscle"])
        for s in e["secondaryMuscles"]:
            if s not in muscle_ids:
                raise SystemExit("Unknown secondary muscle " + s)
        if e["equipment"] not in eq_ids:
            raise SystemExit("Unknown equipment " + e["equipment"])

    muscles_out = []
    for m in K.MUSCLES:
        m2 = dict(m)
        m2["image"] = "data/training/images/muscles/{}.png".format(m["id"])
        muscles_out.append(m2)

    eq_out = []
    for q in K.EQUIPMENT:
        q2 = dict(q)
        q2["image"] = "data/training/images/equipment/{}.jpg".format(q["id"])
        q2.setdefault("highlight", [])
        eq_out.append(q2)

    write_json(DATA / "exercises.json", {
        "version": 2,
        "language": "ar",
        "source": "free-exercise-db (Unlicense) + QIWAM Arabic localization",
        "sourceUrl": "https://github.com/yuhonas/free-exercise-db",
        "count": len(exercises),
        "exercises": exercises,
    })
    write_json(DATA / "workout_plans.json", {
        "version": 2,
        "language": "ar",
        "count": len(programs),
        "plans": programs,
    })
    write_json(TRAINING_DIR / "muscles.json", {"version": 1, "language": "ar", "count": len(muscles_out), "muscles": muscles_out})
    write_json(TRAINING_DIR / "equipment.json", {"version": 1, "language": "ar", "count": len(eq_out), "equipment": eq_out})
    write_json(TRAINING_DIR / "glossary.json", {
        "version": 1, "language": "ar", "categories": K.GLOSSARY_CATEGORIES, "count": len(K.GLOSSARY), "terms": K.GLOSSARY,
    })
    write_json(TRAINING_DIR / "warmup.json", {
        "version": 1, "language": "ar", "count": len(K.WARMUP_ROUTINES), "routines": K.WARMUP_ROUTINES,
    })
    write_json(TRAINING_DIR / "tips.json", {
        "version": 1, "language": "ar", "categories": K.TIP_CATEGORIES, "count": len(K.TIPS), "tips": K.TIPS,
    })
    print("EXERCISES:", len(exercises), "PROGRAMS:", len(programs), "MUSCLES:", len(muscles_out), "EQUIPMENT:", len(eq_out))
    return exercises


# ===================== الصور =====================
def save_jpeg(im, path, width, quality=76, crop_ratio=None):
    im = ImageOps.exif_transpose(im)
    if im.mode in ("RGBA", "LA", "P"):
        im = im.convert("RGBA")
        bg = Image.new("RGB", im.size, (255, 255, 255))
        bg.paste(im, mask=im.split()[-1])
        im = bg
    else:
        im = im.convert("RGB")
    if crop_ratio:
        im = ImageOps.fit(im, (width, int(round(width / crop_ratio))), method=Image.LANCZOS, centering=(0.5, 0.45))
    elif im.width > width:
        h = int(round(im.height * width / im.width))
        im = im.resize((width, h), Image.LANCZOS)
    path.parent.mkdir(parents=True, exist_ok=True)
    im.save(path, "JPEG", quality=quality, optimize=True, progressive=True)


def save_png(im, path, max_side=560):
    im = ImageOps.exif_transpose(im)
    if getattr(im, "is_animated", False):
        im.seek(0)
    im = im.convert("RGBA")
    # قصّ الهوامش الشفافة الزائدة
    try:
        bbox = im.getbbox()
        if bbox:
            im = im.crop(bbox)
    except Exception:
        pass
    if max(im.size) > max_side:
        ratio = max_side / float(max(im.size))
        im = im.resize((max(1, int(im.width * ratio)), max(1, int(im.height * ratio))), Image.LANCZOS)
    # لوحة شفافة موحّدة 560×560 مع الحفاظ على النسبة
    canvas = Image.new("RGBA", (max_side, max_side), (0, 0, 0, 0))
    im.thumbnail((max_side - 24, max_side - 24), Image.LANCZOS)
    canvas.paste(im, ((max_side - im.width) // 2, (max_side - im.height) // 2), im)
    path.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(path, "PNG", optimize=True)


def commons_info(title, width=900):
    q = urllib.parse.urlencode({
        "action": "query", "titles": "File:" + title, "prop": "imageinfo",
        "iiprop": "url|size|mime|extmetadata", "iiurlwidth": str(width), "format": "json",
    })
    data = json.loads(http_get("https://commons.wikimedia.org/w/api.php?" + q))
    pages = data["query"]["pages"]
    page = next(iter(pages.values()))
    if "imageinfo" not in page:
        raise RuntimeError("Commons file missing: " + title)
    return page["imageinfo"][0]


def download_commons(title, width=900):
    info = commons_info(title, width)
    em = info.get("extmetadata", {})
    lic = em.get("LicenseShortName", {}).get("value", "?")
    artist = em.get("Artist", {}).get("value", "")
    desc_url = info.get("descriptionurl", "")
    # thumburl يعيد PNG للـ SVG/GIF، وصورة بعرض width للـ JPEG/PNG
    url = info.get("thumburl") or info.get("url")
    if info.get("mime") == "image/png" and (info.get("width") or 0) <= width:
        url = info.get("url")
    raw = http_get(url)
    im = Image.open(io.BytesIO(raw))
    meta = {"title": title, "license": lic, "artist": artist, "url": desc_url, "sourceUrl": info.get("url", "")}
    return im, meta


def process_exercise_images(exercises, fedb):
    IMG_EX.mkdir(parents=True, exist_ok=True)
    # تمارين لا تتوفر لها صور في free-exercise-db: نستخدم إطارات حقيقية من تمارين مشابهة في المصدر نفسه
    IMAGE_SOURCES = {
        "jumping_jacks": [("Star_Jump", 0), ("Star_Jump", 1)],
        "high_knees": [("Fast_Skipping", 0), ("Fast_Skipping", 1)],
        "butt_kicks": [("Single_Leg_Butt_Kick", 0), ("Single_Leg_Butt_Kick", 1)],
        "burpees": [("Plyo_Push-up", 0), ("Star_Jump", 1)],
    }
    total = 0
    misses = []
    for e in exercises:
        eid = e["id"]
        if eid in IMAGE_SOURCES:
            specs = IMAGE_SOURCES[eid]
        else:
            src = fedb[e["sourceId"]]
            imgs = src.get("images") or []
            if not imgs:
                misses.append(eid)
                continue
            specs = [(e["sourceId"], 0), (e["sourceId"], min(1, len(imgs) - 1))]
        for frame, (src_id, src_frame) in enumerate(specs):
            dest = IMG_EX / "{}_0.jpg".format(eid) if frame == 0 else IMG_EX / "{}_1.jpg".format(eid)
            if dest.exists() and dest.stat().st_size > 1500:
                total += 1
                continue
            rel = fedb[src_id]["images"][src_frame]
            raw = http_get(FEDB_RAW + urllib.parse.quote(rel))
            im = Image.open(io.BytesIO(raw))
            save_jpeg(im, dest, width=440, quality=76)
            total += 1
        if total % 60 == 0:
            print("  exercise images:", total)
    print("exercise images ready:", total, "missing:", misses)
    return misses


def process_muscles():
    credits = []
    for mid, title in MUSCLE_FILES.items():
        dest = IMG_MU / "{}.png".format(mid)
        cache = WORK / "commons" / (title.replace("/", "_") + ".info.json")
        try:
            im, meta = download_commons(title, width=1000)
            save_png(im, dest, max_side=560)
            credits.append(dict(meta, file=str(dest.relative_to(ASSETS)), kind="muscle", id=mid))
            print("  muscle", mid, dest.stat().st_size)
        except Exception as ex:  # noqa: BLE001
            print("  MUSCLE FAILED", mid, title, ex)
    return credits


def process_equipment():
    credits = []
    for qid, title in EQUIPMENT_FILES.items():
        dest = IMG_EQ / "{}.jpg".format(qid)
        try:
            im, meta = download_commons(title, width=1200)
            save_jpeg(im, dest, width=680, quality=75, crop_ratio=1.42)
            credits.append(dict(meta, file=str(dest.relative_to(ASSETS)), kind="equipment", id=qid))
            print("  equipment", qid, dest.stat().st_size)
        except Exception as ex:  # noqa: BLE001
            print("  EQUIPMENT FAILED", qid, title, ex)
    # بار العقلة: صورة حقيقية من free-exercise-db (العقلة)
    try:
        raw = http_get(FEDB_RAW + "Pullups/0.jpg")
        im = Image.open(io.BytesIO(raw))
        save_jpeg(im, IMG_EQ / "pullup_bar.jpg", width=680, quality=76, crop_ratio=1.42)
        for c in credits:
            if c["id"] == "pullup_bar":
                c.update(title="Pullups/0.jpg", url="https://github.com/yuhonas/free-exercise-db/blob/main/exercises/Pullups/0.jpg",
                         license="Unlicense", artist="free-exercise-db")
                break
        print("  equipment pullup_bar replaced with FEDB pull-up photo")
    except Exception as ex:  # noqa: BLE001
        print("  pullup photo failed", ex)
    return credits


def process_hero():
    dest = TRAINING_DIR / "images" / "hero_body.png"
    try:
        im, meta = download_commons(HERO_FILE, width=1000)
        save_png(im, dest, max_side=760)
        print("  hero", dest.stat().st_size)
        return [dict(meta, file=str(dest.relative_to(ASSETS)), kind="hero", id="hero_body")]
    except Exception as ex:  # noqa: BLE001
        print("  HERO FAILED", ex)
        return []


def write_credits(credits):
    lines = [
        "# مصادر بيانات وصور التدريب — «قِوام»",
        "",
        "## بيانات التمارين",
        "- **free-exercise-db** — https://github.com/yuhonas/free-exercise-db — رخصة **Unlicense** (ملكية عامة).",
        "  تمت ترجمة أسماء التمارين وإرشاداتها إلى العربية وإضافة تصنيفات العضلات والمعدات والإطارات الزمنية.",
        "  صور التمارين (إطاران لكل تمرين) من المستودع نفسه وتم تصغيرها وضغطها لتناسب التطبيق.",
        "",
        "## صور العضلات والمعدات (Wikimedia Commons)",
        "كل الصور أدناه من ويكيميديا كومنز وتُستخدم وفق تراخيصها المذكورة مع الإسناد:",
        "",
        "| الاستخدام | الملف في التطبيق | ملف كومنز | الترخيص | المؤلف/المصدر |",
        "|---|---|---|---|---|",
    ]
    import re
    for c in credits:
        artist = re.sub(r"<[^>]+>", "", c.get("artist", "") or "").replace("|", "/").strip()[:80]
        lines.append("| {} / {} | `{}` | [{}]({}) | {} | {} |".format(
            c["kind"], c["id"], c["file"], c["title"], c["url"], c["license"], artist or "Wikimedia Commons"))
    lines += [
        "",
        "ملاحظة: الترخيص CC BY-SA يتطلب الإسناد ومشاركة المشتقات بالترخيص نفسه عند إعادة توزيع الصور.",
        "تم تعديل الصور (تصغير/قص/ضغط/تفريغ أول إطار للصور المتحركة).",
    ]
    path = ASSETS / "licenses" / "TRAINING_DATA_CREDITS.md"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("credits written", path.relative_to(ROOT))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--json", action="store_true")
    ap.add_argument("--images", action="store_true")
    ap.add_argument("--ex-only", action="store_true")
    args = ap.parse_args()
    if not (args.json or args.images):
        args.json = args.images = True
    TRAINING_DIR.mkdir(parents=True, exist_ok=True)
    fedb = load_fedb()
    exercises = build_exercises(fedb)
    if args.json:
        build_json()
    if args.images:
        process_exercise_images(exercises, fedb)
        if not args.ex_only:
            credits = process_muscles() + process_equipment() + process_hero()
            (WORK / "credits.json").write_text(json.dumps(credits, ensure_ascii=False, indent=1), encoding="utf-8")
            write_credits(credits)


if __name__ == "__main__":
    main()
