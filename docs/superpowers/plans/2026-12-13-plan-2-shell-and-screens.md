# Plan 2: shell, design system and the first three screens

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace Plan 1's debug screen with the real app: a Hilt-wired shell that builds its navigation from feature modules, the OLED Material 3 Expressive design system from the mockups, and the Sign in, Following and Player screens, used with the remote only on the Shield.

**Architecture:** `app` is the shell (activity, `NavHost`, top navigation), knowing no feature by name: each `feature:*` module contributes a `FeatureEntry` to a Hilt `@IntoSet` set. Routes shared between features live in `core:navigation`, so features never depend on each other. Visual tokens and TV components live in `core:designsystem`; every value comes from the approved mockups in `design/xtra-tv.figcraft`.

**Tech Stack:** Kotlin 2.4.10, AGP 9.3.1, Compose BOM 2026.12.00 with Material 3 Expressive, Hilt with KSP 2.3.10, Navigation Compose 2.9.8 (type-safe routes), Coil 3.5.0, ZXing core, Media3 1.11.1 (exoplayer, hls, ui, session), Robolectric 4.18.1 with Compose UI tests.

**Spec:** `docs/superpowers/specs/2026-12-12-xtra-tv-design.md` (sections "Parts of the app", "Screens", "Verification"). Mockups: `design/xtra-tv.figcraft` (approved 2026-12-12). Plan 1: `docs/superpowers/plans/2026-12-12-plan-1-foundation-and-playback.md` and its ledger.

## Global Constraints

- Toolchain as Plan 1: Gradle 9.6.0, AGP 9.3.1 with built-in Kotlin, Kotlin 2.4.10, JDK 21, compileSdk 37.1, targetSdk 37, minSdk 26.
- Modules depend downwards only: `app` → `feature:*` → `core:*`; features never depend on each other.
- Every user-facing string in resources, inside its module: English in `values/`, Italian in `values-it/`. Code, comments, identifiers in English.
- Mockup units are px at 1920×1080; the Shield runs at density 2.0 (960×540 dp), so **dp = px / 2 and sp = px / 2**. Every size below is given in px from the mockup, then converted.
- OLED: `#000000` backgrounds; colour only on what has focus; overlays during playback hide themselves; no bright static element stays on screen while a stream plays.
- Never show an ad: when the splicer waits (`AdState.Waiting`), the player covers the video with the "Skipping an ad" screen.
- Never use Twitch's logo or glyph; the app mark is `Icon/Logo` from the mockups.
- No app screenshots in the repository. Screenshots for comparing with mockups go to the scratchpad only.
- Day-to-day device checks run on the Android TV emulator: AVD `XtraTV_API30` (image `system-images;android-30;android-tv;x86`, Android 11 like the Shield, 1920×1080, density 320). The Shield is used only for Task 9's final check, and only after asking Andrian (install, wake, `am start`, key presses): the TV is shared at home.
- Commits: sentence-case imperative, no AI attribution.

## Review Focus

