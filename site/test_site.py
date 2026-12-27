"""Tests for the landing site's build and its checks."""

import hashlib
import json
import re
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import build  # noqa: E402
import check  # noqa: E402

APK = "https://github.com/AndrianLeah/xtra-tv/releases/latest/download/xtra-tv.apk"
LANGUAGES = [
    {"code": "en", "name": "English", "dir": ""},
    {"code": "it", "name": "Italiano", "dir": "it"},
]
HEAD = '<!doctype html><html lang="{{lang}}"><head><title>{{t:meta.title}}</title>'
PAGE = HEAD + '<link rel="stylesheet" href="{{a:style.css}}"></head><body><h1>{{t:meta.title}}</h1></body></html>'


def write(path: Path, content) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(content, str):
        path.write_text(content, encoding="utf-8")
    else:
        path.write_bytes(content)


class SiteCase(unittest.TestCase):
    """A tiny fake site in a temporary folder, built into `out`."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.site = Path(tmp.name) / "site"
        self.out = Path(tmp.name) / "out"
        write(self.site / "languages.json", json.dumps(LANGUAGES))
        write(self.site / "index.html", PAGE)
        write(self.site / "404.html", PAGE)
        write(self.site / "robots.txt", "User-agent: *\n")
        write(self.site / "style.css", "@font-face{src:url(fonts/a.woff2)}")
        write(self.site / "fonts" / "a.woff2", b"font-bytes")
        self.strings("en", {"meta.title": "Hello"})
        self.strings("it", {"meta.title": "Ciao"})

    def strings(self, code, data):
        write(self.site / "i18n" / f"{code}.json", json.dumps(data))

    def template(self, html):
        write(self.site / "index.html", html)

    def build(self, codes=None):
        return build.build(self.site, self.out, codes)

    def problems(self):
        return check.check(self.out, self.site)

    def built_page(self, name="index.html"):
        return (self.out / name).read_text(encoding="utf-8")


class BuildTests(SiteCase):
    def test_hashed_name_changes_with_content(self):
        same = build.hashed_name("style.css", b"a")
        self.assertEqual(same, build.hashed_name("style.css", b"a"))
        other = build.hashed_name("style.css", b"b")
        self.assertNotEqual(same, other)
        for name in (same, other):
            self.assertRegex(name, r"^style\.[0-9a-f]{10}\.css$")

    def test_subpage_assets_climb_one_level(self):
        manifest = self.build()
        hashed = manifest["style.css"]
        self.assertIn(f'href="../{hashed}"', self.built_page("it/index.html"))
        self.assertIn(f'href="{hashed}"', self.built_page())
        self.assertTrue((self.out / hashed).is_file())

    def test_css_urls_are_hashed(self):
        manifest = self.build()
        font = manifest["fonts/a.woff2"]
        css = (self.out / manifest["style.css"]).read_text()
        self.assertRegex(css, r"url\(fonts/a\.[0-9a-f]{10}\.woff2\)")
        self.assertTrue((self.out / font).is_file())

    def test_js_imports_are_hashed(self):
        write(self.site / "a.js", 'import "./b.js";\nimport {x} from "./b.js";\nconst m = import("./b.js");')
        write(self.site / "b.js", "export const x = 1;")
        manifest = self.build()
        text = (self.out / manifest["a.js"]).read_text()
        hashed_b = Path(manifest["b.js"]).name
        self.assertEqual(text.count(f'"./{hashed_b}"'), 3)
        self.assertTrue((self.out / manifest["b.js"]).is_file())

    def test_a_part_is_rendered_in_its_language(self):
        write(self.site / "parts" / "hero.html", '<p>{{t:meta.title}} <img src="{{a:img/x.webp}}" alt="x"></p>')
        write(self.site / "img" / "x.webp", b"x")
        self.template(HEAD + "</head><body>{{part:hero}}</body></html>")
        manifest = self.build()
        self.assertIn(f'<body><p>Ciao <img src="../{manifest["img/x.webp"]}" alt="x"></p></body>', self.built_page("it/index.html"))
        self.assertFalse(list(self.out.rglob("*hero*")))

    def test_a_part_that_is_missing_fails_the_build(self):
        self.template(HEAD + "</head><body>{{part:nope}}</body></html>")
        with self.assertRaisesRegex(ValueError, "nope"):
            self.build()

    def test_the_words_are_safe_json(self):
        self.strings("en", {"meta.title": "Hello", "app.live": 'a </script> "b"', "say.focus": "{name}", "hero.lead": "no"})
        self.template(HEAD + '<script type="application/json" id="words">{{words}}</script></head><body></body></html>')
        self.build(["en"])
        words = self.built_page().split('id="words">')[1].split("</script>")[0]
        self.assertEqual({"app.live": 'a </script> "b"', "say.focus": "{name}"}, json.loads(words))

    def test_the_modules_a_script_needs_are_preloaded_once(self):
        write(self.site / "app.js", 'import { b } from "./part/b.js";\nimport { c } from "./c.js";\nimport("./late.js");')
        write(self.site / "part" / "b.js", 'export { c as b } from "../c.js";')
        write(self.site / "c.js", "export const c = 1;")
        write(self.site / "late.js", "export const l = 1;")
        self.template(HEAD + "{{modules:app.js}}</head><body></body></html>")
        manifest = self.build(["en"])
        links = "\n".join(f'<link rel="modulepreload" href="{manifest[name]}">' for name in ("part/b.js", "c.js"))
        self.assertIn(links + "</head>", self.built_page())

    def test_slim_keeps_what_runs(self):
        js = """// a comment
