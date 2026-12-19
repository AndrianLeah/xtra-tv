# Design system on M3 tokens Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Xtra TV's app, its design file and its landing file all follow one design system on Material 3's tokens, with Xtra TV's values, and nothing outside `core/designsystem` writes a colour, length, radius or text style by hand.

**Architecture:**
- `core/designsystem` holds every token. `XtraTvTheme` fills `MaterialTheme` (ColorScheme, Typography, Shapes), and `XtraTheme` holds what Material lacks.
- Shared components replace the patterns copied across features.
- Each feature module then moves onto them.
- Two tests keep it true: `TokensTest` (code = `docs/design-system.md`) and `DesignSystemTest` (no hand-written values outside `core/designsystem`).
- The FigCraft files are brought to the same tokens by their own agents, in parallel with the code.

**Tech Stack:** Kotlin 2.4.10, Jetpack Compose with Material 3 Expressive (material3 1.5.0), Robolectric Compose tests, Gradle 9.6.0 / AGP 9.3.1, JDK 21; FigCraft (MCP and `figcraft-cli`) for the design files.

**Spec:** `docs/superpowers/specs/2026-12-15-design-system-m3-design.md`. Token values: `docs/design-system.md`. Per-screen changes and the old-value → token mapping: `docs/superpowers/specs/2026-12-15-design-system-m3-migration.md` (deleted after v0.5.0; in the history). Read all three before any task.

## Global Constraints

**Source of values**
- Every value comes from `docs/design-system.md`. A value missing there is added there first, in the same commit.
- **Rule of truth:** the approved mockups. These code fixes made after approval stay:
  - the 344 px card (fa07e0253);
  - the still, lower and longer wave (80295c136);
  - the poll leader's colour across its share and the end screens' focus (612762354).

**Behaviour**
- **No logic changes:** no new feature and no new text. The only exception is (b): the end screen's neighbours show "category · viewers", built from data and formatting the app already has.
- **(a)** No quality-panel subtitle.
- **(c)** The settings chevron stays.
- **Nothing moves by itself over the video.** The player's wave stays still.
- **Fit the languages:** every text fits in all 15 languages, and `TranslationsTest` stays green.

**Code conventions**
- **Units:** `N.px` is half a dp; a token's px value is the mockup's.
- **Names:** kebab-case and slash segments in the docs become camelCase in Kotlin: `surface-container-high` → `surfaceContainerHigh`, `xtra.space.nav-end` → `XtraTheme.space.navEnd`, `xtra.size.control/large` → `XtraTheme.size.controlLarge`, `xtra.space.step/4` → `XtraTheme.space.step(4)`.
- **Modules:** `app` → `feature:*` → `core:*`; features join through Hilt sets. Tests come first, and the whole suite is green before every commit: `.\gradlew test :app:assembleDebug`.
- **Robolectric component tests** use `@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")` and assert sizes in `N.px`, as `PillButtonTest` does.

**Git**
- **Commit messages:** a sentence in the repository's voice, as `git log` shows. No `feat:` prefix and no AI attribution.
- **Branch:** `design-system`. Stage only the task's files: the two `.figcraft` files belong to their agents' tasks.

**Devices**
- **Shield:** nothing runs on it without Andrian's OK for that step.
- **Emulator:** `XtraTV_API30` for daily checks.

## Review Focus

1. **Long and CJK text in the new sizes:** a Japanese title on a stream card keeps its category whole at 344 px; a Polish label in a button group doesn't overlap its neighbour; a long Spanish game name in the player's info block doesn't run under the buttons. Tests: Task 7 (StreamCard) and Task 10 (PlayerInfo).
2. **A streamer whose colour is near black or near white:** their focus tones keep a visible edge and readable text on the new surface ladder. Test: Task 1 (`FocusTonesTest`).
3. **A person's own colour in the top bar:** five people, then a removed one and a new one, each with a stable colour from `xtra.color.people` (never violet). Test: Task 7 (`TopNavigationTest`).
4. **The chat's text-size setting at its smallest and largest:** `XtraTheme.type.chat(size)` follows it, and emotes and badges scale with it. Test: Task 11.
5. **Empty and failed states:** Following, Browse, Search, Channel, VOD, clip, Ended and Skipping an ad all draw the same `StateMessage` (260 shape, display-medium title). Test: Task 9 and Task 11.

