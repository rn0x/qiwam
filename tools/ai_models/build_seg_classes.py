# -*- coding: utf-8 -*-
"""Builds assets/data/ai/seg_classes.json: FoodSeg103 labels -> Arabic display names,
canonical English search queries and relative density/thickness weights for
mask-based quantity fusion. Labels follow mawiie/foodseg103-deeplabv3plus-resnet50."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ID2LABEL = Path(r"C:\Users\rn0x\AppData\Local\Temp\opencode\qiwam_ai\foodseg\id2label.json")
OUT = ROOT / "app" / "src" / "main" / "assets" / "data" / "ai" / "seg_classes.json"

# id: (Arabic name, canonical English query, visual density/thickness weight)
M = {
    0: ("الخلفية", "", 0.0),
    1: ("سكريات وحلوى", "candy", 0.9), 2: ("تارت البيض", "egg tart", 0.9), 3: ("بطاطس مقلية", "french fries", 0.85),
    4: ("شوكولاتة", "chocolate", 0.9), 5: ("بسكويت", "biscuit", 0.8), 6: ("فشار", "popcorn", 0.5),
    7: ("بودينغ", "pudding", 0.9), 8: ("مثلجات", "ice cream", 0.8), 9: ("جبنة وزبدة", "cheese", 1.0),
    10: ("كعك", "cake", 0.85), 11: ("نبيذ", "wine", 1.0), 12: ("ميلك شيك", "milkshake", 1.0),
    13: ("قهوة", "coffee", 1.0), 14: ("عصير", "juice", 1.0), 15: ("حليب", "milk", 1.0), 16: ("شاي", "tea", 1.0),
    17: ("لوز", "almond", 0.9), 18: ("فاصوليا حمراء", "red beans", 1.0), 19: ("كاجو", "cashew", 0.9),
    20: ("توت بري مجفف", "dried cranberries", 0.8), 21: ("فول الصويا", "soybeans", 1.0), 22: ("جوز", "walnut", 0.9),
    23: ("فول سوداني", "peanut", 0.9), 24: ("بيض", "egg", 1.0), 25: ("تفاح", "apple", 0.8), 26: ("تمر", "dates", 0.9),
    27: ("مشمش", "apricot", 0.8), 28: ("أفوكادو", "avocado", 0.9), 29: ("موز", "banana", 0.85), 30: ("فراولة", "strawberry", 0.8),
    31: ("كرز", "cherry", 0.8), 32: ("توت أزرق", "blueberry", 0.8), 33: ("توت العليق", "raspberry", 0.8),
    34: ("مانجو", "mango", 0.85), 35: ("زيتون", "olives", 0.9), 36: ("خوخ", "peach", 0.8), 37: ("ليمون", "lemon", 0.8),
    38: ("كمثرى", "pear", 0.8), 39: ("تين", "fig", 0.85), 40: ("أناناس", "pineapple", 0.85), 41: ("عنب", "grape", 0.8),
    42: ("كيوي", "kiwi", 0.8), 43: ("شمام", "melon", 0.85), 44: ("برتقال", "orange", 0.85), 45: ("بطيخ", "watermelon", 0.85),
    46: ("ستيك لحم", "steak", 1.15), 47: ("لحم خنزير", "pork", 1.15), 48: ("دجاج وبط", "chicken", 1.15),
    49: ("سجق", "sausage", 1.1), 50: ("لحم مقلي", "fried meat", 1.05), 51: ("لحم ضأن", "lamb", 1.15),
    52: ("صلصة", "sauce", 0.55), 53: ("سلطعون", "crab", 1.0), 54: ("سمك", "fish", 1.1), 55: ("محار", "", 1.0),
    56: ("روبيان", "shrimp", 1.0), 57: ("شوربة", "soup", 0.95), 58: ("خبز", "bread", 0.75), 59: ("ذرة", "corn", 0.9),
    60: ("همبرغر", "hamburger", 1.0), 61: ("بيتزا", "pizza", 0.95), 62: ("سمن وبخارى", "baozi", 0.9),
    63: ("معجنات وونتون", "dumplings", 0.9), 64: ("معكرونة", "pasta", 1.1), 65: ("نودلز", "noodles", 1.05),
    66: ("أرز", "rice", 1.1), 67: ("فطيرة", "pie", 0.9), 68: ("توفو", "tofu", 1.0), 69: ("باذنجان", "eggplant", 0.75),
    70: ("بطاطس", "potato", 0.95), 71: ("ثوم", "garlic", 0.6), 72: ("قرنبيط", "cauliflower", 0.6), 73: ("طماطم", "tomato", 0.8),
    74: ("كيلب", "", 0.5), 75: ("أعشاب بحرية", "seaweed", 0.4), 76: ("بصل أخضر", "spring onion", 0.5), 77: ("لفت أخضر", "rape", 0.5),
    78: ("زنجبيل", "ginger", 0.6), 79: ("بامية", "okra", 0.65), 80: ("خس", "lettuce", 0.4), 81: ("يقطين", "pumpkin", 0.85),
    82: ("خيار", "cucumber", 0.75), 83: ("فجل أبيض", "white radish", 0.8), 84: ("جزر", "carrot", 0.8),
    85: ("هليون", "asparagus", 0.5), 86: ("براعم خيزران", "", 0.6), 87: ("بروكلي", "broccoli", 0.55),
    88: ("كرفس", "celery", 0.45), 89: ("كزبرة ونعناع", "cilantro", 0.4), 90: ("بازلاء ثلجية", "snow peas", 0.6),
    91: ("ملفوف", "cabbage", 0.5), 92: ("براعم فاصوليا", "bean sprouts", 0.45), 93: ("بصل", "onion", 0.8),
    94: ("فلفل حلو", "pepper", 0.7), 95: ("فاصوليا خضراء", "green beans", 0.65), 96: ("فاصوليا خضراء", "green beans", 0.65),
    97: ("فطر محار ملكي", "mushroom", 0.6), 98: ("فطر شيتاكي", "shiitake", 0.6), 99: ("فطر إينوكي", "mushroom", 0.6),
    100: ("فطر محار", "oyster mushroom", 0.6), 101: ("فطر أبيض", "mushroom", 0.6), 102: ("سلطة", "salad", 0.55),
    103: ("مكونات أخرى", "", 0.7),
}


def main():
    labels = json.loads(ID2LABEL.read_text(encoding="utf-8"))
    out = []
    for k in range(104):
        en = labels.get(str(k), "")
        ar, query, w = M.get(k, (en, en, 0.7))
        out.append({"id": k, "label": en, "ar": ar, "query": query, "w": w})
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps({"version": 1, "count": len(out), "classes": out}, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print("wrote", OUT, OUT.stat().st_size, "classes", len(out))


if __name__ == "__main__":
    main()
