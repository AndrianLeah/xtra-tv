# Xtra TV Plan 1: Foundation and ad-free playback spike

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A debug APK on the Shield that signs in with a twitch.tv/activate code, lists followed live channels, and plays one with ads replaced by an ad-free copy, proven by logs. No product UI yet: a bare debug screen.

**Architecture:** Multi-module Gradle build (`app` → `core:*`) with convention plugins. `core:twitch` talks to Twitch (device-code sign-in, GraphQL, usher playlist URLs); `core:adblock` holds the trimmed port of thiscallnet's playlist splicer and plugs into Media3's HLS parser; `core:player` builds the ExoPlayer; `app` has a throwaway debug screen. Product screens, chat, settings and updates are Plans 2–4.

**Tech Stack:** Kotlin 2.4.10, AGP 9.3.1 (built-in Kotlin), Gradle 9.6.0, JDK 21 (Temurin), Media3 1.11.1 (exoplayer, exoplayer-hls, datasource-okhttp, ui), OkHttp 5.4.0 (+ mockwebserver for tests), kotlinx.serialization 1.11.0, coroutines 1.11.0, Jetpack Compose (BOM pinned in Task 2), JUnit 4, Robolectric.

**Spec:** `docs/superpowers/specs/2026-12-12-xtra-tv-design.md`. Mockups: `design/xtra-tv.figcraft` (not used by this plan).

## Global Constraints

- Application ID and root package `io.github.andrianleah.xtratv`; module namespaces `io.github.andrianleah.xtratv.<module path with dots>` (e.g. `...core.twitch`). Ported files keep thiscallnet's class and function names.
- compileSdk 37, targetSdk 37, minSdk 26, JVM toolchain 21. Shield is 32-bit: no native libraries.
- Twitch TV client ID `ue6666qo983tsx6so1t0vnawi233wa` for device code, token and GraphQL (`Client-Id` header; `Authorization: OAuth <token>`).
- GraphQL endpoint `https://gql.twitch.tv/gql`; persisted query hashes: `FollowingLive_CurrentUser` = `de3e2d0230fdb0a1da1e91e535ad839ddedaecc2c9c462c1d35d97e7b0b425ae`, `PlaybackAccessToken` = `ed230aa1e33e07eebb8928504583da78a5173989fadfb1ac94be06a04f3cdbe9`.
- Alternate player types, in order: `site` (primary), `popout`, `mobile_web`, `embed`, `autoplay`; `platform` is `android` for `autoplay`, else `web`.
- Never publish an ad segment to the player: with no clean source, wait (`WaitingForVerifiedMediaException`).
- Code, comments and identifiers in English; no user-facing strings in this plan except the debug screen.
- Commits: sentence-case imperative subject like "Add device-code sign-in", no AI attribution.
- Builds run with `JAVA_HOME` pointing at Temurin 21; SDK path in `local.properties` (`sdk.dir=F\:\\Android\\Sdk`), never committed.
- adb: `C:\Users\Andrian\AppData\Local\Microsoft\WinGet\Packages\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools\adb.exe -s 192.168.1.142:5555`.

## Review Focus

1. **Pre-roll ad with no clean copy yet.** Expect the player to keep waiting, never to show the ad or loop on errors. Test in Task 5: `waitsWhenEveryCandidateIsBlocked`.
2. **Token expires during use.** Device-code tokens last about 4 h. Expect one refresh and a retry, not an error screen. Test in Task 4: `refreshesOnceOn401`.
3. **More than 100 followed channels live.** Expect every page to load. Test in Task 4: `followsCursorAcrossPages`.
4. **Token value says `"forbidden":true`.** Xtra retries without the user token. Expect the same. Test in Task 4: `retriesWithoutAuthWhenForbidden`.
5. **Channel went offline between the list and the click.** Usher answers 404. Expect a clear "offline" result, not a crash. Test in Task 4: `masterUrlReportsOffline`.

---

### Task 1: Toolchain and repository files

