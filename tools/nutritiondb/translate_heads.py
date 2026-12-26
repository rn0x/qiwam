# -*- coding: utf-8 -*-
"""Translate unique food headwords of the new nutrition DB using a strong local MT model.

Only the head food name (before the first comma/bracket) is translated: the UI displays
short Arabic ingredient names, while the full English name stays in the `en` field for matching.
Model: Helsinki-NLP/opus-mt-tc-big-en-ar (local build-time model, deleted after build).
Output: work/head_translations.json
"""
from __future__ import annotations

import json
import re
import time
from pathlib import Path

import torch
from transformers import AutoTokenizer, MarianMTModel

HERE = Path(__file__).resolve().parent
WORK = HERE / "work"
QUEUE = WORK / "translate_queue.json"
OUT = WORK / "head_translations.json"
MODEL_NAME = "Helsinki-NLP/opus-mt-tc-big-en-ar"

# Food-term fixes applied after MT (Saudi menu terms).
FIX = {
    "التواريخ": "تمر", "تواريخ": "تمر", "التمر": "تمر", "تاريخ": "تمر", "فاكهة التواريخ": "تمر",
    "حساء العدس": "شوربة عدس", "شوربة العدس": "شوربة عدس",
    "لحم البقر": "لحم بقري", "اللحم البقري": "لحم بقري", "لحم الغنم": "لحم غنم", "لحم الضأن": "لحم ضأن",
    "البيض": "بيض", "بيض مسلوخ": "بيض مسلوق", "البيض المسلوق": "بيض مسلوق",
    "الخبز": "خبز", "الخبز الأبيض": "خبز أبيض", "خبز القمح الكامل": "خبز أسمر كامل",
    "الأرز": "أرز", "الأرز الأبيض": "أرز أبيض", "الأرز البني": "أرز بني",
    "الدجاج": "دجاج", "الدجاج المقلي": "دجاج مقلي", "صدر الدجاج": "صدر دجاج",
    "الطماطم": "طماطم", "صلصة الطماطم": "صلصة طماطم", "معجون الطماطم": "معجون طماطم",
    "زيت الزيتون": "زيت زيتون", "الزيتون": "زيتون", "الزبدة": "زبدة", "الزبادي": "زبادي",
    "الحليب": "حليب", "الجبن": "جبنة", "الجبنة": "جبنة", "البطاطس": "بطاطس", "البصل": "بصل",
    "الثوم": "ثوم", "الليمون": "ليمون", "التفاح": "تفاح", "الموز": "موز", "البرتقال": "برتقال",
    "الفراولة": "فراولة", "المانجو": "مانجو", "الأفوكادو": "أفوكادو", "العسل": "عسل", "السكر": "سكر",
    "الدقيق": "دقيق", "الطحين": "طحين", "العدس": "عدس", "الحمص": "حمص", "الفاصولياء": "فاصوليا",
    "الفاصوليا": "فاصوليا", "السبانخ": "سبانخ", "القرنبيط": "قرنبيط", "البروكلي": "بروكلي",
    "الكوسا": "كوسة", "الكوسة": "كوسة", "الباذنجان": "باذنجان", "الجزر": "جزر", "الخيار": "خيار",
    "الخس": "خس", "الفلفل": "فلفل", "الذرة": "ذرة", "الفطر": "فطر", "البازلاء": "بازلاء",
    "الملفوف": "ملفوف", "الشمندر": "شمندر", "البقدونس": "بقدونس", "الكزبرة": "كزبرة", "النعناع": "نعناع",
    "الريحان": "ريحان", "الشاي": "شاي", "القهوة": "قهوة", "الماء": "ماء", "المياه": "ماء",
    "الدقيق الأبيض": "دقيق أبيض", "أرز أبيض": "أرز أبيض", "الخس الآيسبرج": "خس آيسبرج",
    "فاكهة الكيوي": "كيوي", "فاكهة المانجو": "مانجو", "لحم خنزير": "لحم خنزير",
    "Liquorice": "عرق السوس", "Liquorice allsorts": "حلوى عرق السوس",
    "Coriander": "كزبرة", "Coriander leaves": "أوراق الكزبرة", "Coriander seed": "بذور الكزبرة",
    "Coconut milk": "حليب جوز الهند", "Coconut water": "ماء جوز الهند",
    "Cocoa powder": "مسحوق الكاكاو", "Drinking chocolate": "شوكولاتة ساخنة",
}


def head_of(name: str) -> str:
    h = re.split(r"[,;(\[]", name)[0]
    h = h.replace("*", " ").strip()
    h = re.sub(r"\s+", " ", h)
    return h


def clean(s: str) -> str:
    s = (s or "").strip().replace("ـ", "")
    s = re.sub(r"\s+", " ", s)
    for a, b in FIX.items():
        s = s.replace(a, b)
    s = s.replace(",", "،")
    # Drop leading ال from words (concise labels, matching curated names).
    words = []
    for w in s.split(" "):
        if len(w) >= 4 and w.startswith("ال") and not w.startswith("الا"):
            w = w[2:]
        words.append(w)
    s = " ".join(words)
    s = re.sub(r"^[\s\"'،,.:؛-]+|[\s\"'،,.:؛-]+$", "", s)
    # Remove leftover Latin scripts (keep Arabic only; UI is Arabic-only).
    if re.search(r"[A-Za-z]", s):
        parts = [p for p in s.split(" ") if not re.search(r"[A-Za-z]", p)]
        s = " ".join(parts).strip()
    return s


def main():
    names = json.loads(QUEUE.read_text(encoding="utf-8"))
    heads = sorted(set(head_of(n) for n in names))
    done = json.loads(OUT.read_text(encoding="utf-8")) if OUT.exists() else {}
    todo = [h for h in heads if h not in done]
    print("heads", len(heads), "done", len(done), "todo", len(todo), flush=True)
    if todo:
        torch.set_num_threads(min(12, torch.get_num_threads() or 12))
        tok = AutoTokenizer.from_pretrained(MODEL_NAME)
        model = MarianMTModel.from_pretrained(MODEL_NAME)
        model.eval()
        batch_size = 128
        t0 = time.time()
        for i in range(0, len(todo), batch_size):
            batch = todo[i:i + batch_size]
            src = [">>ara<< " + h for h in batch]
            enc = tok(src, padding=True, truncation=True, max_length=32, return_tensors="pt")
            with torch.no_grad():
                out = model.generate(**enc, max_new_tokens=14, num_beams=1)
            dec = [clean(tok.decode(x, skip_special_tokens=True)) for x in out]
            for h, ar in zip(batch, dec):
                done[h] = ar if ar else h
            OUT.write_text(json.dumps(done, ensure_ascii=False, indent=0), encoding="utf-8")
            print(f"translated {min(i + batch_size, len(todo))}/{len(todo)} in {int(time.time() - t0)}s", flush=True)
    # Map full names -> translated head
    full = {n: done.get(head_of(n), "") for n in names}
    OUT.write_text(json.dumps(done, ensure_ascii=False, indent=0), encoding="utf-8")
    (WORK / "heading_map.json").write_text(json.dumps(full, ensure_ascii=False), encoding="utf-8")
    print("finished", len(done), flush=True)


if __name__ == "__main__":
    main()
