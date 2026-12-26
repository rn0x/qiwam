# -*- coding: utf-8 -*-
"""Build a contact sheet of logo candidates with large + small-size previews.
Usage: python tools/contact_sheet.py <out.png> <img1> [<img2> ...]
"""
import sys, os
from PIL import Image, ImageDraw

def main():
    out = sys.argv[1]
    files = sys.argv[2:]
    n = len(files)
    cols = 2 if n > 1 else 1
    rows = (n + cols - 1) // cols
    cell_w, cell_h = 720, 560
    sheet = Image.new("RGB", (cols * cell_w, rows * cell_h), (244, 247, 242))
    d = ImageDraw.Draw(sheet)
    for i, f in enumerate(files):
        im = Image.open(f).convert("RGBA")
        im.thumbnail((460, 460), Image.Resampling.LANCZOS)
        bg = Image.new("RGBA", (460, 460), (244, 247, 242, 255))
        ox = (460 - im.width) // 2
        oy = (460 - im.height) // 2
        bg.alpha_composite(im, (ox, oy))
        cx = (i % cols) * cell_w
        cy = (i // cols) * cell_h
        sheet.paste(bg.convert("RGB"), (cx + 16, cy + 44))
        # small previews
        for j, sz in enumerate((64, 40, 24)):
            small = Image.open(f).convert("RGBA").resize((sz, sz), Image.Resampling.LANCZOS)
            sheet.paste(small, (cx + 500, cy + 60 + j * 110), small)
            d.text((cx + 500, cy + 60 + j * 110 + sz + 2), f"{sz}px", fill=(64, 86, 78))
        # label
        label = os.path.basename(f)
        d.text((cx + 16, cy + 14), label, fill=(11, 31, 26))
    os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
    sheet.save(out)
    print("sheet", out, sheet.size)

if __name__ == "__main__":
    main()
