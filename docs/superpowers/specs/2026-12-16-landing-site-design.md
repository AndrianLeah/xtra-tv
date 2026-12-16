# Xtra TV landing site: design

**Status:** approved by Andrian on 2026-12-16. Lines marked *Claude's call* are Claude's decisions, open to his correction.

## Why

The landing has one job: make someone with an Android TV want Xtra TV, and get the APK onto the TV. Its tone is "B": it talks about the TV and the remote ("Twitch, made for the remote."). The README stays the reference for details.

The page is already designed and validated in `design/landing.figcraft`. Its pages:

- **Screens:** Desktop at 1440 and Mobile at 390.
- **States:** focus, current, tabs.
- **Components:** sections, the Lit TV, the hero.
- **Notes for the build:** links, tokens in CSS, behaviour.

The previews are in `.superpowers/landing/preview-*.png`. This document says how that design becomes a live site, and what changed since the notes were written.

## Goals

- **Faithful to the design file.** The site is `design/landing.figcraft` built faithfully, with the same:
  - sections and copy;
  - spacing, type and colours, from the file's variables;
  - TV screens.
- **15 languages.** It ships in the same 15 languages as the app.
- **Light drawn live.** The mark's two beams are drawn in a canvas.
- **Works everywhere:**
  - from 320 px wide to 2560 px, in portrait and in landscape;
  - with the keyboard alone;
  - without JavaScript, where the content stays whole and only the light is missing.
- **Light to load.** *Claude's call*, on how it is measured:
  - a visit to one language that scrolls the whole page, on a 1440 × 900 screen at device scale 1, loads at most 2 MB, everything counted (HTML, CSS, JavaScript, fonts, pictures, glows);
  - the first screen alone loads at most 500 KB;
  - pictures below the first screen load lazily;
  - screens at scale 2 may get larger pictures through `srcset`; the budget is measured at scale 1.

## Non-goals

- Analytics, cookies, forms, comments, newsletters or a store.
- A blog, changelog or documentation pages. The README and the release notes are those.
- Translated TV screens. The pictures show the app in English in every language, because the design file is in English.

## Anti-goals

The site fails, even if it works, if it does any of these:

- **Looks like a copy of the Lanternfish Launcher landing.** Andrian rejected the first mockup for exactly that.
- **Uses Twitch's brand:**
  - no logo;
  - no glitch;
  - no purple #9146FF;
  - real Twitch or BTTV emotes are excluded too.
- **Shows real streamers' content.** Streamers, chats and pictures are the design file's invented ones.
- **Claims something the app doesn't do.** Every claim must be true of the current release and say the same thing as the README.

## Constraints

**Hosting**
- GitHub Pages of the public `AndrianLeah/xtra-tv` repository, served at `https://andrianleah.github.io/xtra-tv/`.
- Deployed by a GitHub Actions workflow with `actions/upload-pages-artifact` and `actions/deploy-pages`, not from a branch.
- The site lives under a subpath, so every link and asset path is relative.
- The APK stays in GitHub Releases. The Download button links to `https://github.com/AndrianLeah/xtra-tv/releases/latest/download/xtra-tv.apk`.

**Files**
- Every asset's file name carries a hash of its content. Pages caches files for 10 minutes.
- No npm dependencies. CI needs only what GitHub's Ubuntu runner already has: Python 3 and its standard library.

**Tokens**
- Every variable of `landing.figcraft` becomes a CSS custom property of the same name, with `/` and `.` written as `-`. For example, `md.sys.color/primary` becomes `--md-sys-color-primary`.
- The Page colour mode is `:root`. The Desktop and Mobile scale modes switch at 900 px.

**Look**
- Pure #000 everywhere.
- Violet only for the action and the focus. Magenta only for channel points.
- Streamers' colours only inside the TV screens.
- Content at most 1440 wide (1328 inside). Past that, only the black and the light grow.

