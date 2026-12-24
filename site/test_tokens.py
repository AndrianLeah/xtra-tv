"""Tests for the tokens exported from the design files into the landing site."""

import math
import re
import unittest
from pathlib import Path

SITE = Path(__file__).resolve().parent
DESIGN_SYSTEM = SITE.parent / "docs" / "design-system.md"
TWITCH_PURPLE = "9146" + "FF"
SHARED = ("live", "follow", "on-follow", "people-0", "people-1", "people-2", "people-3", "people-4")


def rule(css: str, header: str) -> str:
    """The body of the first block whose selector line starts with `header`."""
    start = css.index(header)
    depth, i = 0, css.index("{", start)
    begin = i + 1
    while True:
        if css[i] == "{":
            depth += 1
        elif css[i] == "}":
            depth -= 1
            if depth == 0:
                return css[begin:i]
        i += 1


def declared(body: str) -> dict[str, str]:
    """The custom properties of a rule's body."""
    return dict(re.findall(r"(--[\w-]+):\s*([^;]+);", body))


def documented() -> dict[str, str]:
    """Every value docs/design-system.md gives, by its custom property's name: colours as #RRGGBB[AA], the rest as a
    plain number (px, a weight, an opacity)."""
    found, section = {}, ""
    prefixes = {"md.sys.color (dark)": "md-sys-color-", "md.sys.shape.corner": "md-sys-shape-corner-"}
    weights = {"Bold": "700", "SemiBold": "600", "Medium": "500"}
    for line in DESIGN_SYSTEM.read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            section = line[3:]
        for step, px in re.findall(r"`step/(\d+)` = (\d+)", line):
            found[f"--xtra-space-step-{step}"] = px
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        name = re.fullmatch(r"`([^`]+)`", cells[0])
        if not line.strip().startswith("|") or not name:
            continue
        css = "--" + prefixes.get(section, "") + re.sub(r"[./]", "-", name[1])
        if section == "md.sys.typescale":
            css = css if name[1].startswith("xtra.") else "--md-sys-typescale-" + name[1]
            size = re.match(r"(\d+) / (\d+)", cells[3])
            tracking = re.match(r"[+-]?[\d.]+", cells[4])
            found[css + "-font"], found[css + "-weight"] = f'"{cells[1]}"', weights.get(cells[2], cells[2])
            if size:
                found[css + "-size"], found[css + "-line-height"] = size.groups()
            if tracking:
                found[css + "-tracking"] = f"{float(tracking[0]):g}"
        elif re.fullmatch(r"#[0-9A-F]{6,8}|[\d.]+", cells[1]):
            found[css] = cells[1]
    return found


def springs() -> dict[str, tuple[float, float]]:
    """The springs' damping ratio and stiffness, from the document's table."""
    rows = re.findall(r"\| `(md\.sys\.motion\.spring\.[\w.]+)` \| ([\d.]+) \| (\d+) \|", DESIGN_SYSTEM.read_text(encoding="utf-8"))
    return {"--" + name.replace(".", "-"): (float(damping), float(stiffness)) for name, damping, stiffness in rows}


class TokensTest(unittest.TestCase):
    def test_the_tvs_tokens_are_the_apps(self):
        css = (SITE / "tv" / "app-tokens.css").read_text(encoding="utf-8")
        own, doc = declared(rule(css, ".xtv")), documented()
        self.assertGreater(len(own), 60, "the TV's tokens were not read")
        self.assertEqual({}, {name: (value, doc.get(name)) for name, value in own.items() if doc.get(name) != value})

    def test_the_page_has_the_shared_colours(self):
        page, doc = declared(rule((SITE / "tokens.css").read_text(encoding="utf-8"), ":root")), documented()
        for name in SHARED:
            self.assertEqual(doc[f"--xtra-color-{name}"], page.get(f"--xtra-color-{name}"), name)

    def test_the_springs_are_materials(self):
        page = declared(rule((SITE / "tokens.css").read_text(encoding="utf-8"), ":root"))
        self.assertEqual(6, len(springs()))
        for name, (damping, stiffness) in springs().items():
            curve = [float(x) for x in re.fullmatch(r"linear\((.+)\)", page[name])[1].split(",")]
            seconds = float(page[name + "-duration"].removesuffix("ms")) / 1000
            self.assertEqual((0, 1), (curve[0], curve[-1]), name)
            peak = 1 + math.exp(-math.pi * damping / math.sqrt(1 - damping ** 2)) if damping < 1 else 1
            self.assertAlmostEqual(peak, max(curve), delta=0.004, msg=name)
            half = next(i for i, x in enumerate(curve) if x >= 0.5) / (len(curve) - 1) * seconds
            turn = math.sqrt(stiffness)
            self.assertTrue(1.1 / turn < half < 2.3 / turn, f"{name} is half way after {half:.3f} s")

    def test_with_less_motion_nothing_travels(self):
        calm = declared(rule((SITE / "tokens.css").read_text(encoding="utf-8"), "@media (prefers-reduced-motion: reduce)"))
        self.assertEqual({name + "-duration": "0ms" for name in springs() if name.endswith("-spatial")}, calm)

    def test_tokens_have_the_page_values(self):
        css = (SITE / "tokens.css").read_text(encoding="utf-8")
        root = rule(css, ":root")
        self.assertIn("--md-sys-color-primary: #7A3CFA;", root)
        self.assertIn("--md-sys-color-background: #000000;", root)
        mobile = rule(css, "@media (max-width: 899.98px)")
        self.assertRegex(mobile, r"--md-sys-typescale-[a-z-]+-size: [\d.]+px;")

    def test_no_twitch_purple(self):
        needle = TWITCH_PURPLE.lower().encode()
        for path in SITE.rglob("*"):
            if path.is_file() and "__pycache__" not in path.parts:
                self.assertNotIn(needle, path.read_bytes().lower(), str(path))


if __name__ == "__main__":
    unittest.main()
