# Living Landing Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** the landing page becomes the approved living page: a TV that works in the hero, one evening told by scrolling, the chat to try, six living pieces, all drawn with Xtra TV's design system.

**Architecture:** the static site stays (one template, ES modules, `build.py`, `check.py`, no dependency). The prototype's parts are carried into `site/` first, so the whole page runs from task 3 on; then each part is brought to the design system and covered by tests in its own files. The TV is one component whose values are the app's tokens, scoped to `.xtv`.

**Tech Stack:** HTML, CSS, ES modules; Python 3 standard library (build, checks, tests); Node 22 `node --test`; FigCraft files for the tokens.

**Spec:** `docs/superpowers/specs/2026-12-24-living-landing-design.md` (read "Design system" before anything else), and `docs/design-system.md`.

## Global Constraints

- Budgets, on raw file sizes, for every language's page: 500 000 bytes for the first screen, 2 000 000 for the page.
- Nothing to install: no npm package, no framework, no Python package in CI.
- Tokens only, as the spec's "Design system" says; `tokens.css` and `tv/app-tokens.css` are exported, never edited by hand.
- Every string in all 15 languages (`en it es pt-BR fr de nl pl tr ru uk ja ko zh-CN zh-TW`), no text in a script.
- No script writes a path: pictures come from the page's `data-src` / `data-src-later`.
- Motion: springs of `md.sys.motion.spring.*`; at rest nothing runs; nothing moves by itself for more than 5 s unless the visitor started it; reduced motion changes at once.
- Text at 4.5:1 or more at the 1st percentile of what is behind it; targets 44 px on a phone; one press of Down or Up at most is the TV's.
- Never Twitch's logo or glyph, nor its purple; invented channels only.
- Each part keeps its `z-index` to itself (`isolation: isolate`).
- Commits: one per task at least, in the repository's voice (what is now true), no attribution. Before each: `python -I -m unittest discover -s site`, `node --test "site/tests/*.test.mjs"`, `python -I site/build.py --out build/site`, `python -I site/check.py build/site`.

## Review Focus

1. A key held down, or five fast presses of Right then OK: the focus never jumps back, OK counts once (task 6, `hold` and `queue` tests).
2. A reload or a link into the middle of the evening, or the phone turned there: the same moment is shown, no other seen first (task 7, `momentAt` tests).
3. A script that doesn't arrive (blocked, offline, cached halfway): the page is the one without scripts, with no dead control (task 3, `giveUp` test in the page's own check).
4. A language with long words (German, Polish, Russian) or without spaces (Japanese, Chinese): the TV's labels are measured, not assumed, and nothing is cut (task 4, `bar` and `group` tests with long widths; task 10 by hand).
5. `localStorage` or `matchMedia` missing or refused (private windows, old browsers): the page still opens in the address's language (task 3, `app.test.mjs`, kept from today).

## Files

```
site/
  index.html            the template: head, {{part:…}}, footer
  parts/                hero.html evening.html chat.html pieces.html install.html index.html (the sections' index)
  tokens.css            exported: the page
  style.css             the page's shared rules
  app.js                starts the parts, the language, the arrow keys
  shared/               motion.js shapes.js words.js pictures.js channels.js arrows.js kit.js buttons.js index-nav.js light-up.js
  tv/                   tv.js (component) layout.js (where everything is) state.js (what it shows) talk.js icons.js tv.css app-tokens.css
  hero/ evening/ chat/ pieces/   each part's modules and stylesheet
  light.js light-gl.js light-noise.bin
  img/stream img/emotes img/opening
  tests/                one *.test.mjs per module with logic
```

---

### Task 1: The tokens

**Files:** Modify `docs/design-system.md`, `design/landing.figcraft`, `site/tokens.css`, `site/test_tokens.py`. Create `site/tv/app-tokens.css`. (The exporter lives outside git, in `.superpowers/landing/export_site.py`.)

**Interfaces — Produces:**
- `tokens.css`, new on `:root`: `--md-sys-motion-spring-<fast|default|slow>-<spatial|effects>` (a CSS `linear()`), the same `-duration` (ms), `--xtra-color-follow`, `--xtra-color-on-follow`, `--xtra-color-people-0` … `-4`, `--xtra-typescale-clock-size|line-height|tracking`.
- `tv/app-tokens.css`: one rule `.xtv { … }` with the app's roles under the design system's names in kebab-case with every `.` and `/` a dash: colours as `#RRGGBB[AA]`; lengths, type sizes and corners as plain numbers of app px (`--xtra-space-page: 116`). Only the tokens `tv/*.css` and `tv/*.js` use.

