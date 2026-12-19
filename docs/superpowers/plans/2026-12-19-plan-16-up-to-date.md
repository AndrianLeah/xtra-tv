# Plan 16 · Up to date and fixed (0.9.2) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Bring the ad splicer up to thiscallnet's fixes, add the clean-copy sources a Twitch check proves useful, draw FrankerFaceZ's modifier emotes, and fix every defect in the backlog, for release 0.9.2.

**Architecture:** The splicer lives in `core/adblock` (a modified copy of thiscallnet's `ControlledVaftPlaylist`); candidate copies are requested through `CandidateMasterSource` (wired in `app/.../di/PlayerModule.kt`) and `core/twitch`'s `StreamSource`/`GqlClient`. Emotes are parsed in `core/chat` (`FfzProvider`, `MessageBuilder`) and drawn in `feature/player`'s `ChatPanel`. Each backlog defect is fixed where it lives, with a test first.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3 Expressive), Media3 ExoPlayer HLS, Hilt, OkHttp, kotlinx-serialization; Robolectric with Compose UI tests and kotlinx-coroutines-test.

**Spec:** `docs/superpowers/specs/2026-12-19-xtra-tv-1.0-design.md`, section "Plan 16 · Up to date and fixed (0.9.2)". Read it with this plan; it says what each change must do and why.

## Global Constraints

- `AGENTS.md`: tests first; the full suite (`.\gradlew test :app:assembleDebug`) before every commit; a Kotlin warning fails the build (fix the cause, never suppress); every new string in all 15 `values*` folders in the same commit (`TranslationsTest`); no hand-written colour, length, radius or text style outside `core/designsystem` (a missing token goes to `docs/design-system.md` and `core/designsystem` first, `DesignSystemTest`); routes only in `core/navigation`'s `Routes.kt`; a feature depends on core, never on another feature.
- Duplicated logic found while fixing is removed, not parked: one place for each computation.
- The person's token goes to Twitch only and is never logged; every candidate copy is requested anonymously (no `Authorization`), with the splicer's per-playback random device id; a proxy gets the channel name only.
- No new screens and no mockup page. A fix that changes what a screen looks like is shown before and after, as emulator screenshots in the pull request.
- Never taken from XtraPlus: muted-audio recovery, subscriber-only broadcasts, audio normalization, card previews, several streams, picture-in-picture, the web login.
- Commit messages: plain English sentences, as `git log` shows; no Claude attribution of any kind.
- Gradle: `--tests` works on Android modules only with `testDebugUnitTest`; if KSP reports a snapshot error, add `--no-configuration-cache "-Pksp.incremental=false"`.
- Devices: the emulator `XtraTV_API30` only (`uiautomator dump` allowed there). Nothing on the Shield in this plan. Follow or unfollow on the emulator's account (metricasystem) only with Andrian's OK.

## Review Focus

1. **A ported splicer change behaves differently in our copy during a break** (we removed low-latency parts, diagnostics and preferences). Expected: a forced break (`--ei forceBreak 30`) and the existing fixtures still give a clean, continuous playlist. Pinned by Task 2's replay test.
2. **A new clean-copy source sends the person's token.** Expected: every candidate request, whatever its platform or client id, carries no `Authorization` header and the per-playback device id. Pinned by Task 3's `GqlClientTest` case.
3. **Modifier emotes in odd places:** first in the message, after plain text, two in a row, after a zero-width stack, in a sub message's text. Expected: applied to the emote before them, dropped when there is none, never drawn alone. Pinned by Task 4's `MessageBuilderTest` cases.
4. **Overlaps in languages nobody listed:** the player's controls in the other 11 languages with the Wide chat and long game names. Expected: no overlap in any of the 15. Pinned by Task 5's overlap test, run for every language.
5. **Back pressed while something is still being sent** (a follow, an unfollow of a channel or a category). Expected: what was sent finishes; the next screen shows the real state. Pinned by Task 8's follow test and Task 7's Followed race test.

---

### Task 1: Measure the clean-copy sources (Twitch check)

**Files:**
- Create: `.superpowers/spikes/ad-breaks/sourcewatch.py` (git-ignored scratch, beside `breakwatch.py` and `twitch.py`)
- Modify: `.superpowers/spikes/ad-breaks/results.md` (append a dated section)
- Modify: `docs/superpowers/specs/2026-12-19-xtra-tv-1.0-design.md` (16.2: one paragraph with the findings and which sources are adopted)

**Interfaces:**
- Produces: the list of adopted source keys for Task 3, written in the spec's 16.2, as `playerType@platform` (for example `site@ios`, `site@ps5`, `autoplay@android-phone`), or "none".

- [ ] **Step 1: Write `sourcewatch.py`** on `twitch.py`'s helpers (anonymous, `rid()` device per request, never a token). Every 60 s for one hour, on about 40 live channels (`twitch.top(40, ...)` mixing Italian, German, French and Spanish, as the run of 2026-12-14), fetch the lowest variant's media playlist for each current source (`site, popout, mobile_web, embed, autoplay, mobile_feed, picture-by-picture, frontpage, channel_home_live`, with platform `web`, or `android` for `autoplay` and `mobile_feed`) and for XtraPlus's extra ones (`site` on `ios`, `site` on `ps5`, `autoplay` on `android` with client id `kd1unb4b3q4t58fwlpcbzcbnm76a8fp` instead of the TV one). Record one JSON line per channel and minute: which sources carry an ad marker (`twitch.AD_MARK` or a title other than `live`).
- [ ] **Step 2: Run it** from that folder with `python -I sourcewatch.py > sources1.jsonl 2> sources1.err`, in the evening (Europe), for one hour. Expected: at least a few breaks (128 ads on 37 channels were seen in one hour on 2026-12-14).
- [ ] **Step 3: Summarize** in `results.md`: breaks seen; for each extra source, in how many breaks it was clean while every current source had the ad. A source is adopted when that count is at least 1.
- [ ] **Step 4: Write the findings into the spec's 16.2** (a "Checked 2026-12-..." paragraph and the adopted keys, or "none: nothing changes"), and commit the spec only: `git commit -m "Plan 16: which extra clean-copy sources Twitch's breaks justify"`.

### Task 2: Port thiscallnet's splicer fixes since the pin

**Files:**
- Modify: `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt`
- Modify: `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/TwitchVaftDetector.kt`
- Modify: `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/AdLog.kt` (only if a new event name needs a constant)
- Modify: `UPSTREAM.md`
- Test: `core/adblock/src/test/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylistTest.kt`, `TwitchVaftDetectorTest.kt`

**Interfaces:**
- Consumes: thiscallnet's commits, available locally (`git show <hash>`; the remote `thiscallnet` is fetched): `4cbc70a71` (#703), `6fef389c1` (#701), `e1cc16b4a` (#692).
- Produces: `TwitchVaftDetector.dateRanges(playlist: HlsMediaPlaylist): List<VaftBoundaryObservation>` (as #703 adds it); no public API change otherwise.

- [ ] **Step 1: Write the failing tests.** In `TwitchVaftDetectorTest`: `dateRangesAreTheDateRangeBoundariesOnly` (a fixture with a title marker and a date range: `dateRanges` returns the date range alone, equal to `visibleBoundaries(...).filter { it.basis == "date_range" }`). In `ControlledVaftPlaylistTest`: `aPlaylistReplayedAfterThePortGivesTheSamePublishedWindow` (feed the existing `PlaylistFixtures` break sequence through `transform` and assert the published segments' URIs, discontinuities and media sequence equal the ones recorded before the port: record them first on the unported code and paste them in as the expected values).
- [ ] **Step 2: Run them**: `.\gradlew :core:adblock:testDebugUnitTest --tests "*TwitchVaftDetectorTest*" --tests "*ControlledVaftPlaylistTest*"`. Expected: the `dateRanges` test fails to compile (unresolved reference); the replay test passes (it is the guard).
- [ ] **Step 3: Port #703** (less work per playlist): `dateRanges`; `marked()` reusing the primary's ranges; identity lookups through a `HashMap`/`HashSet` in `append`, `contentAnchor` and `recoverExpiredWindow`; `nextChangeAfter` as a loop without `zipWithNext`; `snapshot` reading cached visible segments. Skip every hunk about low-latency parts (`trailingParts`, part-only reloads): our copy has none.
- [ ] **Step 4: Port #701 where our copy has the code**: qualities that stay selectable while the splicer switches copies (`setAlternateQualityLimit`, `selectFormat`, `refreshAlternateQuality`), clocks kept apart from the splicer's sequences, no second buffering when the splicer has resumed on fresh video. Skip the `consumeRecovery` seek: nothing in Xtra TV calls it (check with `git grep consumeRecovery`), and the HUD hunks.
- [ ] **Step 5: Port #692 as log events**: each reason a candidate copy is rejected, and each recovery, becomes an `AdLog` event with its reason (as `candidate_skipped` already does). Skip `VaftDiagnostics` and the export.
- [ ] **Step 6: Run the tests** of Step 2 and the whole module: `.\gradlew :core:adblock:testDebugUnitTest :core:player:testDebugUnitTest`. Expected: PASS, the replay unchanged.
- [ ] **Step 7: Move the pin** in `UPSTREAM.md` to `307b8db1e` (thiscallnet `master`, 2026-12-18), and list what was ported from #692, #701, #703 and what was skipped (#705 Drops, #716 ported in Task 4, the preloading code, the diagnostics export), with reasons.
- [ ] **Step 8: Full suite and commit**: `.\gradlew test :app:assembleDebug`, then `git commit -m "The ad splicer has thiscallnet's fixes up to 2026-12-18: less work per playlist, qualities kept through a switch, the reason a copy is turned down in the log"`.

### Task 3: More clean-copy sources and the last clean source first

**Files:**
- Create: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/CandidateKey.kt`
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/GqlClient.kt` (`playbackToken`)
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/StreamSource.kt` (`resolveAnonymously`)
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/TwitchClientIds.kt` (the phone client id, if adopted)
- Modify: `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt` (`PLAYER_TYPES`, `findCandidate`)
- Modify: `UPSTREAM.md` (XtraPlus as a source: `ui/tv/TvAdblockBackupPolicy.kt`, what was taken)
- Test: `core/twitch/src/test/kotlin/io/github/andrianleah/xtratv/core/twitch/CandidateKeyTest.kt`, `GqlClientTest.kt`, `StreamSourceTest.kt`; `core/adblock/src/test/.../ControlledVaftPlaylistTest.kt`

**Interfaces:**
- Consumes: Task 1's adopted keys (spec 16.2). If "none", skip Steps 1–4's new sources but still do the winner memory (Steps 5–7).
- Produces: `data class CandidateKey(val playerType: String, val platform: String, val clientId: String?)` with `companion fun parse(key: String): CandidateKey`: `"site"` → (`site`, `web`, null); `"autoplay"` and `"mobile_feed"` → platform `android`; `"site@ios"` → (`site`, `ios`, null); `"autoplay@android-phone"` → (`autoplay`, `android`, `TwitchClientIds.ANDROID_PHONE`). `GqlClient.playbackToken(login, playerType, withAuth = true, deviceId = this.deviceId, platform: String = CandidateKey.parse(playerType).platform, clientId: String? = null)`.

- [ ] **Step 1: Write the failing tests.** `CandidateKeyTest`: one case per mapping above, and `anUnknownPlatformSuffixIsKeptAsThePlatform` (`"site@ps5"` → platform `ps5`). `GqlClientTest`: `aCandidateTokenOnAnotherPlatformIsAnonymous` (fake server: the body's `platform` is `ios`, `playerType` is `site`; no `Authorization` header; `X-Device-Id` is the given one), and `aCandidateWithThePhoneClientIdSendsIt` (`Client-Id` equals the phone id). `StreamSourceTest`: `resolveAnonymouslyParsesTheCandidateKey`.
- [ ] **Step 2: Run them**: `.\gradlew :core:twitch:testDebugUnitTest --tests "*CandidateKeyTest*" --tests "*GqlClientTest*" --tests "*StreamSourceTest*"`. Expected: compile failures (no `CandidateKey`).
- [ ] **Step 3: Implement** `CandidateKey`, the two `playbackToken` parameters (the client id overrides the header for that one request only), and `resolveAnonymously` passing the parsed key. Keep today's behaviour for every current key.
- [ ] **Step 4: Add the adopted keys** to the splicer: after the current main types and with the extra types' 600 ms wait, before the proxies (`EXTRA_PLAYER_TYPES`, or a new list beside it with the same delay), and log them by key.
- [ ] **Step 5: Write the failing test for the winner memory** in `ControlledVaftPlaylistTest`: `theLastCleanSourceIsAskedFirstAtTheNextBreak` (with the test's fake `CandidateMasterSource` recording the order and time of requests under virtual time: break 1 is cleaned by `frontpage`; at break 2, `frontpage` is requested without its 600 ms wait), and `aFailedWinnerFallsBackToTheNormalOrder`.
- [ ] **Step 6: Implement** it: the splicer keeps the key of the candidate that last gave a clean copy for this playback; `findCandidate` drops that key's delay; a failure of that key forgets it.
- [ ] **Step 7: Run** the module tests of Steps 2 and 5, then the full suite, and commit: `git commit -m "Clean copies are also asked for as <adopted platforms>, and the source that cleaned the last break is asked first at the next"` (name the adopted platforms, or drop that half if none).

### Task 4: FrankerFaceZ's modifier emotes

**Files:**
- Create: `core/chat/src/main/kotlin/io/github/andrianleah/xtratv/core/chat/FfzEffects.kt`
- Modify: `core/chat/src/main/kotlin/io/github/andrianleah/xtratv/core/chat/Emote.kt`, `FfzProvider.kt`, `MessageBuilder.kt`
- Modify: `core/chat/src/test/resources/emotes/ffz_global.json` (add set 1539687 with `ffzW`, `ffzX`, `ffzY`, `ffzCursed`, `"modifier": true` and their `modifier_flags`, and list it in `default_sets`)
- Modify: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/chat/ChatPanel.kt` (`emoteContent`, `EmoteImage`)
- Modify: `core/designsystem` (the cursed colour filter, `EmoteEffects.cursed`) and `docs/design-system.md` (one line), as `DesignSystemTest` requires
- Test: `core/chat/src/test/.../FfzProviderTest.kt`, `MessageBuilderTest.kt`; `feature/player/src/test/.../chat/ChatPanelTest.kt`

**Interfaces:**
- Produces: `object FfzEffects { const val HIDDEN = 1; const val FLIP_X = 1 shl 1; const val FLIP_Y = 1 shl 2; const val WIDE = 1 shl 3; const val CURSED = 1 shl 14; const val DRAWN = FLIP_X or FLIP_Y or WIDE or CURSED }` (thiscallnet's bits). `Emote(..., val modifierFlags: Int = 0)`: non-zero means a modifier. `Part.EmoteImage(emote, overlays, val effects: Int = 0)`.

- [ ] **Step 1: Write the failing tests.** `FfzProviderTest.theEffectsSetGivesModifiers`: `ffzX` has `modifierFlags == 3`, `ffzW` 9, `ffzY` 5, `ffzCursed` 16385; a plain emote 0. `MessageBuilderTest`: `aModifierChangesTheEmoteBeforeIt` ("Kappa ffzX" → one `EmoteImage(Kappa)` with `effects == FLIP_X`, no part for ffzX); `twoModifiersAddUp` ("Kappa ffzX ffzW" → `FLIP_X or WIDE`); `aModifierWithNoEmoteBeforeItIsDropped` ("ffzX hello" → text "hello" only, no image); `aModifierAfterAZeroWidthStackChangesTheBaseEmote`; `aModifierAfterTextIsDropped` ("hi ffzY" → text "hi" and nothing else). `ChatPanelTest.aWideEmoteTakesTwiceItsHeight` (the emote node's width is twice its height) and `aModifierIsNeverDrawnAlone` (no node with content description `ffzX`).
- [ ] **Step 2: Run them**: `.\gradlew :core:chat:testDebugUnitTest :feature:player:testDebugUnitTest --tests "*ChatPanelTest*"`. Expected: compile failures, then assertion failures.
- [ ] **Step 3: Implement**: `FfzProvider` reads `modifier` and `modifier_flags` (a modifier with flags 0 gets `HIDDEN`); `buildParts` ORs `modifierFlags and DRAWN` into the previous `EmoteImage` (across one space, as zero-width emotes do) and drops a modifier with no emote before it; `ChatPanel` draws flips with `graphicsLayer(scaleX = -1f / scaleY = -1f)`, wide as a placeholder twice as wide with the image filling it, cursed with `EmoteEffects.cursed` (saturation 0, contrast 1.75, as thiscallnet's `FfzEffectRenderer`).
- [ ] **Step 4: Run** the tests of Step 2, then the full suite; commit: `git commit -m "FrankerFaceZ's ffzX, ffzY, ffzW and ffzCursed flip, widen or curse the emote before them instead of showing as pictures"`.

### Task 5: The player's defects

**Files:**
- Modify (where each lives): `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/PlayerCovers.kt` and `PlayerControls.kt` (the points burst), `LiveBar.kt` and `vod/SeekBar.kt` with `core/designsystem/.../WavyBar.kt` (the wave while waiting), the beside layout in `PlayerScreen.kt`/`LiveBar.kt` (the bar over the video's last rows), `LiveTimeline.kt` and `LiveBar.kt` (Back to live failing), the controls' row in `PlayerControls.kt` and `vod/VodScreen.kt` (overlaps), `PlayerScreen.kt` (`Panel.Unfollow`'s focus)
- Modify: `feature/player/src/main/res/values*/strings.xml` (one new string, `live_back_to_live_failed`, in all 15)
- Test: `feature/player/src/test/.../PlayerScreenTest.kt`, `LiveTimelineTest.kt`, `VodScreenTest.kt`, and a new `PlayerOverlapTest.kt` (`@GraphicsMode(NATIVE)`, `qualifiers = "w960dp-h540dp-xhdpi"`, as the technical note says)

- [ ] **Step 1: Write the failing tests**, one per defect:
  - `thePointsBurstStaysOffAChatOverTheVideoOnTheLeft` (chat over the video, left side: the burst's bounds do not intersect the chat column's).
  - `theBarIsStraightWhileTheVideoWaits` (buffering: the bar draws no wave; use the semantics or state the bar exposes for its shape).
  - `besideTheChatTheBarLeavesTheVideosLastRows` (beside layout: the bar's top is at or below the video's bottom, or the video is laid out above the bar, as the design draws it).
  - `backToLiveThatFailsSaysSo` (`LiveTimeline`: Back to live while the live cannot be opened → a one-shot notice; the screen shows `live_back_to_live_failed`).
  - `PlayerOverlapTest.noTextOverlapsAButtonInAnyLanguage`: for each of the 15 locales, a past broadcast with the Wide chat and a live with a 60-character game name: no text node's bounds intersect a button's.
  - `afterTheUnfollowQuestionTheFocusGoesBackToTheHeart` (both answers).
- [ ] **Step 2: Run them**: `.\gradlew :feature:player:testDebugUnitTest --tests "*PlayerScreenTest*" --tests "*LiveTimelineTest*" --tests "*VodScreenTest*" --tests "*PlayerOverlapTest*"`. Expected: each new test fails on its assertion.
- [ ] **Step 3: Fix each defect** within the design system's tokens (an overlap is fixed by the row's layout: shrink, ellipsize or wrap as the design system's components allow, never a smaller text style by hand). Write `live_back_to_live_failed` in all 15 languages ("Can't go back to live right now" in English; Claude translates, as for every string so far).
- [ ] **Step 4: Run** Step 2's tests and the full suite. Take emulator screenshots before and after for the bar, the burst and two overlap cases (Polish, Spanish), kept for the pull request. Commit: `git commit -m "The player: the points burst clears the chat, the bar is straight while waiting and leaves the video's last rows, Back to live says when it fails, no text overlaps a button in any language, and the unfollow question gives the focus back to the heart"`.

### Task 6: The past broadcasts' defects

**Files:**
- Modify: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/vod/VodScreen.kt` (`VodState.Failed`), `vod/VodViewModel.kt` (a `retry()`)
- Modify: `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/PlayerEntry.kt` (`onChannel`), with the route argument the channel page passes, in `core/navigation`'s `Routes.kt`
- Test: `VodScreenTest.kt`, `VodViewModelTest.kt`, `app/src/test/.../RoutesTest` (already reads every route)

**Interfaces:**
- Produces: `VodViewModel.retry()`; a boolean argument on the VOD/clip route saying it was opened from that channel's page (name it `fromChannel`), set by `feature/channel` when it opens one.

- [ ] **Step 1: Write the failing tests**: `aFailedPastBroadcastOffersTryAgain` (the Failed message has a focused Try again; OK calls `retry()`, which loads again); `channelFromInfoGoesBackWhenOpenedFromThatChannel` (route with `fromChannel = true`: Channel pops back instead of navigating; with `false` it navigates as today).
- [ ] **Step 2: Run them**: `.\gradlew :feature:player:testDebugUnitTest --tests "*VodScreenTest*" --tests "*VodViewModelTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement**; the Try again button is the design system's, as Browse's failure uses it.
- [ ] **Step 4: Run**, full suite, commit: `git commit -m "A past broadcast that fails to load offers Try again, and Channel from its Info goes back to the channel page it came from"`.

### Task 7: The lists' defects

**Files:**
- Modify: `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/VideoCard.kt` (the last line under CJK titles; the watched bar's first frame)
- Modify: `feature/following/src/main/kotlin/io/github/andrianleah/xtratv/feature/following/FollowingViewModel.kt` (refresh "Popular right now" on the live list's rule)
- Modify: `feature/browse/src/main/kotlin/io/github/andrianleah/xtratv/feature/browse/BrowseViewModel.kt` (Followed after an unfollow race)
- Modify: `app` (EmojiCompat with the downloadable font: `androidx.emoji2:emoji2` through `gradle/libs.versions.toml`, initialised once; nothing if the font provider is missing)
- Test: `core/designsystem/src/test/.../VideoCardTest.kt` (`@GraphicsMode(NATIVE)`), `FollowingViewModelTest.kt`, `BrowseViewModelTest.kt`

- [ ] **Step 1: Write the failing tests**: `aJapaneseTitleKeepsItsLastLineWhole` and the same for Chinese (the title's text layout is not clipped: its last line's bottom is inside the card); `theWatchedBarIsThereOnTheFirstFrame` (a card given `watched` draws the bar in its first composition); `popularIsRefreshedWhileFollowingStaysOpen` (virtual time: after the live list's refresh interval, popular is fetched again); `aCategoryUnfollowedJustBeforeBackIsNotInFollowed` (unfollow in flight, Followed loads: the category is absent once the unfollow lands).
- [ ] **Step 2: Run them**: `.\gradlew :core:designsystem:testDebugUnitTest :feature:following:testDebugUnitTest :feature:browse:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3: Fix each**; EmojiCompat: check on the emulator that an emoji which showed as □ (any from Unicode 15, e.g. 🫨) now draws, and that start-up has no new warning.
- [ ] **Step 4: Run**, full suite, commit: `git commit -m "Lists: Japanese and Chinese titles keep their last line, the watched bar is there at once, Popular right now stays fresh, a category just unfollowed stays out of Followed, and new emoji draw"`.

### Task 8: Channel and Follow

**Files:**
- Modify: `feature/channel/src/main/kotlin/io/github/andrianleah/xtratv/feature/channel/ChannelViewModel.kt` (`retry()` back to the first item, as Browse and Category), `ChannelScreen.kt` (Up from the right column to the pill)
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/FollowToggle.kt` (a follow or unfollow finishes when the screen goes: run it in an application scope)
- Test: `ChannelViewModelTest.kt`, `ChannelScreenTest.kt`, `core/twitch/src/test/.../FollowToggleTest.kt`, and a screen test per screen with Follow that its start calls `refreshFollow()` (channel, category, player)

- [ ] **Step 1: Write the failing tests**: `tryAgainGoesBackToTheFirstItem`; `upFromTheRightColumnReachesThePill` (key Up from the first card of the right column focuses the pill, not Follow); `aFollowFinishesWhenTheScreenGoes` (toggle, cancel the screen's scope at once: the follow request still completes); `theScreenStartRefreshesFollow` for each screen.
- [ ] **Step 2: Run them**: `.\gradlew :feature:channel:testDebugUnitTest :core:twitch:testDebugUnitTest :feature:category:testDebugUnitTest :feature:player:testDebugUnitTest`. Expected: FAIL (the refresh tests may pass: they are guards).
- [ ] **Step 3: Fix each.** The application scope comes through Hilt (one `@ApplicationScope CoroutineScope` in core, if none exists yet).
- [ ] **Step 4: Run**, full suite, commit: `git commit -m "Channel: Try again starts from the first item and Up reaches the pill; a follow or unfollow finishes even when its screen goes"`.

### Task 9: Search, navigation, settings and updates

**Files:**
- Modify: `feature/search/src/main/kotlin/io/github/andrianleah/xtratv/feature/search/SearchScreen.kt` (`onKeyboardAction`: hide the keyboard and focus the first result)
- Modify: the shell's top bar in `app/src/main/kotlin/io/github/andrianleah/xtratv/shell/` (Up from Settings enters the top bar on Settings)
- Modify: `feature/settings` (no "Add person" with `MAX_PEOPLE` people; the About row after a cancelled check)
- Modify: `feature/update/src/main/kotlin/io/github/andrianleah/xtratv/feature/update/UpdateDialog.kt` (a hanging indent for wrapped note lines)
- Test: `SearchScreenTest.kt`, `app/src/test/.../shell/ShellTest.kt`, the settings screen and view-model tests, `UpdateDialogTest.kt`

- [ ] **Step 1: Write the failing tests**: `theSearchKeyClosesTheKeyboardAndGoesToTheResults`; `upFromSettingsEntersTheTopBarOnSettings`; `addPersonIsHiddenWithFivePeople`; `aCancelledUpdateCheckLeavesTheAboutRowAsItWas`; `aWrappedNoteLineStartsUnderTheTextNotTheBullet` (`@GraphicsMode(NATIVE)`: the second line's left equals the first line's text left, after "• ").
- [ ] **Step 2: Run them** per module. Expected: FAIL.
- [ ] **Step 3: Fix each.**
- [ ] **Step 4: Run**, full suite, commit: `git commit -m "The search key goes to the results, Up from Settings stays on Settings, Add person hides at five people, a cancelled update check keeps the About row, and wrapped note lines hang under their text"`.

### Task 10: Points and polls, texts and tests

**Files:**
- Modify: `core/watch/src/main/kotlin/io/github/andrianleah/xtratv/core/watch/HermesClient.kt` (after `MAX_ATTEMPTS` failures, keep trying every 60 s instead of stopping)
- Modify: `core/watch` minutes (`MinuteWatched.broadcastId` follows a broadcast restarted while watched: read the stream's id again when the playlist's broadcast changes)
- Modify: `feature/browse/src/main/res/values-de/strings.xml` (`browse_followed` = "Gefolgte"), `values-ja` ("フォロー済み"), `values-ko` ("팔로우함"): today they equal the Following screen's title
- Modify: `app/src/test/kotlin/io/github/andrianleah/xtratv/language/TranslationsTest.kt` (a rule: no `\'` in any string; fix any it finds)
- Modify: `app/src/test/kotlin/io/github/andrianleah/xtratv/shell/ShellTest.kt` (lines 108–109: the remote's keys instead of `performClick`)
- Test: `HermesClientTest.kt`, the minutes' test in `core/watch`, `TranslationsTest.kt`

- [ ] **Step 1: Write the failing tests**: `afterTwentyFailuresItKeepsTryingEveryMinute` (virtual time); `aRestartedBroadcastGivesItsNewIdToTheMinutes`; `TranslationsTest.noStringHasAnEscapedApostrophe`; `TranslationsTest.browseFollowedDiffersFromFollowingsTitle` (in every language, `browse_followed` != `following_title`).
- [ ] **Step 2: Run them**: `.\gradlew :core:watch:testDebugUnitTest :app:testDebugUnitTest --tests "*TranslationsTest*"`. Expected: FAIL.
- [ ] **Step 3: Fix each**; rewrite the two ShellTest lines with `performKeyInput` D-pad keys and OK, keeping what the test checks.
- [ ] **Step 4: Run**, full suite, commit: `git commit -m "Polls keep trying after twenty failures, a restarted broadcast gets its own minutes, Browse's Followed has its own word in German, Japanese and Korean, and the tests use the remote"`.

### Task 11: Emulator check and the pull request's pictures

**Files:**
- Modify: none in the code unless the check finds a defect (then fix it with a test first, in the task it belongs to).

- [ ] **Step 1: Build and install** the dev APK on `XtraTV_API30` (cold boot with `-no-snapshot-load`, `svc data enable`; press Later on the update dialog, never Update).
- [ ] **Step 2: Check** with screenshots: a forced break (`am start ... --es channel <live login> --ei forceBreak 30`): the `XtraTvAd` log shows the splicer's events, the video goes on; a live and a past broadcast play; the chat of a channel whose viewers use `ffzX`/`ffzW`/`ffzCursed` (search the FFZ emote names in a busy chat, or send none: read only) shows them applied; each Task 5–9 fix the emulator can show (the bar, the burst, the overlaps in Polish and Spanish via `adb shell cmd locale` or the app's language setting, Try again by cutting the network, the search key, Settings' Up).
- [ ] **Step 3: Write the results** in the plan's ledger, keep the screenshots for the pull request, stop the emulator and delete the scratch files.
