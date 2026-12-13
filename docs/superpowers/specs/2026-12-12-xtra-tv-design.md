# Xtra TV: design

A standalone, TV-first Twitch client for Andrian's NVIDIA Shield, with no ads, driven entirely by the remote. Status: design, waiting for approval (2026-12-12).

## Why

Andrian watches Twitch on an NVIDIA Shield TV 2019 connected to an OLED TV. The official Twitch app shows ads. Xtra (thiscallnet fork) blocks them, but its TV mode is the phone interface with D-pad focus added on top ("really horrible"), and its sign-in page needs typing. He wants an app built for the TV from the start: from the launcher to a followed channel playing without ads in a few presses of the remote.

## Goals (first version)

- **Sign in**: enter a code at twitch.tv/activate on the phone (QR code on screen); no typing on the TV.
- **Following** (home): followed channels that are live now.
- **Search**: channels and categories; a category opens its live streams.
- **Browse** (added by Andrian on 2026-12-13): popular live streams and top categories, as grids.
- **Channel pages, past broadcasts (VODs) and clips** (added by Andrian on 2026-12-13): a channel page with its live status, its videos and its clips; a VOD player with seeking and resume, its chat replayed beside the video by default and hidden with the Chat button, as on live streams (Andrian, 2026-12-13); a clip player.
- **Player**: live stream without ads; chat over the video, shown or hidden; quality picker; stream info (title, category, viewers, uptime).
- **Chat** (read-only) as people see it on Twitch: Twitch emotes plus custom emotes from BetterTTV, 7TV and FrankerFaceZ (channel and global sets, animated, 7TV zero-width emotes stacked on the previous one), Twitch badges and name colours, and notices for subs, gift subs, raids and announcements.
- **Settings**: personalise the app (appearance, player, chat), see the account and sign out, check for updates.
- **Auto-update from GitHub**: the app checks the project's GitHub releases, offers a newer version, downloads it and opens the system installer; no ADB or PC needed after the first install.
- OLED look in Material 3 Expressive.
- Interface in English (main language, like the codebase) and Italian, following the Shield's system language.

## Non-goals (first version)

Sending chat messages, emote picker, 7TV name paints and cosmetic badges, notifications, drops, multiview, downloads, picture-in-picture, captions, casting, live rewind, low-latency mode, phone layouts. Never on the Play Store: it removes Twitch's ads and uses Twitch's private API, so it is distributed only as an APK on GitHub releases and sideloaded.

## Anti-goals (a failure even if it works)

- An ad appears on screen. If no clean source is found, the player waits on a "skipping the ad" screen rather than show the ad.
- Phone patterns on TV: small targets, focus that gets lost or trapped, a keyboard needed to sign in.
- Burn-in: bright static elements left on screen during playback.
- Copying Xtra's layers wholesale: diagnostics, duplicate mechanisms and features nobody uses on a TV.

## Constraints

- Device: SHIELD TV 2019, Android 11 (API 30), 32-bit userspace (armeabi-v7a), 2 GB RAM, about 650 MB free storage. One video decoder in use at a time: one ExoPlayer.
- Licence: derived from Xtra, so AGPL-3.0, crediting Xtra. Publishing APKs on GitHub is distribution, so the source must be public with them: a public repository does that.
- Updates: every release is signed with the same release key, or Android refuses to install it over the previous version. The key lives outside the repository (a GitHub Actions secret, with a copy where Andrian keeps his secrets). The first install of a release build replaces any debug build (different signature: uninstall first, sign-in is lost once). Installing needs the "install unknown apps" permission for Xtra TV, granted once on the Shield.
- Toolchain matches thiscallnet's (known to work together): Gradle 9.6.0, AGP 9.3.1, Kotlin 2.4.10, JDK 21, Media3 1.11.1, compileSdk and targetSdk 37, minSdk 26. This PC has no JDK or Android SDK yet: install Temurin 21 and the Android command-line tools (platform 37, build tools).
- Twitch has no public API for playback: the app uses Twitch's GraphQL endpoint and first-party client IDs, as Xtra does. Twitch can change it at any time.

## Approaches considered

