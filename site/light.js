// The mark's two beams, drawn live: design/opening/light.py's light, placed as the landing's beams.py places it, and
// moved as the app's opening moves it (Opening.kt): they cross on the hero's remote and on Install's Download button and
// swing apart as the page scrolls away from it. The remote moves them too (`heroLight`): a press pulls the crossing a
// little its way, and OK swings them aside until Back.
import { SPRINGS, SpringValue, reduced } from "./shared/motion.js";
import { clamp } from "./shared/numbers.js";
import { picture } from "./shared/pictures.js";
import { glPainter } from "./light-gl.js";

const VIOLET = "#5F22FF";
const MAGENTA = "#E81FA6";
const WHITE = lin("#FFE9FB");
const LIT = "lit";
const FLARE = 0.2;
// The opening's own light: how far each beam has swung aside when it is gone, in degrees (Opening.kt).
const VIOLET_SWING = 48;
const MAGENTA_SWING = -44;
// Durations and distances of the motion, not design tokens: the script owns them.
const OPENING = 900; // ms, `xtra.motion.opening`: the opening's linear tween, played backwards as the entrance
const REACH = 0.6; // of the window's height: the scroll over which a light swings from crossed to gone
const REDRAW_DELAY = 150; // ms, after the last resize
// A stream open in the hero: how far each beam stands aside, and what is left of it.
// On a phone, whose beams stand almost straight, they stop along the sides of the screen.
const ASIDE = { wide: [40, -34], middle: [13, -13], power: 0.4, flare: 0.1 / 0.22 };
/** Whether the crossing is in the middle of the picture, as on a phone, rather than on a remote at one side. */
const inMiddle = (width, x) => Math.abs(x - width / 2) < width * 0.12;

function lin(hex) {
  return [1, 3, 5].map((i) => {
    const v = parseInt(hex.slice(i, i + 2), 16) / 255;
    return v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4;
  });
}

function encode(v) {
  v = 1 - Math.exp(-v);
  return 255 * (v <= 0.0031308 ? v * 12.92 : 1.055 * v ** (1 / 2.4) - 0.055);
}

// encode() on a table over v, interpolated: the dark end is linear and the curve is smooth, so the error is a few
// hundredths of a level. Past TABLE_MAX the light is white.
const TABLE_SCALE = 2048;
const TABLE_MAX = 8;
const TABLE = new Float64Array(TABLE_MAX * TABLE_SCALE + 2).map((_, n) => encode(n / TABLE_SCALE));
function encodeFast(v) {
  if (v >= TABLE_MAX) return TABLE[TABLE.length - 1];
  const u = v * TABLE_SCALE;
  const n = u | 0;
  return TABLE[n] + (TABLE[n + 1] - TABLE[n]) * (u - n);
}

// The dither: (random - random) * 0.9 from a seeded generator (mulberry32), so every draw is the same.
const DITHER_MASK = 65535;
const DITHER = (() => {
  let seed = 3;
  const random = () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
  return Float64Array.from({ length: DITHER_MASK + 1 }, () => (random() - random()) * 0.9);
})();

// exp() on a table, interpolated (a relative error under 1e-5), for what a beam adds up: x from -32 to 4.
const EXP_SCALE = 128;
const EXP_FROM = -32;
const EXP_TABLE = new Float64Array(36 * EXP_SCALE + 2).map((_, n) => Math.exp(EXP_FROM + n / EXP_SCALE));
function expFast(x) {
  if (x <= EXP_FROM) return 0;
  const u = (x - EXP_FROM) * EXP_SCALE;
  const n = u | 0;
  return EXP_TABLE[n] + (EXP_TABLE[n + 1] - EXP_TABLE[n]) * (u - n);
}

// The noise, as light.py's noise1 (64 values) and noise2 (32 by 32, row after row); indices wrap with `& (n - 1)`.
// light-noise.bin (tools/light_noise.py) holds table 0, seed 5's, then table 1, seed 21's: a byte a value.
const TABLE_OF_SEED = { 5: 0, 21: 1 };
const RAYS = 64;
const DUST = 32 * 32;
const NOISE_BYTES = 2 * (RAYS + DUST);

/** The two tables in `bytes`; without them, smooth: each value the middle one. */
function noiseFrom(bytes) {
  const values = (at, length) => (bytes ? Float64Array.from(bytes.subarray(at, at + length), (v) => v / 255) : new Float64Array(length).fill(0.5));
  return [0, RAYS + DUST].map((at) => ({ rays: values(at, RAYS), dust: values(at + RAYS, DUST) }));
}

// A new object whenever the noise changes: a painter sees by it that its picture or its texture is old.
let noise = noiseFrom(null);

/** The light's noise from here on, from light-noise.bin's `buffer`; false, and a smooth light, if it isn't that file. */
export function useNoise(buffer) {
  const bytes = buffer && new Uint8Array(buffer);
  const whole = bytes?.length === NOISE_BYTES;
  noise = noiseFrom(whole ? bytes : null);
  return whole;
}

/** Fetches the noise from `url`; true once the light has it. Whatever goes wrong, the light is drawn without it. */
export async function loadNoise(url, get = fetch) {
  if (!url) return false;
  try {
    const response = await get(url);
    return response.ok && useNoise(await response.arrayBuffer());
  } catch {
    return false;
  }
}

