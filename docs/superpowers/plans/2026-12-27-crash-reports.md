# Crash reports implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task (Andrian asked for the whole of it, release included, on 2026-12-27; one session, no sub-agents). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** after a crash the next start shows a code that takes the report to a phone, which opens it on our site and helps to send it.

**Architecture:** `core/report` writes down how each run goes, asks Android how the last one ended, and packs a cleaned report into a link. `feature/report` draws the link as a QR code, before the whole app after a crash and as a page from Settings › About. `site/report/` unpacks the link in the browser. The code is ported from Cathode's `core/report` and `feature/report`, adapted to the rules here.

**Tech stack:** Kotlin, Compose, Hilt, ZXing, Robolectric; plain HTML, CSS and JavaScript; Python for the site's build; PowerShell and R8's retrace for the script.

**Spec:** `docs/superpowers/specs/2026-12-27-crash-reports-design.md`

## Global constraints

- Link: `https://andrianleah.github.io/xtra-tv/report/#` and at most **1,609** digits: byte 1, then raw deflate with `words-1.txt` as its dictionary, all as one decimal number.
- Code: at most **89** modules a side, **8** px each, margin of 4 modules each side, panel **776** px, corners `extra-extra-large`.
- A report's first line is `Xtra TV <version>`; its facts are `TV`, `Memory`, `Page`, `When`, `Last time`; at most 200 lines of 200 letters.
- A report says nothing of the account, the channels, the chat or the searches: an error's message is dropped unless it has one of the exact shapes of `Sentences.kt`; a page goes in by its route's kind (`Player`), without its arguments.
- Nothing is sent by the app or by the page itself.
- `quietly` instead of `runCatching` (`FailuresTest`); no hand-written value outside `core/designsystem` (`DesignSystemTest`); every text in 15 languages (`TranslationsTest`, `site/check.py`); no Kotlin warning.
- Full suite before each commit that touches the app: `.\gradlew test :app:assembleDebug`. For the site: `python -I -m unittest discover -s site`, `node --test "site/tests/*.test.mjs"`, build, `check.py`.
- Nothing on the Shield without Andrian's OK. Commits without AI attribution.

## Review focus

1. A start after a normal exit (Home, the TV asleep, an update that closes the app) shows no report. → Task 1 (`AndroidReportsTest`), Task 6 on the emulator.
2. The report's own code fails, or its words are missing: the app opens all the same, and does not come back to it. → Task 1 (`trying`), Task 3 (`BeforeAllTest`).
3. A crash whose message holds a channel's name, a token or a search: none of it is in the link. → Task 1 (`SentencesTest`, `AndroidReportsTest`).
4. A link cut on its way or written by somebody else: "No report here", and never markup. → Task 4 (`report.test.mjs`).
5. The language chosen in Settings, not the TV's, is the report's too; before "Who's watching?" it is the TV's. → Task 3.

---

### Task 1: `core/report`: how a run ended, and the link that carries it

**Files:** create `core/report/build.gradle.kts`, `core/report/src/main/kotlin/…/core/report/{Reports,AndroidEndings,AndroidReports,Catcher,CrashLog,ReportLinks,ReportText,RunNotes,RunWatch,Sentences,Trace}.kt`, their tests (`AndroidReportsTest`, `CatcherTest`, `CrashLogTest`, `ExitReasonsTest`, `ReportLinksTest`, `ReportTextTest`, `RunNotesTest`, `RunWatchTest`, `SentencesTest`, `TraceTest`) with `crash-log-{8,11}.txt`, `site/report/words/words-1.txt` (a draft until Task 5), `site/tests/reports.json`, `core/testing/…/FakeReports.kt`; modify `settings.gradle.kts`, `core/testing/build.gradle.kts`.

**Produces:**
- `interface Reports { val waiting: Boolean; val last: StateFlow<Report?>; suspend fun toShow(): Report?; fun shown(report: Report); suspend fun now(): Report }`, `class Report(val link: String, val crashedAt: Instant?)`
- `fun watchRun(app: Application, version: String): RunWatch`; `RunWatch.page(name: String)`, `RunWatch.lastMayHaveCrashed`; `fun reportsOf(context: Context, run: RunWatch, version: String): Reports`
- `FakeReports(waiting, last)` with `found: CompletableDeferred<Report?>`, `shown: Set<Report>`, `CRASHED`, `NOTHING_CRASHED`.

- [ ] Port the tests: the package, JUnit's assertions, `Xtra TV` for the first line; samples with a channel's name, a token and a search. They fail to compile.
- [ ] Port the code. Without Cathode's `withoutName`. `Catcher` keeps a `catch (Throwable)` of its own.
- [ ] `ReportLinksTest` reads `site/tests/reports.json`: each report gives a link that reads back as it; the longest keeps within 1,609 digits.
- [ ] The suite of the module passes; commit.

### Task 2: the code in the design system

**Files:** move `feature/signin/…/Qr.kt` and `QrTest.kt` to `core/designsystem`; modify both `build.gradle.kts`, `SignInScreen.kt`, `XtraTheme.kt`, `docs/design-system.md`.

