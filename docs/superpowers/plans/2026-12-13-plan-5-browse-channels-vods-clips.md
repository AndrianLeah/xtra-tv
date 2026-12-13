# Plan 5: Browse, Channel Pages, VODs and Clips Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Browse page (popular live streams, top categories), channel pages (live status, past broadcasts, clips), a VOD player with seeking, resume and chat replayed beside the video, and a clip player.

**Architecture:** `core:twitch` gains the sources (plain GraphQL queries, all checked anonymously against Twitch on 2026-12-13) and the VOD/clip playback URLs. `core:chat` replays a VOD's comments as `ChatEvent`s timed by the playhead, so the existing `ChatSession`, emotes and chat options draw them unchanged. `core:player` plays VODs and clips (seekable, no splicer: VOD playlists carry no ad markers). New `feature:browse` and `feature:channel`; the VOD and clip players live in `feature:player`, which owns playback and the chat panel.

**Tech Stack:** as Plans 1–4 (Kotlin 2.4, Compose, Hilt, Media3 1.11, Coil 3, DataStore).

**Spec:** `docs/superpowers/specs/2026-12-12-xtra-tv-design.md` (Goals: Browse; Channel pages, past broadcasts and clips, VOD chat replay beside by default). Mockups: `design/xtra-tv.figcraft`, page Screens — `Browse — live channels`, `Browse — categories`, `Channel — live, videos`, `Channel — offline, video focused`, `Channel — clips`, `VOD — chat replay beside (default), controls shown/hidden`, `VOD — chat hidden: controls, seek bar focused / seeking / paused`, `VOD — resume prompt`, `VOD — ended`, `Clip — playing, controls / hidden`, `Clip — ended`; loading and error states on page States.

**Not in Plan 5:** signing, the GitHub repository, the updater (Plan 6); highlights and uploads (only past broadcasts, `type: ARCHIVE`); chat replay for clips.

## Global Constraints

- Andrian's direction: a minimal app that works, performance first; measure on the Shield anything that touches playback or chat (`top`, `dumpsys meminfo`, screencap; never `uiautomator` on the Shield; ask before every Shield step).
- Grids, never sideways carousels; OLED black; colour only around focus; mockup px → dp/sp = px/2.
- Every string in English `values/` and Italian `values-it/`, in the module that uses it.
- Dependencies point down only; features never depend on each other (the build fails otherwise); shared routes in `core:navigation`.
- Never show an ad; never Twitch's logo; hand-written fixtures where a captured one would carry Andrian's account.
- Test-first; the whole suite green before every commit.

## Review Focus

1. Seeking backwards in a VOD → the replayed chat clears and continues from the new point, with no lines from before or duplicates. Test: Task 3 `seekingBackRestartsTheReplay`.
2. A comment with emotes after an emoji → emote ranges counted in code points, like live chat. Test: Task 3 `fragmentsBecomeCodePointRanges`.
3. A saved position under one minute or in the last 5 % → no resume prompt, the VOD starts from the beginning. Test: Task 4 `resumeOnlyInTheMiddle`.
4. A subscriber-only VOD → "Only subscribers can watch this video", not a crash or a black player. Test: Task 2 `forbiddenVodIsSubscribersOnly`.
5. A channel with no past broadcasts or no clips → a calm empty state on that tab, the other tab still works. Test: Task 6 `emptyTabIsNotAnError`.
6. A VOD still being recorded (the channel is live: its playlist has no `#EXT-X-ENDLIST`) → it plays from the start and can be sought. Check: Task 9 on the Shield.

---

### Task 1: Browse, channel, videos and clips sources

