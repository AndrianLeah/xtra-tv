"""The contact sheet: four pictures large, then all twelve small, laid out as the landing's first pictures-sheet.png.

    python design/stream-pictures/sheet.py           # .superpowers/landing/pictures-3d/pictures-3d-sheet.png
    python design/stream-pictures/sheet.py preview   # from the previews, into their folder
"""
import os
import sys

from PIL import Image


HERE = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))),
                    ".superpowers", "landing", "pictures-3d")
BIG = ["driftwave", "lunaplays", "kairo_tv", "pixelpasta"]
ORDER = ["lunaplays", "kairo_tv", "mossyboots", "rookplays", "pixelpasta", "driftwave", "sabbia", "nebula_nik",
         "tinyforge", "emberfox", "quietmoth", "harbor"]


def main(preview=False):
    src = os.path.join(HERE, "preview") if preview else HERE
    out = os.path.join(src, "sheet.png") if preview else os.path.join(HERE, "pictures-3d-sheet.png")
    pad, W = 20, 1910
    bw = (W - 3 * pad) // 2
    bh = bw * 9 // 16
    sw = (W - 5 * pad) // 4
    shh = sw * 9 // 16
    H = pad + 2 * (bh + pad) + 3 * (shh + pad)
    sheet = Image.new("RGB", (W, H), (12, 12, 14))
    for i, n in enumerate(BIG):
        im = Image.open(os.path.join(src, n + ".png")).convert("RGB").resize((bw, bh), Image.LANCZOS)
        sheet.paste(im, (pad + (i % 2) * (bw + pad), pad + (i // 2) * (bh + pad)))
    y0 = pad + 2 * (bh + pad)
    for i, n in enumerate(ORDER):
        im = Image.open(os.path.join(src, n + ".png")).convert("RGB").resize((sw, shh), Image.LANCZOS)
        sheet.paste(im, (pad + (i % 4) * (sw + pad), y0 + (i // 4) * (shh + pad)))
    sheet.save(out)
    print(out)


if __name__ == "__main__":
    main("preview" in sys.argv[1:])
