# One Place for Each Piece of Logic Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every piece of logic the spec lists lives in one place and every former copy uses it, with nothing a person sees or does changing.

**Architecture:** Twelve tasks, one per group of duplicates, each moving its copies into one shared home (`core/designsystem` for UI, geometry and focus; `core/model`, `core/twitch`, `core/player`, `core/settings`, `core/navigation` for the rest; `feature/player` for the player shell) and leaving every screen test unchanged and green. Shared pieces take only the parameters in which the real copies differ.

**Tech Stack:** Kotlin 2.5, Jetpack Compose (Material 3 Expressive), Hilt, kotlinx.serialization, OkHttp/MockWebServer, Robolectric with the Compose test rule.

**Spec:** `docs/superpowers/specs/2026-12-18-one-place-for-each-logic-design.md` (approved by Andrian 2026-12-18). Read it first: the plan argues from it.

## Global Constraints

- AGENTS.md holds: a feature never depends on another feature; `core/model` depends on nothing; nothing outside `core/designsystem` writes a colour, length, radius or text style; routes stay in `Routes.kt`; any new text in all 15 languages (none is expected).
- Nothing a person sees or does changes: look, focus landings, keys, Back, timings and texts stay as they are. The only behaviour change is E2's (Task 11): the followed-live and followed-channels loops also stop on a blank or repeated cursor.
- Test tags and grid keys stay the same strings (`video-<id>`, `clip-<slug>`, `channel-<login>`, `schedule-<id>`, `stream-grid`, `card-grid`, `tile-grid`, `schedule-list`, `grid-placeholder`, `more-placeholder`). One addition is allowed: `StreamGridSkeleton`'s placeholders gain the `grid-placeholder` tag the other skeletons' have.
- Every existing test stays green; a screen test changes only where this plan says so. A test that only tested a removed copy moves to the shared piece.
- Twitch queries ask for the same fields as before. The order of fields inside one selection may change (GraphQL answers the same); nothing else in a query's text changes.
- Where two copies differ in what a person sees, the shared piece keeps the difference as a parameter (spec, "Look differences kept"). If a merge would need a flag per caller, the copies stay apart: record a `Ruling:` in the ledger and stop that item, not the task.
- Tests first. Before every commit: `.\gradlew test :app:assembleDebug -Pksp.incremental=false`, green, no warning (a Kotlin warning fails the build; fix the cause, `val _ =` drops a result on purpose).
- Git Bash needs `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.10002-hotspot"`.
- Commits: one per task, a sentence in the repository's style saying what is now true (for example "Following's tabs use the design system's grids, and its own grid focus is gone"); no AI attribution of any kind.

## Review Focus

1. Back from a video or a channel on Following's Videos and Channels tabs lands on the card opened, now that they run on the shared grids (Task 3 test).
2. Changing Following's channel order while its panel is open keeps the focus in the panel and shows the list from its first tile when the panel closes (Task 3 test).
3. A schedule that failed to load comes back with Try again, now that it loads through a `Pager` (Task 6 test).
4. Twitch answering the same cursor twice ends the followed-live list instead of asking for ever (Task 11 test).
5. With an end screen showing, OK and the D-pad go to its buttons, not to the hidden controls, on all three players (Task 12 tests).

---

### Task 1: `Paged` moves to `core/model` (B1)

**Files:**
- Create: `core/model/src/main/kotlin/io/github/andrianleah/xtratv/core/model/Paged.kt`
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/Pager.kt` (remove `Paged`), and every file that imports `io.github.andrianleah.xtratv.core.twitch.Paged` (features and tests)
- Test: `core/model/src/test/kotlin/io/github/andrianleah/xtratv/core/model/PagedTest.kt`

**Interfaces:**
- Produces: `io.github.andrianleah.xtratv.core.model.Paged<out T>` with `Loading`, `Ready(items: List<T>, more: More)`, `Empty`, `Unreachable`: the same shape and KDoc as today.

- [ ] **Step 1: Write the failing test** `PagedTest.readyHoldsItsItemsAndMore`: `Paged.Ready(listOf("a"), More.Idle)` from `core.model` has `items == listOf("a")` and `more == More.Idle`; `Paged.Loading`, `Paged.Empty`, `Paged.Unreachable` are distinct objects.
- [ ] **Step 2: Run it** — `.\gradlew :core:model:test --tests "*PagedTest"`; expected: compilation fails, `Paged` unresolved in `core.model`.
- [ ] **Step 3: Move `Paged`** into `core/model/Paged.kt`, delete it from `Pager.kt`, and fix every import (`grep -rln "core.twitch.Paged"`).
- [ ] **Step 4: Run the full suite**; expected: green.
- [ ] **Step 5: Commit.**

### Task 2: One grid body and one skeleton body (A1, A2)

**Files:**
- Create: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/FocusGrid.kt`
- Modify: `StreamGrid.kt`, `CardGrid.kt`, `TileGrid.kt`, `CategoryGrid.kt` in `core/designsystem` (bodies only; public signatures unchanged)
- Test: `core/designsystem/src/test/kotlin/io/github/andrianleah/xtratv/core/designsystem/GridSkeletonTest.kt`