/* and
   another */
import { x } from "./x.js"; // why "x"

  const quote = /["'`/*]/g, ratio = a / b / c; /* mid */ const d = 'it\\'s // here';
  const text = `
    // kept ${ x ? `/* kept */ ${ { a: 1 }.a }` : "}" }
      indented`;
  return /\\/\\/ x/.test(d)
    ? "http://a" : [/* none */];
"""
        self.assertEqual("""import { x } from "./x.js";
const quote = /["'`/*]/g, ratio = a / b / c;  const d = 'it\\'s // here';
const text = `
    // kept ${ x ? `/* kept */ ${ { a: 1 }.a }` : "}" }
      indented`;
return /\\/\\/ x/.test(d)
? "http://a" : [];
""", build.slim(js, ".js"))
        self.assertEqual('.a::after {\ncontent: "/* kept */";\n}\n', build.slim('/* a */\n.a::after {\n  /* b\n  c */\n  content: "/* kept */";\n}\n', ".css"))

    def test_missing_key_fails(self):
        self.template(HEAD + "</head><body>{{t:nope}}</body></html>")
        with self.assertRaises(KeyError) as caught:
            self.build()
        self.assertIn("nope", str(caught.exception))
        self.assertIn("en", str(caught.exception))

    def test_text_is_escaped_and_breaks_lines(self):
        self.strings("en", {"meta.title": "a <b>\nc"})
        self.template(HEAD + "</head><body>{{t:meta.title}}</body></html>")
        self.build(["en"])
        self.assertIn("a &lt;b&gt;<br>c</body>", self.built_page())

    def test_codes_limit_the_languages_built(self):
        self.build(["en"])
        self.assertTrue((self.out / "index.html").is_file())
        self.assertFalse((self.out / "it").exists())

    def test_default_builds_every_language_with_strings(self):
        self.build()
        self.assertIn('lang="it"', self.built_page("it/index.html"))
        (self.site / "i18n" / "it.json").unlink()
        self.build()
        self.assertFalse((self.out / "it").exists())

    def test_404_has_base_and_passes_check(self):
        manifest = self.build()
        page = self.built_page("404.html")
        self.assertIn('<base href="/xtra-tv/">', page)
        self.assertIn(f'href="{manifest["style.css"]}"', page)
        self.assertEqual(self.problems(), [])

    def test_lang_alternates_canonical_and_picker(self):
        self.template(
            HEAD + "{{alternates}}<link rel=\"canonical\" href=\"{{canonical}}\">"
            "</head><body>{{picker}}</body></html>"
        )
        self.build()
        page = self.built_page("it/index.html")
        base = "https://andrianleah.github.io/xtra-tv/"
        self.assertIn(f'<link rel="alternate" hreflang="it" href="{base}it/">', page)
        self.assertIn(f'<link rel="alternate" hreflang="en" href="{base}">', page)
        self.assertIn(f'<link rel="alternate" hreflang="x-default" href="{base}">', page)
        self.assertIn(f'<link rel="canonical" href="{base}it/">', page)
        self.assertIn('<a href="../" data-lang="en">English</a>', page)
        self.assertIn('<a href="./" data-lang="it">Italiano</a>', page)
        self.assertIn('<a href="it/" data-lang="it">Italiano</a>', self.built_page())

    def test_absolute_placeholder_gives_the_full_url(self):
        self.template(HEAD + '<meta property="og:image" content="{{abs:style.css}}"></head></html>')
        manifest = self.build(["en"])
        self.assertIn(
            f'content="https://andrianleah.github.io/xtra-tv/{manifest["style.css"]}"',
            self.built_page(),
        )

    def test_languages_placeholder_is_json_safe_in_a_script(self):
        write(self.site / "languages.json", json.dumps([{"code": "en", "name": "<En>", "dir": ""}]))
        self.template(HEAD + '</head><body><script type="application/json" id="languages">{{languages}}</script></body></html>')
        self.build(["en"])
        page = self.built_page()
        body = page.split('id="languages">')[1].split("</script>")[0]
        self.assertNotIn("<", body)
        self.assertEqual(json.loads(body), [{"code": "en", "name": "<En>", "dir": ""}])

    def test_language_names_placeholder_lists_every_language(self):
        self.template(HEAD + "</head><body>{{language-names}}</body></html>")
        self.build(["en"])
        self.assertIn(
            '<ul><li lang="en">English</li><li lang="it">Italiano</li></ul>',
            self.built_page(),
        )

    def test_language_name_placeholder_gives_the_page_own_language(self):
        write(self.site / "languages.json", json.dumps(LANGUAGES[:1] + [{"code": "it", "name": "<It>", "dir": "it"}]))
        self.template(HEAD + "</head><body><a>{{language-name}}</a></body></html>")
        self.build()
        self.assertIn("<a>English</a>", self.built_page())
        self.assertIn("<a>&lt;It&gt;</a>", self.built_page("it/index.html"))

    def test_space_placeholder_is_nothing_where_sentences_have_none_between(self):
        self.template(HEAD + "</head><body><b>a{{space}}b</b></body></html>")
        write(self.site / "languages.json", json.dumps(LANGUAGES[:1] + [{"code": "zh-TW", "name": "Zh", "dir": "zh-TW"}]))
        write(self.site / "i18n" / "zh-TW.json", (self.site / "i18n" / "en.json").read_text(encoding="utf-8"))
        self.build()
        self.assertIn("<b>a b</b>", self.built_page())
        self.assertIn("<b>ab</b>", self.built_page("zh-TW/index.html"))

    def test_sitemap_and_robots(self):
        self.build()
        sitemap = (self.out / "sitemap.xml").read_text()
        self.assertEqual(sitemap.count("<url>"), 2)
        self.assertIn("<loc>https://andrianleah.github.io/xtra-tv/it/</loc>", sitemap)
        self.assertIn('hreflang="en" href="https://andrianleah.github.io/xtra-tv/"', sitemap)
        self.assertTrue((self.out / "robots.txt").is_file())


    def test_css_url_to_a_missing_file_fails_the_build(self):
        write(self.site / "style.css", "a{background:url(fonts/gone.woff2)}")
        with self.assertRaises(ValueError) as caught:
            self.build()
        self.assertIn("fonts/gone.woff2", str(caught.exception))

    def test_css_url_that_is_not_a_file_of_the_site_is_left_alone(self):
        write(self.site / "style.css", "a{b:url(data:image/png;base64,AAAA)}c{d:url(#frag)}e{f:url(https://x.test/a.png)}")
        manifest = self.build()
        text = (self.out / manifest["style.css"]).read_text()
        self.assertIn("url(data:image/png;base64,AAAA)", text)
        self.assertIn("url(https://x.test/a.png)", text)

    def test_js_import_of_a_missing_file_fails_the_build(self):
        write(self.site / "a.js", 'import "./gone.js";')
        with self.assertRaises(ValueError) as caught:
            self.build()
        self.assertIn("gone.js", str(caught.exception))

    def test_build_refuses_an_out_that_holds_the_site_or_the_repository(self):
        repo = self.site.parent
        for out in (self.site, repo, repo.parent):
            with self.assertRaises(ValueError, msg=str(out)):
                build.build(self.site, out)
        (repo / ".git").mkdir()
        with self.assertRaises(ValueError):
            build.build(self.site, repo / ".git")
        holder = repo / "holder"
        (holder / ".git").mkdir(parents=True)
        with self.assertRaises(ValueError):
            build.build(self.site, holder)
        self.assertTrue((holder / ".git").is_dir())
        self.assertTrue((self.site / "index.html").is_file())

    def test_robots_gets_the_base_url(self):
        write(self.site / "robots.txt", "Sitemap: {{base-url}}sitemap.xml\n")
        self.build()
        self.assertEqual((self.out / "robots.txt").read_text(), f"Sitemap: {build.BASE_URL}sitemap.xml\n")


class RealNotFoundTests(unittest.TestCase):
    """The shipped 404.html, built with the real site's assets."""

    def test_real_404_links_its_css_through_the_base_and_links_home(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "out"
            manifest = build.build(Path(build.__file__).resolve().parent, out, ["en"])
            page = (out / "404.html").read_text(encoding="utf-8")
            self.assertIn('<base href="/xtra-tv/">', page)
            for sheet in ("tokens.css", "style.css"):
                self.assertIn(f'href="{manifest[sheet]}"', page)
            self.assertIn('href="./"', page)
            self.assertIn('name="robots" content="noindex"', page)
            self.assertNotIn("canonical", page)
            self.assertNotIn("alternate", page)
            self.assertEqual(
                [p for p in check.check_page(out, "404.html")], []
            )


class RealReportTests(unittest.TestCase):
    """The page that the code on the TV leads to: one for every language, whose words it all has."""

    @classmethod
    def setUpClass(cls):
        tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(tmp.cleanup)
        cls.out = Path(tmp.name) / "out"
        cls.site = Path(build.__file__).resolve().parent
        cls.manifest = build.build(cls.site, cls.out)
        cls.page = (cls.out / "report" / "index.html").read_text(encoding="utf-8")

    def test_it_has_every_language(self):
        words = json.loads(re.search(r'id="report-words">(.*?)</script>', self.page).group(1))
        codes = [lang["code"] for lang in json.loads((self.site / "languages.json").read_text(encoding="utf-8"))]
        self.assertEqual(sorted(codes), sorted(words))
        self.assertGreater(len(words["en"]), 20)

    def test_every_word_its_script_asks_for_is_there(self):
        script = (self.site / "report" / "report.js").read_text(encoding="utf-8")
        english = json.loads((self.site / "i18n" / "en.json").read_text(encoding="utf-8"))
        asked = set(re.findall(r'words\("([^"]+)"\)|showLead\("([^"]+)"', script))
        self.assertGreater(len(asked), 10)
        self.assertEqual([], [key for pair in asked for key in pair if key and f"report.{key}" not in english])

    def test_what_doesnt_come_is_not_the_browsers_age(self):
        """Before its scripts run the page has words of its own for both."""
        self.assertRegex(self.page, r'src="[^"]+report\.\w+\.js" onerror="withoutScripts\(\'unloaded\'\)"')
        self.assertRegex(self.page, r"<script nomodule>withoutScripts\(\);</script>")
        self.assertRegex(self.page, r'<span class="old">[^<]+</span><span class="not-loaded">[^<]+</span>')

    def test_a_browser_too_old_for_a_report_still_shows_that_it_is(self):
        """It says so with nothing it may not have: a rule with one selector it doesn't know would be dropped whole."""
        self.assertIn('addEventListener("unhandledrejection", function () { withoutScripts(); });', self.page)
        script = (self.site / "report" / "report.js").read_text(encoding="utf-8")
        for name in ("showLead", "showNothing"):
            self.assertNotRegex(re.search(rf"{name}\(\.\.\.\w+\) .*?\n\}}\n", script, re.S).group(0), "replaceChildren|replaceAll")
        hides = re.search(r"([^{}]*\.not-loaded[^{}]*)\{\s*display: none;", (self.site / "report" / "report.css").read_text(encoding="utf-8")).group(1)
        self.assertNotRegex(hides, r":is\(|:not\([^)]*,")

    def test_nobody_finds_it_but_with_a_code(self):
        self.assertIn('name="robots" content="noindex"', self.page)
        self.assertNotIn("report", (self.out / "sitemap.xml").read_text(encoding="utf-8"))

    def test_the_words_of_the_reports_come_from_the_file_the_app_packs_with(self):
        self.assertIn(f'href="../{self.manifest["report/words/words-1.txt"]}" as="fetch"', self.page)
        self.assertEqual((self.site / "report" / "words" / "words-1.txt").read_bytes(), (self.out / self.manifest["report/words/words-1.txt"]).read_bytes())

    def test_released_words_never_change(self):
        """A TV goes on packing with the list it was built with. Better words are a new file, with its own line here."""
        released = {"words-1.txt": "92dd5f17cd757d45e89106e54a88e0976e866ba6ae71f72d74c495b09f555693"}
        words = self.site / "report" / "words"
        self.assertEqual(released, {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in words.iterdir()})

    def test_a_code_opened_with_its_mark_written_out_gets_there(self):
        cut = re.search(r"const cut = /(.*)/\.exec", (self.out / "404.html").read_text(encoding="utf-8")).group(1).replace("\\/", "/")
        self.assertEqual(("/xtra-tv/report/", "123"), re.match(cut, "/xtra-tv/report/%23123").groups())
        for other in ("/xtra-tv/report/other", "//example.com/report/%23123", "/xtra-tv/x/report/%23123"):
            self.assertIsNone(re.match(cut, other))


class RealIndexTests(unittest.TestCase):
    SITE = Path(build.__file__).resolve().parent

    def setUp(self):
        self.template = (self.SITE / "index.html").read_text(encoding="utf-8")
        self.css = (self.SITE / "style.css").read_text(encoding="utf-8")

    def part(self, name):
        return (self.SITE / "parts" / f"{name}.html").read_text(encoding="utf-8")

    def test_the_redirect_waits_for_nothing(self):
        order = [self.template.index(f"{{{{a:{name}}}}}") for name in ("language.js", "app.js", "light.js")]
        self.assertEqual(sorted(order), order)
        self.assertNotRegex((self.SITE / "language.js").read_text(encoding="utf-8"), r"(?m)^import ")

    def test_lists_keep_their_role_where_the_style_removes_the_bullets(self):
        lists = [tag for part in ("hero", "index", "evening", "chat", "pieces", "install")
                 for tag in re.findall(r"<[ou]l [^>]*>", self.part(part))]
        self.assertGreater(len(lists), 5)
        self.assertEqual([], [tag for tag in lists if 'role="list"' not in tag])

    def test_the_index_button_is_named_by_the_nav_label_then_the_section(self):
        self.assertRegex(self.part("index"), r'class="visually-hidden">\{\{t:nav\.label\}\} </span><span class="index-now">')

    def test_a_page_whose_scripts_dont_come_is_the_one_without_them(self):
        self.assertRegex(self.template, r'src="\{\{a:app\.js\}\}" onerror="withoutScripts\(\)"')
        self.assertLess(self.template.index("function withoutScripts()"), self.template.index("{{a:app.js}}"))
        for part in ("hero", "evening", "chat"):
            self.assertIn("<noscript><img ", self.part(part))

    def test_wide_pages_scroll_clear_of_the_fixed_index(self):
        self.assertRegex(self.css, r"min-width: 1320px\) \{\s*/\*[^*]*\*/\s*\.js \{\s*scroll-padding-top: calc\(")


class CheckTests(SiteCase):
    def broken(self, html):
        """Build a page from `html` (inside the body) and return the problems."""
        self.template(HEAD + "</head><body>" + html + "</body></html>")
        self.build(["en"])
        return self.problems()

    def assertProblem(self, problems, text):
        self.assertTrue(any(text in p for p in problems), f"{text!r} not in {problems}")

    def test_clean_build_has_no_problems(self):
        self.build()
        self.assertEqual(self.problems(), [])

    def test_check_absolute_path(self):
        self.assertProblem(self.broken('<img src="/x.png" alt="x">'), "/x.png")

    def test_check_key_mismatch(self):
        self.build()
        self.strings("it", {})
        self.assertProblem(self.problems(), "meta.title")

    def test_check_empty_string(self):
        self.build()
        self.strings("it", {"meta.title": " "})
        self.assertProblem(self.problems(), "empty")

    def test_check_css_url_to_a_missing_file(self):
        manifest = self.build()
        (self.out / manifest["fonts/a.woff2"]).unlink()
        self.assertProblem(self.problems(), "points at")
        self.assertProblem(self.problems(), "a.")

    def test_check_js_import_of_a_missing_file(self):
        write(self.site / "a.js", 'import "./b.js";')
        write(self.site / "b.js", "export const x = 1;")
        self.template(HEAD + '<script type="module" src="{{a:a.js}}"></script></head><body></body></html>')
        manifest = self.build(["en"])
        (self.out / manifest["b.js"]).unlink()
        self.assertProblem(self.problems(), "points at")

    def test_check_a_missing_folder_or_one_with_no_page_is_a_problem(self):
        self.assertProblem(check.check(self.out / "nowhere", self.site), "not a folder")
        self.out.mkdir()
        self.assertProblem(check.check(self.out, self.site), "no page")

    def test_check_exits_non_zero_for_a_missing_folder(self):
        argv = sys.argv
        self.addCleanup(setattr, sys, "argv", argv)
        sys.argv = ["check.py", str(self.out / "nowhere")]
        self.assertEqual(check.main(), 1)

    def test_check_broken_link(self):
        self.assertProblem(self.broken('<a href="missing.html">x</a>'), "missing.html")

    def test_check_working_links(self):
        write(self.site / "style.css", "")
        self.assertEqual(self.broken('<a href="#top">a</a><a href="./">b</a><a href="https://x.org/y">c</a>'), [])

    def test_check_img_without_alt(self):
        self.assertProblem(self.broken('<img src="data:,x">'), "alt")
        self.assertProblem(self.broken('<img src="data:,x" alt="">'), "alt")
        self.assertEqual(self.broken('<img src="data:,x" alt="" aria-hidden="true">'), [])

    def test_check_download_link(self):
        self.assertProblem(self.broken('<a data-download href="https://x.org/a.apk">d</a>'), "data-download")
        self.assertEqual(self.broken(f'<a data-download href="{APK}">d</a>'), [])

    def image(self, size, attrs=""):
        write(self.site / "big.png", b"x" * size)
        return f'<img src="{{{{a:big.png}}}}" alt="x" {attrs}>'

    def test_check_budget(self):
        problems = self.broken(self.image(2_100_000))
        self.assertProblem(problems, "page budget")
        problems = self.broken(self.image(600_000))
        self.assertProblem(problems, "first-screen budget")
        self.assertFalse(any("page budget" in p for p in problems))

    def test_check_budget_lazy_image_is_off_the_first_screen(self):
        problems = self.broken(self.image(600_000, 'loading="lazy"'))
        self.assertEqual(problems, [])

    def test_check_budget_counts_only_the_first_srcset_candidate(self):
        write(self.site / "small.png", b"x" * 10)
        write(self.site / "huge.png", b"x" * 2_100_000)
        html = '<img src="{{a:small.png}}" srcset="{{a:small.png}} 1x, {{a:huge.png}} 2x" alt="x">'
        self.assertEqual(self.broken(html), [])

    def test_check_budget_skips_lazy_images_in_hidden_elements(self):
        html = "<div hidden>" + self.image(2_100_000, 'loading="lazy"') + "</div>"
        self.assertEqual(self.broken(html), [])
        html = "<div hidden>" + self.image(2_100_000) + "</div>"
        self.assertProblem(self.broken(html), "page budget")
        html = "<div>" + self.image(2_100_000, 'loading="lazy"') + "</div>"
        self.assertProblem(self.broken(html), "page budget")

    def test_what_waits_is_off_the_first_screen(self):
        """The page counts it, the first screen doesn't: what a dynamic import, `data-src-later`, a `data-later` stylesheet
        or a <noscript> brings. What `data-src` names is fetched at once."""
        write(self.site / "late.js", 'export const l = "' + "x" * 600_000 + '";')
        write(self.site / "app.js", 'if (1) import("./late.js");')
        write(self.site / "late.css", '.a::after { content: "' + "x" * 600_000 + '" }')
        write(self.site / "big.png", b"x" * 600_000)
        waits = ['<script type="module" src="{{a:app.js}}"></script>', '<i hidden data-src-later="{{a:big.png}}"></i>',
                 '<link rel="stylesheet" href="{{a:late.css}}" data-later>', '<noscript><img src="{{a:big.png}}" alt="x"></noscript>']
        for html in waits:
            self.assertEqual([], self.broken(html), html)
        problems = self.broken('<i hidden data-src="{{a:big.png}}"></i>')
        self.assertProblem(problems, "first-screen budget")
        self.assertProblem(self.broken(self.image(2_100_000).replace("src", "data-src-later").replace("img", "i")), "page budget")

    def test_a_missing_file_that_waits_is_a_broken_link(self):
        for name in ("data-src", "data-src-later"):
            self.assertProblem(self.broken(f'<i hidden {name}="gone.webp"></i>'), "broken link gone.webp")


if __name__ == "__main__":
    unittest.main()
