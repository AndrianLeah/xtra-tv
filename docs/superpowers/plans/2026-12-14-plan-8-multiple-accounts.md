# Plan 8: multiple accounts

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Several people signed in on one TV, each with their own Twitch account, Following, settings, resume points and playback token; "Who's watching?" at start (skipped with one person or a fixed startup person, and shown again after 30 minutes away); a picture in the top bar to switch; plus the back-stack fix for past broadcasts and clips.

**Architecture:** A new `core:accounts` owns the people list (`People`, in SharedPreferences), the start rule, and the per-person sign-in (`CurrentTokens`, `PeopleAdder`, `IdentityRefresh`). Today's interfaces keep their shape and resolve to the current person: `SettingsStore` becomes a `ScopedSettingsStore` (person or TV scope per setting), `ResumePositions` a `CurrentResumePositions`, `TokenStore` a `CurrentTokens`. `app` opens only the current person's DataStore files (`PersonData`), moves the 0.2.x data to the first person (`LegacyMove`), and runs the start rule in the shell; `feature:signin` draws "Who's watching?", Sign in with a way back, and the new Account rows.

**Tech Stack:** Kotlin 2.4.10, AGP 9.3.1, Gradle 9.6.0, JDK 21, Hilt 2.61, DataStore Preferences over Okio, SharedPreferences, kotlinx.serialization, Coil 3.5, OkHttp 5.4 + MockWebServer, Compose + Robolectric 4.18.1.

**Spec:** `docs/superpowers/specs/2026-12-14-multiple-accounts-design.md` (approved by Andrian on 2026-12-14). The main design: `docs/superpowers/specs/2026-12-12-xtra-tv-design.md`.

## Before you start (you may be a different Claude account)

- Call `memory_context` on the `memory` MCP server and read `projects/xtra-tv.md`, above all "Handoff: where things stand" and "Plan 7 done". Andrian writes in Italian: answer him in Italian. Code, commits and docs are in English.
- Repo `F:\Progetti\xtra-tv`, branch `main`, worked on directly as Plans 1–7 were. Remote `origin` = `github.com/AndrianLeah/xtra-tv`; push only with his OK, only `main` and release tags. `gh` in Claude's shell defaults to the `thiscallnet` remote: always pass `--repo AndrianLeah/xtra-tv`.
- Shell setup (Git Bash): `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.10002-hotspot"`; Android SDK `F:\Android\Sdk`; ADB `C:/Users/Andrian/AppData/Local/Microsoft/WinGet/Packages/Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe/platform-tools/adb.exe` with `export MSYS_NO_PATHCONV=1` and `F:/…` paths.
- The full suite (run before every commit; redirect it to a file and read the tail; from Task 3 on add `:core:accounts:testDebugUnitTest`):
  `./gradlew :core:twitch:test :core:adblock:testDebugUnitTest :core:player:testDebugUnitTest :core:designsystem:testDebugUnitTest :core:chat:test :core:settings:testDebugUnitTest :core:update:testDebugUnitTest :feature:signin:testDebugUnitTest :feature:following:testDebugUnitTest :feature:player:testDebugUnitTest :feature:search:testDebugUnitTest :feature:settings:testDebugUnitTest :feature:browse:testDebugUnitTest :feature:channel:testDebugUnitTest :feature:update:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --console=plain` (331 tests at the start of this plan).
- Ledger: run the executing skill's `sdd-workspace` script on this plan; it gives `.superpowers/sdd/2026-12-14-plan-8-multiple-accounts/`. Plans 5 and 6's ledgers sit next to it and show the format.

## Global Constraints

