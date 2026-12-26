# -*- coding: utf-8 -*-
"""Generate QIWAM brand 3.0 assets from docs/brand/logo.svg (single source of truth).

Outputs:
- app/src/main/res/drawable/ic_launcher_foreground.xml   (adaptive foreground, transparent bg)
- app/src/main/res/drawable/ic_launcher_background.xml   (adaptive full-bleed background)
- app/src/main/res/drawable/ic_launcher_legacy.xml       (legacy squircle icon)
- app/src/main/res/drawable/ic_launcher_monochrome.xml   (themed icon layer)
- app/src/main/res/drawable/ic_stat_qiwam.xml            (monochrome notification icon)
- app/src/main/java/me/rn0x/qiwam/core/brand/QiwamMark.kt (shared geometry for Compose/Canvas)
- docs/brand/mark.svg                                    (mark only, transparent background)
- docs/brand/previews/*.svg                              (adaptive masks + notification previews)
"""
import os
import re
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SVG = os.path.join(ROOT, "docs", "brand", "logo.svg")
NS = "{http://www.w3.org/2000/svg}"


def norm(d):
    return re.sub(r"\s+", " ", d.strip())


def fmt(v):
    s = f"{v:.4f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


def coord_bbox(d):
    nums = [float(x) for x in re.findall(r"-?\d+(?:\.\d+)?", d)]
    pts = list(zip(nums[0::2], nums[1::2]))
    xs = [p[0] for p in pts]
    ys = [p[1] for p in pts]
    return min(xs), min(ys), max(xs), max(ys)


def circle_path(cx, cy, r):
    return (
        f"M{fmt(cx - r)},{fmt(cy)} a{fmt(r)},{fmt(r)} 0 1,0 {fmt(2 * r)},0 "
        f"a{fmt(r)},{fmt(r)} 0 1,0 {fmt(-2 * r)},0 Z"
    )


def parse_master():
    root = ET.parse(SVG).getroot()
    clip_g = None
    for el in root:
        if el.tag == NS + "g" and el.attrib.get("clip-path"):
            clip_g = el
    if clip_g is None:
        raise SystemExit("clip group not found")
    rects = clip_g.findall(NS + "rect")
    bands = clip_g.findall(NS + "path")
    glyph = leaf = vein = None
    dots = []
    for el in root:
        if el.tag == NS + "path":
            fill = el.attrib.get("fill", "")
            if fill == "url(#white)":
                glyph = el
            elif fill == "url(#lime)":
                leaf = el
            elif fill == "#064A3C":
                vein = el
        elif el.tag == NS + "circle":
            dots.append(el)
    if glyph is None or leaf is None or vein is None or len(dots) != 2 or len(bands) != 3:
        raise SystemExit("unexpected master SVG structure")
    clip_rect = None
    for cp in root.iter(NS + "clipPath"):
        cr = cp.find(NS + "rect")
        if cr is not None and "rx" in cr.attrib:
            clip_rect = cr
            break
    if clip_rect is None:
        raise SystemExit("clip rect not found")
    return {
        "tile_x": float(rects[0].attrib["x"]),
        "tile_y": float(rects[0].attrib["y"]),
        "tile_size": float(rects[0].attrib["width"]),
        "tile_r": float(clip_rect.attrib["rx"]),
        "bands": [(norm(b.attrib["d"]), b.attrib["fill"], float(b.attrib.get("opacity", "1"))) for b in bands],
        "glyph": norm(glyph.attrib["d"]),
        "leaf": norm(leaf.attrib["d"]),
        "vein": norm(vein.attrib["d"]),
        "dotL": (float(dots[0].attrib["cx"]), float(dots[0].attrib["cy"]), float(dots[0].attrib["r"])),
        "dotR": (float(dots[1].attrib["cx"]), float(dots[1].attrib["cy"]), float(dots[1].attrib["r"])),
    }


M = parse_master()
TX, TY, TS, TR = M["tile_x"], M["tile_y"], M["tile_size"], M["tile_r"]
TX1, TY1 = TX + TS, TY + TS
CENTER_X, CENTER_Y = TX + TS / 2, TY + TS / 2  # 512, 512

