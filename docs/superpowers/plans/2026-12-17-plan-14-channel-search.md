# Plan 14 · Channel and search: a channel's videos by type and order, its schedule, Search in groups with Show all

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A channel's page with Videos by type and order and Clips from the last 24 hours, through the category
page's pill and panel; a Schedule tab with the channel's next streams; Search with the person's recent searches, a
Videos group, and every group continued on a Show all page whose grid keeps loading.

**Architecture:** `core:model` gains `ScheduleSegment` and `SearchGroup`. `core:twitch` asks a channel's videos by
type and order, gains `ScheduleSource`, and moves Search out of `GqlClient` into `SearchQueries`, which also continues
one group 30 at a time (`SearchGroupSource`). `core:designsystem` gains the panel's enum group (lifted from the
category page), a tile grid that keeps loading, a schedule row, an icon on `GroupRow` and a label on `LiveBadge`.
`feature:channel` takes the category page's pill and panel and a Schedule tab; `feature:search` gets recent searches,
three groups with Show all, and the Show all page (`SearchAllRoute`).

**Tech Stack:** Kotlin, Jetpack Compose with Material 3 Expressive, Hilt, OkHttp + MockWebServer,
kotlinx.serialization, DataStore (settings), Robolectric.

**Spec:** `docs/superpowers/specs/2026-12-16-complete-design.md`, sections "Shared pieces" and "Plan 14 · Channel and
search" (Twitch checked, Andrian's decisions and the mockups approved on 2026-12-17). Mockups: page "Plan 14 · Channel
and search" of `design/xtra-tv.figcraft` (12 frames).

## Before you start (you may be a different Claude account)

- Call `memory_context` on the `memory` MCP server and read `projects/xtra-tv.md`. Andrian writes in Italian: answer
  him in Italian. Code, commits and docs are in English.
- Branch `plan-14-channel-search` (from `main` f21d195b7; first commit c981e3ab6). `main` changes only through a pull
  request with CI green; push only with Andrian's OK. `gh` needs `--repo AndrianLeah/xtra-tv`.
- Paths: every one below starts with the module's `src/main/kotlin/io/github/andrianleah/xtratv/` (tests:
  `src/test/kotlin/...`), written `…/` here.
- The full suite before every commit: `.\gradlew test :app:assembleDebug -Pksp.incremental=false`. In Git Bash:
  `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.10002-hotspot"`.
- Read before writing: `core/twitch/…/ChannelQueries.kt`, `GqlClient.kt` (`search`, `SEARCH_QUERY`), `Pager.kt`,
  `Sources.kt`, `CategoryQueries.kt` and their tests (fixtures in `core/twitch/src/test/resources/gql/`);
  `feature/category/…/CategoryScreen.kt`, `CategoryViewModel.kt`, `CategoryChoices.kt` (the model for the channel's
  pill, panel and remembered choices); `feature/channel/…`; `feature/search/…`; `core/designsystem/…/ChoicePanel.kt`,
  `TabsWithPill.kt`, `CardGrid.kt`, `CategoryGrid.kt`, `GridFocus.kt`, `MoreRow.kt`, `GroupRow.kt`, `ChannelTile.kt`,
  `CategoryCard.kt`, `VideoCard.kt`, `Chips.kt`; `core/settings/…/Setting.kt`, `StreamLanguages.kt`.

## Global Constraints

- Every GraphQL query is a named operation (`query ChannelSchedule(...) { ... }`): with the token, an anonymous one
  can answer `"service error"`.
- A channel's videos: `videos(first: 40, after: $cursor, types: $types, sort: $sort)`, `types` one `BroadcastType`
  (`ARCHIVE`, `HIGHLIGHT`, `UPLOAD`), `sort` `TIME` (Newest first) or `VIEWS` (Most viewed). Clips keep 40 a page.
- Schedule: `user(login:) { channel { schedule { segmentList(first: 10) { edges { node { id title startAt endAt
  isCancelled categories { displayName boxArtURL(width: 144, height: 192) } } } } } } }`. Never `segments` (it starts at
  the beginning of the week). `schedule: null` or no edges: no schedule. Times are UTC; shown in the TV's time zone.
