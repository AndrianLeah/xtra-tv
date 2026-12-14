# Plan 6: release key, GitHub repository and in-app updates

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Xtra TV is released from a public GitHub repository as signed APKs, and the app finds, downloads and installs newer releases by itself, keeping the sign-in.

**Architecture:** `core:update` reads the latest GitHub release, compares version codes, downloads the APK and hands it to `PackageInstaller`. `feature:update` adds the "Update available" dialog (a navigation dialog destination) and the About section of Settings. The shell learns of the launch check only through a new optional `FeatureEntry.onAppStart` hook. Gradle takes the version from the release tag and the signing key from the environment. GitHub Actions tests every push and, on a version tag, builds the signed APK and publishes the release.

**Tech Stack:** Kotlin 2.4.10, AGP 9.3.1, Gradle 9.6.0, JDK 21, OkHttp 5.4, kotlinx.serialization, Hilt 2.61, Compose (Navigation `dialog` destinations), Android `PackageInstaller`, R8, GitHub Actions, GitHub CLI (`gh`, signed in as AndrianLeah on this PC).

**Spec:** `docs/superpowers/specs/2026-12-12-xtra-tv-design.md` (Goals: auto-update from GitHub; Constraints: licence, updates; Design: `core:update`, Settings → About, "Update available"; Repository; Verification: update).

## Global Constraints

- App name "Xtra TV", application ID `io.github.andrianleah.xtratv`. Debug builds keep the `.debug` suffix (Plan 1), so unlike the spec's note the release does not replace the debug app: they install side by side, and the release needs its own sign-in once.
- Licence AGPL-3.0, crediting Xtra; never on the Play Store; the source is public next to the APKs.
- "every release is signed with the same release key … The key lives outside the repository (a GitHub Actions secret, with a copy where Andrian keeps his secrets)." Nothing secret is committed (`*.jks`, `*.keystore`, `signing.properties`, `local.properties` stay git-ignored).
- Andrian creates the key and types its passwords himself; the agent never sees, stores or types them.
- Repository: public `AndrianLeah/xtra-tv`, created only with Andrian's OK at that moment; only `main` is pushed (thiscallnet's `master` and remotes stay local); mockups through Git LFS.
- "Version code from the tag, so every release is newer than the last": tag `vX.Y.Z` (plain numbers only) → versionName `X.Y.Z`, versionCode `X*10000 + Y*100 + Z` (Y and Z below 100).
- "Installing needs the 'install unknown apps' permission for Xtra TV, granted once on the Shield."
- UI copy in English and Italian; OLED rules (pure black, colour only around focus); remote only.
- Modules: one job each; features only through extension points; test-first; the full suite green before every commit; commits carry no AI attribution.
- Shield: ask before every step on it; screencap, `top` and `dumpsys meminfo` only, never uiautomator; the TV is shared.

## Review Focus

1. No network, or GitHub's rate limit, when the app starts: no dialog, nothing breaks, and About says "Couldn't check" (Task 2 `unreachableIsFailedNotACrash`).
2. A release that is not newer, has a tag other than plain `vX.Y.Z`, or carries no APK is never offered (Task 1 `oddTagsAreNotVersions`, `releaseWithoutApkIsNone`; Task 2 `sameOrOlderIsUpToDate`).
3. A download cut off or truncated shows "Couldn't download the update" with Try again, and the partial file is deleted (Task 3 `truncatedDownloadFailsAndDeletesTheFile`; Task 5 `failedDownloadOffersTryAgain`).
4. "Install unknown apps" not yet allowed for Xtra TV: the dialog says how to allow it instead of failing silently (Task 3 `withoutPermissionNothingIsInstalled`; Task 5 `missingPermissionSaysHowToAllowIt`).
5. An update found while a stream already plays waits until the user is back on a top-level screen; it never covers a stream (Task 4 `offerWaitsForATopLevelScreen`).

---

### Task 1: Versions and the latest release

**Files:**
- Create: `core/update/build.gradle.kts` (`xtratv.android.library`; `api(project(":core:model"))`, `implementation(libs.okhttp)`, kotlinx.serialization; tests: `okhttp-mockwebserver`, coroutines-test), add `:core:update` to `settings.gradle.kts`
- Create: `core/update/src/main/kotlin/io/github/andrianleah/xtratv/core/update/Version.kt`, `Release.kt`, `GitHubReleases.kt`
- Test: `core/update/src/test/kotlin/.../VersionTest.kt`, `GitHubReleasesTest.kt`; fixtures `core/update/src/test/resources/github/latest.json`, `latest_no_apk.json` (hand-written in the shape of `GET /repos/{owner}/{repo}/releases/latest`, checked against a public repository on 2026-12-14: `tag_name`, `body`, `assets[].name`, `.size`, `.browser_download_url`)

