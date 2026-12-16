"""Builds the landing site: one page per language and the hashed assets.

Standard library only. Run `python -I site/build.py --out build/site`.
"""

import argparse
import hashlib
import html
import json
import posixpath
import re
import shutil
import sys
from pathlib import Path

BASE_URL = "https://andrianleah.github.io/xtra-tv/"
BASE_PATH = "/xtra-tv/"

# What is not an asset: templates, strings, tools, tests and the files copied as they are.
NOT_ASSETS_DIRS = {"i18n", "tools", "tests", "__pycache__"}
NOT_ASSETS_SUFFIXES = {".html", ".py", ".mjs", ".md"}
NOT_ASSETS_NAMES = {"languages.json", "robots.txt"}

PLACEHOLDER = re.compile(r"\{\{([a-z-]+)(?::([^{}]*))?\}\}")
CSS_URL = re.compile(r"""(url\(\s*)(["']?)([^)"']+)\2(\s*\))""")
JS_SPECIFIER = re.compile(r"""(\bfrom\s*|\bimport\s*\(?\s*)(["'])(\.{1,2}/[^"']+)\2""")


def hashed_name(name: str, data: bytes) -> str:
    """`<stem>.<first 10 hex of sha256><suffix>`."""
    path = Path(name)
    digest = hashlib.sha256(data).hexdigest()[:10]
    return f"{path.stem}.{digest}{path.suffix}"


def is_asset(relative: Path) -> bool:
    return not (
        relative.parts[0] in NOT_ASSETS_DIRS
        or relative.suffix in NOT_ASSETS_SUFFIXES
        or relative.name in NOT_ASSETS_NAMES
    )


def find_assets(site: Path) -> list[str]:
    """Logical paths (posix, relative to the site) of every asset, sorted."""
    return sorted(
        path.relative_to(site).as_posix()
        for path in site.rglob("*")
        if path.is_file() and is_asset(path.relative_to(site))
    )


class Assets:
    """The site's assets, hashed on demand: a file's hash needs its dependencies' names first."""

    def __init__(self, site: Path):
        self.site = site
        self.logical = set(find_assets(site))
        self.content: dict[str, bytes] = {}
        self.names: dict[str, str] = {}
        self._pending: list[str] = []

    def hashed(self, logical: str) -> str:
        """The asset's hashed path relative to `assets/`; its content is stored in `self.content`."""
        if logical not in self.names:
            if logical in self._pending:
                raise ValueError(f"assets import each other: {' -> '.join(self._pending + [logical])}")
            self._pending.append(logical)
            data = self.rewritten(logical, (self.site / logical).read_bytes())
            self._pending.pop()
            folder = posixpath.dirname(logical)
            name = hashed_name(posixpath.basename(logical), data)
            self.names[logical] = posixpath.join(folder, name)
            self.content[logical] = data
        return self.names[logical]

    def rewritten(self, logical: str, data: bytes) -> bytes:
        """CSS `url()` and JS module specifiers pointing at other assets get their hashed names."""
        suffix = posixpath.splitext(logical)[1]
        if suffix == ".css":
            pattern, group, keep_dot = CSS_URL, 3, False
        elif suffix in (".js", ".mjs"):
            pattern, group, keep_dot = JS_SPECIFIER, 3, True
        else:
            return data
        folder = posixpath.dirname(logical)

        def replace(match: re.Match) -> str:
            url = match.group(group)
            if suffix == ".css" and (url.startswith(("#", "/")) or re.match(r"[a-z][a-z0-9+.-]*:", url, re.I)):
                return match.group(0)  # a data: URI, another site, a fragment: not a file of the site
            target = posixpath.normpath(posixpath.join(folder, url))
            if target not in self.logical:
                raise ValueError(f"{logical} points at {url}, which is not an asset of the site")
            new = posixpath.relpath(self.hashed(target), folder or ".")
            if keep_dot and not new.startswith("."):
                new = "./" + new
            return match.group(0).replace(match.group(group), new, 1)

        return pattern.sub(replace, data.decode("utf-8")).encode("utf-8")

    def manifest(self) -> dict[str, str]:
        return {logical: "assets/" + self.hashed(logical) for logical in sorted(self.logical)}