- [ ] **Step 1: Write the failing tests** in `test_tokens.py`. A helper `documented() -> dict[str, str]` reads every `| \`token\` | value |` row of `docs/design-system.md` (type roles as `…-size`, `-line-height`, `-tracking`).
  - `test_the_tvs_tokens_are_the_apps`: every declaration of `.xtv` in `tv/app-tokens.css` equals `documented()`; at least 60 were read.
  - `test_the_springs_are_materials`: the doc's table gives fast spatial 0.6/800, default 0.8/380, slow 0.8/200, effects 1 with 3800/1600/800, and each `--md-sys-motion-spring-*` samples that spring: its `linear()` starts at 0, ends at 1, and its largest value is within 0.002 of the spring's own peak.
  - `test_the_page_has_the_shared_colours`: `follow`, `on-follow`, `people/0…4` equal `documented()`.
- [ ] **Step 2: Run** `python -I -m unittest discover -s site -p "test_tokens.py"`. Expected: FAIL, no `tv/app-tokens.css`.
- [ ] **Step 3:** Document the springs' table, the clock's role and which of the app's tokens the landing shares in `docs/design-system.md`; add the variables to `design/landing.figcraft`; export.
- [ ] **Step 4: Run** the same. Expected: PASS. **Step 5: Commit.**

### Task 2: The build and the budgets

**Files:** Modify `site/build.py`, `site/check.py`, `site/test_site.py`.

**Interfaces — Produces:**
- Template: `{{part:hero}}` is `site/parts/hero.html`, itself a template; `{{words}}` is the JSON of the strings whose key starts with `app.` or `say.`, safe in a `<script type="application/json">`; `.bin` files are assets.
- `build.slim(text: str, suffix: str) -> str`: drops whole-line comments and indentation of CSS and JS, never touching a line inside a template literal or a string; applied to every CSS and JS asset.
- `check.py`: `data-src` counts in both budgets; `data-src-later` and what only a dynamic `import()` or a `data-later` stylesheet link reaches count in the page's only. All are checked as links.

- [ ] **Step 1: Failing tests** in `test_site.py`: `test_a_part_is_rendered_in_its_language`, `test_a_part_that_is_missing_fails_the_build`, `test_the_words_are_safe_json` (a string with `</script>` and quotes), `test_slim_keeps_what_runs` (a template literal whose lines start with `//` and `/*`, a `url(//…)`, a regex), `test_what_waits_is_not_first_screen` (a 600 KB file behind `import("./x.js")`, one behind `data-src-later`, one behind `data-later`: the page passes; the same behind `data-src`: "first-screen budget" problem), `test_a_missing_later_file_is_a_broken_link`.
- [ ] **Step 2: Run** `python -I -m unittest discover -s site -p "test_site.py"`. Expected: FAIL. **Step 3: Implement. Step 4: PASS. Step 5: Commit.**

### Task 3: The whole page, carried over

**Files:** Create everything under "Files" above from the prototype; modify `index.html`, `style.css`, `app.js`, `i18n/en.json`, `i18n/it.json`, `i18n/de.json`, `test_style.py`, `test_site.py`, `test_i18n.py`, `tests/app.test.mjs`. Delete `img/tv-*`, `img/glow-*` once nothing names them.

**Interfaces — Produces:**
- `shared/words.js`: `t(key: string, values?: object): string` from `#words`; `LANG: string` from `<html lang>`.
- `shared/pictures.js`: `picture(name: string): string` — the address of `[data-picture="name"]` in `#pictures` (`card/lunaplays`, `stream/lunaplays`, `emote/Blaze`, `opening/steep`, `noise`), or `""`.
- `shared/motion.js`: `SPRINGS`, `springAt`, `springDuration`, `spring(name) -> {easing, duration}`, `class SpringValue`, `morph(a, b, t)`, `reduced()`; without the prototype's `?slow`. Names are `fast-spatial`, `default-effects`…
- `shared/arrows.js`: `nextControl(from: Box, others: Control[], key: string, view: {height: number, top: number, open: boolean}): Control | null`, with `Box = {left, top, right, bottom}`, `Control = Box & {group: string, index?: "name" | "button", upright?: boolean}`: a plain function.
- Every part: `mount(root: Document) -> {destroy(): void}`.
- `app.js`: `pickLanguage`, `overlaps`, `coversAny`, `buttonHidden` as today.

