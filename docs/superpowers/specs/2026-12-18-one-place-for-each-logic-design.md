# One place for each piece of logic

**Status:** approved by Andrian on 2026-12-18. Branch `no-duplicates`, from `main` d0c10885e (v0.8.0).

## Why

Andrian, 2026-12-18: "dobbiamo evitare logiche duplicate il più possibile". A copy drifts: a fix lands in one place and
not the other, and the next review finds two screens that should behave alike and don't. Plan 14's reviews left six
duplicates; a sweep of the whole codebase found about fifteen more groups. Andrian chose to remove all of them now, in
one pull request, before Plan 15 ("Tutto, prima del 15"), so Plan 15 builds on one player shell instead of three.

## Goals

- Each piece of logic listed below lives in one place, and every former copy uses it.
- The module rules hold (AGENTS.md): a feature never depends on another feature, so what two features share moves
  into a `core` module; `core/model` depends on nothing.
- Tests first; the full suite (`.\gradlew test :app:assembleDebug`) green before every commit; no Kotlin warning.

## Non-goals

- No new feature, no restyling, no performance work.
- Texts stay where they are. Several features hold the same English words in their own strings ("Try again"); each
  feature keeps its own, because a translation may need to differ with the context. Not in this round.
- Twitch requests keep asking for the same fields, except where named below.

## Anti-goals

- **Anything a person sees or does changes.** Look, focus landings, keys, Back, timings, texts and test tags stay as
  they are, except the one guard named in E2. Where two copies differ in what a person sees, the difference stays (as a
  parameter of the shared piece) and is listed under "Look differences kept", for Andrian to decide later.
- A shared piece that grows one flag per caller. A shared piece takes only the parameters in which the real copies
  differ. When two "copies" turn out to behave differently in a way that matters, they stay apart: the builder records
  why and it is reported to Andrian.

## Constraints

- AGENTS.md: design-system tokens only (nothing outside `core/designsystem` writes a colour, length, radius or text
  style); routes in `Routes.kt`; 15 languages for any new text (none is expected); no warning.
- Module facts that decide where shared code goes:
  - `core/designsystem` depends on `core:model` and `core:navigation` only. It cannot see `core/twitch`.
  - `core/player` depends on `core:adblock` only. It may gain `core:model` (core to core:model is allowed).
  - `Paged` lives in `core/twitch` today and depends only on `More`, which is in `core/model`.

## Approaches

1. **One branch, one task per area, each moving its duplicates into one shared home, behaviour unchanged.** Chosen. Each
   task is reviewable on its own and the suite proves nothing moved.
2. **One generic "tabbed list page" that Browse, Category and Channel all become.** Rejected: it would need a flag for
   every way the three pages differ, the anti-goal above.
3. **One pull request per area.** Rejected by Andrian's choice of one pull request, ordered by area.

## The design, by area

Each item names the copies, the shared home, and the differences the shared piece keeps.

### A. Grids and focus (`core/designsystem`)

- **A1. One grid body.** `StreamGrid`, `CardGrid`, `TileGrid` and `CategoryGrid` repeat the same sequence:
  `rememberGridFocus`, a `LazyVerticalGrid` with `page` padding at the sides and `grid-bottom` below, the items with
  their key as test tag and `focus.card(key)`, then `moreRow`. One internal body does it; the four public functions keep
  their signatures, so no call site changes. What the body takes: columns (4, 4, 7, 8), column and row gaps, the test
  tag, the placeholder for `moreRow`, and the top handling (below).
- **Top handling, kept as it is.** Stream and video grids keep `grid-top` of room above their first row
  (`viewportAt(top - grid-top)` plus `grid-top` content padding), so the focused card's container is not cut and the
  cards scroll under the tabs by that much; tile and category grids start at `top` with no room. The body takes this as
  one boolean. Listed under "Look differences kept".
- **A2. One skeleton body.** The four skeletons repeat their grid's layout. One internal skeleton takes the same layout
  values from the same place as A1 (so a grid and its skeleton cannot disagree), a placeholder, and draws
  `columns × SKELETON_ROWS` of them. `StreamGridSkeleton`'s `items(8)` becomes `COLUMNS × SKELETON_ROWS` (also 8).
