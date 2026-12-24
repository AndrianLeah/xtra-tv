# The living landing: design

**Status:** approved by Andrian on 2026-12-24, with one instruction: follow the design system (see "Design system"). It changes `2026-12-16-landing-site-design.md`, which stays valid for everything this document doesn't mention (hosting, build, languages, fonts, tokens, anti-goals); what it changes there is listed under "What changes in the first design". Lines marked *Claude's call* are Claude's decisions, open to correction.

**See it move:** `.superpowers/landing/prototype/index.html` is a throwaway prototype of this design, in English, Italian and German. It is the reference for the page's composition and motion; this document says what must be true of the real site, and the design system comes before both. The drawings are on the page "Proposals · 2026-12-23" of `design/landing.figcraft`; where they differ from the prototype, the prototype is right, except for the app's screens (see "Design system").

## Why

Andrian finds the live landing very static, and isn't sure it says what the app is. Both are true of the page as built:

- Its TVs are pictures. The page says "made for the remote" and has no remote; the only things that move are the beams.
- Six features come one after the other in similar blocks. Each is clear, but together they don't tell what using the app is like.
- The app is Material 3 Expressive: springs, shapes that morph, a wavy bar, light that follows the focus. None of it is on the page.

The new page lets the visitor use the app for a few seconds, then walks them through an evening with it.

## Goals

- **The headline is proved, not claimed.** In the first screen the visitor moves the focus and opens a stream, with the remote on the page, the arrow keys, a tap or a swipe.
- **The page tells what the app is** in one evening: open, an ad break, points, a raid, a replay.
- **It moves the way the app moves:** the app's own springs, shapes and focus light.
- **Nothing is lost for who doesn't get the motion:** keyboard, screen reader, reduced motion, no JavaScript, a slow phone.
- **Same budgets as today:** 500 KB for the first screen, 2 MB for the whole page (see Constraints for what that asks).

## Non-goals

- A web version of the app. The TV on the page has three screens and invented channels; it never connects to Twitch.
- Video or sound.
- Translating the streams' titles and their chat. They are invented and stay in English. The app's own words on the TV are in the page's language (today they are part of a picture, in English).
- New dependencies, a framework or npm.

## Anti-goals

Those of the 2026-12-16 design, plus:

- **Scroll-jacking.** The wheel and the finger always scroll the page at their own speed. No snapping.
- **A keyboard trap.** The TV never takes more than one press of Down or Up from someone who wants to scroll.
- **Motion that doesn't say anything.** Each motion shows a feature or answers the visitor. Nothing loops on its own.
- **A TV that contradicts the words beside it.** A button, a number or an event that a text names (Back to live, 15 seconds behind, Stay here, the heart) can be seen on the TV at that moment, with the same name. A text may name a setting or a feature that the page has no control for (the chat's width, predictions).

## Approaches

**The direction.** Three were drawn; Andrian chose all three together on 2026-12-23.

| | What it is | For | Against |
|---|---|---|---|
| A | The hero's TV works, with a remote beside it | Proves the headline in the first screen | Alone, the rest of the page stays as it is |
| B | One evening told by scrolling | Says what the app is, in the order it is used | Alone, the visitor only watches |
| C | The same page, with living pieces | The least work, and it touches everything | Alone, it is still a list of features |
| **A + B + C** (chosen) | A for the hero, B for the story, C for the rest | Try it, understand it, see the details | The most work; three things to keep in balance |

**The TV.** *Claude's call*, tested by the prototype.

1. **The app's screens rebuilt in HTML and CSS (chosen).** One component draws Following, the player and a past broadcast in the app's own 1920 × 1080 px, scaled to its width. The focus, the chat, the poll and the opening of a card can really animate, the text is sharp at every size, and the only pictures are the streams. **Against:** when the app's design changes, the component is updated by hand, instead of exporting pictures again. Its values are the app's own tokens, and a test compares them with `docs/design-system.md` (see Design system).
2. **A picture for each state,** as on the present site. Simple and always faithful, but nothing inside a picture can move, and every new state is a new download.
3. **Recorded video of the app.** The most real, but heavy, blurred when small, not usable by the visitor, and it would show real channels.

## Decisions Andrian confirmed

On 2026-12-24. These change something that was decided before, or remove something from the page.

1. **The beams cross on the remote's OK in the hero,** no longer on Download APK (decided on 2026-12-16). The light points at what the page asks the visitor to do. Install keeps the crossing on Download APK.
2. **What leaves the page:**
   - the "Popular right now" screen;
   - the "Who's watching" screen (five people becomes one of the pieces);
   - the Predictions card (the text still names predictions);
   - "Kind to OLED", "Light on a 2 GB Shield" and "Yours to change" (the licence and the source stay in the footer).
3. **The index has four links** instead of seven: Evening, Chat, TV, Install.
4. **The hero says what Xtra TV is.** The lead becomes "An unofficial Twitch app for Android TV, with no ads. Take the remote: this TV works." In Italian: "Un’app non ufficiale per Twitch su Android TV, senza pubblicità. Prendi il telecomando: questa TV funziona." A phone gets a shorter one.

## What changes in the first design

Besides the four decisions above. Each follows from the direction Andrian chose, and the drawings show it.

- **The scroll moves more than the beams:** the evening's clock, bar, ad lines, countdown and broadcast position too.
- **The channel's colour leaves the TV's screen:** the light around each TV takes it. The six pieces have a light too, each in its own colour.
- **A tab or a setting is chosen as the arrow reaches it.** Before, the arrow moved only the ring and Enter chose. This is how tabs and radio buttons work everywhere, and the TV above shows the choice at once.
- **The hero's headline is never hyphenated.** The other headlines are, as before.
- **The evening's scene grows past 1440 px** in a window that is large and tall enough (up to 1.6 times), because there the TV is the picture, and it would look lost in the middle. Everything else stops at 1440, as before.
- **The page is no longer the design file's page built faithfully.** The prototype shows how it looks and moves, because a drawing can't. Once the site is built, the design file's page is redrawn from it.
- **The chat's lines on the TV wrap as the app writes them** (`ChatPanel.kt`: one text, the emotes in it). The design file's frames indent them and put the emotes at the edge.

## The page

### 1. Hero: the TV that works

- **Words:** "Twitch, made for the remote.", the lead, the note, Download APK. The headline is on one line from 900 px of width, as many sizes smaller as a language needs to fit, and never hyphenated.
- **The TV** shows Following with lunaplays focused. **The remote** beside it has four arrows, OK, Back and a heart.
- **Its place:** the words, the TV and the remote's column stand on the page's margins at every size; only the TV gets smaller, so that all of it is in the first screen. While the page scrolls, the hero passes under the index, never over it.
- **What it does:**
  - The arrows move the focus. The card grows its container and its picture's shape morphs, as in the app.
  - OK opens the stream: the card's picture becomes the video, the TV grows, the words and the remote leave, the beams swing aside and dim, as when the app opens.
  - With a stream open, left and right change stream, OK hides the player's controls and shows them again, and Back or Escape returns. Four keys under the TV say so: Back to Following, Previous stream, Next stream, The page goes on.
  - The heart follows the channel, with the app's burst.
  - The TV's light takes the colour of the channel in focus.
  - An open stream is alive: messages keep coming, its time goes on, and its picture comes slowly closer for 10 s, then stands still. It goes on until the visitor goes back or the TV leaves the window.
- **Three ways to press:** the remote's buttons, the keyboard's arrows, and the TV itself (a click on a card; a sideways swipe on a phone).
- **An invitation, once,** so that who only looks also sees what the app is for. 1.5 s after the page settles, or after the first look at a tab opened in the background, if nobody has touched anything, the remote presses Right, then OK: the stream fills the TV, in the TV's own place, with a message or two coming in; then Back and Left. The words, Download and the remote stay where they are. Under 5 s in all, never again after any input, never with reduced motion. A press during it counts on what the TV shows at that moment: OK, Left or Right on the open stream make it the visitor's, and it takes the page, from its top; the heart follows it where it is; Back closes it.
- **On a phone** a frame shows the focused card, close up, and moves with the focus. The remote is a D-pad under the thumb. Everything is in the first screen; the note about Android TV is left to Install. OK opens the stream inside the same frame, without its chat, which would be too small to read: the words and the remote stay, the four keys aren't needed, a swipe or the arrows change stream, Back returns. The same holds on a tablet held upright.

**Keys.** With the hero in view and nothing else focused, Left, Right and Enter drive the TV. Down goes from the first row to the second, then lets the page scroll. Escape closes an open stream wherever the focus is. A key held down counts once on OK. Space, Page Down, Home, End and Tab are never taken.

**Arrows between the page's controls.** As on the present site they move the focus to the nearest control on that side, with these rules, which become plain functions with tests:

- Left and Right stay in the row and in the section.
- Up and Down go to the nearest row of the same section, less than a window away; then to a control of another section that is wholly in sight; otherwise the key scrolls the page.
- The remote is entered at its OK.
- Tabs and settings choose as the arrow moves, without Enter. In a setting Up and Down choose too and stop at its ends; it is entered and left with Left, Right or Tab.
- The index's open list keeps the arrows to itself, as a menu does.

### 2. One evening

One scene stays still while scrolling moves the time from 20:58 to 23:10 and a few minutes on. The TV goes through what the app does, and the light changes with the channel.

| Time | Moment | What the TV does |
|---|---|---|
| 20:58 | Open | The TV shows the app's own opening, the two beams crossing beside the name. When most of it is in the window the beams swing aside, as in the app (`Opening.kt`), over Following; OK opens lunaplays |
| 21:04 | Ad break | The "Ad break skipped" note arrives, then the view moves to the bar, 15 s behind as the text says, with Back to live. Two lines under the TV: Twitch's is broken by the ad, Xtra TV's goes on |
| 21:31 | Points | +50 springs in and settles; then a poll comes in the chat |
| 22:47 | Raid | The countdown follows the scroll; at zero the player goes along to driftwave |
| 23:10 | Replay | kairo_tv's past broadcast with its chat, then at 2× |

- **Close enough to read.** The TV shows the whole screen first, so that one sees what changed, then comes close to what the moment is about. The text that a moment names (Back to live, +50, the poll, the raid and Stay here, 2×) is then never under 8 px on a computer or a tablet, 7 in a small window that is nearly square, and 10 on a phone. While the TV shows its whole screen, the labels around may be smaller: there one recognises the screen, and reads nothing.
- **One time.** The big clock and the bar always say the same minute. They stand nearly still in the first half of each moment, where there is something to read, and hurry on in the second: the raid's 42 seconds are two minutes of the clock, not ten.
- **The bar** at the bottom is the app's wavy bar and shows how far the evening is. Its five stops are links.
- **What follows the scroll directly:** the clock, the bar, the ad's lines, the raid's countdown, the broadcast's position. Nothing in the evening counts by itself. **What happens on a spring, at a threshold:** the words, the TV's screen, the light. A visitor who stops anywhere finds a finished picture; one who scrolls fast goes straight to the last moment.
- **Length:** three and a half windows of scrolling for the five moments.
- **On a phone** the TV is cropped on what matters in each moment and moves between them. Turning the phone keeps the moment.
- **Links:** each stop has an address (`#evening-4`), and a reload in the middle of the evening opens there, with no other moment seen first.
- **In a low window** (under 560 px, a phone on its side) the scene has a layout of its own: the TV at the left, the words beside it, the bar under them. Where not even that fits (under 300 px high, or under 540 px high and 600 px wide) the evening is the five blocks of reduced motion.

### 3. The chat, your way.

The same live TV, with four tabs (Beside the video; On top, see-through; On top, solid; Past broadcasts) and two controls: Side and Text size. Each choice animates the TV above. The TV and its controls fit the window together from 1024 × 768 up and on an upright phone, so the change is seen as it happens. The TV has the hero's edge and the channel's light. A few messages arrive when the section comes into view, for less than 5 s, and after each choice. On a phone the frame is close to the chat, so that it can be read; each choice first shows the whole TV, where one sees the chat move, then comes close again.

### 4. And for the TV.

Six pieces, each a small scene that shows its feature once when it comes into view, and again on hover, focus or tap. As it plays, the app's focus light comes on behind it in its own colour, and goes out when it leaves the window. Titles, drawings and words start at the same edge, on a phone too.

- **Follow with a heart:** the app's button, which can be pressed.
- **At your pace:** the wavy bar moves at 1×, 1.25×, 1.5× or 2×, as chosen.
- **Up to five people:** the profiles' shapes; the chosen one grows and morphs.
- **Sign in with your phone:** the code's eight letters settle, then the check.
- **Speaks 15 languages:** "Following" rolls through the app's translations and stops on the page's.
- **Updates itself:** the shape turns, the version changes, then the news and the Update button come in.

### 5. Put it on your TV.

The same words, steps and button as now, with the three numbered shapes turning in. The beams close on Download APK. Their light is the prototype's: it comes from beyond the window's sides, so that nothing cuts it at the section's top, and the dark behind the small text follows the lines as they are in each language.

### Footer and index

- The footer is as it is now, with the language picker. Its links are 44 px tall on a phone, and the index's button covers none of them at the page's end or when one has the focus.
- The index's marker is one shape that travels from link to link and changes shape on the way. Under 1320 px it is the button at the bottom right, as now. A jump leaves the keyboard's focus at the section, not on the button (the present site sends it back to the top). After the four links it keeps the one to the languages, as now; the prototype leaves it out.
- Every main button gives under the finger: a pill at rest, tighter corners when pressed, a spring when let go. Nothing around it moves.

## Design system

`docs/design-system.md` rules the page and the TV on it. Where the prototype or a drawing differs, the design system wins; where a frame of `design/xtra-tv.figcraft` differs from the app's code, the code wins, because it is what people have on their TV.

**Two scopes, the same names.** The page uses the landing's values (`tokens.css`, exported from `design/landing.figcraft`). Inside `.xtv` the same role names take the app's values (`tv/app-tokens.css`, exported from `design/xtra-tv.figcraft`): `--md-sys-color-primary` is #7A3CFA on the page and #9B6DFB on the TV. So the colours that seemed to be missing (#9B6DFB, #160B2D, #EFE8FE, #8E8E96, #C8C8D0) are not new tokens: they are the app's `primary`, `on-primary`, `on-primary-container`, `on-surface-variant` and `on-secondary-container`. Lengths there are the app's px without a unit, multiplied by `--u`.

**What a rule may hold:**

- A colour is a role of its scope, or a mix of roles. A streamer's colours come only from the app's `focusTones()`.
- On the page a length is a token, or a calculation on tokens declared under a name of its own at the component's root. On the TV it is `calc(var(--xtra-…) * var(--u))`; a plain number of px only for what is computed from the 1920 × 1080 frame (the video's place, `videoTop`), as in the app.
- A text has a type role. The evening's clock is a role too, added to the landing's.
- A motion uses `md.sys.motion.spring.*`, by the app's own rule: fast spatial for buttons, tabs and rows; default spatial for a card's focus and the points; default then slow spatial for the heart; effects for fades. The one exception is the app's too: the opening's 900 ms linear (`xtra.motion.opening`).
- Shapes are Material's, the ones the system lists. Follow goes SoftBurst, then Cookie9Sided.
- Magenta (`tertiary`) is for channel points only, never beside LIVE; the red of `follow` for the heart only.
- Solid colours. Gradients belong to light and to the scrims over a picture. No see-through surfaces.
- Over the video nothing moves by itself: the player's wave stands still. The slow push-in of an open stream is the picture's own, as a video moves.
- **A new token goes first to `docs/design-system.md` and the design file,** then to the CSS by export. This work adds: the springs as damping and stiffness, `follow`, `on-follow` and `people/0…4` to the landing, and the clock's type role.