- Search: `searchFor(userQuery: $q, platform: "web")` with `channels`, `games` and `videos`, 10 each. Show all continues
  one group with the same `searchFor` and `target: { index: CHANNEL | GAME | VOD, cursor: $cursor, limit: 30 }`; the
  next cursor is the group's own `cursor` (`"MTA="`, `"NDA="`…), and a blank or missing one is the end. Never
  `searchUsers` or `searchCategories` (they order by name, not as the groups).
- Remembered per person (`SettingScope.Person`), keys never renamed: a channel's videos' type
  (`channel_video_type`, default Past broadcasts) and order (`channel_video_order`, Newest first), a channel's clips'
  period (`channel_clip_period`, Last week), the recent searches (`recent_searches`, empty). The same for every channel.
- The channel's Videos panel: Type, Order. Its Clips panel: Period (Last 24 hours, Last week, Last month, All time). No
  Language group on a channel. Schedule has no pill.
- Recent searches: the last 8, newest first, a query once (case ignored, trimmed); remembered when one of its results
  or a Show all is opened, never at each letter; "Clear recent searches" empties them at once.
- Search's rows: Channels 7 places, Categories 8, Videos 4 (the grids' columns). A group with more items than places,
  or with a next cursor, shows its first places − 1 and Show all last; otherwise all its items and no Show all.
- Every text in all 15 languages (`values/` and the 14 `values-*` folders) in the same commit (`TranslationsTest`);
  the English is given below; translate it, never copy it. Quotes and the apostrophe are typographic (“ ” ’), as in
  `search_no_results`.
- Nothing outside `core/designsystem` writes a colour, length, radius or text style (`DesignSystemTest`); a new token
  goes into `docs/design-system.md` and `XtraTheme` together (`TokensTest`).
- A feature never depends on another feature; `core/model` depends on nothing.
- No Kotlin warnings; tests first; no AI attribution in commits.

## Review Focus

1. Recent searches: the same query again moves it to the top once, case ignored; a ninth pushes out the oldest; a
   query with a comma or quotes comes back whole (Task 6 `aSearchIsRememberedOnce`, `theNinthPushesOutTheOldest`,
   `aSearchKeepsItsCommas`).
2. A schedule seen near midnight or in another time zone: "Today" and the weekday are the TV's, a segment under way
   that started yesterday still says Now (Task 5 `daysAreTheTvsDays`, `aSegmentUnderWaySinceYesterdaySaysNow`).
3. A type or period chosen while a page is on its way: the old answer never lands, the list starts over (Task 4
   `aNewTypeStartsTheVideosOver`).
4. A group that fits its row: no Show all; a group Twitch says continues: Show all even with few items (Task 7
   `aGroupThatFitsHasNoShowAll`, `aGroupThatContinuesHasShowAll`).
5. Back from a result or a Show all page: the text, the results and the focus on what was opened are still there
   (Task 7 `backFromShowAllLandsOnIt`).

---

### Task 1: Twitch: a channel's videos by type and order, and its schedule

**Files:**
- Create: `core/model/…/core/model/ScheduleSegment.kt`
- Modify: `core/twitch/…/ChannelQueries.kt`, `Sources.kt`; `app/…/di/TwitchModule.kt`; `feature/channel/…/ChannelViewModel.kt`
  and its test (to compile: pass `VideoType.Archive, VideoOrder.Newest`; Task 4 makes them choices)
- Test: `core/twitch/…/ChannelQueriesTest.kt` (or the existing channel queries test); fixtures `videos_highlights.json`,
  `schedule.json`, `schedule_none.json`, shaped as the Twitch check's answers

**Interfaces:**
- Produces:
  - `data class ScheduleSegment(val id: String, val title: String, val startAt: Instant, val endAt: Instant?, val cancelled: Boolean, val category: String?, val boxArtUrl: String?)` (`java.time.Instant`).
  - `fun interface VideosSource { suspend fun videos(login: String, type: VideoType, order: VideoOrder, cursor: String?): Page<Video> }`.
  - `fun interface ScheduleSource { suspend fun schedule(login: String): List<ScheduleSegment> }`: empty when the channel
    has none; `ChannelQueries` implements it, bound in `TwitchModule`.
  - `Video.type` comes from `broadcastType` (`ARCHIVE`, `HIGHLIGHT`, `UPLOAD`; unknown → `Archive`).