- **A3. Following on the shared grids.** `feature/following/GridFocus.kt` is a second copy of the design system's
  `GridFocus`; Following's Videos tab rebuilds `CardGrid` and its Channels tab rebuilds `TileGrid`. Both tabs move onto
  the shared grids and `feature/following/GridFocus.kt` goes. The one thing Following's copy does that the shared one
  does not is `reset`: when the order changes, or a reload finds nothing focused, the grid scrolls to the top and the
  first item takes the focus. `rememberGridFocus` and the grids gain `resetKey: Any? = null` for it. The Channels tab
  used `GridCells.FixedSize(result)`: 7 columns at 1920, the same as `TileGrid`'s `Fixed(7)`.
- **A4. The schedule list.** The channel's schedule list copies `CardGrid`'s padding, viewport offset and first-focus
  sequence on a `LazyColumn`. It becomes a one-column list on the A1 body: a public `RowGroupList` (name left to the
  builder) in `core/designsystem` taking items, key, `takeFocus`, `top` and a row slot, rows `group` apart, with
  `grid-top` room like the video grid. The first row takes the focus when it shows and `takeFocus` is true; Up from it
  reaches the tabs, as today.
- **A5. `listTop()`.** Channel and Category compute where a list under `TabsWithPill` starts with the same formula. It
  moves beside `TabsWithPill` as one public function.
- **A6. Card keys.** `"video-<id>"`, `"clip-<slug>"` and `"channel-<login>"` are built in Channel, Category, Search and
  Following. Three small functions beside the cards in `core/designsystem` build them; the keys and tags stay the same
  strings.
- **A7. Row corners.** `ScheduleRow` copies `GroupRow`'s corner drawing (round ends, tight between, morphing with the
  focus). One internal modifier draws it for both, with the focused radius as its parameter: `large` for `GroupRow`,
  half the row's height (a pill) for `ScheduleRow`. Listed under "Look differences kept".

### B. List states

- **B1. `Paged` moves to `core/model`.** It depends only on `More`. `Pager` stays in `core/twitch`.
- **B2. One "list or its state".** Browse (`TabContent`), Category (`TabList`), Channel (`TabList`) and Search's Show all
  each write `when (Paged) { Loading → skeleton; Ready → list; Empty → message; Unreachable → message with Try again }`.
  One composable in `core/designsystem` takes the state and the four slots.
- **B3. One state message with a focused action.** Nine copies (Browse, Category, Search's Show all, Channel twice,
  Following twice, its Channels and Videos tabs) draw `StateMessage` with an icon, a Large `PillButton` that takes the
  focus when it shows, and the top padding of their place. One composable in `core/designsystem` beside `StateMessage`
  takes title, icon, body, top, the action's text, icon and callback, `takeFocus`, and the requester that takes the focus
  when there is no action (the selected tab on Category and Channel). Where a copy uses another button size, the
  parameter keeps it.
- **B4. The schedule loads through a `Pager`.** `ChannelViewModel.loadSchedule` re-does `Pager.load`'s try, catch and
  states. The schedule becomes a third `Pager` whose fetch returns one page with no next cursor, so `more`, `retryMore`
  and `retry` treat the three lists alike. The `Pager` drops repeated segment ids by key, so the schedule source's own
  `distinctBy` goes (its test moves to the view model or the pager).
- **B5. "Watched" bars.** Channel, Category and Following compute each video's watched share with the same line, and
  Channel and Category also copy the bookkeeping that refreshes it when a new page arrives. `core/player` gains
  `core:model`; `ResumePositions` gains `shares(videos)`, and a small holder in `core/player` does the refresh
  bookkeeping for the two paged view models.

### C. Choices, panels and headers

- **C1. The language group.** Browse and Category build the Language group of their panel the same way (names,
  `panelLanguages`, the All row, the keys), with the same key constants, and pick a language with the same three lines in
  their view models. The group moves into `core/designsystem` (with its keys); the pick goes beside the setting it
  changes.
- **C2. The video groups.** Channel and Category build Type, Order and Period with the same `enumChoiceGroup` calls and
  key constants. They move into `core/designsystem` as one function per group.
- **C3. Follow's press.** Channel, Category and the player dispatch `FollowState.Shown.pressed()` with the same `when`.
  One function beside `pressed()` in `core/twitch/FollowToggle.kt` does it, with the three callbacks.