# ---- master gradients (docs/brand/logo.svg) ----
TILE_STOPS = [(0.0, "#12C987", 1.0), (0.20, "#0AAB78", 1.0), (0.48, "#087B60", 1.0),
              (0.76, "#055B49", 1.0), (1.0, "#003F34", 1.0)]
TILE_G = (TX + 0.08 * TS, TY + 0.02 * TS, TX + 0.94 * TS, TY + 0.98 * TS)
GLOW_STOPS = [(0.0, "#39E6A7", 0.22), (0.55, "#1AC48F", 0.06), (1.0, "#0E8F72", 0.0)]
GLOW = (TX + 0.10 * TS, TY + 0.02 * TS, 0.9 * TS)
LIME_STOPS = [(0.0, "#E0FF87", 1.0), (0.52, "#C7F36B", 1.0), (1.0, "#A8EA3D", 1.0)]
WHITE_STOPS = [(0.0, "#FFFFFF", 1.0), (1.0, "#F7F8F5", 1.0)]

GX0, GY0, GX1, GY1 = coord_bbox(M["glyph"])
GLYPH_G = (GX0 + 0.12 * (GX1 - GX0), GY0, GX0 + 0.82 * (GX1 - GX0), GY1)
LX0, LY0, LX1, LY1 = coord_bbox(M["leaf"])
LEAF_G = (LX0 + 0.16 * (LX1 - LX0), LY0 + 0.04 * (LY1 - LY0),
          LX0 + 0.86 * (LX1 - LX0), LY0 + 0.98 * (LY1 - LY0))
DLX, DLY, DLR = M["dotL"]
DRX, DRY, DRR = M["dotR"]
DOTL_G = (DLX - 0.68 * DLR, DLY - 0.92 * DLR, DLX + 0.72 * DLR, DLY + 0.96 * DLR)
DOTR_G = (DRX - 0.68 * DRR, DRY - 0.92 * DRR, DRX + 0.72 * DRR, DRY + 0.96 * DRR)
VEIN_COLOR = "#064A3C"

TILE_PATH = (
    f"M{fmt(TX + TR)},{fmt(TY)} H{fmt(TX1 - TR)} A{fmt(TR)},{fmt(TR)} 0 0,1 {fmt(TX1)},{fmt(TY + TR)} "
    f"V{fmt(TY1 - TR)} A{fmt(TR)},{fmt(TR)} 0 0,1 {fmt(TX1 - TR)},{fmt(TY1)} H{fmt(TX + TR)} "
    f"A{fmt(TR)},{fmt(TR)} 0 0,1 {fmt(TX)},{fmt(TY1 - TR)} V{fmt(TY + TR)} A{fmt(TR)},{fmt(TR)} 0 0,1 {fmt(TX + TR)},{fmt(TY)} Z"
)
RECT_PATH = f"M{fmt(TX)},{fmt(TY)} H{fmt(TX1)} V{fmt(TY1)} H{fmt(TX)} Z"


def argb(hexcolor, opacity=1.0):
    h = hexcolor.lstrip("#").upper()
    a = int(round(opacity * 255))
    return f"#{a:02X}{h}"


def kint(hexcolor, opacity=1.0):
    s = argb(hexcolor, opacity)[1:]
    v = int(s, 16)
    return f"0x{s}" + (".toInt()" if v > 0x7FFFFFFF else "")


def xf_linear(indent, g, stops):
    x0, y0, x1, y1 = g
    out = f'{indent}<aapt:attr name="android:fillColor">\n'
    out += (f'{indent}    <gradient android:type="linear" android:startX="{fmt(x0)}" '
            f'android:startY="{fmt(y0)}" android:endX="{fmt(x1)}" android:endY="{fmt(y1)}">\n')
    for off, col, op in stops:
        out += f'{indent}        <item android:color="{argb(col, op)}" android:offset="{fmt(off)}" />\n'
    out += f'{indent}    </gradient>\n{indent}</aapt:attr>\n'
    return out


