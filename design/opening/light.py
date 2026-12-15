"""The opening's light: the icon's two beams (design/icon/README.md), full screen, as light in a dark room.

    python design/opening/light.py core/designsystem/src/main/res/drawable-nodpi

Plain Python with Pillow. Coordinates are px at 1920x1080. `still` is the whole picture, at half that, for the window
Android shows. `steep`, `flat` and `cross` are its three lights, which the app adds up and moves: at a quarter, and with
PAD px more on every side, for what a turning beam brings in. Their sum is `still`.
"""
import math, random, sys
from PIL import Image

W, H, PAD = 1920, 1080, 320


def lin(c):
    v = [int(c[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    return [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in v]


def noise1(seed, n=64):
    r = random.Random(seed); g = [r.random() for _ in range(n)]
    def f(x):
        i = math.floor(x); u = x - i; u = u * u * (3 - 2 * u)
        return g[i % n] * (1 - u) + g[(i + 1) % n] * u
    return f


def noise2(seed, n=32):
    r = random.Random(seed); g = [[r.random() for _ in range(n)] for _ in range(n)]
    def f(x, y):
        i, j = math.floor(x), math.floor(y); u, v = x - i, y - j; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v)
        a, b = g[j % n], g[(j + 1) % n]; i0, i1 = i % n, (i + 1) % n
        return (a[i0] * (1 - u) + a[i1] * u) * (1 - v) + (b[i0] * (1 - u) + b[i1] * u) * v
    return f


class Beam:
    """Enters at `a`, leaves at `b`, `wa` and `wb` wide there; its rays all come from one point outside the screen."""
    def __init__(self, a, b, wa, wb, colour, power, fade, seed):
        self.a, self.L = a, math.dist(a, b); self.u = ((b[0] - a[0]) / self.L, (b[1] - a[1]) / self.L)
        self.wa, self.wb, self.c, self.power, self.fade = wa, wb, lin(colour), power, fade
        self.rays, self.dust = noise1(seed), noise2(seed + 1)

    def at(self, x, y):
        dx, dy = x - self.a[0], y - self.a[1]
        t = (dx * self.u[0] + dy * self.u[1]) / self.L; h = (self.wa + (self.wb - self.wa) * t) / 2
        if h <= 1: return 0.
        q = (dx * self.u[1] - dy * self.u[0]) / h; m = abs(q); soft = .5 + .45 * max(0, min(1.2, t))
        e = max(0., min(1., (1 + soft * .5 - m) / soft)); e = e * e * (3 - 2 * e)
        halo = .06 * math.exp(-max(0., m - .6) * 1.1)
        rays = .62 + .5 * self.rays(q * 2.6 + 40) + .22 * self.rays(q * 8.3 + 11)
        dust = .5 + .75 * self.dust(x / 300, y / 300) + .25 * self.dust(x / 110 + 9, y / 110)
        return (e * rays * dust + halo) * self.power * math.exp(-self.fade * max(-.2, t))


def encode(v):
    v = 1 - math.exp(-v)
    return 255 * (v * 12.92 if v <= .0031308 else 1.055 * v ** (1 / 2.4) - .055)


WHITE = lin("#FFE9FB")


def lights(x, y):
    e = [b.at(x, y) for b in BEAMS]
    return [[encode(k * c) for c in b.c] for b, k in zip(BEAMS, e)] + [[encode(FLARE * e[0] * e[1] * c) for c in WHITE]]


def picture(step, pad, pixel):
    w, h = (W + 2 * pad) // step, (H + 2 * pad) // step
    out = bytearray()
    for j in range(h):
        for i in range(w): out += bytes(pixel(i * step + step / 2 - pad, j * step + step / 2 - pad))
    return Image.frombytes("RGB", (w, h), bytes(out))


def still():
    r = random.Random(3)
    def pixel(x, y):
        total = [sum(c) for c in zip(*lights(x, y))]
        n = (r.random() - r.random()) * .9 if max(total) > 1 else 0  # a dither of one level: no bands in the dark tones
        return [max(0, min(255, round(v + n))) for v in total]
    return picture(2, 0, pixel)


BEAMS = [
    Beam((304, 80), (882, 1095), 120, 560, "#5F22FF", 2.9, 1.35, 5),
    Beam((1522, 2), (50, 799), 120, 420, "#E81FA6", 1.25, 1.15, 21),
]
FLARE = .16

if __name__ == "__main__":
    out = sys.argv[1]
    still().save(f"{out}/opening_still.webp", lossless=True, quality=100, method=6)
    for k, name in enumerate(("steep", "flat", "cross")):
        light = picture(4, PAD, lambda x, y: [min(255, round(v)) for v in lights(x, y)[k]])
        light.save(f"{out}/opening_{name}.webp", quality=96, method=6)
