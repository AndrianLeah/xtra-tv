# Plan 12 · Following: Follow, every followed channel, their videos

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Follow and unfollow a channel from its page and from the player, and give Following three tabs: Live (as
today), Videos (the followed channels' latest videos) and Channels (everyone followed, offline too, in an order the
person picks).

**Architecture:** `core:twitch` gains `FollowQueries` (the follow state, the follow and unfollow mutations, every
follow, the latest videos of a set of channels) and `FollowToggle`, the button's state machine that the channel page
and the player share. `core:designsystem` gains the `FollowButton` (a round heart and a large pill, in Follow's own
red), the `UnfollowDialog`, and `ChannelTile`, moved out of Search so Following can use it too. `feature:following`
gets the tabs, the Channels grid with its Order panel, and the Videos grid; `feature:channel` and `feature:player`
show the button.

**Tech Stack:** Kotlin, Jetpack Compose with Material 3 Expressive (`MaterialShapes`, `MotionScheme.expressive()`),
Hilt, OkHttp + MockWebServer, kotlinx.serialization, Robolectric.

**Spec:** `docs/superpowers/specs/2026-12-16-complete-design.md`, sections "Shared pieces" and "Plan 12 · Following"
(approved 2026-12-16; Follow's look and the tabs approved with the mockups on 2026-12-17). Mockups: page
"Plan 12 · Following" of `design/xtra-tv.figcraft`, with `FollowButton`, `ChannelTile` and `Icon/Follow` on the
Components page. Step 1's findings on Twitch: `.superpowers/sdd/plan-12-following/progress.md`.

## Before you start (you may be a different Claude account)

- Call `memory_context` on the `memory` MCP server and read `projects/xtra-tv.md` and `plans/xtra-tv-decisions.md`.
  Andrian writes in Italian: answer him in Italian. Code, commits and docs are in English.
- Branch `plan-12-following` (from `main` 6bb6dd511). `main` changes only through a pull request with CI green; push
  only with Andrian's OK.
- Packages: every path below starts with the module's `src/main/kotlin/io/github/andrianleah/xtratv/` (tests:
  `src/test/kotlin/...`), written `…/` here: `core/twitch/…/core/twitch/FollowQueries.kt`.
- The full suite before every commit: `.\gradlew test :app:assembleDebug`.
- Read before writing: `core/twitch/…/GqlClient.kt` (`query`, `persistedQuery`, the `FOLLOWED_LIVE_QUERY` paging loop),
  `PointsQueries.kt` and its test (persisted queries, fixtures in `core/twitch/src/test/resources/gql/`),
  `feature/browse/…/BrowseScreen.kt` (tabs in the title block), `feature/channel/…/ChannelScreen.kt` (`CardGrid`,
  focus on return), `feature/player/…/PlayerControls.kt` and `PlayerScreen.kt` (panels, `UiEvent.Back`),
  `core/designsystem/…/OwnShape.kt` (`MorphShape`), `ButtonGroup.kt`, `GroupRow.kt`, `ConfirmDialog.kt`.

## Global Constraints

- Every GraphQL query sent with the token is a named operation (`query FollowedChannels(...) { ... }`): an anonymous
  one answers `"service error"` on `follows`, `followedLiveUsers` and `followedVideos`.
