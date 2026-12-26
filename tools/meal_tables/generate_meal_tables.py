# -*- coding: utf-8 -*-
"""
مولّد «جداول التغذية المحسوبة» لتطبيق قِوام — المرحلة 35.

يقرأ قيم المكوّنات لكل 100غ من ingredients.json (USDA SR Legacy)، يبني الوصفات،
ويحسب منها كل الأرقام (سعرات، بروتين، كارب، دهون، ألياف، سكريات، صوديوم،
دهون مشبعة، وبقية المعادن والفيتامينات) لكل وجبة وكل تشكيلة وكل جدول.

المخرج: app/src/main/assets/data/nutrition/meal_tables.json
التشغيل:  python tools/meal_tables/generate_meal_tables.py
"""
import io
import json
import os
import math
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ING_PATH = os.path.join(HERE, "ingredients.json")
OUT_PATH = os.path.join(
    ROOT, "app", "src", "main", "assets", "data", "nutrition", "meal_tables.json"
)

CALORIE_LEVELS = [1600, 2000, 2500, 3000, 3500]

# ترتيب الأنواع صارم: 0 فطور، 1 غداء، 2 عشاء، 3 سناك
GOALS = [
    dict(
        id="cut", name="تنشيف", subtitle="خسارة دهون مع الحفاظ على العضلات",
        description="عجز حراري مدروس مع بروتين مرتفع (30%) وكارب متوسط (40%) ودهون معتدلة (30%) للحفاظ على الكتلة العضلية والشبع.",
        color="#1F9D6B", proteinRatio=30, carbsRatio=40, fatRatio=30,
        recommendedCalories=[1600, 2000, 2500],
        tips=[
            "وزن نفسك صباحاً على الريق مرة أو مرتين أسبوعياً ولا تحكم من يوم واحد.",
            "وزّع البروتين على 4 وجبات (من 25 إلى 40 غ لكل وجبة) للحفاظ على العضلات.",
            "لا تنزل بالسعرات تحت 1600 للرجال أو 1200 للنساء دون إشراف مختص.",
            "اشرب من 30 إلى 35 مل ماء لكل كغ من وزنك، وقلّل السعرات السائلة.",
        ],
    ),
    dict(
        id="maintain", name="محافظة", subtitle="توازن غذائي مستدام للوزن والنشاط",
        description="توزيع متوازن: بروتين 25% وكارب 45% ودهون 30% لدعم الطاقة اليومية والتمارين مع ثبات الوزن.",
        color="#3D7FD9", proteinRatio=25, carbsRatio=45, fatRatio=30,
        recommendedCalories=[2000, 2500],
        tips=[
            "ثبّت مواعيد الوجبات تقريباً يومياً لتنتظم إشارات الجوع والشبع.",
            "اجعل نصف الطبق خضاراً أو سلطة، وربعه بروتيناً، وربعه نشويات كاملة.",
            "راقب الوزن أسبوعياً؛ إن تغيّر كيلو أو كيلوان في الشهر فعدّل النشويات لا الوجبة كاملة.",
            "الماء والنوم من 7 إلى 9 ساعات جزء من الخطة وليسا اختيارياً.",
        ],
    ),
    dict(
        id="bulk", name="تضخيم", subtitle="فائض حراري نظيف لبناء العضلات",
        description="فائض حراري تدريجي مع كارب مرتفع (50%) وبروتين 25% ودهون 25% لبناء العضلات بأقل تراكم للدهون.",
        color="#E3942B", proteinRatio=25, carbsRatio=50, fatRatio=25,
        recommendedCalories=[3000, 3500],
        tips=[
            "ارفع السعرات تدريجياً (بمقدار 200 إلى 300 سعرة أسبوعياً) حتى لا يزيد الوزن بسرعة مفرطة.",
            "ركّز على 1.6 إلى 2.2 غ بروتين لكل كغ من وزنك ووزّعها على 4 إلى 5 وجبات.",
            "تناول النشويات حول التمرين (قبل ساعة إلى ساعتين وبعده) لدعم الأداء والتعافي.",
            "إن زاد الوزن أكثر من 0.5% من وزن الجسم أسبوعياً فقلّل الكارب قليلاً.",
        ],
    ),
]

LEVEL_NOTES = {
    "cut": {
        1600: "خطة تنشيف منخفضة السعرات — مناسبة لاحتياج منخفض ونشاط خفيف أو لأجسام أصغر.",
        2000: "خطة التنشيف الأكثر شيوعاً — عجز معتدل مع بروتين مرتفع.",
        2500: "تنشيف لنشاط متوسط إلى عالٍ أو أوزان أكبر — نفس جودة الطعام بحصص أكبر.",
        3000: "تنشيف رياضي نشط جداً — تمرين مكثف أو عمل بدني يومي.",
        3500: "تنشيف للنشيطين جداً والرياضيين ذوي الإنفاق العالي — بإشراف مختص.",
    },
    "maintain": {
        1600: "محافظة خفيفة لأجسام صغيرة أو نمط حياة خامل.",
        2000: "محافظة خفيفة إلى متوسطة — مناسبة لمعظم النساء النشيطات قليلاً.",
        2500: "المحافظة الأكثر شيوعاً للرجال متوسطي النشاط والنساء النشيطات.",
        3000: "محافظة لنشاط عالٍ وتدريب شبه يومي.",
        3500: "محافظة لعمل بدني شاق أو تدريب يومي مكثف.",
    },
    "bulk": {
        1600: "تضخيم خفيف — للمبتدئين أصحاب الأجسام الصغيرة.",
        2000: "تضخيم نظيف هادئ — فائض صغير لمن يبدأ من وزن منخفض.",
        2500: "تضخيم للمبتدئين — فائض معتدل مع 4 وجبات مشبعة.",
        3000: "التضخيم الأكثر شيوعاً — 4–5 وجبات عالية الطاقة.",
        3500: "تضخيم مكثف — للرياضيين النشيطين جداً ومن يجد صعوبة في زيادة الوزن.",
    },
}


