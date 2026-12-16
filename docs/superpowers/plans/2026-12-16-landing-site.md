# Xtra TV Landing Site Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Publish the validated landing mockup (`design/landing.figcraft`) as a static site on GitHub Pages, in the app's 15 languages, with the mark's beams drawn live in a canvas.

**Architecture:**
- `site/` holds:
  - one HTML template;
  - one stylesheet on generated tokens;
  - two ES modules (`light.js`, `app.js`);
  - one strings file per language;
  - committed pictures and fonts.
- `site/build.py` (Python standard library only) writes the 15 pages and the hashed assets to `build/site/`, and `site/check.py` gates them.
- A GitHub Actions workflow builds, checks and deploys on a push to `main`.

**Tech Stack:** HTML, CSS, JavaScript ES modules (no npm), Python 3 standard library, `node --test` (built into Node 22), headless Chrome for screenshots (local only), `figcraft-cli`, Pillow and fonttools (local export only).

**Spec:** `docs/superpowers/specs/2026-12-16-landing-site-design.md`

## Global Constraints

**Hosting**
- Hosted at `https://andrianleah.github.io/xtra-tv/`.
- Every link and asset path is relative. The one exception is `404.html`, which carries `<base href="/xtra-tv/">`.
- The Download links point to `https://github.com/AndrianLeah/xtra-tv/releases/latest/download/xtra-tv.apk`.

**Files**
- Every built asset's name carries a hash of its content.
- No npm dependencies.
- CI uses Python 3's standard library and Node, both already on `ubuntu-latest`.

**Tokens**
- Every Page-mode and Scale-mode variable of `design/landing.figcraft` is a custom property: `/` and `.` become `-`, and the name gets a `--` prefix (`md.sys.color/primary` → `--md-sys-color-primary`).
- Desktop is `:root`; Mobile applies under 900 px.
- The stylesheet writes no length, colour, time or easing by hand: only `var(--…)`, %, viewport units, 0 and plain numbers.

**Look**
- Pure #000.
- Violet only for the action and the focus; magenta only for channel points; streamers' colours only inside the TV pictures.
- Content is at most 1440 wide (1328 inside).
- Never Twitch's logo, glitch or #9146FF. No real streamers and no real emotes.

**Fonts**
- Bricolage Grotesque and Rethink Sans as subset WOFF2: Basic Latin, Latin-1 Supplement, Latin Extended-A, General Punctuation, Currency Symbols and Arrows.
- Each ships with its OFL text from `third_party/fonts/`.
- Other scripts use the system's fonts.

**Languages**
| Code | Name | Folder |
|---|---|---|
| `en` | English | the root |
| `it` | Italiano | `it` |
| `es` | Español | `es` |
| `pt-BR` | Português (Brasil) | `pt-BR` |
| `fr` | Français | `fr` |
| `de` | Deutsch | `de` |
| `nl` | Nederlands | `nl` |
| `pl` | Polski | `pl` |
| `tr` | Türkçe | `tr` |
| `ru` | Русский | `ru` |
| `uk` | Українська | `uk` |
| `ja` | 日本語 | `ja` |
| `ko` | 한국어 | `ko` |
| `zh-CN` | 简体中文 | `zh-CN` |
| `zh-TW` | 繁體中文 | `zh-TW` |

**Budget**
- A whole page at 1440 × 900, scale 1, counting everything: at most 2 000 000 bytes.
- The first screen (assets that are not `loading="lazy"`): at most 500 000 bytes.

**Copy**
- The English copy is the design file's text (also in `.superpowers/landing/page.py`'s constants).
- "about 15 seconds behind". The player's first button is "Chat".

**Git**
- Branch `landing-site`.
- `.\gradlew test :app:assembleDebug` is not needed for commits that touch only `site/`, `docs/` or `.github/workflows/pages.yml`.
- Run `python -I -m unittest discover site` and `node --test site/tests/` before each commit.
- No AI attribution in commits.