---

### Task 1: The tokens in code, checked against the docs

**Files:**
- Create: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/XtraTheme.kt`
- Modify: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/Theme.kt`, `FocusTones.kt`
- Test: `core/designsystem/src/test/kotlin/io/github/andrianleah/xtratv/core/designsystem/TokensTest.kt`, `FocusTonesTest.kt`

**Interfaces:**
- Produces:
  - `val XtraColorScheme: ColorScheme`: every `md.sys.color` row.
  - `val XtraTypography: Typography`: the 15 `md.sys.typescale` rows, with Bricolage or Rethink, weight, size, line height and tracking.
  - `val XtraShapes: Shapes`: the `md.sys.shape.corner` steps, including largeIncreased, extraLargeIncreased and extraExtraLarge.
  - `XtraTvTheme` passes all three to `MaterialExpressiveTheme`.
  - `object XtraTheme`:
    - `val palette: XtraPalette` (primaryKey, tertiaryKey);
    - `val colors: XtraColorRoles` (one `Color` per `xtra.color` row, plus `people: List<Color>`);
    - `val space: XtraSpace` (`fun step(n: Int): Dp` plus one `Dp` per role);
    - `val size: XtraSize` (one `Dp` per role);
    - `val type: XtraTypeRoles` (`fun initial(picture: Dp): TextStyle`, `val numeral: TextStyle`, `fun chat(px: Int): TextStyle`);
    - `fun focus(brand: Color): FocusTones`.
  - `AccentTones = focusTones(XtraTheme.palette.primaryKey)` and `HighlightTones = focusTones(XtraTheme.palette.tertiaryKey)`.
  - `XtraColors` and `XtraType` stay until Task 13.

- [ ] **Step 1: Write `TokensTest`.** It finds the repository root as `TranslationsTest` does, parses the tables under each `##` heading of `docs/design-system.md`, and asserts:
  - `everyColorRoleMatches`: each `md.sys.color` row's value equals the same-named property of `XtraColorScheme`, found by reflection on its getter.
  - `everyXtraColorMatches`: the same for `XtraTheme.colors`.
  - `everyTypeRoleMatches`: each `md.sys.typescale` row's family, weight, `size / line` and tracking equal the `XtraTypography` style's `fontFamily`, `fontWeight`, `fontSize`, `lineHeight` and `letterSpacing`, in `pxSp`.
  - `everyCornerMatches`, `everySpaceMatches`, `everySizeMatches`: each value equals `N.px`.
  - `nothingExtra`: `XtraTheme.colors`, `space` and `size` have no property without a row.
- [ ] **Step 2: Add the edge cases to `FocusTonesTest`:**
  - `nearBlackBrandKeepsAVisibleShape`: for `Color(0xFF050505)`, `focusTones(it).shape` differs from `surfaceContainerLow` by a contrast ratio of at least 3.
  - `nearWhiteBrandKeepsReadableText`: for `Color(0xFFFAFAFA)`, the `onShape` on `shape` contrast is at least 4.5.
- [ ] **Step 3: Run them and see them fail.** Run `.\gradlew :core:designsystem:testDebugUnitTest --tests "*TokensTest" --tests "*FocusTonesTest"`. Expected: FAIL, because `XtraTheme` and the scheme's roles are missing.
- [ ] **Step 4: Write `XtraTheme.kt` and fill `Theme.kt`** with the values of the docs. `focusTones` and `brandColor` are unchanged. `accentOver` stays.
- [ ] **Step 5: Run them and see them pass,** then run `.\gradlew test :app:assembleDebug`. Expected: all green, since nothing reads the new tokens yet.
- [ ] **Step 6: Commit:** "The tokens in code: Material's scheme, type and shapes with Xtra TV's values, and XtraTheme for the rest".

