"""The landing page's stylesheets take every value from the design system, and the page has its sections and hooks.

A rule may hold a custom property (`var(--…)`), a percentage, a viewport length, an angle, a bare 0 or a plain number (a
ratio, an opacity, a line count), and a mix of the design system's roles. A length in px, rem or em, a time, an easing or
a colour written out belongs in `tokens.css` or `tv/app-tokens.css`, exported from the design files. On the TV, which is
drawn in the app's px, a length is a token times the TV's unit (`--u`). `@font-face` blocks describe font files and
`@property` ones a type: they are not read.
"""

import re
import sys
import tempfile
import unittest
from html.parser import HTMLParser
from pathlib import Path

SITE = Path(__file__).resolve().parent
sys.path.insert(0, str(SITE))

import build  # noqa: E402

SKIPPED = ("@font-face", "@property")
EXPORTED = ("tokens.css", "app-tokens.css")

# A number with a unit that is not the page's own proportion: absolute and font-relative lengths, and times.
UNIT = re.compile(r"(?<![\w.#-])-?(\d+\.?\d*|\.\d+)(px|rem|em|ch|ex|lh|rlh|cap|ic|pt|pc|cm|mm|in|q|ms|s)(?![\w-])", re.I)
CURVE = re.compile(r"\b(cubic-bezier|linear|steps)\(", re.I)
EASING = re.compile(r"(?<![\w-])(ease|ease-in|ease-out|ease-in-out|linear|step-start|step-end)(?![\w(-])", re.I)
# A mix of roles, as the app's focusTones() and its glows: var(), white, black, transparent and percentages alone.
MIX = re.compile(r"color-mix\(in srgb((?:,| |%|\d+|\.|white|black|transparent|var\([^()]*(?:\([^()]*\))?[^()]*\))+)\)")
TV_LITERAL = re.compile(r"(?<![\w.-])(\d+\.?\d*|\.\d+) \* var\(--u\)|var\(--u\) \* (\d+\.?\d*|\.\d+)")
COLOUR = re.compile(r"#[0-9a-f]{3,8}\b|\b(rgba?|hsla?|hwb|lab|lch|oklab|oklch|color|color-mix)\(", re.I)
NAMED = (
    "aliceblue antiquewhite aqua aquamarine azure beige bisque black blanchedalmond blue blueviolet brown burlywood "
    "cadetblue chartreuse chocolate coral cornflowerblue cornsilk crimson cyan darkblue darkcyan darkgoldenrod darkgray "
    "darkgreen darkgrey darkkhaki darkmagenta darkolivegreen darkorange darkorchid darkred darksalmon darkseagreen "
    "darkslateblue darkslategray darkslategrey darkturquoise darkviolet deeppink deepskyblue dimgray dimgrey dodgerblue "
    "firebrick floralwhite forestgreen fuchsia gainsboro ghostwhite gold goldenrod gray green greenyellow grey honeydew "
    "hotpink indianred indigo ivory khaki lavender lavenderblush lawngreen lemonchiffon lightblue lightcoral lightcyan "
    "lightgoldenrodyellow lightgray lightgreen lightgrey lightpink lightsalmon lightseagreen lightskyblue lightslategray "
    "lightslategrey lightsteelblue lightyellow lime limegreen linen magenta maroon mediumaquamarine mediumblue "
    "mediumorchid mediumpurple mediumseagreen mediumslateblue mediumspringgreen mediumturquoise mediumvioletred "
    "midnightblue mintcream mistyrose moccasin navajowhite navy oldlace olive olivedrab orange orangered orchid "
    "palegoldenrod palegreen paleturquoise palevioletred papayawhip peachpuff peru pink plum powderblue purple "
    "rebeccapurple red rosybrown royalblue saddlebrown salmon sandybrown seagreen seashell sienna silver skyblue "
    "slateblue slategray slategrey snow springgreen steelblue tan teal thistle tomato turquoise violet wheat white "
    "whitesmoke yellow yellowgreen"
).split()
NAMED_COLOUR = re.compile(r"(?<![\w-])(" + "|".join(NAMED) + r")(?![\w-])", re.I)

SECTIONS = ["top", "evening", "chat", "tv", "install"]
COMPONENTS = ("herotv", "evening", "chatway", "pieces")


def without_comments_and_strings(css: str) -> str:
    """Strings and comments go in one pass, whichever opens first: a "/*" inside a string starts no comment."""
    return re.sub(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|/\*.*?\*/',
                  lambda m: '""' if m.group()[0] in "\"'" else " ", css, flags=re.S)


