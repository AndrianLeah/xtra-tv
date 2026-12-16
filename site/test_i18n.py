"""The 15 languages' strings: English's keys, the names and facts every language keeps, and a page for each.

The names (Xtra TV, Twitch, GitHub, NVIDIA Shield, Android TV, BTTV, 7TV, FFZ, AGPL-3.0, Lanternfish Launcher,
Xtra), the address twitch.tv/activate and the numbers stay as they are in every language; only the unit of the
2 GB follows the language, as the app writes its MB.
"""

import json
import re
import sys
import tempfile
import unittest
from pathlib import Path

SITE = Path(__file__).resolve().parent
sys.path.insert(0, str(SITE))

import build  # noqa: E402
import check  # noqa: E402

LANGUAGES = json.loads((SITE / "languages.json").read_text(encoding="utf-8"))
CODES = [lang["code"] for lang in LANGUAGES]

# What each string must hold, in every language.
KEPT = {
    "meta.title": ["Xtra TV", "Twitch"],
    "meta.description": ["Twitch", "Android TV"],
    "og.title": ["Xtra TV", "Twitch"],
    "og.description": ["Android TV"],
    "hero.brand": ["Xtra TV"],
    "hero.github": ["GitHub"],
    "download.label": ["APK"],
    "download.note": ["Android TV 8", "NVIDIA Shield"],
    "noads.lead": ["Twitch", "Xtra TV"],
    "noads.step.1": ["Twitch"],
    "noads.step.2": ["15"],
    "chat.lead": ["BTTV", "7TV", "FFZ"],
    "people.lead": ["Xtra TV"],
    "tv.detail.phone.text": ["twitch.tv/activate"],
    "tv.detail.languages.title": ["15"],
    "tv.detail.update.text": ["GitHub"],
    "tv.detail.shield.title": ["Shield"],
    "tv.detail.shield.text": ["NVIDIA Shield"],
    "tv.detail.source.text": ["AGPL-3.0"],
    "install.step.1": ["APK", "adb"],
    "install.step.2": ["Xtra TV"],
    "install.step.3": ["OK"],
    "footer.unofficial": ["Twitch"],
    "footer.license": ["AGPL-3.0"],
    "footer.source": ["GitHub"],
    "footer.xtra": ["Xtra"],
    "footer.lanternfish": ["Lanternfish Launcher"],
    "alt.tv.live": ["Xtra TV", "lunaplays"],
    "alt.tv.points": ["50"],
}

# The 2 GB in the language's own unit, as the app writes "Mo" and "МБ".
GIGABYTES = {"fr": "2 Go", "ru": "2 ГБ", "uk": "2 ГБ"}

# A language's name stays its own: no strings file spells another language's name.
NAMES = [lang["name"] for lang in LANGUAGES if lang["code"] != "en"]


def strings(code: str) -> dict:
    return json.loads((SITE / "i18n" / f"{code}.json").read_text(encoding="utf-8"))


def plain(text: str) -> str:
    """The text as read: no-break spaces are spaces, soft hyphens and word joiners only say where a line may break."""
    return text.replace(" ", " ").replace(" ", " ").replace("­", "").replace("⁠", "").replace("​", "")


class StringsTest(unittest.TestCase):
    def test_every_language_has_a_strings_file(self):
        self.assertEqual(sorted(CODES), sorted(p.stem for p in (SITE / "i18n").glob("*.json")))

    def test_every_language_has_english_keys_and_none_is_empty(self):
        self.assertEqual([], check.check_strings(SITE))

    def test_names_and_facts_stay_as_they_are(self):
        missing = []
        for code in CODES:
            table = {key: plain(value) for key, value in strings(code).items()}
            for key, kept in KEPT.items():
                missing += [f"{code} {key}: {word}" for word in kept if word not in table[key]]
            for key in ("tv.detail.shield.title", "tv.detail.shield.text"):
                unit = GIGABYTES.get(code, "2 GB")
                if unit not in table[key]:
                    missing.append(f"{code} {key}: {unit}")
        self.assertEqual([], missing)

    def test_only_the_headline_breaks_a_line(self):
        """The headline keeps one break where its language breaks; a break anywhere else would reach an attribute."""
        for code in CODES:
            for key, value in strings(code).items():
                if key == "hero.headline":
                    self.assertEqual(1, value.count("\n"), f"{code} {key}")
                    self.assertTrue(all(line.strip() == line and line for line in value.split("\n")), f"{code} {key}")
                else:
                    self.assertNotIn("\n", value, f"{code} {key}")
                self.assertEqual(value.strip(), value, f"{code} {key}")

    def test_no_language_name_is_translated(self):
        """The 15 names come from languages.json; a strings file that spells one is translating it."""
        for code in CODES:
            text = json.dumps(strings(code), ensure_ascii=False)
            self.assertEqual([], [name for name in NAMES if name in text], code)

    def test_no_ascii_double_quote(self):
        """Quotes are the language's own (« », „ “, 「 」…), and never break the JSON or an attribute."""
        for code in CODES:
            self.assertEqual([], [k for k, v in strings(code).items() if '"' in v], code)


class PagesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(tmp.cleanup)
        cls.out = Path(tmp.name)
        build.build(SITE, cls.out)

    def test_every_language_has_its_page_with_its_lang(self):
        """`<html lang>` carries the code as written, so `:lang(zh-CN)` and the others match."""
        for lang in LANGUAGES:
            page = (self.out / lang["dir"] / "index.html").read_text(encoding="utf-8")
            self.assertRegex(page, rf'<html class="no-js" lang="{re.escape(lang["code"])}">', lang["code"])

    def test_the_picker_lists_every_language(self):
        page = (self.out / "index.html").read_text(encoding="utf-8")
        for lang in LANGUAGES:
            self.assertIn(f'data-lang="{lang["code"]}"', page)


if __name__ == "__main__":
    unittest.main()