**Fonts**
- Bricolage Grotesque (headlines) and Rethink Sans (text): the app's fonts, under the OFL. They are self-hosted as subset WOFF2 files.
- *Claude's call:* they are subset once by hand with fonttools, not in CI, to Basic Latin, Latin-1 Supplement, Latin Extended-A (Polish, Turkish), general punctuation and currency. The subset files are committed, with the command that made them.
- Russian, Ukrainian, Japanese, Korean and Chinese fall back to the system's fonts, because these two fonts don't cover those scripts. The app does the same.

## Approaches

1. **A static site like the Lanternfish Launcher's (chosen by Andrian).**
   - Hand-written HTML, CSS and one JavaScript file, in `site/`.
   - A small Python build writes the 15 pages and hashes the file names.
   - **For:** nothing to install and nothing for Dependabot to bump, and it is maintained the same way as the launcher's site.
   - **Against:** no live-reload dev server. A plain local server and a manual refresh are enough for one page.
2. **Vite.**
   - **For:** a dev server and hashed names for free.
   - **Against:** npm dependencies and their updates, for a single page.
3. **Astro.**
   - **For:** components and generated pages, which would help if the site grew guides or a changelog.
   - **Against:** far more than one page needs.

## Decided by Andrian

- **Validated mockup.** The mockup as it is now is validated:
  - the TV screens are pictures of the app's own design frames;
  - the player's first button reads "Chat";
  - after an ad break the stream is "about 15 seconds behind".
- **The beams move, like the app's opening light.** Andrian decided this on 2026-12-16. His earlier answer, "scroll away", had been read as "no motion".
  - On load, the two beams come in from the sides and cross on the hero's Download button.
  - Scrolling down, they swing apart to the sides and go out as the hero leaves. The middle sections are on black, as drawn.
  - Nearing the end, they come back from the sides and cross on the Install section's Download button.
  - Scrolling up plays it backwards.
  - The beams are never cut at a section's edge: they run on until they fade out on their own.
  - They fade out softly before the footer, so its small print stays on black. This is ruling R20.
- **Install reads like the hero** (Andrian, 2026-12-16; ruling R21). The order is title, steps, the note, Download APK, so the beams cross on the button with no text under the crossing.
- **The light is drawn live in a canvas,** not shipped as pictures.
- **Features title:** the features section keeps its title "And for the TV."
- **15 languages:**
  - English
  - Italiano
  - Español
  - Português (Brasil)
  - Français
  - Deutsch
  - Nederlands
  - Polski
  - Türkçe
  - Русский
  - Українська
  - 日本語
  - 한국어
  - 简体中文
  - 繁體中文
- **Emotes:** the chat in the pictures uses Xtra TV's original emotes (`design/emotes/`), never real ones. The set is being drawn on 2026-12-16 and goes into both design files before the site's pictures are exported: a prerequisite of the site, not part of it.
- **Built like Lanternfish:** a static site, like the launcher's.

## The page

The sections, in order, are the file's `Section/*` components. Their copy is the file's text, which is also in `.superpowers/landing/page.py`.

1. **Hero:**
   - the mark and the "Xtra TV" name;
   - the index;
   - GitHub;
   - the headline, the lead and the note;
   - Download APK;
   - the "Live lunaplays" Lit TV under the crossing beams.
2. **No ads, no breaks.** The "Ad break" TV and three numbered steps.
3. **Everyone you follow, live.** The "Following" and "Popular" TVs, switched by two pills.
4. **The chat, your way.** One large TV and four screen tabs: Beside the video, On top see-through, On top solid, Past broadcasts. A tab switches the large TV's picture.
5. **Points, claimed for you.** Three cards: Channel points, Polls, Predictions.
6. **One TV, up to five people.** The "Who's watching" TV.
7. **And for the TV.** Six details:
   - sign in with your phone;
   - 15 languages, with the list in each language's own name;
   - updates itself;
   - kind to OLED;
   - light on a 2 GB Shield;
   - yours to change.
