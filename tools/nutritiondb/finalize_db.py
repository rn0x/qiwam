# -*- coding: utf-8 -*-
"""Finalizes the unified nutrition DB asset + model manifest + reports.

Run after translate_ar.py finishes:
  python tools/nutritiondb/translate_ar.py
  python tools/nutritiondb/finalize_db.py
"""
from __future__ import annotations

import hashlib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
WORK = HERE / "work"
OUT = ROOT / "app" / "src" / "main" / "assets" / "data" / "nutrition" / "nutrition_db.json"
SEG_ASSET = ROOT / "app" / "src" / "main" / "assets" / "models" / "foodseg_deeplab_r50_int8.onnx"
MANIFEST = ROOT / "app" / "src" / "main" / "assets" / "data" / "model_manifest.json"
REPORT = ROOT / "docs" / "reports" / "nutrition_db_report.json"


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


# العناصر الأساسية المنسّقة (أعلى أولوية مطابقة): خاصةً المكوّنات المحتملة غير المرئية والأساسيات الشائعة.
CURATED = [
    # id, en, ar, k, p, c, f, fb, na, serv, state, aliases
    ("curated_core_cheese", "Cheese, cheddar", "جبنة شيدر", 408.0, 23.3, 2.6, 33.8, 0.0, 653.0, 30.0, "cured",
     ["cheese", "cheddar", "cheddar cheese", "cheese slice", "جبنة", "جبن", "جبنه", "شيدر"]),
    ("curated_core_tomato_sauce", "Tomato sauce", "صلصة طماطم", 24.0, 1.2, 4.3, 0.3, 1.5, 11.0, 30.0, "cooked",
     ["tomato sauce", "sauce", "pasta sauce", "marinara sauce", "صلصة طماطم", "صلصة", "صوص", "صوص طماطم"]),
    ("curated_core_french_fries", "French fries", "بطاطس مقلية", 312.0, 3.4, 41.4, 14.7, 3.8, 210.0, 120.0, "fried",
     ["french fries", "fries", "potato fries", "بطاطس مقلية", "بطاطس محمرة", "فرايز"]),
    ("curated_core_bread", "Bread, white, sliced", "خبز أبيض", 265.0, 9.0, 49.0, 3.2, 2.7, 490.0, 35.0, "baked",
     ["bread", "white bread", "bread slice", "toast", "خبز", "خبز أبيض", "توست"]),
    ("curated_core_oil", "Vegetable oil", "زيت نباتي", 884.0, 0.0, 0.0, 100.0, 0.0, 0.0, 5.0, "raw",
     ["oil", "vegetable oil", "cooking oil", "sunflower oil", "corn oil", "canola oil", "زيت", "زيت نباتي", "زيت دوار الشمس"]),
    ("curated_core_olive_oil", "Olive oil", "زيت زيتون", 884.0, 0.0, 0.0, 100.0, 0.0, 2.0, 5.0, "raw",
     ["olive oil", "extra virgin olive oil", "زيت زيتون", "زيت الزيتون"]),
    ("curated_core_butter", "Butter, salted", "زبدة", 717.0, 0.9, 0.1, 81.1, 0.0, 643.0, 5.0, "raw",
     ["butter", "salted butter", "زبدة", "زبده"]),
    ("curated_core_ghee", "Ghee, clarified butter", "سمنة", 900.0, 0.0, 0.0, 99.8, 0.0, 2.0, 5.0, "raw",
     ["ghee", "clarified butter", "samneh", "سمنة", "سمن", "سمنه", "سمن بلدي"]),
    ("curated_core_sugar", "Sugar, granulated", "سكر", 387.0, 0.0, 100.0, 0.0, 0.0, 1.0, 7.0, "raw",
     ["sugar", "white sugar", "granulated sugar", "sucrose", "سكر", "سكر أبيض"]),
    ("curated_core_salt", "Salt, table", "ملح", 0.0, 0.0, 0.0, 0.0, 0.0, 38758.0, 1.0, "raw",
     ["salt", "table salt", "sea salt", "ملح", "ملح الطعام"]),
    ("curated_core_spices", "Spices, mixed", "بهارات", 250.0, 10.0, 50.0, 4.0, 25.0, 100.0, 1.5, "raw",
     ["spices", "spice", "mixed spices", "seasoning", "seasonings", "بهارات", "توابل", "بهار"]),
    ("curated_core_honey", "Honey", "عسل", 304.0, 0.3, 82.4, 0.0, 0.2, 4.0, 10.0, "raw",
     ["honey", "عسل", "عسل طبيعي"]),
    ("curated_core_flour", "Flour, wheat, white", "دقيق أبيض", 364.0, 10.3, 76.3, 1.0, 2.7, 2.0, 15.0, "raw",
     ["flour", "wheat flour", "all purpose flour", "دقيق", "طحين", "دقيق أبيض"]),
    ("curated_core_milk", "Milk, whole", "حليب كامل الدسم", 61.0, 3.2, 4.8, 3.3, 0.0, 43.0, 200.0, "raw",
     ["milk", "whole milk", "fresh milk", "حليب", "حليب كامل الدسم", "لبن"]),
    ("curated_core_cream", "Cream, heavy", "قشطة طبخ", 340.0, 2.1, 2.8, 36.0, 0.0, 38.0, 15.0, "raw",
     ["cream", "heavy cream", "whipping cream", "قشطة", "قشطة طبخ", "كريمة"]),
    ("curated_core_sesame_oil", "Sesame oil", "زيت سمسم", 884.0, 0.0, 0.0, 100.0, 0.0, 0.0, 5.0, "raw",
     ["sesame oil", "toasted sesame oil", "زيت سمسم", "زيت السمسم"]),
    ("curated_core_tomato_paste", "Tomato paste", "معجون طماطم", 82.0, 4.3, 18.9, 0.5, 4.1, 59.0, 15.0, "cooked",
     ["tomato paste", "tomato puree", "معجون طماطم", "صلصة طماطم مركزة", "دبس طماطم"]),
    ("curated_core_mayonnaise", "Mayonnaise", "مايونيز", 680.0, 1.0, 0.6, 75.0, 0.0, 635.0, 8.0, "raw",
     ["mayonnaise", "mayo", "مايونيز"]),
    ("curated_core_vinegar", "Vinegar", "خل", 21.0, 0.0, 0.9, 0.0, 0.0, 5.0, 8.0, "raw",
     ["vinegar", "white vinegar", "خل", "خل أبيض"]),
    ("curated_core_oil_spices", "Oil and spices", "زيت وبهارات", 600.0, 3.0, 12.0, 60.0, 6.0, 200.0, 4.0, "cooked",
     ["oil and spices", "seasoned oil", "oil spices", "زيت وبهارات"]),
    ("curated_core_rice", "White rice, cooked", "أرز أبيض مطبوخ", 130.0, 2.7, 28.2, 0.3, 0.4, 1.0, 180.0, "cooked",
     ["rice", "white rice", "steamed rice", "boiled rice", "أرز", "أرز أبيض", "أرز أبيض مطبوخ", "رز"]),
    ("curated_core_chicken", "Chicken breast, grilled", "صدر دجاج مشوي", 165.0, 31.0, 0.0, 3.6, 0.0, 74.0, 120.0, "grilled",
     ["chicken", "chicken breast", "grilled chicken", "chicken piece", "دجاج", "صدر دجاج", "صدر دجاج مشوي", "دجاج مشوي"]),
]


UNIFIED_CATEGORIES = (
    "protein", "vegetable", "fruit", "dairy", "carb", "fat",
    "drink", "spice", "snack", "dessert", "dish", "other",
)


def _kw(e: str, toks: set[str], words) -> bool:
    for w in words:
        if " " in w or "-" in w:
            if w in e:
                return True
        elif w in toks:
            return True
    return False


def _classify_by_name(e: str) -> str:
    """تصنيف احتياطي من الاسم الإنجليزي (للأكواد والتصنيفات الفارغة أو غير الموحّدة)."""
    toks = set(re.findall(r"[a-z]+", e))
    if "smoothie" in e or "milkshake" in e:
        return "drink"
    if "souffl" in e:
        return "dessert"
    if _kw(e, toks, ("ice cream", "sorbet", "gelato", "cake", "cookie", "biscuit", "candy",
                     "chocolate", "dessert", "pudding", "pastry", "pie", "tart", "doughnut",
                     "donut", "muffin", "brownie", "halva", "baklava", "kunafa", "kunafah",
                     "luqaimat", "cheesecake", "wafer", "basbousa", "tiramisu", "cheesecake")) and "custard apple" not in e:
        return "dessert"
    if _kw(e, toks, ("coffee", "tea", "juice", "water", "drink", "beverage", "soda", "cola",
                     "lemonade", "smoothie", "milkshake", "shake", "wine", "beer", "alcohol",
                     "cocktail", "nectar")) and not _kw(e, toks, ("coffee", "tea")) or (
            _kw(e, toks, ("coffee", "tea")) and not _kw(e, toks, ("cake", "biscuit", "cookie"))):
        if not _kw(e, toks, ("water chestnut", "water spinach", "watercress", "rose water",
                             "orange blossom water")):
            return "drink"
    if _kw(e, toks, ("milk",)) and _kw(e, toks, ("with", "hot", "honey", "sahlab", "ginger", "chocolate",
                                                 "banana", "strawberry", "mango", "dates", "date")):
        return "drink"
    if _kw(e, toks, ("protein bar", "granola bar", "snack bar", "chocolate bar", "cereal bar")):
        return "snack"
    # أطباق ووصفات مركّبة (قبل تصنيف المكوّنات المفردة)
    dish_tokens = ("soup", "stew", "salad", "tagine", "bake", "baked", "grilled", "fried",
                   "stuffed", "moussaka", "koshari", "molokhia", "shakshuka", "fattah", "fattet",
                   "fattoush", "tabbouleh", "mahshi", "sambosa", "samboosa", "pizza", "lasagna",
                   "quiche", "omelet", "omelette", "pancake", "waffle", "kabsa", "biryani",
                   "mandi", "maqluba", "hummus", "falafel", "shawarma", "kebab", "kofta",
                   "tikka", "curry", "casserole", "sandwich", "burger", "sushi", "crepe",
                   "macarona", "bowl", "plate", "wrap", "freekeh", "mujaddara", "mujaddarah",
                   "fatteh", "fatayer", "manakish", "mutabbaq", "mutabbak", "dolma", "yalanji",
                   "makdous", "qarymutah", "kishk", "shish", "tawook", "taouk", "tikka", "samosa",
                   "tamales", "tamale", "oven", "tray", "shakshouka")
    if _kw(e, toks, dish_tokens) or ("with" in toks and not _kw(e, toks, ("tea", "coffee", "milk"))):
        return "dish"
    if _kw(e, toks, ("macaroni", "spaghetti", "pasta")) and _kw(e, toks, ("cheese", "sauce",
                                                                          "baked", "bake", "tuna",
                                                                          "meat", "chicken")):
        return "dish"
    if _kw(e, toks, ("cheese", "milk", "yogurt", "yoghurt", "labneh", "labne", "kefir",
                     "buttermilk", "curd", "cottage", "cream")):
        if _kw(e, toks, ("cream soda", "cream cracker")):
            return "other"
        if _kw(e, toks, ("ice cream",)):
            return "dessert"
        return "dairy"
    if _kw(e, toks, ("oil", "butter", "ghee", "margarine", "lard", "shortening", "tahini",
                     "almond", "walnut", "cashew", "pistachio", "hazelnut", "peanut", "pecan",
                     "macadamia", "nut", "nuts", "seed", "seeds", "sesame")) and not _kw(
            e, toks, ("butter bean", "butterhead", "butternut", "nutmeg", "seedless")):
        return "fat"
    if "pepper" in toks and _kw(e, toks, ("bell", "sweet", "green", "red", "chili", "jalapeno",
                                           "poblano")):
        return "vegetable"
    if _kw(e, toks, ("salt", "spice", "spices", "pepper", "cumin", "cinnamon", "turmeric",
                     "paprika", "ginger", "clove", "cloves", "cardamom", "coriander", "herb",
                     "herbs", "basil", "parsley", "mint", "thyme", "rosemary", "oregano", "sauce",
                     "ketchup", "mustard", "mayonnaise", "mayo", "vinegar", "dressing", "marinade",
                     "seasoning", "bouillon")):
        return "spice"
    # بروتينات أولاً حتى لا تُصنّف إضافات مثل «Lemon Chicken» كفواكه
    if _kw(e, toks, ("chicken", "beef", "lamb", "mutton", "meat", "meats", "fish", "tuna",
                     "salmon", "sardine", "shrimp", "prawn", "prawns", "crab", "lobster", "egg",
                     "eggs", "lentil", "lentils", "chickpea", "chickpeas", "bean", "beans", "peas",
                     "pea", "pork", "turkey", "duck", "veal", "sausage", "bacon", "ham", "steak",
                     "patty", "liver", "kidney", "mince", "seafood", "oyster", "mussel", "clams",
                     "clam", "octopus", "squid", "venison", "deer", "caribou", "whale", "seal",
                     "smelt", "cockles", "flesh", "game", "lupin", "tempeh", "tofu", "seitan")) and not _kw(
            e, toks, ("green bean", "green beans", "bean sprout", "bean sprouts", "jelly bean",
                      "butter bean", "chickpea flour", "peanut", "pineapple", "eggplant")) or (
            "peas" in toks and not _kw(e, toks, ("black-eyed",))) or (
            "beans" in toks and not _kw(e, toks, ("green", "jelly", "butter", "vanilla", "coffee"))):
        return "protein"
    if _kw(e, toks, ("tomato", "tomatoes", "cucumber", "onion", "onions", "garlic", "carrot",
                     "carrots", "lettuce", "cabbage", "spinach", "zucchini", "courgette",
                     "eggplant", "aubergine", "broccoli", "cauliflower", "mushroom", "mushrooms",
                     "okra", "radish", "turnip", "beet", "celery", "leek", "artichoke", "asparagus",
                     "squash", "pumpkin", "watercress", "vegetable", "vegetables", "cilantro",
                     "rocket", "arugula", "chard", "kale", "fennel", "ginger")):
        if not _kw(e, toks, ("juice", "starch", "flour", "chips", "fried", "pickle")):
            return "vegetable"
    if _kw(e, toks, ("apple", "apples", "banana", "bananas", "orange", "oranges", "date", "dates",
                     "grape", "grapes", "mango", "mangoes", "berry", "berries", "strawberry",
                     "strawberries", "blueberry", "blueberries", "raspberry", "raspberries",
                     "lemon", "lemons", "lime", "limes", "peach", "peaches", "pear", "pears",
                     "plum", "plums", "apricot", "apricots", "pomegranate", "melon", "watermelon",
                     "cantaloupe", "pineapple", "kiwi", "avocado", "fig", "figs", "cherry",
                     "cherries", "papaya", "guava", "fruit", "fruits", "raisins", "raisin",
                     "prunes", "prune", "coconut", "rhubarb", "cloudberries", "huckleberries",
                     "ackee")) and not _kw(e, toks, ("juice", "drink", "cake", "pie", "yogurt",
                                                      "jam", "jelly", "sauce", "seed", "oil", "nectar")):
        return "fruit"
    if _kw(e, toks, ("rice", "bread", "pasta", "noodle", "noodles", "macaroni", "spaghetti",
                     "flour", "wheat", "barley", "oats", "oat", "oatmeal", "cornmeal", "cereal",
                     "quinoa", "bulgur", "couscous", "potato", "potatoes", "fries", "bun", "buns",
                     "tortilla", "tortillas", "croissant", "bagel", "dough", "grain", "grains",
                     "semolina", "starch", "corn", "sugar", "honey", "syrup", "molasses", "jam",
                     "jelly", "vermicelli", "rice", "rusk", "rusks", "croutons", "couscous")) and not _kw(
            e, toks, ("cornish",)):
        return "carb"
    if _kw(e, toks, ("chips", "popcorn", "cracker", "crackers", "pretzel", "pretzels", "snack",
                     "nachos", "granola", "crisps", "crisp")):
        return "snack"
    if _kw(e, toks, ("custard", "panna", "cotta", "strudel", "cobbler")):
        return "dessert"
    return "other"