// Asked for as soon as the script runs: it is in hand before the first light, and the page waits for neither.
const noiseComing = typeof document === "undefined" ? null : loadNoise(picture("noise"));

const round = (v) => Math.round(v * 1000) / 1000;

// light.py's Beam: enters at `a`, leaves at `b`, `wa` and `wb` wide there.
class Beam {
  constructor({ a, b, wa, wb, colour, power, fade, seed }) {
    this.ax = a[0];
    this.ay = a[1];
    this.L = Math.hypot(b[0] - a[0], b[1] - a[1]);
    this.ux = (b[0] - a[0]) / this.L;
    this.uy = (b[1] - a[1]) / this.L;
    this.wa = wa;
    this.wb = wb;
    this.c = lin(colour);
    this.power = power;
    this.fade = fade;
    this.halo = false; // set by at(): the last point was outside the beam, in its halo alone
    ({ rays: this.g1, dust: this.g2 } = noise[TABLE_OF_SEED[seed]]);
  }

  noise1(x) {
    const f = Math.floor(x);
    const u = x - f;
    const g = this.g1;
    return g[f & 63] + (g[(f + 1) & 63] - g[f & 63]) * (u * u * (3 - 2 * u));
  }

  noise2(x, y) {
    const i = Math.floor(x);
    const j = Math.floor(y);
    const u = x - i;
    const v = y - j;
    const su = u * u * (3 - 2 * u);
    const sv = v * v * (3 - 2 * v);
    const g = this.g2;
    const a = (j & 31) * 32;
    const b = ((j + 1) & 31) * 32;
    const i0 = i & 31;
    const i1 = (i + 1) & 31;
    const top = g[a + i0] + (g[a + i1] - g[a + i0]) * su;
    const bottom = g[b + i0] + (g[b + i1] - g[b + i0]) * su;
    return top + (bottom - top) * sv;
  }

  at(x, y) {
    const dx = x - this.ax;
    const dy = y - this.ay;
    const t = (dx * this.ux + dy * this.uy) / this.L;
    const h = (this.wa + (this.wb - this.wa) * t) / 2;
    if (h <= 1) {
      this.halo = false;
      return 0;
    }
    const q = (dx * this.uy - dy * this.ux) / h;
    const m = Math.abs(q);
    const soft = 0.5 + 0.45 * Math.max(0, Math.min(1.2, t));
    let e = Math.max(0, Math.min(1, (1 + soft * 0.5 - m) / soft));
    e = e * e * (3 - 2 * e);
    // Beyond 8 half-widths the halo is under a fifth of a level: not worth an exp().
    this.halo = e === 0;
    if (e === 0 && m > 8) return 0;
    const decay = -this.fade * Math.max(-0.2, t);
    // The halo and the decay are both exponentials: one exp() for the two.
    const halo = 0.06 * expFast(decay - Math.max(0, m - 0.6) * 1.1);
    if (e === 0) return halo * this.power;
    const rays = 0.62 + 0.5 * this.noise1(q * 2.6 + 40) + 0.22 * this.noise1(q * 8.3 + 11);
    const dust = 0.5 + 0.75 * this.noise2(x / 300, y / 300) + 0.25 * this.noise2(x / 110 + 9, y / 110);
    return (e * rays * dust * expFast(decay) + halo) * this.power;
  }
}

function swing(a, b, degrees) {
  const t = (degrees * Math.PI) / 180;
  const dx = b[0] - a[0];
  const dy = b[1] - a[1];
  return [a[0] + dx * Math.cos(t) - dy * Math.sin(t), a[1] + dx * Math.sin(t) + dy * Math.cos(t)];
}

// Two beams crossing at (cx, cy), from just outside the top corners of a `w` wide picture or from `av` and `am`; each
// turned `sv` and `sm` degrees around its source.
function crossBeams(w, cx, cy, hEnd, { wa = 46, wv = 330, wm = 300, pv = 2.2, pm = 1.1, sv = 0, sm = 0, av = [-40, -60], am = [w + 40, -60] } = {}) {
  const end = (a) => {
    const t = (hEnd - a[1]) / (cy - a[1]);
    return [a[0] + (cx - a[0]) * t, hEnd];
  };
  return [
    { a: av, b: swing(av, end(av), sv), wa, wb: wv, colour: VIOLET, power: pv, fade: 1.0, seed: 5 },
    { a: am, b: swing(am, end(am), sm), wa, wb: wm, colour: MAGENTA, power: pm, fade: 0.95, seed: 21 },
  ];
}

// The design's values: where the beams cross, how high the picture is, and where the Install light ends.
// Its beams come from beyond the window's two sides, a little over the section, so nothing cuts them at its top; they
// fade out from below its Download APK to the footer's first line, where the page's small print starts.
// Install crosses below its note. `steps` and `note` are the boxes of its small text: the page's own replace them.
const DESKTOP = {
  close: { crossY: 632, height: 900, end: 1112, fadeBottom: [670, 941], words: [{ x: 56, y: 344, w: 1328, h: 100 }, { x: 552, y: 533, w: 336, h: 20 }] },
};
const MOBILE = {
  close: { crossY: 676, height: 920, end: 1056, fadeBottom: [708, 961], words: [{ x: 74, y: 250, w: 296, h: 280 }, { x: 30, y: 587, w: 330, h: 20 }] },
};
/** How far over Install's top its light is drawn, px: the beams' sources are 60 px over it, and what spreads from them. */
const ABOVE = 300;

