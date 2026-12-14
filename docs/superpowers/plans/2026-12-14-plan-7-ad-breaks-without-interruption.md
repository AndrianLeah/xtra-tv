# Plan 7: ad breaks without interruption, and rewinding the live

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** When Twitch puts an ad on every copy of a live stream, Xtra TV keeps showing the stream from the broadcast's in-progress recording, stays there, shows how far behind live it is with a Back to live button, and lets the viewer rewind the live.

**Architecture:** `core:twitch` finds the channel's in-progress recording and builds public-proxy playlist URLs. `core:adblock`'s splicer can also try proxy candidates when a playback allows them. `core:player` plays a recording near its live edge with the one ExoPlayer. `feature:player` holds a Live/Behind state machine in `PlayerViewModel` and draws the bar, the Back to live button and the "Ad break skipped" chip.

**Tech Stack:** Kotlin 2.4.10, AGP 9.3.1, Gradle 9.6.0, JDK 21, Media3 1.11.1 (HLS, `MediaItem.LiveConfiguration`), OkHttp 5.4 + MockWebServer, kotlinx.serialization, Hilt 2.61, Compose + Robolectric 4.18.1.

**Spec:** `docs/superpowers/specs/2026-12-14-ad-breaks-without-interruption-design.md` (approved by Andrian on 2026-12-14). The spike behind it: `.superpowers/spikes/ad-breaks/results.md` (git-ignored, on this PC). The main design: `docs/superpowers/specs/2026-12-12-xtra-tv-design.md`.

## Before you start (you may be a different Claude account)

