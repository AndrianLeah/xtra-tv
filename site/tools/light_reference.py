"""Writes site/tests/light-reference.json: the page's light as Python computes it, for the JavaScript to match.

Run `python -I site/tools/light_reference.py`. The beams and the light of a pixel are design/opening/light.py's; the
scenes are written here a second time, from what they are for, so that a slip in light.js shows as a difference.
Nothing is dithered, and the noise keeps its full precision, which the page's tables round to a byte.

- **Hero.** The beams cross on the remote's OK. Beside the words they come from two points 940 px left and 230 px right of
  it (at 1440 wide), over the window; under the words, on a phone, from the two top corners. A light shade lies over all
  the words, and a deep one on each line where a beam passes behind it. The light goes out gradually around the
  section's end. With a stream open the beams stand aside, at 0.4 of their power.
- **Close (Install).** The beams cross below the note, on Download APK, from beyond the window's two sides; they are
  drawn from 300 px over the section, so that its top cuts nothing, and go out before the footer. Four shades follow the
  steps and the note.

Points are at step centres (x = i * step + step / 2; y counts from the picture's first row, `from`), on a fixed grid of
the picture, half of the columns moved to the next odd pixel.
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
COLUMNS, ROWS = 13, 9
WIDE = 900


def clamp(v, low, high):
    return max(low, min(high, v))


def turned(a, b, degrees):
    """`b` turned around `a`, clockwise on screen."""
    t = math.radians(degrees)
    dx, dy = b[0] - a[0], b[1] - a[1]
    return (a[0] + dx * math.cos(t) - dy * math.sin(t), a[1] + dx * math.sin(t) + dy * math.cos(t))


def crossing(cross, sources, end_y, widths, powers, turns=(0, 0)):
    """The two beams, violet then magenta: each runs from its source through `cross` down to `end_y`."""
    beams = []
    for source, (at_source, at_end), power, turn, colour, fade, seed in zip(
            sources, widths, powers, turns, (VIOLET, MAGENTA), (1.0, 0.95), (5, 21)):
        along = (end_y - source[1]) / (cross[1] - source[1])
        end = (source[0] + (cross[0] - source[0]) * along, end_y)
        beams.append((source, turned(source, end, turn), at_source, at_end, colour, power, fade, seed))
    return beams


def phone_scale(w):
    """How much a phone's beams grow with its width."""
    return clamp(w / 390, 0.82, 2.3)


def under_the_words(w, cross):
    return abs(cross[0] - w / 2) < 0.12 * w


def hero_beams(w, cross, aside):
    cx, cy = cross
    middle = under_the_words(w, cross)
    power = 1 - 0.6 * aside
    powers = (2.2 * power, 1.2 * power)
    if middle:
        s = phone_scale(w)
        turns = (13 * aside, -13 * aside)
        return crossing(cross, [(-20, -40), (w + 20, -40)], cy + 336, [(16 * s, 130 * s), (16 * s, 110 * s)], powers, turns)
    s = clamp(w / 1440, 0.55, 1)
    turns = (40 * aside, -34 * aside)
    return crossing(cross, [(cx - 940 * s, -60), (cx + 230 * s, -60)], cy + 526, [(46 * s, 300 * s), (46 * s, 230 * s)],
                    powers, turns)


def bounds(boxes):
    left, top = min(b["x"] for b in boxes), min(b["y"] for b in boxes)
    return left, top, max(b["x"] + b["w"] for b in boxes) - left, max(b["y"] + b["h"] for b in boxes) - top


def hero_shades(w, beams, words):
    """(cx, cy, rx, ry, depth): one over the words that stand together, then the three lines a beam covers most."""
    spread = min(200, 0.18 * w)
    covered = []
    for word in words:
        cy = word["y"] + word["h"] / 2
        for a, b, at_source, at_end, *_ in beams:
            along = (cy - a[1]) / (b[1] - a[1])
            middle = a[0] + (b[0] - a[0]) * along
            width = at_source + (at_end - at_source) * along
            slant = math.dist(a, b) / abs(b[1] - a[1])  # a level line crosses a slanting beam at more than its width
            reach = 0.75 * width * slant
            left, right = max(word["x"], middle - reach), min(word["x"] + word["w"], middle + reach)
            if right > left:
                depth = 0.88 if word.get("apart") else 0.975
                covered.append((right - left,
                                ((left + right) / 2, cy, 0.8 * (right - left) + spread, 0.9 * word["h"] + 32, depth)))
    covered.sort(key=lambda entry: entry[0], reverse=True)
    left, top, width, height = bounds([word for word in words if not word.get("apart")])
    over_all = (left + width / 2, top + height / 2, max(120, 0.62 * width), height / 2 + 48, 0.62)
    return [over_all] + [shade for _, shade in covered[:3]]


def hero(w, cross=None, words=None, height=None, aside=0):
    wide = w >= WIDE
    if cross is None:
        cross = (w / 2 + 550 * min(1, w / 1440), 474) if wide else (w / 2, 664)
    if words is None:
        lines = [(56, 218, 727, 32), (56, 262, 335, 20)] if wide else [(30, 204, 330, 49)]
        words = [dict(zip("xywh", line)) for line in lines]
    height = height or (960 if wide else 844)
    above, below = (380, 220) if wide else (200, 130)
    return {
        "height": height,
        "step": 2 if wide else 1,
        "from": 0,
        "beams": hero_beams(w, cross, aside),
        # The crossing's flare: with a stream open, 0.1.
        "flare": 0.22 - 0.12 * aside,
        "fade_bottom": (height - above, height + below),
        # The shades stay where the crossed beams put them, whatever the light does now.
        "shades": hero_shades(w, hero_beams(w, cross, 0), words),
    }