**Files:**
- Create: `LICENSE` (AGPL-3.0, from `git show master:LICENSE`), `README.md` (one paragraph: what it is, credit to Xtra by crackededed and thiscallnet, AGPL, sideload only), `.gitignore` (Android/Gradle standard plus `local.properties`, `*.keystore`, `*.jks`), `local.properties` (not committed)

- [ ] **Step 1:** Install Temurin 21: `winget install --id EclipseAdoptium.Temurin.21.JDK -e --disable-interactivity`. Verify: `"<install dir>\bin\java.exe" -version` prints `21.`.
- [ ] **Step 2:** Install Android command-line tools into `F:\Android\Sdk\cmdline-tools\latest` (zip from `https://dl.google.com/android/repository/` — the latest `commandlinetools-win-*_latest.zip` listed in `repository2-3.xml`), then `sdkmanager --sdk_root=F:\Android\Sdk "platforms;android-37" "build-tools;37.0.0" "platform-tools"` (use the newest 37.x build-tools listed by `sdkmanager --list`). Licences: show Andrian the licence prompt summary and get his yes before accepting.
- [ ] **Step 3:** Write the repository files above. Verify: `git status` shows them, `local.properties` ignored.
- [ ] **Step 4:** Commit `Add licence, readme and ignore rules`.

### Task 2: Gradle skeleton and installable app shell