**Interfaces:**
- Consumes: `rememberGridFocus`, `GridFocus`, `moreRow`, `viewportAt`, `SKELETON_ROWS`, `GRID_PLACEHOLDER` (all existing, internal).
- Produces (internal to `core/designsystem`):
  - `internal class GridLayout(val columns: Int, val columnGap: Dp, val rowGap: Dp, val topRoom: Boolean)`. `topRoom`: the grid keeps `grid-top` above its first row (`viewportAt(top - grid-top)` plus `grid-top` content padding) — true for streams and videos, false for tiles and categories (plain `padding(top = top)`, no top content padding).
  - One `@Composable internal fun …Layout(): GridLayout` per grid, read once by the grid and by its skeleton: stream (4, `gridColumn`, `gridRow`, true), card (4, `gridColumn`, `videoRow`, true), tile (7, `gridColumn`, `gridRow`, false), category (8, `categoryColumn`, `categoryRow`, false).
  - `@Composable internal fun <T> FocusGrid(items: List<T>, key: (T) -> String, focusKey: String?, takeFocus: Boolean, top: Dp, layout: GridLayout, tag: String?, more: More, onMore: () -> Unit, moreFailed: String, onRetryMore: () -> Unit, placeholder: @Composable (Modifier) -> Unit, item: @Composable (T, Modifier) -> Unit)`: `rememberGridFocus`, the `LazyVerticalGrid` (sides `page`, bottom `grid-bottom`, top per `topRoom`), the items keyed by `key`, each given `focus.card(key)` as its modifier, then `moreRow`. `tag` goes on the grid when not null (`stream-grid`, `card-grid`, `tile-grid`; the category grid has none).
  - `@Composable internal fun GridSkeleton(top: Dp, layout: GridLayout, placeholder: @Composable (Modifier) -> Unit)`: still, never focused, `layout.columns * SKELETON_ROWS` placeholders each given `Modifier.testTag(GRID_PLACEHOLDER)`, top per `topRoom`, no bottom padding.
- Each wrapper keeps its own card tag, put before the modifier it gets: `StreamGrid` `card-<login>` (with its viewers, uptime and ticking `now`), `CardGrid` and `TileGrid` the key, `CategoryGrid` none (its `CategoryCard` takes the modifier as today).

- [ ] **Step 1: Write the failing test** `GridSkeletonTest.everySkeletonDrawsTwoRowsOfTaggedPlaceholders`: `StreamGridSkeleton(top = 0.dp)` shows 8 nodes tagged `grid-placeholder`; `CardGridSkeleton` 8; `TileGridSkeleton` 14; `CategoryGridSkeleton` 16.
- [ ] **Step 2: Run it**; expected: FAIL on `StreamGridSkeleton` (0 tagged nodes).
- [ ] **Step 3: Write `FocusGrid.kt`** and rewrite the four grids and four skeletons on it; `StreamGridSkeleton`'s `items(8)` goes.
- [ ] **Step 4: Run** `.\gradlew :core:designsystem:test`; expected: `GridSkeletonTest`, `StreamGridTest`, `CardGridTest`, `TileGridTest`, `CategoryGridTest` pass unchanged. Then the full suite.
- [ ] **Step 5: Commit.**

### Task 3: Following on the shared grids, and one set of card keys (A3, A6)