def P(name, desc, image, ings, time="", note=""):
    return dict(name=name, desc=desc, image=image, ings=ings, time=time, note=note)


# الوصفات: الكميات بالغرام لحصة قياسية واحدة، ثم تُقاس آلياً لكل جدول.
RECIPES = {
    # ================= تنشيف =================
    "scrambled_eggs_toast": P(
        "بيض مخفوق بالخضار مع توست أسمر",
        "بيض كامل وبياض بيض مع طماطم وخيار وتوست أسمر — فطور غني بالبروتين ومنخفض الدهون.",
        "eggs_toast.webp",
        {"egg_whole": 100, "egg_white": 66, "ww_bread": 60, "tomato": 100, "cucumber": 60, "olive_oil": 5, "parsley": 5},
        time="7:00 ص", note="أول اليوم",
    ),
    "chicken_rice_salad_cut": P(
        "صدر دجاج مشوي مع أرز بسمتي وسلطة",
        "صدر دجاج مشوي قليل الدهون مع أرز أبيض وجزر وكوسا وسلطة خضراء بزيت الزيتون.",
        "chicken_rice_salad.webp",
        {"chicken_breast": 140, "rice_white": 150, "carrot": 50, "zucchini": 60, "olive_oil": 12,
         "lettuce": 60, "cucumber": 60, "tomato": 80, "lemon_juice": 10},
        time="1:00 م", note="الوجبة الرئيسية",
    ),
    "lentil_soup_tuna_toast": P(
        "شوربة عدس دافئة مع تونة وتوست أسمر",
        "عدس مطبوخ بالطماطم والجزر والبصل مع تونة معلبة بالماء وتوست أسمر وسلطة خفيفة.",
        "lentil_soup_tuna.webp",
        {"lentils": 200, "tomato": 80, "onion": 40, "carrot": 40, "olive_oil": 8, "ww_bread": 30,
         "tuna": 80, "lettuce": 50, "cucumber": 50, "lemon_juice": 10},
        time="7:30 م", note="عشاء مشبع",
    ),
    "greek_yogurt_berries": P(
        "زبادي يوناني بالفراولة والتوت واللوز",
        "زبادي يوناني قليل الدسم مع فراولة وتوت أزرق ورشة عسل ولوز — سناك غني بالبروتين والكالسيوم.",
        "yogurt_berries.webp",
        {"greek_yogurt": 170, "strawberry": 120, "blueberry": 50, "almonds": 15, "honey": 5},
        time="4:30 م", note="سناك ما بعد التمرين",
    ),
    "shakshuka_pita": P(
        "شكشوكة البيض بالطماطم مع خبز عربي أسمر",
        "بيض كامل وبياض بيض مطبوخ بصلصة الطماطم والبصل والكوسا مع خبز عربي أسمر وبقدونس.",
        "shakshuka.webp",
        {"egg_whole": 100, "egg_white": 99, "tomato": 150, "onion": 40, "zucchini": 50, "olive_oil": 2,
         "pita_ww": 60, "parsley": 5},
        time="7:00 ص", note="فطور متوسطي",
    ),
    "steak_potato_salad": P(
        "ستيك لحم مشوي مع بطاطا مشوية وفاصوليا خضراء",
        "ستيك بقري مشوي مع بطاطا مشوية وفاصوليا خضراء وسلطة بالليمون وزيت الزيتون.",
        "steak_potato.webp",
        {"beef_steak": 130, "potato": 200, "green_beans": 100, "olive_oil": 5, "lettuce": 60,
         "tomato": 80, "lemon_juice": 10},
        time="1:00 م", note="غداء غني بالحديد",
    ),
    "tuna_salad_toast": P(
        "تونة مع سلطة أفوكادو وتوست أسمر",
        "تونة معلبة بالماء مع خس وخيار وطماطم وأفوكادو وتوست أسمر وزيت زيتون وليمون.",
        "tuna_salad_toast.webp",
        {"tuna": 130, "lettuce": 80, "cucumber": 80, "tomato": 100, "avocado": 30, "ww_bread": 45,
         "olive_oil": 2, "lemon_juice": 10},
        time="7:30 م", note="عشاء خفيف",
    ),
    "apple_nuts": P(
        "تفاح مع زبدة الفول السوداني والجوز",
        "تفاحة مع زبدة فول سوداني طبيعية وقليل من الجوز — طاقة بطيئة وألياف ودهون صحية.",
        "apple_nuts.webp",
        {"apple": 180, "peanut_butter": 10, "walnuts": 6},
        time="4:30 م", note="سناك قبل التمرين",
    ),
    "oatmeal_banana_milk": P(
        "شوفان بالحليب والموز واللوز",
        "شوفان مطبوخ بحليب قليل الدسم مع موز ورشة عسل ولوز — فطور غني بالألياف والكارب المعقد.",
        "oatmeal_banana.webp",
        {"oats": 50, "milk_lowfat": 220, "banana": 100, "almonds": 15, "honey": 5},
        time="7:00 ص", note="فطور عملي",
    ),
    "chicken_pasta_lunch": P(
        "مكرونة بالدجاج المشوي وصلصة الطماطم",
        "مكرونة مطبوخة مع صدر دجاج مشوي وصلصة طماطم وكوسا ومشروم وسلطة جانبية.",
        "chicken_pasta.webp",
        {"pasta": 140, "chicken_breast": 160, "tomato_sauce": 120, "zucchini": 80, "mushroom": 60,
         "olive_oil": 10, "lettuce": 50, "cucumber": 50},
        time="1:00 م", note="غداء سريع",
    ),
    "eggwhite_omelette_toast": P(
        "عجة بياض البيض بالسبانخ والجبن مع توست",
        "عجة من بياض البيض والبيض الكامل بالسبانخ والمشروم وجبنة الفيتا مع توست أسمر وسلطة.",
        "omelette_toast.webp",
        {"egg_whole": 50, "egg_white": 132, "spinach": 80, "mushroom": 60, "feta": 40, "ww_bread": 45,
         "olive_oil": 6, "cucumber": 60, "tomato": 80},
        time="7:30 م", note="عشاء عالي البروتين",
    ),
    "yogurt_cucumber_toast": P(
        "زبادي يوناني بالخيار مع توست أسمر",
        "زبادي يوناني مع خيار وطماطم وبقدونس وزيت زيتون وتوست أسمر — سناك خفيف ومنعش.",
        "yogurt_cucumber_toast.webp",
        {"greek_yogurt": 150, "cucumber": 100, "ww_bread": 30, "olive_oil": 6, "tomato": 80, "parsley": 5},
        time="4:30 م", note="سناك منعش",
    ),
    # ================= محافظة =================
    "foul_boiled_egg_pita": P(
        "فول مدمس مع بيض مسلوق وخبز عربي أسمر",
        "فول مدمس بزيت الزيتون والليمون مع بيضتين مسلوقتين وخبز عربي أسمر وطماطم وخيار.",
        "foul_eggs.webp",
        {"fava_beans": 200, "egg_boiled": 150, "pita_ww": 45, "olive_oil": 9, "tomato": 100,
         "cucumber": 60, "lemon_juice": 10, "parsley": 5},
        time="7:00 ص", note="فطور سعودي أصيل",
    ),
    "kabsa_chicken": P(
        "كبسة دجاج بالأرز والزبيب واللوز",
        "فخذ دجاج مشوي مع أرز أبيض وجزر وبصل وزبيب ولوز وزيت زيتون وسلطة خضراء.",
        "kabsa_chicken.webp",
        {"chicken_thigh": 180, "rice_white": 150, "carrot": 50, "onion": 30, "olive_oil": 13,
         "raisins": 10, "almonds": 15, "lettuce": 60, "cucumber": 60, "tomato": 80},
        time="1:00 م", note="الوجبة الرئيسية",
    ),
    "lentil_stew_yogurt_toast": P(
        "يخنة عدس بالخضار مع خبز عربي وزبادي",
        "عدس مطبوخ مع بطاطا وجزر وكوسا وسبانخ وزيت زيتون، يُقدَّم مع خبز عربي أسمر وزبادي يوناني.",
        "lentil_stew_toast.webp",
        {"lentils": 180, "potato": 100, "carrot": 50, "zucchini": 60, "spinach": 50, "olive_oil": 9,
         "pita_ww": 30, "greek_yogurt": 130},
        time="7:30 م", note="عشاء نباتي مشبع",
    ),
    "banana_dates_milk": P(
        "موز وتمر مع حليب قليل الدسم ولوز",
        "موزة وثلاث تمرات مع كوب حليب قليل الدسم وحفنة لوز — سناك طاقة طبيعي قبل التمرين.",
        "banana_dates_milk.webp",
        {"banana": 100, "dates": 24, "milk_lowfat": 120, "almonds": 15},
        time="4:30 م", note="قبل التمرين",
    ),
    "avocado_toast_egg": P(
        "توست أفوكادو مع البيض والفيتا",
        "توست أسمر مع أفوكادو مهروس وبيض كامل وطماطم وجبنة فيتا وليمون.",
        "avocado_toast_egg.webp",
        {"ww_bread": 75, "avocado": 55, "egg_whole": 100, "tomato": 80, "lemon_juice": 10, "feta": 15},
        time="7:00 ص", note="فطور عصري",
    ),
    "chicken_bulgur_salad": P(
        "سلطة برغل بالدجاج المشوي والحمص",
        "برغل مطبوخ مع صدر دجاج مشوي وحمص وخس وطماطم وخيار وبقدونس وزيت زيتون وليمون.",
        "chicken_bulgur_salad.webp",
        {"chicken_breast": 120, "bulgur": 260, "chickpeas": 100, "lettuce": 60, "tomato": 100,
         "cucumber": 60, "olive_oil": 6, "lemon_juice": 10, "parsley": 5},
        time="1:00 م", note="غداء متوسطي",
    ),
    "steak_potato_veg": P(
        "ستيك لحم مع بطاطا مشوية وبروكلي",
        "ستيك بقري مشوي مع بطاطا مشوية وبروكلي وجزر وزيت زيتون.",
        "steak_potato.webp",
        {"beef_steak": 110, "potato": 200, "broccoli": 100, "carrot": 60, "olive_oil": 5},
        time="7:30 م", note="عشاء غني بالبروتين",
    ),
    "yogurt_walnut_honey": P(
        "زبادي يوناني بالعسل والجوز والفراولة",
        "زبادي يوناني مع عسل وجوز وفراولة وموز — توازن بروتين ودهون صحية.",
        "yogurt_berries.webp",
        {"greek_yogurt": 170, "honey": 15, "walnuts": 8, "strawberry": 100, "banana": 80},
        time="4:30 م", note="سناك متوازن",
    ),
    "oatmeal_berries_milk": P(
        "شوفان بالحليب والتوت والموز",
        "شوفان مطبوخ بحليب قليل الدسم مع توت أزرق وموز ولوز وعسل.",
        "oatmeal_berries.webp",
        {"oats": 55, "milk_lowfat": 220, "blueberry": 60, "banana": 60, "almonds": 12, "honey": 3},
        time="7:00 ص", note="فطور غني بالألياف",
    ),
    "chicken_club_sandwich": P(
        "ساندويتش دجاج مشوي بخبز أسمر مع سلطة",
        "ثلاث شرائح توست أسمر مع صدر دجاج مشوي وخس وطماطم وخيار وموزاريلا وأفوكادو.",
        "chicken_sandwich.webp",
        {"ww_bread": 70, "chicken_breast": 140, "lettuce": 50, "tomato": 80, "cucumber": 60,
         "mozzarella": 30, "olive_oil": 8, "avocado": 50},
        time="1:00 م", note="غداء سريع",
    ),
    "tuna_pasta_tomato": P(
        "مكرونة بالتونة وصلصة الطماطم",
        "مكرونة مطبوخة مع تونة معلبة بالماء وصلصة طماطم وكوسا ومشروم وسبانخ وزيت زيتون.",
        "tuna_pasta.webp",
        {"pasta": 160, "tuna": 100, "tomato_sauce": 150, "zucchini": 80, "mushroom": 60,
         "olive_oil": 10, "spinach": 50},
        time="7:30 م", note="عشاء سريع",
    ),
    "orange_almonds": P(
        "برتقال مع اللوز والتمر",
        "برتقالة كبيرة مع حفنة لوز وتمرتين — فيتامين C وألياف وطاقة سريعة.",
        "orange_almonds.webp",
        {"orange": 150, "almonds": 20, "dates": 16},
        time="4:30 م", note="سناك منعش",
    ),
    # ================= تضخيم =================
    "oat_dates_banana_milk": P(
        "شوفان بالحليب الكامل والموز والتمر وزبدة الفول السوداني",
        "شوفان بالحليب كامل الدسم مع موز وتمر ولوز وعسل وزبدة فول سوداني — فطور عالي الطاقة.",
        "oatmeal_banana.webp",
        {"oats": 75, "milk_whole": 250, "banana": 100, "dates": 16, "almonds": 6, "honey": 8,
         "peanut_butter": 10},
        time="7:00 ص", note="فطور التضخيم",
    ),
    "kabsa_bulk": P(
        "كبسة دجاج غنية بالأرز والزبيب واللوز",
        "فخذ دجاج مشوي مع كمية وفيرة من الأرز الأبيض والجزر والزبيب واللوز وزيت زيتون وسلطة.",
        "kabsa_chicken.webp",
        {"chicken_thigh": 200, "rice_white": 300, "carrot": 60, "raisins": 25, "almonds": 15,
         "olive_oil": 4, "lettuce": 60, "tomato": 80},
        time="1:00 م", note="غداء عالي الكارب",
    ),
    "steak_potato_bread_yogurt": P(
        "ستيك لحم مع بطاطا وخبز وزبادي",
        "ستيك بقري مشوي مع بطاطا مشوية وتوست أسمر وزبادي يوناني وخيار وطماطم.",
        "steak_potato.webp",
        {"beef_steak": 160, "potato": 280, "ww_bread": 60, "greek_yogurt": 150, "cucumber": 80,
         "tomato": 80, "olive_oil": 2},
        time="7:30 م", note="عشاء بروتين وكارب",
    ),
    "banana_peanut_toast_milk": P(
        "توست بزبدة الفول السوداني والموز مع حليب",
        "توست أسمر بزبدة فول سوداني وموز مع كوب حليب قليل الدسم — سناك سريع عالي الطاقة.",
        "banana_peanut_toast.webp",
        {"ww_bread": 45, "peanut_butter": 12, "banana": 100, "milk_lowfat": 200},
        time="4:30 م", note="سناك بعد التمرين",
    ),
    "oat_milk_banana_egg": P(
        "شوفان بالحليب والموز والبيض والجوز",
        "شوفان بالحليب مع موز وبيض كامل ولوز وعسل — فطور متكامل للتضخيم.",
        "oatmeal_banana.webp",
        {"oats": 100, "milk_lowfat": 300, "banana": 140, "egg_whole": 125, "honey": 10, "walnuts": 4},
        time="7:00 ص", note="فطور غني",
    ),
    "roast_chicken_potato": P(
        "دجاج مشوي مع بطاطا وخبز وخضار",
        "فخذ دجاج مشوي مع بطاطا مشوية وتوست أسمر وجزر وبروكلي وطماطم وزيت زيتون.",
        "roast_chicken_potato.webp",
        {"chicken_thigh": 220, "potato": 280, "ww_bread": 90, "olive_oil": 3, "carrot": 80,
         "broccoli": 100, "tomato": 80},
        time="1:00 م", note="غداء مشبع",
    ),
    "beef_pasta_mozzarella": P(
        "مكرونة باللحم المفروم والموزاريلا",
        "مكرونة مطبوخة مع لحم بقري مفروم 90% وصلصة طماطم وموزاريلا وكوسا ومشروم وزيت زيتون.",
        "beef_pasta.webp",
        {"pasta": 300, "beef_ground": 130, "tomato_sauce": 180, "mozzarella": 10, "zucchini": 80,
         "mushroom": 60, "olive_oil": 3},
        time="7:30 م", note="عشاء عالي السعرات",
    ),
    "milk_banana_dates_nuts": P(
        "حليب كامل الدسم بالموز والتمر والمكسرات",
        "كوب حليب كامل الدسم مع موز وأربع تمرات ولوز وجوز — سناك سعرات كثيف وسهل.",
        "banana_dates_milk.webp",
        {"milk_whole": 150, "banana": 140, "dates": 40, "almonds": 6, "walnuts": 4},
        time="4:30 م", note="سناك قبل النوم",
    ),
    "cheese_egg_toast_milk": P(
        "ثلاث بيضات بالجبن مع توست وحليب",
        "ثلاث بيضات كاملة مع موزاريلا وزبدة وثلاث شرائح توست أسمر وكوب حليب وطماطم وخيار.",
        "cheese_omelette_milk.webp",
        {"egg_whole": 125, "ww_bread": 90, "mozzarella": 20, "butter": 3, "milk_lowfat": 300,
         "tomato": 80, "cucumber": 60},
        time="7:00 ص", note="فطور كلاسيكي",
    ),
    "kabsa_chicken_plus": P(
        "كبسة دجاج باللوز والزبيب",
        "فخذ دجاج مشوي مع أرز أبيض بالجزر والبصل والزبيب واللوز وزيت زيتون وسلطة.",
        "kabsa_chicken.webp",
        {"chicken_thigh": 220, "rice_white": 330, "olive_oil": 8, "carrot": 60, "onion": 40,
         "raisins": 25, "almonds": 15, "lettuce": 60, "tomato": 80},
        time="1:00 م", note="الوجبة الرئيسية",
    ),
    "tuna_pasta_cheese": P(
        "مكرونة بالتونة والموزاريلا",
        "مكرونة مطبوخة مع تونة معلبة بالماء وصلصة طماطم وموزاريلا وكوسا وزيت زيتون.",
        "tuna_pasta.webp",
        {"pasta": 280, "tuna": 130, "tomato_sauce": 150, "mozzarella": 15, "olive_oil": 4, "zucchini": 80},
        time="7:30 م", note="عشاء سريع",
    ),
    "yogurt_trail_mix": P(
        "زبادي يوناني بالموز والتمر والمكسرات والعسل",
        "زبادي يوناني مع موز وتمر ولوز وجوز ورشة عسل — سناك غني بالبروتين والطاقة.",
        "trail_mix_yogurt.webp",
        {"greek_yogurt": 170, "honey": 15, "almonds": 12, "walnuts": 8, "banana": 140, "dates": 24},
        time="4:30 ب", note="سناك التضخيم",
    ),
}