**Interfaces:**
- Produces: `data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version>` with `val code: Long`, `override fun toString()` = `"X.Y.Z"`, `companion fun parse(text: String): Version?` (accepts `vX.Y.Z` and `X.Y.Z`, minor and patch below 100, else null); `data class Release(val version: Version, val notes: List<String>, val apkUrl: String, val apkSize: Long)`; `fun interface ReleaseSource { suspend fun latest(): Release? }`; `class GitHubReleases(http: OkHttpClient, url: String = LATEST_URL) : ReleaseSource` with `const val LATEST_URL = "https://api.github.com/repos/AndrianLeah/xtra-tv/releases/latest"`; `fun releaseNotes(body: String?): List<String>`.

- [ ] **Step 1: Write the failing tests:** `versionsCodeAndCompare` (`parse("v0.4.0")!!.code == 400L`, `parse("1.10.2")!!.code == 11002L`, `parse("v0.4.0") > parse("v0.3.12")`); `oddTagsAreNotVersions` (null for `"v0.4"`, `"v0.4.0-rc1"`, `"v0.100.0"`, `"latest"`); `latestReleaseIsParsed` (fixture: tag `v0.4.0`, assets `notes.txt` and `xtra-tv-0.4.0.apk` size 16357785 → `Release(Version(0,4,0), [...], apkUrl ending "/xtra-tv-0.4.0.apk", 16357785)`; request carries `Accept: application/vnd.github+json` and a `User-Agent` starting `XtraTV/`); `notesBecomeBulletLines` (`releaseNotes("## What's new\r\n- Chat beside the video is now the default\r\n* 7TV zero-width emotes\r\n\r\nFaster start on followed channels")` = the three texts, headings dropped, at most 6); `noReleaseYetIsNone` (HTTP 404 → null); `releaseWithoutApkIsNone` (`latest_no_apk.json` → null).
- [ ] **Step 2: Run them.** `./gradlew :core:update:testDebugUnitTest` — Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** the three files; `GitHubReleases` switches to `Dispatchers.IO` for the call, sends `X-GitHub-Api-Version: 2022-11-28`, returns null on 404 and throws on other failures (the checker turns them into "Couldn't check").
- [ ] **Step 4: Run them.** Same — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Read the latest GitHub release and compare versions"`

### Task 2: The update check

**Files:**
- Create: `core/update/src/main/kotlin/.../UpdateChecker.kt`, `InstalledVersion.kt`
- Modify: `app/src/main/kotlin/.../di/` — new `UpdateModule.kt` binding `ReleaseSource` → `GitHubReleases(http)`, `InstalledVersion` → the package's own `PackageInfo`, `UpdateChecker` as `@Singleton`
- Test: `core/update/src/test/kotlin/.../UpdateCheckerTest.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces: `fun interface InstalledVersion { fun get(): Version }` (from `versionName`; Android binding in `app`); `sealed interface CheckStatus { NotChecked; Checking; data class UpToDate(val at: Long); data class Available(val release: Release, val at: Long); data class Failed(val at: Long) }`; `class UpdateChecker(source: ReleaseSource, installed: InstalledVersion, clock: () -> Long = System::currentTimeMillis)` with `val status: StateFlow<CheckStatus>`, `suspend fun check(): CheckStatus`, `fun dismiss(version: Version)` (that version is not offered again in this run), `fun offered(): Release?` (the release still to offer: `Available` and not dismissed).

- [ ] **Step 1: Write the failing tests:** `newerIsAvailable` (installed 0.3.2, latest 0.4.0 → `Available`, `offered()` is it); `sameOrOlderIsUpToDate` (0.4.0 vs 0.4.0, and 0.4.0 vs 0.3.9 → `UpToDate`); `unreachableIsFailedNotACrash` (source throws `IOException` → `Failed(at = clock())`, no exception escapes); `noReleaseIsUpToDate` (null → `UpToDate`); `laterIsNotOfferedAgain` (`dismiss(0.4.0)` → `offered()` null, status still `Available`); `checksDoNotOverlap` (two concurrent `check()` → the source asked once).
- [ ] **Step 2: Run them.** `./gradlew :core:update:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** (`Mutex` for the overlap; `Checking` while it runs).
- [ ] **Step 4: Run them.** Same, plus `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Check GitHub for a newer release"`