### Task 2: The rule and its check

**Files:**
- Create:
  - `app/src/test/kotlin/io/github/andrianleah/xtratv/design/DesignSystemTest.kt`
  - `app/src/test/kotlin/io/github/andrianleah/xtratv/design/HandWrittenValuesTest.kt`
  - `AGENTS.md`

**Interfaces:**
- Produces: `internal fun handWrittenValues(source: String): List<Finding>`, where `data class Finding(val line: Int, val what: String)`, and the `pending: Set<String>` list of modules that later tasks empty.

- [ ] **Step 1: Write `HandWrittenValuesTest`** for the matcher. It finds:
  - `Color(0xFF34343A)`;
  - `Color.White`;
  - `116.px`, `12f.px` and `(start + 56).px`;
  - `XtraType.body(22)` and `XtraColors.Text`;
  - `TextStyle(` and `fontSize =`;
  - `RoundedCornerShape(24.px)`;
  - `.copy(alpha = 0.85f)` and `.alpha(0.45f)`.
  
  It does not find:
  - `XtraTheme.space.page`;
  - `MaterialTheme.typography.bodyMedium`;
  - `XtraTheme.size.avatarCard * 2`;
  - comments;
  - string literals such as `"116.px"`.
- [ ] **Step 2: Write `DesignSystemTest`.** It scans `src/main/kotlin` of every module except `core/designsystem`:
  - `noHandWrittenValues`: fails, listing `path:line what`, for each finding in a module that is not in `pending`.
  - `pendingIsHonest`: fails if a module in `pending` has no findings, so it must be removed from the list.
  - `pending` starts as every module that has findings today: `core/settings`, `feature/browse`, `feature/channel`, `feature/following`, `feature/player`, `feature/search`, `feature/settings`, `feature/signin`, `feature/update`, `app`.
- [ ] **Step 3: Run them.** `HandWrittenValuesTest` fails until `handWrittenValues` exists; write it with one regex per kind, skipping comments and strings. Then run `.\gradlew :app:testDebugUnitTest --tests "*design*"`. Expected: PASS.
- [ ] **Step 4: Write `AGENTS.md`.** Keep it short:
  - the module rule;
  - tests first and the full suite before every commit;
  - every text in all 15 languages (`TranslationsTest`);
  - "nothing outside `core/designsystem` writes a colour, length, radius or text style by hand: use `MaterialTheme` and `XtraTheme`, add a missing token to `docs/design-system.md` and `core/designsystem` first (`DesignSystemTest`)";
  - pointers to `docs/design-system.md`, `RELEASING.md` and `UPSTREAM.md`.
- [ ] **Step 5: Commit:** "The design system's rule, and a test that keeps hand-written values out".

### Task 3: One button

**Files:**
- Modify: `core/designsystem/.../PillButton.kt`, `ButtonGroup.kt`
- Test: `PillButtonTest.kt`, `ButtonGroupTest.kt`

**Interfaces:**
- Consumes: `XtraTheme.size.controlCompact`, `controlRegular`, `controlLarge`, the shapes and the type roles from Task 1.
- Produces:
  - `enum class PillButtonSize { Compact, Regular, Large }`, at 48 / 80 / 104;
  - `PillButton(text, onClick, modifier, icon = null, size = Regular, …)`, the only button, alone or inside a group;
  - `ButtonGroup` draws its members with `PillButton`'s sizes and colours.

- [ ] **Step 1: Update the tests.**
  - `theThreeSizesMatchTheMockup`: heights 48 / 80 / 104; label role `labelLarge`; Large label 24 with a 30 icon.
  - In `ButtonGroupTest`: the rest label uses `onSurfaceVariant` (the old ChipText).
  - `aLongPolishLabelDoesNotOverlap`: a group with "Ukryj czat", "1080p60" and the info button keeps its members' bounds apart.
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Implement both from the tokens only,** with no literals.
- [ ] **Step 4: Run them and see them pass, then run the full suite.**
- [ ] **Step 5: Commit:** "One button, in three sizes, alone or in a group".