def V(vid, name, theme, desc, meals, protein, carbs, fat):
    """تعريف تشكيلة: 4 وصفات + مواضع مفاتيح ضبط الماكروز (وصفة, مكوّن)."""
    return dict(id=vid, name=name, theme=theme, desc=desc, meals=meals,
                anchors=dict(protein=protein, carbs=carbs, fat=fat))


VARIATIONS = {
    "cut": [
        V("v1", "اليوم الأول", "بيض ودجاج وعدس",
          "فطور بيض وتوست، غداء دجاج مشوي مع أرز وسلطة، عشاء شوربة عدس بالتونة، وسناك زبادي يوناني بالتوت.",
          ["scrambled_eggs_toast", "chicken_rice_salad_cut", "lentil_soup_tuna_toast", "greek_yogurt_berries"],
          ([1], "chicken_breast"), ([1], "rice_white"), ([1], "olive_oil")),
        V("v2", "اليوم الثاني", "شكشوكة وستيك",
          "شكشوكة بخبز عربي، ستيك مع بطاطا وفاصوليا، تونة بسلطة أفوكادو، وتفاح مع زبدة فول سوداني.",
          ["shakshuka_pita", "steak_potato_salad", "tuna_salad_toast", "apple_nuts"],
          ([1], "beef_steak"), ([1], "potato"), ([3], "peanut_butter")),
        V("v3", "اليوم الثالث", "شوفان ومكرونة",
          "شوفان بالحليب والموز، مكرونة بالدجاج، عجة بياض البيض بالخضار، وزبادي بالخيار والتوست.",
          ["oatmeal_banana_milk", "chicken_pasta_lunch", "eggwhite_omelette_toast", "yogurt_cucumber_toast"],
          ([1], "chicken_breast"), ([1], "pasta"), ([1], "olive_oil")),
    ],
    "maintain": [
        V("v1", "اليوم الأول", "فول وكبسة",
          "فول مدمس مع بيض وخبز، كبسة دجاج بالأرز، يخنة عدس بالخضار، وموز وتمر مع الحليب.",
          ["foul_boiled_egg_pita", "kabsa_chicken", "lentil_stew_yogurt_toast", "banana_dates_milk"],
          ([1], "chicken_thigh"), ([1], "rice_white"), ([1], "olive_oil")),
        V("v2", "اليوم الثاني", "أفوكادو وستيك",
          "توست أفوكادو بالبيض، سلطة برغل بالدجاج والحمص، ستيك مع بطاطا وبروكلي، وزبادي بالجوز والعسل.",
          ["avocado_toast_egg", "chicken_bulgur_salad", "steak_potato_veg", "yogurt_walnut_honey"],
          ([1], "chicken_breast"), ([1], "bulgur"), ([1], "olive_oil")),
        V("v3", "اليوم الثالث", "ساندويتش ومكرونة",
          "شوفان بالتوت، ساندويتش دجاج بخبز أسمر، مكرونة بالتونة، وبرتقال مع اللوز والتمر.",
          ["oatmeal_berries_milk", "chicken_club_sandwich", "tuna_pasta_tomato", "orange_almonds"],
          ([1], "chicken_breast"), ([1], "ww_bread"), ([2], "olive_oil")),
    ],
    "bulk": [
        V("v1", "اليوم الأول", "كبسة وستيك",
          "شوفان بالحليب والتمر، كبسة دجاج غنية، ستيك مع بطاطا وخبز وزبادي، وتوست بالموز وزبدة الفول السوداني.",
          ["oat_dates_banana_milk", "kabsa_bulk", "steak_potato_bread_yogurt", "banana_peanut_toast_milk"],
          ([1], "chicken_thigh"), ([1], "rice_white"), ([1], "olive_oil")),
        V("v2", "اليوم الثاني", "دجاج ومكرونة",
          "شوفان بالحليب والبيض، دجاج مشوي مع بطاطا وخبز، مكرونة باللحم والموزاريلا، وحليب بالموز والتمر والمكسرات.",
          ["oat_milk_banana_egg", "roast_chicken_potato", "beef_pasta_mozzarella", "milk_banana_dates_nuts"],
          ([1], "chicken_thigh"), ([2], "pasta"), ([2], "olive_oil")),
        V("v3", "اليوم الثالث", "بيض وكبسة",
          "ثلاث بيضات بالجبن مع توست وحليب، كبسة دجاج غنية، مكرونة بالتونة والموزاريلا، وزبادي بالموز والتمر والمكسرات.",
          ["cheese_egg_toast_milk", "kabsa_chicken_plus", "tuna_pasta_cheese", "yogurt_trail_mix"],
          ([1], "chicken_thigh"), ([1], "rice_white"), ([1], "olive_oil")),
    ],
}

