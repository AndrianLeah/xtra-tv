// The mark's two beams, drawn live: design/opening/light.py's light, placed as the landing's beams.py places it, and
// moved as the app's opening moves it (Opening.kt): they cross on each Download button and swing apart as the page
// scrolls away from it.
import { glPainter } from "./light-gl.js";
import { dust22, dust6, rays21, rays5 } from "./light-noise.js";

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

// The noise tables, as light.py's noise1 (64 values) and noise2 (32 by 32, row after row); indices wrap with `& (n - 1)`.
// The shader reads the same tables: table 0 is seed 5's, table 1 seed 21's.
const NOISE = {
  5: [Float64Array.from(rays5), Float64Array.from(dust6)],
  21: [Float64Array.from(rays21), Float64Array.from(dust22)],
};
const TABLE_OF_SEED = { 5: 0, 21: 1 };

const clamp01 = (v) => Math.min(1, Math.max(0, v));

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
    [this.g1, this.g2] = NOISE[seed];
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

// Two beams from just outside the top corners of a `w` wide picture, crossing at (cx, cy); each turned `sv` and `sm`
// degrees around its source.
function crossBeams(w, cx, cy, hEnd, { wa = 46, wv = 330, wm = 300, pv = 2.2, pm = 1.1, sv = 0, sm = 0 } = {}) {
  const av = [-40, -60];
  const am = [w + 40, -60];
  const end = (a) => {
    const t = (hEnd - a[1]) / (cy - a[1]);
    return [a[0] + (cx - a[0]) * t, hEnd];
  };
  return [
    { a: av, b: swing(av, end(av), sv), wa, wb: wv, colour: VIOLET, power: pv, fade: 1.0, seed: 5 },
    { a: am, b: swing(am, end(am), sm), wa, wb: wm, colour: MAGENTA, power: pm, fade: 0.95, seed: 21 },
  ];
}

// The design's values: where the beams cross, how high the picture is, and where the Install light starts and ends.
// The hero's beams run on past their section and go out on their own (R18); Install's fade out from below its Download
// APK to the footer's first line, where the page's small print starts (R20). Install crosses below its note (R21).
const DESKTOP = {
  hero: { crossY: 510, height: 900, end: 1040, fadeTop: null, fadeBottom: null },
  close: { crossY: 632, height: 900, end: 1112, fadeTop: [0, 150], fadeBottom: [670, 941] },
};
const MOBILE = {
  hero: { crossY: 404, height: 740, end: 840, fadeTop: null, fadeBottom: null },
  close: { crossY: 676, height: 920, end: 1056, fadeTop: [0, 110], fadeBottom: [708, 961] },
};

// Shades as [cx, cy, rx, ry, depth]: soft dark ellipses where the text must read, measured from the design's crossing.
// They keep the hero's lead and note and Install's steps and note at 4.5:1 or more in every language (R19, R21), and
// stop above Download APK, so the beams still cross on it.
function shadesFor(name, w, s) {
  const x = w / 2;
  if (w >= 900) {
    return name === "hero"
      ? [[x, 351, 672, 187, 0.65], [x, 359, 553, 70, 0.78], [x, 427, 386, 57, 0.91]]
      : [[x, 286, 897, 300, 0.87], [x, 394, 754, 164, 0.92], [x, 543, 308, 89, 0.96]];
  }
  return name === "hero"
    ? [[x, 226, 318 * s, 160, 0.72], [x, 250, 287 * s, 107, 0.76], [x, 331, 117 * s, 47, 0.81]]
    : [[x, 266, 526 * s, 218, 0.92], [x, 462, 344 * s, 177, 0.86], [x, 597, 121 * s, 88, 0.9]];
}

/**
 * The opening light at a progress `d` from 0 (crossed) to 1 (apart and out), as Opening.kt draws it: each beam's turn
 * in degrees, the beams' light, and the crossing's flare, which goes out first.
 */
export function swingState(d) {
  d = clamp01(d);
  const swing = d * d * (2 - d);
  return {
    swing,
    light: 1 - d * d,
    flare: Math.max(0, 1 - 3 * d),
    violet: VIOLET_SWING * swing,
    magenta: MAGENTA_SWING * swing + 0, // + 0: no -0 at rest
  };
}

/**
 * The scene for a canvas `width` wide, at a progress `d` (0, crossed, by default). `crossY` moves the crossing (and
 * with it the beams, the shades and the design's fadeBottom; fadeTop stays at the section's top), `height` sets the
 * picture's height and `fadeBottom` where the light goes out, as a page measures them; without them the scene is the
 * design's.
 */