def classify_category(en: str, raw_cat: str, src: str) -> str:
    e = (en or "").lower()
    c = (raw_cat or "").strip().lower()
    if src == "saudi_fct_2026":
        return "dish"
    # بيانات الوصفات المصرية أغلبها أطباق مركّبة؛ لا نثق بتصنيفها القديم.
    if src == "kaggle_egyptian":
        by_name = _classify_by_name(e)
        return "dish" if by_name == "other" else by_name
    if c in ("protein", "vegetable", "fruit", "dairy", "carb", "fat",
             "drink", "spice", "snack", "dessert", "dish"):
        return c
    if c in ("grain", "cereal", "bread", "pasta", "rice", "baking"):
        return "carb"
    if c in ("condiment", "sauce", "herb", "spices", "seasoning"):
        return "spice"
    if c in ("main", "breakfast", "meal", "meals"):
        return "dish"
    if c == "legume":
        return "protein"
    if c == "nuts":
        return "fat"
    # إشارات من تصنيف المصدر الأصلي
    if any(k in c for k in ("dessert", "sweet", "candy", "confection", "chocolate", "ice cream",
                            "pudding", "gelatin", "frosting", "syrup")):
        return "dessert"
    if "baked product" in c:
        if any(k in e for k in ("cake", "cookie", "pie", "pastry", "doughnut", "muffin", "brownie",
                                "sweet", "candy", "dessert", "chocolate", "tart", "cobbler", "crisp")):
            return "dessert"
        return "carb"
    if any(k in c for k in ("drink", "beverage", "alcohol", "cocktail", "coffee", "tea", "water")) and not any(
            k in e for k in ("cake", "cookie", "pie", "biscuit")):
        return "drink"
    if "dairy" in c or "milk" in c or "cheese" in c or "yogurt" in c:
        if "ice cream" in e or "frozen yogurt" in e:
            return "dessert"
        if "egg" in c and not any(k in e for k in ("cheese", "milk", "yogurt", "cream")):
            return "protein"
        return "dairy"
    if any(k in c for k in ("spice", "herb", "condiment", "sauce", "dressing", "seasoning")):
        return "spice"
    if any(k in c for k in ("fat", "oil")) or ("nut" in c or "seed" in c):
        return "fat"
    if "fruit" in c:
        return "fruit"
    if "vegetable" in c or c == "veg":
        return "vegetable"
    if any(k in c for k in ("snack", "chip", "cracker", "popcorn")):
        return "snack"
    if any(k in c for k in ("cereal", "grain", "pasta", "bread", "baked", "baking", "rice",
                            "flour", "macaroni", "spaghetti")):
        return "carb"
    if any(k in c for k in ("protein", "meat", "poultry", "fish", "seafood", "egg", "legume",
                            "bean", "lentil", "pork", "beef", "chicken", "lamb", "sausage",
                            "shellfish", "finfish", "game")):
        return "protein"
    return _classify_by_name(e)


# مرادفات عربية شائعة تُضاف لكل عنصر يطابق اسمه الإنجليزي (لتحسين البحث العربي).
AR_SYNONYM_RULES = [
    (r"\brice\b", ["أرز", "رز"]),
    (r"\bchicken\b", ["دجاج", "فراخ"]),
    (r"\bbeef\b", ["لحم بقري", "لحم"]),
    (r"\b(lamb|mutton)\b", ["لحم غنم", "لحم"]),
    (r"\b(fish)\b", ["سمك"]),
    (r"\b(tuna)\b", ["تونة"]),
    (r"\b(shrimp|prawn)\b", ["روبيان", "جمبري"]),
    (r"\beggs?\b", ["بيض", "بيضة"]),
    (r"\b(lentils?)\b", ["عدس"]),
    (r"\b(chickpeas?|garbanzo)\b", ["حمص"]),
    (r"\b(beans?)\b", ["فاصوليا", "فاصولياء"]),
    (r"\b(fava|broad bean)\b", ["فول"]),
    (r"\b(tomato(es)?)\b", ["طماطم", "طماط", "بندورة"]),
    (r"\b(potato(es)?)\b", ["بطاطس", "بطاطا"]),
    (r"\b(eggplant|aubergine)\b", ["باذنجان", "باتنجان"]),
    (r"\b(zucchini|courgette)\b", ["كوسا", "كوسة"]),
    (r"\bcucumber\b", ["خيار"]),
    (r"\bonions?\b", ["بصل"]),
    (r"\bgarlic\b", ["ثوم"]),
    (r"\bcarrots?\b", ["جزر"]),
    (r"\b(lettuce)\b", ["خس"]),
    (r"\b(cabbage)\b", ["ملفوف", "كرنب"]),
    (r"\bspinach\b", ["سبانخ"]),
    (r"\bpepper\b", ["فلفل"]),
    (r"\bmilk\b", ["حليب"]),
    (r"\b(yogurt|yoghurt)\b", ["زبادي", "روب"]),
    (r"\bcheese\b", ["جبن", "جبنة"]),
    (r"\bbread\b", ["خبز"]),
    (r"\bflour\b", ["طحين", "دقيق"]),
    (r"\b(pasta|macaroni|spaghetti)\b", ["معكرونة", "مكرونة", "باستا"]),
    (r"\b(noodles?)\b", ["شعيرية", "نودلز"]),
    (r"\bapple\b", ["تفاح", "تفاحة"]),
    (r"\bbanana\b", ["موز", "موزة"]),
    (r"\borange\b", ["برتقال", "برتقالة"]),
    (r"\b(dates?)\b", ["تمر", "رطب"]),
    (r"\b(grapes?)\b", ["عنب"]),
    (r"\b(watermelon)\b", ["بطيخ", "حبحب"]),
    (r"\bstrawberr(y|ies)\b", ["فراولة"]),
    (r"\bmango\b", ["مانجو", "منجا"]),
    (r"\b(lemon)\b", ["ليمون"]),
    (r"\b(olives?)\b", ["زيتون"]),
    (r"\boil\b", ["زيت"]),
    (r"\bbutter\b", ["زبدة"]),
    (r"\bghee\b", ["سمن", "سمنة"]),
    (r"\bsugar\b", ["سكر"]),
    (r"\bsalt\b", ["ملح"]),
    (r"\bhoney\b", ["عسل"]),
    (r"\b(spices?|seasoning)\b", ["بهارات", "توابل"]),
    (r"\bwater\b", ["ماء", "موية"]),
    (r"\btea\b", ["شاي"]),
    (r"\bcoffee\b", ["قهوة", "قهوه"]),
    (r"\bjuice\b", ["عصير"]),
    (r"\balmond\b", ["لوز"]),
    (r"\bwalnut\b", ["جوز"]),
    (r"\bhazelnut\b", ["بندق"]),
    (r"\bpistachio\b", ["فستق"]),
    (r"\bsesame\b", ["سمسم"]),
    (r"\btahini\b", ["طحينة"]),
    (r"\bvinegar\b", ["خل"]),
    (r"\bmayonnaise\b", ["مايونيز"]),
    (r"\bketchup\b", ["كاتشب"]),
    (r"\bwheat\b", ["قمح"]),
    (r"\boats?\b", ["شوفان"]),
    (r"\bbarley\b", ["شعير"]),
    (r"\bcorn\b", ["ذرة"]),
    (r"\bpeas?\b", ["بازلاء", "بسلة"]),
    (r"\bmushrooms?\b", ["فطر", "مشروم"]),
    (r"\bbroccoli\b", ["بروكلي"]),
    (r"\bcauliflower\b", ["قرنبيط", "زهرة"]),
]


def add_arabic_synonyms(f: dict) -> None:
    en = (f.get("en") or "").lower()
    extras: list[str] = []
    for pattern, words in AR_SYNONYM_RULES:
        if re.search(pattern, en):
            extras.extend(words)
    if extras:
        f["al"] = list(dict.fromkeys(extras + list(f.get("al") or [])))


def _rx(words) -> re.Pattern:
    """نمط حدود كلمات إنجليزي لمطابقة المصطلحات دون أجزاء من كلمات أخرى."""
    return re.compile(r"(?<![a-z])(?:" + "|".join(re.escape(w) for w in words) + r")(?![a-z])")


def fix_translations(foods: list[dict]) -> None:
    """تصحيح أخطاء ترجمة آلية شائعة قبل العرض/الخطة (بدون حذف العناصر)."""
    for f in foods:
        ar = f.get("ar") or ""
        en = (f.get("en") or "").lower()
        if "لامب" in ar:
            ar = ar.replace("لامب", "لحم ضأن")
        if "oil" in en and "نفط" in ar:
            ar = ar.replace("النفط", "الزيت").replace("نفط", "زيت")
        if "جوت مالو" in ar:
            ar = ar.replace("جوت مالو", "ملوخية")
        if ar == "جير" and "lime" in en:
            ar = "ليمون أخضر"
        if "سيليريك" in ar:
            ar = ar.replace("سيليريك", "كرفس جذري")
        ar = re.sub(r"\s+", " ", ar).strip()
        f["ar"] = ar


# ================== إثراء قاعدة الغذاء لحقول الخطة والمدرب ==================
# الحقول المضافة لكل عنصر:
#   planGroup (دور التخطيط)، mealTypes، allergens، healthTags، priceTier، servingName، planEligible.
# كلها مشتقة بقواعد محافظة من الاسم الإنجليزي/التصنيف/القيم الغذائية، ولا تُعد ادعاءات طبية.

ROLE_KEYS = ("protein", "vegetable", "fruit", "dairy", "carb", "fat", "drink", "spice", "snack", "dessert", "dish", "other")

_DESSERT_RX = re.compile(
    r"(?<![a-z])(?:cake|cakes|cookie|cookies|biscuit|biscuits|pastry|pastries|pie|pies|tart|tarts|doughnut|doughnuts|donut|donuts|"
    r"muffin|muffins|brownie|brownies|cheesecake|tiramisu|pudding|puddings|custard|ice cream|sorbet|gelato|gelatin|"
    r"candy|candies|chocolate|chocolates|baklava|kunafa|kunafah|knafeh|basbousa|basbusa|luqaimat|luqaymat|halva|halawah|halawa|"
    r"nutella|chocolate spread|frosting|frostings|icing|icings|sundae|sundaes|coconut ice|crumble|cobblers|meringue|meringues|"
    r"ice creams|sorbet|sorbets|sherbet|sherbets|gelato|qatayef|katayef|cinnamon roll|cinnamon rolls|sweet roll|sweet rolls|"
    r"danish pastry|danish|gums|gum|jellies|jelly|pastilles|pastille|chews|lozenges|tartlet|tartlets|om ali|oum ali|umm ali|"
    r"dessert|desserts|strudel|cobbler|panna cotta|mousse|eclair|profiterole|souffle|soufflé)(?![a-z])"
)
# البسكويت/الكيك المصنّف فطوراً أو خبزاً لا يتحول إلى حلوى إلا إن كان حلوى صريحة؛ نستثني الفطائر المالحة.
_SAVORY_BAKERY_RX = _rx(["pot pie", "meat pie", "chicken pie", "fish pie", "quiche", "empanada", "samosa", "sambosa", "fatayer", "spanakopita", "pasty", "pastie"])
_DRINK_RX = _rx([
    "coffee", "tea", "juice", "juices", "soda", "cola", "lemonade", "smoothie", "smoothies", "milkshake", "milkshakes",
    "shake", "shakes", "nectar", "beverage", "beverages", "drink", "drinks", "cocktail", "cocktails", "wine", "beer",
    "liquor", "vodka", "whisky", "whiskey", "rum", "brandy", "liqueur", "cider", "malt beverage", "energy drink",
    "sports drink", "soft drink", "hot chocolate", "cocoa", "nescafe", "espresso", "latte", "cappuccino", "macchiato",
    "americano", "mocha", "chai", "kombucha", "buttermilk", "kefir drink", "horchata", "sahlab", "sahlab drink",
    "energy blend", "protein blend", "protein shake", "fruit blend", "berry blend",
    "lemon mint", "mint lemonade", "mint drink", "mint juice", "iced tea", "iced coffee", "sherbet drink",
    "evaporated milk", "condensed milk", "coconut water", "water", "mineral water", "sparkling water", "tonic water",
])
_SNACK_RX = _rx([
    "chips", "crisps", "popcorn", "pretzel", "pretzels", "snack", "snacks", "trail mix", "granola bar", "granola bars",
    "protein bar", "protein bars", "cereal bar", "cereal bars", "snack bar", "snack bars", "cracker", "crackers",
    "rice cake", "rice cakes", "pork rinds", "nachos", "tortilla chips", "corn chips", "potato chips",
])
_MAIN_DISH_RX = _rx([
    "soup", "soups", "stew", "stews", "salad", "salads", "tagine", "tajine", "casserole", "casseroles", "curry", "curries",
    "koshari", "kushari", "koshary", "falafel", "shawarma", "shawurma", "hummus", "hommus", "mutabbal", "moutabal",
    "baba ghanoush", "baba ghanouj", "foul", "fool", "ful medames", "medames", "pizza", "pizzas", "lasagna", "lasagne",
    "burger", "burgers", "sandwich", "sandwiches", "wrap", "wraps", "sushi", "biryani", "biriyani", "kabsa", "kabsah",
    "kapsa", "mandi", "maqluba", "maqlouba", "maklouba", "mahshi", "dolma", "dolmeh", "stuffed", "shakshuka",
    "shakshouka", "omelet", "omelette", "omelets", "omelettes", "quiche", "taco", "tacos", "burrito", "burritos",
    "dumpling", "dumplings", "ramen", "pho", "risotto", "paella", "moussaka", "musaka", "pastitsio", "fatteh",
    "fattoush", "tabbouleh", "tabouleh", "manakish", "manaqish", "fatayer", "sambosa", "samosa", "sambusak", "kofta",
    "kefta", "kebab", "kabab", "tikka", "tawook", "taouk", "macarona", "bechamel", "béchamel", "mujaddara",
    "mujaddarah", "freekeh", "freeka", "jareesh", "harees", "thareed", "tharid", "saleeg", "salig", "areeka", "areka",
    "masoub", "masoob", "mutabbaq", "mutabbak", "murtabak", "musakhan", "molokhia", "mulukhiyah", "gumbo", "chowder",
    "goulash", "stroganoff", "meatloaf", "enchilada", "enchiladas", "quesadilla", "quesadillas", "butter chicken",
    "chicken tikka", "chicken curry", "chicken korma", "chicken karahi", "chicken handi", "bibimbap", "pad thai",
    "fried rice", "pilaf", "pilau", "kedgeree", "couscous salad", "bean salad", "pasta salad", "chicken salad",
    "tuna salad", "egg salad", "caesar salad", "greek salad", "fruit salad", "fattet", "fattah", "shish taouk",
    "shish tawook", "kebab", "doner", "donner", "gyro", "gyros", "souvlaki", "saty", "satay", "dahl", "dal", "daal",
    "tandoori", "masala", "vindaloo", "korma", "karahi", "handi", "biryani", "pulao", "khichdi", "upma", "idli", "dosa",
    "crepe", "crepes", "feteer", "fiteer", "mesakaa", "mesaka", "mesaqaa", "sambosa", "sambusak", "samosa", "samosas",
    "samboosa", "pancake", "pancakes", "waffle", "waffles", "fatteh", "fatayer", "manakish", "gratin", "gratiné",
    "gratinee", "gratinée", "au gratin", "lasagna", "lasagne", "rissole", "rissoles", "croquette", "croquettes",
    "cannelloni", "manicotti", "tortellini", "ravioli", "gnocchi",
    "lo mein", "chow mein", "tamale", "tamales", "empanada", "empanadas", "pupusa", "pupusas", "rice and beans",
    "beans and rice", "chicken and rice", "chicken and vegetables", "beef and vegetables", "meat and vegetables",
    "lamb and rice", "fish and vegetables", "macaroni and cheese", "macaroni and beef", "pasta and",
])
_COMPOUND_DISH_RX = re.compile(
    r"(?<![a-z])(?:pasta|macaroni|spaghetti|noodles|noodle|rice)\b[^,;]*\b(?:with|sauce|cheese|cream|chicken|beef|meat|tuna|shrimp|prawn|salmon|vegetable|vegetables|tomato|pesto|bolognese|alfredo|carbonara|lasagna|baked|bake|fried|pilaf|milk|mushroom)\b"
    r"|(?<![a-z])(?:chicken|beef|lamb|fish|shrimp|prawn|egg|tofu|vegetable|vegetables)\b[^,;]*\bwith\b"
    r"|\bwith\b[^,;]*\b(?:rice|pasta|noodles?|spaghetti|macaroni|couscous|bulgur|quinoa|potatoes?|bread|vegetables?|salad|sauce|gravy|cheese)\b"
)
_DISH_CUES_EGY = (" with ", " baladi", " style", " alexandrian", " oven", " tagine", " casserole", " tray", " pasta",
                  " macaroni", " kofta", " kebab", " tikka", " shawarma", " burger", " sandwich", " pizza", " spicy",
                  " stuffed", " baked ", " roast ", " curry ", " masala", " biryani", " rice ", " soup", " salad", " stew",
                  " crepe", " feteer", " fiteer", " pancake", " waffle", " sambosa", " sambusak", " samosa", " mesakaa",
                  " mesaka", " nutella", " pie", " pastry", " bread", " toast", " bun", " roll ", " gratin")

