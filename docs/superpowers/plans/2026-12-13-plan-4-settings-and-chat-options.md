# Plan 4: Settings and Chat Options Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Settings screen built from sections that modules contribute, saved on the TV, with the exhaustive chat options Andrian approved (also reachable from the player's Chat button) and the Account section; and streams up to 1440p and 4K with the QR sign-in.

**Architecture:** `core:settings` holds typed settings (`Setting<T>`), a `SettingsStore` backed by DataStore, `SettingsSection` (the extension point, a Hilt set) and the rows that draw any section. `feature:settings` is the screen: sections on the left, the chosen section's rows on the right. Chat options are declared in `feature:player` next to the chat they change; what decides content (emote services, deleted messages, send time, bots) lives in `core:chat`, what decides drawing lives in the chat panel.

**Tech Stack:** Kotlin 2.4, Compose (BOM 2026.12), Hilt 2.61, `androidx.datastore:datastore-preferences` (latest stable, new in the catalog), Robolectric, Compose UI tests.

**Spec:** `docs/superpowers/specs/2026-12-12-xtra-tv-design.md` (Settings bullets, the Chat list approved 2026-12-13, `core:settings`, the Settings extension point, Verification → Modularity). Mockups: `design/xtra-tv.figcraft`, page Screens, frames `Settings — Chat` and `Settings — Chat position picker`.

**Not in Plan 4:** the Appearance and Player sections (the spec lists them as proposals still to confirm), About and updates (Plan 5, with signing, the GitHub repository and the updater). Each is a section added later without touching the screen.

## Global Constraints

- Every string in resources, English `values/` and Italian `values-it/`, inside the module that uses it.
- Dependencies point down only (`app` → `feature:*` → `core:*`); features never depend on each other (the build fails otherwise).
- A new option is declared next to the code that uses it; the Settings screen never changes to add one (spec: Settings extension point).
- On a row, OK moves to the next value, wrapping round (Andrian, 2026-12-13); switches flip.
- OLED: pure black backgrounds; colour only around what has focus.
- Mockup px → dp/sp = px/2 (`px`, `pxSp` helpers).
- One DataStore file `settings` for the whole app; nothing about settings in the repo's git history but code.
- Test-first; the whole suite green before every commit; no ads ever; never `uiautomator` on the Shield (screencap, `dumpsys meminfo`, `top` only); ask Andrian before every Shield step.

## Review Focus