MEAL_TYPES = ["BREAKFAST", "LUNCH", "DINNER", "SNACK"]
GOAL_BY_ID = {g["id"]: g for g in GOALS}

# ترتيب المعادن/الفيتامينات بالغرام أو المليغرام أو الميكروغرام لكل 100غ
MICROS = ["fiber", "sugar", "sodium", "satFat", "potassium", "calcium", "iron",
          "magnesium", "zinc", "vitC", "vitD", "vitB12", "vitA"]


def r1(x):
    return round(float(x) + 1e-9, 1)


def round_ingredient(key, grams):
    """تقريب الكميات إلى وحدات طبيعية (بيضة/شريحة/5غ/1غ)."""
    if key in ("olive_oil", "butter"):
        step = 1.0
        return max(step, round(grams / step) * step)
    if key in ("peanut_butter", "almonds", "walnuts", "honey", "feta", "mozzarella", "raisins"):
        step = 2.0
        return max(step, round(grams / step) * step)
    if key in ("egg_whole", "egg_boiled"):
        step = 25.0  # نصف بيضة = 25غ
        return max(step, round(grams / step) * step)
    if key == "egg_white":
        step = 33.0  # بياض بيضة ≈ 33غ
        return max(step, round(grams / step) * step)
    if key in ("ww_bread", "white_bread", "pita_ww", "pita_white"):
        step = 15.0  # نصف شريحة/نصف خبز
        return max(step, round(grams / step) * step)
    if key == "dates":
        step = 8.0  # تمرة ≈ 8غ
        return max(step, round(grams / step) * step)
    if key == "banana":
        step = 10.0
        return max(step, round(grams / step) * step)
    step = 5.0
    return max(step, round(grams / step) * step)


