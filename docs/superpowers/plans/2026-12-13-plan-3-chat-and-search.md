# Plan 3: chat and Search

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Read-only Twitch chat in the player, as people see it on Twitch (Twitch, BetterTTV, 7TV and FrankerFaceZ emotes, animated ones moving, 7TV zero-width emotes stacked, badges, name colours, sub/gift/raid/announcement notices), placed beside the video by default or over it, and a Search screen for channels and categories whose category page shows live streams.

**Architecture:** A new JVM module `core:chat` holds the IRC client, the message parser, the emote catalogue built from a Hilt set of `EmoteProvider`s (one per service) and a `ChatSession` that turns the socket into a bounded list of renderable lines. The player draws the chat column in one of three positions. `feature:search` adds two destinations (Search, Category) and a top-navigation item. Twitch data (search, category streams, badges) comes from plain GraphQL queries in `core:twitch`, as Plan 2's.

**Tech Stack:** As Plan 2, plus OkHttp WebSocket (already in `core:twitch`'s OkHttp 5.4.0) and Coil 3.5.0's `coil-gif` (animated WebP and GIF).

**Spec:** `docs/superpowers/specs/2026-12-12-xtra-tv-design.md` ("Goals: Chat, Search, Player", "Parts of the app: core:chat, EmoteProvider", "Screens: Search, Player chat positions", "Verification", "Risks: 2 GB RAM"). Mockups: `design/xtra-tv.figcraft` frames `Player · chat beside video (default)`, `Player · chat over video, see-through`, `Player · chat over video, solid`, `Search · results`, `Search · no results`; components `Chat line`, `Channel result`, `Category card`. Plan 2's ledger has the conventions this plan keeps (px → dp, device checks on the emulator `XtraTV_API30`).

## Global Constraints

- Everything in Plan 2's Global Constraints still applies: toolchain, module direction (`app` → `feature:*` → `core:*`, features never depend on each other), strings in `values/` and `values-it/`, dp = px / 2, OLED rules, never an ad, no Twitch logo, no app screenshots in the repository, commits without AI attribution.
- Device checks run on the emulator `XtraTV_API30`, picked by `adb -s <serial> emu avd name`; the Shield only for the last task, after asking Andrian.
- Chat must never cover the video by default: the default position is **beside the video**.
- 2 GB RAM: at most 150 chat messages kept, at most 25 most recent lines with animated emotes (older lines show the first frame), emotes decoded at 2x (56 px tall at most).
- Read-only chat: anonymous IRC login (`justinfan` + 4 digits); never send a message, never use the user's token for chat.

## Review Focus

1. **Emotes after emoji.** Twitch's `emotes` tag counts Unicode code points, not UTF-16 units; a message with an emoji before an emote must still cut the emote in the right place. Test in Task 2: `IrcParserTest.emoteRangesCountCodePoints`.
2. **The chat connection drops or Twitch sends RECONNECT.** Expect a reconnect with backoff (1, 2, 4… up to 30 s), one JOIN per connection, no duplicate lines. Test in Task 2: `ChatConnectionTest.reconnectsAfterDropAndOnReconnect`.
3. **A very busy chat** (hundreds of messages a minute). Expect at most 150 messages kept and screen updates batched, no growth in memory. Test in Task 4: `ChatSessionTest.keepsAtMost150AndBatches`.
4. **An emote service is down, or the channel has no 7TV/BTTV/FFZ account (404).** Expect chat to keep working with the other services and Twitch emotes. Test in Task 3: `EmoteCatalogTest.aFailingProviderDoesNotStopTheOthers`.
5. **Typing fast in Search.** Expect only the latest query's results, never an older answer arriving late. Test in Task 6: `SearchViewModelTest.onlyTheLatestQueryWins`.

---

### Task 1: Twitch data for Search and badges

**Files:**
- Modify: `core/model/src/main/kotlin/io/github/andrianleah/xtratv/core/model/` (add `ChannelResult.kt`, `Category.kt`, `Badge.kt`)
- Modify: `core/twitch/src/main/kotlin/io/github/andrianleah/xtratv/core/twitch/GqlClient.kt`, `Sources.kt`
- Test: `core/twitch/src/test/kotlin/io/github/andrianleah/xtratv/core/twitch/GqlClientTest.kt`; fixtures `search.json`, `search_empty.json`, `category_streams.json`, `badges.json` (trimmed from real answers captured with curl on the day)

**Interfaces:**
- Produces (in `core:model`): `data class ChannelResult(val login: String, val displayName: String, val avatarUrl: String?, val colorHex: String?, val viewers: Int?, val category: String?)` (`viewers == null` means offline); `data class Category(val name: String, val displayName: String, val boxArtUrl: String?, val viewers: Int)`; `data class Badge(val setId: String, val version: String, val imageUrl: String, val title: String)`.
- Produces (in `core:twitch`): `fun interface SearchSource { suspend fun search(query: String): SearchResults }` with `data class SearchResults(val channels: List<ChannelResult>, val categories: List<Category>)`; `fun interface CategoryStreamsSource { suspend fun categoryStreams(name: String): List<LiveStream> }`; `fun interface BadgeSource { suspend fun badges(channelLogin: String): List<Badge> }` (global badges first, then the channel's, the channel's winning on the same set and version). All three implemented by `GqlClient`.

- [ ] **Step 1: Write the failing tests:** `searchMapsChannelsAndCategories` (live channel has `viewers` and `category`, offline has `viewers == null`; categories carry box art 180×240 URL and viewers), `searchSortsLiveChannelsFirst`, `searchWithNoResults`, `categoryStreamsMapsBroadcasterAndStream` (login, display name, colour, title, viewers, `createdAt`, preview 640×360), `badgesMergeChannelOverGlobal` (a `subscriber/0` present in both → the channel's image), `badgeRequestsUseTheChannelLogin`.
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement with plain queries**, checked live on 2026-12-13 with the TV client ID:
  - search: `searchFor(userQuery: $q, platform: "web") { channels { edges { item { ... on User { login displayName profileImageURL(width: 150) primaryColorHex stream { viewersCount game { displayName } } } } } } games { edges { item { ... on Game { name displayName boxArtURL(width: 180, height: 240) viewersCount } } } } }`
  - category streams: `game(name: $name) { streams(first: 60) { edges { node { title viewersCount createdAt previewImageURL(width: 640, height: 360) game { displayName } broadcaster { id login displayName profileImageURL(width: 70) primaryColorHex } } } } }`
  - badges: `badges { setID version imageURL(size: DOUBLE) title } user(login: $login) { broadcastBadges { setID version imageURL(size: DOUBLE) title } }`
  Search and badges are sent without the user's token; category streams with it, as followed.
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add search, category and badge queries"`

### Task 2: The chat connection and its parser

**Files:**
- Create: `core/chat/build.gradle.kts` (`xtratv.jvm.library`, kotlinx.serialization, `api(core:model)`, `api(okhttp)`, coroutines); `settings.gradle.kts` includes `:core:chat`
- Create in `core/chat/src/main/kotlin/io/github/andrianleah/xtratv/core/chat/`: `IrcParser.kt`, `ChatEvent.kt`, `ChatConnection.kt`
- Test: `core/chat/src/test/kotlin/io/github/andrianleah/xtratv/core/chat/IrcParserTest.kt`, `ChatConnectionTest.kt`

**Interfaces:**
- Produces:
  - `sealed interface ChatEvent { data class Message(val id: String, val login: String, val displayName: String, val colorHex: String?, val badges: List<Pair<String, String>>, val text: String, val twitchEmotes: List<TwitchEmoteRange>, val action: Boolean); data class Notice(val kind: NoticeKind, val systemText: String, val userText: String?); data class Deleted(val messageId: String); data object Cleared }`; `data class TwitchEmoteRange(val id: String, val start: Int, val endInclusive: Int)` in **code points**; `enum class NoticeKind { Sub, Resub, Gift, Raid, Announcement, Other }`.
  - `object IrcParser { fun parse(line: String): IrcLine?; fun event(line: IrcLine): ChatEvent? }` with `data class IrcLine(val tags: Map<String, String>, val prefix: String?, val command: String, val params: List<String>, val trailing: String?)`.
  - `class ChatConnection(http: OkHttpClient, url: String = "wss://irc-ws.chat.twitch.tv", backoffMs: (attempt: Int) -> Long = { minOf(30_000L, 1_000L shl it) }, nick: () -> String = { "justinfan" + Random.nextInt(1000, 10000) })` with `fun events(channelLogin: String): Flow<ChatEvent>` (cold; connects on collect, closes on cancel).

- [ ] **Step 1: Write the failing tests** (`IrcParserTest`):
  - `parsesPrivmsgWithTags`: badges `subscriber/12,premium/1`, colour `#FF4500`, display name, `id`, text.
  - `unescapesTagValues`: `\s` → space, `\:` → `;`, `\\` → `\`, `\r` and `\n` dropped from `system-msg`.
  - `emoteRangesCountCodePoints` (Review Focus 1): text `"😀 Kappa hi"` with `emotes=25:2-6` → the range covers `Kappa` when the text is split by code points.
  - `actionMessage`: `\u0001ACTION waves\u0001` → `action = true`, text `waves`.
  - `usernoticeKinds`: `msg-id=sub`, `resub`, `subgift` and `submysterygift` (→ Gift), `raid`, `announcement`, and any other id → Other; `systemText` from `system-msg`, `userText` from the trailing text when present.
  - `clearmsgAndClearchat`: `CLEARMSG` with `target-msg-id` → `Deleted`; `CLEARCHAT` without a user → `Cleared`; with a user → null (timeouts are ignored).
  - `ChatConnectionTest` (MockWebServer WebSocket):
    - `handshakeAndPong`: the first three frames are `CAP REQ :twitch.tv/tags twitch.tv/commands`, `NICK justinfan<4 digits>`, `JOIN #luna`; a server `PING :tmi.twitch.tv` gets `PONG :tmi.twitch.tv`.
    - `reconnectsAfterDropAndOnReconnect` (Review Focus 2): the server closes the socket → a new connection after `backoff(0)`, with one `JOIN`; a `RECONNECT` line → the same.
- [ ] **Step 2: Run them.** `./gradlew :core:chat:test --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement.** Endpoint and handshake as Xtra's `ChatReadWebSocket`: `wss://irc-ws.chat.twitch.tv`, `CAP REQ :twitch.tv/tags twitch.tv/commands`, `NICK justinfan<1000..9999>`, `JOIN #<login>`, `PING` → `PONG` with the same argument. One frame can hold several lines split by `\r\n`. The backoff resets after a connection has lasted 60 s.
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the read-only chat connection"`

### Task 3: Emote providers and the catalogue

**Files:**
- Create in `core/chat/src/main/kotlin/io/github/andrianleah/xtratv/core/chat/`: `Emote.kt`, `EmoteProvider.kt`, `BttvProvider.kt`, `SevenTvProvider.kt`, `FfzProvider.kt`, `EmoteCatalog.kt`, `MessageBuilder.kt`
- Test: `core/chat/src/test/kotlin/io/github/andrianleah/xtratv/core/chat/ProvidersTest.kt`, `EmoteCatalogTest.kt`, `MessageBuilderTest.kt`; fixtures in `core/chat/src/test/resources/emotes/` trimmed from real answers (BTTV global and user, 7TV global and user, FFZ global and room)

**Interfaces:**
- Produces:
  - `data class Emote(val name: String, val url: String, val animated: Boolean, val zeroWidth: Boolean, val source: EmoteSource)`; `enum class EmoteSource { Twitch, SevenTv, Bttv, Ffz }`.
  - `interface EmoteProvider { val source: EmoteSource; val priority: Int; suspend fun global(): List<Emote>; suspend fun channel(channelId: String): List<Emote> }`.
  - `class EmoteCatalog(providers: Set<EmoteProvider>)` with `suspend fun load(channelId: String): Emotes` and `class Emotes(val channel: Map<String, Emote>, val global: Map<String, Emote>) { fun find(word: String): Emote? }` (channel first).
  - `sealed interface Part { data class Text(val text: String); data class EmoteImage(val emote: Emote, val overlays: List<Emote>) }` and `fun buildParts(event: ChatEvent.Message, emotes: Emotes): List<Part>`.

- [ ] **Step 1: Write the failing tests.**
  - `ProvidersTest.bttvParsesGlobalAndChannel`: `GET https://api.betterttv.net/3/cached/emotes/global` and `/3/cached/users/twitch/{id}` (`channelEmotes` + `sharedEmotes`). URL `https://cdn.betterttv.net/emote/{id}/2x`; `animated` from the field; `zeroWidth` when `modifier == true` or the name is one of `IceCold, SoSnowy, SantaHat, TopHat, CandyCane, ReinDeer, cvHazmat, cvMask` (Xtra's list).
  - `ProvidersTest.sevenTvParsesSets`: `GET https://7tv.io/v3/emote-sets/global` and `https://7tv.io/v3/users/twitch/{id}` (`emote_set.emotes`). URL `https:{data.host.url}/2x.webp`; `animated` from `data.animated`; `zeroWidth` when `flags == 1` (Xtra's rule).
  - `ProvidersTest.ffzParsesSets`: `GET https://api.frankerfacez.com/v1/set/global` (only `default_sets`) and `/v1/room/id/{id}`. URL from `urls["2"]`, else `urls["1"]`; `animated` from `animated` URLs; no zero-width.
  - `ProvidersTest.channelWithoutAccountIsEmpty`: a 404 from any service → an empty channel list, not an error.
  - `EmoteCatalogTest.channelWinsOverGlobal`; `EmoteCatalogTest.priorityBreaksTies` (7TV 0, BTTV 1, FFZ 2: the lower wins for the same name and scope).
  - `EmoteCatalogTest.aFailingProviderDoesNotStopTheOthers` (Review Focus 4): one provider throws → the others' emotes still load.
  - `MessageBuilderTest.twitchRangesThenWords`: Twitch ranges become emotes with URL `https://static-cdn.jtvnw.net/emoticons/v2/{id}/default/dark/2.0`; other words are looked up in the catalogue; plain text stays text with its spaces.
  - `MessageBuilderTest.zeroWidthStacksOnThePreviousEmote`: `"OMEGALUL RainTime"` (RainTime zero-width) → one `EmoteImage(OMEGALUL, overlays = [RainTime])`.
  - `MessageBuilderTest.zeroWidthAloneIsAnEmote`: at the start of a message, or after text, it is drawn as a normal emote.
- [ ] **Step 2: Run them.** `./gradlew :core:chat:test --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement.** Providers use the app's `OkHttpClient` with header `User-Agent: XtraTV/<version>`. Each `channel()` and `global()` call is wrapped by the catalogue in its own try, with a 5 s timeout.
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add BetterTTV, 7TV and FrankerFaceZ emotes"`

### Task 4: Chat session

**Files:**
- Create: `core/chat/src/main/kotlin/io/github/andrianleah/xtratv/core/chat/ChatSession.kt`, `NameColor.kt`
- Test: `core/chat/src/test/kotlin/io/github/andrianleah/xtratv/core/chat/ChatSessionTest.kt`, `NameColorTest.kt`

**Interfaces:**
- Consumes: `ChatConnection.events`, `EmoteCatalog.load`, `BadgeSource.badges` (Task 1), `buildParts`.
- Produces: `data class ChatLine(val id: String, val name: String, val nameColor: Long, val badges: List<String>, val parts: List<Part>, val action: Boolean, val notice: ChatEvent.Notice?)`; `class ChatSession(connection: ChatConnection, catalog: EmoteCatalog, badges: BadgeSource, scope: CoroutineScope, flushMs: Long = 150, maxLines: Int = 150)` with `fun open(channelLogin: String, channelId: String)`, `fun close()`, `val lines: StateFlow<List<ChatLine>>`; `fun readableNameColor(hex: String?, login: String): Long`.

- [ ] **Step 1: Write the failing tests.**
  - `ChatSessionTest.messagesBecomeLinesWithEmotesAndBadges`: badge URLs come from `BadgeSource` (channel over global); emotes come from the catalogue.
  - `ChatSessionTest.keepsAtMost150AndBatches` (Review Focus 3): 500 messages within 100 virtual ms → one update after `flushMs`, 150 lines, the newest last.
  - `ChatSessionTest.deletedAndClearedRemoveLines`.
  - `ChatSessionTest.chatStartsBeforeEmotesLoad`: messages show with Twitch emotes at once; third-party emotes apply to lines that arrive after the catalogue has loaded.
  - `NameColorTest.readableOnBlack`: `#0000FF` gets lightened to a relative luminance of at least 0.2; `#FF4500` is unchanged; a null colour gives one of Twitch's 15 default colours, chosen by `login.hashCode()`.
- [ ] **Step 2: Run them.** `./gradlew :core:chat:test --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement.** Events are buffered and flushed every `flushMs` in one `StateFlow` update, keeping the last `maxLines`. The catalogue and badges load in parallel with the connection. `close()` cancels everything.
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the chat session"`

### Task 5: Chat in the player

**Files:**
- Modify: `gradle/libs.versions.toml` (`coil-gif`), `app/src/main/kotlin/io/github/andrianleah/xtratv/di/` (new `ChatModule.kt`: `ChatConnection`, the three providers `@IntoSet`, `EmoteCatalog`, `BadgeSource`, a Coil `ImageLoader` with the animated decoder and a 48 MB memory cache), `app/src/main/kotlin/io/github/andrianleah/xtratv/XtraTvApp.kt` (`SingletonImageLoader.Factory`)
- Create in `feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player/chat/`: `ChatPanel.kt`, `ChatLayout.kt`, `ChatPrefs.kt`
- Modify: `feature/player/.../PlayerScreen.kt`, `PlayerViewModel.kt`, `PlayerUi.kt` (`Panel.Chat`), strings
- Test: `feature/player/src/test/kotlin/io/github/andrianleah/xtratv/feature/player/chat/ChatLayoutTest.kt`, `ChatPanelTest.kt`; `PlayerUiTest.kt` gains `chatPanelOpensAndCloses`

**Interfaces:**
- Consumes: `ChatSession` (Task 4), `LiveStream.userId` (channel id for the emote services).
- Produces: `enum class ChatPosition { Beside, OverSeeThrough, OverSolid }`; `@Singleton class ChatPrefs @Inject constructor() { val position: MutableStateFlow<ChatPosition> (Beside); val shown: MutableStateFlow<Boolean> (true) }`. It is kept in memory until Plan 4 moves it to Settings. `fun videoFrame(position: ChatPosition, shown: Boolean): Rect` in mockup px (Beside and shown → `0, 135, 1440, 810`; otherwise `0, 0, 1920, 1080`).

- [ ] **Step 1: Write the failing tests.**
  - `ChatLayoutTest.besideShrinksTheVideoLeftOfTheColumn`: Beside → video 1440×810 at y 135, chat column x 1440..1920. Over positions → video full size. Hidden → full size whatever the position.
  - `ChatPanelTest.showsNameMessageAndNotice` (Robolectric Compose): a line renders its name, text and an emote image node; a notice renders its system text.
  - `PlayerUiTest.chatPanelOpensAndCloses`.
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement**, from the mockups (px):
  - **Chat column:** 480 wide at the right edge, padding 40/32 (Beside, black background, 1 px `#1C1C20` divider on its left) or 48/32 (over). Over see-through: `#000000` at 78 %. Over solid: `#141416`. Lines are bottom-aligned, newest last, 16 px apart.
  - **Chat line** (component `Chat line`): badges 24 px with radius 6, 10 px gap; name Rethink Sans Bold 22 in `readableNameColor`, then the text Medium 22 `#E4E4E8`. Emotes are 32 px tall, width to scale; overlays are drawn centred on top of their emote. `/me` lines are drawn in the name's colour.
  - **Notice:** radius 18, `#2A1A40`, padding 14/18; system text Bold 22 `#E6D6FF`, user text Medium 20 `#B9A6D9`.
  - **Animated emotes:** only on the 25 newest lines; older ones show the first frame.
  - **Beside:** the video is letterboxed into 1440×810 at y 135. The info goes in the black bars, as in mockup `Player · chat beside video (default)`: LIVE at 56,44; title at 150,46 in `#A8A8B0` 24; avatar 68 at 56,952; channel Bricolage 34 at 144,946; meta 20 at 144,992. The pill sits centred in the video column at y 948. The bar info shows and hides with the controls, like the overlay over the video: on an OLED, nothing static stays lit during playback.
  - **Over:** the full-size layout of Plan 2, with the column on top.
  - **Chat button:** a pill control placed first, labelled with the current state. It opens `Panel.Chat`, a side panel with four rows: "Beside the video", "Over the video, see-through", "Over the video, solid", "Hide chat". Picking a row sets `ChatPrefs` and closes the panel.
  - **Session:** the `ChatSession` opens with the channel once its id is known, and closes when the player stops.
  - **Not in Plan 3:** side (left or right), width and text size. The spec puts them in Settings, so they arrive with Plan 4; until then the column is on the right, 480 px, text 22 px.
  - **Italian strings:** "Chat", "Accanto al video", "Sopra il video, trasparente", "Sopra il video, pieno", "Nascondi chat", "Mostra chat".
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add chat to the player, beside the video by default"`

### Task 6: Search and categories

**Files:**
- Modify: `core/navigation/.../Routes.kt` (`@Serializable data object SearchRoute`, `@Serializable data class CategoryRoute(val name: String, val displayName: String)`)
- Create: `feature/search/build.gradle.kts` (`xtratv.android.feature`, `core:twitch`); in `feature/search/src/main/kotlin/io/github/andrianleah/xtratv/feature/search/`: `SearchViewModel.kt`, `SearchScreen.kt`, `CategoryViewModel.kt`, `CategoryScreen.kt`, `SearchEntry.kt` (top item `Icon/Search`, order 1; registers both routes); strings
- Modify: `app/build.gradle.kts`, `settings.gradle.kts`; `feature/following/.../FollowingScreen.kt` (nobody live gets the mockup's focused "Search" button, navigating with `LocalTopNav`)
- Test: `feature/search/src/test/kotlin/io/github/andrianleah/xtratv/feature/search/SearchViewModelTest.kt`, `CategoryViewModelTest.kt`

**Interfaces:**
- Consumes: `SearchSource`, `CategoryStreamsSource` (Task 1); `StreamCard`, `PillButton`, `StateMessage`, `TopNavigation`, `formatViewers`, `formatUptime` (Plan 2); `PlayerRoute`.
- Produces: `sealed interface SearchState { data object Idle; data object Searching; data class Results(val results: SearchResults); data object NoResults; data object Unreachable }`; `SearchViewModel.query(text)`. `CategoryState` mirrors `FollowingState` without SignedOut.

- [ ] **Step 1: Write the failing tests.**
  - `SearchViewModelTest.debouncesTyping`: three `query` calls 100 ms apart → one search, 400 ms after the last.
  - `SearchViewModelTest.onlyTheLatestQueryWins` (Review Focus 5): a slow answer for "min" arrives after the answer for "minecraft" → the state shows "minecraft".
  - `SearchViewModelTest.blankIsIdle`; `noResults`; `errorIsUnreachable`.
  - `CategoryViewModelTest.loadsLiveStreams`; `emptyCategory`.
- [ ] **Step 2: Run them.** `./gradlew :feature:search:testDebugUnitTest --console=plain` — Expected: FAIL.
- [ ] **Step 3: Implement**, from mockups `Search · results` and `Search · no results`:
  - **Header:** title "Search" (64) at 116,84; toolbar at the right as on Following.
  - **Search field:** 1688×96 at 116,214, radius 48, `#1E1E22`, 2 px `#EDEDF0` stroke when focused, search icon, text 30. `ImeAction.Search`; the system keyboard (on the Shield, the keyboard Andrian has set).
  - **Channels:** label "Channels" (SemiBold 26 `#8E8E96`) at 116,354. Then a row of cards (component `Channel result`: 210×251, radius 36, padding 24/12; avatar 120 circle; name SemiBold 22; status "Live · 980" in `#FF6B81`, or "Offline" in `#6E6E76`), live channels first. A card opens `PlayerRoute(login)`.
  - **Categories:** label "Categories" at 116,664. Then a row of cards (component `Category card`: 180×323; box art 180×240, radius 24; name SemiBold 22; viewers 20 `#6E6E76`). A card opens `CategoryRoute`.
  - **States:** no results is a `StateMessage` at 460,470.
  - **Category screen:** the category's display name (64) as the title, then the same 4-column grid of `StreamCard`s as Following, with focus on the first card.
  - **Italian strings:** "Cerca", "Canali", "Categorie", "In diretta · %s", "Offline", "Nessun risultato per \"%s\"", "Prova con un altro nome.", "%s spettatori".
- [ ] **Step 4: Run the tests.** Same command — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add Search and category pages"`

### Task 7: On the emulator, then on the Shield

**Files:** none (results in the ledger; screenshots in the scratchpad only).

- [ ] **Step 1: Run the full suite and `:app:assembleDebug`.** Expected: every test passes; the APK builds.
- [ ] **Step 2: On the emulator `XtraTV_API30`:**
  - Open a busy channel whose chat uses all three services (check first with the providers' APIs that it has 7TV, BTTV and FFZ channel emotes). Chat shows beside the video, with Twitch, BTTV, 7TV and FFZ emotes; animated ones move, zero-width ones stack, badges and colours show; a sub or gift notice shows when one comes.
  - Switch the three positions and hide the chat from the player.
  - Search: type with `adb shell input text`, see channels and categories, open a category, then a stream.
  Expected: each works; fix failures test-first.
- [ ] **Step 3: Memory.** With chat open on a busy channel for 5 minutes, read `adb shell dumpsys meminfo io.github.andrianleah.xtratv.debug` (TOTAL PSS) every minute. Expected: it levels off, with no steady growth. Ledger the numbers.
- [ ] **Step 4: On the Shield, after asking Andrian:** the same checks by remote, in the Shield's language, plus the memory reading. Search typing uses the keyboard set on the Shield; if it is the phone-only Android TV Remote Service, say so and leave the setting to Andrian.
- [ ] **Step 5: Commit any fixes** (one per fix, each with its failing test) and write the ledger's Task 7 line.
