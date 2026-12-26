# -*- coding: utf-8 -*-
"""QIWAM unified nutrition database builder (phase 23).

Merges the curated base (previously curated USDA/Egyptian/SFDA/OpenFoodFacts items)
with public food composition datasets:
  - UK CoFID 2021 (McCance & Widdowson's Composition of Foods, OGL v3)
  - Australia AFCD Release 3 (FSANZ, CC BY 3.0 AU)
  - FAO/INFOODS WAFCT 2019 (West African Food Composition Table)
Outputs work/db_raw.json (before Arabic translation of new English names).
All values are per 100 g edible portion; kcal is normalised to kcal/100g.
"""
from __future__ import annotations

import json
import re
from pathlib import Path

import openpyxl

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
BASE = HERE / "base"
WORK = HERE / "work"
SRC = Path(r"C:\Users\rn0x\AppData\Local\Temp\opencode\qiwam_datapack\sources")
WORK.mkdir(parents=True, exist_ok=True)


def num(v):
    if v is None:
        return None
    if isinstance(v, (int, float)):
        return float(v)
    s = str(v).strip().replace(",", "")
    if s in ("", "N", "n", "-", "..", "NA", "N/A"):
        return None
    if s.lower() in ("tr", "trace", "<0.1"):
        return 0.0
    s = s.strip("[]() ")
    s = s.replace("−", "-")
    m = re.match(r"^-?\d+(?:\.\d+)?", s)
    if not m:
        return None
    try:
        return float(m.group(0))
    except ValueError:
        return None


def norm(s: str) -> str:
    return re.sub(r"[^a-z0-9]+", " ", (s or "").lower()).strip()


def clean_name(s: str) -> str:
    s = re.sub(r"\s+", " ", (s or "").replace("\n", " ")).strip()
    return s[:120]


def mk_item(id_, name_en, name_ar, kcal, protein, carb, fat, fiber=0.0, sodium=0.0,
            source="", ref="", category="", state="", serving=100.0, aliases=None):
    if not name_en:
        return None
    if kcal is None:
        return None
    # Guard against obviously broken rows (energy in kJ or data errors).
    if kcal < 0 or kcal > 950:
        return None
    protein = 0.0 if protein is None or protein < 0 or protein > 100 else protein
    carb = 0.0 if carb is None or carb < 0 or carb > 100 else carb
    fat = 0.0 if fat is None or fat < 0 or fat > 100 else fat
    fiber = 0.0 if fiber is None or fiber < 0 or fiber > 100 else fiber
    sodium = 0.0 if sodium is None or sodium < 0 or sodium > 50000 else sodium
    return {
        "id": id_, "en": clean_name(name_en), "ar": (name_ar or "").strip(),
        "cat": category or "", "state": state or "", "serv": float(serving or 100.0),
        "k": round(kcal, 1), "p": round(protein, 2), "c": round(carb, 2), "f": round(fat, 2),
        "fb": round(fiber, 2), "na": round(sodium, 1),
        "src": source, "ref": ref, "al": list(dict.fromkeys(aliases or [])),
    }


def short_en_from_usda(name: str) -> list[str]:
    """Useful lookup aliases derived from a USDA-style long name (head before comma + modifiers)."""
    out = []
    n = clean_name(name)
    if not n:
        return out
    out.append(n.lower())
    head = n.split(",")[0].strip().lower()
    if head and head != n.lower() and len(head) >= 3:
        out.append(head)
    return out


def load_base():
    onto = json.loads((BASE / "food_ontology.json").read_text(encoding="utf-8"))["items"]
    nutr = json.loads((BASE / "nutrients.json").read_text(encoding="utf-8"))["nutrients"]
    aliases = json.loads((BASE / "aliases_ar.json").read_text(encoding="utf-8"))["aliases"]
    by_id = {}
    for a in aliases:
        fid = a.get("ontology_id")
        al = (a.get("alias") or "").strip()
        if fid and al:
            by_id.setdefault(fid, []).append(al)
    items = []
    for f in onto:
        n = nutr.get(f["id"])
        if not n:
            continue
        name_en = f.get("canonical_en") or ""
        aliases_f = by_id.get(f["id"], [])
        it = mk_item(
            f["id"], name_en, f.get("name_ar", ""), num(n.get("kcal_100g")), num(n.get("protein_100g")),
            num(n.get("carb_100g")), num(n.get("fat_100g")), num(n.get("fiber_100g")) or 0.0,
            num(n.get("sodium_mg_100g")) or 0.0, f.get("source", ""), f.get("source_ref", ""),
            f.get("category", ""), f.get("state", ""), f.get("typical_serving_g", 100.0), aliases_f,
        )
        if it:
            it["al"] = list(dict.fromkeys([x.strip() for x in it["al"] if x.strip()] + short_en_from_usda(name_en)))
            items.append(it)
    print("base items", len(items))
    return items


