# Design system on M3 tokens: migration reference

Companion to `2026-12-15-design-system-m3-design.md`. Where every value of the code before the migration goes, and what visibly changes on each screen (approved by Andrian on 2026-12-15 on the comparison page). Delete-worthy once the migration has shipped: it describes the move, not the system (that is `docs/design-system.md`).

## Mapping from the code

### Colours

| Today | Uses | Becomes | Where (file:line) |
|---|---|---|---|
| `XtraColors.Text` | 71 | on-surface (text) / inverse-surface (a focused fill) | BrowseScreen.kt:70, ChannelScreen.kt:134, FollowingScreen.kt:90, FollowingScreen.kt:152, FollowingScreen.kt:156, ChatPanel.kt:120 … (+65) |
| `XtraColors.Secondary` | 27 | on-surface-variant | ChannelScreen.kt:157, FollowingScreen.kt:140, FollowingScreen.kt:153, PlayerCovers.kt:70, PlayerCovers.kt:146, PlayerPanels.kt:98 … (+21) |
| `XtraColors.Meta` | 23 | xtra.color.on-surface-meta | ChannelScreen.kt:141, ChannelScreen.kt:154, LiveCards.kt:127, LiveCards.kt:175, LiveCards.kt:217, LiveCards.kt:223 … (+17) |
| `XtraColors.ButtonOnSurface` | 18 | secondary-container (button) / surface-container-high (a picture's ground) / surface-container-highest (grey shapes) | LiveCards.kt:280, ClipScreen.kt:221, ClipScreen.kt:222, LiveBar.kt:116, PlayerCovers.kt:136, PlayerCovers.kt:157 … (+12) |
| `Color.Black` | 17 | background (or scrim with an alpha) | ChatPanel.kt:68, ChatPanel.kt:69, ClipScreen.kt:121, ClipScreen.kt:214, PlayerControls.kt:107, PlayerCovers.kt:64 … (+11) |
| `AccentTones.shape` | 16 | primary | FollowingScreen.kt:137, FollowingScreen.kt:148, LiveCards.kt:117, PlayerCovers.kt:66, PlayerScreen.kt:260, SettingsScreen.kt:180 … (+10) |
| `XtraColors.OnLight` | 15 | inverse-on-surface | LiveCards.kt:257, OnDemandParts.kt:106, ZapArrows.kt:65, ZapArrows.kt:73, ZapArrows.kt:112, SettingsScreen.kt:158 … (+9) |
| `XtraColors.Background` | 12 | background | BrowseScreen.kt:69, ChannelScreen.kt:95, FollowingScreen.kt:88, CategoryScreen.kt:47, SearchScreen.kt:102, SettingsScreen.kt:98 … (+6) |
| `XtraColors.Toolbar` | 10 | surface-container-low | ChatPanel.kt:70, PlayerControls.kt:167, PlayerCovers.kt:117, ResumePrompt.kt:37, ZapArrows.kt:80, UpdateDialog.kt:106 … (+4) |
| `XtraColors.ChipText` | 9 | on-secondary-container | LiveCards.kt:169, LiveCards.kt:257, SettingsScreen.kt:160, WhoScreen.kt:103, ButtonGroup.kt:80, Chips.kt:39 … (+3) |
| `AccentTones.text` | 9 | on-primary-container | PlayerPanels.kt:97, SignInScreen.kt:152, SignInScreen.kt:167, WhoScreen.kt:130, CategoryCard.kt:47, Theme.kt:13 … (+3) |
| `Color.Transparent` | 8 | none (Color.Transparent stays) | ChatStyle.kt:52, PlayerControls.kt:107, OnDemandParts.kt:43, SearchCards.kt:46, SettingsScreen.kt:171, WhoScreen.kt:123 … (+2) |
| `XtraColors.Surface` | 8 | surface-container-low | SeekPreview.kt:54, CategoryCard.kt:39, StreamCard.kt:51, StreamGrid.kt:88, StreamGrid.kt:89, StreamGrid.kt:90 … (+2) |
| `AccentTones.onShape` | 7 | on-primary | FollowingScreen.kt:138, FollowingScreen.kt:149, LiveCards.kt:118, UpdateDialog.kt:108, ButtonGroup.kt:113, Theme.kt:11 … (+1) |
| `AccentTones.container` | 7 | primary-container | PlayerCovers.kt:65, PlayerPanels.kt:90, SignInScreen.kt:150, SignInScreen.kt:166, WhoScreen.kt:123, Theme.kt:12 … (+1) |
| `XtraColors.Tertiary` | 6 | outline | ChatPanel.kt:123, ChatPanel.kt:128, SearchCards.kt:60, SearchScreen.kt:174, CategoryCard.kt:48, StreamCard.kt:63 |
| `Color.White` | 6 | xtra.color.on-video | VodControls.kt:60, SignInScreen.kt:119, Chips.kt:25, Chips.kt:52, VideoCard.kt:67, WavyBar.kt:48 |
| `XtraColors.AdFreeDot` | 4 | xtra.color.ad-free | LiveCards.kt:220, LiveCards.kt:226, PlayerCovers.kt:91, PlayerCovers.kt:99 |
| `tones.text` | 4 | xtra.color.focus.text | SearchCards.kt:54, StreamCard.kt:61, VideoCard.kt:73, VideoCard.kt:74 |
| `XtraColors.Accent` | 4 | inverse-primary | WhoScreen.kt:122, WhoScreen.kt:122, Tabs.kt:59, TopNavigation.kt:97 |
| `XtraColors.Divider` | 3 | outline-variant | ChatPanel.kt:81, SidePanel.kt:29, Theme.kt:24 |
| `XtraColors.GroupRow` | 3 | surface-container | PlayerPanels.kt:90, ZapArrows.kt:103, SettingsList.kt:180 |
| `tones.container` | 3 | xtra.color.focus.container | SearchCards.kt:46, FocusGlow.kt:25, FocusGlow.kt:30 |
| `XtraColors.GroupButton` | 3 | secondary-container | SettingsScreen.kt:170, ButtonGroup.kt:70, Tabs.kt:58 |
| `XtraColors.Chip` | 2 | surface-container | LiveCards.kt:206, Chips.kt:34 |
| `XtraColors.Live` | 2 | xtra.color.live | LiveBar.kt:121, Chips.kt:26 |
| `HighlightTones.shape` | 2 | tertiary | PlayerCovers.kt:120, Theme.kt:14 |
| `HighlightTones.onShape` | 2 | on-tertiary | PlayerCovers.kt:121, Theme.kt:15 |
| `XtraColors.Several[i]` | 2 | xtra.color.people/i | SettingsScreen.kt:180, WhoScreen.kt:95 |
| `accentOver(0.2f)` | 1 | xtra.color.notice-container | ChatPanel.kt:105 |
| `Color(0xFFE6D6FF)` | 1 | xtra.color.on-notice | ChatPanel.kt:108 |
| `Color(0xFFB9A6D9)` | 1 | xtra.color.on-notice-variant | ChatPanel.kt:111 |
| `Color(0xFFE4E4E8)` | 1 | on-surface | ChatPanel.kt:142 |
| `Color(0xFF121214)` | 1 | surface-container-low | ChatStyle.kt:52 |
| `accentOver(0.45f)` | 1 | xtra.color.poll-share | LiveCards.kt:309 |
| `Color(0xFF2450A8)` | 1 | xtra.color.prediction-blue | LiveCards.kt:310 |
| `Color(0xFF9C2462)` | 1 | xtra.color.prediction-pink | LiveCards.kt:311 |
| `Color(0xFF2E2E33)` | 1 | surface-container-highest | LiveCards.kt:312 |
| `XtraColors.PastBadge` | 1 | surface-bright | VodControls.kt:61 |
| `Color(0xFFFF6B81)` | 1 | xtra.color.live-text | SearchCards.kt:60 |
| `Color(0xFF1E1E22)` | 1 | surface-container | SearchScreen.kt:166 |
| `Color(0xFFC8C8D0)` | 1 | on-secondary-container | UpdateDialog.kt:52 |
| `Color(0xFFFF5A6E)` | 1 | error | UpdateDialog.kt:53 |
| `XtraColors.ViewerDot` | 1 | xtra.color.viewer-dot | Chips.kt:51 |
| `tones.shape` | 1 | xtra.color.focus.shape | StreamCard.kt:85 |
| `tones.onShape` | 1 | xtra.color.focus.on-shape | StreamCard.kt:86 |
| `HighlightTones.container` | 1 | tertiary-container | Theme.kt:16 |
| `HighlightTones.text` | 1 | on-tertiary-container | Theme.kt:17 |
| `Color(0xFF34343A)` | 1 | surface-bright | SettingsList.kt:217 |

### Type

121 calls; 54 change size or weight. Sizes in px.

**feature/browse**

| file:line | Today | Role | Change |
|---|---|---|---|
| BrowseScreen.kt:70 | `XtraType.display(64)` | `display-medium` | same |

**feature/channel**

| file:line | Today | Role | Change |
|---|---|---|---|
| ChannelScreen.kt:134 | `XtraType.display(64)` | `display-medium` | same |
| ChannelScreen.kt:141 | `XtraType.body(24)` | `body-medium` | same |
| ChannelScreen.kt:154 | `XtraType.body(26)` | `body-medium` | 26 → 24 |
| ChannelScreen.kt:157 | `XtraType.body(24)` | `body-medium` | same |

**feature/following**

| file:line | Today | Role | Change |
|---|---|---|---|
| FollowingScreen.kt:90 | `XtraType.display(64)` | `display-medium` | same |
| FollowingScreen.kt:138 | `XtraType.display(if (count < 100)` | `xtra.typescale.numeral` | — |
| FollowingScreen.kt:140 | `XtraType.body(26)` | `body-medium` | 26 → 24 |
| FollowingScreen.kt:152 | `XtraType.display(52)` | `display-small` | 52 → 56 |
| FollowingScreen.kt:153 | `XtraType.body(28)` | `body-large` | same |
| FollowingScreen.kt:156 | `XtraType.display(38)` | `headline-small` | 38 → 36 |

**feature/player**

| file:line | Today | Role | Change |
|---|---|---|---|
| ChatPanel.kt:108 | `XtraType.bold(style.textSize.px)` | `xtra.typescale.chat` | — |
| ChatPanel.kt:111 | `XtraType.body(style.textSize.px - 2)` | `xtra.typescale.chat` | — |
| ChatPanel.kt:142 | `XtraType.body(style.textSize.px)` | `xtra.typescale.chat` | — |
| LiveCards.kt:120 | `XtraType.label(24)` | `title-small` | same |
| LiveCards.kt:121 | `XtraType.display(28)` | `headline-small` | 28 → 36 |
| LiveCards.kt:127 | `XtraType.body(20)` | `body-small` | same |
| LiveCards.kt:162 | `XtraType.label(22)` | `label-medium` | 22 → 20 |
| LiveCards.kt:169 | `XtraType.body(20)` | `body-small` | same |
| LiveCards.kt:171 | `XtraType.display(28)` | `headline-small` | 28 → 36 |
| LiveCards.kt:175 | `XtraType.body(20)` | `body-small` | same |
| LiveCards.kt:217 | `XtraType.label(20)` | `label-medium` | same |
| LiveCards.kt:220 | `XtraType.bold(22)` | `xtra.typescale.chat` | same |
| LiveCards.kt:223 | `XtraType.label(20)` | `label-medium` | same |
| LiveCards.kt:226 | `XtraType.label(20)` | `label-medium` | same |
| LiveCards.kt:232 | `XtraType.bold(24)` | `title-small` | 24 → 24 (weight → SemiBold) |
| LiveBar.kt:80 | `XtraType.body(timeSize)` | `xtra.typescale.chat` | — |
| LiveBar.kt:112 | `XtraType.body(timeSize)` | `xtra.typescale.chat` | — |
| LiveBar.kt:121 | `XtraType.bold(timeSize)` | `xtra.typescale.chat` | — |
| PlayerControls.kt:96 | `XtraType.body(24)` | `body-medium` | same |
| PlayerControls.kt:101 | `XtraType.display(34)` | `headline-small` | 34 → 36 |
| PlayerControls.kt:102 | `XtraType.body(20)` | `body-small` | same |
| PlayerControls.kt:112 | `XtraType.display(48)` | `headline-large` | same |
| PlayerControls.kt:114 | `XtraType.body(24)` | `body-medium` | same |
| PlayerControls.kt:116 | `XtraType.body(22)` | `body-small` | 22 → 20 |
| PlayerCovers.kt:68 | `XtraType.display(60)` | `display-medium` | 60 → 64 |
| PlayerCovers.kt:70 | `XtraType.body(26)` | `body-large` | 26 → 28 |
| PlayerCovers.kt:118 | `XtraType.label(26)` | `title-small` | 26 → 24 |
| PlayerCovers.kt:121 | `XtraType.display(if (last < 100)` | `xtra.typescale.numeral` | — |
| PlayerCovers.kt:140 | `XtraType.display(100)` | `xtra.typescale.initial` | same |
| PlayerCovers.kt:145 | `XtraType.display(60)` | `display-medium` | 60 → 64 |
| PlayerCovers.kt:146 | `XtraType.body(28)` | `body-large` | same |
| PlayerPanels.kt:97 | `XtraType.label(26)` | `title-medium` | 26 → 28 |
| PlayerPanels.kt:98 | `XtraType.body(22)` | `body-small` | 22 → 20 |
| PlayerPanels.kt:113 | `XtraType.body(26)` | `body-medium` | 26 → 24 |
| PlayerPanels.kt:114 | `XtraType.body(24)` | `body-medium` | same |
| PlayerPanels.kt:115 | `XtraType.body(24)` | `body-medium` | same |
| PlayerPanels.kt:119 | `XtraType.body(24)` | `body-medium` | same |
| OnDemandParts.kt:52 | `XtraType.display(48)` | `headline-large` | same |
| OnDemandParts.kt:54 | `XtraType.body(24)` | `body-medium` | same |
| OnDemandParts.kt:56 | `XtraType.body(22)` | `body-small` | 22 → 20 |
| OnDemandParts.kt:85 | `XtraType.body(timeSize)` | `xtra.typescale.chat` | — |
| OnDemandParts.kt:95 | `XtraType.body(timeSize)` | `xtra.typescale.chat` | — |
| OnDemandParts.kt:106 | `XtraType.label(20)` | `label-medium` | same |
| OnDemandParts.kt:118 | `XtraType.body(26)` | `body-medium` | 26 → 24 |
| OnDemandParts.kt:119 | `XtraType.body(24)` | `body-medium` | same |
| ResumePrompt.kt:40 | `XtraType.display(52)` | `display-small` | 52 → 56 |
| ResumePrompt.kt:43 | `XtraType.body(26)` | `body-medium` | 26 → 24 |
| VodControls.kt:60 | `XtraType.bold(20)` | `label-medium` | 20 → 20 (weight → SemiBold) |
| VodControls.kt:111 | `XtraType.body(24)` | `body-medium` | same |
| VodControls.kt:116 | `XtraType.display(34)` | `headline-small` | 34 → 36 |
| VodControls.kt:117 | `XtraType.body(20)` | `body-small` | same |
| ZapArrows.kt:73 | `XtraType.label(24)` | `title-small` | same |
| ZapArrows.kt:112 | `XtraType.label(32)` | `title-medium` | 32 → 28 |

**feature/search**

| file:line | Today | Role | Change |
|---|---|---|---|
| CategoryScreen.kt:49 | `XtraType.display(64)` | `display-medium` | same |
| SearchCards.kt:54 | `XtraType.label(22)` | `label-medium` | 22 → 20 |
| SearchCards.kt:60 | `XtraType.body(20)` | `body-small` | same |
| SearchScreen.kt:103 | `XtraType.display(64)` | `display-medium` | same |
| SearchScreen.kt:151 | `XtraType.body(30)` | `body-large` | 30 → 28 |
| SearchScreen.kt:174 | `XtraType.body(30)` | `body-large` | 30 → 28 |
| SearchScreen.kt:201 | `XtraType.label(26)` | `label-large` | 26 → 24 |
| SearchScreen.kt:209 | `XtraType.label(26)` | `label-large` | 26 → 24 |

**feature/settings**

| file:line | Today | Role | Change |
|---|---|---|---|
| SettingsScreen.kt:99 | `XtraType.display(64)` | `display-medium` | same |
| SettingsScreen.kt:184 | `XtraType.label(28)` | `title-medium` | same |

**feature/signin**

| file:line | Today | Role | Change |
|---|---|---|---|
| SignInScreen.kt:88 | `XtraType.display(84)` | `display-large` | same |
| SignInScreen.kt:126 | `XtraType.body(26)` | `body-large` | 26 → 28 |
| SignInScreen.kt:152 | `XtraType.display(84)` | `display-large` | same |
| SignInScreen.kt:167 | `XtraType.display(30)` | `xtra.typescale.initial` | same |
| SignInScreen.kt:169 | `XtraType.body(30)` | `body-large` | 30 → 28 |
| SignInScreen.kt:179 | `XtraType.body(26)` | `body-large` | 26 → 28 |
| SignInScreen.kt:180 | `XtraType.body(22)` | `body-small` | 22 → 20 |
| SignInScreen.kt:188 | `XtraType.body(26)` | `body-large` | 26 → 28 |
| SignInScreen.kt:189 | `XtraType.body(22)` | `body-small` | 22 → 20 |
| WhoScreen.kt:86 | `XtraType.display(80)` | `display-large` | 80 → 84 |
| WhoScreen.kt:103 | `XtraType.display(96)` | `xtra.typescale.initial` | same |
| WhoScreen.kt:130 | `XtraType.label(34)` | `title-large` | same |
| WhoScreen.kt:133 | `XtraType.body(22)` | `body-small` | 22 → 20 |

**feature/update**

| file:line | Today | Role | Change |
|---|---|---|---|
| UpdateDialog.kt:110 | `XtraType.display(56)` | `display-small` | same |
| UpdateDialog.kt:113 | `XtraType.body(26)` | `body-medium` | 26 → 24 |
| UpdateDialog.kt:119 | `XtraType.body(24)` | `body-medium` | same |
| UpdateDialog.kt:129 | `XtraType.display(40)` | `xtra.typescale.numeral` | 40 → 44 |
| UpdateDialog.kt:155 | `XtraType.body(24)` | `body-medium` | same |
| UpdateDialog.kt:160 | `XtraType.body(22)` | `body-small` | 22 → 20 |

**core/designsystem**

| file:line | Today | Role | Change |
|---|---|---|---|
| ButtonGroup.kt:84 | `XtraType.label(24)` | `label-large` | same |
| CategoryCard.kt:47 | `XtraType.label(22)` | `label-medium` | 22 → 20 |
| CategoryCard.kt:48 | `XtraType.body(20)` | `body-small` | same |
| Chips.kt:24 | `XtraType.bold(20)` | `label-medium` | 20 → 20 (weight → SemiBold) |
| Chips.kt:39 | `XtraType.label(20)` | `label-medium` | same |
| Chips.kt:52 | `XtraType.label(18)` | `label-small` | same |
| ConfirmDialog.kt:56 | `XtraType.display(52)` | `display-small` | 52 → 56 |
| ConfirmDialog.kt:57 | `XtraType.body(26)` | `body-medium` | 26 → 24 |
| PillButton.kt:52 | `XtraType.label(size.label)` | `label-large` | — |
| SidePanel.kt:37 | `XtraType.display(44)` | `headline-medium` | same |
| StateMessage.kt:38 | `XtraType.display(60)` | `display-medium` | 60 → 64 |
| StateMessage.kt:40 | `XtraType.body(28)` | `body-large` | same |
| StreamCard.kt:61 | `XtraType.label(24)` | `title-small` | same |
| StreamCard.kt:62 | `XtraType.body(22)` | `body-small` | 22 → 20 |
| StreamCard.kt:63 | `XtraType.body(22)` | `body-small` | 22 → 20 |
| StreamCard.kt:86 | `XtraType.display(size * 32 / 68)` | `xtra.typescale.initial` | — |
| Tabs.kt:64 | `XtraType.label(23)` | `label-large` | 23 → 24 |
| TopNavigation.kt:75 | `XtraType.label(23)` | `label-large` | 23 → 24 |
| TopNavigation.kt:98 | `XtraType.display(22)` | `xtra.typescale.initial` | same |
| TopNavigation.kt:103 | `XtraType.label(23)` | `label-large` | 23 → 24 |
| VideoCard.kt:73 | `XtraType.label(24)` | `title-small` | same |
| VideoCard.kt:74 | `XtraType.body(20)` | `body-small` | same |

**core/settings**

| file:line | Today | Role | Change |
|---|---|---|---|
| SettingsList.kt:96 | `XtraType.label(if (compact)` | `label-large` | — |
| SettingsList.kt:149 | `XtraType.body(26)` | `body-medium` | 26 → 24 |
| SettingsList.kt:188 | `XtraType.label(26)` | `title-medium` | 26 → 28 |
| SettingsList.kt:189 | `XtraType.body(22)` | `body-small` | 22 → 20 |
| SettingsList.kt:192 | `XtraType.label(28)` | `title-medium` | same |
| SettingsList.kt:194 | `XtraType.body(26)` | `body-medium` | 26 → 24 |

### Lengths (`N.px`)

Every literal in `feature/*`, `app/`, `core/settings` and `core/designsystem`, by value. Screen-specific coordinates go into the shared components (`ScreenScaffold`, `PlayerInfo`, `Dialog`, `StateMessage`); what is left maps onto a token.

| Value | Uses | Token |
|---|---|---|


## Visible changes, by screen

What someone would see change between the design file today ("Ora") and the proposal ("M3E"), most noticeable first. "Described; not drawn here" marks the moves to M3E components that the comparison images do not show yet (the six screens drawn in full are Following – nobody live, the Update dialog, Settings – Chat, the live player with controls, Ended, and Settings – Account).

**Everywhere** (on most screens):

- Near-identical greys merge (for example #232327 → #26262A, #1A1A1E → #1C1C20, #121214 → #141416): 2–4 levels, hard to see. (89 screens)
- The navigation's and tabs' 23 px labels become 24 px. (49 screens)

- **01 · Following: nine live, the first focused** (approved M3E):
  - Rows of stream cards are 10 px further apart: a card is 344 px tall, as in the app, so a Japanese title never cuts the category.
  - The focused card's frame reaches 16 px around it with radius 40, and its shaped picture is 56 px instead of 68.
  - A card's picture is 56 px (52 before); the chips on the preview have rounder corners and a little more room.
  - Text at 26 px becomes 24 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **02 · Following: the person's picture in the top bar, focused**:
  - Rows of stream cards are 10 px further apart: a card is 344 px tall, as in the app, so a Japanese title never cuts the category.
  - A card's picture is 56 px (52 before); the chips on the preview have rounder corners and a little more room.
  - The person's picture in the top bar takes their own colour (amber for Andrian, as on Who's watching?) instead of violet.
  - Text at 26 px becomes 24 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **03 · Following: can't reach Twitch** (approved M3E):
  - The message's title sits 2 px higher, the body 1 px lower, and the button is 104 px tall (100), 4 px higher.
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **04 · Following: nobody live, who is popular instead** (approved M3E):
  - The empty state's shape grows from 230 to 260 px, like every other message; the text beside it and the cards below move 30 px.
  - Rows of stream cards are 10 px further apart: a card is 344 px tall, as in the app, so a Japanese title never cuts the category.
  - The focused card's frame reaches 16 px around it with radius 40, and its shaped picture is 56 px instead of 68.
  - A card's picture is 56 px (52 before); the chips on the preview have rounder corners and a little more room.
  - "Popular right now" becomes 36 px (38).
  - 56 px titles take the display tracking (−1.2 px).
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **05 · Following: loading**:
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **06 · Browse: categories**:
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **07 · Browse: live channels**:
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - Rows of stream cards are 10 px further apart: a card is 344 px tall, as in the app, so a Japanese title never cuts the category.
  - The focused card's frame reaches 16 px around it with radius 40, and its shaped picture is 56 px instead of 68.
  - A card's picture is 56 px (52 before); the chips on the preview have rounder corners and a little more room.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **08 · Browse: can't reach Twitch**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **09 · Browse: loading**:
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **10 · Search: category result focused**:
  - Search results' pictures are 112 px (120).
  - 26 px labels and titles become 24 px.
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **11 · Search: idle**:
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **12 · Search: results**:
  - Search results' pictures are 112 px (120).
  - 26 px labels and titles become 24 px.
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **13 · Search: typing with the system keyboard**:
  - Sign-in steps at 30 px become 28 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **14 · Search: can't reach Twitch**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **15 · Search: no results**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **16 · Category**:
  - Rows of stream cards are 10 px further apart: a card is 344 px tall, as in the app, so a Japanese title never cuts the category.
  - The focused card's frame reaches 16 px around it with radius 40, and its shaped picture is 56 px instead of 68.
  - A card's picture is 56 px (52 before); the chips on the preview have rounder corners and a little more room.
- **17 · Category: can't reach Twitch**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
- **18 · Category: loading**: only the changes everywhere.
- **19 · Category: nobody live**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
- **20 · Channel: live** (approved M3E):
  - Text at 26 px becomes 24 px.
  - Past broadcasts' two lines are 2 px further apart and their chips have rounder corners.
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
  - Tabs: inner corners 16 instead of 14.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - 20 px bold labels (LIVE) become SemiBold.
- **21 · Channel: clips**:
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - Past broadcasts' two lines are 2 px further apart and their chips have rounder corners.
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
- **22 · Channel: offline, video focused**:
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - The focused video's frame reaches 16 px around it with radius 40.
  - Past broadcasts' two lines are 2 px further apart and their chips have rounder corners.
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
- **23 · Channel: can't reach Twitch**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
- **24 · Channel: loading**:
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
- **25 · Channel: no videos yet**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - The tabs become a connected group with the selected tab light, as on the approved channel page (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
- **26 · Who's watching?: a shape for each person** (approved M3E):
  - "Who's watching?" grows from 80 to 84 px, with −2 px tracking.
  - Tiles have radius 64 (72); the pictures not focused grow from 210 to 220 px.
- **27 · Who's watching?: the second person must sign in again**:
  - Each person's picture takes their shape and colour, as on the approved Who's watching? (described; not drawn here).
  - Lines at 22 px become 20 px.
  - Names at 30 px become 28 px.
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
- **28 · Player: a poll in the chat, points claimed** (approved M3E):
  - The poll's percentages grow from 30 to 36 px, its title from 26 to 24 px, the vote count from 18 to 20 px.
  - "+50" becomes 44 px (46) and "Channel points" 24 px (26).
  - 26 px labels and titles become 24 px.
  - 18 px text (the vote count) becomes 20 px.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **29 · Player: live, controls, Hide chat focused** (approved M3E):
  - The channel's picture is 88 px (86); LIVE on the bar is 20 px SemiBold (22 Bold).
  - The arrows' pictures are 64 px (66) and their chevrons 30 px (28).
  - The channel's name under the video becomes 36 px (34).
  - Lines at 22 px become 20 px.
  - Buttons in a group: inner corners 16 instead of 14, icon and label 2 px further apart.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **30 · Player: quality, 720p60 focused, Source chosen** (approved M3E):
  - The panel drops the subtitle "Saved as your default for this channel": the app does not save quality per channel.
  - Groups of rows: rounder ends (40) and inner corners (12), rows 2 px further apart.
  - The channel's name under the video becomes 36 px (34).
  - Lines at 22 px become 20 px.
  - Buttons in a group: inner corners 16 instead of 14, icon and label 2 px further apart.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - 20 px bold labels (LIVE) become SemiBold.
- **31 · Player: Chat panel, scrolled to the bottom**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - 20 px bold labels (LIVE) become SemiBold.
- **32 · Player: Chat panel, top**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - 20 px bold labels (LIVE) become SemiBold.
- **33 · Player: Info panel**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Buttons are 80 px tall (76 before), with 24 px labels in the softer grey at rest.
  - The channel's name under the video becomes 36 px (34).
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - 20 px bold labels (LIVE) become SemiBold.
- **34 · Player: arrows with the controls, chat hidden, next focused**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The arrows to the next streams become the taller ones (88 px) with the streamer's picture in its shape (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - 20 px bold labels (LIVE) become SemiBold.
- **35 · Player: chat beside video (default)**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **36 · Player: chat hidden, controls shown**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - 20 px bold labels (LIVE) become SemiBold.
- **37 · Player: chat over video, see-through**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **38 · Player: chat over video, solid**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **39 · Player: live bar: Behind after a rewind, chat hidden, Back to live focused**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - 20 px bold labels (LIVE) become SemiBold.
- **40 · Player: live bar: Behind after an ad break, chat beside, chip, bar focused**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - Lines at 22 px become 20 px.
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **41 · Player: live bar: Live, chat beside, bar focused**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - Lines at 22 px become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **42 · Player: playing, controls hidden**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **43 · Player: poll collapsed with the controls: Close focused**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The arrows to the next streams become the taller ones (88 px) with the streamer's picture in its shape (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - Lines at 22 px become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **44 · Player: poll collapsed, controls hidden**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **45 · Player: poll with the controls: Collapse focused**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The arrows to the next streams become the taller ones (88 px) with the streamer's picture in its shape (described; not drawn here).
  - The poll becomes the approved poll card: taller options, the leader filled with violet, percentages larger (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - Lines at 22 px become 20 px.
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - Bold 24 px titles become SemiBold.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **46 · Player: prediction in the chat, locked**:
  - The prediction card gets a new look in line with the poll card: outcomes as a group, percentages larger (described; not drawn here).
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - Bold 24 px titles become SemiBold.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **47 · Player: prediction in the chat, resolved**:
  - The prediction card gets a new look in line with the poll card: outcomes as a group, percentages larger (described; not drawn here).
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
  - Bold 24 px titles become SemiBold.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **48 · Player: skipping an ad** (approved M3E):
  - Titles at 60 px grow to 64 px, like every message title.
  - The channel's name under the video becomes 36 px (34).
  - Text at 26 px becomes 24 px.
  - Buttons in a group: inner corners 16 instead of 14, icon and label 2 px further apart.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **49 · Player: the stream has ended, who is still live** (approved M3E):
  - The stream-ended screen uses the one message layout: the streamer's shape grows from 220 to 260 px, gaps 48 / 16 / 48.
  - The neighbours keep their second line (category · viewers), now also in the app.
  - The neighbours' pictures are 88 px (96) and their names 28 px (30).
  - Lines at 22 px become 20 px.
  - Names at 30 px become 28 px.
  - Buttons in a group: inner corners 16 instead of 14, icon and label 2 px further apart.
  - 64 px titles take the display tracking (−1.5 px), like the page titles.
- **50 · Player: ad-free copy playing**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **51 · Player: can't open this stream**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
- **52 · Player: opening**: no visible change.
- **53 · Past broadcast: playing, Pause focused** (approved M3E):
  - The rest of the bar over the video turns from grey-green to translucent white.
  - Lines at 22 px become 20 px.
  - Buttons in a group: inner corners 16 instead of 14, icon and label 2 px further apart.
- **54 · VOD: chat hidden, controls hidden**: no visible change.
- **55 · VOD: chat hidden: controls, seek bar focused**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
- **56 · VOD: chat hidden: paused, Play focused**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
- **57 · VOD: chat hidden: seeking**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
- **58 · VOD: chat replay beside (default), controls hidden**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **59 · VOD: chat replay beside (default), controls shown**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - Lines at 22 px become 20 px.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **60 · VOD: ended**:
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
- **61 · VOD: resume prompt**:
  - Dialog titles grow from 52 to 56 px.
  - Buttons are 80 px tall (76 before), with 24 px labels in the softer grey at rest.
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
- **62 · Clip: ended**:
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
- **63 · Clip: playing, controls**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The seek bar becomes the wavy bar: a still wave while it plays, a straight line when paused or seeking, thumb 10 × 48 (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
- **64 · Clip: playing, controls hidden**: no visible change.
- **65 · Chat: alternating rows on**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **66 · Chat: badges off**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **67 · Chat: deleted message shown**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **68 · Chat: message time on**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **69 · Chat: names all white**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **70 · Chat: on the left**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **71 · Chat: see-through background Light (50 %)**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - Lines at 22 px become 20 px.
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **72 · Chat: text Extra large, emotes Large**:
  - Sub notices have slightly tighter corners (16 instead of 18).
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **73 · Chat: width Narrow**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **74 · Chat: width Wide**:
  - The controls become the button group of the approved player: Hide chat, quality and info side by side, the focused one light and wider (described; not drawn here).
  - The channel's picture under the video takes the streamer's shape and the 88 px size (described; not drawn here).
  - The channel's name under the video becomes 36 px (34).
  - The LIVE badge is 4 px narrower, with rounder corners (12) and a SemiBold label.
  - Sub notices have slightly tighter corners (16 instead of 18).
  - 20 px bold labels (LIVE) become SemiBold.
  - Chat messages are a touch brighter (#E4E4E8 → the text colour #EDEDF0).
- **75 · Settings: Chat, Emotes focused** (approved M3E):
  - A chevron follows every value (Position, Side, Width, Names), as in the app.
  - Groups of rows: rounder ends (40) and inner corners (12), rows 2 px further apart.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **76 · Settings: About**:
  - Each settings section gets its icon in a coloured shape, like the approved Settings (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **77 · Settings: Account**:
  - Settings — Account moves to the approved Settings look: sections with their icon in a coloured shape, the rows as a group on the page (no grey panel), the focused row a violet pill.
  - Each settings section gets its icon in a coloured shape, like the approved Settings (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - The "Account" heading becomes a small violet group label; "Signed in as" shows its value with a chevron.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **78 · Settings: Account, several people, At start focused**:
  - Each settings section gets its icon in a coloured shape, like the approved Settings (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **79 · Settings: Account, sign-out confirmation, Cancel focused**:
  - Each settings section gets its icon in a coloured shape, like the approved Settings (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - Dialog titles grow from 52 to 56 px.
  - Buttons are 80 px tall (76 before), with 24 px labels in the softer grey at rest.
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **80 · Settings: Chat position picker**:
  - Dialog titles grow from 52 to 56 px.
  - Text at 26 px becomes 24 px.
  - Lines at 22 px become 20 px.
- **81 · Settings: Chat, scrolled to the bottom**:
  - Each settings section gets its icon in a coloured shape, like the approved Settings (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **82 · Settings: Language, Italiano chosen and focused**:
  - Each settings section gets its icon in a coloured shape, like the approved Settings (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **83 · Settings: section focused**:
  - Each settings section gets its icon in a coloured shape, like the approved Settings (described; not drawn here).
  - Settings rows become groups: round at the group's ends, tight inside, a violet pill with focus, the larger switch with a check (described; not drawn here).
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **84 · Sign in: the code in boxes** (approved M3E):
  - Text at 26 px becomes 24 px.
  - Sign-in steps at 30 px become 28 px.
  - Lines at 22 px become 20 px.
  - The 84 px title takes −2 px tracking.
- **85 · Sign in: a person to sign in again, Remove from this TV focused**:
  - The code moves into eight boxes and the steps' numbers into shapes, as on the approved sign-in (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - Sign-in steps at 30 px become 28 px.
  - Lines at 22 px become 20 px.
  - Labels at 21–22 px (category names, compact buttons) become 20 px.
- **86 · Sign in: can't reach Twitch, still trying**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - The code moves into eight boxes and the steps' numbers into shapes, as on the approved sign-in (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - Sign-in steps at 30 px become 28 px.
  - Lines at 22 px become 20 px.
- **87 · Sign in: code expired**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - The code moves into eight boxes and the steps' numbers into shapes, as on the approved sign-in (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - Sign-in steps at 30 px become 28 px.
  - Lines at 22 px become 20 px.
  - 26 px labels and titles become 24 px.
- **88 · Sign in: couldn't get a code**:
  - The message becomes the one message layout: a 260 px grey shape with its icon, title 64 px, body 28 px, a larger button (described; not drawn here).
  - The code moves into eight boxes and the steps' numbers into shapes, as on the approved sign-in (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - Sign-in steps at 30 px become 28 px.
  - Lines at 22 px become 20 px.
  - 26 px labels and titles become 24 px.
- **89 · Sign in: getting a code**:
  - The code moves into eight boxes and the steps' numbers into shapes, as on the approved sign-in (described; not drawn here).
  - Text at 26 px becomes 24 px.
  - Sign-in steps at 30 px become 28 px.
- **90 · Update available**:
  - The dialog takes the one dialog's rules (880 wide, radius 48, padding 56) and its icon sits in a 136 px Cookie shape (described; not drawn here).
  - Dialog titles grow from 52 to 56 px.
  - Rows of stream cards are 10 px further apart: a card is 344 px tall, as in the app, so a Japanese title never cuts the category.
  - Buttons are 80 px tall (76 before), with 24 px labels in the softer grey at rest.
  - The focused card's frame reaches 16 px around it with radius 40, and its shaped picture is 56 px instead of 68.
  - A card's picture is 56 px (52 before); the chips on the preview have rounder corners and a little more room.
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **91 · Update: downloading** (approved M3E):
  - The update dialog follows the one dialog: 880 wide (920), radius 48 (64), padding 56 (60), title 56 px (60).
  - The notes are 24 px (26) and 40 px apart; the download's bar is 768 px wide; the percentage is 44 px (40).
  - Titles at 60 px grow to 64 px, like every message title.
  - Cancel is a regular button, 80 px tall, as everywhere.
  - Rows of stream cards are 10 px further apart: a card is 344 px tall, as in the app, so a Japanese title never cuts the category.
  - The focused card's frame reaches 16 px around it with radius 40, and its shaped picture is 56 px instead of 68.
  - A card's picture is 56 px (52 before); the chips on the preview have rounder corners and a little more room.
  - Text at 26 px becomes 24 px.
  - The rest of the download's bar turns from grey to translucent white.
  - Buttons in a group: inner corners 16 instead of 14, icon and label 2 px further apart.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.
- **92 · Update: download failed**:
  - The dialog takes the one dialog's rules (880 wide, radius 48, padding 56) and its icon sits in a 136 px Cookie shape (described; not drawn here).
  - Dialog titles grow from 52 to 56 px.
  - Rows of stream cards are 10 px further apart: a card is 344 px tall, as in the app, so a Japanese title never cuts the category.
  - Buttons are 80 px tall (76 before), with 24 px labels in the softer grey at rest.
  - The focused card's frame reaches 16 px around it with radius 40, and its shaped picture is 56 px instead of 68.
  - A card's picture is 56 px (52 before); the chips on the preview have rounder corners and a little more room.
  - Text at 26 px becomes 24 px.
  - 26 px labels and titles become 24 px.
  - The top bar moves 3 px left to the 116 px page margin and its icons sit 2 px further apart.

