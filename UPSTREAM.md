# Code from Xtra

Xtra TV reuses code from [thiscallnet/Xtra](https://github.com/thiscallnet/Xtra), a fork of [crackededed/Xtra](https://github.com/crackededed/Xtra) (GNU AGPL-3.0). This file lists what was copied and from which commit, so upstream fixes can be found and ported by hand.

Pinned commit: `307b8db1e` (thiscallnet `master`, 2026-12-18: #729). This repository keeps thiscallnet's history as branch `master` and remote `thiscallnet`.

| Xtra TV file | thiscallnet path | What changed |
|---|---|---|
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt` | Diagnostics, playlist capture, preferences, low-latency parts and the Xtra module removed; other player types from `CandidateMasterSource`, which gets the splicer's per-playback random device id (requested anonymously, as upstream's `loadStreamPlaylistUrl` with only Client-Id and X-Device-Id); ad markers from the raw playlist; injected clock; added `isWaiting()` and the `resolved`, `candidate_skipped` log events; #692's reasons as log events, not its export; `consumeRecovery` as at `ab820b2c1` (nothing calls it); the last clean source asked first (an idea of XtraPlus, below) |
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/TwitchVaftDetector.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/util/m3u8/TwitchVaftDetector.kt` | Only the title and date-range rules; date ranges read from raw text (`dateRanges` takes the text); evidence recording removed, but `titleEvidence` (#692) kept for the log |
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/TransportStreamClock.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/player/hls/TransportStreamClock.kt` | Unchanged |
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/FragmentedMp4Clock.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/player/hls/FragmentedMp4Clock.kt` | Unchanged |
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt` (`PLAYER_TYPES`) | `app/src/main/java/com/github/andreyasadchy/xtra/ui/player/TwitchVaftController.kt` | Only the list of player types |
| `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/GqlClient.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/repository/GraphQLRepository.kt` | Only the `FollowingLive_CurrentUser` and `PlaybackAccessToken` queries |
| `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/StreamSource.kt` (`resolveAnonymously`) | `app/src/main/java/com/github/andreyasadchy/xtra/repository/PlayerRepository.kt` (`loadStreamPlaybackAccessToken`) | Only the header rule for candidate tokens |
| `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/UsherUrls.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/repository/PlayerRepository.kt` | Only the usher URL parameters |
| `core/chat/src/main/kotlin/io/github/andrianleah/xtratv/core/chat/FfzEffects.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/ui/chat/v2/domain/FfzEffects.kt` | Only the flag bits (`HIDDEN`, `FLIP_X`, `FLIP_Y`, `WIDE`, `CURSED`) and the set we draw; the motion and colour effects are not ported |
| `core/designsystem/src/main/kotlin/io/github/andrianleah/xtratv/core/designsystem/EmoteEffects.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/ui/chat/v2/ui/FfzEffectRenderer.kt` | Only the cursed colour matrix (grey, then contrast 1.75), as a Compose `ColorFilter`; the renderer is not ported |

Moved from `ab820b2c1` to `307b8db1e` in Plan 16. Of the five commits on the copied files:

- **#703** (`4cbc70a71`, less work per live playlist): ported. A playlist's date ranges are read once (`dateRanges`) and the primary's are reused when marking it; `append` and `contentAnchor` look identities up in a hash map or set, and `append` stops at once when a reload ends on the published tail; `nextChangeAfter` is a loop; the published window's segments are kept until its tail changes. Skipped: the low-latency parts (`trailingParts` in `snapshot`), which Xtra TV does not publish, and the chat and test changes.
- **#701** (`6fef389c1`, qualities through a switch): nothing to port. Its splicer change is `consumeRecovery`'s seek to the fresh segment, where its check against a second buffering also lives, and nothing in Xtra TV calls `consumeRecovery`; its clock fix is in thiscallnet's parser continuity store, which `TwitchPlaylistParserFactory` does not have; its quality fixes are in thiscallnet's quality catalog (`PlaybackService`, `Media3Fragment`), while Xtra TV lists qualities from the player's tracks of the primary's master, which the splicer never replaces; the HUD has no counterpart.
- **#692** (`e1cc16b4a`, why a copy is rejected and how the splicer recovers): ported as `XtraTvAd` log events. `candidate_skipped` gives its reasons: `master_wrong_kind`, `master_<failure>`, `media_timeout`, `media_wrong_kind`, `media_<failure>`, `refresh_<failure>` (a remembered route), `probe_<failure>`, `search_deadline` (still being asked when the search ran out of time), and `ad_tail` with the tail's `signal` (the title's category, `_with_range` when a date range covers it). A failure is a category (`http_<code>`, `parse`, `dns`, `timeout`, `connect`, `tls`, `io`, `other`), never a message or a URL. A window that stops growing is logged as `publication_stalled` (every 15 s) and `publication_resumed`. Skipped: `VaftDiagnostics`, the export and its counters and per-search summaries (thiscallnet tallies every failure of a search; our event per type keeps only the reason of the last variant it tried), the empty-master count (Media3's parser never gives a master without variants), and the primary's master and playlist fields.
- **#705** (Drops): skipped, Xtra TV has no Drops. **#716** (FrankerFaceZ's emote effects): it belongs to the chat, not the splicer, and is ported on its own in Plan 16.

Not ported on purpose: thiscallnet's startup preloading (#680, #684: `PlaylistRequest`, `ProbedPlaylistDataSource`, `StreamPreloadCoordinator`); it is a speed-up, not ad handling.

To see what changed upstream since the pin: `pwsh scripts/upstream-changes.ps1` (or Windows PowerShell). Port what matters, then move the pin.

## Ideas from XtraPlus

[razeNFR/XtraPlus](https://github.com/razeNFR/XtraPlus), another fork of Xtra, gave ideas, not code:

- **The last clean source first** (Plan 16), from its `ui/tv/TvAdblockBackupPolicy.kt`: within one playback the splicer asks the player type whose copy cleaned the last break (an extra type or a proxy, at the wanted rendition) first, without its wait, at the next break, and forgets it when the search that opens that break ends without such a copy from it (`lastCleanType` in `ControlledVaftPlaylist`; log events `winner_asked_first`, `winner_forgotten`).
- **Its extra clean-copy sources** (`site` as iOS and as PS5, `autoplay` with Twitch's Android phone client id) were measured on 2026-12-20 and not taken: none was clean in a break where every current source had the ad (spec `docs/superpowers/specs/2026-12-19-xtra-tv-1.0-design.md`, 16.2).
- **The playlist proxies' hosts** (`PlaylistProxies`) are the ones of its list that answered on 2026-12-14.
