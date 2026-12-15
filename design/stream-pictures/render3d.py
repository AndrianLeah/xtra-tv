"""From a low-poly Scene to the finished picture, through SolidCraft's GPU path tracer.

Each picture is two renders of the same meshes and camera, each saved as a SolidCraft design with its render setup
(<name>.sc and <name>-glow.sc, next to this file):
  - main: the scene lit by its moon (a soft sun), sky, ambient and the accent lights (at most 4 area and 8 point
    lights, SolidCraft's GPU limits), with aerial perspective baked into the colours of far triangles;
  - glow: the same geometry with every surface black except the ones that shine (lanterns, screens, neon, embers,
    stars), lit by a flat white environment, so it is a mask of what emits light, hidden where something stands
    in front of it. SolidCraft's GPU tracer has no emissive surfaces, so this pass stands in for them.
PhotoCraft adds the two passes up, blurs the glow into a bloom and darkens the corners (photocraft.py).

    sources = render3d.passes(scene, shot, "lunaplays", work_dir, design_dir)
    pngs, seconds = render3d.render(sources, "lunaplays", raw_dir)
"""
import json
import math
import os
import subprocess
import time

from lowpoly import Scene, hexrgb, srgb_to_linear, sub, add, mul, norm

SOLIDCRAFT = r"C:\Program Files\SolidCraft\solidcraft-cli.exe"


def lin(h, k=1.0):
    return [srgb_to_linear(c) * k for c in hexrgb(h)]


def camera(eye, target, fov_deg, ortho_height=None):
    """SolidCraft's orbit camera from an eye and a target; fov 0 is orthographic, ortho_height its visible height."""
    d = sub(target, eye)
    horiz = math.hypot(d[0], d[1])
    dist = math.sqrt(d[0] ** 2 + d[1] ** 2 + d[2] ** 2)
    if fov_deg == 0 and ortho_height:
        dist = ortho_height / 0.8
    return {"target": list(target), "yaw": math.atan2(d[0], d[1]), "pitch": math.atan2(-d[2], horiz),
            "distance": dist, "fov": math.radians(fov_deg), "up": "z", "roll": 0.0}


class Shot:
    """Everything a picture needs besides its meshes."""

    def __init__(self, eye, target, fov=40):
        self.eye, self.target, self.fov = eye, target, fov
        self.ortho_height = None
        self.sky = ("#05060f", "#1a1440", "#05060f")  # zenith, horizon, ground (sRGB)
        self.sky_intensity = 1.0
        self.ambient = "#000000"
        self.ambient_k = 0.0
        self.sun = None          # (direction towards the moon, colour, strength, angular radius rad)
        self.areas = []          # (center, u half-edge, v half-edge, colour, strength)
        self.points = []         # (position, colour, strength, reference distance)
        self.spots = []          # (position, aim, colour, strength, ref, inner, outer)
        self.exposure = 0.0
        self.fog = None          # (colour, near, far, max amount, bands)
        self.volume = None       # (extinction per mm, albedo hex, anisotropy, min, max)
        # the 2D layers' strengths, used when the picture's .pcraft is made; after that the file holds them
        self.glow_gain = 2.4     # how much the glow pass adds
        self.bloom = (0.55, 0.35)  # strength of the wide and the tight blur of the glow
        self.vignette = 0.45
        self.background = "#000000"

    def lighting(self):
        pts = [{"color": lin(c), "intensity": k, "minimum_distance_mm": 50.0, "position_mm": list(p),
                "reference_distance_mm": float(ref)} for p, c, k, ref in self.points]
        for p, aim, c, k, ref, inner, outer in self.spots:
            pts.append({"color": lin(c), "intensity": k, "minimum_distance_mm": 50.0, "position_mm": list(p),
                        "reference_distance_mm": float(ref),
                        "cone": {"emitted_axis": list(norm(sub(aim, p))), "inner_half_angle_radians": inner,
                                 "outer_half_angle_radians": outer}})
        assert len(pts) <= 8 and len(self.areas) <= 4, "SolidCraft's GPU takes 8 point/spot and 4 area lights"
        sun = None
        if self.sun:
            d, c, k, ang = self.sun
            sun = {"direction": list(norm(d)), "angular_radius_rad": ang, "radiance": lin(c, k)}
        return {"area_lights": [{"center": list(cn), "u": list(u), "v": list(v), "radiance": lin(c, k)}
                                for cn, u, v, c, k in self.areas],
                "directional_lights": [], "punctual_lights": pts,
                "environment": lin(self.ambient, self.ambient_k), "sun": sun}


def bake_fog(scene, shot):
    """Aerial perspective: each far triangle's colour moves towards the fog colour, in bands (one body per band)."""
    if not shot.fog:
        return scene
    fc, near, far, top, bands = shot.fog
    out = Scene()
    for name, p in scene.parts.items():
        if p.get("glow_only"):
            continue
        if p.get("nofog"):
            out.parts[name] = p
            continue
        groups = {}
        for t in p["tris"]:
            c = mul(add(add(t[0], t[1]), t[2]), 1 / 3)
            d = math.sqrt(sum((c[i] - shot.eye[i]) ** 2 for i in range(3)))
            f = max(0.0, min(1.0, (d - near) / (far - near)))
            b = round(f * bands)
            groups.setdefault(b, []).append(t)
        for b, tris in sorted(groups.items()):
            f = top * (b / bands) ** 1.2
            a, z = hexrgb(p["color"]), hexrgb(fc)
            col = "#%02x%02x%02x" % tuple(round(a[i] + (z[i] - a[i]) * f) for i in range(3))
            q = dict(p, tris=tris, color=col)
            out.parts[name if b == 0 else "%s fog %d" % (name, b)] = q
    return out


