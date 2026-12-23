# In the player: zapping, channel points, polls and predictions, even volume — design

Plan 9 of Xtra TV. Builds on the main design (`2026-12-12-xtra-tv-design.md`) and on Plans 1–8. Decided with Andrian in
conversation on 2026-12-14; the parts marked *(Claude's call)* are proposals he can still correct. Plans 10 (getting in:
deep links, a snappier start, voice search) and 11 (Settings → Appearance and Player, followed categories in Browse,
past-broadcast positions synced with Twitch) come after, designed one at a time. Twitch Drops are out ("lasciamo stare i
drops").

## Why

The player is where Andrian spends his time. Four things make watching better without leaving it: moving to the next
stream of the list he came from, channel points that collect themselves, the polls and predictions the channel runs, and
streams that are not much louder or quieter than one another. The product rules hold: minimal, fast on the Shield 2019,
nothing for its own sake.

## Goals

1. **Zapping, on purpose only.** Andrian: Left/Right must not change the stream by themselves, "sennò si rischia di
   cambiare stream per sbaglio". With the controls shown, an arrow on each side of the video when the list he came from
   has a stream before / after; each arrow shows where it leads (picture and name); pressing it (OK) opens that stream.
   With the controls hidden, Left/Right keep showing the controls, as today.
2. **The list he came from.** Andrian chose "la 1": Following, Browse → Live, a category's streams — whichever list opened
   the stream, in its order. Search's results open a channel's page or a category's page, so search zaps only through a
   category opened from it *(Claude's call: no search result opens a stream today)*. Opened from a channel's page (one
   stream): no arrows.
3. **Channel points collect themselves.** While a live stream plays, Xtra TV tells Twitch he is watching (the
   "minute-watched" events the official player sends) and claims the bonus when Twitch offers it. Andrian: "sì, va bene"
   to Twitch knowing what he watches, as with the official app.
4. **Polls and predictions, to look at.** Shown only while the chat is shown (beside or over the video); with the chat
   hidden, nothing (Andrian: "mostrali solo con la chat non nascosta"). No voting, no betting.
5. **Even volume.** Streams brought to a similar loudness (Andrian: "sì").

## Non-goals

- Voting in polls or betting points on predictions; showing the points balance *(Claude's call: keeps the player clean)*.
- Twitch Drops (not claimed, not shown). Drop progress may advance by itself as a side effect of goal 3; nothing else.
- Zapping through channels that were not in the list (a live channel that started after the list was opened appears once
  the list is opened again).
- A switch for even volume now: it comes with Settings → Player in Plan 11 *(Claude's call)*.
- Watch streaks, claims for other channels, the original Xtra's statistics and diagnostics.

## Anti-goals (a failure even if it works)

- Changing stream by accident.
- Minutes reported while nothing plays (paused, buffering, the screen stopped): Twitch must see the watching that
  happens, no more.
- A second ExoPlayer or decoder (2 GB of RAM), or a measurable CPU cost on the Shield for the volume.
- Polls or predictions covering the video when the chat is hidden.
- The account's token sent anywhere but Twitch.

## Approaches considered

**Where the zapping list comes from** *(chosen by Andrian: "sì, vanno bene tutte e due")*
1. *Chosen:* a snapshot of the list (each stream's login, name, picture) and the position, handed to the player when the
   stream is opened. No extra request; switching is instant. Cost: a channel gone live since is missing until the list
   is reopened; one gone offline is skipped when pressed.
2. The player asks Twitch again for the source list (Following, popular, category, search) when the controls show.
   Always current, but one more request each time and four kinds of query in the player.

**Even volume** *(chosen by Andrian)*
1. *Chosen:* Android's own dynamics processing (`android.media.audiofx.DynamicsProcessing`, Android 9+; the Shield runs
   11) on the player's audio session: a compressor and a limiter with a little make-up gain, so quiet streams come up and
   loud ones are held, without clipping. Computed by the system's audio stack, cheap.
2. An ExoPlayer audio processor measuring loudness (EBU R128) and applying gain in the app: more precise, more CPU.
3. `LoudnessEnhancer`: gain only; rejected, it clips streams that are already loud.

**Channel points: whose implementation to port** *(Claude's call, after reading both, with Andrian's question "vedi se
xtra plus ha migliorato il sistema")*
1. *Chosen:* the original Xtra's (thiscallnet, our `master` branch): minutes counted on actively playing time only (not
   paused or buffering), a random seconds offset per session, the spade URL found in Twitch's settings script and found
   again if it stops working; claims queued, de-duplicated, ignored for another channel or user, with a fallback that
   asks Twitch for an available claim when the socket missed it.
2. XtraPlus's (razeNFR/XtraPlus at e378c77): a fixed 60 s timer while the socket is open (paused or not), one claim try
   with errors ignored, the spade URL cached for the process. Rejected: it reports minutes nothing was watched and loses
   claims.

There is one way for polls, predictions and the bonus notice: Twitch's "Hermes" socket
(`wss://hermes.twitch.tv/v1`, the PubSub topics `polls.<channel>`, `predictions-channel-v1.<channel>`,
`community-points-user-v1.<user>`), ported from the original Xtra and trimmed. Twitch's official EventSub offers polls
and predictions only to the broadcaster, never to a viewer.

## Design

### Zapping

- The lists that open streams (Following, Browse → Live, a category's streams) hand the player the snapshot and the opened
  stream's position. A channel page opens with no list.
- The player's controls show, beside the video, a left arrow when there is a stream before and a right arrow when there
  is one after, each with that stream's picture and name *(Claude's call)*. They are focusable like the other controls
  (D-pad, then OK).
  ```
  [◀ kairo_tv]          (video)          [mossyboots ▶]
  ```
- Pressing one opens that stream as opening it from the list would: a fresh resolve and splicer, the chat of the new
  channel, the quality back on Auto (the next channel may not have the one chosen; decided 2026-12-23), Plan 7's recording lookup and Plan 9's points for the new channel. The arrows then
  point at its own neighbours.
- A neighbour that turns out offline when pressed is skipped to the next one in that direction *(Claude's call)*; with
  none left, the arrow disappears.
- The snapshot does not survive the app being killed: after a restore, no arrows.
- A switch replaces the player screen: Back returns to the list, with the focus on the card of the stream being watched
  *(Claude's call)*. The list learns it through a navigation result in `core:navigation` (no feature depends on another).
- The "stream ended" and "couldn't open this stream" screens show the same arrows when the list has a stream before or
  after, so an offline stream is one press from the next *(Claude's call)*.

### Channel points

- For the person watching (Plan 8: their token, their user id), while a live stream of a channel plays, live or behind on
  its recording after an ad break (Plan 7) *(Claude's call: he is still watching that broadcast; otherwise staying
  behind for hours would stop the points)*: one minute-watched event per minute of actively playing time.
- The bonus: when Hermes says one is available (or the fallback finds one), it is claimed at once; the claim is retried
  as the original does on a failure that may pass, and dropped on a refusal.
- On a claim, a chip for a few seconds where "Ad break skipped" shows, e.g. "+50 channel points" / "+50 punti canale"
  *(Claude's call)*.
- Only while the player screen is shown (Plan 7/8's rule: a screen in the back stack acts on nothing). Signed in only.

### Polls and predictions

- While the chat is shown (beside or over the video), an active poll or prediction is a card at the top of the chat
  column: the question, the options with their share, the time left; when it closes, the result for a few seconds, then
  it goes *(Claude's call)*. With the chat hidden, nothing is shown, and the socket need not listen for them.
- Hermes sends only changes: when a stream opens with the chat shown, or the chat is shown again, the app asks Twitch once
  for the poll and the prediction already running, as the original Xtra does (`loadCurrentPredictionSnapshot`,
  `ChannelPointsPredictionContext`) *(Claude's call: otherwise a locked prediction would show only when it is resolved)*.
- A card can be collapsed or closed (Andrian, 2026-12-15: "devo anche essere in grado di collassare o chiudere il poll").
  With the controls shown it has two buttons, collapse and close; collapsed it is one line (the leading option, its share,
  the time left) that opens again with the same button; closed, that poll or prediction does not come back, not even for
  its result, while the next one shows as usual. The same for predictions *(Claude's call)*.

### Even volume: dropped

Built, heard by Andrian on 2026-12-15 and dropped ("scartiamo tutta sta cosa"): the dynamics processing also worked inside a
stream, evening voices and bringing up the background music whenever nobody spoke. Streams sound as they come from Twitch.
Between channels the difference is real (about 20 dB among nine Italian ones that day); only one steady gain for each channel
would be worth trying, if it is ever asked for again.

What was planned:

- On every playback (live, past broadcasts, clips) *(Claude's call: the same TV, the same ears)*, the dynamics processing
  is attached to the player's audio session; settings are the builder's.
- Target *(Claude's call)*: between a quiet and a loud stream (a chatting streamer and a loud game), the loudness gap
  measured over a minute of each shrinks to within 6 LU, measured in debug builds only (a meter on the audio path that
  logs, never shipped); the last word is Andrian's ear at the Shield check.

### Where it lives (module rules unchanged)

- Twitch's network side (the Hermes client, the minute-watched reporter and the spade URL, the claim and context
  queries) belongs with the other Twitch queries; the player feature decides when each runs. A new core module is fine if
  the code is big enough to deserve one (the builder's call).
- Even volume belongs to `core:player` (the one ExoPlayer).

### Look

Drawn in `design/xtra-tv.figcraft` and approved by Andrian before any UI code: the two arrows with the controls (chat
beside, chat hidden), the arrows on the "stream ended" screen, the points chip, a poll card and a prediction card in the
chat column (active and closed). English and Italian copy.

## Verification

- Unit tests, test first: the arrows from a snapshot (first, middle, last, single stream, none), skipping an offline
  neighbour; the minute clock (playing, paused, buffering, behind on the recording, screen stopped); claims (queue,
  duplicate, another channel, another user, fallback); the poll and prediction cards from Hermes messages (active,
  updated, closed, chat hidden); the volume processor attached and released with the playback.
- Early, before building on it: on the emulator and then the Shield, that Twitch accepts the claim and the minute
  events with the TV sign-in Xtra TV uses (no integrity check refusing it). If it does not, stop and ask Andrian.
- Shield, after asking: CPU and memory with the socket open and the volume processing on, against Plan 7's numbers (live,
  chat beside, 1080p: about 42 % CPU, 211 MB); a points bonus claimed by itself; a stream switched with the arrows.

## Left to the builder

Names and modules, the snapshot's transport, the minute reporter's retries, the processing's parameters, the exact
cards' layout within the mockups, and the test names.

## Release

v0.4.0, with Andrian's OK on the push and the notes.
