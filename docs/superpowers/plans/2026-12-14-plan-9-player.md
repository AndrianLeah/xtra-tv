# Plan 9: in the player — zapping, channel points, polls and predictions, even volume

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** In the live player: arrows that move to the previous/next stream of the list it was opened from; channel points that accrue and claim themselves; the channel's polls and predictions as cards in the chat; streams at a similar loudness.

**Architecture:** A new JVM module `core:watch` holds Twitch's live-event side ported from the original Xtra (`master`): the Hermes socket client, the minute-watched reporter with its clock, and the poll / prediction / points message parsers. `core:twitch` gains the persisted queries they need. `feature:player` runs a `WatchSession` per live playback (like Plan 7's `LiveTimeline`) and draws the arrows, the chip and the cards. `core:navigation` carries the zapping snapshot in `PlayerRoute` and the "last watched" result back to the lists. `core:player` attaches Android's `DynamicsProcessing` to the player's audio session.

**Tech Stack:** Kotlin 2.4.10, AGP 9.3.1, Gradle 9.6.0, JDK 21, OkHttp 5.4 (+ MockWebServer, WebSocket), kotlinx.serialization, Media3 1.11.1, `android.media.audiofx.DynamicsProcessing` (API 28+), Hilt 2.61, Compose + Robolectric 4.18.1.

**Spec:** `docs/superpowers/specs/2026-12-14-plan-9-player-design.md` (approved by Andrian on 2026-12-14). The original Xtra to port from: git branch `master`, paths under `app/src/main/java/com/github/andreyasadchy/xtra/` (`util/chat/HermesWebSocket.kt`, `util/chat/PubSubUtils.kt`, `util/chat/GqlPredictionParser.kt`, `util/watch/WatchCreditScheduler.kt`, `util/watch/WatchCreditTelemetry.kt`, `repository/PlayerRepository.kt` ~1050–1330, `repository/GraphQLRepository.kt` 2188–2247 and 2400–2417, `ui/chat/ChatViewModel.kt` 6240–6400); read with `git show master:<path>`.

## Before you start (you may be a different Claude account)

- Call `memory_context` on the `memory` MCP server and read `projects/xtra-tv.md` ("Handoff: where things stand", "Plan 8 done"). Andrian writes in Italian: answer him in Italian. Code, commits and docs are in English.
- Repo `F:\Progetti\xtra-tv`, branch `main`, worked on directly as Plans 1–8 were. Remote `origin` = `github.com/AndrianLeah/xtra-tv`; push only with his OK, only `main` and release tags; `gh` needs `--repo AndrianLeah/xtra-tv`.
- Shell (Git Bash): `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.10002-hotspot"`; Android SDK `F:\Android\Sdk`; ADB `C:/Users/Andrian/AppData/Local/Microsoft/WinGet/Packages/Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe/platform-tools/adb.exe` with `export MSYS_NO_PATHCONV=1` and `F:/…` paths.
- The full suite (before every commit; redirect to a file, read the tail; from Task 2 add `:core:watch:test`):
  `./gradlew :core:twitch:test :core:adblock:testDebugUnitTest :core:player:testDebugUnitTest :core:designsystem:testDebugUnitTest :core:chat:test :core:settings:testDebugUnitTest :core:update:testDebugUnitTest :core:accounts:testDebugUnitTest :feature:signin:testDebugUnitTest :feature:following:testDebugUnitTest :feature:player:testDebugUnitTest :feature:search:testDebugUnitTest :feature:settings:testDebugUnitTest :feature:browse:testDebugUnitTest :feature:channel:testDebugUnitTest :feature:update:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --console=plain` (404 tests at the start).
- Ledger: the executing skill's `sdd-workspace` script on this plan → `.superpowers/sdd/2026-12-14-plan-9-player/`.

## Global Constraints

