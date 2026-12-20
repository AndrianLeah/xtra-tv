# Material 3 Expressive on every screen

Approved by Andrian on 2026-12-15, on 14 mockups ("Approvato"): `design/xtra-tv.figcraft`, page "Material 3 Expressive".
Ships with v0.4.0.

## Why

The app had Material's theme and motion but few of the signs that make Material 3 Expressive recognisable. Looking for ideas
on Dribbble, the same three came back in the good work: shapes, the wave, and parts of different sizes. The library the app
already has (material3 1.5.0) draws them all, so nothing is added.

## The rules, for these screens and the next ones

1. **A shape says who, and what has the focus.** Each streamer and each person has one shape, always the same, chosen from
   their login or id. In a grid the picture is round and turns into its shape with focus; alone on a screen (the player, the
   channel page, "Who's watching?") it always has it.
2. **A wave says that something goes on**: a video that plays, a download. Paused, seeking or waiting, it is a straight line.
   A little lower and longer than Material's, and in the player it stands still: moving, it took the eye from the video and the Shield from 39 % to 91 %
   of a core (measured and asked for by Andrian on the TV, 2026-12-15). Only a download's wave flows.
3. **The main action is larger**: Watch live.
4. **Things that go together are a group**: round outside, tight inside, small gaps. The one with focus turns into a pill; in a
   group of buttons it also widens and the others give it room.
5. **Few special moments have one large shape**: nobody live, skipping an ad, points claimed, the end of a stream, an error.

Colours stay solid, no gradients. The accent is the icon's violet. Magenta is for the points claimed and nothing else. The
icons of the settings' sections are the one place with several colours at once (approved as drawn).

## Screens

| Screen | Change |
|---|---|
| Following | How many are live in a shape beside the title |
| Following, nobody live | A large shape and the message, then who is popular now, in the usual grid; focus on its first card |
| Channel | The picture in its shape, larger; a larger Watch live with an icon; tabs as a connected group |
| Who's watching? | A shape and a colour for each person |
| Player, live and past | Wavy bar, with an upright bar where playback is; the controls as a group; Pause the group's first member; shapes in the arrows |
| Poll, prediction | The options as a group, higher, the leader filled with the accent, percentages in the display type |
| Points claimed | "+50" in a magenta burst |
| Quality and the other panels, Settings | Rows as groups; the chosen one has a check in a shape; switches have a check in the thumb |
| Skipping an ad | The loading shape, large, in a circle |
| The stream has ended | The two neighbours are the main choice, Back below |
| Sign in | The code in boxes, the steps' numbers in shapes |
| Update | The icon in a shape, the download as a wave with its percentage |
| Can't reach Twitch, and other messages | A large shape in grey, a larger button |

## Costs to check on the Shield

- The wave, standing still, must not add more than 5 % of CPU while the controls show.
- Popular channels on an empty Following are one request more, only when nobody is live.

## Not in this work

Cards' sizes, the grids (four across, never a carousel), the chat's text and the opening stay as they are.