def xf_radial(indent, center, stops):
    cx, cy, r = center
    out = f'{indent}<aapt:attr name="android:fillColor">\n'
    out += (f'{indent}    <gradient android:type="radial" android:centerX="{fmt(cx)}" '
            f'android:centerY="{fmt(cy)}" android:gradientRadius="{fmt(r)}" android:tileMode="clamp">\n')
    for off, col, op in stops:
        out += f'{indent}        <item android:color="{argb(col, op)}" android:offset="{fmt(off)}" />\n'
    out += f'{indent}    </gradient>\n{indent}</aapt:attr>\n'
    return out


def path_linear(path_data, g, stops, indent="        "):
    return (f'{indent}<path android:pathData="{path_data}">\n'
            + xf_linear(indent + "    ", g, stops)
            + f'{indent}</path>\n')


def path_radial(path_data, center, stops, indent="        "):
    return (f'{indent}<path android:pathData="{path_data}">\n'
            + xf_radial(indent + "    ", center, stops)
            + f'{indent}</path>\n')


def path_solid(path_data, fill, indent="        "):
    return f'{indent}<path android:pathData="{path_data}" android:fillColor="{fill}" />\n'


XML_HEADER = ('<?xml version="1.0" encoding="utf-8"?>\n'
              '<!-- Generated by tools/build_brand_assets.py from docs/brand/logo.svg — do not edit by hand. -->\n')


def vector_open(w=108, h=108, vw=108, vh=108):
    return (XML_HEADER +
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    xmlns:aapt="http://schemas.android.com/aapt"\n'
            f'    android:width="{w}dp"\n    android:height="{h}dp"\n'
            f'    android:viewportWidth="{vw}"\n    android:viewportHeight="{vh}">\n')


# ---- Mark drawing block shared by foreground / legacy / monochrome ----
def mark_paths_xml(indent, include_vein=True, solid_color=None):
    if solid_color:
        out = path_solid(M["glyph"], solid_color, indent)
        out += path_solid(circle_path(DLX, DLY, DLR), solid_color, indent)
        out += path_solid(circle_path(DRX, DRY, DRR), solid_color, indent)
        out += path_solid(M["leaf"], solid_color, indent)
        return out
    out = path_linear(M["glyph"], GLYPH_G, WHITE_STOPS, indent)
    out += path_linear(circle_path(DLX, DLY, DLR), DOTL_G, LIME_STOPS, indent)
    out += path_linear(circle_path(DRX, DRY, DRR), DOTR_G, LIME_STOPS, indent)
    out += path_linear(M["leaf"], LEAF_G, LIME_STOPS, indent)
    if include_vein:
        out += path_solid(M["vein"], argb(VEIN_COLOR), indent)
    return out


# ---- Adaptive icon layers (tile square 968 mapped to 77dp inside the 108dp viewport) ----
FG_SCALE = 77.0 / TS
FG_TX = 54.0 - CENTER_X * FG_SCALE
FG_TY = 54.0 - CENTER_Y * FG_SCALE

BG_SCALE = 108.0 / TS
BG_TX = -TX * BG_SCALE
BG_TY = -TY * BG_SCALE

fg_xml = vector_open()
fg_xml += (f'    <group android:name="mark" android:translateX="{FG_TX:.5f}" android:translateY="{FG_TY:.5f}" '
           f'android:scaleX="{FG_SCALE:.8f}" android:scaleY="{FG_SCALE:.8f}">\n')
fg_xml += mark_paths_xml("        ")
fg_xml += '    </group>\n</vector>\n'

bg_xml = vector_open()
bg_xml += (f'    <group android:name="bg" android:translateX="{BG_TX:.6f}" android:translateY="{BG_TY:.6f}" '
           f'android:scaleX="{BG_SCALE:.8f}" android:scaleY="{BG_SCALE:.8f}">\n')
bg_xml += path_linear(RECT_PATH, TILE_G, TILE_STOPS)
bg_xml += path_radial(RECT_PATH, GLOW, GLOW_STOPS)
for (d, col, op) in M["bands"]:
    bg_xml += path_solid(d, argb(col, op))
bg_xml += '    </group>\n</vector>\n'

