// The app's motion on the web: Material 3 Expressive's springs (MotionScheme.expressive(), material3 1.5.0, as the app
// uses them) and the morph between two of its shapes. The stylesheets have the same springs as tokens (--md-sys-motion-spring-…).

/** damping ratio and stiffness of each spring; `spatial` may overshoot, `effects` (colour, opacity) never does. */
export const SPRINGS = {
  "fast-spatial": [0.6, 800],
  "default-spatial": [0.8, 380],
  "slow-spatial": [0.8, 200],
  "fast-effects": [1, 3800],
  "default-effects": [1, 1600],
  "slow-effects": [1, 800],
};

/** Where a spring of mass 1 is, `t` seconds after leaving 0 for 1 at rest. */
export function springAt(damping, stiffness, t) {
  const w = Math.sqrt(stiffness);
  if (damping >= 1) return 1 - Math.exp(-w * t) * (1 + w * t);
  const wd = w * Math.sqrt(1 - damping * damping);
  return 1 - Math.exp(-damping * w * t) * (Math.cos(wd * t) + ((damping * w) / wd) * Math.sin(wd * t));
}

/** When the spring has settled within `rest` of its end, in ms. */
export function springDuration(damping, stiffness, rest = 0.002) {
  let last = 0;
  for (let ms = 0; ms < 3000; ms += 4) if (Math.abs(springAt(damping, stiffness, ms / 1000) - 1) > rest) last = ms;
  return last + 4;
}

/** The spring as CSS: `{ easing: "linear(...)", duration: ms }`, for `transition`, `animation` or `element.animate`. */
export function spring(name) {
  const [damping, stiffness] = SPRINGS[name];
  const duration = springDuration(damping, stiffness);
  const steps = Math.max(16, Math.round(duration / 12));
  const points = Array.from({ length: steps + 1 }, (_, i) => (i === steps ? 1 : springAt(damping, stiffness, (duration * i) / steps / 1000)));
  return { easing: `linear(${points.map((v) => +v.toFixed(4)).join(",")})`, duration: duration };
}

/** A value on a spring that can be sent elsewhere midway and keeps its speed: `to(target)`, `jump(value)`. */
export class SpringValue {
  constructor(value, onChange, name = "default-spatial") {
    [this.damping, this.stiffness] = SPRINGS[name];
    this.value = this.target = value;
    this.speed = 0;
    this.onChange = onChange;
    this.frame = 0;
  }
  jump(value) {
    cancelAnimationFrame(this.frame);
    this.frame = 0;
    this.value = this.target = value;
    this.speed = 0;
    this.onChange(value);
  }
  to(target) {
    this.target = target;
    if (this.frame) return;
    let last = performance.now();
    const step = (now) => {
      let dt = Math.min(0.064, (now - last) / 1000);
      last = now;
      while (dt > 0) {
        const h = Math.min(dt, 0.004);
        const force = -this.stiffness * (this.value - this.target) - 2 * this.damping * Math.sqrt(this.stiffness) * this.speed;
        this.speed += force * h;
        this.value += this.speed * h;
        dt -= h;
      }
      if (Math.abs(this.value - this.target) < 0.0005 && Math.abs(this.speed) < 0.005) {
        this.frame = 0;
        this.value = this.target;
        this.speed = 0;
      } else this.frame = requestAnimationFrame(step);
      this.onChange(this.value);
    };
    this.frame = requestAnimationFrame(step);
  }
}

/** A SpringValue that is at once where it goes when less motion is asked for, and can be sent there with a push. */
export class Spring extends SpringValue {
  /** Whether it is on its way. */
  get moving() {
    return this.frame !== 0;
  }
  /** `spring`: goes on with another one; `speed`: the speed it has from now on, in its unit a second. */
  to(target, { spring, speed } = {}) {
    if (spring) [this.damping, this.stiffness] = SPRINGS[spring];
    if (reduced()) return this.jump(target);
    if (speed !== undefined) this.speed = speed;
    if (this.moving || target !== this.value || this.speed) super.to(target);
  }
  /** Sends it to `target` with `speed` on top of the speed it has. */
  kick(speed, target = this.target) {
    this.to(target, { speed: this.speed + speed });
  }
  stop() {
    this.jump(this.value);
  }
}

const numbers = (d) => d.match(/-?\d+(?:\.\d+)?/g).map(Number);
const cache = new Map();
/** The path between shapes `a` and `b` (both of SHAPES: 64 points, same commands) at `t`; past 0 and 1 it overshoots. */
export function morph(a, b, t) {
  for (const d of [a, b]) if (!cache.has(d)) cache.set(d, numbers(d));
  const p = cache.get(a);
  const q = cache.get(b);
  let i = 0;
  return a.replace(/-?\d+(?:\.\d+)?/g, () => {
    const v = p[i] + (q[i] - p[i]) * t;
    i++;
    return v.toFixed(2);
  });
}

/** Whether the visitor asked for less motion. Read it at each use, not once: it can change. */
export const reduced = () => typeof matchMedia !== "undefined" && matchMedia("(prefers-reduced-motion: reduce)").matches;