const around = (boxes) => {
  const [x, y] = ["x", "y"].map((side) => Math.min(...boxes.map((box) => box[side])));
  const [right, bottom] = [["x", "w"], ["y", "h"]].map(([from, size]) => Math.max(...boxes.map((box) => box[from] + box[size])));
  return { x, y, w: right - x, h: bottom - y };
};

// Shades as [cx, cy, rx, ry, depth]: soft dark ellipses where the text must read, on the lines as they are in each
// language. They keep Install's steps and note at 4.5:1 or more, and stop above Download APK, so the beams
// still cross on it.
function installShades(words, width, s) {
  const steps = around(words.slice(0, -1));
  const [first, last, note] = [words[0], ...words.slice(-2)];
  const over = (box, wider, higher, depth, down = 0.5) => [box.x + box.w / 2, box.y + box.h * down, box.w / 2 + wider, box.h / 2 + higher, depth];
  // The first step stands on the violet beam, the brighter of the two; on a phone the last one is nearest the crossing.
  return width >= 900
    ? [over(steps, 233, 250, 0.9, -0.6), over(steps, 230, 124, 0.94), over(first, 180, 90, 0.4), over(note, 170, 80, 0.97)]
    : [over(steps, 378 * s, 78, 0.935, 0.2), over(steps, 196 * s, 50, 0.88, 0.75), over(last, 100 * s, 50, 0.6), over(note, 90 * s, 84, 0.975)];
}

// The hero as drawn: the beams cross on the remote's OK, and the
// words are where the page says. The page's own measures replace all of it.
const HERO = { cross: [1270, 474], height: 960, words: [{ x: 56, y: 218, w: 727, h: 32 }, { x: 56, y: 262, w: 335, h: 20 }] };
const HERO_MOBILE = { cross: [195, 664], height: 844, words: [{ x: 30, y: 204, w: 330, h: 49 }] };

/**
 * The hero's beams: from (330, -60) and (1500, -60) in a window 1440 wide, or as far from the crossing at any other
 * width; from the two top corners when the remote is in the middle, under the text.
 */
function heroBeams(width, [cx, cy], turn, power) {
  const middle = inMiddle(width, cx);
  const s = middle ? Math.min(2.3, Math.max(0.82, width / 390)) : Math.min(1, Math.max(0.55, width / 1440));
  const powers = { pv: 2.2 * power, pm: 1.2 * power };
  return middle
    ? crossBeams(width, cx, cy, cy + 336, { av: [-20, -40], am: [width + 20, -40], wa: 16 * s, wv: 130 * s, wm: 110 * s, ...powers, ...turn })
    : crossBeams(width, cx, cy, cy + 526, { av: [cx - 940 * s, -60], am: [cx + 230 * s, -60], wa: 46 * s, wv: 300 * s, wm: 230 * s, ...powers, ...turn });
}

/**
 * The hero's shades: a light one over all of its words, and a deep one on each line that a beam passes behind, so that
 * the rest of the beam stays as bright as it is. `beams` are the crossed ones, whatever the light does now; `words` are
 * the boxes of the text, the ones that are `apart` from the rest (the remote's hint) left out of the light shade.
 */
function heroShades(beams, words, width) {
  const spread = Math.min(200, width * 0.18);
  const { x, y, w, h } = around(words.filter((box) => !box.apart));
  const deep = [];
  for (const box of words) {
    const cy = box.y + box.h / 2;
    for (const { a, b, wa, wb } of beams) {
      const t = (cy - a[1]) / (b[1] - a[1]);
      const at = a[0] + (b[0] - a[0]) * t;
      // Across a slanting beam a line of text is longer than the beam is wide.
      const half = ((wa + (wb - wa) * t) / 2) * 1.5 * Math.hypot(1, (b[0] - a[0]) / (b[1] - a[1]));
      const from = Math.max(box.x, at - half);
      const to = Math.min(box.x + box.w, at + half);
      if (to > from) deep.push({ over: to - from, shade: [(from + to) / 2, cy, (to - from) * 0.8 + spread, box.h * 0.9 + 32, box.apart ? 0.88 : 0.975] });
    }
  }
  // The shader draws four in all.
  deep.sort((one, other) => other.over - one.over);
  return [[x + w / 2, y + h / 2, Math.max(120, w * 0.62), h / 2 + 48, 0.62], ...deep.slice(0, 3).map(({ shade }) => shade)];
}

/**
 * The opening light at a progress `d` from 0 (crossed) to 1 (apart and out), as Opening.kt draws it: each beam's turn
 * in degrees, the beams' light, and the crossing's flare, which goes out first.
 */
export function swingState(d) {
  d = clamp(d);
  const swing = d * d * (2 - d);
  return {
    swing,
    light: 1 - d * d,
    flare: Math.max(0, 1 - 3 * d),
    violet: VIOLET_SWING * swing,
    magenta: MAGENTA_SWING * swing + 0, // + 0: no -0 at rest
  };
}

/** Where the hero's light goes out: little by little, and on under the start of what follows, never along its edge. */
const heroFade = (wide, bottom) => (wide ? [bottom - 380, bottom + 220] : [bottom - 200, bottom + 130]);