mono_xml = vector_open()
mono_xml += (f'    <group android:name="mark" android:translateX="{FG_TX:.5f}" android:translateY="{FG_TY:.5f}" '
             f'android:scaleX="{FG_SCALE:.8f}" android:scaleY="{FG_SCALE:.8f}">\n')
mono_xml += mark_paths_xml("        ", include_vein=False, solid_color="#FFFFFFFF")
mono_xml += '    </group>\n</vector>\n'

# ---- Legacy icon (whole 1024 grid mapped to 108dp) ----
LG_SCALE = 108.0 / 1024.0
legacy_xml = vector_open()
legacy_xml += f'    <group android:name="logo" android:scaleX="{LG_SCALE:.8f}" android:scaleY="{LG_SCALE:.8f}">\n'
legacy_xml += f'        <clip-path android:pathData="{TILE_PATH}" />\n'
legacy_xml += path_linear(TILE_PATH, TILE_G, TILE_STOPS)
legacy_xml += path_radial(TILE_PATH, GLOW, GLOW_STOPS)
for (d, col, op) in M["bands"]:
    legacy_xml += path_solid(d, argb(col, op))
legacy_xml += mark_paths_xml("        ")
legacy_xml += '    </group>\n</vector>\n'

# ---- Notification small icon (glyph + two dots only, monochrome, 24dp) ----
# bbox of glyph + dots
nx0 = min(GX0, DLX - DLR, DRX - DRR)
nx1 = max(GX1, DLX + DLR, DRX + DRR)
ny0 = min(GY0, DLY - DLR, DRY - DRR)
ny1 = max(GY1, DLY + DLR, DRY + DRR)
N_SIZE = 20.0
N_SCALE = N_SIZE / max(nx1 - nx0, ny1 - ny0)
N_TX = 12.0 - (nx0 + nx1) / 2 * N_SCALE
N_TY = 12.0 - (ny0 + ny1) / 2 * N_SCALE
stat_xml = vector_open(24, 24, 24, 24)
stat_xml += (f'    <group android:translateX="{N_TX:.4f}" android:translateY="{N_TY:.4f}" '
             f'android:scaleX="{N_SCALE:.6f}" android:scaleY="{N_SCALE:.6f}">\n')
stat_xml += path_solid(M["glyph"], "#FFFFFFFF")
stat_xml += path_solid(circle_path(DLX, DLY, DLR), "#FFFFFFFF")
stat_xml += path_solid(circle_path(DRX, DRY, DRR), "#FFFFFFFF")
stat_xml += '    </group>\n</vector>\n'

# ---- Kotlin geometry object ----
def kstr(d, indent="    "):
    """Split a long path string into concatenated Kotlin literals at spaces."""
    chunks = []
    rest = d
    while len(rest) > 420:
        cut = rest.rfind(" ", 0, 420)
        if cut <= 0:
            cut = 420
        # keep the separator space at the end of the chunk so concatenation
        # restores the original path data exactly (numbers must stay separated)
        chunks.append(rest[:cut] + " ")
        rest = rest[cut:].lstrip()
    chunks.append(rest)
    if "".join(chunks) != d:
        raise SystemExit("kstr round-trip mismatch for path: " + d[:60])
    if len(chunks) == 1:
        return f'"{chunks[0]}"'
    return (" +\n" + indent + "    ").join(f'"{c}"' for c in chunks)


def kstops(stops):
    return "floatArrayOf(" + ", ".join(f"{fmt(o)}f" for o, _, _ in stops) + ")"


def kcolors(stops):
    return "intArrayOf(" + ", ".join(kint(c, o) for _, c, o in stops) + ")"


def kgrad(g):
    return ", ".join(f"{fmt(v)}f" for v in g)


BANDS = M["bands"]
BAND_NAMES = ["BAND_1", "BAND_2", "BAND_3"]
kt = []
kt.append("package me.rn0x.qiwam.core.brand\n\n")
kt.append("/**\n"
          " * هندسة شعار «قِوام» 3.0 — المصدر الواحد لرسم الشعار في Compose وCanvas (PDF وبطاقات المشاركة).\n"
          " * جميع الإحداثيات على شبكة 1024×1024 مطابقة للملف docs/brand/logo.svg (المولّد: tools/build_brand_assets.py).\n"
          " */\n")