_SIMPLE_PROTEIN_RX = _rx([
    "chicken", "beef", "lamb", "mutton", "veal", "turkey", "duck", "pork", "fish", "tuna", "salmon", "sardine",
    "mackerel", "shrimp", "prawn", "egg", "eggs", "steak", "mince", "meat", "liver", "tofu", "tempeh", "seitan",
    "cod", "haddock", "tilapia", "trout", "halibut", "snapper", "bass", "crab", "lobster", "mussel", "clam", "oyster",
    "scallop", "squid", "octopus", "sausage", "bacon", "ham",
])
_SIMPLE_CARB_RX = _rx([
    "rice", "bread", "pasta", "spaghetti", "macaroni", "noodle", "noodles", "potato", "potatoes", "quinoa", "bulgur",
    "couscous", "barley", "oats", "oatmeal", "cornmeal", "polenta", "tortilla", "bagel", "croissant", "toast", "bun",
    "flour", "cereal", "granola", "semolina", "vermicelli", "rusk", "rusks",
])
_SIMPLE_VEG_RX = _rx([
    "tomato", "tomatoes", "cucumber", "cucumbers", "onion", "onions", "garlic", "carrot", "carrots", "lettuce", "cabbage",
    "spinach", "zucchini", "courgette", "eggplant", "aubergine", "broccoli", "cauliflower", "mushroom", "mushrooms",
    "okra", "radish", "radishes", "turnip", "beet", "beetroot", "celery", "leek", "artichoke", "asparagus", "squash",
    "pumpkin", "watercress", "rocket", "arugula", "kale", "chard", "fennel", "vegetable", "vegetables", "pepper", "peppers",
    "peas", "green beans", "corn", "sweetcorn",
])
_SIMPLE_FRUIT_RX = _rx([
    "apple", "apples", "banana", "bananas", "orange", "oranges", "date", "dates", "grape", "grapes", "mango", "mangoes",
    "berry", "berries", "strawberry", "strawberries", "blueberry", "blueberries", "raspberry", "raspberries", "lemon",
    "lemons", "lime", "limes", "peach", "peaches", "pear", "pears", "plum", "plums", "apricot", "apricots", "pomegranate",
    "melon", "watermelon", "cantaloupe", "pineapple", "kiwi", "avocado", "fig", "figs", "cherry", "cherries", "papaya",
    "guava", "fruit", "fruits", "raisins", "raisin", "prunes", "prune", "coconut", "rhubarb", "persimmon", "passion fruit",
    "dragon fruit", "star fruit", "jackfruit", "durian", "lychee", "plantain", "plantains", "tangerine", "mandarin",
])
_SIMPLE_DAIRY_RX = _rx([
    "cheese", "cheeses", "milk", "yogurt", "yoghurt", "labneh", "labne", "cream", "butter", "ghee", "kefir", "curd",
    "cottage", "mozzarella", "cheddar", "feta", "parmesan", "ricotta", "mascarpone", "whey", "dairy", "custard",
])

# مجموعات المكوّنات لاكتشاف الوصفات المركّبة في البيانات المصرية (اسم فيه أكثر من مكوّن أساسي = طبق).
_EGY_INGREDIENT_GROUPS = [
    ("chicken", _rx(["chicken", "turkey", "duck"])),
    ("beef", _rx(["beef", "steak", "veal", "meat", "lamb", "mutton"])),
    ("fish", _rx(["fish", "tuna", "salmon", "shrimp", "prawn", "seafood", "sardine", "mackerel"])),
    ("egg", _rx(["egg", "eggs"])),
    ("dairy", _rx(["cheese", "milk", "yogurt", "yoghurt", "cream", "butter", "ghee", "labneh", "ricotta", "mozzarella", "bechamel", "béchamel"])),
    ("legume", _rx(["beans", "bean", "lentils", "lentil", "chickpeas", "chickpea", "fava", "peas", "pea", "hummus", "falafel", "tofu"])),
    ("grain", _rx(["rice", "pasta", "macaroni", "spaghetti", "noodles", "bread", "potato", "potatoes", "bulgur", "quinoa",
                   "oats", "freekeh", "crepe", "crepes", "feteer", "fiteer", "samboosa", "sambosa", "samosa", "sambusak",
                   "pancake", "pancakes", "waffle", "waffles", "pie", "pastry", "toast", "bun", "roll"])),
    ("veg", _rx(["okra", "tomato", "tomatoes", "onion", "onions", "garlic", "spinach", "eggplant", "zucchini", "cucumber", "pepper", "peppers", "cabbage", "cauliflower", "carrot", "carrots", "mushroom", "mushrooms", "celery", "lettuce", "leek", "broccoli", "squash", "pumpkin", "artichoke", "molokhia", "mallow", "taro", "corn"])),
    ("fruit", _rx(["apple", "banana", "orange", "mango", "strawberry", "lemon", "lime", "dates", "coconut", "pineapple", "peach", "grapes", "watermelon", "melon", "apricot", "fig", "pomegranate", "raisins"])),
    ("sweet", _rx(["sugar", "honey", "chocolate", "caramel", "syrup", "jam", "vanilla", "cinnamon", "cardamom", "nutella", "chocolate spread"])),
    ("nuts", _rx(["almond", "almonds", "walnut", "walnuts", "cashew", "pistachio", "hazelnut", "peanut", "sesame", "tahini"])),
]


_COOKING_METHOD_HEAD_RX = _rx(["grilled", "boiled", "roasted", "baked", "steamed", "mashed", "fried", "stewed", "poached",
                                "braised", "broiled", "microwaved", "canned", "dried", "raw", "fresh", "frozen"])

# ---------- تصنيف الدور بالاسم الإنجليزي (فئات المصدر غير موثوقة في بعض القواعد) ----------
_VEG_LEGUME_EXCEPTION_RX = _rx(["green bean", "green beans", "string bean", "string beans", "wax bean", "wax beans",
                                 "snap bean", "snap beans", "yellow bean", "yellow beans", "runner bean", "runner beans",
                                 "french bean", "french beans", "bean sprout", "bean sprouts"])
_PROTEIN_LEGUME_RX = _rx(["lentil", "lentils", "chickpea", "chickpeas", "garbanzo", "garbanzo bean", "garbanzo beans",
                          "bean", "beans", "fava", "fava bean", "fava beans", "broad bean", "broad beans", "pigeon pea",
                          "pigeon peas", "cowpea", "cowpeas", "black-eyed pea", "black-eyed peas", "mung bean", "mung beans",
                          "adzuki", "adzuki bean", "soybean", "soybeans", "tofu", "tempeh", "edamame", "lupin", "lupini",
                          "split pea", "split peas", "butter bean", "butter beans", "cannellini", "kidney bean",
                          "kidney beans", "pinto bean", "pinto beans", "navy bean", "navy beans", "lima bean", "lima beans",
                          "black bean", "black beans", "white bean", "white beans", "chana", "dal", "daal", "dhal", "bambara",
                          "bambara groundnut"])
_FAT_ROLE_RX = _rx(["oil", "oils", "peanut butter", "almond butter", "cashew butter", "nut butter", "seed butter", "tahini",
                    "tahina", "sesame paste", "nut", "nuts", "mixed nuts", "almond", "almonds", "walnut", "walnuts", "pecan",
                    "pecans", "cashew", "cashews", "pistachio", "pistachios", "hazelnut", "hazelnuts", "macadamia",
                    "macadamias", "peanut", "peanuts", "groundnut", "groundnuts", "brazil nut", "brazil nuts", "pine nut",
                    "pine nuts", "chestnut", "chestnuts", "seed", "seeds", "sunflower", "pumpkin seed", "pumpkin seeds",
                    "sesame", "chia", "flax", "flaxseed", "hemp seed", "poppy seed", "avocado", "avocados", "olive", "olives"])
_FAT_EXPLICIT_RX = _rx(["oil", "oils", "peanut butter", "almond butter", "cashew butter", "nut butter", "seed butter",
                        "tahini", "tahina", "sesame paste"])
_DAIRY_ROLE_RX = _rx(["milk", "cheese", "cheeses", "yogurt", "yoghurt", "labneh", "labne", "cream", "creams", "butter",
                      "ghee", "kefir", "curd", "whey", "paneer", "ricotta", "mascarpone", "mozzarella", "cheddar", "feta",
                      "parmesan", "halloumi", "custard", "pudding", "puddings", "ice cream", "cheesecake", "tiramisu"])
_PROTEIN_ROLE_RX = _rx(["chicken", "beef", "beefsteak", "lamb", "mutton", "veal", "turkey", "duck", "pork", "fish", "fishes",
                        "tuna", "salmon", "sardine", "sardines", "mackerel", "cod", "haddock", "tilapia", "trout", "halibut",
                        "snapper", "bass", "shrimp", "prawn", "prawns", "crab", "lobster", "mussel", "mussels", "clam", "clams",
                        "oyster", "oysters", "scallop", "scallops", "squid", "octopus", "anchovy", "anchovies", "herring",
                        "pollock", "catfish", "eel", "roe", "caviar", "egg", "eggs", "liver", "steak", "meat", "meats",
                        "venison", "bison", "buffalo", "goat", "sausage", "sausages", "bacon", "ham", "meatball", "meatballs",
                        "patty", "patties", "nugget", "nuggets", "surimi", "fishcake", "fish cake", "seafood", "sole",
                        "flounder", "halibut", "turbot", "bream", "carp", "perch", "pike", "hake", "monkfish", "swordfish",
                        "marlin", "shark", "ray", "skate"])
_CARB_ROLE_RX = _rx(["rice", "bread", "breads", "pasta", "spaghetti", "macaroni", "noodle", "noodles", "couscous", "bulgur",
                     "bulghur", "quinoa", "potato", "potatoes", "oat", "oats", "oatmeal", "cereal", "cereals", "flour",
                     "cornmeal", "polenta", "barley", "buckwheat", "millet", "sorghum", "triticale", "rye", "cassava",
                     "yam", "yams", "plantain", "plantains", "semolina", "vermicelli", "tortilla", "tortillas", "bagel",
                     "bagels", "croissant", "croissants", "toast", "bun", "buns", "roll", "rolls", "cornbread", "dough",
                     "breadstick", "breadsticks", "matzo", "matzah", "pita", "naan", "roti", "chapati", "injera", "tapioca",
                     "sago", "arrowroot", "fufu", "ugali", "polenta", "gnocchi", "orzo", "farfalle", "penne", "fusilli",
                     "rigatoni", "linguine", "fettuccine", "tagliatelle", "ravioli", "tortellini", "lasagna", "lasagne"])
_VEG_ROLE_RX = _rx(["tomato", "tomatoes", "cucumber", "cucumbers", "carrot", "carrots", "lettuce", "cabbage", "spinach",
                    "zucchini", "courgette", "eggplant", "aubergine", "broccoli", "cauliflower", "mushroom", "mushrooms",
                    "okra", "radish", "radishes", "turnip", "turnips", "beet", "beets", "beetroot", "celery", "artichoke",
                    "artichokes", "asparagus", "squash", "pumpkin", "watercress", "rocket", "arugula", "kale", "chard",
                    "fennel", "leek", "leeks", "bell pepper", "green pepper", "red pepper", "yellow pepper", "sweet pepper",
                    "capsicum", "pepper", "peppers", "jalapeno", "jalapenos", "poblano", "green bean", "green beans",
                    "string bean", "string beans", "wax bean", "wax beans", "snap bean", "snap beans", "yellow bean",
                    "yellow beans", "runner bean", "runner beans", "french bean", "french beans", "peas", "pea", "snap pea",
                    "snap peas", "snow pea", "snow peas", "mange-tout", "mangetout", "grape leaves", "vine leaves", "corn",
                    "sweetcorn", "bamboo shoots", "bean sprouts", "jute mallow", "molokhia", "mulukhiyah", "taro", "parsnip",
                    "swede", "endive", "radicchio", "bok choy", "pak choi", "water chestnut", "hearts of palm", "palm hearts",
                    "broccoli raab", "rapini", "broccolini", "celeriac", "kohlrabi", "rutabaga", "daikon", "lotus root",
                    "seaweed", "nori", "wakame", "kelp", "cassava leaves", "pumpkin leaves", "amaranth leaves", "jute leaves",
                    "tamarind leaves", "tamarind leaf"])
_FRUIT_ROLE_RX = _rx(["apple", "apples", "banana", "bananas", "orange", "oranges", "grape", "grapes", "grapefruit",
                      "mango", "mangoes", "berry", "berries", "strawberry", "strawberries", "blueberry", "blueberries",
                      "raspberry", "raspberries", "blackberry", "blackberries", "lemon", "lemons", "lime", "limes", "peach",
                      "peaches", "pear", "pears", "plum", "plums", "apricot", "apricots", "pomegranate", "melon", "melons",
                      "watermelon", "cantaloupe", "honeydew", "pineapple", "kiwi", "kiwifruit", "fig", "figs", "cherry",
                      "cherries", "papaya", "guava", "dates", "date", "raisins", "raisin", "prunes", "prune", "coconut",
                      "rhubarb", "persimmon", "passion fruit", "dragon fruit", "star fruit", "jackfruit", "durian", "lychee",
                      "litchi", "tangerine", "mandarin", "clementine", "satsuma", "mammy-apple", "mamey", "mombin",
                      "hog-plum", "rose-apples", "rose apple", "custard apple", "soursop", "cherimoya", "tamarind",
                      "cranberry", "cranberries", "currant", "currants", "gooseberry", "gooseberries", "mulberry",
                      "mulberries", "elderberry", "longan", "rambutan", "mangosteen", "pomelo", "tangelo", "kumquat",
                      "loquat", "quince", "sapodilla", "sapote", "feijoa", "physalis", "fruit", "fruits", "tropical fruit"])
_FISH_AND_MEAT_DISH_RX = _rx(["roulade", "roulades"])


