# The chat emotes

Ten emotes for the chat in the design files and on the landing, so that it reads like a real Twitch chat with global
and channel emotes. They are original drawings: none is a Twitch, BetterTTV, 7TV or FrankerFaceZ emote or drawn from
one, none shows a real person, and none uses Twitch's logo or purple. Their names are made up too.

| Name | What it is |
|---|---|
| Cackle | A yellow face laughing, eyes squeezed shut, tears flying |
| BigGasp | A coral face, eyes wide, mouth open: the hype moment |
| Smitten | A mint face with heart eyes |
| Sniffle | A lilac face with big wet eyes and a tear |
| ShadesOn | A blue face in sunglasses, smirking |
| Gulp | A pink face, sweating, teeth clenched |
| GGStamp | "GG" on a magenta sticker |
| Bravo | Two hands clapping; also animated |
| Blaze | A flame |
| MochiBop | A violet blob with a sprout, bobbing to music; also animated |

They share one look: a thick #1A1026 outline, a base colour with one shade, a few bold features. The colours come
from `docs/design-system.md`: the people colours for the faces, the primary violet and the tertiary magenta.

## Files

`emotes.vectorcraft` has one 112 × 112 artboard and one layer for each emote, named after it. The artboards
"Bravo 1" to "Bravo 6" and "MochiBop 1" to "MochiBop 8" below them are the frames of the two loops; the first frame of
each is the still emote.

| File | What it is |
|---|---|
| `<Name>.webp` | The emote at 112 × 112 on transparency, lossless |
| `Bravo-anim.webp`, `MochiBop-anim.webp` | The loops: Bravo 6 frames in 420 ms, MochiBop 8 frames in 720 ms |
| `anim.py` | Builds the two loops from their frames |

## Exporting again

1. Export each emote's artboard from VectorCraft at scale 1 as lossless WebP, to `<Name>.webp` here.
2. Export the artboards "Bravo 1" to "Bravo 6" and "MochiBop 1" to "MochiBop 8" as PNG, one file per artboard, into
   a folder outside the repository.
3. Run `python -I design/emotes/anim.py <that folder>`.