8. **Put it on your TV.** Three steps, the note, then Download APK, under the second crossing (R21).
9. **Footer.** "Unofficial. Not affiliated with Twitch.", AGPL-3.0, Source on GitHub, Built on Xtra, Lanternfish Launcher, and the language picker.

**Each TV.** A TV is its section's light:

- the screen is a WebP picture of the app's frame;
- its glow (`.superpowers/landing/glows.py`) is blended with `screen` behind it;
- the file's Lit TV component gives the frame, corner and glow placement.

**The index:**

- It is fixed at the top. The section in view is marked Current.
- Under 1320 px it becomes a button at the bottom right that opens the list.
- Under 1320 px the button is hidden while the hero is in view. The wide index is always shown.
- *Claude's call:* Escape or a pick closes the list.
- The 1320 switch is the index's alone. Type and spacing switch at 900, so between 900 and 1320 the page is Desktop with the index button.

**Keyboard:**

- As on the TV, the arrow keys move a violet focus ring between the index, the pills, the screen tabs and the Download buttons, and Enter picks.
- Tab works as usual, with the same ring.
- *Claude's call:* left and right move within a row of controls; up and down go to the nearest control in the row above or below, in the page's order. The file's States page shows each control's focus.

**Motion:**

The beams' swing is the page's only scroll-linked motion. *Claude's call:*

- **The canvas.** The light is one canvas fixed behind the page, the size of the window.
- **The scenes.** Each scene, hero and Install, stays anchored to its section, with its crossing on that section's Download button.
- **The swing.** Each beam swings around its source, as in the app's `Opening.kt`:
  - the violet beam turns 48° and the magenta beam −44°;
  - `swing = d²(2 − d)` and the light is `1 − d²`, for a progress `d` from 0 (crossed) to 1 (apart and out);
  - the crossing's flare goes out first.
- **The progress.** Let `H` be 0.6 × the window's height.
  - Hero: `d = scrollY / H`.
  - Install: `d = (S − scrollY) / H`, where `S` is the scroll at which the Install section's top meets the window's top, or the page's end.
  - Between the two, nothing is drawn.
- **The entrance.** Opened at the top, the hero light swings in from apart to crossed over 900 ms (`xtra.motion.opening`), the opening backwards.
- **Reduced motion.** With `prefers-reduced-motion`, or without WebGL, there is no swing and no entrance. The crossed light rides with its section, and its opacity follows `1 − d²`.

## The light