def parse_cofid():
    p = SRC / "cofid.xlsx"
    if not p.exists():
        print("cofid missing, skipped")
        return []
    wb = openpyxl.load_workbook(p, read_only=True, data_only=True)
    ws = wb["1.3 Proximates"]
    rows = ws.iter_rows(values_only=True)
    headers = None
    # The first three rows are headers / codes / labels.
    for _ in range(3):
        r = next(rows, None)
    first = next(rows, None)
    h0 = None
    wb.close()
    # Re-open to read header row reliably.
    wb = openpyxl.load_workbook(p, read_only=True, data_only=True)
    ws = wb["1.3 Proximates"]
    it = ws.iter_rows(values_only=True)
    h0 = list(next(it))
    h1 = list(next(it, []))
    next(it, None)
    def col(*keys):
        for idx, h in enumerate(h0):
            hs = str(h or "").lower()
            if all(k.lower() in hs for k in keys):
                return idx
        return None
    c_code, c_name, c_group = 0, 1, 3
    c_prot = col("protein")
    c_fat = col("fat (g)")
    c_carb = col("carbohydrate")
    c_kcal = col("energy (kcal)")
    c_fib = col("fibre") or col("fiber")
    if c_fib is None:
        for idx, h in enumerate(h0):
            hs = str(h or "").lower()
            if "englyst" in hs or ("non-starch" in hs) or "aoac" in hs:
                c_fib = idx
                break
    c_na = col("sodium")
    out = []
    for row in it:
        if not row or len(row) < 12:
            continue
        code = str(row[c_code] or "").strip()
        name = str(row[c_name] or "").strip()
        if not code or not name:
            continue
        kcal = num(row[c_kcal]) if c_kcal is not None else None
        prot = num(row[c_prot]) if c_prot is not None else None
        fat = num(row[c_fat]) if c_fat is not None else None
        carb = num(row[c_carb]) if c_carb is not None else None
        fib = num(row[c_fib]) if c_fib is not None else 0.0
        na = num(row[c_na]) if c_na is not None else 0.0
        if kcal is None:
            # Derive energy from macros if missing but macros exist.
            if prot is not None and fat is not None and carb is not None:
                kcal = 4 * prot + 4 * carb + 9 * fat
            else:
                continue
        group = str(row[c_group] or "").strip()
        low = name.lower()
        if "weighed with" in low or low.startswith("weighted with"):
            continue
        aliases = short_en_from_usda(name)
        itm = mk_item("cofid_" + re.sub(r"[^a-zA-Z0-9]+", "_", code), name, "", kcal, prot, carb, fat,
                      fib, na, "uk_cofid_2021", "food_code=" + code, "cofid_" + group, "", 100.0, aliases)
        if itm:
            out.append(itm)
    wb.close()
    print("cofid items", len(out))
    return out


def parse_afcd():
    pd = SRC / "afcd.xlsx"
    pn = SRC / "afcd_nutrients.xlsx"
    if not pd.exists() or not pn.exists():
        print("afcd missing, skipped")
        return []
    # Food details: key -> (name, classification)
    wb = openpyxl.load_workbook(pd, read_only=True, data_only=True)
    ws = wb["Food details"]
    details = {}
    for i, row in enumerate(ws.iter_rows(values_only=True)):
        if i < 2:
            continue
        if i == 2:
            continue
        if i == 3:
            # header row is at i == 2 actually (0-based row 2); handle both by checking key
            pass
        key = str(row[0] or "").strip()
        if key.startswith("F") and len(key) >= 5 and row[3]:
            details[key] = (str(row[3]).strip(), str(row[1] or "").strip())
    wb.close()
    if not details:
        # fallback: header at row 3
        wb = openpyxl.load_workbook(pd, read_only=True, data_only=True)
        ws = wb["Food details"]
        for i, row in enumerate(ws.iter_rows(values_only=True)):
            if i < 3:
                continue
            key = str(row[0] or "").strip()
            if key.startswith("F") and row[3]:
                details[key] = (str(row[3]).strip(), str(row[1] or "").strip())
        wb.close()
    wb = openpyxl.load_workbook(pn, read_only=True, data_only=True)
    ws = wb["All solids & liquids per 100 g"]
    rows = ws.iter_rows(values_only=True)
    next(rows); next(rows)
    hdr = [str(x or "").lower() for x in next(rows)]
    def col(*keys):
        for idx, h in enumerate(hdr):
            if all(k in h for k in keys):
                return idx
        return None
    c_energy = col("energy with dietary fibre")
    if c_energy is None:
        c_energy = col("energy, without dietary fibre")
    c_prot = col("protein")
    c_fat = col("fat, total")
    c_fib = col("total dietary fibre")
    c_carb = col("available carbohydrate, without sugar alcohols")
    c_na = col("sodium")
    out = []
    for row in rows:
        if not row:
            continue
        key = str(row[0] or "").strip()
        meta = details.get(key)
        if not meta or not key:
            continue
        en, cls = meta
        e = num(row[c_energy]) if c_energy is not None else None
        kcal = (e / 4.184) if e is not None else None
        prot = num(row[c_prot]) if c_prot is not None else None
        fat = num(row[c_fat]) if c_fat is not None else None
        fib = num(row[c_fib]) if c_fib is not None else 0.0
        carb = num(row[c_carb]) if c_carb is not None else None
        na = num(row[c_na]) if c_na is not None else 0.0
        if kcal is None:
            if prot is not None and fat is not None and carb is not None:
                kcal = 4 * prot + 4 * carb + 9 * fat
            else:
                continue
        itm = mk_item("afcd_" + key, en, "", kcal, prot, carb, fat, fib, na,
                      "au_afcd_r3", "food_key=" + key, "afcd_" + cls, "", 100.0, short_en_from_usda(en))
        if itm:
            out.append(itm)
    wb.close()
    print("afcd items", len(out))
    return out