### Task 3: Download and install

**Files:**
- Create: `core/update/src/main/kotlin/.../ApkDownloader.kt`, `UpdateInstaller.kt`, `UpdateInstallReceiver.kt`; `core/update/src/main/AndroidManifest.xml` (`android.permission.REQUEST_INSTALL_PACKAGES`; the receiver, `exported="false"`)
- Modify: `app/.../di/UpdateModule.kt` (downloader on `cacheDir/update`, installer)
- Test: `core/update/src/test/kotlin/.../ApkDownloaderTest.kt`, `UpdateInstallerTest.kt` (Robolectric `@Config(sdk = [35])`)

**Interfaces:**
- Consumes: Task 1 `Release`.
- Produces: `sealed interface Download { data class Progress(val bytes: Long, val total: Long); data class Done(val file: File); data class Failed(val bytes: Long, val total: Long) }`; `class ApkDownloader(http: OkHttpClient, dir: File)` with `fun download(release: Release): Flow<Download>` (file `xtra-tv-<version>.apk`, progress at most every 256 KB, `Done` only when the size matches `apkSize`, any failure deletes the file) and `fun clean()` (deletes leftover APKs; called at app start); `sealed interface InstallResult { Started; NeedsPermission; data class Failed(val reason: String) }`; `class UpdateInstaller(context: Context)` with `fun canInstall(): Boolean`, `fun install(apk: File): InstallResult` (PackageInstaller session `MODE_FULL_INSTALL`, `setAppPackageName`, the APK copied in, committed with a `PendingIntent` to `UpdateInstallReceiver`; the APK deleted after the copy) and `fun permissionSettings(): Intent?` (`ACTION_MANAGE_UNKNOWN_APP_SOURCES` for this package, null when nothing resolves it); the receiver starts `EXTRA_INTENT` (with `FLAG_ACTIVITY_NEW_TASK`) on `STATUS_PENDING_USER_ACTION`, which opens the system installer.