**Files:**
- Modify: `core/model` (create `Video.kt`, `Clip.kt`, `ChannelPage.kt`), `core/twitch/.../Sources.kt`, `GqlClient.kt`; fixtures `gql/popular_live.json`, `top_categories.json`, `channel_live.json`, `channel_offline.json`, `videos.json`, `videos_empty.json`, `clips.json` (captured from public channels, as Plan 3's)
- Test: `core/twitch/.../GqlClientTest.kt`

**Interfaces:**
- Produces:
  - `data class Video(val id: String, val title: String, val lengthSeconds: Int, val createdAt: String?, val views: Int, val previewUrl: String?, val channelLogin: String, val channelName: String)`
  - `data class Clip(val slug: String, val title: String, val durationSeconds: Int, val views: Int, val clipper: String?, val thumbnailUrl: String?, val createdAt: String?, val channelLogin: String, val channelName: String)`
  - `data class ChannelPage(val id: String, val login: String, val displayName: String, val avatarUrl: String?, val colorHex: String?, val followers: Int, val description: String?, val live: LiveStream?)`
  - `enum class ClipPeriod { LastWeek, LastMonth, AllTime }` (GraphQL `LAST_WEEK`, `LAST_MONTH`, `ALL_TIME`, sort `VIEWS_DESC`)
  - fun interfaces: `PopularLiveSource.popularLive(): List<LiveStream>` (`streams(first: 40)`, most viewers first), `TopCategoriesSource.topCategories(): List<Category>` (`games(first: 60)`), `ChannelSource.channel(login): ChannelPage?`, `VideosSource.videos(login): List<Video>` (`videos(first: 40, type: ARCHIVE, sort: TIME)`), `ClipsSource.clips(login, period): List<Clip>` (`clips(first: 40, criteria: {period, sort: VIEWS_DESC})`); all implemented by `GqlClient`, plain queries, with auth.

- [ ] **Step 1: Write the failing tests:** `popularLiveMapsAndKeepsOrder`, `topCategoriesMapBoxArtAndViewers`, `channelLiveHasItsStream` / `channelOfflineHasNoStream`, `unknownChannelIsNull`, `videosMapLengthAndViews`, `noVideosIsEmpty`, `clipsSendThePeriod` (the request body holds `LAST_MONTH` for `ClipPeriod.LastMonth`).
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test` — Expected: FAIL.
- [ ] **Step 3: Implement** the interfaces; bind each source in `app/.../di/TwitchModule.kt`.
- [ ] **Step 4: Run them.** Same — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add Browse, channel, videos and clips queries"`

### Task 2: VOD and clip playback

**Files:**
- Modify: `core/twitch/.../GqlClient.kt` (`vodPlaybackToken(videoId)`: the existing persisted `PlaybackAccessToken` with `isLive: false, isVod: true, vodID`, answer under `videoPlaybackAccessToken`), `UsherUrls.kt` (`vod(videoId, token, random, supportedCodecs)` → `https://usher.ttvnw.net/vod/<id>.m3u8` with `allow_source`, `p`, `sig`, `token`, `supported_codecs`); Create: `VodSource.kt`, `ClipPlayback.kt`; fixtures `vod_token.json`, `vod_token_forbidden.json`, `clip_playback.json`
- Test: `core/twitch/.../VodSourceTest.kt`, `ClipPlaybackTest.kt`

**Interfaces:**
- Produces: `sealed interface VodResult { data class Ready(val url: String); data object SubscribersOnly; data class Failed(val error: Throwable) }`; `class VodSource(gql, http, codecs) { suspend fun resolve(videoId: String): VodResult }`; `fun interface ClipPlaybackSource { suspend fun clipUrl(slug: String): String? }` — the best `videoQualities` entry's `sourceURL` with `sig` and `token` query parameters from `playbackAccessToken(params: {platform: "web", playerType: "site"})`.

- [ ] **Step 1: Write the failing tests:** `vodUrlCarriesTokenAndCodecs` (`supported_codecs=h265,h264`), `forbiddenVodIsSubscribersOnly` (Review Focus 4: a token whose value says `"authorization":{"forbidden":true}` → `SubscribersOnly`), `clipUrlIsTheBestQualitySigned` (1080 picked from 1080/720/480; `sig` and `token` on the URL).
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test` — Expected: FAIL.
- [ ] **Step 3: Implement**; bind `VodSource` (with `supportedCodecs(deviceDecoders())`) and `ClipPlaybackSource` in `TwitchModule`.
- [ ] **Step 4: Run them.** Same — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Resolve VOD and clip playback"`

### Task 3: VOD chat replay

**Files:**
- Modify: `core/twitch/.../Sources.kt` + `GqlClient.kt` (`VodCommentsSource.comments(videoId, offsetSeconds): List<VodComment>`, plain query `video(id) { comments(contentOffsetSeconds: X) { edges { node { id contentOffsetSeconds createdAt commenter { login displayName } message { fragments { text emote { emoteID } } userBadges { setID version } userColor } } } } }`); fixture `vod_comments.json` (captured, public channel)
- Create: `core/chat/.../ReplayChatSource.kt`
- Test: `core/twitch/.../GqlClientTest.kt`, `core/chat/.../ReplayChatSourceTest.kt`

**Interfaces:**
- Produces: `data class VodComment(val id: String, val offsetSeconds: Int, val createdAt: String?, val login: String, val displayName: String, val color: String?, val badges: List<Pair<String, String>>, val fragments: List<Pair<String, String?>>)` (text, emote id); `fun VodComment.toMessage(): ChatEvent.Message` (fragment texts joined; each emote fragment a `TwitchEmoteRange` counted in code points; `sentAt` from `createdAt`); `class ReplayChatSource(videoId: String, comments: VodCommentsSource, position: () -> Long /* ms */, tickMs: Long = 500) : ChatEventSource` — every tick, emits the comments whose offset the playhead has passed; fetches the next page from the last comment's offset when it runs out; when the playhead moves back (or forward past what is loaded by more than 30 s), emits `ChatEvent.Cleared` and fetches from the new position.

- [ ] **Step 1: Write the failing tests:** `GqlClientTest.vodCommentsMapFragments`; `ReplayChatSourceTest.emitsCommentsAsThePlayheadPassesThem` (comments at 5, 10, 20 s; playhead 12 s → the first two only); `seekingBackRestartsTheReplay` (Review Focus 1: playhead 20 s then 3 s → `Cleared`, then nothing until 5 s, no duplicates); `fragmentsBecomeCodePointRanges` (Review Focus 2: "😀 Kappa" with Kappa as an emote fragment → range 2–6).
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test :core:chat:test` — Expected: FAIL.
- [ ] **Step 3: Implement**; the source runs on `Dispatchers.Default` and only reads `position()`.
- [ ] **Step 4: Run them.** Same — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Replay a VOD's chat in step with the video"`

### Task 4: Playing VODs and clips, and where you left off

**Files:**
- Modify: `core/player/.../LiveStreamPlayer.kt` + `LivePlayer.kt` (`playVod(url: String, startMs: Long)`, `playClip(url: String)`, `positionMs(): Long`, `durationMs(): Long`, `seekBy(deltaMs: Long)`, `togglePause()`, `paused: StateFlow<Boolean>`; no splicer for either)
- Create: `core/player/.../ResumePositions.kt` (`interface ResumePositions { suspend fun get(videoId): Long?; suspend fun set(videoId, ms: Long, durationMs: Long) }`, `fun shouldResume(savedMs: Long?, durationMs: Long): Boolean`), `app/.../di/PlayerModule.kt` binding a DataStore implementation on its own file `vod_positions` (`settingsDataStore` from `core:settings`), keeping the 100 most recent
- Test: `core/player/.../LivePlayerTest.kt`, `ResumePositionsTest.kt`

- [ ] **Step 1: Write the failing tests:** `vodPlaysWithoutTheSplicer` (no `SplicingParserFactory` used), `seekByStaysInsideTheVideo` (clamped to 0 and duration), `resumeOnlyInTheMiddle` (Review Focus 3: 30 s → false; 50 % → true; 97 % → false), `oldestPositionsAreForgotten` (101st entry drops the oldest).
- [ ] **Step 2: Run them.** `./gradlew :core:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them.** Same — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Play VODs and clips, and remember where a VOD was left"`

### Task 5: Browse

**Files:**
- Move: `CategoryCard` from `feature/search/.../SearchCards.kt` to `core/designsystem/.../CategoryCard.kt` (public; Search uses it from there); Create: `core/designsystem/.../CategoryGrid.kt` (8 columns of 180×240 cards, 32 px apart, first focused)
- Create: `feature/browse/` (`BrowseViewModel`, `BrowseScreen`, `BrowseEntry` top item order 1, icon `ic_browse` (new vector in `core:designsystem`, a grid of four squares), strings Browse / Esplora, Live / In diretta, Categories / Categorie); `core/navigation` `BrowseRoute`
- Modify: `SearchEntry` order 2, `SettingsEntry` order 3; `settings.gradle.kts`, `app/build.gradle.kts`
- Test: `feature/browse/src/test/.../BrowseViewModelTest.kt`, `BrowseScreenTest.kt`

- [ ] **Step 1: Write the failing tests:** `loadsBothTabsOnce` (each source asked once, tabs switch without reloading), `liveTabFocusesTheFirstCard`, `categoriesTabShowsTheGrid`, `cannotReachTwitchOffersRetry`.
- [ ] **Step 2: Run them.** `./gradlew :feature:browse:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** from mockups `Browse — live channels` and `Browse — categories`: title "Browse" (64) at 116,84, top bar at the right, tab chips (as the channel page's `Tabs`: pill 84 tall at 116,256, chips 68 tall, radius 34) switched with OK, the stream grid (`StreamGrid`) or `CategoryGrid` below at y 372; a stream opens `PlayerRoute`, a category `CategoryRoute`.
- [ ] **Step 4: Run them.** Same, plus `:feature:search:testDebugUnitTest` and `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add Browse with popular live streams and top categories"`

### Task 6: Channel pages

**Files:**
- Create: `core/designsystem/.../VideoCard.kt` (398×299, radius 38, 16:9 preview with a duration badge bottom-right and age bottom-left, title SemiBold 22, meta 20), `feature/channel/` (`ChannelViewModel`, `ChannelScreen`, `ChannelEntry` registering `ChannelRoute`, strings); `core/navigation` `ChannelRoute(login)`, `VodRoute(videoId, login)`, `ClipRoute(slug, login)`
- Modify: `feature/search/.../SearchEntry.kt` (a channel result opens `ChannelRoute`), `feature/player/.../PlayerPanels.kt` (Info panel gets a "Channel" pill button opening `ChannelRoute`)
- Test: `feature/channel/src/test/.../ChannelViewModelTest.kt`, `ChannelScreenTest.kt`

- [ ] **Step 1: Write the failing tests:** `liveChannelFocusesWatchLive`, `offlineChannelFocusesTheFirstVideo`, `clipsLoadOnFirstVisitAndFollowThePeriod` (period chip → `clips(login, LastMonth)`), `emptyTabIsNotAnError` (Review Focus 5: no videos → "No past broadcasts yet" on Videos, Clips still loads), `unknownChannelSaysSo`.
- [ ] **Step 2: Run them.** `./gradlew :feature:channel:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** from mockup `Channel — live, videos`: avatar 120 (radius 40) at 116,84; name (64) at 268,80; LIVE badge at 597,100 and "category · viewers" (24) at 682,103 when live; followers (26) at 268,166; description (24, one line) at 268,204; "Watch live" button 210×76 at 1594,106 (focused when live); tabs at 116,256 ("Videos", "Clips"); grid of `VideoCard`s at 116,372, 4 columns 430 apart, rows 339 apart; Clips adds the period chips at the right of the tabs row. A video opens `VodRoute`, a clip `ClipRoute`.
- [ ] **Step 4: Run them.** Same, plus `:feature:search:testDebugUnitTest :feature:player:testDebugUnitTest :app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add channel pages with past broadcasts and clips"`

### Task 7: The VOD player

**Files:**
- Create in `feature/player/.../vod/`: `VodViewModel.kt`, `VodScreen.kt`, `SeekBar.kt`, `SeekPreview.kt` (storyboard thumbnails from `video(id) { seekPreviewsURL }`: a JSON list of sprite sheets with `cols`, `rows`, `interval`, `width`, `height`, `images`), `ResumePrompt.kt`; register `VodRoute` in `PlayerEntry`; strings
- Test: `feature/player/src/test/.../vod/VodViewModelTest.kt`, `SeekPreviewTest.kt`

**Interfaces:**
- Consumes: Tasks 2–4; `ChannelSource` (Task 1) for the channel's id, which `ChatSession.open(login, channelId)` needs for its emote sets and badges; `ChatSession` with `ReplayChatSource`; `ChatPanel`, `ChatStyle`, `ChatSettings` (the VOD draws chat exactly like live, beside by default).

- [ ] **Step 1: Write the failing tests:** `opensAtTheSavedPositionAfterAsking` (saved 1:12:40 of 4:12:08 → `ResumePrompt` state; Resume → `playVod(url, 4_360_000)`; Start over → 0), `savesThePositionWhenLeaving`, `subscribersOnlyShowsTheMessage`, `SeekPreviewTest.frameForASecond` (interval 10, 5×5 sheets: second 260 → sheet 1, column 1, row 0).
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** from the VOD mockups: chat replay beside by default (`videoFrame` as live, 1440×810 under a "Past broadcast" badge and title in the top bar); controls on OK: avatar, name and "Past broadcast · 2 days ago · 18K views" in the bottom bar; seek bar 1130 wide at 150,940 with elapsed at 56,944 and total at 1290,944; pill ⏯ · Chat · quality · Info. Left/Right while the seek bar has focus move 10 s per press (30 s after a press held for one second), show the target time above the bar and the storyboard frame over it, and seek when released; OK plays/pauses. The resume prompt (mockup `VOD — resume prompt`) when `shouldResume`; the ended frame with "Replay" and "Back". The chat replay reads the player's position.
- [ ] **Step 4: Run them.** Same, plus `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the VOD player with seeking, resume and chat replay"`

### Task 8: The clip player

**Files:**
- Create in `feature/player/.../clip/`: `ClipViewModel.kt`, `ClipScreen.kt`; register `ClipRoute` in `PlayerEntry`; strings
- Test: `feature/player/src/test/.../clip/ClipViewModelTest.kt`

- [ ] **Step 1: Write the failing tests:** `playsTheSignedUrl`, `endedOffersReplay` (Replay → `playClip` again from 0), `missingClipSaysSo`.
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** from mockups `Clip — playing, controls` and `Clip — ended`: full-screen video; on OK: avatar, channel, clip title, "Clip · clipped by <name> · views · age", seek bar as the VOD's, pill ⏯ · quality · Info; no chat.
- [ ] **Step 4: Run them.** Same, plus the full suite and `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the clip player"`

### Task 9: On the emulator, then on the Shield

**Files:** none (results in the ledger; screenshots in the scratchpad only).

- [ ] **Step 1: Full suite and `:app:assembleDebug`.** Expected: every test passes.
- [ ] **Step 2: Emulator `XtraTV_API30`** (launch with `am start`): Browse both tabs; a category from Browse; Search → channel page live and offline; Videos and Clips with each period; a VOD: chat replay beside, seek forward and back (chat restarts), leave and reopen (resume prompt), play to the end; a clip to the end, Replay. Expected: each works; fix failures test-first.
- [ ] **Step 3: Shield, after asking Andrian**: the same by remote (screencap only); a VOD of a channel that is live now (Review Focus 6); `top` and `dumpsys meminfo` for 5 minutes of a VOD with chat replay. Expected: smooth, memory levels off, CPU like live chat.
- [ ] **Step 4: Commit fixes** (one per fix, each with its failing test) and write the ledger's Task 9 line.
