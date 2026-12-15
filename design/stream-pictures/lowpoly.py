"""Low-poly mesh kit for the 3D stream pictures: flat-shaded shapes, grouped into parts (one body and one look
each), written as one GLB that SolidCraft inserts with file.insert_mesh.

Lengths here are millimetres, Z up. glTF counts in metres, so write_glb divides by 1000 and SolidCraft, which
reads glTF metres as millimetres x 1000, gets the same numbers back. Every shape is a list of triangles
[(a, b, c)], each point (x, y, z), counter-clockwise seen from outside; normals are per face (flat shading).
"""
import json
import math
import random
import struct


# ---------------------------------------------------------------- vectors

def add(a, b): return (a[0] + b[0], a[1] + b[1], a[2] + b[2])
def sub(a, b): return (a[0] - b[0], a[1] - b[1], a[2] - b[2])
def mul(a, s): return (a[0] * s, a[1] * s, a[2] * s)
def cross(a, b): return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
def dot(a, b): return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def norm(a):
    l = math.sqrt(dot(a, a)) or 1.0
    return (a[0] / l, a[1] / l, a[2] / l)


def srgb_to_linear(c):
    c = c / 255.0
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def hexrgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


# ---------------------------------------------------------------- transforms

def xf(tris, scale=(1, 1, 1), rz=0.0, rx=0.0, ry=0.0, at=(0, 0, 0)):
    """Scale, then turn about X, Y and Z (degrees), then move: a new list of triangles."""
    if isinstance(scale, (int, float)):
        scale = (scale, scale, scale)
    cz, sz = math.cos(math.radians(rz)), math.sin(math.radians(rz))
    cx, sx = math.cos(math.radians(rx)), math.sin(math.radians(rx))
    cy, sy = math.cos(math.radians(ry)), math.sin(math.radians(ry))

    def f(p):
        x, y, z = p[0] * scale[0], p[1] * scale[1], p[2] * scale[2]
        y, z = y * cx - z * sx, y * sx + z * cx
        x, z = x * cy + z * sy, -x * sy + z * cy
        x, y = x * cz - y * sz, x * sz + y * cz
        return (x + at[0], y + at[1], z + at[2])

    flip = scale[0] * scale[1] * scale[2] < 0
    out = []
    for t in tris:
        a, b, c = f(t[0]), f(t[1]), f(t[2])
        out.append((a, c, b) if flip else (a, b, c))
    return out


def jitter(tris, amount, seed, keep_bottom=None):
    """Moves every shared corner by the same random offset, so faces stay joined but the shape gets uneven."""
    r = random.Random(seed)
    moved = {}

    def j(p):
        k = (round(p[0], 4), round(p[1], 4), round(p[2], 4))
        if k not in moved:
            if keep_bottom is not None and p[2] <= keep_bottom + 1e-6:
                moved[k] = (p[0] + r.uniform(-amount, amount), p[1] + r.uniform(-amount, amount), p[2])
            else:
                moved[k] = (p[0] + r.uniform(-amount, amount), p[1] + r.uniform(-amount, amount), p[2] + r.uniform(-amount, amount))
        return moved[k]

    return [(j(a), j(b), j(c)) for a, b, c in tris]


# ---------------------------------------------------------------- shapes

def quad(a, b, c, d):
    return [(a, b, c), (a, c, d)]


def box(sx, sy, sz, at=(0, 0, 0), base=True):
    """A box sx * sy * sz; with base, `at` is the middle of its bottom face, else its centre."""
    x0, x1 = -sx / 2, sx / 2
    y0, y1 = -sy / 2, sy / 2
    z0, z1 = (0, sz) if base else (-sz / 2, sz / 2)
    p = [(x, y, z) for z in (z0, z1) for y in (y0, y1) for x in (x0, x1)]
    # p index: x + 2y + 4z
    f = [(0, 2, 3, 1), (4, 5, 7, 6), (0, 1, 5, 4), (2, 6, 7, 3), (0, 4, 6, 2), (1, 3, 7, 5)]
    tris = []
    for a, b, c, d in f:
        tris += quad(p[a], p[b], p[c], p[d])
    return xf(tris, at=at)


