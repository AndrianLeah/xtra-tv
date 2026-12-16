"""Writes site/tests/light-reference.json: the page's light as Python computes it, for the JavaScript to match.

Run `python -I site/tools/light_reference.py`. The beams come from design/opening/light.py; the per-pixel formula
(flare, fade_top, shades) and the scenes copy the landing's beams.py, without the dither. Since R18 the hero has no
bottom fade (beams.py's `fade`): its beams run on past their section, and the points below beams.py's old fade show the
light carrying on. Install crosses below its note (R21) and its light fades out from below Download APK to the
footer's first line (R20, `fade_bottom`), as light.js's sceneFor places them. Points are at step centres (x = i * step + step / 2), 20 columns
by 15 rows on a fixed grid of the picture, half of the columns moved to the next odd pixel.
"""
import importlib.util
import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location("light", ROOT / "design" / "opening" / "light.py")
light = importlib.util.module_from_spec(spec)
spec.loader.exec_module(light)
Beam, encode, lin = light.Beam, light.encode, light.lin

VIOLET, MAGENTA = "#5F22FF", "#E81FA6"
WHITE = lin("#FFE9FB")
COLUMNS, ROWS = 20, 15


def swing(a, b, degrees):
    t = math.radians(degrees)
    dx, dy = b[0] - a[0], b[1] - a[1]
    return (a[0] + dx * math.cos(t) - dy * math.sin(t), a[1] + dx * math.sin(t) + dy * math.cos(t))


def cross_beams(w, cx, cy, h_end, wa=46, wv=330, wm=300, pv=2.2, pm=1.1):
    av, am = (-40.0, -60.0), (w + 40.0, -60.0)

    def end(a):
        dx, dy = cx - a[0], cy - a[1]
        t = (h_end - a[1]) / dy
        return (a[0] + dx * t, h_end)
    return [(av, end(av), wa, wv, VIOLET, pv, 1.0, 5), (am, end(am), wa, wm, MAGENTA, pm, 0.95, 21)]


def scene(name, w):
    """(height, step, beams, flare, fade_top, fade_bottom, shades) as light.js's sceneFor gives them, at the design's
    values."""
    if w >= 900:
        if name == "hero":
            return 900, 2, cross_beams(w, w / 2, 510, 1040), 0.2, None, None, \
                [(w / 2, 351, 672, 187, .65), (w / 2, 359, 553, 70, .78), (w / 2, 427, 386, 57, .91)]
        return 900, 2, cross_beams(w, w / 2, 632, 1112), 0.2, (0, 150), (670, 941), \
            [(w / 2, 286, 897, 300, .87), (w / 2, 394, 754, 164, .92), (w / 2, 543, 308, 89, .96)]
    s = min(2.3, max(0.82, w / 390))
    beams = dict(wa=18 * s, wv=150 * s, wm=136 * s)
    if name == "hero":
        return 740, 1, cross_beams(w, w / 2, 404, 840, **beams), 0.2, None, None, \
            [(w / 2, 226, 318 * s, 160, .72), (w / 2, 250, 287 * s, 107, .76), (w / 2, 331, 117 * s, 47, .81)]
    return 920, 1, cross_beams(w, w / 2, 676, 1056, **beams), 0.2, (0, 110), (708, 961), \
        [(w / 2, 266, 526 * s, 218, .92), (w / 2, 462, 344 * s, 177, .86), (w / 2, 597, 121 * s, 88, .9)]


def smoothstep(a, b, y):
    t = min(1.0, max(0.0, (y - a) / (b - a)))
    return t * t * (3 - 2 * t)


def pixel(beams, flare, fade_top, fade_bottom, shades, x, y):
    bs = [Beam(*b) for b in beams]
    e = [b.at(x, y) for b in bs]
    lit = [0.0, 0.0, 0.0]
    for b, k in zip(bs, e):
        for c in range(3):
            lit[c] += k * b.c[c]
    for c in range(3):
        lit[c] += flare * e[0] * e[1] * WHITE[c]
    k = 1.0
    if fade_top:
        k *= smoothstep(*fade_top, y)
    if fade_bottom:
        k *= 1 - smoothstep(*fade_bottom, y)
    for cx, cy, rx, ry, depth in shades:
        q = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
        k *= 1 - depth * math.exp(-q * 1.6)
    return [max(0, min(255, round(encode(v * k)))) for v in lit]


def reference():
    out = {}
    for name, w in (("hero", 1440), ("hero", 390), ("close", 1440), ("close", 390)):
        h, step, beams, flare, fade_top, fade_bottom, shades = scene(name, w)
        sw, sh = w // step, h // step
        points = []
        for r in range(ROWS):
            for c in range(COLUMNS):
                i, j = int((c + .5) * sw / COLUMNS), int((r + .5) * sh / ROWS)
                if c % 2:
                    i |= 1  # half of the points on odd columns: light.js interpolates some of those
                x, y = i * step + step / 2, j * step + step / 2
                points.append({"i": i, "j": j, "x": x, "y": y, "rgb": pixel(beams, flare, fade_top, fade_bottom, shades, x, y)})
        out[f"{name}@{w}"] = {"name": name, "width": w, "height": h, "step": step, "points": points}
    return out


if __name__ == "__main__":
    path = ROOT / "site" / "tests" / "light-reference.json"
    path.write_text(json.dumps(reference(), separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")
    print(path)