### Task 4: One dialog and one state message

**Files:**
- Create: `core/designsystem/.../DialogCard.kt`
- Modify: `ConfirmDialog.kt`, `StateMessage.kt`
- Test: `DialogCardTest.kt`, `StateMessageTest.kt`, `ConfirmDialogTest.kt`

**Interfaces:**
- Produces:
  - `DialogCard(title: String, modifier, body: @Composable () -> Unit, actions: @Composable RowScope.() -> Unit)`: width `XtraTheme.size.dialog` (880), radius `extraLargeIncreased` (48), padding `step(14)` (56), title `displaySmall` (56), scrim `XtraTheme.colors.scrim`.
  - `ConfirmDialog` draws a `DialogCard`.
  - `StateMessage(title, body, modifier, shape: Shape, content: @Composable BoxScope.() -> Unit, action: @Composable (() -> Unit)? = null)`: shape `XtraTheme.size.stateShape` (260), title `displayMedium`, gaps 48 / 16 / 48.

- [ ] **Step 1: Write the tests** with those numbers: `dialogMatchesTheOneRule` and `messageShapeIs260`.
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them and see them pass, then run the full suite.**
- [ ] **Step 5: Commit:** "One dialog and one message for every empty, failed and waiting state".

### Task 5: Rows in groups

**Files:**
- Create: `core/designsystem/.../GroupRow.kt` (moved out of `core/settings/.../SettingsList.kt` and `feature/player/.../PlayerPanels.kt`)
- Test: `GroupRowTest.kt`

**Interfaces:**
- Produces:
  - `RowGroup(label: String?, modifier, content: @Composable ColumnScope.() -> Unit)`: ends `XtraTheme.shape.rowOutside`, inside `small`, gap `space.group`.
  - `GroupRow(title, onClick, modifier, detail: String? = null, value: String? = null, trailing: RowTrailing = RowTrailing.None)`.
  - `sealed interface RowTrailing`: `None`, `Chevron`, `Switch(val on: Boolean)` (84 × 48, thumb 28 / 36, a check inside), `Chosen` (the check in a shape).
  - Height `XtraTheme.size.row` (88); a compact variant for side panels at `XtraTheme.size.panelRow` (80).

- [ ] **Step 1: Write the tests.**
  - `rowIs88AndPanelRowIs80`;
  - `chevronFollowsTheValue`: a value and `Chevron` put the chevron after the value;
  - `switchThumbMoves`: thumb 28 off, 36 on;
  - `groupEndsAreRound`: the first and last rows have the outside radius, the middle ones the inside radius.
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them and see them pass, then run the full suite.**
- [ ] **Step 5: Commit:** "Rows in groups: one row for settings and panels, with the chevron, the switch and the chosen mark".

### Task 6: Page patterns: the screen and the info over the video

**Files:**
- Create: `core/designsystem/.../ScreenScaffold.kt`, `PlayerInfo.kt`
- Test: `ScreenScaffoldTest.kt`, `PlayerInfoTest.kt`

**Interfaces:**
- Produces:
  - `ScreenScaffold(title: @Composable () -> Unit, navigation: @Composable () -> Unit, modifier, content: @Composable BoxScope.() -> Unit)`: title at (`space.page`, `space.titleTop`), navigation at top `space.navTop` and end `space.navEnd`, content from `space.contentTop`.
  - `PlayerInfo(name: String, meta: String, title: String?, picture: @Composable (Dp) -> Unit, modifier, badge: @Composable (() -> Unit)? = null)`: the block now copied in PlayerControls, VodControls, OnDemandParts and ClipScreen. Picture `XtraTheme.size.picture88`, name `headlineSmall`, meta `bodySmall` in `onSurfaceVariant`.

