"""The 15 languages' strings: English's keys, the names and facts every language keeps, the app's own words for what
is the app's, and a page for each.

The names (Xtra TV, Twitch, GitHub, NVIDIA Shield, Android TV, BTTV, 7TV, FFZ, AGPL-3.0, Lanternfish Launcher,
Xtra), the address twitch.tv/activate and the numbers stay as they are in every language.
"""

import json
import re
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET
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
    "hero.headline": ["Twitch"],
    "hero.lead": ["Twitch", "Android TV"],
    "hero.lead.short": ["Twitch", "Android TV"],
    "hero.tv": ["Xtra TV"],
    "download.label": ["APK"],
    "download.note": ["Android TV 8", "NVIDIA Shield"],
    "evening.label": ["Xtra TV"],
    "evening.1.text": ["Xtra TV"],
    "evening.2.text": ["15"],
    "evening.2.ad": ["0:30"],
    "evening.2.lanes": ["Twitch", "Xtra TV", "30"],
    "evening.3.title": ["50"],
    "evening.5.text": ["Twitch", "2×"],
    "chat.lead": ["BTTV", "7TV", "FFZ"],
    "tv.pace.text": ["2×"],
    "tv.phone.text": ["twitch.tv/activate"],
    "tv.languages.title": ["15"],
    "install.step.1": ["APK", "adb"],
    "install.step.2": ["Xtra TV"],
    "install.step.3": ["OK"],
    "report.crash.lead.1": ["Xtra TV"],
    "report.about": ["Xtra TV"],
    "report.issue": ["GitHub"],
    "report.note": ["GitHub"],
    "report.all": ["{n}"],
    "footer.unofficial": ["Twitch"],
    "footer.license": ["AGPL-3.0"],
    "footer.source": ["GitHub"],
    "footer.xtra": ["Xtra"],
    "footer.lanternfish": ["Lanternfish Launcher"],
}

# The app's folders of strings, where their name isn't the page's code.
ANDROID = {"en": "values", "pt-BR": "values-pt", "zh-CN": "values-b+zh+Hans", "zh-TW": "values-b+zh+Hant"}

PLAYER, DESIGN, FOLLOWING = "feature/player", "core/designsystem", "feature/following"

# The words on the page's TV, each with the module and the name of the app's string it is.
APP_WORDS = {
    "app.following": (FOLLOWING, "following_title"),
    "app.following.count": (FOLLOWING, "following_live_label"),
    "app.tab.live": (FOLLOWING, "following_tab_live"),
    "app.tab.videos": (FOLLOWING, "following_tab_videos"),
    "app.tab.channels": (FOLLOWING, "following_tab_channels"),
    "app.live": (DESIGN, "designsystem_live"),
    "app.past": (PLAYER, "vod_badge"),
    "app.viewers": (DESIGN, "designsystem_viewers"),
    "app.views": (DESIGN, "designsystem_views"),
    "app.days": (DESIGN, "designsystem_days_ago"),
    "app.chat": (PLAYER, "player_chat"),
    "app.chapters": (PLAYER, "player_chapters"),
    "app.ad": (PLAYER, "live_ad_break_skipped"),
    "app.back": (PLAYER, "live_back_to_live"),
    "app.points": (PLAYER, "points_label"),
    "app.raid": (PLAYER, "raid_left"),
    "app.raid.now": (PLAYER, "raid_going"),
    "app.raid.stay": (PLAYER, "raid_stay"),
    "app.votes": (PLAYER, "poll_votes"),
}

# A live card's head is two of the player's strings with a dot between them (LiveCards.kt).
APP_JOINED = {
    "app.poll": [(PLAYER, "poll"), (PLAYER, "poll_time_left")],
    "app.poll.over": [(PLAYER, "poll"), (PLAYER, "poll_ended")],
}

# Settings and buttons of the app that the page names outside its TV.
APP_NAMES = {
    "remote.follow": (DESIGN, "designsystem_follow"),
    "tv.update.button": ("feature/update", "update_update"),
    "report.problem": ("feature/report", "report_name"),
    "chat.side": (PLAYER, "chat_side"),
    "chat.side.left": (PLAYER, "chat_side_left"),
    "chat.side.right": (PLAYER, "chat_side_right"),
    "chat.size": (PLAYER, "chat_text_size"),
    "chat.size.0": (PLAYER, "chat_size_small"),
    "chat.size.1": (PLAYER, "chat_size_medium"),
    "chat.size.2": (PLAYER, "chat_size_large"),
    "chat.size.3": (PLAYER, "chat_size_extra_large"),
    "chat.tab.beside": (PLAYER, "player_chat_beside"),
    "chat.tab.see-through": (PLAYER, "player_chat_over_see_through"),
    "chat.tab.solid": (PLAYER, "player_chat_over_solid"),
}

