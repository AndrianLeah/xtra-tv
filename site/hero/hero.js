// The hero: the TV works, and the remote beside it, the arrow keys, a finger on a phone's TV and the invitation all press
// the same buttons. The words, the links and the buttons are in the page; this puts the TV in its place and lets them
// drive it. The layouts are hero.css's: `wide` opens the TV over the words, `stack` and `zoom` leave it where it is, and
// `zoom` is a window on what has the focus.
import { count } from "../tv/dom.js";
import { neighbours } from "../tv/state.js";
import { createTv } from "../tv/tv.js";
import { heroLight } from "../light.js";
import { createHeart } from "../shared/heart.js";
import { Spring, reduced, spring } from "../shared/motion.js";
import { mix } from "../shared/numbers.js";
import { channel as channelOf } from "../shared/channels.js";
import { t } from "../shared/words.js";
import { createGlow } from "./glow.js";
import { Invitation } from "./invitation.js";
import { swallowed, taken } from "./keys.js";
import { createRemote } from "./remote.js";

const ARROWS = ["left", "right", "up", "down"];
/** Where the beams' crossing is pulled while a key is down, px. */
const PULL = { left: [-9, 0], right: [9, 0], up: [0, -7], down: [0, 7] };
/** The middle of a card's picture, from the card's focus box, on the app's screen, in its px. */
const APP = { w: 1920, h: 1080, picture: [215, 128] };
/** The open TV, px at 1440: its width, and the room above it, under it and under its keys. */
const OPEN = { width: 1232, above: [16, 40], under: [28, 44], below: 24 };
/** The picture of an open stream comes this much closer in this long, ms, then stands still: as a spring, slowly. */
const LEAN = { to: 1.05, ms: 10000, easing: spring("slow-effects").easing };
/** A finger that goes further, px, or faster, px a ms, moves the focus. */
const SWIPE = { least: 8, far: 36, fast: 0.35 };

const mounted = new WeakMap();

export function mount(root = document) {
  const el = root.matches?.(".herotv") ? root : root.querySelector(".herotv");
  if (!el) return { destroy() {} };
  if (!mounted.has(el)) mounted.set(el, start(el));
  return mounted.get(el);
}

