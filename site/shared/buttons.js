// Every .action and .edge-button gives under the pointer, the finger and the keys, as a Material 3 Expressive button:
// a pill at rest, wider with softer corners under the pointer, narrower with tight ones pressed, and past its size
// before it rests when let go. Only the background moves (style.css draws it on ::before): the label, the box and what
// is around stay where they are.
import { drawFace, listen, once } from "./kit.js";
import { clamp } from "./numbers.js";
import { Spring, reduced } from "./motion.js";

const BUTTONS = ".action, .edge-button";
// Its measures, px of a 76 high button; a smaller one gives in proportion.
const HEIGHT = 76;
const WIDER = 20;
const NARROWER = -12;
const LOWER = -4;
// The push the finger gives back, px a second: it takes the 228 × 76 button to 240 × 80 on its way to rest.
const PUSH_WIDE = 1150;
const PUSH_HIGH = 400;
/** A tap is shorter than the spring: the button stays down at least this long, ms. */
const LEAST_PRESS = 90;

const faces = new WeakMap();

class Face {
  constructor(el) {
    this.el = el;
    this.over = this.down = false;
    this.measure();
    const draw = () => this.draw();
    this.grow = new Spring(0, draw, "fast-spatial");
    this.tall = new Spring(0, draw, "fast-spatial");
    this.radius = new Spring(this.h / 2, draw, "fast-spatial");
  }
  measure() {
    this.w = this.el.offsetWidth;
    this.h = this.el.offsetHeight;
    this.k = clamp(this.h / HEIGHT, 0.6, 1);
    const style = getComputedStyle(document.documentElement);
    const corner = (name) => parseFloat(style.getPropertyValue(`--md-sys-shape-corner-${name}`));
    const large = this.h >= 60;
    this.corners = { rest: this.h / 2, over: corner(large ? "large" : "medium"), down: corner(large ? "medium" : "small") };
  }
  draw() {
    // At rest the stylesheet's own pill, whatever the button's size becomes later.
    if (!this.over && !this.down && !this.grow.moving && !this.tall.moving && !this.radius.moving) {
      this.el.style.removeProperty("--face-scale");
      this.el.style.removeProperty("--face-radius");
      return;
    }
    drawFace(this.el, { w: this.w, h: this.h, grow: this.grow.value, tall: this.tall.value, radius: this.radius.value });
  }
  /** Where it goes now; `push` when it has just been let go. */
  go(push = 0) {
    const still = reduced();
    const state = this.down ? "down" : this.over ? "over" : "rest";
    const grow = still ? 0 : { rest: 0, over: WIDER, down: NARROWER }[state] * this.k;
    this.radius.to(this.corners[state]);
    this.tall.kick(PUSH_HIGH * this.k * push, !still && state === "down" ? LOWER * this.k : 0);
    this.grow.kick(PUSH_WIDE * this.k * push, grow);
    this.draw();
  }
  enter() {
    if (this.over) return;
    if (!this.down) this.measure();
    this.over = true;
    this.go();
  }
  leave() {
    if (!this.over) return;
    this.over = false;
    this.go();
  }
  press() {
    if (this.down) return;
    this.measure();
    this.down = true;
    this.since = performance.now();
    clearTimeout(this.late);
    this.go();
  }
  /** Let go: with a push if it was pressed for good, without if the press was taken away (a scroll, a drag). */
  release(push = 1) {
    if (!this.down) return;
    const wait = push ? LEAST_PRESS - (performance.now() - this.since) : 0;
    const up = () => {
      this.down = false;
      this.go(push);
    };
    clearTimeout(this.late);
    if (wait > 0 && !reduced()) this.late = setTimeout(up, wait);
    else up();
  }
}

const faceOf = (el) => faces.get(el) ?? faces.set(el, new Face(el)).get(el);

/** All the buttons under `root`, also those that come later. */
export function mountButtons(root = document) {
  const host = root === document ? document.documentElement : root;
  return once("buttons", host, () => {
    host.classList.add("pieces-buttons");
    const find = (event) => {
      const el = event.target instanceof Element ? event.target.closest(BUTTONS) : null;
      return el && host.contains(el) ? el : null;
    };
    let pressed = null;
    let key = "";
    const letGo = (push) => {
      if (pressed) faceOf(pressed).release(push);
      pressed = null;
      key = "";
    };
    const hold = (el) => {
      if (pressed && pressed !== el) letGo(0);
      pressed = el;
      faceOf(el).press();
    };
    return [
      listen(host, "pointerover", (event) => {
        const el = event.pointerType !== "touch" && find(event);
        if (el && !el.contains(event.relatedTarget)) faceOf(el).enter();
      }),
      listen(host, "pointerout", (event) => {
        const el = event.pointerType !== "touch" && find(event);
        if (!el || el.contains(event.relatedTarget)) return;
        faceOf(el).leave();
        if (pressed === el && !key) letGo(0);
      }),
      listen(host, "pointerdown", (event) => {
        const el = event.button === 0 && find(event);
        if (el) hold(el);
      }),
      listen(window, "pointerup", () => key || letGo(1)),
      listen(window, "pointercancel dragstart blur", () => letGo(0)),
      listen(host, "focusout", () => key && letGo(0)),
      listen(host, "keydown", (event) => {
        if (event.key !== "Enter" && event.key !== " ") return;
        const el = find(event);
        if (!el || event.altKey || event.ctrlKey || event.metaKey) return;
        // Space presses a link that looks like a button too, instead of scrolling the page away from under it.
        if (event.key === " " && el.matches("a")) event.preventDefault();
        if (event.repeat) return;
        key = event.key;
        hold(el);
      }),
      listen(host, "keyup", (event) => {
        if (!key || event.key !== key) return;
        const el = pressed;
        letGo(1);
        if (event.key === " " && el === find(event) && el.matches("a")) el.click();
      }),
      () => {
        letGo(0);
        host.classList.remove("pieces-buttons");
      },
    ];
  });
}