**What this changes in the prototype's TV.** It was drawn from the frames; compared with the app's code on 2026-12-24, these differ, and the site follows the code:

| Where | The app |
|---|---|
| Top navigation | Its right margin is the page's (116). With the focus on a card no item has the light pill: Following's icon is white, the others grey, then the person's picture |
| Following | Tabs 24 under the title and 8 apart; the count 20 after the title; the chips 12 from the preview's edges |
| A card | The container is 16 around the whole card, whose preview keeps its size; title and category keep their colours; the picture has the streamer's tones at rest too |
| Player | The title 16 after the badge; the chips at the title row's top; live, the focus starts on Chat, behind live or in a past broadcast on the bar; a group's focused button takes its room from the others |
| Arrows | With the controls shown, the streams before and after stand at the sides, as in the app. They say what Left and Right do |
| Chat | 480 wide beside the video too; emotes 40 px; see-through is the app's lightest, 50 % |
| Poll and raid | As wide as the chat's text; the head and the votes in `on-surface-meta`; options 8 apart; the raided channel's picture in the accent's tones |
| Points | The whole of it springs in from its left, at 0.4 of its size |

**What this changes on the page:** the remote's body is solid; the light behind "Sign in with your phone" is not magenta; the five people's colours are `people/0…4`.

**Tests keep it so:** `test_style.py` reads every stylesheet with these rules, and `test_tokens.py` compares the exported tokens of both scopes with the tables of `docs/design-system.md`.

