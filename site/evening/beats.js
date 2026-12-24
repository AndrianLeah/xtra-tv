// What the evening's TV shows, in order, and how close its window comes to it. All boxes are x, y, width, height in the
// app's px (1920 x 1080), where the chat beside the video is 480 wide: the video is x 0..1440, the chat's text 1472..1888.
import { clamp } from "../shared/numbers.js";
import { FASTER } from "./moments.js";

const WHOLE = [0, 0, 1920, 1080];
/** From this wide, wider than any phone's, a window shows the whole TV before it comes close to a part of it, px. */
export const ROOMY = 440;
/** Close, the app's small text (20 of its px) is as large as this at the least, px. */
const READABLE = 14;

const live = { screen: "player", heart: true, uptime: null, chip: null, points: false, poll: false, raid: null };
const beside = { place: "beside" };
const luna = { ...live, channel: "lunaplays", controls: true, chat: beside };
// Neither the poll nor the raid `ticks`: nothing counts down by itself here, the scroll is the time.
const rook = { ...live, channel: "rookplays", controls: false, points: true, chat: beside, poll: { left: 42, ticks: false } };
const kairo = { ...live, screen: "past", channel: "kairo_tv", controls: true, button: null, speed: 1 };

/** From which part (`at`) of which moment. `look`: what it is about, that a phone comes close to. `tight`: the least of
    it, where there isn't room for that. `wide`: where a larger window comes close, after the whole TV; without it, it
    stays on the whole. `near`: where a tablet's goes when that is too small to read there; without it, to `look`.
    `shine`: where on the screen the picture is bright, and so where the light comes out behind it. `says`: how many
    messages come in then. `still`: the one of its moment that stands for it without the scene. `chip`: it is about the
    ad break's note, whose width is the language's: its `look` and `tight` come from the note itself (chipBoxes). */
export const BEATS = [
  { moment: 0, at: 0, still: true, look: [84, 268, 462, 408], near: [84, 268, 1306, 735], shine: [0.3, 0.4], tv: { screen: "following", focus: 0 } },
  { moment: 0, at: 0.18, look: [60, 0, 1200, 1080], near: [0, 270, 1440, 810], shine: [0.44, 0.58], says: 2, tv: luna },
  { moment: 1, at: 0, chip: true, wide: [760, 0, 1160, 412], shine: [0.44, 0.58], says: 3, tv: { ...luna, uptime: "3:18:40", chip: "ad" } },
  { moment: 1, at: 0.55, still: true, look: [940, 880, 500, 200], wide: [760, 600, 1160, 480], shine: [0.44, 0.58], says: 2, tv: { ...luna, uptime: "3:18:40", chip: "ad" } },
  { moment: 2, at: 0, still: true, look: [0, 90, 790, 650], wide: [0, 110, 1320, 742], shine: [0.42, 0.68], says: 2, tv: rook },
  { moment: 2, at: 0.42, look: [1452, 8, 456, 468], tight: [1462, 20, 436, 448], wide: WHOLE, shine: [0.42, 0.68], says: 2, tv: rook },
  { moment: 3, at: 0, still: true, look: [1440, 4, 480, 340], tight: [1456, 20, 448, 300], wide: [1200, 0, 720, 600], shine: [0.42, 0.57], says: 3, tv: { ...luna, controls: false, raid: { to: "driftwave", left: 42, ticks: false } } },
  { moment: 3, at: 0.7, look: [0, 135, 1130, 945], near: [0, 360, 1440, 720], shine: [0.6, 0.62], says: 2, tv: { ...live, channel: "driftwave", uptime: "4:55:20", controls: true, chat: beside } },
  { moment: 4, at: 0, look: [640, 520, 720, 560], near: [84, 292, 1400, 788], shine: [0.5, 0.62], tv: { ...kairo, chat: { place: "hidden" } } },
  { moment: 4, at: 0.3, still: true, look: [1400, 560, 520, 500], wide: WHOLE, shine: [0.38, 0.6], says: 2, tv: { ...kairo, chat: beside } },
  { moment: 4, at: FASTER, look: [740, 720, 680, 360], tight: [880, 860, 540, 220], wide: [440, 600, 1480, 480], shine: [0.38, 0.6], says: 1, tv: { ...kairo, button: "speed", speed: 2, chat: beside } },
];

/** Where the app's note stands, until the TV's own can be measured: it ends at 1384, 44 from the top. */
export const CHIP = [964, 44, 420, 50];
/** The close-ups on the ad break's note, from the box it really has. */
export function chipBoxes([x, y, width, height]) {
  return {
    look: [clamp(x + width / 2 - 360, 0, 1200), 0, 720, 412],
    tight: [x - 24, y - 24, width + 48, height + 48],
  };
}

/** A beat's box for a window `w` x `h` of which `cut` is taken at its foot when `isCut`, null for the whole TV: a phone's
    is `look`, or `tight` where the text would be under 10 px; a roomy one's the first of `wide`, `near` and `look` where
    it is 8 or more, or the one where it is largest. */
export function boxOf({ look, tight, wide = WHOLE, near }, { w, h, cut = 0 }, isCut) {
  const text = ([, , across, down]) => Math.min(w / across, (h - (isCut ? cut : 0)) / down) * 20;
  if (w < ROOMY) return tight && text(look) < 10 ? tight : look;
  const boxes = [wide, near, look].filter(Boolean);
  const found = boxes.find((box) => text(box) >= 8) ?? boxes.reduce((a, b) => (text(b) > text(a) ? b : a));
  return found === WHOLE ? null : found;
}

/** Where the TV stands behind its window to be close to `box`, all of it when there is none: `unit` is the window's px
    for one of the app's, `left` and `top` the app's px at the window's corner. `narrowed`: how much smaller the window is
    drawn while it has the lanes under it. */
export function cameraOf({ w, h: height, cut = 0, beside: narrowed = 1 }, box, isCut) {
  const h = height - (isCut ? cut : 0);
  const all = Math.max(w / 1920, h / 1080);
  const [x, y, across, down] = box ?? WHOLE;
  const unit = box ? clamp(Math.min(w / across, h / down), all, Math.max(READABLE / 20 / (isCut ? narrowed : 1), all * 1.35)) : all;
  return { unit, left: clamp(x + across / 2 - w / unit / 2, 0, 1920 - w / unit), top: clamp(y + down / 2 - h / unit / 2, 0, 1080 - h / unit) };
}