def prism(n, r, h, at=(0, 0, 0), r_top=None, rot=0.0, cap_top=True, cap_bottom=True):
    """An n-sided prism or frustum standing on `at`."""
    rt = r if r_top is None else r_top
    ring0 = [(r * math.cos(rot + 2 * math.pi * i / n), r * math.sin(rot + 2 * math.pi * i / n), 0) for i in range(n)]
    ring1 = [(rt * math.cos(rot + 2 * math.pi * i / n), rt * math.sin(rot + 2 * math.pi * i / n), h) for i in range(n)]
    tris = []
    for i in range(n):
        j = (i + 1) % n
        if rt > 1e-9:
            tris += quad(ring0[i], ring0[j], ring1[j], ring1[i])
        else:
            tris.append((ring0[i], ring0[j], (0, 0, h)))
    if cap_bottom:
        for i in range(1, n - 1):
            tris.append((ring0[0], ring0[i + 1], ring0[i]))
    if cap_top and rt > 1e-9:
        for i in range(1, n - 1):
            tris.append((ring1[0], ring1[i], ring1[i + 1]))
    return xf(tris, at=at)


def cone(n, r, h, at=(0, 0, 0), rot=0.0):
    return prism(n, r, h, at=at, r_top=0, rot=rot)


def ico(r=1.0, sub_div=0, at=(0, 0, 0)):
    t = (1 + 5 ** 0.5) / 2
    v = [(-1, t, 0), (1, t, 0), (-1, -t, 0), (1, -t, 0), (0, -1, t), (0, 1, t), (0, -1, -t), (0, 1, -t),
         (t, 0, -1), (t, 0, 1), (-t, 0, -1), (-t, 0, 1)]
    v = [norm(p) for p in v]
    f = [(0, 11, 5), (0, 5, 1), (0, 1, 7), (0, 7, 10), (0, 10, 11), (1, 5, 9), (5, 11, 4), (11, 10, 2), (10, 7, 6),
         (7, 1, 8), (3, 9, 4), (3, 4, 2), (3, 2, 6), (3, 6, 8), (3, 8, 9), (4, 9, 5), (2, 4, 11), (6, 2, 10),
         (8, 6, 7), (9, 8, 1)]
    tris = [(v[a], v[b], v[c]) for a, b, c in f]
    for _ in range(sub_div):
        nt = []
        for a, b, c in tris:
            ab, bc, ca = norm(mul(add(a, b), .5)), norm(mul(add(b, c), .5)), norm(mul(add(c, a), .5))
            nt += [(a, ab, ca), (b, bc, ab), (c, ca, bc), (ab, bc, ca)]
        tris = nt
    return xf(tris, scale=r, at=at)


def rock(r, seed, at=(0, 0, 0), squash=0.6, rough=0.25, sub_div=1):
    """An uneven, faceted stone sitting on the ground."""
    t = jitter(ico(1.0, sub_div), rough, seed)
    t = xf(t, scale=(r, r * random.Random(seed).uniform(0.7, 1.1), r * squash), rz=random.Random(seed + 1).uniform(0, 360))
    return xf(t, at=(at[0], at[1], at[2] + r * squash * 0.55))


def plane(sx, sy, at=(0, 0, 0), nx=1, ny=1, jitter_z=0.0, seed=0):
    """A ground grid, made of triangles; jitter_z lifts its inner corners at random for an uneven ground."""
    r = random.Random(seed)
    zs = {}
    for i in range(nx + 1):
        for j in range(ny + 1):
            inner = 0 < i < nx and 0 < j < ny
            zs[i, j] = r.uniform(-jitter_z, jitter_z) if inner and jitter_z else 0.0
    pts = {(i, j): (-sx / 2 + sx * i / nx + (r.uniform(-.3, .3) * sx / nx if 0 < i < nx else 0),
                    -sy / 2 + sy * j / ny + (r.uniform(-.3, .3) * sy / ny if 0 < j < ny else 0), zs[i, j])
           for i in range(nx + 1) for j in range(ny + 1)}
    tris = []
    for i in range(nx):
        for j in range(ny):
            a, b, c, d = pts[i, j], pts[i + 1, j], pts[i + 1, j + 1], pts[i, j + 1]
            if (i + j) % 2:
                tris += [(a, b, c), (a, c, d)]
            else:
                tris += [(a, b, d), (b, c, d)]
    return xf(tris, at=at)


