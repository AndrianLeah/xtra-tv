# Xtra TV design system

One system for the app and its landing page: Material 3's own tokens, filled with Xtra TV's values, and an `xtra.*` extension only where Material has no token. The decisions behind it are in `docs/superpowers/specs/2026-12-15-design-system-m3-design.md`.

- **Where it lives:** `design/xtra-tv.figcraft` (the app) and `design/landing.figcraft` (the landing): variables and text styles with the names below, on each file's Foundations page. In code, `core/designsystem`: `XtraTvTheme` fills `MaterialTheme` (every `md.sys.color` role, `Typography` with the 15 roles, `Shapes` with the corner steps, `MotionScheme.expressive()`); what Material lacks is `XtraTheme` (`colors`, `palette`, `opacity`, `focus(brand)`, `space`, `size`, `type`). On the landing, the plan is for every token to be a CSS custom property of the same name (`--md-sys-color-primary`).
- **Names match one to one:** kebab-case in FigCraft and CSS, camelCase in Kotlin (`surface-container-high` → `surfaceContainerHigh`, `xtra.space.nav-end` → `XtraTheme.space.navEnd`).
- **The rule:** nothing outside `core/designsystem` writes a colour, a size, a radius or a text style by hand; `DesignSystemTest` checks it. A value that has no token yet gets one here first.
- **Units:** the app is drawn at 1920 × 1080; `N.px` is half a dp, so a token's px value is the mockup's.

## md.ref.palette

The key colours every scheme is made from, the same in the app and on the landing.

| Token | Value | What it is |
|---|---|---|
| `md.ref.palette.primary-key` | #7A3CFA | the icon's violet |
| `md.ref.palette.tertiary-key` | #E637B6 | the icon's magenta: channel points only, never beside LIVE |

The app's primary and tertiary roles come from a key through `focusTones()` (container, shape, on-shape, text), not through Material's HCT tones; the other roles are fixed values. The landing's page scheme uses the key itself for its actions and focus.

## md.sys.color (dark)

| Role | Value | Used for |
|---|---|---|
| `primary` | #9B6DFB | the accent's shape: checks, switches on, waves, shapes of the app |
| `on-primary` | #160B2D |  |
| `primary-container` | #231939 | focused rows, code boxes, the ad wait's circle |
| `on-primary-container` | #EFE8FE | text on primary-container, the wave's thumb |
| `inverse-primary` | #7A3CFA | = `md.ref.palette.primary-key` |
| `secondary` | #C8C8D0 | not used by itself (M3 needs it) |
| `on-secondary` | #111113 |  |
| `secondary-container` | #26262A | buttons and tabs at rest (M3's tonal button) |
| `on-secondary-container` | #C8C8D0 | labels and icons of buttons at rest, notes |
| `tertiary` | #EC69C8 | the points burst only |
| `on-tertiary` | #290A21 |  |
| `tertiary-container` | #34182E |  |
| `on-tertiary-container` | #FCE7F6 |  |
| `error` | #FF5A6E | a failed download |
| `on-error` | #111113 |  |
| `error-container` | #3B171E | a fixed value in Theme.kt, a dark red tint of `error`; `focusTones()` does not make it |
| `on-error-container` | #FFE9EC | a fixed value in Theme.kt, a light red tint of `error` |
| `background` | #000000 | pure black: an OLED |
| `on-background` | #EDEDF0 |  |
| `surface` | #000000 |  |
| `surface-dim` | #000000 |  |
| `surface-bright` | #3A3A40 | the off switch's track, the Past broadcast badge |
| `surface-container-lowest` | #000000 |  |
| `surface-container-low` | #141416 | top bar, dialogs, panels, controls pill, preview placeholders, alternate chat rows |
| `surface-container` | #1C1C20 | rows of a group, chips, poll and prediction cards, the neighbours at rest |
| `surface-container-high` | #26262A | kept for Material; no use of its own |
| `surface-container-highest` | #2E2E33 | the grey large shapes (messages, offline), poll options, buttons on a card |
| `surface-variant` | #1C1C20 | = surface-container (M3 needs it) |
| `on-surface` | #EDEDF0 | text |
| `on-surface-variant` | #8E8E96 | secondary text |
| `outline` | #6E6E76 | tertiary text: categories, viewers, the chat's time |
| `outline-variant` | #1C1C20 | dividers |
| `inverse-surface` | #EDEDF0 | the light pill of what has focus |
| `inverse-on-surface` | #111113 | text and icons on the light pill |
| `scrim` | #000000D9 | one scrim: 85 % |
| `shadow` | #000000 |  |
| `surface-tint` | #9B6DFB | = primary |

