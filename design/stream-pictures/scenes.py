"""The twelve stream pictures as low-poly scenes: each function returns (Scene, Shot).

All original: generic genre scenes made of faceted shapes, no real game's characters, interface or look.
One accent light per picture, in the streamer's own colour (ACCENT, the same as the flat set's make.py);
the rest is night: deep blues, violets and near-blacks. Lengths are millimetres, Z up.
"""
import math
import random

from lowpoly import *
from render3d import Shot

ACCENT = {
    "lunaplays": "#FF90B3", "kairo_tv": "#FF9E80", "mossyboots": "#8FD3B6", "rookplays": "#C6E36B",
    "pixelpasta": "#7CC4FF", "driftwave": "#FFC85A", "sabbia": "#E8C9A0", "nebula_nik": "#7F95FF",
    "tinyforge": "#9AD82C", "emberfox": "#FF7A3C", "quietmoth": "#2EC4D0", "harbor": "#F5C542",
}


def catenary(a, b, sag, n=24):
    pts = []
    for i in range(n + 1):
        t = i / n
        p = add(a, mul(sub(b, a), t))
        pts.append((p[0], p[1], p[2] - sag * 4 * t * (1 - t)))
    return pts


def lantern(p, h=300, r=120):
    """A paper lantern hanging at p (its top)."""
    return prism(8, r * 0.75, h, r_top=r * 0.75, at=(p[0], p[1], p[2] - h - 30)) + \
        prism(8, r, h * 0.5, r_top=r * 0.75, at=(p[0], p[1], p[2] - h * 0.55 - 30)) + \
        prism(8, r * 0.75, h * 0.5, r_top=r, at=(p[0], p[1], p[2] - h - 30))


# ---------------------------------------------------------------- lunaplays: a greenhouse at night

def lunaplays():
    A = ACCENT["lunaplays"]
    s = Scene()
    rr = random.Random(11)
    # ground and the field around the greenhouse
    s.add("Grass", plane(160000, 160000, nx=40, ny=40, jitter_z=260, seed=2, at=(0, 30000, 0)), "#3c566a", rough=0.95)
    # greenhouse 6.4 m x 4 m, walls 2.2 m, ridge 3.5 m
    L, D, Hw, Hr = 6400, 4000, 2200, 3500
    frame, panes, roof = [], [], []
    s.add("Knee wall", box(L + 200, D + 200, 450), "#4a4660", rough=0.9)
    s.add("Floor", box(L, D, 470), "#5a4a58", rough=0.9)
    xs = [-L / 2 + L * i / 4 for i in range(5)]
    for x in xs:
        for y in (-D / 2, D / 2):
            frame += box(90, 90, Hw - 450, at=(x, y, 450))
        # rafters up to the ridge
        for side in (-1, 1):
            a = (x, side * D / 2, Hw)
            b = (x, 0, Hr)
            frame += tube([a, b], 55, n=4)
    for y in (-D / 2, D / 2):
        frame += box(L + 90, 90, 90, at=(0, y, Hw - 45))
        frame += box(L + 90, 70, 70, at=(0, y, 1300))
    for x in (-L / 2, L / 2):
        frame += box(90, D, 90, at=(x, 0, Hw - 45))
        frame += box(70, D, 70, at=(x, 0, 1300))
        # gable posts
        frame += box(70, 70, Hr - Hw, at=(x, 0, Hw))
    frame += tube([(-L / 2 - 100, 0, Hr), (L / 2 + 100, 0, Hr)], 70, n=4)
    # glazing bars: thin uprights between the posts, so the walls read as glass
    for y in (-D / 2, D / 2):
        for k in range(16):
            x = -L / 2 + L * (k + 0.5) / 16
            frame += box(26, 26, Hw - 470, at=(x, y, 470))
    for x in (-L / 2, L / 2):
        for k in range(10):
            y = -D / 2 + D * (k + 0.5) / 10
            frame += box(26, 26, Hw - 470, at=(x, y, 470))
    # roof panes, frosted and lit from inside (they shine in the glow pass)
    bright, dim = [], []
    for i in range(4):
        x0, x1 = xs[i] + 50, xs[i + 1] - 50
        for side in (-1, 1):
            a, b = (x0, side * (D / 2 - 40), Hw + 25), (x1, side * (D / 2 - 40), Hw + 25)
            c, d = (x1, side * 40, Hr - 25), (x0, side * 40, Hr - 25)
            q = quad(a, b, c, d) if side < 0 else quad(b, a, d, c)
            (bright if (i + (side > 0)) % 2 else dim).extend(q)
    # gable triangles, frosted too
    for x in (-L / 2, L / 2):
        sgn = -1 if x < 0 else 1
        tri = [((x, -D / 2 + 60, Hw + 40), (x, 0, Hr - 60), (x, D / 2 - 60, Hw + 40))]
        dim.extend(xf(tri, at=(sgn * 5, 0, 0)) if sgn > 0 else [(t[0], t[2], t[1]) for t in xf(tri, at=(sgn * 5, 0, 0))])
    s.add("Frame", frame, "#2a2234", rough=0.7)
    s.add("Roof glass", bright, "#c898b8", rough=0.35, glow="#6a2a46")
    s.add("Roof glass dim", dim, "#b088a8", rough=0.35, glow="#461a30")
    # inside: two tables with pots and plants, seen through the clear walls
    tables, pots, leaves, flowers = [], [], [], []
    for y in (-1000, 1000):
        tables += box(L - 1200, 900, 80, at=(0, y, 820))
        for x in (-2400, 2400):
            for yy in (y - 350, y + 350):
                tables += box(60, 60, 820, at=(x, yy, 0))
        for k in range(9):
            x = -2500 + k * 625 + rr.uniform(-80, 80)
            pots += prism(6, 140, 200, r_top=170, at=(x, y + rr.uniform(-200, 200), 900))
            lv = bush((x, y, 1080), rr.uniform(170, 260), 100 + k + y)
            leaves += lv
            if rr.random() < 0.45:
                flowers += ico(55, 0, at=(x + rr.uniform(-80, 80), y + rr.uniform(-80, 80), 1330))
    # hanging baskets
    for x in (-1600, 0, 1600):
        leaves += xf(bush((0, 0, 0), 230, int(x) + 7), at=(x, 0, 2300))
        frame += tube([(x, 0, Hr - 50), (x, 0, 2500)], 12, n=3)
    s.add("Tables", tables, "#6a4a48", rough=0.8)
    s.add("Pots", pots, "#9a5a50", rough=0.8)
    s.add("Leaves", leaves, "#4a9a7a", rough=0.8)
    s.add("Flowers", flowers, "#ffb3cc", rough=0.6, glow="#3a1422")
    # the field in front: tilled rows of leafy crops either side of the path to the door
    soil, crops, sprouts = [], [], []
    for x in (-6600, -5100, -3600, 1200, 2700, 4200, 5700):
        y0, y1 = -17000, -3400
        soil += xf(prism(4, 420, 240, r_top=260, rot=math.pi / 4), scale=(1, (y1 - y0) / 600, 1),
                   at=(x, (y0 + y1) / 2, 0))
        y = y0 + 400
        while y < y1 - 300:
            if rr.random() < 0.8:
                crops += plant((x + rr.uniform(-40, 40), y, 200), rr.uniform(300, 380), int(y) + int(x))
            else:
                sprouts += cone(4, 70, 420, at=(x + rr.uniform(-60, 60), y, 220), rot=rr.uniform(0, 3))
            y += rr.uniform(560, 700)
    s.add("Soil", soil, "#4a3a48", rough=1.0)
    s.add("Crops", crops, "#4f9a6e", rough=0.85)
    s.add("Sprouts", sprouts, "#6aa86a", rough=0.85)
    path = [(-1700 + 260 * math.sin(k * 0.7), -17500 + k * 1000, 18) for k in range(16)]
    stones = []
    for k, p in enumerate(path[:-1]):
        for j in range(2):
            q = (p[0] + rr.uniform(-450, 450), p[1] + j * 500 + rr.uniform(-120, 120), 0)
            stones += xf(jitter(prism(6, 1.0, 1.0, rot=rr.uniform(0, 1)), 0.15, k * 7 + j, keep_bottom=0),
                         scale=(rr.uniform(260, 360), rr.uniform(220, 300), 70), at=q)
    s.add("Path", ribbon(path, 1500), "#3e3448", rough=1.0)
    s.add("Stepping stones", stones, "#6a6480", rough=0.9)
    # fence along the left of the field
    fence = []
    for k in range(10):
        y = -16000 + k * 1500
        fence += prism(5, 70, 1100, at=(-7600, y, 0), rot=0.3)
    fence += box(60, 14000, 90, at=(-7600, -9000, 850))
    fence += box(60, 14000, 90, at=(-7600, -9000, 450))
    s.add("Fence", fence, "#5a4a5a", rough=0.9)
    # lantern strings: greenhouse corners to two posts
    strings, lamps = [], []
    posts = [(-4400, -5200), (4000, -5600)]
    for (px, py), corner in zip(posts, [(-L / 2, -D / 2, Hw), (L / 2, -D / 2, Hw)]):
        strings += prism(5, 80, 2700, at=(px, py, 0))
        top = (px, py, 2650)
        pts = catenary(corner, top, 520)
        strings += tube(pts, 12, n=3)
        for i in range(2, len(pts) - 1, 4):
            lamps += lantern(pts[i], h=260, r=110)
    # string along the front eave
    pts = catenary((-L / 2, -D / 2 - 60, Hw), (L / 2, -D / 2 - 60, Hw), 260)
    strings += tube(pts, 12, n=3)
    for i in range(2, len(pts) - 1, 3):
        lamps += lantern(pts[i], h=220, r=95)
    # the farmer on the path, back to the camera, a lantern in hand
    F = (-1700, -7600, 0)
    who = humanoid(F, rz=-8, arm_r=(12, 22), arm_l=(-14, 8), stride=14)
    hand = (F[0] + 490, F[1] + 140, 840)
    strings += tube([hand, (hand[0], hand[1], hand[2] - 130)], 10, n=3)
    lamps += lantern((hand[0], hand[1], hand[2] - 110), h=230, r=95)
    s.add("Strings", strings, "#2a2234", rough=0.8)
    s.add("Lanterns", lamps, "#c86a8c", rough=0.5, glow="#d0607f")
    s.add("Farmer skin", who["skin"], "#c09080", rough=0.7)
    s.add("Farmer top", who["top"], "#3a6aa0", rough=0.8)
    s.add("Farmer legs", who["legs"], "#3a3a5a", rough=0.8)
    s.add("Farmer boots", who["boots"], "#2a2230", rough=0.8)
    hat = xf(prism(10, 400, 30, rot=0.2) + prism(8, 190, 170, r_top=170, rot=0.2), at=(F[0], F[1] + 10, 1760))
    s.add("Hat", hat, "#b09468", rough=0.9)
    pack = xf(box(380, 200, 440), at=(F[0], F[1] - 230, 1000))
    s.add("Pack", pack, "#5a4a6a", rough=0.9)
    # trees behind and around, hills, far mountains
    trunks, pines, rounds = [], [], []
    for k in range(38):
        a = rr.uniform(-1.2, 1.2)
        dist = rr.uniform(9000, 30000)
        x, y = math.sin(a) * dist + 2000, math.cos(a) * dist + 3000
        if abs(x) < 4500 and y < 6500:
            continue
        h = rr.uniform(5000, 9500)
        if rr.random() < 0.6:
            t, c = tree_pine((x, y, 0), h, h * 0.3, k)
            pines += c
        else:
            t, c = tree_round((x, y, 0), h * 0.8, h * 0.3, k)
            rounds += c
        trunks += t
    for k in range(6):
        x = rr.choice([-1, 1]) * rr.uniform(8000, 16000)
        y = rr.uniform(-16000, -6000)
        t, c = tree_round((x, y, 0), 6000, 2000, 200 + k) if k % 2 else tree_pine((x, y, 0), 8000, 2400, 200 + k)
        trunks += t
        (rounds if k % 2 else pines).extend(c)
    s.add("Trunks", trunks, "#3a2c3a", rough=0.9)
    s.add("Pines", pines, "#2e5a64", rough=0.85)
    s.add("Round trees", rounds, "#3a6470", rough=0.85)
    hills = []
    for k in range(7):
        hx = -60000 + k * 20000 + rr.uniform(-5000, 5000)
        hills += jitter(xf(ico(1.0, 1), scale=(16000, 9000, 4200), at=(hx, 52000 + rr.uniform(-6000, 6000), -800)), 0.0, k)
    s.add("Hills", jitter(hills, 900, 5), "#2e3a64", rough=0.95)
    s.add("Mountains", mountains(9, 110000, 280000, 26000, 3, at=(0, 0, 0)), "#3a3a70", rough=1.0)
    s.add("Stars", star_dome(420, 300000, 8, center=(-6000, -12500, 0), min_elev=2, max_elev=40, az=(-20, 85)),
          "#000000", glow="#cfd6ff", nofog=True, glow_only=True)
    s.add("Moon", xf(ico(1.0, 1), scale=5200, at=(-120000, 230000, 95000)), "#000000", glow="#e8e4ff", nofog=True, glow_only=True)

    sh = Shot(eye=(-3600, -15600, 3300), target=(200, -1500, 1500), fov=42)
    sh.sky = ("#05061a", "#3a2a78", "#0a0a1a")
    sh.sky_intensity = 1.6
    sh.ambient, sh.ambient_k = "#3a3f80", 0.0
    sh.sun = ((-0.3, 0.8, 0.55), "#6a7cff", 650.0, 0.03)
    sh.areas = [((0, 0, Hw - 60), (0, 1500, 0), (2700, 0, 0), A, 6.0)]
    lamp_pts = [(-3700, -4200, 1700), (3300, -4700, 1700), (-1000, -2400, 1500)]
    sh.points = [(p, A, 3.0, 900) for p in lamp_pts]
    sh.points.append(((hand[0] + 150, hand[1] - 200, hand[2] - 200), A, 1.6, 600))
    sh.fog = ("#5a4a9a", 14000, 90000, 0.85, 10)
    sh.glow_gain = 1.0
    sh.exposure = 0.0
    return s, sh