def tube(path, r, n=5, closed=False):
    """A thin n-sided tube along a list of points (cables, rails, light trails)."""
    tris = []
    rings = []
    for k, p in enumerate(path):
        q0 = path[max(k - 1, 0)]
        q1 = path[min(k + 1, len(path) - 1)]
        d = norm(sub(q1, q0))
        up = (0, 0, 1) if abs(d[2]) < 0.9 else (1, 0, 0)
        u = norm(cross(d, up))
        v = norm(cross(u, d))
        rings.append([add(p, add(mul(u, r * math.cos(2 * math.pi * i / n)), mul(v, r * math.sin(2 * math.pi * i / n)))) for i in range(n)])
    for k in range(len(rings) - 1):
        for i in range(n):
            j = (i + 1) % n
            tris += quad(rings[k][i], rings[k + 1][i], rings[k + 1][j], rings[k][j])
    return tris


def ribbon(path, width, normal=(0, 0, 1)):
    """A flat strip along a path, lying across `normal` (road markings, light trails)."""
    tris = []
    edges = []
    for k, p in enumerate(path):
        q0 = path[max(k - 1, 0)]
        q1 = path[min(k + 1, len(path) - 1)]
        d = norm(sub(q1, q0))
        s = norm(cross(normal, d))
        edges.append((add(p, mul(s, width / 2)), sub(p, mul(s, width / 2))))
    for k in range(len(edges) - 1):
        a, b = edges[k]
        c, d = edges[k + 1]
        tris += quad(b, d, c, a)
    return tris


# ---------------------------------------------------------------- scene and GLB

class Scene:
    def __init__(self):
        self.parts = {}   # name -> {"tris": [], "color": hex, "rough": r, "metal": m}

    def add(self, name, tris, color, rough=0.8, metal=0.0, glow=None, nofog=False, glow_only=False):
        """Adds triangles to the part `name` (one body, one look). glow: the colour it shines in the glow pass;
        glow_only: left out of the main pass (stars, sparks)."""
        p = self.parts.setdefault(name, {"tris": [], "color": color, "rough": rough, "metal": metal,
                                         "glow": glow, "nofog": nofog, "glow_only": glow_only})
        p["tris"] += tris
        return p

    def count(self):
        return sum(len(p["tris"]) for p in self.parts.values())

    def write_glb(self, path):
        """One node and mesh per part, flat normals, positions in metres (mm / 1000)."""
        binary = bytearray()
        accessors, views, meshes, nodes, materials = [], [], [], [], []
        for idx, (name, p) in enumerate(self.parts.items()):
            pos, nrm = [], []
            lo, hi = [1e30] * 3, [-1e30] * 3
            for a, b, c in p["tris"]:
                n = norm(cross(sub(b, a), sub(c, a)))
                for q in (a, b, c):
                    m = tuple(x / 1000.0 for x in q)
                    pos.extend(m)
                    nrm.extend(n)
                    lo = [min(lo[i], m[i]) for i in range(3)]
                    hi = [max(hi[i], m[i]) for i in range(3)]
            count = len(pos) // 3
            for data, kind in ((pos, "pos"), (nrm, "nrm")):
                off = len(binary)
                binary += struct.pack("<%df" % len(data), *data)
                views.append({"buffer": 0, "byteOffset": off, "byteLength": len(data) * 4, "target": 34962})
                acc = {"bufferView": len(views) - 1, "componentType": 5126, "count": count, "type": "VEC3"}
                if kind == "pos":
                    acc["min"], acc["max"] = lo, hi
                accessors.append(acc)
            r, g, b = (srgb_to_linear(c) for c in hexrgb(p["color"]))
            materials.append({"name": name, "pbrMetallicRoughness": {"baseColorFactor": [r, g, b, 1.0],
                              "metallicFactor": p["metal"], "roughnessFactor": p["rough"]}})
            meshes.append({"name": name, "primitives": [{"attributes": {"POSITION": len(accessors) - 2,
                           "NORMAL": len(accessors) - 1}, "material": idx}]})
            nodes.append({"name": name, "mesh": idx})
        gltf = {"asset": {"version": "2.0", "generator": "xtra-tv lowpoly.py"}, "scene": 0,
                "scenes": [{"nodes": list(range(len(nodes)))}], "nodes": nodes, "meshes": meshes,
                "materials": materials, "accessors": accessors, "bufferViews": views,
                "buffers": [{"byteLength": len(binary)}]}
        js = json.dumps(gltf, separators=(",", ":")).encode()
        js += b" " * ((4 - len(js) % 4) % 4)
        binary += b"\0" * ((4 - len(binary) % 4) % 4)
        total = 12 + 8 + len(js) + 8 + len(binary)
        with open(path, "wb") as f:
            f.write(struct.pack("<III", 0x46546C67, 2, total))
            f.write(struct.pack("<II", len(js), 0x4E4F534A) + js)
            f.write(struct.pack("<II", len(binary), 0x004E4942) + bytes(binary))


