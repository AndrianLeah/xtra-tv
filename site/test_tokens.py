"""Tests for the tokens exported from the design files into the landing site."""

import re
import unittest
from pathlib import Path

SITE = Path(__file__).resolve().parent
TWITCH_PURPLE = "9146" + "FF"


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


class TokensTest(unittest.TestCase):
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
