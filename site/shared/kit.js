// What the page's parts share: shapes along a list, a wave, timers, a control's background, listeners.
import { morph } from "./motion.js";
import { clamp } from "./numbers.js";
import { SHAPES } from "./shapes.js";

/** The outline `u` along a list of shapes' names: 1.5 is halfway between the second and the third; it may overshoot. */
export function shapeAt(names, u) {
  const i = clamp(Math.floor(u), 0, names.length - 2);
  return morph(SHAPES[names[i]], SHAPES[names[i + 1]], u - i);
}

/** A wave from `from` to `to` around `y`, `amp` high and `half` long from one crossing to the next, moved by `phase`. */
export function wave(from, to, { y, amp, half, phase = 0 }) {
  const k = Math.PI / half;
  const at = (x) => (y - amp * Math.sin((x + phase) * k)).toFixed(2);
  const slope = (x) => -amp * k * Math.cos((x + phase) * k);
  const step = half / 2;
  let d = `M${from.toFixed(2)} ${at(from)}`;
  if (to - from < 0.5) return `${d}h0.01`;
  for (let x = from; x < to - 0.01; ) {
    const next = Math.min(to, step * Math.floor((x + phase) / step + 1.001) - phase);
    const third = (next - x) / 3;
    d += `C${(x + third).toFixed(2)} ${(+at(x) + slope(x) * third).toFixed(2)} ${(next - third).toFixed(2)} ${(+at(next) - slope(next) * third).toFixed(2)} ${next.toFixed(2)} ${at(next)}`;
    x = next;
  }
  return d;
}

/** Timers of one scene, dropped together. */
export class Clock {
  constructor() {
    this.timers = new Set();
  }
  after(ms, run) {
    const id = setTimeout(() => {
      this.timers.delete(id);
      run();
    }, ms);
    this.timers.add(id);
  }
  clear() {
    for (const id of this.timers) clearTimeout(id);
    this.timers.clear();
  }
}

/** Calls `run(seconds since the last frame)` on each frame until it returns false or `stop()` is called. */
export function loop(run) {
  let last = performance.now();
  let frame = requestAnimationFrame(function step(now) {
    const dt = clamp((now - last) / 1000, 0, 0.064);
    last = now;
    frame = run(dt) === false ? 0 : requestAnimationFrame(step);
  });
  return () => cancelAnimationFrame(frame);
}

/**
 * Draws the background of a control as `grow` px wider and `tall` px higher than its box, with corners of `radius` px,
 * for the ::before that style.css puts under the label: a scale whose corners are given back their round, so nothing
 * around moves and nothing is stretched.
 */
export function drawFace(el, { w, h, grow = 0, tall = 0, radius }) {
  const x = Math.max(0.01, (w + grow) / w);
  const y = Math.max(0.01, (h + tall) / h);
  const r = clamp(radius, 0, Math.min(w + grow, h + tall) / 2);
  el.style.setProperty("--face-scale", `${x.toFixed(4)} ${y.toFixed(4)}`);
  el.style.setProperty("--face-radius", `${(r / x).toFixed(2)}px / ${(r / y).toFixed(2)}px`);
}

/** Listens until the returned function is called. */
export function listen(target, types, run, options) {
  for (const type of types.split(" ")) target.addEventListener(type, run, options);
  return () => {
    for (const type of types.split(" ")) target.removeEventListener(type, run, options);
  };
}

const mounted = new WeakMap();
/** Makes a mount function idempotent: the same element mounted twice is mounted once, until destroyed. */
export function once(key, el, build) {
  const parts = mounted.get(el) ?? new Map();
  mounted.set(el, parts);
  if (!parts.has(key)) {
    const undo = build();
    parts.set(key, {
      destroy() {
        if (!parts.delete(key)) return;
        for (const run of undo) run();
      },
    });
  }
  return parts.get(key);
}