/**
 * The hero's scene: crossed at `cross`, pulled `nudge` px aside by the arrow that is pressed, with the shades under its
 * `words` and out by `fadeBottom`; `aside`, from 0 to 1, is how far a stream open in the TV has sent the beams away.
 */
function heroScene(width, { cross, words, height, fadeBottom, nudge = [0, 0], aside = 0, d = 0 }) {
  const wide = width >= 900;
  const design = wide ? HERO : HERO_MOBILE;
  const at = cross ?? [wide ? width / 2 + 550 * Math.min(1, width / 1440) : width / 2, design.cross[1]];
  const state = swingState(d);
  const away = clamp(aside);
  const [sv, sm] = ASIDE[inMiddle(width, at[0]) ? "middle" : "wide"];
  const turn = { sv: state.violet + sv * aside, sm: state.magenta + sm * aside };
  const power = 1 + (ASIDE.power - 1) * away;
  const bottom = height ?? design.height;
  return {
    width,
    height: bottom,
    step: wide ? 2 : 1,
    beams: heroBeams(width, [at[0] + nudge[0], at[1] + nudge[1]], turn, power),
    light: state.light,
    flare: 0.22 * state.flare * (1 + (ASIDE.flare - 1) * away),
    fadeBottom: fadeBottom ?? heroFade(wide, bottom),
    shades: heroShades(heroBeams(width, at, {}, 1), words ?? design.words, width),
  };
}

/**
 * The scene for a canvas `width` wide, at a progress `d` (0, crossed, by default). `crossY` moves the crossing (and
 * with it the beams, and the design's shades and fadeBottom), `words` are the boxes of the small text that the shades
 * keep readable, `height` sets the picture's height and `fadeBottom` where the light goes out, as a page measures them;
 * without them the scene is the design's. The hero's takes its own (see heroScene).
 */
export function sceneFor(name, width, options = {}) {
  if (name === "hero") return heroScene(width, options);
  const { crossY, height, words, fadeBottom, d = 0 } = options;
  const wide = width >= 900;
  const design = (wide ? DESKTOP : MOBILE)[name];
  const s = Math.min(2.3, Math.max(0.82, width / 390));
  const dy = crossY === undefined ? 0 : crossY - design.crossY;
  const state = swingState(d);
  const turn = { sv: state.violet, sm: state.magenta };
  const beams = wide
    ? crossBeams(width, width / 2, design.crossY + dy, design.end + dy, turn)
    : crossBeams(width, width / 2, design.crossY + dy, design.end + dy, { wa: 18 * s, wv: 150 * s, wm: 136 * s, ...turn });
  return {
    width,
    height: height ?? design.height,
    step: wide ? 2 : 1,
    beams,
    light: state.light,
    flare: FLARE * state.flare,
    from: -ABOVE,
    fadeBottom: fadeBottom ?? design.fadeBottom.map((y) => y + dy),
    shades: installShades(words ?? design.words.map((box) => ({ ...box, y: box.y + dy })), width, s),
  };
}

/** The CPU's step at every width: a fallback must stay quick on a phone, where the GPU's picture takes step 1. */
const CPU_STEP = 2;

/** `sceneFor`, as the fallback painter draws it: at step 2 whatever the width. */
export function cpuSceneFor(name, width, options) {
  return { ...sceneFor(name, width, options), step: CPU_STEP };
}

/**
 * How far each light has swung open, from 0 (crossed) to 1 (gone), for a window `viewHeight` high scrolled to
 * `scrollY`: the hero's opens as the page leaves the top; Install's closes as its top nears the window's, and stays
 * crossed once they meet (or at the page's end, `maxScroll`, if they never do). During the entrance the hero's light is
 * as open as the entrance or the scroll, whichever is more.
 */
export function progressFor({ scrollY, viewHeight, installTop, maxScroll, entrance = 0 }) {
  const reach = REACH * viewHeight;
  const meet = Math.min(installTop, maxScroll);
  return {
    hero: Math.max(entrance, clamp(scrollY / reach)),
    close: clamp((meet - scrollY) / reach),
  };
}

/** The entrance's progress `elapsed` ms after it starts: the opening backwards, from apart (1) to crossed (0). */
export function entranceAt(elapsed) {
  return clamp(1 - elapsed / OPENING);
}

/** The entrance plays only when the page opens at the top: not scrolled, and no `#target` below the hero. */
export function entersOnLoad({ scrollY, targetTop, heroBottom }) {
  return scrollY <= 0 && (targetTop === undefined || targetTop < heroBottom);
}

const smoothstep = (a, b, y) => {
  const t = Math.min(1, Math.max(0, (y - a) / (b - a)));
  return t * t * (3 - 2 * t);
};

/**
 * RGBA, `scene.width / step` by the scene's rows, from its `from` to its `height`, over `step`, each pixel computed at its step's centre. The scene's `light`
 * dims the finished picture, as Opening.kt draws its pictures with alpha = light; the flare is gone by d = 1/3.
 */