## Review Focus

1. **Browser languages arrive as regional tags.** `de-AT`, `pt-PT`, `zh-HK`, `zh-Hant-TW` and `en-GB` must land on `de`, `pt-BR`, `zh-TW`, `zh-TW` and `en`; an unsupported one falls back to English. Pinned in Task 5.
2. **A visitor who picked English stays on English.** A stored choice wins over the browser's language at the root. Pinned in Task 5.
3. **Phones change the window's height while scrolling** (the address bar). The light redraws only when the width changes. Pinned in Task 4.
4. **A 404 under a nested path** (`/xtra-tv/it/old-page`) must still load its CSS and fonts. Pinned in Task 1.
5. **A picture without an alt.** Every `<img>` has an alt: non-empty, or empty with `aria-hidden="true"` for glows. Pinned in Task 1.

---

### Task 1: Build and checks

**Files:**
- Create: `site/build.py`, `site/check.py`, `site/test_site.py`, `site/languages.json`, `site/robots.txt`, `site/404.html`, `site/index.html` (a minimal template; Task 3 fills it), `site/i18n/en.json` (two keys for now: `meta.title`, `meta.description`).

**Interfaces:**
- Produces:
  - `site/languages.json`: a list of `{"code", "name", "dir"}` in the order of the table above (`dir` `""` for `en`).
  - `build(site: Path, out: Path, codes: list[str] | None = None) -> dict[str, str]`. It builds the languages named, or all whose `i18n/<code>.json` exists, and returns the manifest, logical asset path → hashed path (`style.css` → `assets/style.3f9a0c1b2d.css`).
  - `hashed_name(name: str, data: bytes) -> str` gives `<stem>.<first 10 hex of sha256><suffix>`.
  - **Template placeholders:**
    - `{{t:key}}`: the string, HTML-escaped, with `\n` → `<br>`;
    - `{{a:path}}`: the hashed asset path, prefixed with `../` once per folder level;
    - `{{lang}}`;
    - `{{alternates}}`: `<link rel="alternate" hreflang>` for all 15, plus `x-default` → English;
    - `{{picker}}`: a `<ul>` of links, each language in its own name, `data-lang="<code>"`;
    - `{{canonical}}`.
  - In CSS files, `url(...)` references to other assets are rewritten to their hashed names.
  - A missing key raises `KeyError` naming the key and the language.
  - `check(out: Path, site: Path) -> list[str]` returns the problems; `python -I site/check.py build/site` exits 1 if there are any.
  - **Absolute URLs:** full `https://` URLs are allowed (canonical, `hreflang` alternates, `og:url`, `og:image`, the APK and the external links). Root-relative paths (`/…`) are not, except under 404's `<base>`.
  - **The build's outputs:**
    - `build/site/index.html`, `<dir>/index.html`;
    - `assets/…`;
    - `404.html` (English, with `<base href="/xtra-tv/">` and its asset paths written from the base);
    - `robots.txt`;
    - `sitemap.xml` (one `<url>` per language with `xhtml:link` alternates, base `https://andrianleah.github.io/xtra-tv/`).
- Consumes: nothing.

