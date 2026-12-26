#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""مولّد أصول متجر Google Play وملفات README البصرية لتطبيق «قِوام» (QIWAM).

المخرجات:
- store/play/screenshots/NN-*.jpg           لقطات تسويقية 1080x1920 (9:16) بجودة عالية
- store/play/feature-graphic-1024x500.png   الرسم المميز 1024x500
- store/play/icon-512.png                   أيقونة المتجر 512x512
- docs/assets/banner.png                    بانر README (1280x420)
- docs/assets/badges/*.png                  أزرار التحميل وشارات المزايا (Retina 2x)
- docs/assets/icons/feature-*.svg           أيقونات المزايا بأسلوب الهوية

المتطلبات: Python 3 + Pillow + Google Chrome/Chromium/Edge (لتصيير HTML بخط Tajawal).
الاستخدام: python -X utf8 tools/store/generate_store_assets.py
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
FONT_DIR = ROOT / "app" / "src" / "main" / "res" / "font"
LOGO_SVG = ROOT / "docs" / "brand" / "logo.svg"
LOGO_PREVIEW = ROOT / "docs" / "brand" / "previews" / "adaptive_squircle.png"
BENCH = ROOT / "store" / "play" / "sources"
if not BENCH.is_dir():
    BENCH = ROOT / "docs" / "benchmarks"
OUT_PLAY = ROOT / "store" / "play"
OUT_SHOTS = OUT_PLAY / "screenshots"
OUT_ASSETS = ROOT / "docs" / "assets"
BUILD = Path(tempfile.gettempdir()) / "opencode" / "qiwam_store_build"
CHROME = ""

BRAND_BG = (
    "background: radial-gradient(820px 640px at 86% -6%, rgba(41,226,160,.55), rgba(41,226,160,0) 62%),"
    " radial-gradient(760px 680px at 6% 104%, rgba(199,243,107,.22), rgba(199,243,107,0) 60%),"
    " linear-gradient(158deg,#032A24 0%,#064A3E 36%,#086E56 70%,#0B8568 100%);"
)
BRAND_BG_B = (
    "background: radial-gradient(860px 660px at 12% -8%, rgba(41,226,160,.48), rgba(41,226,160,0) 62%),"
    " radial-gradient(820px 700px at 96% 100%, rgba(199,243,107,.20), rgba(199,243,107,0) 60%),"
    " linear-gradient(200deg,#032A24 0%,#064A3E 38%,#086B54 72%,#0C7D62 100%);"
)
BRAND_BG_C = (
    "background: radial-gradient(900px 700px at 50% -16%, rgba(52,229,168,.45), rgba(52,229,168,0) 64%),"
    " radial-gradient(900px 760px at 100% 110%, rgba(199,243,107,.22), rgba(199,243,107,0) 60%),"
    " linear-gradient(170deg,#042E27 0%,#075241 42%,#0A6B55 78%,#0E7F64 100%);"
)
BG_VARIANTS = [BRAND_BG, BRAND_BG_B, BRAND_BG_C]


# --------------------------------------------------------------------------- #
# أيقونات خطية (24x24) مرسومة بأسلوب موحّد
# --------------------------------------------------------------------------- #
ICONS = {
    "sparkles": '<path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9L12 3z"/><path d="M19 15l.9 2.1L22 18l-2.1.9L19 21l-.9-2.1L16 18l2.1-.9L19 15z"/><path d="M5 16l.7 1.8L7.5 18.5l-1.8.7L5 21l-.7-1.8L2.5 18.5l1.8-.7L5 16z"/>',
    "shield": '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="M9 12l2 2 4-4"/>',
    "refresh": '<path d="M21 12a9 9 0 1 1-2.64-6.36"/><polyline points="21 3 21 9 15 9"/>',
    "globe": '<circle cx="12" cy="12" r="9"/><path d="M3 12h18"/><path d="M12 3c2.5 2.5 4 5.7 4 9s-1.5 6.5-4 9c-2.5-2.5-4-5.7-4-9s1.5-6.5 4-9z"/>',
    "activity": '<polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>',
    "zap": '<polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/>',
    "flame": '<path d="M12 22c4 0 7-3 7-7 0-3-2-5.5-4.5-7.5C13 6 12 4 12 2c0 0-1 2.5-3.5 5C6 9.5 5 12 5 15c0 4 3 7 7 7z"/><path d="M12 22c2.2 0 4-1.8 4-4 0-1.8-1.2-3.2-2.5-4.3-.9-.8-1.5-1.7-1.5-2.7 0 0-.6 1.5-2 2.9C8.8 15 8 16.4 8 18c0 2.2 1.8 4 4 4z"/>',
    "droplet": '<path d="M12 2.7l5.3 6.1C19 10.8 20 13 20 15a8 8 0 0 1-16 0c0-2 1-4.2 2.7-6.2L12 2.7z"/>',
    "moon": '<path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/>',
    "camera": '<path d="M4 7h3l2-3h6l2 3h3a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1z"/><circle cx="12" cy="13.5" r="3.5"/>',
    "mic": '<rect x="9" y="2" width="6" height="12" rx="3"/><path d="M5 11a7 7 0 0 0 14 0"/><path d="M12 18v3"/><path d="M8 21h8"/>',
    "text": '<polyline points="4 7 4 4 20 4 20 7"/><line x1="9" y1="20" x2="15" y2="20"/><line x1="12" y1="4" x2="12" y2="20"/>',
    "wifi-off": '<path d="M2 2l20 20"/><path d="M8.5 16.5a5 5 0 0 1 7 0"/><path d="M5 12.5a10 10 0 0 1 4.2-2.4"/><path d="M10.5 8.3A14 14 0 0 1 21 9.5"/><path d="M8.5 5.8A17 17 0 0 1 22 6.5"/><circle cx="12" cy="20" r="1" fill="currentColor" stroke="none"/>',
    "barcode": '<path d="M4 7V5a1 1 0 0 1 1-1h2"/><path d="M17 4h2a1 1 0 0 1 1 1v2"/><path d="M20 17v2a1 1 0 0 1-1 1h-2"/><path d="M7 20H5a1 1 0 0 1-1-1v-2"/><path d="M7 8v8"/><path d="M10 8v8"/><path d="M13 8v8"/><path d="M16 8v8"/>',
    "search": '<circle cx="11" cy="11" r="7"/><path d="M21 21l-4.3-4.3"/>',
    "utensils": '<path d="M7 2v8"/><path d="M4 2v5a3 3 0 0 0 6 0V2"/><path d="M7 10v12"/><path d="M17 2v20"/><path d="M17 2c-2 3-2 8 0 10"/>',
    "calendar": '<rect x="3" y="4" width="18" height="17" rx="2"/><path d="M16 2v4"/><path d="M8 2v4"/><path d="M3 10h18"/>',
    "dumbbell": '<path d="M3 9v6"/><path d="M6.5 6.5v11"/><path d="M17.5 6.5v11"/><path d="M21 9v6"/><path d="M6.5 12h11"/>',
    "timer": '<circle cx="12" cy="13" r="8"/><path d="M12 13V9"/><path d="M9 2h6"/>',
    "chart": '<line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/>',
    "share": '<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.6 13.5l6.8 4"/><path d="M15.4 6.5l-6.8 4"/>',
    "bell": '<path d="M18 8a6 6 0 0 0-12 0c0 7-3 8-3 8h18s-3-1-3-8"/><path d="M13.7 21a2 2 0 0 1-3.4 0"/>',
    "lock": '<rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>',
    "file": '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/><path d="M8 13h8"/><path d="M8 17h5"/>',
    "check": '<polyline points="20 6 9 17 4 12"/>',
    "check-circle": '<circle cx="12" cy="12" r="9"/><polyline points="8 12 11 15 16 9"/>',
    "download": '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/>',
    "user": '<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
    "heart": '<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.6l-1-1a5.5 5.5 0 0 0-7.8 7.8l1 1L12 21l7.8-7.6 1-1a5.5 5.5 0 0 0 0-7.8z"/>',
    "cpu": '<rect x="6" y="6" width="12" height="12" rx="2"/><rect x="9.5" y="9.5" width="5" height="5" rx="1"/><path d="M9 2v4M15 2v4M9 18v4M15 18v4M2 9h4M2 15h4M18 9h4M18 15h4"/>',
    "award": '<circle cx="12" cy="9" r="5"/><path d="M8.5 13.5L7 22l5-3 5 3-1.5-8.5"/>',
    "message": '<path d="M21 11.5a8.4 8.4 0 0 1-9 8.4 8.9 8.9 0 0 1-3.8-.9L3 21l1.9-4.8A8.4 8.4 0 1 1 21 11.5z"/>',
    "smartphone": '<rect x="6" y="2" width="12" height="20" rx="2.5"/><path d="M11 18.5h2"/>',
    "arrow-left": '<line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/>',
    "eye-off": '<path d="M3 3l18 18"/><path d="M10.6 5.2A10.8 10.8 0 0 1 12 5c6 0 10 7 10 7a17.6 17.6 0 0 1-3 4"/><path d="M6.6 6.7A17 17 0 0 0 2 12s4 7 10 7a9.8 9.8 0 0 0 4.4-1"/><path d="M9.9 9.9a3 3 0 0 0 4.2 4.2"/>',
}


def icon(name: str, cls: str = "") -> str:
    body = ICONS[name]
    c = f' class="{cls}"' if cls else ""
    return (
        f'<svg{c} viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" '
        f'stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">{body}</svg>'
    )


# --------------------------------------------------------------------------- #
# لقطات المتجر التسويقية: 19 لقطة لكل ميزة
# --------------------------------------------------------------------------- #
SHOTS = [
    dict(
        slug="onboarding-welcome", src="phase52_welcome_emulator_dark.png",
        l1="ابدأ رحلتك", l2="في دقيقة",
        sub="تهيئة ذكية من 6 خطوات: صلاحياتك، بياناتك، هدفك، ثم نماذج الذكاء المحلي — وتستأنف من حيث توقفت.",
        chips=[("shield", "بدون حساب"), ("refresh", "استئناف تلقائي"), ("globe", "عربي بالكامل")],
        cards=[("sparkles", "6 خطوات", "من الاستقبال إلى خطتك"), ("refresh", "تلقائي", "يكمل من حيث توقفت")],
    ),
    dict(
        slug="profile-bmi", src="phase52_profile_emulator_light.png",
        l1="خطتك على", l2="مقاسك",
        sub="أدخل وزنك وطولك وعمرك، واحصل على مؤشر كتلة الجسم واحتياجك اليومي فوراً.",
        chips=[("activity", "مؤشر كتلة الجسم"), ("zap", "حساب فوري"), ("user", "هدف شخصي")],
        cards=[("activity", "27.8", "مؤشر كتلة الجسم"), ("flame", "1,937", "سعرة يومياً")],
    ),
    dict(
        slug="goal-lifestyle", src="phase52_lifestyle_emulator_light.png",
        l1="هدفك ونمط حياتك", l2="بخطوات بسيطة",
        sub="اختر هدفك ومستوى نشاطك ووتيرة التقدم — ونبني خطتك الغذائية والتدريبية فوراً.",
        chips=[("heart", "هدف شخصي"), ("activity", "مستوى النشاط"), ("utensils", "وجبات مرنة")],
        cards=[("flame", "خسارة الوزن", "هدفك المختار"), ("dumbbell", "منزلي أو جيم", "مكان التمرين")],
    ),
    dict(
        slug="personal-plan", src="phase52_finish_emulator_dark.png",
        l1="خطتك التقديرية", l2="جاهزة",
        sub="سعراتك اليومية وعناصرك وماؤك محسوبة بدقة قبل أن تسجّل أول وجبة.",
        chips=[("flame", "سعرات دقيقة"), ("utensils", "ماكروز"), ("droplet", "ماء يومي")],
        cards=[("flame", "1,937", "سعرة يومياً"), ("chart", "عجز 550", "سعرة في اليوم")],
    ),
    dict(
        slug="home-dashboard", src="phase36_home_phone.png",
        l1="يومك كله في", l2="شاشة واحدة",
        sub="السعرات المتبقية، الماء، الخطوات، والوزن — مع وصول سريع للماسح والتمرين.",
        chips=[("activity", "متابعة لحظية"), ("globe", "واجهة عربية"), ("moon", "وضع ليلي")],
        cards=[("flame", "1,892", "سعرة متبقية"), ("chart", "8,000", "هدف الخطوات")],
    ),
    dict(
        slug="add-meal", src="phase41_add_meal_intro_phone.png",
        l1="أضف وجبتك", l2="بأي طريقة",
        sub="صوّر وجبتك، ارفع صورة، سجّل صوتك، أو اكتب وصفاً — والتحليل يتم محلياً.",
        chips=[("camera", "صورة"), ("mic", "صوت"), ("text", "نص")],
        cards=[("mic", "Whisper", "تحويل صوتي محلي"), ("sparkles", "3 طرق", "صورة، صوت، نص")],
    ),
    dict(
        slug="ai-meal-analysis", src="phase44_gemma_text_result_phone.png",
        l1="حلّل وجبتك", l2="بالذكاء المحلي",
        sub="وصف واحد يتحول إلى سعرات وعناصر ومكوّنات قابلة للتعديل — دون إنترنت.",
        chips=[("sparkles", "Gemma 4 E2B"), ("wifi-off", "يعمل دون إنترنت"), ("utensils", "تفصيل المكوّنات")],
        cards=[("flame", "760", "سعرة تقديرية"), ("utensils", "3 مكوّنات", "قابلة للتعديل")],
    ),
    dict(
        slug="ai-coach", src="phase34_coach_ui_phone.png",
        l1="مدرب ذكي", l2="خاص بجهازك",
        sub="اسأل عن وجبة أو تمرين أو ملخص يومك، ويجيبك ببياناتك دون إرسال شيء للسحابة.",
        chips=[("message", "محادثة عربية"), ("wifi-off", "يعمل دون إنترنت"), ("user", "يعرف بياناتك")],
        cards=[("sparkles", "Gemma 4 E2B", "جاهز على جهازك", True), ("lock", "خصوصية", "لا تُرسل محادثاتك")],
    ),
    dict(
        slug="local-models", src="phase47_models_top_phone.png",
        l1="ذكاء محلي", l2="بلا إنترنت",
        sub="ذكاء كامل على جهازك: Gemma 4 E2B للغة، Whisper للصوت، FoodSeg103 للصور — بتحكم كامل.",
        chips=[("sparkles", "Gemma 4 E2B"), ("mic", "Whisper"), ("cpu", "FoodSeg103")],
        cards=[("cpu", "3 نماذج", "ذكاء كامل على الجهاز"), ("wifi-off", "بدون إنترنت", "يعمل في أي وقت")],
    ),
    dict(
        slug="barcode-scanner", src="phase49_barcode_scan_emulator.png",
        l1="امسح الباركود", l2="واعرف ما تأكل",
        sub="ماسح سريع للمنتجات الغذائية، مع إدخال يدوي دائماً إن لم تتوفر الكاميرا.",
        chips=[("barcode", "مسح فوري"), ("text", "إدخال يدوي"), ("wifi-off", "بدون إنترنت")],
        cards=[("barcode", "518,251", "منتج في المكتبة"), ("activity", "لكل 100غ", "سعرات وعناصر")],
    ),
    dict(
        slug="product-library", src="phase49_library_top_emulator.png",
        l1="أكثر من 518 ألف", l2="منتج غذائي",
        sub="ابحث بالعربية أو الإنجليزية أو بالباركود، واعرف القيمة الغذائية قبل الشراء.",
        chips=[("search", "بحث عربي/إنجليزي"), ("globe", "32,974 منتجاً عربياً"), ("wifi-off", "بدون إنترنت")],
        cards=[("search", "518,251", "منتجاً محلياً"), ("globe", "32,974", "منتجاً عربياً")],
    ),
    dict(
        slug="meals-distribution", src="phase39_meals_3_phone.png",
        l1="وجباتك", l2="موزّعة بذكاء",
        sub="ثلاث أو أربع أو خمس وجبات — توزيع تلقائي للسعرات يناسب هدفك.",
        chips=[("utensils", "3-5 وجبات"), ("chart", "توزيع تلقائي"), ("heart", "يناسب هدفك")],
        cards=[("utensils", "تلقائي", "توزيع السعرات"), ("calendar", "3 إلى 5", "وجبات يومياً")],
    ),
    dict(
        slug="weekly-plan", src="phase26_plan_emulator.png",
        l1="خطة أسبوعية", l2="متكاملة",
        sub="خطة غذائية على مقاس هدفك تجمع بياناتك وتفضيلاتك وقاعدة الأطعمة المحلية.",
        chips=[("calendar", "7 أيام"), ("utensils", "أطباق متنوعة"), ("check", "مكوّنات واضحة")],
        cards=[("calendar", "7 أيام", "خطة متجددة"), ("lock", "محلي", "بدون إنترنت")],
    ),
    dict(
        slug="training-hub", src="phase33_training_hub_phone.png",
        l1="تمارين لكل", l2="عضلة",
        sub="برامج منزلية وجيم، مكتبة تمارين كاملة، شرح للعضلات والمعدات، ونصائح عملية.",
        chips=[("dumbbell", "177 تمريناً"), ("activity", "16 عضلة"), ("calendar", "برامج جاهزة")],
        cards=[("dumbbell", "177", "تمريناً"), ("calendar", "8 برامج", "جاهزة للبدء")],
    ),
    dict(
        slug="training-session", src="phase33_training_session_phone.png",
        l1="جلسات تمرين", l2="باحتراف",
        sub="مؤقّت راحة، مجموعات وتكرارات، ووزن لكل تمرين — وسجل تلقائي لتقدمك.",
        chips=[("timer", "مؤقّت راحة"), ("check", "سجل المجموعات"), ("activity", "شرح التمرين")],
        cards=[("timer", "مؤقّت", "راحة بين المجموعات"), ("dumbbell", "سجل", "لكل مجموعة ووزن")],
    ),
    dict(
        slug="exercise-guide", src="phase33_training_exercise_detail_phone.png",
        l1="دليل التمارين", l2="بالتفصيل",
        sub="صور توضيحية، العضلات المستهدفة، الأدوات، والمجموعات والتكرارات والراحة.",
        chips=[("camera", "صور توضيحية"), ("activity", "العضلات المستهدفة"), ("dumbbell", "أدوات ومعدات")],
        cards=[("dumbbell", "4 مجموعات", "6-10 تكرارات"), ("timer", "90 ثانية", "راحة بين المجموعات")],
    ),
    dict(
        slug="progress", src="phase45_progress_dark_phone.png",
        l1="تقدّمك", l2="بالأرقام",
        sub="خطواتك، حرقك، وزنك، وهدفك اليومي في لوحة واحدة واضحة.",
        chips=[("activity", "عدّ الخطوات"), ("flame", "الحرق اليومي"), ("chart", "رحلة الوزن")],
        cards=[("activity", "1,500", "خطوة اليوم"), ("chart", "8,000", "هدفك اليومي")],
    ),
    dict(
        slug="share-card", src="phase45_share_steps_card_phone.png",
        l1="احتفل بإنجازك", l2="وشاركه",
        sub="بطاقات أنيقة جاهزة للمشاركة مع أصدقائك وعائلتك بضغطة واحدة.",
        chips=[("activity", "بطاقة خطوات"), ("file", "تقارير PDF"), ("sparkles", "تصميم أنيق")],
        cards=[("activity", "1,500", "خطوة"), ("share", "مشاركة", "فورية بضغطة")],
    ),
    dict(
        slug="reminders", src="phase47_reminders_emulator.png",
        l1="تذكيرات", l2="تلازمك",
        sub="تنبيهات ذكية للماء والوجبات والوزن والنشاط — بمواعيد تناسب يومك.",
        chips=[("droplet", "تنبيه الماء"), ("bell", "تقييم يومي"), ("timer", "أوقات مرنة")],
        cards=[("droplet", "8:00 ص", "بداية تذكير الماء"), ("bell", "تقييم يومي", "في موعدك المفضل")],
    ),
    dict(
        slug="privacy", src="phase47_about_end_emulator.png",
        l1="بياناتك", l2="على جهازك",
        sub="بلا حساب، بلا إعلانات، بلا تتبّع — كل شيء يعمل محلياً على هاتفك.",
        chips=[("user", "بدون حساب"), ("eye-off", "بدون إعلانات"), ("lock", "بدون تتبّع")],
        cards=[("user", "0 حسابات", "لا تسجيل مطلوب"), ("lock", "100%", "بيانات محلية")],
    ),
]


def fonts_css() -> str:
    def f(name: str, weight: int) -> str:
        return (
            "@font-face{font-family:'Tajawal';src:url('"
            + (FONT_DIR / name).as_uri()
            + f"') format('truetype');font-weight:{weight};font-style:normal;font-display:block}}"
        )

    return "\n".join(
        [
            f("tajawal_regular.ttf", 400),
            f("tajawal_medium.ttf", 500),
            f("tajawal_bold.ttf", 700),
            f("tajawal_extrabold.ttf", 800),
        ]
    )


SHOT_TEMPLATE = Template(
    """<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<style>
$fonts
*{box-sizing:border-box;margin:0;padding:0}
html,body{width:1080px;height:1920px;overflow:hidden}
body{font-family:'Tajawal',sans-serif;color:#fff;background:#042F28}
.stage{position:relative;width:1080px;height:1920px;overflow:hidden;$bg}
.ring{position:absolute;border-radius:50%;border:2px solid rgba(199,243,107,.11)}
.r1{width:840px;height:840px;left:-380px;top:-360px;border-color:rgba(199,243,107,.13)}
.r2{width:560px;height:560px;left:-240px;top:-220px;border-color:rgba(255,255,255,.08)}
.r3{width:720px;height:720px;right:-360px;bottom:-320px;border-color:rgba(199,243,107,.10)}
.dots{position:absolute;left:36px;bottom:52px;width:190px;height:250px;background-image:radial-gradient(rgba(255,255,255,.30) 2px,transparent 2.4px);background-size:22px 22px;opacity:.30;-webkit-mask-image:linear-gradient(140deg,#000,transparent 85%)}
.topbar{position:absolute;top:42px;right:54px;left:54px;height:84px;display:flex;align-items:center;justify-content:space-between;z-index:5}
.brand{display:flex;align-items:center;gap:14px}
.logo{width:82px;height:82px;display:block;filter:drop-shadow(0 10px 24px rgba(0,0,0,.35))}
.brandname{font-size:48px;font-weight:800;line-height:1;letter-spacing:-.5px}
.brandsub{font-size:17px;font-weight:700;letter-spacing:6px;color:#C7F36B;margin-top:6px;padding-right:2px}
.pill{display:flex;align-items:center;gap:10px;padding:13px 22px 13px 26px;border-radius:999px;background:rgba(255,255,255,.075);border:1.5px solid rgba(255,255,255,.16);font-size:28px;font-weight:700;color:#EAF8F3;backdrop-filter:blur(8px)}
.pill svg{width:30px;height:30px;color:#C7F36B;flex:0 0 30px}
.hero{position:absolute;top:142px;right:54px;left:54px;text-align:right;z-index:4}
h1{font-size:96px;font-weight:800;line-height:1.09;letter-spacing:-1px;text-shadow:0 6px 30px rgba(0,0,0,.25)}
h1 .hl{color:#C7F36B;text-shadow:0 6px 34px rgba(199,243,107,.25)}
.sub{margin-top:16px;font-size:34px;font-weight:500;line-height:1.55;color:#D5EDE4;max-width:972px}
.chips{margin-top:22px;display:flex;gap:12px;flex-wrap:nowrap}
.chip{display:inline-flex;align-items:center;gap:10px;height:56px;padding:0 20px 0 24px;border-radius:999px;background:rgba(255,255,255,.085);border:1.5px solid rgba(255,255,255,.15);font-size:27px;font-weight:700;color:#F2FBF7;white-space:nowrap}
.chip svg{width:27px;height:27px;color:#C7F36B;flex:0 0 27px}
.glow{position:absolute;left:50%;top:700px;width:640px;height:940px;transform:translateX(-50%);background:radial-gradient(closest-side,rgba(199,243,107,.26),rgba(18,201,135,.12) 55%,transparent 76%);filter:blur(18px);z-index:1}
.phone{position:absolute;top:590px;left:50%;transform:translateX(-50%);width:600px;height:1306px;padding:11px;border-radius:60px;background:linear-gradient(160deg,#10241F,#04110E);box-shadow:0 50px 110px rgba(0,0,0,.55),0 0 0 1.5px rgba(199,243,107,.32),0 0 150px rgba(46,214,160,.20);z-index:3}
.phone img{display:block;width:100%;height:100%;object-fit:cover;border-radius:49px}
.card{position:absolute;z-index:6;width:272px;padding:16px 18px;border-radius:26px;background:linear-gradient(150deg,rgba(10,48,41,.88),rgba(5,26,22,.90));border:1.5px solid rgba(199,243,107,.38);box-shadow:0 26px 60px rgba(0,0,0,.45),inset 0 1px 0 rgba(255,255,255,.12);backdrop-filter:blur(14px);display:flex;align-items:center;gap:12px;direction:rtl}
.card.right{right:18px;top:800px}
.card.left{left:18px;top:1350px}
.ic{flex:0 0 54px;width:54px;height:54px;border-radius:18px;background:linear-gradient(145deg,rgba(199,243,107,.24),rgba(18,201,135,.18));border:1px solid rgba(199,243,107,.36);display:flex;align-items:center;justify-content:center;color:#C7F36B}
.ic svg{width:28px;height:28px}
.val{font-size:36px;font-weight:800;line-height:1.12;color:#fff;white-space:nowrap}
.val.sm{font-size:27px}
.lbl{font-size:21px;font-weight:500;color:#BFE0D4;margin-top:3px;line-height:1.32}
</style>
</head>
<body>
<div class="stage">
  <div class="ring r1"></div><div class="ring r2"></div><div class="ring r3"></div><div class="dots"></div>
  <div class="topbar">
    <div class="brand"><img class="logo" src="$logo"><div><div class="brandname">قِوام</div><div class="brandsub">QIWAM</div></div></div>
    <div class="pill">$pill_icon<span>يعمل دون إنترنت</span></div>
  </div>
  <div class="hero">
    <h1>$l1<br><span class="hl">$l2</span></h1>
    <p class="sub">$sub</p>
    <div class="chips">$chips</div>
  </div>
  <div class="glow"></div>
  <div class="phone"><img src="$shot"></div>
  <div class="card right"><div class="ic">$c1i</div><div><div class="val$c1cls">$c1v</div><div class="lbl">$c1l</div></div></div>
  <div class="card left"><div class="ic">$c2i</div><div><div class="val$c2cls">$c2v</div><div class="lbl">$c2l</div></div></div>
</div>
</body>
</html>
"""
)


def render_shot(item: dict, index: int, chrome: str) -> Path:
    n = len(SHOTS)
    bg = BG_VARIANTS[(index - 1) % len(BG_VARIANTS)]
    chips_html = "".join(f'<span class="chip">{icon(ic)}<span>{txt}</span></span>' for ic, txt in item["chips"])
    c1, c2 = item["cards"]
    c1_cls = " sm" if (len(c1) > 3 and c1[3]) or len(c1[1]) > 9 else ""
    c2_cls = " sm" if (len(c2) > 3 and c2[3]) or len(c2[1]) > 9 else ""
    html = SHOT_TEMPLATE.substitute(
        fonts=fonts_css(), bg=bg, logo=LOGO_PREVIEW.as_uri(), pill_icon=icon("wifi-off"),
        l1=item["l1"], l2=item["l2"], sub=item["sub"], chips=chips_html,
        shot=(BENCH / item["src"]).as_uri(),
        c1i=icon(c1[0]), c1v=c1[1], c1l=c1[2], c1cls=c1_cls,
        c2i=icon(c2[0]), c2v=c2[1], c2l=c2[2], c2cls=c2_cls,
    )
    raw = BUILD / "shots" / f"{index:02d}-{item['slug']}.png"
    render_html(html, raw, 1080, 1920, chrome)
    out = OUT_SHOTS / f"{index:02d}-{item['slug']}.jpg"
    out.parent.mkdir(parents=True, exist_ok=True)
    with Image.open(raw) as im:
        rgb = im.convert("RGB")
        rgb.save(out, "JPEG", quality=93, subsampling=0, optimize=True, progressive=True)
    return out


# --------------------------------------------------------------------------- #
# الرسم المميز 1024x500
# --------------------------------------------------------------------------- #
FEATURE_GRAPHIC_TEMPLATE = Template(
    """<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<style>
$fonts
*{box-sizing:border-box;margin:0;padding:0}
html,body{width:1024px;height:500px;overflow:hidden}
body{font-family:'Tajawal',sans-serif;color:#fff;background:#042F28}
.stage{position:relative;width:1024px;height:500px;overflow:hidden;$bg}
.ring{position:absolute;border-radius:50%;border:2px solid rgba(199,243,107,.12)}
.r1{width:560px;height:560px;left:-190px;top:-210px}
.r2{width:460px;height:460px;right:-170px;bottom:-230px;border-color:rgba(255,255,255,.08)}
.dots{position:absolute;right:36px;bottom:22px;width:260px;height:90px;background-image:radial-gradient(rgba(255,255,255,.28) 1.7px,transparent 2.1px);background-size:18px 18px;opacity:.3;-webkit-mask-image:linear-gradient(240deg,#000,transparent)}
.phone{position:absolute;left:46px;top:38px;width:190px;height:422px;padding:6px;border-radius:30px;background:linear-gradient(160deg,#10241F,#04110E);box-shadow:0 24px 60px rgba(0,0,0,.55),0 0 0 1.5px rgba(199,243,107,.32),0 0 80px rgba(46,214,160,.22);z-index:3}
.phone img{display:block;width:100%;height:100%;object-fit:cover;border-radius:24px}
.float{position:absolute;left:204px;top:346px;width:214px;z-index:4;padding:11px 13px;border-radius:18px;background:linear-gradient(150deg,rgba(10,48,41,.92),rgba(5,26,22,.92));border:1.5px solid rgba(199,243,107,.40);box-shadow:0 16px 36px rgba(0,0,0,.45);display:flex;align-items:center;gap:10px}
.float .ic{flex:0 0 38px;width:38px;height:38px;border-radius:12px;background:rgba(199,243,107,.16);display:flex;align-items:center;justify-content:center;color:#C7F36B}
.float .ic svg{width:21px;height:21px}
.float .v{font-size:21px;font-weight:800;line-height:1.15;white-space:nowrap}
.float .l{font-size:15px;font-weight:500;color:#BFE0D4;margin-top:2px;white-space:nowrap}
.txt{position:absolute;right:46px;top:36px;width:604px;text-align:right;z-index:4}
.brand{display:flex;align-items:center;gap:14px}
.brand img{width:68px;height:68px;display:block;filter:drop-shadow(0 8px 18px rgba(0,0,0,.35))}
.bn{font-size:56px;font-weight:800;line-height:1}
.bs{font-size:16px;font-weight:700;letter-spacing:6px;color:#C7F36B;margin-top:5px}
.tag{margin-top:14px;font-size:48px;font-weight:800;line-height:1.2;color:#C7F36B;text-shadow:0 4px 26px rgba(199,243,107,.22)}
.sub{margin-top:8px;font-size:25px;font-weight:500;color:#E2F4EC;line-height:1.45}
.chips{margin-top:20px;display:flex;gap:10px;justify-content:flex-start}
.chip{display:inline-flex;align-items:center;gap:8px;height:44px;padding:0 16px 0 18px;border-radius:999px;background:rgba(255,255,255,.09);border:1.5px solid rgba(255,255,255,.16);font-size:21px;font-weight:700;color:#F2FBF7;white-space:nowrap}
.chip svg{width:22px;height:22px;color:#C7F36B}
.foot{margin-top:16px;font-size:20px;font-weight:500;color:#BFE0D4}
</style>
</head>
<body>
<div class="stage">
  <div class="ring r1"></div><div class="ring r2"></div><div class="dots"></div>
  <div class="txt">
    <div class="brand"><img src="$logo"><div><div class="bn">قِوام</div><div class="bs">QIWAM</div></div></div>
    <div class="tag">جسمك… في أفضل قِوام</div>
    <div class="sub">تغذية وتمرين ومدرب ذكي محلي — يعمل على جهازك دون إنترنت.</div>
    <div class="chips">
      <span class="chip">$i1<span>ذكاء محلي</span></span>
      <span class="chip">$i2<span>518,251 منتجاً</span></span>
      <span class="chip">$i3<span>عربي بالكامل</span></span>
    </div>
    <div class="foot">بدون حساب • بدون إعلانات • بياناتك على جهازك</div>
  </div>
  <div class="phone"><img src="$home"></div>
  <div class="float"><div class="ic">$i4</div><div><div class="v">بدون إنترنت</div><div class="l">ذكاء على جهازك</div></div></div>
</div>
</body>
</html>
"""
)


def render_feature_graphic(chrome: str) -> Path:
    html = FEATURE_GRAPHIC_TEMPLATE.substitute(
        fonts=fonts_css(), bg=BRAND_BG, logo=LOGO_PREVIEW.as_uri(), home=(BENCH / "phase36_home_phone.png").as_uri(),
        i1=icon("sparkles"), i2=icon("barcode"), i3=icon("globe"), i4=icon("wifi-off"),
    )
    out = OUT_PLAY / "feature-graphic-1024x500.png"
    render_html(html, out, 1024, 500, chrome)
    return out


# --------------------------------------------------------------------------- #
# أيقونة المتجر 512x512 (مربعة كاملة بلا شفافية — Google Play يطبّق القناع)
# --------------------------------------------------------------------------- #
def render_icon(chrome: str) -> Path:
    svg = LOGO_SVG.read_text(encoding="utf-8")
    svg = svg.replace('width="1024" height="1024" viewBox="0 0 1024 1024"', 'width="1024" height="1024" viewBox="28 28 968 968"', 1)
    svg = svg.replace(
        '<clipPath id="tileClip"><rect x="28" y="28" width="968" height="968" rx="211"/></clipPath>',
        '<clipPath id="tileClip"><rect x="28" y="28" width="968" height="968"/></clipPath>',
        1,
    )
    svg_path = BUILD / "icon-fullbleed.svg"
    BUILD.mkdir(parents=True, exist_ok=True)
    svg_path.write_text(svg, encoding="utf-8")
    html = (
        '<!doctype html><html><head><meta charset="utf-8"><style>html,body{margin:0;padding:0;width:512px;height:512px;overflow:hidden;background:#003F34}'
        'img{display:block;width:512px;height:512px}</style></head><body><img src="'
        + svg_path.as_uri()
        + '"></body></html>'
    )
    raw = BUILD / "icon-512-raw.png"
    render_html(html, raw, 512, 512, chrome)
    out = OUT_PLAY / "icon-512.png"
    with Image.open(raw) as im:
        rgb = im.convert("RGB")
        assert rgb.size == (512, 512), rgb.size
        rgb.save(out, "PNG", optimize=True)
    return out


# --------------------------------------------------------------------------- #
# بانر README + شارات + أزرار التحميل
# --------------------------------------------------------------------------- #
BANNER_TEMPLATE = Template(
    """<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<style>
$fonts
*{box-sizing:border-box;margin:0;padding:0}
html,body{width:1280px;height:420px;overflow:hidden}
body{font-family:'Tajawal',sans-serif;color:#fff;background:#042F28}
.stage{position:relative;width:1280px;height:420px;overflow:hidden;$bg;border-radius:0}
.ring{position:absolute;border-radius:50%;border:2px solid rgba(199,243,107,.12)}
.r1{width:640px;height:640px;right:-220px;top:-300px}
.r2{width:520px;height:520px;left:-160px;bottom:-300px;border-color:rgba(255,255,255,.08)}
.dots{position:absolute;left:40px;top:30px;width:220px;height:90px;background-image:radial-gradient(rgba(255,255,255,.26) 1.8px,transparent 2.2px);background-size:18px 18px;opacity:.35;-webkit-mask-image:linear-gradient(120deg,#000,transparent)}
.txt{position:absolute;right:56px;top:48px;width:680px;text-align:right}
.brand{display:flex;align-items:center;gap:18px}
.brand img{width:104px;height:104px;display:block;filter:drop-shadow(0 12px 28px rgba(0,0,0,.4))}
.bn{font-size:88px;font-weight:800;line-height:1}
.bs{font-size:21px;font-weight:700;letter-spacing:9px;color:#C7F36B;margin-top:8px;padding-right:3px}
.tag{margin-top:24px;font-size:56px;font-weight:800;line-height:1.15;color:#C7F36B;text-shadow:0 4px 30px rgba(199,243,107,.22)}
.sub{margin-top:12px;font-size:27px;font-weight:500;color:#E2F4EC}
.tiles{position:absolute;left:48px;top:92px;display:flex;gap:14px}
.tile{width:158px;height:236px;border-radius:28px;background:linear-gradient(155deg,rgba(255,255,255,.10),rgba(255,255,255,.045));border:1.5px solid rgba(199,243,107,.28);box-shadow:0 24px 50px rgba(0,0,0,.30);display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;padding:14px 10px}
.tile .ic{width:62px;height:62px;border-radius:20px;background:linear-gradient(145deg,rgba(199,243,107,.24),rgba(18,201,135,.18));border:1px solid rgba(199,243,107,.36);display:flex;align-items:center;justify-content:center;color:#C7F36B;margin-bottom:16px}
.tile .ic svg{width:32px;height:32px}
.tile .v{font-size:36px;font-weight:800;line-height:1.1;color:#fff}
.tile .v.sm{font-size:25px;line-height:1.3}
.tile .l{font-size:20px;font-weight:500;color:#BFE0D4;margin-top:8px;line-height:1.35}
</style>
</head>
<body>
<div class="stage">
  <div class="ring r1"></div><div class="ring r2"></div><div class="dots"></div>
  <div class="txt">
    <div class="brand"><img src="$logo"><div><div class="bn">قِوام</div><div class="bs">QIWAM</div></div></div>
    <div class="tag">جسمك… في أفضل قِوام</div>
    <div class="sub">تغذية وتمرين ومدرب ذكي محلي — عربي بالكامل، دون إنترنت.</div>
  </div>
  <div class="tiles">
    <div class="tile"><div class="ic">$i1</div><div class="v sm">بدون إنترنت</div><div class="l">ذكاء محلي على جهازك</div></div>
    <div class="tile"><div class="ic">$i2</div><div class="v">518,251</div><div class="l">منتجاً غذائياً</div></div>
    <div class="tile"><div class="ic">$i3</div><div class="v">9,038</div><div class="l">عنصراً غذائياً</div></div>
  </div>
</div>
</body>
</html>
"""
)


def render_banner(chrome: str) -> Path:
    html = BANNER_TEMPLATE.substitute(
        fonts=fonts_css(), bg=BRAND_BG_B, logo=LOGO_PREVIEW.as_uri(),
        i1=icon("wifi-off"), i2=icon("barcode"), i3=icon("utensils"),
    )
    out = OUT_ASSETS / "banner.png"
    render_html(html, out, 1280, 420, chrome)
    return out


DL_BADGE_TEMPLATE = Template(
    """<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<style>
$fonts
*{box-sizing:border-box;margin:0;padding:0}
html,body{width:600px;height:164px;overflow:hidden;background:transparent}
.btn{position:relative;width:600px;height:164px;border-radius:32px;background:linear-gradient(140deg,#0F9878 0%,#0A6B56 46%,#053D33 100%);border:2px solid rgba(199,243,107,.62);box-shadow:inset 0 2px 0 rgba(255,255,255,.18);display:flex;align-items:center;padding:0 26px;gap:17px;overflow:hidden;font-family:'Tajawal',sans-serif}
.btn.alt{background:linear-gradient(140deg,#0B7C64 0%,#075343 46%,#042E27 100%)}
.btn:before{content:'';position:absolute;left:-70px;top:-100px;width:300px;height:300px;border-radius:50%;background:radial-gradient(closest-side,rgba(199,243,107,.26),transparent);pointer-events:none}
.btn:after{content:'';position:absolute;inset:0;background:radial-gradient(400px 150px at 78% -10%,rgba(255,255,255,.14),transparent 70%);pointer-events:none}
.ico{position:relative;flex:0 0 92px;width:92px;height:92px;border-radius:26px;background:linear-gradient(145deg,#E7FF9F 0%,#C7F36B 55%,#A8EA3D 100%);color:#06382F;display:flex;align-items:center;justify-content:center;box-shadow:0 10px 24px rgba(0,0,0,.28),inset 0 1px 0 rgba(255,255,255,.55)}
.ico svg{width:52px;height:52px}
.txt{position:relative;text-align:right;flex:1;min-width:0}
.t1{font-family:'Tajawal',sans-serif;font-size:37px;font-weight:800;line-height:1.12;color:#FFFFFF;white-space:nowrap;text-shadow:0 1px 2px rgba(0,0,0,.18)}
.t2{font-family:'Tajawal',sans-serif;font-size:22px;font-weight:500;line-height:1.3;color:#E4F8F1;margin-top:7px;white-space:nowrap}
.arrow{position:relative;flex:0 0 50px;width:50px;height:50px;border-radius:50%;background:rgba(199,243,107,.16);border:1.5px solid rgba(199,243,107,.55);display:flex;align-items:center;justify-content:center;color:#E0FF87}
.arrow svg{width:25px;height:25px}
</style>
</head>
<body>
<div class="btn $extra">
  <div class="ico">$ico</div>
  <div class="txt"><div class="t1">$t1</div><div class="t2">$t2</div></div>
  <div class="arrow">$arrow</div>
</div>
</body>
</html>
"""
)

GITHUB_SVG = (
    '<svg viewBox="0 0 16 16" fill="currentColor" aria-hidden="true"><path d="M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 '
    '0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82'
    '.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 '
    '0 0 .67-.21 2.2.82.64-.18 1.32-.27 2-.27s1.36.09 2 .27c1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 '
    '0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.01 8.01 0 0 0 16 8c0-4.42-3.58-8-8-8z"/></svg>'
)
PLAY_SVG = (
    '<svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M4.2 2.4c-.5.3-.8.8-.8 1.5v16.2c0 .7.3 1.2.8 1.5l9.4-9.6L4.2 2.4z" opacity=".95"/>'
    '<path d="M17 8.1l-3.4 2.5 3.4 2.5 3-1.7c.9-.5.9-1.1 0-1.6L17 8.1z" opacity=".7"/>'
    '<path d="M4.2 21.6c.4.2 1 .2 1.6-.2l10.5-6-3.1-2.3-9 8.5z" opacity=".55"/></svg>'
)


def render_download_badges(chrome: str) -> list[Path]:
    specs = [
        ("github-release", GITHUB_SVG, True, "تحميل من GitHub", "أحدث إصدار • APK موقّع"),
        ("google-play", PLAY_SVG, False, "تحميل من Google Play", "التطبيق على متجر Google Play"),
    ]
    outs = []
    for slug, ico, alt, t1, t2 in specs:
        html = DL_BADGE_TEMPLATE.substitute(
            fonts=fonts_css(), extra="alt" if alt else "",
            ico=ico, t1=t1, t2=t2, arrow=icon("download"),
        )
        raw = BUILD / "badges" / f"{slug}@2x.png"
        render_html(html, raw, 600, 164, chrome, scale=2, transparent=True)
        out = OUT_ASSETS / "badges" / f"{slug}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        with Image.open(raw) as im:
            im.save(out, "PNG", optimize=True)
        outs.append(out)
    return outs


FACT_BADGE_TEMPLATE = Template(
    """<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<style>
$fonts
*{box-sizing:border-box;margin:0;padding:0}
html,body{width:500px;height:100px;overflow:hidden;background:transparent}
.b{position:absolute;right:14px;top:18px;width:300px;height:64px;border-radius:20px;background:linear-gradient(135deg,#0E8F72 0%,#0A6B56 48%,#064A3E 100%);border:1.5px solid rgba(199,243,107,.68);box-shadow:inset 0 1px 0 rgba(255,255,255,.20);display:flex;align-items:center;padding:0 12px 0 14px;gap:10px;direction:rtl;overflow:hidden;font-family:'Tajawal',sans-serif}
.b:after{content:'';position:absolute;left:-22px;top:-40px;width:120px;height:120px;border-radius:50%;background:radial-gradient(closest-side,rgba(199,243,107,.24),transparent);pointer-events:none}
.ic{position:relative;flex:0 0 38px;width:38px;height:38px;border-radius:12px;background:linear-gradient(145deg,#E7FF9F 0%,#C7F36B 55%,#A8EA3D 100%);display:flex;align-items:center;justify-content:center;color:#053D33;box-shadow:inset 0 1px 0 rgba(255,255,255,.55)}
.ic svg{width:22px;height:22px}
.t{position:relative;font-family:'Tajawal',sans-serif;font-size:24px;font-weight:700;line-height:1.2;color:#FFFFFF;white-space:nowrap;text-shadow:0 1px 2px rgba(0,0,0,.18)}
</style>
</head>
<body><div class="b"><div class="ic">$ico</div><div class="t">$text</div></div></body>
</html>
"""
)

FACT_BADGES = [
    ("offline", "wifi-off", "يعمل دون إنترنت"),
    ("arabic", "globe", "عربي بالكامل"),
    ("no-ads", "eye-off", "بدون إعلانات"),
    ("no-accounts", "user", "بدون حسابات"),
    ("local-ai", "sparkles", "ذكاء محلي"),
    ("android8", "smartphone", "أندرويد 8.0 فأحدث"),
]


def render_fact_badges(chrome: str) -> list[Path]:
    outs = []
    for slug, ic, text in FACT_BADGES:
        html = FACT_BADGE_TEMPLATE.substitute(fonts=fonts_css(), ico=icon(ic), text=text)
        raw = BUILD / "badges" / f"fact-{slug}@2x.png"
        render_html(html, raw, 500, 100, chrome, scale=2, transparent=True)
        out = OUT_ASSETS / "badges" / f"fact-{slug}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        with Image.open(raw) as im:
            bb = im.getbbox()
            pad = 6
            if bb:
                box = (max(0, bb[0] - pad), max(0, bb[1] - pad), min(im.width, bb[2] + pad), min(im.height, bb[3] + pad))
                im = im.crop(box)
            im.save(out, "PNG", optimize=True)
        outs.append(out)
    return outs


# --------------------------------------------------------------------------- #
# أيقونات المزايا SVG لملف README
# --------------------------------------------------------------------------- #
FEATURE_ICONS = [
    ("nutrition", "utensils"), ("scanner", "barcode"), ("library", "search"), ("training", "dumbbell"),
    ("coach", "sparkles"), ("models", "cpu"), ("progress", "chart"), ("water", "droplet"),
    ("plan", "calendar"), ("reports", "file"), ("privacy", "shield"), ("share", "share"),
]


def write_feature_icons() -> list[Path]:
    out_dir = OUT_ASSETS / "icons"
    out_dir.mkdir(parents=True, exist_ok=True)
    outs = []
    for slug, ic in FEATURE_ICONS:
        svg = (
            '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">'
            '<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">'
            '<stop offset="0" stop-color="#12C987"/><stop offset="0.55" stop-color="#0E8F72"/>'
            '<stop offset="1" stop-color="#075445"/></linearGradient></defs>'
            '<rect width="64" height="64" rx="18" fill="url(#g)"/>'
            '<circle cx="54" cy="10" r="16" fill="#C7F36B" opacity="0.16"/>'
            '<g transform="translate(14,14) scale(1.5)" fill="none" stroke="#E0FF87" stroke-width="1.9" '
            'stroke-linecap="round" stroke-linejoin="round">' + ICONS[ic] + "</g></svg>"
        )
        p = out_dir / f"feature-{slug}.svg"
        p.write_text(svg, encoding="utf-8")
        outs.append(p)
    return outs


# --------------------------------------------------------------------------- #
# التصيير عبر Chrome
# --------------------------------------------------------------------------- #
def find_chrome(explicit: str | None = None) -> str:
    candidates = [
        explicit, os.environ.get("CHROME"),
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
        "/usr/bin/google-chrome", "/usr/bin/chromium", "/usr/bin/chromium-browser",
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    ]
    for c in candidates:
        if c and Path(c).is_file():
            return str(c)
    raise SystemExit("لم يُعثر على Chrome/Chromium/Edge. مرّر --chrome أو اضبط CHROME.")


def render_html(html: str, out_path: Path, width: int, height: int, chrome: str, scale: int = 1, transparent: bool = False) -> None:
    out_path = Path(out_path)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    BUILD.mkdir(parents=True, exist_ok=True)
    html_path = BUILD / (out_path.parent.name + "_" + out_path.stem + ".html")
    html_path.write_text(html, encoding="utf-8")
    if out_path.exists():
        out_path.unlink()
    cmd = [
        chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--no-first-run",
        "--no-default-browser-check", "--disable-extensions", "--allow-file-access-from-files",
        f"--user-data-dir={BUILD / 'chrome-profile'}", "--virtual-time-budget=3500",
        f"--force-device-scale-factor={scale}", f"--window-size={width},{height}",
        f"--screenshot={out_path}", html_path.as_uri(),
    ]
    if transparent:
        cmd.insert(2, "--default-background-color=00000000")
    res = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
    if not out_path.exists():
        raise RuntimeError(f"فشل تصيير {out_path.name}: {res.stderr[-500:]}")


def verify() -> list[str]:
    errs: list[str] = []
    # icon
    icon_p = OUT_PLAY / "icon-512.png"
    with Image.open(icon_p) as im:
        if im.size != (512, 512):
            errs.append(f"icon size {im.size}")
    if icon_p.stat().st_size > 1_000_000:
        errs.append("icon > 1MB")
    # feature graphic
    fg_p = OUT_PLAY / "feature-graphic-1024x500.png"
    with Image.open(fg_p) as im:
        if im.size != (1024, 500):
            errs.append(f"feature graphic size {im.size}")
    if fg_p.stat().st_size > 15_000_000:
        errs.append("feature graphic > 15MB")
    # screenshots
    for i in range(1, len(SHOTS) + 1):
        matches = sorted(OUT_SHOTS.glob(f"{i:02d}-*.jpg"))
        if len(matches) != 1:
            errs.append(f"missing screenshot {i:02d}")
            continue
        p = matches[0]
        if p.stat().st_size > 8_000_000:
            errs.append(f"{p.name} > 8MB")
        with Image.open(p) as im:
            if im.size != (1080, 1920) or im.mode != "RGB":
                errs.append(f"{p.name} size/mode {im.size} {im.mode}")
    return errs


def main() -> int:
    global CHROME
    ap = argparse.ArgumentParser()
    ap.add_argument("--chrome")
    ap.add_argument("--only", choices=["shots", "fg", "icon", "readme"], help="تصيير جزء محدد فقط")
    args = ap.parse_args()
    CHROME = find_chrome(args.chrome)
    print("Chrome:", CHROME)
    BUILD.mkdir(parents=True, exist_ok=True)
    OUT_PLAY.mkdir(parents=True, exist_ok=True)
    OUT_SHOTS.mkdir(parents=True, exist_ok=True)
    OUT_ASSETS.mkdir(parents=True, exist_ok=True)
    if args.only in (None, "icon"):
        p = render_icon(CHROME)
        print("icon:", p.relative_to(ROOT), p.stat().st_size, "bytes")
    if args.only in (None, "fg"):
        p = render_feature_graphic(CHROME)
        print("feature graphic:", p.relative_to(ROOT), p.stat().st_size, "bytes")
    if args.only in (None, "readme"):
        for p in [render_banner(CHROME), *render_download_badges(CHROME), *render_fact_badges(CHROME), *write_feature_icons()]:
            print("readme asset:", p.relative_to(ROOT), p.stat().st_size, "bytes")
    if args.only in (None, "shots"):
        valid = {f"{i:02d}-{item['slug']}.jpg" for i, item in enumerate(SHOTS, 1)}
        for old in OUT_SHOTS.glob("*.jpg"):
            if old.name not in valid:
                old.unlink()
        for i, item in enumerate(SHOTS, 1):
            p = render_shot(item, i, CHROME)
            print(f"shot {i:02d}: {p.name}  {p.stat().st_size/1024:.0f}KB  sub={len(item['sub'])}")
    errs = verify()
    if errs:
        print("VERIFY FAILED:", *errs, sep="\n - ")
        return 1
    print("STORE ASSETS OK — screenshots:", len(list(OUT_SHOTS.glob("*.jpg"))),
          "| icon:", (OUT_PLAY / "icon-512.png").stat().st_size, "B",
          "| feature:", (OUT_PLAY / "feature-graphic-1024x500.png").stat().st_size, "B")
    return 0


if __name__ == "__main__":
    sys.exit(main())