- [ ] **Step 1: Write the tests.**
  - `titleAndNavigationSitOnTheTokens`;
  - `longSpanishGameNameStaysOffTheButtons`: the meta "Grand Theft Auto V · Juegos de rol y aventura · 12,8 mil espectadores" ends before x = 1312 px in a 1920 layout with the chat beside.
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them and see them pass, then run the full suite.**
- [ ] **Step 5: Commit:** "Page patterns: one screen layout and one info block over the video".

### Task 7: The design system's own components on the tokens

**Files:**
- Modify, in `core/designsystem/.../`: StreamCard, StreamGrid, VideoCard, CategoryCard, CategoryGrid, Tabs, TopNavigation, Chips, WavyBar, SidePanel, OwnShape, XtraMark, FocusGlow, Opening, Format
- Test: their tests, plus `StreamCardTest`, `TopNavigationTest`

**Interfaces:**
- Consumes: Tasks 1–6.
- Produces: the same public signatures, now drawn from tokens; their visible changes are those listed in the migration doc. These include:
  - card 344, picture 56, focus inset 16 with radius 40, body 20;
  - tabs label 24;
  - WavyBar thumb 10 × 48;
  - SidePanel fill `surfaceContainerLow`, padding 28 / 64;
  - the person's own colour in TopNavigation.

- [ ] **Step 1: Update the tests to the new values.** Add:
  - `japaneseTitleKeepsTheCategoryWhole` in `StreamCardTest`: title "配信者と一緒に遊ぼう！今日は新しいダンジョンに挑戦します", category "原神"; the category's bottom is inside the 344 px card;
  - `eachPersonKeepsTheirColour` in `TopNavigationTest`: people 0–4 take `XtraTheme.colors.people[i]`; removing person 2 and adding one keeps the others' colours; none is `primaryKey`.
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Implement.** No literal is left in these files, except geometry that belongs to a shape's own drawing (OwnShape paths, the opening's light sources), each with a comment saying so.
- [ ] **Step 4: Run them and see them pass, then run the full suite.**
- [ ] **Step 5: Commit:** "Cards, tabs, navigation, chips, the wave and the side panel on the tokens".

### Task 8: Settings

**Files:**
- Modify: `core/settings/src/main/kotlin/...` (SettingsList → `GroupRow` / `RowGroup`) and `feature/settings/src/main/kotlin/...` (SettingsScreen sections, Account, About, Language)
- Test: `feature/settings` tests, `DesignSystemTest` (remove `core/settings` and `feature/settings` from `pending`)

- [ ] **Step 1: Remove the two modules from `pending`** and run `DesignSystemTest`. Expected: FAIL, listing their findings.
- [ ] **Step 2: Add `sectionColourIsTheSections`** to the settings tests: Language takes its own section colour, not index 2 of `people`.
- [ ] **Step 3: Move every screen onto the components and tokens.** Use `ScreenScaffold` and `RowGroup` / `GroupRow` with `Chevron` and `Switch`; section shapes per the migration doc.
- [ ] **Step 4: Run the full suite.** Expected: green.
- [ ] **Step 5: Commit:** "Settings on the design system".

### Task 9: Lists: Following, Browse, Search, Channel

**Files:**
- Modify: `feature/following`, `feature/browse`, `feature/search`, `feature/channel` (`src/main/kotlin/...`)
- Test: their tests, `DesignSystemTest` (remove the four modules from `pending`)

- [ ] **Step 1: Remove the four modules from `pending`, and write `everyEmptyAndFailedStateIsTheStateMessage`** in each module's tests: the empty and the unreachable state contain a node tagged `state-message`, whose shape is 260.
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Move every screen onto `ScreenScaffold`, `StateMessage` and the tokens.**
  - Following's live-count badge uses `xtra.size.count-badge`.
  - The search field keeps 34 px as `xtra.typescale`'s `search` role, added to the docs and Task 1's code if it is missing.
- [ ] **Step 4: Run the full suite.** Expected: green.
- [ ] **Step 5: Commit:** "Following, Browse, Search and the channel page on the design system".

### Task 10: The player, part 1: controls and bars

