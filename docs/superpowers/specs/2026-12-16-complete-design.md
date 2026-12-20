# Xtra TV complete: Plans 12 to 15, then 1.0

**Status:** approved by Andrian on 2026-12-16. Plan 12 built on 2026-12-17 (plan
`docs/superpowers/plans/2026-12-17-plan-12-following.md`) and released as v0.6.0. Plan 13's mockups approved on
2026-12-17 (branch `plan-13-browse`); Plans 14 and 15 not started. Each plan starts with its own mockups and its own
implementation plan; this document is the roadmap and what each plan must do.

## Why

v0.5.0 is "usable"; Andrian wants Xtra TV "complete" before 1.0. Using it, he looked for Follow, wanted to sort
Browse, and wanted to see the channels he follows that are offline; then he asked for everything a complete TV client
should have, not only those ("fai il piano per tutte").

"Complete" here means what Twitch's site and Xtra (branch `master`) offer for watching, less what was turned down
(the memory's decisions note) and what has no use with a remote.

## Goals

- Follow and unfollow channels and categories; see every followed channel, offline too, and their new videos.
- Sort and filter live streams; lists that go on loading instead of stopping at 30, 40 or 60.
- A category's videos and clips; a channel's highlights, uploads and schedule; past broadcasts in Search.
- In the player: following a raid to its channel, speed for videos, chapters, positions synced with Twitch.
- 1.0: a measured, faster start.

## Out, and why

- Turned down before: several streams, picture-in-picture, Drops, a web login, sending chat, even volume, and the
  rest of the decisions note's list.
- Turned down on 2026-12-16 by Andrian: Plan 11's proposals (focus colours, card size, a default quality, stream
  details at start, the "ad skipped" chip) and links that open the app from outside ("inutile su una tv").
- Voice search: Gboard's already works in the search field (Andrian, 2026-12-16).
- Proposed by Claude and accepted with the scope: downloads (the Shield's storage; a TV is always online), live
  notifications (barely visible on Android TV), sleep timer and audio only (the TV has its own timer; no use on a
  TV), viewer list, teams and channel panels (no use with the remote), a tags filter (tags are chosen by typing).
- A settings page for any of this: an order or a filter is chosen, and remembered, where it is used.

## Anti-goals (a failure even if it works)

- An unfollow, or a change of stream, by one press too many on the remote (a raid followed at the end of its
  countdown is not one: it is what the person waited for).
- A cost during playback on the Shield: the lists are network and UI only; the player's additions use the Hermes
  socket that is already open and no second decoder.
- Following or unfollowing on Andrian's account during tests without his OK: a follow notifies the streamer.
- New mockups mixed into the existing Screens page, where Andrian cannot find them.

## Constraints

- `AGENTS.md`: tests first, the full suite before every commit, no warnings, every text in 15 languages, colours and
  sizes only from `core/designsystem` (a missing token goes to `docs/design-system.md` first).
- Mockups in `design/xtra-tv.figcraft`, approved by Andrian, before UI code. **Each plan has its own page in the file**
  ("Plan 12 · Following", "Plan 13 · Browse and categories", "Plan 14 · Channel and search", "Plan 15 · Player"),
  with all its screens and states (Andrian: "una sezione per ognuno di questi step"). New shared components still go
  on Components; a plan's page keeps its screens after release *(Claude's call)*.
- Twitch: plain GraphQL with the TV client's token, as today; Twitch's persisted queries where a mutation needs them
  (as `PointsQueries`). The token is never logged and goes to Twitch only.