def _derive_plan_group(f: dict) -> str:
    en = (f.get("en") or "").lower().strip()
    cat = f.get("cat") or "other"
    src = f.get("src") or ""
    toks = set(re.findall(r"[a-z]+", en))

    # 1) الحلويات والمشروبات والسناكس الصريحة
    if "custard apple" in en:
        return "fruit"
    if _DESSERT_RX.search(en) and not _SAVORY_BAKERY_RX.search(en):
        # الفطائر/الكريب المحشوة مالحة تبقى أطباقاً/نشويات وليست حلوى
        if not any(w in en for w in ("pancake", "waffle")) or cat == "dessert":
            return "dessert"
    if cat == "drink" and "rice with milk" in en:
        return "dish"
    if cat == "drink" or _DRINK_RX.search(en):
        return "drink"
    if _SNACK_RX.search(en) or re.match(r"^(?:bar|bars)\b", en) or "muesli bar" in en or "yoghurt-coated" in en:
        return "snack"
    # الفواكه لا تُصنّف حلوى حتى لو احتوى الاسم على sweet (بطاطا حلوة/فلفل حلو)
    if cat == "fruit" and not _DESSERT_RX.search(en):
        # نكمل لتصنيف الاسم أدناه بدلاً من الثقة بالتصنيف الأصلي
        pass

    # الصلصات والتوابل والتتبيلات لا تُصنّف أطباقاً حتى لو احتوى اسمها على pizza/taco/salad
    if " with " not in en and _rx(["salad dressing", "dressing", "seasoning", "seasoning mix", "sauce", "sauce mix",
                                     "marinade", "marinade mix", "gravy", "gravy mix", "dip", "dips", "condiment",
                                     "condiments", "taco seasoning"]).search(en):
        return "spice"

    # 2) الأطباق المركّبة
    if src == "saudi_fct_2026":
        return "dish"
    if src == "usda_fdc" and en.startswith("restaurant"):
        return "dish"
    if _MAIN_DISH_RX.search(en) or _COMPOUND_DISH_RX.search(en) or _FISH_AND_MEAT_DISH_RX.search(en):
        return "dish"
    if "flan" in en and any(k in en for k in ("lentil", "tomato", "spinach", "vegetable", "cheese", "onion", "mushroom", "leek")):
        return "dish"
    if src == "kaggle_egyptian":
        if any(cue in en for cue in _DISH_CUES_EGY):
            return "dish"
        groups = sum(1 for _, rx in _EGY_INGREDIENT_GROUPS if rx.search(en))
        if groups >= 2:
            return "dish"

    # 3) الصلصات والمعاجين والتوابل لا تُستخدم كأطباق/مكوّنات أساسية في الخطة
    if _rx(["sauce", "sauces", "paste", "pastes", "puree", "purees", "ketchup", "mustard", "mayonnaise", "mayo", "vinegar",
            "dressing", "marinade", "gravy", "condiment", "condiments", "seasoning", "seasonings", "spice", "spices"]).search(en):
        return "spice"

    # 4) الأعشاب/الأبصال العطرية تُستخدم كتوابل لا كطبق جانبي كامل
    if _rx(["garlic", "onion", "onions", "shallot", "shallots", "leek", "leeks", "ginger", "chives", "scallion",
            "scallions", "spring onion", "spring onions", "ginger root"]).search(en):
        return "spice"

    # 5) تصنيف بالاسم الإنجليزي (أدق من فئات بعض المصادر: CoFID/AFCD تضع «Melon» بروتيناً مثلاً)
    if re.match(r"^(?:fish|chicken|beef|lamb|pork|turkey|duck|veal|mutton|shrimp|prawn|crab|lobster|tuna|salmon|sardine|"
                r"mackerel|cod|egg|eggs|liver|meat|steak|sausage|bacon|ham|seafood)\b", en):
        return "protein"
    if "cashew apple" in en or "cashew fruit" in en:
        return "fruit"
    if "spaghetti squash" in en or "lamb's lettuce" in en or "lamb lettuce" in en or "corn salad" in en:
        return "vegetable"
    if _rx(["black pepper", "white pepper", "peppercorn", "peppercorns", "cayenne", "chili powder", "paprika",
            "pepper, black", "pepper, white", "pepper, red", "pepper, cayenne", "pepper, crushed"]).search(en):
        return "spice"
    if _rx(["almond milk", "soy milk", "coconut milk", "rice milk", "oat milk", "cashew milk", "pea milk"]).search(en):
        return "dairy"
    if _rx(["egg noodle", "egg noodles", "egg pasta"]).search(en):
        return "carb"
    if "bread" in toks or "toast" in toks or "bun" in toks or "roll" in toks or "pasta" in toks or "rice" in toks or "potato" in toks or "potatoes" in toks:
        if _DAIRY_ROLE_RX.search(en) and not _FAT_EXPLICIT_RX.search(en):
            return "dish"
    if ("bean" in toks or "beans" in toks) and any(w in toks for w in ("green", "snap", "string", "wax", "yellow", "runner", "french", "sprout", "sprouts")):
        return "vegetable"
    if _VEG_LEGUME_EXCEPTION_RX.search(en):
        return "vegetable"
    if _PROTEIN_LEGUME_RX.search(en):
        return "protein"
    if _FAT_EXPLICIT_RX.search(en):
        return "fat"
    if _DAIRY_ROLE_RX.search(en) and not _DAIRY_FREE_RX.search(en):
        return "dairy"
    if _FAT_ROLE_RX.search(en):
        return "fat"
    if _PROTEIN_ROLE_RX.search(en):
        return "protein"
    if _CARB_ROLE_RX.search(en):
        return "carb"
    if _VEG_ROLE_RX.search(en):
        return "vegetable"
    if _FRUIT_ROLE_RX.search(en):
        return "fruit"
    return cat if cat in ROLE_KEYS else "other"


# ---------- مسببات الحساسية ----------
_ALLERGEN_RULES = [
    ("gluten", _rx([
        "wheat", "bread", "breads", "pasta", "macaroni", "spaghetti", "noodle", "noodles", "couscous", "bulgur", "bulghur",
        "barley", "rye", "malt", "semolina", "flour", "dough", "croissant", "bagel", "muffin", "biscuit", "biscuits",
        "cookie", "cookies", "cake", "cakes", "pastry", "pastries", "pie", "pies", "tart", "tarts", "pizza", "lasagna",
        "lasagne", "sandwich", "sandwiches", "burger", "burgers", "breaded", "breadcrumb", "breadcrumbs", "cracker",
        "crackers", "pretzel", "pretzels", "waffle", "waffles", "pancake", "pancakes", "crepe", "crepes", "dumpling",
        "dumplings", "ravioli", "gnocchi", "seitan", "kamut", "spelt", "farro", "orzo", "vermicelli", "toast", "bun",
        "buns", "roll", "rolls", "tortilla", "tortillas", "taco", "tacos", "burrito", "burritos", "quesadilla",
        "baklava", "kunafa", "basbousa", "freekeh", "jareesh", "bulgur", "ramen", "udon", "soy sauce", "teriyaki",
        "panko", "couscous", "samosa", "sambosa", "fatayer", "manakish", "manaqish", "chapati", "roti", "naan", "pita",
        "pide", "focaccia", "ciabatta", "baguette", "brioche", "challah", "donut", "doughnut", "muffin", "scone",
    ])),
    ("dairy", re.compile(
        r"(?<![a-z])(?:milk|cheese|cheeses|yogurt|yoghurt|cream|creamy|butter|ghee|labneh|labne|whey|curd|curds|"
        r"cottage|mozzarella|cheddar|feta|parmesan|ricotta|mascarpone|kefir|buttermilk|paneer|brie|camembert|gouda|edam|"
        r"emmental|gruyere|halloumi|manchego|pecorino|provolone|raclette|roquefort|stilton|gorgonzola|bechamel|béchamel|"
        r"custard|panna cotta|tiramisu|cheesecake|milkshake|smoothie|lassi|raita|tzatziki|ranch|alfredo|carbonara)(?![a-z])"
    )),
    ("nuts", _rx([
        "almond", "almonds", "walnut", "walnuts", "pecan", "pecans", "cashew", "cashews", "pistachio", "pistachios",
        "hazelnut", "hazelnuts", "macadamia", "macadamias", "peanut", "peanuts", "groundnut", "groundnuts", "brazil nut",
        "brazil nuts", "pine nut", "pine nuts", "chestnut", "chestnuts", "praline", "marzipan", "nutella", "pesto",
        "trail mix", "mixed nuts", "nut butter", "almond butter", "peanut butter", "cashew butter", "satay",
    ])),
    ("eggs", _rx([
        "egg", "eggs", "omelet", "omelets", "omelette", "omelettes", "mayonnaise", "mayo", "meringue", "meringues",
        "custard", "quiche", "frittata", "shakshuka", "shakshouka", "aioli", "hollandaise", "eggnog", "egg nog",
    ])),
    ("fish", _rx([
        "fish", "fishes", "tuna", "salmon", "mackerel", "sardine", "sardines", "anchovy", "anchovies", "cod", "haddock",
        "trout", "tilapia", "halibut", "snapper", "bass", "herring", "pollock", "catfish", "eel", "roe", "caviar",
        "fish sauce", "worcestershire", "worcestershire sauce", "seafood", "fishcake", "fish cake", "fish oil",
    ])),
    ("sesame", _rx([
        "sesame", "sesame seed", "sesame seeds", "tahini", "tahina", "halva", "halawah", "halawa", "hummus", "hommus",
        "baba ghanoush", "baba ghanouj", "mutabbal", "benne", "gomashio", "zaatar", "za'atar", "sesame oil",
    ])),
    ("soy", _rx([
        "soy", "soya", "soybean", "soybeans", "tofu", "tempeh", "edamame", "miso", "natto", "tamari", "soy sauce",
        "soy milk", "soy protein", "soy flour", "soybean oil", "soy lecithin", "teriyaki",
    ])),
    ("shellfish", _rx([
        "shrimp", "shrimps", "prawn", "prawns", "crab", "crabs", "lobster", "lobsters", "crayfish", "crawfish",
        "mussel", "mussels", "clam", "clams", "oyster", "oysters", "scallop", "scallops", "squid", "calamari",
        "octopus", "shellfish", "cockle", "cockles", "whelk", "whelks", "cuttlefish", "krill", "abalone", "snail",
        "snails", "escargot",
    ])),
]
_DAIRY_FREE_RX = _rx(["coconut milk", "almond milk", "soy milk", "rice milk", "oat milk", "cashew milk", "pea milk",
                      "peanut butter", "almond butter", "cashew butter", "cocoa butter", "shea butter", "apple butter",
                      "cream of tartar", "coconut cream", "creamer"])


def derive_allergens(f: dict, plan_group: str) -> list[str]:
    en = (f.get("en") or "").lower()
    out = []
    for tag, rx in _ALLERGEN_RULES:
        if tag == "dairy":
            hit = bool(rx.search(en))
            if hit and _DAIRY_FREE_RX.search(en):
                hit = False
            if hit and "lactose-free" in en:
                # حليب/زبادي خالٍ من اللاكتوز قد يبقى مشتقاً من الحليب؛ نبقيه موسوماً للألبان للاحتياط.
                hit = True
        else:
            hit = bool(rx.search(en))
        if hit:
            out.append(tag)
    # حماية إضافية: أي طبق/منتج مصنّف ألباناً يبقى موسوماً بالألبان
    if plan_group == "dairy" or f.get("cat") == "dairy":
        if not _DAIRY_FREE_RX.search(en):
            out.append("dairy")
    return sorted(set(out))


# ---------- تقدير مستوى السعر ----------
def derive_price_tier(f: dict, plan_group: str) -> int:
    en = (f.get("en") or "").lower()
    premium_protein = _rx(["beef", "lamb", "mutton", "veal", "steak", "salmon", "shrimp", "prawn", "crab", "lobster",
                           "scallop", "squid", "octopus", "mussel", "clam", "oyster", "shellfish", "tuna steak"])
    cheap_protein = _rx(["egg", "eggs", "lentil", "lentils", "chickpea", "chickpeas", "bean", "beans", "peas", "tofu",
                         "tempeh", "chicken", "turkey", "sardine", "sardines", "mackerel", "tuna", "anchovy", "cod",
                         "haddock", "tilapia", "trout", "pink salmon", "canned fish", "whey", "protein powder"])
    if plan_group == "protein":
        if premium_protein.search(en) and not _rx(["chicken", "egg"]).search(en):
            return 3
        if cheap_protein.search(en):
            return 1
        if _rx(["fish", "seafood", "cheese"]).search(en):
            return 2
        return 2
    if plan_group == "dish":
        if premium_protein.search(en) and not _rx(["cheese", "egg"]).search(en):
            return 3
        cheap_dish = _rx(["falafel", "hummus", "hommus", "foul", "fool", "ful", "medames", "lentil", "lentils", "vegetable",
                          "vegetables", "salad", "tabbouleh", "fattoush", "rice", "pasta", "spaghetti", "macaroni",
                          "potato", "potatoes", "okra", "beans", "chickpea", "chickpeas", "egg", "eggs", "omelet", "omelette",
                          "shakshuka", "shakshouka", "soup", "molokhia", "freekeh", "mujaddara", "couscous", "falafel",
                          "flatbread", "lentil soup", "tomato soup", "vegetable soup"])
        if cheap_dish.search(en) and not _rx(["chicken", "beef", "lamb", "fish", "tuna", "salmon", "shrimp", "prawn", "cheese", "meat"]).search(en):
            return 1
        if _rx(["chicken", "turkey", "fish", "tuna", "egg", "cheese", "yogurt", "milk", "beans", "lentils", "chickpeas",
                "vegetables", "vegetable", "rice", "pasta"]).search(en):
            return 2
        return 2
    if plan_group == "carb":
        return 2 if _rx(["quinoa", "buckwheat", "amaranth", "specialty", "gluten-free", "gluten free", "sourdough"]).search(en) else 1
    if plan_group == "vegetable":
        return 2 if _rx(["asparagus", "artichoke", "brussels", "endive", "radicchio"]).search(en) else 1
    if plan_group == "fruit":
        if _rx(["avocado", "berries", "berry", "blueberr", "raspberr", "strawberr", "cherry", "cherries", "pomegranate",
                "passion fruit", "dragon fruit", "lychee"]).search(en):
            return 2
        return 1
    if plan_group == "dairy":
        if _rx(["milk", "yogurt", "yoghurt", "labneh", "labne", "buttermilk", "kefir", "curd", "cottage"]).search(en):
            return 1
        if _rx(["cheese", "cheeses", "cream", "butter", "ghee", "kaymak", "clotted cream", "mascarpone", "ricotta"]).search(en):
            return 2
        return 2
    if plan_group == "fat":
        if _rx(["peanut", "peanuts", "sunflower", "pumpkin seed", "pumpkin seeds", "sesame", "tahini", "olives", "olive",
                "chia", "flax", "watermelon seed", "melon seed"]).search(en):
            return 1
        if _rx(["pine nut", "pine nuts", "macadamia", "brazil nut", "brazil nuts", "pecan", "pecans"]).search(en):
            return 3
        return 2
    if plan_group == "snack":
        return 2
    if plan_group == "dessert":
        return 2
    if plan_group == "drink":
        if _rx(["water", "tea", "coffee", "espresso", "americano"]).search(en):
            return 1
        if _rx(["juice", "soda", "cola", "lemonade", "nectar", "smoothie", "milkshake"]).search(en):
            return 2
        return 2
    if plan_group == "spice":
        return 1
    return 2


# ---------- اسم الحصة ----------
_SINGLE_FRUIT_RX = _rx(["apple", "banana", "orange", "pear", "peach", "plum", "mango", "kiwi", "avocado", "grapefruit",
                        "pomegranate", "fig", "papaya", "guava", "persimmon", "plantain", "tangerine", "mandarin", "lemon",
                        "lime", "apricot", "nectarine", "passion fruit", "dragon fruit", "star fruit", "jackfruit", "durian"])
_NUT_RX = _rx(["almond", "almonds", "walnut", "walnuts", "pecan", "pecans", "cashew", "cashews", "pistachio",
               "pistachios", "hazelnut", "hazelnuts", "macadamia", "macadamias", "peanut", "peanuts", "seed", "seeds",
               "sunflower", "pumpkin", "sesame", "chia", "flax", "pine nut", "brazil nut", "chestnut", "trail mix"])


# ---------- وصف دور الطعام في الوجبة ونمط الطبق (لترابط الوجبات في مولّد الخطة) ----------
_ROLE_EGG_RX = _rx(["egg", "eggs", "omelet", "omelets", "omelette", "omelettes", "shakshuka", "shakshouka", "frittata",
                    "quiche", "boiled egg", "fried egg", "scrambled egg", "poached egg"])