## Motion

- **Springs:** Material 3's expressive scheme, the same the app uses. As a CSS `linear()` easing where a motion has a fixed end, as a small spring in JavaScript where it can be interrupted.

  | | Spatial (moves, sizes, shapes) | Effects (colour, opacity) |
  |---|---|---|
  | Fast | damping 0.6, stiffness 800 | 1, 3800 |
  | Default | 0.8, 380 | 1, 1600 |
  | Slow | 0.8, 200 | 1, 800 |

  Read from the app's own library (`material3` 1.5.0, `ExpressiveMotionTokens`) on 2026-12-24.
- **Every motion can be interrupted** and turns back from where it is.
- **At rest nothing runs:** no animation frame, timer or animation while the visitor does nothing, and nothing off screen. One exception: a stream the visitor has opened in the hero goes on while it is in the window.
- **Nothing moves by itself for more than 5 s** unless the visitor started it (WCAG 2.2.2). The open stream passes: OK starts it, Back stops it.

## Access

- **The TV** is one group with a name; its inside is hidden from screen readers. A polite live region says what has the focus and what opened, only after the visitor's own presses.
- **The remote's keys, the tabs, the controls and the evening's stops** are real buttons, tabs, radio buttons and links, with names in the page's language.
- **Reduced motion:** the evening becomes five blocks, one after the other, each with its own still TV. The hero and the chat work, and change at once.
- **Without JavaScript:** the whole text, a picture of a stream in each TV, no control that does nothing, and a lead without its second sentence, because that TV doesn't work. The hero and Install are black behind the text, as on the present site: the beams are drawn by a script. If the script of the hero, the evening, the chat or the pieces doesn't load, the page becomes this one, with the beams crossing on Download APK if theirs did.
- **Contrast:** text over the light keeps 4.5:1 at the 1st percentile, with every channel's colour, in the hero and with a stream open.
- **Forced colours:** what is chosen or focused can be told apart; the TV keeps its own colours, being a picture of the app.