kt.append("object QiwamMark {\n")
kt.append("    const val VIEW = 1024f\n\n")
kt.append("    // ── البلاطة والخلفية ──\n")
kt.append(f"    const val TILE_X = {fmt(TX)}f\n    const val TILE_Y = {fmt(TY)}f\n")
kt.append(f"    const val TILE_SIZE = {fmt(TS)}f\n    const val TILE_RADIUS = {fmt(TR)}f\n")
kt.append(f"    const val TILE_PATH = {kstr(TILE_PATH, '    ')}\n")
kt.append(f'    const val RECT_PATH = "{RECT_PATH}"\n')
for i, (d, _, _) in enumerate(BANDS):
    kt.append(f"    const val {BAND_NAMES[i]}_PATH = {kstr(d, '    ')}\n")
kt.append(f"    val TILE_STOPS = {kstops(TILE_STOPS)}\n")
kt.append(f"    val TILE_COLORS = {kcolors(TILE_STOPS)}\n")
kt.append(f"    const val TILE_GRAD_X0 = {fmt(TILE_G[0])}f\n    const val TILE_GRAD_Y0 = {fmt(TILE_G[1])}f\n")
kt.append(f"    const val TILE_GRAD_X1 = {fmt(TILE_G[2])}f\n    const val TILE_GRAD_Y1 = {fmt(TILE_G[3])}f\n")
kt.append(f"    val GLOW_STOPS = {kstops(GLOW_STOPS)}\n    val GLOW_COLORS = {kcolors(GLOW_STOPS)}\n")
kt.append(f"    const val GLOW_CX = {fmt(GLOW[0])}f\n    const val GLOW_CY = {fmt(GLOW[1])}f\n    const val GLOW_R = {fmt(GLOW[2])}f\n")
for i, (_, col, op) in enumerate(BANDS):
    kt.append(f"    const val {BAND_NAMES[i]}_COLOR = {kint(col, op)}\n")
kt.append("\n    // ── العلامة البيضاء (ق/ورقة) ──\n")
kt.append(f"    const val GLYPH_PATH = {kstr(M['glyph'], '    ')}\n")
kt.append(f"    val GLYPH_STOPS = {kstops(WHITE_STOPS)}\n    val GLYPH_COLORS = {kcolors(WHITE_STOPS)}\n")
kt.append(f"    const val GLYPH_GRAD_X0 = {fmt(GLYPH_G[0])}f\n    const val GLYPH_GRAD_Y0 = {fmt(GLYPH_G[1])}f\n")
kt.append(f"    const val GLYPH_GRAD_X1 = {fmt(GLYPH_G[2])}f\n    const val GLYPH_GRAD_Y1 = {fmt(GLYPH_G[3])}f\n")
kt.append("\n    // ── النقطتان الليمونيتان (تدرّج مشترك) ──\n")
kt.append(f"    val LIME_STOPS = {kstops(LIME_STOPS)}\n    val LIME_COLORS = {kcolors(LIME_STOPS)}\n")
for name, c, g in (("DOT_LEFT", M["dotL"], DOTL_G), ("DOT_RIGHT", M["dotR"], DOTR_G)):
    kt.append(f"    const val {name}_CX = {fmt(c[0])}f\n    const val {name}_CY = {fmt(c[1])}f\n    const val {name}_R = {fmt(c[2])}f\n")
    kt.append(f"    const val {name}_GRAD_X0 = {fmt(g[0])}f\n    const val {name}_GRAD_Y0 = {fmt(g[1])}f\n")
    kt.append(f"    const val {name}_GRAD_X1 = {fmt(g[2])}f\n    const val {name}_GRAD_Y1 = {fmt(g[3])}f\n")
