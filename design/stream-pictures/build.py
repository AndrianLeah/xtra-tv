"""Builds the stream pictures of the landing: low-poly scenes rendered by SolidCraft's GPU path tracer.

    python design/stream-pictures/build.py                   # all twelve: designs, renders, pictures
    python design/stream-pictures/build.py lunaplays harbor  # some of them
    python design/stream-pictures/build.py --render lunaplays # render the saved designs again, without remaking them
    python design/stream-pictures/build.py --preview harbor  # 960x540 and few samples, to look at a change

scenes.py describes each picture; a build turns it into two SolidCraft designs next to this file (<name>.sc and
<name>-glow.sc, each with the render setup of its pass), renders them and adds the passes up (render3d.py). The
pictures go to .superpowers/landing/pictures-3d (PNG, WebP and a 640x360 card, for the landing's mockup) and, as
WebP, next to this file. sheet.py lays them out on a contact sheet.
"""
import os
import sys
import time

from PIL import Image

import render3d
import scenes

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(REPO, ".superpowers", "landing", "pictures-3d")


def main(argv):
    preview = "--preview" in argv
    again = "--render" in argv
    names = [a for a in argv if not a.startswith("--")] or list(scenes.SCENES)
    work = os.path.join(OUT, "preview" if preview else "work")
    for n in names:
        t = time.time()
        scene, shot = scenes.SCENES[n]()
        if preview:
            sources = render3d.passes(scene, shot, n, work, None, 960, 540, samples=48)
        elif again:
            sources = {"main": os.path.join(HERE, n + ".sc"), "glow": os.path.join(HERE, n + "-glow.sc")}
        else:
            sources = render3d.passes(scene, shot, n, work, HERE)
        png, times = render3d.render(sources, shot, n, work)
        if not preview:
            img = Image.open(png).convert("RGB")
            card = img.resize((640, 360), Image.LANCZOS)
            img.save(os.path.join(OUT, n + ".png"))
            for folder in (OUT, HERE):
                img.save(os.path.join(folder, n + ".webp"), quality=90, method=6)
                card.save(os.path.join(folder, n + "-card.webp"), quality=88, method=6)
        print("%s: %d triangles, main %.0fs, glow %.0fs, total %.0fs" % (
            n, scene.count(), times["main"], times["glow"], time.time() - t), flush=True)


if __name__ == "__main__":
    main(sys.argv[1:])
