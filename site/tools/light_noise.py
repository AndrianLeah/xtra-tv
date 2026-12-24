"""Writes site/light-noise.bin: the noise tables of design/opening/light.py that the page's beams use.

Python's `random` can't be reproduced in JavaScript, so the tables are data: a byte a value, which moves the light by less
than a level. For each beam, the violet and then the magenta one, the 64 values of its rays and then the 32 by 32 of its
dust. Run `python -I site/tools/light_noise.py`.
"""
import random
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SEEDS = (5, 21)  # design/opening/light.py's: a beam's rays take its seed, its dust the next one


def values(seed, n):
    """The values behind `noise1(seed)` (n = 64) and `noise2(seed)` (32 by 32, row after row), as the generator draws them."""
    r = random.Random(seed)
    return [r.random() for _ in range(n)]


def tables():
    return bytes(round(v * 255) for seed in SEEDS for v in values(seed, 64) + values(seed + 1, 32 * 32))


if __name__ == "__main__":
    out = ROOT / "site" / "light-noise.bin"
    out.write_bytes(tables())
    print(out)