_ROLE_POULTRY_RX = _rx(["chicken", "turkey", "duck"])
_ROLE_RED_MEAT_RX = _rx(["beef", "lamb", "mutton", "veal", "meat", "steak", "kofta", "kefta", "kebab", "kabab", "patty",
                         "patties", "meatball", "meatballs", "veal", "bison", "venison", "goat"])
_ROLE_FISH_RX = _rx(["fish", "fishes", "tuna", "salmon", "sardine", "sardines", "mackerel", "cod", "haddock", "tilapia",
                     "trout", "halibut", "snapper", "sea bass", "bass", "anchovy", "anchovies", "herring", "pollock",
                     "catfish", "hake", "monkfish", "swordfish", "sole", "flounder", "turbot", "bream", "carp", "perch",
                     "pike", "surimi", "fishcake", "fish cake"])
_ROLE_SEAFOOD_RX = _rx(["shrimp", "prawn", "prawns", "crab", "lobster", "mussel", "mussels", "clam", "clams", "oyster",
                        "oysters", "scallop", "scallops", "squid", "calamari", "octopus", "seafood", "crayfish", "crawfish"])
_ROLE_LEGUME_RX = _rx(["lentil", "lentils", "chickpea", "chickpeas", "garbanzo", "beans", "bean", "fava", "broad bean",
                       "broad beans", "foul", "fool", "ful", "falafel", "hummus", "hommus", "tofu", "tempeh", "edamame",
                       "peas", "split peas", "black-eyed peas", "cowpea", "mung bean", "mung beans", "lupin", "dhal", "dal",
                       "daal"])
_DISH_RICE_STYLE_RX = _rx(["rice", "kabsa", "kabsah", "kapsa", "biryani", "biriyani", "mandi", "maqluba", "maqlouba",
                           "maklouba", "koshari", "kushari", "koshary", "mujaddara", "mujaddarah", "pilaf", "pilau", "risotto",
                           "paella", "sayadeya", "freekeh", "freeka", "jareesh", "madghout", "mandi", "saleeg", "salig",
                           "mamroos", "mansaf", "biryani", "nasi", "sushi rice", "rice bowl"])
_DISH_PASTA_STYLE_RX = _rx(["pasta", "spaghetti", "macaroni", "macarona", "lasagna", "lasagne", "penne", "linguine",
                            "fettuccine", "tagliatelle", "ravioli", "tortellini", "gnocchi", "cannelloni", "manicotti",
                            "noodle", "noodles", "ramen", "udon", "soba", "vermicelli", "orzo", "farfalle", "fusilli",
                            "rigatoni"])
_DISH_SOUP_STYLE_RX = _rx(["soup", "soups", "shorba", "shorbah", "chorba", "harira", "chowder", "bisque", "gumbo",
                           "borscht", "consomme"])
_DISH_SALAD_STYLE_RX = _rx(["salad", "salads", "salata", "tabbouleh", "tabouleh", "fattoush", "coleslaw", "slaw"])
_DISH_SANDWICH_STYLE_RX = _rx(["sandwich", "sandwiches", "burger", "burgers", "wrap", "wraps", "shawarma", "shawurma",
                               "gyro", "gyros", "panini", "burrito", "burritos", "taco", "tacos", "quesadilla", "quesadillas",
                               "crepe", "crepes", "feteer", "fiteer", "pancake", "pancakes", "waffle", "waffles", "hot dog",
                               "doner", "donner"])
_DISH_STEW_STYLE_RX = _rx(["stew", "stews", "tagine", "tajine", "curry", "curries", "casserole", "casseroles", "goulash",
                           "korma", "masala", "karahi", "handi", "vindaloo", "daal", "dal", "dhal", "molokhia", "mulukhiyah",
                           "moussaka", "musaka", "stroganoff", "gumbo", "chili", "chilli"])
_DISH_GRILL_STYLE_RX = _rx(["grill", "grilled", "bbq", "barbecue", "barbecued", "kebab", "kabab", "kofta", "kefta",
                            "tikka", "tawook", "taouk", "steak", "chops", "chop", "souvlaki", "satay", "roast", "roasted",
                            "baked", "broiled"])
_DISH_BREAKFAST_STYLE_RX = _rx(["breakfast", "foul", "fool", "medames", "falafel", "shakshuka", "shakshouka",
                                 "omelet", "omelets", "omelette", "omelettes", "frittata", "manakish", "manaqish",
                                 "msabbaha", "musabbaha"])
_ROLE_CARB_BREAD_RX = _rx(["bread", "breads", "toast", "pita", "pitta", "flatbread", "bun", "buns", "roll", "rolls",
                           "bagel", "bagels", "croissant", "croissants", "tortilla", "tortillas", "naan", "roti", "chapati",
                           "baguette", "brioche", "ciabatta", "focaccia", "matzo", "matzah", "cornbread", "rusk", "rusks",
                           "pancake", "pancakes", "waffle", "waffles"])
_ROLE_CARB_RICE_RX = _rx(["rice", "brown rice", "white rice", "basmati", "jasmine rice", "wild rice", "sushi rice"])
_ROLE_CARB_PASTA_RX = _rx(["pasta", "spaghetti", "macaroni", "noodle", "noodles", "penne", "linguine", "fettuccine",
                           "tagliatelle", "ravioli", "tortellini", "gnocchi", "vermicelli", "orzo", "farfalle", "fusilli",
                           "rigatoni", "lasagna", "lasagne"])
_ROLE_CARB_POTATO_RX = _rx(["potato", "potatoes", "sweet potato", "sweet potatoes", "yam", "yams"])
_ROLE_CARB_OATS_RX = _rx(["oat", "oats", "oatmeal", "porridge"])
_ROLE_CARB_CEREAL_RX = _rx(["cereal", "cereals", "granola", "muesli", "cornflakes", "corn flakes"])
_ROLE_DAIRY_MILK_RX = _rx(["milk", "buttermilk"])
_ROLE_DAIRY_YOGURT_RX = _rx(["yogurt", "yoghurt", "labneh", "labne", "kefir", "curd", "curds", "raita", "tzatziki", "lassi"])
_ROLE_DAIRY_CHEESE_RX = _rx(["cheese", "cheeses", "paneer", "halloumi", "cottage", "mozzarella", "cheddar", "feta",
                             "parmesan", "ricotta", "mascarpone", "gouda", "edam", "brie", "camembert", "swiss", "emmental",
                             "gruyere", "pecorino", "provolone", "manchego"])
_ROLE_DAIRY_CREAM_RX = _rx(["cream", "creams", "butter", "ghee", "mascarpone"])
_ROLE_FAT_TAHINI_RX = _rx(["tahini", "tahina", "sesame butter", "sesame paste"])
_ROLE_FAT_OLIVES_RX = _rx(["olive", "olives"])
_ROLE_FAT_AVOCADO_RX = _rx(["avocado", "avocados"])
_ROLE_FAT_SEEDS_RX = _rx(["seed", "seeds", "sunflower", "pumpkin seed", "pumpkin seeds", "sesame", "chia", "flax", "flaxseed",
                          "hemp seed", "poppy seed"])
_ROLE_FAT_NUTS_RX = _rx(["nut", "nuts", "almond", "almonds", "walnut", "walnuts", "pecan", "pecans", "cashew", "cashews",
                         "pistachio", "pistachios", "hazelnut", "hazelnuts", "macadamia", "macadamias", "peanut", "peanuts",
                         "groundnut", "groundnuts", "brazil nut", "brazil nuts", "pine nut", "pine nuts", "chestnut",
                         "chestnuts", "nut butter", "almond butter", "peanut butter", "cashew butter", "mixed nuts"])


# ---------- تصنيف الخضار كطبق جانبي (سلطة/مطبوخ) مقابل خضار عطرية للتحضير فقط ----------
_SIDE_SALAD_RX = _rx(["cucumber", "cucumbers", "tomato", "tomatoes", "lettuce", "radish", "radishes", "carrot",
                      "carrots", "cabbage", "celery", "watercress", "rocket", "arugula", "endive", "radicchio",
                      "cherry tomato", "cherry tomatoes", "beet", "beets", "beetroot"])
_SIDE_COOKED_RX = _rx(["spinach", "zucchini", "courgette", "eggplant", "aubergine", "broccoli", "cauliflower",
                       "mushroom", "mushrooms", "okra", "green bean", "green beans", "peas", "squash", "pumpkin",
                       "asparagus", "artichoke", "artichokes", "leek", "leeks", "turnip", "turnips", "kale", "chard",
                       "taro", "corn", "sweetcorn", "parsnip", "swede", "fennel", "kohlrabi", "celeriac", "rutabaga",
                       "daikon", "lotus root", "hearts of palm", "palm hearts", "bamboo shoots", "bean sprouts",
                       "broccoli raab", "rapini", "broccolini", "water chestnut", "jute mallow", "molokhia", "mulukhiyah",
                       "vegetable", "vegetables", "mixed vegetables", "steamed vegetables", "grilled vegetables",
                       "roasted vegetables", "sauteed vegetables", "sautéed vegetables", "stewed vegetables",
                       "bok choy", "pak choi"])


def derive_side_role(en: str) -> str:
    """'salad' أو 'cooked' للخضار الصالحة كطبق جانبي، و'aromatic' للفلفل الرومي/الحار والتوابل الطازجة."""
    if _SIDE_SALAD_RX.search(en):
        return "salad"
    if _SIDE_COOKED_RX.search(en):
        return "cooked"
    return "aromatic"


def derive_meal_role(f: dict, plan_group: str) -> str:
    en = (f.get("en") or "").lower()
    if plan_group == "protein":
        if _ROLE_EGG_RX.search(en):
            return "egg"
        if _ROLE_LEGUME_RX.search(en):
            return "legume"
        if _ROLE_FISH_RX.search(en):
            return "fish"
        if _ROLE_SEAFOOD_RX.search(en):
            return "seafood"
        if _ROLE_POULTRY_RX.search(en):
            return "poultry"
        if _ROLE_RED_MEAT_RX.search(en):
            return "red_meat"
        return "other_protein"
    if plan_group == "dish":
        if _ROLE_POULTRY_RX.search(en):
            return "poultry"
        if _ROLE_RED_MEAT_RX.search(en):
            return "red_meat"
        if _ROLE_FISH_RX.search(en):
            return "fish"
        if _ROLE_SEAFOOD_RX.search(en):
            return "seafood"
        if _ROLE_EGG_RX.search(en):
            return "egg"
        if _ROLE_LEGUME_RX.search(en):
            return "legume"
        if _ROLE_DAIRY_CHEESE_RX.search(en):
            return "cheese"
        if _VEG_ROLE_RX.search(en):
            return "vegetable"
        return "mixed"
    if plan_group == "carb":
        if _ROLE_CARB_BREAD_RX.search(en):
            return "bread"
        if _ROLE_CARB_PASTA_RX.search(en):
            return "pasta"
        if _ROLE_CARB_RICE_RX.search(en):
            return "rice"
        if _ROLE_CARB_POTATO_RX.search(en):
            return "potato"
        if _ROLE_CARB_OATS_RX.search(en):
            return "oats"
        if _ROLE_CARB_CEREAL_RX.search(en):
            return "cereal"
        return "grains"
    if plan_group == "dairy":
        if _ROLE_DAIRY_CHEESE_RX.search(en):
            return "cheese"
        if _ROLE_DAIRY_YOGURT_RX.search(en):
            return "yogurt"
        if _ROLE_DAIRY_MILK_RX.search(en):
            return "milk"
        if _ROLE_DAIRY_CREAM_RX.search(en):
            return "cream"
        return "other_dairy"
    if plan_group == "fat":
        if _ROLE_FAT_TAHINI_RX.search(en):
            return "tahini"
        if _ROLE_FAT_OLIVES_RX.search(en):
            return "olives"
        if _ROLE_FAT_AVOCADO_RX.search(en):
            return "avocado"
        if _ROLE_FAT_NUTS_RX.search(en):
            return "nuts"
        if _ROLE_FAT_SEEDS_RX.search(en):
            return "seeds"
        return "seeds"
    if plan_group in ("vegetable", "fruit", "snack"):
        return plan_group
    return "other"


def derive_dish_style(en: str) -> str:
    if _DISH_SOUP_STYLE_RX.search(en):
        return "soup"
    if _DISH_SALAD_STYLE_RX.search(en):
        return "salad"
    if _DISH_BREAKFAST_STYLE_RX.search(en):
        return "breakfast_dish"
    if _DISH_SANDWICH_STYLE_RX.search(en):
        return "sandwich"
    if _DISH_RICE_STYLE_RX.search(en):
        return "rice_dish"
    if _DISH_PASTA_STYLE_RX.search(en):
        return "pasta_dish"
    if _DISH_STEW_STYLE_RX.search(en):
        return "stew"
    if _DISH_GRILL_STYLE_RX.search(en):
        return "grill_dish"
    return "other"


def derive_serving_name(f: dict, plan_group: str) -> str:
    en = (f.get("en") or "").lower()
    serv = float(f.get("serv") or 100.0)
    if plan_group == "protein":
        if "egg" in en:
            return "بيضة"
        if _rx(["chicken", "beef", "lamb", "mutton", "veal", "turkey", "steak", "meat", "fish", "salmon", "tuna", "sardine",
                "mackerel", "cod", "haddock", "tilapia", "trout", "halibut", "snapper", "shrimp", "prawn", "liver",
                "tofu", "tempeh"]).search(en):
            return "قطعة" if serv <= 180 else "حصة"
        if _rx(["lentil", "lentils", "chickpea", "chickpeas", "bean", "beans", "peas", "fava", "hummus"]).search(en):
            return "كوب" if serv >= 120 else "ملعقة كبيرة"
        return "حصة"
    if plan_group == "carb":
        if _rx(["bread", "toast", "rusk", "rusks"]).search(en):
            return "شريحة" if serv <= 60 else "قطعة"
        if _rx(["bagel", "bun", "buns", "roll", "rolls", "croissant", "muffin", "pancake", "pancakes", "waffle", "waffles",
                "tortilla", "potato", "potatoes", "yam"]).search(en):
            return "قطعة" if serv <= 120 else "حبة"
        if _rx(["rice", "oats", "oatmeal", "quinoa", "bulgur", "couscous", "barley", "cereal", "granola", "cornmeal",
                "polenta"]).search(en):
            return "كوب" if serv >= 80 else "ملعقة كبيرة"
        if _rx(["pasta", "spaghetti", "macaroni", "noodle", "noodles", "vermicelli"]).search(en):
            return "طبق" if serv >= 150 else "كوب"
        return "حصة"
    if plan_group == "vegetable":
        return "حصة"
    if plan_group == "fruit":
        return "ثمرة" if _SINGLE_FRUIT_RX.search(en) and serv >= 40 else "حصة"
    if plan_group == "dairy":
        if _rx(["milk", "yogurt", "yoghurt", "labneh", "labne", "kefir", "buttermilk", "curd", "lassi"]).search(en):
            return "كوب" if serv >= 120 else "حصة"
        if _rx(["cheese", "cheeses", "paneer", "halloumi"]).search(en):
            return "شريحة" if serv <= 40 else "قطعة"
        if _rx(["butter", "ghee", "cream", "mascarpone", "ricotta"]).search(en):
            return "ملعقة كبيرة" if serv >= 10 else "ملعقة صغيرة"
        return "حصة"
    if plan_group == "fat":
        if _rx(["oil"]).search(en):
            return "ملعقة صغيرة"
        if _rx(["butter", "ghee", "tahini", "tahina", "peanut butter", "almond butter", "nut butter", "pesto"]).search(en):
            return "ملعقة كبيرة"
        if "avocado" in en:
            return "حبة" if serv >= 120 else "حصة"
        if _NUT_RX.search(en):
            return "حفنة" if serv >= 25 else "ملعقة كبيرة"
        if _rx(["olive", "olives"]).search(en):
            return "حفنة" if serv >= 30 else "ملعقة كبيرة"
        return "حصة"
    if plan_group == "dish":
        return "طبق" if serv >= 150 else "حصة"
    if plan_group == "snack":
        return "كوب" if serv >= 100 and _rx(["popcorn", "trail mix", "cereal", "granola"]).search(en) else "حصة"
    if plan_group == "dessert":
        return "حصة"
    if plan_group == "drink":
        return "كوب" if serv <= 350 else "حصة"
    if plan_group == "spice":
        return "ملعقة صغيرة"
    return "حصة"