kt.append("\n    // ── الورقة الليمونية والعرق الداكن ──\n")
kt.append(f"    const val LEAF_PATH = {kstr(M['leaf'], '    ')}\n")
kt.append(f"    const val LEAF_GRAD_X0 = {fmt(LEAF_G[0])}f\n    const val LEAF_GRAD_Y0 = {fmt(LEAF_G[1])}f\n")
kt.append(f"    const val LEAF_GRAD_X1 = {fmt(LEAF_G[2])}f\n    const val LEAF_GRAD_Y1 = {fmt(LEAF_G[3])}f\n")
kt.append(f"    const val VEIN_PATH = {kstr(M['vein'], '    ')}\n")
kt.append(f"    const val VEIN_COLOR = {kint(VEIN_COLOR)}\n")
kt.append("}\n")
kotlin_src = "".join(kt)

# ---- docs/brand/mark.svg (mark only, transparent) ----
defs_extra = '''  <defs>
    <linearGradient id="lime" x1="0.16" y1="0.04" x2="0.86" y2="0.98">
      <stop offset="0" stop-color="#E0FF87"/>
      <stop offset="0.52" stop-color="#C7F36B"/>
      <stop offset="1" stop-color="#A8EA3D"/>
    </linearGradient>
    <linearGradient id="limeDotL" x1="0.16" y1="0.04" x2="0.86" y2="0.98">
      <stop offset="0" stop-color="#E0FF87"/>
      <stop offset="0.52" stop-color="#C7F36B"/>
      <stop offset="1" stop-color="#A8EA3D"/>
    </linearGradient>
    <linearGradient id="white" x1="0.12" y1="0" x2="0.82" y2="1">
      <stop offset="0" stop-color="#FFFFFF"/>
      <stop offset="1" stop-color="#F7F8F5"/>
    </linearGradient>
  </defs>
'''
mark_svg = ('<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024">\n'
            '  <title>QIWAM — logo mark (transparent background)</title>\n'
            + defs_extra
            + f'  <path d="{M["glyph"]}" fill="url(#white)"/>\n'
            + f'  <circle cx="{fmt(DLX)}" cy="{fmt(DLY)}" r="{fmt(DLR)}" fill="url(#limeDotL)"/>\n'
            + f'  <circle cx="{fmt(DRX)}" cy="{fmt(DRY)}" r="{fmt(DRR)}" fill="url(#limeDotL)"/>\n'
            + f'  <path d="{M["leaf"]}" fill="url(#lime)"/>\n'
            + f'  <path d="{M["vein"]}" fill="{VEIN_COLOR}"/>\n'
            + '</svg>\n')

# ---- previews (adaptive masks + notification) ----
def master_layers(group_transform, which):
    """Reuse master element markup inside an SVG group."""
    tile_rect = (f'<rect x="{fmt(TX)}" y="{fmt(TY)}" width="{fmt(TS)}" height="{fmt(TS)}" fill="url(#tile)"/>')
    glow_rect = (f'<rect x="{fmt(TX)}" y="{fmt(TY)}" width="{fmt(TS)}" height="{fmt(TS)}" fill="url(#glow)"/>')
    bands = "".join(f'<path d="{d}" fill="{c}" opacity="{fmt(o)}"/>' for d, c, o in BANDS)
    mark = (f'<path d="{M["glyph"]}" fill="url(#white)"/>'
            f'<circle cx="{fmt(DLX)}" cy="{fmt(DLY)}" r="{fmt(DLR)}" fill="url(#lime)"/>'
            f'<circle cx="{fmt(DRX)}" cy="{fmt(DRY)}" r="{fmt(DRR)}" fill="url(#lime)"/>'
            f'<path d="{M["leaf"]}" fill="url(#lime)"/>'
            f'<path d="{M["vein"]}" fill="{VEIN_COLOR}"/>')
    if which == "bg":
        return tile_rect + glow_rect + bands
    return mark