export function renderLight(scene, { dither = true } = {}) {
  const { step, flare, fadeBottom, shades } = scene;
  const from = scene.from ?? 0; // the picture's first row, which may be over the scene's top
  const light = scene.light ?? 1;
  const sw = Math.floor(scene.width / step);
  const sh = Math.floor((scene.height - from) / step);
  const beams = scene.beams.map((b) => new Beam(b));
  const [b0, b1] = beams;
  // A shade is an ellipse, so its falloff is a product of one factor per column and one per row.
  const across = new Float64Array(shades.length * sw);
  shades.forEach(([cx, , rx], n) => {
    for (let i = 0; i < sw; i++) across[n * sw + i] = Math.exp(-1.6 * ((i * step + step / 2 - cx) / rx) ** 2);
  });
  const down = new Float64Array(shades.length);
  // Each beam's light along the row. In the halo alone the light is slow, so a point between two of them is their mean.
  const e0 = new Float64Array(sw);
  const e1 = new Float64Array(sw);
  const alone0 = new Uint8Array(sw);
  const alone1 = new Uint8Array(sw);
  const [c00, c01, c02] = b0.c;
  const [c10, c11, c12] = b1.c;
  const [w0, w1, w2] = WHITE;
  const out = new Uint8ClampedArray(sw * sh * 4);
  let dithered = 0;
  for (let j = 0; j < sh; j++) {
    const y = from + j * step + step / 2;
    const k = fadeBottom ? 1 - smoothstep(fadeBottom[0], fadeBottom[1], y) : 1;
    let at = j * sw * 4;
    for (let n = 0; n < shades.length; n++) down[n] = shades[n][4] * Math.exp(-1.6 * ((y - shades[n][1]) / shades[n][3]) ** 2);
    if (k <= 0 || light <= 0) {
      for (let i = 0; i < sw; i++, at += 4) out[at + 3] = 255;
      continue;
    }
    for (let i = 0; i < sw; i += 2) {
      const x = i * step + step / 2;
      e0[i] = b0.at(x, y);
      alone0[i] = b0.halo ? 1 : 0;
      e1[i] = b1.at(x, y);
      alone1[i] = b1.halo ? 1 : 0;
    }
    for (let i = 1; i < sw; i += 2) {
      const x = i * step + step / 2;
      if (i + 1 < sw && alone0[i - 1] && alone0[i + 1]) e0[i] = (e0[i - 1] + e0[i + 1]) / 2;
      else e0[i] = b0.at(x, y);
      if (i + 1 < sw && alone1[i - 1] && alone1[i + 1]) e1[i] = (e1[i - 1] + e1[i + 1]) / 2;
      else e1[i] = b1.at(x, y);
    }
    for (let i = 0; i < sw; i++, at += 4) {
      const f = flare * e0[i] * e1[i];
      let kk = k;
      for (let n = 0; n < shades.length; n++) {
        kk *= 1 - down[n] * across[n * sw + i];
      }
      const a = e0[i];
      const c = e1[i];
      const r = light * encodeFast((a * c00 + c * c10 + f * w0) * kk);
      const g = light * encodeFast((a * c01 + c * c11 + f * w1) * kk);
      const b = light * encodeFast((a * c02 + c * c12 + f * w2) * kk);
      // A dither of one level: no bands in the dark tones.
      const n = dither && Math.max(r, g, b) > 1 ? DITHER[dithered++ & DITHER_MASK] : 0;
      out[at] = r + n;
      out[at + 1] = g + n;
      out[at + 2] = b + n;
      out[at + 3] = 255;
    }
  }
  return out;
}

/** What the shader needs to draw `scene` with its top `top` px down the window: the beams as Beam sees them. */
export function shaderScene(scene, top = 0) {
  return {
    step: scene.step,
    top,
    noise,
    beams: scene.beams.map((b) => {
      const beam = new Beam(b);
      return {
        a: [beam.ax, beam.ay],
        u: [beam.ux, beam.uy],
        shape: [beam.L, beam.wa, beam.wb, beam.power],
        fade: [beam.fade, TABLE_OF_SEED[b.seed]],
        colour: beam.c,
      };
    }),
    light: scene.light,
    flare: scene.flare,
    fadeBottom: scene.fadeBottom,
    shades: scene.shades,
    white: WHITE,
  };
}

// ---------------------------------------------------------------- the page