The canvas draws the same beams as `.superpowers/landing/beams.py`, which follows `design/opening/light.py`. It uses the same `Beam` model, colours (#5F22FF, #E81FA6, the white core) and placements for each layout, and the shades where text must read.

- **Match the pictures.** At the file's widths of 1440 and 390, the crossed light (d = 0), rendered at device scale 1, must match `site/tools/light_reference.py`. That is `beams.py`'s light with three changes: the site's shades (R19, R21), no bottom fade, and the footer fade (R20).
  - The CPU render may differ from it by at most 1 level per channel.
  - The shader may differ from the CPU render by at most 2 levels.
  - There must be no visible banding.
- **When it redraws.** It redraws when the window's size changes, debounced, and on scroll only while a light is on screen.
- **Text over the light.** Where text sits on the beams, the shades keep it readable: the text reaches 4.5:1 at the 1st percentile of the light behind it, in the crossed state: the hero's lead and note, Install's steps and note, and the footer. Ruling R19, after Task 8 measured the hero's lead at 1.4 to 3.5:1.
- **How to draw it** is left to the builder: 2D canvas pixel by pixel at half size (as the Python does) or a WebGL fragment shader. One condition: drawing must take under 100 ms on a mid-range phone.
- **Without the light.** If the canvas or JavaScript is missing, the hero is black. The headline and the buttons don't depend on the light to be read.
- **Without JavaScript.** *Claude's call:*
  - the TVs keep their glows (they are pictures, not the light);
  - each switcher (Following and Popular, the chat's four tabs) shows its first picture and hides its tabs;
  - the index is a plain list of links, not fixed, with no bottom-right button;
  - the root stays English.

## Languages

**Pages and the picker**
- One static HTML file per language, written by the build from one template and one strings file per language.
- English is at `/xtra-tv/`; the others are at `/xtra-tv/<code>/`. The codes are the app's: `it`, `es`, `pt-BR`, `fr`, `de`, `nl`, `pl`, `tr`, `ru`, `uk`, `ja`, `ko`, `zh-CN`, `zh-TW`.
- Each page has `<html lang>`, its `<title>` and description, and `hreflang` links to all 15.
- The picker is in the footer and in the index. It lists each language in its own name and links to the same section in the other language.

**Which language a visitor gets.** *Claude's call:*
- A first visit to the English root goes to the browser's language when it is one of the 15.
- A language picked in the picker is remembered in `localStorage` and wins over the browser's. This is a preference, not tracking.
- Without JavaScript, the root stays English.

**The text**
- The English copy's source becomes `site/i18n/en.json`, written once from the file's text (the same as `page.py`'s constants). The build doesn't read `page.py`.
- The other 14 are translated by Claude in the voice of the app's own strings in that language (in `values-*/strings.xml`), as the app's 15 languages were. All 15 ship together. Andrian reviews the Italian.
- The 15 languages' names stay as they are in every language.
- Headlines must break well in every language:
  - long German and Polish words hyphenate (`hyphens: auto` with the right `lang`);
  - Japanese and Chinese break by phrase where the browser can (`word-break: auto-phrase`);
  - Korean keeps words whole (`word-break: keep-all`).
  - No headline may overflow at 320 px.

**The rest**
- *Claude's call:* the social card is one 1280 × 640 picture (the file's social frame, in English) for every language. Each language has its own `og:title` and `og:description`.

## Build and deploy

**The build**
- `site/` holds:
  - the template;
  - the CSS;
  - the JavaScript;
  - the strings (`site/i18n/<code>.json`);
  - the fonts;
  - the pictures, as WebP exported from the design files and committed.
- `site/build.py` (standard library only) writes `build/site/`:
  - the 15 pages;
  - assets with hashed names;
  - `404.html`;
  - `robots.txt`;
  - `sitemap.xml` with the alternates.

**Checks in CI, before deploying.** Run by `site/check.py`:
- Every strings file has exactly English's keys, none empty.
- No absolute asset path.
- Every internal link resolves.
- Each language's whole page is within the budget above.
- The Download link is the release link above.

**Deploy**
- The workflow `.github/workflows/pages.yml` runs on a push to `main` that touches `site/`, and by hand.
- Turning on Pages, with "GitHub Actions" as the source, is a repository setting. Andrian does it, or OKs it.

**Pictures**
- *Claude's call:* a new script, `.superpowers/landing/export_site.py`, run by hand on this PC (it uses `figcraft-cli` and Pillow), exports each TV's screen from the app's design file, and its glow as `glows.py` makes it, into `site/img/` as WebP at 1× (the largest width the page shows it at) and 2×. The files are committed; CI never exports.
- When the app's design changes, re-running it updates the site.

## Left to the builder

- The CSS structure and class names.
- The canvas technique, within the limits above.
- `srcset` sizes for the TV pictures.
- How the index's Current state is tracked (`IntersectionObserver` is the obvious way).
- The exact debounce.
- The 404 page's look, within the design.

## Watch for

- **CJK pages** rendered in a system font next to the Latin brand font. Check that the headline sizes still look intentional.
- **Long Polish and German headlines** at 320 px and at the 900 px switch.
- **The index button over the Install beams** on phones.
- **Keyboard focus moving into a TV picture** where nothing can be picked.
- **The page in a browser with no WebGL**, if the builder uses it. It must fall back to the 2D canvas or to black.
