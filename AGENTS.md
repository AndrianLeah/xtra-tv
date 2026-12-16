# Xtra TV

- **Modules:** `app` wires the screens; `feature/*` are screens, `core/*` are what they share. A feature depends on `core`, never on another feature; `core/model` depends on nothing.
- **Tests first,** and the full suite (`.\gradlew test :app:assembleDebug`) before every commit.
- **Every text in all 15 languages:** a string added to `values/strings.xml` goes to every `values-*` folder in the same commit (`TranslationsTest`).
- **Design system:** nothing outside `core/designsystem` writes a colour, length, radius or text style by hand: use `MaterialTheme` and `XtraTheme`. Add a missing token to `docs/design-system.md` and `core/designsystem` first (`DesignSystemTest`).
- **Geometry:** a size computed from the 1920×1080 frame (the video's, the chat's width, `videoTop`) is the one place an integer px may be derived outside the tokens.
- **See also:** `docs/design-system.md`, `RELEASING.md`, `UPSTREAM.md`.