- A person is a Twitch account. Per person: the sign-in, every setting except the TV's, the resume points, the playback token. Per TV: the people list and order, "At start", who watched last, the automatic update switch (`update.auto`), the device id sent to Twitch (`device_id` in SharedPreferences `xtratv_auth`).
- At most **5** people (`MAX_PEOPLE = 5`). A new person starts with the default settings.
- Start rule: nobody → Sign in; one person (who does not need to sign in again) → straight in; "At start" = "Open as <person>" and that person does not need to sign in again → straight in as them; otherwise → "Who's watching?", focus on whoever watched last.
- "Start" is also coming back after **at least 30 minutes** away (`START_AGAIN_AFTER_MS = 1_800_000`): the rule runs again with nothing left in the back stack and no stream reopening. Back sooner, everything is where it was. A cold start always runs the rule.
- "At start" names a fixed person, never "whoever watched last"; when that person is removed it falls back to "Ask who's watching".
- Files: people list in SharedPreferences `xtratv_people`; each person's sign-in in SharedPreferences `xtratv_auth_<id>`; each person's DataStores at `files/datastore/people/<id>/settings.preferences_pb` and `files/datastore/people/<id>/vod_positions.preferences_pb`; the TV's settings stay in today's `files/datastore/settings.preferences_pb`. Only the current person's DataStores are open (DataStore allows one instance per file).
- Upgrading from 0.2.x moves today's sign-in, settings and resume points to the first person, without network and without signing in again.
- Sign out removes the current person only, after a confirmation; a person Twitch refused stays, marked "Sign in again", and can be removed with "Remove from this TV".
- Chat, emotes and badges stay anonymous and do not depend on the person.
- UI copy in English (`values/`) and Italian (`values-it/`), exactly: "Who's watching?" / "Chi guarda?"; "Add" / "Aggiungi"; "Add person" / "Aggiungi persona"; "At start" / "All'avvio"; "Ask who's watching" / "Chiedi chi guarda"; "Open as %1$s" / "Entra come %1$s"; "Sign in again" / "Accedi di nuovo"; "Remove from this TV" / "Rimuovi da questa TV"; "Sign out %1$s? Their settings and resume points on this TV are deleted." / "Uscire da %1$s? Le sue impostazioni e i punti di ripresa su questa TV vengono cancellati."; "Cancel" / "Annulla". "Sign out" / "Esci" and "Signed in as" already exist.
- OLED look; every new UI element is drawn in the FigCraft mockups and approved by Andrian before any UI code.
- Modules keep one job each, dependencies point down (`app` → `feature:*` → `core:*`, core may use core), features only through extension points; test-first; full suite green before every commit; commits carry no AI attribution (no `Co-Authored-By`, no "Generated with").
- Devices: day-to-day checks on the emulator AVD `XtraTV_API30` (pick the serial whose `adb -s <s> emu avd name` is `XtraTV_API30`; never touch `ShieldLauncherTV`; cold boot with `-no-snapshot-load -no-snapshot-save` if streams fail to open). The Shield (`192.168.1.142:5555`) only after asking Andrian each time: the TV is shared at home. On the Shield use `screencap`, `top` and `dumpsys meminfo` only, never `uiautomator`. Never sign anything out on a device without asking; never change the IME, launcher or accessibility settings. A second Twitch account on a device needs a person to scan the QR: ask Andrian.

## Review Focus

1. Upgrading with the TV offline: the first person exists without a name yet and the app still plays with the old token; the name comes at the next start that reaches Twitch (Task 4 `theMoveWorksOffline`, `aPersonWithoutIdentityGetsOne`).
2. The startup person later needs to sign in again: the app asks instead of entering a signed-out account (Task 3 `aFixedPersonWhoMustSignInAgainAsks`).
3. Signing out with others left: the start rule decides the next screen, never a Following with no one (Task 7 `signOutWithOthersLeftFollowsTheStartRule`).
4. Coming back after 30 minutes while a live or a past broadcast was open: nothing reopens it, the rule runs with an empty back stack (Task 8 `awayLongerThanHalfAnHourStartsAgain`, and the emulator check in Task 9).
5. A switch never shows the previous person's data: Following, the name in Settings → Account, the saved tabs (Task 7 `theAccountRowShowsTheCurrentPersonWithoutNetwork`, Task 8 `theStartScreenAfterASwitchHasNothingBehind`, Task 9 on the emulator).

---

### Task 1: Past broadcasts and clips left in the back stack leave the shared player alone

**Files:**
- Modify: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/vod/VodViewModel.kt`, `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/clip/ClipViewModel.kt`
- Test: `feature/player/src/test/kotlin/io/github/andrianleah/xtratv/feature/player/vod/VodViewModelTest.kt`, `.../clip/ClipViewModelTest.kt`

**Interfaces:** none new. Same pattern as Plan 7's `PlayerViewModel.active` (commit 11626cd).

- [ ] **Step 1: Write the failing tests.** `VodViewModelTest.aStoppedVodIgnoresAnotherScreensEnd`: open a VOD, `stop()`, emit on the fake player's `ended` with its position at the length → the state is unchanged (not `Ended`, not `Failed`) and no resume position was saved. `ClipViewModelTest.aStoppedClipIgnoresAnotherScreensEnd`: `open()`, `stop()`, emit `ended` → state unchanged.
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest --tests '*VodViewModelTest*' --tests '*ClipViewModelTest*'` — Expected: the two new tests FAIL.
- [ ] **Step 3: Implement** a `private var active = false` in each: true in the private `open(…)` (VOD; reached by `init`, `resume`, `startOver`, `reopen`) and in `open()` (clip), false in `stop()`; `onEnded()` returns when not active.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Past broadcasts and clips left in the back stack leave the shared player alone"`

### Task 2: Who an account is