- Twitch: `FollowButton_FollowUser` hash `800e7346bdf7e5278a3c1d3f21b2b56e2639928f86815677a7126b093b2fdd08`, variables
  `{"input":{"targetID":<channel id>,"disableNotifications":false}}`; `FollowButton_UnfollowUser` hash
  `f7dae976ebf41c755ae2d758546bfd176b4eeb856656098bb40e0a672ca0d880`, variables `{"input":{"targetID":<channel id>}}`.
  Success: no `errors`, and no `data.followUser.error`. `disableNotifications: false` is Twitch's own default when
  following on its site *(Claude's call)*.
- Not `currentUser.followedVideos`: it answers `null` for the TV token. The Videos tab asks
  `users(ids:) { videos(first: 5, sort: TIME) }` for the 30 followed channels most recently live (live ones first),
  newest first across all.
- Follow is hidden when nobody is signed in, on the person's own channel, and while its state is unknown or did not
  load. Unfollow always asks first (`UnfollowDialog`, Cancel first and focused); a retry after a failed unfollow does
  not ask again.
- Follow's colours are its own, not the accent: `xtra.color.follow` #F0284A, `xtra.color.on-follow` #FFFFFF.
- The Order is remembered per person (`SettingScope.Person`), default Last live; the selected tab per screen, as
  Browse's (`SavedStateHandle`).
- Every text in all 15 languages (`values/` and the 14 `values-*` folders) in the same commit (`TranslationsTest`).
  The English is given below; translate it, never copy it.
- Nothing outside `core/designsystem` writes a colour, length, radius or text style (`DesignSystemTest`); a new
  token goes into `docs/design-system.md` and `XtraTheme` together (`TokensTest`).
- No Kotlin warnings; tests first; no AI attribution in commits.
- Following on Andrian's account, or any account, only with his OK: a follow notifies the streamer.

## Review Focus

1. Pressing Follow again while Twitch answers, or quickly twice: one request, and the button does not flip back and
   forth (Task 2 `pressesWhileWorkingAreIgnored`).
2. Twitch refuses, or the network drops, during a follow or an unfollow: "Try again" shows, a press retries, and after
   5 s the button is back to what Twitch has (Task 2 `aRefusedFollowFailsThenGoesBack`, `anExceptionIsAFailure`,
   `aRetryAfterAFailedUnfollowDoesNotAsk`).
3. Signed out, on your own channel, or the state query failing: no Follow anywhere (Task 2 `ownChannelIsHidden`,
   `nobodySignedInIsHidden`, `anUnansweredStatusIsHidden`; Task 5 `noFollowWhenHidden`; Task 6 `noHeartWhenHidden`).
4. Someone who follows more than 100 channels, and channels that never streamed: every page is read; the never-live
   ones are listed, last under Last live (Task 1 `everyPageOfFollowsIsRead`; Task 7 `neverLiveComeLastUnderLastLive`).
5. Unfollowing from a channel page, then Back to Following: the Channels tab no longer lists it, without a loading
   flash (Task 7 `theSelectedTabReloadsQuietlyOnReturn`).

---

### Task 1: Twitch's follows

**Files:**
- Create: `core/model/…/core/model/FollowedChannel.kt`, `core/model/…/core/model/FollowStatus.kt`
- Modify: `core/model/…/core/model/Video.kt` (add `type`)
- Create: `core/twitch/…/core/twitch/FollowQueries.kt`
- Modify: `core/twitch/…/core/twitch/Sources.kt` (three interfaces), `app/…/di/TwitchModule.kt` (bindings)
- Test: `core/twitch/…/core/twitch/FollowQueriesTest.kt`, fixtures `core/twitch/src/test/resources/gql/follow_*.json`

**Interfaces:**
- Produces (core:model):
  - `data class FollowedChannel(val id: String, val login: String, val displayName: String, val avatarUrl: String?, val colorHex: String?, val followedAt: String?, val lastLiveAt: String?, val viewers: Int?)`: `lastLiveAt` is
    `lastBroadcast.startedAt` (null: never streamed); `viewers` is set only while live.
  - `data class FollowStatus(val channelId: String, val own: Boolean, val followed: Boolean)`.
  - `enum class VideoType { Archive, Highlight, Upload }` and `Video(..., val type: VideoType = VideoType.Archive)`
    (last parameter, so today's callers compile).
- Produces (core:twitch, `Sources.kt`):
  - `interface FollowSource { suspend fun followStatus(login: String): FollowStatus?; suspend fun follow(channelId: String): Boolean; suspend fun unfollow(channelId: String): Boolean }`;
    `followStatus` is null when nobody is signed in (`currentUser` null) or no channel has that login.
  - `fun interface FollowedChannelsSource { suspend fun followedChannels(): List<FollowedChannel> }`: every page,
    in Twitch's order.
  - `fun interface FollowedVideosSource { suspend fun latestVideos(channelIds: List<String>, perChannel: Int): List<Video> }`:
    newest first across all channels.
- `class FollowQueries(private val gql: GqlClient) : FollowSource, FollowedChannelsSource, FollowedVideosSource`,
  provided `@Singleton` in `TwitchModule` and bound to the three interfaces.

The queries (plain and named, through `gql.query`):

```
query FollowStatus($login: String!) { currentUser { id } user(login: $login) { id self { follower { followedAt } } } }
query FollowedChannels($cursor: Cursor) { currentUser { follows(first: 100, after: $cursor) { edges { cursor followedAt
  node { id login displayName profileImageURL(width: 150) primaryColorHex lastBroadcast { startedAt } stream { viewersCount } } }
  pageInfo { hasNextPage } } } }
query FollowedVideos($ids: [ID!], $first: Int) { users(ids: $ids) { login displayName videos(first: $first, sort: TIME) {
  edges { node { id title lengthSeconds createdAt viewCount broadcastType previewThumbnailURL(width: 640, height: 360) } } } } }
```

`own` is `currentUser.id == user.id`; `followed` is `self.follower != null`. `broadcastType` `HIGHLIGHT` → Highlight,
`UPLOAD` and `PAST_PREMIERE` → Upload, anything else → Archive. A `followedChannels` answer without `currentUser`
throws `TwitchHttpException(200, …)`, as `followedLive` does. `latestVideos` with no ids asks nothing and answers empty.

- [ ] **Step 1: Write the failing tests** (MockWebServer, `GqlClient(OkHttpClient(), FakeTokens(), deviceId = …, endpoint = server.url("/gql"))`):
  `theStatusSaysFollowed` (variables `{"login":"lunaplays"}`, operation name present in the query text),
  `theStatusSaysNotFollowed`, `ownChannelIsOwn`, `nobodySignedInHasNoStatus`, `anUnknownChannelHasNoStatus`;
  `followSendsTheInput` (asserts the persisted operation, hash and `{"input":{"targetID":"36029255","disableNotifications":false}}`),
  `aFollowWithAnErrorFails` (`data.followUser.error.code` set), `aFollowWithErrorsFails` (top-level `errors`),
  `unfollowSendsTheInput`; `everyPageOfFollowsIsRead` (two pages, the second asked with the first's last cursor),
  `aChannelThatNeverStreamedHasNoLastLive`, `aLiveChannelHasViewers`; `videosOfEveryTypeNewestFirst` (two channels,
  mixed types, merged by `createdAt` descending, `type` mapped), `noChannelsAskNothing` (no request recorded).
- [ ] **Step 2: Run them.** `.\gradlew :core:twitch:test --tests "*FollowQueriesTest"`. Expected: FAIL (no
  `FollowQueries`).
- [ ] **Step 3: Implement** the models, the interfaces, `FollowQueries` and the bindings.
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Twitch: follow a channel, its state, every follow and their latest videos"`

### Task 2: The follow button's states

**Files:**
- Create: `core/twitch/…/core/twitch/FollowToggle.kt`
- Test: `core/twitch/…/core/twitch/FollowToggleTest.kt`

**Interfaces:**
- Consumes: `FollowSource`, `FollowStatus` (Task 1).
- Produces:
  ```kotlin
  sealed interface FollowState {
      data object Hidden : FollowState
      data class Shown(val channelId: String, val followed: Boolean, val working: Boolean = false, val failed: Boolean = false) : FollowState
  }
  class FollowToggle(source: FollowSource, scope: CoroutineScope, failedForMs: Long = 5_000) {
      val state: StateFlow<FollowState>
      fun load(login: String)
      fun follow()
      fun unfollow()
      fun retry()
  }
  ```
- Behaviour: `load` shows `Hidden` until the status comes, then `Shown(followed)`, or `Hidden` when the status is null,
  `own`, or throws. `follow()` from `Shown(followed = false)` shows `followed = true, working = true` at once, then
  `working = false` on success; on `false` or an exception it shows the old state with `failed = true`, and after
  `failedForMs` `failed = false`. `unfollow()` is the same the other way (the screen asks first). `retry()` while
  failed repeats what failed (the opposite of the shown `followed`) without asking. Calls while `working` or `Hidden`
  do nothing. `CancellationException` is rethrown.

- [ ] **Step 1: Write the failing tests** (`StandardTestDispatcher`, a fake `FollowSource` whose answers the test
  completes): `loadShowsTheState`, `ownChannelIsHidden`, `nobodySignedInIsHidden`, `anUnansweredStatusIsHidden`,
  `followShowsFollowedAtOnce`, `aFollowThatSucceedsStopsWorking`, `aRefusedFollowFailsThenGoesBack` (failed, then after
  5 000 ms of virtual time not failed, `followed = false`), `anExceptionIsAFailure`, `pressesWhileWorkingAreIgnored`
  (one call reaches the source), `aRetryAfterAFailedUnfollowDoesNotAsk` (retry calls `unfollow` again),
  `aRetryCancelsTheWayBack`.
- [ ] **Step 2: Run them.** `.\gradlew :core:twitch:test --tests "*FollowToggleTest"`. Expected: FAIL.
- [ ] **Step 3: Implement `FollowToggle`.**
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "The follow button's states: working, failed, and back after five seconds"`

### Task 3: The Follow button and the unfollow question

**Files:**
- Create: `core/designsystem/…/core/designsystem/FollowButton.kt`, `core/designsystem/src/main/res/drawable/ic_follow.xml`
- Modify: `core/designsystem/…/core/designsystem/XtraTheme.kt`, `docs/design-system.md`, `core/designsystem/src/main/res/values*/strings.xml` (15)
- Test: `core/designsystem/…/core/designsystem/FollowButtonTest.kt` (Robolectric, `@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")`)

**Interfaces:**
- Produces:
  ```kotlin
  enum class FollowButtonSize { Icon, Large }
  @Composable fun FollowButton(followed: Boolean, working: Boolean, failed: Boolean, onClick: () -> Unit,
      modifier: Modifier = Modifier, size: FollowButtonSize = FollowButtonSize.Large)
  @Composable fun UnfollowDialog(channelName: String, onConfirm: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier)
  ```
  `UnfollowDialog` is a `ConfirmDialog` with the texts below.
- Tokens (docs and `XtraTheme` together): `xtra.color.follow` #F0284A ("Follow's own red: the followed heart, not the
  live red"), `xtra.color.on-follow` #FFFFFF ("the heart and the label on it, 4.1:1"), `xtra.opacity.working` 0.38
  ("a Follow button while Twitch answers"), `xtra.space.pills` 16 ("between pills side by side outside a group:
  Watch live and Follow, the tabs and Order").
- Look (mockups "Follow, state by state" and "Pressing the heart"):
  - Not followed: `ic_follow` (the empty heart) on `secondary-container` at rest, `inverse-surface` when focused, as
    `pillContainer`/`pillContent`. Large: the heart and "Follow", `PillButtonSize.Large`'s height and padding; Icon: a
    `control/regular` circle with the heart at `icon/medium`.
  - Followed: `ic_following` (the full heart) in `on-follow` on `follow`. Large: "Following", a pill; Icon: the
    `MaterialShapes.Cookie9Sided` shape. Focused and followed, a `focus-ring` ring in `on-surface` around it.
  - Working: as followed or not, at `xtra.opacity.working`. Failed: `ic_replay`, and "Try again" on Large.
  - A follow from a press: the Icon's shape morphs `Circle` → `SoftBurst` (`motionScheme.defaultSpatialSpec()`) →
    `Cookie9Sided` (`slowSpatialSpec()`), with `OwnShape.kt`'s morph; the heart scales 1 → 1.2 → 1 on the same springs;
    six `ic_following` at `icon/small`, in `follow`, fly 60° apart from the heart's centre to the edge of a
    `shape/burst` circle and fade (`slowEffectsSpec()`). On Large, the same hearts from its heart; the pill only
    changes colour. An unfollow morphs back to `Circle`, no hearts. Nothing moves when the button first shows a state.
  - Content description: "Follow", "Following" or "Try again"; the Icon size shows no text.
- `ic_follow.xml`: Material Icons' `favorite_border`, 24 × 24 like `ic_following.xml`, path
  `M16.5,3c-1.74,0 -3.41,0.81 -4.5,2.09C10.91,3.81 9.24,3 7.5,3 4.42,3 2,5.42 2,8.5c0,3.78 3.4,6.86 8.55,11.54L12,21.35l1.45,-1.32C18.6,15.36 22,12.28 22,8.5 22,5.42 19.58,3 16.5,3zM12.1,18.55l-0.1,0.1 -0.1,-0.1C7.14,14.24 4,11.39 4,8.5 4,6.5 5.5,5 7.5,5c1.54,0 3.04,0.99 3.57,2.36h1.87C13.46,5.99 14.96,5 16.5,5c2,0 3.5,1.5 3.5,3.5 0,2.89 -3.14,5.74 -7.9,10.05z`.
- Texts (`designsystem_` prefix): `follow` "Follow", `following` "Following", `follow_retry` "Try again",
  `unfollow_title` "Unfollow %1$s?", `unfollow_body` "They leave your Following. Following them again later starts
  a new follow date.", `unfollow` "Unfollow". Italian: "Segui", "Seguito", "Riprova", "Non seguire più %1$s?",
  "Esce dai tuoi Seguiti. Se lo segui di nuovo, la data riparte da quel giorno.", "Non seguire più".

- [ ] **Step 1: Write the failing tests.** `FollowButtonTest`: `notFollowedSaysFollow`, `followedSaysFollowing`,
  `failedSaysTryAgain` (text on Large, content description on Icon), `aPressCallsOnClick`, `workingStillTakesFocus`;
  `unfollowAsksWithTheName` (title "Unfollow lunaplays?", Cancel focused, Back calls `onCancel`). `TokensTest` fails
  first on the four new rows of the docs.
- [ ] **Step 2: Run them.** `.\gradlew :core:designsystem:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement** the tokens, the drawable, `FollowButton`, `UnfollowDialog` and the texts in all 15 languages.
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "A Follow button in its own red, with a heart that bursts, and the unfollow question"`

### Task 4: ChannelTile, shared by Search and Following

**Files:**
- Create: `core/designsystem/…/core/designsystem/ChannelTile.kt`
- Modify: `feature/search/…/feature/search/SearchCards.kt` (remove `ChannelResultCard`), `SearchScreen.kt` (use `ChannelTile`)
- Test: `core/designsystem/…/core/designsystem/ChannelTileTest.kt`; Search's existing tests unchanged

**Interfaces:**
- Produces:
  ```kotlin
  @Composable fun ChannelTile(name: String, avatarUrl: String?, colorHex: String?, key: String, status: String, live: Boolean,
      onClick: () -> Unit, modifier: Modifier = Modifier)
  @Composable fun ChannelTileSkeleton(modifier: Modifier = Modifier)
  ```
  `ChannelTile` is `ChannelResultCard`'s body as it is (`size.result` wide, the picture at `picture/large`, focus in the
  channel's tones), with `status` in `live-text` when `live`, else in `on-surface-meta` (mockup component `ChannelTile`;
  Search's "Offline" turns from `outline` to `on-surface-meta`, as the mockup draws it). The tile keeps no test tag of
  its own: callers pass it in `modifier` (Search keeps `channelKey(login)`).
  `ChannelTileSkeleton`: the same box, a `picture/large` circle and two `card/skeleton-line` bars in
  `surface-container-low`, the first across the text's width (`result` − 2 × `result-x`), the second half of it.

- [ ] **Step 1: Write the failing test.** `ChannelTileTest`: `showsNameAndStatus`, `aPressCallsOnClick`, `takesFocus`.
- [ ] **Step 2: Run it.** `.\gradlew :core:designsystem:testDebugUnitTest --tests "*ChannelTileTest"`. Expected: FAIL.
- [ ] **Step 3: Move the card,** point Search at it (`search_live` / `search_offline` as the status).
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS, Search's tests included.
- [ ] **Step 5: Commit.** `git commit -m "Channel tiles in the design system, for Search and Following"`

### Task 5: Follow on the channel page

**Files:**
- Modify: `feature/channel/…/feature/channel/ChannelViewModel.kt`, `ChannelScreen.kt`
- Test: `feature/channel/…/ChannelViewModelTest.kt`, `ChannelScreenTest.kt`

**Interfaces:**
- Consumes: `FollowSource`, `FollowToggle`, `FollowState` (Tasks 1–2); `FollowButton`, `UnfollowDialog` (Task 3).
- `ChannelViewModel` gains `follows: FollowSource` (constructor), `val follow: StateFlow<FollowState>` (a
  `FollowToggle(follows, viewModelScope)` loaded with the login in `init`), and `fun follow()`, `fun unfollow()`,
  `fun retryFollow()`.
- `ChannelContent` gains `follow: FollowState = FollowState.Hidden`, `onFollow: () -> Unit = {}`,
  `onUnfollow: () -> Unit = {}`, `onRetryFollow: () -> Unit = {}`.
- Layout (mockups "Channel — live, Follow focused", "Channel — offline, followed, Following focused"): in the header
  row, after Watch live when live, `FollowButton(size = Large)` while `Shown`, the two `space.pills` apart, at the
  row's end. Watch live keeps the first place and the focus when live. A press: failed → `onRetryFollow`; followed →
  the `UnfollowDialog` with the channel's display name (confirm → `onUnfollow`); else `onFollow`. After the dialog the
  focus is back on the button.

- [ ] **Step 1: Write the failing tests.** View model: `theFollowStateLoadsWithThePage`, `followAndUnfollowReachTheSource`.
  Screen: `followShowsBesideWatchLive` (Watch live still focused first), `noFollowWhenHidden`,
  `pressingFollowingAsksFirst` (Cancel focused; Cancel leaves `onUnfollow` uncalled), `confirmingUnfollows`,
  `aFailedFollowRetriesOnPress`.
- [ ] **Step 2: Run them.** `.\gradlew :feature:channel:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Follow on the channel page, beside Watch live"`

### Task 6: The heart in the player

**Files:**
- Modify: `feature/player/…/feature/player/PlayerViewModel.kt`, `PlayerControls.kt`, `PlayerScreen.kt`, `PlayerUi.kt` (a `Panel.Unfollow`)
- Test: `feature/player/…/PlayerViewModelTest.kt`, `PlayerControlsTest.kt`, `PlayerUiTest.kt` (fakes in `PlayerFakes.kt`)

**Interfaces:**
- Consumes: as Task 5.
- `PlayerViewModel` gains `follows: FollowSource`, `val follow: StateFlow<FollowState>` (loaded with `login`), and
  `follow()`, `unfollow()`, `retryFollow()`.
- `Controls` gains `follow: FollowState = FollowState.Hidden` and `onFollow: () -> Unit = {}`; `ControlsToolbar` and
  `BesideInfoAndButtons`' buttons become `ButtonGroup` followed by `FollowButton(size = Icon)`, `space.group` apart,
  in all three layouts (mockups "Player — Follow focused, not followed" and "… followed: the heart in red"). Live
  only: past broadcasts and clips keep their controls *(Claude's call: the mockups draw the live player)*.
- A press: failed → `retryFollow()`; followed → `Panel.Unfollow`, which shows `UnfollowDialog` over the player
  (Back or Cancel → `UiEvent.Back`; confirm → `unfollow()` then `UiEvent.Back`); else `follow()`.

- [ ] **Step 1: Write the failing tests.** `theFollowStateLoadsForTheStream`; controls: `theHeartFollowsInfo`
  (right of Info, reached with Right), `noHeartWhenHidden`; UI: `pressingTheRedHeartAsksFirst` (`Panel.Unfollow`),
  `backFromTheQuestionClosesIt`.
- [ ] **Step 2: Run them.** `.\gradlew :feature:player:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "The player's controls end with a heart to follow the channel"`

### Task 7: Following's tabs and the Channels tab

**Files:**
- Create: `feature/following/…/feature/following/FollowedOrder.kt` (the setting and the ordering),
  `feature/following/…/feature/following/ChannelsTab.kt` (grid and Order panel)
- Modify: `FollowingViewModel.kt`, `FollowingScreen.kt`, `FollowingEntry.kt`, `feature/following/build.gradle.kts`
  (`:core:settings`), `feature/following/src/main/res/values*/strings.xml` (15)
- Test: `FollowedOrderTest.kt`, `FollowingViewModelTest.kt`, `FollowingScreenTest.kt`

**Interfaces:**
- Consumes: `FollowedChannelsSource`, `FollowedChannel` (Task 1); `ChannelTile`, `ChannelTileSkeleton` (Task 4).
- Produces:
  ```kotlin
  enum class FollowedOrder { LastLive, Name, FollowedSince }
  val FollowedOrderSetting: ChoiceSetting<FollowedOrder>  // enumChoice("following_order", R.string.following_order, FollowedOrder.LastLive) { it.label }
  fun List<FollowedChannel>.ordered(order: FollowedOrder, collator: Collator): List<FollowedChannel>
  enum class FollowingTab { Live, Videos, Channels }
  sealed interface TabState<out T> { Loading; Ready(items: List<T>); Empty; Unreachable(retryInSec: Int) }
  data class FollowingTabs(val tab: FollowingTab = FollowingTab.Live, val channels: TabState<FollowedChannel> = TabState.Loading,
      val videos: TabState<Video> = TabState.Loading, val order: FollowedOrder = FollowedOrder.LastLive,
      val colors: Map<String, String?> = emptyMap(), val watched: Map<String, Float> = emptyMap())
  ```
  `FollowingViewModel` gains `FollowedChannelsSource` and `SettingsStore` (constructor; Task 8 adds the videos'
  sources: an unused parameter would be a warning), `val tabs: StateFlow<FollowingTabs>`, `fun select(tab: FollowingTab)`,
  `fun choose(order: FollowedOrder)`, `fun retryTab()`, `fun openedChannel(login: String)`. `FollowingTabs` is declared
  whole here; its `videos`, `colors` and `watched` stay at their defaults until Task 8. `FollowingContent` gains
  `tabs: FollowingTabs = FollowingTabs()`, `onTab`, `onOrder`, `onChannel: (String) -> Unit`, `onRetryTab`, all
  defaulting to no-ops, so today's tests compile. The Videos tab shows its loading skeleton until Task 8.
  `FollowedOrder` carries its `@StringRes label` (`following_order_last_live`, `_name`, `_followed`).
- Ordering: Last live: live first by viewers (most first), then by `lastLiveAt` newest first, never-live last by
  name. Name: `collator` (`Collator.getInstance(Locale.getDefault())`, the app's language, `PRIMARY` strength).
  Followed since: `followedAt` newest first, unknown last.
- Loading: a tab's list loads the first time it is selected (at once when the saved tab is one of them), with `Loading`
  first; on failure `Unreachable(10)` and a new try every 10 s while that tab is selected; `retryTab()` tries now.
  `start()` (the screen visible again) also reloads the selected Videos or Channels tab quietly: the list stays until the
  answer replaces it. `colors` maps logins to `colorHex`, for the Videos tab's cards.
- Screen (mockups "Following — Channels tab, first channel focused" and "… Order panel, Last live chosen"): the title
  block as Browse's: the title with the live count (on every tab while some are live), `titleTabs` below it the tabs
  Live · Videos · Channels; on Channels, `space.pills` after the tabs, a `PillButton` with `ic_quality` and the
  order's name, opening a `SidePanel` titled "Order" at the right edge with the three orders as `GroupRow(panel = true)`,
  the chosen one `selected` and focused; a pick chooses and closes it, focus back on the pill; Back closes it. The Live
  tab is today's content one `gridTabs` lower (its messages at `stateTabs`). Channels: `LazyVerticalGrid` of
  `GridCells.FixedSize(size.result)`, `gridColumn` across and `gridRow` down, `top = gridTabs`, `ChannelTile` with
  status "Live · %1$s" (viewers, as Search formats them) or `ageText(lastLiveAt)` (the mockup's "Yesterday" is
  ageText's "1 day ago", as everywhere else in the app *(Claude's call)*) or "No broadcasts yet"; tag and focus key
  `channel-<login>`, focus on return to the one opened. Loading: 14 `ChannelTileSkeleton`. Empty: "You don't follow
  anyone yet", body, `ic_following`, a Large "Search" pill to `SearchRoute`. Unreachable: the Live tab's message and
  Try again. A tile opens `ChannelRoute(login)` (`FollowingEntry`).
- Texts (`following_` prefix): `tab_live` "Live", `tab_videos` "Videos", `tab_channels` "Channels", `order` "Order",
  `order_last_live` "Last live", `order_name` "Name", `order_followed` "Followed since", `channel_live` "Live · %1$s",
  `never_live` "No broadcasts yet", `channels_none_title` "You don't follow anyone yet", `channels_none_body` "Follow a
  channel from its page, and it shows here with when it was last live." Italian (the app says "In diretta" for
  live): "In diretta", "Video", "Canali", "Ordine", "Ultima diretta", "Nome", "Seguito da", "In diretta · %1$s",
  "Nessuna trasmissione", "Non segui ancora nessuno", "Segui un canale dalla sua pagina e lo trovi qui, con l'ultima
  volta che è stato in diretta."

- [ ] **Step 1: Write the failing tests.** `FollowedOrderTest`: `lastLivePutsLiveFirstByViewers`,
  `neverLiveComeLastUnderLastLive`, `nameIgnoresCase`, `followedSinceNewestFirst`. View model: `channelsLoadWhenTheirTabOpens`,
  `theOrderComesFromTheSettingAndReorders` (a `MemorySettingsStore`), `aFailedTabTriesAgainAfterTenSeconds`,
  `theSelectedTabReloadsQuietlyOnReturn` (no `Loading` in between), `theTabIsSaved`. Screen: `threeTabsUnderTheTitle`,
  `theOrderPanelOpensOnTheChosenOrder`, `pickingAnOrderClosesThePanel`, `backClosesThePanel`,
  `aTileOpensItsChannel`, `theOpenedTileHasTheFocusOnReturn`, `nobodyFollowedOffersSearch`.
- [ ] **Step 2: Run them.** `.\gradlew :feature:following:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement**, texts in all 15 languages.
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Following gets tabs, and every followed channel in the order you pick"`

### Task 8: The Videos tab

**Files:**
- Create: `feature/following/…/feature/following/VideosTab.kt`
- Modify: `FollowingViewModel.kt`, `FollowingScreen.kt`, `FollowingEntry.kt`, `feature/following/build.gradle.kts`
  (`:core:player`), `feature/following/src/main/res/values*/strings.xml` (15)
- Test: `FollowingViewModelTest.kt`, `FollowingScreenTest.kt`

**Interfaces:**
- Consumes: `FollowedVideosSource`, `Video.type` (Task 1); the channels list, `FollowingTabs` (Task 7).
- `FollowingViewModel` gains `FollowedVideosSource` and `ResumePositions` (constructor) and `fun openedVideo(id: String)`;
  `FollowingContent` gains `onVideo: (Video) -> Unit = {}`.
- Produces: `fun recentlyLive(channels: List<FollowedChannel>, count: Int = 30): List<String>` (ids: live first, then by
  `lastLiveAt` newest first; never-live left out). The tab asks `latestVideos(recentlyLive(channels), perChannel = 5)`,
  after the channels when they are not loaded yet; no ids → `Empty`. `watched` from `ResumePositions`, as the channel page.
- Screen (mockup "Following — Videos tab, first video focused"): the channel page's 4-column grid of `VideoCard`
  (`cardWidth`, `gridColumn`, `videoRow`, `top = gridTabs`), `brandHex` from `tabs.colors`, meta "%1$s · %2$s views"
  (channel, views), or "%1$s · %2$s · %3$s views" with "Highlight" or "Upload" in the middle; age and length as on the
  channel page. Tag and focus key `video-<id>`. Loading: `StreamGridSkeleton(top = gridTabs)`. Empty: "No videos yet",
  body, `ic_video`, focus stays on the tabs. Unreachable: as Task 7. A card opens `VodRoute(id, channelLogin)`.
- Texts: `video_meta` "%1$s · %2$s views", `video_meta_type` "%1$s · %2$s · %3$s views", `video_highlight`
  "Highlight", `video_upload` "Upload", `videos_none_title` "No videos yet", `videos_none_body` "The channels you
  follow have no past broadcasts, highlights or uploads." Italian: "%1$s · %2$s visualizzazioni", "%1$s · %2$s ·
  %3$s visualizzazioni", "Highlight", "Caricamento", "Ancora nessun video", "I canali che segui non hanno trasmissioni
  passate, highlight o caricamenti."

- [ ] **Step 1: Write the failing tests.** `recentlyLiveTakesLiveFirstThenTheNewest`, `recentlyLiveLeavesOutTheNeverLive`,
  `recentlyLiveStopsAtThirty`; view model: `videosAskTheThirtyMostRecentlyLive`, `noChannelsMeansNoVideos`;
  screen: `aHighlightSaysSo`, `aCardOpensTheVideo`, `noVideosKeepsFocusOnTheTabs`.
- [ ] **Step 2: Run them.** `.\gradlew :feature:following:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Implement**, texts in all 15 languages.
- [ ] **Step 4: Run them, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Following → Videos: the latest videos of the channels you follow"`

### Task 9: On the emulator, with Twitch

- [ ] **Step 1: Install** a clean dev build on the emulator (`.\gradlew :app:installDebug`; the one there still has
  step 1's probe). The dev build must be signed in; signing in is Andrian's: ask him if it is not.
- [ ] **Step 2: Check the three queries' answers** against Twitch: Following → Channels and Videos load (or show
  their empty states on an account that follows nobody), the channel page shows Follow, the player shows the heart.
  A query that Twitch answers differently from the fixtures: fix the fixture and the code, with a test.
- [ ] **Step 3: With Andrian's OK only,** follow one channel he names from its page, watch the heart burst, see it in
  Channels and its videos in Videos, unfollow it from the player, and see it leave Channels on return.
- [ ] **Step 4: Screenshots** of each screen beside the mockups of "Plan 12 · Following"; show Andrian; fix what
  differs.

### Task 10: Close the plan

- [ ] **Step 1: Docs.** The spec's Plan 12 marked done with the date; the README's feature list (if it lists
  features) gains Follow and Following's tabs; `.superpowers/sdd/plan-12-following/progress.md` closed.
- [ ] **Step 2: One fresh review of the whole branch** (superpowers:requesting-code-review); fix what it finds.
- [ ] **Step 3: Push and open the pull request,** after Andrian's OK to push: the visible changes by screen, the
  mockup page, the spec. CI green.
- [ ] **Step 4: Release 0.6** after the merge and Andrian's OK: notes as `RELEASING.md` says, tag `v0.6.0`.
- [ ] **Step 5: Memory.** `projects/xtra-tv.md`: Plan 12 done, next Plan 13.
