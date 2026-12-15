# The icon

Two beams of light come from outside the icon, widen on their way down and cross in an X. The steep one goes right, the
flat one left, as the two bands of Xtra's icon do. Where they cross, the light is almost white.

`xtra-tv-icon.vectorcraft` has one artboard for each drawable:

| Artboard | Drawable |
|---|---|
| Mark | `core/designsystem/src/main/res/drawable/ic_mark.xml`, on `mark_background` |
| One colour | `app/src/main/res/drawable/ic_launcher_monochrome.xml`, for themed launcher icons |
| Banner | `app/src/main/res/drawable/banner.xml` |
| Banner, debug | `app/src/debug/res/drawable/banner.xml` |

The launcher icon and the app (`XtraMark`: Sign in, "Skipping an ad") draw the same `ic_mark.xml`. The beams always cross
a tile that can be seen, from edge to edge. Cut inside a larger tile, or on black over a black screen, their ends stop in
mid-air and the X becomes a propeller: that is why the tile is a dark violet and not black.

## Shape

On the 108 × 108 canvas, where the launcher shows 18 to 90, each beam is a straight axis and two widths:

| Beam | Enters at | Leaves at | Width there → here |
|---|---|---|---|
| Steep | 36, 18 | 77, 90 | 8 → 33 |
| Flat | 90, 30 | 18, 69 | 6.5 → 23 (banner: 10.5 → 23) |

Both are carried on past the canvas, so no mask and no launcher effect shows where they start or end. The banner is the
same drawing at 2.35×, moved by −34, −29; its flat beam narrows more slowly, to reach the top edge.

## Colour

Each beam's gradient runs along its axis, bright where it enters:

| | Icon, on #1B0F40 | Banner, on black |
|---|---|---|
| Steep | #C4A8FF, #7A3CFA, #4323B4 | #C4A8FF, #7A3CFA, #24106B |
| Flat | #FFA6EC, #E637B6, #7A1784 | #FFC0F2, #E637B6, #5E1066 |
| Crossing | #FFF3FE, #DC8CFF | the same |

In one colour the beams are at 64 % and the crossing is full. The debug banner is in grey.
