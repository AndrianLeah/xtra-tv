# The stream pictures

The landing's twelve stream pictures, for its cards and its player. Each one shows a moment of play in the channel's
genre, as a low-poly game at night, with one accent light in the streamer's own colour. They are original scenes: no
real game's characters, interface or look.

| File | What it is |
|---|---|
| `<name>.sc` | The scene in SolidCraft, with the render setup `main`: the meshes lit by the moon, the sky and the accent lights |
| `<name>-glow.sc` | The same meshes, black except what shines, with the setup `glow`. SolidCraft's GPU renderer has no glowing surfaces, so this render stands in for them |
| `<name>.pcraft` | PhotoCraft: the two renders added up, the bloom, the vignette and any retouching |
| `<name>.webp`, `<name>-card.webp` | Exported from the `.pcraft`: 1920×1080 for the player, 640×360 for the cards |
| `scenes.py`, `lowpoly.py` | Each picture's meshes, lights and camera, and the shapes they are made of |
| `render3d.py`, `photocraft.py`, `build.py` | The SolidCraft step, the PhotoCraft step and the command that runs them |

## Layers

Bottom to top, in every `.pcraft`:

| Layer | Blend | What it does |
|---|---|---|
| Render | Normal | The main render, a smart object |
| Glow | Linear Dodge (Add) | The glow render, a smart object. `Glow strength`, a Levels clipped to it, sets how much it adds (input white 255 / 2.4) |
| Bloom wide, Bloom tight | Screen | The glow again, blurred 60 and 14 px by a Gaussian Blur smart filter, each with its own clipped Levels for strength |
| Vignette | Multiply | A radial mask; its opacity is the strength |
| Retouch | Pass Through | pixelpasta and tinyforge only: named adjustment layers, each of which can be switched off |

The three glow layers are instances of one smart object: replacing it once updates all three, blurs included.

## Rebuilding

    python design/stream-pictures/build.py [names] [--render | --layers | --export | --preview]

Without a flag it remakes the two designs from `scenes.py`. It then renders them into
`.superpowers/landing/pictures-3d/raw`, puts the renders into the `.pcraft` smart objects and exports the images.
The images go here and, with a PNG, into `.superpowers/landing/pictures-3d` for the landing's mockup. Each flag
starts later in that chain:

- `--render`: from the saved designs;
- `--layers`: from the last renders;
- `--export`: from the `.pcraft` alone.

A render takes 1–6 minutes per picture on the GPU. `photocraft-cli` does the PhotoCraft step headlessly in about a
second. Both apps must be installed in `C:\Program Files`, and Python needs Pillow.

Retouching happens in the `.pcraft`: change it in PhotoCraft, then run `--export`. A new render replaces only the smart
objects, so retouching stays. The strengths in `scenes.py` are used only when a `.pcraft` is made.