- [ ] **Step 1: Failing tests.** `test_style.py`: `SECTIONS = ["top", "evening", "chat", "tv", "install"]`; four chat tabs; the index's four links and `#languages`; every stylesheet is read; own properties only on a component's root, `@property` when animated; `test_no_see_through_surface` (a `background` colour mixed with `transparent` only in rules of light, listed). `test_site.py`: two Download links, no id twice, every control has a name in every built language, the evening's two ordered lists, six pieces. `tests/arrows.test.mjs`: the five rules under "Arrows between the page's controls" of the spec, one test each. `tests/words.test.mjs`: a missing key gives the key, `{n}` is replaced.
- [ ] **Step 2: Run** the site's tests. Expected: FAIL.
- [ ] **Step 3:** Carry the prototype over with a script (kept outside git): `data-t` → `{{t:…}}`, the prototype's words → `i18n`, pictures → `#pictures`; the parts that wait load as `app.js` does in the prototype; when a part doesn't come the page falls back to the one without scripts.
- [ ] **Step 4: Run** the four commands. Expected: PASS, first screen under 500 000. **Step 5: Commit.**

### Task 4: The TV, by the design system

**Files:** `site/tv/*`; Test: `site/tests/tv-state.test.mjs`, `site/tests/tv-layout.test.mjs`.

**Interfaces — Produces:**
- `createTv(host: Element, options?): Tv`, whose methods are the prototype's: `show(screen, options, {animate})`, `set`, `move(way) -> boolean`, `open(login)`, `back()`, `zap(way)`, `say(n)`, `live(on)`, `focusBox()`, `state`, `light`, `near`, `destroy()`, events `change`, `light`, `raid`, `stay`.
- `tv/state.js`: `moved(focus: number, way: string): number`, `next(state, options): State`, `INITIAL`.
- `tv/layout.js`: `videoFrame(chat, tokens)`, `bar(state, widths, tokens)`, `group(rest: number[], focus: number, tokens) -> {x, width}[]`, `card(index, tokens)`: app px in, app px out.
- `tokensOf(el: Element): Record<string, number>` reads the `.xtv` scope once.

- [ ] **Step 1: Failing tests** with the app's numbers: `videoFrame({place: "beside", side: "right", width: 480})` is `{x: 0, y: 135, width: 1440, height: 810}`; `card(5)` starts at 546, 672; `group([154, 202, 86], 0)` gives widths 182, 188, 72 and the same total; a bar with a 200 px LIVE mark ends 200 before the margin; `moved(3, "right")` is 3, `moved(1, "down")` is 5, `moved(5, "down")` is 5.
- [ ] **Step 2: FAIL. Step 3:** every row of the spec's table "What this changes in the prototype's TV"; label widths are measured once the fonts are there, instead of a table per language. **Step 4: PASS**, and `test_style.py` finds no literal in `tv.css`. **Step 5: Commit.**

### Task 5: The light

**Files:** `site/tools/light_reference.py`, `site/tests/light-reference.json`, `site/light.js`, `site/light-gl.js`, `site/light-noise.bin` (and `tools/light_noise.py`), `site/tests/light.test.mjs`.

**Interfaces — Produces:** `heroLight.{…}` as in the prototype's `base/light.js`; `[data-cross]` is what the hero's beams cross on, else Download APK.

- [ ] **Step 1:** the reference first: `heroScene`, `heroShades`, `heroFade`, the open stream's swing and the `close` scene written again in Python from the prototype's numbers; export the JSON; the tests ask for at most 2 levels of difference at 1440, 1920 and 390.
- [ ] **Step 2: FAIL. Step 3:** `light.js`, with the noise read from the binary. **Step 4: PASS**, "renders fast enough" included. **Step 5: Commit.**

### Task 6: The hero

**Files:** `site/hero/*`, `site/parts/hero.html`; Test: `site/tests/hero.test.mjs`.