- **C4. The tabbed page's focus state.** Browse, Category and Channel each hold the same state for tabs with a pill:
  the open panel, starting over, whether the list takes the focus, the pill's and the selected tab's requesters, and
  (Channel and Category) Follow taking the focus back after its question. One remembered state holder in
  `core/designsystem`. The builder reads the three first; where one page needs something the others don't, it stays in
  that page.
- **C5. The page header.** Channel and Category lay out their header the same way (picture, name and meta lines,
  Follow). One `PageHeader` with three slots in `core/designsystem`.
- **C6. The top navigation.** Browse, Following, Search and Settings call `TopNavigation` with the same guard and
  arguments. One function reading `LocalTopNav`, given the screen's route.

### D. Cards and formats

- **D1. Video and clip cards.** Channel (videos, clips), Category, Following's Videos and Search map a `Video` or `Clip`
  to `VideoCard` with the same duration, age and views formatting. Two `VideoCard` overloads in `core/designsystem` take
  the `Video` or the `Clip` and the parts that differ (meta text, watched share, channel colour).
- **D2. A clock that ticks.** Five places keep a `now` that a `LaunchedEffect` moves every second (`StreamGrid`, the
  player's controls and panels, the chat's live cards, sign-in). One remembered ticking `Instant` in `core/designsystem`;
  callers that want milliseconds or seconds convert.
- **D3. Reading a date.** `runCatching { Instant.parse(it) }.getOrNull()` and its try/catch form appear seven times. One
  `String?.toInstantOrNull()` in `core/model`.
- **D4. An enum from the saved state.** Browse, Category, Following and the player read an enum by name from
  `SavedStateHandle` with the same line. One helper, in a core module that already depends on the lifecycle library; if
  none does, the line stays and the builder says why.

### E. Twitch (`core/twitch`)

- **E1. Video, clip and category mapping.** The same video JSON (seven fields) and `Video(...)` construction appear in
  Channel, Category, Follow, Search and Video queries; the clip ones in Channel and Category; `Category(...)` in Browse,
  Category and Search; the seven-field selection text in four queries. They move into `StreamJson.kt` (which already
  holds the shared JSON) as node classes with `toVideo`, `toClip` and `toCategory`, and `VIDEO_FIELDS` and `CLIP_FIELDS`
  constants. A query that asks for more (an owner) adds to them. Every query asks for the same fields as before; the
  order of fields inside one selection may change (the channel's video query lists them in another order today, and
  GraphQL answers the same). `VideoQueries` stays apart: its video asks other fields, for the player. The fixtures'
  tests prove the answers are read the same.
- **E2. `GqlClient`'s second stream model.** Its `FollowedUser`, `FollowedStream`, `Game`, `PageInfo` and private `json`
  repeat `StreamJson.kt`'s; they go, with `StreamNodeJson`/`CasterJson` gaining the two optional fields they lack
  (`streamId`, `categoryId`). The unused `CategoryResponse`, `CategoryData` and `CategoryGame` go. `followedLive()` and
  `FollowQueries`' follows loop use `nextCursor()`, the rule the other lists follow. **The one behaviour change:** they
  now also stop on a blank or repeated cursor, where today they would ask again for ever.
- **E3. Follow mutations.** `CategoryQueries` and `FollowQueries` send their follow and unfollow mutations and check the
  answer the same way. One private helper and one `MutationResponse`. `FollowToggle`'s `load` and `refresh` share one
  status call.
- **E4. Followed categories sorted twice.** `CategoryQueries.followedCategories` sorts by viewers and Browse sorts again.
  Browse's sort goes.

### F. The player (`feature/player`)

- **F1. One player shell.** The live, past-broadcast and clip screens repeat: the UI state and `send`, keeping the
  screen on, Back, the 500 ms tick while the controls show, the root's key handling (Back first; OK and the D-pad wake
  the hidden controls; any key resets the idle time), and the two focus effects. One composable in `feature/player`
  does it and hands the screen its content. What it takes: when the screen's own buttons take the keys (live: an end
  screen shows; past broadcast and clip: not playing), and when the tick waits (past broadcast and clip: paused or
  seeking; live: never).
- **F2. One video surface.** The three `PlayerView` wrappers become one.
- **F3. Position and length.** Past broadcast and clip poll the position and length every 500 ms while the controls
  show, the same way; live also polls how far behind it is. One helper for the two; live keeps its extra value.