def declarations(css: str) -> list[tuple[str, str, str]]:
    """Every `(selector, property, value)` inside the rule blocks, those in at-rules' blocks included (the selector is
    the innermost block's); comments and the insides of strings are left out, and so is @font-face."""
    css = without_comments_and_strings(css)
    found, preludes, text = [], [], ""

    def take(parts):
        if not preludes or any(p.startswith(SKIPPED) for p in preludes):
            return
        for part in parts:
            prop, colon, value = part.partition(":")
            if colon and re.fullmatch(r"-?-?[\w-]+", prop.strip()):
                found.append((preludes[-1], prop.strip(), " ".join(value.split())))

    for ch in css:
        if ch == "{":
            *before, prelude = text.split(";")
            take(before)
            preludes.append(" ".join(prelude.split()))
            text = ""
        elif ch == "}":
            take(text.split(";"))
            if preludes:
                preludes.pop()
            text = ""
        else:
            text += ch
    return found


def offends(prop: str, value: str) -> bool:
    """True when a declaration holds a value of its own: a length in px, rem or em, a time, an easing (a curve or a
    keyword), or a colour written out or named. Custom properties are read too: they derive from the tokens."""
    if prop.endswith("mask") or prop.endswith("mask-image"):
        value = re.sub(r"rgb\(0 0 0 / [\d.]+\)", "", value)  # how much of it shows, not a colour
    value = re.sub(r"--[\w-]+", "", MIX.sub("", value))
    if any(float(m.group(1)) != 0 for m in UNIT.finditer(value)):
        return True
    return bool(CURVE.search(value) or EASING.search(value) or COLOUR.search(value) or NAMED_COLOUR.search(value))


def sheets() -> dict[str, str]:
    """The stylesheets written by hand, by their path in the site."""
    return {path.relative_to(SITE).as_posix(): path.read_text(encoding="utf-8")
            for path in sorted(SITE.rglob("*.css")) if path.name not in EXPORTED}


def scripts() -> str:
    return "\n".join(p.read_text(encoding="utf-8") for p in sorted(SITE.rglob("*.js")) if "tests" not in p.parts and "tools" not in p.parts)


def custom_properties(css: str) -> set[str]:
    return set(re.findall(r"(--[\w-]+)\s*:", without_comments_and_strings(css)))


class Page(HTMLParser):
    """The ids, the Download links and the hooks of a built page."""

    def __init__(self):
        super().__init__()
        self.ids, self.downloads, self.tags = [], [], []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        self.tags.append((tag, attrs))
        if "id" in attrs:
            self.ids.append(attrs["id"])
        if "data-download" in attrs:
            self.downloads.append((tag, attrs.get("href")))