export function sceneFor(name, width, { crossY, height, fadeBottom, d = 0 } = {}) {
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
    fadeTop: design.fadeTop && [...design.fadeTop], // at the section's top edge, wherever the crossing is (R18.2)
    fadeBottom: fadeBottom ?? (design.fadeBottom && design.fadeBottom.map((y) => y + dy)),
    shades: shadesFor(name, width, s).map(([cx, cy, rx, ry, depth]) => [cx, cy + dy, rx, ry, depth]),
  };
}

/** The CPU's step at every width (R22): a fallback must stay quick on a phone, where the GPU's picture takes step 1. */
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
    hero: Math.max(entrance, clamp01(scrollY / reach)),
    close: clamp01((meet - scrollY) / reach),
  };
}

/** The entrance's progress `elapsed` ms after it starts: the opening backwards, from apart (1) to crossed (0). */
export function entranceAt(elapsed) {
  return clamp01(1 - elapsed / OPENING);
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
 * RGBA, `scene.width / step` by `scene.height / step`, each pixel computed at its step's centre. The scene's `light`
 * dims the finished picture, as Opening.kt draws its pictures with alpha = light; the flare is gone by d = 1/3.
 */
export function renderLight(scene, { dither = true } = {}) {
  const { step, flare, fadeTop, fadeBottom, shades } = scene;
  const light = scene.light ?? 1;
  const sw = Math.floor(scene.width / step);
  const sh = Math.floor(scene.height / step);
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
    const y = j * step + step / 2;
    const k = (fadeTop ? smoothstep(fadeTop[0], fadeTop[1], y) : 1) * (fadeBottom ? 1 - smoothstep(fadeBottom[0], fadeBottom[1], y) : 1);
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
    fadeTop: scene.fadeTop,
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
  const picture = ({ name, width, crossY, fadeBottom, rows }, remake = true) => {
    let made = pictures.get(name);
    const ends = String(fadeBottom);
    if (!made || made.width !== width || made.crossY !== crossY || made.ends !== ends || (remake && made.rows < rows)) {
      const scene = cpuSceneFor(name, width, { crossY, fadeBottom, height: Math.ceil(rows) });
      const sw = Math.floor(scene.width / scene.step);
      const sh = Math.floor(scene.height / scene.step);
      const image = document.createElement("canvas");
      image.width = sw;
      image.height = sh;
      image.getContext("2d").putImageData(new ImageData(renderLight(scene), sw, sh), 0, 0);
      made = { width, crossY, ends, rows: scene.height, step: scene.step, image };
      pictures.set(name, made);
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
    },
    /** `frames`: [{ name, width, crossY, rows, top, d }]. */
    draw(frames, { remake = true } = {}) {
      context.clearRect(0, 0, canvas.width, canvas.height);
      context.globalCompositeOperation = "lighter";
      context.imageSmoothingEnabled = true;
      for (const frame of frames) {
        const made = picture(frame, remake);
        context.globalAlpha = 1 - frame.d * frame.d; // a fade, not a motion
        context.drawImage(made.image, 0, frame.top / made.step);
      }
      context.globalAlpha = 1;
    },
  };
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
    // The page's small print (the footer) ends the last scene's light, from below its Download button (R20).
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
        return {
          name: section.dataset.scene,
          top: box.top + scrollY,
          bottom: box.bottom + scrollY,
          crossY: at ? Math.round(at.top + at.height / 2 - box.top) : undefined,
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
      if (d < 1) frames.push({ ...scene, top: scene.top - scroll, d });
    }
    const key = `${width}x${height}:${frames.map((f) => `${f.name},${f.crossY},${f.fadeBottom},${f.top},${f.d}`).join(";")}`;
    if (key !== last) {
      last = key;
      try {
        painter.resize(Math.ceil(width / step), Math.ceil(height / step));
        if (painter.kind === "gl") {
          painter.draw(frames.map((f) => shaderScene(sceneFor(f.name, width, { crossY: f.crossY, fadeBottom: f.fadeBottom, d: f.d }), f.top)));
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
      fadeBottom: scene.fadeBottom,
      top: scene.top,
      rows: scene.name === "hero" ? REACH * view.window + view.height - scene.top : view.page - scene.top,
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

  afterFirstPaint(init);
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