**Produces:** `QrCode(text, modifier, compact = false, onShown = {})`: whole-pixel modules, centred, no quiet zone of its own; `Step(shape, number, text)` in `core/designsystem`; `XtraTheme.size.qrReport` (776), `XtraTheme.space.reportGap` (40), `XtraTheme.space.reportColumns` (80), `XtraTheme.space.reportMargin` (32: four modules of 8).

- [ ] `QrTest`: the code drawn at 776 with 1,609 digits is read back by ZXing, its modules are 8 px; `onShown` is said once and only when it is drawn; the sign-in's code reads back at 348.
- [ ] The code; the tokens go into `docs/design-system.md` first. The suite passes; commit.

### Task 3: the screen, the row in About, the start

**Files:** create `feature/report/{build.gradle.kts, …/BeforeAll.kt, ReportFeature.kt, ReportPage.kt}`, 15 `strings.xml`, `BeforeAllTest`, `FromSettingsTest`, `ReportPageTest`; `app/…/di/ReportModule.kt`, `ReportAtStartTest`; modify `settings.gradle.kts`, `app/build.gradle.kts`, `Routes.kt` (`data object ReportRoute : Route`), `XtraTvApp.kt`, `MainActivity.kt`, `Shell.kt` (`onPage: (String) -> Unit = {}`), `feature/update` (`AboutSection.kt`, `UpdateEntry.kt`, 15 `strings.xml`, `AboutSectionTest`), `ShellTest`.

**Produces:** `@Composable fun BeforeAll(reports: Reports, wanted: Boolean, app: @Composable () -> Unit)`; `fun mayBeginWithReport(opensChannel: Boolean, restored: Boolean, first: Boolean): Boolean`; `NavDestination.kind: String?` ("Player" for `PlayerRoute`).

- [ ] `BeforeAllTest`: nothing of the app is composed while a report is looked for or shown; Continue and Back both open it; a start with nothing waiting composes it at once.
- [ ] `ReportPageTest`: the drawing's words for each of the three cases, the focus on the button, the panel at `Rect(1028, 152, 1804, 928)`, the day and the time as the TV's clock is set.
- [ ] `AboutSectionTest`: the row after "Check for updates automatically", empty without a crash, "Last crash: 27 Dec, 21:14" with one, in the app's language; it opens `ReportRoute`.
- [ ] `ShellTest`: a page's kind reaches `onPage`, never its arguments.
- [ ] The report before the app is in the TV's language and theme (`XtraTvTheme`, `WithLanguage`), and the window turns black when it shows.
- [ ] `XtraTvApp.attachBaseContext` calls `watchRun` before Hilt; `onCreate` asks for `Reports` only if `lastMayHaveCrashed`.
- [ ] Full suite; commit.

### Task 4: the page on the site

**Files:** create `site/report/{index.html, report.css, report.js, unpack.js, message.js}`, `site/tests/report.test.mjs`; modify `site/build.py`, `site/404.html`, `site/language.js` (exports `storedLanguage`), 15 `site/i18n/*.json` (`report.*`), `site/test_site.py`, `site/test_i18n.py`.

**Produces:** `build/site/report/index.html`, one page with `{{report-words}}`: the `report.*` strings of every language as JSON; `unpack(hash, wordsOf): Promise<{facts, lines} | null>`; `issueAddress`, `whole`, `titleOf` in `message.js`.

- [ ] `report.test.mjs`: every example of `reports.json` unpacks to its facts and lines; a link that is cut, of version 2, of 3,001 digits, or with markup in its lines gives null or drops them; the issue's address holds the report up to 6,500 characters once encoded twice, and else asks to paste it.
- [ ] `test_site.py`: the page is built once, is not in the sitemap, loads the words by their hashed name; `404.html` sends `/report/%23…` to `/report/#…`.
- [ ] Look at it in a browser at 390 and 1440 px, with a crash, a problem and no report, in English, German, Russian and Japanese; the keyboard; Copy; the issue's address. Commit.

### Task 5: the release, the script, the words

**Files:** `.github/workflows/release.yml`, `scripts/read-report.ps1`, `scripts/read-report.tests.ps1`, `README.md`, `RELEASING.md`, `AGENTS.md`; `site/report/words/words-1.txt` and `site/tests/reports.json` made for good.

- [ ] `scripts/read-report.ps1 [-Mapping <file>] [<report>]`: gives an obfuscated line its file and number back, inlined places too; refuses a text that isn't a report and a version that is a path; says how to get a mapping that isn't there.
- [ ] The workflow attaches `xtra-tv-mapping.txt.gz` after the APK.
- [ ] The words, from what a release build runs on Android 8 and 11: Android's own places (which keep their names), the shapes of a report, the page names. From here on the file never changes.
- [ ] Full suite; commit.

### Task 6: on the emulator, then out

- [ ] A release build on Android 11 and Android 8: `am crash` in Following, in the player and at "Who's watching?"; `kill -SEGV`; a normal exit; the same crash twice; Settings › About; the link of the screen's own code opened on the built site; the script on that report.
- [ ] The time of a normal start, before and after.
- [ ] One review of the whole branch; its findings fixed.
- [ ] Full suite, push, pull request, CI green, squash merge; the page is online and reads a link.
- [ ] Tag `v0.10.0` with its notes; the release has the APK and the mapping; the APK is signed `CN=Xtra TV`, and installs over 0.9.4.