/** The CPU's light, for reduced motion and without WebGL: each scene drawn once per size, crossed, and moved. */
function cpuPainter(canvas) {
  const context = canvas.getContext("2d");
  if (!context) return null;
  const pictures = new Map();
  // `rows`: how far down the scene the window can see while its light is on.
  // `remake: false` keeps a picture that is only short, until the page is measured again.
  // The hero has two pictures, crossed and with the beams aside: one fades into the other, and nothing moves.
  const picture = ({ name, width, crossY, cross, words, fadeBottom, rows, aside = 0 }, remake = true) => {
    const key = aside ? `${name} aside` : name;
    let made = pictures.get(key);
    const ends = JSON.stringify([crossY, cross, words, fadeBottom]);
    if (!made || made.width !== width || made.noise !== noise || made.ends !== ends || (remake && made.rows < rows)) {
      const scene = cpuSceneFor(name, width, { crossY, cross, words, fadeBottom, aside, height: Math.ceil(rows) });
      const sw = Math.floor(scene.width / scene.step);
      const from = scene.from ?? 0;
      const sh = Math.floor((scene.height - from) / scene.step);
      const image = document.createElement("canvas");
      image.width = sw;
      image.height = sh;
      image.getContext("2d").putImageData(new ImageData(renderLight(scene), sw, sh), 0, 0);
      made = { width, noise, ends, rows: scene.height, from, step: scene.step, image };
      pictures.set(key, made);
    }
    return made;
  };
  return {
    kind: "cpu",
    canvas,
    resize(width, height) {
      if (canvas.width !== width) canvas.width = width;
      if (canvas.height !== height) canvas.height = height;
    },
    /** Makes the scenes' pictures ahead of their first frame. */
    warm(scenes) {
      scenes.forEach((scene) => picture(scene));
      scenes.filter((scene) => scene.name === "hero").forEach((scene) => picture({ ...scene, aside: 1 }));
    },
    /** `frames`: [{ name, width, crossY | cross, words, rows, top, d, aside }]. */
    draw(frames, { remake = true } = {}) {
      context.clearRect(0, 0, canvas.width, canvas.height);
      context.globalCompositeOperation = "lighter";
      context.imageSmoothingEnabled = true;
      for (const frame of frames) {
        const away = clamp(frame.aside ?? 0);
        for (const [aside, share] of [[0, 1 - away], [1, away]]) {
          if (share <= 0) continue;
          const made = picture({ ...frame, aside }, remake);
          context.globalAlpha = (1 - frame.d * frame.d) * share; // a fade, not a motion
          context.drawImage(made.image, 0, (frame.top + made.from) / made.step);
        }
      }
      context.globalAlpha = 1;
    },
  };
}

/** What the hero does to its light; it does nothing on a page without one. */
export const heroLight = {
  /** Pulls the crossing (x, y) px aside, on a spring; (0, 0) lets it go. */
  nudge() {},
  /** Swings the beams aside and dims them, or brings them back. */
  aside() {},
  /** Looks again at where the remote and the words are, after a change that no resize tells. */
  measure() {},
};

/** An element's box in `section`, as laid out: a motion's transform doesn't count. */
function laidOut(el, section) {
  let x = 0;
  let y = 0;
  for (let at = el; at && at !== section; at = at.offsetParent) {
    x += at.offsetLeft + (at === el ? 0 : at.clientLeft);
    y += at.offsetTop + (at === el ? 0 : at.clientTop);
  }
  return { x, y, w: el.offsetWidth, h: el.offsetHeight };
}

/** The boxes of `section`'s small texts (`which`): of their lines, which are shorter than their paragraph. */
function wordsIn(section, which = "[data-shade]") {
  const boxes = [];
  for (const el of section.querySelectorAll(which)) {
    if (!el.offsetWidth) continue;
    const box = laidOut(el, section);
    const own = el.getBoundingClientRect();
    const range = document.createRange();
    range.selectNodeContents(el);
    const text = range.getBoundingClientRect();
    const k = own.width / el.offsetWidth || 1;
    const [x, y, w, h] = [box.x + (text.left - own.left) / k, box.y + (text.top - own.top) / k, text.width / k, text.height / k].map(Math.round);
    boxes.push({ x, y, w, h, apart: el.dataset.shade === "apart" });
  }
  return boxes.some((box) => !box.apart) ? boxes : null;
}

/**
 * Resolves once the graphics driver has built the light's shader. That takes it 0.1 to 1 s, and glPainter asks at once
 * how it went, which would hold the page all that time. So glPainter first runs on a canvas of its own whose answers
 * are put off: it sends the shader and gives up, the page looks in at every frame (KHR_parallel_shader_compile) and the
 * driver then has the program ready for the real canvas. At once where the browser can't tell.
 */
async function shaderBuilt() {
  const gl = document.createElement("canvas").getContext("webgl2");
  const parallel = gl?.getExtension("KHR_parallel_shader_compile");
  if (!parallel) return;
  let program = null;
  const answers = {
    getShaderParameter: () => true,
    getProgramParameter: () => false,
    linkProgram: (sent) => gl.linkProgram((program = sent)),
  };
  const asked = new Proxy(gl, {
    get(_, name) {
      const own = answers[name] ?? gl[name];
      return typeof own === "function" ? own.bind(gl) : own;
    },
  });
  glPainter({ getContext: () => asked });
  await new Promise((done) => {
    const look = () => {
      if (program && !gl.isContextLost() && !gl.getProgramParameter(program, parallel.COMPLETION_STATUS_KHR)) return requestAnimationFrame(look);
      done();
      gl.getExtension("WEBGL_lose_context")?.loseContext();
    };
    look();
  });
}

/** Install's steps and, last, its note; nothing where the page has only one of the two. */
function installWords(section) {
  const words = wordsIn(section, "p");
  return words && words.length > 1 ? words : undefined;
}