# ---------------------------------------------------------------- driftwave: a night race on a neon track

def track_path(n=80):
    """The middle of the track: straight ahead, then a long bend to the right."""
    pts = []
    for k in range(n):
        y = -30000 + k * 1500
        if y < 30000:
            pts.append((0.0, float(y), 0.0))
        else:
            a = (y - 30000) / 70000
            R = 70000
            pts.append((R - R * math.cos(a), 30000 + R * math.sin(a), 0.0))
    return pts


def offset_path(path, dx):
    out = []
    for k, p in enumerate(path):
        q0, q1 = path[max(k - 1, 0)], path[min(k + 1, len(path) - 1)]
        d = norm(sub(q1, q0))
        side = (d[1], -d[0], 0.0)
        out.append(add(p, mul(side, dx)))
    return out


def driftwave():
    A = ACCENT["driftwave"]
    s = Scene()
    rr = random.Random(21)
    mid = track_path()
    W = 7200
    s.add("Ground", plane(900000, 900000, nx=60, ny=60, jitter_z=500, seed=6, at=(0, 300000, -900)), "#232a48", rough=0.95)
    s.add("Asphalt", ribbon(mid, 2 * W + 600), "#2a2a3a", rough=0.55)
    # lane marks
    marks = []
    for k in range(0, len(mid) - 1, 2):
        a, b = mid[k], mid[k + 1]
        marks += ribbon([add(a, (0, 0, 8)), add(mul(add(a, b), 0.5), (0, 0, 8))], 160)
    s.add("Lane marks", marks, "#8a8aa8", rough=0.5)
    # barriers on both edges, with a neon strip on top
    walls, neon = [], []
    for side in (-1, 1):
        edge = offset_path(mid, side * (W + 250))
        top = [add(p, (0, 0, 900)) for p in edge]
        for k in range(len(edge) - 1):
            a, b = edge[k], edge[k + 1]
            d = norm(sub(b, a))
            n = (d[1], -d[0], 0)
            o = mul(n, 160)
            walls += hull([add(a, o), add(b, o), sub(b, o), sub(a, o)],
                          [add(add(a, o), (0, 0, 900)), add(add(b, o), (0, 0, 900)),
                           add(sub(b, o), (0, 0, 900)), add(sub(a, o), (0, 0, 900))])
        neon += tube([add(p, (0, 0, 960)) for p in edge], 55, n=5)
        # kerbs, striped
        kerb = offset_path(mid, side * (W - 300))
        for k in range(len(kerb) - 1):
            if k % 2 == 0:
                continue
            marks += ribbon([add(kerb[k], (0, 0, 10)), add(kerb[k + 1], (0, 0, 10))], 500)
    s.add("Barriers", walls, "#2a2a44", rough=0.6)
    s.add("Neon", neon, "#6a5226", rough=0.4, glow="#ffc85a")
    # the player's car, drifting into the bend, and the trails its light bar leaves behind
    CX, CY, CR = -1200, 0, -16
    me = car(at=(CX, CY, 0), rz=CR)
    s.add("Car body", me["body"], "#7a6ae0", rough=0.32, metal=0.35)
    s.add("Car glass", me["glass"], "#12121e", rough=0.12)
    s.add("Wheels", me["wheels"], "#141420", rough=0.7)
    s.add("Tail light", me["tail"], "#7a5a20", rough=0.4, glow="#ffc85a")
    fades = ["#ffc85a", "#d8a04a", "#a87a34", "#6a4c20", "#3a2a12"]
    ca, sa = math.cos(math.radians(CR)), math.sin(math.radians(CR))
    for x in (-800, 800):
        # the light's place on the car, then back along the arc the car came on
        lx, ly = CX + x * ca - (-2300) * sa, CY + x * sa + (-2300) * ca
        pts = []
        for k in range(17):
            t = k * 480.0
            pts.append((lx - 0.000022 * t * t - t * math.sin(math.radians(-CR)) * 0.6, ly - t, 640 + 4 * k))
        for j in range(5):
            seg = pts[j * 3:j * 3 + 4] if j < 4 else pts[12:]
            s.add("Trail %d" % j, tube(seg, 30 - j * 4, n=5), "#141414", glow=fades[j], nofog=True)
    # rivals ahead, with their own trails
    for k, (x, y, col) in enumerate([(2600, 26000, "#2a5a8a"), (-1200, 52000, "#6a2a6a")]):
        p = mid[min(range(len(mid)), key=lambda i: abs(mid[i][1] - y))]
        c = car(at=(p[0] + x, y, 0), rz=-math.degrees(math.atan2((p[0] - mid[max(0, mid.index(p) - 1)][0]), 1500)))
        s.add("Rival %d body" % k, c["body"], col, rough=0.3, metal=0.5)
        s.add("Rival %d glass" % k, c["glass"], "#12121e", rough=0.12)
        s.add("Rival %d wheels" % k, c["wheels"], "#141420", rough=0.7)
        s.add("Rival %d tail" % k, c["tail"], "#7a5a20", glow="#ffc85a")
        for x2 in (-750, 750):
            tr = [(p[0] + x + x2, y - 2350 - j * 1200, 620) for j in range(6)]
            s.add("Rival trails", tube(tr, 32, n=4), "#141414", glow="#8a6428", nofog=True)
    # a gantry over the track
    g = []
    gy = 27000
    for x in (-W - 600, W + 600):
        g += box(700, 700, 7600, at=(x, gy, 0))
    g += box(2 * W + 1900, 900, 900, at=(0, gy, 7000))
    s.add("Gantry", g, "#2c2c48", rough=0.6)
    s.add("Gantry light", box(2 * W, 200, 120, at=(0, gy - 470, 7100)), "#6a5226", glow="#ffc85a")
    # light poles along the outside
    poles, heads = [], []
    for side in (-1, 1):
        edge = offset_path(mid, side * (W + 3500))
        for k in range(4, len(edge), 7):
            p = edge[k]
            poles += prism(6, 160, 9000, at=p)
            poles += tube([add(p, (0, 0, 8800)), add(p, (-side * 1800, 0, 9300))], 90, n=4)
            heads += box(900, 300, 120, at=add(p, (-side * 1900, 0, 9200)))
    s.add("Poles", poles, "#22223a", rough=0.6)
    s.add("Pole lights", heads, "#8a8aa8", glow="#9a9ccf")
    # the city beyond, with sparse lit windows
    towers, windows = [], []
    for k in range(90):
        a = rr.uniform(-0.9, 1.1)
        d = rr.uniform(320000, 600000)
        x, y = math.sin(a) * d + 30000, math.cos(a) * d + 20000
        w, dd, h = rr.uniform(15000, 40000), rr.uniform(15000, 40000), rr.uniform(25000, 110000)
        towers += box(w, dd, h, at=(x, y, 0))
        if rr.random() < 0.6:
            towers += box(w * 0.6, dd * 0.6, h * 0.25, at=(x, y, h))
        for j in range(int(h / 9000)):
            if rr.random() < 0.35:
                wx = x + rr.uniform(-w / 2.6, w / 2.6)
                windows += box(rr.uniform(2000, 6000), 300, 1800, at=(wx, y - dd / 2 - 200, 3000 + j * 9000))
    s.add("Towers", towers, "#262a52", rough=0.9)
    s.add("Windows", windows, "#000000", glow="#3a3c66", nofog=True)
    s.add("Mountains", mountains(8, 320000, 900000, 70000, 9, at=(0, 0, 0)), "#2a2a5c", rough=1.0)
    s.add("Stars", star_dome(260, 600000, 4, center=(-1500, -8000, 0), min_elev=8, max_elev=45, az=(-30, 60)),
          "#000000", glow="#b8c0ff", nofog=True, glow_only=True)

    sh = Shot(eye=(-4600, -8600, 2700), target=(800, 5200, 700), fov=46)
    sh.sky = ("#06061a", "#3a2470", "#0a0a1a")
    sh.sky_intensity = 1.4
    sh.sun = ((0.4, 0.9, 0.35), "#7a74d8", 420.0, 0.03)
    # the straight neon on both barriers, the gantry and the car's light bar are area lights in the main pass
    sh.areas = [((-(W + 250), 5000, 990), (0, 30000, 0), (60, 0, 0), A, 22.0),
                (((W + 250), 5000, 990), (0, 30000, 0), (-60, 0, 0), A, 22.0),
                ((0, gy - 470, 6990), (W, 0, 0), (0, 120, 0), A, 18.0),
                ((CX - (-2330) * sa, CY + (-2330) * ca, 640), (850 * ca, 850 * sa, 0), (0, 0, 40), A, 30.0)]
    sh.points = [((2600 + 0, 26000 - 2600, 700), A, 2.0, 800), ((-1200, 52000 - 2600, 700), A, 2.0, 800),
                 ((CX + 600, CY - 4200, 500), A, 2.0, 900), ((CX - 900, CY - 9000, 500), A, 1.2, 900)]
    sh.fog = ("#4a3a8a", 30000, 260000, 0.85, 10)
    sh.exposure = 0.2
    return s, sh


# ---------------------------------------------------------------- kairo_tv: a boss fight in a dark arena