**Files:**
- Modify: `feature/player/src/main/kotlin/...` PlayerControls, VodControls, OnDemandParts, ClipScreen, LiveBar, SeekBar and the controls of the 23 player screens in the migration doc
- Test: `feature/player` tests

- [ ] **Step 1: Write the tests.**
  - `pastAndClipSeekBarsAreTheWave`: VOD and clip seek bars are `WavyBar`, still while paused or seeking;
  - `controlsAreTheButtonGroup`: Chat, quality and info are one `ButtonGroup`; Pause is `Large`.
  
  Run them and see them fail.
- [ ] **Step 2: Implement.** Use `PlayerInfo` in place of the four copies, `ButtonGroup` / `PillButton`, `WavyBar`, and one scrim `XtraTheme.colors.scrim` in place of 0.85 / 0.9.
- [ ] **Step 3: Run the full suite.** Expected: green.
- [ ] **Step 4: Commit:** "The player's controls and bars: one info block, one button group, the wave for past broadcasts and clips".

### Task 11: The player, part 2: panels, chat, covers, the end

**Files:**
- Modify: `feature/player/src/main/kotlin/...` PlayerPanels (QualityRow → `GroupRow` `Chosen`, no subtitle), ChatPanel and ChatStyle (notices, `XtraTheme.type.chat`), the poll card, a new `PredictionCard.kt` beside it, PlayerCovers (Skipping an ad and errors → `StateMessage`; points burst 160, pill 92, "+50" `xtra.typescale.numeral`), ZapArrows (88 tall, picture `XtraTheme.size.picture64`, chevron 28 in `onSurface`), Ended (neighbours at `picture88` with "category · viewers" (b), the ended picture `picture260`)
- Test: `feature/player` tests; `DesignSystemTest` (remove `feature/player` from `pending`)

- [ ] **Step 1: Remove `feature/player` from `pending`, and write the tests.**
  - `neighboursShowCategoryAndViewers`: an Ended screen with a neighbour in "Just Chatting" with 1 234 viewers shows "Just Chatting · 1.2K viewers", formatted as the cards format viewers;
  - `chatSizeSettingScalesTextAndEmotes`: at the setting's smallest and largest size, a line's text and an emote's height scale together;
  - `predictionShowsFourLargestThenMore`: the existing rule, drawn as the new card;
  - `skippingAnAdIsTheStateMessage`.
  
  Run them and see them fail.
- [ ] **Step 2: Implement.**
- [ ] **Step 3: Run the full suite.** Expected: green, with `feature/player` out of `pending`.
- [ ] **Step 4: Commit:** "The player's panels, chat, covers and end on the design system; the neighbours say what they stream and to how many".

### Task 12: Sign in, Update, Who's watching