def step_for(key):
    if key in ("olive_oil", "butter"):
        return 1.0
    if key in ("peanut_butter", "almonds", "walnuts", "honey", "feta", "mozzarella", "raisins"):
        return 2.0
    if key in ("egg_whole", "egg_boiled"):
        return 25.0
    if key == "egg_white":
        return 33.0
    if key in ("ww_bread", "white_bread", "pita_ww", "pita_white"):
        return 15.0
    if key == "dates":
        return 8.0
    return 5.0


def amount_label(key, grams, ar):
    """نص الكمية بالعربية: 2 بيضة (100 غ) / 2 شريحة (60 غ) / 150 غ."""
    g = int(round(grams))
    if key in ("egg_whole", "egg_boiled"):
        n = grams / 50.0
        if key == "egg_boiled" and n in (1.0, 2.0):
            word = "بيضة مسلوقة" if n == 1 else "بيضتان مسلوقتان"
            return f"{word} ({g} غ)"
        if abs(n - round(n)) < 1e-6:
            k = int(round(n))
            word = "بيضة" if k == 1 else ("بيضتان" if k == 2 else ("بيضات" if k <= 10 else "بيضة"))
            return f"{k} {word} ({g} غ)"
        return f"{g} غ بيض كامل"
    if key == "egg_white":
        n = grams / 33.0
        if abs(n - round(n)) < 1e-6:
            k = int(round(n))
            word = "بياض بيضة" if k == 1 else ("بياض بيضتين" if k == 2 else f"بياض {k} بيضات")
            return f"{word} ({g} غ)"
        return f"{g} غ بياض بيض"
    if key in ("ww_bread", "white_bread"):
        n = grams / 30.0
        if abs(n * 2 - round(n * 2)) < 1e-6:
            if abs(n - round(n)) < 1e-6:
                k = int(round(n))
                word = "شريحة" if k == 1 else ("شريحتان" if k == 2 else "شرائح")
                return f"{k} {word} ({g} غ)"
            if abs(n - 0.5) < 1e-6:
                return f"نصف شريحة ({g} غ)"
            if abs(n - 1.5) < 1e-6:
                return f"شريحة ونصف ({g} غ)"
            if abs(n - 2.5) < 1e-6:
                return f"شريحتان ونصف ({g} غ)"
            low = int(n)
            return f"{low} شرائح ونصف ({g} غ)"
        return f"{g} غ {ar}"
    if key in ("pita_ww", "pita_white"):
        n = grams / 60.0
        if abs(n - round(n)) < 1e-6:
            k = int(round(n))
            word = "خبز عربي" if k == 1 else ("خبزان عربيان" if k == 2 else "أخبزة عربية")
            return f"{k} {word} ({g} غ)"
        return f"{g} غ {ar}"
    if key == "banana":
        n = grams / 120.0
        if abs(n - round(n)) < 1e-6:
            k = int(round(n))
            word = "موزة" if k == 1 else ("موزتان" if k == 2 else "موزات")
            return f"{k} {word} ({g} غ)"
        return f"{g} غ موز"
    if key == "dates":
        n = grams / 8.0
        if abs(n - round(n)) < 1e-6:
            k = int(round(n))
            word = "تمرة" if k == 1 else ("تمرتان" if k == 2 else ("تمر" if k <= 10 else "تمرة"))
            return f"{k} {word} ({g} غ)"
        return f"{g} غ تمر"
    if key == "apple":
        n = grams / 180.0
        if abs(n - round(n)) < 1e-6:
            k = int(round(n))
            return f"{'تفاحة' if k == 1 else str(k) + ' تفاحات'} ({g} غ)"
        return f"{g} غ تفاح"
    if key == "orange":
        n = grams / 180.0
        if abs(n - round(n)) < 1e-6:
            k = int(round(n))
            return f"{'برتقالة' if k == 1 else str(k) + ' برتقالات'} ({g} غ)"
        return f"{g} غ برتقال"
    if key in ("milk_lowfat", "milk_whole"):
        return f"{g} مل ({g} غ)"
    return f"{g} غ"