- [ ] **Step 1: Write the failing tests in `site/test_site.py`** (`unittest`). Each test builds a tiny fake site in a `tempfile.TemporaryDirectory`: a template, `en.json`, `it.json`, `style.css` with a `url(fonts/a.woff2)`, and the font.
  - `test_hashed_name_changes_with_content`: same bytes give the same name; one changed byte gives a different name; the stem and suffix are kept.
  - `test_subpage_assets_climb_one_level`: `it/index.html` contains `href="../assets/style.<hash>.css"` and that file exists.
  - `test_css_urls_are_hashed`: the built CSS contains `url(a.<hash>.woff2)` (or its folder-relative equivalent) and the font file exists.
  - `test_missing_key_fails`: a template with `{{t:nope}}` raises `KeyError` mentioning `nope` and `en`.
  - `test_404_has_base_and_passes_check`: `404.html` contains `<base href="/xtra-tv/">`, and `check()` reports nothing for it.
  - **`check()` rules,** each on a broken fixture:
    - `test_check_absolute_path`: `src="/x.png"` outside 404;
    - `test_check_key_mismatch`: `it.json` lacks a key;
    - `test_check_empty_string`;
    - `test_check_broken_link`: `href="missing.html"`;
    - `test_check_img_without_alt`: an `<img>` with no `alt`, or `alt=""` without `aria-hidden="true"`;
    - `test_check_download_link`: an element with `data-download` whose `href` is not the APK URL;
    - `test_check_budget`: a 2.1 MB image fails the page budget, and a 600 KB non-lazy image fails the first-screen budget. `srcset` candidates beyond the first are not counted.
- [ ] **Step 2: Run the tests and watch them fail.** `python -I -m unittest site.test_site -v` → errors: `build` and `check` not defined.
- [ ] **Step 3: Write the code.** Implement `site/build.py` and `site/check.py` with the interfaces above, and add `languages.json`, `robots.txt` (allow all, `Sitemap:` line), the minimal `index.html` and `404.html` templates, and `en.json`. Parse the HTML with `html.parser` in `check.py`; no regex on whole documents.
- [ ] **Step 4: Run the tests and see them pass.** `python -I -m unittest discover site -v` → all PASS. Then run `python -I site/build.py --out build/site` and `python -I site/check.py build/site`: exit 0, with English built and no problems.
- [ ] **Step 5: Commit.** `git add site .gitignore` (make sure `build/` is ignored), then commit with the message "The landing site's build: pages per language, hashed assets and the checks that gate them".

### Task 2: Tokens, pictures and fonts, exported from the design files

**Files:**
- Create:
  - `.superpowers/landing/export_site.py` (git-ignored, run by hand);
  - its outputs, which are committed:
    - `site/tokens.css`;
    - `site/img/*`;
    - `site/fonts/*.woff2`;
    - `site/fonts/OFL-BricolageGrotesque.txt`, `site/fonts/OFL-RethinkSans.txt`;
    - `site/fonts/SUBSET.md`.
- Test: `site/test_tokens.py`.

