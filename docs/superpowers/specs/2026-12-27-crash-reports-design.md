# Crash reports, sent from a phone

2026-12-27. Andrian asked for "the same crash system as Cathode". That one came out with Cathode 0.3.0 the same day; its
design, its ways not taken and its measures are in its own repository, in the document of the same name. This one says
what Xtra TV gets and where it differs. The drawings are the page
"Crash reports" of `design/xtra-tv.figcraft`. The differences are Claude's call; Andrian approved them with the drawings
the same day ("perfetto implementalo").

## Goals

- After a crash, whoever has a phone sends what we need in a minute, without a computer.
- What arrives says which version, which TV, which page, how much memory was left, and where in the code it happened.
- Nothing leaves the TV by itself, and whoever sends reads all of it first.
- A report never says anything of the account, the channels, the chat or what was searched for.

## Non-goals

- No server of ours, no crash service, no count of crashes.
- Not the whole log: it doesn't fit in a code.
- It finds crashes; it mends none.

## On the TV

- **After a crash** the next start shows "Xtra TV closed unexpectedly" and the code, before "Who's watching?" and with
  nothing else begun, so a first screen that crashes can't take the code away. Continue, or Back, goes on to the app.
- **Once for each kind:** the same error in the same place, in the same version, doesn't show by itself again. It counts
  as shown when the code is on the screen, or when the page is left.
- **Settings › About, "Report a problem",** a row after "Check for updates automatically": the last crash, with its day
  and time as the row's value, or without one a report with the version and the TV, for any other problem. The last
  crash is kept until another takes its place or the version changes.
- **The code** is at most 89 modules a side, 8 px each on the 1920 of a drawing, in a panel of 776 (`qr/report`, a new
  token). A longer error loses lines from its middle, and says how many.
- The texts are in the 15 languages, the report in English.

## What counts as a crash

| How it ended | Android 8 to 10 | Android 11 and later |
|---|---|---|
| An error in Kotlin or Java | Xtra TV writes it down as it closes | the same |
| An error in native code | from Android's own crash log, until the TV restarts | the same, or Android's list of how apps ended |
| It stopped answering | not known | Android's list |
| Closed for lack of memory, while on screen | not certain: a TV unplugged looks the same | Android's list, on the TVs that say it there |

What is certain shows by itself; what isn't is one more fact in the report of Settings. For this the app keeps a small
file: which page shows, since when, and how much memory is free. A normal start reads only that file.

## The report

    Xtra TV 1.0.0
    TV: NVIDIA SHIELD Android TV, Android 11, 32-bit
    Memory: 214 MB free of 1.9 GB
    Page: Player, 42 min after the start
    When: 27 Dec 2026, 21:14

    java.lang.IllegalStateException
    at g3.b0.x:214
    …

- **What an error says of itself is dropped,** since it can hold a channel, an address or a token: only its class and its
  lines stay, and the sentences Android writes about code alone, each on a list with its exact shape.
- **A page is named by its kind** ("Player"), never with its arguments: a route here carries the channel's name.
- No serial number and no identifier of the TV.
- **In the link** the report follows the `#`, which a browser sends to no server: a version, then the text packed with a
  list of words that app and page share, in digits. A list that was released never changes; a better one is a new
  version, and the page keeps both.
- **The lines need a key:** the release build shortens every name. The release workflow attaches the file that turns
  them back (`xtra-tv-mapping.txt.gz`) to the GitHub release, and `scripts/read-report.ps1` gives a report its lines
  again. The updater takes the release's first `.apk`, so it isn't disturbed.

## The page

One address for every language, `/xtra-tv/report/`, since the link can't know the phone's: the page picks the browser's
language among the 15, or English. On the site's tokens and fonts, drawn for 390 and 1440 px.

- **Open a GitHub issue** opens the form with title and report filled in; whoever sends presses the last button there.
  When the address would be too long, the report is copied instead and the form says to paste it.
- **Share** gives the text to any app, and isn't there where the browser can't. **Copy** always is.
- **"What were you doing?"** goes first and can stay empty. Without a crash it is "What is wrong?", and must be filled.
- **It trusts no link:** it shows only the facts it knows and lines that look like lines, always as text; it loads
  nothing from other sites and keeps nothing.
- A link cut on its way, of a later version, or on a browser too old gets "No report here".

## Where it differs from Cathode

| | Cathode | Xtra TV |
|---|---|---|
| The video service's name | hidden in the report | stays: Xtra TV names Twitch openly |
| "Report a problem" | a row of Settings, before About | a row of About, where the version and the updates are |
| A start for a cast | leaves the report for the next one | there is no cast; only the debug build's start on a channel skips it |
| The list of words | from Cathode's shrunk build | made anew from Xtra TV's |
| The site | one page, words chosen in the browser | a page for each language, made by `build.py`, which learns to make this one too |
| The script that gives the lines back | shell | PowerShell, like the others here |

## Approaches

**How a report leaves the TV.** A code with the report inside, to a page of ours: Andrian's choice for Cathode, and the
one asked for here. A page served by the TV over the home network holds the whole log, but needs both on the same network;
a crash service would hear of every crash, but sends data to a third party by itself.

**How the code is shared with Cathode.**

1. **Copied and adapted** (chosen). The two apps have different rules for failures, texts, tokens and tests, and each
   can change its own. A bug found in one has to be mended in the other by hand.
2. **A library both use.** One place to mend, but a third repository to release, for about ten small files.

## Left to the builder

- `core/report` writes, reads, cleans and packs, and knows no screen; it has the interface too (`Reports`), since
  `core/model` depends on nothing, not even on coroutines. `feature/report` is the screen, shown by `app` before the shell
  and through a route from About.
- `QrCode` moves from `feature/signin` to `core/designsystem`, since two features now draw one.
- Cathode's `runCatching` becomes `quietly`, or a `catch` of its own where an `Error` must be caught too.
- If a report can't be read within a second, or its screen itself fails once, the start goes on to the app.
- The page lives in its own folder, `site/report/`; its words are in the site's `i18n/` files, which the site's tests
  already hold to 15 languages.

## Checks

- Tests first: what is dropped, with channels, addresses, tokens and searches hidden in errors of every shape; app and
  page against the same examples; the longest report still in 89 modules; shown once, and nothing else begun.
- On the emulator, a release build, with a crash made from outside (`am crash`, a signal) on Android 8 and 11: nothing
  in the app can be used to crash it.
- The 15 languages on the TV and on the page; the page at both widths, and with links that are cut, wrong or hostile.
- A report from a release build gets its lines back with the script.
- With Andrian: a real phone reads the code from the sofa; on the Shield, a normal start takes as long as before.