function start() {
  let canvas = document.querySelector("canvas.light");
  const sections = [...document.querySelectorAll("[data-scene]")];
  if (!canvas || !sections.length) return;
  const still = matchMedia("(prefers-reduced-motion: reduce)");
  let painter = null;
  let view = null;
  let frame = 0;
  let last = "";
  let entrance = null; // { from: the first frame's time, or undefined until then }
  let settled = true; // false from a resize until the page is measured again

  // The hero's own motion of the light. Without the GPU (reduced motion, no WebGL) only the fade between its pictures.
  const nudgeX = new SpringValue(0, () => schedule(), "slow-spatial");
  const nudgeY = new SpringValue(0, () => schedule(), "slow-spatial");
  const aside = new SpringValue(0, () => schedule(), "slow-spatial");
  heroLight.nudge = (x, y) => {
    const still = !painter || painter.kind !== "gl" || reduced();
    nudgeX.to(still ? 0 : x);
    nudgeY.to(still ? 0 : y);
  };
  heroLight.aside = (away, { animate = true } = {}) => {
    const to = away ? 1 : 0;
    if (aside.target === to && aside.frame) return;
    if (!animate) return aside.jump(to);
    [aside.damping, aside.stiffness] = SPRINGS[painter && painter.kind === "gl" ? "slow-spatial" : "slow-effects"];
    aside.to(to);
  };
  heroLight.measure = () => {
    if (!view) return;
    measure();
    schedule();
    warm();
  };

  const fresh = () => {
    const next = canvas.cloneNode(false);
    next.classList.remove(LIT);
    canvas.replaceWith(next);
    canvas = next;
    return next;
  };

  // A GPU painter on `target`. Its loss hands the light to the CPU, crossed, on a new canvas; its restoring, or the page
  // becoming visible again, tries the GPU on a fresh canvas. A painter already replaced has nothing to do.
  let lostGl = false;
  const gpuOn = (target) => {
    const gpu = glPainter(
      target,
      () => {
        if (painter !== gpu) return;
        lostGl = true;
        entrance = null;
        painter = cpuPainter(fresh());
        last = "";
        schedule();
        warm();
      },
      { onRestored: () => retryGl() },
    );
    return gpu;
  };

  const retryGl = () => {
    if (!lostGl || still.matches) return;
    const next = canvas.cloneNode(false);
    next.classList.remove(LIT);
    let gpu = null;
    try {
      gpu = gpuOn(next);
    } catch {
      gpu = null;
    }
    if (!gpu) return; // the CPU's light stays, and the next visit tries again
    lostGl = false;
    canvas.replaceWith(next);
    canvas = next;
    painter = gpu;
    entrance = null;
    last = "";
    schedule();
  };

  const choose = () => {
    painter = null;
    lostGl = false;
    if (!still.matches) {
      try {
        painter = gpuOn(canvas);
      } catch {
        painter = null;
      }
      // A canvas the GPU took and could not use stays the GPU's: the CPU draws on a new one.
      if (!painter && !canvas.getContext("2d")) fresh();
    }
    if (!painter) {
      entrance = null;
      painter = cpuPainter(canvas);
    }
    last = "";
  };

  // The canvas's size, and `reach`'s window: the root's height, which stays put while a phone's URL bar comes and goes.
  const measure = () => {
    const root = document.documentElement;
    const width = canvas.clientWidth || innerWidth;
    const height = canvas.clientHeight || innerHeight;
    if (!settled) last = ""; // the frame drawn from the pictures at hand is drawn again, from the measured page
    settled = true;
    // The page's small print (the footer) ends the last scene's light, from below its Download button.
    const end = document.querySelector("[data-light-end]");
    const endAt = end && (end.firstElementChild || end).getBoundingClientRect();
    view = {
      width,
      height,
      window: root.clientHeight || height,
      page: root.scrollHeight,
      maxScroll: Math.max(0, root.scrollHeight - innerHeight),
      scenes: sections.map((section, n) => {
        const box = section.getBoundingClientRect();
        const download = section.querySelector("[data-download]");
        const at = download && download.getBoundingClientRect();
        let fadeBottom = null;
        if (endAt && at && n === sections.length - 1) {
          const to = Math.round(endAt.top - box.top);
          fadeBottom = [Math.min(Math.round(at.bottom - box.top), to - 1), to];
        }
        if (section.dataset.scene === "hero") {
          const cross = laidOut(section.querySelector("[data-cross]") ?? download ?? section, section);
          const bottom = Math.round(box.height);
          return {
            name: "hero",
            top: box.top + scrollY,
            bottom: box.bottom + scrollY,
            cross: [Math.round(cross.x + cross.w / 2), Math.round(cross.y + cross.h / 2)],
            words: wordsIn(section) ?? undefined,
            fadeBottom: heroFade(width >= 900, bottom),
          };
        }
        return {
          name: section.dataset.scene,
          top: box.top + scrollY,
          bottom: box.bottom + scrollY,
          crossY: at ? Math.round(at.top + at.height / 2 - box.top) : undefined,
          words: installWords(section),
          fadeBottom,
        };
      }),
    };
  };

  const paint = (now) => {
    frame = 0;
    if (!painter || !view) return;
    const { width, height } = view;
    const install = view.scenes.find((s) => s.name === "close");
    let opening = 0;
    if (entrance) {
      if (entrance.from === undefined) entrance.from = now;
      opening = entranceAt(now - entrance.from);
    }
    const scroll = scrollY;
    const progress = progressFor({
      scrollY: scroll,
      viewHeight: view.window,
      installTop: install ? install.top : Infinity,
      maxScroll: view.maxScroll,
      entrance: opening,
    });
    // The scroll takes over once it is past the entrance, which then has nothing left to do.
    if (entrance && (opening === 0 || progress.hero > opening)) entrance = null;
    const step = painter.kind === "gl" && width < 900 ? 1 : CPU_STEP;
    const frames = [];
    for (const scene of pictures()) {
      const d = scene.name === "hero" ? progress.hero : progress.close;
      if (d >= 1) continue;
      const own = scene.name === "hero" ? { aside: round(aside.value), nudge: [Math.round(nudgeX.value * 20) / 20, Math.round(nudgeY.value * 20) / 20] } : {};
      frames.push({ ...scene, ...own, top: scene.top - scroll, d });
    }
    const key = `${width}x${height}:${JSON.stringify(frames)}`;
    if (key !== last) {
      last = key;
      try {
        painter.resize(Math.ceil(width / step), Math.ceil(height / step));
        if (painter.kind === "gl") {
          painter.draw(frames.map((f) => shaderScene(sceneFor(f.name, width, f), f.top)));
        } else {
          painter.draw(frames, { remake: settled });
        }
        canvas.classList.add(LIT);
      } catch {
        // No light: the page stays black.
      }
    }
    if (entrance) schedule();
  };

  const schedule = () => {
    if (!frame) frame = requestAnimationFrame(paint);
  };

  // The top of the element the address's hash names, if it names one.
  const targetTop = () => {
    let id = "";
    try {
      id = decodeURIComponent(location.hash.slice(1));
    } catch {
      return undefined; // not a hash any element could have
    }
    const target = id && document.getElementById(id);
    return target ? target.getBoundingClientRect().top + scrollY : undefined;
  };

  // Each scene, with `rows`: how far down it the window can see while its light is on, to the window's bottom at the
  // last scroll before the hero's light is gone, or to the page's end for Install's.
  const pictures = () =>
    view.scenes.map((scene) => ({
      name: scene.name,
      width: view.width,
      crossY: scene.crossY,
      cross: scene.cross,
      words: scene.words,
      fadeBottom: scene.fadeBottom,
      top: scene.top,
      rows: scene.name === "hero" ? Math.min(scene.fadeBottom[1], REACH * view.window + view.height - scene.top) : view.page - scene.top,
    }));

  // Without the motion, the pictures are made once per size: the one not on screen yet waits for a quiet moment.
  const warm = () => {
    if (painter && painter.warm) (window.requestIdleCallback || setTimeout)(() => painter && painter.warm && painter.warm(pictures()));
  };

  // The page's light at the window's new size in the next frame, before the page is measured again: the GPU's at
  // once, the CPU's from the pictures it has (making one takes tens of ms, so a new width waits for the measure).
  const fit = () => {
    if (!view || !painter) return;
    const width = canvas.clientWidth || innerWidth;
    const height = canvas.clientHeight || innerHeight;
    if (width === view.width && height === view.height) return;
    if (painter.kind !== "gl" && width !== view.width) return;
    settled = false;
    view = { ...view, width, height };
    schedule();
  };

  const init = () => {
    try {
      measure();
      choose();
      if (painter && painter.kind === "gl") {
        // A first draw, dark and at the window's size, so the GPU has the shader and the canvas ready before the
        // entrance's clock starts.
        const step = view.width >= 900 ? 2 : 1;
        painter.resize(Math.ceil(view.width / step), Math.ceil(view.height / step));
        painter.draw([shaderScene(sceneFor("hero", view.width, { d: 1 }))]);
        const hero = view.scenes.find((s) => s.name === "hero");
        if (hero && entersOnLoad({ scrollY, targetTop: targetTop(), heroBottom: hero.bottom })) entrance = {};
      }
    } catch {
      // No light: the page stays black, and the listeners below still bring it in if a resize can.
    }
    schedule();
    warm();
    // Noise that comes after the first light is drawn into it.
    noiseComing.then((came) => {
      if (!came) return;
      last = "";
      schedule();
      warm();
    });
    addEventListener("scroll", schedule, { passive: true });
    let timer;
    const resized = () => {
      fit();
      clearTimeout(timer);
      timer = setTimeout(() => {
        measure();
        schedule();
        warm();
      }, REDRAW_DELAY);
    };
    document.addEventListener("visibilitychange", () => {
      if (!document.hidden) retryGl();
    });
    addEventListener("resize", resized);
    if (typeof ResizeObserver !== "undefined") new ResizeObserver(resized).observe(document.documentElement);
    document.fonts?.ready.then(resized);
    still.addEventListener?.("change", () => {
      const old = painter;
      canvas = fresh();
      choose();
      // The old canvas is off the page: its context goes too, and its loss finds a painter that is no longer its own.
      if (old && old.kind === "gl") old.gl.getExtension("WEBGL_lose_context")?.loseContext();
      schedule();
      warm();
    });
  };

  afterFirstPaint(() => (still.matches ? Promise.resolve() : shaderBuilt()).catch(() => {}).then(init));
}

/** Runs `run` once the page has painted its first text or picture: the light never holds the page up. */
function afterFirstPaint(run) {
  const later = () => setTimeout(run);
  try {
    if (PerformanceObserver.supportedEntryTypes.includes("paint")) {
      const observer = new PerformanceObserver((list) => {
        if (!list.getEntriesByName("first-contentful-paint").length) return;
        observer.disconnect();
        later();
      });
      observer.observe({ type: "paint", buffered: true });
      return;
    }
  } catch {
    // No paint timing: after the first frame instead.
  }
  requestAnimationFrame(later);
}

if (typeof document !== "undefined") start();
