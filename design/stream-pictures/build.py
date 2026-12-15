"""Builds the stream pictures of the landing: low-poly scenes rendered by SolidCraft, finished in PhotoCraft.

    python design/stream-pictures/build.py                    # all twelve: designs, renders, layers, images
    python design/stream-pictures/build.py lunaplays harbor   # some of them
    python design/stream-pictures/build.py --render harbor    # render the saved .sc designs again, then on
    python design/stream-pictures/build.py --layers harbor    # put the last renders into the .pcraft, then export
    python design/stream-pictures/build.py --export harbor    # export the images only (after retouching a .pcraft)
    python design/stream-pictures/build.py --preview harbor   # 960x540, few samples, to look at a change

Each step feeds the next: scenes.py makes the two SolidCraft designs (<name>.sc, <name>-glow.sc), SolidCraft
renders them into .superpowers/landing/pictures-3d/raw, the passes replace the smart objects of <name>.pcraft (a new
file is made when there is none), and the images are exported from the .pcraft: <name>.webp and <name>-card.webp
next to this file, and the same plus a PNG in .superpowers/landing/pictures-3d for the landing's mockup.
"""
import os
import sys
import tempfile
import time

import photocraft
import render3d
import scenes

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(REPO, ".superpowers", "landing", "pictures-3d")
RAW = os.path.join(OUT, "raw")


def main(argv):
    flags = {a for a in argv if a.startswith("--")}
    names = [a for a in argv if not a.startswith("--")] or list(scenes.SCENES)
    preview = "--preview" in flags
    # where to start: 0 from the scenes, 1 from the saved designs, 2 from the last renders, 3 from the .pcraft
    start = next((i + 1 for i, f in enumerate(("--render", "--layers", "--export")) if f in flags), 0)
    for n in names:
        t = time.time()
        scene, shot = scenes.SCENES[n]()
        pcraft = os.path.join(HERE, n + ".pcraft")
        note = ""
        if preview:
            folder = os.path.join(OUT, "preview")
            sources = render3d.passes(scene, shot, n, folder, None, 960, 540, samples=48)
            pngs, _ = render3d.render(sources, n, folder)
            with tempfile.TemporaryDirectory() as tmp:
                photocraft.make(os.path.join(tmp, n + ".pcraft"), pngs["main"], pngs["glow"], shot, tmp)
                photocraft.photocraft("convert", os.path.join(tmp, n + ".pcraft"), os.path.join(folder, n + ".png"))
            print("%s: preview in %.0fs" % (n, time.time() - t), flush=True)
            continue
        if start == 0:
            with tempfile.TemporaryDirectory() as tmp:
                render3d.passes(scene, shot, n, tmp, HERE)
        pngs = {k: os.path.join(RAW, "%s-%s.png" % (n, k)) for k in ("main", "glow")}
        if start <= 1:
            sources = {"main": os.path.join(HERE, n + ".sc"), "glow": os.path.join(HERE, n + "-glow.sc")}
            pngs, times = render3d.render(sources, n, RAW)
            note = ", main %.0fs, glow %.0fs" % (times["main"], times["glow"])
        if start <= 2:
            if os.path.exists(pcraft):
                photocraft.replace(pcraft, pngs["main"], pngs["glow"])
            else:
                with tempfile.TemporaryDirectory() as tmp:
                    photocraft.make(pcraft, pngs["main"], pngs["glow"], shot, tmp)
        photocraft.export(pcraft, n, [HERE, OUT], png_folder=OUT)
        print("%s: %.0fs%s" % (n, time.time() - t, note), flush=True)


if __name__ == "__main__":
    main(sys.argv[1:])