- Zapping only on purpose: Left/Right with the controls hidden keep showing the controls; a stream changes only when an arrow is pressed (OK). Arrows show only when the list has a stream before / after; each shows that stream's picture and name.
- Lists that zap: Following, Browse → Live, a category's streams. A channel page opens with no list. The snapshot is the list as it was when the stream was opened (login, display name, avatar URL), plus the opened login.
- A zap replaces the player screen; Back returns to the list with the focus on the card of the stream being watched. The "stream ended" and "couldn't open this stream" screens show the arrows too. A neighbour found offline when reached by an arrow is skipped to the next one in the same direction.
- Channel points, for the person watching (Plan 8's current person: their token, their `twitchId`), only while the player screen is shown and a live stream of the channel plays (live or behind on its recording, Plan 7): one `minute-watched` event per 60 000 ms of actively playing time (not paused, not buffering), the first after a random 0–59 s offset per session; the bonus claimed when Hermes offers it, plus a fallback check every 60 000 ms through ChannelPointsContext; claims de-duplicated (last 64 ids), claims for another channel or user ignored; no claim retries beyond the fallback check.
- Twitch facts to port verbatim (from `master`):
  - Hermes: `wss://hermes.twitch.tv/v1?clientId=<client id>`; frames `{"id":<21 hex>,"type":"authenticate","authenticate":{"token":<raw token>},"timestamp":<ISO-8601>}` and `{"type":"subscribe","id":<21 hex>,"subscribe":{"id":<21 hex>,"type":"pubsub","pubsub":{"topic":<topic>}},"timestamp":…}`; received `welcome` (`welcome.keepaliveSec`), `notification` (`notification.subscription.id`, `notification.pubsub` is a JSON string), `keepalive`, `authenticateResponse` (`result` "ok"), `authenticated`, `subscribeResponse`, `reconnect`; timeout 15 000 ms until `welcome`, then `keepaliveSec × 1000`; on timeout or `reconnect`, reconnect after 1 s (60 s after HTTP 429), stop after 20 failed attempts in a row; de-duplicate frames by `id` (last 200); private topics only after authentication is accepted.
  - Topics: `polls.<channelId>`, `predictions-channel-v1.<channelId>` (only while the chat is shown), `community-points-user-v1.<userId>` (private).
  - `ChannelPointsContext`: hash `7fe050e3761eb2cf258d70ee1a21cbd76fa8cf3d7e7b12fc437e7029d446b5e3`, variables `{"channelLogin":<login>,"includeGoalTypes":["CREATOR","BOOST"]}`, claim id at `data.community.channel.self.communityPoints.availableClaim.id`.
  - `ClaimCommunityPoints`: hash `46aaeebe02c99afdf4fc97c7c0cba964124bf6b0af229395f1f6d1feed05b3d0`, variables `{"input":{"channelID":<channelId>,"claimID":<claimId>}}`; success = no `errors` and `data.claimCommunityPoints` present.
  - `ChannelPointsPredictionContext`: hash `beb846598256b75bd7c1fe54a80431335996153e358ca9c7837ce7bb83d7d383`, variables `{"count":1,"channelLogin":<login>}`; lists `activePredictionEvents`, `lockedPredictionEvents` under `data.community.channel`.
  - Spade: `GET https://www.twitch.tv/<login>`, regex `(?i)["']?(?:spadeUrl|spade_url|beacon_url)["']?\s*:\s*["'](https?://[^"'\s<>]+)["']` (after unescaping `\/`); if none, the settings script found by `https://(?:static\.twitchcdn\.net|assets\.twitch\.tv)/config/settings[^"'\\\s<>]*\.js(?:\?[^"'\\\s<>]*)?` and the same regex on it; cached per playback session; on a failed POST through the cached URL, discover again and retry once.
  - `minute-watched`: `[{"event":"minute-watched","properties":{"broadcast_id","channel_id","channel","client_time":"yyyy-MM-dd'T'HH:mm:ss.SSS'Z'","game","game_id","hidden":false,"is_live":true,"live":true,"logged_in":true,"location":"channel","minutes_logged":N,"muted":false,"player":"site","seconds_offset":0..59,"user_id"}}]`, sent as `data=<Base64 NO_WRAP>` with `Content-Type: application/x-www-form-urlencoded`; any 2xx is success.
- Client id: Xtra TV's own sign-in (Twitch's TV client, `TwitchClientIds.TV`) for Hermes and every query. The original used the web client with an integrity session; whether Twitch accepts the TV client here is checked in Task 4 before anything is built on it. If Twitch refuses, stop and ask Andrian.
- Polls and predictions are shown only while the chat is shown; read-only (no voting, no betting). On opening with the chat shown (or showing it again), one ChannelPointsPredictionContext query for the running prediction; there is no current-poll query, a poll appears at its next update.
- Even volume on every playback through `DynamicsProcessing` on the player's audio session; no second player or decoder; no extra CPU visible on the Shield. Target: a quiet and a loud stream within 6 LU after levelling, measured in debug builds only; Andrian's ear decides.
- UI copy in English (`values/`) and Italian (`values-it/`), set in the mockups (Task 8) and approved; the points chip reads "+%1$d channel points" / "+%1$d punti canale".
- OLED look; every new UI element drawn in FigCraft and approved by Andrian before UI code.
- Modules: `app` → `feature:*` → `core:*` (core may use core); one job per file; test-first; full suite green before every commit; no AI attribution in commits.
- Devices: emulator `XtraTV_API30` day to day (pick by `emu avd name`; cold boot if streams fail); the Shield (`192.168.1.142:5555`) only after asking Andrian each time; on the Shield `screencap`, `top`, `dumpsys meminfo`, `logcat` only, never `uiautomator`. The account's token never leaves the device and is never logged.