# The number the TV shows where a plural is: it picks the form, as the app does. A count written short ("48.1K") takes
# a thousand's form (Counts.kt); the days are 2 to 4; the poll the page shows longest has 3,107 votes.
SHOWN = {"app.following.count": 9, "app.viewers": 1000, "app.views": 1000, "app.days": 2, "app.votes": 3107}

# The evening's titles are two lines; the headline may be.
TITLES = [f"evening.{n}.title" for n in range(1, 6)]

# A language's name stays its own: no strings file spells another language's name.
NAMES = [lang["name"] for lang in LANGUAGES if lang["code"] != "en"]


def strings(code: str) -> dict:
    return json.loads((SITE / "i18n" / f"{code}.json").read_text(encoding="utf-8"))


def quantity(code: str, n: int) -> str:
    """Android's plural form of `n`, for the numbers the page shows."""
    if code in ("pl", "ru", "uk"):
        if n == 1 or (code != "pl" and n % 10 == 1 and n % 100 != 11):
            return "one"
        return "few" if 2 <= n % 10 <= 4 and not 12 <= n % 100 <= 14 else "many"
    return "one" if n == 1 else "other"


def app_string(code: str, module: str, name: str, n: int = 2) -> str:
    """A string of the app in the page's language `code`; of a plural, the form `n` takes."""
    path = SITE.parent / module / "src" / "main" / "res" / ANDROID.get(code, f"values-{code}") / "strings.xml"
    found = next(e for e in ET.parse(path).getroot() if e.get("name") == name)
    if found.tag == "plurals":
        forms = {item.get("quantity"): item.text for item in found}
        return forms.get(quantity(code, n), forms["other"])
    return found.text.replace("\\'", "'")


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
        self.assertEqual([], missing)

    def test_only_the_titles_break_a_line(self):
        """A break anywhere else would reach an attribute or a script's sentence."""
        for code in CODES:
            for key, value in strings(code).items():
                lines = value.split("\n")
                allowed = {2} if key in TITLES else {1, 2} if key == "hero.headline" else {1}
                self.assertIn(len(lines), allowed, f"{code} {key}")
                self.assertTrue(all(line and line.strip() == line for line in lines), f"{code} {key}")

    def test_the_tvs_words_are_the_apps(self):
        different = []
        for code in CODES:
            table = strings(code)
            self.assertEqual({k for k in table if k.startswith("app.")}, APP_WORDS.keys() | APP_JOINED.keys())
            for key, parts in [(k, [v]) for k, v in APP_WORDS.items()] + list(APP_JOINED.items()):
                words = " · ".join(app_string(code, module, name, SHOWN.get(key, 2)) for module, name in parts)
                words = re.sub(r"%1\$[sd]", "{t}" if key in ("app.raid", "app.poll") else "{n}", words)
                if table[key] != words:
                    different.append(f"{code} {key}: {table[key]!r}, the app says {words!r}")
        self.assertEqual([], different)

    def test_what_the_page_names_has_the_apps_name(self):
        different = []
        for code in CODES:
            table = {key: plain(value) for key, value in strings(code).items()}
            for key, (module, name) in APP_NAMES.items():
                if table[key] != app_string(code, module, name):
                    different.append(f"{code} {key}: {table[key]!r}, the app says {app_string(code, module, name)!r}")
            for text, button in (("evening.2.text", "app.back"), ("evening.4.text", "app.raid.stay")):
                if table[button] not in table[text]:
                    different.append(f"{code} {text} doesn't name the button {table[button]!r}")
            following = app_string(code, FOLLOWING, "following_title")
            if following not in table["hero.back"]:
                different.append(f"{code} hero.back doesn't name {following!r}")
        self.assertEqual([], different)

    def test_french_keeps_its_space_before_high_punctuation(self):
        """A plain one would let the mark start a line."""
        self.assertEqual([], [k for k, v in strings("fr").items() if re.search(r"(^| )[:;!?]", v)])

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