function start(el) {
  const $ = (name) => el.querySelector(`.herotv-${name}`);
  const [cell, frame, host, windowEl, panEl, keysRow, says, now] = ["cell", "frame", "tv", "window", "pan", "keys", "says", "now"].map($);
  const [row, remoteEl, topBar, okKey] = [$("row"), $("remote"), el.querySelector(".top-bar"), $("ok")];
  const stop = new AbortController();
  const listen = (target, types, run, options = {}) => {
    for (const type of types.split(" ")) target.addEventListener(type, run, { ...options, signal: stop.signal });
  };

  const tv = createTv(host, { screen: "following", focus: 0 });
  const remote = createRemote(remoteEl);
  const glow = createGlow($("glow"));
  const heart = createHeart($("heart"));
  const followed = new Set();

  let mode = "stack";
  let size = { w: 1, h: 1, tv: 1, tvH: 1 }; // the frame's box and the TV's inside it, px
  let out = { x: 0, y: 0, k: 1 }; // where the open TV goes from its place
  let controls = true; // the player's own, that OK hides and shows
  let guest = false; // the invitation has opened a stream: in the TV's own place, with the page around it
  let inView = false;
  let word = 0; // the timer of what is said next

  const watching = () => tv.state.screen !== "following";
  /** The visitor's own stream, that has taken the page. */
  const spread = () => mode === "wide" && watching() && !guest;
  const current = () => channelOf(tv.state.channel);

  /* ------------------------------------------------------------------ where things are */

  // The TV opens out over the words, the glow with it.
  const grow = new Spring(0, (v) => {
    const at = v ? `translate(${(out.x * v).toFixed(2)}px, ${(out.y * v).toFixed(2)}px) scale(${mix(1, out.k, v).toFixed(5)})` : "";
    frame.style.transform = at;
    frame.style.willChange = grow.frame ? "transform" : "";
    // The glow grows around the TV's own corner, not its.
    const [gx, gy] = [size.w * 0.25, size.w * 0.25];
    glow.el.style.transform = v ? `translate(${gx}px, ${gy}px) ${at} translate(${-gx}px, ${-gy}px)` : "";
  });

  // The phone's window: where the TV's corner is in it and how large the TV is.
  const drawPan = () => {
    panEl.style.transform = mode === "zoom" ? `translate(${panX.value.toFixed(2)}px, ${panY.value.toFixed(2)}px) scale(${panK.value.toFixed(5)})` : "";
    panEl.style.willChange = panX.frame || panY.frame || panK.frame ? "transform" : "";
  };
  const panX = new Spring(0, drawPan);
  const panY = new Spring(0, drawPan);
  const panK = new Spring(1, drawPan);

  function look({ animate = true, speed } = {}) {
    const box = tv.focusBox();
    if (mode === "zoom") {
      const whole = watching();
      const k = whole ? Math.max(size.w / size.tv, size.h / size.tvH) : 1;
      const to = [size.w / 2 - (box.x + box.w / 2) * size.tv * k, size.h / 2 - (box.y + box.h / 2) * size.tvH * k, k];
      [panX, panY, panK].forEach((spring, i) => (animate ? spring.to(to[i], i ? {} : { speed }) : spring.jump(to[i])));
    }
    // The spot stands behind what has the focus: in the player, low behind the picture; in a phone's window, in its middle.
    if (watching()) glow.at(-0.08 * size.w, 0.4 * size.h, 1.1);
    else if (mode === "zoom") glow.at(0, 0);
    else glow.at((box.x + box.w / 2 - 0.5) * size.w, (box.y + box.h / 2 - 0.5) * size.h);
  }

  /** The heart's place over the TV: by the player's buttons, in the window's corner, or on the card that is followed. */
  function placeHeart() {
    const scale = spread() ? out.k : 1;
    const own = tv.heartBox(); // its place in the app: after the player's buttons
    const side = mode === "zoom" ? 44 : own.w * size.w;
    let [x, y] = [(own.x + own.w / 2) * size.w, (own.y + own.h / 2) * size.h];
    if (mode === "zoom") [x, y] = [size.w - side / 2 - 12, size.h - side / 2 - 12];
    if (!watching()) {
      const box = tv.focusBox();
      [x, y] = [box.x + APP.picture[0] / APP.w, box.y + APP.picture[1] / APP.h];
      [x, y] = mode === "zoom" ? [size.w / 2, size.h / 2 + (y - box.y - box.h / 2) * size.tvH] : [x * size.w, y * size.h];
    }
    heart.el.style.setProperty("--herotv-heart-side", `${side.toFixed(1)}px`);
    // On a small TV it is drawn as the app has it, and pressed from 44 px around.
    heart.el.style.setProperty("--herotv-reach", `${Math.max(0, (44 / scale - side) / 2).toFixed(1)}px`);
    heart.el.style.left = `${(x - side / 2).toFixed(1)}px`;
    heart.el.style.top = `${(y - side / 2).toFixed(1)}px`;
  }

  function measure() {
    const was = mode;
    mode = getComputedStyle(el).getPropertyValue("--herotv-mode").trim() || "stack";
    size = { w: frame.offsetWidth, h: frame.offsetHeight, tv: host.offsetWidth, tvH: host.offsetHeight };
    el.style.setProperty("--herotv-glow-y", `${((25 * size.w) / size.h).toFixed(3)}%`);

    // The open TV: as wide as drawn, or as the window lets it be with its keys under it.
    const at = { x: cell.offsetLeft, y: cell.offsetTop };
    for (let up = cell.offsetParent; up && up !== el; up = up.offsetParent) [at.x, at.y] = [at.x + up.offsetLeft, at.y + up.offsetTop];
    const top = topBar.offsetTop + topBar.offsetHeight;
    const room = Math.min(innerHeight, el.offsetHeight) - top - keysRow.offsetHeight - OPEN.below;
    const { paddingLeft, paddingRight } = getComputedStyle(el);
    const w = Math.min(OPEN.width, el.clientWidth - parseFloat(paddingLeft) - parseFloat(paddingRight), ((room - OPEN.above[0] - OPEN.under[0]) * 16) / 9);
    const spare = Math.max(0, room - (w * 9) / 16 - OPEN.above[0] - OPEN.under[0]);
    const y = top + Math.min(OPEN.above[1], OPEN.above[0] + spare * 0.3);
    out = { x: (el.clientWidth - w) / 2 - at.x, y: y - at.y, k: w / size.w, top: y };
    el.style.setProperty("--herotv-keys-y", `${(y + (w * 9) / 16 + Math.min(OPEN.under[1], OPEN.under[0] + spare * 0.3)).toFixed(1)}px`);

    el.classList.add("is-placed");
    if (was !== mode && watching()) {
      tv.set(player(), { animate: false });
      tv.live(mode !== "zoom");
    }
    grow.jump(spread() ? 1 : 0);
    drawPan();
    settle();
    look({ animate: false });
    placeHeart();
  }

  /* ------------------------------------------------------------------ what shows */

  /** The player as each layout shows it: a phone's window has only the picture, its few words are the page's. */
  const player = () => ({ controls: controls && mode !== "zoom", heart: "room", chat: { place: mode === "zoom" ? "hidden" : "beside" } });

  /** What can be reached now, and what shows over the TV. */
  function settle() {
    const open = watching();
    const over = spread();
    el.classList.toggle("is-watching", open && !guest);
    const focused = document.activeElement;
    const left = over ? row.contains(focused) || remoteEl.contains(focused) : keysRow.contains(focused) || focused === heart.el;
    const byKeys = left && focused.matches(":focus-visible");
    row.inert = remoteEl.inert = over;
    keysRow.inert = !over;
    heart.el.inert = !open || !controls;
    now.classList.toggle("is-on", open && controls && mode === "zoom");
    if (open || !flashing) heart.el.classList.toggle("is-on", open && controls);
    // The focus goes on where the same thing can be done.
    if (byKeys) (over ? keysRow.querySelector("[data-press=right]") : okKey).focus({ preventScroll: true });
  }

  function name() {
    const c = current();
    now.querySelector(".herotv-now-name").textContent = c.login;
    now.querySelector(".herotv-now-category").textContent = c.category;
    // Where the list ends there is no stream to go to, as in the app.
    neighbours(c.login).forEach((to, i) => keysRow.querySelector(`[data-press=${ARROWS[i]}]`).setAttribute("aria-disabled", String(!to)));
  }

  function hearts(options) {
    const on = followed.has(tv.state.channel);
    remote.keys.follow.setAttribute("aria-pressed", String(on));
    heart.set(on, options);
  }

  const say = () => {
    clearTimeout(word);
    word = setTimeout(() => {
      const c = current();
      says.textContent = t(watching() ? "say.open" : "say.focus", { name: c.login, category: c.category, viewers: count(c.viewers), title: c.title });
    }, 120);
  };

  let last = tv.state;
  tv.addEventListener("light", () => glow.colour(tv.light));
  tv.addEventListener("change", () => {
    const state = tv.state;
    const moved = state.screen !== last.screen;
    const other = state.channel !== last.channel;
    last = state;
    if (moved) {
      const open = watching();
      if (mode === "wide") grow.to(spread() ? 1 : 0);
      heroLight.aside(open && !guest);
      tv.live(open && mode !== "zoom");
      endFlash();
      // The heart comes with the player's own controls, and goes from where it is.
      // Once the buttons it stands with have begun to show.
      heart.el.style.setProperty("--herotv-after", open ? "calc(var(--md-sys-motion-spring-fast-effects-duration) * 1.15)" : "0ms");
      settle();
      if (open) placeHeart();
    }
    if (other || moved) {
      lean(watching());
      if (!moved) endFlash();
      name();
      hearts({ animate: watching() && !moved });
    }
    look({ speed: thrown });
  });

  // A stream is alive: its picture comes slowly closer, and stops. Closing, it is back before it is a card again.
  let leaning = [];
  let leant = null;
  function lean(on) {
    const pic = on && !reduced() ? host.querySelector(".xtv-pic:last-child") : null;
    if (pic === leant) return;
    if (!pic) {
      for (const move of leaning) {
        move.updatePlaybackRate(-20);
        move.play(); // one that had come to its end would only jump back to its start
      }
    }
    leant = pic;
    leaning = pic ? [...pic.children].map((img) => img.animate({ scale: [1, LEAN.to] }, { duration: LEAN.ms, easing: LEAN.easing, fill: "forwards" })) : [];
  }

  /* ------------------------------------------------------------------ what a press does */

  /** The page's top is where a stream takes the page: it goes there if it isn't in sight. */
  function toTop() {
    const top = el.getBoundingClientRect().top + scrollY;
    if (mode === "wide" && scrollY > top + out.top - 12) scrollTo({ top, behavior: reduced() ? "instant" : "smooth" });
  }
  function open() {
    controls = true;
    toTop();
    tv.show("player", { channel: tv.state.channel, ...player() });
  }

  function follow() {
    const login = tv.state.channel;
    const on = !followed.has(login);
    if (on) followed.add(login);
    else followed.delete(login);
    if (!watching() && on) flash();
    hearts({ press: true, animate: watching() || on });
    if (!watching() && !on) endFlash();
  }

  // On Following, where the app has no heart, the one that bursts shows on the card for a moment.
  let flashing = 0;
  function flash() {
    clearTimeout(flashing);
    heart.set(false, { animate: false });
    placeHeart();
    heart.el.style.setProperty("--herotv-after", "0ms");
    heart.el.classList.add("is-on");
    flashing = setTimeout(endFlash, 900);
  }
  function endFlash() {
    if (!flashing) return;
    clearTimeout(flashing);
    flashing = 0;
    if (!watching()) heart.el.classList.remove("is-on");
  }

  /** One press of a key of the remote. False when it changed nothing. */
  function act(key) {
    if (key === "follow") return follow();
    if (!watching()) {
      if (key === "ok") return open();
      return ARROWS.includes(key) ? tv.move(key) : false;
    }
    if (key === "left" || key === "right") return tv.zap(key === "right" ? 1 : -1);
    if (key === "back") return tv.back();
    if (key === "ok") {
      controls = !controls;
      heart.el.style.setProperty("--herotv-after", "0ms");
      tv.set({ controls: player().controls });
      settle();
      return;
    }
    return false;
  }
  /** The visitor's: said aloud, and from now on the remote is theirs. */
  function press(key) {
    // The heart follows the invitation's stream where it is, and it stays; Back closes it, and the page stays where it is;
    // any other key makes the stream theirs, and that is all that OK does.
    if (guest && (key === "follow" || key === "back")) {
      invitation.stop();
      if (key === "follow") return follow();
      steps.back();
      return say();
    }
    if (takeOver() && key === "ok") return say();
    if (act(key) !== false && key !== "follow") say();
  }

  /* ------------------------------------------------------------------ the remote's buttons, by pointer and by key */

  const hold = (key) => {
    remote.press(key);
    if (PULL[key]) heroLight.nudge(...PULL[key]);
  };
  const letGo = (key) => {
    remote.release(key);
    if (PULL[key]) setTimeout(() => heroLight.nudge(0, 0), 90);
  };

  let held = ""; // the key under the pointer
  const drop = () => {
    if (held) letGo(held);
    held = "";
  };
  listen(el, "pointerdown", (event) => {
    const button = event.button === 0 && event.target.closest("[data-press]");
    if (!button) return;
    drop();
    held = button.dataset.press;
    hold(held);
  });
  // The focus stays with the page, so that the arrow keys and Enter go on driving the TV after a click.
  listen(el, "mousedown", (event) => event.target.closest("[data-press]") && event.preventDefault());
  listen(window, "pointerup pointercancel blur", drop);
  listen(el, "click", (event) => {
    const button = event.target.closest("[data-press]");
    if (!button) return;
    const key = button.dataset.press;
    if (!event.detail) {
      hold(key);
      letGo(key);
    }
    press(key);
  });

  /* ------------------------------------------------------------------ the keyboard */

  // The index's open list has the keys, Escape first: looked at before Escape has closed it.
  let listOpen = false;
  listen(document, "keydown", () => (listOpen = !!document.querySelector(".index-button[aria-expanded=true]")), { capture: true });
  /** What keys.js decides on. */
  const here = (repeat) => {
    const focused = document.activeElement;
    const own = remoteEl.contains(focused) || keysRow.contains(focused) || focused === heart.el;
    const none = !focused || focused === document.body || focused === document.documentElement;
    const { screen, focus } = tv.state;
    return { screen, focus, inView: inView && !listOpen, focused: own ? "tv" : none ? null : "other", repeat };
  };
  const down = new Map(); // the keyboard's key: the remote's
  listen(document, "keydown", (event) => {
    if (event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey || event.isComposing) return;
    const at = here(event.repeat);
    const key = taken(event.key, at);
    if (!key) {
      if (swallowed(event.key, at)) event.preventDefault();
      return;
    }
    event.preventDefault();
    if (!down.has(event.key)) {
      down.set(event.key, key);
      hold(key);
    }
    press(key);
  });
  const up = (event) => {
    for (const [pressed, key] of event.key ? [[event.key, down.get(event.key)]] : [...down]) {
      if (!key) continue;
      down.delete(pressed);
      letGo(key);
    }
  };
  listen(document, "keyup", up);
  listen(window, "blur", up);

  /* ------------------------------------------------------------------ the TV itself: a click, a finger on the phone's */

  // A card opens as the remote would open it (the TV's own click knows nothing of the layouts).
  let swiped = false;
  listen(windowEl, "click", (event) => {
    event.stopPropagation();
    if (swiped) return;
    if (takeOver()) return say();
    const card = event.target.closest("[data-card]");
    if (!card || watching()) return;
    tv.set({ focus: +card.dataset.card });
    remote.tap("ok");
    open();
    say();
  }, { capture: true });

  let finger = null;
  let thrown; // the speed a swipe leaves the window with, px a second
  listen(windowEl, "pointerdown", (event) => {
    swiped = false;
    if (event.pointerType === "mouse" || mode === "wide" || !event.isPrimary) return;
    finger = { id: event.pointerId, x: event.clientX, y: event.clientY, from: panX.value, moving: false, speed: 0, last: event.clientX, at: event.timeStamp };
  });
  listen(windowEl, "pointermove", (event) => {
    if (!finger || event.pointerId !== finger.id) return;
    const dx = event.clientX - finger.x;
    if (!finger.moving) {
      if (Math.abs(dx) < SWIPE.least || Math.abs(dx) < Math.abs(event.clientY - finger.y)) return;
      finger.moving = true;
      windowEl.setPointerCapture(finger.id);
      takeOver();
    }
    const dt = event.timeStamp - finger.at;
    if (dt > 0) finger.speed = mix(finger.speed, (event.clientX - finger.last) / dt, 0.6);
    [finger.last, finger.at] = [event.clientX, event.timeStamp];
    if (mode !== "zoom") return;
    // It follows the finger, and less and less where there is nothing to go to.
    const end = watching() || (dx > 0 ? tv.state.focus % 4 === 0 : tv.state.focus % 4 === 3);
    panX.jump(finger.from + (end ? dx / (1 + Math.abs(dx) / 60) : dx));
  });
  listen(windowEl, "pointerup pointercancel", (event) => {
    if (!finger || event.pointerId !== finger.id) return;
    const { moving, x, speed } = finger;
    finger = null;
    if (!moving) return;
    swiped = true;
    const dx = event.clientX - x;
    const far = event.type === "pointerup" && (Math.abs(dx) > SWIPE.far || Math.abs(speed) > SWIPE.fast);
    const key = dx < 0 ? "right" : "left";
    thrown = speed * 1000;
    if (far) {
      remote.tap(key);
      press(key);
    }
    look({ speed: thrown });
    thrown = undefined;
  });

  /* ------------------------------------------------------------------ on with the page */

  listen(el.querySelector("[data-goes-on]"), "click", (event) => {
    touch();
    const next = document.querySelector(event.currentTarget.hash);
    if (!next || event.ctrlKey || event.metaKey || event.shiftKey) return;
    event.preventDefault();
    next.scrollIntoView({ behavior: reduced() ? "instant" : "smooth" });
    history.replaceState(null, "", event.currentTarget.hash);
  });

  /* ------------------------------------------------------------------ the invitation, once */

  const show = (key, run) => {
    remote.tap(key);
    if (PULL[key]) {
      heroLight.nudge(...PULL[key]);
      setTimeout(() => heroLight.nudge(0, 0), 90);
    }
    run();
  };
  /** What the TV does at each of its presses. The stream opens in the TV's own place, with the page around it. */
  const steps = {
    right: () => tv.move("right"),
    ok: () => {
      guest = controls = true;
      tv.show("player", { channel: tv.state.channel, ...player() });
    },
    back: () => {
      tv.back();
      guest = false;
    },
    left: () => tv.move("left"),
  };
  const invitation = new Invitation({
    press: (key) => show(key, steps[key]),
    may: () => !reduced() && inView && !watching() && scrollY <= 8,
    hidden: () => document.hidden,
    whenSeen: (then) => listen(document, "visibilitychange", then, { once: true }),
  });
  /** The visitor is here: it no longer starts. One under way ends by itself, unless a press takes it over. */
  function touch() {
    if (!invitation.under) invitation.stop();
  }
  /** The visitor's own press ends it where it is, and counts on what the TV shows then. True when that is a stream, which
      from now on is theirs, and takes the page. */
  function takeOver() {
    invitation.stop();
    if (!guest) return false;
    guest = false;
    toTop();
    if (mode === "wide") grow.to(1);
    heroLight.aside(true);
    settle();
    placeHeart();
    return true;
  }
  listen(window, "pointerdown keydown wheel touchstart", touch, { capture: true, passive: true });
  listen(window, "scroll", () => scrollY > 8 && touch(), { passive: true });
  // A pointer on the TV or on the remote is about to use them.
  listen(el.querySelector(".herotv-show"), "pointerenter", touch);
  // The page has settled when everything has loaded and its light has come in.
  const settled = document.readyState === "complete" ? Promise.resolve() : new Promise((done) => listen(window, "load", done, { once: true }));
  // The stream it opens has its picture by then: what Right goes to, from the card that has the focus.
  const ahead = () => !reduced() && !invitation.over && tv.fetch(neighbours(tv.state.channel)[1].login);
  Promise.all([settled, document.fonts?.ready]).then(ahead).then(() => !stop.signal.aborted && invitation.start());

  /* ------------------------------------------------------------------ begin */

  const sight = new IntersectionObserver((entries) => {
    inView = entries.at(-1).intersectionRatio >= 0.45;
  }, { threshold: [0, 0.45, 1] });
  sight.observe(cell);
  const resized = new ResizeObserver(measure);
  resized.observe(cell);
  resized.observe(topBar);
  resized.observe(el);
  listen(window, "resize", measure);

  glow.colour(tv.light);
  name();
  measure();
  heroLight.measure();
  el.classList.add("is-ready");

  return {
    tv,
    destroy() {
      stop.abort();
      invitation.stop();
      clearTimeout(word);
      clearTimeout(flashing);
      sight.disconnect();
      resized.disconnect();
      heroLight.nudge(0, 0);
      heroLight.aside(false, { animate: false });
      for (const spring of [grow, panX, panY, panK]) spring.jump(0);
      remote.destroy();
      heart.destroy();
      glow.destroy();
      tv.destroy();
      row.inert = remoteEl.inert = false;
      keysRow.inert = heart.el.inert = true;
      heart.el.classList.remove("is-on");
      now.classList.remove("is-on");
      says.textContent = "";
      panEl.style.transform = frame.style.transform = "";
      el.classList.remove("is-watching", "is-ready");
      mounted.delete(el);
    },
  };
}