def parse_wafct():
    p = SRC / "wafct.xlsx"
    if not p.exists():
        print("wafct missing, skipped")
        return []
    wb = openpyxl.load_workbook(p, read_only=True, data_only=True)
    ws = wb["05 NV_sum_57 (per 100g EP)"]
    it = ws.iter_rows(values_only=True)
    next(it); next(it); next(it)
    hdr = [str(x or "").lower() for x in next(it)]
    def col(*keys):
        for idx, h in enumerate(hdr):
            if all(k.lower() in h for k in keys):
                return idx
        return None
    # Header rows: 0 English names, row1 French, row2 INFOODS codes. Determine indices by known INFOODS tags.
    hdr2 = None
    wb.close()
    wb = openpyxl.load_workbook(p, read_only=True, data_only=True)
    ws = wb["05 NV_sum_57 (per 100g EP)"]
    it = ws.iter_rows(values_only=True)
    r0 = list(next(it)); r1 = list(next(it)); r2 = list(next(it))
    def coltag(*tags):
        for idx, x in enumerate(r2):
            xs = str(x or "").strip().lower()
            if any(xs.startswith(t.lower()) or t.lower() == xs for t in tags):
                return idx
        return None
    c_kcal = coltag("ENERC")
    c_prot = coltag("PROTCNT", "PROT")
    c_fat = coltag("FAT")
    c_carb = coltag("CHOAVLDF", "CHOAVL")
    c_fib = coltag("FIBTG", "FIB")
    c_na = coltag("NA")
    # ENERGY columns: first ENERC (kJ) then ENERC (kcal) typically; pick the one with ", kcal" header or smaller values.
    kcal_cols = [i for i, h in enumerate(r0) if "energy" in str(h or "").lower() and "kcal" in str(h or "").lower()]
    if kcal_cols:
        c_kcal = kcal_cols[0]
    else:
        # check values in a data row; in WAFCT col 8 is kJ, col 9 kcal
        c_kcal = 9
    out = []
    for row in it:
        if not row or not row[0]:
            continue
        code = str(row[0]).strip()
        if "_" not in code:
            continue
        en = str(row[1] or "").strip()
        if not en:
            continue
        kcal = num(row[c_kcal]) if c_kcal is not None else None
        prot = num(row[c_prot]) if c_prot is not None else None
        fat = num(row[c_fat]) if c_fat is not None else None
        carb = num(row[c_carb]) if c_carb is not None else None
        fib = num(row[c_fib]) if c_fib is not None else 0.0
        na = num(row[c_na]) if c_na is not None else 0.0
        if kcal is None:
            continue
        itm = mk_item("wafct_" + re.sub(r"[^a-zA-Z0-9]+", "_", code), en, "", kcal, prot, carb, fat,
                      fib, na, "fao_wafct_2019", "food_code=" + code, "", "", 100.0, short_en_from_usda(en))
        if itm:
            out.append(itm)
    wb.close()
    print("wafct items", len(out))
    return out


def main():
    items = []
    items += load_base()
    items += parse_cofid()
    items += parse_afcd()
    items += parse_wafct()
    # Ensure unique ids.
    seen = set()
    out = []
    for it in items:
        oid = it["id"]
        if oid in seen:
            n = 2
            while f"{oid}_{n}" in seen:
                n += 1
            oid = f"{oid}_{n}"
            it["id"] = oid
        seen.add(oid)
        out.append(it)
    Path(WORK / "db_raw.json").write_text(json.dumps({"version": 2, "foods": out}, ensure_ascii=False), encoding="utf-8")
    missing_ar = [it["en"] for it in out if not it["ar"]]
    Path(WORK / "translate_queue.json").write_text(json.dumps(sorted(set(missing_ar)), ensure_ascii=False), encoding="utf-8")
    from collections import Counter
    print("TOTAL", len(out), "missing_ar_items", len(missing_ar), "unique_names_to_translate", len(set(missing_ar)))
    print(Counter(it["src"] for it in out))


if __name__ == "__main__":
    main()