class Page:
    """What a template needs to know to become one language's page."""

    def __init__(self, language: dict, strings: dict, manifest: dict, languages: list, built: list):
        self.language = language
        self.strings = strings
        self.manifest = manifest
        self.languages = languages
        self.built = built
        folder = language["dir"]
        self.depth = folder.count("/") + 1 if folder else 0
        self.root = "../" * self.depth

    def render(self, template: str) -> str:
        return PLACEHOLDER.sub(self.expand, template)

    def expand(self, match: re.Match) -> str:
        name, argument = match.group(1), match.group(2)
        handler = getattr(self, "p_" + name.replace("-", "_"), None)
        if handler is None:
            raise ValueError(f"unknown placeholder {match.group(0)}")
        return handler(argument)

    def p_t(self, key: str) -> str:
        if key not in self.strings:
            raise KeyError(f"missing key {key!r} in {self.language['code']}")
        return html.escape(self.strings[key]).replace("\n", "<br>")

    def asset(self, logical: str) -> str:
        if logical not in self.manifest:
            raise KeyError(f"no asset {logical!r}")
        return self.manifest[logical]

    def p_a(self, logical: str) -> str:
        return self.root + self.asset(logical)

    def p_abs(self, logical: str) -> str:
        return BASE_URL + self.asset(logical)

    def p_lang(self, _) -> str:
        return self.language["code"]

    def p_canonical(self, _) -> str:
        return page_url(self.language)

    def p_alternates(self, _) -> str:
        links = [
            f'<link rel="alternate" hreflang="{lang["code"]}" href="{page_url(lang)}">'
            for lang in self.languages
        ]
        links.append(f'<link rel="alternate" hreflang="x-default" href="{BASE_URL}">')
        return "\n".join(links)

    def p_picker(self, _) -> str:
        items = []
        for lang in self.languages:
            if lang["code"] not in self.built:
                continue
            if lang["code"] == self.language["code"]:
                href = "./"
            else:
                href = self.root + (lang["dir"] + "/" if lang["dir"] else "")
            items.append(
                f'<li><a href="{href}" data-lang="{lang["code"]}">{html.escape(lang["name"])}</a></li>'
            )
        return "<ul>" + "".join(items) + "</ul>"

    def p_languages(self, _) -> str:
        """The languages as JSON, safe inside a `<script type="application/json">`."""
        return json.dumps(self.languages, ensure_ascii=False).replace("<", "\\u003c")

    def p_language_name(self, _) -> str:
        """The page's own language, in its own name."""
        return html.escape(self.language["name"])

    def p_language_names(self, _) -> str:
        items = "".join(
            f'<li lang="{lang["code"]}">{html.escape(lang["name"])}</li>' for lang in self.languages
        )
        return f"<ul>{items}</ul>"


def page_url(language: dict) -> str:
    return BASE_URL + (language["dir"] + "/" if language["dir"] else "")


def write(path: Path, content) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(content, str):
        path.write_text(content, encoding="utf-8", newline="\n")
    else:
        path.write_bytes(content)


def sitemap(languages: list) -> str:
    alternates = "".join(
        f'<xhtml:link rel="alternate" hreflang="{lang["code"]}" href="{page_url(lang)}"/>'
        for lang in languages
    ) + f'<xhtml:link rel="alternate" hreflang="x-default" href="{BASE_URL}"/>'
    urls = "\n".join(
        f"<url><loc>{page_url(lang)}</loc>{alternates}</url>" for lang in languages
    )
    return (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" '
        'xmlns:xhtml="http://www.w3.org/1999/xhtml">\n' + urls + "\n</urlset>\n"
    )


def add_base(template: str) -> str:
    if "<head>" not in template:
        raise ValueError("404.html needs a <head> for its <base>")
    return template.replace("<head>", f'<head>\n<base href="{BASE_PATH}">', 1)


def check_out(site: Path, out: Path) -> None:
    """Refuses an `out` the build would delete: the repository, the site, or a folder holding either (or a `.git`)."""
    site, out = site.resolve(), out.resolve()
    repo = site.parent
    if out in (site, repo) or ".git" in out.parts or site.is_relative_to(out) or (out / ".git").exists() or (out / "site").exists():
        raise ValueError(f"refusing to build into {out}: it is, or holds, the site or the repository")


def build(site: Path, out: Path, codes: list[str] | None = None) -> dict[str, str]:
    """Builds the languages in `codes` (default: every one with an `i18n/<code>.json`).

    Returns the manifest: logical asset path to hashed path (`style.css` to `assets/style.<hash>.css`).
    """
    languages = json.loads((site / "languages.json").read_text(encoding="utf-8"))
    if codes is None:
        codes = [lang["code"] for lang in languages if (site / "i18n" / f"{lang['code']}.json").is_file()]
    assets = Assets(site)
    manifest = assets.manifest()

    check_out(site, out)
    if out.exists():
        shutil.rmtree(out)
    for logical, data in assets.content.items():
        write(out / "assets" / assets.names[logical], data)

    template = (site / "index.html").read_text(encoding="utf-8")
    for lang in languages:
        if lang["code"] in codes:
            strings = json.loads((site / "i18n" / f"{lang['code']}.json").read_text(encoding="utf-8"))
            page = Page(lang, strings, manifest, languages, codes)
            write(out / lang["dir"] / "index.html", page.render(template))

    english = next(lang for lang in languages if lang["code"] == "en")
    strings = json.loads((site / "i18n" / "en.json").read_text(encoding="utf-8"))
    not_found = (site / "404.html").read_text(encoding="utf-8")
    write(out / "404.html", Page(english, strings, manifest, languages, codes).render(add_base(not_found)))

    robots = (site / "robots.txt").read_text(encoding="utf-8").replace("{{base-url}}", BASE_URL)
    write(out / "robots.txt", robots)
    write(out / "sitemap.xml", sitemap(languages))
    return manifest


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", default="build/site", type=Path)
    args = parser.parse_args()
    manifest = build(Path(__file__).resolve().parent, args.out)
    print(f"built {len(manifest)} assets into {args.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