1. **thiscallnet's own TV mode** (D-pad added to the phone screens). Exists since 2026-08-31; judged horrible.
2. **New TV screens inside a thiscallnet fork.** Keeps thiscallnet's fixes coming for free, but carries the phone app and its 112 MB APK (built-in browser for sign-in).
3. **Standalone TV-first app reusing Xtra's Twitch and ad-blocking code.** Chosen by Andrian on 2026-12-12: TV from the start, light, simple. Cost: ad-blocking fixes from thiscallnet are ported by hand.

## Design

### What thiscallnet's ad-blocking does, and what we take

Analysis of thiscallnet master `2da1fc4da` (2026-12-10). The technique is VAFT, from the TwitchAdSolutions browser script: Twitch stitches ads into the live playlist, but the same stream requested as another "player type" (popout, mobile_web, embed, autoplay) often has no ads at that moment.

thiscallnet implements it twice:

- **Layer 1, playlist splicing** (`player/hls/ControlledVaftPlaylist.kt`, since 2026-10-03, #460). It sits between the HLS loader and the player and rewrites the playlist the player sees. Clean segments pass through. Ad segments (any segment title other than "live", or inside a "stitched" ad date range) are held back. Meanwhile it fetches the other player types in parallel (7 s deadline), picks the clean rendition closest to the chosen quality, aligns it in time (program date-time, or by reading the first 64 KB of segments and comparing the clocks inside when URLs differ), and splices its segments in with a discontinuity. When the main stream is clean again, it switches back. With nothing clean at start, it keeps the player waiting instead of failing. The player never sees an ad segment, and there is one player and one decoder.
- **Layer 2, source hand-off** (`ui/player/PlaybackService.kt`, since 2026-09-30, #445). If an ad still reaches the player, it mutes it, freezes the last frame, swaps the whole source and restores quality. About 130 hand-off references across the service and the player screen.

Verdict: not random. The pull requests state real bugs found on real devices (normal Twitch markers mistaken for ads, a crash when prefetched parts vanished, quality lost after a switch, ad markers missed), and the maintainer's agent rules require checking the exact APK on a device. But it grew by adding layers without removing the old one, about a tenth of the splicer is diagnostics, about half of the ad detector only records evidence, and it carries features we don't need (ad preview window, playback priority modes, live rewind interplay). The "\u0041d" escapes come from the original Xtra in 2023, not from thiscallnet.

We take only Layer 1, trimmed: the detector's core (segment title and date range checks), the splicer (transform, append, snapshot, candidate search, fingerprint alignment), the two clock readers, and the parser factory hook. We drop Layer 2, diagnostics, playlist capture, the hidden audio playlist, the low-latency adapter and the ad preview. Copied files keep their names and function structure; `UPSTREAM.md` records each file's source path and commit, and `scripts/upstream-changes.ps1` lists thiscallnet commits that touched those paths since then, to port by hand.

### Sign-in

Device code flow with Twitch's own TV app client ID (`ue6666qo983tsx6so1t0vnawi233wa`): `POST id.twitch.tv/oauth2/device` returns a code, the TV shows it with a QR code for `twitch.tv/activate`, and the app polls `oauth2/token` until Andrian confirms on the phone. Checked on 2026-12-12 that Twitch issues the code for this client ID (the Android app's ID answers "invalid client"). The token and its refresh token are kept in app-private storage. Still to verify: that GraphQL accepts this token for followed live channels and the playback token (first spike).

### Parts of the app

App name "Xtra TV", application ID `io.github.andrianleah.xtratv`.

The app is split into Gradle modules so that features and personalisation can grow without touching the rest (Andrian's requirement, 2026-12-12). Modules depend downwards only: `app` → `feature:*` → `core:*`; features never depend on each other.

| Module | Holds |
|---|---|
| `app` | The shell: activity, navigation host, top navigation built from the registered features, update check on launch. Knows no feature by name. |
| `core:model` | Plain Kotlin types shared by everyone: channel, stream, category, chat message, emote, badge. |
| `core:twitch` | GraphQL client (OkHttp, kotlinx.serialization): device-code sign-in and token refresh, followed live channels, search, category streams, stream info, playback access token and master playlist URL. Queries copied from Xtra's repositories. |
| `core:adblock` | The trimmed ad splicer (Layer 1 above), on its own so thiscallnet fixes are ported in one place. Plugs into the player through a playlist-transformer interface. |
| `core:player` | One ExoPlayer with Media3's HLS source and a MediaSession for the remote's media keys; quality selection. No background service (nothing plays when you leave the app). |
| `core:chat` | Read-only chat over Twitch's IRC WebSocket with an anonymous login; message parsing (IRC tags: emotes, badges, colour, USERNOTICE types); the emote catalogue built from `EmoteProvider`s. Twitch emotes come from the message tags; BetterTTV, 7TV and FrankerFaceZ are three providers loading global and channel sets from their public APIs, matched word by word, channel sets winning over global ones. Endpoints and parsing rules from Xtra's chat code. |
| `core:settings` | Typed settings (`Setting<T>`: key, default, and a descriptor saying how to edit it: switch, choice, slider, colour) stored in DataStore and read as flows, so a change shows at once. |
| `core:designsystem` | Material 3 Expressive theme (`MaterialExpressiveTheme`, expressive motion and shapes) with every token in one place, because the look is not final; TV pieces used by all features: focusable card with glow, side panel, top navigation, setting rows. Coil for images (animated decoder for emotes, with a cap on animated images on screen). |
| `core:update` | GitHub updater: reads the latest release from the GitHub API, compares version codes, downloads the APK asset and hands it to the system installer (`PackageInstaller`). Logic from Xtra's `util/updater`. |
| `feature:signin`, `feature:following`, `feature:search`, `feature:player`, `feature:settings` | One screen each, with its view model and strings. |

Three extension points make "add a feature" or "add an option" a local change:

- **Features**: each feature module contributes a `FeatureEntry` (its route, its screen, and optionally a top-navigation item) through a dependency-injection set. The shell builds navigation from the set; a new feature is a new module plus one line in `app`'s dependencies.
- **Settings**: each module contributes `SettingsSection`s (title, icon, list of `Setting`s). The Settings screen draws every section from the descriptors, so a new option is declared next to the code that uses it, with no change to the Settings screen.
- **Chat emotes**: a new emote source is a new `EmoteProvider` in the set.

Dependency injection with Hilt, for its multibindings (`@IntoSet`), which give the three sets above. Shared build configuration lives in convention plugins (`build-logic/`), so a new module's build file is a few lines. Every string in resources: English in `values/`, Italian in `values-it/`, inside each module; code, comments and identifiers in English. Navigation Compose for routes; D-pad focus through Compose foundation; ZXing core for the QR code.

### Screens

- **Sign in**: large code, QR code, one line of instructions, an expressive loading indicator while waiting; error and expired-code states with "New code" ("Nuovo codice").
- **Following**: grid of 16:9 live previews, four per row with the next row peeking (a scrolling carousel row was rejected as impractical), each with viewers and uptime on the preview and avatar, name, title and category below; the focused card gets a container and soft glow in the streamer's colour, grows with an expressive spring, and its avatar turns from a circle into a rounded square; loading, empty ("None of your followed channels is live" / "Nessun canale seguito è in diretta") and error states.
- **Search**: a search field (system keyboard; on the Shield, Gboard rather than the phone-only keyboard) with results for channels (live first) and categories.
- **Player**: OK shows the controls (info, quality, chat) and they hide after a few seconds; Back closes the open panel, then leaves. The quality picker is a side panel. Chat has three positions, chosen in Settings (with a picker that shows a diagram of each) and switchable from the player:
  - **Beside the video** (default, Andrian's requirement: chat must never cover the video): the video shrinks to fit the space left of the chat column, letterboxed on black; channel info and controls sit in the black bars, not on the picture; chat in its own black column with a hairline divider.
  - **Over the video, see-through**: full-size video, chat column on top with an adjustable translucent background.
  - **Over the video, solid**: full-size video, chat column on a solid dark background.
  Side (left or right), width and text size apply to all three. While the alternate source is playing, a small chip says so with its quality.
- **Settings**: a list of sections, each opening its options on the right, reachable from the top navigation of every screen except the player. Proposed options (personalisation, to confirm in the mockups):
  - Appearance: accent colour of the focus glow (a few presets, Twitch purple by default), card size on Following (compact or large), language (system, English, Italiano).
  - Player: default quality (auto, source, or a fixed height), show stream info when a stream starts, show the "ad skipped" chip.
  - Chat (approved by Andrian on 2026-12-13, "the customisation must be exhaustive"; the same list opens from the player's Chat button): show chat; position; side; width; background over the video; text size; line spacing; alternating row background; message time (off, 14:05, 14:05:32); badges; name colours (theirs or white); emotes on or off (off: every emote as its name, Twitch's too); animated emotes; emote size; BetterTTV, 7TV and FrankerFaceZ each on or off (all three off leaves Twitch's own emotes); sub, gift and raid notices; deleted messages (hide, or show as "message deleted"); bot messages. On a row, OK moves to the next value. Saved on the TV.
  - Account: who is signed in, sign out.
  - About: version, check for updates now, automatic update check, licence and credits (Xtra, AGPL-3.0).
- **Update available**: a dialog with the new version and its release notes, "Update" and "Later"; a progress bar while downloading, then the system installer.

OLED rules: pure black backgrounds, colour only as light around what has focus, overlays that hide themselves, dim static text.

### Repository

`F:\Progetti\xtra-tv`, branch `main` with its own history (orphan). thiscallnet's history stays in the same repository as branch `master` and remote `thiscallnet` (plus `upstream` for crackededed), for reading and comparing when porting. LICENSE (AGPL-3.0), README crediting Xtra, `UPSTREAM.md`. Mockups in `design/xtra-tv.figcraft` through Git LFS.

Published as a public GitHub repository under Andrian's account (proposed name `AndrianLeah/xtra-tv`, created only with his OK), because the updater reads its releases and AGPL needs the source public next to the APKs. Only `main` is pushed; thiscallnet's branches stay local. A GitHub Actions workflow builds and tests every push, and on a version tag builds the signed release APK and attaches it to a GitHub release with notes. Version code from the tag, so every release is newer than the last.

### Order of work

1. Install the toolchain; a spike with no UI: device code sign-in, followed live channels, and a stream played through the trimmed splicer, checked on the Shield with logs showing ad windows replaced.
2. Mockups in FigCraft of every screen and state (Settings and the update dialog included), at 1920×1080, approved before UI code.
3. Module skeleton (convention plugins, the three extension points), then the screens one at a time, each compared with its mockup on the Shield (scrcpy); debug APKs installed over ADB.
4. Release key, GitHub repository, release workflow and the updater; first release installed on the Shield, then updates come from GitHub.

### Verification

- Unit tests: ad detection and splicing on playlist fixtures (from thiscallnet's tests and captured real ad playlists), GraphQL parsing, IRC parsing, emote matching (Twitch ranges, third-party words, zero-width stacking, channel over global).
- On the Shield, with the remote only: open from the launcher, sign in, open a followed channel, play through an ad break with no ad shown (logs confirm the alternate source), switch quality, show and hide chat (with BTTV, 7TV and FFZ emotes rendering, animated ones moving), search and open a category, change settings and see them applied at once.
- Update: install release N, publish N+1, the app offers it, installs it and keeps the sign-in.
- Modularity: a test feature module and a test setting can be added without editing any other feature or the Settings screen (checked once, then removed).

## Left to the builder

Exact GraphQL queries and hashes (from Xtra), library versions beyond those above, focus and key handling details, chat parsing, how the splicer is trimmed inside each file, the exact shape of the `FeatureEntry`, `SettingsSection` and `EmoteProvider` interfaces, the release workflow's details.

## Risks

- The TV client's token may not be accepted by GraphQL for everything we need: the spike checks this first; if it fails, stop and choose another sign-in with Andrian.
- Twitch changes its ad markers or player types: thiscallnet usually reacts within days; the upstream-changes script shows what to port.
- Losing the release key means no more in-app updates (every later release would need an uninstall): keep the copy outside GitHub.
- 2 GB RAM: keep one player, small image cache, no background work. Animated emotes in a busy chat are the heaviest part of the UI: cap the visible chat lines and the animated images, and measure memory on the Shield with chat open.