**Files:**
- Create: `settings.gradle.kts` (pluginManagement with `includeBuild("build-logic")`, repositories google/mavenCentral, `include(":app", ":core:model", ":core:twitch", ":core:adblock", ":core:player")`), `build.gradle.kts`, `gradle.properties` (as thiscallnet's, plus `org.gradle.parallel=true`), `gradle/wrapper/*` and `gradlew`, `gradlew.bat` (from `git show master:`), `gradle/libs.versions.toml`
- Create: `build-logic/settings.gradle.kts`, `build-logic/convention/build.gradle.kts`, `build-logic/convention/src/main/kotlin/{AndroidApplicationConventionPlugin,AndroidLibraryConventionPlugin,AndroidComposeConventionPlugin,JvmLibraryConventionPlugin}.kt`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/drawable/banner.xml` (320×180 vector: black, logo mark from the design file, "Xtra TV"), `app/src/main/res/mipmap-anydpi/ic_launcher.xml`, `app/src/main/java/io/github/andrianleah/xtratv/MainActivity.kt`
- Create: empty modules `core/model`, `core/twitch`, `core/adblock`, `core/player` with their `build.gradle.kts`

**Interfaces:**
- Produces plugin ids: `xtratv.android.application`, `xtratv.android.library`, `xtratv.android.compose`, `xtratv.jvm.library`. `core:model` is `xtratv.jvm.library`; the other cores are `xtratv.android.library`; `app` is application + compose.

- [ ] **Step 1:** Pin the Compose BOM: read `https://dl.google.com/android/maven2/androidx/compose/compose-bom/maven-metadata.xml`, take the newest version without `alpha|beta|rc`, write it to `libs.versions.toml`. Same for `androidx.activity:activity-compose` and `androidx.compose.material3:material3` if not in the BOM.
- [ ] **Step 2:** Manifest: `uses-feature android.software.leanback required=false`, `android.hardware.touchscreen required=false`, `uses-permission INTERNET`, application `android:banner="@drawable/banner"`, `MainActivity` with `MAIN` + `LEANBACK_LAUNCHER` (and `LAUNCHER`).
- [ ] **Step 3:** `MainActivity` sets Compose content: black background, text "Xtra TV".
- [ ] **Step 4:** Build: `./gradlew :app:assembleDebug`. Expected: `BUILD SUCCESSFUL`, `app/build/outputs/apk/debug/app-debug.apk` exists.
- [ ] **Step 5:** Install and launch: `adb install -r app-debug.apk`, `adb shell monkey -p io.github.andrianleah.xtratv.debug -c android.intent.category.LEANBACK_LAUNCHER 1`. Expected: `dumpsys activity activities` shows `MainActivity` resumed; the app appears in the Shield's app list with its banner.
- [ ] **Step 6:** Commit `Add Gradle skeleton and app shell`.

### Task 3: Device-code sign-in (`core:model`, `core:twitch`)

**Files:**
- Create: `core/model/src/main/kotlin/.../core/model/{AuthToken,DeviceCode,LiveStream}.kt`
- Create: `core/twitch/src/main/kotlin/.../core/twitch/{TwitchClientIds,DeviceCodeAuth,PollResult}.kt`
- Test: `core/twitch/src/test/kotlin/.../core/twitch/DeviceCodeAuthTest.kt` (MockWebServer)

**Interfaces:**
- `data class AuthToken(val accessToken: String, val refreshToken: String?, val expiresAtEpochSec: Long)`
- `data class DeviceCode(val deviceCode: String, val userCode: String, val verificationUri: String, val expiresInSec: Int, val intervalSec: Int)`
- `data class LiveStream(val userId: String, val login: String, val displayName: String, val avatarUrl: String?, val title: String, val category: String?, val viewers: Int, val startedAt: String?, val previewUrl: String?)`
- `object TwitchClientIds { const val TV = "ue6666qo983tsx6so1t0vnawi233wa" }`
- `class DeviceCodeAuth(http: OkHttpClient, clientId: String = TwitchClientIds.TV, baseUrl: HttpUrl = "https://id.twitch.tv/".toHttpUrl())` with `suspend fun start(scopes: List<String> = listOf("user:read:follows")): DeviceCode`, `suspend fun poll(code: DeviceCode): PollResult`, `suspend fun refresh(refreshToken: String): AuthToken`
- `sealed interface PollResult { data object Pending; data object SlowDown; data object Expired; data object Denied; data class Success(val token: AuthToken) }`

- [ ] **Step 1: Write the failing tests.** `startParsesCode` (server returns `{"device_code":"d","expires_in":1800,"interval":5,"user_code":"HXYFNDSC","verification_uri":"https://www.twitch.tv/activate"}` → `DeviceCode("d","HXYFNDSC","https://www.twitch.tv/activate",1800,5)`, request is `POST /oauth2/device` with form `client_id`, `scopes`); `pollPendingWhileUnconfirmed` (400 `{"status":400,"message":"authorization_pending"}` → `Pending`); `pollSlowDown` (`slow_down` → `SlowDown`); `pollExpired` (`expired_token` → `Expired`); `pollDenied` (`access_denied` → `Denied`); `pollSuccess` (200 `{"access_token":"a","refresh_token":"r","expires_in":14400}` → `Success` with `expiresAtEpochSec ≈ now+14400`, request form has `grant_type=urn:ietf:params:oauth:grant-type:device_code` and `device_code=d`); `refreshUsesRefreshGrant` (`grant_type=refresh_token`, `refresh_token=r`).
- [ ] **Step 2:** Run `./gradlew :core:twitch:testDebugUnitTest`. Expected: FAIL (classes missing).
- [ ] **Step 3:** Implement the types and `DeviceCodeAuth` (OkHttp form posts on `Dispatchers.IO`, kotlinx.serialization with `ignoreUnknownKeys`).
- [ ] **Step 4:** Run the tests. Expected: PASS.
- [ ] **Step 5:** Commit `Add device-code sign-in`.

### Task 4: GraphQL, playback token and stream URLs (`core:twitch`)

**Files:**
- Create: `core/twitch/src/main/kotlin/.../core/twitch/{TokenProvider,GqlClient,PlaybackToken,UsherUrls,StreamSource,MasterResult}.kt`
- Test: `GqlClientTest.kt`, `UsherUrlsTest.kt`, `StreamSourceTest.kt`; fixtures in `core/twitch/src/test/resources/gql/` (`followed_page1.json` with 100 edges and `pageInfo.hasNextPage=true`, `followed_page2.json` with 3 edges, `playback_token.json`, `playback_token_forbidden.json` whose `value` contains `"forbidden":true`)

**Interfaces:**
- Consumes: `AuthToken`, `DeviceCodeAuth.refresh`, `LiveStream`, `TwitchClientIds.TV`.
- `interface TokenProvider { suspend fun current(): AuthToken?; suspend fun refreshed(): AuthToken? }`
- `class GqlClient(http: OkHttpClient, tokens: TokenProvider, deviceId: String, clientId: String = TwitchClientIds.TV, endpoint: HttpUrl = "https://gql.twitch.tv/gql".toHttpUrl())` with `suspend fun followedLive(): List<LiveStream>` (pages of 100 via `cursor` until `hasNextPage` is false) and `suspend fun playbackToken(login: String, playerType: String, withAuth: Boolean = true): PlaybackToken`. Headers: `Client-Id`, `X-Device-Id`, and `Authorization: OAuth <token>` when signed in. On HTTP 401: `tokens.refreshed()` once, then retry once.
- `data class PlaybackToken(val value: String, val signature: String)`; JSON path `data.streamPlaybackAccessToken.{value,signature}`; variables `isLive=true, login, isVod=false, vodID="", playerType, platform`.
- `object UsherUrls { fun live(login: String, token: PlaybackToken, random: Int, supportedCodecs: String = "h264"): String }` → `https://usher.ttvnw.net/api/v2/channel/hls/<login>.m3u8?allow_source=true&allow_audio_only=true&p=<random>&sig=<sig>&supported_codecs=<codecs>&token=<token>` (URL-encoded).
- `sealed interface MasterResult { data class Ready(val url: String); data object Offline; data class Failed(val error: Throwable) }`
- `class StreamSource(gql: GqlClient, http: OkHttpClient)` with `suspend fun resolve(login: String, playerType: String = "site"): MasterResult` (gets the token; if its value has `"forbidden":true`, retries with `withAuth=false`; builds the URL; a GET answering 404 → `Offline`). `core:twitch` does not depend on `core:adblock`: the app adapts it (Task 7).

- [ ] **Step 1: Write the failing tests:** `followedLiveMapsFields` (displayName, title, `game.displayName` → category, viewersCount, profileImageURL, previewImageURL), `followsCursorAcrossPages` (103 streams, second request carries `cursor` from page 1), `sendsTvClientIdAndOAuth`, `refreshesOnceOn401` (401 then 200 → one `refreshed()` call, two requests; a second 401 → exception), `playbackTokenParses`, `retriesWithoutAuthWhenForbidden`, `usherUrlHasSignedParams`, `masterUrlReportsOffline` (usher 404 → `Offline`).
- [ ] **Step 2:** Run `./gradlew :core:twitch:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement. Device ID: 32 lowercase hex characters, generated once by the caller.
- [ ] **Step 4:** Run the tests. Expected: PASS.
- [ ] **Step 5:** Commit `Add GraphQL client and stream URLs`.

### Task 5: Ad splicer (`core:adblock`)

**Files:**
- Create: `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/` — keep thiscallnet's package for ported files so diffs line up: `ControlledVaftPlaylist.kt`, `TransportStreamClock.kt`, `FragmentedMp4Clock.kt` (from `master` at `2da1fc4da`); new: `TwitchVaftDetector.kt` (trimmed), `TwitchPlaylistParserFactory.kt`, `CandidateMasterSource.kt`, `AdLog.kt`
- Test: `core/adblock/src/test/kotlin/.../TwitchVaftDetectorTest.kt`, `ControlledVaftPlaylistTest.kt` (Robolectric), fixtures in `core/adblock/src/test/resources/playlists/` (clean media playlist, playlist with `#EXTINF:2.000,Amazon|…` ad segments at the tail, playlist with a `#EXT-X-DATERANGE:ID="stitched-ad-…",CLASS="twitch-stitched-ad",START-DATE=…,DURATION=30` range, a candidate multivariant playlist, candidate media playlists clean and blocked)

**Interfaces:**
- `fun interface CandidateMasterSource { suspend fun masterUrl(channel: String, playerType: String): String? }`
- `object TwitchVaftDetector { fun isVaftTitle(title: String): Boolean; fun adRanges(rawPlaylist: String): List<AdRange>; fun marked(playlist: HlsMediaPlaylist, ranges: List<AdRange>): List<Boolean>; fun requiresVaft(playlist: HlsMediaPlaylist, ranges: List<AdRange>): Boolean }` with `data class AdRange(val id: String, val startEpochUs: Long, val endEpochUs: Long?)`. A segment is an ad when its title is non-blank and not `live` (ignoring case), or when it overlaps a DATERANGE whose ID contains `stitched`, or whose CLASS is `twitch-stitched-ad`, or which has an `X-TV-TWITCH-AD-*` attribute (thiscallnet #515 rule).
- `class TwitchPlaylistParserFactory(transform: (uri: Uri, parsed: HlsPlaylist, raw: String) -> HlsPlaylist) : HlsPlaylistParserFactory` wrapping `DefaultHlsPlaylistParserFactory`: read raw text, parse it, return `transform(uri, parsed, raw)`.
- `class ControlledVaftPlaylist(network: DataSource.Factory, candidates: CandidateMasterSource, channel: String, formats: ConcurrentHashMap<String, Format>, log: AdLog = AdLog.Logcat)` with `fun transform(uri: Uri, playlist: HlsPlaylist, raw: String): HlsPlaylist`, `fun playerTypeAt(epochUs: Long): String?`, `fun isAlternateAt(epochUs: Long): Boolean`, `fun close()`; `class WaitingForVerifiedMediaException : IOException`.
- `fun interface AdLog { fun event(name: String, fields: Map<String, Any?>); companion object { val Logcat: AdLog } }` — logcat tag `XtraTvAd`, one line per event: `publish`, `blocked_tail`, `candidate_ready`, `alternate_active`, `primary_restored`, `waiting`.

Port rules for `ControlledVaftPlaylist`: copy thiscallnet's file, then remove every diagnostics type and call (`reportVaftResolution`, `CandidateProbeStats`, `Diagnostics*`, `VaftPlaylistCapture`, `BuildConfig.DEBUG` logs → `log.event`); replace `context`, `module`, `prefs` and `TwitchApiHelper` with the constructor parameters (`candidateMaster(type)` calls `candidates.masterUrl(channel, type)` and `fetch`es it); `marked(playlist)` becomes `TwitchVaftDetector.marked(playlist, ranges)` with `ranges` kept per feed from the latest raw text (for fetched candidates, parse the raw text the same way); low latency off (no trailing parts published). Keep every other function and its name.

- [ ] **Step 1: Write the failing tests:** `liveTitleIsNotAd`, `amazonTitleIsAd`, `anyNonLiveTitleIsAd`, `stitchedDateRangeMarksOverlappingSegments`, `triggerRangeWithoutAdAttributesIsNotAd`; for the splicer with a fake `DataSource.Factory` serving fixtures: `cleanPlaylistPassesThrough`, `adTailIsReplacedByCleanCandidate` (published segments come from the candidate URL, a discontinuity is added, no ad URL is ever published), `waitsWhenEveryCandidateIsBlocked` (transform throws `WaitingForVerifiedMediaException`, no ad URL published), `returnsToPrimaryWhenClean`.
- [ ] **Step 2:** Run `./gradlew :core:adblock:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement the detector and parser factory; port the splicer by the rules above.
- [ ] **Step 4:** Run the tests. Expected: PASS.
- [ ] **Step 5:** Commit `Port playlist ad splicer from thiscallnet`.

### Task 6: Player factory (`core:player`)

**Files:**
- Create: `core/player/src/main/kotlin/.../core/player/{LivePlayer,AdState}.kt`
- Test: `core/player/src/test/kotlin/.../core/player/LivePlayerTest.kt` (Robolectric)

**Interfaces:**
- Consumes: `ControlledVaftPlaylist`, `TwitchPlaylistParserFactory`, `CandidateMasterSource`.
- `sealed interface AdState { data object Clean; data object Waiting; data class AlternateSource(val playerType: String, val height: Int?) }`
- `class LivePlayer(context: Context, http: OkHttpClient, candidates: CandidateMasterSource, log: AdLog = AdLog.Logcat)` with `val player: ExoPlayer`, `val adState: StateFlow<AdState>` (sampled every second from the splicer at the player's current program time), `fun play(channel: String, masterUrl: String)` (new splicer per call, `HlsMediaSource.Factory(OkHttpDataSource.Factory(http))` with `setPlaylistParserFactory(TwitchPlaylistParserFactory(splicer::transform))`, live target offset left to Media3), `fun release()`.

- [ ] **Step 1: Write the failing test** `playUsesSplicingParser`: after `play("chan", url)` the media source's playlist parser factory is a `TwitchPlaylistParserFactory` (via a test hook `internal val lastParserFactory`).
- [ ] **Step 2:** Run `./gradlew :core:player:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run. Expected: PASS.
- [ ] **Step 5:** Commit `Add live player with ad splicing`.

### Task 7: Debug screen and proof on the Shield (`app`)

**Files:**
- Modify: `app/src/main/java/.../MainActivity.kt`
- Create: `app/src/main/java/.../debug/{AppGraph,PrefsTokenProvider,DebugScreen}.kt`

**Interfaces:**
- Consumes: `DeviceCodeAuth`, `GqlClient`, `StreamSource`, `LivePlayer`, `AdState`.
- `AppGraph` (manual wiring for this spike; Hilt comes with the module skeleton in Plan 2): one `OkHttpClient`, device ID and token in private `SharedPreferences` `xtratv_auth`, `PrefsTokenProvider` refreshing through `DeviceCodeAuth.refresh`, and `CandidateMasterSource { channel, type -> (streamSource.resolve(channel, type) as? MasterResult.Ready)?.url }`.
- `DebugScreen` states: signed out (shows `userCode` and `verificationUri` large, polls every `intervalSec`), list (focusable rows `displayName · category · viewers`, OK plays), player (`PlayerView` full screen via `AndroidView`, a corner label with `AdState`, Back returns to the list).

- [ ] **Step 1:** Implement, build, install (Task 2 commands).
- [ ] **Step 2:** On the Shield, with the remote (scrcpy window for screenshots): sign in by entering the code at twitch.tv/activate (Andrian does this on his phone). Expected: the list shows his followed live channels.
- [ ] **Step 3:** Open a channel. Expected: video plays; `adb logcat -s XtraTvAd` shows `publish` events. Most channels play a pre-roll for viewers without Turbo: expect `blocked_tail` or `waiting`, then `candidate_ready`/`alternate_active`, then `primary_restored`, and no ad on screen. Repeat on two more channels; note any failure with its log lines.
- [ ] **Step 4:** Commit `Add debug screen for the playback spike`.

### Task 8: Upstream tracking

**Files:**
- Create: `UPSTREAM.md` (table: our file → thiscallnet path at `2da1fc4da` → what was trimmed), `scripts/upstream-changes.ps1`

- [ ] **Step 1:** Script: `git fetch thiscallnet`, then `git log --oneline 2da1fc4da..thiscallnet/master -- <each mapped thiscallnet path>`, then `git diff --stat` over the same paths; paths read from the `UPSTREAM.md` table.
- [ ] **Step 2:** Run it. Expected: lists only commits after the pin (none, or the ones published since 2026-12-10).
- [ ] **Step 3:** Commit `Add upstream tracking for ported files`.

---

Next plans, after this one works on the Shield: Plan 2 module skeleton for features (Hilt, `FeatureEntry`, `SettingsSection`, design system from the mockups) and the Sign in, Following and Player screens; Plan 3 chat (IRC, BTTV/7TV/FFZ emotes, three chat positions) and Search; Plan 4 Settings, GitHub repository, release signing and the updater.
