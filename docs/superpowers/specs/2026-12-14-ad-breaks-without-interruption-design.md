# Ad breaks without interruption, and rewinding the live: design

Plan 7 of Xtra TV. Builds on the main design (`2026-12-12-xtra-tv-design.md`) and on Plans 1–6. Decided with Andrian
in conversation on 2026-12-14; the parts marked *(Claude's call)* are proposals he can still correct.

## Why

No ads is the reason the app exists, and Andrian (2026-12-14): the features that keep the stream going are essential;
"la pubblicità non deve esserci e possibilmente non deve interrompersi lo streaming". Today the splicer (Plan 1)
replaces ads with a clean backup copy, and when every backup carries the ad too (a channel-wide break) the picture
freezes under "Skipping an ad" until the break ends, 1–3.5 minutes. That wait must become the last resort, not the
answer.

## What the spike measured (2026-12-14, 40 channels for an hour; `.superpowers/spikes/ad-breaks/results.md`)

- Every live channel has an in-progress recording (an archive video with status `RECORDING`), an HLS `EVENT`
  playlist of 10 s segments. 38 of 40 channels had one; 33 of 40 were readable anonymously (the other 5: past
  broadcasts for subscribers only, 403 from usher).
- 0 ad markers in 1853 reads. The recording's end is a median 3.1 s behind real time (p90 7.8 s); its newest segment
  was always fetchable, and it kept growing through every break. Played with a buffer, that means watching about
  15–20 s behind live instead of about 5 s.
- XtraPlus's public playlist proxies (`https://<host>/live/<login>?…`): only `eu.luminous.dev`, `eu2.luminous.dev`,
  `as.luminous.dev` and `twitch-al.nadeko.net` answered (63/67, always clean, ~0.7 s, 1.7 s for `as`); the other six
  of its ten are dead.
- In that hour every ad pod on our session had a clean `mobile_web` backup, so the case the app waits on today is
  rarer than feared; how rare for the signed-in app is not measured.

## Goals

1. When the splicer cannot find a clean copy, the app keeps showing the stream: it moves to the channel's in-progress
   recording, without an ad and without a frozen picture.
2. After the break the app **stays on the recording**, behind live (Andrian's choice "B"). Later breaks no longer
   matter: the recording has no ads.
3. The live controls show **how far behind** the picture is, on a bar, with a **Back to live** button (Andrian's idea).
4. The bar **rewinds the live**: back and forward through the whole broadcast, as on past broadcasts (Andrian: "sì,
   supporta anche il riavvolgere la live").
5. The chat stays live, as on Twitch; only the picture is behind (Andrian: "la chat lasciamola in pari, semplicemente
   il video è in ritardo").

## Non-goals

- Chat replay synced to the delayed picture, or a delayed live chat.
- Recovering audio Twitch mutes for copyright, or recordings for subscribers without a subscription: they get around
  a DMCA takedown and a paywall. Never.
- A second player or decoder (2 GB of RAM: one player for the whole app stays the rule).
- Low-latency tuning, catch-up speed-up, multi-stream, picture-in-picture.

## Anti-goals (a failure even if it works)

- An ad on screen, ever, including at the switch to or from the recording.
- The user's Twitch token, or anything but the channel name, sent to a proxy.
- Playback that feels heavier on the Shield: measure CPU and memory with long recordings before calling it done.

## Approaches considered

1. **Switch the one player to the recording** *(chosen)*. When the splicer reports it is waiting, the player's media
   source becomes the recording (the same `playVod` path past broadcasts use), started near its live edge. Seeking,
   the bar and rewind come from the recording's timeline for free; Back to live is today's `play(channel, master)`.
   Cost: the picture jumps 15–20 s back at the switch (it repeats a few seconds the viewer already saw, which is
   better than missing them), and the player re-buffers once, about a second.
2. Splice the recording's segments into the live playlist inside the splicer. Rejected: 10 s segments against 2 s
   ones, different timelines and no program-date-time mapping; it would keep the latency but gives no rewind and is
   the riskiest code in the app to touch.
3. Always play the recording when there is one. Rejected: always 15–20 s behind, and Andrian chose live by default.

For proxies, two placements: as extra candidates inside the splicer (*chosen*: the splicer already verifies a
candidate is clean, splices it without a seam and returns to the primary when the break ends), or as a separate
source switch like the recording (rejected: it would lose the splicer's checks and its automatic return).

## Design

### The cascade during an ad

1. Today's splicer, unchanged: the backup player types, anonymous, one random device per playback.
2. If the splicer has been waiting for **2 s** *(Claude's call: long enough to let the backups answer, ~1.3 s on the
   Shield, short enough that the freeze is barely seen)* and the channel's recording is readable: switch to the
   recording at its live edge (state **Behind**).
3. If the channel has no readable recording: the splicer's candidates also include the four working proxies, after
   the backup types, so a proxy is tried before the app gives up. Proxies are never used on a channel whose recording
   is readable *(Claude's call: keeps third parties for the ~20 % of channels that need them; Andrian saw this cascade
   and did not object)*.
4. Nothing clean anywhere: today's "Skipping an ad" wait, unchanged.

### Finding the recording

- At the start of every live stream, in the background, the app asks Twitch for the channel's newest archive video
  with the user's token (so a subscriber's own subscriber-only recordings work) and checks it is `RECORDING` and that
  usher hands out its playlist. The answer (readable recording id, or none) is kept for that playback.
- When none was found, look again at the moment it is needed: a stream that has just started may not have its
  recording yet.
- Proxy candidates are switched on for the playback when the answer is "none".

### States of a live playback

- **Live**: as today. The controls' bar shows a full track ending in a "LIVE" mark; Left on the bar (when a recording
  is readable) moves into the recording, one seek step back from its live edge.
- **Behind**: playing the recording. The bar shows the position on the broadcast's timeline and "−0:18" (time behind
  live); Left/Right seek as on past broadcasts (same steps and acceleration as the VOD seek bar); a **Back to live**
  button sits next to it. Back to live plays the live stream again through the splicer (if a break is still running,
  the cascade above runs again and may bring the viewer back to the recording's edge).
- At the switch into Behind because of an ad, a chip shows for a few seconds, like today's ad-free chip: "Ad break
  skipped · 18 s behind" / "Pausa pubblicitaria saltata · 18 s indietro" *(Claude's call)*.
- Pausing a live stream with the play/pause key *(Claude's call)*: while Live, resuming after more than 10 s continues
  from the paused moment on the recording (Behind) instead of jumping to live; with no readable recording, behaviour
  stays as today. The paused moment maps onto the recording by wall-clock time (recording start, live latency): a
  few seconds of error are fine.
- The stream ends while Behind: the recording plays to its end, then today's "stream ended" handling.
- Playing the recording here is still a live playback: it never writes the past-broadcast resume positions
  (`ResumePositions`) and never opens the VOD screen.
- Quality: the chosen quality carries across a switch (same height, or the nearest below); Auto stays Auto.
- The chat is untouched by all of this.

### Where it lives (module rules unchanged: `app` → `feature:*` → `core:*`)

- `core:twitch`: the recording lookup (GraphQL query + usher check), next to `ChannelQueries` and `VodSource`.
- `core:adblock`: proxy candidates, as extra player types (for example `proxy:eu.luminous.dev`) that the
  `CandidateMasterSource` resolves to the proxy URL; a playback switches them on through the splicer's constructor.
  The four hosts live in one list in code.
- `core:player`: `LiveStreamPlayer` gains a way to play a recording at its live edge or at an offset (today `playVod`
  cannot start at the default position: it turns 0 into 1 ms on purpose), and reports how long the splicer has been
  waiting.
- `feature:player`: the Live/Behind state machine in `PlayerViewModel` (or a class it owns), the bar and Back to live
  in `PlayerControls`, the chip in `PlayerCovers`. Reuse `vod/SeekBar.kt` rather than a second seek bar.
- Strings in `values/` and `values-it/`.
- Log events through `AdLog` (recording found or not, switch to the recording, back to live, proxy candidate used) so
  the emulator and Shield checks can read what happened from logcat.

### Look

The bar, the LIVE mark, the "−0:18" label, the Back to live button and the chip are drawn first in the FigCraft
mockups (`design/xtra-tv.figcraft`, the player's controls frame, Live and Behind states, 1920×1080) and approved by
Andrian before any UI code, as every screen so far. They follow the VOD controls' bar.

## Verification

- Test-first throughout, full suite green before every commit (project rule).
- Unit tests with MockWebServer fixtures: the recording lookup (recording, finished archive, none, 403 for
  subscribers), the 2 s threshold, staying on the recording after the break, Back to live, rewind from Live, quality
  carried over, proxies only when there is no readable recording, the user token never sent to a proxy host.
- Compose tests for the bar in both states, the button and the chip, with the TV key-input helper.
- On the emulator (`XtraTV_API30`): a forced break (a debug-only way to make every candidate fail, like Plan 1's
  `master` extra), the switch, rewind, Back to live; read the `AdLog` events.
- On the Shield, after asking Andrian: 10 minutes Behind on a recording longer than 8 hours with chat open; CPU and
  memory compared with live. If parsing the long `EVENT` playlist every ~12 s costs too much, limit rewind to the
  last 2 hours by trimming the playlist window (the builder's call, with the numbers in the ledger).

## Left to the builder

The GraphQL query's exact shape (the spike used `user(login) { videos(first: 1, type: ARCHIVE, sort: TIME) { … status
createdAt } }`), how the player waits and switches inside `LivePlayer` versus `PlayerViewModel`, the bar's seek steps,
how the debug-only forced break works, and the class names.

## Release

When Plan 7 is done and checked on the Shield: release v0.2.0 (it also carries Plan 6's permission-dialog fix,
a9a2717), with Andrian's OK for the tag.