## Review Focus

1. Pausing for a long time, or the screen stopped (Home, another screen on top): no minute is reported for that time (Task 6 `aPausedStreamReportsNoMinutes`, `aStoppedScreenReportsNothing`).
2. The socket drops and comes back: topics and authentication are sent again, and a claim missed meanwhile is caught by the fallback check (Task 3 `aReconnectSubscribesAgain`; Task 6 `theFallbackClaimsWhatTheSocketMissed`).
3. Zapping from the last stream of the list, or to a neighbour that went offline: no arrow past the end, the offline one skipped (Task 7 `theLastStreamHasNoNextArrow`, `anOfflineNeighbourIsSkipped`).
4. A poll or prediction for another channel after a zap, or after the chat was hidden: never shown (Task 6 `cardsBelongToThePlayingChannel`, `hiddenChatShowsNoCards`).
5. Signed out, or a person who must sign in again: no minutes, no claims, no private topic, the player otherwise unchanged (Task 6 `withoutASignInNothingIsReported`).

---

### Task 1: The zapping snapshot and the way back

**Files:**
- Create: `core/navigation/src/main/kotlin/io/github/andrianleah/xtratv/core/navigation/ZapList.kt`
- Modify: `core/navigation/.../Routes.kt` (`PlayerRoute` gains `zap: String? = null`), `core/navigation/build.gradle.kts` if serialization JSON is missing
- Modify: `feature/following/.../FollowingScreen.kt`, `FollowingEntry.kt`; `feature/browse/.../BrowseScreen.kt`, `BrowseEntry.kt`; `feature/search/.../CategoryScreen.kt`, `SearchEntry.kt` (pass the list; read the result)
- Test: `core/navigation/src/test/.../ZapListTest.kt`; the three screens' existing tests gain one case each