def kairo_tv():
    A = ACCENT["kairo_tv"]
    s = Scene()
    rr = random.Random(31)
    BX, BY = 900, 3200  # where the boss stands
    # the arena floor: uneven flagstones in a ring
    tiles, cracks = [], []
    for i in range(-9, 10):
        for j in range(-9, 10):
            x, y = i * 1500 + (j % 2) * 750 + rr.uniform(-120, 120), j * 1300 + rr.uniform(-120, 120)
            if math.hypot(x, y - 1500) > 14500:
                continue
            t = jitter(prism(6, 1.0, 1.0, rot=rr.uniform(0, 1)), 0.12, i * 77 + j, keep_bottom=0)
            tiles += xf(t, scale=(rr.uniform(640, 760), rr.uniform(560, 680), rr.uniform(120, 220)), at=(x, y, -100))
    s.add("Ground", plane(200000, 200000, nx=20, ny=20, seed=3, at=(0, 0, -60)), "#16141e", rough=1.0)
    s.add("Flagstones", tiles, "#3a3850", rough=0.85)
    # glowing cracks spreading from under the boss
    for k in range(9):
        a = rr.uniform(0, 2 * math.pi)
        pts, p = [], (BX, BY, 130)
        for m in range(7):
            a += rr.uniform(-0.5, 0.5)
            p = (p[0] + math.cos(a) * 700, p[1] + math.sin(a) * 700, 135)
            pts.append(p)
        cracks += ribbon([(BX, BY, 135)] + pts, 90 - k * 4)
    s.add("Cracks", cracks, "#5a2a22", rough=0.6, glow="#ff9e80")
    # broken pillars around, and the dark rock walls of the pit
    pillars, rubble = [], []
    for k in range(12):
        a = 2 * math.pi * k / 12 + 0.2
        x, y = math.cos(a) * 15500, math.sin(a) * 15500 + 1500
        h = rr.choice([3500, 6000, 9000, 12000])
        col = prism(8, 900, h, rot=0.4, at=(x, y, 0))
        pillars += jitter(col, 80, k, keep_bottom=0)
        pillars += prism(8, 1150, 500, rot=0.4, at=(x, y, 0))
        if h > 5000:
            pillars += prism(8, 1100, 450, rot=0.4, at=(x, y, h))
        for m in range(3):
            rubble += rock(rr.uniform(300, 700), k * 10 + m, at=(x + rr.uniform(-2000, 2000), y + rr.uniform(-2000, 2000), 0))
    walls = []
    for k in range(26):
        a = 2 * math.pi * k / 26
        x, y = math.cos(a) * 26000, math.sin(a) * 26000 + 1500
        walls += xf(jitter(ico(1.0, 1), 0.2, k), scale=(7000, 7000, rr.uniform(14000, 24000)), at=(x, y, 2000))
    s.add("Pillars", pillars, "#34324a", rough=0.85)
    s.add("Rubble", rubble, "#2e2c40", rough=0.9)
    s.add("Walls", walls, "#1c1a2c", rough=1.0)
    # the boss: a hunched, horned giant of stone with fire in its cracks
    sk, glow_parts = [], []
    def at(p):
        return (BX + p[0], BY + p[1], p[2])
    for side in (-1, 1):
        sk += taper([at((side * 1100, 300, 0)), at((side * 1250, -200, 1700)), at((side * 950, 200, 3200))], 650, 820, n=6)
        sk += xf(box(1300, 1700, 500), at=at((side * 1100, 100, 0)))
    sk += xf(jitter(ico(1.0, 1), 0.16, 4), scale=(1700, 1300, 1300), at=at((0, -200, 3700)))
    sk += xf(jitter(ico(1.0, 1), 0.14, 5), scale=(2700, 1900, 1900), at=at((0, -500, 5500)))
    sk += xf(jitter(ico(1.0, 1), 0.18, 6), scale=(2000, 1700, 1500), at=at((0, 300, 6600)))
    head = hull([at((-650, -2300, 6300)), at((650, -2300, 6300)), at((550, -1300, 6700)), at((-550, -1300, 6700))],
                [at((-420, -2550, 7300)), at((420, -2550, 7300)), at((380, -1500, 7600)), at((-380, -1500, 7600))])
    sk += jitter(head, 60, 8)
    horns = []
    for side in (-1, 1):
        path = [at((side * 400, -1900, 7300)), at((side * 1300, -2000, 7900)), at((side * 2100, -1800, 8800)),
                at((side * 2300, -1400, 9900)), at((side * 1900, -1200, 10700))]
        horns += taper(path, 380, 50, n=6)
        # shoulder spikes
        for m in range(3):
            horns += taper([at((side * (1900 + m * 300), -600 + m * 500, 6400)), at((side * (2700 + m * 300), -500 + m * 500, 7800 - m * 300))], 260, 20, n=5)
    # arms: the left hangs with its claws, the right lifts a jagged blade
    sk += taper([at((-2500, -1200, 6300)), at((-3300, -1700, 4600)), at((-3000, -2300, 2800))], 700, 520, n=6)
    for m in range(3):
        horns += taper([at((-3000 + m * 250 - 250, -2300, 2700)), at((-3100 + m * 250 - 250, -2700, 1900))], 120, 15, n=4)
    sk += taper([at((2500, -1200, 6300)), at((3700, -1900, 7400)), at((4200, -2600, 8800))], 700, 500, n=6)
    blade = hull([at((4000, -2600, 8600)), at((4400, -2600, 8600)), at((4400, -2700, 9000)), at((4000, -2700, 9000))],
                 [at((3300, -3200, 13000)), at((4300, -3300, 13800)), at((4600, -3400, 13200)), at((3600, -3300, 12600))])
    s.add("Boss", sk, "#3e3a54", rough=0.75)
    s.add("Horns", horns, "#cfc4bc", rough=0.6)
    s.add("Blade", jitter(blade, 60, 9), "#5a566e", rough=0.35, metal=0.7)
    veins = []
    core = at((0, -2250, 5500))
    for k in range(8):
        a = 2 * math.pi * k / 8 + rr.uniform(-0.3, 0.3)
        p, pts = core, [core]
        for m in range(3):
            a += rr.uniform(-0.4, 0.4)
            p = (p[0] + math.cos(a) * 450, p[1] + 120, p[2] + math.sin(a) * 450)
            pts.append(p)
        veins += tube(pts, 55 - 6 * k % 20, n=4)
    veins += xf(jitter(ico(1.0, 0), 0.15, 2), scale=(380, 200, 380), at=core)
    eyes = box(160, 60, 60, at=at((-200, -2530, 7350))) + box(160, 60, 60, at=at((200, -2530, 7350)))
    s.add("Boss fire", veins, "#7a3a2a", glow="#ff9e80")
    s.add("Eyes", eyes, "#7a3a2a", glow="#ffd2c2")
    # the hero, from behind: armour, a cape, a sword and a round shield
    H = (-1400, -5200, 0)
    who = humanoid(H, rz=12, arm_r=(25, 30), arm_l=(40, -10), stride=18)
    s.add("Hero skin", who["skin"], "#8a7c78", rough=0.7)
    s.add("Hero armour", who["top"] + who["boots"], "#6a6a88", rough=0.35, metal=0.6)
    s.add("Hero legs", who["legs"], "#3a3650", rough=0.8)
    cape = xf(hull([(-300, -260, 1450), (300, -260, 1450), (300, -200, 1450), (-300, -200, 1450)],
                   [(-480, -620, 350), (480, -620, 350), (480, -560, 380), (-480, -560, 380)]), rz=12, at=H)
    s.add("Cape", cape, "#4a2a58", rough=0.9)
    hx, hy = H[0] + 420, H[1] + 300
    sword = xf(box(70, 60, 1300, at=(0, 0, 0)) + box(320, 80, 60, at=(0, 0, -20)) + box(50, 50, 240, at=(0, 0, -260)),
               rx=-50, rz=25, at=(hx + 250, hy + 150, 900))
    s.add("Sword", sword, "#b8bcd8", rough=0.25, metal=0.9)
    shield = xf(prism(8, 420, 60, rot=0.39), rx=80, rz=12 + 30, at=(H[0] - 420, H[1] + 330, 1100))
    s.add("Shield", shield, "#4a4a6a", rough=0.5, metal=0.4)
    # embers in the air
    s.add("Embers", embers(320, (BX, BY - 800, 0), 7000, 11000, 3, size=(18, 42)), "#000000", glow="#ff9e80",
          nofog=True, glow_only=True)
    s.add("Embers bright", embers(60, (BX, BY - 2000, 600), 4500, 7000, 4, size=(28, 55)), "#000000",
          glow="#ffc6b4", nofog=True, glow_only=True)

    sh = Shot(eye=(-3300, -11800, 2300), target=(700, 1500, 4300), fov=52)
    sh.sky = ("#020208", "#0c0a1e", "#020208")
    sh.sky_intensity = 1.0
    sh.sun = ((-0.25, 0.7, 0.66), "#6a70e0", 900.0, 0.04)
    sh.areas = [((BX, BY - 300, 130), (1300, 0, 0), (0, 1300, 0), A, 3.0)]
    sh.points = [(at((0, -3200, 5200)), A, 4.0, 1500), (at((0, -3600, 2000)), A, 3.5, 1500), ((BX - 3000, BY - 4000, 800), A, 1.5, 1200),
                 ((BX + 3500, BY - 3000, 900), A, 1.5, 1200), ((H[0], H[1] - 3000, 2500), "#8a9cff", 1.0, 2000)]
    sh.fog = ("#2a1e38", 9000, 40000, 0.7, 8)
    sh.exposure = 0.75
    return s, sh


def flames(at, r, h, seed, n=6):
    """Tongues of a stylised fire: a ring of leaning, tapering spikes and a tall one in the middle."""
    rr = random.Random(seed)
    tris = taper([at, add(at, (0, 0, h * 0.55)), add(at, (rr.uniform(-60, 60), rr.uniform(-60, 60), h))], r * 0.55, 10, n=5)
    for k in range(n):
        a = 2 * math.pi * k / n + rr.uniform(-0.3, 0.3)
        b = add(at, (math.cos(a) * r * 0.5, math.sin(a) * r * 0.5, 0))
        hh = h * rr.uniform(0.45, 0.75)
        tip = add(b, (math.cos(a) * r * 0.25 + rr.uniform(-50, 50), math.sin(a) * r * 0.25, hh))
        tris += taper([b, add(b, (0, 0, hh * 0.5)), tip], r * 0.3, 8, n=4)
    return tris


# ---------------------------------------------------------------- mossyboots: a forest camp at dusk