**Interfaces — Consumes:** task 4's `Tv`, task 5's `heroLight`. **Produces:** `hero/keys.js`: `taken(key, {screen, focus, inView, focused}) -> "left"|"right"|"up"|"down"|"ok"|"back"|null`; `hero/invitation.js`: `STEPS: [ms, press][]`, `class Invitation {start, stop, over}`.

- [ ] **Step 1: Failing tests:** Down from the first row is taken, from the second it isn't; Up from the first row isn't; Space, PageDown, Home, End, Tab never; Escape closes from anywhere; `hold`: a repeated Enter is null; `queue`: Right ×5 then OK opens card 3; the invitation starts 1500 ms after the page settles, never after an input, lasts under 5000 ms with its springs.
- [ ] **Step 2: FAIL. Step 3:** the page's rules (solid remote, tokens, type roles). **Step 4: PASS. Step 5: Commit.**

### Task 7: The evening

**Files:** `site/evening/*`, `site/parts/evening.html`; Test: `site/tests/evening.test.mjs`. **Produces:** `evening/moments.js`: `MOMENTS`, `momentAt(p: number) -> 0…4`, `minuteAt(p: number) -> number`, `clockAt(p, locale)`, `raidLeft(p)`, `scrollOf(moment) -> p`.

- [ ] **Step 1: Failing tests:** `minuteAt(0)` is 20:58, the five moments start at 20:58, 21:04, 21:31, 22:47, 23:10; it never goes back; in the first half of a moment it moves less than a tenth of what it does in the second, the raid's 42 s take two minutes; `momentAt(scrollOf(i)) === i`; at the raid's end the count is 0 before the channel changes.
- [ ] **Step 2: FAIL. Step 3:** tokens, type roles, the close-ups set again on task 4's geometry (a named text never under 8 px on a computer or tablet, 7 in a small window that is nearly square, 10 on a phone). **Step 4: PASS. Step 5: Commit.**

### Task 8: The chat, the pieces, the index, Install

**Files:** `site/chat/*`, `site/pieces/*`, `site/shared/{kit,buttons,index-nav,light-up}.js`, `site/parts/{chat,pieces,install,index}.html`; Test: `site/tests/pieces.test.mjs`, `site/tests/chat.test.mjs`.

- [ ] **Step 1: Failing tests:** `wave(from, to, …)` starts and ends on its line; the heart's stages are SoftBurst then Cookie9Sided; a chosen tab sets `aria-selected` on one tab only; the four chat choices give the TV's `chat` options.
- [ ] **Step 2: FAIL. Step 3:** tokens; `people/0…4`; no magenta outside points; a jump from the index leaves the focus at the section. **Step 4: PASS. Step 5: Commit.**

### Task 9: The words in 15 languages

**Files:** `site/i18n/*.json`, `site/test_i18n.py`.

- [ ] **Step 1: Failing tests:** `KEPT` for the new strings (`hero.lead`: Twitch, Android TV; `evening.2.text`: 15; `evening.3.title`: 50; `tv.people.title`: five in the language's own words is not checked; `tv.phone.text`: twitch.tv/activate; `tv.languages.title`: 15); the line break is in the evening's five titles only; `test_the_tvs_words_are_the_apps`: each `app.*` string equals the one of the app's `strings.xml` it is copied from (`APP_WORDS: dict[str, tuple[module, name]]`), placeholders turned into `{n}`.
- [ ] **Step 2: FAIL. Step 3:** translate in the voice of the app's own strings; a button named in a text has the app's name for it. **Step 4: PASS. Step 5: Commit.**

### Task 10: The page as a whole

**Files:** `README.md` (its lines on the site and line 19), `design/landing.figcraft` (the page redrawn, the proposals gone), `site/img/social.jpg` only if it no longer matches.

- [ ] **Step 1:** pictures of every section in the 15 languages at 1440, 1024, 390 and 320 px, looked at; keyboard from top to end; reduced motion; no JavaScript; blocked scripts; contrast at the 1st percentile; at rest no frame, timer or animation; the first screen's and the page's weight.
- [ ] **Step 2:** the TV beside the app's own screens; write down and fix the differences.
- [ ] **Step 3:** one review of the whole branch by the strongest model; fix what it finds, each with a test where a test can hold it.
- [ ] **Step 4:** the four commands, then **commit**. Push and pull request only with Andrian's OK.