**Files:**
- Create: `core/model/src/main/kotlin/io/github/andrianleah/xtratv/core/model/TwitchIdentity.kt`
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/Sources.kt` (new interface), `GqlClient.kt` (implements it; new `IDENTITY_QUERY`), `app/src/main/kotlin/io/github/andrianleah/xtratv/di/TwitchModule.kt` (`@Provides fun identity(gql: GqlClient): IdentitySource = gql`)
- Test: `core/twitch/src/test/kotlin/io/github/andrianleah/xtratv/core/twitch/IdentityQueryTest.kt`; fixture `core/twitch/src/test/resources/gql/identity.json` (`{"data":{"currentUser":{"id":"123","login":"andrian","displayName":"Andrian","profileImageURL":"https://static-cdn.jtvnw.net/a.png"}}}`)

**Interfaces:**
- Produces: `data class TwitchIdentity(val id: String, val login: String, val displayName: String, val pictureUrl: String?)`; `fun interface IdentitySource { suspend fun identity(token: AuthToken): TwitchIdentity? }` — null when Twitch refuses that token (401). `IDENTITY_QUERY = "query { currentUser { id login displayName profileImageURL(width: 150) } }"`, sent with the given token (not the `TokenProvider`'s) and no refresh retry.

- [ ] **Step 1: Write the failing tests** (MockWebServer + `GqlClient` as in `RecordingQueryTest`): `theGivenTokenIsAsked` (the request carries `Authorization: OAuth given` for `AuthToken("given", null, 0)`, and the answer is `TwitchIdentity("123", "andrian", "Andrian", "https://static-cdn.jtvnw.net/a.png")`); `aRefusedTokenHasNoIdentity` (401 → null).
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test --tests '*IdentityQueryTest*'` — Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** `TwitchIdentity`, `IdentitySource`, `GqlClient.identity` and the `@Provides`.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Ask Twitch who an account is"`

### Task 3: The people on the TV and the start rule

**Files:**
- Create: module `core/accounts` (`build.gradle.kts` with the `xtratv.android.library` plugin, `api(project(":core:model"))`, `api(project(":core:twitch"))`, `implementation(libs.kotlinx.serialization.json)` and the serialization plugin as `core:twitch` has them, tests with Robolectric and coroutines-test as `app` has them); add `":core:accounts"` to `settings.gradle.kts`.
- Create: `core/accounts/src/main/kotlin/io/github/andrianleah/xtratv/core/accounts/Person.kt`, `People.kt` (interface + `PrefsPeople`), `StartRule.kt`
- Test: `core/accounts/src/test/kotlin/io/github/andrianleah/xtratv/core/accounts/PeopleTest.kt` (Robolectric, `@Config(sdk = [35])`, as `PrefsTokenStoreTest`), `StartRuleTest.kt`