## Constraints

Those of the 2026-12-16 design. What they mean here:

- **Budgets,** measured by `check.py` as today, on raw file sizes. The present first screen weighs 290 KB; the prototype asks for 713 KB in its first second (about 330 compressed). *Claude's call* on how it comes under 500:

  | What | About |
  |---|---|
  | The evening, the chat and the six pieces' scenes, styles and pictures wait until the page has time | −135 KB |
  | Each page carries one language's words, in its HTML | −15 KB |
  | The light's noise is a binary file, not text | −33 KB |
  | `build.py` drops whole-line comments and indentation from CSS and JavaScript | −60 KB |

  That leaves about 480 KB, with the bold font that `check.py` counts because the stylesheet names it. The margin is thin, so the build measures it from its first step.

  Every language's page is checked against both, as today. `check.py` has to learn two things first, with their tests: what waits (a dynamic `import()`, a stylesheet a script adds) counts in the page's budget and not in the first screen's (today a dynamic `import()` counts in both); and what a script loads by its address (the streams' pictures, the emotes, the opening's lights, the noise) counts too. *Claude's call:* those addresses are written in the page, where `build.py` gives them their hashed names and `check.py` sees them; no script writes a path. There are two attributes: `data-src` for what the first screen shows (the eight cards, the stream in focus), counted in both budgets, and `data-src-later` for everything else, counted in the page's only. The invitation's stream and its emotes are "later": they load after the page has settled, and the invitation waits for them. The parts that wait must be there before a link to a lower section lands, or it lands in the wrong place. The whole page is far from its limit: 0.86 MB, the TV's pictures and emotes included.
