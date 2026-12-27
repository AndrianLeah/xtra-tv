# Xtra TV

- **Modules:** `app` wires the screens; `feature/*` are screens, `core/*` are what they share. A feature depends on `core`, never on another feature; `core/model` depends on nothing.
- **Tests first,** and the full suite (`.\gradlew test :app:assembleDebug`) before every commit. What tests share (key input, `press`, the main dispatcher's rule, sample models, the TV's screen for Robolectric) is in `core/testing`: use it, don't copy it.
- **No warnings:** a Kotlin warning fails the build (`configureKotlin` in `build-logic`), so a Kotlin or library update that brings one is fixed in the same pull request. Fix the cause rather than suppress it; `val _ =` drops a result on purpose.
- **Every text in all 15 languages:** a string added to `values/strings.xml` goes to every `values-*` folder in the same commit (`TranslationsTest`).
- **Design system:** nothing outside `core/designsystem` writes a colour, length, radius or text style by hand: use `MaterialTheme` and `XtraTheme`. Add a missing token to `docs/design-system.md` and `core/designsystem` first (`DesignSystemTest`).
- **Geometry:** a size computed from the 1920×1080 frame (the video's, the chat's width, `videoTop`) is the one place an integer px may be derived outside the tokens.
- **Routes:** every route lives in `core/navigation`'s `Routes.kt`, the file `RoutesTest` reads. A route's arguments are strings, numbers and booleans; an enum goes as its name (`PlayerRoute.arrivedFrom`), because R8 renames enum classes and a release build can't find them by name.
- **Requests:** a request goes through `core/network`'s `fetch` (or `stream`), never `execute()`: cancelled, it ends at once.
- **Failures:** one that only gives a default goes through `core/model`'s `quietly`, which lets a cancellation through; `runCatching` swallows it (`FailuresTest`). What must come sooner or later while a video plays is asked for with `untilAnswered`.
- **Crash reports:** a report (`core/report`) says nothing of whoever watches: no account, channel, message or search. Of an error's own words only the sentences of `Sentences.kt` go in, and of a page only its kind. `site/report/words/words-1.txt` was released: it never changes, and better words are a new file with a new version. `site/tests/reports.json` holds the examples that the app and the page must both read.
- **See also:** `docs/design-system.md`, `RELEASING.md`, `UPSTREAM.md`.