## xtra.color

| Token | Value | Used for |
|---|---|---|
| `xtra.color.on-surface-meta` | #A8A8B0 | a third text level: navigation icons at rest, meta over the video, initials on grey, a row's icon, a cancelled stream |
| `xtra.color.live` | #E5484D | LIVE badge and mark |
| `xtra.color.live-text` | #FF6B81 | red text on black ("Live · 980") |
| `xtra.color.viewer-dot` | #FF4D6A | the dot before viewers |
| `xtra.color.follow` | #F0284A | Follow's own red: the followed heart, not the live red |
| `xtra.color.on-follow` | #FFFFFF | the heart and the label on it, 4.1:1 |
| `xtra.color.ad-free` | #7EE2A8 | the ad-free chip's dot |
| `xtra.color.on-video` | #FFFFFF | text on a red badge or a chip over a picture; the QR card |
| `xtra.color.preview-scrim` | #000000A6 | chips over a preview |
| `xtra.color.track` | #FFFFFF40 | the rest of a bar: one value |
| `xtra.color.notice-container` | #271A42 | a sub or raid notice in the chat |
| `xtra.color.on-notice` | #E6D6FF |  |
| `xtra.color.on-notice-variant` | #B9A6D9 |  |
| `xtra.color.poll-share` | #402477 | a poll option's share behind the leader |
| `xtra.color.prediction-blue` | #2450A8 | the first outcome of a prediction |
| `xtra.color.prediction-pink` | #9C2462 | the second outcome |
| `xtra.color.chosen-container` | #29223A | the chosen row (Source): its container, with the check |
| `xtra.color.mark-background` | #1B0F40 | XtraMark's tile |
| `xtra.color.people/0` | #FFC85A | people without a picture, settings sections |
| `xtra.color.people/1` | #8FD3B6 |  |
| `xtra.color.people/2` | #FF9E80 |  |
| `xtra.color.people/3` | #7CC4FF |  |
| `xtra.color.people/4` | #FF90B3 |  |

## xtra.color.focus (one mode per brand)

Modes: Accent (= primary roles), Highlight (= tertiary roles), and each invented streamer and person (lunaplays, pixelpasta, driftwave, Andrian, Giulia, Leo). In code: `XtraTheme.focus(brand)`.