- **The start:** the light's program is compiled without holding the page, and the TV's glow is drawn in an idle moment (both held it for 0.1 to 1 s before they were changed in the prototype). Nothing moves while the fonts load.
- **Tokens only,** as "Design system" says. *Claude's call* on the test's rule for own properties: a component may declare its own, not only in `:root`, when its value is a token, a calculation on tokens, or its unit (`--u`); one that animates is registered with `@property`. The design system's names (`--md-…`, `--xtra-…`) are declared nowhere but in the exported files.
- **The light keeps its reference.** The rule of the first design stays: the drawn light matches `site/tools/light_reference.py` within 1 to 2 levels. *Claude's call:* the reference comes first. The hero's light and Install's are written again in Python from the numbers of the prototype's `base/light.js` (`heroScene`, `heroShades`, `heroFade` and the `close` scene), the hero's also as it is with a stream open; then `light-reference.json`, then `light.js`. The prototype's `ref/lights.py` is only the first drawing and differs from it. When the hero's script is missing, the beams cross on its Download APK by the same function, with no reference of its own.
- **Browsers:** the last two versions of Chrome, Edge, Firefox and Safari. Where CSS scroll-driven animations or `linear()` are missing, the page works with a simpler motion.

## Building it

- **Files:** one template, ES modules and `build.py` stay. *Claude's call:* the template takes the TV, the evening, the chat and the pieces as separate files, and each has its own stylesheet beside `style.css`, so that no file grows past what can be read at once and what waits can wait. `test_style.py` reads every stylesheet, not only `style.css`.
- **From the prototype:** the TV component, the springs and the shapes can be carried over after review and with tests. The rest is written again against this document. The prototype's folder is outside git, so only the main checkout has it: a worktree reads it there. It is deleted once the site is live.
- **Texts:** the new English texts are the prototype's `shared/strings.js`. The other 14 languages are translated as the first time, in the voice of the app's own strings; a button's name quoted in a text is the app's own translation of it. The app's words on the TV are copied from its `strings.xml` files, and a test compares them. Andrian reviews the Italian.
- **The design file:** *Claude's call.* It doesn't hold up the build: the tokens go in first (with `docs/design-system.md`), and at the end, in the same pull request, the landing's page is redrawn from the finished site at 1440 and 390 px. The proposals page is deleted then.