# ---------------------------------------------------------------- props shared by the scenes

def tree_pine(at, h, r, seed, tiers=3, sides=7):
    """Trunk and crown of a stylised pine: stacked, slightly uneven cones."""
    rr = random.Random(seed)
    trunk = prism(5, r * 0.16, h * 0.3, at=at, rot=rr.uniform(0, 6))
    crown = []
    for k in range(tiers):
        f = k / tiers
        base_z = h * (0.18 + 0.27 * k)
        cr = r * (1.0 - 0.25 * k) * rr.uniform(0.9, 1.08)
        ch = h * (0.5 - 0.06 * k)
        crown += cone(sides, cr, ch, at=(at[0], at[1], at[2] + base_z), rot=rr.uniform(0, 6))
    return trunk, jitter(crown, r * 0.06, seed)


def tree_round(at, h, r, seed):
    """A broad-leaved tree: a short trunk and a faceted blob of a crown."""
    rr = random.Random(seed)
    trunk = prism(5, r * 0.14, h * 0.55, at=at, r_top=r * 0.1, rot=rr.uniform(0, 6))
    crown = jitter(ico(1.0, 1), 0.18, seed)
    crown = xf(crown, scale=(r, r * rr.uniform(0.85, 1.05), r * 0.85), rz=rr.uniform(0, 360),
               at=(at[0], at[1], at[2] + h * 0.55 + r * 0.55))
    return trunk, crown


def bush(at, r, seed):
    t = jitter(ico(1.0, 0), 0.2, seed)
    return xf(t, scale=(r, r, r * 0.7), rz=random.Random(seed).uniform(0, 360), at=(at[0], at[1], at[2] + r * 0.45))


def star_dome(n, radius, seed, center=(0, 0, 0), min_elev=8, max_elev=80, size=(30, 70), az=(0, 360)):
    """Tiny flat diamonds facing the centre, scattered over a dome: stars for the glow pass."""
    r = random.Random(seed)
    tris = []
    for _ in range(n):
        a = math.radians(r.uniform(*az))
        e = math.radians(r.uniform(min_elev, max_elev))
        p = (center[0] + radius * math.cos(e) * math.sin(a), center[1] + radius * math.cos(e) * math.cos(a),
             center[2] + radius * math.sin(e))
        d = norm(sub(center, p))
        u = norm(cross(d, (0, 0, 1)))
        v = norm(cross(u, d))
        s = r.uniform(*size) * (radius / 100000) * (1 if r.random() > 0.08 else 2.2)
        a1, a2, a3, a4 = add(p, mul(u, s)), add(p, mul(v, s)), add(p, mul(u, -s)), add(p, mul(v, -s))
        tris += [(a1, a2, a3), (a1, a3, a4), (a1, a3, a2), (a1, a4, a3)]
    return tris


def mountains(n, dist, width, height, seed, at=(0, 0, 0), facing=0.0):
    """A ridge of faceted peaks, standing at `dist` in front of `at` along the `facing` direction (degrees)."""
    r = random.Random(seed)
    tris = []
    for i in range(n):
        x = -width / 2 + width * (i + r.uniform(0.1, 0.9)) / n
        hh = height * r.uniform(0.55, 1.0)
        rad = hh * r.uniform(1.1, 1.7)
        m = jitter(cone(r.choice([5, 6, 7]), rad, hh, rot=r.uniform(0, 6)), rad * 0.08, seed * 31 + i, keep_bottom=0)
        tris += xf(m, at=(x, dist + r.uniform(-0.1, 0.1) * dist, -hh * 0.05))
    return xf(tris, rz=-facing, at=at)