| Token | Value |
|---|---|
| `xtra.color.focus.brand` | `brandColor()` / `XtraTheme.colors.people` / Accent |
| `xtra.color.focus.container` | focusTones(brand).container = mix(brand, #121214, 0.84): #121214 is the surface every approved tone was made on, kept inside `focusTones()` |
| `xtra.color.focus.shape` | focusTones(brand).shape = mix(brand, white, 0.25), lifted further toward white until it has 3:1 against surface-container-low |
| `xtra.color.focus.on-shape` | focusTones(brand).onShape = mix(brand, black, 0.82) |
| `xtra.color.focus.text` | focusTones(brand).text = mix(brand, white, 0.88) |

## md.sys.typescale

Tracking is decided per role: display and headline (Bricolage) are tracked, as the approved page titles are; title, body and label are not.

| Role | Font | Weight | Size / line | Tracking | Used for |
|---|---|---|---|---|---|
| `display-large` | Bricolage Grotesque | Bold | 84 / 100 | -2 px | Sign in to Twitch, Who's watching?, the code's letters |
| `display-medium` | Bricolage Grotesque | Bold | 64 / 76 | -1.5 px | page titles, a message's title (Can't reach Twitch, … is offline, Skipping an ad) |
| `display-small` | Bricolage Grotesque | Bold | 56 / 68 | -1.2 px | dialog titles, Nobody you follow is live |
| `headline-large` | Bricolage Grotesque | Bold | 48 / 58 | -1 px | the channel's name over a past broadcast or clip |
| `headline-medium` | Bricolage Grotesque | Bold | 44 / 52 | -1 px | side panel titles |
| `headline-small` | Bricolage Grotesque | Bold | 36 / 44 | -0.8 px | Popular right now, the channel's name in the live player, poll percentages, Following's live count from 100 up (three digits do not fit `numeral`'s 44 in the shape) |
| `title-large` | Rethink Sans | SemiBold | 34 / 44 | +0 px | a person's name on Who's watching? |
| `title-medium` | Rethink Sans | SemiBold | 28 / 36 | +0 px | row and section titles, a neighbour's name |
| `title-small` | Rethink Sans | SemiBold | 24 / 32 | +0 px | card names, poll titles, Channel points |
| `body-large` | Rethink Sans | Medium | 28 / 36 | +0 px | a message's body, sign-in steps |
| `body-medium` | Rethink Sans | Medium | 24 / 32 | +0 px | values, descriptions, notes, a dialog's message |
| `body-small` | Rethink Sans | Medium | 20 / 26 | +0 px | a card's title and category, meta lines |
| `label-large` | Rethink Sans | SemiBold | 24 / 32 | +0 px | buttons, tabs, the navigation's label |
| `label-medium` | Rethink Sans | SemiBold | 20 / 26 | +0 px | category names, chips, LIVE |
| `label-small` | Rethink Sans | SemiBold | 18 / 24 | +0 px | chips on a preview |
| `xtra.typescale.initial` | Bricolage Grotesque | Bold | 0.46 × the picture / auto | +0 | the initial in a picture or a step's number: one rule instead of a size per picture |
| `xtra.typescale.numeral` | Bricolage Grotesque | Bold | 44 / 52 | +0 | a count in a shape, the points, a download's percentage |
| `xtra.typescale.search` | Rethink Sans | Medium | 34 / 44 | +0 | the search field's text and its hint |
| `xtra.typescale.chat` | Rethink Sans | Medium / Bold names | the chat text size / auto | +0 | the chat, at the size the person chose (Small … Extra large): unchanged; a chat badge is 1.1 × that size (24 at the default 22), so it follows the person's choice |

## md.sys.shape.corner

| Step | px | Used for |
|---|---|---|
| `none` | 0 |  |
| `extra-small` | 8 | inner corners of poll options, emotes, chat badges, a schedule row's box art |
| `small` | 12 | chips, a group's inner corners (rows, code boxes) |
| `medium` | 16 | a button group's inner corners, notices |
| `large` | 24 | cards, previews, box art, a poll option's ends, a group of rows' ends |
| `large-increased` | 32 | a focused channel tile |
| `extra-large` | 40 | the sign-in code's ends, the focused card, live cards |
| `extra-large-increased` | 48 | dialogs |
| `extra-extra-large` | 64 | large tiles |
| `full` | full (height / 2) | pills and circles: height / 2 |

Material's shapes (Cookie4/7/9/12, Clover4/8, Sunny, SoftBurst, Puffy) stay as they are: a person's or streamer's own shape, the loading shape, the messages' Puffy, the Follow heart's SoftBurst and Cookie9Sided.

## xtra.space (4 px grid)

Steps: `step/1` = 4, `step/2` = 8, `step/3` = 12, `step/4` = 16, `step/5` = 20, `step/6` = 24, `step/7` = 28, `step/8` = 32, `step/10` = 40, `step/12` = 48, `step/14` = 56, `step/16` = 64, `step/20` = 80, `step/24` = 96.

The landing also uses `step/18` = 72 and `step/30` = 120.

| Role | px | Used for |
|---|---|---|
| `xtra.space.page` | 116 | the screen's margin: titles, grids, rows |
| `xtra.space.title-top` | 84 | a page title's top |
| `xtra.space.nav-top` | 92 | the top navigation's top |
| `xtra.space.nav-end` | 116 | the top navigation's right margin: the page margin |
| `xtra.space.title-count` | 20 | Following's title to the live count (the file draws 18) |
| `xtra.space.title-badge` | 36 | the channel's name to its LIVE badge |
| `xtra.space.title-tabs` | 24 | a page title to its tabs (Browse): the tabs sit above content-top (the file draws 25) |
| `xtra.space.title-field` | 56 | a page title to the search field: the field sits above content-top |
| `xtra.space.content-top` | 240 | where a page's content starts under the title |
| `xtra.space.grid-column` | 32 | between cards across |
| `xtra.space.grid-row` | 28 | between rows of cards |
| `xtra.space.video-row` | 40 | between rows of video cards (a channel's past broadcasts and clips) |
| `xtra.space.category-column` | 36 | between box art across |
| `xtra.space.category-row` | 40 | between rows of box art |
| `xtra.space.results-top` | 114 | the search results' first label under content-top (y 354 in the file; the field is above it) |
| `xtra.space.results-label` | 6 | a results label to its row (the file's 6, off the grid) |
| `xtra.space.results-group` | 36 | a group's row to the next group's label (Categories, Videos) |
| `xtra.space.results-categories` | 12 | the Categories and Videos labels to their rows |
| `xtra.space.results-gap` | 16 | between the channel results across, and between the recent searches' two columns |
| `xtra.space.results-category-column` | 32 | between the category results across |
| `xtra.space.result-x` | 12 | a channel result's horizontal padding |
| `xtra.space.result-y` | 24 | a channel result's vertical padding |
| `xtra.space.result-gap` | 12 | between a channel result's picture, name and status |
| `xtra.space.tabs-top` | 28 | the channel page's and a category page's tabs under content-top |
| `xtra.space.grid-tabs` | 60 | a grid's first row under content-top when tabs sit above it (Browse) |
| `xtra.space.state-top` | 8 | a message's shape under content-top, when nothing sits above it (Following, a channel that did not load) |
| `xtra.space.state-tabs` | 40 | the same under Browse's tabs |
| `xtra.space.ended-top` | 250 | an end screen (past broadcast, clip): the message block's top, from the top of the 1080 frame |
| `xtra.space.ended-actions-gap` | 50 | the same: the message's last line to the two buttons (the mockups' one-line body ends at 686, the buttons start at 736); a longer text pushes them down |
| `xtra.space.popular-shape-lift` | 12 | Following, nobody live: the heading's shape above content-top (the file draws 13) |
| `xtra.space.popular-text-lift` | 24 | the same: its title and line above the shape's centre (the file draws 22) |
| `xtra.space.state-field` | 136 | the same under the search field |
| `xtra.space.state-list` | 152 | the same under the channel page's and a category page's tabs |
| `xtra.space.zap-margin-start` | 104 | the previous-stream arrow's distance from the screen's left edge with the chat hidden (the file draws 106) |
| `xtra.space.zap-margin-end` | 100 | the next-stream arrow's distance from the right edge, the same (the file draws 98) |
| `xtra.space.card-text` | 16 | preview to text, picture to text |
| `xtra.space.card-lines` | 4 | between a card's lines |
| `xtra.space.preview-inset` | 12 | a chip's distance from the edges of a preview |
| `xtra.space.focus-inset` | 16 | the focused card's container around it |
| `xtra.space.group` | 8 | between the members of a group |
| `xtra.space.pills` | 16 | between pills side by side outside a group: Watch live and Follow, the tabs and Order |
| `xtra.space.icon-label` | 16 | icon to label |
| `xtra.space.nav-padding` | 8 | inside the navigation pill |
| `xtra.space.row-x` | 36 | a row's horizontal padding |
| `xtra.space.section-x` | 16 | a settings section's start |
| `xtra.space.section-label` | 24 | a settings section's shape to its name |
| `xtra.space.section-gap` | 16 | between the settings sections |
| `xtra.space.section-end` | 28 | a settings section's end padding |
| `xtra.space.settings-gap` | 68 | between the settings sections and the rows of the open one |
| `xtra.space.group-label` | 12 | a group's label to its first row |
| `xtra.space.group-top` | 24 | between a group's last row and the next group's label |
| `xtra.space.panel-x` | 28 | a side panel's horizontal padding |
| `xtra.space.panel-top` | 64 | a side panel's top padding |
| `xtra.space.panel-title` | 20 | a side panel's title to its first row (Info has lines of text, not rows: the group's gap only, the file draws 7) |
| `xtra.space.info-lines` | 12 | between the lines of the Info panel (44 from line to line) |
| `xtra.space.who-top` | 192 | Who's watching?: the title's top (the file draws 190) |
| `xtra.space.who-gap` | 68 | Who's watching?: the title to the tiles |
| `xtra.space.tile-top` | 44 | a person's tile top to the focused picture (the file draws 45) |
| `xtra.space.tile-name` | 36 | a person's focused picture to the name |
| `xtra.space.dialog` | 56 | a dialog's padding |
| `xtra.space.dialog-gap` | 28 | between a dialog's head, body and buttons |
| `xtra.space.state-title` | 48 | a message's shape to its title |
| `xtra.space.state-body` | 16 | a message's title to its body |
| `xtra.space.state-actions` | 48 | a message's body to its buttons or neighbours |
| `xtra.space.chip-x` | 12 | a chip's horizontal padding |
| `xtra.space.chip-y` | 4 | a chip's vertical padding |
| `xtra.space.chip-gap` | 8 | inside a chip: the dot to its text |
| `xtra.space.overlay-chip-x` | 20 | the overlay chip's horizontal padding (the ad skipped) |
| `xtra.space.overlay-chip-y` | 12 | the overlay chip's vertical padding |
| `xtra.space.button-compact` | 28 | a compact button's horizontal padding |
| `xtra.space.button-regular` | 44 | a regular button's horizontal padding |
| `xtra.space.button-large` | 64 | a large button's horizontal padding |
| `xtra.space.group-member` | 28 | a button group's member, with a label or an icon only: its horizontal padding |
| `xtra.space.group-grow` | 28 | how much wider the focused member of a group gets |
| `xtra.space.tab-x` | 40 | a tab's horizontal padding |
| `xtra.space.grid-top` | 40 | a grid's first row under its top: room for the focused card's container |
| `xtra.space.grid-bottom` | 80 | under a grid's last row, or a long list's |
| `xtra.space.more-top` | 60 | a grid's failed next page: the last row of cards to its message ("Couldn't load more channels") |
| `xtra.space.more-button` | 24 | the same: its message to Try again |
| `xtra.space.player-margin` | 56 | beside the chat: the margin of the title, the time and the buttons from the video's edge |
| `xtra.space.player-title-top` | 44 | beside the chat: the top of the title row (the badge and the title) and of the ad chips; it holds while the channel's block stays under the bar |
| `xtra.space.player-title-gap` | 16 | the badge to the title; the info to the buttons beside the chat |
| `xtra.space.player-badge-top` | 72 | over the video: the badge's top |
| `xtra.space.player-info-beside` | 48 | beside the chat: where the channel's picture starts (its shape has an edge of its own) |
| `xtra.space.player-info-above-gap` | 12 | beside the chat, when the buttons leave the channel's name too little room: the channel's block, moved above the title row, to that row |
| `xtra.space.player-info-above-top` | 16 | the same: the least the block keeps from the screen's top (the block, the gap and the title row are centred in the band above the video) |
| `xtra.space.player-info-over-x` | 108 | over the video: where the channel's picture starts (the bar starts after it, at 236) |
| `xtra.space.player-info-over-top` | 680 | over the video: the info's top |
| `xtra.space.player-band` | 988 | beside the chat: the top of the band, a button high (8 under the bar, which ends at 980), in which the info and the buttons are centred |
| `xtra.space.player-controls-over` | 972 | over the video, live: the buttons' top |
| `xtra.space.player-buttons-over` | 968 | over the video, past broadcast and clip: the buttons' top (80 high, ending at 1048) |
| `xtra.space.player-bar-beside` | 932 | beside the chat: the top of the bar's row (`size.bar/height` high) |
| `xtra.space.player-bar-over` | 864 | over the video: the same |
| `xtra.space.bar-gap` | 20 | the bar to the time that follows it, and that time to the button |
| `xtra.space.bar-gap-tight` | 10 | the same beside the chat, where the bar runs to the LIVE mark |
| `xtra.space.seek-gap` | 16 | the seek preview to the time over the thumb, that time to the thumb, and the preview to the video's edge |
| `xtra.space.chat-x` | 32 | the chat column's side padding |
| `xtra.space.chat-y` | 40 | the chat column's top and bottom padding beside the video |
| `xtra.space.chat-y-over` | 48 | the same over the video |
| `xtra.space.notice-x` | 16 | a sub or raid notice's horizontal padding |
| `xtra.space.notice-y` | 12 | its vertical padding |
| `xtra.space.live-card` | 24 | the poll and prediction cards' padding |
| `xtra.space.live-card-gap` | 16 | between a card's head, its options and its vote count |
| `xtra.space.live-card-head` | 8 | a card's kind and status to its question |
| `xtra.space.option-x` | 24 | a poll option's or an outcome's horizontal padding |
| `xtra.space.zap-edge` | 12 | an arrow's padding on the side of its chevron |
| `xtra.space.zap-end` | 24 | an arrow's padding on the side of its name |
| `xtra.space.zap-gap` | 8 | an arrow's chevron to its picture |
| `xtra.space.neighbour-x` | 24 | a neighbour's padding before its picture |
| `xtra.space.neighbour-gap` | 28 | a neighbour's picture to its name |
| `xtra.space.neighbour-row` | 100 | between the two neighbours |
| `xtra.space.live-card-top` | 28 | the cards' top in the chat column (the file's 28) |
| `xtra.space.raid-gap` | 24 | the raid card: its picture to the channel's name, and the channel to Stay here |
| `xtra.space.points-left` | 40 | the points burst's distance from the video's left edge, and the least it keeps from the screen's top |
| `xtra.space.points-top` | 28 | the burst's distance from the video's top edge |
| `xtra.space.points-inset` | 72 | the points burst's left edge to the start of the pill |
| `xtra.space.points-label-start` | 96 | the pill's start to "Channel points" (the burst covers the first part) |
| `xtra.space.points-label-end` | 68 | "Channel points" to the pill's end |
| `xtra.space.steps-gap` | 20 | Sign in and a report: between the two steps (the file draws 18 on Sign in) |
| `xtra.space.step-label` | 24 | the same: a step's number to its text |
| `xtra.space.report-gap` | 40 | a report: between the mark, the title, the steps, the note and the button |
| `xtra.space.report-columns` | 80 | a report: its words to the code's panel |
| `xtra.space.signin-mark-top` | 96 | Sign in: the mark's top |
| `xtra.space.signin-title-top` | 252 | Sign in: the title's top |
| `xtra.space.signin-steps-top` | 384 | Sign in: the first step's top |
| `xtra.space.signin-lines` | 4 | Sign in: between the two lines of the waiting text or of what went wrong |
| `xtra.space.signin-code-top` | 580 | Sign in: the code boxes' top |
| `xtra.space.signin-code-gap` | 40 | Sign in: between the two groups of the code (the file draws 42) |
| `xtra.space.signin-status-top` | 800 | Sign in: the waiting line, or what went wrong |
| `xtra.space.signin-status-gap` | 24 | Sign in: the loading shape to the waiting line |
| `xtra.space.signin-action-top` | 900 | Sign in: the button after what went wrong |
| `xtra.space.signin-remove-top` | 912 | Sign in: Remove from this TV while the code shows |
| `xtra.space.signin-qr-x` | 1264 | Sign in: the QR column's start |
| `xtra.space.signin-qr-top` | 288 | Sign in: the QR panel's top (the file draws 290) |
| `xtra.space.signin-scan-gap` | 32 | Sign in: the QR panel to "Or scan with your phone" (the file draws 30) |