## Checks

All in CI, with nothing to install. Today's stay (`test_*.py`, `check.py`), and these follow the new page:

- `test_style.py`: the sections (evening, chat, tv, install instead of seven), the chat's four tabs instead of six in two groups, the index's four links and the one to the languages;
- `test_site.py`: the page's lists. The three steps under "No ads, no breaks." go, the six details become the six pieces, and the evening brings two ordered lists, its moments and its stops;
- `test_i18n.py`: the facts that strings must keep, for the strings that go and those that come; the line break, now in the evening's five titles and not in the hero's headline;
- `light.test.mjs`: the hero's crossing, now on the remote's OK, and where its light goes out under the section; Install's beams from beyond the sides, without the fade at its top; both against the new reference.

New ones:

- the TV's state logic (moving, opening, going back, changing stream), the evening's thresholds and the arrow keys' rules are plain functions with tests, as `site/tests` does now;
- every control has a name in every language, and no id appears twice;
- the TV's words are the app's, in every language;
- every token of both scopes has the value `docs/design-system.md` gives it;
- the budgets, for every language, with what waits and what scripts load.

By hand before release, on this PC and on Andrian's phone. *Claude's call* for Safari, which this PC doesn't have: pictures of the whole page from Safari on one of GitHub's macOS runners, free for a public repository, taken once the hero and the evening stand and again before release. If the phone is an iPhone, it does this too.

- the TV against the app, on pictures of its own screens: Following, live, ad break, points, raid, past broadcast;
- the whole page by keyboard, with a screen reader, with reduced motion and without JavaScript;
- all 15 languages at 1440, 1024, 390 and 320 px;
- scrolling the whole page on the phone without a visible stutter.

### What the prototype has shown so far

Measured on 2026-12-24 in headless Chrome on this PC, in English, Italian and German, from 320 to 2560 px wide.

- **Contrast** at the 1st percentile: the hero's text is 4.7:1 or more with each of the eight channels in focus, 5.6:1 or more during the invitation, 8.9:1 or more with a stream open; the six pieces' text 8.4:1 or more over their lights; Install's 4.5:1 or more.
- **The invitation** moves for 4.5 to 4.8 s in all.
- **At rest:** no animation frames, timers or changes in every section, 8 s after arriving.
- **Work while scrolling,** with the PC's graphics card: 1 to 3 ms a frame, 23 ms at the worst. With the processor slowed four times, 3 to 8 ms.
- **Layout shift** while loading, in English: 0 at 1440, 1024 and 390 px wide. In Italian and German the prototype shifts by 0.01 to 0.12, because it changes the language in the browser; the real pages come in theirs.
- **Keyboard:** 42 presses of Tab from the top to the end at 1440 px, in reading order, all with a visible ring, none a trap.

**Not shown yet,** and part of the checks by hand: a real phone, Firefox and Safari, a real screen reader, frames per second as a person sees them.

## Left to the builder

- How each part is split into files, and its class names.
- When exactly the parts below load, within the budgets.
- The exact thresholds of the evening, starting from the prototype's.

## Watch for

- **The TV drifting from the app.** The app changes often; the page shows three of its screens. When one changes, the component changes in the same release.
- **Long headlines** in German, Polish and Russian in the hero, where the TV and the remote must stay in the first screen.
- **The evening's length.** It is still about two fifths of the page on a phone. If it drags on a real one, shorten the moments before removing one.
- **Layers.** Every part keeps its own `z-index` values to itself (`isolation: isolate`): in the prototype both the hero's TV and a chosen speed were painted over the index.
- **A phone on its side,** where the chat's text and the whole TV don't fit together: the TV loses its top, not its text size.
