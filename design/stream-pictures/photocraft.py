"""The 2D step, in PhotoCraft: each picture is a layered <name>.pcraft next to this file, and its images are exported
from it. Layers, bottom to top:

    Render                 the main pass, a smart object
    Glow                   the glow pass, a smart object, Linear Dodge (Add)
      Glow strength        Levels clipped to it, input white 255 / gain: the glow adds gain x its brightness
    Bloom wide             another instance of the glow, Gaussian Blur 60 px as a smart filter, Screen
      Bloom wide strength  Levels clipped to it, the same way
    Bloom tight            another instance, Gaussian Blur 14 px, Screen
      Bloom tight strength
    Vignette               a radial mask, Multiply, its opacity the strength
    Retouch                where a picture needs it, a group of adjustment layers made by hand in the file

Render and the three glow layers are two smart objects (the glow's three instances share one), so a new render
replaces them and every layer above stays. The strengths start from the scene's Shot (glow_gain, bloom, vignette)
when a file is made; after that the file holds them. photocraft-cli runs it all headlessly, in its own process.
"""
import math
import os
import subprocess

from PIL import Image

PHOTOCRAFT = r"C:\Program Files\PhotoCraft\photocraft-cli.exe"
W, H = 1920, 1080
BLOOM = 2.2 * 2.4  # a bloom's strength is this times the shot's bloom value


def photocraft(*args):
    r = subprocess.run([PHOTOCRAFT, *args], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if r.returncode != 0:
        raise RuntimeError("photocraft-cli %s failed:\n%s" % (args[0], (r.stderr or r.stdout)[-2000:]))
    return r


def steps(*pairs):
    """[(command, params JSON)] as photocraft-cli run arguments."""
    out = []
    for cmd, params in pairs:
        out += ["--cmd", cmd, "--params", params]
    return out


def vignette_mask(path, width=W, height=H):
    """White in the middle, black at the edges of an ellipse: multiplied at an opacity, it darkens the corners."""
    mask = Image.new("L", (64, 36))
    for y in range(36):
        for x in range(64):
            dx, dy = (x - 31.5) / 32, (y - 17.5) / 18
            d = min(1.0, math.sqrt(dx * dx * 0.8 + dy * dy))
            mask.putpixel((x, y), int(255 * (1 - max(0.0, d - 0.35) / 0.65)))
    mask.resize((width, height), Image.BICUBIC).convert("RGB").save(path)


def level(gain):
    return "%.2f" % min(255.0, max(2.0, 255.0 / gain))


def make(pcraft, main_png, glow_png, shot, tmp_dir):
    """A new layered file from the two passes."""
    w, h = Image.open(main_png).size
    vig = os.path.join(tmp_dir, "vignette.png")
    vignette_mask(vig, w, h)
    q = lambda p: os.path.abspath(p).replace("\\", "/")
    wide, tight = shot.bloom
    s = w / W
    args = ["run", "--new", '{"width":%d,"height":%d,"mode":"rgb","depth":8,"background":"black","name":"%s"}'
            % (w, h, os.path.splitext(os.path.basename(pcraft))[0])]
    args += steps(
        ("file.placeEmbedded", '{"path":"%s","smartObject":true,"fit":false}' % q(main_png)),
        ("layer.setProps", '{"name":"Render"}'),
        ("file.placeEmbedded", '{"path":"%s","smartObject":true,"fit":false}' % q(glow_png)),
        ("layer.setProps", '{"name":"Glow","blend":"Linear Dodge (Add)"}'),
        ("layer.duplicate", '{"name":"Bloom tight"}'),
        ("layer.setProps", '{"blend":"Screen"}'),
        ("filter.blur.gaussianBlur", '{"radius":%.2f}' % (14 * s)),
        ("layer.select", '{"name":"Glow"}'),
        ("layer.duplicate", '{"name":"Bloom wide"}'),
        ("layer.setProps", '{"blend":"Screen"}'),
        ("filter.blur.gaussianBlur", '{"radius":%.2f}' % (60 * s)),
        ("layer.select", '{"name":"Glow"}'),
        ("layer.newAdjustmentLayer.levels", '{"inWhite":%s,"name":"Glow strength","clipToPrevious":true}'
         % level(shot.glow_gain)),
        ("layer.select", '{"name":"Bloom wide"}'),
        ("layer.newAdjustmentLayer.levels", '{"inWhite":%s,"name":"Bloom wide strength","clipToPrevious":true}'
         % level(wide * BLOOM)),
        ("layer.select", '{"name":"Bloom tight"}'),
        ("layer.newAdjustmentLayer.levels", '{"inWhite":%s,"name":"Bloom tight strength","clipToPrevious":true}'
         % level(tight * BLOOM)),
        ("file.placeEmbedded", '{"path":"%s","smartObject":false,"fit":false}' % q(vig)),
        ("layer.setProps", '{"name":"Vignette","blend":"Multiply","opacity":%.2f,"clipped":false}' % shot.vignette),
    )
    photocraft(*args, "--out", pcraft)
    os.remove(vig)


def replace(pcraft, main_png, glow_png):
    """Puts new passes into an existing file; everything above them stays."""
    q = lambda p: os.path.abspath(p).replace("\\", "/")
    photocraft("run", pcraft, *steps(
        ("layer.select", '{"name":"Render"}'),
        ("layer.smartObjects.replaceContents", '{"path":"%s"}' % q(main_png)),
        ("layer.select", '{"name":"Glow"}'),
        ("layer.smartObjects.replaceContents", '{"path":"%s"}' % q(glow_png)),
    ), "--out", pcraft, "--in-place")


def export(pcraft, name, folders, png_folder=None):
    """<name>.webp (full size) and <name>-card.webp (640x360) into each folder, and a PNG into png_folder."""
    for folder in folders:
        photocraft("convert", pcraft, os.path.join(folder, name + ".webp"), "--quality", "90")
        photocraft("run", pcraft, *steps(("image.imageSize", '{"width":640,"height":360,"resample":"lanczos"}')),
                   "--out", os.path.join(folder, name + "-card.webp"), "--quality", "88")
    if png_folder:
        photocraft("convert", pcraft, os.path.join(png_folder, name + ".png"))