**Files:**
- Modify: `feature/signin`, `feature/update` (UpdateDialog → `DialogCard`, notes `bodyMedium`, Cancel a `PillButton`), `app` (Who's watching tiles 360 × 440, pictures `picture260` focused / `picture220` others, the "+" in the role the migration doc gives it)
- Test: their tests; `DesignSystemTest` (remove the three modules; `pending` is now empty)

- [ ] **Step 1: Remove the three modules from `pending`, and write `updateDialogIsTheOneDialog`** (880, radius 48). Run them and see them fail.
- [ ] **Step 2: Implement.**
- [ ] **Step 3: Run the full suite.** Expected: green.
- [ ] **Step 4: Commit:** "Sign in, the update and Who's watching on the design system".

### Task 13: Nothing old left

**Files:**
- Modify:
  - `core/designsystem/.../Tokens.kt`: delete `XtraColors` and `XtraType`, and keep `px`, `pxSp` and the fonts;
  - `DesignSystemTest`: `pending` is gone;
  - `docs/design-system.md`: true to the code.

- [ ] **Step 1: Delete them and build.** Run `.\gradlew test :app:assembleDebug`. Expected: green. A compile error means a use was missed; move it to a token.
- [ ] **Step 2: Grep for leftovers.** `git grep -n "XtraColors\|XtraType\|AccentTones.shape" -- "*.kt"` should list only tests that name them on purpose (none expected).
- [ ] **Step 3: Commit:** "The old colours and text sizes are gone".

### Task D1: The app's design file on the system (FigCraft agent, in parallel with Tasks 1–13)

**Files:** `design/xtra-tv.figcraft`. Scripts and PNGs go in `.superpowers/design-system/`.

- [ ] **Step 1: Apply `proposal.figcraft` to the file.**
  - Collections and text styles named as in `docs/design-system.md`, with `md.ref.palette` and the `step/N` names.
  - Every one of the 92 screens drawn from the M3E components, including the 75 the proposal only described.
  - `PredictionCard`, and the `Picture` component with one variant per stream.
- [ ] **Step 2: Check it, with zero findings each.**
  - Export the variables to JSON, and have a script compare every value with `docs/design-system.md`: 0 differences.
  - An audit with 0 unbound fills, strokes, radii, gaps and paddings, 0 texts without a style, 0 components without instances, 0 unused variables.
- [ ] **Step 3: Delete the Archive page and the `Legacy/*` components** once nothing uses them.
- [ ] **Step 4: Re-export** the 89 "M3E" images over `compare/` for the comparison page.
- [ ] **Step 5: Commit** "The app's design file on the design system". Stage only `design/xtra-tv.figcraft`.

### Task D2: The landing file's names (FigCraft agent)

**Files:** `design/landing.figcraft`

- [ ] **Step 1: Bring the names in line with the app's.**
  - Add `md.ref.palette.primary-key` and `tertiary-key`; the page and TV schemes take their violet and magenta from them.
  - Rename the spacing to `xtra.space.step/N` plus roles, with the same role names as the app where the role is the same.
- [ ] **Step 2: Re-run the landing audit (`.superpowers/landing/audit.py`).** Expected: zeros on all five checks.
- [ ] **Step 3: Commit** "The landing's design file on the design system". Stage only `design/landing.figcraft`.

### Task D3: The stream pictures (after Andrian approves the 3D set)

- [ ] **Step 1: Swap the `Picture` variants in both files to the approved set** from `.superpowers/landing/pictures-3d/` (or keep the illustrated set if he prefers it).
- [ ] **Step 2: Re-export the landing previews.**
- [ ] **Step 3: Commit, staging only the two `.figcraft` files.**

### Task 14: Side by side on the emulator

- [ ] **Step 1: Install the debug build on `XtraTV_API30`.** If the app there is not signed in, ask Andrian to sign in; never do it yourself.
- [ ] **Step 2: Capture every screen of the migration doc's list** with `adb -s <emulator> exec-out screencap -p`. Put each capture beside its frame exported from `design/xtra-tv.figcraft` at 1920 × 1080, in `.superpowers/design-system/verify/<nn>-<slug>.png`.
- [ ] **Step 3: Write each difference** in `.superpowers/design-system/verify/differences.md`.
  - Fix it in code, with a component test when the difference is a size.
  - Or, where the frame is wrong, fix the frame and say so.
  - Run the suite and commit after each fix.
- [ ] **Step 4: Measure the player against v0.4.0 on the emulator.**
  - Measure CPU with `top` and memory with `dumpsys meminfo`, while the controls show and while they are hidden.
  - Expected: no more than +5 % CPU while the controls show, and the same memory.
  - A run on the Shield only with Andrian's OK.

### Task 15: The README and the pull request

- [ ] **Step 1: Move the README draft into place.**
  - `.superpowers/readme/README.md` becomes `README.md`.
  - Its images go to `docs/images/*.webp` (the M3E screens) and the mark to `docs/images/mark.svg`.
  - The "See it in action" link is removed until the landing is online.
- [ ] **Step 2: Commit:** "A README that shows the app".
- [ ] **Step 3: Push and open the PR, after Andrian's OK to push.** Push the `design-system` branch and open a PR to `main` that lists the visible changes by group and links the spec.
- [ ] **Step 4: One fresh review of the whole branch.** Fix what it finds and push again.