**Interfaces:**
- Produces:
  - `data class Person(val id: String, val twitchId: String?, val login: String?, val displayName: String?, val pictureUrl: String?, val needsSignIn: Boolean = false)` — `id` is local and names the person's files; `twitchId` is null until the identity is known (the upgraded first person).
  - `sealed interface AtStart { data object Ask : AtStart; data class OpenAs(val personId: String) : AtStart }`
  - `const val MAX_PEOPLE = 5`
  - `interface People { val all: StateFlow<List<Person>>; val current: StateFlow<Person?>; val atStart: StateFlow<AtStart>; val lastWatched: String?; fun upsert(person: Person): Person?; fun select(id: String); fun remove(id: String); fun setNeedsSignIn(id: String, needs: Boolean); fun setAtStart(choice: AtStart) }` — `upsert` adds, or replaces the person with the same `twitchId` (or the same `id`) keeping their `id` and place in the list, and returns what it stored; null when adding a sixth. `select` sets `current` and `lastWatched`. `remove` takes them out, calls `deleteData(id)`, turns `OpenAs(id)` into `Ask`, and clears `current`/`lastWatched` if they were the person.
  - `class PrefsPeople(prefs: SharedPreferences, deleteData: (id: String) -> Unit) : People` — the list as JSON under `people`, plus `current`, `last`, `at_start`; synchronous, so the start screen is known before the first frame.
  - `sealed interface StartScreen { data object SignIn : StartScreen; data object WhoIsWatching : StartScreen; data class Enter(val personId: String) : StartScreen }`; `fun startScreen(people: List<Person>, atStart: AtStart): StartScreen` (the Global Constraints' rule); `const val START_AGAIN_AFTER_MS = 1_800_000L`; `fun startsAgain(awayMs: Long): Boolean = awayMs >= START_AGAIN_AFTER_MS`.

- [ ] **Step 1: Write the failing tests.** `PeopleTest`: `addingTheSameAccountUpdatesIt` (same `twitchId`, new `displayName` → same `id`, one entry, new name); `aSixthPersonIsRefused` (null, list unchanged); `selectingRemembersTheLastWatcher`; `removingDeletesTheirDataAndClearsChoices` (`deleteData` called with the id; `OpenAs(id)` → `Ask`; `current` null); `theListSurvivesARestart` (a new `PrefsPeople` on the same prefs reads the same people, current, last and choice); `needsSignInIsKept`. `StartRuleTest`: `nobodySignsIn`; `onePersonEntersDirectly`; `twoPeopleAsk`; `aFixedPersonEnters`; `aFixedPersonWhoMustSignInAgainAsks`; `theOnlyPersonWhoMustSignInAgainAsks`; `awayHalfAnHourStartsAgain` (`startsAgain(29 * 60_000L)` false, `startsAgain(1_800_000L)` true, `startsAgain(31 * 60_000L)` true).
- [ ] **Step 2: Run them.** `./gradlew :core:accounts:testDebugUnitTest` — Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** the module, `Person`, `AtStart`, `People`/`PrefsPeople`, `StartRule.kt`.
- [ ] **Step 4: Run them**, then the full suite (now with `:core:accounts:testDebugUnitTest`; the build's module check must pass). Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "The people on the TV, and who opens the app"`

### Task 4: Each person's sign-in, adding a person, and the upgrade from 0.2

**Files:**
- Create: `core/accounts/src/main/kotlin/io/github/andrianleah/xtratv/core/accounts/PersonTokens.kt` (interface), `CurrentTokens.kt`, `PeopleAdder.kt`, `IdentityRefresh.kt`
- Modify: `app/src/main/kotlin/io/github/andrianleah/xtratv/auth/PrefsTokenStore.kt` (reports a refusal)
- Create: `app/src/main/kotlin/io/github/andrianleah/xtratv/auth/PrefsPersonTokens.kt`, `app/src/main/kotlin/io/github/andrianleah/xtratv/people/LegacyMove.kt`, `app/src/main/kotlin/io/github/andrianleah/xtratv/di/PeopleModule.kt`
- Modify: `app/src/main/kotlin/io/github/andrianleah/xtratv/di/TwitchModule.kt` (`TokenStore`/`TokenProvider` become `CurrentTokens`; `device_id` stays in `xtratv_auth`), `app/build.gradle.kts` (`implementation(project(":core:accounts"))`)
- Test: `core/accounts/src/test/.../CurrentTokensTest.kt`, `PeopleAdderTest.kt`, `IdentityRefreshTest.kt`; `app/src/test/.../auth/PrefsTokenStoreTest.kt`, `PrefsPersonTokensTest.kt`, `app/src/test/.../people/LegacyMoveTest.kt`

**Interfaces:**
- Consumes: `IdentitySource`, `TwitchIdentity` (Task 2); `People`, `Person` (Task 3).
- Produces:
  - `interface PersonTokens { fun of(personId: String): TokenStore; fun delete(personId: String) }`
  - `class CurrentTokens(people: People, tokens: PersonTokens) : TokenStore` — every call goes to the current person's store; with nobody, `current()`/`refreshed()` are null, `signedIn()` false, `save`/`clear` do nothing.
  - `fun interface AccountAdder { suspend fun add(token: AuthToken): Person? }` and `class PeopleAdder(identity: IdentitySource, people: People, tokens: PersonTokens, newId: () -> String) : AccountAdder` — reads the identity with that token (null → nothing saved, returns null); `upsert` (null when full → nothing saved, returns null); saves the token in `tokens.of(stored.id)`, clears `needsSignIn`, `select`s them.
  - `class IdentityRefresh(people: People, tokens: PersonTokens, identity: IdentitySource)` with `suspend fun refresh()` — for each person not needing sign-in, with their current token, updates `twitchId`, `login`, `displayName`, `pictureUrl`; failures leave the person as they are.
  - `PrefsTokenStore` gains `onRefused: () -> Unit = {}`, called when it erases after Twitch refused the refresh (400/401).
  - `class PrefsPersonTokens(context: Context, refresh: suspend (String) -> AuthToken, people: People) : PersonTokens` — a `PrefsTokenStore` over SharedPreferences `xtratv_auth_<id>`, whose `onRefused` calls `people.setNeedsSignIn(id, true)`; `delete` uses `context.deleteSharedPreferences`.
  - `class LegacyMove(context: Context, people: People, tokens: PersonTokens, newId: () -> String)` with `fun run()` — only when `people.all` is empty and `xtratv_auth` holds `access_token`: copies `access_token`/`refresh_token`/`expires_at` to `xtratv_auth_<id>` and removes them from `xtratv_auth` (keeping `device_id`); copies `files/datastore/settings.preferences_pb` to `files/datastore/people/<id>/settings.preferences_pb` (the original stays as the TV's file); moves `files/datastore/vod_positions.preferences_pb` to `files/datastore/people/<id>/vod_positions.preferences_pb`; `upsert(Person(id, null, null, null, null))`; `select(id)`. It runs in `PeopleModule` when `People` is created, before any store opens.
  - `PeopleModule` provides `People` as `PrefsPeople(getSharedPreferences("xtratv_people"), deleteData = { personTokens.delete(it) })` (break the cycle with a `Provider`; Task 5 adds the person's files), `PersonTokens`, `AccountAdder`, `IdentityRefresh`.

- [ ] **Step 1: Write the failing tests.** `CurrentTokensTest` (fakes): `theTokenFollowsTheCurrentPerson`; `nobodyIsSignedOut`. `PeopleAdderTest`: `addingSavesTheTokenAndSelects`; `addingTheSameAccountRefreshesIt` (same `twitchId` → same `id`, token replaced, `needsSignIn` cleared); `anUnreadableAccountSavesNothing`; `aFullTvSavesNothing`. `IdentityRefreshTest`: `namesAndPicturesAreRefreshed`; `aPersonWithoutIdentityGetsOne`; `aFailedRefreshKeepsThePerson`. `PrefsTokenStoreTest.aRefusedRefreshIsReported` (`onRefused` called once; a network failure does not call it). `PrefsPersonTokensTest.aRefusedRefreshMarksThePersonNotSignsOut` (the person stays in `people.all` with `needsSignIn = true`). `LegacyMoveTest` (Robolectric, real files in the app's files dir): `theOldSignInBecomesTheFirstPerson` (token in `xtratv_auth_<id>`, `device_id` still in `xtratv_auth`, settings copied, positions moved, the person current); `theMoveRunsOnce`; `withoutAnOldSignInNothingMoves`; `theMoveWorksOffline` (no identity source is called; `CurrentTokens.current()` gives the old token right after the move).
- [ ] **Step 2: Run them.** `./gradlew :core:accounts:testDebugUnitTest :app:testDebugUnitTest` — Expected: the new tests FAIL.
- [ ] **Step 3: Implement** the classes and the wiring above. `IdentityRefresh.refresh()` is called once per app start (Task 8 wires the call).
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Each person's sign-in, adding a person, and today's sign-in as the first"`

### Task 5: Each person's settings and resume points

**Files:**
- Modify: `core/settings/src/main/kotlin/io/github/andrianleah/xtratv/core/settings/Setting.kt` (scope), create `ScopedSettingsStore.kt` there
- Modify: `feature/update/src/main/kotlin/io/github/andrianleah/xtratv/feature/update/UpdateSettings.kt` (`auto` belongs to the TV)
- Create: `core/player/src/main/kotlin/io/github/andrianleah/xtratv/core/player/CurrentResumePositions.kt`
- Create: `app/src/main/kotlin/io/github/andrianleah/xtratv/people/PersonData.kt`
- Modify: `app/src/main/kotlin/io/github/andrianleah/xtratv/di/SettingsModule.kt`, `PlayerModule.kt`, `PeopleModule.kt` (wire the above; `PersonData` root `context.filesDir/datastore/people`; `deleteData` also calls `PersonData.delete`)
- Test: `core/settings/src/test/.../ScopedSettingsStoreTest.kt`, `core/player/src/test/.../CurrentResumePositionsTest.kt`, `app/src/test/kotlin/io/github/andrianleah/xtratv/people/PersonDataTest.kt`

**Interfaces:**
- Consumes: `Person`, `People.current` (Task 3); `PeopleModule` and its `deleteData` (Task 4), which now also calls `PersonData.delete`.
- Produces:
  - `enum class SettingScope { Person, Device }`; `Setting` gains `val scope: SettingScope`; `SwitchSetting`, `ChoiceSetting` and `enumChoice` take `scope: SettingScope = SettingScope.Person` as their last parameter. `UpdateSettings.auto` passes `SettingScope.Device`.
  - `class ScopedSettingsStore(device: SettingsStore, person: StateFlow<SettingsStore?>) : SettingsStore` — `Device` settings read and write `device`; `Person` settings follow the current person's store (`flatMapLatest`), give the default with nobody, and a `set` with nobody does nothing.
  - `class CurrentResumePositions(current: StateFlow<ResumePositions?>) : ResumePositions` — with nobody, `get` is null and `set` does nothing.
  - `class PersonData(root: okio.Path, current: StateFlow<Person?>, scope: CoroutineScope)` with `val settings: StateFlow<SettingsStore?>`, `val positions: StateFlow<ResumePositions?>` and `fun delete(id: String)`; files `<root>/<id>/settings.preferences_pb` and `<root>/<id>/vod_positions.preferences_pb` (through `settingsDataStore(path, scope)`); at a change of person the previous person's DataStore scope is cancelled before the next files open; `delete` closes them if open and removes `<root>/<id>`.

- [ ] **Step 1: Write the failing tests.** `ScopedSettingsStoreTest` (with `MemorySettingsStore`s and a `MutableStateFlow`): `personSettingsFollowTheCurrentPerson` (a value set for A is not seen after switching to B, and is seen again back on A); `deviceSettingsStayAcrossASwitch`; `withNobodyTheDefaultsShow`. `CurrentResumePositionsTest`: `positionsFollowTheCurrentPerson`; `withNobodyNothingIsSaved`. `PersonDataTest` (temp folder): `eachPersonHasTheirOwnFiles` (a setting written for A lands in `<root>/A/settings.preferences_pb`, B reads the default); `switchingBackReopensTheFiles` (A → B → A reads A's value with no "multiple DataStores active for the same file" error, which proves A's were closed); `deletingRemovesTheirFolder`.
- [ ] **Step 2: Run them.** `./gradlew :core:settings:testDebugUnitTest :core:player:testDebugUnitTest :app:testDebugUnitTest` — Expected: the new tests FAIL.
- [ ] **Step 3: Implement** the scope, `ScopedSettingsStore`, `CurrentResumePositions`, `PersonData` and the wiring (the TV's `SettingsStore` stays `DataStoreSettingsStore` over today's `settings` file; the app's `SettingsStore` is the `ScopedSettingsStore`; `ResumePositions` is the `CurrentResumePositions`).
- [ ] **Step 4: Run them**, then the full suite. Install the debug build on the emulator over a 0.2.0 debug install that is signed in and has a changed chat setting (Plan 7's build, commit 11626cd): the app opens on Following without asking to sign in, and the chat setting is as it was. Expected: PASS, and both seen on the emulator.
- [ ] **Step 5: Commit** — `git commit -m "Each person's settings and resume points, the TV's own settings apart"`

### Task 6: Mockups (ask Andrian before UI code)

**Files:** `design/xtra-tv.figcraft` (Git LFS), Screens page, a new row under Plan 7's (y ≈ 15600).

- [ ] **Step 1: Draw** with the design system's components (Button Regular/Compact, the Toolbar, cards, OverlayChip):
  1. "Who's watching?" with two people (picture and name), the Add tile, focus on the first;
  2. the same with the second person marked "Sign in again";
  3. the top bar (Following) with the person's picture after the items, picture focused;
  4. Settings → Account: Signed in as, Add person, At start ("Open as Andrian"), Sign out;
  5. the sign-out confirmation over Settings;
  6. Sign in opened from Add (with Back) and for a person to sign in again (with "Remove from this TV").
  English copy as in Global Constraints; export PNGs to the ledger folder.
- [ ] **Step 2: Show Andrian** the exports and wait for his OK. Record it in the ledger. Any change he asks for is redrawn first.

### Task 7: Who's watching, Sign in and Settings → Account

**Files:**
- Modify: `core/navigation/src/main/kotlin/io/github/andrianleah/xtratv/core/navigation/Routes.kt`, `core/settings/src/main/kotlin/io/github/andrianleah/xtratv/core/settings/SettingsSection.kt` (`ActionScope.confirm`), `feature/settings/src/main/kotlin/io/github/andrianleah/xtratv/feature/settings/SettingsEntry.kt` and `SettingsScreen.kt` (the dialog), `feature/following/.../FollowingEntry.kt` and `app/.../shell/Shell.kt` (new `SignInRoute()` form)
- Create: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/ConfirmDialog.kt`, `feature/signin/src/main/kotlin/io/github/andrianleah/xtratv/feature/signin/WhoScreen.kt`, `WhoViewModel.kt`
- Modify: `feature/signin/.../SignInEntry.kt`, `SignInViewModel.kt`, `SignInScreen.kt`, `AccountSection.kt`, `feature/signin/build.gradle.kts` (`core:accounts`), strings in `values/` and `values-it/`
- Test: `feature/signin/src/test/.../WhoViewModelTest.kt`, `WhoScreenTest.kt`, `SignInViewModelTest.kt`, `AccountSectionTest.kt`, `core/designsystem/src/test/.../ConfirmDialogTest.kt`

**Interfaces:**
- Consumes: `People`, `StartScreen`, `startScreen`, `MAX_PEOPLE` (Task 3); `AccountAdder` (Task 4).
- Produces:
  - `@Serializable data class WhoRoute(val auto: Boolean = false)` — `auto = true` runs the start rule first (enters or goes to Sign in without showing anything when the rule says so); `false` (the top bar's picture) always shows the people.
  - `SignInRoute` becomes `@Serializable data class SignInRoute(val back: Boolean = false, val personId: String? = null)`; every `SignInRoute` use becomes `SignInRoute()`. `back`: Back returns to the previous screen. `personId`: that person must sign in again; the screen offers "Remove from this TV".
  - `ActionScope` gains `suspend fun confirm(message: String, action: String): Boolean`, answered by `ConfirmDialog(message: String, action: String, onConfirm: () -> Unit, onCancel: () -> Unit)` (Cancel focused first).
  - `WhoViewModel(people: People)`: `people`, `focusId` (= `lastWatched`), `canAdd` (fewer than `MAX_PEOPLE`), `fun choose(id: String): WhoNext` with `sealed interface WhoNext { data object Enter : WhoNext; data class SignIn(val route: SignInRoute) : WhoNext }`.
  - Entering (from "Who's watching?", the start rule or a finished sign-in) navigates to `FollowingRoute` with nothing behind it and no saved tab state.
  - `SignInViewModel` takes `AccountAdder` instead of `TokenStore`: `add(token)` null → `SignInState.Failed`; otherwise `Done`.
  - `accountSection(people: People)`: "Signed in as" (the current person's name from `People`, no network), "Add person" (→ `SignInRoute(back = true)`), "At start" (detail "Ask who's watching" or "Open as <name>"; each press moves to the next of `Ask` then `OpenAs` for each person not needing sign-in, wrapping), "Sign out" (→ `confirm(…)`; yes → `people.remove(current.id)` → `WhoRoute(auto = true)` with nothing behind).

- [ ] **Step 1: Write the failing tests.** `WhoViewModelTest`: `theLastWatcherHasTheFocus`; `choosingAPersonSelectsThem` (`Enter`, `people.current` is them); `aPersonToSignInAgainOpensSignIn` (`SignIn(SignInRoute(back = true, personId = id))`, nobody selected); `fivePeopleHideAdd`. `WhoScreenTest` (Robolectric Compose, keyboard input mode, `w960dp-h540dp-xhdpi`): `peopleAndAddAreShown`; `theSignInAgainMarkShows`; `italianCopy`. `SignInViewModelTest`: `aFinishedSignInAddsThePerson` (the adder got the token, state `Done`); `anAccountThatCannotBeReadFails`. `AccountSectionTest` (replaces the current tests that expect "clear"): `theAccountRowShowsTheCurrentPersonWithoutNetwork`; `addPersonOpensSignInWithAWayBack`; `atStartCyclesThroughThePeople` (Ask → Open as A → Open as B → Ask; a person who must sign in again is skipped); `signOutAsksFirst` (a "no" removes nobody); `signOutRemovesOnlyTheCurrentPerson`; `signOutWithOthersLeftFollowsTheStartRule` (navigates to `WhoRoute(auto = true)` with the back stack cleared). `ConfirmDialogTest`: `cancelHasTheFocus`; `confirmAnswersYes`.
- [ ] **Step 2: Run them.** `./gradlew :feature:signin:testDebugUnitTest :core:designsystem:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** the routes, `ConfirmDialog`, `ActionScope.confirm` (Settings shows the dialog; the player's Chat panel, which has no actions, answers false), "Who's watching?" as in the approved mockups 1–2, Sign in's Back and "Remove from this TV" (with the same confirmation, then `WhoRoute(auto = true)`), the Account rows (mockups 4–6), and the copy in both languages.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Who's watching, adding a person, and signing out one person"`

### Task 8: The start rule in the shell, the picture in the top bar, half an hour away

**Files:**
- Modify: `app/src/main/kotlin/io/github/andrianleah/xtratv/shell/Shell.kt`, `app/src/main/kotlin/io/github/andrianleah/xtratv/MainActivity.kt`
- Create: `app/src/main/kotlin/io/github/andrianleah/xtratv/shell/AwayClock.kt`
- Modify: `core/navigation/src/main/kotlin/io/github/andrianleah/xtratv/core/navigation/FeatureEntry.kt` (`TopNav`), `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/TopNavigation.kt`, the four screens that draw it (`FollowingScreen.kt`, `BrowseScreen.kt`, `SearchScreen.kt`, `SettingsScreen.kt`)
- Test: `app/src/test/kotlin/io/github/andrianleah/xtratv/shell/ShellTest.kt`, `ShellOfferTest.kt`, `AwayClockTest.kt`; `core/designsystem/src/test/.../TopNavigationTest.kt`

**Interfaces:**
- Consumes: `People`, `startsAgain` (Task 3); `IdentityRefresh` (Task 4); `WhoRoute`, `SignInRoute` (Task 7).
- Produces:
  - `fun startRoute(people: List<Person>): Any` — empty → `SignInRoute()`, otherwise `WhoRoute(auto = true)` (which decides the rest).
  - `class AwayClock(now: () -> Long)` with `fun stopped()` and `fun started(): Boolean` (true when `startsAgain(now - stoppedAt)`; false on the first start). `MainActivity` calls them from `onStop`/`onStart` (with `SystemClock.elapsedRealtime`); a true opens `WhoRoute(auto = true)` with nothing behind before any screen restarts its stream.
  - `data class TopNavPerson(val name: String, val pictureUrl: String?)`; `TopNav` gains `val person: TopNavPerson? = null` and `val onPerson: () -> Unit = {}` (the shell fills them from `People.current` and opens `WhoRoute()`).
  - `TopNavigation(items, selected, onSelect, modifier, person: TopNavPerson? = null, onPerson: () -> Unit = {})` draws, after the items, a round button with the picture (Coil `AsyncImage`; the name's first letter while it loads or without one), focusable like the items.
  - `isTopLevel` counts only the top navigation's routes: the update offer never shows on "Who's watching?" or Sign in.
  - `IdentityRefresh.refresh()` runs once per app start, in the background.

- [ ] **Step 1: Write the failing tests.** `ShellTest.startRouteFollowsThePeople` (replaces `startRouteDependsOnSignIn`: none → `SignInRoute()`, one or more → `WhoRoute(auto = true)`). `ShellTest.theStartScreenAfterASwitchHasNothingBehind` (after entering as B from "Who's watching?", the back stack holds only Following and no saved tab state, in a Robolectric `NavHost` as `ShellOfferTest` builds one). `ShellOfferTest.theOfferWaitsForWhoIsWatching`. `AwayClockTest`: `theFirstStartIsNotAReturn`; `backWithinHalfAnHourContinues` (29 min → false); `awayLongerThanHalfAnHourStartsAgain` (31 min → true). `TopNavigationTest`: `thePersonsPictureComesLastAndOpensWhoIsWatching`; `withoutAPersonNothingIsAdded`.
- [ ] **Step 2: Run them.** `./gradlew :app:testDebugUnitTest :core:designsystem:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** them, the picture in the four screens' top bars (mockup 3), and the identity refresh at start. Check that no `@Singleton` keeps a person's data across a switch (followed channels, the user's name); anything found is dropped at a switch, with a test.
- [ ] **Step 4: Run them**, then the full suite. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Who's watching at start and after half an hour away, and the person's picture in the top bar"`

### Task 9: Emulator check

- [ ] **Step 1:** On `XtraTV_API30`: one person → straight in; the top bar's picture opens "Who's watching?" with one person and Add; all screens against mockups 1–6, in English and in Italian.
- [ ] **Step 2: Ask Andrian** to scan the QR with a second Twitch account (his wife's, or another of his). Then: two people → "Who's watching?" at start with the last watcher focused; switching shows only the new person's Following and their own chat settings (change one setting for A, check B still has the default); "At start" → "Open as A" enters A directly; Home, then back after 31 minutes (or with the clock moved forward), while a past broadcast plays → "Who's watching?"/A's Following, no stream; back within a minute → the same screen as before.
- [ ] **Step 3:** Sign out of B (with the confirmation) → A straight in. Record every check and any fix in the ledger; a bug found here is fixed test-first where the tests can see it.

### Task 10: The Shield (ask Andrian first)

- [ ] **Step 1: Ask** Andrian whether the TV is free. Only with his yes: install the debug build beside the release, and check that the upgrade keeps his sign-in and settings.
- [ ] **Step 2:** If his wife's account is added (only if they want it on the debug build), switch a few times and measure `dumpsys meminfo io.github.andrianleah.xtratv.debug` (`TOTAL PSS`) before and after five switches: it must not grow with each switch (only the current person's stores are open). Record the numbers.
- [ ] **Step 3:** Put the Shield back to sleep (`input keyevent 223`) when done, if Andrian agrees.

### Task 11: Close the plan

- [ ] **Step 1:** Ledger every ruling; run the final whole-branch review as the executing skill says (separate review agents only if Andrian asks for them; otherwise a self-review, said so in the ledger); fix Critical/Important findings test-first.
- [ ] **Step 2:** Update `projects/xtra-tv.md` in the shared memory (what was done, rulings, deferred minors, what is next: the rest of the Plan 8 list as Plan 9 and later, each designed with Andrian).
- [ ] **Step 3: Release v0.3.0, only with Andrian's OK** for the push and for the notes, e.g. `- Several people on one TV, each with their own Twitch account, Following and settings` / `- "Who's watching?" at start, or always open as one person` / `- Past broadcasts left in the background no longer react to other videos`. Steps as in `RELEASING.md`: push `main`, wait for CI, annotated tag `v0.3.0` with the notes, push the tag, watch the Release workflow (`gh … --repo AndrianLeah/xtra-tv`), check `apksigner` shows `CN=Xtra TV`. Then, after asking, let the Shield's release app update itself and check the sign-in survived.