def humanoid(at, rz=0.0, s=1.0, arm_l=(-10, 0), arm_r=(-10, 0), stride=0.0, seed=1):
    """A simple low-poly person ~1.75 m tall, facing +Y before the turn `rz` (degrees).
    arm_*: (swing forward in degrees, spread sideways in degrees). Returns parts: skin, top, legs, boots."""
    parts = {"skin": [], "top": [], "legs": [], "boots": []}
    def limb(length, r0, r1, sides=5):
        return prism(sides, r0, length, r_top=r1, rot=math.pi / sides)
    for side, sw in ((-1, stride), (1, -stride)):
        leg = xf(limb(820, 95, 80), rx=180 + sw, at=(side * 110, 0, 860))
        parts["legs"] += leg
        boot = xf(box(150, 230, 120), rx=sw, at=(side * 110, 30 + math.sin(math.radians(sw)) * 800, 0))
        parts["boots"] += boot
    torso = xf(prism(6, 230, 560, r_top=270, rot=math.pi / 6), scale=(1, 0.7, 1), at=(0, 0, 840))
    parts["top"] += torso
    parts["top"] += xf(prism(6, 270, 60, r_top=200, rot=math.pi / 6), scale=(1, 0.7, 1), at=(0, 0, 1400))
    for side, (swing, spread) in ((-1, arm_l), (1, arm_r)):
        arm = xf(limb(560, 75, 62), rx=180 + swing, ry=-side * spread, at=(side * 300, 0, 1390))
        parts["top"] += arm
        ang = math.radians(swing)
        sp = math.radians(spread)
        hx = side * 300 + side * math.sin(sp) * 590 * math.cos(ang)
        hy = math.sin(ang) * 590
        hz = 1390 - math.cos(ang) * 590 * math.cos(sp)
        parts["skin"] += ico(70, 0, at=(hx, hy, hz))
    parts["skin"] += prism(6, 70, 90, at=(0, 0, 1440))
    parts["skin"] += xf(ico(1.0, 0), scale=(150, 140, 170), at=(0, 8, 1640))
    out = {}
    for k, v in parts.items():
        out[k] = xf(v, scale=s, rz=rz, at=at)
    return out


def plant(at, r, seed, leaves=6, lift=0.55):
    """A leafy crop: a rosette of folded blades around a small heart."""
    rr = random.Random(seed)
    tris = []
    for k in range(leaves):
        a = 360 * k / leaves + rr.uniform(-15, 15)
        L = r * rr.uniform(0.8, 1.1)
        w = L * 0.32
        h = L * lift * rr.uniform(0.8, 1.2)
        base, tip = (0, 0, 0), (0, L, h)
        ml, mr = (-w, L * 0.45, h * 0.62), (w, L * 0.45, h * 0.62)
        mid = (0, L * 0.45, h * 0.45)
        blade = [(base, mr, mid), (mid, mr, tip), (base, mid, ml), (mid, tip, ml)]
        tris += xf(blade, rz=a)
    tris += xf(ico(1.0, 0), scale=(r * 0.3, r * 0.3, r * 0.35), at=(0, 0, r * 0.18))
    return xf(tris, at=at)


def extrude_yz(profile, x0, x1):
    """A convex profile in the YZ plane [(y, z)], counter-clockwise seen from +X, pushed from x0 to x1."""
    n = len(profile)
    a = [(x0, y, z) for y, z in profile]
    b = [(x1, y, z) for y, z in profile]
    tris = []
    for i in range(1, n - 1):
        tris.append((b[0], b[i], b[i + 1]))
        tris.append((a[0], a[i + 1], a[i]))
    for i in range(n):
        j = (i + 1) % n
        tris += quad(a[i], a[j], b[j], b[i])
    return tris