class StyleTest(unittest.TestCase):
    def test_scripts_move_on_the_springs(self):
        """A curve in a script comes from motion.js, as a stylesheet's from a token."""
        code = re.sub(r"/\*.*?\*/|//[^\n]*", "", scripts(), flags=re.S)
        self.assertEqual([], re.findall(r"cubic-bezier\([^)]*\)|easing: [\"'][^\"']*[\"']", code))

    def test_literals_offend_and_tokens_pass(self):
        for prop, value in [("padding", "10px 22px"), ("font-size", "1.25rem"), ("letter-spacing", "-.04em"),
                            ("color", "#c9c9cf"), ("color", "white"), ("transition", "opacity .5s"),
                            ("transition", "scale var(--d) ease-out"), ("--gap", "48px")]:
            self.assertTrue(offends(prop, value), f"{prop}: {value}")
        for prop, value in [("padding", "0"), ("width", "100%"), ("gap", "var(--xtra-space-step-4)"),
                            ("--tv", "calc(var(--xtra-space-step-30) * 8)"), ("border", "thin solid var(--edge)"),
                            ("color", "currentColor"), ("background", "transparent"), ("aspect-ratio", "16 / 9")]:
            self.assertFalse(offends(prop, value), f"{prop}: {value}")

    def test_every_block_is_read(self):
        css = ':root { --a: 1px } @media (x) { .b { margin: 2px } } @font-face { src: url(a.woff2); x: 3px } .c { content: "/*"; top: 4px }'
        self.assertEqual([(":root", "--a", "1px"), (".b", "margin", "2px"), (".c", "content", '""'), (".c", "top", "4px")],
                         declarations(css))

    def test_the_stylesheets_use_only_tokens(self):
        for name, css in sheets().items():
            with self.subTest(name):
                found = declarations(css)
                self.assertGreater(len(found), 60, "the stylesheet was not read")
                self.assertEqual([], [f"{sel} {{ {prop}: {value} }}" for sel, prop, value in found if offends(prop, value)])

    def test_the_tv_measures_with_the_apps_tokens(self):
        """On the TV a length is `token * var(--u)`: a number there is a size the design system doesn't know."""
        found = declarations(sheets()["tv/tv.css"])
        self.assertEqual([], [f"{sel} {{ {prop}: {value} }}" for sel, prop, value in found if TV_LITERAL.search(value)])

    def test_no_see_through_surface(self):
        """Solid colours (docs/design-system.md): what is see-through is a light or a scrim, drawn as a gradient or a
        shadow. The chat over the video is the app's own, with its token."""
        for name, css in sheets().items():
            for sel, prop, value in declarations(css):
                if prop in ("background", "background-color") and "gradient" not in value:
                    self.assertFalse("transparent)" in value and "color-mix" in value, f"{name}: {sel} {{ {prop}: {value} }}")

    def test_every_var_is_defined(self):
        """In a stylesheet, or by the script or the page that sets it."""
        exported = custom_properties((SITE / "tokens.css").read_text(encoding="utf-8"))
        app = custom_properties((SITE / "tv" / "app-tokens.css").read_text(encoding="utf-8"))
        written = "\n".join(p.read_text(encoding="utf-8") for p in (SITE / "parts").glob("*.html"))
        own = set(re.findall(r"(--[\w-]+)", " ".join(re.findall(r'setProperty\([^,]+|style="[^"]*|\["--[^\]]*\]', scripts() + written))))
        for css in sheets().values():
            own |= custom_properties(css) | set(re.findall(r"@property (--[\w-]+)", css))
        for name, css in sheets().items():
            used = set(re.findall(r"var\(\s*(--[\w-]+)", without_comments_and_strings(css)))
            self.assertGreater(len(used), 20, f"{name}: no var() was read")
            self.assertEqual(set(), used - exported - own - (app if name.startswith("tv/") else set()), name)

    def test_the_tokens_are_redefined_nowhere(self):
        """A component names its own measures after itself; the design system's names keep the design system's values."""
        for name, css in sheets().items():
            for sel, prop, value in declarations(css):
                if prop.startswith("--") and sel != ":root":
                    self.assertFalse(prop.startswith(("--md-", "--xtra-")), f"{name}: {sel} {{ {prop} }}")

    def test_the_exported_tokens_are_used(self):
        text = "\n".join(sheets().values()) + scripts()
        app = custom_properties((SITE / "tv" / "app-tokens.css").read_text(encoding="utf-8"))
        self.assertEqual(set(), {name for name in app if not re.search(re.escape(name[2:]) + r"(?![\w-])", text)})

    def test_headlines_break_as_their_language_does(self):
        """Long words hyphenate in German, Polish, Dutch, Russian, Ukrainian and Turkish; Japanese and Chinese break
        between phrases; Korean keeps its words whole."""
        found = declarations(sheets()["style.css"])

        def selectors(prop, value):
            return " ".join(sel for sel, p, v in found if p == prop and v == value)

        for code in ("de", "pl", "nl", "ru", "uk", "tr"):
            self.assertIn(f":lang({code})", selectors("hyphens", "auto"))
        for code in ("ja", "zh-CN", "zh-TW"):
            self.assertIn(f":lang({code})", selectors("word-break", "auto-phrase"))
        self.assertIn(":lang(ko)", selectors("word-break", "keep-all"))
        for prop, value in (("hyphens", "auto"), ("word-break", "auto-phrase"), ("word-break", "keep-all")):
            self.assertIn("h1, h2, h3", selectors(prop, value))

    def test_cjk_headlines_get_room_between_lines(self):
        """R17: the system CJK fonts fill the em, so their display and headline roles get a line height of 1.2,
        written after every rule that sets those roles' line height (the Mobile heading-side one included)."""
        found = declarations(sheets()["style.css"])
        roles = (".t-section", ".t-headline-large")
        cjk = [i for i, (sel, prop, value) in enumerate(found) if prop == "line-height" and value == "1.2"
               and all(f":lang({code})" in sel for code in ("ja", "ko", "zh-CN", "zh-TW"))]
        self.assertEqual(1, len(cjk), "one CJK line-height rule")
        selector = found[cjk[0]][0]
        self.assertTrue(all(role in selector for role in roles), selector)
        role_rules = [i for i, (sel, prop, _) in enumerate(found)
                      if prop == "line-height" and any(role in sel for role in roles) and i != cjk[0]]
        self.assertGreater(cjk[0], max(role_rules), "the CJK rule must come after the roles' own line heights")


class PageTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(tmp.cleanup)
        build.build(SITE, Path(tmp.name), ["en"])
        cls.html = (Path(tmp.name) / "index.html").read_text(encoding="utf-8")
        cls.page = Page()
        cls.page.feed(cls.html)

    def tags(self, tag, **attrs):
        """The tag's attributes where each given attribute matches; `class` matches one of the element's classes."""
        def matches(a, k, v):
            return v in (a.get(k) or "").split() if k == "class" else a.get(k) == v
        return [a for t, a in self.page.tags if t == tag and all(matches(a, k, v) for k, v in attrs.items())]

    def test_every_section_is_in_the_page(self):
        for section in SECTIONS:
            self.assertIn(section, self.page.ids)
        self.assertEqual(2, len(self.page.downloads))
        self.assertTrue(all(tag == "a" for tag, _ in self.page.downloads))

    def test_the_hooks_are_in_the_page(self):
        html = self.tags("html")[0]
        self.assertEqual("no-js", html.get("class"))
        # R18: one canvas, fixed behind the page; each scene is anchored to its section and crosses on its Download.
        canvases = self.tags("canvas", **{"class": "light"})
        self.assertEqual(1, len(canvases))
        self.assertEqual("true", canvases[0].get("aria-hidden"))
        self.assertEqual({"top": "hero", "install": "close"},
                         {a["id"]: a["data-scene"] for t, a in self.page.tags if "data-scene" in a})
        for prop in ("og:title", "og:description", "og:image", "og:url"):
            self.assertTrue(self.tags("meta", property=prop), prop)
        self.assertTrue(self.tags("meta", name="twitter:card", content="summary_large_image"))
        self.assertTrue(self.tags("meta", property="og:image")[0]["content"].startswith("https://"))
        self.assertTrue(self.tags("nav", **{"class": "index"}))
        self.assertEqual(1, len(self.tags("button", **{"class": "index-button", "aria-expanded": "false"})))
        index = self.html[self.html.index('id="index-list"'):self.html.index("</ul>", self.html.index('id="index-list"'))]
        self.assertEqual([f"#{s}" for s in SECTIONS[1:]] + ["#languages"], re.findall(r'<a href="(#[^"]+)"', index))
        tabs = self.tags("button", role="tab")
        self.assertEqual(["beside", "see-through", "solid", "past"], [t["value"] for t in tabs])
        self.assertTrue(all("data-focusable" in t and t.get("aria-controls") in self.page.ids for t in tabs))
        self.assertEqual(["true", "false", "false", "false"], [t["aria-selected"] for t in tabs])
        self.assertEqual(["heart", "pace", "people", "phone", "languages", "update"],
                         [a["data-piece"] for _, a in self.page.tags if "data-piece" in a])
        self.assertEqual(["evening-list", "evening-stops"], [a["class"] for a in self.tags("ol") if "evening" in a["class"]])
        self.assertEqual({"up", "down", "left", "right", "ok", "back", "follow"}, {a["data-press"] for _, a in self.page.tags if "data-press" in a})

    def test_no_id_is_used_twice(self):
        self.assertEqual([], sorted({i for i in self.page.ids if self.page.ids.count(i) > 1}))

    def test_install_takes_the_heros_order(self):
        """Install reads like the hero: its title, its steps, the note, then Download APK, where the beams cross."""
        install = self.html[self.html.index('id="install"'):self.html.index("</section>", self.html.index('id="install"'))]
        order = [install.index(mark) for mark in ('id="install-title"', 'class="facts facts-install"', 'class="note', "data-download")]
        self.assertEqual(sorted(order), order)

    def test_the_light_ends_where_the_small_print_starts(self):
        """Install's beams fade out above the footer's text; the footer says where."""
        self.assertEqual(["footer"], [t for t, a in self.page.tags if "data-light-end" in a])

    def test_the_wide_index_ends_with_a_link_to_the_language_picker(self):
        """R14: the page's own language, last in the index, links to the footer's picker."""
        self.assertIn("languages", self.page.ids)
        self.assertEqual(1, len(self.tags("li", **{"class": "index-language"})))
        self.assertRegex(self.html, r'<li class="index-language"><a href="#languages" data-focusable>.*?<span>English</span></a></li>\s*</ul>')
        self.assertRegex(self.html, r'id="languages"[^>]*><ul><li><a href="\./" data-lang="en">English</a>')


if __name__ == "__main__":
    unittest.main()