def mossyboots():
    A = ACCENT["mossyboots"]
    s = Scene()
    rr = random.Random(41)
    s.add("Ground", plane(220000, 220000, nx=44, ny=44, jitter_z=350, seed=9, at=(0, 40000, -80)), "#2c4646", rough=0.95)
    s.add("Clearing", xf(plane(9000, 8000, nx=8, ny=8, jitter_z=60, seed=3), at=(0, 500, 10)), "#3e4a52", rough=1.0)
    # the fire: a ring of stones, crossed logs and mint flames
    stones, logs = [], []
    for k in range(9):
        a = 2 * math.pi * k / 9
        stones += rock(rr.uniform(200, 260), 300 + k, at=(math.cos(a) * 650, math.sin(a) * 650, 0), squash=0.7)
    for a in (0, 60, 120):
        logs += xf(prism(6, 90, 1000, rot=0.3), ry=90, rz=a, at=(-500 * math.cos(math.radians(a)), -500 * math.sin(math.radians(a)), 120))
    s.add("Fire stones", stones, "#4e5060", rough=0.9)
    s.add("Fire logs", logs, "#2e2228", rough=0.9)
    s.add("Flames", flames((0, 0, 100), 360, 1150, 3), "#3a6a5a", glow="#8fd3b6", nofog=True)
    s.add("Flame core", flames((0, 0, 120), 200, 700, 5, n=4), "#5a8a7a", glow="#d6fff0", nofog=True)
    s.add("Sparks", embers(40, (0, 0, 900), 700, 2600, 7, size=(18, 36)), "#000000", glow="#a8ead0", nofog=True,
          glow_only=True)
    # log seats
    seats = xf(prism(7, 260, 2200, rot=0.2), ry=90, rz=20, at=(-1500, 1300, 230))
    seats += xf(prism(7, 240, 1900, rot=0.5), ry=90, rz=-35, at=(800, 1700, 220))
    s.add("Seats", seats, "#4a3a3e", rough=0.9)
    # the tent
    T = (-4300, 3600, 0)
    tent = []
    ridge = 1900
    a0, a1 = (-1300, -1500, 0), (-1300, 1500, 0)
    b0, b1 = (1300, -1500, 0), (1300, 1500, 0)
    r0, r1 = (0, -1650, ridge), (0, 1600, ridge)
    tent += [(a0, r0, a1), (a1, r0, r1), (b0, b1, r0), (b1, r1, r0)]
    tent += [(a1, r1, b1)]
    tent = xf(tent, rz=-30, at=T)
    s.add("Tent", tent, "#3e4a6e", rough=0.9)
    s.add("Tent door", xf([((-700, -1560, 0), (700, -1560, 0), (0, -1640, 1250))], rz=-30, at=T), "#141824", rough=1.0)
    poles = xf(tube([(0, -1750, 0), (0, -1700, ridge + 250)], 30, n=4) + tube([(0, 1700, 0), (0, 1650, ridge + 250)], 30, n=4), rz=-30, at=T)
    # the crafting bench, with tools, a saw and planks
    Bn = (2900, 1300, 0)
    bench = box(2000, 800, 90, at=(Bn[0], Bn[1], 820))
    for dx in (-850, 850):
        for dy in (-300, 300):
            bench += box(100, 100, 820, at=(Bn[0] + dx, Bn[1] + dy, 0))
    bench += box(1800, 120, 90, at=(Bn[0], Bn[1] + 300, 300))
    planks = []
    for k in range(4):
        planks += xf(box(1600, 220, 50), rz=rr.uniform(-6, 6), at=(Bn[0] + 2200, Bn[1] - 400 + k * 40, k * 52))
    tools = xf(box(80, 80, 380, at=(0, 0, 0)), ry=90, at=(Bn[0] - 400, Bn[1] - 100, 960)) + \
        box(200, 110, 110, at=(Bn[0] - 180, Bn[1] - 100, 925)) + \
        xf(box(700, 20, 180), rz=10, at=(Bn[0] + 350, Bn[1] + 60, 912))
    s.add("Bench", bench + planks + poles, "#5a4642", rough=0.85)
    s.add("Tools", tools, "#7a7c96", rough=0.4, metal=0.6)
    # a stump with an axe in it, and a stack of firewood
    stump = prism(8, 380, 520, r_top=340, at=(1900, -1900, 0))
    axe = tube([(1900, -1900, 520), (2250, -2200, 1150)], 35, n=5)
    head = xf(box(260, 60, 180), rz=-40, at=(1950, -1950, 450))
    wood = []
    for k in range(9):
        wood += xf(prism(6, 120, 900, rot=k), ry=90, at=(-5600 + (k % 4) * 250, 600, 120 + (k // 4) * 210))
    s.add("Stump", stump + wood, "#4a3a3e", rough=0.9)
    s.add("Axe handle", axe, "#6a5444", rough=0.8)
    s.add("Axe head", head, "#8a8ca6", rough=0.35, metal=0.7)
    # the survivor, warming at the fire
    P = (-1900, -1500, 0)
    who = humanoid(P, rz=-55, arm_r=(40, 18), arm_l=(30, 14), stride=6)
    s.add("Survivor skin", who["skin"], "#b08a7a", rough=0.7)
    s.add("Survivor top", who["top"], "#5a6a4a", rough=0.85)
    s.add("Survivor legs", who["legs"], "#34344a", rough=0.85)
    s.add("Survivor boots", who["boots"], "#3a2e2a", rough=0.85)
    pack = xf(box(420, 240, 560), rz=-55, at=(P[0] - 210, P[1] - 150, 880))
    pack += xf(prism(6, 120, 520, rot=0.3), ry=90, rz=-55, at=(P[0] - 400, P[1] - 300, 1480))
    s.add("Pack", pack, "#4a4038", rough=0.9)
    hood = xf(ico(1.0, 0), scale=(200, 190, 160), at=(P[0], P[1], 1730))
    s.add("Hood", hood, "#4a5a3e", rough=0.9)
    # the forest around: pines near and far, bushes, rocks, glowing mushrooms
    trunks, pines, firs, bushes, rocks_ = [], [], [], [], []
    for k in range(120):
        a = rr.uniform(0, 2 * math.pi)
        d = rr.uniform(7500, 60000)
        x, y = math.cos(a) * d, math.sin(a) * d + 2000
        if y < -3000 and abs(x) < 12000:
            continue
        h = rr.uniform(7000, 14000)
        t, c = tree_pine((x, y, 0), h, h * 0.28, k, tiers=rr.choice([3, 4]))
        trunks += t
        (pines if k % 3 else firs).extend(c)
    for x, y, h in ((-9800, -1500, 13000), (8800, -2500, 14000), (-10500, 4500, 12000)):
        t, c = tree_pine((x, y, 0), h, h * 0.3, int(x))
        trunks += t
        pines += c
    for k in range(40):
        a = rr.uniform(0, 2 * math.pi)
        d = rr.uniform(4500, 14000)
        p = (math.cos(a) * d, math.sin(a) * d + 1500, 0)
        if p[1] < -2500:
            continue
        if rr.random() < 0.6:
            bushes += bush(p, rr.uniform(400, 800), k)
        else:
            rocks_ += rock(rr.uniform(300, 700), k + 50, at=p)
    s.add("Trunks", trunks, "#3a2e36", rough=0.9)
    s.add("Pines", pines, "#2a5a58", rough=0.85)
    s.add("Firs", firs, "#24504e", rough=0.85)
    s.add("Bushes", bushes, "#2e5e52", rough=0.85)
    s.add("Rocks", rocks_, "#4a4c5e", rough=0.9)
    shrooms, caps = [], []
    for k in range(10):
        a = rr.uniform(0, 2 * math.pi)
        d = rr.uniform(2500, 5500)
        p = (math.cos(a) * d - 1500, math.sin(a) * d + 3500, 0)
        shrooms += prism(5, 30, 140, at=p)
        caps += xf(cone(6, 110, 70), at=(p[0], p[1], 130))
    s.add("Mushroom stems", shrooms, "#8a8a9a", rough=0.8)
    s.add("Mushroom caps", caps, "#3a6a5e", glow="#5a9a86", rough=0.6)
    s.add("Mountains", mountains(8, 160000, 500000, 45000, 7, at=(0, 0, 0)), "#3a3a74", rough=1.0)
    s.add("Stars", star_dome(220, 400000, 6, center=(-2600, -9000, 0), min_elev=14, max_elev=50, az=(-35, 45)),
          "#000000", glow="#b8c0ff", nofog=True, glow_only=True)

    sh = Shot(eye=(-2600, -7000, 2500), target=(100, 700, 800), fov=48)
    sh.sky = ("#0a0c2c", "#6a4a9a", "#0c0c1c")
    sh.sky_intensity = 2.4
    sh.sun = ((0.6, 0.75, 0.25), "#7a6cff", 650.0, 0.05)
    sh.points = [((0, 0, 900), A, 30.0, 900), ((0, 0, 1700), A, 10.0, 1200), ((300, -900, 400), A, 6.0, 900)]
    sh.fog = ("#4a4a8a", 12000, 70000, 0.85, 10)
    sh.exposure = 0.55
    return s, sh


# ---------------------------------------------------------------- rookplays: a chess board under a lamp

def chess_piece(kind, at, rz=0.0):
    rr = random.Random(hash(kind) % 1000)
    t = prism(8, 175, 60, rot=0.39) + prism(8, 165, 50, r_top=140, rot=0.39, at=(0, 0, 60))
    if kind == "pawn":
        t += prism(8, 125, 220, r_top=55, rot=0.39, at=(0, 0, 110)) + prism(8, 90, 30, rot=0.39, at=(0, 0, 320))
        t += ico(95, 0, at=(0, 0, 420))
    elif kind == "rook":
        t += prism(8, 135, 360, r_top=120, rot=0.39, at=(0, 0, 110))
        t += prism(8, 165, 90, rot=0.39, at=(0, 0, 470))
        for k in range(4):
            a = math.pi / 2 * k + math.pi / 4
            t += box(110, 110, 80, at=(math.cos(a) * 110, math.sin(a) * 110, 560))
    elif kind == "knight":
        t += prism(8, 135, 200, r_top=105, rot=0.39, at=(0, 0, 110))
        neck = hull([(-95, -110, 300), (95, -110, 300), (95, 110, 300), (-95, 110, 300)],
                    [(-75, -40, 640), (75, -40, 640), (75, 150, 600), (-75, 150, 600)])
        snout = hull([(-75, -40, 640), (75, -40, 640), (75, 150, 600), (-75, 150, 600)],
                     [(-55, -260, 500), (55, -260, 500), (55, -180, 640), (-55, -180, 640)])
        ears = taper([(-50, 60, 620), (-60, 80, 740)], 35, 5, n=4) + taper([(50, 60, 620), (60, 80, 740)], 35, 5, n=4)
        t += neck + snout + ears
    elif kind == "bishop":
        t += prism(8, 130, 380, r_top=60, rot=0.39, at=(0, 0, 110))
        t += xf(ico(1.0, 0), scale=(105, 105, 160), at=(0, 0, 600))
        t += ico(40, 0, at=(0, 0, 780))
    elif kind in ("queen", "king"):
        tall = 520 if kind == "queen" else 560
        t += prism(8, 145, tall, r_top=70, rot=0.39, at=(0, 0, 110))
        t += prism(8, 140, 60, r_top=160, rot=0.39, at=(0, 0, 110 + tall))
        if kind == "queen":
            for k in range(8):
                a = 2 * math.pi * k / 8
                t += cone(4, 30, 120, at=(math.cos(a) * 130, math.sin(a) * 130, 170 + tall))
            t += ico(50, 0, at=(0, 0, 230 + tall))
        else:
            t += box(60, 60, 260, at=(0, 0, 170 + tall)) + box(200, 60, 60, at=(0, 0, 330 + tall))
    return xf(t, rz=rz, at=at)


def rookplays():
    A = ACCENT["rookplays"]
    s = Scene()
    sq = 520
    light, dark = [], []
    for i in range(8):
        for j in range(8):
            x, y = (i - 3.5) * sq, (j - 3.5) * sq
            (light if (i + j) % 2 else dark).extend(box(sq - 14, sq - 14, 40, at=(x, y, 60)))
    s.add("Light squares", light, "#8a86b0", rough=0.35)
    s.add("Dark squares", dark, "#2a2840", rough=0.35)
    frame = box(8 * sq + 500, 8 * sq + 500, 60, at=(0, 0, 0))
    s.add("Board", frame, "#3a2632", rough=0.45)
    s.add("Table", box(14000, 10000, 600, at=(0, 0, -600)), "#1e1622", rough=0.6)
    s.add("Floor", plane(60000, 60000, at=(0, 0, -3600)), "#121018", rough=1.0)
    pale, ink = [], []
    def sqp(f, r):
        return ((f - 3.5) * sq, (r - 3.5) * sq, 100)
    white = [("king", 6, 0), ("rook", 5, 0), ("pawn", 5, 1), ("pawn", 6, 1), ("pawn", 7, 2), ("pawn", 0, 1),
             ("pawn", 3, 3), ("pawn", 4, 2), ("bishop", 2, 3), ("knight", 5, 2), ("queen", 3, 1), ("rook", 0, 0)]
    black = [("king", 6, 7), ("rook", 5, 7), ("pawn", 5, 6), ("pawn", 6, 5), ("pawn", 7, 6), ("pawn", 0, 5),
             ("pawn", 3, 4), ("pawn", 2, 5), ("bishop", 1, 6), ("knight", 4, 4), ("queen", 3, 6), ("rook", 0, 7)]
    for k, f, r in white:
        pale += chess_piece(k, sqp(f, r), rz=180 if k == "knight" else 0)
    for k, f, r in black:
        ink += chess_piece(k, sqp(f, r), rz=0)
    # captured pieces beside the board
    for n, (k, f) in enumerate([("pawn", 0), ("bishop", 1), ("pawn", 2)]):
        ink += chess_piece(k, (-2900 + n * 380, -2600, 0), rz=n * 40)
    s.add("White pieces", pale, "#d8d2e6", rough=0.3)
    s.add("Black pieces", ink, "#2c2838", rough=0.25, metal=0.2)
    # the lamp, low over the board
    L = (300, 600, 3600)
    shade = xf(prism(10, 900, 500, r_top=180, rot=0.3, cap_bottom=False), at=(L[0], L[1], L[2]))
    cord = tube([(L[0], L[1], L[2] + 500), (L[0], L[1], 20000)], 20, n=4)
    s.add("Lamp", shade + cord, "#2a2a36", rough=0.5, metal=0.5)
    s.add("Bulb", ico(170, 1, at=(L[0], L[1], L[2] + 60)), "#d0e6a0", glow="#e4f4b4", nofog=True)
    # a clock and a cup on the table, a bookcase in the dark behind
    clock = box(900, 380, 420, at=(2900, 2400, 0)) + xf(prism(8, 90, 60), at=(2650, 2400, 420)) + \
        xf(prism(8, 90, 60), at=(3150, 2400, 420))
    s.add("Clock", clock, "#3a2a34", rough=0.5)
    cup = prism(10, 170, 330, r_top=200, at=(-3200, 1800, 0)) + tube([(-3010, 1800, 260), (-2860, 1800, 180), (-3010, 1800, 90)], 22, n=4)
    s.add("Cup", cup, "#5a5a7a", rough=0.3)
    shelf = []
    for k in range(5):
        shelf += box(7000, 400, 60, at=(0, 9000, -3600 + k * 1600))
    books = []
    rr = random.Random(5)
    for k in range(5):
        x = -3300
        while x < 3300:
            w = rr.uniform(120, 260)
            books += box(w - 10, 300, rr.uniform(900, 1350), at=(x, 9000, -3540 + k * 1600))
            x += w + rr.uniform(0, 300) * (rr.random() < 0.1)
    s.add("Shelf", shelf, "#241a24", rough=0.8)
    s.add("Books", books, "#3a3660", rough=0.8)
    sh = Shot(eye=(-2900, -5900, 3400), target=(250, 250, 350), fov=46)
    sh.sky = ("#000000", "#000000", "#000000")
    sh.sky_intensity = 0.0
    sh.ambient, sh.ambient_k = "#2a2a5a", 0.03
    sh.spots = [((L[0], L[1], L[2] - 260), (0, 0, 0), A, 40.0, 1500, 0.4, 0.85)]
    sh.points = [((L[0], L[1], L[2] - 300), A, 1.5, 1500)]
    sh.areas = [((-9000, 6000, 3000), (0, 2500, 0), (0, 0, 2500), "#4a5cff", 0.9)]
    sh.fog = None
    sh.exposure = 0.0
    sh.bloom = (0.4, 0.3)
    return s, sh



def polygon(pts):
    """A flat convex or star-shaped polygon, fanned from its first point."""
    return [(pts[0], pts[i], pts[i + 1]) for i in range(1, len(pts) - 1)]


# ---------------------------------------------------------------- pixelpasta: a desk lit by its monitor

def pixelpasta():
    A = ACCENT["pixelpasta"]
    s = Scene()
    rr = random.Random(61)
    # the room: floor, a back wall and a left wall with a window
    s.add("Floor", box(9000, 9000, 40, at=(0, 0, -40)), "#2a2436", rough=0.8)
    s.add("Rug", prism(12, 1700, 15, at=(200, 300, 0)), "#3a2e5a", rough=1.0)
    s.add("Back wall", box(9000, 120, 3200, at=(0, 2560, 0)), "#262a44", rough=0.9)
    wx, wy0, wy1, wz0, wz1 = -3500, -1400, 1300, 1000, 2500
    lw = box(120, 9000, wz0, at=(wx, 0, 0)) + box(120, 9000, 3200 - wz1, at=(wx, 0, wz1))
    lw += box(120, (wy0 + 4500), wz1 - wz0, at=(wx, (-4500 + wy0) / 2, wz0))
    lw += box(120, (4500 - wy1), wz1 - wz0, at=(wx, (wy1 + 4500) / 2, wz0))
    s.add("Left wall", lw, "#242840", rough=0.9)
    wf = box(160, wy1 - wy0, 80, at=(wx, (wy0 + wy1) / 2, wz0 - 40)) + box(160, wy1 - wy0, 80, at=(wx, (wy0 + wy1) / 2, wz1 - 40))
    wf += box(160, 60, wz1 - wz0, at=(wx, (wy0 + wy1) / 2, wz0)) + box(260, wy1 - wy0 + 200, 50, at=(wx + 60, (wy0 + wy1) / 2, wz0 - 60))
    s.add("Window frame", wf, "#3a3a56", rough=0.7)
    # the desk and what is on it
    D = (0, 1900)
    desk = box(2600, 950, 50, at=(D[0], D[1], 730))
    for dx in (-1220, 1220):
        desk += box(80, 850, 730, at=(D[0] + dx, D[1], 0))
    s.add("Desk", desk, "#4a3a48", rough=0.6)
    mon = box(1380, 60, 820, at=(0, 2190, 1040)) + box(80, 60, 300, at=(0, 2240, 780)) + box(420, 260, 20, at=(0, 2200, 780))
    s.add("Monitor", mon, "#16161e", rough=0.4)
    s.add("Screen", box(1300, 10, 740, at=(0, 2156, 1080)), "#2a4a6a", glow="#163a5c", nofog=True)
    # on the screen, a stream: a dark video panel with someone talking to the camera (no text, no interface)
    s.add("Video panel", box(860, 4, 520, at=(-170, 2142, 1150)), "#0a0e1e", rough=0.9)
    def disc(cx, cz, rx, rz, n=14, a0=0.0, a1=2 * math.pi, y=2138):
        return polygon([(cx + rx * math.cos(a0 + (a1 - a0) * k / n), y, cz + rz * math.sin(a0 + (a1 - a0) * k / n))
                        for k in range(n + 1)])
    who_on = disc(-300, 1150, 290, 250, n=12, a1=math.pi) + disc(-300, 1465, 105, 120)
    who_on += disc(-415, 1450, 42, 60, n=8) + disc(-185, 1450, 42, 60, n=8)
    who_on += disc(-80, 1330, 40, 40, n=8) + [((-80, 2138, 1310), (60, 2138, 1250), (60, 2138, 1275)),
                                              ((-80, 2138, 1310), (60, 2138, 1275), (-80, 2138, 1335))]
    s.add("Streamer on screen", who_on, "#1a3050", glow="#3e7cc0", nofog=True)
    s.add("Room on screen", box(150, 2, 210, at=(-470, 2140, 1390)) + box(90, 2, 60, at=(80, 2140, 1560)),
          "#101830", glow="#1c3456", nofog=True)
    s.add("Screen side", box(300, 4, 520, at=(470, 2142, 1150)), "#0c1426", rough=0.9)
    kb = box(900, 300, 30, at=(-80, 1620, 780))
    keys = []
    for r_ in range(4):
        for c in range(14):
            keys += box(50, 50, 18, at=(-80 - 400 + c * 62, 1620 - 100 + r_ * 62, 810))
    s.add("Keyboard", kb, "#1e1e2a", rough=0.5)
    s.add("Keys", keys, "#3a3a52", rough=0.5, glow="#1c3448")
    s.add("Mouse", xf(ico(1.0, 0), scale=(70, 110, 40), at=(620, 1620, 800)), "#2a2a3a", rough=0.4)
    s.add("Mouse pad", box(400, 340, 8, at=(620, 1630, 780)), "#2e2a4a", rough=1.0)
    mug = prism(10, 90, 220, at=(-900, 1650, 780)) + tube([(-810, 1650, 960), (-720, 1650, 900), (-810, 1650, 830)], 18, n=4)
    s.add("Mug", mug, "#c06a8a", rough=0.4)
    arm = tube([(1150, 2300, 780), (1150, 2300, 1500), (820, 1900, 1750), (650, 1650, 1500)], 25, n=5)
    s.add("Mic arm", arm, "#2a2a34", rough=0.4, metal=0.6)
    s.add("Mic", xf(prism(8, 70, 260, rot=0.4), rx=35, at=(650, 1600, 1300)), "#3a3a48", rough=0.4, metal=0.5)
    # headphones on a stand
    st = tube([(-1050, 2150, 780), (-1050, 2150, 1250)], 20, n=4) + box(220, 220, 20, at=(-1050, 2150, 780))
    band = tube([(-1250 + 200 * (1 - math.cos(a)), 2150, 1250 + 160 * math.sin(a)) for a in [i * math.pi / 8 for i in range(9)]], 30, n=4)
    cups = xf(prism(8, 110, 70, rot=0.4), ry=90, at=(-1290, 2150, 1180)) + xf(prism(8, 110, 70, rot=0.4), ry=90, at=(-920, 2150, 1180))
    s.add("Headphones", st + band + cups, "#30304a", rough=0.5)
    # plant and shelf with books and an LED strip
    s.add("Plant pot", prism(8, 150, 260, r_top=180, at=(1100, 2200, 780)), "#4a4a6a", rough=0.8)
    s.add("Plant", plant((1100, 2200, 1000), 420, 3, leaves=7, lift=1.0), "#3a8a6a", rough=0.8)
    shelf = box(2000, 300, 50, at=(-300, 2350, 2150))
    books = []
    x = -1200
    while x < 300:
        w = rr.uniform(90, 160)
        books += xf(box(w, 220, rr.uniform(260, 380)), ry=0 if rr.random() < 0.85 else 12, at=(x, 2350, 2200))
        x += w + 10
    s.add("Shelf", shelf, "#3a2e3e", rough=0.7)
    s.add("Books", books, "#5a4a8a", rough=0.8)
    s.add("Figure", ico(130, 1, at=(600, 2350, 2330)) + prism(6, 90, 120, at=(600, 2350, 2200)), "#8a6aa6", rough=0.6)
    s.add("LED strip", box(2000, 30, 20, at=(-300, 2210, 2125)), "#2a4a6a", glow="#5aa6e6", nofog=True)
    # the chair, turned a little, empty for a moment
    C = (-750, 700, 0)
    ch = []
    for k in range(5):
        a = 2 * math.pi * k / 5
        ch += xf(box(420, 70, 60), rz=math.degrees(a), at=(C[0] + math.cos(a) * 210, C[1] + math.sin(a) * 210, 80))
    ch += prism(6, 45, 420, at=(C[0], C[1], 100))
    seat = box(620, 600, 130, at=(C[0], C[1], 500))
    back = hull([(-300, -330, 640), (300, -330, 640), (300, -230, 640), (-300, -230, 640)],
                [(-260, -430, 1550), (260, -430, 1550), (260, -330, 1550), (-260, -330, 1550)])
    seat += xf(back, rz=15, at=(C[0], C[1], 0)) + box(60, 400, 40, at=(C[0] - 330, C[1], 760)) + box(60, 400, 40, at=(C[0] + 330, C[1], 760))
    s.add("Chair", ch, "#22222c", rough=0.5)
    s.add("Chair seat", seat, "#3a3a6a", rough=0.6)
    # outside the window: a night city and the moon
    towers, wins = [], []
    for k in range(40):
        x = -rr.uniform(15000, 90000)
        y = rr.uniform(-40000, 30000)
        w, h = rr.uniform(5000, 12000), rr.uniform(8000, 45000)
        towers += box(w, w, h, at=(x, y, -6000))
        for j in range(int(h / 3500)):
            if rr.random() < 0.3:
                wins += box(200, rr.uniform(300, 700), 500, at=(x + w / 2 + 150, y + rr.uniform(-w / 3, w / 3), -4000 + j * 3500))
    s.add("Towers", towers, "#2a2e5a", rough=0.9)
    s.add("Moon", xf(ico(1.0, 1), scale=2600, at=(-90000, -2000, 26000)), "#000000", glow="#c8ccf0", nofog=True, glow_only=True)
    s.add("City windows", wins, "#000000", glow="#4a4e80", nofog=True, glow_only=True)
    s.add("Stars", star_dome(160, 200000, 3, center=(wx, 0, 1700), min_elev=8, max_elev=40, az=(-120, -60)),
          "#000000", glow="#b8c0ff", nofog=True, glow_only=True)

    sh = Shot(eye=(1350, -1150, 1750), target=(-650, 2000, 1250), fov=56)
    sh.sky = ("#060818", "#2a2a66", "#060818")
    sh.sky_intensity = 1.2
    sh.ambient, sh.ambient_k = "#2a2e66", 0.06
    sh.sun = ((-0.85, 0.15, 0.5), "#6a7cff", 700.0, 0.03)
    sh.areas = [((0, 2150, 1450), (640, 0, 0), (0, 0, 370), A, 0.9),
                ((-300, 2215, 2120), (1000, 0, 0), (0, 15, 0), A, 3.0)]
    sh.points = [((0, 1300, 1300), A, 1.6, 1200), ((-1500, 1700, 2400), "#7a74d8", 0.5, 1500)]
    sh.fog = None
    sh.exposure = 0.5
    sh.bloom = (0.45, 0.3)
    return s, sh


# ---------------------------------------------------------------- sabbia: a desert city on the easel

def sabbia():
    A = ACCENT["sabbia"]
    s = Scene()
    rr = random.Random(71)
    s.add("Floor", box(12000, 12000, 40, at=(0, 0, -40)), "#2e2632", rough=0.8)
    boards = []
    for k in range(-14, 15):
        boards += box(18, 12000, 6, at=(k * 420, 0, 0))
    s.add("Floor seams", boards, "#1a1520", rough=1.0)
    s.add("Back wall", box(12000, 120, 4200, at=(0, 3400, 0)), "#262640", rough=0.9)
    s.add("Side wall", box(120, 12000, 4200, at=(-4200, 0, 0)), "#22223a", rough=0.9)
    # round window in the back wall with the moon outside (glow pass)
    ring = []
    for k in range(16):
        a0, a1 = 2 * math.pi * k / 16, 2 * math.pi * (k + 1) / 16
        ring += tube([(-2300 + math.cos(a0) * 800, 3320, 2600 + math.sin(a0) * 800),
                      (-2300 + math.cos(a1) * 800, 3320, 2600 + math.sin(a1) * 800)], 70, n=4)
    ring += box(1600, 40, 60, at=(-2300, 3320, 2570)) + box(60, 40, 1600, at=(-2300, 3320, 1800))
    s.add("Window", ring, "#3a3a56", rough=0.7)
    s.add("Window glass", [(p, q, r) for p, q, r in polygon([(-2300 + math.cos(2 * math.pi * k / 16) * 760, 3335,
          2600 + math.sin(2 * math.pi * k / 16) * 760) for k in range(16)])], "#1a1e3a", glow="#2a2e5a", rough=0.2)
    # the easel and its canvas, turned a little towards us
    E, R = (300, 900, 0), -18
    easel = tube([(-600, 0, 0), (-150, 60, 2300)], 40, n=4) + tube([(600, 0, 0), (150, 60, 2300)], 40, n=4) + \
        tube([(0, 700, 0), (0, 80, 2200)], 40, n=4) + box(1500, 160, 50, at=(0, -40, 720))
    s.add("Easel", xf(easel, rz=R, at=E), "#5a4438", rough=0.8)
    cw, chh, cz = 1700, 1150, 780
    canvas = xf(box(cw, 50, chh, at=(0, 0, cz)), rx=-6, rz=R, at=E)
    s.add("Canvas", canvas, "#d6cec4", rough=0.9)
    def paint(pts, d=0):
        # points in canvas units (u 0..1 left to right, v 0..1 bottom to top), d: lift off the canvas in mm
        world = [((u - 0.5) * cw, -26 - d, cz + v * chh) for u, v in pts]
        return xf(polygon(world), rx=-6, rz=R, at=E)
    sky = paint([(0, 0.3), (0.72, 0.3), (0.76, 1), (0, 1)], 1)
    sun = paint([(0.28 + 0.1 * math.cos(2 * math.pi * k / 14), 0.72 + 0.15 * math.sin(2 * math.pi * k / 14)) for k in range(14)], 2)
    def dune(v0, amp, ph, u1=0.74, d=3):
        top = [(u / 20 * u1, v0 + amp * math.sin(u / 20 * 6 + ph)) for u in range(21)]
        return [t for i in range(len(top) - 1) for t in paint([(top[i][0], 0), (top[i + 1][0], 0), top[i + 1], top[i]], d)]
    s.add("Paint sky", sky, "#4a3c6c", rough=0.95)
    s.add("Paint sun", sun, "#f2dcb8", rough=0.95)
    city = []
    for k in range(9):
        u = 0.06 + k * 0.075
        h = rr.uniform(0.08, 0.2)
        city += paint([(u, 0.3), (u + 0.05, 0.3), (u + 0.05, 0.3 + h), (u, 0.3 + h)], 3)
        if k % 2 == 0:
            city += paint([(u - 0.01 + 0.035 * (1 - math.cos(a)), 0.3 + h + 0.05 * math.sin(a)) for a in [i * math.pi / 8 for i in range(9)]], 3)
    city += paint([(0.62, 0.3), (0.65, 0.3), (0.65, 0.62), (0.635, 0.66), (0.62, 0.62)], 3)
    s.add("Paint city", city, "#8a6658", rough=0.95)
    s.add("Paint far dunes", dune(0.27, 0.03, 0.5, d=4), "#c49a6c", rough=0.95)
    s.add("Paint near dunes", dune(0.14, 0.05, 2.0, d=5), "#e8c9a0", rough=0.95)
    strokes = []
    for k in range(7):
        u, v = rr.uniform(0.76, 0.95), rr.uniform(0.15, 0.85)
        strokes += paint([(u, v), (u + 0.12, v + 0.02), (u + 0.12, v + 0.045), (u, v + 0.025)], 2)
    s.add("Paint strokes", strokes, "#b08a64", rough=0.95)
    # the painter, from behind, brush raised, palette in hand (built facing +Y, then turned to the canvas)
    P = (-1250, 50, 0)
    PR = -math.degrees(math.atan2(E[0] - P[0], E[1] - P[1]))
    who = humanoid((0, 0, 0), arm_r=(70, 10), arm_l=(30, 25), stride=8)
    def place(t):
        return xf(t, rz=PR, at=P)
    s.add("Painter skin", place(who["skin"]), "#a8827a", rough=0.7)
    s.add("Painter top", place(who["top"]), "#4a4a7a", rough=0.85)
    s.add("Painter legs", place(who["legs"]), "#2e2e46", rough=0.85)
    s.add("Painter boots", place(who["boots"]), "#2a2230", rough=0.85)
    s.add("Hair", place(xf(ico(1.0, 0), scale=(170, 160, 120), at=(0, -20, 1700))), "#3a2a2e", rough=0.9)
    s.add("Palette", place(xf(prism(9, 1.0, 1.0), scale=(280, 200, 20), at=(-600, 330, 930))), "#7a5a48", rough=0.8)
    for k, c in enumerate(["#e8c9a0", "#4a3c6c", "#8a6658", "#f2dcb8"]):
        s.add("Dab %d" % k, place(ico(45, 0, at=(-700 + k * 70, 300 + (k % 2) * 80, 960))), c, rough=0.4)
    s.add("Brush", place(tube([(335, 554, 1191), (390, 880, 1360)], 14, n=4)), "#2a2228", rough=0.6)
    # a table of paints and jars, a stool, canvases against the wall
    tbl = box(1400, 700, 50, at=(2300, -200, 780))
    for dx in (-620, 620):
        for dy in (-280, 280):
            tbl += box(60, 60, 780, at=(2300 + dx, -200 + dy, 0))
    s.add("Table", tbl, "#4a3a40", rough=0.7)
    jars = []
    for k in range(6):
        jars.append(prism(8, rr.uniform(70, 110), rr.uniform(140, 260), at=(1800 + k * 190, -200 + rr.uniform(-200, 200), 830)))
    s.add("Jars", [t for j in jars[::2] for t in j], "#6a6a8a", rough=0.3)
    s.add("Jars sand", [t for j in jars[1::2] for t in j], "#c8a87c", rough=0.4)
    brushes = []
    for k in range(5):
        brushes += tube([(1900, 0, 1000), (1900 + rr.uniform(-120, 120), rr.uniform(-100, 100), 1400)], 12, n=3)
    s.add("Brushes", brushes, "#3a2e2a", rough=0.6)
    stack = []
    for k in range(3):
        stack += xf(box(1300 - k * 200, 40, 900 - k * 120), rx=-12, at=(-3200 + k * 60, 3100 - k * 80, 0))
    s.add("Canvases", stack, "#8a8090", rough=0.9)
    s.add("Stool", prism(8, 260, 40, at=(1200, -1500, 600)) + tube([(1050, -1600, 0), (1150, -1550, 600)], 25, n=4) +
          tube([(1350, -1600, 0), (1250, -1550, 600)], 25, n=4) + tube([(1200, -1300, 0), (1200, -1450, 600)], 25, n=4),
          "#4a3a40", rough=0.7)
    # the work lamp, on a stand, pointed at the canvas
    Lp = (2000, -700, 2700)
    lamp = tube([(2000, -700, 0), Lp], 25, n=4) + box(400, 400, 30, at=(2000, -700, 0))
    head = xf(prism(8, 200, 300, r_top=90, rot=0.4, cap_bottom=False), rx=110, rz=55, at=Lp)
    s.add("Work lamp", lamp + head, "#2a2a3a", rough=0.5, metal=0.5)
    s.add("Moon", xf(ico(1.0, 1), scale=2600, at=(-14000, 60000, 22000)), "#000000", glow="#d8dcff", nofog=True, glow_only=True)

    sh = Shot(eye=(-2300, -3500, 1900), target=(150, 900, 1350), fov=50)
    sh.sky = ("#06081a", "#24245a", "#06081a")
    sh.sky_intensity = 0.8
    sh.ambient, sh.ambient_k = "#2a2e66", 0.03
    sh.sun = ((-0.25, 0.85, 0.45), "#6a7cff", 350.0, 0.03)
    sh.spots = [((Lp[0] - 380, Lp[1] + 330, Lp[2] - 160), (E[0], E[1], 1300), A, 34.0, 1500, 0.32, 0.7)]
    sh.points = [((-1800, 300, 2600), "#5a6cff", 0.8, 2000), ((E[0] - 300, E[1] - 1300, 1500), A, 1.2, 1200)]
    sh.fog = None
    sh.exposure = 0.7
    sh.bloom = (0.35, 0.25)
    return s, sh



# ---------------------------------------------------------------- nebula_nik: a cockpit facing a nebula

def nebula_nik():
    A = ACCENT["nebula_nik"]
    s = Scene()
    rr = random.Random(81)
    # the cockpit: a front wall with a six-sided window, walls, a dashboard and a stick
    Y = 1500
    win = [(-1700, Y, 1100), (-1100, Y, 2150), (1100, Y, 2150), (1700, Y, 1100), (1200, Y, 650), (-1200, Y, 650)]
    outer = [(-6000, Y, -2000), (-6000, Y, 6000), (6000, Y, 6000), (6000, Y, -2000)]
    front = []
    # fill between the window and a big frame: pair each window corner with the nearest outer corner
    oc = [outer[0], outer[1], outer[1], outer[2], outer[3], outer[0]]
    for i in range(6):
        j = (i + 1) % 6
        front += quad(win[i], oc[i], oc[j], win[j]) if oc[i] != oc[j] else [(win[i], oc[i], win[j])]
    front += [(win[3], outer[3], outer[2])]
    s.add("Hull", front + box(12000, 8000, 200, at=(0, -2500, 4400)) + box(200, 8000, 7000, at=(-3200, -2500, -2000)) +
          box(200, 8000, 7000, at=(3200, -2500, -2000)), "#232638", rough=0.6, metal=0.3)
    frame = tube(win + [win[0]], 70, n=5) + tube([win[1], (0, Y - 200, 2500), win[2]], 60, n=4)
    s.add("Window frame", frame, "#3a3e56", rough=0.4, metal=0.6)
    dash = hull([(-1900, 300, 500), (1900, 300, 500), (1900, 1400, 500), (-1900, 1400, 500)],
                [(-1800, 500, 820), (1800, 500, 820), (1800, 1400, 960), (-1800, 1400, 960)])
    s.add("Dashboard", dash, "#16182a", rough=0.8)
    lights, dim = [], []
    for k in range(9):
        x = -1500 + k * 370
        if abs(x) < 300:
            continue
        (lights if k % 3 else dim).extend(xf(box(220, 120, 12), rx=-16, at=(x, 900, 905)))
    lights += box(1400, 20, 20, at=(0, 1380, 960))
    s.add("Panel lights", lights, "#2a3260", glow="#7f95ff", nofog=True)
    s.add("Panel dim", dim, "#22284a", glow="#3a4a9a", nofog=True)
    stick = tube([(0, 150, 0), (0, 250, 650)], 45, n=6) + xf(ico(1.0, 0), scale=(80, 80, 130), at=(0, 260, 720))
    s.add("Stick", stick, "#2a2a36", rough=0.5)
    # outside: the nebula (glow pass only), a planet, a ring of rocks and the stars
    neb = {"#2c1c54": [], "#34448a": [], "#1a1240": [], "#58609a": []}
    for k in range(46):
        a = 0.05 + rr.gauss(0, 0.2)
        e = 0.17 + rr.gauss(0, 0.08)
        d = rr.uniform(1100000, 1400000)
        c = (math.sin(a) * d * math.cos(e), math.cos(a) * d * math.cos(e), math.sin(e) * d)
        r = rr.uniform(40000, 120000)
        key = rr.choice(["#2c1c54", "#2c1c54", "#1a1240", "#34448a", "#34448a", "#58609a"])
        if key == "#58609a":
            r *= 0.35
        neb[key] += xf(jitter(ico(1.0, 1), 0.25, k), scale=(r * 1.6, r, r * 0.8), rz=rr.uniform(0, 360), at=c)
    for i, (c, t) in enumerate(neb.items()):
        s.add("Nebula %d" % i, t, "#000000", glow=c, nofog=True, glow_only=True)
    s.add("Planet", ico(110000, 3, at=(170000, 330000, -70000)), "#3a4a8a", rough=0.8)
    s.add("Moonlet", ico(22000, 2, at=(120000, 380000, 40000)), "#5a5a7a", rough=0.9)
    asts = []
    for k in range(26):
        p = (rr.uniform(-30000, 40000), rr.uniform(14000, 90000), rr.uniform(-6000, 14000))
        asts += rock(rr.uniform(400, 2600), k, at=p, squash=rr.uniform(0.6, 1.0), sub_div=0)
    s.add("Asteroids", asts, "#4a4658", rough=0.9)
    s.add("Stars", star_dome(900, 900000, 12, center=(0, 0, 1200), min_elev=-25, max_elev=40, az=(-60, 60), size=(25, 60)),
          "#000000", glow="#c8d0ff", nofog=True, glow_only=True)

    sh = Shot(eye=(0, -350, 1300), target=(500, 10000, 2200), fov=64)
    sh.sky = ("#020208", "#060414", "#020208")
    sh.sky_intensity = 1.0
    sh.sun = ((0.85, 0.3, 0.25), "#c8d0ff", 1400.0, 0.02)
    sh.areas = [((0, 1350, 980), (1300, 0, 0), (0, -40, 15), A, 2.5)]
    sh.points = [((0, 800, 1100), A, 0.8, 1000), ((-1500, 600, 1000), A, 0.4, 900), ((1500, 600, 1000), A, 0.4, 900)]
    sh.fog = None
    sh.exposure = 0.2
    sh.bloom = (0.6, 0.3)
    sh.vignette = 0.55
    return s, sh


# ---------------------------------------------------------------- tinyforge: a platformer among floating isles

def pillar(at, r, seed, depth=24000):
    """A stone platform: a six-sided column rising from the abyss, with a grassy cap. Returns (cap, column)."""
    rr = random.Random(seed)
    rot = rr.uniform(0, 1)
    col = jitter(prism(6, r, depth, r_top=r * 0.97, rot=rot), r * 0.05, seed, keep_bottom=None)
    col = xf(col, at=(at[0], at[1], at[2] - depth))
    cap = jitter(prism(6, r * 1.06, 160, r_top=r * 1.0, rot=rot), r * 0.03, seed + 1)
    return xf(cap, at=at), col


def tinyforge():
    A = ACCENT["tinyforge"]
    s = Scene()
    rr = random.Random(91)
    caps, cols = [], []
    plats = [((-5600, 0, 0), 2000), ((-1000, 200, 500), 950), ((2000, -100, 1000), 1100), ((5900, 300, 1700), 2000),
             ((-3000, 4500, 2300), 1000), ((1500, 6500, 3000), 1300)]
    for k, (p, r) in enumerate(plats):
        c, col = pillar(p, r, 10 + k)
        caps += c
        cols += col
    far_caps = []
    for k in range(22):
        p = (rr.uniform(-50000, 50000), rr.uniform(26000, 80000), rr.uniform(-9000, 2000))
        c, col = pillar(p, rr.uniform(900, 3200), 50 + k)
        far_caps += c
        cols += col
    s.add("Grass", caps, "#2e6a5a", rough=0.85)
    s.add("Far grass", far_caps, "#2a5a5a", rough=0.85)
    s.add("Columns", cols, "#3a3a5a", rough=0.9)
    # trees and stones on the platforms
    trunks, crowns, stones = [], [], []
    for (p, r), n in zip(plats, (2, 0, 1, 0, 1, 2)):
        for m in range(n):
            a = rr.uniform(0, 2 * math.pi)
            q = (p[0] + math.cos(a) * r * 0.5, p[1] + math.sin(a) * r * 0.5 + 200, p[2] + 160)
            if (m + n) % 2:
                t, c = tree_round(q, rr.uniform(1600, 2200), rr.uniform(500, 700), int(q[0]) + m)
            else:
                t, c = tree_pine(q, rr.uniform(2000, 2800), rr.uniform(520, 700), int(q[1]) + m)
            trunks += t
            crowns += c
    stones += rock(220, 3, at=(-6200, -900, 160)) + rock(160, 4, at=(-4900, -1100, 160))
    s.add("Trunks", trunks, "#3a2e38", rough=0.9)
    s.add("Crowns", crowns, "#2e6a62", rough=0.85)
    s.add("Stones", stones, "#4a4a62", rough=0.9)
    # the goal: a little forge on the far platform, its mouth glowing
    F = (6300, 600, 1860)
    forge = hull([(F[0] - 500, F[1] - 400, F[2]), (F[0] + 500, F[1] - 400, F[2]), (F[0] + 500, F[1] + 400, F[2]), (F[0] - 500, F[1] + 400, F[2])],
                 [(F[0] - 400, F[1] - 300, F[2] + 900), (F[0] + 400, F[1] - 300, F[2] + 900), (F[0] + 400, F[1] + 300, F[2] + 900), (F[0] - 400, F[1] + 300, F[2] + 900)])
    forge += prism(6, 180, 1100, at=(F[0] + 200, F[1] + 150, F[2] + 900))
    anvil = box(500, 220, 140, at=(F[0] - 1100, F[1] - 500, F[2] + 260)) + box(240, 160, 260, at=(F[0] - 1100, F[1] - 500, F[2]))
    s.add("Forge", forge, "#4a4058", rough=0.85)
    s.add("Anvil", anvil, "#3a3c50", rough=0.4, metal=0.7)
    s.add("Forge mouth", box(420, 20, 300, at=(F[0], F[1] - 410, F[2] + 250)), "#4a6a20", glow="#9ad82c", nofog=True)
    s.add("Forge sparks", embers(30, (F[0] + 200, F[1] + 150, F[2] + 2000), 400, 1800, 9, size=(20, 40)), "#000000",
          glow="#b4ec5a", nofog=True, glow_only=True)
    # collectible gems in an arc over the gap, and the hero mid-jump
    gems = []
    for k in range(7):
        t = (k + 1) / 8
        x = -3300 + t * 5600
        y = 0
        z = 1500 + 1500 * math.sin(t * math.pi) + t * 300
        gems += xf(ico(1.0, 0), scale=(110, 110, 170), rz=k * 25, at=(x, y, z))
    s.add("Gems", gems, "#4a6a20", rough=0.3, glow="#b4ec5a", nofog=True)
    Hh = (-3500, -300, 1500)
    Z = 1.7
    def hero(t):
        return xf(t, scale=Z, rz=-20, at=Hh)
    body = prism(6, 200, 360, r_top=170)
    head = ico(270, 1, at=(0, 0, 560))
    legs = taper([(-100, 0, 20), (-160, -150, -220)], 70, 55, n=5) + taper([(100, 0, 20), (200, 120, -160)], 70, 55, n=5)
    arms = taper([(-200, 0, 300), (-420, -60, 520)], 55, 45, n=5) + taper([(200, 0, 300), (420, 40, 560)], 55, 45, n=5)
    hammer = tube([(420, 40, 500), (520, 60, 1050)], 25, n=4) + box(320, 160, 160, at=(530, 60, 1000))
    s.add("Hero", hero(body + arms), "#4a86d8", rough=0.7)
    s.add("Hero head", hero(head), "#e8c0b0", rough=0.7)
    s.add("Hero legs", hero(legs), "#2e2e4a", rough=0.8)
    s.add("Cap", hero(xf(cone(8, 290, 260), at=(0, 0, 700))), "#8a4a9a", rough=0.8)
    s.add("Hammer", hero(hammer), "#8a8ca4", rough=0.4, metal=0.6)
    s.add("Mountains", mountains(7, 160000, 500000, 50000, 13, at=(0, 0, -12000)), "#26264a", rough=1.0)
    s.add("Moon", xf(ico(1.0, 2), scale=8000, at=(-70000, 160000, 60000)), "#000000", glow="#d8dcff", nofog=True, glow_only=True)
    s.add("Stars", star_dome(400, 300000, 14, center=(-3000, -11000, 0), min_elev=-5, max_elev=45, az=(-30, 60)),
          "#000000", glow="#b8c0ff", nofog=True, glow_only=True)

    sh = Shot(eye=(-1800, -13500, 3300), target=(300, 0, 1400), fov=42)
    sh.sky = ("#06081c", "#3a2c78", "#0e0c26")
    sh.sky_intensity = 1.8
    sh.sun = ((-0.35, -0.55, 0.75), "#7c78d8", 520.0, 0.03)
    sh.points = [((F[0], F[1] - 1000, F[2] + 500), A, 4.0, 1000), ((Hh[0] + 1100, Hh[1] - 600, 2500), A, 2.5, 1000),
                 ((0, 600, 2600), A, 1.2, 1000)]
    sh.fog = ("#3a3a7a", 9000, 60000, 0.9, 10)
    sh.exposure = 0.3
    return s, sh


# ---------------------------------------------------------------- emberfox: two fighters on a rooftop

def burst(at, r, n, seed, flat_axis=1):
    """A star of sharp spikes: an impact flash."""
    rr = random.Random(seed)
    tris = []
    for k in range(n):
        a = 2 * math.pi * k / n + rr.uniform(-0.15, 0.15)
        L = r * rr.uniform(0.5, 1.0)
        d = (math.cos(a), 0, math.sin(a)) if flat_axis == 1 else (math.cos(a), math.sin(a), 0)
        tris += taper([at, add(at, mul(d, L * 0.3)), add(at, mul(d, L))], r * 0.09, 5, n=4)
    return tris + ico(r * 0.22, 1, at=at)


def emberfox():
    A = ACCENT["emberfox"]
    s = Scene()
    rr = random.Random(101)
    # the stage: a wide wooden deck on a roof, the edge, railings
    planks = []
    for k in range(-30, 31):
        planks += box(370, 14000, 160, at=(k * 380, -1000, -160))
    s.add("Deck", planks, "#3a2e3c", rough=0.7)
    posts, rails = [], []
    for k in range(-6, 7):
        posts += prism(6, 70, 1100, at=(k * 1800, 5600, 0))
    rails += box(23000, 80, 80, at=(0, 5600, 1000)) + box(23000, 60, 60, at=(0, 5600, 550))
    s.add("Railing", posts + rails, "#2a2434", rough=0.7)
    # the two fighters, fists meeting in the middle
    a = humanoid((-1050, 0, 0), rz=-90, arm_r=(88, 4), arm_l=(40, 18), stride=26, s=1.05)
    b = humanoid((1050, 300, 0), rz=90, arm_r=(84, 6), arm_l=(70, 30), stride=-20, s=1.0)
    s.add("Red skin", a["skin"], "#b08474", rough=0.7)
    s.add("Red coat", a["top"], "#4a3a6a", rough=0.8)
    s.add("Red legs", a["legs"] + a["boots"], "#26243a", rough=0.8)
    coat = xf(hull([(-260, -150, 1380), (260, -150, 1380), (260, -110, 1380), (-260, -110, 1380)],
                   [(-420, -520, 380), (420, -520, 380), (420, -470, 380), (-420, -470, 380)]), rz=-90, scale=1.05, at=(-1050, 0, 0))
    s.add("Coat tail", coat, "#3e3060", rough=0.8)
    s.add("Hair", xf(ico(1.0, 0), scale=(190, 180, 140), at=(-1090, 0, 1820)) + taper([(-1150, 0, 1820), (-1550, 0, 1700)], 90, 10, n=4),
          "#d8d0e0", rough=0.8)
    s.add("Blue skin", b["skin"], "#9a7a7a", rough=0.7)
    s.add("Blue top", b["top"], "#2e4a7a", rough=0.8)
    s.add("Blue legs", b["legs"] + b["boots"], "#22243a", rough=0.8)
    hood = xf(ico(1.0, 1), scale=(230, 220, 220), at=(1050, 300, 1660)) + xf(cone(6, 160, 260), rx=-110, rz=90, at=(1200, 300, 1700))
    s.add("Hood", hood, "#2a3a62", rough=0.85)
    s.add("Belt", box(560, 380, 90, at=(-1050, 0, 830)) + box(520, 360, 90, at=(1050, 300, 830)), "#1a1824", rough=0.7)
    # the hit: a burst of spikes and sparks between the fists
    Hp = (0, 150, 1330)
    s.add("Impact", burst(Hp, 900, 14, 5), "#000000", glow="#ff7a3c", nofog=True, glow_only=True)
    s.add("Impact core", ico(160, 1, at=Hp), "#000000", glow="#ffd2b0", nofog=True, glow_only=True)
    s.add("Sparks", embers(80, (0, 150, 700), 2000, 1700, 8, size=(14, 30)), "#000000", glow="#ff9a5c", nofog=True, glow_only=True)
    # behind: rooftops, a pagoda, the city and mountains
    roofs, far = [], []
    for k in range(14):
        x = -26000 + k * 4200 + rr.uniform(-800, 800)
        y = rr.uniform(14000, 26000)
        w, h = rr.uniform(3000, 5000), rr.uniform(3000, 9000)
        roofs += box(w, 4000, h, at=(x, y, -4000))
        roofs += xf(hull([(-w / 2 - 400, -2400, 0), (w / 2 + 400, -2400, 0), (w / 2 + 400, 2400, 0), (-w / 2 - 400, 2400, 0)],
                         [(-w / 4, -300, 1600), (w / 4, -300, 1600), (w / 4, 300, 1600), (-w / 4, 300, 1600)]), at=(x, y, h - 4000))
    P = (9000, 30000)
    for t in range(4):
        w = 7000 - t * 1400
        roofs += box(w * 0.6, w * 0.6, 2800, at=(P[0], P[1], -2000 + t * 3600))
        roofs += xf(hull([(-w / 2, -w / 2, 0), (w / 2, -w / 2, 0), (w / 2, w / 2, 0), (-w / 2, w / 2, 0)],
                         [(-w / 5, -w / 5, 900), (w / 5, -w / 5, 900), (w / 5, w / 5, 900), (-w / 5, w / 5, 900)]), at=(P[0], P[1], 800 + t * 3600))
    roofs += cone(6, 200, 3000, at=(P[0], P[1], 11000))
    s.add("Rooftops", roofs, "#2a2a4a", rough=0.85)
    for k in range(40):
        x, y = rr.uniform(-70000, 70000), rr.uniform(50000, 90000)
        far += box(rr.uniform(4000, 9000), 5000, rr.uniform(6000, 22000), at=(x, y, -8000))
    s.add("Far city", far, "#24264a", rough=0.9)
    s.add("Mountains", mountains(7, 200000, 600000, 60000, 11, at=(0, 0, -8000)), "#2e2e5c", rough=1.0)
    lan = []
    for x in (-9000, -4500, 4500, 9000):
        lan += lantern((x, 5600, 1500), h=300, r=130) + tube([(x, 5600, 1100), (x, 5600, 1500)], 15, n=3)
    s.add("Lanterns", lan, "#6a3a24", glow="#c0582a")
    s.add("Moon", xf(ico(1.0, 2), scale=11000, at=(-70000, 240000, 52000)), "#000000", glow="#4a4c6a", nofog=True, glow_only=True)
    s.add("Stars", star_dome(250, 400000, 5, center=(0, -9000, 0), min_elev=8, max_elev=40, az=(-35, 35)),
          "#000000", glow="#b8c0ff", nofog=True, glow_only=True)

    sh = Shot(eye=(300, -6600, 1150), target=(0, 1000, 1500), fov=44)
    sh.sky = ("#050618", "#3a2a74", "#0a0a1a")
    sh.sky_intensity = 1.6
    sh.sun = ((-0.3, 0.75, 0.6), "#6a7cff", 600.0, 0.03)
    sh.points = [(Hp, A, 5.0, 800), ((Hp[0], Hp[1] - 900, 1200), A, 2.0, 900),
                 ((-9000, 5300, 1300), A, 0.5, 700), ((9000, 5300, 1300), A, 0.5, 700)]
    sh.fog = ("#46407e", 14000, 90000, 0.85, 10)
    sh.exposure = 0.4
    return s, sh


# ---------------------------------------------------------------- quietmoth: a rhythm game's note highway

def quietmoth():
    A = ACCENT["quietmoth"]
    s = Scene()
    rr = random.Random(111)
    Lw = 900
    length = 70000
    s.add("Highway", box(4 * Lw + 400, length, 120, at=(0, length / 2 - 3000, -120)), "#1a1c30", rough=0.35, metal=0.2)
    s.add("Highway sides", box(150, length, 260, at=(-2 * Lw - 270, length / 2 - 3000, -120)) +
          box(150, length, 260, at=(2 * Lw + 270, length / 2 - 3000, -120)), "#2a2c46", rough=0.5)
    lines = []
    for k in range(5):
        x = -2 * Lw + k * Lw
        lines += box(24, length, 8, at=(x, length / 2 - 3000, 0))
    s.add("Lane lines", lines, "#1e3a44", glow="#16505a", nofog=True)
    beats = []
    for k in range(40):
        beats += box(4 * Lw, 30, 6, at=(0, k * 1800, 0))
    s.add("Beat lines", beats, "#22263e", rough=0.5)
    # the hit line near us and four rings on it
    s.add("Hit bar", box(4 * Lw + 200, 120, 30, at=(0, 600, 0)), "#2a5a64", glow="#2ec4d0", nofog=True)
    rings = []
    for k in range(4):
        x = -1.5 * Lw + k * Lw
        for m in range(12):
            a0, a1 = 2 * math.pi * m / 12, 2 * math.pi * (m + 1) / 12
            rings += tube([(x + math.cos(a0) * 330, 600 + math.sin(a0) * 330, 40), (x + math.cos(a1) * 330, 600 + math.sin(a1) * 330, 40)], 22, n=3)
    s.add("Rings", rings, "#2a4a54", glow="#1c7a84", nofog=True)
    # the notes coming at us, and one long held note
    notes, near = [], []
    pattern = [(0, 2600), (2, 4400), (1, 6000), (3, 7400), (2, 9400), (0, 11000), (1, 11000), (3, 13600), (2, 15400),
               (0, 17800), (1, 20200), (3, 21600), (2, 24000), (0, 26800), (2, 29000), (1, 32000), (3, 35000)]
    for lane, y in pattern:
        x = -1.5 * Lw + lane * Lw
        g = xf(prism(6, 300, 110, r_top=250, rot=0.52), scale=(1, 0.7, 1), at=(x, y, 30))
        (near if y < 12000 else notes).extend(g)
    s.add("Notes", near, "#2a6a74", rough=0.3, glow="#2ec4d0", nofog=True)
    s.add("Far notes", notes, "#2a6a74", rough=0.3, glow="#1e8a94", nofog=True)
    s.add("Held note", box(160, 9000, 40, at=(-0.5 * Lw, 9000 + 4500 - 4500, 40)), "#1e4a52", glow="#17808a", nofog=True)
    # the stage around: speaker stacks, floating shards, and a great moth of light at the end
    spk = []
    for side in (-1, 1):
        for k in range(4):
            y = 3000 + k * 9000
            x = side * (4200 + k * 600)
            spk += box(1600, 1400, 2400, at=(x, y, -1200)) + box(1400, 1200, 1600, at=(x, y, 1200))
    s.add("Speakers", spk, "#1c1e30", rough=0.6)
    cones_ = []
    for side in (-1, 1):
        for k in range(4):
            y = 3000 + k * 9000
            x = side * (4200 + k * 600)
            for z in (0, 1900):
                cones_ += xf(prism(10, 380, 60), rx=90, at=(x, y - 710, z))
    s.add("Speaker cones", cones_, "#2a2c44", rough=0.4)
    shards = []
    for k in range(60):
        p = (rr.choice([-1, 1]) * rr.uniform(6000, 30000), rr.uniform(4000, 80000), rr.uniform(-6000, 16000))
        shards += xf(jitter(ico(1.0, 0), 0.25, k), scale=(rr.uniform(300, 1400), rr.uniform(300, 1400), rr.uniform(800, 3000)),
                     rx=rr.uniform(0, 60), rz=rr.uniform(0, 360), at=p)
    s.add("Shards", shards, "#2c2e52", rough=0.3, metal=0.3)
    M = (0, 78000, 9000)
    wings, body_, veins = [], [], []
    for side in (-1, 1):
        up = [(0, 0, 0), (side * 9000, 0, 7000), (side * 16000, 0, 5000), (side * 14000, 0, -1000)]
        lo = [(0, 0, -800), (side * 11000, 0, -2000), (side * 9000, 0, -8000), (side * 2000, 0, -5000)]
        for w in (up, lo):
            tri = polygon([add(M, q) for q in w])
            wings += tri
            for q in w[1:]:
                veins += tube([add(M, (0, -60, 0)), add(M, (q[0] * 0.95, -60, q[2] * 0.95))], 70, n=3)
        veins += tube([add(M, (side * 300, -60, 1200)), add(M, (side * 3500, -60, 6000))], 50, n=3)
    body_ += xf(ico(1.0, 1), scale=(900, 900, 4200), at=add(M, (0, 0, -1800)))
    s.add("Moth wings", wings, "#14162a", rough=0.6)
    s.add("Moth veins", veins, "#1e5a62", glow="#1e9aa4", nofog=True)
    s.add("Moth body", body_, "#1c1e34", rough=0.6)
    s.add("Stars", star_dome(500, 300000, 15, center=(0, -6000, 0), min_elev=-20, max_elev=40, az=(-45, 45), size=(25, 55)),
          "#000000", glow="#b0b8f0", nofog=True, glow_only=True)

    sh = Shot(eye=(0, -4200, 2300), target=(0, 9000, 700), fov=60)
    sh.sky = ("#04050f", "#1c1840", "#04050f")
    sh.sky_intensity = 1.2
    sh.sun = ((0.3, 0.6, 0.75), "#5a6aff", 300.0, 0.03)
    sh.areas = [((0, 600, 60), (2 * Lw, 0, 0), (0, 60, 0), A, 8.0)]
    sh.points = [((-1.5 * Lw, 2600, 500), A, 1.4, 800), ((0.5 * Lw, 4400, 500), A, 1.0, 800), ((-0.5 * Lw, 6000, 500), A, 0.8, 800),
                 ((0, 76000, 9000), A, 8.0, 6000)]
    sh.fog = ("#2a2a5a", 9000, 70000, 0.8, 10)
    sh.exposure = 0.3
    sh.bloom = (0.6, 0.35)
    return s, sh


# ---------------------------------------------------------------- harbor: a strategy map, seen from above

def harbor():
    A = ACCENT["harbor"]
    s = Scene()
    rr = random.Random(121)
    R = 900  # hex radius
    def hexc(i, j):
        return (i * R * 1.5, j * R * math.sqrt(3) + (i % 2) * R * math.sqrt(3) / 2)
    def height(x, y):
        h = 0
        for cx, cy, r, a in ((-2000, 1500, 9000, 1.0), (7000, -4000, 5000, 0.8), (-9000, -6000, 4500, 0.6), (4000, 9000, 4000, 0.55)):
            h += a * max(0, 1 - math.hypot(x - cx, y - cy) / r)
        return h + rr.uniform(-0.08, 0.08)
    sea, sand, grass, hill, peak = [], [], [], [], []
    forest_spots, town_spots = [], []
    for i in range(-11, 12):
        for j in range(-8, 9):
            x, y = hexc(i, j)
            h = height(x, y)
            if h < 0.12:
                sea += prism(6, R - 20, 60, at=(x, y, -60))
                continue
            if h < 0.25:
                lvl, part = 160, sand
            elif h < 0.55:
                lvl, part = 320, grass
                if rr.random() < 0.45:
                    forest_spots.append((x, y, lvl))
                elif rr.random() < 0.5:
                    town_spots.append((x, y, lvl))
            elif h < 0.8:
                lvl, part = 620, hill
            else:
                lvl, part = 1100, peak
            part += prism(6, R - 20, lvl, at=(x, y, -60))
    s.add("Sea", sea, "#1a2650", rough=0.25)
    s.add("Sand", sand, "#5e566e", rough=0.9)
    s.add("Land", grass, "#2e5a5a", rough=0.85)
    s.add("Hills", hill, "#3a4a5e", rough=0.9)
    s.add("Peaks", peak, "#6a6a86", rough=0.85)
    trunks, crowns = [], []
    for x, y, z in forest_spots:
        for m in range(3):
            t, c = tree_pine((x + rr.uniform(-450, 450), y + rr.uniform(-450, 450), z), rr.uniform(700, 1000), 260, int(x + y) + m)
            trunks += t
            crowns += c
    s.add("Trunks", trunks, "#3a2e38", rough=0.9)
    s.add("Forest", crowns, "#24564e", rough=0.85)
    walls, roofs, lit = [], [], []
    for x, y, z in town_spots[:9]:
        for m in range(rr.choice([2, 3])):
            px, py = x + rr.uniform(-400, 400), y + rr.uniform(-400, 400)
            w, d, h = rr.uniform(240, 360), rr.uniform(240, 360), rr.uniform(220, 320)
            walls += box(w, d, h, at=(px, py, z))
            roofs += xf(extrude_yz([(-d / 2 - 30, 0), (d / 2 + 30, 0), (0, 180)], -w / 2 - 30, w / 2 + 30), at=(px, py, z + h))
            lit += box(110, 14, 110, at=(px, py - d / 2 - 8, z + h * 0.4))
            lit += box(14, 110, 110, at=(px - w / 2 - 8, py, z + h * 0.4))
    s.add("Houses", walls, "#6a6680", rough=0.85)
    s.add("Roofs", roofs, "#4a3450", rough=0.8)
    s.add("Windows", lit, "#6a5a2a", glow="#f5c542", nofog=True)
    # the harbour: piers, boats with sails, and the lighthouse on its point
    Hx, Hy = 2200, -3600
    piers = box(2600, 260, 60, at=(Hx, Hy, 20)) + box(260, 1800, 60, at=(Hx + 1100, Hy - 900, 20))
    for k in range(6):
        piers += box(60, 60, 200, at=(Hx - 1100 + k * 450, Hy - 130, -150))
    s.add("Piers", piers, "#4a3a40", rough=0.8)
    hulls, sails = [], []
    for k, (bx, by, rz) in enumerate([(Hx - 600, Hy - 700, 10), (Hx + 600, Hy - 2100, -20), (-6500, -9000, 60), (9000, 1500, -40)]):
        sc_ = 1.0 if k < 2 else 1.4
        hulls += xf(extrude_yz([(-500, 40), (500, 40), (650, 200), (-600, 220)], -160, 160), rz=rz, scale=sc_, at=(bx, by, 0))
        hulls += xf(tube([(0, 0, 200), (0, 0, 1100)], 18, n=3), rz=rz, scale=sc_, at=(bx, by, 0))
        sails += xf(polygon([(0, 30, 300), (0, 30, 1050), (0, 480, 350)]) + polygon([(0, 30, 300), (0, 480, 350), (0, 30, 1050)]),
                    rz=rz, scale=sc_, at=(bx, by, 0))
    s.add("Boats", hulls, "#3a2e3a", rough=0.7)
    s.add("Sails", sails, "#a8a4bc", rough=0.9)
    Lh = (5200, -6200, 160)
    tower = prism(8, 300, 1700, r_top=220, rot=0.4, at=Lh) + prism(8, 300, 60, rot=0.4, at=(Lh[0], Lh[1], Lh[2] + 1700))
    tower += cone(8, 280, 360, rot=0.4, at=(Lh[0], Lh[1], Lh[2] + 2050))
    s.add("Lighthouse", tower, "#8a8498", rough=0.8)
    s.add("Lighthouse stripes", prism(8, 285, 260, r_top=270, rot=0.4, at=(Lh[0], Lh[1], Lh[2] + 600)) +
          prism(8, 255, 260, r_top=240, rot=0.4, at=(Lh[0], Lh[1], Lh[2] + 1200)), "#4a3a5a", rough=0.8)
    lamp_c = (Lh[0], Lh[1], Lh[2] + 1880)
    s.add("Lamp", prism(8, 170, 260, rot=0.4, at=(Lh[0], Lh[1], Lh[2] + 1760)), "#7a6a2a", glow="#ffe08a", nofog=True)
    beam = taper([lamp_c, add(lamp_c, (-9000, -2500, -1100))], 80, 1500, n=8)
    beam = [(a, c, b) for a, b, c in beam]
    s.add("Beam", beam, "#000000", glow="#4a3c14", nofog=True, glow_only=True)
    # the edge of the known map fades into darker water
    s.add("Deep sea", plane(200000, 200000, at=(0, 0, -100)), "#0e1430", rough=0.3)

    sh = Shot(eye=(-21000, -27000, 26000), target=(2200, -3300, 0), fov=0)
    sh.ortho_height = 14500
    sh.sky = ("#05061a", "#141236", "#05061a")
    sh.sky_intensity = 1.6
    sh.sun = ((-0.5, 0.45, 0.75), "#7c80d8", 1200.0, 0.03)
    sh.points = [((Lh[0], Lh[1], Lh[2] + 1880), A, 6.0, 1200), ((Lh[0] - 900, Lh[1] - 300, 500), A, 4.0, 1200),
                 ((Hx, Hy + 300, 900), A, 3.0, 1500)]
    for x, y, z in town_spots[:6:2]:
        sh.points.append(((x, y - 500, z + 500), A, 0.8, 900))
    sh.fog = None
    sh.exposure = 0.5
    sh.vignette = 0.6
    return s, sh


SCENES = {"lunaplays": lunaplays, "kairo_tv": kairo_tv, "mossyboots": mossyboots, "rookplays": rookplays,
          "pixelpasta": pixelpasta, "driftwave": driftwave, "sabbia": sabbia, "nebula_nik": nebula_nik,
          "tinyforge": tinyforge, "emberfox": emberfox, "quietmoth": quietmoth, "harbor": harbor}
