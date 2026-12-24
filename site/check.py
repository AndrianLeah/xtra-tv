"""Checks a built landing site and lists what is wrong with it.

Standard library only. Run `python -I site/check.py build/site`; it exits 1 on any problem.
"""

import json
import posixpath
import re
import sys
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit

APK_URL = "https://github.com/AndrianLeah/xtra-tv/releases/latest/download/xtra-tv.apk"
PAGE_BUDGET = 2_000_000
FIRST_SCREEN_BUDGET = 500_000

LINK_ATTRIBUTES = ("src", "href", "poster", "data-src", "data-src-later")
LOADED_LINK_RELS = {"stylesheet", "icon", "apple-touch-icon", "preload", "modulepreload", "manifest"}
VOID_TAGS = {"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "source", "track", "wbr"}

CSS_URL = re.compile(r"""url\(\s*["']?([^)"']+)["']?\s*\)""")
JS_SPECIFIER = re.compile(r"""(?:\bfrom\s*|\bimport\s*(\()?\s*)["'](\.{1,2}/[^"']+)["']""")


class Reference:
    """A file a page points to, whether the browser loads it, and whether it does so after the first screen (`lazy`)."""

    def __init__(self, url: str, loaded: bool, lazy: bool = False, hidden: bool = False):
        self.url, self.loaded, self.lazy, self.hidden = url, loaded, lazy, hidden


class PageParser(HTMLParser):
    """Collects a page's links, images and the files it loads."""

    def __init__(self):
        super().__init__()
        self.references: list[Reference] = []
        self.problems: list[str] = []
        self._open: list[tuple[str, bool]] = []  # (tag, hidden)

    @property
    def hidden(self) -> bool:
        return any(hidden for _, hidden in self._open)

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        hidden = "hidden" in attrs
        if tag not in VOID_TAGS:
            self._open.append((tag, hidden))
        inside_hidden = self.hidden or (hidden and tag in VOID_TAGS)
        if tag == "img":
            self.check_img(attrs)
        if "data-download" in attrs and attrs.get("href") != APK_URL:
            self.problems.append(f"data-download link goes to {attrs.get('href')!r}, not the APK")
        self.collect(tag, attrs, inside_hidden)

    def handle_startendtag(self, tag, attrs):
        self.handle_starttag(tag, attrs)
        if tag not in VOID_TAGS:
            self.handle_endtag(tag)

    def handle_endtag(self, tag):
        for index in range(len(self._open) - 1, -1, -1):
            if self._open[index][0] == tag:
                del self._open[index:]
                return

    def check_img(self, attrs):
        src = attrs.get("src") or attrs.get("srcset") or "?"
        if "alt" not in attrs:
            self.problems.append(f"img {src[:60]!r} has no alt")
        elif not attrs["alt"].strip() and attrs.get("aria-hidden") != "true":
            self.problems.append(f"img {src[:60]!r} has an empty alt without aria-hidden=\"true\"")

    def collect(self, tag, attrs, hidden):
        """Records every link and, for what the page loads, a reference the budget counts. After the first screen come lazy
        pictures, a `data-later` stylesheet (it stands before its section), and what only a page without scripts loads."""
        lazy = attrs.get("loading") == "lazy"
        waits = "data-later" in attrs or any(name == "noscript" for name, _ in self._open)
        rels = set((attrs.get("rel") or "").split())
        for name in LINK_ATTRIBUTES:
            value = attrs.get(name)
            if not value:
                continue
            if tag == "a" or (tag == "link" and name == "href" and not rels & LOADED_LINK_RELS):
                loaded = False
            else:
                loaded = True
            if waits or name == "data-src-later":
                self.references.append(Reference(value, loaded, True))
            else:
                self.references.append(Reference(value, loaded, lazy, hidden))
        if attrs.get("srcset"):
            candidates = [c.strip().split()[0] for c in attrs["srcset"].split(",") if c.strip()]
            for position, url in enumerate(candidates):
                # Only the first candidate is counted; the rest are only checked as links.
                self.references.append(Reference(url, position == 0, lazy, hidden))


def is_external(url: str) -> bool:
    return bool(urlsplit(url).scheme) or url.startswith("//")


def resolve(url: str, page: str) -> str | None:
    """The site-relative path a link on `page` points at; None when it is not a file of the site."""
    if is_external(url) or url.startswith("#") or not url.strip():
        return None
    path = unquote(urlsplit(url).path)
    if not path:
        return None
    folder = posixpath.dirname(page)
    return posixpath.normpath(posixpath.join(folder, path)) + ("/" if path.endswith("/") else "")


def find_file(out: Path, target: str) -> Path | None:
    """The file `target` names: a directory means its `index.html`."""
    if target.startswith(".."):
        return None
    path = out / target
    if target.endswith("/") or path.is_dir():
        path = path / "index.html"
    return path if path.is_file() else None


def dependencies(path: Path, target: str) -> list[tuple[str, bool]]:
    """Site-relative paths of the files a CSS or JS file loads, each with whether it waits (a dynamic import)."""
    text = path.read_text(encoding="utf-8", errors="replace")
    if path.suffix == ".css":
        urls = [(url, False) for url in CSS_URL.findall(text)]
    elif path.suffix in (".js", ".mjs"):
        urls = [(url, bool(dynamic)) for dynamic, url in JS_SPECIFIER.findall(text)]
    else:
        return []
    found = [(resolve(url, target), waits) for url, waits in urls]
    return [(path, waits) for path, waits in found if path]


def page_files(out: Path, page: str, references: list[Reference], count_lazy: bool, missing: list[str] | None = None) -> dict[str, Path]:
    """The files the page loads (with what its CSS and JS load), by site-relative path.

    A file its CSS or JS points at that is not there goes to `missing` as "<file> points at <target>".
    """
    files: dict[str, Path] = {}
    queue: list[tuple[str, str | None]] = []
    for ref in references:
        if not ref.loaded or (ref.hidden and ref.lazy) or (ref.lazy and not count_lazy):
            continue
        target = resolve(ref.url, page)
        if target:
            queue.append((target, None))
    while queue:
        target, via = queue.pop()
        path = find_file(out, target)
        if path is None:
            if via is not None and missing is not None:
                missing.append(f"{via} points at {target}, which is missing")
            continue
        if target in files:
            continue
        files[target] = path
        queue.extend((dep, target) for dep, waits in dependencies(path, target) if count_lazy or not waits)
    return files


def check_budget(out: Path, page: str, references: list[Reference]) -> list[str]:
    own = (out / page).stat().st_size
    problems = []
    for count_lazy, limit, name in ((True, PAGE_BUDGET, "page"), (False, FIRST_SCREEN_BUDGET, "first-screen")):
        files = page_files(out, page, references, count_lazy)
        total = own + sum(path.stat().st_size for path in files.values())
        if total > limit:
            problems.append(f"{page}: {name} budget is {limit} bytes, the page weighs {total}")
    return problems


def check_links(out: Path, page: str, references: list[Reference]) -> list[str]:
    problems = []
    is_404 = page == "404.html"
    for ref in references:
        url = ref.url
        if url.startswith("/") and not url.startswith("//"):
            if not is_404:
                problems.append(f"{page}: root-relative path {url}")
            continue
        target = resolve(url, page)
        if target and find_file(out, target) is None:
            problems.append(f"{page}: broken link {url}")
    return problems


def check_dependencies(out: Path, page: str, references: list[Reference]) -> list[str]:
    missing: list[str] = []
    page_files(out, page, references, True, missing)
    return [f"{page}: {problem}" for problem in sorted(set(missing))]


def check_page(out: Path, page: str) -> list[str]:
    parser = PageParser()
    parser.feed((out / page).read_text(encoding="utf-8"))
    parser.close()
    problems = [f"{page}: {problem}" for problem in parser.problems]
    problems += check_links(out, page, parser.references)
    problems += check_dependencies(out, page, parser.references)
    problems += check_budget(out, page, parser.references)
    return problems


def check_strings(site: Path) -> list[str]:
    """Every language has English's keys, and no string is empty."""
    files = sorted((site / "i18n").glob("*.json"))
    strings = {f.stem: json.loads(f.read_text(encoding="utf-8")) for f in files}
    problems = []
    english = strings.get("en", {})
    for code, table in strings.items():
        for key in sorted(english.keys() - table.keys()):
            problems.append(f"i18n/{code}.json lacks the key {key}")
        for key in sorted(table.keys() - english.keys()):
            problems.append(f"i18n/{code}.json has the key {key}, which en.json lacks")
        for key, value in table.items():
            if not str(value).strip():
                problems.append(f"i18n/{code}.json: {key} is empty")
    return problems


def check(out: Path, site: Path) -> list[str]:
    """The problems found in the built site `out`, using `site` for the strings."""
    problems = check_strings(site)
    if not out.is_dir():
        return problems + [f"{out} is not a folder: nothing was built"]
    if not any(out.rglob("*.html")):
        return problems + [f"{out} has no page"]
    for path in sorted(out.rglob("*.html")):
        problems += check_page(out, path.relative_to(out).as_posix())
    return problems


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: check.py <built site folder>", file=sys.stderr)
        return 2
    problems = check(Path(sys.argv[1]), Path(__file__).resolve().parent)
    for problem in problems:
        print(problem)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