1. **Focus lost or trapped with the D-pad.** Coming back from a stream, focus must return to the card that was opened, and every empty or error state must put focus on its button. Test in Task 7: `FollowingViewModelTest.remembersOpenedChannel` and `FollowingScreenTest.focusStartsOnFirstCard`; checked by remote in Task 9.
2. **Sign-in dropped while browsing** (refresh token refused, so the token store is cleared). Following must go back to Sign in, not loop on an error. Test in Task 7: `FollowingViewModelTest.unauthorizedLeadsToSignIn`.
3. **Stream ends while watching** (end of playlist, or the playlist answers 404). Expect "… is offline" with "Back to Following", not an endless spinner. Test in Task 8: `PlayerViewModelTest.endedStreamShowsOffline`.
4. **Long titles, names, big viewer counts and longer Italian strings.** Expect one-line ellipsis and compact numbers, never clipped layouts. Tests in Task 7: `FormatTest.viewersAreCompact` (EN and IT); checked visually in Task 9 with the Shield in Italian.
5. **The network drops during sign-in polling.** Expect the code to stay on screen and polling to continue, with a visible "Can't reach Twitch" line after three failures in a row, never a silent stall (Plan 1's debug screen hid these errors). Test in Task 6: `SignInViewModelTest.networkErrorsAreShownNotSwallowed`.

---

### Task 1: Build plumbing for Hilt, navigation and feature modules

**Files:**
- Modify: `gradle/libs.versions.toml`, `build.gradle.kts`, `settings.gradle.kts`
- Create: `build-logic/convention/src/main/kotlin/AndroidFeatureConventionPlugin.kt`, `build-logic/convention/src/main/kotlin/HiltConventionPlugin.kt` (register both in `build-logic/convention/build.gradle.kts`)
- Create: `core/navigation/build.gradle.kts`, `core/designsystem/build.gradle.kts`, `feature/signin/build.gradle.kts`, `feature/following/build.gradle.kts`, `feature/player/build.gradle.kts`

**Interfaces:**
- Produces: plugin ids `xtratv.hilt` (applies `com.google.dagger.hilt.android` and KSP, adds `hilt-android` and `ksp(hilt-compiler)`) and `xtratv.android.feature` (applies `xtratv.android.library`, `xtratv.android.compose` and `xtratv.hilt`; adds `core:navigation`, `core:designsystem`, `hilt-navigation-compose`, `lifecycle-viewmodel-compose`, and test dependencies `compose-ui-test-junit4`, `compose-ui-test-manifest`, `coroutines-test`).

- [ ] **Step 1: Resolve versions.** Use thiscallnet's where it has them: Coil `3.5.0`, KSP `2.3.10`, Navigation `2.9.8`, Media3 `1.11.1`. For Dagger/Hilt, `androidx.hilt:hilt-navigation-compose` and `com.google.zxing:core`, take the latest stable release from Maven Central's `maven-metadata.xml`. Add to the catalog: `hilt-android`, `hilt-compiler`, `hilt-android-testing`, `hilt-navigation-compose`, `navigation-compose`, `coil-compose`, `coil-network-okhttp`, `zxing-core`, `media3-session`, `compose-ui-test-junit4`, `compose-ui-test-manifest`, `lifecycle-viewmodel-compose`; plugins `hilt` and `ksp` declared at the root with `apply false` (Plan 1's pattern).
- [ ] **Step 2: Write the two convention plugins and the five module build files** (namespace from the path, as `xtraTvNamespace()` already does). `settings.gradle.kts` includes `:core:navigation`, `:core:designsystem`, `:feature:signin`, `:feature:following`, `:feature:player`. `app` applies `xtratv.hilt` and depends on the three features.
- [ ] **Step 3: Verify the build configures and compiles with Hilt.**
  Run: `./gradlew :app:assembleDebug --console=plain`
  Expected: `BUILD SUCCESSFUL`, with `:app:hiltJavaCompileDebug` (or `kspDebugKotlin`) in the task list.
  If the Hilt Gradle plugin refuses AGP 9.3.1, stop and ledger a ruling: fall back to a hand-written `AppGraph` that still collects `FeatureEntry`s as a `Set`, keeping every interface in this plan the same.
- [ ] **Step 4: Commit** — `git commit -m "Add Hilt, navigation and feature module plumbing"`

### Task 2: Feature extension point and the shell

**Files:**
- Create: `core/navigation/src/main/kotlin/io/github/andrianleah/xtratv/core/navigation/FeatureEntry.kt`, `Routes.kt`
- Create: `app/src/main/kotlin/io/github/andrianleah/xtratv/XtraTvApp.kt` (`@HiltAndroidApp`), `app/src/main/kotlin/io/github/andrianleah/xtratv/shell/Shell.kt`
- Modify: `app/src/main/AndroidManifest.xml` (application name), `app/src/main/kotlin/io/github/andrianleah/xtratv/MainActivity.kt` (`@AndroidEntryPoint`)
- Test: `app/src/test/kotlin/io/github/andrianleah/xtratv/shell/ShellTest.kt`

**Interfaces:**
- Produces (in `core:navigation`):
  - `@Serializable data object SignInRoute`, `@Serializable data object FollowingRoute`, `@Serializable data class PlayerRoute(val login: String, val master: String? = null)`.
  - `data class TopNavItem(val route: Any, @StringRes val label: Int, @DrawableRes val icon: Int, val order: Int)`.
  - `interface FeatureEntry { val topNavItem: TopNavItem? get() = null; fun NavGraphBuilder.register(navController: NavController) }`.
- Produces (in `app`): `fun topNavigation(entries: Set<FeatureEntry>): List<TopNavItem>` (non-null items sorted by `order`); `fun startRoute(signedIn: Boolean): Any` (`FollowingRoute` when signed in, else `SignInRoute`).

- [ ] **Step 1: Write the failing tests** in `ShellTest`:
  - `topNavigationSortsByOrderAndSkipsEntriesWithoutItem`: entries with items at orders 2 and 1 plus one without an item → labels in order 1, 2; size 2.
  - `startRouteDependsOnSignIn`: `startRoute(true) == FollowingRoute`, `startRoute(false) == SignInRoute`.
- [ ] **Step 2: Run them.** `./gradlew :app:testDebugUnitTest --console=plain` — Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** `FeatureEntry`, the routes, `topNavigation`, `startRoute`, and `Shell(entries: Set<FeatureEntry>, signedIn: Boolean)`: a `NavHost` whose start destination is `startRoute(signedIn)` and that calls `register` on every entry. `MainActivity` injects `Set<@JvmSuppressWildcards FeatureEntry>`. Debug builds only: the intent extras `channel` and `master` (Plan 1's test hooks) navigate to `PlayerRoute(channel, master)` after start.
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the feature extension point and the navigation shell"`

### Task 3: Twitch data for the screens

**Files:**
- Modify: `core/model/src/main/kotlin/io/github/andrianleah/xtratv/core/model/LiveStream.kt` (add `colorHex: String?`)
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/GqlClient.kt`, `DeviceCodeAuth.kt`, `TokenProvider.kt`
- Test: `core/twitch/src/test/kotlin/io/github/andrianleah/xtratv/core/twitch/GqlClientTest.kt`; fixtures in `core/twitch/src/test/resources/gql/` (`followed_*.json` gain `primaryColorHex`; new `stream_info.json`, `stream_info_offline.json`, `stream_info_unknown.json`)

**Interfaces:**
- Consumes: Plan 1's `GqlClient`, `DeviceCodeAuth`, `TokenProvider`, `AuthToken`.
- Produces (in `core:twitch`):
  - `interface FollowedLiveSource { suspend fun followedLive(): List<LiveStream> }` and `interface StreamInfoSource { suspend fun streamInfo(login: String): LiveStream? }`, both implemented by `GqlClient`.
  - `interface DeviceSignIn { suspend fun start(): DeviceCode; suspend fun poll(code: DeviceCode): PollResult }`, implemented by `DeviceCodeAuth`.
  - `interface MasterResolver { suspend fun resolve(login: String, playerType: String = "site"): MasterResult }`, implemented by `StreamSource`.
  - `interface TokenStore : TokenProvider { suspend fun save(token: AuthToken); suspend fun clear(); fun signedIn(): Boolean }`.

- [ ] **Step 1: Write the failing tests** in `GqlClientTest`:
  - `followedLiveReadsChannelColour`: the single-channel fixture with `"primaryColorHex":"FF90B3"` maps to `colorHex == "FF90B3"`; a channel without it maps to `null`.
  - `followedLiveSendsPlainQueryWithColour`: the request body has a `"query"` field containing `followedLiveUsers` and `primaryColorHex`, and no `persistedQuery`.
  - `streamInfoMapsFields`: `stream_info.json` → login, display name, title, category, viewers, `startedAt`, `colorHex`, avatar URL.
  - `streamInfoIsNullWhenOfflineOrUnknown`: `"stream":null` → `null`; `"user":null` → `null`.
  - Existing paging and 401 tests keep passing on the new query.
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement.** Both queries are plain GraphQL text (checked live on 2026-12-13 with the TV client ID: `user(login:)` answers `primaryColorHex`, `stream:null` when offline, `user:null` when unknown). Followed: `currentUser { followedLiveUsers(first: 100, after: $cursor) { edges { cursor node { id login displayName profileImageURL(width: 70) primaryColorHex stream { title viewersCount createdAt game { displayName } previewImageURL(width: 640, height: 360) } } } pageInfo { hasNextPage } } }`. Stream info: the same node fields under `user(login: $login)`. Remove `FOLLOWING_LIVE_HASH`. `DeviceCodeAuth` implements `DeviceSignIn`.
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS, every Plan 1 test included.
- [ ] **Step 5: Commit** — `git commit -m "Read channel colours and stream details with plain queries"`

### Task 4: App wiring and the token store

**Files:**
- Create: `app/src/main/kotlin/io/github/andrianleah/xtratv/di/TwitchModule.kt`, `PlayerModule.kt`
- Move: `app/.../debug/PrefsTokenProvider.kt` → `app/.../auth/PrefsTokenStore.kt` (implements `TokenStore`); its test moves to `app/src/test/kotlin/io/github/andrianleah/xtratv/auth/PrefsTokenStoreTest.kt`
- Delete: `app/src/main/kotlin/io/github/andrianleah/xtratv/debug/` (`AppGraph.kt`, `DebugScreen.kt`)
- Test: `app/src/test/kotlin/io/github/andrianleah/xtratv/auth/PrefsTokenStoreTest.kt`

**Interfaces:**
- Consumes: Task 3's interfaces; Plan 1's `StreamSource.resolveAnonymously`, `LivePlayer`.
- Produces (Hilt, `@Singleton`): `OkHttpClient`, the persisted 32-hex device id, `DeviceSignIn`, `TokenStore`/`TokenProvider` (same instance), `GqlClient` bound as `FollowedLiveSource` and `StreamInfoSource`, `StreamSource` (also bound as `MasterResolver`), `CandidateMasterSource` (anonymous, as Plan 1), and one `LivePlayer` for the app.

- [ ] **Step 1: Write the failing test** `signedInFollowsStoredToken` in `PrefsTokenStoreTest`: `signedIn()` is false on empty prefs, true after `save`, false after `clear`. Plan 1's three refresh tests stay.
- [ ] **Step 2: Run it.** `./gradlew :app:testDebugUnitTest --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement** the move, `signedIn()`, and the two Hilt modules, then delete the debug package. `MainActivity` passes `tokenStore.signedIn()` to `Shell`.
- [ ] **Step 4: Run the whole suite.** `./gradlew :core:twitch:test :core:adblock:testDebugUnitTest :core:player:testDebugUnitTest :app:testDebugUnitTest --console=plain` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Wire Twitch and the player through Hilt"`

### Task 5: Design system

**Files:**
- Create in `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/`: `Tokens.kt`, `FocusTones.kt`, `Theme.kt`, `StreamCard.kt`, `TopNavigation.kt`, `PillButton.kt`, `StateMessage.kt`, `SidePanel.kt`, `Chips.kt`
- Create: `core/designsystem/src/main/res/font/` (`bricolage_grotesque_bold.ttf`, `rethink_sans_medium.ttf`, `rethink_sans_semibold.ttf`, `rethink_sans_bold.ttf`), `core/designsystem/src/main/res/drawable/ic_*.xml` (from the mockup's `Icon/*` components), `third_party/fonts/OFL-BricolageGrotesque.txt`, `third_party/fonts/OFL-RethinkSans.txt`
- Test: `core/designsystem/src/test/kotlin/io/github/andrianleah/xtratv/core/designsystem/FocusTonesTest.kt`, `StreamCardTest.kt`

**Interfaces:**
- Produces:
  - `data class FocusTones(val container: Color, val shape: Color, val onShape: Color, val text: Color)` and `fun focusTones(brand: Color): FocusTones`.
  - `fun brandColor(hex: String?): Color` (Twitch purple `#9146FF` when null or invalid).
  - `@Composable fun XtraTvTheme(content: @Composable () -> Unit)`.
  - `@Composable fun StreamCard(stream: LiveStream, onClick: () -> Unit, modifier: Modifier = Modifier)`.
  - `TopNavigation(items: List<TopNavItem>, selected: Any, onSelect: (TopNavItem) -> Unit)`, `PillButton(text, onClick)`, `StateMessage(icon, title, body, buttons)`, `SidePanel(title, content)`, `LiveBadge()`, `OverlayChip(text, dotColor)`.

- [ ] **Step 1: Write the failing tests.**
  - `FocusTonesTest.twitchPurpleMatchesMockup`: `focusTones(Color(0xFF9146FF))` → container `#261A3A`, shape `#AD74FF`, onShape `#1A0D2E`, text `#F2E9FF` (each channel within ±1).
  - `FocusTonesTest.brandColorFallsBackToPurple`: `brandColor(null)`, `brandColor("zz")` → `#9146FF`; `brandColor("FF90B3")` → `#FF90B3`.
  - `StreamCardTest.showsNameTitleAndCategory` (Robolectric + Compose test rule, `@Config(sdk = [35])`): the card shows the display name, title and category, and is focusable (`requestFocus` → `assertIsFocused`).
- [ ] **Step 2: Run them.** `./gradlew :core:designsystem:testDebugUnitTest --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement.** The values, from the mockup (px → dp):
  - **Tones** (`focusTones`): container = brand mixed 84 % toward `#121214`; shape = brand mixed 25 % toward white; onShape = brand × 0.18; text = brand mixed 88 % toward white.
  - **Colours:** background `#000000`; surface `#121214`; toolbar `#141416`; text `#EDEDF0`; secondary `#8E8E96`; tertiary `#6E6E76`; meta `#A8A8B0`; live red `#E5484D`; viewer dot `#FF4D6A`; ad-free dot `#7EE2A8`; icon circle `#1E1E22`; divider `#1C1C20`.
  - **Type** (px → sp): display Bricolage Grotesque Bold 64/76/48/44/34/120; body Rethink Sans Medium 30/26/24/22/20; labels SemiBold 26/24/23/20.
  - **StreamCard**, Default: 398×327 px, column gap 16; preview 398×224 px (16:9), radius 24; chips black at 65 %, radius 10, padding 4/10, viewers chip with a 10 px dot; info row with gap 16, avatar 52 px circle, name SemiBold 24 `#EDEDF0`, title 22 `#8E8E96`, category 22 `#6E6E76`, all one line with ellipsis.
  - **StreamCard**, Focused: grows by 14 px each side to 426×355 px, radius 38; container = tones.container; drop shadow in the brand colour at 22 % alpha, blur 56 px; avatar becomes a rounded square with radius 18; size animated with an expressive spring (`MaterialTheme.motionScheme.defaultSpatialSpec()`).
  - **TopNavigation:** pill `#141416`, padding 8, gap 6; items 68 px tall, radius 34; the focused item turns `#EDEDF0` with `#111113` text and icon, shows its label (SemiBold 23), padding 22/26; the others show only the icon in `#A8A8B0`.
  - **PillButton:** 76 px tall, radius 38, padding 44, `#EDEDF0` fill when focused (text `#111113`), `#141416` otherwise.
  - **Fonts:** Rethink Sans from `C:\Windows\Fonts\RethinkSans-{Medium,SemiBold,Bold}.ttf`; Bricolage Grotesque Bold and its `OFL.txt` from the canvas-design skill's `canvas-fonts` folder on this PC. Rethink Sans' licence: the SIL OFL 1.1 text with the copyright line read from the font's name table (nameID 0). Both are OFL 1.1, so bundling them is allowed.
  - **Icons:** export each `Icon/*` component with `figcraft-cli export --node <id> --format svg` and convert it to a vector drawable.
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the design system from the mockups"`

### Task 6: Sign in

**Files:**
- Create in `feature/signin/src/main/kotlin/io/github/andrianleah/xtratv/feature/signin/`: `SignInViewModel.kt`, `SignInScreen.kt`, `SignInEntry.kt` (`FeatureEntry`, no top item), `Qr.kt`
- Create: `feature/signin/src/main/res/values/strings.xml`, `values-it/strings.xml`
- Test: `feature/signin/src/test/kotlin/io/github/andrianleah/xtratv/feature/signin/SignInViewModelTest.kt`, `QrTest.kt`

**Interfaces:**
- Consumes: `DeviceSignIn`, `TokenStore` (Task 3), `SignInRoute`, `FollowingRoute` (Task 2).
- Produces:
  - `sealed interface SignInState { data object Requesting; data class Showing(val code: DeviceCode, val expiresAtEpochSec: Long, val unreachable: Boolean); data class Expired(val code: DeviceCode); data object Failed; data object Done }`.
  - `fun countdown(nowEpochSec: Long, expiresAtEpochSec: Long): String` (`"29:41"`).
  - `fun qrMatrix(text: String, sizePx: Int): BitMatrix`.

- [ ] **Step 1: Write the failing tests** (`runTest`, virtual time; fake `DeviceSignIn` and in-memory `TokenStore`):
  - `pendingThenSuccessSavesTokenAndFinishes`: polls answer Pending, Pending, Success → state `Done`, token saved, three polls spaced by `intervalSec`.
  - `slowDownAddsFiveSeconds`: after SlowDown, the next poll comes `interval + 5` s later.
  - `expiredShowsNewCodeAndNewCodeRestarts`: Expired → `Expired(code)`; `newCode()` → `Requesting`, then `Showing` with the second code.
  - `deniedOrStartFailureFails`: Denied → `Failed`; `start()` throwing → `Failed`; `retry()` from `Failed` → `Requesting`.
  - `networkErrorsAreShownNotSwallowed` (Review Focus 5): three `IOException` polls in a row → `Showing(…, unreachable = true)`, and polling continues; the next Pending → `unreachable = false`.
  - `countdownFormatsMinutesAndSeconds`: `countdown(0, 1781)` → `"29:41"`, `countdown(0, 5)` → `"0:05"`, past expiry → `"0:00"`.
  - `QrTest.encodesVerificationUri`: `qrMatrix("https://www.twitch.tv/activate?device-code=ABCD", 348)` has width and height 348.
- [ ] **Step 2: Run them.** `./gradlew :feature:signin:testDebugUnitTest --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement.** Screen as mockups `Sign in` and `Sign in · code expired`:
  - Logo mark 112 px, radius 36, `#AD74FF`, at 116,110.
  - Title "Sign in to Twitch" (76), then two numbered steps (30): "On your phone, open twitch.tv/activate" and "Enter this code".
  - Code panel 890×204 px, `#121214`, radius 40, padding 30/56; code in Bricolage 120 `#F2E9FF`, shown as `XXXX-XXXX`.
  - Waiting row with Material 3 Expressive `LoadingIndicator` (48 px, `#AD74FF`): "Waiting for you to confirm on twitch.tv" (26) and "The code expires in %s" (22).
  - QR panel 460 px white, radius 44, QR 348 px of `DeviceCode.verificationUri`, caption "Or scan with your phone".
  - Expired: code and QR at 30 % and 12 % opacity, "This code expired", "Codes last 30 minutes. Get a new one to try again.", and a focused "New code" `PillButton`.
  - `unreachable` replaces the waiting line with "Can't reach Twitch. Still trying…".
  - `Done` navigates to `FollowingRoute`, popping `SignInRoute`.
  - Italian strings: "Accedi a Twitch", "Sul telefono, apri twitch.tv/activate", "Inserisci questo codice", "In attesa della conferma su twitch.tv", "Il codice scade tra %s", "Oppure inquadralo con il telefono", "Questo codice è scaduto", "I codici durano 30 minuti. Chiedine uno nuovo per riprovare.", "Nuovo codice", "Impossibile raggiungere Twitch. Riprovo…".
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the Sign in screen"`

### Task 7: Following

**Files:**
- Create in `feature/following/src/main/kotlin/io/github/andrianleah/xtratv/feature/following/`: `FollowingViewModel.kt`, `FollowingScreen.kt`, `FollowingEntry.kt` (top item: `Icon/Following`, order 0), `Format.kt`
- Create: `feature/following/src/main/res/values/strings.xml`, `values-it/strings.xml`
- Test: `feature/following/src/test/kotlin/io/github/andrianleah/xtratv/feature/following/FollowingViewModelTest.kt`, `FormatTest.kt`, `FollowingScreenTest.kt`

**Interfaces:**
- Consumes: `FollowedLiveSource`, `TokenStore`, `StreamCard`, `TopNavigation`, `StateMessage`, `PlayerRoute`, `SignInRoute`.
- Produces:
  - `sealed interface FollowingState { data object Loading; data class Live(val streams: List<LiveStream>); data object NobodyLive; data class Unreachable(val retryInSec: Int); data object SignedOut }`.
  - `FollowingViewModel.opened(login)`, with `lastOpened: String?` kept in `SavedStateHandle`.
  - `fun formatViewers(count: Int, locale: Locale): String` and `fun formatUptime(startedAt: Instant?, now: Instant): String`.

- [ ] **Step 1: Write the failing tests.**
  - `FormatTest.viewersAreCompact` (Review Focus 4): 740 → `"740"`; 4200 → `"4.2K"` in English and `"4,2K"` in Italian; 12 345 → `"12.3K"`; 1 250 000 → `"1.3M"`.
  - `FormatTest.uptimeIsHoursMinutesSeconds`: 1 h 12 min 3 s → `"1:12:03"`; 12 min 3 s → `"12:03"`; null → `""`.
  - `FollowingViewModelTest.loadingThenLive`; `nobodyLiveWhenEmpty`.
  - `FollowingViewModelTest.unreachableRetriesAfterTenSeconds`: an `IOException` → `Unreachable(10)`; after 10 virtual seconds it loads again.
  - `FollowingViewModelTest.unauthorizedLeadsToSignIn` (Review Focus 2): `TwitchHttpException(401)` with `signedIn()` false → `SignedOut`.
  - `FollowingViewModelTest.refreshesEveryMinute`: while active, the source is called again after 60 virtual seconds.
  - `FollowingViewModelTest.remembersOpenedChannel` (Review Focus 1): `opened("luna")` → `lastOpened == "luna"` survives a new view model built on the same `SavedStateHandle`.
  - `FollowingScreenTest.focusStartsOnFirstCard` (Review Focus 1): with three streams, the first card is focused.
- [ ] **Step 2: Run them.** `./gradlew :feature:following:testDebugUnitTest --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement.** Screens as mockups `Following`, `Following · loading`, `Following · nobody live` and `Following · can't reach Twitch`:
  - Header: title "Following" (Bricolage 64) at 116,84; subtitle "%d channels live" (26, plural) at 120,168; `TopNavigation` right-aligned at y 92 with a 116 px right margin.
  - Grid: `LazyVerticalGrid(GridCells.Fixed(4))`, start padding 116 px, columns 430 px apart (32 px gap), rows 362 px apart; the first row starts at y 240 and the third row peeks.
  - Preview: `previewUrl` loaded with Coil 640×360 into the 16:9 slot, with a `#121214` placeholder; viewers and uptime chips on it.
  - Behaviour: clicking a card calls `opened(login)` and navigates to `PlayerRoute(login)`; on return, focus goes to `lastOpened`'s card.
  - Empty and error states: a centred `StateMessage` (104 px icon circle `#1E1E22`, title 44, body 26). Unreachable shows "Try again" (focused). `SignedOut` navigates to `SignInRoute`.
  - The mockups' "Search" and "Settings" buttons wait for Plans 3 and 4.
  - Italian strings: "Seguiti", "%d canali in diretta", "Nessun canale seguito è in diretta", "Cerca un canale o una categoria per guardare qualcosa ora.", "Impossibile raggiungere Twitch", "Controlla la connessione di rete della Shield. Riprovo tra %d secondi.", "Riprova".
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the Following grid"`

### Task 8: Player

**Files:**
- Modify in `core/player/src/main/kotlin/io/github/andrianleah/xtratv/core/player/`: `LivePlayer.kt` (qualities, MediaSession, ended events), `AdState.kt` (`AlternateSource` gains `frameRate: Float?`)
- Create: `core/player/src/main/kotlin/io/github/andrianleah/xtratv/core/player/Quality.kt`, `LiveStreamPlayer.kt`
- Modify: `app/src/main/kotlin/io/github/andrianleah/xtratv/di/PlayerModule.kt` (bind `LiveStreamPlayer` to the app's `LivePlayer`)
- Create in `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/`: `PlayerViewModel.kt`, `PlayerUi.kt`, `PlayerScreen.kt`, `PlayerEntry.kt` (no top item)
- Create: `feature/player/src/main/res/values/strings.xml`, `values-it/strings.xml`
- Test: `core/player/src/test/kotlin/io/github/andrianleah/xtratv/core/player/QualityTest.kt`, `LivePlayerTest.kt`; `feature/player/src/test/kotlin/io/github/andrianleah/xtratv/feature/player/PlayerViewModelTest.kt`, `PlayerUiTest.kt`

**Interfaces:**
- Consumes: `LivePlayer` (one per app, from Task 4), `MasterResolver` and `StreamInfoSource` (Task 3), `PlayerRoute`, `SidePanel`, `OverlayChip`, `LiveBadge`, `PillButton`.
- Produces:
  - In `core:player`: `interface LiveStreamPlayer { val adState: StateFlow<AdState>; val qualities: StateFlow<List<Quality>>; val ended: Flow<Unit>; fun play(channel: String, masterUrl: String); fun stop(); fun selectQuality(quality: Quality?) }`, implemented by `LivePlayer` (which still exposes `player: ExoPlayer` for the `PlayerView`); the view model sees only the interface, so its tests use a fake. `data class Quality(val height: Int, val frameRate: Float)`; `fun qualityLabels(qualities: List<Quality>): List<String>`; `LivePlayer.qualities: StateFlow<List<Quality>>`; `LivePlayer.selectQuality(quality: Quality?)` (null = Auto); `LivePlayer.ended: Flow<Unit>`.
  - In `feature:player`: `sealed interface PlayerState { data object Opening; data class Playing(val info: LiveStream?); data class Offline(val login: String); data object Failed }`; `enum class Panel { None, Quality, Info }`; `data class PlayerUi(val controlsVisible: Boolean, val panel: Panel)` with `fun PlayerUi.on(event: UiEvent): Pair<PlayerUi, Boolean>` (the Boolean means "leave the screen").

- [ ] **Step 1: Write the failing tests.**
  - `QualityTest.labelsMatchMockup`: [1080/60, 720/60, 720/30, 480/30, 360/30, 160/30] → `["1080p60", "720p60", "720p30", "480p", "360p", "160p"]`. The frame rate is shown when it is 50 or more, or when another quality shares the height.
  - `LivePlayerTest.selectQualityCapsVideoHeight`: `selectQuality(Quality(720, 60f))` → `trackSelectionParameters.maxVideoHeight == 720` and `minVideoHeight == 720`; `selectQuality(null)` clears both.
  - `PlayerUiTest`: OK shows the controls; `Tick(5 s)` without input hides them; `Open(Quality)` → panel Quality; Back with a panel → panel None and stay; Back without a panel → leave.
  - `PlayerViewModelTest.opensResolvedStream`: `MasterResult.Ready` → `LivePlayer.play` called, state `Playing(info)`.
  - `PlayerViewModelTest.offlineOnOpen`: `MasterResult.Offline` → `Offline(login)`.
  - `PlayerViewModelTest.endedStreamShowsOffline` (Review Focus 3): playing, then `ended` emits and a re-resolve answers Offline → `Offline(login)`.
  - `PlayerViewModelTest.debugMasterSkipsResolve`: `PlayerRoute(login, master = "https://x")` plays that URL without calling `resolve`.
- [ ] **Step 2: Run them.** `./gradlew :core:player:testDebugUnitTest :feature:player:testDebugUnitTest --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement.** Plan 2 has no chat, so the player is the full-size layout of mockup `Player · chat over video, solid` without its chat column:
  - Overlay, shown with the controls: bottom scrim gradient; LIVE badge (`#E5484D`, Rethink Sans Bold 20) at 116,72; avatar 96 px, radius 32, brand colour at 116,836; channel (Bricolage 48) at 236,826; title (24, 78 % opacity, one line) at 236,888; meta "category · N viewers · h:mm:ss" (22, `#A8A8B0`) at 236,928.
  - Controls: a pill centred at y 968 with Quality (current label) and Info. The Chat button arrives in Plan 3.
  - OK shows the controls and Back follows `PlayerUi`; controls hide after 5 s.
  - Quality panel (mockup `Player · quality picker`): side panel 479 px on the right, title "Quality" (44), rows (28): "Auto" with "now %s", then `qualityLabels`, the first suffixed " · Source". Not in Plan 2: "Audio only", and the "Saved as your default for this channel" line (needs Plan 4's settings).
  - Info panel: the same side panel, with the full title, category, viewers, uptime and start time.
  - `AdState.Waiting` → the "Skipping an ad" cover from mockup `Player · skipping an ad`, full screen, opaque black: a 72 px star in `#AD74FF`, "Skipping an ad" (48), "Looking for an ad-free copy of the stream. Usually a few seconds." (26).
  - `AdState.AlternateSource` → chip "Ad skipped · ad-free copy, %s" (`#1A1A1E`, dot `#7EE2A8`, SemiBold 20) at the top right, 116 px margins; it hides with the controls after 5 s and returns when the source changes.
  - Offline (mockup `Player · stream ended`): "%s is offline", "The stream has ended.", and a focused "Back to Following" button.
  - From Plan 1, kept: the screen stays on while the player is shown (`LocalView.keepScreenOn` in a `DisposableEffect`); on stop the stream stops, and on start the channel reopens with a fresh token.
  - `LivePlayer` gets a Media3 `MediaSession`, so the remote's play/pause key works; resuming jumps to the live edge.
  - Italian strings: "Qualità", "Automatica", "ora %s", "Sorgente", "Informazioni", "Salto la pubblicità", "Cerco una copia del live senza pubblicità. Di solito bastano pochi secondi.", "Pubblicità saltata · copia senza pubblicità, %s", "%s è offline", "La diretta è terminata.", "Torna ai Seguiti", "spettatori".
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the Player screen"`

### Task 9: On the emulator, then on the Shield

**Files:** none (results go to the plan's ledger; screenshots to the scratchpad only).

- [ ] **Step 1: Run the full suite and `:app:assembleDebug`.** Expected: every test passes; the APK builds.
- [ ] **Step 2: On the emulator** (`emulator -avd XtraTV_API30`, adb serial `emulator-5554`), install and drive the steps below with `adb shell input keyevent` (DPAD_*, DPAD_CENTER, BACK). Sign-in needs Andrian to enter the code once. Expected: each step works; fix failures test-first. Then ask Andrian whether the Shield is free, and install there with `adb -s 192.168.1.142:5555 install -r`. Expected: `Success`.
- [ ] **Step 3: Check on the Shield with Andrian, by remote only:**
  - Launch from the launcher → Sign in shows a code and a QR.
  - He confirms on his phone → Following shows his live channels with previews and colours.
  - D-pad moves focus card by card, and up reaches the toolbar.
  - OK opens a stream: the controls show and then hide; the quality panel switches quality; Back closes the panel, then leaves.
  - Back on Following, focus is on the opened card.
  - Sleep and wake: the stream stops, then reopens.
  Expected: each step works; any failure is fixed test-first before continuing.
- [ ] **Step 4: Compare each screen with its mockup.** Take `adb exec-out screencap -p` to the scratchpad for Sign in, Following, Player with controls, Quality, and one empty state; check spacing, sizes, colours and focus against the frames named above. Repeat with the Shield set to Italian. Expected: differences fixed, or ledgered as rulings.
- [ ] **Step 5: Ad check.** Run `adhunt.py` and the `master` extra as in Plan 1, then watch the "Skipping an ad" cover and the "Ad skipped" chip on screen. Expected: no ad frame visible.
- [ ] **Step 6: Commit any fixes** (one commit per fix, each with its failing test) and write the ledger's Task 9 line.