def calc_items(ings, ing_table):
    """يحسب العناصر الغذائية لمكوّنات (غرام) ويعيد (dict totals, list items)."""
    totals = {k: 0.0 for k in ["kcal", "protein", "carbs", "fat"] + MICROS}
    items = []
    for key, grams in ings.items():
        base = ing_table[key]
        vals = {}
        for k in totals:
            vals[k] = base[k] * grams / 100.0
            totals[k] += vals[k]
        items.append(dict(
            key=key, name=base["ar"], amount=amount_label(key, grams, base["ar"]), grams=int(round(grams)),
            kcal=round(vals["kcal"]), protein=r1(vals["protein"]), carbs=r1(vals["carbs"]), fat=r1(vals["fat"]),
        ))
    # ترتيب المكوّنات: البروتين/الأساسيات أولاً حسب ترتيب الوصفة
    totals = {k: (round(v) if k == "kcal" else r1(v)) for k, v in totals.items()}
    return totals, items


def nutrition_obj(totals):
    return {k: (int(round(v)) if k == "kcal" else r1(v)) for k, v in totals.items()}


def build_variation(goal, cal, var, ing_table, var_idx):
    p_ratio = goal["proteinRatio"] / 100.0
    c_ratio = goal["carbsRatio"] / 100.0
    f_ratio = goal["fatRatio"] / 100.0
    tgtP = cal * p_ratio / 4.0
    tgtC = cal * c_ratio / 4.0
    tgtF = cal * f_ratio / 9.0

    # 1) نسخ كميات الوصفات ثم قياسها لتقارب السعرات المطلوبة
    meals = []
    for rid in var["meals"]:
        rec = RECIPES[rid]
        meals.append(dict(rid=rid, rec=rec, ings=dict(rec["ings"])))

    base_tot = {k: 0.0 for k in ["kcal", "protein", "carbs", "fat"]}
    for m in meals:
        for key, g in m["ings"].items():
            b = ing_table[key]
            for k in base_tot:
                base_tot[k] += b[k] * g / 100.0
    scale = cal / base_tot["kcal"]

    # 2) قياس + تقريب أولي
    for m in meals:
        for key in list(m["ings"].keys()):
            m["ings"][key] = round_ingredient(key, m["ings"][key] * scale)

    def totals_now():
        t = {k: 0.0 for k in ["kcal", "protein", "carbs", "fat"]}
        for m in meals:
            for key, g in m["ings"].items():
                b = ing_table[key]
                for k in t:
                    t[k] += b[k] * g / 100.0
        return t

    # 3) ضبط الماكروز بإضافة/خصم على 3 مفاتيح (بروتين/كارب/دهون)
    anchors = var["anchors"]
    keys = {}
    for name in ("protein", "carbs", "fat"):
        mi_list, ing = anchors[name]
        keys[name] = (mi_list[0], ing)
    cur = totals_now()
    A = np.array([
        [ing_table[keys["protein"][1]]["kcal"] / 100, ing_table[keys["carbs"][1]]["kcal"] / 100, ing_table[keys["fat"][1]]["kcal"] / 100],
        [ing_table[keys["protein"][1]]["protein"] / 100, ing_table[keys["carbs"][1]]["protein"] / 100, ing_table[keys["fat"][1]]["protein"] / 100],
        [ing_table[keys["protein"][1]]["carbs"] / 100, ing_table[keys["carbs"][1]]["carbs"] / 100, ing_table[keys["fat"][1]]["carbs"] / 100],
        [ing_table[keys["protein"][1]]["fat"] / 100, ing_table[keys["carbs"][1]]["fat"] / 100, ing_table[keys["fat"][1]]["fat"] / 100],
    ], dtype=float)
    bvec = np.array([cal - cur["kcal"], tgtP - cur["protein"], tgtC - cur["carbs"], tgtF - cur["fat"]], dtype=float)
    d, *_ = np.linalg.lstsq(A, bvec, rcond=None)

    def apply(delta):
        for i, name in enumerate(("protein", "carbs", "fat")):
            mi, ing = keys[name]
            step = step_for(ing)
            g = meals[mi]["ings"][ing] + delta[i]
            # احترام الحد الأدنى (لا يقل المكوّن عن وحدة معقولة)
            g = max(step, round(g / step) * step)
            meals[mi]["ings"][ing] = g

    apply(d)
    # 4) تحسين محلي بعد التقريب (خطوات طبيعية للمفاتيح)
    def score():
        t = totals_now()
        return (
            ((t["kcal"] - cal) / 3.0) ** 2
            + ((t["protein"] - tgtP) / 4.0) ** 2
            + ((t["carbs"] - tgtC) / 5.0) ** 2
            + ((t["fat"] - tgtF) / 2.5) ** 2
        )
    best = score()
    for _ in range(120):
        improved = False
        for name in ("protein", "carbs", "fat"):
            mi, ing = keys[name]
            step = step_for(ing)
            for sign in (-1, 1):
                old = meals[mi]["ings"][ing]
                new = old + sign * step
                if new < step or new > 500:
                    continue
                meals[mi]["ings"][ing] = new
                sc = score()
                if sc + 1e-9 < best:
                    best = sc
                    improved = True
                else:
                    meals[mi]["ings"][ing] = old
        if not improved:
            break

    # 5) بناء كائنات الوجبات
    meal_objs = []
    day = {k: 0.0 for k in ["kcal", "protein", "carbs", "fat"] + MICROS}
    for idx, m in enumerate(meals):
        rec = m["rec"]
        tot, items = calc_items(m["ings"], ing_table)
        for k in day:
            day[k] += tot[k]
        meal_objs.append(dict(
            id=f"{goal['id']}_{cal}_{var['id']}_{MEAL_TYPES[idx].lower()}",
            type=MEAL_TYPES[idx],
            name=rec["name"],
            description=rec["desc"],
            note=rec["note"],
            time=rec["time"],
            image="data/nutrition/meals/" + rec["image"],
            ingredients=items,
            nutrition=nutrition_obj(tot),
        ))
    day_kcal = round(day["kcal"])
    day_obj = {k: (day_kcal if k == "kcal" else r1(v)) for k, v in day.items()}
    # التحقق
    err = abs(day_obj["kcal"] - cal)
    pp = (day_obj["protein"] * 4 / max(day_obj["kcal"], 1)) * 100
    cp = (day_obj["carbs"] * 4 / max(day_obj["kcal"], 1)) * 100
    fp = (day_obj["fat"] * 9 / max(day_obj["kcal"], 1)) * 100
    issues = []
    if err > 12:
        issues.append(f"kcal off {day_obj['kcal']} vs {cal}")
    if abs(pp - goal["proteinRatio"]) > 2.6:
        issues.append(f"P% {pp:.1f} vs {goal['proteinRatio']}")
    if abs(cp - goal["carbsRatio"]) > 2.8:
        issues.append(f"C% {cp:.1f} vs {goal['carbsRatio']}")
    if abs(fp - goal["fatRatio"]) > 2.6:
        issues.append(f"F% {fp:.1f} vs {goal['fatRatio']}")
    for name in ("protein", "carbs", "fat"):
        mi, ing = keys[name]
        g = meals[mi]["ings"][ing]
        mn = 40 if name == "protein" else (50 if name == "carbs" else 2)
        if g < mn or g > 480:
            issues.append(f"anchor {name} {ing}={g:.0f}g")
    if issues:
        print(f"[WARN] {goal['id']} {cal} {var['id']}: " + "; ".join(issues))
    print(f"[OK] {goal['id']:8s} {cal} {var['id']}: kcal={day_obj['kcal']:4d} P={day_obj['protein']:5.1f}g({pp:.1f}%) "
          f"C={day_obj['carbs']:5.1f}g({cp:.1f}%) F={day_obj['fat']:5.1f}g({fp:.1f}%) "
          f"anchors P={meals[keys['protein'][0]]['ings'][keys['protein'][1]]:.0f} "
          f"C={meals[keys['carbs'][0]]['ings'][keys['carbs'][1]]:.0f} F={meals[keys['fat'][0]]['ings'][keys['fat'][1]]:.0f}")
    return dict(
        id=f"{goal['id']}_{cal}_{var['id']}",
        name=var["name"],
        theme=var["theme"],
        description=var["desc"],
        totals=day_obj,
        target={ "calories": cal, "proteinG": r1(tgtP), "carbsG": r1(tgtC), "fatG": r1(tgtF),
                 "proteinPct": goal["proteinRatio"], "carbsPct": goal["carbsRatio"], "fatPct": goal["fatRatio"],
                 "fiberG": int(round(cal / 1000 * 14))},
        meals=meal_objs,
    )