def install_shades(w, words):
    """Behind the steps (all the boxes but the last) and behind the note (the last)."""
    steps, first, last, note = bounds(words[:-1]), bounds(words[:1]), bounds(words[-2:-1]), bounds(words[-1:])

    def over(box, wider, higher, depth, down=0.5):
        x, y, width, height = box
        return (x + width / 2, y + height * down, width / 2 + wider, height / 2 + higher, depth)

    if w >= WIDE:
        return [over(steps, 233, 250, 0.9, -0.6), over(steps, 230, 124, 0.94), over(first, 180, 90, 0.4),
                over(note, 170, 80, 0.97)]
    s = phone_scale(w)
    return [over(steps, 378 * s, 78, 0.935, 0.2), over(steps, 196 * s, 50, 0.88, 0.75), over(last, 100 * s, 50, 0.6),
            over(note, 90 * s, 84, 0.975)]


def close(w, crossY=None, words=None):
    wide = w >= WIDE
    designed = 632 if wide else 676
    moved = 0 if crossY is None else crossY - designed
    if words is None:
        boxes = [(56, 344, 1328, 100), (552, 533, 336, 20)] if wide else [(74, 250, 296, 280), (30, 587, 330, 20)]
        words = [{"x": x, "y": y + moved, "w": width, "h": height} for x, y, width, height in boxes]
    cross = (w / 2, designed + moved)
    end_y = (1112 if wide else 1056) + moved
    s = 1 if wide else phone_scale(w)
    widths = [(46, 330), (46, 300)] if wide else [(18 * s, 150 * s), (18 * s, 136 * s)]
    fade = (670, 941) if wide else (708, 961)
    return {
        "height": 900 if wide else 920,
        "step": 2 if wide else 1,
        "from": -300,
        "beams": crossing(cross, [(-40, -60), (w + 40, -60)], end_y, widths, (2.2, 1.1)),
        "flare": 0.2,
        "fade_bottom": tuple(y + moved for y in fade),
        "shades": install_shades(w, words),
    }


def smoothstep(a, b, y):
    t = clamp((y - a) / (b - a), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def pixel(beams, flare, fade_bottom, shades, x, y):
    e = [beam.at(x, y) for beam in beams]
    lit = [e[0] * beams[0].c[c] + e[1] * beams[1].c[c] + flare * e[0] * e[1] * WHITE[c] for c in range(3)]
    k = 1 - smoothstep(*fade_bottom, y)
    for cx, cy, rx, ry, depth in shades:
        k *= 1 - depth * math.exp(-1.6 * (((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2))
    return [clamp(round(encode(v * k)), 0, 255) for v in lit]


# The design's scenes, at the widths it draws and on a full-HD screen; and two as a page measures them, with more lines.
MEASURED_HERO = {
    "cross": [1272, 540], "height": 900,
    "words": [{"x": 56, "y": 196, "w": 700, "h": 32}, {"x": 56, "y": 240, "w": 380, "h": 20},
              {"x": 1090, "y": 740, "w": 260, "h": 20, "apart": True}],
}
MEASURED_CLOSE = {
    "crossY": 700,
    "words": [{"x": 80, "y": 330, "w": 300, "h": 90}, {"x": 570, "y": 330, "w": 320, "h": 66},
              {"x": 1060, "y": 330, "w": 240, "h": 48}, {"x": 560, "y": 590, "w": 320, "h": 20}],
}
PICTURES = (
    [(f"hero@{w}", "hero", w, {}) for w in (1440, 1920, 390)]
    + [(f"hero open@{w}", "hero", w, {"aside": 1}) for w in (1440, 1920, 390)]
    + [(f"close@{w}", "close", w, {}) for w in (1440, 1920, 390)]
    + [("hero measured@1440", "hero", 1440, MEASURED_HERO), ("close measured@1440", "close", 1440, MEASURED_CLOSE)]
)


def reference():
    out = {}
    for key, name, w, options in PICTURES:
        scene = (hero if name == "hero" else close)(w, **options)
        step, top = scene["step"], scene["from"]
        beams = [Beam(*beam) for beam in scene["beams"]]
        sw, sh = w // step, (scene["height"] - top) // step
        points = []
        for r in range(ROWS):
            for c in range(COLUMNS):
                i, j = int((c + .5) * sw / COLUMNS), int((r + .5) * sh / ROWS)
                if c % 2:
                    i |= 1  # half of the points on odd columns: light.js interpolates some of those
                x, y = i * step + step / 2, top + j * step + step / 2
                rgb = pixel(beams, scene["flare"], scene["fade_bottom"], scene["shades"], x, y)
                points.append({"i": i, "j": j, "x": x, "y": y, "rgb": rgb})
        out[key] = {"name": name, "width": w, "options": options, "height": scene["height"], "from": top, "step": step,
                    "points": points}
    return out


if __name__ == "__main__":
    path = ROOT / "site" / "tests" / "light-reference.json"
    path.write_text(json.dumps(reference(), separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")
    print(path)