## Look differences kept

Found while mapping the copies; unchanged by this work, for Andrian to decide later:

1. A focused schedule row becomes a pill; a focused Settings row rounds to 24 (`large`, since Plan 13's 40 → 24).
2. Stream and video grids keep `grid-top` room above their first row; tile and category grids do not, except
   Following's Channels tab, which has it today and keeps it (Search's Show all channels has none).
3. Following's Channels tab lays its tiles at their own width, `grid-column` apart, as the mockup does; Search's Show
   all spreads seven tiles across the row (about 36 px apart, Plan 14's call). Found while building: the two are not
   the same, contrary to what this design first said.
4. The video and clip tabs of Channel and Category, and Following's Videos tab, load with the stream skeleton
   (`StreamGridSkeleton`: stream-card placeholders, `grid-row` apart) but show a `CardGrid` (video cards, `video-row`
   apart); Search's Show all loads with `CardGridSkeleton`. Found in the final review.

## Tests and checks

- Each shared piece is written test first, in its own module; the tests of the copies move to it when they test the
  same thing. Screen tests stay unchanged and green: they prove nothing visible moved.
- Before the pull request, on the emulator: Following (Live, Videos, Channels, ordering), Browse (Live, Categories,
  Followed, order and language), a category (three tabs, panel, Follow), a channel (Videos, Clips, Schedule, panel,
  Follow), Search and Show all, Settings' top navigation, sign-in's countdown, and the three players (keys, Back, the
  controls hiding, the clock). Focus landings, Back and loading more behave as on 0.8.0.

## Answers to the builder's questions

A builder read this design before Andrian did; these are the calls made on what it asked (Claude's, not Andrian's).

- **Delivery.** One pull request (Andrian's choice). Each task is its own commit with the full suite green. An item
  that cannot be shared without a flag per caller stays apart, F1 included: the reason goes in the ledger and Andrian
  hears of it. Plan 15 can work on three player screens if it must.
- **The frame.** The app draws a fixed 1920×1080 frame (the tokens are pixels of it), so `FixedSize(result)` and
  `Fixed(7)` give the same seven columns on every TV, though not the same gaps (see "Look differences kept").
- **Grids.** `resetKey` is a defaulted parameter of the public grids. Following's two tabs may change inside to fit the
  shared grids; their test tags and keys stay byte for byte, and the screen tests stay unchanged.
- **B5's holder.** A plain class in `core/player`, `WatchedShares(scope, positions)`: a `StateFlow` of the shares by
  video id, `show(videos: Paged<Video>)` that asks for each new list that is Ready, skipping the list it asked last and
  cancelling a request still running, and `refreshAgain()` for Back from a video, which asks again for the last list
  while the one shown is Ready. Changed while building: it first took a plain list, and the rules on Ready that Channel
  and Category both wrote around it moved in.
- **C4.** The holder takes what the three pages share; what one page needs alone stays in that page.
- **D2.** The shared clock starts at `Instant.now()` when first composed and ticks every 1000 ms, as all five do
  today: no first frame changes.
- **D4.** No core module depends on the lifecycle library today; `core/navigation` gains the one that holds
  `SavedStateHandle` and takes the helper.
- **E1, E3, E2: proof.** Before a query's text moves to shared constants, a test pins the exact text it sends today,
  where none does. `GqlClient`'s `json` and `gqlJson` have the same configuration (`ignoreUnknownKeys`); after E2 every
  fixture must still give the same `LiveStream`s, and where a field's nullability differs the more lenient form wins.
- **F: tests first.** `PlayerScreenTest`, `VodScreenTest` and `ClipScreenTest` already press keys. Before F1, each of
  the three screens gets the tests it lacks for what the shell takes over (Back, OK and the D-pad on hidden controls,
  a key resetting the idle time, the controls hiding on their own, keys left to the end screens), so the shell is
  checked on all three.
- **Checks on a device.** Claude runs the emulator check (XtraTV_API30, the test account signed in). The Shield only
  with Andrian's OK.

## Left to the builder

- Names, and the file within the module.
- The order of the tasks, except that B1 (`Paged` to `core/model`) comes before what uses it.
- Merging a "copy" that turns out to differ in behaviour: it stays apart, the reason goes in the plan's ledger, and
  Andrian hears of it.
