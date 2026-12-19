# One design system on Material 3's tokens

Approved by Andrian on 2026-12-15, on the proposal and on the comparison page of every screen, "Ora" against "M3E" ("la versione m3e va bene, quindi allineerei mockup e app con quello").

The tokens are in `docs/design-system.md`. Where every value of the old code went, and what visibly changed on each screen, was in `2026-12-15-design-system-m3-migration.md`, deleted once it shipped in v0.5.0 (it is in the history).

## Why

Andrian: "trasforma il caos dell'app in un design system solido e coerente", "non voglio avere sezioni discordanti tra di loro".

The audit of v0.4.0 found the same role drawn two or three ways:
- message shapes at 260, 230 and 220;
- group ends at 36, 40 and 44;
- two dialog rules;
- scrims of 0.85 and 0.9;
- page titles at 80 and 84;
- about 400 hand-written lengths;
- `XtraType.display(n)` at fifteen sizes;
- 78 screens never moved to the M3E components.

## Goals

- **Google's variables, Xtra TV's values.** Material 3's own token schema ("le variabili google ma con i miei valori"): `md.sys.color`, `md.sys.typescale`, `md.sys.shape.corner`, `md.sys.motion`, and `md.ref.palette` for the key colours. An `xtra.*` extension holds only what Material lacks: spacing, sizes, the live red and the other app colours, the people's and streamers' focus tones, and three TV type roles.
- **One value per role,** on a 4 px scale.
- **Shared components for every repeated pattern, page patterns included:**
  - `ScreenScaffold`
  - `PlayerInfo`
  - one `Dialog`
  - one `StateMessage`
  - one `Button`
  - `RowGroup`
  - `PredictionCard`
  - `Picture`
- **Every screen on the M3E components:** the 14 approved ones and the 78 others.
- **The same names in FigCraft, code and CSS.** `design/xtra-tv.figcraft` and the app say the same thing, and `design/landing.figcraft` uses the same names.
- **An automatic check.** `DesignSystemTest` fails on a colour, length, radius or text style written by hand outside `core/designsystem`. `AGENTS.md` states the rule.

## Non-goals

- No new features and no new text, except the neighbours' second line (b, below), which uses data and formatting the app already has.
- No change to logic: items, actions, confirmations, states and limits stay as they are.
- The opening, the icon and the chat's own text size setting stay as they are.

## Anti-goals

The work fails, even if it builds, if any of these happens:
- sections still disagree with one another;
- the fixes for Polish, Dutch and Japanese come back: cut titles, overlapping buttons, a card's category cut under a CJK title;
- something moves by itself over the video, or the player costs more CPU on the Shield (2 GB).

## Approaches

| | What | Verdict |
|---|---|---|
| A | Keep the most used value of each role, with no rule behind them | Turned down: a set of numbers, not a structure |
| B | Material 3's own sizes at TV scale | Turned down: almost every text changes, every mockup needs approving again, and the language fixes come back |
| **C** | **Material 3's schema and role names with the approved values** | **Chosen** |

## Decisions

- **Rule of truth.** The approved mockups win. Fixes made in code after the approval go into the system instead:
  - the 344 px card, so the category stays whole under CJK titles (fa07e0253);
  - the still, lower and longer wave (80295c136);
  - the poll leader's colour across its share and the end screens' focus (612762354).
- **(a)** No "Saved as your default for this channel" under the quality panel: quality is not saved per channel.
- **(b)** The neighbours at the end of a stream get their second line, category · viewers, in code.
- **(c)** The chevron after a setting's value stays, as part of the Row component.
- **Andrian's eight choices (all approved):**
  1. Titles tracked, as the approved page titles are.
  2. One scale where the mockups disagreed:
     - body 26 → 24 and 22 → 20;
     - message titles 64;
     - dialog titles 56;
     - Who's watching? 84;
     - poll percentages 36.
  3. Pictures in eight sizes: 44, 56, 64, 88, 112, 176, 220, 260.
  4. Near-identical greys merged onto the surface-container ladder.
  5. A person's own colour in the top bar instead of violet.
  6. The search field (34) and the system keyboard keep their sizes.
  7. A PredictionCard in line with the PollCard.
  8. Old frames are drawn with today's content.
- **Key colours (Claude's call).** The icon's violet and magenta live in `md.ref.palette`, and both files' schemes are made from them. The app's roles come from a key through `focusTones()`. The landing's page scheme uses the key itself for actions and focus.
- **Spacing names (Claude's call).** Steps are `xtra.space.step/N`, with N × 4 px, plus named roles. The landing follows the app's names.
- **Stream pictures.** One `Picture` component with a variant per stream, shared by both files. It holds the low-poly 3D set when that is approved, and the current illustrated set until then. No real game's art.

## The work

1. **`design/xtra-tv.figcraft`:**
   - the proposal applied: variables and text styles renamed to the schema;
   - every screen redrawn from the M3E components, including the 75 that the proposal only described;
   - the new PredictionCard;
   - the Picture swap;
   - the Archive page and the Legacy components deleted once nothing uses them.
2. **`design/landing.figcraft`:** `md.ref.palette`, and the step names aligned to the app's.
3. **Code, in `core/designsystem` first, then every feature:**
   - `XtraTvTheme` fills `MaterialTheme` and adds `XtraTheme`;
   - the shared components;
   - every screen moved off `XtraColors`, `XtraType` and hand-written lengths;
   - (b) in the player;
   - `DesignSystemTest`;
   - `AGENTS.md`;
   - `docs/design-system.md` kept true.
4. **Check:**
   - the whole suite green;
   - each screen on the XtraTV_API30 emulator, side by side with its frame in `design/xtra-tv.figcraft` at the same scale, differences written down and fixed;
   - CPU and memory of the player measured against v0.4.0, on the emulator first and on the Shield only with Andrian's OK.
5. **One pull request** with the design files, the new README and the code. One fresh review at the end.

## Left to the builder

- Component and file layout inside `core/designsystem`.
- The order of the screens.
- How `DesignSystemTest` scans the sources, as long as it is fast and names file:line.
- Whether a one-off position becomes a token or stays inside the shared component that owns it.