# ---------- أهلية الخطة ----------
_FRIED_RX = _rx(["fried", "deep-fried", "deep fried", "fries", "french fries", "chips", "crisps", "tempura", "breaded",
                 "battered", "fritter", "fritters", "bhaji", "pakora", "samosa", "sambosa", "nugget", "nuggets", "tenders",
                 "fish fingers", "fish sticks", "corn dog", "corn dogs"])
_PROCESSED_MEAT_RX = _rx(["sausage", "sausages", "bacon", "ham", "hot dog", "hot dogs", "salami", "pepperoni",
                          "luncheon", "corned beef", "pastrami", "prosciutto", "chorizo", "pork rinds", "spam", "bologna"])
_SUGARY_RX = re.compile(
    r"(?<![a-z])(?:sugar|sugars|sweetened|sweet|honey|syrup|molasses|jam|jelly|marmalade|preserve|preserves|chocolate|"
    r"candy|candies|caramel|frosting|frosted|icing|glaze|glazed|dessert|pudding|cake|cakes|cookie|cookies|biscuit|biscuits|"
    r"pastry|pastries|pie|pies|tart|tarts|doughnut|doughnuts|donut|donuts|muffin|muffins|brownie|brownies|cheesecake|tiramisu|"
    r"baklava|kunafa|basbousa|halva|ice cream|sorbet|gelato|soda|cola|soft drink|juice|juices|nectar|lemonade|milkshake|"
    r"smoothie|condensed milk|sweetened condensed)(?![a-z])"
)
_SALTY_RX = _rx(["salted", "salt", "soy sauce", "miso", "bacon", "ham", "sausage", "sausages", "pickled", "pickle",
                 "pickles", "cured", "smoked", "bouillon", "stock", "broth", "gravy", "ketchup", "mustard", "mayonnaise",
                 "dressing", "marinade", "marinated", "tamari", "fish sauce", "anchovy", "anchovies", "capers",
                 "sauerkraut", "kimchi", "pretzel", "pretzels", "chips", "crisps", "cracker", "crackers", "olives", "olive",
                 "feta", "halloumi", "parmesan", "pecorino", "prosciutto", "pastrami", "corned beef", "instant", "ramen",
                 "bouillon cube", "stock cube", "seasoning mix", "soup mix", "gravy mix", "dressing mix"])
_BABY_RX = _rx(["babyfood", "baby food", "baby formula", "infant formula", "infant cereal", "toddler", "infant", "baby"])
_EXOTIC_RX = _rx(["alaska native", "navajo", "apache", "hopi", "sioux", "cherokee", "pueblo", "sea lion", "walrus", "whale",
                  "seal", "bear", "caribou", "reindeer", "elk", "beaver", "moose", "opossum", "squirrel", "raccoon", "dog",
                  "cat", "horse", "insect", "cricket", "grasshopper", "mealworm", "silkworm", "scorpion", "snake", "turtle",
                  "alligator", "frog", "escargot", "snail", "snails", "ascidians", "chiton", "mashu", "sourdock",
                  "lambsquarters", "agave", "sea cucumber", "jellyfish", "seaweed", "agar", "carrageenan", "irish moss",
                  "spirulina", "chlorella", "soapberry", "dattock", "mombin", "mammy-apple", "mamey", "sapodilla", "sapote",
                  "feijoa", "physalis", "ackee", "cherimoya", "soursop", "rose apple", "rose-apple", "rose apples",
                  "rose-apples", "cloudberry", "cloudberries", "huckleberry", "huckleberries", "lingonberry", "lingonberries",
                  "elderberry", "elderberries", "crocodile", "crocodiles", "human", "african fan palm", "game meat",
                  "wild game", "rabbit", "rabbits", "hare", "hares", "cashew apple"])
_OFFAL_RX = _rx(["brain", "brains", "kidney", "kidneys", "tripe", "heart", "hearts", "lung", "lungs", "spleen",
                 "pancreas", "stomach", "intestine", "intestines", "tongue", "feet", "foot", "head", "neck", "testis",
                 "testes", "gizzard", "gizzards", "liver", "livers", "blood", "bone marrow", "tail", "ears", "snout",
                 "cheek", "cheeks", "udders", "sweetbread"])
_NON_MEAL_RX = _rx(["flour", "starch", "cornstarch", "corn starch", "baking powder", "baking soda", "yeast", "gelatin",
                    "vanilla extract", "extract", "food coloring", "coloring", "sweetener", "sweeteners", "aspartame",
                    "saccharin", "sucralose", "lecithin", "monosodium", "msg", "cream of tartar", "rennet", "pectin",
                    "xanthan", "guar gum", "protein powder", "whey protein", "protein supplement", "meal replacement",
                    "stock", "broth", "bouillon", "grape leaves", "vine leaves", "dough", "wrappers", "wrapper",
                    "egg roll wrappers", "wonton wrappers", "spring roll wrappers", "fat spread", "margarine", "shortening",
                    "vegetable spread", "yeast extract", "imitation", "substitute", "artificial", "flavored", "flavoured",
                    "toppings", "topping", "fruit butter", "fruit butters", "fruit spread", "fruit spreads", "powder",
                    "peel", "zest", "rind", "chutney", "chutneys", "relish", "relishes", "cranberry sauce"])
_BRAND_UPPER_ALLOWED = {"OLIVE", "BBQ", "BREAD", "RICE", "MILK", "EGG", "EGGS", "FISH", "CORN", "OATS", "WHEAT",
                        "SUGAR", "SALT", "WATER", "TEA", "COFFEE", "SOUP", "SAUCE", "BUTTER", "CHEESE", "ORANGE",
                        "APPLE", "BANANA", "TOMATO", "CHICKEN", "BEEF", "LAMB", "POTATO", "POTATOES", "HONEY"}
_FAST_FOOD_RX = _rx(["restaurant", "restaurants", "fast food", "fast foods", "takeaway", "takeaway outlet", "kfc",
                     "mcdonald", "mcdonalds", "burger king", "wendy", "wendys", "taco bell", "pizza hut", "domino",
                     "dominos", "subway", "applebee", "applebees", "kellogg", "kelloggs", "general mills", "kraft",
                     "nestle", "campbell", "campbells", "heinz", "lean pockets", "hot pockets", "silk", "quaker",
                     "cheerios", "special k", "pop tarts", "pop-tarts", "oreo", "snickers", "m&m", "kinder", "twix",
                     "kit kat", "pringles", "doritos", "lay's", "lays", "coca-cola", "pepsi", "fanta", "sprite",
                     "malt-o-meal", "malt o meal", "tennis bread"])
_HARAM_RX = _rx(["pork", "ham", "bacon", "lard", "chorizo", "prosciutto", "pepperoni", "salami", "wine", "red wine",
                 "white wine", "cooking wine", "beer", "ale", "lager", "stout", "rum", "vodka", "whisky", "whiskey",
                 "brandy", "cognac", "liqueur", "gin", "tequila", "champagne", "prosecco", "sake", "mirin", "cocktail",
                 "cocktails", "cider", "hard cider"])
_RAW_UNSAFE_PROTEIN_RX = _rx(["chicken", "beef", "lamb", "mutton", "veal", "turkey", "duck", "pork", "meat", "fish", "tuna",
                               "salmon", "sardine", "mackerel", "shrimp", "prawn", "egg", "eggs", "liver", "steak", "mince",
                               "sausage", "bacon", "ham", "squid", "octopus", "crab", "lobster", "mussel", "clam", "oyster",
                               "lentil", "lentils", "bean", "beans", "chickpea", "chickpeas", "pea", "peas", "soybean",
                               "soybeans", "tofu"])
_HEALTHY_SNACK_RX = _rx(["granola", "granola bar", "granola bars", "protein bar", "protein bars", "cereal bar", "cereal bars",
                         "trail mix", "popcorn", "rice cake", "rice cakes", "whole grain", "oat bar", "oat bars",
                         "fruit bar", "fruit bars", "date bar", "date bars", "nut bar", "nut bars", "seed bar", "seed bars"])
_FAMILIAR_FAT_RX = _rx(["almond", "almonds", "walnut", "walnuts", "pecan", "pecans", "cashew", "cashews", "pistachio",
                        "pistachios", "hazelnut", "hazelnuts", "macadamia", "macadamias", "peanut", "peanuts",
                        "sunflower", "sunflower seed", "sunflower seeds", "pumpkin seed", "pumpkin seeds", "sesame",
                        "sesame seeds", "tahini", "tahina", "olive", "olives", "avocado", "avocados", "chia", "chia seeds",
                        "flax", "flaxseed", "flaxseeds", "flax seed", "flax seeds", "pine nut", "pine nuts", "brazil nut",
                        "brazil nuts", "chestnut", "chestnuts", "almond butter", "peanut butter", "mixed nuts", "trail mix",
                        "hemp seed", "hemp seeds", "poppy seed", "poppy seeds", "nuts and raisins", "walnuts and raisins"])


_CORE_LOCAL_SOURCES = {"curated_core", "curated_common", "saudi_fct_2026", "kaggle_egyptian"}
# أطعمة أساسية مألوفة من قواعد USDA/CoFID/AFCD/WAFCT — تُبقي الخطة عملية ومفهومة للمستخدم
_COMMON_CORE_RX = {
    "protein": _rx(["chicken", "beef", "lamb", "mutton", "veal", "turkey", "tuna", "salmon", "sardine", "sardines",
                    "mackerel", "cod", "tilapia", "trout", "shrimp", "prawn", "prawns", "crab", "anchovy", "herring",
                    "halibut", "snapper", "sea bass", "catfish", "egg", "eggs", "tofu", "tempeh", "lentil", "lentils",
                    "chickpea", "chickpeas", "beans", "bean", "fava beans", "foul", "hummus", "falafel", "liver", "steak",
                    "mince", "meat", "canned tuna", "scallop", "scallops", "mussel", "mussels", "squid"]),
    "carb": _rx(["rice", "bread", "pasta", "spaghetti", "macaroni", "noodle", "noodles", "couscous", "bulgur", "quinoa",
                 "potato", "potatoes", "oats", "oat", "oatmeal", "cereal", "cornmeal", "polenta", "barley", "buckwheat",
                 "millet", "semolina", "vermicelli", "tortilla", "bagel", "croissant", "toast", "bun", "pita", "naan",
                 "roti", "chapati", "freekeh"]),
    "vegetable": _rx(["tomato", "tomatoes", "cucumber", "cucumbers", "carrot", "carrots", "lettuce", "cabbage", "spinach",
                      "zucchini", "courgette", "eggplant", "aubergine", "broccoli", "cauliflower", "mushroom", "mushrooms",
                      "okra", "radish", "radishes", "turnip", "turnips", "beet", "beetroot", "celery", "artichoke",
                      "asparagus", "squash", "pumpkin", "rocket", "arugula", "kale", "fennel", "leek", "leeks", "pepper",
                      "peppers", "capsicum", "jalapeno", "green beans", "peas", "corn", "sweetcorn", "bean sprouts",
                      "molokhia", "mulukhiyah", "taro", "parsnip", "swede", "endive", "bok choy", "water chestnut",
                      "hearts of palm", "rapini", "broccolini", "celeriac", "kohlrabi", "rutabaga", "daikon", "onion",
                      "onions", "garlic", "ginger", "parsley", "coriander", "cilantro", "mint", "dill", "basil", "thyme",
                      "rosemary"]),
    "fruit": _rx(["apple", "apples", "banana", "bananas", "orange", "oranges", "grape", "grapes", "grapefruit", "mango",
                  "mangoes", "strawberry", "strawberries", "blueberry", "blueberries", "raspberry", "raspberries",
                  "blackberry", "blackberries", "peach", "peaches", "pear", "pears",
                  "plum", "plums", "apricot", "apricots", "pomegranate", "melon", "melons", "watermelon", "cantaloupe",
                  "honeydew", "pineapple", "kiwi", "kiwifruit", "fig", "figs", "cherry", "cherries", "papaya", "guava",
                  "dates", "date", "raisins", "raisin", "prunes", "prune", "coconut", "persimmon", "passion fruit",
                  "lychee", "tangerine", "mandarin", "clementine", "cranberry", "cranberries", "currant", "currants",
                  "gooseberry", "mulberry", "pomelo", "quince", "tamarind", "apricot", "nectarine", "plantain",
                  "plantains", "rhubarb", "elderberry", "elderberries", "honeydew", "tangerines", "mandarins",
                  "clementines", "kumquat", "loquat"]),
    "dairy": _rx(["milk", "cheese", "yogurt", "yoghurt", "labneh", "labne", "cream", "butter", "ghee", "kefir", "curd",
                  "whey", "paneer", "ricotta", "mascarpone", "mozzarella", "cheddar", "feta", "feta cheese", "parmesan",
                  "halloumi", "cottage", "gouda", "edam", "brie", "camembert", "swiss", "emmental", "blue cheese"]),
    "fat": _rx(["almond", "almonds", "walnut", "walnuts", "pecan", "pecans", "cashew", "cashews", "pistachio",
                "pistachios", "hazelnut", "hazelnuts", "peanut", "peanuts", "sunflower", "pumpkin seed", "pumpkin seeds",
                "sesame", "tahini", "tahina", "olive", "olives", "avocado", "avocados", "chia", "flax", "flaxseed",
                "pine nut", "pine nuts", "almond butter", "peanut butter", "cashew butter", "mixed nuts", "trail mix",
                "hemp seed", "poppy seed", "coconut"]),
    "snack": _rx(["granola bar", "granola bars", "protein bar", "protein bars", "cereal bar", "cereal bars", "trail mix",
                  "popcorn", "rice cake", "rice cakes", "oat bar", "oat bars", "date bar", "date bars", "fruit bar",
                  "fruit bars", "nut bar", "nut bars", "seed bar", "seed bars"]),
}


def is_plan_eligible(f: dict, plan_group: str) -> tuple[bool, str]:
    en = (f.get("en") or "").lower()
    k = float(f.get("k") or 0.0)
    serv = float(f.get("serv") or 0.0)
    state = (f.get("state") or "").lower()
    src = f.get("src") or ""
    raw_ok = True
    reason = ""
    if src == "openfoodfacts":
        return False, "brand"
    if plan_group in ("spice", "drink", "other", "dessert"):
        return False, "group"
    brand_upper = re.match(r"^([A-Z][A-Z0-9&'.-]{2,})(?:'S)?(?:,|\s)", f.get("en") or "")
    if brand_upper and brand_upper.group(1) not in _BRAND_UPPER_ALLOWED:
        return False, "brand"
    if _FAST_FOOD_RX.search(en):
        return False, "fast_food_brand"
    if _HARAM_RX.search(en):
        return False, "pork_alcohol"
    if "false sesame" in en:
        return False, "exotic"
    if k < 5.0:
        return False, "zero_kcal"
    if serv < 15.0:
        return False, "tiny_serving"
    if _BABY_RX.search(en):
        return False, "baby"
    if _EXOTIC_RX.search(en):
        return False, "exotic"
    if _OFFAL_RX.search(en):
        return False, "offal"
    if _NON_MEAL_RX.search(en):
        return False, "non_meal"
    if _FRIED_RX.search(en) or state == "fried":
        return False, "fried"
    if _PROCESSED_MEAT_RX.search(en):
        return False, "processed_meat"
    if plan_group == "snack":
        if not _HEALTHY_SNACK_RX.search(en):
            return False, "snack"
        if float(f.get("na") or 0.0) > 300 or float(f.get("f") or 0.0) > 20 or float(f.get("p") or 0.0) < 5:
            return False, "snack"
    if plan_group == "vegetable" and _rx(["pickle", "pickles", "pickled", "sauerkraut", "kimchi"]).search(en):
        return False, "pickled"
    is_raw = state == "raw" or bool(re.search(r"\braw\b", en))
    if is_raw and plan_group in ("carb", "dish"):
        return False, "raw"
    if is_raw and plan_group == "protein" and _RAW_UNSAFE_PROTEIN_RX.search(en):
        return False, "raw"
    if plan_group == "protein" and _SUGARY_RX.search(en):
        return False, "sugary"
    if plan_group in ("carb", "fruit", "dairy") and _SUGARY_RX.search(en):
        return False, "sugary"
    if plan_group == "dish" and ("rice with milk" in en or "vermicelli with milk" in en):
        return False, "sweet_dish"
    if plan_group == "fruit":
        if _rx(["peel", "peels", "zest", "rind", "leaves", "leaf", "juice", "juices", "powder", "extract"]).search(en):
            return False, "fruit_part"
    if plan_group == "fat":
        if re.search(r"\boils?\b", en) and "oil roasted" not in en and "oil-roasted" not in en:
            return False, "fat_oil"
        if not _FAMILIAR_FAT_RX.search(en):
            return False, "fat_non_nut"
        if _SUGARY_RX.search(en):
            return False, "fat_sugary"
    # الإبقاء على الأطباق المحلية/المنسّقة وعلى الأطعمة الأساسية المألوفة فقط من القواعد الأجنبية
    # (نطابق الاسم الرئيسي في بداية الوصف الإنجليزي، لا أي كلمة في وصف طويل لوصفة محلية غريبة)
    if src not in _CORE_LOCAL_SOURCES:
        common_rx = _COMMON_CORE_RX.get(plan_group)
        if common_rx is None or not common_rx.search(en[:48]):
            return False, "not_common"
    return True, ""