- The arrows between live streams follow the list the stream was opened from: a sorted or filtered list is that list;
  in a list that loads in pages they go through what is loaded *(Claude's call)*.
- Plan 15 touches playback: CPU and memory measured on the Shield against v0.5.0, as for Plan 9.

## Approaches (how to split it)

- **A, one plan per screen group, each its own release (chosen: "dividila in piani").** Each part reaches the TV when
  ready, the pull requests stay small, a stopped session loses little. Cost: a mockup round and a review per plan;
  shared pieces are designed whole in the first plan that needs them.
- B, one plan for 1.0: one mockup round and one review, but a very long branch, nothing on the TV until the end.
- C, shared pieces first, then the screens: the first release shows almost nothing, and the pieces are designed
  without the screens that use them.

## Roadmap

| Plan | What | Release |
|---|---|---|
| 12 · Following | Follow a channel; every followed channel; their videos | 0.6 |
| 13 · Browse and categories | Order and language; a category's page; followed categories; lists that keep loading | 0.7 |
| 14 · Channel and search | Video types and order; clips of the last 24 hours; schedule; recent searches, videos in Search | 0.8 |
| 15 · Player | Raid, speed, chapters, positions synced with Twitch | 0.9 |
| A faster start | Measure, baseline profile, measure again | 1.0 |

Each plan: mockups on its page → Andrian's OK → implementation plan → build on a branch → one review → pull request
→ release with Andrian's OK. Plan numbers 10 and 11 are retired: their parts went into this roadmap or were turned
down.

## Shared pieces

Each is built by the first plan that needs it, designed in its whole shape so later plans only reuse it.

- **Follow (Plan 12, categories in 13).** Whether the person follows a channel or a category, and the toggle. The
  logic lives in a core module both the channel page and the player use (features never depend on each other).
  Unfollow asks first: title and body, Cancel first and focused, as the app's other confirmations. Hidden when
  nobody is signed in and on the person's own channel *(Claude's call)*.
- **Order and filter panel (Plan 12, full shape).** A `SidePanel` opened by a pill beside the page's tabs, with groups
  of rows: Order (one choice) and, where it applies, Language (one or more, "All languages" first) and video Type.
  Plan 12 needs Order only, but its mockups also draw the panel with Language and Type, so 13 and 14 reuse it.
  Choices are remembered per person: the order per list, like the selected tabs; the languages once for every list,
  since they say who is watching, not what a list is for (pick Italian on Browse and a category shows Italian too)
  *(Claude's call; proposed to Andrian on 2026-12-17)*. Languages: every
  language Twitch offers for streams, the person's app language first, then the rest by name *(Claude's call)*.