**Interfaces:**
- Produces:
  - **`site/tokens.css`:**
    - every Color-collection variable in its Page mode and every Scale variable in Desktop, under `:root`;
    - Scale's Mobile values under `@media (max-width: 899.98px) { :root { … } }`;
    - the TV, Streamer and Tone collections are not exported (the screens are pictures);
    - lengths get `px`, colours `#RRGGBB` or `#RRGGBBAA`, families are quoted, weights are numbers.
  - **The TV pictures**, `site/img/tv-<slug>-<width>.webp` (q 85). Each comes from the app's frame (`design/xtra-tv.figcraft`, ids from `.superpowers/design-system/d1/lib.py` `screens()`):
    | Slug | App frame |
    |---|---|
    | `live` | 29 |
    | `ad-break` | 50 |
    | `following` | 01 |
    | `popular` | 04 |
    | `points` | 28 |
    | `poll` | 45 |
    | `prediction` | 46 |
    | `whos-watching` | 26 |
    | `chat-beside` | 35 |
    | `chat-see-through` | 37 |
    | `chat-solid` | 38 |
    | `chat-past` | 59 |

    Each comes at two widths: 1×, the largest width the Desktop or Mobile frame shows that TV at (read from `design/landing.figcraft`'s Screens page); and 2×, `min(2 × 1×, 1920)`.
  - **The glows**, `site/img/glow-<slug>.webp`, made as `.superpowers/landing/glows.py` makes them, saved at a quarter of their size (they are blurred; CSS scales them up).
  - **The social card**, `site/img/social.jpg` (1280 × 640, q 88, from the landing's "Social preview — 1280×640" frame). It is JPG because link previews may not take WebP. **`site/img/mark.svg`** is a copy of `docs/images/mark.svg`.
  - **The fonts:**
    - `site/fonts/bricolage-grotesque-bold.woff2`;
    - `site/fonts/rethink-sans-{medium,semibold,bold}.woff2`;
    - each subset from `core/designsystem/src/main/res/font/*.ttf` with `pyftsubset --flavor=woff2 --layout-features='*' --unicodes=U+0000-017F,U+2000-206F,U+20A0-20CF,U+2190-21FF`.
    - `SUBSET.md` records the command and the date.
- Consumes: the two design files as they are on the branch, slimmed and with the emotes.

- [ ] **Step 1: Write the failing test in `site/test_tokens.py`.**
  - `test_tokens_have_the_page_values`: `tokens.css` contains `--md-sys-color-primary: #7A3CFA;` and `--md-sys-color-background: #000000;` in `:root`, and a `max-width: 899.98px` block that redefines at least one `--md-sys-typescale-` size.
  - `test_no_twitch_purple`: no file under `site/` contains `9146FF` (case-insensitive).
- [ ] **Step 2: Run it and watch it fail.** `python -I -m unittest site.test_tokens -v` → FAIL: no `tokens.css`.
- [ ] **Step 3: Write `export_site.py` and run it.**
  - Read the variables from the `.figcraft` zip's `document.json`.
  - Export with `figcraft-cli export`.
  - Resize and encode with Pillow; subset with fonttools.
  - Print each output's size.
- [ ] **Step 4: Run the test and see it pass,** then look.
  - `python -I -m unittest discover site -v` → PASS.
  - Open four TV pictures and two glows and check they show the app with the original emotes and "Chat".
  - `site/img` should total under 1.6 MB at 1×. If not, lower q to 80 and say so.
- [ ] **Step 5: Commit.** `git add site/tokens.css site/img site/fonts site/test_tokens.py`, with the message "The landing site's tokens, TV pictures and fonts, exported from the design files".

### Task 3: The page in English

**Files:**
- Modify: `site/index.html`, `site/i18n/en.json`.
- Create: `site/style.css`, `site/test_style.py`.

**Interfaces:**
- Consumes: Task 1's placeholders and Task 2's tokens, pictures and fonts.
- Produces:
  - **Section ids:** `top`, `no-ads`, `following`, `chat`, `points`, `people`, `tv`, `install`.
  - **Strings:** keys follow `<section>.<part>` (for example `hero.headline`, `noads.step.2`, `chat.tab.solid`, `tv.detail.oled.title`, `alt.tv.live`, `nav.chat`, `footer.unofficial`).
  - **Markup hooks** Tasks 4 and 5 rely on:
    - `<html class="no-js" lang>`, with an inline head script that swaps `no-js` for `js`;
    - `<canvas class="light" data-scene="hero|close" aria-hidden="true">` in the hero and in Install. Each canvas is positioned inside its section, not fixed, so it scrolls away with it;
    - in `<head>`: `og:title` and `og:description` from `og.title` and `og.description`, `og:image` (the absolute URL of the hashed `img/social.jpg`), `og:url`, `twitter:card` = `summary_large_image`;
    - each switcher is `<div data-switch>` with `role="tablist"` buttons (`role="tab"`, `aria-controls`) and `role="tabpanel"` pictures;
    - the index is `<nav class="index">` with links `href="#<id>"`, a `<button class="index-button" aria-expanded="false">` and the picker;
    - every arrow-key control has `data-focusable`;
    - Download links have `data-download`.
  - **Each TV:** a `<figure class="tv">` with:
    - the screen `<img>` (`srcset` 1×/2×, `alt` from `alt.tv.<slug>`, `loading="lazy"` below the first screen);
    - the glow `<img alt="" aria-hidden="true">`, blended with `mix-blend-mode: screen`.

- [ ] **Step 1: Write the failing tests in `site/test_style.py`.**
  - `test_style_uses_only_tokens`: the launcher's rule (`F:/Progetti/shield-launcher/site/test_style_tokens.py`; copy its patterns). In `style.css`, outside `@font-face`, no px, rem, em, ms or s, no easing keyword or curve, and no colour written out.
  - `test_every_var_is_defined`: every `var(--x)` in `style.css` is defined in `tokens.css`, or is one of `style.css`'s own custom properties declared in `:root`.
  - `test_every_section_is_in_the_page`: the built `index.html` has the eight ids above and two `data-download` links.
- [ ] **Step 2: Run them and watch them fail.** `python -I -m unittest site.test_style -v` → FAIL.
- [ ] **Step 3: Build the page.**
  - Lay it out as the file draws it: Hero, the seven sections and the Footer, from the Screens page's "Desktop — 1440" and "Mobile — 390" frames and the Components page's Hero, `Section/*`, Lit TV and Footer.
  - The copy goes into `en.json` verbatim from the file.
  - The type roles become classes bound to the `md.sys.typescale` and `xtra.typescale` properties.
  - `.no-js` hides the tabs and pills and shows each switcher's first picture. It also makes the index a plain, unfixed link list with no button.
- [ ] **Step 4: Run the tests and look.**
  - `python -I -m unittest discover site -v` → PASS.
  - `python -I site/build.py --out build/site` and `python -I site/check.py build/site` → exit 0.
  - Then capture `"C:/Program Files/Google/Chrome/Application/chrome.exe" --headless=new --hide-scrollbars --window-size=1440,9000 --screenshot=<scratch>/desk.png <file URL of build/site/index.html>` (and 390 wide).
  - Compare side by side with `.superpowers/landing/preview-desktop-1440.png` and `preview-mobile-390@2x.png`. Each section's order, alignment, sizes and spacing must read the same; fonts may render a little differently.
  - Save the pairs to `.superpowers/landing/site-check/` and list the differences you left in the report.
- [ ] **Step 5: Commit.** `git add site`, with the message "The landing page in English, laid out as the design file draws it".

### Task 4: The light

**Files:**
- Create:
  - `site/light.js`;
  - `site/light-noise.js` (generated);
  - `site/tools/light_noise.py`;
  - `site/tools/light_reference.py`;
  - `site/tests/light-reference.json` (generated);
  - `site/tests/light.test.mjs`.
- Modify: `site/index.html` (load `light.js` as a module), `site/style.css` (the fade).

**Interfaces:**
- Consumes: Task 3's `canvas.light[data-scene]`.
- Produces, from `site/light.js`:
  - `sceneFor(name: "hero" | "close", width: number) -> Scene`. A Scene is `{width, height, step, beams: [{a, b, wa, wb, colour, power, fade, seed}], flare, fade, fadeTop, shades}`, following `.superpowers/landing/beams.py`:
    - **Width ≥ 900:**
      - `hero` is `cross_beams(w, w/2, 510, 1040)`, height 900, step 2, flare 0.2, fade (720, 900), shades `(w/2, 270, 640, 180, .55)` and `(w/2, 430, 330, 30, .6)`;
      - `close` is `cross_beams(w, w/2, 560, 1040)`, height 900, fade (740, 900), fade_top (0, 150), shades `(w/2, 330, 700, 220, .65)` and `(w/2, 626, 330, 30, .6)`.
    - **Width < 900:** the `-mobile` values, with every x and every width multiplied by `s = w / 390` (clamped to 0.82–2.3), and step 1:
      - `hero`: cross at (w/2, 404), end 840, wa 18, wv 150, wm 136, height 740, fade (560, 740), shades `(w/2, 200, 230s, 130, .6)` and `(w/2, 328, 190s, 22, .6)`;
      - `close`: cross at (w/2, 600), end 980, height 920, fade (780, 920), fade_top (0, 110), shades `(w/2, 330, 260s, 260, .7)` and `(w/2, 660, 190s, 26, .6)`.
    - `cross_beams` and `swing` are ported as written (sources at (−40, −60) and (w + 40, −60), violet #5F22FF power 2.2 fade 1.0 seed 5, magenta #E81FA6 power 1.1 fade 0.95 seed 21).
  - `renderLight(scene, {dither = true} = {}) -> Uint8ClampedArray`: RGBA at `scene.width / step × scene.height / step`. It uses the per-pixel formula of `beams.py`'s `render` and `light.py`'s `Beam.at`, `encode` and `lin`.
  - `shouldRedraw(previousWidth: number, width: number) -> boolean`.
  - `drawLight(canvas: HTMLCanvasElement) -> void`: renders, scales up to the canvas's CSS size with smoothing, then adds the class `lit`, which fades the canvas in over 600 ms. With `prefers-reduced-motion: reduce` there is no transition.
  - `site/light-noise.js` exports the tables `noise1(5)`, `noise2(6)`, `noise1(21)` and `noise2(22)` from `design/opening/light.py`, as `light_noise.py` writes them. Python's `random` can't be reproduced in JavaScript, so the tables are data.

- [ ] **Step 1: Generate the data.**
  - `python -I site/tools/light_noise.py` writes `light-noise.js`.
  - `python -I site/tools/light_reference.py` writes `light-reference.json`: for each of hero@1440, hero@390, close@1440 and close@390, 300 points on a fixed grid, each `{x, y, rgb}`, computed without dither. It loads `design/opening/light.py` for `Beam`, `encode` and `lin`, and copies `beams.py`'s per-pixel formula for flare, fade, fade_top and shades.
- [ ] **Step 2: Write the failing tests in `site/tests/light.test.mjs`** (`node:test`).
  - `matches the Python light`: for every reference point, `renderLight(sceneFor(name, w), {dither: false})` at that pixel differs by at most 1 per channel.
  - `redraws only when the width changes`: `shouldRedraw(390, 390) === false` and `shouldRedraw(390, 391) === true`.
  - `renders fast enough`: `renderLight(sceneFor("hero", 1440))` takes under 40 ms (median of 5).
- [ ] **Step 3: Run them and watch them fail.** `node --test site/tests/` → FAIL: module not found.
- [ ] **Step 4: Implement `site/light.js`.**
  - On load, draw each `canvas.light`.
  - Keep a `ResizeObserver` debounced at 150 ms that redraws only when `shouldRedraw` says so.
  - If WebGL or 2D context creation throws, leave the canvas black.
- [ ] **Step 5: Run the tests and look.**
  - `node --test site/tests/` → PASS.
  - Build and open the page in Chrome at 1440 and at 390 wide.
  - Compare the hero and the close with `.superpowers/landing/light-hero.png`, `light-hero-mobile.png`, `light-close.png` and `light-close-mobile.png` (same crossing point, colours and darkness behind the text, no banding).
- [ ] **Step 6: Commit.** `git add site`, with the message "The mark's beams drawn live, matching the opening's light".

### Task 5: Behaviour: languages, switchers, index, arrow keys

**Files:**
- Create: `site/app.js`, `site/tests/app.test.mjs`.
- Modify: `site/index.html`.

**Interfaces:**
- Consumes: Task 3's markup hooks and `languages.json` (rendered into the page as `<script type="application/json" id="languages">`).
- Produces, from `site/app.js`:
  - `pickLanguage(browserLanguages: string[], stored: string | null, codes: string[]) -> string`, matched case-insensitively:
    1. a stored code that is in `codes`;
    2. otherwise, for each browser language in order:
       - an exact match;
       - `zh-TW`, `zh-HK`, `zh-MO` or `zh-Hant*` → `zh-TW`;
       - any other `zh*` → `zh-CN`;
       - `pt*` → `pt-BR`;
       - otherwise the base subtag, if it is a code;
    3. otherwise `"en"`.
  - `nextFocus(rects: {x, y, w, h}[], current: number, key: "ArrowLeft" | "ArrowRight" | "ArrowUp" | "ArrowDown") -> number`:
    - controls whose vertical centres differ by less than half the smaller height form a row;
    - left and right go to the neighbour in the row by x;
    - up and down go to the row above or below, picking the control with the nearest horizontal centre;
    - with no target, it returns `current`.
  - `init()` wires the DOM, and runs only when `document` exists:
    - **The root redirect:** on the English root only, `location.replace(dir + "/" + location.hash)` when `pickLanguage(navigator.languages, localStorage["xtra-tv-language"], codes)` is not `en`.
    - **A picker click** stores its `data-lang` and carries the current `#section`.
    - **Switchers:** clicking or pressing Enter on a tab shows its panel and sets `aria-selected`.
    - **The index:**
      - the current section gets `aria-current="true"` (an `IntersectionObserver`);
      - the index is hidden while `#top` is in view;
      - under 1320 px, the button toggles the list;
      - Escape or a pick closes it and returns focus to the button.
    - **Arrow keys:** they move focus with `nextFocus` among visible `[data-focusable]` controls, but only while one of them has focus, so they never steal the page's own scrolling.

- [ ] **Step 1: Write the failing tests in `site/tests/app.test.mjs`.**
  - `pickLanguage`:
    - `["de-AT"], null` → `"de"`;
    - `["pt-PT"]` → `"pt-BR"`;
    - `["zh-HK"]` → `"zh-TW"`;
    - `["zh-Hant-TW"]` → `"zh-TW"`;
    - `["zh-SG"]` → `"zh-CN"`;
    - `["en-GB"]` → `"en"`;
    - `["nb-NO", "it-IT"]` → `"it"`;
    - `["nb-NO"]` → `"en"`;
    - stored `"en"` with `["it-IT"]` → `"en"`;
    - stored `"xx"` with `["fr-FR"]` → `"fr"`.
  - `nextFocus`:
    - a row of three at y 0: right from 0 → 1, right from 2 → 2, left from 0 → 0;
    - a row of two at y 0 (x 0 and 600) above a row of four at y 200 (x 0, 300, 600, 900): down from index 1 (x 600) → the control at x 600, and up from the control at x 900 → index 1.
- [ ] **Step 2: Run them and watch them fail.** `node --test site/tests/` → FAIL.
- [ ] **Step 3: Implement `site/app.js`** and load it as a module.
- [ ] **Step 4: Run the tests and try it in the browser.**
  - `node --test site/tests/` → PASS.
  - In Chrome:
    - the arrow keys walk the index, the pills, the tabs and the Download buttons with the violet ring;
    - Enter switches a picture;
    - Escape closes the index list at 1000 px wide;
    - the current section is marked while scrolling.
- [ ] **Step 5: Commit.** `git add site`, with the message "The landing page's behaviour: its language, the switchers, the index and the remote's arrow keys".

### Task 6: The other 14 languages

**Files:**
- Create: `site/i18n/{it,es,pt-BR,fr,de,nl,pl,tr,ru,uk,ja,ko,zh-CN,zh-TW}.json`.
- Modify: `site/style.css` (the per-language breaking rules).

**Interfaces:**
- Consumes: `en.json`'s keys (Task 3).
- Produces: 14 files with exactly those keys.

- [ ] **Step 1: Write each translation.**
  - Use the voice and the terms of the app's own strings in that language, in `app/src/main/res/values-<code>/strings.xml` and the features' `values-*` folders. For example, use the same word for "Following", "channel points", "past broadcasts" and "Chat".
  - The language names in the "15 languages" detail come from `languages.json` and are never translated.
  - The headline keeps its line break where the language allows a natural one.
- [ ] **Step 2: Add the breaking rules** to `style.css`:
  - `:lang(de), :lang(pl), :lang(nl), :lang(ru), :lang(uk), :lang(tr)` headlines get `hyphens: auto`;
  - `:lang(ja), :lang(zh-CN), :lang(zh-TW)` get `word-break: auto-phrase`;
  - `:lang(ko)` gets `word-break: keep-all`.
- [ ] **Step 3: Run the checks.** Build and check, then run the unit and node tests → all pass. `check.py` reports no key mismatch.
- [ ] **Step 4: Look at the narrowest width.** Capture `de`, `pl`, `ru`, `ja`, `ko` and `zh-CN` at 320 × 2000 and at 900 × 2000 with headless Chrome. No headline or button overflows its box, and nothing scrolls sideways. Save to `.superpowers/landing/site-check/lang/`.
- [ ] **Step 5: Commit.** `git add site`, with the message "The landing page in the app's other 14 languages".

### Task 7: Deploy and CI

**Files:**
- Create: `.github/workflows/pages.yml`.
- Modify: `.github/workflows/ci.yml` (a `site` job), `README.md` (one line linking to the site, under the title).

**Interfaces:**
- Consumes: `site/build.py`, `site/check.py` and the tests.

- [ ] **Step 1: Write `pages.yml`** after `F:/Progetti/shield-launcher/.github/workflows/pages.yml`:
  - triggers: a push to `main` touching `site/**` or `.github/workflows/pages.yml`, and `workflow_dispatch`;
  - the build job runs `python3 -I -m unittest discover site`, `node --test site/tests/`, `python3 -I site/build.py --out build/site` and `python3 -I site/check.py build/site`, then `actions/upload-pages-artifact`;
  - the deploy job uses `actions/deploy-pages`;
  - each action is pinned to the same major versions the launcher uses.
- [ ] **Step 2: Add a `site` job to `ci.yml`.** It runs the same four commands on pull requests, so a broken site never reaches `main`.
- [ ] **Step 3: Check the workflows' syntax.** If `actionlint` is installed, run it on both files. Otherwise compare them key by key with the launcher's.
- [ ] **Step 4: Add the README line,** "**Website:** https://andrianleah.github.io/xtra-tv/", then commit with the message "The landing site deploys from main, and CI checks it on every pull request".
- [ ] **Step 5: Ask Andrian (controller).** Turning on Pages (Settings → Pages → Source: GitHub Actions) and setting the repository's website field are his steps, or need his OK.

### Task 8: Whole-site check

**Files:**
- Modify: whatever the checks find.

- [ ] **Step 1: Check the widths.** Build, then capture English at 320, 390, 584, 900, 1319, 1320, 1440, 2560 × 1440 and 1440 × 2560. Look at each:
  - no sideways scroll;
  - the index button appears only under 1320, and it does not cover the Install section's Download button;
  - past 1440, only the black and the light grow.
- [ ] **Step 2: Check the other ways in.**
  - **Without JavaScript** (`--blink-settings=scriptEnabled=false`): the content is whole, each switcher shows its first picture, and the hero is black.
  - **With reduced motion** (`--force-prefers-reduced-motion`): the beams appear without a fade.
  - **Keyboard only:** Tab and the arrows reach every control, and the focus ring is always visible.
- [ ] **Step 3: Check the budget and the speed.**
  - `python -I site/check.py build/site` prints each language's page and first-screen totals.
  - Note the light's render time in Chrome at 1440 and 390 (Performance panel, or `performance.now()` around `drawLight`).
- [ ] **Step 4: Fix and commit.** Fix what the checks find, in the task's own files, then commit with the message "The landing site at every width, without JavaScript and by keyboard". Write the results to `.superpowers/landing/site-check/final.md`.