def main():
    ing_doc = json.load(io.open(ING_PATH, encoding="utf-8"))
    ing_table = ing_doc["ingredients"]
    missing = set()
    for rec in RECIPES.values():
        for k in rec["ings"]:
            if k not in ing_table:
                missing.add(k)
    if missing:
        raise SystemExit(f"مكوّنات مفقودة في ingredients.json: {sorted(missing)}")

    goals_out = []
    for g in GOALS:
        goal = dict(g)
        goal["ratio"] = dict(protein=g["proteinRatio"], carbs=g["carbsRatio"], fat=g["fatRatio"])
        goals_out.append(goal)

    cells = []
    for g in GOALS:
        for cal in CALORIE_LEVELS:
            variations = []
            for vi, var in enumerate(VARIATIONS[g["id"]]):
                variations.append(build_variation(g, cal, var, ing_table, vi))
            # إجمالي الجدول = متوسط/المرجع من التشكيلة الأولى + كل تشكيلة تعرض إجماليها
            first = variations[0]
            # рекомендации: هل السعرات ضمن النطاق الموصى به للهدف؟
            recommended = cal in g["recommendedCalories"]
            # حصة الماء: 35 مل لكل كغ لوزن مرجعي حسب الهدف (نقريب للفئة)
            water = {1600: 2000, 2000: 2500, 2500: 3000, 3000: 3500, 3500: 4000}[cal]
            cell = dict(
                id=f"{g['id']}_{cal}",
                goal=g["id"],
                goalName=g["name"],
                targetCalories=cal,
                title=f"جدول {cal} سعرة — {g['name']}",
                subtitle=g["subtitle"],
                recommended=recommended,
                levelNote=LEVEL_NOTES[g["id"]][cal],
                target=dict(
                    calories=cal,
                    proteinG=int(round(cal * g["proteinRatio"] / 100 / 4)),
                    carbsG=int(round(cal * g["carbsRatio"] / 100 / 4)),
                    fatG=int(round(cal * g["fatRatio"] / 100 / 9)),
                    proteinPct=g["proteinRatio"], carbsPct=g["carbsRatio"], fatPct=g["fatRatio"],
                    fiberG=int(round(cal / 1000 * 14)),
                    waterMl=water,
                ),
                tips=g["tips"],
                variations=variations,
            )
            cells.append(cell)

    out = dict(
        version=1,
        updated="2026-12-24",
        source="USDA FoodData Central — SR Legacy (2018)، قيم لكل 100غ؛ الحسابات تراكمية آلياً.",
        disclaimer="الأرقام تقديرية للأغذية كما هي نيئة/مطبوخة دون إضافات خفية، وقد تختلف قليلاً بحسب الماركة وطريقة الطهي. الخطة إرشادية وليست بديلاً عن استشارة أخصائي تغذية أو طبيب.",
        goals=goals_out,
        calorieLevels=CALORIE_LEVELS,
        cells=cells,
    )
    os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)
    with io.open(OUT_PATH, "w", encoding="utf-8", newline="\n") as fp:
        json.dump(out, fp, ensure_ascii=False, separators=(",", ":"))
    print("wrote", OUT_PATH, os.path.getsize(OUT_PATH), "bytes;",
          len(cells), "cells;", sum(len(c["variations"]) for c in cells), "variations;",
          sum(len(v["meals"]) for c in cells for v in c["variations"]), "meals")


if __name__ == "__main__":
    main()
