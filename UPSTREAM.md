# Code from Xtra

Xtra TV reuses code from [thiscallnet/Xtra](https://github.com/thiscallnet/Xtra), a fork of [crackededed/Xtra](https://github.com/crackededed/Xtra) (GNU AGPL-3.0). This file lists what was copied and from which commit, so upstream fixes can be found and ported by hand.

Pinned commit: `2da1fc4da` (thiscallnet `master`, 2026-12-10). This repository keeps thiscallnet's history as branch `master` and remote `thiscallnet`.

| Xtra TV file | thiscallnet path | What changed |
|---|---|---|
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt` | Diagnostics, playlist capture, preferences, low-latency parts and the Xtra module removed; other player types from `CandidateMasterSource`, which gets the splicer's per-playback random device id (requested anonymously, as upstream's `loadStreamPlaylistUrl` with only Client-Id and X-Device-Id); ad markers from the raw playlist; injected clock; added `isWaiting()` and the `resolved`, `candidate_skipped` log events |
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/TwitchVaftDetector.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/util/m3u8/TwitchVaftDetector.kt` | Only the title and date-range rules; date ranges read from raw text; evidence recording removed |
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/TransportStreamClock.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/player/hls/TransportStreamClock.kt` | Unchanged |
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/FragmentedMp4Clock.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/player/hls/FragmentedMp4Clock.kt` | Unchanged |
| `core/adblock/src/main/kotlin/com/github/andreyasadchy/xtra/player/hls/ControlledVaftPlaylist.kt` (`PLAYER_TYPES`) | `app/src/main/java/com/github/andreyasadchy/xtra/ui/player/TwitchVaftController.kt` | Only the list of player types |
| `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/GqlClient.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/repository/GraphQLRepository.kt` | Only the `FollowingLive_CurrentUser` and `PlaybackAccessToken` queries |
| `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/StreamSource.kt` (`resolveAnonymously`) | `app/src/main/java/com/github/andreyasadchy/xtra/repository/PlayerRepository.kt` (`loadStreamPlaybackAccessToken`) | Only the header rule for candidate tokens |
| `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/UsherUrls.kt` | `app/src/main/java/com/github/andreyasadchy/xtra/repository/PlayerRepository.kt` | Only the usher URL parameters |

Ported past the pin: from `ab820b2c1` (#673) only the backup player types (`EXTRA_PLAYER_TYPES`, tried 600 ms later; `mobile_feed` on the Android platform). Still to port from it: warm route reuse, live-sequence alignment, the high-rendition cooldown and the stricter codec check. Move the pin once those are in.

To see what changed upstream since the pin: `pwsh scripts/upstream-changes.ps1` (or Windows PowerShell). Port what matters, then move the pin.