# ---------- أنواع الوجبات ----------
_BREAKFAST_RX = _rx(["egg", "eggs", "omelet", "omelette", "shakshuka", "shakshouka", "foul", "fool", "medames",
                     "falafel", "oat", "oats", "oatmeal", "porridge", "cereal", "granola", "muesli", "pancake", "pancakes",
                     "waffle", "waffles", "toast", "bagel", "croissant", "manakish", "manaqish", "labneh", "labne", "yogurt",
                     "yoghurt", "kefir", "milk", "cheese", "cottage", "cream cheese", "msabbaha", "musabbaha",
                     "breakfast", "hash brown", "bacon", "sausage", "date", "dates", "banana", "apple", "orange", "berry",
                     "berries", "strawberry", "strawberries", "blueberry", "blueberries", "avocado", "honey", "jam"])
_BREAKFAST_CARB_RX = _rx(["oat", "oats", "oatmeal", "porridge", "cereal", "granola", "muesli", "pancake", "pancakes",
                          "waffle", "waffles", "toast", "bread", "bagel", "croissant", "muffin", "bun", "english muffin",
                          "breakfast", "pita", "flatbread", "date", "dates"])
_SNACK_DISH_RX = _rx(["hummus", "hommus", "mutabbal", "baba ghanoush", "baba ghanouj", "falafel", "tabbouleh", "tabouleh",
                      "fattoush", "salad", "soup", "yogurt", "labneh", "tzatziki", "raita", "dip", "stuffed grape leaves",
                      "dolma", "sambosa", "samosa", "spring roll", "spring rolls"])
_RAW_VEG_SNACK_RX = _rx(["carrot", "carrots", "cucumber", "cucumbers", "celery", "cherry tomato", "cherry tomatoes",
                         "pepper", "peppers", "radish", "radishes", "lettuce"])
_LUNCH_DINNER_FAT_RX = _rx(["avocado", "olive", "olives", "tahini", "tahina", "peanut butter", "almond butter",
                            "nut butter", "pesto", "sesame"])


def derive_meal_types(f: dict, plan_group: str) -> list[str]:
    en = (f.get("en") or "").lower()
    types: list[str] = []
    breakfast = bool(_BREAKFAST_RX.search(en))
    if plan_group == "protein":
        if breakfast:
            types.append("breakfast")
        # البروتين الصلب يصلح لغداء وعشاء، والبيض/الفول/الفلافل تصلح للفطور أيضاً
        types.extend(["lunch", "dinner"])
    elif plan_group == "dish":
        if breakfast:
            types.append("breakfast")
        if not _rx(["pancake", "pancakes", "waffle", "waffles", "porridge", "oatmeal", "cereal", "granola", "toast"]).search(en):
            types.extend(["lunch", "dinner"])
        if _SNACK_DISH_RX.search(en):
            types.append("snack")
        if not types:
            types.append("breakfast")
    elif plan_group == "carb":
        if _BREAKFAST_CARB_RX.search(en):
            types.append("breakfast")
        types.extend(["lunch", "dinner"])
        if _rx(["cracker", "crackers", "rice cake", "rice cakes"]).search(en):
            types.append("snack")
    elif plan_group == "vegetable":
        types.extend(["lunch", "dinner"])
        if _RAW_VEG_SNACK_RX.search(en):
            types.append("snack")
    elif plan_group == "fruit":
        types.extend(["breakfast", "snack"])
        if _rx(["lemon", "lemons", "lime", "limes", "avocado"]).search(en):
            types.extend(["lunch", "dinner"])
    elif plan_group == "dairy":
        if _rx(["cream", "creams", "butter", "ghee", "mascarpone"]).search(en) and not _rx(["cream cheese", "ice cream"]).search(en):
            # الكريمة/الزبدة/السمنة تُستخدم في الطهي لا كوجبة فطور أو سناك
            types.extend(["lunch", "dinner"])
        else:
            types.extend(["breakfast", "snack"])
            if _rx(["cheese", "cheeses", "paneer", "halloumi"]).search(en):
                types.extend(["lunch", "dinner"])
    elif plan_group == "fat":
        types.append("snack")
        if not _LUNCH_DINNER_FAT_RX.search(en):
            types.append("breakfast")
        else:
            types.extend(["breakfast", "lunch", "dinner"])
    elif plan_group == "snack":
        types.extend(["snack", "breakfast"])
    elif plan_group == "dessert":
        types.append("snack")
    elif plan_group == "drink":
        types.extend(["breakfast", "snack"])
    else:
        types.append("snack")
    order = {"breakfast": 0, "lunch": 1, "dinner": 2, "snack": 3}
    return sorted(set(types), key=lambda x: order.get(x, 9))


# ---------- وسوم الحالات الصحية (قواعد محافظة) ----------
_LOW_FODMAP_BAD_RX = re.compile(
    r"(?<![a-z])(?:onion|onions|garlic|shallot|shallots|leek|leeks|wheat|bread|breads|pasta|couscous|barley|rye|apple|apples|"
    r"pear|pears|mango|mangoes|watermelon|peach|peaches|plum|plums|cherry|cherries|apricot|apricots|prune|prunes|date|dates|"
    r"fig|figs|raisin|raisins|dried|honey|mushroom|mushrooms|cauliflower|cabbage|brussels|asparagus|artichoke|chicory|"
    r"cashew|cashews|pistachio|pistachios|kidney bean|kidney beans|black bean|black beans|lentil|lentils|chickpea|chickpeas|"
    r"hummus|hommus|falafel|bean|beans|soybean|soybeans|yogurt|yoghurt|milk|cream|ricotta|cottage|ice cream|custard|"
    r"sorbitol|xylitol|mannitol|fructose|corn syrup|agave|molasses|sugar|sugars|sweetened|sweet|sweets|jam|jelly|chocolate|"
    r"candy|candies|cake|cakes|cookie|cookies|biscuit|biscuits|pastry|pastries|pie|pies|tart|tarts|doughnut|doughnuts|donut|"
    r"donuts|muffin|muffins|brownie|brownies|soda|cola|juice|juices|nectar|lemonade|smoothie|milkshake|wine|beer|liquor|"
    r"vodka|whisky|whiskey|rum|peas|pea|sugar snap|snow peas|beans|molasses)(?![a-z])"
)
_LOW_FODMAP_CARB_RX = _rx(["rice", "rice noodle", "rice noodles", "rice cake", "rice cakes", "potato", "potatoes", "oat",
                           "oats", "oatmeal", "quinoa", "cornmeal", "polenta", "tapioca", "gluten-free", "gluten free",
                           "rice vermicelli", "vermicelli", "corn tortilla", "tortilla"])
_LOW_FODMAP_VEG_RX = _rx(["carrot", "carrots", "cucumber", "cucumbers", "tomato", "tomatoes", "cherry tomato",
                          "cherry tomatoes", "zucchini", "courgette", "eggplant", "aubergine", "bell pepper", "red pepper",
                          "green pepper", "yellow pepper", "capsicum", "spinach", "lettuce", "rocket", "arugula", "bok choy",
                          "pak choi", "green bean", "green beans", "pumpkin", "squash", "radish", "radishes", "parsnip",
                          "swede", "turnip", "kale", "chard", "watercress", "olive", "olives", "bean sprouts",
                          "bamboo shoots", "chives", "ginger", "potato", "potatoes"])
_LOW_FODMAP_FRUIT_RX = _rx(["banana", "bananas", "orange", "oranges", "mandarin", "mandarins", "tangerine", "tangerines",
                            "clementine", "clementines", "grape", "grapes", "kiwi", "kiwifruit", "strawberry", "strawberries",
                            "blueberry", "blueberries", "raspberry", "raspberries", "melon", "cantaloupe", "honeydew",
                            "pineapple", "lemon", "lemons", "lime", "limes", "passion fruit", "rhubarb"])
_LOW_FODMAP_HARD_CHEESE_RX = _rx(["cheddar", "parmesan", "swiss", "gruyere", "edam", "gouda", "mozzarella", "feta", "brie",
                                  "camembert", "blue cheese", "hard cheese", "provolone", "pecorino", "manchego",
                                  "emmental", "jarlsberg"])
_WHOLE_GRAIN_RX = _rx(["whole grain", "whole grains", "whole-grain", "wholegrain", "whole wheat", "whole-wheat", "wholemeal",
                       "whole meal", "brown rice", "oat", "oats", "oatmeal", "barley", "quinoa", "bulgur", "bulghur",
                       "freekeh", "freeka", "rye", "buckwheat", "millet", "bran", "wild rice", "farro", "spelt", "amaranth",
                       "teff", "whole corn", "whole-grain", "wholemeal"])
_NON_VEGETABLE_STARCHY_RX = _rx(["potato", "potatoes", "sweet potato", "sweet potatoes", "yam", "yams", "corn", "sweetcorn",
                                 "peas", "green peas", "plantain", "plantains", "taro", "cassava"])
_WEAK_ALCOHOL_RX = _rx(["wine", "beer", "liquor", "vodka", "whisky", "whiskey", "rum", "brandy", "liqueur", "cocktail",
                        "cocktails", "cider"])


def _is_sugary(f: dict, en: str) -> bool:
    if "sugar snap" in en or "sugar apple" in en:
        return False
    return bool(_SUGARY_RX.search(en))


def derive_health_tags(f: dict, plan_group: str, eligible: bool) -> list[str]:
    if not eligible:
        return []
    en = (f.get("en") or "").lower()
    k = float(f.get("k") or 0.0)
    p = float(f.get("p") or 0.0)
    c = float(f.get("c") or 0.0)
    fat = float(f.get("f") or 0.0)
    fb = float(f.get("fb") or 0.0)
    na = float(f.get("na") or 0.0)
    src = f.get("src") or ""
    state = (f.get("state") or "").lower()
    sugary = _is_sugary(f, en)
    fried = bool(_FRIED_RX.search(en)) or state == "fried"
    processed = bool(_PROCESSED_MEAT_RX.search(en))
    alcoholic = bool(_WEAK_ALCOHOL_RX.search(en))
    legume = bool(_rx(["lentil", "lentils", "chickpea", "chickpeas", "garbanzo", "bean", "beans", "fava", "broad bean",
                       "broad beans", "peas", "split peas", "hummus", "hommus", "falafel", "foul", "fool", "ful", "tofu",
                       "tempeh", "edamame", "soybean", "soybeans", "lupin"]).search(en))
    whole = bool(_WHOLE_GRAIN_RX.search(en)) or ("rice" in en and "brown" in en) or ("oats" in en)
    tags: set[str] = set()

    # 1) لطيف على القولون (lowFodmap): قائمة محافظة صريحة + استبعاد مسببات FODMAP المعروفة
    if not sugary and not fried and not processed and not alcoholic:
        fod_bad = bool(_LOW_FODMAP_BAD_RX.search(en))
        lactose_free = "lactose-free" in en or "lactose free" in en or "lactose reduced" in en
        if fod_bad and not (plan_group == "dairy" and lactose_free):
            pass
        elif plan_group == "protein":
            if not legume and not _rx(["processed", "nugget", "nuggets", "patty", "patties", "burger"]).search(en):
                tags.add("lowFodmap")
        elif plan_group == "carb":
            if _LOW_FODMAP_CARB_RX.search(en) and not _rx(["wheat", "barley", "rye", "bread", "pasta", "couscous"]).search(en):
                tags.add("lowFodmap")
        elif plan_group == "vegetable":
            if _LOW_FODMAP_VEG_RX.search(en) and not _NON_VEGETABLE_STARCHY_RX.search(en):
                tags.add("lowFodmap")
        elif plan_group == "fruit":
            if _LOW_FODMAP_FRUIT_RX.search(en):
                tags.add("lowFodmap")
        elif plan_group == "dairy":
            if _LOW_FODMAP_HARD_CHEESE_RX.search(en) or lactose_free or _rx(["butter"]).search(en):
                tags.add("lowFodmap")
        elif plan_group == "fat":
            if _rx(["seed", "seeds", "sunflower", "pumpkin", "sesame", "tahini", "tahina", "olive", "olives", "avocado",
                    "peanut", "peanuts", "walnut", "walnuts", "pecan", "pecans", "macadamia", "macadamias", "chia", "flax",
                    "pine nut", "pine nuts"]).search(en):
                tags.add("lowFodmap")

    # 2) الكبد الدهني (liverFriendly): نمط غذائي عام قليل الدهون المشبعة/السكريات المضافة وغني بالألياف/البروتين
    if not sugary and not fried and not processed and not alcoholic and plan_group not in ("dessert", "drink", "snack"):
        liver_ok = False
        if plan_group == "protein":
            liver_ok = fat <= 16.0 and k <= 350.0 and p >= 8.0
        elif plan_group == "dish":
            liver_ok = fat <= 15.0 and k <= 350.0 and (p >= 8.0 or fb >= 2.5)
            if _rx(["cream", "creamy", "alfredo", "carbonara", "cheese sauce", "butter", "ghee", "coconut milk",
                    "deep", "biryani", "kabsa", "mandi", "maqluba", "fried", "stuffed", "moussaka", "lasagna", "lasagne",
                    "pizza", "burger", "sandwich", "shawarma", "gyro", "kebab"]).search(en):
                liver_ok = False
        elif plan_group == "carb":
            liver_ok = (whole or (fb >= 2.5 and not _rx(["white bread", "white rice", "white pasta", "refined"]).search(en))) and k <= 350.0
        elif plan_group == "vegetable":
            liver_ok = fat <= 5.0
        elif plan_group == "fruit":
            liver_ok = (fb >= 1.0 or c <= 15.0) and fat <= 5.0
        elif plan_group == "dairy":
            liver_ok = fat <= 10.0 and k <= 250.0 and not _rx(["cream", "cheese", "butter", "ghee"]).search(en)
            if _rx(["cottage"]).search(en) and fat <= 10.0:
                liver_ok = True
        elif plan_group == "fat":
            liver_ok = bool(_rx(["nut", "nuts", "almond", "almonds", "walnut", "walnuts", "pecan", "pecans", "cashew",
                                 "cashews", "pistachio", "pistachios", "hazelnut", "hazelnuts", "peanut", "peanuts", "seed",
                                 "seeds", "sunflower", "pumpkin", "sesame", "tahini", "tahina", "olive", "olives", "avocado",
                                 "chia", "flax"]).search(en))
            if _rx(["salted", "sugar", "honey", "chocolate", "candied", "fried"]).search(en):
                liver_ok = False
        if liver_ok:
            tags.add("liverFriendly")

    # 3) السكري (diabetesFriendly): ألياف/بروتين أعلى، سكريات مضافة أقل، حبوب كاملة بدل المكررة
    if not sugary and not fried and not processed and not alcoholic and plan_group not in ("dessert", "drink", "snack"):
        dm_ok = False
        if plan_group == "fruit":
            dm_ok = c <= 20.0 and fb >= 0.8 and not _rx(["dried", "canned", "syrup", "juice", "nectar", "sweetened"]).search(en)
        elif plan_group == "vegetable":
            dm_ok = c <= 12.0 and fb >= 1.0
            if _NON_VEGETABLE_STARCHY_RX.search(en):
                dm_ok = False
        elif plan_group == "protein":
            dm_ok = p >= 8.0 and c <= 15.0
            if _rx(["nugget", "nuggets", "patty", "patties", "burger"]).search(en):
                dm_ok = False
        elif plan_group == "dairy":
            dm_ok = c <= 8.0 and fat <= 12.0
            if _rx(["flavored", "flavoured", "sweetened", "cream", "butter", "ghee", "condensed", "evaporated"]).search(en):
                dm_ok = False
        elif plan_group == "carb":
            dm_ok = whole and fb >= 1.5 and c <= 85.0 and k <= 400.0
        elif plan_group == "dish":
            dm_ok = (p >= 10.0 or fb >= 3.0) and c <= 30.0 and fat <= 15.0 and k <= 350.0
            if _rx(["cream", "creamy", "alfredo", "carbonara", "cheese sauce", "coconut milk", "biryani", "kabsa", "mandi",
                    "maqluba", "stuffed", "moussaka", "lasagna", "lasagne", "pizza", "burger", "sandwich", "shawarma",
                    "gyro", "kebab", "sweet", "honey", "sugar", "dessert", "pudding", "noodle", "noodles", "ramen"]).search(en):
                dm_ok = False
        elif plan_group == "fat":
            dm_ok = c <= 20.0 and not _rx(["sweetened", "candied", "chocolate", "honey", "sugar", "glazed", "salted"]).search(en)
            if _rx(["nut", "nuts", "almond", "almonds", "walnut", "walnuts", "pecan", "pecans", "cashew", "cashews",
                    "pistachio", "pistachios", "hazelnut", "hazelnuts", "peanut", "peanuts", "seed", "seeds", "sunflower",
                    "pumpkin", "sesame", "tahini", "tahina", "olive", "olives", "avocado", "chia", "flax"]).search(en):
                dm_ok = True
            # المكسرات المحمصة/المملحة قد تحتوي إضافات؛ نستبعد المملحة فقط أعلاه
            if _rx(["salted", "roasted and salted"]).search(en):
                dm_ok = False
        if dm_ok:
            tags.add("diabetesFriendly")

    # 4) ضغط الدم (lowSodium): قيم صوديوم معروفة ≤ 140 ملغ/100غ، أو فواكه/خضار/مكسرات طبيعية بلا صوديوم معروف
    explicit_no_salt = any(w in en for w in ("no salt added", "without salt", "unsalted", "no added salt", "low sodium",
                                             "low-sodium", "salt free", "salt-free"))
    if not fried and not processed and not alcoholic:
        sodium_ok = False
        if explicit_no_salt:
            sodium_ok = True
        elif na > 140.0:
            sodium_ok = False
        elif _SALTY_RX.search(en):
            sodium_ok = False
        elif na > 0.0:
            sodium_ok = True
        elif na == 0.0:
            # صوديوم غير مُدخل (شائع في CoFID/المصري): نثق فقط بالفئات الطبيعية منخفضة الصوديوم
            if plan_group == "fruit" and not _rx(["canned", "syrup", "sweetened", "dried"]).search(en):
                sodium_ok = True
            elif plan_group == "vegetable" and not _rx(["canned", "pickled", "salted", "olives", "olive"]).search(en):
                sodium_ok = True
            elif plan_group == "fat" and _rx(["nut", "nuts", "almond", "almonds", "walnut", "walnuts", "pecan", "pecans",
                                              "seed", "seeds", "sunflower", "pumpkin", "avocado", "peanut", "peanuts"]).search(en):
                sodium_ok = True
            elif src == "curated_core":
                sodium_ok = True
        if sodium_ok:
            tags.add("lowSodium")

    return sorted(tags)