## xtra.size

| Role | px | Used for |
|---|---|---|
| `xtra.size.control/compact` | 48 | a button where a row has less room (live bar) |
| `xtra.size.control/regular` | 80 | every button: one height |
| `xtra.size.control/large` | 104 | the main action: Watch live, Try again |
| `xtra.size.tab` | 72 |  |
| `xtra.size.hairline` | 1 | a divider's line (the side panel's edge): the one value off the 4 px grid |
| `xtra.size.focus-ring` | 4 | the ring of a focused tab, the frame of focused box art |
| `xtra.size.dot` | 10 | a status dot in a chip, as the design file draws it |
| `xtra.size.live-badge` | 38 | the LIVE badge's height |
| `xtra.size.nav-item` | 68 | an item of the top navigation |
| `xtra.size.row` | 88 | a settings row, a schedule row |
| `xtra.size.row-panel` | 80 | a row in a side panel |
| `xtra.size.section/width` | 460 | a settings section |
| `xtra.size.section/height` | 92 | a settings section: its 64 shape and 14 around it |
| `xtra.size.switch/width` | 84 |  |
| `xtra.size.switch/height` | 48 |  |
| `xtra.size.switch/thumb-on` | 36 |  |
| `xtra.size.switch/thumb-off` | 28 |  |
| `xtra.size.icon/small` | 24 | the check |
| `xtra.size.icon/medium` | 30 | icons in buttons, rows, navigation, sections |
| `xtra.size.icon/large` | 52 | the chevron of Show all |
| `xtra.size.icon/dialog` | 60 | an icon in a dialog's shape |
| `xtra.size.icon/state` | 110 | an icon in a message's shape |
| `xtra.size.icon/field` | 36 | the search field's icon, a row's icon (a recent search) |
| `xtra.size.field/height` | 96 | the search field |
| `xtra.size.field/stroke` | 2 | the search field's ring when it has focus |
| `xtra.size.picture/nav` | 44 | the person in the top bar |
| `xtra.size.picture/card` | 56 | a stream card's picture, round and in the streamer's shape |
| `xtra.size.picture/small` | 64 | zap arrows, steps, sections |
| `xtra.size.picture/medium` | 88 | the player's info, the neighbours |
| `xtra.size.picture/large` | 112 | a past broadcast's info, search results |
| `xtra.size.picture/x-large` | 176 | the channel page; a category page's box art is this high |
| `xtra.size.header-box-art/width` | 132 | a category page's box art (its height is `picture/x-large`, 176) |
| `xtra.size.picture/person` | 220 | Who's watching?, not focused |
| `xtra.size.picture/person-focused` | 260 | Who's watching?, focused |
| `xtra.size.shape/state` | 260 | one size for every message's shape |
| `xtra.size.shape/dialog` | 136 | an icon's shape in a dialog |
| `xtra.size.shape/count` | 84 | the live count beside Following |
| `xtra.size.shape/burst` | 160 | the points burst |
| `xtra.size.shape/chosen` | 44 | the chosen row's check |
| `xtra.size.loading/small` | 72 | beside a line of text |
| `xtra.size.loading/large` | 176 | inside the message's 260 circle |
| `xtra.size.card/width` | 398 |  |
| `xtra.size.card/preview` | 224 |  |
| `xtra.size.card/stream` | 344 | room for a Japanese title |
| `xtra.size.card/video` | 302 | 224 preview, 16, then the name and the meta lines (32 + 4 + 26) |
| `xtra.size.card/glow` | 56 | the blur of a focused card's glow, and of a focused person's tile |
| `xtra.size.card/watched` | 8 | the watched bar along a past broadcast's preview |
| `xtra.size.card/skeleton-line` | 24 | a line of a card that is still loading |
| `xtra.size.result` | 210 | a channel in the search results |
| `xtra.size.category/width` | 180 |  |
| `xtra.size.category/height` | 240 |  |
| `xtra.size.schedule-box-art/width` | 48 | a schedule row's box art |
| `xtra.size.schedule-box-art/height` | 64 |  |
| `xtra.size.panel/width` | 479 | a side panel |
| `xtra.size.dialog/width` | 880 | one dialog width |
| `xtra.size.message/title` | 1600 | the widest a message's title runs before it wraps |
| `xtra.size.message/body` | 1300 | the widest a message's body runs before it wraps |
| `xtra.size.zap/height` | 88 | an arrow between live streams |
| `xtra.size.neighbour/height` | 132 |  |
| `xtra.size.neighbour/width` | 420 | the least: it grows with the name |
| `xtra.size.neighbour/max-width` | 584 | the most: the text column holds 420, then the name ends in an ellipsis |
| `xtra.size.tile/width` | 360 | a person on Who's watching? |
| `xtra.size.tile/height` | 440 |  |
| `xtra.size.wave/stroke` | 8 |  |
| `xtra.size.wave/stroke-focused` | 10 |  |
| `xtra.size.wave/length` | 80 | the wave is still, lower and longer |
| `xtra.size.wave/thumb-width` | 10 |  |
| `xtra.size.wave/thumb-height` | 48 |  |
| `xtra.size.wave/thumb-focused-width` | 14 | the thumb when the bar has the focus |
| `xtra.size.wave/thumb-focused-height` | 56 |  |
| `xtra.size.wave/height` | 28 | the room a wave has |
| `xtra.size.wave/gap` | 16 | between the wave and what is left of the bar |
| `xtra.size.wave/gap-thumb` | 24 | the same where the bar has a thumb |
| `xtra.size.wave/speed` | 32 | px per second of a flowing wave (the download's); the player's stands still |
| `xtra.size.scrim` | 640 | the height of the scrim under the controls over the video |
| `xtra.size.scrim-beside` | 260 | beside the chat, the scrims over the video: under the bar at its bottom, and at its top under a moved title row |
| `xtra.size.bar/height` | 48 | the row of a bar with its times |
| `xtra.size.bar/time-beside` | 94 | beside the chat: the time before the bar, and the LIVE mark or the total after it |
| `xtra.size.bar/time-over` | 120 | over the video: the time before the bar |
| `xtra.size.bar/end-over` | 100 | over the video: the total or the LIVE mark after the bar |
| `xtra.size.preview/width` | 320 | the seek preview |
| `xtra.size.preview/height` | 180 | the seek preview |
| `xtra.size.points-pill` | 92 | the points burst's pill |
| `xtra.size.live-card-button` | 40 | a poll or prediction card's collapse and close buttons, and their row |
| `xtra.size.poll-option` | 70 | a poll option |
| `xtra.size.poll-option-compact` | 56 | a poll option when the poll has more than three (the chat has little height) |
| `xtra.size.prediction-outcome` | 84 | an outcome of a prediction |
| `xtra.size.zap-name` | 260 | the widest an arrow's name runs before it is cut |
| `xtra.size.tile/name` | 320 | a person's name on Who's watching?, the widest before it is cut |
| `xtra.size.mark` | 120 | the app's mark on Sign in and on a report |
| `xtra.size.code/width` | 110 | a letter of the sign-in code |
| `xtra.size.code/height` | 150 | a letter of the sign-in code |
| `xtra.size.qr/panel` | 460 | Sign in: the QR's white panel. The code in a panel takes what whole pixels a module and four modules free on each side leave it: 348 here |
| `xtra.size.qr/report` | 776 | the same of a report: up to 89 modules of 8 |
| `xtra.size.qr/column` | 540 | the width of the panel's column: room for the line under it |

## xtra.opacity

| Token | Value | Used for |
|---|---|---|
| `xtra.opacity.lost` | 0.45 | a prediction's outcome that lost |
| `xtra.opacity.code-faded` | 0.3 | the sign-in code once it expired or failed |
| `xtra.opacity.qr-faded` | 0.12 | the QR while there is no code, or it expired |
| `xtra.opacity.person-lost` | 0.45 | a person who must sign in again, on Who's watching? |
| `xtra.opacity.working` | 0.38 | a Follow button while Twitch answers |

## xtra.effect

| Token | Value | Used for |
|---|---|---|
| `xtra.effect.cursed` | colour filter: saturation 0, then contrast 1.75 | the emote before ffzCursed |

## md.sys.motion and md.sys.state

- `md.sys.motion.spring.*`: the M3 Expressive springs of `MotionScheme.expressive()` (material3 1.5.0), unchanged: fast spatial for the shape morphs of buttons, tabs and rows and the switch's thumb; default spatial for a card's focus and the points burst; default then slow spatial for the Follow heart's burst and its settling into the cookie, slow effects for its six little hearts; effects for fades. `xtra.motion.opening`: the opening's 900 ms linear tween.

  | Spring | Damping ratio | Stiffness |
  |---|---|---|
  | `md.sys.motion.spring.fast.spatial` | 0.6 | 800 |
  | `md.sys.motion.spring.fast.effects` | 1 | 3800 |
  | `md.sys.motion.spring.default.spatial` | 0.8 | 380 |
  | `md.sys.motion.spring.default.effects` | 1 | 1600 |
  | `md.sys.motion.spring.slow.spatial` | 0.8 | 200 |
  | `md.sys.motion.spring.slow.effects` | 1 | 800 |

  On the landing each one is a CSS `linear()` curve with the time it takes to settle, written from these two numbers. With less motion asked for, the spatial ones take no time there: nothing travels, colours and fades stay.
- `md.sys.state`: not used. Focus on a TV is drawn by colour roles (the inverse-surface pill, primary-container rows, a card's focus container), never by a state layer, so no state-layer opacity is needed.

## The landing

The page and the TV drawn on it are two scopes with the same names. The page takes `design/landing.figcraft`'s values (`site/tokens.css`): its accent is the key itself, its type and spaces are a page's. The TV takes this file's values (`site/tv/app-tokens.css`, under `.xtv`), its lengths multiplied by how large the TV is drawn. `site/test_tokens.py` compares both with the tables above.

- **The same in both scopes:** `live`, `follow`, `on-follow`, `people/0` … `people/4`, `scrim`, `hairline` and the springs.
- **The landing's own:** `xtra.color.edge`, `xtra.color.focus-ring`, the invented people's names in the chat (`xtra.color.chat/1` … `chat/9`, `chat-badge`), and the type roles `xtra.typescale.hero`, `section`, `social` and `clock` (the evening's clock: 116 / 102 with -0.58 px on a computer, 44 / 40 with -0.22 px on a phone).
