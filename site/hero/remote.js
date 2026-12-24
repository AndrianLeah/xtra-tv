// The remote as a thing: it gives under the thumb. Each press lights its arrow, tilts the remote a degree or two towards
// the side pressed and springs back, and OK goes from its cookie to the sun and back. What a press does is hero.js's.
import { SHAPES } from "../shared/shapes.js";
import { Spring, morph } from "../shared/motion.js";

/** How far it tilts, in degrees, for each key: around x (up and down) and around y (left and right). */
const TILT = { up: [2, 0], down: [-2, 0], left: [0, -2.4], right: [0, 2.4], ok: [0, 0], back: [-0.9, -1.4], follow: [-0.9, 1.4] };
/** A tap is shorter than the spring: a key stays down at least this long, ms. */
const LEAST = 110;
/** OK's sun is a fifth larger than its cookie. */
const OK_GROWS = 0.2;

export function createRemote(el) {
  const body = el.querySelector(".herotv-body");
  const ok = el.querySelector(".herotv-ok svg");
  const path = ok.querySelector("path");
  const keys = Object.fromEntries([...el.querySelectorAll("[data-press]")].map((key) => [key.dataset.press, key]));

  const lean = () => {
    const [x, y, z] = [tiltX.value, tiltY.value, sink.value].map((v) => +v.toFixed(3));
    body.style.transform = x || y || z ? `perspective(900px) rotateX(${x}deg) rotateY(${y}deg) scale(${(1 - 0.012 * z).toFixed(4)})` : "";
  };
  const tiltX = new Spring(0, lean, "fast-spatial");
  const tiltY = new Spring(0, lean, "fast-spatial");
  const sink = new Spring(0, lean, "fast-spatial");
  const sun = new Spring(0, (v) => {
    path.setAttribute("d", v === 0 ? SHAPES.cookie12 : morph(SHAPES.cookie12, SHAPES.sunny, v));
    ok.style.transform = v === 0 ? "" : `scale(${(1 + OK_GROWS * v).toFixed(4)})`;
  }, "fast-spatial");

  const down = new Map(); // key: { since, timer }
  const settle = () => {
    let [x, y] = [0, 0];
    for (const name of down.keys()) [x, y] = [x + TILT[name][0], y + TILT[name][1]];
    tiltX.to(x);
    tiltY.to(y);
    sink.to(down.has("ok") ? 1 : 0);
    sun.to(down.has("ok") ? 1 : 0);
  };

  return {
    keys,
    press(name) {
      if (!keys[name]) return;
      clearTimeout(down.get(name)?.timer);
      down.set(name, { since: performance.now(), timer: 0 });
      keys[name].classList.add("is-pressed");
      settle();
    },
    release(name) {
      const press = down.get(name);
      if (!press || press.timer) return;
      const up = () => {
        down.delete(name);
        keys[name].classList.remove("is-pressed");
        settle();
      };
      const wait = LEAST - (performance.now() - press.since);
      if (wait > 0) press.timer = setTimeout(up, wait);
      else up();
    },
    /** Pressed and let go, for a key that has no "let go" of its own (a screen reader's click, the invitation). */
    tap(name) {
      this.press(name);
      this.release(name);
    },
    destroy() {
      for (const [name, { timer }] of down) {
        clearTimeout(timer);
        keys[name].classList.remove("is-pressed");
      }
      down.clear();
      for (const spring of [tiltX, tiltY, sink, sun]) spring.jump(0);
    },
  };
}