def enrich_planner_fields(foods: list[dict]) -> None:
    for f in foods:
        plan_group = _derive_plan_group(f)
        f["planGroup"] = plan_group
        f["servingName"] = derive_serving_name(f, plan_group)
        f["priceTier"] = derive_price_tier(f, plan_group)
        f["allergens"] = derive_allergens(f, plan_group)
        eligible, _reason = is_plan_eligible(f, plan_group)
        f["planEligible"] = eligible
        f["mealTypes"] = derive_meal_types(f, plan_group)
        f["healthTags"] = derive_health_tags(f, plan_group, eligible)
        f["mealRole"] = derive_meal_role(f, plan_group)
        if plan_group == "dish":
            f["dishStyle"] = derive_dish_style((f.get("en") or "").lower())
        if plan_group == "vegetable":
            f["sideRole"] = derive_side_role((f.get("en") or "").lower())


SOURCE_PRIORITY = {
    "curated_core": 0, "curated_common": 1, "saudi_fct_2026": 2,
    "usda_fdc": 3, "uk_cofid_2021": 4, "au_afcd_r3": 5,
    "fao_wafct_2019": 6, "kaggle_egyptian": 7, "openfoodfacts": 8,
}


def dedupe_true_duplicates(foods: list[dict]) -> tuple[list[dict], int]:
    """إزالة التكرار الحقيقي فقط: عناصر تتطابق أسماؤها الإنجليزية الكاملة بعد التطبيع.

    تُبقي العنصر الأفضل (curated ← SFDA ← USDA ← CoFID ← ...) وتدمج مرادفات الباقي فيه
    حتى لا تفقد المطابقة. الاختلافات الحقيقية (صدر/فخذ، نيء/مشوي، مصادر بقيم مختلفة
    وأسماء إنجليزية مختلفة) تبقى لأنها ليست تكراراً.
    """
    groups: dict[str, list[dict]] = {}
    for f in foods:
        key = re.sub(r"[^a-z0-9]+", " ", (f.get("en") or "").lower()).strip()
        if not key:
            continue
        groups.setdefault(key, []).append(f)
    out: list[dict] = []
    removed = 0
    for f in foods:
        key = re.sub(r"[^a-z0-9]+", " ", (f.get("en") or "").lower()).strip()
        group = groups.get(key) if key else None
        if not group or len(group) == 1:
            out.append(f)
            continue
        best = min(group, key=lambda x: (SOURCE_PRIORITY.get(x.get("src", ""), 9), x.get("id", "")))
        if f is best:
            merged = list(f.get("al") or [])
            for other in group:
                if other is best:
                    continue
                merged.extend([other.get("en", ""), other.get("ar", "")] + list(other.get("al") or []))
            f["al"] = list(dict.fromkeys(x for x in merged if x))
            out.append(f)
        else:
            removed += 1
    return out, removed


def main():
    allow_missing = "--allow-missing" in sys.argv
    raw = json.loads((WORK / "db_raw.json").read_text(encoding="utf-8"))
    foods = raw["foods"]
    tr_path = WORK / "translations_new.json"
    tr = json.loads(tr_path.read_text(encoding="utf-8")) if tr_path.exists() else {}
    head_map_path = WORK / "heading_map.json"
    head_map = json.loads(head_map_path.read_text(encoding="utf-8")) if head_map_path.exists() else {}
    head_tr_path = WORK / "head_translations.json"
    head_tr = json.loads(head_tr_path.read_text(encoding="utf-8")) if head_tr_path.exists() else {}
    def head_of(name: str) -> str:
        return re.split(r"[,;(\[]", name)[0].replace("*", " ").strip()
    # source manifest metadata (for report)
    missing = 0
    no_arabic = 0
    for f in foods:
        if not f.get("ar"):
            ar = head_map.get(f["en"], "") or head_tr.get(head_of(f["en"]), "") or tr.get(f["en"], "")
            if not ar or not re.search(r"[\u0600-\u06FF]", ar):
                missing += 1
                if allow_missing:
                    ar = "طعام غير مترجم"
                else:
                    ar = "طعام"
            f["ar"] = ar.strip()
        if not re.search(r"[\u0600-\u06FF]", f["ar"]):
            no_arabic += 1
            if f["ar"].isascii():
                f["ar"] = "طعام " + f["ar"]
    if missing and not allow_missing:
        print("ERROR missing translations:", missing, file=sys.stderr)
        sys.exit(2)
    # Curated core entries at the front
    existing_ids = {f["id"] for f in foods}
    curated_items = []
    for (fid, en, ar, k, p, c, fat, fb, na, serv, state, aliases) in CURATED:
        if fid in existing_ids:
            continue
        curated_items.append({
            "id": fid, "en": en, "ar": ar, "cat": "curated", "state": state, "serv": serv,
            "k": k, "p": p, "c": c, "f": fat, "fb": fb, "na": na, "src": "curated_core", "ref": "curated",
            "al": list(dict.fromkeys([en, ar] + aliases)),
        })
    foods_all = curated_items + foods
    fix_translations(foods_all)
    # Extra lookup aliases for common generic English/Arabic names (so e.g. "beans" resolves to
    # the curated baked-beans entry instead of a literal "liquid from stewed beans" USDA row).
    EXTRA_ALIASES = {
        "curated_baked_beans": [
            "beans", "bean", "stewed beans", "beans in tomato sauce", "white beans", "baked bean",
            "فاصوليا", "فاصولياء", "فاصوليا بالصلصة", "فاصوليا بيضاء بالصلصة",
        ],
    }
    for f in foods_all:
        f["cat"] = classify_category(f.get("en", ""), f.get("cat", ""), f.get("src", ""))
        extra = EXTRA_ALIASES.get(f.get("id"))
        if extra:
            f["al"] = list(extra) + list(f.get("al") or [])
        add_arabic_synonyms(f)
    # إزالة التكرار الحقيقي (نفس الاسم الإنجليزي الكامل) مع دمج المرادفات واختيار أفضل مصدر
    foods_all, true_dupes_removed = dedupe_true_duplicates(foods_all)
    # Clean aliases: keep unique non-empty, cap count to keep compact
    for f in foods_all:
        al = []
        seen = set()
        for a in [f.get("en", ""), f.get("ar", "")] + list(f.get("al") or []):
            a = (a or "").strip()
            if not a or len(a) > 64:
                continue
            k = a.lower()
            if k in seen:
                continue
            seen.add(k)
            al.append(a)
        f["al"] = al[:28]
    # إثراء حقول التخطيط والمدرب لكل عنصر (تُشتق قواعد محافظة من الاسم/التصنيف/القيم)
    enrich_planner_fields(foods_all)
    out = {
        "version": 3,
        "generatedAt": "2026-12-22",
        "sources": [
            "USDA FoodData Central SR Legacy & Foundation",
            "UK CoFID 2021 (McCance & Widdowson's)",
            "Australia AFCD Release 3 (FSANZ)",
            "FAO/INFOODS WAFCT 2019",
            "Kaggle Egyptian Food & Drinks (CC0)",
            "SFDA Saudi Food Composition Tables 2026 (extracted recipes)",
            "Open Food Facts (Arabic products subset)",
            "QIWAM curated core foods (hand-checked values)"
        ],
        "counts": {"foods": len(foods_all), "curatedCore": len(curated_items), "trueDuplicatesRemoved": true_dupes_removed,
                   "planEligible": sum(1 for f in foods_all if f.get("planEligible"))},
        "foods": foods_all,
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(out, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print("wrote", OUT, OUT.stat().st_size, "foods", len(foods_all), "curated", len(curated_items),
          "true_dupes_removed", true_dupes_removed, "missing_tr", missing, "non_arabic", no_arabic)

    # ===== model_manifest.json =====
    seg_sha = sha256(SEG_ASSET)
    prev_manifest = {}
    mp = MANIFEST
    # URLs/specs ثابتة
    manifest = {
        "version": 2,
        "modelVersion": "2026-12-22-r5",
        "shared": [
            {
                "id": "foodseg_model", "fileName": "foodseg_deeplab_r50_int8.onnx", "kind": "segmentation",
                "sizeBytes": SEG_ASSET.stat().st_size, "sha256": seg_sha,
                "titleAr": "تقسيم مكونات الطعام — FoodSeg103",
                "subtitleAr": "DeepLabV3+ ResNet50 بمعايرة int8 (MIT) — 104 أصناف، يعمل محلياً",
                "licenseAr": "MIT", "required": True, "autoDownload": True, "urls": []
            }
        ],
        "model": [
            {
                "id": "gemma4_llm", "fileName": "gemma-4-E2B_q4_0-it.gguf", "kind": "vlm_llm",
                "sizeBytes": 3349516256,
                "sha256": "fa401b55b07ee70a54c6dae3903c783a6e65064312529ea57175cb5f8dec6634",
                "titleAr": "Gemma 4 E2B — النموذج",
                "subtitleAr": "نموذج فهم صور الطعام — Google QAT Q4_0 (Apache-2.0)",
                "licenseAr": "Apache-2.0", "required": True, "autoDownload": True,
                "urls": ["https://huggingface.co/google/gemma-4-E2B-it-qat-q4_0-gguf/resolve/main/gemma-4-E2B_q4_0-it.gguf"]
            },
            {
                "id": "gemma4_mmproj", "fileName": "mmproj-gemma-4-E2B-it-Q8_0.gguf", "kind": "vlm_mmproj",
                "sizeBytes": 557368096,
                "sha256": "042cc2561806cd3b5cb5efb25cab76911e3100c43cc09d854904f921924b1429",
                "titleAr": "Gemma 4 E2B — الإسقاط البصري",
                "subtitleAr": "مشفّر الرؤية mmproj Q8_0 (ggml-org، Apache-2.0)",
                "licenseAr": "Apache-2.0", "required": True, "autoDownload": True,
                "urls": ["https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/mmproj-gemma-4-E2B-it-Q8_0.gguf"]
            }
        ],
        "mirrorNote": "All model downloads use HTTPS from Hugging Face; the segmentation model is bundled inside the APK and copied locally on first run. No old tiers (VisionPsy2/Qwen3-VL/Qwen3.5/e5/Food-101/CalorieK) remain."
    }
    MANIFEST.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("wrote", MANIFEST)

    from collections import Counter
    src_counts = Counter(f["src"] for f in foods_all)
    REPORT.parent.mkdir(parents=True, exist_ok=True)
    report = {
        "generatedAt": "2026-12-22",
        "db": {"file": str(OUT.relative_to(ROOT)).replace("\\", "/"), "bytes": OUT.stat().st_size,
               "sha256": sha256(OUT), "foods": len(foods_all), "curatedCore": len(curated_items),
               "planEligible": sum(1 for f in foods_all if f.get("planEligible")),
               "sources": dict(src_counts), "arabicField": "ar (translated locally at build time; model deleted after build)",
               "nonArabicNames": no_arabic, "missingTranslations": missing},
        "manifest": {"version": 2, "modelVersion": "2026-12-22-r5", "gemma": "Gemma 4 E2B QAT Q4_0 + mmproj Q8_0",
                     "segmentation": {"name": "FoodSeg103 DeepLabV3+ ResNet50 int8", "bytes": SEG_ASSET.stat().st_size, "sha256": seg_sha}},
        "licenses": {"USDA FDC": "US public domain", "UK CoFID": "OGL v3", "AFCD": "CC BY 3.0 AU",
                     "WAFCT": "FAO attribution", "Egyptian Kaggle": "CC0", "SFDA extracted": "attribution",
                     "Open Food Facts": "ODbL", "Gemma 4 E2B": "Apache-2.0", "FoodSeg103 model": "MIT"},
        "translationModel": "Helsinki-NLP/opus-mt-tc-big-en-ar (CC-BY-4.0) — build-time only, removed from local cache after build"
    }
    REPORT.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("wrote", REPORT)
    print(json.dumps(report["db"], ensure_ascii=False))


if __name__ == "__main__":
    main()