def glow_scene(scene):
    """The glow pass: shining parts in their glow colour, everything else black."""
    out = Scene()
    for name, p in scene.parts.items():
        g = p.get("glow")
        out.parts[name] = dict(p, color=g if g else "#000000", rough=1.0, metal=0.0)
    return out


def matte_looks(scene):
    """appearance.assign steps that give every body of the glow pass its colour with no specular sheen
    (index of refraction 1), so black stays black under the white light of that pass."""
    groups = {}
    for name, p in scene.parts.items():
        groups.setdefault(p["color"], []).append(name)
    return [{"command": "appearance.assign", "params": {"bodies": names, "color": c,
             "pbr": {"metallic": 0.0, "roughness": 1.0, "dielectric_ior": 1.0}}} for c, names in groups.items()]


def script(glb, setup_name, shot, width, height, samples, glow=False, seed=7, looks=()):
    if glow:
        options = {"samples": max(16, samples // 4), "max_depth": 1, "denoise": True, "tone_map": "reinhard",
                   "seed": seed,
                   "lighting": {"area_lights": [], "directional_lights": [], "punctual_lights": [],
                                "environment": [0.3, 0.3, 0.3], "sun": None}}
        background = [0, 0, 0]
    else:
        z, h, g = (lin(c) for c in shot.sky)
        options = {"samples": samples, "max_depth": 6, "tone_map": "aces_fitted", "seed": seed,
                   "denoise": shot.volume is None, "clamp_indirect": 4.0,
                   "environment": {"kind": "sky", "gradient": {"zenith": z, "horizon": h, "ground": g},
                                   "intensity": shot.sky_intensity},
                   "lighting": shot.lighting()}
        if shot.volume:
            ext, alb, aniso, lo, hi = shot.volume
            options["volume"] = {"min_mm": list(lo), "max_mm": list(hi), "extinction_per_mm": ext,
                                 "scattering_albedo": lin(alb), "anisotropy": aniso}
        background = list(hexrgb(shot.background))
    return {"commands": [
        {"command": "file.insert_mesh", "params": {"path": glb.replace("\\", "/"), "up": "z"}},
    ] + list(looks) + [
        {"command": "render.settings.set", "params": {"name": setup_name, "set": {
            "camera": camera(shot.eye, shot.target, shot.fov, shot.ortho_height), "width": width, "height": height,
            "background": background, "exposure_ev": 0.0 if glow else shot.exposure,
            "job": {"method": "gpu_path", "options": options}}}},
    ]}


def solidcraft(*args):
    r = subprocess.run([SOLIDCRAFT, *args], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if r.returncode != 0:
        raise RuntimeError("solidcraft-cli %s failed:\n%s" % (" ".join(args[:2]), (r.stderr or r.stdout)[-2000:]))
    return r


def run(source, setup, out_png):
    """Renders a design (.sc) or a command script with its saved setup; returns the seconds it took."""
    t = time.time()
    solidcraft("render", source, "--setup", setup, "--out", out_png, "--overwrite", "--timeout", "3600")
    if not os.path.exists(out_png):
        raise RuntimeError("no picture from " + source)
    return time.time() - t


def passes(scene, shot, name, work_dir, design_dir=None, width=1920, height=1080, samples=384):
    """Writes the meshes and scripts of both passes into work_dir. With design_dir, also saves them there as
    SolidCraft designs, <name>.sc (setup "main") and <name>-glow.sc (setup "glow"), and returns those; else the
    scripts (previews)."""
    os.makedirs(work_dir, exist_ok=True)
    sources = {}
    for kind, sc, glow in (("main", bake_fog(scene, shot), False), ("glow", glow_scene(scene), True)):
        glb = os.path.join(work_dir, "%s-%s.glb" % (name, kind))
        sc.write_glb(glb)
        js = os.path.join(work_dir, "%s-%s.json" % (name, kind))
        with open(js, "w", encoding="utf-8") as f:
            json.dump(script(os.path.abspath(glb), kind, shot, width, height, samples, glow,
                             looks=matte_looks(sc) if glow else ()), f, indent=1)
        sources[kind] = js
        if design_dir:
            design = os.path.join(design_dir, name + (".sc" if kind == "main" else "-glow.sc"))
            solidcraft("run", js, "--save", design, "--quiet")
            sources[kind] = design
    return sources


def render(sources, name, out_dir):
    """Renders both passes into out_dir as <name>-main.png and <name>-glow.png; returns them and the seconds."""
    os.makedirs(out_dir, exist_ok=True)
    times, pngs = {}, {}
    for kind in ("main", "glow"):
        pngs[kind] = os.path.join(out_dir, "%s-%s.png" % (name, kind))
        times[kind] = run(sources[kind], kind, pngs[kind])
    return pngs, times
