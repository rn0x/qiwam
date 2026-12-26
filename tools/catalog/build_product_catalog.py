#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
أداة بناء مكتبة المنتجات الغذائية المدمجة (barcode_catalog.db + barcode_catalog_meta.json).

المصادر (بيانات مفتوحة):
  1) Open Food Facts — قاعدة المنتجات العالمية (ODbL) — ملف parquet: food.parquet من Hugging Face.
     نأخذ: كل منتج في الدول العربية/الخليجية + كل منتج له اسم عربي + المنتجات العالمية الشائعة.
  2) USDA FoodData Central — Branded Foods (CC0) — ملفات CSV الرسمية.
     نأخذ: المنتجات الأمريكية/العالمية ذات الباركود الصحيح والقيم الغذائية الكاملة (بعد إزالة التكرار).

النتيجة:
  - app/src/main/assets/data/barcode_catalog.db   (SQLite جاهزة تُقرأ للقراءة فقط داخل التطبيق)
  - app/src/main/assets/data/barcode_catalog_meta.json (بيانات وصفية + عينات للاختبارات)
  - docs/benchmarks/phase48_catalog_build_report.json (تقرير البناء)

التصنيف: حسب نوع المنتج (26 فئة) مطابق لـ ProductCategories في التطبيق — لا تصنيف حسب البلد.
"""
import argparse
import csv
import html
import json
import math
import os
import pickle
import re
import sqlite3
import sys
import time
import unicodedata
from collections import Counter, defaultdict

CATALOG_VERSION = "2026-12-26.2"
BUILT_AT = "2026-12-26"

# يجب أن يطابق ProductCategories.kt (المعرّف + الاسم العربي)
CATEGORIES = [
    (0, "ألبان وأجبان"),
    (1, "بيض"),
    (2, "مياه"),
    (3, "مشروبات غازية وطاقة"),
    (4, "عصائر ومشروبات"),
    (5, "قهوة وشاي"),
    (6, "مخبوزات"),
    (7, "حلويات وشوكولاتة"),
    (8, "بسكويت وكيك"),
    (9, "مثلجات"),
    (10, "وجبات خفيفة ومقرمشات"),
    (11, "مكسرات وبذور"),
    (12, "حبوب وإفطار"),
    (13, "أرز ومكرونة وحبوب"),
    (14, "زيوت وسمن"),
    (15, "صلصات وتوابل"),
    (16, "معلبات ومحفوظات"),
    (17, "لحوم ودواجن"),
    (18, "أسماك ومأكولات بحرية"),
    (19, "فواكه وخضروات"),
    (20, "تمور وعسل"),
    (21, "وجبات جاهزة ومجمدة"),
    (22, "أغذية الأطفال"),
    (23, "مكملات غذائية وبروتين"),
    (24, "بدائل نباتية"),
    (25, "منتجات أخرى"),
]
CATEGORY_LABEL = {cid: label for cid, label in CATEGORIES}
OTHER_ID = 25
LIQUID_IDS = {2, 3, 4, 5}

ARAB_COUNTRY_TAGS = {
    "en:saudi-arabia", "en:united-arab-emirates", "en:kuwait", "en:qatar", "en:bahrain", "en:oman",
    "en:yemen", "en:jordan", "en:palestine", "en:palestinian-territories", "en:state-of-palestine",
    "en:lebanon", "en:syria", "en:iraq", "en:iraqi-kurdistan", "en:egypt",
    "en:libya", "en:tunisia", "en:algeria", "en:morocco", "en:mauritania", "en:sudan", "en:djibouti",
    "en:somalia", "en:comoros", "en:arab-emirates", "en:kingdom-of-saudi-arabia", "en:saudi",
}

# بادئات GS1 المسجّلة في الدول العربية — تُستخدم لتوسيع النطاق حتى لو غابت countries_tags
ARAB_GS1_PREFIXES = (
    "528",  # لبنان
    "608",  # البحرين
    "611",  # المغرب
    "613",  # الجزائر
    "619",  # تونس
    "621",  # سوريا
    "622",  # مصر
    "624",  # ليبيا
    "625",  # الأردن
    "627",  # الكويت
    "628",  # السعودية
    "629",  # الإمارات
)

ARABIC_RE = re.compile(r"[\u0600-\u06FF]")
ARABIC_RE_SQL = "[\\x{0621}-\\x{064A}]"
HTML_TAG_RE = re.compile(r"<[^>]+>")
MULTISPACE_RE = re.compile(r"\s+")
EAN_RE = re.compile(r"^\d+$")

# كلمات استبعاد (منتجات غير غذائية أو كحولية — التطبيق صحّي ويستهدف السوق السعودي/الخليجي)
OFF_EXCLUDE_TAG_PARTS = (
    "alcoholic-beverages", "beers", "wines", "spirits", "liqueurs", "ciders", "champagnes", "cocktails",
    "vodkas", "whiskies", "whiskeys", "rums", "gins", "tequilas", "brandies", "sakes", "pastis",
    "cosmetics", "hygiene", "cleaning", "pet-food", "non-food", "tobacco", "medicines", "drugs",
    "beauty", "household",
)
OFF_NOISY_TAGS = {
    "en:plant-based-foods-and-beverages", "en:plant-based-foods", "en:breakfasts",
    "en:beverages-and-beverages-preparations", "en:fish-and-meat-and-eggs", "en:cereals-and-potatoes",
    "en:foods", "en:fermented-foods", "en:dried-products", "en:dried-products-to-be-rehydrated",
    "en:plant-based-foods-and-beverages", "en:snacks", "en:sweet-snacks", "en:salty-snacks",
    "en:meals", "en:desserts", "en:plant-based-beverages", "en:cereals-and-their-products",
    "en:fruits-and-vegetables-based-foods",
}
USDA_EXCLUDE_PARTS = (
    "alcohol", "beer", "wine", "liquor", "spirit", "tobacco", "home decoration", "kitchen supplies",
    "oral hygiene", "pet food", "cigar", "baby formula accessories",
)


def clean_text(s):
    if not s:
        return ""
    s = html.unescape(str(s))
    s = HTML_TAG_RE.sub(" ", s)
    s = s.replace("\u00a0", " ").replace("\ufffd", " ")
    s = "".join(ch for ch in s if ch == "\n" or ch == "\t" or ord(ch) >= 32)
    s = MULTISPACE_RE.sub(" ", s).strip(" -_.,;|/")
    return s


def truncate(s, n):
    if len(s) <= n:
        return s
    cut = s[: n - 1]
    if " " in cut[cut.rfind(" ") // 2:]:
        cut = cut[: cut.rfind(" ")]
    return cut.rstrip(" ,;.-") + "…"


def has_arabic(s):
    return bool(s and ARABIC_RE.search(s))


def normalize_search(s):
    """مطابق لدالة ProductCatalog.normalizeQuery في Kotlin."""
    if not s:
        return ""
    decomposed = unicodedata.normalize("NFKD", s)
    out = []
    last_space = True
    for ch in decomposed:
        cp = ord(ch)
        if 0x064B <= cp <= 0x065F or cp in (0x0670, 0x0640) or 0x06D6 <= cp <= 0x06ED:
            continue
        if unicodedata.category(ch) == "Mn":
            continue
        mapped = {
            "أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ٲ": "ا", "ٳ": "ا",
            "ى": "ي", "ئ": "ي", "ۍ": "ي", "ؤ": "و", "ة": "ه",
            "گ": "ك", "پ": "ب", "چ": "ج", "ژ": "ز", "ڤ": "ف",
        }.get(ch, ch)
        if not mapped.isalnum():
            if not last_space:
                out.append(" ")
                last_space = True
        else:
            out.append(mapped.lower())
            last_space = False
    return "".join(out).strip()


def normalize_barcode(raw):
    """أرقام فقط + UPC-A(12)→EAN-13 + GTIN-14 بصفر بادئ→13. يعيد None إن كان غير صالح."""
    digits = "".join(ch for ch in str(raw or "") if ch.isdigit())
    if not digits:
        return None
    if len(digits) == 14 and digits.startswith("0"):
        digits = digits[1:]
    elif len(digits) == 12:
        digits = "0" + digits
    elif len(digits) == 13:
        pass
    elif len(digits) == 8:
        pass
    elif len(digits) == 14:
        pass
    else:
        return None
    if not ean_valid(digits):
        return None
    return digits


def ean_valid(code):
    if len(code) not in (8, 12, 13, 14) or not EAN_RE.match(code):
        return False
    total = 0
    n = len(code)
    for i in range(n - 1):
        d = ord(code[i]) - 48
        total += d * 3 if (n - 1 - i) % 2 == 1 else d
    return (10 - total % 10) % 10 == ord(code[-1]) - 48


# ====================== تصنيف الفئات ======================

def _kw_rules(spec):
    rules = []
    for cid, kws in spec:
        compiled = []
        for kw in kws:
            exact = kw.startswith("!")
            if exact:
                kw = kw[1:]
            kw = normalize_search(kw)
            if not kw:
                continue
            if exact:
                compiled.append(("re", re.compile(r"(?<![a-z])" + re.escape(kw) + r"(?![a-z])")))
            elif kw.isascii():
                compiled.append(("re", re.compile(r"(?<![a-z])" + re.escape(kw))))
            elif len(kw) >= 4:
                compiled.append(("sub", kw))
            else:
                compiled.append(("word", kw))
        rules.append((cid, compiled))
    return rules


# ترتيب القواعد مهم: الأخص أولاً
CATEGORY_RULES = _kw_rules([
    (22, ["baby", "infant", "toddler", "formula", "foods for babies", "baby food", "baby cereal", "أطفال", "طفل", "رضع", "رضّع", "حليب أطفال", "حليب infant", "مهروس أطفال", "طعام أطفال", "bebe", "bebes", "nourrisson", "baby food", "biberon", "papilla", "babynahrung", "omogeneizzato", "pappe"]),
    (23, ["supplement", "supplements", "vitamin", "vitamins", "mineral", "protein powder", "whey", "creatine", "mass gainer", "sport nutrition", "sports nutrition", "bcaa", "amino acid", "meal replacement", "weight control", "herbal supplement", "مكمل", "مكملات", "بروتين", "فيتامين", "واي", "كرياتين", "امينو", "أحماض أمينية", "بديل وجبة", "complement", "complemento", "complementos", "vitamina", "vitaminas", "proteina", "proteinas", "nahrungsergänzung", "vitamine", "integratore", "integratori", "proteine", "creatine", "kreatin", "creatina"]),
    (24, ["plant based milk", "plant-based milk", "plant based meat", "plant-based meat", "plant based burger", "plant-based burger", "plant based cheese", "vegan cheese", "vegan milk", "vegan meat", "vegan butter", "vegan yogurt", "soy milk", "soya milk", "soymilk", "almond milk", "oat milk", "rice milk", "coconut milk drink", "plant milk", "nut milk", "pea milk", "tofu", "tempeh", "seitan", "meat substitute", "meat substitutes", "meatless", "veggie burger", "veggie patty", "veggie meat", "vegetarian meat", "vegetarian burger", "vegetarian sausage", "بديل اللحوم", "بدائل اللحوم", "بديل نباتي", "حليب لوز", "حليب صويا", "حليب الشوفان", "حليب جوز الهند", "حليب نباتي", "لحم نباتي", "توفو", "تمبيه", "سيتان", "برغر نباتي", "برجر نباتي", "جبن نباتي", "lait vegetal", "boisson vegetale", "soja", "tofu", "tempeh", "seitan", "leche vegetal", "bebida vegetal", "soja", "pflanzendrink", "hafermilch", "mandelmilch", "sojamilch", "latte di soia", "bevanda vegetale", "hamburguesa vegetal", "vegetariano", "vegetariana", "vegano", "vegana", "vegetalien", "vegetalienne", "vegetarisch", "vegan", "vegetariano"]),
    (9, ["ice cream", "icecream", "frozen dessert", "gelato", "popsicle", "sorbet", "sherbet", "frozen yogurt", "ice pop", "ice lolly", "آيس كريم", "ايس كريم", "بوظة", "مثلجات", "جيلاتي", "سوربيه", "!glace", "glaces", "helado", "helados", "eiscreme", "gelato", "sorbet", "sorbete"]),
    (20, ["medjool", "deglet", "honey", "date syrup", "date paste", "dates", "date fruit", "tamr", "تمر", "تمور", "عسل", "دبس التمر", "دبس تمر", "مجدول", "سكري", "خلاص", "عجوة", "صقعي", "برحي", "datte", "dattes", "miel", "datil", "datiles", "honig", "dattel", "datteln", "miele", "dattero", "datteri"]),
    (2, ["mineral water", "spring water", "sparkling water", "still water", "drinking water", "bottled water", "water", "مياه", "مياه معدنية", "مياه شرب", "ماء", "wasser", "acqua", "!eau", "eaux", "!agua"]),
    (3, ["soft drink", "soft drinks", "soda", "cola", "carbonated", "energy drink", "energy drinks", "sports drink", "sport drink", "isotonic", "tonic water", "lemon lime soda", "ginger ale", "root beer", "cream soda", "pepsi", "mirinda", "fanta", "sprite", "7up", "7 up", "seven up", "mountain dew", "coca cola", "cocacola", "coke", "schweppes", "kinza", "sting", "red bull", "monster", "code red", "bison", "bugzy", "barbican", "malt beverage", "malt beverages", "alsi cola", "sun cola", "مشروبات غازية", "مشروب غازي", "غازية", "كولا", "طاقة", "مشروب رياضي", "مشروبات الطاقة", "سفن اب", "سفن أب", "بيبسي", "ميرندا", "فانتا", "سبرايت", "كوكاكولا", "كوكا كولا", "شويبس", "كينزا", "ستينج", "ريد بول", "مونستر", "بربيكان", "فيفا", "refresco", "gaseosa", "limonada", "!cola"]),
    (5, ["coffee", "espresso", "cappuccino", "latte", "macchiato", "matcha", "mocha", "tea", "teas", "green tea", "black tea", "herbal tea", "chai", "kombucha", "hot chocolate", "coffee substitute", "قهوة", "شاي", "كابتشينو", "لاتيه", "اسبريسو", "إسبريسو", "نسكافيه", "موكا", "ماتشا", "كرك", "شاي أخضر", "شاي أحمر", "cafe", "the vert", "the noir", "té", "te verde", "kaffee", "tee", "caffe", "tè"]),
    (4, ["juice", "juices", "nectar", "nectars", "smoothie", "smoothies", "lemonade", "fruit punch", "fruit drink", "fruit drinks", "squash", "cordial", "vegetable juice", "tomato juice", "orange juice", "apple juice", "mango juice", "berry juice", "drink", "drinks", "milkshake", "shake", "sweetened beverage", "sweetened beverages", "fruit based beverage", "fruit based beverages", "vimto", "عصير", "عصائر", "شراب", "مشروب", "مشروبات", "سموذي", "ليمونادة", "عصير طماطم", "عصير برتقال", "عصير تفاح", "عصير مانجو", "ميلك شيك", "فيمتو", "!jus", "jus de", "jus d", "zumo", "jugo", "bebida", "bebidas", "saft", "safte", "succo", "bibita", "bibite"]),
    (6, ["bread", "breads", "bun", "buns", "baguette", "baguettes", "toast", "pita", "pitta", "flatbread", "khobz", "croissant", "croissants", "pastry", "pastries", "dough", "tortilla", "tortillas", "bagel", "bagels", "roll", "rolls", "brioche", "focaccia", "ciabatta", "pancake", "pancakes", "waffle", "waffles", "crepe", "crepes", "crumpet", "scone", "rusk", "rusks", "خبز", "توست", "صمون", "تميس", "كرواسون", "فطير", "فطائر", "معجنات", "رقاق", "خبز شامي", "خبز عربي", "باجيت", "بيغل", "خبز صمون", "خبز برجر", "عجينة", "بان كيك", "وافل", "كريب", "خبز التوست", "شرائح خبز", "pain", "pains", "brot", "brote", "!pane", "panini", "baguette", "brioche", "viennoiserie", "brioche"]),
    (8, ["biscuit", "biscuits", "cookie", "cookies", "cake", "cakes", "wafer", "wafers", "brownie", "brownies", "donut", "doughnut", "doughnuts", "pie", "pies", "tart", "tarts", "cheesecake", "eclair", "muffin", "muffins", "cupcake", "cupcakes", "biscotti", "tiramisu", "pudding", "puddings", "custard", "gelatin", "jello", "بسكويت", "كيك", "كعك", "كوكيز", "ويفر", "دونات", "باوند كيك", "معمول", "تارت", "فطيرة", "بودينج", "كريم كراميل", "كاسترد", "مهلبية", "جلي", "gateau", "gateaux", "biscotti", "galleta", "galletas", "keks", "kekse", "kuchen", "torta", "torte", "pastel", "pasteles", "brownie", "cookie", "cookies", "biscuit", "biscuits"]),
    (7, ["chocolate", "chocolates", "candy", "candies", "confectionery", "confection", "chewing gum", "gum", "toffee", "caramel", "fudge", "marshmallow", "marshmallows", "gummy", "gummies", "jelly bean", "lollipop", "lollipops", "truffle", "halva", "halawah", "turkish delight", "nougat", "praline", "chocolate spread", "cocoa spread", "hazelnut spread", "sweets", "شوكولاتة", "شوكولاته", "حلوى", "حلويات", "كاندي", "علك", "علكة", "حلاوة", "ملبن", "نوجا", "توفي", "كراميل", "راحة", "تركيش ديلايت", "كريمة البندق", "حلاوة طحينية", "chocolat", "bonbon", "bonbons", "schokolade", "caramelo", "caramelos", "dolci", "cioccolato", "nougat", "praline", "marshmallow"]),
    (10, ["chips", "crisps", "potato chips", "tortilla chips", "corn chips", "snack", "snacks", "popcorn", "pretzel", "pretzels", "crackers", "cracker", "nacho", "nachos", "puffed", "cheetos", "doritos", "trail mix", "شيبس", "شيبسي", "مقرمشات", "مقرمش", "تسالي", "فشار", "بفك", "بسكويت مالح", "سناكس", "وجبات خفيفة", "chips", "crisps", "crispetas", "palomitas", "popcorn", "nachos", "pretzel", "cracker", "crackers", "salty snacks", "aperitivo", "snack"]),
    (11, ["peanut", "peanuts", "almond", "almonds", "cashew", "cashews", "pistachio", "pistachios", "walnut", "walnuts", "pecan", "hazelnut", "hazelnuts", "macadamia", "seeds", "sunflower seed", "pumpkin seed", "chia seed", "flax seed", "flaxseed", "sesame", "pine nut", "mixed nuts", "nuts", "nut", "مكسرات", "فستق", "فستق حلبي", "لوز", "كاجو", "جوز", "عين الجمل", "بندق", "فول سوداني", "زبدة الفول السوداني", "سمسم", "بذور", "بزر", "صنوبر", "مكسرات مشكلة", "amande", "amandes", "noisette", "noisettes", "cacahuete", "cacahuetes", "almendra", "almendras", "nuez", "nueces", "erdnuss", "mandel", "mandeln", "nocciola", "mandorla", "pistacchio", "anacardo"]),
    (0, ["milk", "yogurt", "yoghurt", "cheese", "cream", "butter", "ghee", "labneh", "laban", "ayran", "kefir", "fromage", "lait", "yaourt", "quark", "cottage", "mozzarella", "cheddar", "feta", "halloumi", "parmesan", "camembert", "brie", "ricotta", "mascarpone", "condensed milk", "evaporated milk", "milk powder", "dairy", "cheeses", "yogurts", "حليب", "البان", "ألبان", "لبن", "زبادي", "روب", "جبن", "جبنة", "أجبان", "قشطة", "زبدة", "سمنة", "كريمة", "لبنة", "عيران", "رايب", "حليب مجفف", "حليب مبخر", "حليب مكثف", "leche", "queso", "yogur", "milch", "kase", "joghurt", "latte", "formaggio", "mantequilla", "milks", "mozzarella"]),
    (17, ["meat", "beef", "chicken", "poultry", "lamb", "mutton", "turkey", "veal", "sausage", "sausages", "hot dog", "hotdog", "hotdogs", "ham", "bacon", "luncheon", "mortadella", "salami", "pepperoni", "pastrami", "nugget", "nuggets", "shawarma", "kebab", "kofta", "burger patty", "beef patty", "chicken patty", "لحم", "لحوم", "دجاج", "دواجن", "غنم", "ضأن", "بقر", "نقانق", "مرتديلا", "مرتدلا", "سجق", "برجر", "برغر", "ناجتس", "شاورما", "كباب", "كفتة", "همبرغر", "هوت دوغ", "لانشون", "سلامي", "بسطرمة", "poulet", "boeuf", "porc", "jambon", "saucisse", "saucisses", "saucisson", "pollo", "carne", "jamon", "salchicha", "salchichas", "hahnchen", "fleisch", "schinken", "wurst", "carne", "pollo", "prosciutto", "salame", "salsiccia", "bacon", "panceta"]),
    (18, ["fish", "tuna", "salmon", "sardine", "sardines", "mackerel", "anchovy", "anchovies", "seafood", "shrimp", "prawn", "prawns", "crab", "lobster", "clam", "clams", "oyster", "mussel", "mussels", "squid", "octopus", "caviar", "سمك", "أسماك", "اسماك", "تونة", "سلمون", "سردين", "روبيان", "جمبري", "بحري", "كابوريا", "استاكوزا", "سبيط", "كاليماري", "poisson", "poissons", "thon", "saumon", "sardine", "sardines", "crevette", "crevettes", "pescado", "atun", "salmon", "sardina", "camaron", "gamba", "fisch", "lachs", "garnele", "pesce", "tonno", "salmone", "gambero", "gamberi", "acciuga", "acciughe", "merluzzo", "bacalao", "morue"]),
    (12, ["breakfast cereal", "breakfast cereals", "cereal", "cereals", "oatmeal", "oats", "rolled oats", "granola", "muesli", "corn flakes", "cornflakes", "bran flakes", "puffed wheat", "puffed rice", "crispy rice", "breakfast", "شوفان", "كورن فليكس", "حبوب الإفطار", "حبوب افطار", "جرانولا", "موسلي", "سيريال", "رقائق الذرة", "muesli", "granola", "flocons", "cereales", "copos", "müsli", "cornflakes", "porridge"]),
    (13, ["rice", "pasta", "spaghetti", "macaroni", "penne", "fusilli", "linguine", "fettuccine", "noodle", "noodles", "ramen", "vermicelli", "couscous", "bulgur", "burghul", "quinoa", "flour", "semolina", "barley", "wheat", "cornmeal", "polenta", "starch", "gnocchi", "grain", "grains", "lentils", "chickpeas", "beans", "أرز", "ارز", "رز بسمتي", "رز مصري", "مكرونة", "معكرونة", "شعرية", "شعيرية", "نودلز", "رامن", "كسكس", "برغل", "دقيق", "طحين", "سميد", "كينوا", "شعير", "قمح", "ذرة", "عدس", "حمص حب", "فاصوليا", "فول", "حبوب", "نشا", "!riz", "pates", "pate", "arroz", "fideos", "fideo", "!reis", "nudeln", "teigwaren", "riso", "pasta", "spaghetti", "macarrones", "fideos", "harina", "mehl", "farina", "semoule", "couscous"]),
    (1, ["egg", "eggs", "egg white", "egg yolk", "بيض", "oeuf", "oeufs", "huevo", "huevos", "eier", "uova", "!egg"]),
    (14, ["olive oil", "sunflower oil", "corn oil", "canola oil", "vegetable oil", "coconut oil", "sesame oil", "palm oil", "cooking oil", "oil", "ghee", "margarine", "shortening", "lard", "butter substitute", "زيت", "زيوت", "زيت زيتون", "زيت دوار الشمس", "سمن", "سمنة", "سمن نباتي", "مارجرين", "سمن بقري", "huile", "huiles", "aceite", "aceites", "!ol", "!ole", "olio", "oli", "olio di", "oliu", "margarina", "margarine"]),
    (15, ["soy sauce", "hot sauce", "chili sauce", "chilli sauce", "tomato paste", "tomato sauce", "pasta sauce", "pizza sauce", "bbq sauce", "barbecue sauce", "fish sauce", "oyster sauce", "worcestershire", "teriyaki", "sriracha", "tahini", "hummus", "mutabbal", "baba ganoush", "salsa", "dip", "dips", "ketchup", "catsup", "mustard", "mayonnaise", "mayo", "salad dressing", "dressing", "vinegar", "balsamic", "spices", "spice", "seasoning", "seasonings", "salt", "pepper", "black pepper", "cumin", "coriander", "turmeric", "paprika", "cinnamon", "cardamom", "clove", "nutmeg", "ginger powder", "curry powder", "mixed spices", "herbs", "oregano", "thyme", "rosemary", "basil", "bay leaf", "bouillon", "stock cube", "broth", "gravy", "marinade", "condiment", "sauce", "sauces", "syrup", "molasses", "صلصة", "صلصات", "كاتشب", "مايونيز", "خردل", "خل", "بهارات", "بهار", "توابل", "ملح", "فلفل", "كمون", "كركم", "قرفة", "هيل", "قرنفل", "جوزة الطيب", "زنجبيل", "كاري", "أعشاب", "مرقة", "ماجي", "مكعب ماجي", "معجون طماطم", "معجون", "طحينة", "حمص", "متبل", "بابا غنوج", "صوص", "تتبيلة", "دبس", "عصارة ليمون", "vinaigre", "moutarde", "epice", "epices", "vinagre", "mostaza", "especias", "salsa", "essig", "senf", "gewurze", "soße", "sauce", "aceto", "senape", "spezie", "sugo", "condimento", "mayonesa", "ketchup", "salsa de soja", "sojasauce", "salsa de tomate", "tomate frito", "salz", "pimienta", "sale", "pepe", "spezia"]),
    (16, ["canned", "canning", "preserve", "preserves", "jam", "jams", "jelly", "marmalade", "pickled", "pickle", "pickles", "olives", "olive", "gherkin", "gherkins", "tapenade", "chutney", "relish", "compote", "معلبات", "معلبة", "معلب", "كونسروة", "مربى", "مربّى", "مخلل", "مخللات", "طرشي", "زيتون", "مكدوس", "دبس بندورة", "confiture", "confitures", "marmelade", "konserve", "konserven", "conserva", "conservas", "mermelada", "mermeladas", "enlatado", "enlatados", "eingelegt", "marmelade", "confettura", "sottaceti", "sottaceto", "olive", "olives", "cornichon", "cornichons", "pelati", "pepinillos", "aceitunas"]),
    (19, ["dried fruit", "dried fruits", "raisins", "frozen vegetables", "frozen fruit", "fresh fruit", "fresh vegetables", "salad", "salads", "lettuce", "spinach", "potato", "potatoes", "tomato", "tomatoes", "cucumber", "onion", "onions", "garlic", "carrot", "carrots", "cabbage", "eggplant", "zucchini", "pumpkin", "pepper", "peppers", "apple", "apples", "banana", "bananas", "orange", "oranges", "grape", "grapes", "strawberry", "strawberries", "blueberry", "blueberries", "mango", "mangoes", "watermelon", "melon", "pineapple", "peach", "pear", "kiwi", "lemon", "lime", "avocado", "fruit", "fruits", "vegetable", "vegetables", "produce", "فواكه", "فاكهة", "خضار", "خضروات", "خضرة", "بطاطس", "بطاطا", "طماطم", "بندورة", "بصل", "ثوم", "خيار", "تفاح", "موز", "برتقال", "عنب", "فراولة", "مانجو", "بطيخ", "شمام", "أناناس", "خوخ", "كمثرى", "كيوي", "ليمون", "أفوكادو", "جزر", "ملفوف", "باذنجان", "كوسا", "قرع", "فلفل حلو", "فلفل رومي", "سلطة", "سلطات", "زبيب", "تين", "مشمش", "برقوق", "رمان", "legumes", "legume", "pomme", "pommes", "banane", "bananes", "fraise", "fraises", "verduras", "verdura", "fruta", "frutas", "frutta", "gemuse", "obst", "verdura", "pomodoro", "pomodori", "pelati", "patata", "patatas", "cebolla", "ajo", "zanahoria", "manzana", "platano", "naranja", "uva", "fresa", "kartoffel", "kartoffeln", "zwiebel", "knoblauch", "mohre", "karotte", "apfel", "banane", "orange", "traube", "erdbeere", "patata", "cipolla", "aglio", "carota", "mela", "banana", "arancia", "uva", "fragola", "melanzana", "zucchina", "cavolfiore", "broccoli", "tomate", "salade", "salat", "insalata", "kürbis", "zucca", "calabaza", "pimiento", "paprika", "champinon", "champignon", "pilz", "fungo", "funghi", "avocat", "aguacate", "avocado", "mangue", "mango"]),
    (21, ["frozen dinner", "frozen dinners", "frozen entree", "frozen meal", "frozen meals", "frozen food", "frozen foods", "ready meal", "ready meals", "ready to eat", "ready-to-eat", "prepared meal", "prepared food", "pizza", "lasagna", "sandwich", "sandwiches", "wrap", "wraps", "burrito", "taco", "falafel", "kibbeh", "kibba", "sambousek", "sambosa", "samosa", "spring roll", "soup", "soups", "chili", "stew", "french fries", "fries", "onion rings", "meal", "meals", "entree", "entrees", "appetizer", "appetizers", "hors d'oeuvre", "sushi", "dumpling", "dumplings", "وجبات جاهزة", "وجبة جاهزة", "وجبات سريعة", "مجمدات", "مجمد", "مجمدة", "بيتزا", "شوربة", "شوربات", "ساندويتش", "ساندوتش", "فلافل", "كبة", "سمبوسة", "سمبوسك", "سبرينغ رول", "اندومي", "إندومي", "معجنات جاهزة", "بطاطس مقلية", "بصل حلقات", "وجبة", "طبق جاهز", "لازانيا", "سوشي", "زلابية", "عجينة", "soupe", "soupes", "pizza", "lasagne", "lasana", "sandwich", "sandwiches", "sopa", "sopas", "suppe", "suppen", "zuppa", "minestra", "empanada", "empanadas", "croqueta", "croquetas", "falafel", "kebab", "shawarma", "taco", "tacos", "burrito", "wrap", "wraps", "plato preparado", "fertiggericht", "tiefkuhl", "piatto pronto", "surgele", "surgeles", "congelado", "congelados", "tiefkuhlkost", "surgelati", "frozen"]),
])

# قواعد مركّبة تُفحص قبل الكلمات المفردة (تمنع أخطاء مثل milk chocolate / vegetable oil / chicken soup)
PRE_RULES = [
    ("chocolate milk", 0), ("chocolate drink", 0), ("milk chocolate", 7),
    ("coconut water", 4), ("honey mustard", 15), ("tahini", 15), ("sesame paste", 15),
    ("olive oil", 14), ("sesame oil", 14), ("sunflower oil", 14), ("corn oil", 14), ("canola oil", 14),
    ("coconut oil", 14), ("vegetable oil", 14), ("rice bran oil", 14), ("almond oil", 14), ("argan oil", 14),
    ("grapeseed oil", 14), ("peanut oil", 14), ("palm oil", 14), ("flaxseed oil", 14), ("fish oil", 14),
    ("cod liver oil", 14), ("mineral oil", 14), ("soybean oil", 14), ("safflower oil", 14),
    ("pizza", 21), ("macaroni and cheese", 13), ("mac and cheese", 13), ("cheese sandwich", 21),
    ("grilled cheese", 21), ("chicken nugget", 17),
    ("baby carrot", 19), ("baby spinach", 19), ("baby corn", 19), ("baby potato", 19),
    ("vegetable soup", 21), ("chicken soup", 21), ("tomato soup", 21), ("lentil soup", 21),
    ("noodle soup", 21), ("instant noodle", 21), ("instant ramen", 21), ("cup noodle", 21),
    ("eggplant", 19), ("egg plant", 19), ("aubergine", 19), ("butternut", 19),
    ("bell pepper", 19), ("green pepper", 19), ("red pepper", 19), ("sweet pepper", 19), ("jalapeno", 19),
    ("water chestnut", 19), ("spring roll", 21), ("egg roll", 21), ("sushi", 21), ("pot pie", 21),
    ("tartar sauce", 15), ("fish cake", 18), ("fishcake", 18), ("crab cake", 18),
    ("rice cake", 13), ("rice vinegar", 15), ("rice wine", 15), ("almond flour", 13),
    ("fish sauce", 15), ("oyster sauce", 15), ("shrimp paste", 15), ("anchovy paste", 15),
    ("chicken stock", 15), ("chicken bouillon", 15), ("chicken cube", 15), ("chicken seasoning", 15),
    ("beef stock", 15), ("beef bouillon", 15), ("beef cube", 15), ("meat tenderizer", 15), ("meat sauce", 15),
    ("honey bbq", 15), ("honey barbecue", 15), ("apple butter", 16), ("tea biscuit", 8),
    ("water cracker", 10), ("coconut milk powder", 0), ("whipped cream", 0), ("sour cream", 0),
    ("cream cheese", 0), ("cottage cheese", 0), ("feta cheese", 0), ("blue cheese", 0), ("goat cheese", 0),
    ("string cheese", 0), ("processed cheese", 0), ("cheese spread", 0), ("cheese slices", 0),
    ("peanut butter", 11), ("almond butter", 11), ("cashew butter", 11), ("nut butter", 11),
    ("cheese crackers", 10), ("chocolate chip", 8), ("fish sticks", 18), ("fish fillet", 18),
    ("chicken breast", 17), ("chicken wing", 17),
    ("protein powder", 23), ("protein bar", 10), ("energy bar", 10), ("granola bar", 10), ("cereal bar", 10),
    ("pesto", 15), ("pasta sauce", 15), ("tomato sauce", 15), ("cooking sauce", 15), ("pizza sauce", 15),
    ("curry sauce", 15), ("chili sauce", 15), ("chilli sauce", 15), ("hot sauce", 15), ("bbq sauce", 15),
    ("barbecue sauce", 15), ("dipping sauce", 15), ("salad dressing", 15), ("soy sauce", 15), ("teriyaki sauce", 15),
    ("compote", 16), ("nut seed butter", 11), ("seed butter", 11), ("egg pasta", 13), ("egg noodles", 13),
    ("sweet spread", 7), ("chocolate spread", 7), ("hazelnut spread", 7), ("cocoa spread", 7),
    ("dairy dessert", 0), ("dairy desserts", 0), ("dairy drink", 0), ("dairy drinks", 0),
    ("yogurt drink", 0), ("yogurt drinks", 0), ("fermented milk", 0), ("fromage blanc", 0),
    ("petit suisse", 0), ("skyr", 0), ("labneh", 0), ("rayeb", 0),
    ("protein milk", 0),
    ("mineral water", 2), ("spring water", 2), ("sparkling water", 2), ("drinking water", 2),
    ("bottled water", 2), ("still water", 2), ("table water", 2), ("tonic water", 3),
]

# تجاوزات دقيقة لبعض فئات USDA (بالاسم الحرفي)
USDA_CATEGORY_MAP = {
    "Popcorn, Peanuts, Seeds & Related Snacks": 10,
    "Candy": 7, "Cheese": 0, "Ice Cream & Frozen Yogurt": 9, "Cookies & Biscuits": 8,
    "Chips, Pretzels & Snacks": 10, "Breads & Buns": 6, "Pickles, Olives, Peppers & Relishes": 16,
    "Chocolate": 7, "Fruit & Vegetable Juice, Nectars & Fruit Drinks": 4,
    "Snack, Energy & Granola Bars": 10, "Cakes, Cupcakes, Snack Cakes": 8, "Yogurt": 0,
    "Cereal": 12, "Seasoning Mixes, Salts, Marinades & Tenderizers": 15, "Soda": 3,
    "Other Snacks": 10, "Pasta by Shape & Type": 13, "Dips & Salsa": 15,
    "Ketchup, Mustard, BBQ & Cheese Sauce": 15, "Salad Dressing & Mayonnaise": 15,
    "Wholesome Snacks": 10, "Frozen Dinners & Entrees": 21, "Water": 2,
    "Pre-Packaged Fruit & Vegetables": 19, "Milk": 0, "Frozen Appetizers & Hors D'oeuvres": 21,
    "Frozen Vegetables": 19, "Pepperoni, Salami & Cold Cuts": 17, "Canned Vegetables": 16,
    "Other Drinks": 4, "Sausages, Hotdogs & Brats": 17, "Powdered Drinks": 4,
    "Vegetable & Cooking Oils": 14, "Baking Decorations & Dessert Toppings": 8,
    "Crackers & Biscotti": 8, "Pizza": 21, "Frozen Fish & Seafood": 18,
    "Prepared Pasta & Pizza Sauces": 15, "Canned Fruit": 16, "Oriental, Mexican & Ethnic Sauces": 15,
    "Canned & Bottled Beans": 16, "Cake, Cookie & Cupcake Mixes": 8, "Tomatoes": 19,
    "Processed Cereal Products": 12, "Other Soups": 21, "Jam, Jelly & Fruit Spreads": 16,
    "Nut & Seed Butters": 11, "Other Deli": 17, "Croissants, Sweet Rolls, Muffins & Other Pastries": 6,
    "Biscuits/Cookies": 8, "Frozen Fruit & Fruit Juice Concentrates": 19, "Canned Soup": 16,
    "Energy, Protein & Muscle Recovery Drinks": 3, "Meat/Poultry/Other Animals  Prepared/Processed": 17,
    "Meat/Poultry/Other Animals - Prepared/Processed": 17, "Snacks": 10, "Iced & Bottle Tea": 5,
    "Other Meats": 17, "Milk Additives": 0, "Other Cooking Sauces": 15, "Prepared Soups": 21,
    "Rice": 13, "Granulated, Brown & Powdered Sugar": 25, "Syrups & Molasses": 25,
    "Butter & Spread": 0, "Other Frozen Desserts": 9, "Herbs & Spices": 15,
    "Plant Based Milk": 24, "Vegetable and Lentil Mixes": 19, "Cream": 0,
    "Non Alcoholic Beverages  Ready to Drink": 4, "Mexican Dinner Mixes": 21, "Pasta Dinners": 21,
    "Bacon, Sausages & Ribs": 17, "Tea Bags": 5, "Sauces/Spreads/Dips/Condiments": 15,
    "Chewing Gum & Mints": 7, "Crusts & Dough": 6, "Entrees, Sides & Small Meals": 21,
    "Baking/Cooking Mixes/Supplies": 25, "Flours & Corn Meal": 13, "Canned Seafood": 18,
    "Puddings & Custards": 8, "Honey": 20, "Frozen Patties and Burgers": 21, "Chili & Stew": 21,
    "Deli Salads": 19, "Cooked & Prepared": 21, "Other Grains & Seeds": 13, "Fish & Seafood": 18,
    "Frozen Bread & Dough": 6, "Bread & Muffin Mixes": 25, "Bread": 6,
    "Meat/Poultry/Other Animals  Unprepared/Unprocessed": 17, "Frozen Breakfast Sandwiches, Biscuits & Meals": 21,
    "Canned Tuna": 18, "Savoury Bakery Products": 6, "Frozen Pancakes, Waffles, French Toast & Crepes": 21,
    "Yogurt/Yogurt Substitutes": 0, "Vegetables  Prepared/Processed": 19, "Canned Condensed Soup": 16,
    "French Fries, Potatoes & Onion Rings": 21, "All Noodles": 13, "Dough Based Products / Meals": 21,
    "Gelatin, Gels, Pectins & Desserts": 8, "Lunch Snacks & Combinations": 10, "Sweet Bakery Products": 6,
    "Frozen Prepared Sides": 21, "Prepared Subs & Sandwiches": 21, "Baking Additives & Extracts": 25,
    "Flavored Rice Dishes": 13, "Gravy Mix": 15, "Eggs & Egg Substitutes": 1, "Canned Meat": 16,
    "Sport Drinks": 3, "Liquid Water Enhancer": 4, "Flavored Snack Crackers": 10,
    "Vegetables - Prepared/Processed": 19, "Poultry, Chicken & Turkey": 17,
    "Non Alcoholic Beverages - Ready to Drink": 4, "Plant Based Water": 24,
    "Vegetable Based Products / Meals": 21, "Desserts/Dessert Sauces/Toppings": 8,
    "Milk/Milk Substitutes": 0, "Other Condiments": 15, "Prepared Wraps and Burittos": 21,
    "Pizza Mixes & Other Dry Dinners": 21, "Pastry Shells & Fillings": 6,
    "Sandwiches/Filled Rolls/Wraps": 21, "Confectionery Products": 7, "Frozen Bacon, Sausages & Ribs": 17,
    "Frozen Poultry, Chicken & Turkey": 17, "Coffee": 5,
    "Meat/Poultry/Other Animals Sausages  Prepared/Processed": 17, "Sushi": 21,
    "Fruit  Prepared/Processed": 19, "Stuffing": 21, "Shellfish Unprepared/Unprocessed": 18,
    "Vegetarian Frozen Meats": 24, "Herbs/Spices/Extracts": 15, "Ready-Made Combination Meals": 21,
    "Specialty Formula Supplements": 23, "Breakfast Sandwiches, Biscuits & Meals": 21,
    "Frozen Sausages, Hotdogs & Brats": 17, "Fish  Unprepared/Unprocessed": 18, "Grains/Flour": 13,
    "Biscuits/Cookies (Shelf Stable)": 8, "Pasta/Noodles": 13, "Cheese/Cheese Substitutes": 0,
    "Meat/Poultry/Other Animals Sausages - Prepared/Processed": 17, "Meal Replacement Supplements": 23,
    "Oils Edible": 14, "Fruit - Prepared/Processed": 19, "Non Alcoholic Beverages – Ready to Drink": 4,
    "Other Frozen Meats": 17, "Grain Based Products / Meals": 21,
    "Meat/Poultry/Other Animals - Unprepared/Unprocessed": 17, "Pickles/Relishes/Chutneys/Olives": 16,
    "Pancakes, Waffles, French Toast & Crepes": 21, "Prepared/Preserved Foods Variety Packs": 25,
    "Non Alcoholic Beverages - Not Ready to Drink": 4, "Fish – Unprepared/Unprocessed": 18,
    "Cereals Products - Ready to Eat (Shelf Stable)": 12, "Nuts/Seeds - Prepared/Processed": 11,
    "Cereal/Muesli Bars": 10, "Weight Control": 23, "Cream/Cream Substitutes": 0, "Breakfast Drinks": 4,
    "Sweet Spreads": 16, "Meat/Poultry/Other Animals – Unprepared/Unprocessed": 17,
    "Non Alcoholic Beverages  Not Ready to Drink": 4, "Coffee/Tea/Substitutes": 5,
    "Meat/Poultry/Other Animals – Prepared/Processed": 17, "Butter/Butter Substitutes": 0,
    "Chips/Crisps/Snack Mixes - Natural/Extruded (Shelf Stable)": 10, "Health Care": 23,
    "Bread/Bakery Products Variety Packs": 6, "Vegetables – Prepared/Processed": 19,
    "Fish  Prepared/Processed": 18, "Baby/Infant - Foods/Beverages": 22,
    "Vegetable Based Products / Meals - Not Ready to Eat (Frozen)": 21, "Nuts/Seeds  Prepared/Processed": 11,
    "Pies/Pastries - Sweet (Shelf Stable)": 8, "Bread (Frozen)": 6, "Fruit - Prepared/Processed (Shelf Stable)": 19,
    "Miscellanious": 25, "Cakes - Sweet (Frozen)": 8, "Baby/Infant  Foods/Beverages": 22,
    "Green Supplements": 23, "Fish - Prepared/Processed": 18, "Eggs/Eggs Substitutes": 1,
    "Sugars/Sugar Substitute Products": 25, "Fruit/Nuts/Seeds Combination": 19,
    "Tea and Infusions/Tisanes": 5, "Chicken - Prepared/Processed": 17,
    "Seasonings/Preservatives/Extracts Variety Packs": 15,
    "Meat/Poultry/Other Animals Sausages – Prepared/Processed": 17, "Baking": 25,
    "Frozen Fish/Seafood": 18, "Fats Edible": 14, "Coffee/Coffee Substitutes": 5,
    "Drinks Flavoured - Ready to Drink": 4, "Digestive & Fiber Supplements": 23, "Confectionery": 7,
    "Dairy/Egg Based Products / Meals": 21, "Herbal Supplements": 23,
    "Pies/Pastries/Pizzas/Quiches - Savoury (Frozen)": 21, "Baking/Cooking Mixes (Shelf Stable)": 25,
    "Breakfast Foods": 12, "Spreads": 16, "Confection & Snacks": 7, "Canned Fish and Meat": 16,
    "Vegetables - Prepared/Processed (Shelf Stable)": 19, "Children's Nutritional Supplements": 23,
    "Condiments, Oils & Dressing": 15, "Yogurt (Perishable)": 0, "Prepared Meals": 21,
    "Sauces - Cooking (Shelf Stable)": 15, "Vitamins": 23, "Soups - Prepared (Shelf Stable)": 21,
    "Sandwiches/Filled Rolls/Wraps (Frozen)": 21, "Baking/Cooking Supplies (Shelf Stable)": 25,
    "Seafood Miscellaneous": 18, "Sauces": 15, "Dairy Foods/Yoghurts": 0,
    "Fruits, Vegetables & Produce": 19, "Breakfast Cereals - Hot And Cold": 12,
    "Snack Foods - Other": 10, "Ice Cream/Ice Novelties (Shelf Stable)": 9,
    "Nuts/Seeds – Prepared/Processed": 11, "Cheese - Speciality ": 0,
    "Drinks - Juices, Drinks and Cordials": 4, "Vegetables  Unprepared/Unprocessed (Shelf Stable)": 19,
    "Shellfish Prepared/Processed": 18, "Sausages/Smallgoods": 17,
    "Cereals Products - Not Ready to Eat (Shelf Stable)": 12,
    "Nuts/Seeds - Prepared/Processed (Shelf Stable)": 11, "Fatty Acid Supplements": 23,
    "Dressings/Dips (Shelf Stable)": 15, "Turkey - Unprepared/Unprocessed": 17,
    "Flour - Cereal/Pulse (Shelf Stable)": 13, "Vegetables - Prepared/Processed (Frozen)": 19,
    "Frozen Meals": 21, "Frozen Chicken - Processed": 17, "Baby/Infant – Foods/Beverages": 22,
    "Bread - Incl. Buns And Rolls": 6, "Fish Substitutes": 18, "Grains": 13,
    "Aquatic Invertebrates/Fish/Shellfish/Seafood Combination": 18,
    "Vegetables  Unprepared/Unprocessed (Frozen)": 19, "Peppers": 19, "Sugar And Flour": 25,
    "Snack Foods - Chips": 10, "Ice-Cream Take Home": 9, "Vegetables - Unprepared/Unprocessed (Shelf Stable)": 19,
    "Vegetables - Unprepared/Unprocessed (Frozen)": 19, "Popcorn (Shelf Stable)": 10, "Bacon": 17,
    "Biscuits Cracker": 8, "Dips/Hummus/Pate": 15, "Frozen Meat": 17, "Fruits - Unprepared/Unprocessed (Shelf Stable)": 19,
    "Fruits - Unprepared/Unprocessed (Frozen)": 19, "Meat Substitutes": 24, "Canned/Dried Veges": 16,
    "Milk/Cream - Shelf Stable": 0, "Cheese - Block": 0, "Snacks Other": 10,
    "Chicken - Unprepared/Unprocessed": 17, "Vinegars/Cooking Wines": 15,
    "Nuts/Seeds  Unprepared/Unprocessed (Shelf Stable)": 11, "Vegetarian": 24, "Frozen Fruit": 19,
    "Biscuits Chocolate": 8, "Drinks - Soft Drinks": 3, "Salad Dressings": 15, "Chickpeas": 13,
    "Berries/Small Fruit": 19, "Drinks": 4, "Health Supplements and Vitamins": 23, "Smoked fish": 18,
    "Herbs And Spices": 15, "Cereal Products - Ready to Eat (Perishable)": 12, "Dried Breads (Shelf Stable)": 6,
    "Antioxidant Supplements": 23, "Snack Foods - Cereal Snacks": 10, "Salads": 19,
    "Wrapped Snacks - Muesli Bars": 10, "Cakes and Slices": 8, "Snacks Variety Packs": 10,
    "Fruits/Vegetables/Nuts/Seeds Variety Packs": 19, "Yogurt/Yogurt Substitutes (Perishable)": 0,
    "Frozen Foods": 21, "Snack Foods - Nuts": 11, "Sauces- Cooking": 15, "Desserts & Custard": 8,
    "Taco Shells": 21, "Salami / Cured Meat": 17, "Pickles, Relishes and Vinegar": 16,
    "Fruits  Unprepared/Unprocessed (Shelf Stable)": 19, "Pastries/Pies/Pizzas": 6,
    "Biscuits Plain/Sweet": 8, "Wrapped Snacks - Nut Bars": 10, "Fresh Meat": 17, "Fats/Oils": 14,
    "Jams, Jellies, Preserves": 16, "Canned Vegetables (Shelf Stable)": 16, "Pasta": 13,
}


PRE_RULES = [(normalize_search(k), cid) for k, cid in PRE_RULES]
PRE_RULES = [(k, cid) for k, cid in PRE_RULES if k]


def classify_text(text):
    """تصنيف نص حر (إنجليزي/عربي) إلى معرّف فئة."""
    if not text:
        return OTHER_ID
    norm = normalize_search(text)
    for kw, cid in PRE_RULES:
        if kw in norm:
            return cid
    padded = " " + norm + " "
    for cid, compiled in CATEGORY_RULES:
        for kind, pat in compiled:
            if kind == "re":
                if pat.search(norm):
                    return cid
            elif kind == "sub":
                if pat in norm:
                    return cid
            else:
                if (" " + pat + " ") in padded or (" ال" + pat + " ") in padded:
                    return cid
    return OTHER_ID


def classify_usda(cat_text, name):
    cat = (cat_text or "").strip()
    if cat in USDA_CATEGORY_MAP:
        return USDA_CATEGORY_MAP[cat]
    low = cat.lower()
    if low.startswith("includes "):
        # فئات وصفية طويلة من GS1 — نصنّف عبر الاسم
        return classify_text(name + " " + cat[:200])
    cid = classify_text(cat)
    if cid != OTHER_ID:
        return cid
    return classify_text(name)


def _off_tag_tokens(tag):
    """يحوّل وسم OFF مثل en:non-alcoholic-beverages إلى رموز صغيرة."""
    body = str(tag).lower()
    if ":" in body:
        body = body.split(":", 1)[1]
    return [p for p in re.split(r"[-_/]+", body) if p]


# رموز كحولية/غير غذائية مطابقة تماماً (لا تُطابق «non-alcoholic» ولا «alcohol-free»)
OFF_EXCLUDE_TOKENS = {
    "beer", "beers", "wine", "wines", "spirit", "spirits", "liqueur", "liqueurs",
    "vodka", "vodkas", "whisky", "whiskies", "whiskey", "whiskeys", "rum", "rums",
    "gin", "gins", "tequila", "tequilas", "brandy", "brandies", "cider", "ciders",
    "champagne", "champagnes", "cocktail", "cocktails", "pastis", "sake", "sakes",
    "alcoholic", "alcohol", "aperitif", "aperitifs", "liquor", "liqueur",
}
OFF_EXCLUDE_SOFT_PARTS = (
    "cosmetics", "hygiene", "cleaning", "pet-food", "non-food", "tobacco", "medicines",
    "drugs", "beauty", "household",
)
OFF_NON_ALCOHOL_MARKERS = ("non-alcoholic", "alcohol-free", "0.0", "sans-alcool", "sin-alcohol", "no-alcohol")


def is_excluded_off(tags):
    """استبعاد المشروبات الكحولية والمنتجات غير الغذائية — دون استبعاد المشروبات غير الكحولية."""
    for t in tags or []:
        tl = str(t).lower()
        if any(marker in tl for marker in OFF_NON_ALCOHOL_MARKERS):
            continue
        body = tl.split(":", 1)[-1]
        if body in ("alcoholic-beverages", "alcoholic-beverage"):
            return True
        toks = _off_tag_tokens(tl)
        # «alcoholic-beverages» فقط (وليس غير الكحولية بعد تخطيها أعلاه)
        if "alcoholic" in toks and "beverages" in toks:
            return True
        if any(tok in OFF_EXCLUDE_TOKENS for tok in toks):
            return True
        if any(part in tl for part in OFF_EXCLUDE_SOFT_PARTS):
            return True
    return False


def is_excluded_usda(cat_text):
    low = (cat_text or "").lower()
    return any(part in low for part in USDA_EXCLUDE_PARTS)


# ====================== استخراج Open Food Facts ======================

ALLERGEN_PATTERNS = [
    ("dairy", ("milk", "dairy", "lait", "lácteo", "lacteo", "حليب", "ألبان")),
    ("gluten", ("gluten", "wheat", "blé", "barley", "rye", "oats", "gluten", "قمح", "غلوتين")),
    ("peanut", ("peanut", "arachide", "cacahuete", "فول سوداني")),
    ("nuts", ("tree-nut", "nuts", "almond", "cashew", "hazelnut", "walnut", "pistachio", "pecan", "noisette", "مكسرات")),
    ("eggs", ("egg", "œuf", "oeuf", "huevo", "بيض")),
    ("fish", ("fish", "poisson", "pescado", "سمك")),
    ("sesame", ("sesame", "sésame", "سمسم")),
    ("soy", ("soy", "soja", "soya", "صويا")),
    ("shellfish", ("crustacean", "mollusc", "shellfish", "shrimp", "crab", "lobster", "قشريات", "رخويات")),
    ("mustard", ("mustard", "moutarde", "خردل")),
    ("celery", ("celery", "céleri", "كرفس")),
    ("sulphites", ("sulphur", "sulphite", "sulfite", "sulfuro", "كبريتيت")),
    ("lupin", ("lupin", "ترمس")),
]
ALLERGEN_ORDER = ["gluten", "dairy", "nuts", "peanut", "eggs", "fish", "sesame", "soy", "shellfish", "mustard", "celery", "sulphites", "lupin"]


def map_allergen_tags(tags):
    found = set()
    for t in tags or []:
        tl = str(t).lower()
        for code, patterns in ALLERGEN_PATTERNS:
            if any(p in tl for p in patterns):
                found.add(code)
    return [c for c in ALLERGEN_ORDER if c in found][:6]


def map_allergens_from_text(text):
    low = (text or "").lower()
    if not low:
        return []
    found = set()
    rules = {
        "dairy": ["milk", "whey", "casein", "caseinate", "cream", "butter", "cheese", "lactose", "yogurt", "yoghurt"],
        "gluten": ["wheat", "barley", "rye", "gluten", "malt", "semolina", "spelt", "oats"],
        "peanut": ["peanut"],
        "nuts": ["almond", "cashew", "hazelnut", "walnut", "pecan", "pistachio", "macadamia", "brazil nut", "pine nut"],
        "eggs": ["egg", "albumen", "mayonnaise"],
        "fish": ["fish", "tuna", "salmon", "anchovy", "sardine", "cod", "tilapia", "mackerel"],
        "sesame": ["sesame", "tahini"],
        "soy": ["soy", "soya", "soybean", "tofu"],
        "shellfish": ["shrimp", "crab", "lobster", "clam", "oyster", "mussel", "scallop", "crawfish", "prawn"],
    }
    for code, kws in rules.items():
        for kw in kws:
            if re.search(r"(?<![a-z])" + re.escape(kw), low):
                found.add(code)
                break
    return [c for c in ALLERGEN_ORDER if c in found][:6]


def parse_float(v):
    if v is None:
        return None
    if isinstance(v, (int, float)):
        f = float(v)
        return None if math.isnan(f) or math.isinf(f) else f
    s = str(v).strip().replace(",", ".")
    if not s:
        return None
    m = re.search(r"-?\d+(?:\.\d+)?", s)
    if not m:
        return None
    try:
        f = float(m.group(0))
        return None if math.isnan(f) or math.isinf(f) else f
    except ValueError:
        return None


def nutriment_sanity(kcal, protein, carbs, fat, fiber, sugar, sodium):
    """يعيد القيم المنقّاة أو None إن كانت غير مقبولة."""
    if kcal is None or kcal < 0 or kcal > 950:
        return None
    for v in (protein, carbs, fat):
        if v is None or v < -1 or v > 100:
            return None
    if fiber is None:
        fiber = 0.0
    if sugar is None:
        sugar = 0.0
    if sodium is None:
        sodium = 0.0
    if fiber < 0 or fiber > 100 or sugar < 0 or sugar > 100:
        return None
    if sodium < 0 or sodium > 60000:
        return None
    protein = max(0.0, min(100.0, protein))
    carbs = max(0.0, min(100.0, carbs))
    fat = max(0.0, min(100.0, fat))
    fiber = max(0.0, min(100.0, fiber))
    sugar = max(0.0, min(100.0, sugar))
    sodium = max(0.0, min(60000.0, sodium))
    macro_kcal = protein * 4 + carbs * 4 + fat * 9
    if kcal == 0 and macro_kcal > 60:
        return None
    if kcal > 0 and macro_kcal > kcal * 1.9 + 120:
        return None
    return round(kcal, 1), round(protein, 1), round(carbs, 1), round(fat, 1), round(fiber, 1), round(sugar, 1), round(sodium, 1)


def parse_off_nutriments(nutriments, category_id=None):
    if not nutriments:
        return None
    vals = {}
    for item in nutriments:
        if not item:
            continue
        name = item.get("name")
        val = item.get("100g")
        if name is None or val is None:
            continue
        try:
            v = float(val)
        except (TypeError, ValueError):
            continue
        if math.isnan(v) or math.isinf(v):
            continue
        if name in ("energy-kcal", "energy", "energy-kj", "proteins", "carbohydrates", "fat", "fiber", "sugars", "sodium", "salt"):
            if name == "energy":
                unit = (item.get("unit") or "").lower()
                vals["energy_kj" if unit == "kj" else "energy_kcal"] = v
            else:
                vals[name] = v
    kcal = vals.get("energy-kcal")
    if kcal is None and "energy_kj" in vals:
        kcal = vals["energy_kj"] / 4.184
    protein = vals.get("proteins")
    carbs = vals.get("carbohydrates")
    fat = vals.get("fat")
    fiber = vals.get("fiber", 0.0)
    sugar = vals.get("sugars", 0.0)
    # المشروبات (مياه/مشروبات غازية/عصائر): الملصقات لا تذكر البروتين والدهون عادةً فتُحسب صفراً
    if category_id in (2, 3, 4):
        if protein is None:
            protein = 0.0
        if fat is None:
            fat = 0.0
        if carbs is None and sugar > 0:
            carbs = sugar
        if kcal is None and carbs is not None:
            kcal = protein * 4 + carbs * 4 + fat * 9
    sodium = vals.get("sodium")
    if sodium is not None:
        sodium = sodium * 1000.0  # grams → mg
    elif "salt" in vals:
        sodium = vals["salt"] * 400.0  # salt g → sodium mg
    else:
        sodium = 0.0
    return nutriment_sanity(kcal, protein, carbs, fat, fiber, sugar, sodium)


def parse_off_serving(serving_quantity, serving_size, quantity):
    q = parse_float(serving_quantity)
    if q is not None and 1.0 <= q <= 2000.0:
        return round(q, 1)
    for text in (serving_size, quantity):
        if not text:
            continue
        s = str(text).lower().replace(",", ".")
        m = re.search(r"(\d+(?:\.\d+)?)\s*(g|gr|grams?|غ|ml|mlt|ml\.|مل|cl|oz|fl oz)\b", s)
        if m:
            v = float(m.group(1))
            unit = m.group(2)
            if v <= 0:
                continue
            if unit in ("cl",):
                v *= 10
            elif unit in ("oz",):
                v *= 28.35
            if 1.0 <= v <= 2000.0:
                return round(v, 1)
    return None


_LIQUID_UNIT_RE = re.compile(r"\d+(?:[.,]\d+)?\s*(?:ml|cl|l|fl\s*oz|litre|liter|litres|liters)\b")


def off_is_liquid(cat_tags, cats_text, serving_size, quantity, category_id):
    """السائل: فئات المشروبات، أو وحدة الحصة/العبوة بالملل/اللتر صراحةً، أو وسوم مشروب — وليس كل منتج ذُكر فيه الحليب."""
    if category_id in LIQUID_IDS:
        return True
    texts = " ".join(str(t) for t in (cat_tags or [])) + " " + (cats_text or "") + " " + (serving_size or "") + " " + (quantity or "")
    low = texts.lower()
    if _LIQUID_UNIT_RE.search(low):
        return True
    if category_id in (0, 1, 9, 22):
        return False
    return any(k in low for k in ("beverage", "drink", "juice", "soda", "water"))


def extract_off(parquet_path, work_dir, min_scans=15):
    """يقرأ parquet الخاص بـ OFF (محلياً) ويستخرج المنتجات المرشحة."""
    cache = os.path.join(work_dir, "off_extracted.pkl")
    if os.path.exists(cache) and not os.environ.get("QIWAM_REBUILD_OFF"):
        with open(cache, "rb") as f:
            return pickle.load(f)
    import duckdb
    t0 = time.time()
    con = duckdb.connect()
    con.execute("PRAGMA threads=8; PRAGMA memory_limit='8GB';")
    con.execute("SET lambda_syntax='ENABLE_SINGLE_ARROW'")
    # تصفية أولية سريعة داخل DuckDB: كود أرقام صالح الطول + ضمن نطاق الاهتمام
    country_list = ", ".join("'" + t + "'" for t in sorted(ARAB_COUNTRY_TAGS))
    prefix_list = ", ".join("'" + p + "'" for p in ARAB_GS1_PREFIXES)
    q = (
        "SELECT code, product_name, generic_name, brands, categories_tags, countries_tags, nutriments, "
        "serving_size, serving_quantity, quantity, allergens_tags, ingredients_text, unique_scans_n, lang "
        "FROM read_parquet(?) p "
        "WHERE length(trim(code)) IN (8, 12, 13, 14) AND regexp_matches(trim(code), '^[0-9]+$') AND ("
        f"len(list_filter(coalesce(countries_tags, []), x -> list_contains([{country_list}], x))) > 0 "
        f"OR len(list_filter(coalesce(product_name, []), x -> (coalesce(x.lang, '') LIKE 'ar%' OR regexp_matches(coalesce(x.text, ''), '{ARABIC_RE_SQL}')))) > 0 "
        f"OR substr(trim(code), 1, 3) IN ({prefix_list}) "
        f"OR coalesce(unique_scans_n, 0) >= {int(min_scans)})"
    )
    print("[OFF] duckdb filtering...", flush=True)
    rows = con.execute(q, [parquet_path]).fetchall()
    print(f"[OFF] candidates={len(rows)} in {time.time()-t0:.1f}s", flush=True)
    con.close()

    products = {}
    stats = Counter()
    n = len(rows)
    for idx, r in enumerate(rows):
        if idx % 100000 == 0 and idx:
            print(f"[OFF] processed {idx}/{n} kept={len(products)} t={time.time()-t0:.0f}s", flush=True)
        (code_raw, pn_list, gn_list, brands, cat_tags, country_tags, nutriments, serving_size,
         serving_quantity, quantity, allergens_tags, ingredients_list, scans, lang) = r
        stats["rows"] += 1
        code = normalize_barcode(code_raw)
        if code is None:
            stats["bad_barcode"] += 1
            continue
        country_tags = country_tags or []
        arab_country = any(t in ARAB_COUNTRY_TAGS for t in country_tags)
        arab_prefix = code[:3] in ARAB_GS1_PREFIXES
        # الاسم
        ar_name = ""
        main_name = ""
        other_name = ""
        for it in (pn_list or []):
            if not it:
                continue
            text = clean_text(it.get("text"))
            if not text:
                continue
            l = (it.get("lang") or "").lower()
            if l.startswith("ar") or has_arabic(text):
                if not ar_name:
                    ar_name = text
            elif l == "main":
                if not main_name:
                    main_name = text
            else:
                if not other_name or l == (lang or "").lower():
                    other_name = text
        name = ar_name or main_name or other_name
        if not name and gn_list:
            for it in gn_list:
                if it and it.get("text"):
                    name = clean_text(it.get("text"))
                    if name:
                        break
        if not name and brands:
            # بعض المنتجات (مثل Mirinda) تحمل علامة فقط دون product_name → نستخدم العلامة اسماً
            first_brand = clean_text(str(brands).split(",")[0])
            if first_brand and len(first_brand) >= 2 and first_brand.lower() not in ("none", "null", "unknown", "n/a"):
                name = first_brand
                stats["name_from_brand"] += 1
        if not name or len(name) < 2:
            stats["no_name"] += 1
            continue
        if name.lower() in ("unknown", "unknown product", "undefined", "product", "n/a", "na", "sans nom", "test"):
            stats["bad_name"] += 1
            continue
        if len(name) > 90:
            name = truncate(name, 90)
        is_arabic_name = has_arabic(name)
        scans_n = int(scans or 0)
        if not (arab_country or arab_prefix or is_arabic_name or scans_n >= min_scans):
            stats["out_of_scope"] += 1
            continue
        if is_excluded_off(cat_tags):
            stats["excluded"] += 1
            continue
        # الفئة أولاً: نستبعد وسوم الأبواب العامة المسببة للالتباس، ثم نصنّف بالوسوم أولاً والاسم كبديل
        clean_tags = [t for t in (cat_tags or []) if str(t).lower() not in OFF_NOISY_TAGS]
        cat_text = " ".join(str(t).replace("en:", "").replace("fr:", "").replace("de:", "").replace("es:", "").replace("it:", "").replace("-", " ") for t in clean_tags)
        category_id = classify_text(cat_text)
        if category_id == OTHER_ID:
            category_id = classify_text(name)
        # القيم الغذائية (مع تساهل المشروبات: البروتين/الدهون غير المذكورة = 0)
        nut = parse_off_nutriments(nutriments, category_id)
        if nut is None:
            stats["bad_nutrition"] += 1
            continue
        kcal, protein, carbs, fat, fiber, sugar, sodium = nut
        # العلامة التجارية
        brand = ""
        if brands:
            parts = [clean_text(p) for p in str(brands).split(",")]
            parts = [p for p in parts if p and len(p) >= 2]
            brand = ", ".join(parts[:2]) if parts else ""
            brand = truncate(brand, 48)
        # المكوّنات (يفضّل العربية)
        ingredients = ""
        ar_ing = ""
        first_ing = ""
        for it in (ingredients_list or []):
            if not it:
                continue
            text = clean_text(it.get("text"))
            if not text:
                continue
            if (it.get("lang") or "").lower().startswith("ar") or has_arabic(text):
                if not ar_ing:
                    ar_ing = text
            elif not first_ing:
                first_ing = text
        ingredients = truncate(ar_ing or first_ing, 120)
        # مسببات الحساسية
        allergens = map_allergen_tags(allergens_tags)
        if not allergens and ingredients:
            allergens = map_allergens_from_text(ingredients)[:4]
        # الحصة
        serving = parse_off_serving(serving_quantity, serving_size, quantity)
        liquid = off_is_liquid(cat_tags, cat_text, serving_size, quantity, category_id)
        if serving is None:
            serving = 250.0 if liquid else 100.0
        unit = "مل" if liquid else "غ"

        rec = {
            "barcode": code,
            "name": name,
            "brand": brand,
            "category": category_id,
            "kcal": kcal, "protein": protein, "carbs": carbs, "fat": fat,
            "fiber": fiber, "sugar": sugar, "sodium": sodium,
            "serving_size": serving, "serving_unit": unit,
            "ingredients": ingredients,
            "allergens": allergens,
            "popularity": scans_n,
            "source": "OFF",
            "arabic_name": is_arabic_name,
            "arab_country": arab_country,
        }
        score = off_score(rec)
        prev = products.get(code)
        if prev is None or score > prev[0]:
            if prev is not None:
                stats["off_dup"] += 1
            products[code] = (score, rec)
        stats["kept"] += 1
    # تحويل إلى قائمة
    out = [v[1] for v in products.values()]
    print(f"[OFF] done kept={len(out)} stats={dict(stats)} in {time.time()-t0:.0f}s", flush=True)
    with open(cache, "wb") as f:
        pickle.dump(out, f, protocol=4)
    return out


def off_score(rec):
    s = 30.0
    if rec["arabic_name"]:
        s += 100.0
    if rec["arab_country"]:
        s += 50.0
    if rec["ingredients"]:
        s += 5.0
    if rec["fiber"] > 0:
        s += 1.0
    if rec["sugar"] > 0:
        s += 1.0
    if rec["sodium"] > 0:
        s += 1.0
    s += min(rec["popularity"], 500) * 0.02
    return s


# ====================== استخراج USDA ======================

USDA_KCAL_IDS = ("1008", "2047", "2048")
USDA_NUTRIENT_IDS = {"1003": "protein", "1004": "fat", "1005": "carbs", "1079": "fiber", "1063": "sugar",
                     "2000": "sugar", "1093": "sodium", "1087": "calcium", "2033": "fiber"}


def clean_usda_brand(raw):
    if not raw:
        return ""
    b = clean_text(raw)
    b = re.sub(r",?\s+(inc\.?|incorporated|llc|l\.l\.c\.?|ltd\.?|limited|corp\.?|corporation|co\.?|company|sales|marketing|group|holdings?|international|usa|us|america|north america)\.?$", "", b, flags=re.I).strip(" ,.-")
    if b.isupper() and len(b) > 3:
        b = b.title()
    return truncate(b, 48)


def clean_usda_name(desc):
    n = clean_text(desc)
    if not n:
        return ""
    n = re.sub(r"\s+UPC\s*[:#]?\s*\d+\s*$", "", n, flags=re.I)
    n = re.sub(r"\s*,\s*GTIN\s*\d+\s*$", "", n, flags=re.I)
    # أسماء كلها أحرف كبيرة → Title Case لقراءة أفضل
    letters = [c for c in n if c.isalpha()]
    if letters and sum(1 for c in letters if c.isupper()) / len(letters) > 0.82 and len(n) > 6:
        n = n.title()
        n = re.sub(r"\b(\d+(?:\.\d+)?)\s*(Fl Oz|Oz|Lb|Lbs|G|Kg|Ml|L|Ct|Pk)\b", lambda m: m.group(1) + " " + m.group(2).lower(), n)
    n = MULTISPACE_RE.sub(" ", n).strip()
    return truncate(n, 90)


def extract_usda(usda_dir, work_dir, max_scans_dummy=None):
    cache = os.path.join(work_dir, "usda_extracted.pkl")
    if os.path.exists(cache) and not os.environ.get("QIWAM_REBUILD_USDA"):
        with open(cache, "rb") as f:
            return pickle.load(f)
    t0 = time.time()
    csv.field_size_limit(10 ** 9)

    # ---------- المسار 1: food.csv (الوصف) + branded_food.csv (اختيار أفضل صف لكل باركود) ----------
    desc = {}
    with open(os.path.join(usda_dir, "food.csv"), encoding="utf-8", errors="replace", newline="") as f:
        rd = csv.reader(f)
        hdr = next(rd)
        i_id = hdr.index("fdc_id")
        i_d = hdr.index("description")
        for r in rd:
            desc[r[i_id]] = r[i_d]
    print(f"[USDA] food descriptions={len(desc)} t={time.time()-t0:.0f}s", flush=True)

    chosen = {}  # barcode -> (score, row dict)
    stats = Counter()
    with open(os.path.join(usda_dir, "branded_food.csv"), encoding="utf-8", errors="replace", newline="") as f:
        rd = csv.DictReader(f)
        for r in rd:
            stats["rows"] += 1
            cat = r.get("branded_food_category") or ""
            if is_excluded_usda(cat):
                stats["excluded"] += 1
                continue
            gtin = r.get("gtin_upc") or ""
            code = normalize_barcode(gtin)
            if code is None:
                stats["bad_barcode"] += 1
                continue
            d = desc.get(r["fdc_id"], "")
            name = clean_usda_name(d)
            if not name or len(name) < 2:
                stats["no_name"] += 1
                continue
            brand = clean_usda_brand(r.get("brand_name") or r.get("brand_owner") or "")
            ingr = clean_text(r.get("ingredients") or "")
            score = 0.0
            if r.get("brand_name"):
                score += 3
            if brand:
                score += 1
            if ingr:
                score += 2
            if cat:
                score += 1
            try:
                ss = float(r.get("serving_size") or 0)
                if 1 <= ss <= 2000:
                    score += 1
            except ValueError:
                ss = 0
            # تفضيل التاريخ الأحدث قليلاً عند التساوي
            mod = r.get("modified_date") or ""
            prev = chosen.get(code)
            if prev is None or score > prev[0] or (score == prev[0] and mod > prev[1].get("_mod", "")):
                if prev is not None:
                    stats["usda_dup"] += 1
                r["_score"] = score
                r["_name"] = name
                r["_brand"] = brand
                r["_ingr"] = ingr
                r["_mod"] = mod
                chosen[code] = (score, r)
    print(f"[USDA] unique barcodes chosen={len(chosen)} stats={dict(stats)} t={time.time()-t0:.0f}s", flush=True)
    del desc

    fdc_to_code = {row["fdc_id"]: code for code, (_, row) in chosen.items()}

    # ---------- المسار 2: food_nutrient.csv — قيم غذائية للصفوف المختارة فقط ----------
    nutr = {}  # fdc_id -> dict
    with open(os.path.join(usda_dir, "food_nutrient.csv"), encoding="utf-8", errors="replace", newline="") as f:
        rd = csv.reader(f)
        hdr = next(rd)
        i_f = hdr.index("fdc_id")
        i_n = hdr.index("nutrient_id")
        i_a = hdr.index("amount")
        for r in rd:
            fid = r[i_f]
            if fid not in fdc_to_code:
                continue
            nid = r[i_n]
            if nid not in USDA_KCAL_IDS and nid not in USDA_NUTRIENT_IDS:
                continue
            try:
                amt = float(r[i_a])
            except (ValueError, TypeError):
                continue
            if math.isnan(amt) or math.isinf(amt):
                continue
            d = nutr.get(fid)
            if d is None:
                d = {}
                nutr[fid] = d
            if nid == "1008":
                d["kcal"] = amt
            elif nid in ("2047", "2048"):
                d.setdefault("kcal_alt", amt)
            elif nid == "1079":
                d["fiber"] = amt
            elif nid == "2033":
                d.setdefault("fiber", amt)
            elif nid == "1063":
                d["sugar"] = amt
            elif nid == "2000":
                d.setdefault("sugar", amt)
            else:
                key = USDA_NUTRIENT_IDS.get(nid)
                if key and key not in ("fiber", "sugar"):
                    d[key] = amt
    print(f"[USDA] nutrient rows collected fdc={len(nutr)} t={time.time()-t0:.0f}s", flush=True)

    # ---------- المسار 3: تجميع السجلات النهائية ----------
    out = []
    cat_counts = Counter()
    for code, (_, row) in chosen.items():
        fid = row["fdc_id"]
        d = nutr.get(fid)
        if not d:
            stats["no_nutrition"] += 1
            continue
        kcal = d.get("kcal", d.get("kcal_alt"))
        protein = d.get("protein")
        carbs = d.get("carbs")
        fat = d.get("fat")
        fiber = d.get("fiber", 0.0)
        sugar = d.get("sugar", 0.0)
        sodium = d.get("sodium", 0.0)  # mg
        san = nutriment_sanity(kcal, protein, carbs, fat, fiber, sugar, sodium)
        if san is None:
            stats["bad_nutrition"] += 1
            continue
        kcal, protein, carbs, fat, fiber, sugar, sodium = san
        name = row["_name"]
        brand = row["_brand"]
        ingr = truncate(row["_ingr"], 100)
        cat_src = row.get("branded_food_category") or ""
        category_id = classify_usda(cat_src, name)
        cat_counts[category_id] += 1
        allergens = map_allergens_from_text(ingr + " " + name)[:4]
        try:
            ss = float(row.get("serving_size") or 0)
        except ValueError:
            ss = 0
        ssu = (row.get("serving_size_unit") or "").lower()
        liquid = ssu in ("ml", "mlt", "fl oz") or category_id in LIQUID_IDS
        if not (1.0 <= ss <= 2000.0):
            ss = 250.0 if liquid else 100.0
        rec = {
            "barcode": code,
            "name": name,
            "brand": brand,
            "category": category_id,
            "kcal": kcal, "protein": protein, "carbs": carbs, "fat": fat,
            "fiber": fiber, "sugar": sugar, "sodium": sodium,
            "serving_size": round(ss, 1), "serving_unit": "مل" if liquid else "غ",
            "ingredients": ingr,
            "allergens": allergens,
            "popularity": 0,
            "source": "USDA",
            "arabic_name": has_arabic(name),
            "arab_country": False,
        }
        out.append(rec)
    print(f"[USDA] final kept={len(out)} stats={dict(stats)} t={time.time()-t0:.0f}s", flush=True)
    with open(cache, "wb") as f:
        pickle.dump(out, f, protocol=4)
    return out


# ====================== الدمج والبناء ======================

def merge_sources(off_list, usda_list):
    merged = {}
    for rec in off_list:
        code = rec["barcode"]
        merged[code] = (off_score(rec), rec)
    added = 0
    replaced = 0
    for rec in usda_list:
        code = rec["barcode"]
        usda_score = 35.0 + (5.0 if rec["ingredients"] else 0.0) + (2.0 if rec["fiber"] > 0 else 0.0) + (1.0 if rec["sugar"] > 0 else 0.0)
        prev = merged.get(code)
        if prev is None:
            merged[code] = (usda_score, rec)
            added += 1
        elif usda_score > prev[0]:
            merged[code] = (usda_score, rec)
            replaced += 1
    result = [v[1] for v in merged.values()]
    return result, {"usda_added": added, "usda_replaced": replaced}


def valid_record(rec):
    if rec["category"] not in CATEGORY_LABEL:
        return False
    if not rec["name"] or len(rec["name"]) < 2:
        return False
    if rec["kcal"] < 0 or rec["kcal"] > 950:
        return False
    for k in ("protein", "carbs", "fat"):
        if rec[k] < 0 or rec[k] > 100:
            return False
    if rec["fiber"] < 0 or rec["fiber"] > 100 or rec["sugar"] < 0 or rec["sugar"] >100:
        return False
    if rec["sodium"] < 0 or rec["sodium"] > 60000:
        return False
    if rec["serving_size"] <= 0 or rec["serving_size"] > 2000:
        return False
    if rec["serving_unit"] not in ("غ", "مل"):
        return False
    return True


# ====================== مرادفات البحث العربية (لاتيني → عربي) ======================
# تُضاف إلى عمود search فقط (لا تُغيَّر الأسماء المعروضة): تتيح لمن يبحث بالعربية إيجاد
# المنتجات المكتوبة أسماؤها بالإنجليزية (بيبسي → Pepsi، حليب → Milk، عصير → Juice ...).
SEARCH_ALIAS_GROUPS = [
    # علامات ومشروبات عربية/عالمية شائعة
    (r"(?<![a-z])pepsis?(?![a-z])", "بيبسي"),
    (r"(?<![a-z])mirindas?(?![a-z])", "ميرندا"),
    (r"(?<![a-z])coca cola(?![a-z])", "كوكاكولا كوكا كولا كوكا"),
    (r"(?<![a-z])cocacolas?(?![a-z])", "كوكاكولا كوكا كولا كوكا"),
    (r"(?<![a-z])cokes?(?![a-z])", "كوكاكولا كوكا"),
    (r"(?<![a-z])colas?(?![a-z])", "كولا"),
    (r"(?<![a-z])citruss?(?![a-z])", "حمضيات"),
    (r"(?<![a-z])fantas?(?![a-z])", "فانتا"),
    (r"(?<![a-z])sprites?(?![a-z])", "سبرايت"),
    (r"(?<![a-z0-9])7 ?up(?![a-z])", "سفن اب سفن أب"),
    (r"(?<![a-z])seven ?up(?![a-z])", "سفن اب سفن أب"),
    (r"(?<![a-z])mountain dew(?![a-z])", "ماونتن ديو"),
    (r"(?<![a-z])schweppes?(?![a-z])", "شويبس"),
    (r"(?<![a-z])red ?bull(?![a-z])", "ريد بول"),
    (r"(?<![a-z])monster(?![a-z])", "مونستر"),
    (r"(?<![a-z])vimtos?(?![a-z])", "فيمتو"),
    (r"(?<![a-z])barbican(?![a-z])", "بربيكان"),
    (r"(?<![a-z])kinza(?![a-z])", "كينزا"),
    (r"(?<![a-z])sting(?![a-z])", "ستينج"),
    (r"(?<![a-z])bison(?![a-z])", "بيسون"),
    (r"(?<![a-z])bugzy(?![a-z])", "باجزي"),
    (r"(?<![a-z])almarai(?![a-z])", "المراعي"),
    (r"(?<![a-z])nadec(?![a-z])", "نادك"),
    (r"(?<![a-z])lusines?(?![a-z])", "لوزين"),
    (r"(?<![a-z])lunas?(?![a-z])", "لونا"),
    (r"(?<![a-z])al ?rabies?(?![a-z])", "الربيع"),
    (r"(?<![a-z])al ?safi(?![a-z])", "الصافي"),
    (r"(?<![a-z])safios?(?![a-z])", "سافيو"),
    (r"(?<![a-z])berain(?![a-z])", "بيرين"),
    (r"(?<![a-z])nada(?![a-z])", "ندى"),
    (r"(?<![a-z])rani(?![a-z])", "راني"),
    (r"(?<![a-z])alsi(?![a-z])", "العيسائي"),
    (r"(?<![a-z])saudia(?![a-z])", "السعودية"),
    (r"(?<![a-z])alsafi(?![a-z])", "الصافي"),
    (r"(?<![a-z])goody(?![a-z])", "جودي"),
    (r"(?<![a-z])sunbulah(?![a-z])", "سنبلة"),
    (r"(?<![a-z])herfy(?![a-z])", "هرفي"),
    (r"(?<![a-z])americana(?![a-z])", "امريكانا"),
    (r"(?<![a-z])lipton(?![a-z])", "ليبتون"),
    (r"(?<![a-z])nescafes?(?![a-z])", "نسكافيه"),
    (r"(?<![a-z])nestles?(?![a-z])", "نستله"),
    (r"(?<![a-z])danones?(?![a-z])", "دانون"),
    (r"(?<![a-z])kit ?kats?(?![a-z])", "كيت كات"),
    (r"(?<![a-z])nutella(?![a-z])", "نوتيلا"),
    (r"(?<![a-z])oreos?(?![a-z])", "اوريو"),
    (r"(?<![a-z])lays?(?![a-z])", "ليز"),
    (r"(?<![a-z])doritos(?![a-z])", "دوريتوس"),
    (r"(?<![a-z])cheetos(?![a-z])", "شيتوس"),
    (r"(?<![a-z])pringles(?![a-z])", "برينجلز"),
    (r"(?<![a-z])cadbury(?![a-z])", "كادبوري"),
    (r"(?<![a-z])galaxy(?![a-z])", "جالاكسي"),
    (r"(?<![a-z])kinder(?![a-z])", "كيندر"),
    (r"(?<![a-z])ferrero(?![a-z])", "فيريرو"),
    (r"(?<![a-z])toblerone(?![a-z])", "توبليرون"),
    (r"(?<![a-z])twix(?![a-z])", "تويكس"),
    (r"(?<![a-z])snickers(?![a-z])", "سنيكرز"),
    (r"(?<![a-z])heinz(?![a-z])", "هاينز"),
    (r"(?<![a-z])maggi(?![a-z])", "ماجي"),
    (r"(?<![a-z])knorr(?![a-z])", "كنور"),
    # أطعمة ومشروبات عامة
    (r"(?<![a-z])milks?(?![a-z])", "حليب"),
    (r"(?<![a-z])laban(?![a-z])", "لبن"),
    (r"(?<![a-z])labneh(?![a-z])", "لبنه"),
    (r"(?<![a-z])yog(h)?urts?(?![a-z])", "زبادي"),
    (r"(?<![a-z])cheeses?(?![a-z])", "جبن"),
    (r"(?<![a-z])creams?(?![a-z])", "كريمه"),
    (r"(?<![a-z])butter(?![a-z])", "زبده"),
    (r"(?<![a-z])ghee(?![a-z])", "سمن"),
    (r"(?<![a-z])juices?(?![a-z])", "عصير"),
    (r"(?<![a-z])drinks?(?![a-z])", "مشروب"),
    (r"(?<![a-z])waters?(?![a-z])", "مياه"),
    (r"(?<![a-z])sodas?(?![a-z])", "مشروب غازي"),
    (r"(?<![a-z])coffees?(?![a-z])", "قهوه"),
    (r"(?<![a-z])teas?(?![a-z])", "شاي"),
    (r"(?<![a-z])breads?(?![a-z])", "خبز"),
    (r"(?<![a-z])cakes?(?![a-z])", "كيك"),
    (r"(?<![a-z])biscuits?(?![a-z])", "بسكويت"),
    (r"(?<![a-z])cookies?(?![a-z])", "كوكيز"),
    (r"(?<![a-z])chocolates?(?![a-z])", "شوكولاته"),
    (r"(?<![a-z])cand(y|ies)(?![a-z])", "حلوى"),
    (r"(?<![a-z])ice ?cream(?![a-z])", "ايس كريم"),
    (r"(?<![a-z])chips?(?![a-z])", "شيبس"),
    (r"(?<![a-z])rices?(?![a-z])", "ارز"),
    (r"(?<![a-z])pastas?(?![a-z])", "مكرونه"),
    (r"(?<![a-z])flours?(?![a-z])", "طحين"),
    (r"(?<![a-z])sugars?(?![a-z])", "سكر"),
    (r"(?<![a-z])salts?(?![a-z])", "ملح"),
    (r"(?<![a-z])honey(?![a-z])", "عسل"),
    (r"(?<![a-z])dates?(?![a-z])", "تمر"),
    (r"(?<![a-z])chickens?(?![a-z])", "دجاج"),
    (r"(?<![a-z])beef(?![a-z])", "لحم"),
    (r"(?<![a-z])meats?(?![a-z])", "لحم"),
    (r"(?<![a-z])fish(?![a-z])", "سمك"),
    (r"(?<![a-z])tunas?(?![a-z])", "تونه"),
    (r"(?<![a-z])eggs?(?![a-z])", "بيض"),
    (r"(?<![a-z])tomatoes?(?![a-z])", "طماطم"),
    (r"(?<![a-z])potatoes?(?![a-z])", "بطاطس"),
    (r"(?<![a-z])carrots?(?![a-z])", "جزر"),
    (r"(?<![a-z])onions?(?![a-z])", "بصل"),
    (r"(?<![a-z])garlic(?![a-z])", "ثوم"),
    (r"(?<![a-z])corns?(?![a-z])", "ذره"),
    (r"(?<![a-z])beans?(?![a-z])", "فاصوليا"),
    (r"(?<![a-z])lentils?(?![a-z])", "عدس"),
    (r"(?<![a-z])chickpeas?(?![a-z])", "حمص"),
    (r"(?<![a-z])almonds?(?![a-z])", "لوز"),
    (r"(?<![a-z])pistachios?(?![a-z])", "فستق"),
    (r"(?<![a-z])cashews?(?![a-z])", "كاجو"),
    (r"(?<![a-z])walnuts?(?![a-z])", "جوز"),
    (r"(?<![a-z])hazelnuts?(?![a-z])", "بندق"),
    (r"(?<![a-z])peanuts?(?![a-z])", "فول سوداني"),
    (r"(?<![a-z])sesame(?![a-z])", "سمسم"),
    (r"(?<![a-z])tahini(?![a-z])", "طحينه"),
    (r"(?<![a-z])halvah?(?![a-z])", "حلاوه"),
    (r"(?<![a-z])jams?(?![a-z])", "مربى"),
    (r"(?<![a-z])ketchup(?![a-z])", "كاتشب"),
    (r"(?<![a-z])mayonnaise(?![a-z])", "مايونيز"),
    (r"(?<![a-z])mustard(?![a-z])", "خردل"),
    (r"(?<![a-z])vinegar(?![a-z])", "خل"),
    (r"(?<![a-z])spices?(?![a-z])", "بهارات"),
    (r"(?<![a-z])peppers?(?![a-z])", "فلفل"),
    (r"(?<![a-z])cumin(?![a-z])", "كمون"),
    (r"(?<![a-z])cinnamon(?![a-z])", "قرفه"),
    (r"(?<![a-z])cardamom(?![a-z])", "هيل"),
    (r"(?<![a-z])ginger(?![a-z])", "زنجبيل"),
    (r"(?<![a-z])turmeric(?![a-z])", "كركم"),
    (r"(?<![a-z])strawberr(y|ies)(?![a-z])", "فراوله"),
    (r"(?<![a-z])mangos?(?![a-z])", "مانجو"),
    (r"(?<![a-z])oranges?(?![a-z])", "برتقال"),
    (r"(?<![a-z])apples?(?![a-z])", "تفاح"),
    (r"(?<![a-z])bananas?(?![a-z])", "موز"),
    (r"(?<![a-z])lemons?(?![a-z])", "ليمون"),
    (r"(?<![a-z])limes?(?![a-z])", "ليمون"),
    (r"(?<![a-z])pomegranates?(?![a-z])", "رمان"),
    (r"(?<![a-z])grapes?(?![a-z])", "عنب"),
    (r"(?<![a-z])olive oil(?![a-z])", "زيت زيتون"),
    (r"(?<![a-z])oils?(?![a-z])", "زيت"),
    (r"(?<![a-z])pizzas?(?![a-z])", "بيتزا"),
    (r"(?<![a-z])burgers?(?![a-z])", "برجر"),
    (r"(?<![a-z])shrimps?(?![a-z])", "روبيان"),
    (r"(?<![a-z])popcorn(?![a-z])", "فشار"),
    (r"(?<![a-z])crackers?(?![a-z])", "بسكويت"),
    (r"(?<![a-z])cereal(?![a-z])", "حبوب"),
    (r"(?<![a-z])oats?(?![a-z])", "شوفان"),
    (r"(?<![a-z])muesli(?![a-z])", "موسلي"),
    (r"(?<![a-z])granola(?![a-z])", "جرانولا"),
    (r"(?<![a-z])canned(?![a-z])", "معلب"),
    (r"(?<![a-z])frozen(?![a-z])", "مجمد"),
    (r"(?<![a-z])nuts?(?![a-z])", "مكسرات"),
]
SEARCH_ALIAS_PATTERNS = [
    (re.compile(pat), normalize_search(arabic))
    for pat, arabic in SEARCH_ALIAS_GROUPS
    if normalize_search(arabic)
]


def search_aliases(base_norm):
    """يُرجع نصوصاً عربية مطبَّعة تُلحق بعمود البحث حسب كلمات الاسم/العلامة."""
    out = []
    for pat, alias in SEARCH_ALIAS_PATTERNS:
        if pat.search(base_norm):
            out.append(alias)
    return " ".join(out)


def build(off_list, usda_list, out_db, out_meta, out_report, allow_incomplete=False):
    t0 = time.time()
    merged, merge_stats = merge_sources(off_list, usda_list)
    rows = [r for r in merged if valid_record(r)]
    rows.sort(key=lambda r: r["barcode"])
    invalid_barcodes = sum(1 for r in rows if normalize_barcode(r["barcode"]) != r["barcode"] or not ean_valid(r["barcode"]))
    duplicate_barcodes = len(rows) - len({r["barcode"] for r in rows})
    print(f"[DB] barcodes: total={len(rows)} invalid={invalid_barcodes} duplicates={duplicate_barcodes}", flush=True)
    if invalid_barcodes or duplicate_barcodes:
        raise SystemExit("فشل التحقق من الباركودات (غير صالح أو مكرر)")

    # ---------- SQLite ----------
    os.makedirs(os.path.dirname(out_db), exist_ok=True)
    tmp_db = out_db + ".building"
    if os.path.exists(tmp_db):
        os.remove(tmp_db)
    con = sqlite3.connect(tmp_db)
    cur = con.cursor()
    cur.executescript("""
        PRAGMA journal_mode=OFF;
        PRAGMA synchronous=OFF;
        PRAGMA temp_store=MEMORY;
        PRAGMA page_size=4096;
        CREATE TABLE products (
            barcode TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            search TEXT NOT NULL,
            brand TEXT NOT NULL DEFAULT '',
            category INTEGER NOT NULL,
            kcal REAL NOT NULL,
            protein REAL NOT NULL,
            carbs REAL NOT NULL,
            fat REAL NOT NULL,
            fiber REAL NOT NULL DEFAULT 0,
            sugar REAL NOT NULL DEFAULT 0,
            sodium REAL NOT NULL DEFAULT 0,
            serving_size REAL NOT NULL DEFAULT 100,
            serving_unit TEXT NOT NULL DEFAULT 'غ',
            ingredients TEXT NOT NULL DEFAULT '',
            allergens TEXT NOT NULL DEFAULT '',
            popularity INTEGER NOT NULL DEFAULT 0
        ) WITHOUT ROWID;
    """)
    batch = []
    cat_counts = Counter()
    src_counts = Counter()
    lang_counts = Counter()
    brand_counts = Counter()
    arab_total = 0
    arab_country_n = 0
    prefix_counts = Counter()
    alias_products = 0
    for rec in rows:
        base_norm = normalize_search((rec["name"] or "") + " " + (rec["brand"] or ""))
        search = normalize_search(" ".join([rec["name"], rec["brand"], rec["barcode"]]))
        alias = search_aliases(base_norm)
        if alias:
            search = search + " " + alias
            alias_products += 1
        batch.append((
            rec["barcode"], rec["name"], search, rec["brand"], rec["category"],
            float(rec["kcal"]), float(rec["protein"]), float(rec["carbs"]), float(rec["fat"]),
            float(rec["fiber"]), float(rec["sugar"]), float(rec["sodium"]),
            float(rec["serving_size"]), rec["serving_unit"], rec["ingredients"] or "",
            ",".join(rec["allergens"] or []), int(rec["popularity"]),
        ))
        cat_counts[rec["category"]] += 1
        src_counts[rec["source"]] += 1
        lang_counts["ar" if rec["arabic_name"] else "latin"] += 1
        if rec["brand"]:
            brand_counts[rec["brand"]] += 1
        if rec.get("arab_country"):
            arab_country_n += 1
        if rec.get("arab_country") or rec.get("arabic_name"):
            arab_total += 1
        pfx = rec["barcode"][:3]
        if pfx in ARAB_GS1_PREFIXES:
            prefix_counts[pfx] += 1
        if len(batch) >= 4000:
            cur.executemany("INSERT OR REPLACE INTO products VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", batch)
            batch.clear()
    if batch:
        cur.executemany("INSERT OR REPLACE INTO products VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", batch)
        batch.clear()
    print(f"[DB] inserted {len(rows)} rows t={time.time()-t0:.0f}s", flush=True)
    cur.executescript("""
        CREATE INDEX idx_products_category ON products(category, popularity DESC, name);
        CREATE INDEX idx_products_popularity ON products(popularity DESC, name);
        CREATE TABLE categories (id INTEGER PRIMARY KEY, label TEXT NOT NULL, cnt INTEGER NOT NULL);
        CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT);
    """)
    cur.executemany("INSERT INTO categories VALUES (?,?,?)", [(cid, label, int(cat_counts.get(cid, 0))) for cid, label in CATEGORIES])
    sources_text = "Open Food Facts (ODbL) + USDA FoodData Central Branded Foods (CC0)"
    meta_rows = [
        ("version", CATALOG_VERSION),
        ("built_at", BUILT_AT),
        ("total", str(len(rows))),
        ("sources", sources_text),
        ("source_off", str(src_counts.get("OFF", 0))),
        ("source_usda", str(src_counts.get("USDA", 0))),
        ("arabic_names", str(lang_counts.get("ar", 0))),
        ("arab_products", str(arab_total)),
    ]
    cur.executemany("INSERT INTO meta VALUES (?,?)", meta_rows)
    con.commit()
    cur.execute("VACUUM")
    con.commit()
    cur.execute("PRAGMA optimize")
    con.commit()
    con.close()
    os.replace(tmp_db, out_db)
    db_size = os.path.getsize(out_db)

    # ---------- عينات متنوعة (للاختبارات والتحقق): عالمية شائعة + عربية/خليجية + من كل فئة ----------
    samples = []
    seen = set()

    def add_row(rec):
        code = rec["barcode"]
        if code in seen or len(samples) >= 40:
            return
        seen.add(code)
        samples.append({
            "barcode": code, "name": rec["name"], "brand": rec["brand"],
            "category": CATEGORY_LABEL[rec["category"]], "kcal": round(float(rec["kcal"]), 1),
            "source": rec["source"],
        })

    by_pop = sorted(rows, key=lambda r: (-int(r["popularity"]), r["name"]))
    for r in by_pop[:8]:
        add_row(r)
    for r in [x for x in by_pop if x.get("arabic_name")][:14]:
        add_row(r)
    for r in [x for x in by_pop if x.get("arab_country") and not x.get("arabic_name")][:10]:
        add_row(r)
    for cid, _ in CATEGORIES:
        cand = sorted([r for r in rows if r["category"] == cid], key=lambda r: (-int(r["popularity"]), r["name"]))
        if cand:
            add_row(cand[0])

    meta = {
        "version": CATALOG_VERSION,
        "builtAt": BUILT_AT,
        "total": len(rows),
        "categories": [{"id": cid, "label": label, "count": int(cat_counts.get(cid, 0))} for cid, label in CATEGORIES],
        "sources": sources_text,
        "sourceCounts": {"openFoodFacts": int(src_counts.get("OFF", 0)), "usda": int(src_counts.get("USDA", 0))},
        "arabicNames": int(lang_counts.get("ar", 0)),
        "arabProducts": arab_total,
        "arabCountryTagged": arab_country_n,
        "gs1PrefixCounts": {p: int(prefix_counts.get(p, 0)) for p in ARAB_GS1_PREFIXES},
        "samples": samples,
        "topBrands": [{"brand": b, "count": c} for b, c in brand_counts.most_common(30)],
    }
    os.makedirs(os.path.dirname(out_meta), exist_ok=True)
    with open(out_meta, "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=1)

    report = {
        "version": CATALOG_VERSION,
        "builtAt": BUILT_AT,
        "total": len(rows),
        "dbSizeBytes": db_size,
        "offInput": len(off_list),
        "usdaInput": len(usda_list),
        "merge": merge_stats,
        "invalidBarcodes": invalid_barcodes,
        "duplicateBarcodes": duplicate_barcodes,
        "sourceCounts": dict(src_counts),
        "language": dict(lang_counts),
        "arabProducts": arab_total,
        "arabCountryTagged": arab_country_n,
        "gs1PrefixCounts": {p: int(prefix_counts.get(p, 0)) for p in ARAB_GS1_PREFIXES},
        "searchAliasProducts": alias_products,
        "categoryCounts": {CATEGORY_LABEL[cid]: int(cat_counts.get(cid, 0)) for cid, _ in CATEGORIES},
        "topBrands": [{"brand": b, "count": c} for b, c in brand_counts.most_common(40)],
        "samples": samples,
        "buildSeconds": round(time.time() - t0, 1),
    }
    if out_report:
        os.makedirs(os.path.dirname(out_report), exist_ok=True)
        with open(out_report, "w", encoding="utf-8") as f:
            json.dump(report, f, ensure_ascii=False, indent=1)
    print(f"[DB] done total={len(rows)} size={db_size/1048576:.1f}MB in {time.time()-t0:.0f}s", flush=True)
    return report


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--off", default=os.path.join(os.environ.get("TEMP", ""), "opencode", "qiwam_catalog", "off_food.parquet"))
    ap.add_argument("--usda", default=os.path.join(os.environ.get("TEMP", ""), "opencode", "qiwam_catalog", "usda"))
    ap.add_argument("--work", default=os.path.join(os.environ.get("TEMP", ""), "opencode", "qiwam_catalog", "work"))
    ap.add_argument("--out-db", default="app/src/main/assets/data/barcode_catalog.db")
    ap.add_argument("--out-meta", default="app/src/main/assets/data/barcode_catalog_meta.json")
    ap.add_argument("--report", default="docs/benchmarks/phase48_catalog_build_report.json")
    ap.add_argument("--min-scans", type=int, default=5)
    ap.add_argument("--only-off", action="store_true")
    ap.add_argument("--only-usda", action="store_true")
    ap.add_argument("--merge-only", action="store_true", help="إعادة الدمج من الكاش فقط")
    args = ap.parse_args()
    os.makedirs(args.work, exist_ok=True)

    off_list, usda_list = [], []
    if args.only_off:
        off_list = extract_off(args.off, args.work, args.min_scans)
        print("OFF records:", len(off_list), "categories:", Counter(r["category"] for r in off_list).most_common(30))
        print("OFF arabic_name:", sum(1 for r in off_list if r["arabic_name"]), "arab_country:", sum(1 for r in off_list if r["arab_country"]))
        return
    if args.only_usda:
        usda_list = extract_usda(args.usda, args.work)
        print("USDA records:", len(usda_list), "categories:", Counter(r["category"] for r in usda_list).most_common(30))
        return
    if args.merge_only:
        with open(os.path.join(args.work, "off_extracted.pkl"), "rb") as f:
            off_list = pickle.load(f)
        with open(os.path.join(args.work, "usda_extracted.pkl"), "rb") as f:
            usda_list = pickle.load(f)
    else:
        off_list = extract_off(args.off, args.work, args.min_scans)
        usda_list = extract_usda(args.usda, args.work)
    report = build(off_list, usda_list, args.out_db, args.out_meta, args.report)
    print(json.dumps({k: report[k] for k in ("total", "dbSizeBytes", "sourceCounts", "language", "categoryCounts")}, ensure_ascii=False, indent=1))


if __name__ == "__main__":
    main()