def hull(bottom, top):
    """A closed solid between two rings of corners (same count, counter-clockwise from above)."""
    n = len(bottom)
    tris = []
    for i in range(n):
        j = (i + 1) % n
        tris += quad(bottom[i], bottom[j], top[j], top[i])
    for i in range(1, n - 1):
        tris.append((bottom[0], bottom[i + 1], bottom[i]))
        tris.append((top[0], top[i], top[i + 1]))
    return tris


def car(at=(0, 0, 0), rz=0.0, s=1.0):
    """An original low-poly sports car, facing +Y. Parts: body, glass, wheels, tail (the light bar)."""
    body = extrude_yz([(-2250, 280), (2250, 280), (2330, 480), (1900, 640), (-2150, 760), (-2300, 560)], -960, 960)
    body += hull([(-990, -2150, 300), (990, -2150, 300), (990, 1500, 300), (-990, 1500, 300)],
                 [(-990, -2150, 600), (990, -2150, 600), (990, 1500, 560), (-990, 1500, 560)])
    glass = hull([(-820, -1650, 740), (820, -1650, 740), (820, 900, 680), (-820, 900, 680)],
                 [(-620, -1150, 1060), (620, -1150, 1060), (620, -200, 1070), (-620, -200, 1070)])
    body += box(1700, 260, 40, at=(0, -2080, 1060))
    body += box(60, 120, 240, at=(-650, -2050, 820)) + box(60, 120, 240, at=(650, -2050, 820))
    body += box(2000, 600, 80, at=(0, 1900, 250))
    wheels = []
    for x in (-960, 960):
        for y in (-1450, 1450):
            wheels += xf(prism(8, 340, 260, rot=math.pi / 8), ry=90, at=(x - 130, y, 340))
    tail = box(1760, 40, 60, at=(0, -2305, 600)) + box(300, 40, 130, at=(-780, -2305, 560)) + \
        box(300, 40, 130, at=(780, -2305, 560))
    body += box(1500, 120, 180, at=(0, -2240, 300))
    for x in (-1000, 1000):
        body += xf(box(180, 1100, 380), at=(x, -1450, 300)) + xf(box(180, 1000, 360), at=(x, 1400, 300))
    parts = {"body": body, "glass": glass, "wheels": wheels, "tail": tail}
    return {k: xf(v, scale=s, rz=rz, at=at) for k, v in parts.items()}


def taper(path, r0, r1, n=6):
    """A tube along `path` whose radius goes from r0 to r1, closed with a point at the end (horns, claws)."""
    rings = []
    m = len(path)
    for k, p in enumerate(path):
        q0, q1 = path[max(k - 1, 0)], path[min(k + 1, m - 1)]
        d = norm(sub(q1, q0))
        up = (0, 0, 1) if abs(d[2]) < 0.9 else (1, 0, 0)
        u = norm(cross(d, up))
        v = norm(cross(u, d))
        r = r0 + (r1 - r0) * k / (m - 1)
        rings.append([add(p, add(mul(u, r * math.cos(2 * math.pi * i / n)), mul(v, r * math.sin(2 * math.pi * i / n))))
                      for i in range(n)])
    tris = []
    for k in range(m - 2):
        for i in range(n):
            j = (i + 1) % n
            tris += quad(rings[k][i], rings[k + 1][i], rings[k + 1][j], rings[k][j])
    tip = path[-1]
    for i in range(n):
        j = (i + 1) % n
        tris.append((rings[m - 2][i], tip, rings[m - 2][j]))
    for i in range(1, n - 1):
        tris.append((rings[0][0], rings[0][i + 1], rings[0][i]))
    return tris


def embers(n, center, spread, height, seed, size=(25, 60)):
    """Little floating diamonds: sparks and embers for the glow pass."""
    r = random.Random(seed)
    tris = []
    for _ in range(n):
        a = r.uniform(0, 2 * math.pi)
        d = spread * math.sqrt(r.random())
        p = (center[0] + d * math.cos(a), center[1] + d * math.sin(a), center[2] + height * r.random() ** 1.4)
        s = r.uniform(*size)
        o = xf(ico(1.0, 0), scale=(s, s, s * 1.8), rx=r.uniform(0, 90), rz=r.uniform(0, 360), at=p)
        tris += o
    return tris