- **Lists that keep loading (Plan 13, everywhere).** Sources take a cursor and answer a page; a grid asks for
  the next page when the focus reaches its last row, with a loading row while it comes and a retry when it fails.
  *(Claude's call, 2026-12-17, writing Plan 12's plan: Following's Channels tab orders by last live, name or follow
  date, which needs every follow, so it reads all pages at once as the Live tab does; the first list that keeps
  loading is Browse's, in Plan 13.)*

## Plan 12 · Following (0.6)

1. **Check with Twitch first, before the mockups.** Debug-only code in the dev build on the emulator, never committed,
   sent through `GqlClient` so the token stays in the app:
   a. `FollowButton_FollowUser` for a channel id that does not exist: the kind of error says whether Twitch accepts
      the TV token for it (no side effect);
   b. with Andrian's OK, follow and unfollow one channel he picks;
   c. `user.follows` (with `lastBroadcast` and `followedAt`) and `user.followedVideos` answer with the TV token.
   If (a) or (b) fails, Follow leaves the plan and the lists stay. The dev build must be signed in with Andrian's
   account on the emulator; signing in is his.
   **Done 2026-12-17** (the emulator's test account, channel `riotgames`, Andrian's choice of a big channel without
   follow alerts): following, the follow state and unfollowing all work with the TV token; `user.follows` gives the
   list with `followedAt` and `lastBroadcast`. Two findings change the build:
   - every query sent with the token must be a named operation: an anonymous one answers `"service error"` on
     `follows`, `followedLiveUsers` and `followedVideos`;
   - `currentUser.followedVideos` answers `null` for the TV token, even while following a channel with videos. The
     Videos tab is built instead from the followed channels most recently live (by `lastBroadcast`), asking
     `users(ids: …) { videos(first: …, sort: TIME) }` for them in one request (up to 100 ids), newest first across
     all *(Claude's call: the 30 most recently live channels, 5 videos each)*.
2. **Following gets tabs, as Browse: Live · Videos · Channels.** The mockups also show the other way, one page with
   the three as sections; Andrian chose the tabs when he approved the mockups (2026-12-17: "Approvati, a schede").
   - Live: as today, with popular channels when nobody followed is live.
   - Videos: the followed channels' latest videos of every type, newest first: the channel page's video card,
     which says the type, plus the channel's name; opens the past-broadcast player *(Claude's call on the types)*.
   - Channels: everyone followed, as the channel's shape with its picture, the name, and "Live now" or when they were
     last live. Order: last live (first), name, followed since. Opens the channel page.
3. **Follow on the channel page,** a pill in the header beside Watch live (Watch live keeps the first place and the
   focus when live), there when offline too; states: Follow, Following, working, failed. **In the player,** a round
   heart after Info in the controls (Andrian, 2026-12-17: "un mini follow con solo il cuore in line con gli altri
   bottoni"). Follow is a playful button with its own red, not the accent (Andrian: "non per forza deve essere viola
   come tutto, questo è un bottone particolare"): `FollowButton`, an empty heart on grey when not followed; followed,
   red (`xtra.color` `follow` #F0284A, `on-follow` white, 4.1:1) with the heart full, and the round one in the
   Cookie9 shape. Pressing it bursts the circle into red with six little hearts, then it settles into the cookie
   (about 600 ms, a spring); unfollowing shrinks it back into the grey circle. Focused and followed, a white ring
   keeps the red. New in the design system: the two colours, `Icon/Follow` (the empty heart) and `FollowButton`.
4. Twitch, from Xtra (`master`): `SelfFollowingUser`, `UserFollowedUsers` (`app/src/main/graphql/`, sent as
   named plain queries on `currentUser`/`user(login:)`); `FollowButton_FollowUser` (hash `800e7346…`) and
   `FollowButton_UnfollowUser` (hash `f7dae976…`), persisted, input `targetID` and `disableNotifications`
   (`app/src/main/java/com/github/andreyasadchy/xtra/repository/GraphQLRepository.kt`, around lines 2096 to 2130).
   Not `UserFollowedVideos`: see step 1.

## Plan 13 · Browse and categories (0.7)

- **Checked with Twitch first, 2026-12-17** (debug-only probe in the dev build on the emulator, never committed,
  through `GqlClient`; the emulator's test account; Chess followed and unfollowed with Andrian's OK, so the account
  follows no category again; the answers are in `.superpowers/sdd/plan-13-browse/`). Everything works with the TV
  token as named plain queries, except the two game mutations, which are persisted:
  - Orders: `RELEVANCE` is not Most viewers (10 of 30 in common, big and small channels mixed), so Recommended
    stays. `VIEWER_COUNT_ASC` and `RECENT` both list streams with 0 or 1 viewers (Twitch has thousands).
  - Pages: `streams(first:)` is capped at 30 ("must be between 1 and 30"), `games` takes 100; the next page with
    `after:` works everywhere (Browse, a category's streams, videos and clips, a channel's videos and clips,
    `searchUsers`, `searchCategories`). Live lists move between two requests: page 2 repeats about one item of page 1,
    so appending drops the ones already there. Clips and `searchUsers` give a cursor on the last edge only (the others
    are `""`): the next page starts from the last edge's cursor, and none means the end.
  - Languages: `broadcasterLanguages: [Language!]` for streams and clips (35 values, `OTHER` and `ASL` among them);
    a category's videos take `languages: [String!]`, where `it` and `IT` give the same. Two languages together work.
  - A category: `game(name:) { streams(…, options: { sort, broadcasterLanguages }) }`, `videos(first, after,
    languages, types, sort: TIME | VIEWS)`, `clips(first, after, criteria: { languages, period })` (`LAST_DAY` works).
  - Followed categories: `currentUser { followedGames(first: 100, type: ALL) { nodes { … } } }`; a category's
    state: `game(name:) { id self { follow { followedAt } } }`; `FollowGameButton_FollowGame` (hash `b846b65b…`) and
    `FollowGameButton_UnfollowGame` (`811e02e3…`), input `gameID`. Unfollow's answer has no `error` field (as for
    channels).
  - Search: `searchFor` gives 10 per group with a cursor; `searchUsers` and `searchCategories` give 30 per page.
- **Mockups approved by Andrian on 2026-12-17** (page "Plan 13 · Browse and categories", 14 frames: Browse, a
  category's page, states). What they settle *(Claude's calls, shown in the page's notes and approved with it)*:
  - Browse's tabs: Live · Categories · Followed. The Order pill only on Live, labelled with what is chosen: "Most
    viewers", "Most viewers · Italiano", "Most viewers · 2 languages". Followed is hidden when nobody is signed in;
    following no category says so, with a button to Categories.
  - The panel's Language group: All languages, then the app's language, then the rest by their own names.
  - A category's header: the box art, the name, "18.1K viewers · 1.2K channels live", the Follow pill on the right.
    The pill beside Videos says "Past broadcasts · Newest first" (the defaults); beside Clips, the period ("Last
    week", the default).
  - A list's next page: placeholder cards below the last row while it loads; if it fails, "Couldn't load more
    channels" (videos, clips, categories) with Try again, and what is loaded stays.
  - Nobody live in the chosen languages: "Nobody streams Chess in Italiano right now" (or "in 2 languages"), with
    an All languages button.
- **Order and Language** on Browse → Live and on a category's live streams. Order: Most viewers (first, today's
  order), Recently started, Recommended (`StreamSort` `VIEWER_COUNT`, `RECENT`, `RELEVANCE`). Fewest viewers
  (`VIEWER_COUNT_ASC`) is dropped: it lists only streams with 0 viewers (Andrian, 2026-12-17: "Sì, toglilo"). Language:
  `options.broadcasterLanguages` (Xtra's `GameStreams.graphql`, `TopStreams.graphql`).
- **A category's page:** Live · Videos · Clips, and a Follow pill in its header. Videos: `GameVideos` (type and
  order as in Plan 14); Clips: `GameClips` with the periods of Plan 14. Language applies to all three
  *(Claude's call)*.
- **Followed categories** in Browse (agreed in the old Plan 11): a tab beside Live and Categories in the mockups;
  `FollowingGames_CurrentUser`, `FollowGameButton_FollowGame` and `_UnfollowGame` from Xtra.
- **Lists that keep loading** everywhere: Browse (30 live, 60 categories), a category (30 live, videos and clips), a
  channel's videos and clips (40). Search's results go to Plan 14 *(Claude's call, 2026-12-17, writing Plan 13's
  plan: they are two groups of 10 in one scroll, channels then categories, with no last row to reach; loading more
  of them changes Search's layout, which Plan 14 redraws anyway with recent searches and videos)*.
- **The Order and filter panel moves into the design system** first: Plan 12 built it inside Following (`OrderPanel`
  in `feature/following`), with the Order group only. Lift it into `core/designsystem` with its Order, Language and
  Type groups, as "Shared pieces" says, so Browse, a category and the channel page use the same one (found by Plan
  12's final review, 2026-12-17).
- **A category's Follow** reuses Plan 12's `FollowButton` and `FollowToggle`'s states (with the game mutations).
- **A group of rows, less round at its ends:** `large` (24) instead of `extra-large` (40), inner corners still
  `small` (12), the focused row still a pill. In an 80 px panel row, 40 made the group's first and last rows half
  pills (Andrian, 2026-12-17, looking at the Videos panel: "Abbassalo a 24"). It changes every `GroupRow`: Settings,
  the player's panels, the Order panel; the sign-in code's boxes keep `extra-large`. In the mockups the `Row` and
  `PanelRow` components already have it; `docs/design-system.md` and `GroupRow` change together in the build.
- **Fixes Andrian found on the Shield (0.6.0), 2026-12-17, to include in Plan 13** ("Segnati queste cose da
  includere come fix"), with photos:
  - **The channel page's videos and clips go over its buttons:** scrolled down, the cards draw over the Videos and
    Clips tabs and the period pills instead of passing under them or stopping below them.
  - **Back from the channel page to the live it was opened from does not start the stream again:** the player shows
    its controls over a black video.
  - **The chat starts empty:** load the previous messages, at least 50 when Twitch's history allows, so the chat
    has context when a stream opens. Twitch's chat sends no history of its own; Xtra fetches it from
    recent-messages.robotty.de, a third party that would learn which channel the TV is watching (never the token).
    Andrian, 2026-12-17: "Usa anche te recent-messages.robotty.de. come xtra". The last 100 messages *(Claude's
    call: Andrian left the number open; the chat shows about 20 at a time, 100 gives context and stays light)*; a
    channel the service was not following yet answers few or none the first time.
  - **Emote sizes too close:** "Cambia poco tra small medium e large lo step è troppo piccolo". Small, Medium and
    Large become 28, 40 and 56 px (each step ×1.4), Andrian's pick ("Proposta B") from a picture of the sizes;
    every service's emote is loaded at 2x, so 56 draws them at their own size.
  - **A shaded chat row stops with its words:** "lo sfondo deve arrivare al bordo della chat anche se il messaggio
    non occupa tutta la riga". With alternate rows on, a shaded row spans the chat column side to side, its text
    still inset; it takes half the line spacing above and below, so the rows read as stripes (Claude's call).

## Plan 14 · Channel and search (0.8)

- **Videos:** Type (Past broadcasts first, Highlights, Uploads; `BroadcastType`) and Order (Newest first, Most
  viewed; `VideoSort` `TIME`, `VIEWS`) in the panel (`UserVideos.graphql`).
- **Clips:** "Last 24 hours" before Last week (`LAST_DAY`).
- **Schedule:** a third tab with the coming segments (title, day and time, category), and an empty state
  (`UserSchedule.graphql`).
- **Search:** recent searches when the field is empty, per person, the last 8, one press to search again, a way to
  clear them *(Claude's call on the numbers)*; past broadcasts as a third group of results (`SearchVideos.graphql`).
  Results that keep loading, moved here from Plan 13: `searchUsers` and `searchCategories` give 30 a page, with the
  cursor on the last edge only.
- **Checked with Twitch, 2026-12-17** (anonymous plain queries from the PC with the TV client id, reads only; the
  app sends the same queries with the token when someone is signed in):
  - A channel's videos: `user.videos(first, after, types: [BroadcastType!], sort: TIME | VIEWS)` works for
    `HIGHLIGHT` and `UPLOAD` too. Every edge carries the last edge's cursor.
  - Schedule: `user.channel.schedule.segmentList(first: 10) { edges { node { id title startAt endAt isCancelled
    categories { displayName boxArtURL } } } pageInfo { hasNextPage } }` gives the coming segments, the one under way
    first; `segments` (no arguments) starts at the beginning of the week instead, so it is not used. A channel with no
    schedule answers `schedule: null` (xQc, Kai Cenat, Pokimane) or no segments; Caedrel, HasanAbi, Shroud and elxokas
    have one. Times are UTC.
  - Search: `searchFor(userQuery, platform: "web")` already answers a `videos` group of 10 beside `channels` and
    `games`. The same `searchFor` with `target: { index: CHANNEL | GAME | VOD, cursor, limit: 30 }` continues one
    group 30 at a time, its cursor on the group (`"MTA="` after the first 10, `""` at the end), and its first 10 are
    exactly the group's, in the same order. `searchUsers` and `searchCategories` order by name, not as the groups
    do, so "Show all" uses `searchFor`'s targets instead.
- **Decided with Andrian on 2026-12-17:**
  - Search's results are **groups with Show all** (Andrian's pick, over tabs): Channels, Categories, Videos, each
    one row; "Show all" is the row's last item, so Right reaches it, and opens a page ("minecraft · Channels") whose
    grid keeps loading. *(Claude's calls, approved with the sketch: one row per group, Show all as the last item.)*
  - Recent searches: a search is remembered when one of its results or a Show all is opened, not at each letter;
    the last 8 per person, newest first, under the empty field, with "Clear recent searches" last.
  - The channel page takes the category page's pill and `ChoicePanel` beside its tabs: "Past broadcasts · Newest
    first" on Videos (Type, Order), the period on Clips (Last 24 hours first); the period chips go. The choices are
    the same for every channel and remembered per person.
  - Schedule: a third tab, one row per segment with the day and time in the TV's time zone, the title and the
    category; the segment under way is marked, a cancelled one stays with "Cancelled". The next 10.
- **Mockups approved by Andrian on 2026-12-17** ("Approvati"; page "Plan 14 · Channel and search", 12 frames: six of
  a channel's page, six of Search). What they settle *(Claude's calls, shown in them and approved with them)*:
  - The channel's Videos panel has Type and Order only (no Language on a channel); the Clips panel has Period only.
  - Schedule rows: the day and time on the left ("Today · 09:30 – 13:30", "Fri 19 Dec · 14:00 – 21:00"), the title
    in line with the grid's second column, the category with its small box art on the right. The segment under way
    has the LIVE badge reading "Now"; "Cancelled" follows the title in the meta colour. No schedule: "xQc has no
    schedule", "Streams they plan show up here.", with the video icon.
  - Recent searches: "Recent searches" over two columns of four rows, each with the search icon (the file has no
    clock icon); "Clear recent searches" is a quieter pill below. The empty field reads "Channels, categories and
    videos".
  - Results: "Channels", "Categories", "Videos" over one row each (channel tiles, box art, video cards); Show all is
    a tile of the row's size with a chevron, "Show all" and the group's name. The page scrolls down; the field stays.
  - Show all: a page without the top bar, its title the group ("Channels") with the query beside it ("minecraft"),
    and a grid that keeps loading with the placeholder cards and Try again of Plan 13.

## Plan 15 · Player (0.9)

- **Raid: the player follows it by itself** (Andrian, 2026-12-16: "vorrei che il player cambiasse da solo se rimango
  fino alla fine del timer"). This is the one exception to Plan 9's rule that a stream which ends never moves on by
  itself. The chat's raid notice stays for incoming raids only.
- **Speed** for past broadcasts and clips, **chapters** for past broadcasts, **positions synced with Twitch** (agreed
  in the old Plan 11), and **one end screen** for past broadcasts and clips (the code has two alike).
- **What Twitch said (2026-12-19; scripts in `.superpowers/spikes/raids/`, findings in
  `.superpowers/sdd/plan-15-player/progress.md`):**
  - Raids: the Hermes topic `raid.<channel id>` is public (no token), one more topic on the socket `WatchSession`
    already has open. During the countdown `raid_update_v2` comes every second; when the raid leaves
    `raid_go_v2` comes up to 5 times: one raid is one `raid.id`. The message already carries the card's content:
    `target_id`, `target_login`, `target_display_name`, `target_profile_image` (70x70 in the address: ask 300x300, as
    Xtra does), `target_stream_category`, `target_viewer_count` (a string); and `raid_created_at` (epoch seconds),
    `force_raid_now_seconds` (90 in every raid seen), `transition_jitter_seconds` (0 to 4 seen). In 40 minutes on 585
    channels: 44 raids, 43 left 12 to 93 s after they were started (median 43 s: the streamer usually sends it
    before the 90 s are up), 1 was cancelled with `raid_cancel_v2`, also sent 5 times. A raid to the channel's own 24/7 rerun channel
    happens and is followed like any other.
  - Chapters: `video(id) { moments(first: 25, sort: ASC, types: [GAME_CHANGE], momentRequestType:
    VIDEO_CHAPTER_MARKERS) }`, Xtra's `VideoMoments`, answers without an account: per chapter
    `positionMilliseconds`, `durationMilliseconds`, `details.game { id displayName boxArtURL }`. A broadcast with one
    category has no moments; a category can come back (League of Legends, Chess, League of Legends); a moment can
    last 0 ms (dropped). No video tried had a second page.
  - Positions: with the TV token, `video(id) { self { viewingHistory { position updatedAt } } }` reads where the
    person left a broadcast (seconds, `null` if never), and `updateUserViewedVideo(input: { userID, position,
    videoID, videoType: "VOD" })` writes it; read back at once (tried on the emulator's test account).
- **Decided with Andrian on 2026-12-19:** the raid card is **A, in the chat column** where polls sit (over a bar
  across the video, "B").
- **Mockups approved by Andrian on 2026-12-19** ("Approvo"; page "Plan 15 · Player", 10 frames: four of the raid,
  four of speed and chapters, the two end screens). What they settle *(Claude's calls, shown in them)*:
  - The raid card (`RaidCard`): "Raid · 0:42 left", the raided channel's shape and initial or picture, its name, and
    "Forza Horizon 5 · 1.1K viewers"; "Stay here", a full-width button, focused. At the top of the chat column above
    the lines and any poll, also when the chat is over the video; with the chat hidden, the same card in the same
    corner over the video. The channel's shape and picture are the ones it has everywhere in the app. The time left is
    `raid_created_at` + `force_raid_now_seconds` − now, shown once a second: the only thing that changes on screen.
  - After `raid_go_v2` the card reads "Raid · going now" and the player opens the raided channel's live after a
    random wait between 0 and `transition_jitter_seconds`, as the site spreads its viewers.
  - After Stay here the stream plays on; when it ends, its end screen says "The stream has ended. Its raid went to
    driftwave:" and puts the raided channel first and focused ("Raid · Forza Horizon 5 · 1.1K", the category and
    viewers the raid message carried), then the next neighbour of the list. Opening it works as opening a
    neighbour: offline by then, its player says so.
  - Past broadcasts: the button group becomes Pause | Chat | quality | Speed | Chapters | Info. Speed shows the
    speed ("1×") and opens a side panel: 1×, 1.25×, 1.5×, 2×, the chosen one checked. Chapters opens a side panel of
    `PanelRow`s: the category, then "from 2:05:10 · 35 min"; the one playing reads "Now · from 0:00 · 2 h 05 min".
    Clips: Pause | Speed | Info (clips have no quality button in the app; the first mockup drew one, now hidden).
    Live streams: no change.
  - New icons `Icon/Speed` and `Icon/Chapters` (Material Icons "speed" and "toc", as the other icons).
- **Claude's calls, approved with the mockups and this section on 2026-12-19:**
  - When the raid card comes it takes the focus, unless a panel is open (then it takes it when the panel closes).
    OK on Stay here, or Back while the card shows, closes it and the stream plays on, so no press leaves the player
    by mistake. The D-pad shows the controls as usual, and the card is reached from them as a poll's buttons are.
    A card closed by Stay here does not come back for that raid.
  - The player follows the raid whatever the person is doing in the player (a panel open, the live paused or
    behind): waiting to the end is the choice, as on Twitch's site. Leaving the player ends it: no raid is followed
    from outside the player.
  - Following a raid opens the raided channel's live as an arrow opens a neighbour, so the arrows keep the list
    the first stream was opened from, and the chat, the points and the minutes move to the new channel.
  - A cancelled raid (`raid_cancel_v2`) loses its card at once; if its messages stop with neither, the card goes
    once the 90 s are past.
  - *(Added while writing the plan, 2026-12-19.)* The stream ends while its raid card shows (streamers end the
    stream as the raid leaves): a raid already "going now" is followed at once; one still counting goes first on the
    end screen, as after Stay here. Another person chosen while a past broadcast plays: nothing more goes to Twitch
    for it (the token would be the new person's, the history the old one's).
  - Speed: each video starts at 1×, and the one shared player goes back to 1× whenever it starts anything (a live,
    a recording, another video), so a live is never sped up. The replayed chat follows the player by itself. Pitch
    stays natural (Media3's own).
  - Chapters: the focus opens on the chapter playing; OK goes to the start of the one chosen and closes the panel.
    No chapters, one chapter, or a failed query: no Chapters button.
  - Positions: on opening a past broadcast, Twitch's position and the local one are both read; **the newer wins**
    (`updatedAt` against the time the local one was saved, which the local store starts keeping), and the Resume
    question offers it as today. While it plays the position goes to Twitch every 60 s, on stop and at the end (the
    length, so Twitch knows it was finished). Clips are not synced. Signed out, or Twitch failing: local only, and
    nothing is shown about it. The token goes to Twitch only, as always.
  - One end screen in code for past broadcasts and clips, placed as the mockups place both; what each offers and
    focuses stays as today.
- **Measure** on the Shield, against v0.8.1: a live with the raid topic (no change expected), a past broadcast at 2×
  (CPU and memory: the decoder works twice as fast).
- **Strings** in 15 languages: "Raid · %s left", "Raid · going now", "Stay here", "Its raid went to %s:", "Raid",
  "Speed", "Chapters", "Now", "from %1$s · %2$s", and a chapter's length ("2 h 05 min", "35 min").

## 1.0 · A faster start

*(2026-12-19: replaced by `2026-12-19-xtra-tv-1.0-design.md`, which splits 1.0 into Plan 16 · Up to date and fixed
and Plan 17 · A faster start. The paragraph below is the original.)*

Measure the cold start to Following and to a playing live on the Shield; add a baseline profile (AndroidX's
`profileinstaller` and baseline-profile Gradle plugin, generated on the emulator); measure again; release 1.0 with
Andrian's OK.

## Left to each plan

- The look of every piece, on its mockup page; the wording in 15 languages.
- Page sizes, how many rows ahead a list asks for the next page, retry and failure texts.
- Which core module holds the follow logic and the paged sources.