**Interfaces:**
- Produces: `@Serializable data class ZapEntry(val login: String, val displayName: String, val avatarUrl: String?)`; `@Serializable data class ZapList(val entries: List<ZapEntry>, val current: String) { fun previous(): ZapEntry?; fun next(): ZapEntry?; fun movedTo(login: String): ZapList; fun encode(): String; companion object { fun decode(text: String?): ZapList?; fun of(streams: List<LiveStream>, opened: String): ZapList } }` (`of` maps `LiveStream.login/displayName/avatarUrl`); `const val LAST_WATCHED = "lastWatched"` (the key the player sets on the previous back stack entry's `SavedStateHandle`).
- Lists: `onOpen` gives the stream and the list (`(LiveStream, List<LiveStream>) -> Unit`); the entries build `PlayerRoute(stream.login, zap = ZapList.of(list, stream.login).encode())`; each list collects `entry.savedStateHandle.getStateFlow<String?>(LAST_WATCHED, null)` and, when set, makes it its `lastOpened` (the card focused on return).

- [ ] **Step 1: Write the failing tests.** `ZapListTest`: `previousAndNextAroundTheCurrent` (A,B,C at B → A, C); `theFirstHasNoPrevious`; `theLastStreamHasNoNextArrow`; `aSingleStreamHasNeither`; `movedToKeepsTheList`; `encodeDecodeRoundTrip`; `aBrokenSnapshotDecodesToNull`. `FollowingScreenTest.openingGivesTheWholeList`, `BrowseScreenTest.openingALiveStreamGivesTheList`, `CategoryScreenTest.openingGivesTheCategoryList`; `FollowingScreenTest.theWatchedStreamHasTheFocusOnReturn` (`lastOpened` from the result).
- [ ] **Step 2: Run them.** `./gradlew :core:navigation:test :feature:following:testDebugUnitTest :feature:browse:testDebugUnitTest :feature:search:testDebugUnitTest` (use `testDebugUnitTest` if `core:navigation` is an Android library). Expected: FAIL.
- [ ] **Step 3: Implement** `ZapList.kt`, the route field, the lists' `onOpen` and the result reading.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Streams opened from a list carry it, and the list focuses the stream watched on return"`

### Task 2: Twitch's points and prediction queries, and the stream's id

**Files:**
- Modify: `core/model/.../LiveStream.kt` (`streamId: String? = null`), `core/twitch/.../GqlClient.kt` (stream id in `CHANNEL_FIELDS`; an `internal suspend fun persistedQuery(operation: String, hash: String, variables: JsonObject, withAuth: Boolean = true): String`), `core/twitch/.../Sources.kt`
- Create: `core/twitch/.../PointsQueries.kt`, `PredictionQueries.kt`; module `core/watch` (JVM library, like `core:twitch`'s build file: `xtratv.jvm.library`, serialization; `api(project(":core:twitch"))`) with `core/watch/.../Prediction.kt`, `Poll.kt`, `PredictionParser.kt`, `PollParser.kt`; add `":core:watch"` to `settings.gradle.kts`
- Modify: `app/.../di/TwitchModule.kt` (provide the sources)
- Test: `core/twitch/src/test/.../PointsQueriesTest.kt`, `PredictionQueriesTest.kt` (MockWebServer, fixtures `gql/points_context.json`, `gql/claim_ok.json`, `gql/claim_error.json`, `gql/prediction_context.json` hand-written in the shapes the Global Constraints give), `StreamInfoTest` case for `streamId`; `core/watch/src/test/.../PredictionParserTest.kt`

**Interfaces:**
- Produces (core:twitch): `interface PointsSource { suspend fun availableClaim(login: String): String?; suspend fun claim(channelId: String, claimId: String): Boolean }`; `fun interface PredictionSource { suspend fun current(login: String): String? }` (the raw JSON of the active or locked prediction event, parsed in `core:watch`).
- Produces (core:watch): `enum class PredictionStatus { Active, Locked, Resolved, Canceled }`; `data class PredictionOutcome(val id: String, val title: String, val points: Long, val users: Int, val color: String?)`; `data class Prediction(val id: String, val channelId: String?, val title: String, val outcomes: List<PredictionOutcome>, val status: PredictionStatus, val locksAtMs: Long?, val winningOutcomeId: String?)`; `enum class PollStatus { Active, Completed, Terminated, Archived }`; `data class PollChoice(val id: String, val title: String, val votes: Long)`; `data class Poll(val id: String, val channelId: String?, val title: String, val choices: List<PollChoice>, val status: PollStatus, val endsAtMs: Long?)`; `object PredictionParser { fun fromHermes(message: String): Prediction?; fun fromGql(event: String): Prediction? }`, `object PollParser { fun fromHermes(message: String): Poll? }` (field paths from `master`'s `PubSubUtils.onPollUpdate`, `onPredictionUpdate` and `GqlPredictionParser`).

- [ ] **Step 1: Write the failing tests.** `PointsQueriesTest`: `theAvailableClaimIsRead`; `noClaimIsNull`; `aClaimSucceeds`; `aClaimWithErrorsFails`; each asserts the request's `operationName`, `sha256Hash` and variables, and `Authorization: OAuth …`. `PredictionQueriesTest.theActiveOrLockedEventIsReturned`, `noneIsNull`. `StreamInfoTest.theStreamIdIsRead`. `PredictionParserTest`: `anActivePredictionFromHermes`, `aLockedOne`, `aResolvedOneHasItsWinner`, `fromTheGqlSnapshot`; `PollParserTest`: `anActivePoll`, `votesFromAnObjectOfChoices`, `aCompletedPoll`, `garbageIsNull`.
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test :core:watch:test` — Expected: FAIL.
- [ ] **Step 3: Implement** the queries, the stream id, the module, the models and parsers, the providers.
- [ ] **Step 4: Run them**, then the full suite (with `:core:watch:test`). Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Twitch's points and prediction queries, the stream's id, and the poll and prediction models"`

### Task 3: The Hermes client

**Files:**
- Create: `core/watch/src/main/kotlin/io/github/andrianleah/xtratv/core/watch/HermesClient.kt`, `HermesEvent.kt`
- Test: `core/watch/src/test/.../HermesClientTest.kt` (MockWebServer with `withWebSocketUpgrade`)

**Interfaces:**
- Produces: `enum class HermesTopic { Polls, Predictions, Points }`; `sealed interface HermesEvent { data class ClaimAvailable(val claimId: String, val channelId: String?, val userId: String?) : HermesEvent; data class PointsEarned(val points: Int, val channelId: String?) : HermesEvent; data class PollUpdate(val poll: Poll) : HermesEvent; data class PredictionUpdate(val prediction: Prediction) : HermesEvent; data object Reconnected : HermesEvent }`; `class HermesClient(http: OkHttpClient, clientId: String, url: String = "wss://hermes.twitch.tv/v1", delay: suspend (Long) -> Unit = ::delay)` with `fun events(channelId: String, userId: String?, token: String?, topics: Set<HermesTopic>): Flow<HermesEvent>` (cold: collecting opens the socket, cancelling closes it; the frames, timings and rules in Global Constraints).

- [ ] **Step 1: Write the failing tests.** `subscribesToTheChannelTopics` (frames carry `polls.<cid>` and `predictions-channel-v1.<cid>`, each with its own id); `authenticatesBeforePrivateTopics` (`community-points-user-v1.<uid>` sent only after `authenticateResponse` "ok"); `aRejectedSignInSendsNoPrivateTopic`; `aClaimIsAnEvent` (a `notification` with `pubsub` `{"type":"claim-available","data":{"claim":{"id":"c1","channel_id":"42","user_id":"7"}}}` → `ClaimAvailable("c1","42","7")`); `pollsAndPredictionsAreParsed`; `duplicateFramesAreDropped`; `aReconnectSubscribesAgain` (server sends `reconnect`: a new socket, `Reconnected`, the topics again); `silenceReconnects` (no frame for `keepaliveSec`); `noTopicNoPrivateWithoutAToken`; `theTokenIsNeverInTheUrl`.
- [ ] **Step 2: Run them.** `./gradlew :core:watch:test --tests '*HermesClientTest*'` — Expected: FAIL.
- [ ] **Step 3: Implement** `HermesClient`, porting `master`'s `HermesWebSocket` and `WebSocket` reconnect loop, without its drops, raids, rewards and diagnostics.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "The Hermes client: polls, predictions and the points bonus as events"`

### Task 4: Minute-watched, and the check that Twitch accepts the TV sign-in

**Files:**
- Create: `core/watch/.../WatchClock.kt`, `SpadeReporter.kt`, `MinuteWatched.kt`
- Create: `app/src/debug/kotlin/io/github/andrianleah/xtratv/debug/PointsProbe.kt` (debug only, throwaway, removed in Task 13) or an `adb`-driven check — the builder's call, the token stays on the device
- Test: `core/watch/src/test/.../WatchClockTest.kt`, `SpadeReporterTest.kt`

**Interfaces:**
- Produces: `class WatchClock(nextOffset: () -> Int = { Random.nextInt(60) }, intervalMs: Long = 60_000)` with `fun start()`, `fun update(playing: Boolean, nowMs: Long)`, `fun takeMinuteIfDue(nowMs: Long): Int?` (the minute number, 1, 2, …), `val secondsOffset: Int?`, `fun reset()`; `data class MinuteWatched(val broadcastId: String, val channelId: String, val login: String, val game: String?, val gameId: String?, val userId: String, val minutesLogged: Int, val secondsOffset: Int, val clientTimeMs: Long)`; `class SpadeReporter(http: OkHttpClient, pageUrl: (login: String) -> String = { "https://www.twitch.tv/$it" })` with `suspend fun report(minute: MinuteWatched): Boolean` and `fun forget()` (drops the cached URL; called when a playback session ends).

- [ ] **Step 1: Write the failing tests.** `WatchClockTest`: `theFirstMinuteAfterTheOffset`; `thenEverySixtySeconds`; `pausedTimeDoesNotCount`; `bufferingDoesNotCount` (the caller passes `playing = false`); `resetStartsAgain`. `SpadeReporterTest` (MockWebServer serving a channel page with `"spade_url":"http:\/\/<server>/track"`): `theSpadeUrlIsFoundInThePage`; `orInTheSettingsScript`; `theEventIsEncodedAsTwitchExpects` (decode the form body: one event `minute-watched` with every property of Global Constraints); `aFailedPostFindsTheUrlAgainOnce`; `aSecondFailureGivesUp`.
- [ ] **Step 2: Run them.** `./gradlew :core:watch:test` — Expected: FAIL.
- [ ] **Step 3: Implement** them, porting `master`'s `WatchCreditClock`, `WatchCreditTelemetry` and `PlayerRepository.sendMinuteWatched`.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Check on the emulator** (signed in, a live channel, debug build): Hermes answers `authenticateResponse` "ok" with the TV token and client id; ChannelPointsContext returns the person's balance; minute-watched POSTs answer 2xx for 10 minutes; within about 15 minutes a `claim-available` arrives and ClaimCommunityPoints succeeds (the balance grows by the bonus). Record each answer in the ledger, never the token. **If Twitch refuses any of them (an integrity error, an unauthorized answer), stop and ask Andrian** before Task 5.
- [ ] **Step 6: Commit** — `git commit -m "Minute-watched, reported as Twitch's player does"`

### Task 5: Even volume

**Files:**
- Create: `core/player/src/main/kotlin/io/github/andrianleah/xtratv/core/player/AudioLeveler.kt`
- Modify: `core/player/.../LivePlayer.kt` (attach on `AnalyticsListener.onAudioSessionIdChanged`, release on `release()`); `app/.../di/PlayerModule.kt`
- Create (debug only): `app/src/debug/kotlin/.../debug/LoudnessMeter.kt` and `app/src/debug/AndroidManifest.xml` (`RECORD_AUDIO`, granted by `adb shell pm grant`), logging a minute's RMS of the session (tag `XtraTvLoudness`)
- Test: `core/player/src/test/.../AudioLevelerTest.kt`, `LivePlayerTest.theLevelerFollowsTheAudioSession`

**Interfaces:**
- Produces: `fun interface AudioLeveler { fun attach(audioSessionId: Int): AutoCloseable }`; `class DynamicsLeveler : AudioLeveler` — `DynamicsProcessing` with one channel's limiter on and a compressor on its single MBC band; starting values: compressor threshold −24 dB, ratio 3, attack 10 ms, release 200 ms, post-gain +6 dB; limiter threshold −1 dB, ratio 10 (tuned in Task 12); `LivePlayer(…, leveler: AudioLeveler = AudioLeveler { AutoCloseable {} })`.

- [ ] **Step 1: Write the failing tests.** `LivePlayerTest.theLevelerFollowsTheAudioSession` (a fake leveler records attach(id) on a new session and close() on the next and on release); `AudioLevelerTest.theStartingValues` (the built `DynamicsProcessing.Config` has the values above).
- [ ] **Step 2: Run them.** `./gradlew :core:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** `DynamicsLeveler`, the hook in `LivePlayer`, the provider, the debug meter.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Even volume: Android's dynamics processing on the player"`

### Task 6: The watch session in the player

**Files:**
- Create: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/WatchSession.kt`
- Modify: `feature/player/.../PlayerViewModel.kt` (own it, as Plan 7's `LiveTimeline`), `feature/player/build.gradle.kts` (`core:watch`, `core:accounts`)
- Test: `feature/player/src/test/.../WatchSessionTest.kt`

**Interfaces:**
- Consumes: `HermesClient`, `HermesEvent`, `HermesTopic` (Task 3); `WatchClock`, `SpadeReporter`, `MinuteWatched` (Task 4); `PointsSource`, `PredictionSource`, `PredictionParser`, `LiveStream.streamId` (Task 2); `People`, `TokenProvider` (Plan 8).
- Produces: `internal class WatchSession(stream: LiveStream, people: People, tokens: TokenProvider, hermes: HermesClient, spade: SpadeReporter, points: PointsSource, predictions: PredictionSource, clock: WatchClock, playing: () -> Boolean, scope: CoroutineScope, now: () -> Long)` with `fun start(chatShown: Boolean)`, `fun chatShown(shown: Boolean)`, `fun stop()`, `val claimed: StateFlow<Int?>` (the chip's points, for 5 000 ms), `val poll: StateFlow<Poll?>`, `val prediction: StateFlow<Prediction?>`; a resolved / completed card stays 10 000 ms after its end, then null *(the plan's values)*.

- [ ] **Step 1: Write the failing tests** (fakes for Hermes, spade, points, predictions; virtual time): `aMinuteIsReportedEverySixtySecondsOfPlaying`; `aPausedStreamReportsNoMinutes`; `aStoppedScreenReportsNothing`; `behindOnTheRecordingStillCounts`; `aClaimIsClaimedOnce` (the same claim id twice → one call); `aClaimForAnotherChannelIsIgnored`; `theFallbackClaimsWhatTheSocketMissed` (no Hermes event; after 60 000 ms `availableClaim` → claim); `theChipShowsThePointsForFiveSeconds`; `cardsBelongToThePlayingChannel`; `hiddenChatShowsNoCards` (and the socket is asked without `Polls`/`Predictions`); `theRunningPredictionIsAskedForOnOpen`; `aFinishedCardGoesAfterTenSeconds`; `withoutASignInNothingIsReported`.
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest --tests '*WatchSessionTest*'` — Expected: FAIL.
- [ ] **Step 3: Implement** `WatchSession` and its wiring in `PlayerViewModel` (start after play, stop with `stop()` and at `reset()`, `chatShown` from the chat setting).
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "The player reports watching, claims the bonus, and follows polls and predictions"`

### Task 7: Zapping in the player

**Files:**
- Modify: `core/navigation/.../Routes.kt` (`PlayerRoute` gains `arrivedFrom: String? = null`, a `ZapDirection` name), `feature/player/.../PlayerViewModel.kt` (the snapshot from `SavedStateHandle["zap"]`, the neighbours, the arrival direction), `PlayerEntry.kt` (a zap replaces the player screen; `LAST_WATCHED` on the previous entry)
- Test: `feature/player/src/test/.../PlayerViewModelTest.kt`

**Interfaces:**
- Consumes: `ZapList`, `ZapEntry`, `LAST_WATCHED` (Task 1).
- Produces: `enum class ZapDirection { Previous, Next }`; `PlayerViewModel.neighbours: StateFlow<Pair<ZapEntry?, ZapEntry?>>`; `fun zap(direction: ZapDirection): PlayerRoute?` (the route to open: the neighbour's login, the snapshot moved to it, `arrivedFrom` = the direction's name); on `PlayerState.Offline` with an arrival direction and a further neighbour that way, `autoZap: SharedFlow<PlayerRoute>` emits it.

- [ ] **Step 1: Write the failing tests.** `neighboursComeFromTheSnapshot`; `theLastStreamHasNoNextArrow`; `noSnapshotNoArrows`; `zappingKeepsTheList` (the route's snapshot is current at the neighbour); `anOfflineNeighbourIsSkipped` (arrived going Next, Offline → `autoZap` to the following one); `anOfflineStreamOpenedDirectlyStays` (no arrival direction → no auto zap).
- [ ] **Step 2: Run them.** — Expected: FAIL.
- [ ] **Step 3: Implement** them and the entry's navigation (`navigate(route) { popUpTo<PlayerRoute> { inclusive = true } }`; on leaving, `previousBackStackEntry.savedStateHandle[LAST_WATCHED] = login`).
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Zapping through the list a stream was opened from"`

### Task 8: Mockups (ask Andrian before UI code)

**Files:** `design/xtra-tv.figcraft` (Git LFS), Screens page, a new row under Plan 8's (y ≈ 16800).

- [ ] **Step 1: Draw** with the design system's components: (1) the live controls with both arrows, chat beside; (2) the same, chat hidden, an arrow focused; (3) "stream ended" with arrows; (4) the "+50 channel points" chip; (5) a poll card, active, at the top of the chat column; (6) a prediction card, locked; (7) a prediction card, resolved (winner). English copy; Italian in the strings. Export PNGs to the ledger folder.
- [ ] **Step 2: Show Andrian** the exports and wait for his OK; record it in the ledger.

### Task 9: The arrows

**Files:**
- Create: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/ZapArrows.kt`
- Modify: `PlayerControls.kt` (`Controls` gains `zap: ZapArrowsState = ZapArrowsState()`), `PlayerCovers.kt` (`Ended` gains the arrows), `PlayerScreen.kt`, strings
- Test: `feature/player/src/test/.../ZapArrowsTest.kt`

**Interfaces:**
- Consumes: `neighbours`, `zap`, `autoZap` (Task 7).
- Produces: `internal data class ZapArrowsState(val previous: ZapEntry? = null, val next: ZapEntry? = null, val onZap: (ZapDirection) -> Unit = {})`.

- [ ] **Step 1: Write the failing tests** (Robolectric Compose, keyboard input mode, `w960dp-h540dp-xhdpi`): `bothArrowsShowTheirStreams`; `onlyTheArrowsThatLeadSomewhere`; `okOnAnArrowZaps`; `hiddenControlsLeftAndRightDoNotZap` (in `PlayerScreenTest` or the controls' test: Left with controls hidden shows them, no zap); `theEndedScreenHasArrows`; `italianCopy`.
- [ ] **Step 2: Run them.** — Expected: FAIL.
- [ ] **Step 3: Implement** them as in mockups 1–3.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Arrows to the previous and next stream of the list"`

### Task 10: The points chip and the poll and prediction cards

**Files:**
- Create: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/chat/LiveCards.kt`
- Modify: `PlayerCovers.kt` (`PointsChip`), `PlayerScreen.kt` (the chip where the ad chips go; the cards at the top of the chat column, only with the chat shown), strings
- Test: `feature/player/src/test/.../LiveCardsTest.kt`

**Interfaces:**
- Consumes: `claimed`, `poll`, `prediction` (Task 6).
- Produces: `@Composable internal fun PollCard(poll: Poll, nowMs: Long, modifier: Modifier)`, `PredictionCard(prediction: Prediction, nowMs: Long, modifier: Modifier)`, `PointsChip(points: Int?, modifier: Modifier)`.
- Collapse and close (Andrian, 2026-12-15; mockups 8–10): both cards take `collapsed: Boolean`, `buttons: Boolean` (the controls are shown), `onCollapse: () -> Unit`, `onClose: () -> Unit`; `WatchSession.closePoll()` / `closePrediction()` hide that id for the session; collapsed is per card id, so the next poll opens whole.

- [ ] **Step 1: Write the failing tests:** `anActivePollShowsItsChoicesAndTimeLeft`; `aLockedPredictionSaysSo`; `aResolvedPredictionMarksTheWinner`; `theChipSaysThePoints` ("+50 channel points"); `noCardsWithTheChatHidden` (screen level); `italianCopy`; `collapsedIsOneLine`; `theButtonsShowOnlyWithTheControls`; `okOnCollapseAndClose`; in `WatchSessionTest`, `aClosedPollStaysClosedButTheNextOneShows`, `aClosedPredictionStaysClosed`.
- [ ] **Step 2: Run them.** — Expected: FAIL.
- [ ] **Step 3: Implement** them as in mockups 4–7.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "The points chip, and polls and predictions in the chat"`

### Task 11: Emulator check

- [ ] **Step 1:** On `XtraTV_API30`, from Following (and Browse → Live): the arrows show the right neighbours; OK zaps; Back returns to the list with the watched stream focused; the last stream has no next arrow; an offline neighbour is skipped; "stream ended" offers the arrows. Screens against mockups 1–7, English and Italian.
- [ ] **Step 2:** 20 minutes on one channel, signed in: logcat shows minutes (count, never the token) and a bonus claimed; the chip shows; a channel running a poll or prediction (search one) shows the card with the chat beside, none with the chat hidden.
- [ ] **Step 3:** Ledger every check; a bug found here is fixed test-first where the tests can see it.

### Task 11b: Languages (Andrian, 2026-12-15)

**Spec:** `docs/superpowers/specs/2026-12-15-languages-design.md`. Same constraints as above.

- [ ] **L1, the language applied:** `core/settings`: `AppLanguage` (the enum, `tag`, `label`), `deviceLanguage(Locale)`, `appLocale(choice, device)`, `LanguageSettings.language` (key `app.language`, per person), `AppStrings` / `LocaleStrings`, `WithLanguage(locale) {}`; `app`: `AppLocale` (the current person's choice, the last one remembered), `Shell` wraps its screens, "Who's watching?" in the device's. Tests: `AppLanguageTest`, `WithLanguageTest`, `AppLocaleTest`, `ShellTest.whoIsInTheDevicesLanguage`; Account's and About's details follow the language.
- [ ] **L2, Settings → Language:** `SettingItem.Options` (every option a row, a check on the chosen one), `LanguageSection` in `feature/settings`. Tests in `SettingsListTest`, `SettingsScreenTest`.
- [ ] **L3, translations:** `values-{es,pt,fr,de,nl,pl,tr,ru,uk,ja,ko,b+zh+Hans,b+zh+Hant}` for every module. `TranslationsTest` (app): every language has every text, with the same placeholders, and the plural forms its grammar needs.
- [ ] **L4, emulator:** German and Russian (long texts), Japanese, Chinese and English: Following, Browse, Settings, Who's watching, the player with its controls and panels; nothing cut that matters. The language changed in Settings without a restart.

### Task 12: The Shield (ask Andrian first)

- [ ] **Step 1: Ask** Andrian whether the TV is free. With his yes: install the debug build beside the release.
- [ ] **Step 2:** 10 minutes on a channel with chat beside at 1080p: `top` and `dumpsys meminfo` every 25 s, against Plan 7's numbers (about 42 % CPU, 211 MB PSS): the socket and the levelling must not add more than 5 % CPU or 20 MB.
- [ ] **Step 3: Even volume, with Andrian at the TV:** grant `RECORD_AUDIO` to the debug build, play a quiet stream (a chatting streamer) and a loud one (a loud game) for a minute each, with and without levelling; read `XtraTvLoudness`; adjust the starting values until the gap is within 6 LU and Andrian is happy by ear; commit the values test-first (`AudioLevelerTest.theStartingValues` updated) — `git commit -m "Even volume tuned on the Shield"`.
- [ ] **Step 4:** A bonus claimed by itself on the Shield; put the Shield back to sleep (`input keyevent 223`) if Andrian agrees.

### Task 13: Close the plan

- [ ] **Step 1:** Remove Task 4's throwaway probe if one was added. Ledger every ruling; final whole-branch review as the executing skill says (separate review agents only if Andrian asks; otherwise a self-review, said so in the ledger); fix Critical/Important findings test-first.
- [ ] **Step 2:** Update `projects/xtra-tv.md` in the shared memory (what was done, rulings, deferred minors, what is next: Plan 10, getting in).
- [ ] **Step 3: Release v0.4.0, only with Andrian's OK** for the push and the notes, e.g. `- Arrows to move to the previous or next stream of the list` / `- Channel points collect themselves, and the bonus is claimed for you` / `- Polls and predictions in the chat` / `- Streams at a similar volume`. As `RELEASING.md`: push `main`, wait for CI, annotated tag `v0.4.0` with the notes, push the tag, watch the Release workflow (`--repo AndrianLeah/xtra-tv`), check `apksigner` shows `CN=Xtra TV`. Then, after asking, let the Shield's release app update itself.