**Files:**
- Create: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/CardKeys.kt`
- Modify: `core/designsystem/…/GridFocus.kt`, `FocusGrid.kt`, `TileGrid.kt`, `CardGrid.kt`; `feature/following/…/ChannelsTab.kt`, `VideosTab.kt`; `feature/channel/…/ChannelScreen.kt`, `feature/category/…/CategoryScreen.kt`, `feature/search/…/SearchScreen.kt`, `SearchAllScreen.kt`
- Delete: `feature/following/src/main/kotlin/io/github/andrianleah/xtratv/feature/following/GridFocus.kt`
- Test: `core/designsystem/src/test/…/TileGridTest.kt`, `CardKeysTest.kt`; `feature/following/src/test/…` (the Channels and Videos tab tests)

**Interfaces:**
- Consumes: Task 2's `FocusGrid`, `GridSkeleton`, `GridLayout`.
- Produces:
  - `fun videoKey(id: String): String = "video-$id"`, `fun clipKey(slug: String): String = "clip-$slug"`, `fun channelKey(login: String): String = "channel-$login"` in `CardKeys.kt` (public). They replace `feature/search`'s `channelKey`/`videoKey`, `feature/category`'s `videoKey(Video)`/`clipKey(Clip)`, the channel page's inline `"video-…"`/`"clip-…"`, and Following's inline tags. What a view model saves as "last opened" stays the same value it saves today.
  - `rememberGridFocus(…, resetKey: Any? = null)`: when `resetKey` changes, or the items change while no card has the focus, the grid scrolls to its first item; it never moves the focus itself (Following's `reset`).
  - `FocusGrid(…, resetKey: Any? = null)` passes it on; `TileGrid(…, resetKey: Any? = null, topRoom: Boolean = false)` (no other grid needs it: Following's Videos tab never reorders); `TileGridSkeleton(top: Dp, topRoom: Boolean = false)`. Following's Channels tab passes `topRoom = true` (it keeps the `grid-top` room it has today; Search's Show all keeps none: spec, "Look differences kept").
- Following's Videos tab: `CardGrid(videos, key = { videoKey(it.id) }, focusKey = lastVideo?.let(::videoKey), takeFocus = true, top = space.gridTabs)`; its loading stays `StreamGridSkeleton(top = space.gridTabs)`. Channels tab: `TileGrid(channels, key = { channelKey(it.login) }, focusKey = lastChannel?.let(::channelKey), takeFocus = !ordering, top = space.gridTabs, resetKey = order, topRoom = true)`; its loading `TileGridSkeleton(top = space.gridTabs, topRoom = true)` (14 placeholders, as today's `SKELETONS`).

- [ ] **Step 1: Write the failing tests:**
  - `CardKeysTest`: `videoKey("1") == "video-1"`, `clipKey("Abc") == "clip-Abc"`, `channelKey("x") == "channel-x"`.
  - `TileGridTest.aNewResetKeyShowsTheFirstTile`: 40 tiles, focus moved down to tile 30, then `resetKey` changes: tile 0 is displayed and the focus did not move to it.
  - `TileGridTest.aReloadWithNothingFocusedShowsTheFirstTile`: grid scrolled to tile 30 with the focus elsewhere (a button outside the grid), the list replaced: tile 0 is displayed.
  - Following: `channelsTabBackFromAChannelFocusesItsTile` (lastChannel = tile 9's login: tile `channel-<login>` is focused) and `videosTabBackFromAVideoFocusesItsCard`, if the tab tests do not have them already (Review Focus 1); `changingTheOrderWhileThePanelIsOpenKeepsTheFocusThere` (Review Focus 2).
- [ ] **Step 2: Run them**; expected: FAIL (no `CardKeys`, no `resetKey`).
- [ ] **Step 3: Implement** `CardKeys.kt`, `resetKey`, `topRoom`; move both Following tabs onto the shared grids; delete Following's `GridFocus.kt`; replace every old key builder.
- [ ] **Step 4: Run the full suite**; expected: green, Following's existing tests unchanged.
- [ ] **Step 5: Commit.**

### Task 4: Lists under the tabs, the schedule list, and row corners (A4, A5, A7)

**Files:**
- Create: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/RowGroupList.kt`
- Modify: `core/designsystem/…/TabsWithPill.kt`, `GroupRow.kt`, `ScheduleRow.kt`; `feature/channel/…/ChannelScreen.kt` (`listTop`, `ScheduleList`); `feature/category/…/CategoryScreen.kt` (`listTop`)
- Test: `core/designsystem/src/test/…/TabsWithPillTest.kt`, `RowGroupListTest.kt`