1. A stored choice that a later version no longer has (renamed option) → the default is used, nothing crashes. Test: Task 1 `unknownStoredChoiceFallsBackToDefault`.
2. OK pressed fast several times on one row → the last value wins and is saved. Test: Task 2 `fastPressesKeepTheLastValue`.
3. 7TV switched off while BetterTTV has the same name (KEKW is on all three) → the BetterTTV emote shows, not the word; old lines change too. Test: Task 5 `switchingAServiceOffFallsBackToTheNextOne`.
4. Chat width or side changed while a stream plays → the video resizes in place, playback does not restart. Test: Task 8 `changingWidthKeepsThePlayer` (the player's `play` count stays 1).
5. Sign out from Settings → Sign in, and Back there leaves the app instead of returning to Settings. Test: Task 4 `signOutClearsTheTokenAndTheBackStack`.
6. An ad break on a 1440p HEVC stream → the ad-free copy (anonymous, so 1080p at most) plays, then the stream returns to 1440p, with no ad and no frozen picture. Check: Task 10 Step 3 on the Shield (the splicer already matches codecs when it swaps; a unit test cannot show the decoder switch).

## Chat options (Task 6 declares them; keys are stored, never rename)

| Key | English / Italiano | Values (English / Italiano) → meaning | Default |
|---|---|---|---|
| `chat.shown` | Show chat / Mostra la chat | switch | on |
| `chat.position` | Position / Posizione | Beside the video / Accanto al video; On top, see-through / Sopra, trasparente; On top, solid / Sopra, pieno | Beside |
| `chat.side` | Side / Lato | Right / Destra; Left / Sinistra | Right |
| `chat.width` | Width / Larghezza | Narrow / Stretta 384 px; Normal / Normale 480 px; Wide / Larga 576 px | Normal |
| `chat.background` | Background over the video / Sfondo sopra il video | Light / Chiaro 50 %; Medium / Medio 65 %; Dark / Scuro 80 % black | Dark |
| `chat.textSize` | Text size / Dimensione testo | Small / Piccolo 20; Medium / Medio 22; Large / Grande 26; Extra large / Molto grande 30 px | Medium |
| `chat.lineSpacing` | Line spacing / Spaziatura righe | Compact / Compatta 8; Normal / Normale 16; Relaxed / Ampia 24 px | Normal |
| `chat.alternateRows` | Alternating row background / Righe a colori alterni | switch (odd lines on `#121214`) | off |
| `chat.time` | Message time / Ora dei messaggi | Off / No; 14:05; 14:05:32 | Off |
| `chat.badges` | Badges / Badge | switch | on |
| `chat.nameColours` | Name colours / Colori dei nomi | Their colours / I loro colori; White / Bianco | Their colours |
| `chat.emotes` | Emotes / Emote | switch | on |
| `chat.animatedEmotes` | Animated emotes / Emote animate | switch | on |
| `chat.emoteSize` | Emote size / Dimensione emote | Small / Piccole 28; Medium / Medie 32; Large / Grandi 40 px | Medium |
| `chat.bttv` / `chat.7tv` / `chat.ffz` | BetterTTV / 7TV / FrankerFaceZ | switch each | on |
| `chat.notices` | Sub, gift and raid notices / Notifiche di sub, regali e raid | switch | on |
| `chat.deleted` | Deleted messages / Messaggi eliminati | Hide / Nascondi; Show as "message deleted" / Mostra "messaggio eliminato" | Hide |
| `chat.bots` | Bot messages / Messaggi dei bot | switch | on |

Ruling (planner): the mockup's chevron rows and the position picker dialog are replaced by "OK moves to the next value", which Andrian approved after the mockups; the picker's diagrams are not built.

---

### Task 1: Typed settings saved in DataStore

**Files:**
- Create: `core/settings/build.gradle.kts` (`xtratv.android.library`, `xtratv.android.compose`; `api(core:designsystem)`, `api(datastore-preferences)`, coroutines); `settings.gradle.kts` includes `:core:settings`; catalog entry `datastore-preferences`
- Create in `core/settings/src/main/kotlin/io/github/andrianleah/xtratv/core/settings/`: `Setting.kt`, `SettingsStore.kt`, `DataStoreSettingsStore.kt`, `MemorySettingsStore.kt`, `SettingsSection.kt`
- Create: `app/.../di/SettingsModule.kt`; Modify: `app/.../di/FeatureModule.kt` (`@Multibinds abstract fun sections(): Set<SettingsSection>`), `app/build.gradle.kts`
- Test: `core/settings/src/test/.../DataStoreSettingsStoreTest.kt`

**Interfaces:**
- Produces:
  - `sealed interface Setting<T> { val key: String; val title: Int; val default: T }`
  - `class SwitchSetting(key, @StringRes title, default: Boolean) : Setting<Boolean>`
  - `class ChoiceSetting<T>(key, @StringRes title, default: T, val options: List<T>, val label: (T) -> Int, val encode: (T) -> String, val decode: (String) -> T?) : Setting<T>` and `fun <E : Enum<E>> enumChoice(key, title, default: E, label: (E) -> Int): ChoiceSetting<E>` (encodes by `name`)
  - `interface SettingsStore { fun <T> flow(setting: Setting<T>): Flow<T>; suspend fun <T> set(setting: Setting<T>, value: T) }`
  - `class DataStoreSettingsStore(dataStore: DataStore<Preferences>) : SettingsStore`; `class MemorySettingsStore : SettingsStore` (tests, previews)
  - `sealed interface SettingItem { data class Switch(val setting: SwitchSetting); data class Choice(val setting: ChoiceSetting<*>); data class Action(@StringRes val title: Int, val detail: Flow<String?>, val run: suspend ActionScope.() -> Unit) }`, `interface ActionScope { fun navigate(route: Any, clearBackStack: Boolean) }`
  - `data class SettingsSection(val id: String, @StringRes val title: Int, @DrawableRes val icon: Int, val order: Int, val items: List<SettingItem>)`
  - Hilt: `SettingsStore` singleton over one `DataStore<Preferences>` (`preferencesDataStoreFile("settings")`); `Set<SettingsSection>` multibinding.

- [ ] **Step 1: Write the failing tests** (DataStore over a temp file, `runTest`):
  - `defaultsUntilSet`: `store.flow(switch).first() == true` for a switch defaulting to on.
  - `setValuesFlowOut`: after `set(choice, Wide)`, `flow(choice).first() == Wide`.
  - `survivesANewStore`: set, build a second store on the same file (after the first is cancelled), read the value back.
  - `unknownStoredChoiceFallsBackToDefault` (Review Focus 1): write the string `"Gone"` under the choice's key directly, `flow(choice).first() == default`.
- [ ] **Step 2: Run them.** `./gradlew :core:settings:testDebugUnitTest` — Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** the interfaces above; switches stored as booleans, choices as `encode` strings.
- [ ] **Step 4: Run them.** Same command — Expected: PASS; `:app:assembleDebug` builds.
- [ ] **Step 5: Commit** — `git commit -m "Add typed settings saved on the TV"`

### Task 2: Setting rows and side panels that keep focus

**Files:**
- Create: `core/settings/src/main/kotlin/.../SettingsList.kt`, `core/settings/src/main/res/values(-it)/strings.xml` (`On`/`Off` → `Attivo`/`Spento`)
- Modify: `core/designsystem/.../SidePanel.kt`
- Test: `core/settings/src/test/.../SettingsListTest.kt`, `core/designsystem/src/test/.../SidePanelTest.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces: `@Composable fun SettingsList(items: List<SettingItem>, store: SettingsStore, actions: ActionScope, compact: Boolean, modifier: Modifier = Modifier, firstFocus: FocusRequester? = null)`; rows tagged `setting-<key>` (actions `action-<index>`).

- [ ] **Step 1: Write the failing tests:**
  - `switchRowFlips`: OK on `setting-chat.emotes` → store value `false`.
  - `choiceRowMovesToTheNextValueAndWraps`: three OKs on a three-value choice → back to the first value; the row shows each value's label.
  - `fastPressesKeepTheLastValue` (Review Focus 2): five OKs without waiting on a three-value choice → the store holds option index 2 (5 mod 3).
  - `SidePanelTest.downPastTheLastRowStaysInThePanel`: focus the last of three rows, press Down → that row still has focus (it fails today: focus jumps to what is below).
- [ ] **Step 2: Run them.** `./gradlew :core:settings:testDebugUnitTest :core:designsystem:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement**:
  - Rows from mockup `Settings — Chat`: 1108×88 (`fillMaxWidth` in narrow panels), radius 28, padding 0/32, title Rethink Medium 28 `#EDEDF0`; value Medium 26 `#8E8E96`; focused row `#261A3A`.
  - Switch 64×36, radius 18: on `#AD74FF` with a 28 px `#1A0D2E` thumb at the end; off `#26262A`, 2 px `#5A5A62` stroke, 20 px `#8E8E96` thumb at the start.
  - `compact` (player panel, 479 px): the value goes under the title (body 22), the switch stays at the end.
  - A choice row's OK calls `store.set(next)` computed from the value the row last showed, so fast presses do not race the store.
  - `SidePanel` keeps focus inside with `focusProperties { onExit = { cancelFocusChange() } }` on its column (Back closes panels, as before).
- [ ] **Step 4: Run them.** Same command — Expected: PASS; the player's existing panel tests stay green.
- [ ] **Step 5: Commit** — `git commit -m "Add setting rows and keep focus inside side panels"`

### Task 3: The Settings screen

**Files:**
- Create: `feature/settings/` (`xtratv.android.feature`; `core:settings`): `SettingsScreen.kt`, `SettingsViewModel.kt`, `SettingsEntry.kt`, strings (`Settings` / `Impostazioni`)
- Modify: `core/navigation/.../Routes.kt` (`@Serializable data object SettingsRoute`), `settings.gradle.kts`, `app/build.gradle.kts`
- Test: `feature/settings/src/test/.../SettingsScreenTest.kt`

**Interfaces:**
- Consumes: Tasks 1–2; `TopNavigation`, `LocalTopNav`.
- Produces: `SettingsEntry` (top item `ic_settings`, order 2, label Settings); `internal fun SettingsContent(sections: List<SettingsSection>, store: SettingsStore, actions: ActionScope)`.

- [ ] **Step 1: Write the failing tests** (Robolectric, key-input mode from the first frame as `TvMode` in `feature:search`'s tests):
  - `sectionsFollowTheirOrder`: sections given with orders 2, 0, 1 → the column lists them 0, 1, 2.
  - `aNewSectionNeedsNoScreenChange` (spec Verification → Modularity): a test-only section with one switch shows in the column, and its row appears on the right when the section is chosen.
  - `firstSectionIsOpenWithFocusOnIt`: the first section's rows show; focus on its entry in the column.
- [ ] **Step 2: Run them.** `./gradlew :feature:settings:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement** from mockup `Settings — Chat`: title "Settings" 64 at 116,84; top navigation at the right as on Following; section column at 116,240, 420 wide, rows 76 (radius 38, icon 30, gap 18, label SemiBold 26), the open section `#1E1E22` with `#EDEDF0` text, others `#A8A8B0`; panel at 600,240, 1204×800, `#121214`, radius 40, padding 40/48, heading 44, then `SettingsList` (scrolls inside the panel). Down/Up move within the column or the panel; Right from the column enters the panel, Left from the panel returns to the open section. Choosing a section (focus, as on a TV menu) opens it.
- [ ] **Step 4: Run them.** Same command, plus `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the Settings screen"`

### Task 4: Account section

**Files:**
- Modify: `core/twitch/.../Sources.kt` (`fun interface CurrentUserSource { suspend fun currentUser(): String? }`, display name), `GqlClient.kt` (`query { currentUser { displayName } }`, with auth); fixture `gql/current_user.json`
- Create: `feature/signin/.../AccountSection.kt` (contributes `SettingsSection("account", Account / Account, ic_account, order 10, [Action(Signed in as / Accesso come, detail = display name), Action(Sign out / Esci, run = { tokens.clear(); navigate(SignInRoute, clearBackStack = true) })])`)
- Modify: `app/.../di/TwitchModule.kt` (bind `CurrentUserSource`)
- Test: `core/twitch/.../GqlClientTest.kt`, `feature/signin/src/test/.../AccountSectionTest.kt`

- [ ] **Step 1: Write the failing tests:** `GqlClientTest.currentUserName` (a hand-written fixture with display name `Luna` → `"Luna"`; never a captured one, which would carry Andrian's account into a public repo; 401 → `null`); `AccountSectionTest.signOutClearsTheTokenAndTheBackStack` (Review Focus 5): running the action with a fake `TokenStore` and a recording `ActionScope` → `clear()` called, then `navigate(SignInRoute, true)`.
- [ ] **Step 2: Run them.** `./gradlew :core:twitch:test :feature:signin:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement**; the shell's `ActionScope.navigate(route, clearBackStack = true)` pops the whole back stack (`popUpTo(0)`).
- [ ] **Step 4: Run them.** Same — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add the Account section with sign out"`

### Task 5: Chat content options in core:chat

**Files:**
- Modify: `core/chat/.../ChatEvent.kt` (`Message.sentAt: Long`, `Notice.sentAt: Long`), `IrcParser.kt` (`tmi-sent-ts`; missing → time received), `EmoteCatalog.kt`, `MessageBuilder.kt`, `ChatSession.kt`; Create: `Bots.kt`
- Test: `IrcParserTest`, `EmoteCatalogTest`, `MessageBuilderTest`, `ChatSessionTest`, `BotsTest`

**Interfaces:**
- Produces:
  - `Emotes.find(word: String, sources: Set<EmoteSource>): Emote?` — each name keeps every service's emote in priority order (channel before global), the first enabled one wins.
  - `buildParts(text, twitchEmotes, emotes, sources: Set<EmoteSource>)`: Twitch ranges become emotes only when `EmoteSource.Twitch` is in `sources`, otherwise text.
  - `ChatLine` gains `login: String` (empty for notices), `sentAt: Long`, `deleted: Boolean`; `ChatEvent.Deleted` marks the line `deleted = true` (no longer drops it).
  - `ChatSession.setEmoteSources(sources: Set<EmoteSource>)`: keeps the events behind the current lines and rebuilds every line's parts with the new sources (default: all four).
  - `fun isKnownBot(login: String): Boolean` over `nightbot, streamelements, fossabot, moobot, streamlabs, wizebot, sery_bot, soundalerts, kofistreambot, botrixoficial` (case-insensitive).

- [ ] **Step 1: Write the failing tests:**
  - `IrcParserTest.readsTheSendTime`: `tmi-sent-ts=1734100000000` → `sentAt == 1734100000000`.
  - `ChatSessionTest.switchingAServiceOffFallsBackToTheNextOne` (Review Focus 3): KEKW from 7TV (priority 0) and BTTV (priority 1); a line "KEKW"; `setEmoteSources(Twitch, Bttv, Ffz)` → the existing line's part is the BTTV emote.
  - `ChatSessionTest.emotesOffLeavesText`: `setEmoteSources(emptySet())` with a Twitch range → one `Part.Text` with the whole message.
  - `ChatSessionTest.deletedLinesAreMarkedNotDropped`.
  - `BotsTest.knownBotsWhateverTheCase`: `isKnownBot("Nightbot")`, not `isKnownBot("luna")`.
- [ ] **Step 2: Run them.** `./gradlew :core:chat:test` — Expected: FAIL.
- [ ] **Step 3: Implement** the interfaces above; existing tests keep passing (update only the `Deleted` expectation, which the approved "show as message deleted" option changes).
- [ ] **Step 4: Run them.** Same — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Let chat content follow emote services, send time and deletions"`

### Task 6: Chat options declared and saved

**Files:**
- Create: `feature/player/.../chat/ChatSettings.kt` (every row of the table above as `Setting`s, the enums with their px values, `chatSection` order 2 with `ic_chat`), strings for every title and value
- Delete: `feature/player/.../chat/ChatPrefs.kt`
- Modify: `PlayerViewModel.kt` (reads from `SettingsStore`; `setEmoteSources` from `chat.emotes` + the three service switches), `PlayerPanels.kt` (`ChatOptionsPanel` becomes `SidePanel("Chat") { SettingsList(chatSection.items, store, actions, compact = true) }`), `PlayerScreen.kt`, `feature/player/build.gradle.kts` (`core:settings`); the player's Hilt module adds `@Provides @IntoSet fun chatSection(): SettingsSection = ChatSettings.section`; the now unused `player_on`/`player_off` strings go
- Test: `PlayerViewModelTest`, `ChatOptionsPanelTest`

**Interfaces:**
- Produces: `object ChatSettings { val shown; val position; val side; val width; val background; val textSize; val lineSpacing; val alternateRows; val time; val badges; val nameColours; val emotes; val animatedEmotes; val emoteSize; val bttv; val sevenTv; val ffz; val notices; val deleted; val bots; val section }`; enums `ChatSide { Right, Left }`, `ChatWidth(px) { Narrow, Normal, Wide }`, `ChatBackground(alpha) { Light, Medium, Dark }`, `ChatTextSize(px) { Small, Medium, Large, ExtraLarge }`, `LineSpacing(px) { Compact, Normal, Relaxed }`, `MessageTime { Off, Minutes, Seconds }`, `NameColours { Theirs, White }`, `EmoteSize(px) { Small, Medium, Large }`, `DeletedMessages { Hide, Show }`; `ChatPosition` unchanged.

- [ ] **Step 1: Write the failing tests:**
  - `PlayerViewModelTest.chatOptionsComeFromTheStore`: a `MemorySettingsStore` with `chat.position = OverSolid` → `vm.chatPosition.value == OverSolid`.
  - `PlayerViewModelTest.servicesSwitchedOffReachTheSession`: `chat.bttv = false` → the session's sources are `{Twitch, SevenTv, Ffz}`; `chat.emotes = false` → empty.
  - `ChatOptionsPanelTest`: replace the old test with `panelListsTheChatOptions` (rows `setting-chat.shown`, `setting-chat.textSize`, `setting-chat.bots` exist) and `positionRowMovesToTheNextPosition`.
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement**; "Hide chat" is now the `Show chat` switch; the old `animatedEmotes` flow reads `chat.animatedEmotes`.
- [ ] **Step 4: Run them.** Same, plus `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Declare the chat options and save them"`

### Task 7: Chat drawn as the options say

**Files:**
- Modify: `feature/player/.../chat/ChatPanel.kt` (takes `style: ChatStyle` instead of `animatedEmotes`), `PlayerScreen.kt`
- Create: `feature/player/.../chat/ChatStyle.kt` (`data class ChatStyle(position, background, textSize, lineSpacing, alternateRows, time, badges, nameColours, animatedEmotes, emoteSize, notices, deleted, bots)` built from the store)
- Test: `ChatPanelTest`, `ChatLayoutTest`

- [ ] **Step 1: Write the failing tests** (Robolectric, `TimeZone` set to UTC in the test):
  - `messageTimeShowsBeforeTheName`: `time = Seconds`, `sentAt` 14:05:32 UTC → text `14:05:32` exists; `time = Off` → it does not.
  - `deletedShownAsAPlaceholder`: `deleted = Show` → `message deleted` text, the original words gone; `Hide` → the line is not drawn.
  - `noticesAndBotsCanBeHidden`: `notices = false` hides the notice line; `bots = false` hides a `nightbot` line.
  - `ChatLayoutTest.sizesFollowTheOptions`: `ChatTextSize.Large.px == 26`, `EmoteSize.Large.px == 40`, `LineSpacing.Relaxed.px == 24`, `rowBackground(index = 1, alternate = true) == Color(0xFF121214)`, `rowBackground(1, false) == Color.Transparent`.
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement**: time in `#6E6E76` before the badges (`HH:mm` / `HH:mm:ss`, local time zone); badges omitted when off; names `#EDEDF0` when `White`; placeholder in `#6E6E76` italic; emote placeholders `emoteSize.px` square; background alpha from `ChatBackground` when over the video.
- [ ] **Step 4: Run them.** Same — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Draw the chat as its options say"`

### Task 8: Chat side and width

**Files:**
- Modify: `feature/player/.../chat/ChatLayout.kt` (`videoFrame(position, shown, side: ChatSide, width: ChatWidth)`; `CHAT_WIDTH` removed), `PlayerScreen.kt`, `PlayerControls.kt`, `PlayerCovers.kt` (everything placed from the chat column uses its side and width)
- Test: `ChatLayoutTest`, `PlayerViewModelTest`

- [ ] **Step 1: Write the failing tests:**
  - `ChatLayoutTest.frameFollowsSideAndWidth`: Right/Normal → `(0, 135, 1440, 810)`; Left/Normal → `(480, 135, 1440, 810)`; Right/Narrow → `(0, 108, 1536, 864)`; Right/Wide → `(0, 162, 1344, 756)`; over the video or hidden → `(0, 0, 1920, 1080)`.
  - `PlayerViewModelTest.changingWidthKeepsThePlayer` (Review Focus 4): playing, then `chat.width = Wide` and `chat.side = Left` in the store → the fake player's `play` count stays 1.
- [ ] **Step 2: Run them.** `./gradlew :feature:player:testDebugUnitTest` — Expected: FAIL.
- [ ] **Step 3: Implement**: the chat column at `TopStart` when Left (divider on its right edge); in the Beside layout the info sits in the bars starting 56 px from the column's edge and the pill ends 51 px from it; the ad cover and the ad-free chip follow the frame.
- [ ] **Step 4: Run them.** Same, then the full suite and `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Let the chat sit on either side at three widths"`

### Task 9: 1440p and 4K with the QR sign-in

Found 2026-12-13: Twitch's stream token for the QR (TV device-code) sign-in says `maximum_resolution: ULTRA_HD`; without a login it says `FULL_HD`, reason `AUTHZ_NOT_LOGGED_IN`. The app asks usher only for `supported_codecs=h264`, which stops at 1080p; 1440p and 4K come as HEVC or AV1. The Shield 2019 decodes HEVC in hardware, not AV1.

**Files:**
- Create: `core/player/src/main/kotlin/.../VideoCodecs.kt`
- Modify: `core/twitch/.../StreamSource.kt` (constructor `codecs: String = "h264"`, passed to `UsherUrls.live` for the stream and for the splicer's candidates), `app/.../di/TwitchModule.kt` (`StreamSource(gql, http, codecs = supportedCodecs(deviceDecoders()))`; `app` already sees `core:player`)
- Test: `core/player/src/test/.../VideoCodecsTest.kt`, `core/twitch/src/test/.../StreamSourceTest.kt`

**Interfaces:**
- Produces: `data class Decoder(val mime: String, val hardware: Boolean)`; `fun supportedCodecs(decoders: List<Decoder>): String` (from `av1,h265,h264` in that order, keeping `av1` for a hardware `video/av01` decoder and `h265` for a hardware `video/hevc` one; `h264` always); `fun deviceDecoders(): List<Decoder>` (`MediaCodecList(REGULAR_CODECS)`, decoders only; hardware from `isHardwareAccelerated` on API 29+, else a name not starting with `OMX.google.` or `c2.android.`).

- [ ] **Step 1: Write the failing tests:**
  - `VideoCodecsTest.hardwareHevcAddsH265`: `[Decoder("video/hevc", true), Decoder("video/avc", true)]` → `"h265,h264"`.
  - `VideoCodecsTest.softwareOnlyDecodersDoNotCount` (the emulator's HEVC decoder is software and would stutter at 1440p): `[Decoder("video/hevc", false)]` → `"h264"`.
  - `VideoCodecsTest.av1ComesFirst`: hardware AV1 and HEVC → `"av1,h265,h264"`.
  - `StreamSourceTest.asksUsherForTheDeviceCodecs`: `StreamSource(..., codecs = "h265,h264")` against MockWebServer → the usher request's `supported_codecs` query value is `h265,h264`, for `resolve` and for `resolveAnonymously`.
- [ ] **Step 2: Run them.** `./gradlew :core:player:testDebugUnitTest :core:twitch:test` — Expected: FAIL.
- [ ] **Step 3: Implement** the interfaces above. The quality list and its labels need no change (`2160p60`, `1440p60` come from the tracks ExoPlayer reports).
- [ ] **Step 4: Run them.** Same, then the full suite and `:app:assembleDebug` — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Ask Twitch for HEVC and AV1 when the TV decodes them, for 1440p and 4K"`

### Task 10: On the emulator, then on the Shield

**Files:** none (results in the ledger; screenshots in the scratchpad only).

- [ ] **Step 1: Full suite and `:app:assembleDebug`.** Expected: every test passes.
- [ ] **Step 2: Emulator `XtraTV_API30`** (launch with `am start`, not `monkey`): Settings from the top bar; every chat option changed once from Settings and once from the player's Chat panel, each seen applied at once on a busy chat; Down past the last row stays in the panel; force-stop, relaunch → the options are still set; Sign out → Sign in, Back leaves the app. Expected: each works; fix failures test-first.
- [ ] **Step 3: Shield, after asking Andrian**: the same by remote (screencap only), plus `dumpsys meminfo` and `top` for 5 minutes with emotes on, then off, on a busy chat. Then a channel that streams in 1440p (the quality panel lists 1440p or 2160p): it plays at that quality, smoothly, and through an ad break (Review Focus 6); `top` while it plays. Expected: memory levels off; CPU lower with animated emotes off; 1440p plays. If Twitch's playlist offers nothing above 1080p even with the QR sign-in, ledger it and tell Andrian (the token allows it; usher would be the one refusing).
- [ ] **Step 4: Commit fixes** (one per fix, each with its failing test) and write the ledger's Task 10 line.