master_defs = '''  <defs>
    <linearGradient id="tile" x1="0.08" y1="0.02" x2="0.94" y2="0.98">
      <stop offset="0" stop-color="#12C987"/><stop offset="0.20" stop-color="#0AAB78"/>
      <stop offset="0.48" stop-color="#087B60"/><stop offset="0.76" stop-color="#055B49"/>
      <stop offset="1" stop-color="#003F34"/>
    </linearGradient>
    <radialGradient id="glow" cx="0.10" cy="0.02" r="0.9">
      <stop offset="0" stop-color="#39E6A7" stop-opacity="0.22"/>
      <stop offset="0.55" stop-color="#1AC48F" stop-opacity="0.06"/>
      <stop offset="1" stop-color="#0E8F72" stop-opacity="0"/>
    </radialGradient>
    <linearGradient id="lime" x1="0.16" y1="0.04" x2="0.86" y2="0.98">
      <stop offset="0" stop-color="#E0FF87"/><stop offset="0.52" stop-color="#C7F36B"/><stop offset="1" stop-color="#A8EA3D"/>
    </linearGradient>
    <linearGradient id="white" x1="0.12" y1="0" x2="0.82" y2="1">
      <stop offset="0" stop-color="#FFFFFF"/><stop offset="1" stop-color="#F7F8F5"/>
    </linearGradient>
'''


def adaptive_preview(mask):
    if mask == "circle":
        mask_def = '<clipPath id="m"><circle cx="54" cy="54" r="36"/></clipPath>'
    else:
        mask_def = '<clipPath id="m"><rect x="16" y="16" width="76" height="76" rx="24"/></clipPath>'
    return ('<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 108 108">\n'
            + master_defs + '    ' + mask_def + '\n  </defs>\n'
            + '  <g clip-path="url(#m)">\n'
            + f'    <g transform="translate({BG_TX:.6f},{BG_TY:.6f}) scale({BG_SCALE:.8f})">{master_layers(None, "bg")}</g>\n'
            + f'    <g transform="translate({FG_TX:.5f},{FG_TY:.5f}) scale({FG_SCALE:.8f})">{master_layers(None, "mark")}</g>\n'
            + '  </g>\n</svg>\n')


def stat_preview(with_leaf=False):
    leaf = (f'<path d="{M["leaf"]}" fill="#FFFFFF"/>') if with_leaf else ""
    return ('<svg xmlns="http://www.w3.org/2000/svg" width="240" height="240" viewBox="0 0 24 24">\n'
            '  <rect width="24" height="24" rx="5" fill="#0F2420"/>\n'
            + (f'  <g transform="translate({N_TX:.4f},{N_TY:.4f}) scale({N_SCALE:.6f})" fill="#FFFFFF">'
               f'<path d="{M["glyph"]}"/><circle cx="{fmt(DLX)}" cy="{fmt(DLY)}" r="{fmt(DLR)}"/>'
               f'<circle cx="{fmt(DRX)}" cy="{fmt(DRY)}" r="{fmt(DRR)}"/>{leaf}</g>\n')
            + '</svg>\n')


def write(path, content):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8", newline="\n") as f:
        f.write(content)
    print("wrote", path, len(content), "chars")


write("app/src/main/res/drawable/ic_launcher_foreground.xml", fg_xml)
write("app/src/main/res/drawable/ic_launcher_background.xml", bg_xml)
write("app/src/main/res/drawable/ic_launcher_legacy.xml", legacy_xml)
write("app/src/main/res/drawable/ic_launcher_monochrome.xml", mono_xml)
write("app/src/main/res/drawable/ic_stat_qiwam.xml", stat_xml)
write("app/src/main/java/me/rn0x/qiwam/core/brand/QiwamMark.kt", kotlin_src)
write("docs/brand/mark.svg", mark_svg)
write("docs/brand/previews/adaptive_circle.svg", adaptive_preview("circle"))
write("docs/brand/previews/adaptive_squircle.svg", adaptive_preview("squircle"))
write("docs/brand/previews/stat_icon.svg", stat_preview(False))

print("\n--- key numbers ---")
print("glyph bbox", (GX0, GY0, GX1, GY1), "gradient", GLYPH_G)
print("leaf bbox", (LX0, LY0, LX1, LY1), "gradient", LEAF_G)
print("dotL grad", DOTL_G, "dotR grad", DOTR_G)
print("foreground transform: translate", round(FG_TX, 5), "scale", round(FG_SCALE, 8))
print("background transform: translate", round(BG_TX, 6), "scale", round(BG_SCALE, 8))
print("notification transform: translate", round(N_TX, 4), round(N_TY, 4), "scale", round(N_SCALE, 6))
