# -*- coding: utf-8 -*-
"""Build tools/meal_tables/ingredients.json from a local USDA SR Legacy JSON export.
The generated ingredients.json is committed so the meal-table generator runs offline.
"""
import json, io, os, sys

SRC = os.environ.get("QIWAM_SR_LEGACY", r"C:\Users\rn0x\AppData\Local\Temp\opencode\qiwam_usda\FoodData_Central_sr_legacy_food_json_2018-04.json")
OUT = os.path.join(os.path.dirname(__file__), "ingredients.json")

# nutrient id -> output key (per 100 g)
NUTRIENTS = {
    1008: "kcal", 1003: "protein", 1005: "carbs", 1004: "fat", 1079: "fiber",
    2000: "sugar", 1093: "sodium", 1258: "satFat", 1087: "calcium", 1089: "iron",
    1092: "potassium", 1090: "magnesium", 1095: "zinc", 1162: "vitC",
    1114: "vitD", 1178: "vitB12", 1106: "vitA",
}

# key -> (arabic name, fdcId)
INGREDIENTS = {
    "egg_whole": ("بيض كامل", 171287),
    "egg_white": ("بياض بيض", 172183),
    "egg_boiled": ("بيض مسلوق", 173424),
    "oats": ("شوفان جاف", 173904),
    "milk_lowfat": ("حليب قليل الدسم", 170872),
    "milk_whole": ("حليب كامل الدسم", 171265),
    "greek_yogurt": ("زبادي يوناني", 170903),
    "banana": ("موز", 173944),
    "dates": ("تمر", 171726),
    "strawberry": ("فراولة", 167762),
    "blueberry": ("توت أزرق", 171711),
    "apple": ("تفاح", 168201),
    "orange": ("برتقال", 169097),
    "watermelon": ("بطيخ", 167765),
    "mango": ("مانجو", 169910),
    "almonds": ("لوز", 170567),
    "walnuts": ("جوز", 170187),
    "peanut_butter": ("زبدة فول سوداني", 172470),
    "olive_oil": ("زيت زيتون", 171413),
    "butter": ("زبدة", 173410),
    "ww_bread": ("خبز أسمر (توست)", 172688),
    "white_bread": ("خبز أبيض", 174924),
    "pita_ww": ("خبز عربي أسمر", 174916),
    "pita_white": ("خبز عربي أبيض", 172816),
    "rice_white": ("أرز أبيض مطبوخ", 168878),
    "rice_brown": ("أرز بني مطبوخ", 169704),
    "bulgur": ("برغل مطبوخ", 170287),
    "quinoa": ("كينوا مطبوخة", 168917),
    "pasta": ("مكرونة مطبوخة", 169737),
    "potato": ("بطاطا مشوية", 170093),
    "potato_boiled": ("بطاطا مسلوقة", 170440),
    "sweet_potato": ("بطاطا حلوة مشوية", 168483),
    "chicken_breast": ("صدر دجاج مشوي", 171477),
    "chicken_thigh": ("فخذ دجاج مشوي", 172388),
    "beef_steak": ("ستيك لحم بقري", 172171),
    "beef_ground": ("لحم بقري مفروم 90%", 171793),
    "salmon": ("سلمون مشوي", 175168),
    "tuna": ("تونة معلبة بالماء", 171986),
    "lentils": ("عدس مطبوخ", 172421),
    "chickpeas": ("حمص مطبوخ", 173757),
    "fava_beans": ("فول مدمس", 173753),
    "falafel": ("فلافل", 172455),
    "hummus": ("حمص بالطحينة", 172454),
    "feta": ("جبنة فيتا", 173420),
    "mozzarella": ("جبنة موزاريلا", 170847),
    "avocado": ("أفوكادو", 171705),
    "tomato": ("طماطم", 170457),
    "cucumber": ("خيار", 168409),
    "lettuce": ("خس", 169247),
    "spinach": ("سبانخ", 168462),
    "broccoli": ("بروكلي", 170379),
    "carrot": ("جزر", 170393),
    "zucchini": ("كوسا", 169291),
    "green_beans": ("فاصوليا خضراء", 169961),
    "onion": ("بصل", 170000),
    "mushroom": ("مشروم", 169251),
    "tomato_sauce": ("صلصة طماطم", 170054),
    "honey": ("عسل", 169640),
    "lemon_juice": ("عصير ليمون", 167747),
    "parsley": ("بقدونس", 170416),
    "raisins": ("زبيب", 168165),
    "corn": ("ذرة حلوة", 169999),
    "salt": ("ملح", 173468),
    "whey": ("بروتين واي", 173167),
}

def main():
    data = json.load(io.open(SRC, encoding="utf-8"))["SRLegacyFoods"]
    by_id = {f["fdcId"]: f for f in data}
    out = {"source": "USDA FoodData Central SR Legacy (April 2018)", "basis": "per 100 g edible portion", "ingredients": {}}
    missing = []
    for key, (ar, fid) in INGREDIENTS.items():
        f = by_id.get(fid)
        if not f:
            missing.append((key, fid)); continue
        vals = {k: 0.0 for k in NUTRIENTS.values()}
        for fn in f.get("foodNutrients", []):
            nid = fn["nutrient"]["id"]
            if nid in NUTRIENTS and "amount" in fn:
                vals[NUTRIENTS[nid]] = round(float(fn["amount"]), 3)
        out["ingredients"][key] = {
            "ar": ar, "fdcId": fid, "desc": f["description"], **vals
        }
    if missing:
        print("MISSING", missing)
    with io.open(OUT, "w", encoding="utf-8", newline="\n") as fp:
        json.dump(out, fp, ensure_ascii=False, indent=2)
    print("wrote", OUT, len(out["ingredients"]), "ingredients")

if __name__ == "__main__":
    main()
