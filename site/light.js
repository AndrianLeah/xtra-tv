// The mark's two beams, drawn live: design/opening/light.py's light, placed as the landing's beams.py places it.
import { dust22, dust6, rays21, rays5 } from "./light-noise.js";

const VIOLET = "#5F22FF";
const MAGENTA = "#E81FA6";
const WHITE = lin("#FFE9FB");
const LIT = "lit";
const FADE_IN = 600; // ms; a duration is not a design token, so the script owns it
const REDRAW_DELAY = 150;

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
const NOISE = {
  5: [Float64Array.from(rays5), Float64Array.from(dust6)],
  21: [Float64Array.from(rays21), Float64Array.from(dust22)],
};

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

// Two beams from just outside the top corners of a `w` wide picture, crossing at (cx, cy).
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

// The design's values: where the beams cross, how high the picture is, and where it goes dark.
const DESKTOP = {
  hero: { crossY: 510, height: 900, end: 1040, fade: [720, 900], fadeTop: null },
  close: { crossY: 560, height: 900, end: 1040, fade: [740, 900], fadeTop: [0, 150] },
};
const MOBILE = {
  hero: { crossY: 404, height: 740, end: 840, fade: [560, 740], fadeTop: null },
  close: { crossY: 600, height: 920, end: 980, fade: [780, 920], fadeTop: [0, 110] },
};

// Shades as [cx, cy, rx, ry, depth]: soft dark ellipses where the text must read, measured from the design's crossing.
function shadesFor(name, w, s) {
  const x = w / 2;
  if (w >= 900) {
    return name === "hero"
      ? [[x, 270, 640, 180, 0.55], [x, 430, 330, 30, 0.6]]
      : [[x, 330, 700, 220, 0.65], [x, 626, 330, 30, 0.6]];
  }
  return name === "hero"
    ? [[x, 200, 230 * s, 130, 0.6], [x, 328, 190 * s, 22, 0.6]]
    : [[x, 330, 260 * s, 260, 0.7], [x, 660, 190 * s, 26, 0.6]];
}

/**
 * The scene for a canvas `width` wide. `crossY` moves the crossing (and with it every y of the scene) and `height`
 * sets the picture's height; without them the scene is the design's.
 */
export function sceneFor(name, width, { crossY, height } = {}) {
  const wide = width >= 900;
  const d = (wide ? DESKTOP : MOBILE)[name];
  const s = Math.min(2.3, Math.max(0.82, width / 390));
  const dy = crossY === undefined ? 0 : crossY - d.crossY;
  const beams = wide
    ? crossBeams(width, width / 2, d.crossY + dy, d.end + dy)
    : crossBeams(width, width / 2, d.crossY + dy, d.end + dy, { wa: 18 * s, wv: 150 * s, wm: 136 * s });
  return {
    width,
    height: height ?? d.height,
    step: wide ? 2 : 1,
    beams,
    flare: 0.2,
    fade: d.fade.map((y) => y + dy),
    fadeTop: d.fadeTop && d.fadeTop.map((y) => y + dy),
    shades: shadesFor(name, width, s).map(([cx, cy, rx, ry, depth]) => [cx, cy + dy, rx, ry, depth]),
  };
}

const smoothstep = (a, b, y) => {
  const t = Math.min(1, Math.max(0, (y - a) / (b - a)));
  return t * t * (3 - 2 * t);
};

/** RGBA, `scene.width / step` by `scene.height / step`, each pixel computed at its step's centre. */
export function renderLight(scene, { dither = true } = {}) {
  const { step, flare, fade, fadeTop, shades } = scene;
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
    let k = 1 - smoothstep(fade[0], fade[1], y);
    if (fadeTop) k *= smoothstep(fadeTop[0], fadeTop[1], y);
    let at = j * sw * 4;
    for (let n = 0; n < shades.length; n++) down[n] = shades[n][4] * Math.exp(-1.6 * ((y - shades[n][1]) / shades[n][3]) ** 2);
    if (k <= 0) {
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
      const r = encodeFast((a * c00 + c * c10 + f * w0) * kk);
      const g = encodeFast((a * c01 + c * c11 + f * w1) * kk);
      const b = encodeFast((a * c02 + c * c12 + f * w2) * kk);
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

export function shouldRedraw(previousWidth, width) {
  return previousWidth !== width;
}

/** Renders the canvas's scene, scales it up to the canvas's CSS size and fades it in. */
export function drawLight(canvas) {
  try {
    const box = canvas.getBoundingClientRect();
    const width = Math.round(box.width);
    const height = Math.round(box.height);
    if (!width || !height) return;
    const options = { height };
    const download = canvas.parentElement.querySelector("[data-download]");
    if (download) {
      const at = download.getBoundingClientRect();
      options.crossY = Math.round(at.top + at.height / 2 - box.top);
    }
    const scene = sceneFor(canvas.dataset.scene, width, options);
    const sw = Math.floor(scene.width / scene.step);
    const sh = Math.floor(scene.height / scene.step);
    const small = document.createElement("canvas");
    small.width = sw;
    small.height = sh;
    small.getContext("2d").putImageData(new ImageData(renderLight(scene), sw, sh), 0, 0);
    canvas.width = width;
    canvas.height = height;
    const context = canvas.getContext("2d");
    context.imageSmoothingEnabled = true;
    context.imageSmoothingQuality = "high";
    context.drawImage(small, 0, 0, width, height);
    if (!canvas.classList.contains(LIT)) {
      canvas.classList.add(LIT);
      const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
      if (!still && canvas.animate) canvas.animate({ opacity: [0, 1] }, { duration: FADE_IN, easing: "linear" });
    }
  } catch {
    // No canvas, no light: the page stays black.
  }
}

function start() {
  const widths = new Map();
  const draw = (canvas) => {
    widths.set(canvas, Math.round(canvas.getBoundingClientRect().width));
    drawLight(canvas);
  };
  const canvases = [...document.querySelectorAll("canvas.light")];
  canvases.forEach(draw);
  if (typeof ResizeObserver === "undefined") return;
  let timer;
  new ResizeObserver(() => {
    clearTimeout(timer);
    timer = setTimeout(() => {
      for (const canvas of canvases) {
        if (shouldRedraw(widths.get(canvas), Math.round(canvas.getBoundingClientRect().width))) draw(canvas);
      }
    }, REDRAW_DELAY);
  }).observe(document.documentElement);
}

if (typeof document !== "undefined") start();