- Call `memory_context` on the `memory` MCP server and read `projects/xtra-tv.md`, above all its last section "Plan 7: where it stands". Andrian writes in Italian: answer him in Italian. Code, commits and docs are in English.
- Repo `F:\Progetti\xtra-tv`, branch `main`, worked on directly as Plans 1–6 were (Andrian's choice). Remote `origin` = `github.com/AndrianLeah/xtra-tv`; push only with his OK, only `main` and release tags.
- Shell setup (Git Bash): `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.10002-hotspot"`; Android SDK `F:\Android\Sdk`; ADB `C:/Users/Andrian/AppData/Local/Microsoft/WinGet/Packages/Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe/platform-tools/adb.exe` with `export MSYS_NO_PATHCONV=1`.
- The full suite (run before every commit; redirect it to a file and read the tail):
  `./gradlew :core:twitch:test :core:adblock:testDebugUnitTest :core:player:testDebugUnitTest :core:designsystem:testDebugUnitTest :core:chat:test :core:settings:testDebugUnitTest :core:update:testDebugUnitTest :feature:signin:testDebugUnitTest :feature:following:testDebugUnitTest :feature:player:testDebugUnitTest :feature:search:testDebugUnitTest :feature:settings:testDebugUnitTest :feature:browse:testDebugUnitTest :feature:channel:testDebugUnitTest :feature:update:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --console=plain` (276 tests at the start of this plan).
- Ledger: run the executing skill's `sdd-workspace` script on this plan; it gives `.superpowers/sdd/2026-12-14-plan-7-ad-breaks-without-interruption/`. Plans 5 and 6's ledgers sit next to it and show the format.

## Global Constraints

- "No ads is the reason the app exists": never an ad on screen, including at a switch to or from the recording.
- One player for the whole app (2 GB of RAM on the Shield 2019): no second ExoPlayer or decoder.
- A proxy receives the channel name and nothing else: never the user's OAuth token, a playback token or a device id.
- Never recover audio Twitch muted for copyright, and never play a subscribers-only recording without the account's subscription.
- The chat stays live and is not delayed; only the picture is behind.
- After a break the app stays on the recording (Andrian's choice "B"); Back to live is the viewer's choice.
- The cascade during an ad: the splicer's Twitch backups as today → after **2 s** of waiting, the recording at its live edge → proxies (only on channels with no readable recording, as splicer candidates) → today's "Skipping an ad" wait.
- Proxy hosts, in this order: `eu.luminous.dev`, `eu2.luminous.dev`, `twitch-al.nadeko.net`, `as.luminous.dev`. URL: `https://<host>/live/<login lowercased>?allow_source=true&allow_audio_only=true&fast_bread=true&supported_codecs=<the TV's codecs>`.
- UI copy in English (`values/`) and Italian (`values-it/`). Exact copy: "Back to live" / "Torna in diretta"; "LIVE" / "IN DIRETTA"; "Ad break skipped · %1$d s behind" / "Pausa pubblicitaria saltata · %1$d s indietro"; the time behind as "−0:18" or "−1:05:30" (U+2212 minus).
- OLED look; every new UI element is drawn in the FigCraft mockups and approved by Andrian before any UI code.
- Modules keep one job each, dependencies point down (`app` → `feature:*` → `core:*`), features only through extension points; test-first; full suite green before every commit; commits carry no AI attribution (no `Co-Authored-By`, no "Generated with").
- Devices: day-to-day checks on the emulator AVD `XtraTV_API30` (pick the serial whose `adb -s <s> emu avd name` is `XtraTV_API30`; never touch `ShieldLauncherTV`). The Shield (`192.168.1.142:5555`) only after asking Andrian each time: the TV is shared at home. On the Shield use `screencap`, `top` and `dumpsys meminfo` only, never `uiautomator`. Never sign anything out; never change the IME, launcher or accessibility settings.

## Review Focus

1. The stream ends while Behind: the recording plays to its end, then today's offline/ended handling, never an error loop (Task 4 `theStreamEndingWhileBehindEndsQuietly`).
2. A break while already Behind changes nothing: the recording has no ads and no splicer runs (Task 4 `aBreakWhileBehindChangesNothing`).
3. Back to live while the break still runs: back to the recording's edge after 2 s, never an ad in between (Task 4 `backToLiveDuringABreakReturnsToTheRecording`).
4. A slow or failing recording lookup never delays the stream's start (Task 4 `theStreamStartsBeforeTheLookupAnswers`).
5. The shared player keeps no state from the previous channel: a new channel starts Live, proxies off, until its own lookup answers (Task 4 `openingResetsProxiesUntilTheLookupAnswers`).

---

### Task 1: Finding the in-progress recording

**Files:**
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/Sources.kt` (new interface), `ChannelQueries.kt` (implements it; new `RECORDING_QUERY`)
- Create: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/RecordingFinder.kt`
- Modify: `app/src/main/kotlin/io/github/andrianleah/xtratv/di/TwitchModule.kt` (provide `RecordingSource` from `ChannelQueries`, and `RecordingLookup` as a `RecordingFinder`)
- Test: `core/twitch/src/test/kotlin/.../RecordingQueryTest.kt`, `RecordingFinderTest.kt`; fixtures `core/twitch/src/test/resources/gql/recording.json` (one edge, `"id": "2958400574"`, `"status": "RECORDING"`), `recording_finished.json` (same, `"status": "RECORDED"`), `recording_none.json` (`"edges": []`), hand-written in the shape the spike saw.

**Interfaces:**
- Produces: `fun interface RecordingSource { suspend fun recording(login: String): String? }` (the video id of the newest archive only when its status is `RECORDING`); `sealed interface Recording { data class Readable(val videoId: String, val url: String) : Recording; data object None : Recording }`; `fun interface RecordingLookup { suspend fun find(login: String): Recording }`; `class RecordingFinder(source: RecordingSource, vods: VodResolver) : RecordingLookup`.
- Query: `query Recording($login: String!) { user(login: $login) { videos(first: 1, type: ARCHIVE, sort: TIME) { edges { node { id status } } } } }`, sent with the account's token (`gql.query`, default `withAuth = true`) so a subscriber's own subscriber-only recordings are readable.

- [ ] **Step 1: Write the failing tests.** `RecordingQueryTest` (MockWebServer + `GqlClient` as in `BrowseChannelQueriesTest`): `aRecordingArchiveIsFound` (`recording.json` → `"2958400574"`; the request carries `Authorization: OAuth …` from `FakeTokens`); `aFinishedArchiveIsNotARecording` (→ null); `noArchiveIsNone` (→ null). `RecordingFinderTest` (fakes): `aReadableRecordingHasItsPlaylist` (`VodResult.Ready("u")` → `Readable("2958400574", "u")`); `subscribersOnlyIsNone`; `failuresAreNone` (the source throws `IOException`, or `VodResult.Failed` → `None`; a `CancellationException` is rethrown).
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test` — Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** the interfaces in `Sources.kt` and `RecordingFinder.kt`, `ChannelQueries.recording`, `RecordingFinder`, and the two `@Provides` in `TwitchModule`.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Find a live channel's in-progress recording"`

### Task 2: Proxy candidates in the splicer

**Files:**
- Create: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/PlaylistProxies.kt`
- Modify: `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt` (constructor and `findCandidate`, around lines 52–60 and 737–750)
- Modify: `core/player/src/main/kotlin/io/github/andrianleah/xtratv/core/player/LiveStreamPlayer.kt`, `LivePlayer.kt`; `app/src/main/kotlin/io/github/andrianleah/xtratv/di/PlayerModule.kt` (the `CandidateMasterSource` lambda and `LivePlayer`'s construction)
- Test: `core/twitch/src/test/kotlin/.../PlaylistProxiesTest.kt`, `core/adblock/src/test/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylistTest.kt`, `core/player/src/test/kotlin/.../LivePlayerTest.kt`

**Interfaces:**
- Produces: `class PlaylistProxies(hosts: List<String> = DEFAULT_HOSTS, scheme: String = "https", codecs: String = "h264")` with `val types: List<String>` (`"proxy:<host>"` each) and `fun masterUrl(type: String, login: String): String?` (null for any type not its own); `companion val DEFAULT_HOSTS` (the four hosts of the Global Constraints, in order).
- `ControlledVaftPlaylist(…, proxyTypes: () -> List<String> = { emptyList() })` (new last constructor parameter): `findCandidate` tries `PLAYER_TYPES.filter { it != primaryType } + proxyTypes()`, each proxy type after `PROXY_DELAY_MS = 1_200L` (Twitch's own backups answer first; extra types already wait 600 ms).
- `LiveStreamPlayer.useProxies(on: Boolean)` with a default empty body in the interface; `LivePlayer(…, proxyTypes: List<String> = emptyList())` passes `{ if (proxiesOn) proxyTypes else emptyList() }` to each splicer it creates, and `internal fun splicerProxyTypes(): List<String>` for the test. `proxiesOn` starts false and is only changed by `useProxies`.
- `PlayerModule`: the `CandidateMasterSource` answers a `proxy:` type with `proxies.masterUrl(type, channel)` (no Twitch request at all) and every other type as today; `LivePlayer` gets `proxies.types`. `PlaylistProxies` is built with the same codecs string as `StreamSource` (`supportedCodecs(…)` in `TwitchModule`).

- [ ] **Step 1: Write the failing tests.** `urlCarriesOnlyTheChannelAndPlaylistOptions` (`masterUrl("proxy:eu.luminous.dev", "Summit1G") == "https://eu.luminous.dev/live/summit1g?allow_source=true&allow_audio_only=true&fast_bread=true&supported_codecs=h264"`, and its query has no `token`, `sig` or `device` parameter); `unknownTypeIsNotAProxy` (`masterUrl("site", "x") == null`); `ControlledVaftPlaylistTest.proxiesAreAskedOnlyWhenSwitchedOn` (a recording `CandidateMasterSource` fake and the existing `PlaylistFixtures`: with an empty provider no `proxy:` type is asked; with `{ listOf("proxy:a") }` it is, after every Twitch type); `ControlledVaftPlaylistTest.aCleanProxyReplacesTheAdWhenEveryTwitchTypeHasIt` (every Twitch type answers an ad playlist, `proxy:a` a clean one → the published feed carries `proxy:a`'s segments and `isWaiting()` is false); `LivePlayerTest.proxiesReachTheSplicerOnlyWhenSwitchedOn` (after `play`, `splicerProxyTypes()` is empty; after `useProxies(true)` it is the injected list).
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test :core:adblock:testDebugUnitTest :core:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** as in Interfaces.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Public playlist proxies as the splicer's last candidates, when a playback allows them"`

### Task 3: Playing a recording near its live edge

**Files:**
- Modify: `core/player/src/main/kotlin/io/github/andrianleah/xtratv/core/player/LiveStreamPlayer.kt`, `LivePlayer.kt`
- Modify: every `FakePlayer : LiveStreamPlayer` under `feature/player/src/test/` (add the new members)
- Test: `core/player/src/test/kotlin/io/github/andrianleah/xtratv/core/player/LivePlayerTest.kt`

**Interfaces:**
- Produces on `LiveStreamPlayer`: `fun playRecording(url: String, behindLiveMs: Long)` (a recording of the live stream being watched: no splicer, near its live edge, or `behindLiveMs` further back) and `fun behindLiveMs(): Long` (0 unless a recording plays).
- Pure functions in `LivePlayer.kt`: `internal fun recordingStartMs(durationMs: Long, behindLiveMs: Long): Long` = `(durationMs - behindLiveMs).coerceIn(0, durationMs)`; `internal fun behindMs(durationMs: Long, positionMs: Long): Long` = `(durationMs - positionMs).coerceAtLeast(0)`.
- `LivePlayer.playRecording`: drops the splicer (as `playVod` does), builds the `MediaItem` with `LiveConfiguration.Builder().setTargetOffsetMs(15_000)` (10 s segments; the spike saw the recording's end 3 s behind real time), starts at the default position when `behindLiveMs <= 0`, otherwise seeks to `recordingStartMs(window duration, behindLiveMs)` once the first timeline is known. `playingLiveStream` stays false, so resuming from a pause never jumps to an edge by itself.

- [ ] **Step 1: Write the failing tests.** `recordingStartsBehindTheEdge` (`recordingStartMs(600_000, 30_000) == 570_000`; `recordingStartMs(600_000, 900_000) == 0`); `behindIsWhatIsLeftOfTheRecording` (`behindMs(600_000, 582_000) == 18_000`; never negative); `aRecordingPlaysWithoutTheSplicer` (after `play(…)` then `playRecording(…)`, `lastParserFactory == null` and `playingLiveStream == false`).
- [ ] **Step 2: Run them.** `./gradlew :core:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement**, and add the two members to the feature tests' fakes.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Play a live stream's recording near its live edge"`

### Task 4: Live and Behind in the player

**Files:**
- Create: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/LivePosition.kt`
- Modify: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/PlayerViewModel.kt`
- Test: `feature/player/src/test/kotlin/io/github/andrianleah/xtratv/feature/player/PlayerViewModelTest.kt` (its `FakePlayer` records `play`, `playRecording`, `useProxies` and `selectQuality` calls, and exposes a settable `adState`, `paused` and `behindLiveMs`; a `FakeRecordings : RecordingLookup` gives the lookup's answers in turn)

**Interfaces:**
- Consumes: Task 1 `Recording` and `RecordingLookup` (injected into `PlayerViewModel`); Task 2 `useProxies`; Task 3 `playRecording`, `behindLiveMs`.
- Produces: `sealed interface LivePosition { data object Live : LivePosition; data class Behind(val reason: BehindReason) : LivePosition }`, `enum class BehindReason { AdBreak, Rewind, Pause }`. On `PlayerViewModel`: `val position: StateFlow<LivePosition>`, `val behindMs: StateFlow<Long>` (refreshed every second while Behind), `val canRewind: StateFlow<Boolean>` (a readable recording is known), `val adSkippedBehindS: StateFlow<Int?>` (the chip's seconds, null after `CHIP_MS`), `fun rewind(stepMs: Long)`, `fun forward(stepMs: Long)`, `fun backToLive()`. Constants: `SWITCH_AFTER_WAITING_MS = 2_000L`, `PAUSE_TO_RECORDING_MS = 10_000L`, `CHIP_MS = 5_000L`.
- Behaviour: `open()` calls `useProxies(false)`, plays as today, then looks the recording up in the background; `None` → `useProxies(true)`. While Live, `adState == Waiting` for 2 s → `selectQuality(selected)` then `playRecording(url, 0)`, `Behind(AdBreak)`, chip; with no readable recording at that moment, look up once more, else stay as today. Behind ignores `adState`. `rewind` while Live → `playRecording(url, stepMs)`, `Behind(Rewind)`; while Behind → `seekBy(-stepMs)`. `forward` only while Behind → `seekBy(stepMs)` (it stays Behind even at the recording's end). `backToLive()` → resolve and `play` as `open()` does, `Live`, proxies per the last lookup. A pause longer than 10 s while Live, with a readable recording → on resume `playRecording(url, pausedMs)`, `Behind(Pause)`. Each switch logs through `AdLog.Logcat` (`recording_found`, `recording_none`, `recording_switch` with the reason, `back_to_live`, `proxies_on`).

- [ ] **Step 1: Write the failing tests** (StandardTestDispatcher + `setMain`, `advanceTimeBy`): `aBreakWithNoCleanCopyMovesToTheRecordingAfterTwoSeconds` (Waiting; at 1 999 ms still Live and no `playRecording`; at 2 000 ms `Behind(AdBreak)` and `playRecording("rec", 0)`); `aShortWaitStaysLive` (Waiting 1 s, then Clean); `afterTheBreakItStaysOnTheRecording`; `theAdSkippedChipSaysHowFarBehindThenGoes` (`behindLiveMs` 18 000 → `adSkippedBehindS == 18`, null after 5 s); `withoutARecordingProxiesAreSwitchedOnAndTheWaitStays`; `withARecordingProxiesStayOff`; `aRecordingFoundLaterIsUsed` (None at open, Readable at the switch); `rewindFromLiveMovesIntoTheRecording` (`playRecording("rec", 10_000)`, `Behind(Rewind)`); `rewindWithoutARecordingDoesNothing`; `forwardAndRewindSeekWhileBehind`; `backToLivePlaysTheLiveStreamAgain`; `aLongPauseResumesOnTheRecording` (paused 11 s → `playRecording("rec", ~11_000)`, `Behind(Pause)`); `aShortPauseStaysLive`; `theChosenQualityCarriesOverToTheRecording` (`selectQuality(720p)` before the switch → the fake's last `selectQuality` before `playRecording` is 720p); plus the Review Focus tests `theStreamEndingWhileBehindEndsQuietly` (`ended` while Behind → today's recovery → Offline, no loop), `aBreakWhileBehindChangesNothing`, `backToLiveDuringABreakReturnsToTheRecording`, `theStreamStartsBeforeTheLookupAnswers` (a lookup that never answers; `play` happened and state is `Playing`), `openingResetsProxiesUntilTheLookupAnswers` (`useProxies(false)` before `play`).
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** `LivePosition.kt` and the state machine in `PlayerViewModel` (move it to a class the view model owns if the file passes ~300 lines: one job per file).
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Stay on the recording after an ad break, rewind the live, back to live"`

### Task 5: Mockups (stop for Andrian's approval)

**Files:**
- Modify: `design/xtra-tv.figcraft` (Git LFS) with the FigCraft tools; export PNGs only to the ledger folder (no screenshots in the repository).

- [ ] **Step 1: Draw** on the player's controls frame (1920×1080, chat beside the video and chat over it): the **Live** state (full bar, "LIVE" mark at its end) and the **Behind** state (the VOD controls' seek bar, the played part up to the thumb, "−0:18", a focusable "Back to live" pill next to it), plus the chip "Ad break skipped · 18 s behind" placed where today's ad-free chip is. Follow the existing VOD controls and chip: same sizes, colours, fonts.
- [ ] **Step 2: Show Andrian** the exported frames (send the PNGs) and ask for his OK. Do not write Task 6's UI code before it. Record his answer in the ledger.
- [ ] **Step 3: Commit** the mockup file — `git commit -m "Mockups: the live bar, Back to live and the ad break chip"`

### Task 6: The live bar, Back to live and the chip

**Files:**
- Create: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/LiveBar.kt`
- Modify: `PlayerControls.kt` (place the bar as in the approved mockup), `PlayerCovers.kt` (the chip), `PlayerScreen.kt` (wire `position`, `behindMs`, `canRewind`, `adSkippedBehindS`, `rewind`, `forward`, `backToLive`)
- Modify: `feature/player/src/main/res/values/strings.xml`, `values-it/strings.xml` (`live_back_to_live`, `live_mark`, `live_ad_break_skipped`)
- Test: `feature/player/src/test/kotlin/.../LiveBarTest.kt`, and a chip test next to the existing cover tests

**Interfaces:**
- Consumes: Task 4's view-model members; `vod/SeekBar.kt` (`SeekBar(positionMs, durationMs, target, width, onTarget, onSeek, onPlayPause, modifier)`, `seekStep(heldMs)`).
- Produces: `@Composable internal fun LiveBar(position: LivePosition, behindMs: Long, positionMs: Long, durationMs: Long, canRewind: Boolean, onRewind: (Long) -> Unit, onSeek: (Long) -> Unit, onBackToLive: () -> Unit, modifier: Modifier = Modifier)`; `fun behindLabel(ms: Long): String`.
- Live: Left on the focused bar calls `onRewind(seekStep(held))`; without `canRewind` the bar takes no Left. Behind: the `SeekBar` over the recording, Back to live as a pill. Chat side and width move the bar exactly as they move the controls today (`ControlsLayout`, `chatSide`, `chatWidth`).

- [ ] **Step 1: Write the failing tests** (Robolectric `@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")`, the `TvMode` key-input helper): `behindLabelFormats` (`18_000 → "−0:18"`, `3_930_000 → "−1:05:30"`); `liveShowsTheLiveMark` ("LIVE"); `leftOnTheLiveBarRewinds` (Left → `onRewind(10_000)`); `withoutARecordingTheLiveBarDoesNotRewind`; `behindShowsHowFarAndBackToLive` ("−0:18", "Back to live" focusable; OK on it → `onBackToLive`); `theChipSaysAdBreakSkipped` ("Ad break skipped · 18 s behind"); `italianCopy` (with `qualifiers = "it-w960dp-h540dp-xhdpi"`: "Torna in diretta", "IN DIRETTA", "Pausa pubblicitaria saltata · 18 s indietro").
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** to the approved mockup.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "The live bar: how far behind, rewind and Back to live"`

### Task 7: A forced break for debug builds, and the emulator check

**Files:**
- Modify: `core/navigation/src/main/kotlin/io/github/andrianleah/xtratv/core/navigation/Routes.kt` (`PlayerRoute(val login: String, val master: String? = null, val forceBreakAfterS: Int? = null)`), `app/src/main/kotlin/io/github/andrianleah/xtratv/MainActivity.kt` (debug-only `intent.getIntExtra("forceBreak", -1)`, next to the existing `channel` and `master` extras), `PlayerViewModel.kt` (reads it from `SavedStateHandle`)
- Test: `PlayerViewModelTest.aForcedBreakMovesToTheRecording`

- [ ] **Step 1: Test first:** with `forceBreakAfterS = 20`, at 20 s the view model acts as if `adState` were Waiting until it switches (so at 22 s it is `Behind(AdBreak)`); without it nothing changes. Run, watch it fail, implement (debug builds only pass the extra; the release ignores it), run, full suite, commit — `git commit -m "Debug builds can force an ad break to test the switch"`.
- [ ] **Step 2: Emulator check.** Start `XtraTV_API30` if needed (`F:\Android\Sdk\emulator\emulator.exe -avd XtraTV_API30`), install the debug APK, find a live channel with a readable recording (the spike's `twitch.recording(login)` in `.superpowers/spikes/ad-breaks/twitch.py`, or Browse), then `adb -s <serial> shell am start -n io.github.andrianleah.xtratv.debug/io.github.andrianleah.xtratv.MainActivity --es channel <login> --ei forceBreak 20`. Expected in `adb logcat`: `recording_found`, then `recording_switch` with reason AdBreak at about 22 s; the chip on screen (screencap), the bar Behind with OK; Left rewinds, Back to live logs `back_to_live`. On a channel whose recording is subscribers-only: `recording_none` and `proxies_on`. Record the results and screenshots' paths in the ledger.

### Task 8: The Shield (ask Andrian first)

- [ ] **Step 1: Ask** Andrian whether the TV is free. Only with his yes: install the debug APK (beside the release), open a channel whose recording is longer than 8 hours with chat open.
- [ ] **Step 2: Measure** 10 minutes Live, then 10 minutes Behind (`--ei forceBreak 20`): every 25 s `top -b -n 1 -p <pid>` and `dumpsys meminfo io.github.andrianleah.xtratv.debug` (`TOTAL PSS`). Record both series in the ledger.
- [ ] **Step 3: Only if Behind costs more than 1.25× Live's CPU or 50 MB more PSS:** limit rewind to the last 2 hours (a playlist transform in `playRecording` keeping the newest 720 segments), test-first (`longRecordingsKeepTheLastTwoHours`), measure again, commit — `git commit -m "Rewind keeps the last two hours of long recordings"`. Otherwise ledger "no trim needed" with the numbers.
- [ ] **Step 4:** Put the Shield back to sleep (`input keyevent 223`) when done, if Andrian agrees.

### Task 9: Close the plan

- [ ] **Step 1:** Ledger every ruling; run the final whole-branch review as the executing skill says (separate review agents only if Andrian asks for them; otherwise a self-review, said so in the ledger); fix Critical/Important findings test-first.
- [ ] **Step 2:** Update `projects/xtra-tv.md` in the shared memory (what was done, rulings, deferred minors, what is next: Plan 8 — multiple accounts, zapping, Settings → Appearance and Player, deep links, a baseline profile, voice search; still to be designed with Andrian).
- [ ] **Step 3: Release v0.2.0, only with Andrian's OK** for the push and for the notes, e.g.
  `- Ad breaks no longer stop the stream: it carries on from the broadcast's recording, a few seconds behind` /
  `- Rewind live streams, and come back with Back to live` /
  `- The update dialog says when Android closes the app`.
  Steps as in `RELEASING.md`: push `main`, annotated tag `v0.2.0` with the notes, push the tag, watch the Release workflow, check `apksigner` shows `CN=Xtra TV`. Then, after asking, let the Shield's release app offer and install it.