**Interfaces:**
- Consumes: Task 2's `FocusGrid` and `GridLayout`.
- Produces:
  - `@Composable fun listTopUnderTabs(): Dp` in `TabsWithPill.kt` = `tabsTop + (tab + max(tab, controlRegular)) / 2 + gridTop` (today's `listTop()`); both private `listTop()` go.
  - `@Composable fun <T> RowGroupList(items: List<T>, key: (T) -> String, takeFocus: Boolean, top: Dp, tag: String, row: @Composable (item: T, first: Boolean, last: Boolean, modifier: Modifier) -> Unit)` in `RowGroupList.kt`: `FocusGrid` with `GridLayout(1, 0.dp, group, topRoom = true)`, no next page (`More.End`), the first row focused when it shows and `takeFocus`; `first`/`last` by position. The channel's `ScheduleList` becomes `RowGroupList(segments, key = { "schedule-${it.id}" }, takeFocus, top = listTopUnderTabs(), tag = "schedule-list") { … ScheduleRow(…, first = first, last = last, modifier = modifier) }`.
  - `internal fun Modifier.groupRowBackground(first: Boolean, last: Boolean, focus: Float, color: Color, toPill: Boolean): Modifier` in `GroupRow.kt`: the shared `drawBehind`. Outside corners `large`, inside `small`; with `focus` going to 1, `toPill = false` brings the inside corners to `large` (GroupRow today), `toPill = true` brings every corner to half the height (ScheduleRow today).

- [ ] **Step 1: Write the failing tests:**
  - `TabsWithPillTest.listTopUnderTabsIsWhereThePillEndsPlusGridTop`: in a themed composition, `listTopUnderTabs()` equals `tabsTop + (tab + max(tab, controlRegular)) / 2 + gridTop` read from `XtraTheme`.
  - `RowGroupListTest.theFirstRowTakesTheFocusWhenTakeFocus` (3 rows: row `r-0` focused), `…takesNoFocusWhileTakeFocusIsFalse`, `…tellsTheFirstAndLastRows` (row 0 gets first = true, row 2 last = true, row 1 neither), `…tagsTheListAndItsRows` (`tag` on the list, each row tagged with its key).
- [ ] **Step 2: Run them**; expected: FAIL (unresolved).
- [ ] **Step 3: Implement** the three pieces and move the channel and category pages onto them. `GroupRowTest`, `ScheduleRowTest` and the channel page's schedule tests must pass unchanged.
- [ ] **Step 4: Run the full suite**; expected: green.
- [ ] **Step 5: Commit.**

### Task 5: A list or its state, and one focused message (B2, B3)

**Files:**
- Create: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/PagedContent.kt`
- Modify: `core/designsystem/…/StateMessage.kt`; `feature/browse/…/BrowseScreen.kt` (`TabContent`, `Message`); `feature/category/…/CategoryScreen.kt` (`TabList`, `Message`); `feature/channel/…/ChannelScreen.kt` (`TabList`, `Unreachable`); `feature/search/…/SearchAllScreen.kt` (`GroupGrid`, `Message`); `feature/following/…/FollowingScreen.kt` (`LiveTab`'s nobody-live message, `Unreachable`), `ChannelsTab.kt`, `VideosTab.kt` (their Empty messages)
- Test: `core/designsystem/src/test/…/PagedContentTest.kt`, `StateMessageTest.kt`

**Interfaces:**
- Consumes: Task 1's `core.model.Paged`.
- Produces:
  - `@Composable fun <T> PagedContent(state: Paged<T>, loading: @Composable () -> Unit, empty: @Composable () -> Unit, unreachable: @Composable () -> Unit, ready: @Composable (items: List<T>, more: More) -> Unit)`.
  - `@Composable fun FocusedMessage(title: String, @DrawableRes icon: Int, top: Dp, body: String = "", action: String? = null, onAction: () -> Unit = {}, @DrawableRes actionIcon: Int? = null, actionSize: PillButtonSize = PillButtonSize.Large, takeFocus: Boolean = true, fallbackFocus: FocusRequester? = null)` in `StateMessage.kt`: `StateMessage` with `StateIcon(icon)` and `padding(top = top)`; the action is a `PillButton` with its own requester; `LaunchedEffect(takeFocus) { if (takeFocus) (if (action != null) actionFocus else fallbackFocus)?.requestFocus() }`.
- Each copy keeps its own values: Browse `stateTabs`; Category `stateList` with `fallbackFocus = selectedTab`; Channel's Empty `stateList`, no action, `fallbackFocus = tabsFocus`; Channel's Unreachable the `top` it is given; Show all `stateTop` with `actionSize = PillButtonSize.Regular`; Following `stateTabs` (Channels' Empty: `actionIcon = ic_search`, `takeFocus = !ordering`; Videos' Empty: no action, `fallbackFocus = tabFocus`; Unreachable: its `takeFocus`). Following's tabs keep their own `TabState` (it carries `retryInSec`): only the message is shared there.

- [ ] **Step 1: Write the failing tests:**
  - `PagedContentTest`: each of `Loading`, `Ready(listOf(1, 2), More.Idle)`, `Empty`, `Unreachable` shows only its slot; `ready` receives the items and `More.Idle`.
  - `StateMessageTest.focusedMessageFocusesItsAction`, `…withoutActionFocusesTheFallback`, `…takesNoFocusWhileTakeFocusIsFalse`, `…takesTheFocusWhenTakeFocusTurnsTrue`, `…withNeitherActionNorFallbackFocusesNothing`.
- [ ] **Step 2: Run them**; expected: FAIL (unresolved).
- [ ] **Step 3: Implement** both and replace the four `when (Paged)` shells and the nine messages.
- [ ] **Step 4: Run the full suite**; expected: green, every screen test unchanged.
- [ ] **Step 5: Commit.**

### Task 6: The schedule through a `Pager`, and one "watched" computation (B4, B5)

**Files:**
- Create: `core/player/src/main/kotlin/io/github/andrianleah/xtratv/core/player/WatchedShares.kt`
- Modify: `core/player/build.gradle.kts` (add `api(project(":core:model"))`), `core/player/…/ResumePositions.kt`; `core/twitch/…/ChannelQueries.kt:73` (drop `distinctBy`); `feature/channel/…/ChannelViewModel.kt`; `feature/category/…/CategoryViewModel.kt`; `feature/following/…/FollowingViewModel.kt`
- Test: `core/player/src/test/…/WatchedSharesTest.kt`; `feature/channel/src/test/…/ChannelViewModelTest.kt`; the `core/twitch` schedule test that checks repeats

**Interfaces:**
- Consumes: `Pager`, `Page(items, next)`, `ResumePositions.share(id, lengthSeconds)`.
- Produces:
  - `suspend fun ResumePositions.shares(videos: List<Video>): Map<String, Float>`: each video's share by id, skipping videos with none; a failure gives an empty map (a cancellation is rethrown).
  - `class WatchedShares(scope: CoroutineScope, positions: ResumePositions)` with `val shares: StateFlow<Map<String, Float>>`, `fun refresh(videos: List<Video>)` (skips the same list instance it refreshed last; cancels a refresh still running) and `fun refreshAgain()` (the last list again: Back from a video).
  - `ChannelViewModel`: `schedulePager = Pager<ScheduleSegment>(viewModelScope, { it.id }) { Page(schedules.schedule(login), next = null) }`; `more`, `retryMore` and `retry` treat Schedule like the other two lists; `loadSchedule` goes. Channel and Category use `WatchedShares`; Following calls `positions.shares(…)`.

- [ ] **Step 1: Write the failing tests:**
  - `WatchedSharesTest`: `refreshGivesEachVideosShare` (fake positions: v1 → 0.5, v2 → none: `{v1=0.5}`), `theSameListTwiceAsksOnce`, `refreshAgainAsksAgain`, `aFailureGivesNoShares`.
  - `ChannelViewModelTest.repeatedScheduleSegmentsShowOnce` (moved from the source's test: the fake source returns `[a, b, a]`, the state shows `[a, b]`), `scheduleRetryAfterAFailureLoadsIt` (Review Focus 3: first call throws, `retry()`, second returns `[a]`: `Ready([a], More.End)`), `anEmptyScheduleIsEmpty`.
- [ ] **Step 2: Run them**; expected: FAIL.
- [ ] **Step 3: Implement**; delete each view model's own `watched()`, `watchedFor`, `watchedJob`.
- [ ] **Step 4: Run the full suite**; expected: green.
- [ ] **Step 5: Commit.**

### Task 7: The panels' groups (C1, C2)

**Files:**
- Modify: `core/designsystem/…/Choices.kt`; `core/settings/…/StreamLanguages.kt`; `feature/browse/…/BrowseScreen.kt` (`OrderAndLanguagePanel`, key constants), `BrowseViewModel.kt` (`pickLanguage`); `feature/category/…/CategoryScreen.kt` (`languageGroup`, panel groups, key constants), `CategoryViewModel.kt`; `feature/channel/…/ChannelScreen.kt` (panel groups, key constants)
- Test: `core/designsystem/src/test/…/ChoicesTest.kt`; `core/settings/src/test/…/StreamLanguagesTest.kt`

**Interfaces:**
- Produces, in `Choices.kt`, each built on `enumChoiceGroup` or as Browse's Language group is today, with the row keys of today kept private there (`order-`, `type-`, `video-order-`, `period-`, `lang-`, `lang-all`):
  - `@Composable fun streamOrderChoiceGroup(order: StreamOrder, onOrder: (StreamOrder) -> Unit): ChoiceGroup`
  - `@Composable fun languageChoiceGroup(languages: Set<StreamLanguage>, onLanguage: (StreamLanguage?) -> Unit): ChoiceGroup` (All languages, the app's language, the others by their own names, Other last: `panelLanguages`)
  - `@Composable fun videoTypeChoiceGroup(type: VideoType, onType: (VideoType) -> Unit): ChoiceGroup`
  - `@Composable fun videoOrderChoiceGroup(order: VideoOrder, onOrder: (VideoOrder) -> Unit): ChoiceGroup`
  - `@Composable fun clipPeriodChoiceGroup(period: ClipPeriod, onPeriod: (ClipPeriod) -> Unit): ChoiceGroup`
  - in `core/settings`: `suspend fun SettingsStore.pickStreamLanguage(current: Set<StreamLanguage>, language: StreamLanguage?)` = `set(StreamLanguagesSetting, current.picked(language))`; both view models' `pickLanguage` call it.

- [ ] **Step 1: Write the failing tests:** `ChoicesTest.languageChoiceGroupStartsWithAllLanguagesThenTheAppsLanguage` (app language Italian: keys `lang-all`, `lang-IT`, …; All chosen when the set is empty), `…eachGroupKeepsItsRowKeys` (first row keys `order-…`, `type-Archive`, `video-order-…`, `period-…`), `…aPickCallsBackWithTheValue`; `StreamLanguagesTest.pickStreamLanguageAddsRemovesAndClears` (MemorySettingsStore).
- [ ] **Step 2: Run them**; expected: FAIL.
- [ ] **Step 3: Implement** and replace every copy; the three pages' panels show the same rows in the same order.
- [ ] **Step 4: Run the full suite**; expected: green.
- [ ] **Step 5: Commit.**

### Task 8: Follow's press, the tabbed page's focus, the header and the top navigation (C3, C4, C5, C6)

**Files:**
- Create: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/PageFocus.kt`, `PageHeader.kt`
- Modify: `core/twitch/…/FollowToggle.kt`; `core/designsystem/…/TopNavigation.kt`; `feature/browse/…/BrowseScreen.kt`; `feature/category/…/CategoryScreen.kt`; `feature/channel/…/ChannelScreen.kt`; `feature/player/…/PlayerScreen.kt` (press only); `feature/following/…/FollowingScreen.kt`, `feature/search/…/SearchScreen.kt`, `feature/settings/…/SettingsScreen.kt` (top navigation only)
- Test: `core/twitch/src/test/…/FollowToggleTest.kt`; `core/designsystem/src/test/…/PageFocusTest.kt`, `PageHeaderTest.kt`, `TopNavigationTest.kt`

**Interfaces:**
- Produces:
  - `fun FollowState.Shown.press(onFollow: () -> Unit, onAsk: () -> Unit, onRetry: () -> Unit)` beside `pressed()`: Follow → `onFollow`, Ask → `onAsk`, Retry → `onRetry`, Ignore → nothing.
  - `@Stable class ChoicesFocus` with `var choosing: Boolean`, `var listTakesFocus: Boolean`, `val pillFocus: FocusRequester`, `val selectedTab: FocusRequester`, `fun openPanel()` (list stops taking the focus, panel opens), `fun closePanel()` (pill takes the focus, panel closes), `fun startOver(action: () -> Unit)` (list takes the focus again, then `action`); `@Composable fun rememberChoicesFocus(listTakesFocus: Boolean = true, key: Any? = null): ChoicesFocus` (the channel page passes `page.live == null || lastOpened != null` and `key = lastOpened`, as it remembers today).
  - `@Stable class FollowQuestion` with `var asking: Boolean`, `val followFocus: FocusRequester`; `@Composable fun rememberFollowQuestion(): FollowQuestion`: `asking` survives a configuration change as today (`rememberSaveable`), and when `asking` turns false after being true, `followFocus` takes the focus.
  - `@Composable fun PageHeader(picture: @Composable (Modifier) -> Unit, lines: @Composable ColumnScope.() -> Unit, actions: @Composable RowScope.() -> Unit)`: the row both pages draw today (full width, `page` at the end, `contentTop - titleTop` high, `rowX` apart); `picture` gets `Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true)`; `lines` in a weighted column `wrapContentHeight(Alignment.Top, unbounded = true)`, `group` apart.
  - `@Composable fun TopNavigationBar(route: Any)` in `TopNavigation.kt`: reads `LocalTopNav`; draws nothing when its items are empty; else today's `TopNavigation(items, route, { navigate(it.route) }, person, onPerson)`.
- Browse uses `ChoicesFocus` only; Category and Channel use both holders. What one page needs alone (Channel's `watchFocus`) stays in it.

- [ ] **Step 1: Write the failing tests:** `FollowToggleTest.pressCallsTheRightCallback` (one case per `FollowPress`); `PageFocusTest.closePanelFocusesThePill`, `…startOverLetsTheListTakeTheFocusThenRunsTheAction`, `…openPanelKeepsTheFocusOffTheList`, `…afterTheQuestionFollowTakesTheFocus`; `PageHeaderTest.isAsHighAsTheTitleArea` (height `contentTop - titleTop`) and `…pictureBottomMeetsTheRowBottom`; `TopNavigationTest.barDrawsNothingWithoutItems` and `…barShowsTheItemsWithTheRouteSelected`.
- [ ] **Step 2: Run them**; expected: FAIL.
- [ ] **Step 3: Implement** and move the pages onto them.
- [ ] **Step 4: Run the full suite**; expected: green, every screen test unchanged.
- [ ] **Step 5: Commit.**

### Task 9: Cards, clocks, dates and saved enums (D1, D2, D3, D4)

**Files:**
- Create: `core/model/src/main/kotlin/io/github/andrianleah/xtratv/core/model/Instants.kt`; `core/designsystem/…/Clock.kt`; `core/navigation/src/main/kotlin/io/github/andrianleah/xtratv/core/navigation/SavedEnums.kt`
- Modify: `gradle/libs.versions.toml` (alias `lifecycle-viewmodel-savedstate = { module = "androidx.lifecycle:lifecycle-viewmodel-savedstate", version.ref = "lifecycle" }`), `core/navigation/build.gradle.kts` (`api(libs.lifecycle.viewmodel.savedstate)`); `core/designsystem/…/VideoCard.kt`, `Age.kt`, `StreamGrid.kt`; the card sites (`ChannelScreen.kt` ×2, `CategoryScreen.kt` `ListCard`, `VideosTab.kt`, `SearchScreen.kt` `FoundVideo`); the clock sites (`StreamGrid.kt`, `feature/player/…/PlayerControls.kt`, `PlayerPanels.kt`, `chat/LiveCards.kt`, `feature/signin/…/SignInScreen.kt`); the date sites (`Age.kt:27`, `StreamGrid.kt:70`, `feature/following/…/FollowedOrder.kt:65`, `PlayerControls.kt:88`, `PlayerPanels.kt:81`, `core/chat/…/ReplayChatSource.kt:86`, `core/watch/…/JsonFields.kt:25`, `core/twitch/…/ChannelQueries.kt` try/catch form); the saved-enum sites (`BrowseViewModel.kt:155`, `CategoryViewModel.kt:285`, `FollowingViewModel.kt:77`, `PlayerViewModel.kt:235`)
- Test: `core/model/src/test/…/InstantsTest.kt`; `core/designsystem/src/test/…/VideoCardTest.kt`, `ClockTest.kt`; `core/navigation/src/test/…/SavedEnumsTest.kt`

**Interfaces:**
- Produces:
  - `fun String?.toInstantOrNull(): Instant?` (ISO-8601; null, blank or unparsable → null).
  - `@Composable fun VideoCard(video: Video, meta: String, now: Instant, onClick: () -> Unit, modifier: Modifier = Modifier, watched: Float? = null, brandHex: String? = null)` and `@Composable fun VideoCard(clip: Clip, meta: String, now: Instant, onClick: () -> Unit, modifier: Modifier = Modifier, brandHex: String? = null)`: title, preview (`previewUrl` / `thumbnailUrl`), duration (`formatDuration` of `lengthSeconds` / `durationSeconds`), age (`ageText(createdAt, now)`). Callers keep building their own `meta`.
  - `@Composable fun rememberTickingNow(): State<Instant>` and the testable `@Composable internal fun rememberTickingNow(clock: () -> Instant): State<Instant>`: starts at `clock()` when first composed, then `clock()` again every 1000 ms. Callers wanting milliseconds or seconds convert (`toEpochMilli()`, `epochSecond`).
  - `inline fun <reified E : Enum<E>> SavedStateHandle.enumOrNull(key: String): E?` (the entry whose `name` is the saved string; unknown or missing → null).

- [ ] **Step 1: Write the failing tests:** `InstantsTest` (`"2026-12-18T08:00:00Z"` parses; `null`, `""`, `"soon"` → null); `VideoCardTest.videoOverloadShowsDurationAndAge` (3723 s → `1:02:03`, created one day before `now` → the one-day age text) and `clipOverloadUsesItsThumbnailAndDuration`; `ClockTest.ticksOncePerSecond` (fake clock counting calls; after advancing the test clock 3000 ms the state has moved three times); `SavedEnumsTest` with a test-local `enum class Letter { A, B }` (saved `"B"` → `Letter.B`; `"Nope"` → null; missing → null).
- [ ] **Step 2: Run them**; expected: FAIL.
- [ ] **Step 3: Implement** and replace every site listed.
- [ ] **Step 4: Run the full suite**; expected: green.
- [ ] **Step 5: Commit.**

### Task 10: One mapping of Twitch's videos, clips and categories (E1)

**Files:**
- Modify: `core/twitch/…/StreamJson.kt`; `ChannelQueries.kt`, `CategoryQueries.kt`, `FollowQueries.kt`, `SearchQueries.kt`, `BrowseQueries.kt`
- Test: `core/twitch/src/test/…/QueryFieldsTest.kt`; the existing query tests with fixtures

**Interfaces:**
- Produces, in `StreamJson.kt`:
  - `@Serializable internal class VideoNodeJson(id, title, lengthSeconds, createdAt, viewCount, broadcastType, previewThumbnailURL, owner: PersonJson? = null)`, all nullable with null defaults, and `internal fun VideoNodeJson.toVideo(login: String, displayName: String): Video?` (null without an id; title `orEmpty()`, numbers `?: 0`, `videoType(broadcastType)`).
  - `@Serializable internal class ClipNodeJson(…)` with the fields Channel's and Category's clip JSON share, and `internal fun ClipNodeJson.toClip(login: String, displayName: String): Clip?`.
  - `@Serializable internal class GameNodeJson(name, displayName, boxArtURL, viewersCount)` and `internal fun GameNodeJson.toCategory(): Category?` (null without a name; `displayName ?: name`, `viewersCount ?: 0`).
  - `internal const val VIDEO_FIELDS = "id title lengthSeconds createdAt viewCount broadcastType previewThumbnailURL(width: 640, height: 360)"` and `CLIP_FIELDS` with the clip fields both clip queries ask; a query that asks for more (an `owner`, a `curator`) adds it after the constant.
- `VideoQueries` stays as it is: its video asks other fields (`seekPreviewsURL`, a fuller owner) for the player; record that in the ledger. Games' box-art sizes differ per query, so only `GameNodeJson`/`toCategory` is shared for games, not a field list.

- [ ] **Step 1: Write the failing test** `QueryFieldsTest`: `ChannelQueries.VIDEOS_QUERY`, `CategoryQueries.VIDEOS_QUERY`, `FollowQueries.FOLLOWED_VIDEOS_QUERY` and Search's video selection each contain `VIDEO_FIELDS`; both clip queries contain `CLIP_FIELDS`.
- [ ] **Step 2: Run it**; expected: FAIL (unresolved constants).
- [ ] **Step 3: Implement**; the queries' private video, clip and game JSON classes and constructions go. The channel's video selection changes field order (Global Constraints).
- [ ] **Step 4: Run the full suite**; expected: green, every fixture test unchanged.
- [ ] **Step 5: Commit.**

### Task 11: Twitch's plumbing (E2, E3, E4)

**Files:**
- Modify: `core/twitch/…/GqlClient.kt`, `StreamJson.kt`, `FollowQueries.kt`, `CategoryQueries.kt`, `FollowToggle.kt`; create `core/twitch/…/FollowMutations.kt`; `feature/browse/…/BrowseViewModel.kt:180`
- Test: `core/twitch/src/test/…/GqlClientTest.kt`, `FollowQueriesTest.kt`; `feature/browse/src/test/…/BrowseViewModelTest.kt`

**Interfaces:**
- Consumes: `nextCursor(lastCursor, hasNextPage, hasEdges, asked)`, `gqlJson`, `StreamNodeJson`, `CasterJson`, `PageInfoJson`, `NodeEdgesJson`.
- Produces:
  - `GqlClient` without `FollowedUser`, `FollowedStream`, `Game`, `PageInfo`, its own `json`, `CategoryResponse`, `CategoryData`, `CategoryGame`; it decodes with `gqlJson` and maps through `toLiveStream`. `StreamNodeJson`/`CasterJson` gain only what that needs (the stream's `id` as `streamId`, the game's `id` as `categoryId`, the user's `stream` and `id`), all optional with null defaults.
  - `followedLive()` and `FollowQueries`' follows loop take their next cursor from `nextCursor(…)`.
  - `FollowMutations.kt`: one internal function that sends a persisted follow or unfollow mutation and decodes `MutationResponse(errors: List<JsonElement>? = null, data: JsonObject? = null)`; each caller keeps its own success path (`followUser.follow`, `followGame.game.self.follow`).
  - `FollowToggle`: `load` and `refresh` call one private status function.
  - `BrowseViewModel` keeps the followed categories in the order the source gives (`CategoryQueries.followedCategories` already sorts by viewers).

- [ ] **Step 1: Write the failing tests:**
  - `GqlClientTest.followedLiveStopsOnARepeatedCursor` (Review Focus 4: MockWebServer answers `hasNextPage: true` with cursor `c1` twice: exactly 2 requests) and `followedLiveStopsOnABlankCursor` (1 request); `FollowQueriesTest.followedChannelsStopOnARepeatedCursor`.
  - `BrowseViewModelTest.followedCategoriesKeepTheSourcesOrder` (fake source gives viewers 5, 50, 10: shown in that order).
- [ ] **Step 2: Run them**; expected: FAIL (today both loops ask until the server runs out of answers; Browse re-sorts).
- [ ] **Step 3: Implement.** Every existing fixture test must give the same `LiveStream`s; where a field's nullability differs between the two models, keep the more lenient one.
- [ ] **Step 4: Run the full suite**; expected: green.
- [ ] **Step 5: Commit.**

### Task 12: One player shell (F1, F2, F3)

**Files:**
- Create: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/PlayerShell.kt`
- Modify: `feature/player/…/PlayerScreen.kt`, `vod/VodScreen.kt`, `clip/ClipScreen.kt`
- Test: `feature/player/src/test/…/PlayerScreenTest.kt`, `vod/VodScreenTest.kt`, `clip/ClipScreenTest.kt`

**Interfaces:**
- Produces (internal to `feature/player`):
  - `@Stable internal class PlayerShell(onLeave: () -> Unit)` with `var ui: PlayerUi` and `fun send(event: UiEvent)` (`ui.on(event)`; leaves when it says so).
  - `@Composable internal fun rememberPlayerShell(onLeave: () -> Unit): PlayerShell`: also keeps the screen on while composed and sends `UiEvent.Back` on Back.
  - `@Composable internal fun PlayerRoot(shell: PlayerShell, playing: Boolean, keysTaken: Boolean, tickPaused: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)`: the black full-screen root; the 500 ms `UiEvent.Tick(500)` while the controls show and not `tickPaused`; the key handling (Back first on key up; nothing else while `keysTaken` or on key up; hidden controls: OK → `UiEvent.Ok`, D-pad → `UiEvent.Key`; shown controls: D-pad or OK reset `idleMs`); the root's focus on start and when the controls hide while `playing`. `modifier` goes after the key handling and before the root's focus requester (the live screen's `onFocusChanged`).
  - Live: `keysTaken = ended`, `tickPaused = false`. Past broadcast and clip: `keysTaken = !playing`, `tickPaused = paused || target != null`.
  - `@Composable internal fun PlayerSurface(player: Player?, modifier: Modifier = Modifier)`: the one `PlayerView` (`useController = false`) the three screens wrap today.
  - `@Stable internal class PlaybackTime` (`positionMs`, `durationMs`, settable: a seek sets the position at once) and `@Composable internal fun rememberPlaybackTime(active: Boolean, position: () -> Long, duration: () -> Long): PlaybackTime`, polling every 500 ms while `active`; past broadcast and clip use it with `active = playing && ui.controlsVisible`. The live screen keeps its own poll (it also reads how far behind it is).

- [ ] **Step 1: Write the characterization tests** each screen lacks, on all three screens (read the three test files first; add only what is missing): `backLeaves…`, `okOnHiddenControlsShowsThem`, `dpadOnHiddenControlsShowsThem`, `aKeyWhileTheControlsShowKeepsThemUp` (advance the clock most of the idle time, press a D-pad key, advance again: still shown), `theControlsHideOnTheirOwn`, and `keysGoToTheEndScreen` (Review Focus 5: live offline / clip ended: OK presses the end screen's focused button and does not show the controls).
- [ ] **Step 2: Run them on today's code**; expected: PASS (they pin today's behaviour). A test that fails shows a difference between the screens: record it, keep the difference as a parameter, and adjust the test to the screen's own behaviour.
- [ ] **Step 3: Write `PlayerShell.kt`** and move the three screens onto it.
- [ ] **Step 4: Run the full suite**; expected: green, the new and old player tests unchanged.
- [ ] **Step 5: Commit.**

---

After Task 12 the controller runs the final whole-branch review, then the emulator check the spec lists (Following, Browse, a category, a channel with its schedule, Search and Show all, Settings' top navigation, sign-in's countdown, the three players), then asks Andrian before pushing and opening the pull request.