- [ ] **Step 1: Write the failing tests:** `downloadReportsProgressThenTheFile` (MockWebServer serves 600 000 bytes, `apkSize` 600000 → progress values rising, last `Done` with a 600 000-byte file); `truncatedDownloadFailsAndDeletesTheFile` (server sends 300 000 of a declared 600 000 → `Failed(300000, 600000)`, no file left in `dir`); `cleanRemovesLeftovers`; `withoutPermissionNothingIsInstalled` (`ShadowPackageManager` denies install requests → `NeedsPermission`, no session created); `apkGoesIntoACommittedSession` (permission granted → one session committed with the APK's bytes, `Started`, the APK file deleted).
- [ ] **Step 2: Run them.** `./gradlew :core:update:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** the three files and the manifest.
- [ ] **Step 4: Run them.** Same, plus `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Download a release and hand it to the system installer"`

### Task 4: Offers on app start, never over a stream

**Files:**
- Modify: `core/navigation/.../FeatureEntry.kt` (the hook), `Routes.kt` (`UpdateRoute`); `app/.../shell/Shell.kt` (runs the hooks once, implements `offer`)
- Test: `app/src/test/kotlin/.../shell/ShellOfferTest.kt` (Robolectric Compose, a fake `FeatureEntry`)

**Interfaces:**
- Produces: `@Serializable data object UpdateRoute`; `interface AppStartScope { suspend fun offer(route: Any) }` (shows [route] once the current destination is the start route or a top navigation route; waits otherwise); `FeatureEntry.onAppStart` as `suspend fun AppStartScope.onAppStart() {}` (default does nothing); `fun isTopLevel(destination: NavDestination, start: Any, items: List<TopNavItem>): Boolean` in `Shell.kt`.

- [ ] **Step 1: Write the failing tests:** `entriesRunOnAppStartOnce` (a fake entry counts calls; recomposition does not run it again); `offerShowsOnATopLevelScreen` (start `FollowingRoute`, the fake entry offers `OfferRoute` → its destination shows); `offerWaitsForATopLevelScreen` (Review Focus 5: shell opened with `initialRoute = PlayerRoute("luna")` → the offer is not shown; back to Following → shown).
- [ ] **Step 2: Run them.** `./gradlew :app:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** (`snapshotFlow` on the current back stack entry, `first { isTopLevel(...) }`, then `navigate(route) { launchSingleTop = true }`).
- [ ] **Step 4: Run them.** Same, plus the full suite — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Let features offer a screen when the app starts, never over a stream"`

### Task 5: The update dialog

**Files:**
- Create: `feature/update/` (`xtratv.android.feature`, depends on `:core:update`, `:core:settings`), `UpdateEntry.kt` (registers `dialog<UpdateRoute>` with `DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)`; `onAppStart`: `ApkDownloader.clean()`, then when `UpdateSettings.auto` is on, `check()` and `offer(UpdateRoute)` if `offered()` is not null), `UpdateSettings.kt` (`SwitchSetting("update.auto", default = true)`), `UpdateViewModel.kt`, `UpdateDialog.kt`, strings (en, it); add to `settings.gradle.kts` and `app/build.gradle.kts`
- Test: `feature/update/src/test/kotlin/.../UpdateViewModelTest.kt`, `UpdateDialogTest.kt`

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces: `sealed interface UpdateUi { data class Offer(val release: Release, val installed: Version); data class Downloading(val bytes: Long, val total: Long); data class DownloadFailed(val bytes: Long, val total: Long); data object NeedsPermission; data object Installing }`; `UpdateViewModel` with `update()`, `later()` (dismisses the version, closes), `retry()`, `openPermissionSettings()`.

Mockups "Update available", "Update — downloading", "Update — download failed": scrim black 85 %; dialog 880 wide at 520,210, radius 48, `#141416`, padding 56; icon tile 96, radius 32, `#AD74FF` with the download icon in `#1A0D2E`; title 52 bold; "Xtra TV 0.4.0 · you have 0.3.2" 26 `#8E8E96`; notes "•  " lines 24 `#C8C8D0`, 10 px apart; buttons Update (focused) and Later (`ButtonOnSurface`). Downloading: the buttons give way to a progress bar (`Watched` on white 20 %) and "Downloading · 9.4 of 15.6 MB"; failed: title "Couldn't download the update", the bar stopped, "Stopped at 9.4 of 15.6 MB. Check the Shield's network connection." in `#FF5A6E`, Try again (focused) and Later. NeedsPermission (not in the mockups, same layout as failed): "Allow Xtra TV to install updates", "On the Shield: Settings → Device Preferences → Security & restrictions → Unknown sources → Xtra TV.", Open settings (only when `permissionSettings()` resolves) and Later. Italian copy: "Aggiornamento disponibile", "Xtra TV %1$s · hai la %2$s", "Aggiorna", "Più tardi", "Download · %1$s di %2$s MB", "Impossibile scaricare l'aggiornamento", "Fermato a %1$s di %2$s MB. Controlla la connessione di rete della Shield.", "Riprova", "Consenti a Xtra TV di installare aggiornamenti", "Sulla Shield: Impostazioni → Preferenze dispositivo → Sicurezza e limitazioni → Origini sconosciute → Xtra TV.", "Apri impostazioni".

- [ ] **Step 1: Write the failing tests:** `updateDownloadsThenInstalls` (fake downloader emits progress then `Done`, fake installer `Started` → states `Downloading` … `Installing`); `failedDownloadOffersTryAgain` (Review Focus 3: `Failed` → `DownloadFailed(bytes, total)`; `retry()` downloads again); `missingPermissionSaysHowToAllowIt` (Review Focus 4: installer `NeedsPermission` → `NeedsPermission`); `laterDismissesTheVersion`; `autoCheckOffSkipsTheLaunchCheck` (`update.auto` off → `onAppStart` asks nothing); dialog tests: `offerFocusesUpdate` (texts "Update available", "Xtra TV 0.4.0 · you have 0.3.2", the three notes; "Update" focused), `downloadingShowsMegabytes` ("Downloading · 9.4 of 15.6 MB"), `failedFocusesTryAgain`.
- [ ] **Step 2: Run them.** `./gradlew :feature:update:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement**; Back while downloading cancels the download (its file is deleted) and closes the dialog.
- [ ] **Step 4: Run them.** Same, plus the full suite and `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Offer an update with its notes, download it and install it"`

### Task 6: Settings → About

**Files:**
- Create: `feature/update/src/main/kotlin/.../AboutSection.kt` (provided `@IntoSet`, order 90, icon `ic_info`), strings
- Test: `feature/update/src/test/kotlin/.../AboutSectionTest.kt`

**Interfaces:**
- Consumes: Tasks 2 and 5 (`UpdateChecker`, `InstalledVersion`, `UpdateSettings.auto`, `UpdateRoute`).
- Produces: rows (mockup "Settings — About"): Version (`Action`, detail the installed version, does nothing); "Check for updates now" (`Action`: detail from `status` — "Checking…", "Up to date · checked today at 17:02", "Xtra TV 0.4.0 available", "Couldn't check"; OK runs `check()` and, when something is offered, `navigate(UpdateRoute, clearBackStack = false)`); "Check for updates automatically" (`Switch` on `UpdateSettings.auto`); Licence ("GNU AGPL-3.0"); Credits ("Built on Xtra, by crackededed and contributors"). Italian: "Info", "Versione", "Cerca aggiornamenti ora", "Controllo…", "Aggiornata · controllato oggi alle %1$s", "Xtra TV %1$s disponibile", "Controllo non riuscito", "Cerca aggiornamenti automaticamente", "Licenza", "Riconoscimenti", "Basata su Xtra, di crackededed e collaboratori".

- [ ] **Step 1: Write the failing tests:** `aboutListsItsRows` (titles in order); `checkNowShowsTheResult` (fake source up to date → detail "Up to date · checked today at 17:02" with a fixed clock and the device time zone set in the test); `checkNowOpensTheOffer` (newer release → `navigate(UpdateRoute, false)` recorded by a fake `ActionScope`); `unreachableSaysCouldNotCheck` (Review Focus 1).
- [ ] **Step 2: Run them.** `./gradlew :feature:update:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them.** Same, plus the full suite — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add Settings → About with the version and update checks"`

### Task 7: The release build

**Files:**
- Create: `build-logic/convention/src/main/kotlin/XtraTvRelease.kt` (`fun versionCodeOf(name: String): Int`, same formula and limits as `Version.code`, failing the build on anything else; `fun releaseKey(providers: ProviderFactory, propertiesFile: File): ReleaseKey?` reading `XTRATV_KEYSTORE`, `XTRATV_STORE_PASSWORD`, `XTRATV_KEY_ALIAS`, `XTRATV_KEY_PASSWORD` from the environment, else the same keys from `signing.properties`)
- Modify: `app/build.gradle.kts` (versionName from Gradle property `xtratv.version`, default `0.1.0`; versionCode `versionCodeOf(versionName)`; `signingConfigs.release` when a key is found, else the debug key with a build warning "release signed with the debug key: not for publishing"; `release` build type with `isMinifyEnabled = true`, `isShrinkResources = true`, `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")`), create `app/proguard-rules.pro` (empty to start, with a comment on why each rule is added)
- Test: verification commands below (no unit test reaches Gradle configuration)

- [ ] **Step 1: Check the version wiring.** `./gradlew :app:assembleRelease -Pxtratv.version=0.4.0`, then `aapt2 dump badging app/build/outputs/apk/release/app-release.apk` — Expected: `package: name='io.github.andrianleah.xtratv' versionCode='400' versionName='0.4.0'`; with `-Pxtratv.version=0.4.0-rc1` the build fails with a message naming the version.
- [ ] **Step 2: Check signing with a throwaway key.** Generate one in the scratchpad with `keytool` (password `throwaway`, never reused), set the four `XTRATV_*` variables, build, then `apksigner verify --print-certs` — Expected: the throwaway certificate; without the variables, the debug certificate and the warning.
- [ ] **Step 3: Smoke-test R8 on the emulator `XtraTV_API30`.** Install the release APK (it sits beside the debug app). Expected: it opens on Sign in and shows a code (the GraphQL and JSON paths through R8); no crash in `logcat -b crash`. A crash that a keep rule in `proguard-rules.pro` cannot fix the same day: ship with `isMinifyEnabled = false`, and record the crash in the ledger as a ruling.
- [ ] **Step 4: Full suite and `:app:assembleDebug`.** Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Version from the tag, release signing from the environment, R8"`

### Task 8: GitHub Actions and the docs

**Files:**
- Create: `.github/workflows/ci.yml` (push to `main` and pull requests: checkout, Temurin 21, `gradle/actions/setup-gradle`, `android-actions/setup-android` with `platforms;android-37.1` and `build-tools;37.0.0`, then `./gradlew testDebugUnitTest :core:twitch:test :core:chat:test :app:assembleDebug`)
- Create: `.github/workflows/release.yml` (tags `v[0-9]+.[0-9]+.[0-9]+`; `permissions: contents: write`; checkout with `fetch-depth: 0`; the same setup and tests; the keystore decoded from secret `RELEASE_KEYSTORE_BASE64` into `$RUNNER_TEMP`; secrets `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` into the `XTRATV_*` variables; the job fails if any is empty; `./gradlew :app:assembleRelease -Pxtratv.version=${GITHUB_REF_NAME#v}`; the APK renamed `xtra-tv-<version>.apk`; notes from the tag's annotation; `gh release create "$GITHUB_REF_NAME" xtra-tv-<version>.apk --title "Xtra TV <version>" --notes-file notes.md`)
- Create: `RELEASING.md` (how to cut a release: annotated tag whose message is "- " lines, which become the notes the dialog shows; where the key lives; what losing it means)
- Modify: `README.md` (install: download the APK from Releases, sideload once, allow "Install unknown apps" for Xtra TV; updates then come from the app)

- [ ] **Step 1: Check the workflows offline.** `actionlint` if it can be installed with winget, else a careful read against GitHub's workflow syntax; every command run locally where it can be (the Gradle lines, the version strip `v0.4.0` → `0.4.0`, the notes extraction with `git for-each-ref refs/tags/<tag> --format='%(contents)'` on a local annotated tag, deleted afterwards).
- [ ] **Step 2: Full suite.** Expected: PASS.
- [ ] **Step 3: Commit** — `git commit -m "Test every push and publish signed releases from version tags"`

### Task 9: Publish, release, and the first update (with Andrian at each step)

**Files:** none new, apart from the git config and the GitHub side.

- [ ] **Step 1: Privacy check before anything is public.** Report to Andrian: the 81 commits on `main` carry his Gmail address as author; the docs name him and hold his Shield's LAN address and local paths. Options, his choice: (a) recommended, rewrite the authors of `main` to his GitHub no-reply address (`git filter-branch --env-filter` on `main` only, while nothing is pushed) and set it as this repository's `user.email`; (b) also drop `docs/superpowers/` from the public history (kept on disk, git-ignored from then on). Grep the tree and history for tokens, `Authorization`, `.jks`, his Twitch login and his email; expected: none besides the authors.
- [ ] **Step 2: Create the repository, with his OK at that moment.** `gh repo create AndrianLeah/xtra-tv --public --source . --remote origin --description "Twitch client for Android TV, no ads, built on Xtra"`, then `git push -u origin main` (LFS uploads the mockups). Check on GitHub: one branch, `main`; CI runs and passes.
- [ ] **Step 3: The release key, made by Andrian.** He runs `keytool -genkeypair -v -keystore <folder of his choice outside the repo>\xtra-tv-release.jks -alias xtratv -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Xtra TV"` (he types the passwords), copies the file where he keeps his secrets, then sets the four secrets: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("<path>\xtra-tv-release.jks")) | gh secret set RELEASE_KEYSTORE_BASE64` (the key never on a command line), then `gh secret set RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD`, each prompting him.
- [ ] **Step 4: Release v0.1.0.** `git tag -a v0.1.0` with notes Andrian approves, `git push origin v0.1.0`; the release workflow publishes `xtra-tv-0.1.0.apk`. Expected: release page with the APK and the notes; `apksigner verify --print-certs` on the download shows his key.
- [ ] **Step 5: On the Shield, after asking.** Install the release over ADB (beside the debug app); Andrian signs in with his phone; walk the main flows by remote (Following, a stream with chat, Browse, a channel, a VOD, a clip, Settings → About shows 0.1.0 and "Up to date"); `top` and `dumpsys meminfo` for 5 minutes of a live stream with chat (release should be lighter than the debug figures). Andrian allows "Install unknown apps" for Xtra TV (or OKs the agent doing it with the remote).
- [ ] **Step 6: The first update (spec Verification).** A small change on `main` (one deferred minor fixed test-first), tag `v0.1.1`, release published. On the Shield, reopen Xtra TV. Expected: "Update available · Xtra TV 0.1.1 · you have 0.1.0" over Following; Update → progress → the system installer → after install, open Xtra TV: still signed in, About shows 0.1.1.
- [ ] **Step 7: Ledger.** Results, measurements, and where the key and its copy are (described, never the passwords).
