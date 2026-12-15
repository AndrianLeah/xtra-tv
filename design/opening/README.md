# The opening

The icon's two beams (`design/icon/README.md`), full screen, as light in a dark room: the launcher's banner come to life.
Andrian, 2026-12-15: no tile and no large icon in the middle, blurred light and shadows that draw an X.

`light.py` computes the pictures in `core/designsystem/src/main/res/drawable-nodpi` (Python with Pillow, about a minute):

    python design/opening/light.py core/designsystem/src/main/res/drawable-nodpi

| Picture | Used by |
|---|---|
| `opening_still` | `opening_window`, the window Android shows before any of the app's code runs |
| `opening_steep`, `opening_flat`, `opening_cross` | `Opening`, which adds them up into the same picture and moves them |

Each beam enters and leaves the screen where the banner's does, six times larger. Its rays come from one point outside the
screen (`SteepSource`, `FlatSource` in `Opening.kt`), and the beam turns around that point when the opening leaves. The
name is the banner's, smaller. Moving a beam here means moving its source there: `OpeningTest` compares the two pictures.