- [ ] **Step 1: Write the failing tests:** `videosSendTheTypeAndOrder` (variables `"types":["HIGHLIGHT"]`, `"sort":"VIEWS"`),
  `aVideoKeepsItsType` (`broadcastType` `UPLOAD` → `VideoType.Upload`), `theScheduleListsTheComingSegments` (ids,
  titles, `Instant`s, the first under way, one `isCancelled`, the category's name and box art), `noScheduleIsEmpty`
  (`schedule: null`, and `segmentList` with no edges), `aSegmentWithoutEndOrCategory` (`endAt: null`, `categories: []`
  → `endAt` and `category` null), `aSegmentWithoutStartIsDropped`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement** `query ChannelVideos($login: String!, $types: [BroadcastType!], $sort: VideoSort, $cursor: Cursor)`
  (today's fields plus `broadcastType`) and `query ChannelSchedule($login: String!)` (the Global Constraints' fields).
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Twitch: a channel's videos by type and order, and its schedule"`

### Task 2: Twitch: Search finds videos too, and continues a group

**Files:**
- Create: `core/model/…/core/model/SearchGroup.kt`; `core/twitch/…/SearchQueries.kt`
- Modify: `core/twitch/…/GqlClient.kt` (search moves out: `SearchSource`, `SEARCH_QUERY` and their JSON classes),
  `Sources.kt`; `app/…/di/TwitchModule.kt`
- Test: `core/twitch/…/SearchQueriesTest.kt` (the search cases of `GqlClientTest` move here); fixtures
  `search.json` (with the `videos` group), `search_group_videos.json`, `search_group_end.json`

**Interfaces:**
- Produces:
  - `enum class SearchGroup(val twitch: String) { Channels("CHANNEL"), Categories("GAME"), Videos("VOD") }`.
  - `data class SearchResults(val channels: List<ChannelResult>, val categories: List<Category>, val videos: List<Video> = emptyList(), val more: Set<SearchGroup> = emptySet())`:
    `more` holds each group whose `cursor` is not blank.
  - `interface SearchGroupSource { suspend fun channels(query: String, cursor: String?): Page<ChannelResult>; suspend fun categories(query: String, cursor: String?): Page<Category>; suspend fun videos(query: String, cursor: String?): Page<Video> }`.
  - `class SearchQueries(gql: GqlClient) : SearchSource, SearchGroupSource`, both bound in `TwitchModule`.
- A video found: `id title lengthSeconds createdAt viewCount broadcastType previewThumbnailURL(width: 640, height: 360)
  owner { login displayName }`; one without `owner.login` is dropped.

- [ ] **Step 1: Write the failing tests:** `searchFindsVideos` (channel login and name from `owner`), `aGroupWithACursorHasMore`
  (`"MTA="` → in `more`; `""` → not), `aGroupContinuesFromItsCursor` (variables `"index":"VOD"`, `"cursor":"MTA="`;
  `limit: 30` is written in the query), `theFirstPageSendsNoCursor`, `aBlankGroupCursorEnds` (`next` null),
  `channelsAskTheChannelIndex`, `categoriesAskTheGameIndex`, and the moved search tests unchanged.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement** `query Search($q: String!)` (today's plus `videos { cursor edges { item { ... on Video { … } } } }`
  and `cursor` on each group) and `query SearchGroup($q: String!, $index: SearchIndex!, $cursor: String)`.
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Twitch: Search finds videos too, and continues one group 30 at a time"`

### Task 3: The design system: the panel's enum group, a tile grid, a schedule row, a row's icon, a badge's label

**Files:**
- Modify: `core/designsystem/…/ChoicePanel.kt` (`enumChoiceGroup`), `GroupRow.kt` (`icon`), `Chips.kt` (`LiveBadge`'s
  `label`), `XtraTheme.kt`; `docs/design-system.md`; `feature/category/…/CategoryScreen.kt` (uses `enumChoiceGroup`)
- Create: `core/designsystem/…/TileGrid.kt`, `ScheduleRow.kt`
- Test: `core/designsystem/…/ChoicePanelTest.kt`, `TileGridTest.kt`, `ScheduleRowTest.kt`, `GroupRowTest.kt`,
  `ChipsTest.kt` (or the existing tests of these files)

**Interfaces:**
- Produces:
  - `@Composable fun <E : Enum<E>> enumChoiceGroup(@StringRes title: Int, prefix: String, values: List<E>, chosen: E, label: (E) -> Int, onPick: (E) -> Unit): ChoiceGroup`
    (the category page's private `enumGroup`, moved; the category page uses it).
  - `@Composable fun <T> TileGrid(items: List<T>, key: (T) -> String, focusKey: String?, takeFocus: Boolean, top: Dp, more: More = More.End, onMore: () -> Unit = {}, moreFailed: String = "", onRetryMore: () -> Unit = {}, tile: @Composable (T, Modifier) -> Unit)`:
    `ChannelTile`s 7 a row (`GridCells.Fixed(7)`), `grid-column`/`grid-row` apart, the next page loading or failed as
    `CardGrid` does (`rememberGridFocus`, `MoreRow`); its loading placeholders are `ChannelTileSkeleton`s.
  - `@Composable fun ScheduleRow(time: String, title: String, category: String?, boxArtUrl: String?, nowLabel: String?, cancelled: String?, colorHex: String?, onClick: () -> Unit, modifier: Modifier = Modifier, first: Boolean = true, last: Boolean = true)`:
    the mockup "Channel — Schedule": [time] in a column as wide as a grid card plus `grid-column` (so the title lines up
    with the grid's second column), the title, `LiveBadge(label = nowLabel)` after it when [nowLabel] is not null,
    [cancelled] after the title in `onSurfaceMeta` when not null, the category's name and box art at the end. A group's
    ends `large`, inner corners `small`, the focused row a pill in the channel's focus tones
    (`XtraTheme.focus(brandColor(colorHex))`, as `ChannelTile`).
  - `GroupRow(…, icon: Int? = null)`: a leading icon `iconField` in size, in `onSurfaceMeta` (the focused row's
    content colour when focused).
  - `LiveBadge(modifier: Modifier = Modifier, label: String = stringResource(R.string.designsystem_live))`.
  - Token `xtra.size.schedule-box-art`: 48 × 64 (`width`, `height`), the schedule row's box art; in
    `docs/design-system.md` and `XtraTheme` together.

- [ ] **Step 1: Write the failing tests:** `enumChoiceGroupKeysAndPicks` (rows keyed prefix + name, the chosen one marked, a
  pick calls back with the value), `tileGridAsksForMoreAtItsLastRow`, `tileGridShowsTheFailedRow` (the text and Try
  again), `scheduleRowShowsNowAndCancelled`, `scheduleRowLinesUpWithTheSecondColumn` (the title's left within 1 px of
  `page + card + grid-column`), `aRowShowsItsIcon`, `liveBadgeTakesALabel`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement** them; the category page's panels use `enumChoiceGroup` and its tests still pass.
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "The design system: the panel's enum group, a grid of tiles that keeps loading, a schedule row"`

### Task 4: A channel's page: the pill and panel, videos by type and order, the last 24 hours

**Files:**
- Create: `feature/channel/…/ChannelChoices.kt`
- Modify: `feature/channel/…/ChannelViewModel.kt`, `ChannelScreen.kt` (no new strings: the panels' titles are the tabs'
  "Videos" and "Clips", the groups' the design system's Type, Order, Period)
- Test: `feature/channel/…/ChannelViewModelTest.kt`, `ChannelScreenTest.kt`

**Interfaces:**
- Consumes: `VideosSource.videos(login, type, order, cursor)` (Task 1), `enumChoiceGroup` (Task 3), `ChoicePanel`,
  `TabsWithPill`, `choiceText`, `SettingsStore`.
- Produces:
  - `ChannelVideoTypeSetting: ChoiceSetting<VideoType>` (`channel_video_type`, `VideoType.Archive`),
    `ChannelVideoOrderSetting: ChoiceSetting<VideoOrder>` (`channel_video_order`, `VideoOrder.Newest`),
    `ChannelClipPeriodSetting: ChoiceSetting<ClipPeriod>` (`channel_clip_period`, `ClipPeriod.LastWeek`), as
    `CategoryChoices.kt`.
  - `ChannelState` gains `videoType: VideoType`, `videoOrder: VideoOrder`; `period` stays. `ChannelViewModel`:
    `chooseVideoType(VideoType)`, `chooseVideoOrder(VideoOrder)`, `choosePeriod(ClipPeriod)` (they set the settings;
    the lists follow the settings, as the category's); `selectPeriod` goes.
- The screen: `TabsWithPill` (Videos · Clips · Schedule; Schedule comes in Task 5, so two tabs here) with the pill
  "Past broadcasts · Newest first" on Videos and the period on Clips (`choiceText`); the panel as the category's,
  without Language; the period chips and `CHANNEL_PERIODS` go; `listTop()` is the category page's (the pill is taller
  than the tabs).

- [ ] **Step 1: Write the failing tests:** `videosAskTheChosenTypeAndOrder`, `aNewTypeStartsTheVideosOver` (a page on its way
  for the old type never lands), `theChoicesAreRememberedForEveryChannel` (a second view model reads them),
  `clipsAskTheLast24Hours`, `clipsLoadOnlyOnceTheirTabShows`; screen: `thePillSaysTypeAndOrder`,
  `thePanelHasTypeAndOrderButNoLanguage`, `theClipsPanelStartsWithLast24Hours`, `noPeriodChips`,
  `closingThePanelPutsTheFocusOnThePill`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "A channel's page: videos by type and order and clips of the last 24 hours, in the category's panel"`

### Task 5: A channel's page: the Schedule tab

**Files:**
- Create: `feature/channel/…/ScheduleText.kt` (the day and time)
- Modify: `feature/channel/…/ChannelViewModel.kt`, `ChannelScreen.kt`; strings in all 15 languages
- Test: `feature/channel/…/ScheduleTextTest.kt`, `ChannelViewModelTest.kt`, `ChannelScreenTest.kt`

**Interfaces:**
- Consumes: `ScheduleSource` (Task 1), `ScheduleRow`, `LiveBadge(label)` (Task 3).
- Produces: `ChannelTab.Schedule`; `ChannelState.schedule: Paged<ScheduleSegment>` (`Ready(items, More.End)`, `Empty`,
  `Unreachable`, `Loading`), loaded the first time the tab shows; `retry()` asks it again when it failed.
  `internal fun scheduleTime(segment: ScheduleSegment, now: Instant, zone: ZoneId, locale: Locale, today: String): String`
  and `internal fun underWay(segment: ScheduleSegment, now: Instant): Boolean` (start ≤ now and (no end or now < end),
  never when cancelled). The screen calls them with `Instant.now()` and `ZoneId.systemDefault()`, as the cards' ages
  do; their tests pass fixed values.
- The day: [today] when the start is today in [zone], else the skeleton `EEEdMMM` through
  `DateFormat.getBestDateTimePattern(locale, …)` ("Fri 19 Dec", "ven 19 dic"); the times the skeleton `jm`; joined as
  `channel_schedule_time` or, with no end, `channel_schedule_from`.
- Strings: `channel_schedule` "Schedule"; `channel_schedule_today` "Today"; `channel_schedule_time` "%1$s · %2$s – %3$s";
  `channel_schedule_from` "%1$s · from %2$s"; `channel_schedule_now` "Now"; `channel_schedule_cancelled` "Cancelled";
  `channel_schedule_none` "%1$s has no schedule"; `channel_schedule_none_body` "Streams they plan show up here.".
  The empty state uses `ic_video`; a failed schedule uses the page's own failure message and Try again.
- A row does nothing when pressed *(Claude's call: the spec gives it no action)*; the list scrolls under the tabs.

- [ ] **Step 1: Write the failing tests:** `todaySaysToday`, `daysAreTheTvsDays` (a segment at 23:30 UTC is "tomorrow's"
  weekday in Europe/Rome), `noEndSaysFrom`, `aSegmentUnderWaySinceYesterdaySaysNow`, `aCancelledSegmentIsNotNow`,
  `theScheduleLoadsOnceItsTabShows`, `noScheduleIsEmpty`, `aFailedScheduleRetries`; screen:
  `theScheduleTabHasNoPill`, `rowsShowTimeTitleAndCategory`, `noScheduleSaysSo` ("xQc has no schedule").
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "A channel's page: its schedule, the next ten streams it planned"`

### Task 6: Search: recent searches

**Files:**
- Create: `feature/search/…/RecentSearches.kt`
- Modify: `feature/search/…/SearchViewModel.kt`, `SearchScreen.kt`; strings in all 15 languages
- Test: `feature/search/…/RecentSearchesTest.kt`, `SearchViewModelTest.kt`, `SearchScreenTest.kt`

**Interfaces:**
- Consumes: `SettingsStore`, `ChoiceSetting`, `GroupRow(icon)` (Task 3), `PillButton`.
- Produces:
  - `RecentSearchesSetting: ChoiceSetting<List<String>>` (`recent_searches`, empty, never shown in Settings, as
    `StreamLanguagesSetting`; saved one per line: a query never holds a line break, `remembering` removes any).
  - `internal fun List<String>.remembering(query: String): List<String>`: trimmed, blank ignored, the same query (case
    ignored) moved to the top, at most 8.
  - `SearchViewModel(source, settings)`: `recent: StateFlow<List<String>>`, `rememberSearch(query: String)`, `clearRecent()`.
- The screen, field empty and recent searches there: "Recent searches" (`labelLarge`, `onSurfaceVariant`, as the
  results' labels), two columns of four `GroupRow`s with `ic_search`, newest first down the first column, then the
  second; each column a group (round ends); OK puts its text in the field and searches. "Clear recent searches" is a
  `PillButton` below. Down from the field goes to the first. Nothing shows with no recent searches.
- Strings: `search_hint` becomes "Channels, categories and videos"; `search_recent` "Recent searches";
  `search_clear_recent` "Clear recent searches".

- [ ] **Step 1: Write the failing tests:** `aSearchIsRememberedOnce` ("Minecraft" after "minecraft": one, on top),
  `theNinthPushesOutTheOldest`, `aBlankSearchIsNotRemembered`, `aSearchKeepsItsCommas` ("a, “b”" comes back whole),
  `recentSearchesArePerPerson` (two scoped stores); screen: `anEmptyFieldShowsRecentSearches`,
  `aRecentSearchSearchesAgain`, `clearEmptiesThem`, `noRecentSearchesShowsNothing`, `downFromTheFieldReachesTheFirst`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Search: the last eight searches of the person watching, under the empty field"`

### Task 7: Search: three groups, one row each, and Show all

**Files:**
- Create: `feature/search/…/ShowAllTile.kt`; `core/navigation/…/Routes.kt` gains `SearchAllRoute` (Task 8 registers it)
- Modify: `feature/search/…/SearchScreen.kt`, `SearchViewModel.kt`, `SearchEntry.kt`; strings in all 15 languages
- Test: `feature/search/…/SearchScreenTest.kt`, `SearchViewModelTest.kt`

**Interfaces:**
- Consumes: `SearchResults.videos`, `.more` (Task 2), `rememberSearch(query)` (Task 6), `VideoCard`, `ChannelTile`, `CategoryCard`.
- Produces:
  - `@Serializable data class SearchAllRoute(val query: String, val group: SearchGroup)`.
  - `SearchScreen(onChannel, onCategory, onVideo: (Video) -> Unit, onShowAll: (query: String, SearchGroup) -> Unit)`;
    `SearchEntry` opens `VodRoute(video.id, video.channelLogin)` and `SearchAllRoute`.
  - `internal fun <T> shown(items: List<T>, places: Int, more: Boolean): Pair<List<T>, Boolean>` (the items in the row
    and whether Show all follows: the Global Constraints' rule).
- The rows: Channels (7 places, `results-gap` apart), Categories (8, `results-category-column`), Videos (4, the
  grid's columns, `VideoCard` with the channel's name, length and age, no watched bar *(Claude's call, as the mockups)*);
  under the labels "Channels", "Categories", "Videos"; the page scrolls down, the field stays. `ShowAllTile` is a tile
  of the row's own size with `ic_chevron`, "Show all" and the group's name, focused as its row's tiles are. Opening a
  result or a Show all calls `rememberSearch` with the text; `NoResults` when all three groups are empty.
- The opened key (`channel-`, `category-`, `video-<id>`, `all-<group>`) is kept so Back lands on it.
- Strings: `search_videos` "Videos"; `search_show_all` "Show all".

- [ ] **Step 1: Write the failing tests:** `aGroupThatFitsHasNoShowAll` (5 channels, no cursor), `aGroupThatContinuesHasShowAll`
  (3 videos, `Videos` in `more`), `aFullRowKeepsAPlaceForShowAll` (10 channels → 6 and Show all),
  `openingAResultRemembersTheSearch`, `showAllRemembersTheSearchAndOpensTheGroup`, `aVideoOpensItsPlayer`,
  `onlyVideosIsNotNoResults`, `backFromShowAllLandsOnIt`, `rightReachesShowAll`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Search: channels, categories and videos, one row each, and Show all"`

### Task 8: Search: the Show all page

**Files:**
- Create: `feature/search/…/SearchAllScreen.kt`, `SearchAllViewModel.kt`
- Modify: `feature/search/…/SearchEntry.kt`; strings in all 15 languages
- Test: `feature/search/…/SearchAllViewModelTest.kt`, `SearchAllScreenTest.kt`

**Interfaces:**
- Consumes: `SearchAllRoute` (Task 7), `SearchGroupSource` (Task 2), `Pager`, `TileGrid` (Task 3), `CategoryGrid`,
  `CardGrid`, `VideoCard`.
- Produces: `data class SearchAllState(val group: SearchGroup, val channels: Paged<ChannelResult> = Paged.Loading, val categories: Paged<Category> = Paged.Loading, val videos: Paged<Video> = Paged.Loading)`;
  `SearchAllViewModel(saved: SavedStateHandle, source: SearchGroupSource)` with `state: StateFlow<SearchAllState>`, only
  the route's group loading (its `Pager` keyed by login, name or id), `more()`, `retryMore()`, `retry()`,
  `opened(key)`, `lastOpened`. `SearchAllScreen(onChannel, onCategory, onVideo)`.
- The page: no top bar; the title the group's label ("Channels") in `displayMedium` with “query” beside it
  (`search_all_query` "“%1$s”", `titleCount` apart, as Following's count); the grid from `gridTop` under content-top:
  `TileGrid` of `ChannelTile`s, `CategoryGrid`, or `CardGrid` of `VideoCard`s, each keeping loading with its failed
  row. Loading: the grid's placeholders. Empty: `search_no_results`. Failed: the Search page's failure message and Try
  again.
- Strings: `search_all_query` "“%1$s”"; `search_more_failed_channels` "Couldn’t load more channels";
  `search_more_failed_categories` "Couldn’t load more categories"; `search_more_failed_videos` "Couldn’t load more videos".

- [ ] **Step 1: Write the failing tests:** `itAsksItsGroupFromTheStart`, `itKeepsLoadingFromTheGroupsCursor`,
  `repeatsAreDropped`, `anEmptyGroupSaysSo`, `aFailedFirstPageRetries`; screen: `theTitleSaysGroupAndQuery`,
  `channelsShowSevenARow`, `theNextPageLoadsBelow`, `aFailedNextPageOffersTryAgain`, `backLandsOnTheOpenedItem`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Search: Show all, one group on a page of its own that keeps loading"`

### After the tasks

- On the emulator (`XtraTV_API30`, cold boot `-no-snapshot-load`, `svc data enable`), signed in: a channel with a
  schedule (caedrel or hasanabi) and one without (xqc); Videos → Highlights and Most viewed; Clips → Last 24 hours;
  Search "minecraft": the three groups, each Show all, a video opening its player, Back landing on what was opened;
  the recent searches and Clear. Nothing on the Shield without Andrian's OK.
- README's "What it connects to" needs no change (only Twitch).
