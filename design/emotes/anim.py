"""Builds Bravo-anim.webp and MochiBop-anim.webp from their frames.

Export the artboards "Bravo 1" to "Bravo 6" and "MochiBop 1" to "MochiBop 8" of emotes.vectorcraft as 112 x 112 PNGs
into one folder (VectorCraft names them <stem>-Bravo-1.png and so on), then:

    python -I design/emotes/anim.py <that folder>
"""
import re
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent

# Milliseconds per frame. Bravo holds the clap a little longer than the swing.
LOOPS = {
    "Bravo": [120, 60, 60, 60, 60, 60],
    "MochiBop": [90] * 8,
}


def frames(folder, name):
    found = {}
    for path in folder.glob(f"*{name}-*.png"):
        match = re.search(rf"{name}-(\d+)\.png$", path.name)
        if match:
            found[int(match.group(1))] = path
    return [Image.open(found[i]).convert("RGBA") for i in sorted(found)]


def main(folder):
    for name, durations in LOOPS.items():
        images = frames(folder, name)
        if len(images) != len(durations):
            sys.exit(f"{name}: {len(images)} frames in {folder}, expected {len(durations)}")
        for im in images:
            if im.size != (112, 112):
                sys.exit(f"{name}: a frame is {im.size}, expected 112 x 112")
        out = HERE / f"{name}-anim.webp"
        images[0].save(out, save_all=True, append_images=images[1:], duration=durations, loop=0, lossless=True)
        print(out.name, len(images), "frames", sum(durations), "ms")


if __name__ == "__main__":
    main(Path(sys.argv[1]) if len(sys.argv) > 1 else Path.cwd())
