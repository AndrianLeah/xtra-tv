// "One evening with Xtra TV": scrolling moves the time from 20:58 to 23:10, and the one TV goes through the evening.
// The words, the times and the links are in the page. This moves the clock and the bar with the scroll (moments.js), and
// at each moment of BEATS (beats.js) lets the TV, the words and the light go on by themselves, on springs.
// With less motion, or in a window too small for the scene, evening.css shows five blocks: each gets its own still TV.
import { createTv } from "../tv/tv.js";
import { channel } from "../shared/channels.js";
import { wave } from "../shared/kit.js";
import { SpringValue, spring } from "../shared/motion.js";
import { clamp, mix } from "../shared/numbers.js";
import { LANG, t } from "../shared/words.js";
import { picture } from "../shared/pictures.js";
import { barAt, clockAt, drawn, positionAt, progressAt, raidLeft, scrollOf, stopAt } from "./moments.js";
import { BEATS, CHIP, ROOMY, boxOf, cameraOf, chipBoxes } from "./beats.js";

/** The TV's own waits, ms: shares of the springs' durations. */
const after = (name, share) => Math.round(spring(name).duration * share);
/** What comes a moment after the rest, to be seen as it comes: after how long, and what is there until then. The points
    once their stream is there, the chip when the ad starts on Twitch's line, the speed when the TV has come close to it. */
const LATER = { points: [after("slow-spatial", 0.9), false], chip: [after("default-spatial", 1), null], speed: [after("slow-spatial", 1), 1] };

const tenth = (v) => Math.round(v * 10) / 10;

/** The picture of the stream that comes after a beat, fetched while one watches this: it is there when its moment comes. */
const ahead = (from) => {
  const next = BEATS.slice(from + 1).find(({ tv }) => tv.channel !== BEATS[from].tv.channel);
  if (next) new Image().src = channel(next.tv.channel).picture;
};

/** Half the wave's stroke: its round ends stay inside its box, as the flat line's do. */
const CAP = 3;
/** The app's wavy bar: one path as long as its box, of which a dash shows the part up to `x` px, with round ends. */
class Wave {
  constructor(svg, amplitude, half) {
    this.path = svg.firstElementChild;
    this.half = half;
    this.amplitude = amplitude;
    // The length along half a wave at 24 points of it: the same in each, so no `x` needs the path to be measured.
    this.table = [[0, 0]];
    for (let i = 1, x = 0, y = 0, length = 0; i <= 24; i++) {
      const [nx, ny] = [(i / 24) * half, amplitude * Math.sin((i / 24) * Math.PI)];
      length += Math.hypot(nx - x, ny - y);
      [x, y] = [nx, ny];
      this.table.push([x, length]);
    }
    this.along = this.table.at(-1)[1];
  }
  fit(width, height) {
    this.path.setAttribute("d", wave(CAP, width, { y: height / 2, amp: this.amplitude, half: this.half, phase: -CAP }));
    this.shown = -1;
  }
  draw(x) {
    if (x === this.shown) return;
    this.shown = x;
    const end = Math.max(0, x - CAP);
    const rest = end % this.half;
    const i = this.table.findIndex(([to]) => to > rest);
    const [[x0, l0], [x1, l1]] = [this.table[i - 1], this.table[i]];
    const length = Math.floor(end / this.half) * this.along + mix(l0, l1, (rest - x0) / (x1 - x0));
    this.path.style.strokeDasharray = `${tenth(length)} 99999`;
    this.path.style.visibility = end > 0 ? "" : "hidden";
  }
}

/** The app's opening (Opening.kt): two beams cross on black beside its name; then the room lights up, they swing aside like
    searchlights and go out over the screen below. How far each one swings, degrees; its pictures reach 320 of the app's px
    past the screen, and it turns around its own source out there (evening.css). */
const OPENING = { steep: 48, flat: -44 };
function opening(stage) {
  const el = document.createElement("i");
  el.className = "evening-opening";
  const add = (name, tag = "i") => {
    const part = document.createElement(tag);
    part.className = `evening-opening-${name}`;
    if (tag === "img") Object.assign(part, { alt: "", src: picture(`opening/${name}`) });
    el.append(part);
    return part;
  };
  const parts = { room: add("room"), steep: add("steep", "img"), flat: add("flat", "img"), cross: add("cross", "img"), name: add("name", "img") };
  stage.querySelector(".evening-tv").after(el);
  const duration = parseFloat(getComputedStyle(el).getPropertyValue("--xtra-motion-opening"));
  const steps = Array.from({ length: 13 }, (_, i) => i / 12);
  const first = (d) => Math.max(0, 1 - d * 3);
  const beam = (degrees) => (d) => ({ opacity: 1 - d * d, rotate: `${degrees * d * d * (2 - d)}deg` });
  const how = { room: (d) => ({ opacity: 1 - ease(Math.min(1, d * 1.5)) }), steep: beam(OPENING.steep), flat: beam(OPENING.flat), cross: (d) => ({ opacity: first(d) }), name: (d) => ({ opacity: first(d) }) };
  const moves = Object.entries(parts).map(([name, part]) => {
    const move = part.animate(steps.map(how[name]), { duration, fill: "both" });
    move.pause();
    return move;
  });
  let isOpen = false;
  return {
    /** Opens over the screen, or closes back; at once where nobody is looking. */
    to(open, animate) {
      isOpen = open;
      el.style.visibility = "";
      moves[0].onfinish = () => (el.style.visibility = isOpen ? "hidden" : "");
      for (const move of moves) {
        move.updatePlaybackRate(open ? 1 : -1.5);
        if (animate) move.play();
        else open ? move.finish() : ((move.currentTime = 0), move.pause());
      }
    },
    /** As wide as covers the window; a phone's, higher than a TV, has the crossing and the name whole, on more black. */
    fit: ({ w, h }) => el.style.setProperty("--evening-opening", `${Math.max(w, Math.min((h * 16) / 9, w * 1.24))}px`),
    remove() {
      moves.forEach((move) => move.cancel());
      el.remove();
    },
  };
}
/** Android's FastOutSlowIn, near enough: cubic-bezier(0.4, 0, 0.2, 1) at `x`. */
const ease = (x) => {
  let t = x;
  for (let i = 0; i < 6; i++) t -= (3 * 0.4 * t * (1 - t) ** 2 + 3 * 0.2 * t * t * (1 - t) + t ** 3 - x) / Math.max(0.05, 3 * 0.4 * (1 - t) ** 2 + 6 * (0.2 - 0.4) * t * (1 - t) + 3 * (1 - 0.2) * t * t);
  return 3 * t * t * (1 - t) + t ** 3;
};

const mounted = new WeakMap();

export function mount(root = document) {
  const el = root.matches?.(".evening") ? root : root.querySelector(".evening");
  if (!el) return { destroy() {} };
  if (!mounted.has(el)) mounted.set(el, start(el));
  return mounted.get(el);
}

const layoutOf = (el) => getComputedStyle(el).getPropertyValue("--evening-layout").trim();

/** The scene or the blocks, whichever evening.css shows now: a visitor can ask for less motion, or turn the phone. */
function start(el) {
  let layout = "";
  let part = null;
  // An address of a moment opens there, unless the browser is putting the page back where it was. Once.
  let arriving = performance.getEntriesByType("navigation")[0]?.type === "navigate";
  const pick = () => {
    const now = layoutOf(el);
    let kept = -1; // the moment one is at, when the scene becomes the blocks or they the scene
    if ((now === "blocks") !== (layout === "blocks") || !layout) {
      kept = part?.moment ?? -1;
      part?.destroy();
      part = now === "blocks" ? blocks(el) : scene(el);
    }
    layout = now;
    part.fit(arriving, kept);
    arriving = false;
  };
  const size = new ResizeObserver(pick);
  size.observe(el);
  size.observe(document.body);
  const calm = matchMedia("(prefers-reduced-motion: reduce)");
  calm.addEventListener("change", pick);
  addEventListener("resize", pick);
  pick();
  return {
    get tv() {
      return part.tv;
    },
    destroy() {
      size.disconnect();
      calm.removeEventListener("change", pick);
      removeEventListener("resize", pick);
      part.destroy();
      mounted.delete(el);
    },
  };
}

/** The glow behind a TV: one light for each channel that lit it, so that only opacities change. */
function glow(stage, tv) {
  const lights = new Map();
  const all = document.createElement("i");
  all.className = "evening-lights";
  stage.prepend(all);
  const light = () => {
    const lit = tv.state.channel;
    if (!lights.has(lit)) {
      const el = document.createElement("i");
      el.className = "evening-light tv-light";
      el.style.setProperty("--tv-light", tv.light);
      all.append(el);
      void el.offsetWidth;
      lights.set(lit, el);
    }
    for (const [name, el] of lights) el.classList.toggle("is-lit", name === lit);
  };
  light();
  tv.addEventListener("light", light);
  return () => all.remove();
}

const shine = (stage, [x, y]) => {
  stage.style.setProperty("--tv-light-x", `${tenth(x * 100 - 50)}%`);
  stage.style.setProperty("--tv-light-y", `${tenth(y * 100 - 50)}%`);
};

/** Twitch's line and ours, drawn up to a part of their length. */
function lanes(el) {
  const [first, last] = el.querySelectorAll(".evening-line");
  const ad = el.querySelector(".evening-ad");
  const played = el.querySelector(".evening-ad-played");
  const svg = el.querySelector(".evening-ours");
  const wave = new Wave(svg, 5, 24);
  let at = { width: 0 };
  return {
    fit() {
      at = { width: svg.clientWidth, first: first.offsetWidth, ad: ad.offsetLeft - first.offsetLeft, adWidth: ad.offsetWidth, last: last.offsetLeft - first.offsetLeft, lastWidth: last.offsetWidth };
      if (at.width) wave.fit(at.width, svg.clientHeight);
    },
    draw(part) {
      if (!at.width) return;
      const x = clamp(part) * at.width;
      wave.draw(Math.min(tenth(x), at.width - CAP));
      first.style.clipPath = x < at.first ? `inset(0 ${tenth(at.first - x)}px 0 0 round var(--md-sys-shape-corner-full))` : "";
      last.style.clipPath = x < at.last + at.lastWidth ? `inset(0 ${tenth(Math.min(at.lastWidth, at.last + at.lastWidth - x))}px 0 0 round var(--md-sys-shape-corner-full))` : "";
      ad.classList.toggle("is-on", x > at.ad);
      played.style.transform = `translateX(${tenth(clamp((x - at.ad) / at.adWidth) * 100 - 100)}%)`;
    },
  };
}

/** The window in front of a TV, measured when the page is laid out: `cut` is what the lanes take at its foot on a phone. */
function pane(stage) {
  const host = stage.querySelector(".evening-tv");
  const frame = host.parentElement;
  return { host, w: frame.clientWidth, h: frame.clientHeight, width: host.offsetWidth, cut: parseFloat(getComputedStyle(frame, "::before").bottom) || 0 };
}

/** The box of the ad break's note on a TV, in the app's px and where it stands once it is in: its width is the language's. */
function chipOf(host) {
  const tv = host.querySelector(".xtv");
  const chip = host.querySelector(".xtv-chip");
  const screen = tv?.getBoundingClientRect();
  if (!chip?.offsetWidth || !screen?.width) return CHIP;
  const note = chip.getBoundingClientRect();
  const app = 1920 / screen.width;
  const slid = new DOMMatrix(getComputedStyle(chip).transform).m42; // on its way in, in the TV's own px
  return [(note.left - screen.left) * app, (note.top - screen.top) * app - (slid * 1920) / tv.offsetWidth, note.width * app, note.height * app];
}

/** Puts the TV behind its window, close to a box, or all of it where there is none. */
function look(at, box, isCut) {
  const { host, w, h, width, cut } = at;
  if (!w || h <= (isCut ? cut : 0)) return;
  const { unit, left, top } = cameraOf(at, box, isCut);
  const scale = (unit * 1920) / width;
  host.style.transform = box || scale < 0.999 ? `translate(${tenth(-left * unit)}px, ${tenth(-top * unit)}px) scale(${scale.toFixed(4)})` : "";
}

/* ------------------------------------------------------------------ five blocks */

function blocks(el) {
  const moments = [...el.querySelectorAll(".evening-moment")];
  const lines = lanes(el.querySelector(".evening-lanes"));
  const first = moments.map((_, i) => BEATS.find((b) => b.moment === i && b.still));
  const parts = moments.map((moment, i) => {
    const stage = moment.querySelector(".evening-stage");
    const { screen, ...options } = first[i].tv;
    const tv = createTv(stage.querySelector(".evening-tv"), { screen, ...options, ...(screen === "past" ? { position: 0.5 } : {}) });
    shine(stage, first[i].shine);
    return { stage, tv, beat: first[i], dark: glow(stage, tv) };
  });
  // The moment in the middle of the window.
  let moment = -1;
  const middle = new IntersectionObserver((entries) => {
    for (const { target, isIntersecting } of entries) {
      const i = moments.indexOf(target);
      if (isIntersecting) moment = i;
      else if (moment === i) moment = -1;
    }
  }, { rootMargin: "-50% 0px" });
  moments.forEach((one) => middle.observe(one));
  return {
    get moment() {
      return moment;
    },
    fit(_, kept) {
      for (const { stage, beat } of parts) {
        const at = pane(stage);
        // Nothing moves here: a TV of a tablet's size stays close to what is too small to read on the whole of it.
        look(at, at.w < 800 ? boxOf(beat, at) : null);
      }
      lines.fit();
      lines.draw(1);
      if (kept >= 0) moments[kept].scrollIntoView({ block: "start", behavior: "instant" });
    },
    destroy() {
      middle.disconnect();
      for (const { stage, tv, dark } of parts) {
        dark();
        tv.destroy();
        stage.querySelector(".evening-tv").style.transform = "";
      }
    },
  };
}

/* ------------------------------------------------------------------ the scene */

function scene(el) {
  const find = (name) => el.querySelector(`.evening-${name}`);
  const box = find("scene");
  const stage = find("live");
  const clock = find("clock");
  const track = find("track");
  const thumb = find("thumb");
  const rest = find("rest");
  const now = find("now");
  const moments = [...el.querySelectorAll(".evening-moment")];
  const stops = [...el.querySelectorAll(".evening-stop")];
  const links = stops.map((stop) => stop.querySelector("a"));
  const names = links.map((link) => link.lastElementChild.textContent);
  const wave = new Wave(find("played"), 6, 30);
  const lanesBox = find("lanes");
  const lines = lanes(lanesBox);
  const stop = new AbortController();
  const listen = (target, type, run, options) => target.addEventListener(type, run, { signal: stop.signal, ...options });

  const begins = BEATS.map((b) => progressAt(b.moment, b.at));

  const at = { key: "", top: 0, height: 1, length: 0, bar: 0, wide: 0, pane: null }; // measured once, by fit()
  let beat = -1;
  let frame = 0;
  let y = 0; // read when the page scrolls, not in the frame: there it would lay out again what others have just changed
  let near = false;
  let bound = null; // the moment a link is scrolling to: what it shows is already there, whatever the scroll passes by
  let on = false; // the TV: it is switched on as the scene comes into the window
  let last = { y: 0, time: 0, speed: 0 };
  let told = ""; // what the raid or the past broadcast was last told by the scroll
  let timers = [];
  const later = (ms, run) => timers.push(setTimeout(run, ms));

  const tv = createTv(stage.querySelector(".evening-tv"), { screen: "following", focus: 0 });
  const dark = glow(stage, tv);
  const app = opening(stage);
  // The lanes draw themselves when their moment comes, then go on with the scroll.
  const head = new SpringValue(0, (v) => lines.draw(v), "slow-spatial");

  /* ---------------------------------------------------------------- a moment */

  function go(to, p, animate) {
    const was = BEATS[beat];
    const next = BEATS[to];
    beat = to;
    timers.forEach(clearTimeout);
    timers = [];
    if (was?.moment !== next.moment) {
      moments.forEach((moment, i) => {
        moment.classList.toggle("is-done", i < next.moment);
        moment.classList.toggle("is-now", i === next.moment);
        if (i === next.moment) links[i].setAttribute("aria-current", "step");
        else links[i].removeAttribute("aria-current");
      });
      now.replaceChildren(Object.assign(document.createElement("b"), { textContent: names[next.moment] }), t("say.moment", { n: next.moment + 1 }));
      stage.classList.toggle("is-cut", next.moment === 1);
      if (next.moment === 1) head.jump(animate ? 0 : drawn(p));
    }
    if (next.moment === 1) head.to(drawn(p));
    play(next, p, animate);
    frameIt(animate && was?.moment !== next.moment);
    ahead(to);
  }

  /** Where the TV stands behind its window. A phone's comes close to what the moment is about at once; a larger one shows
      the whole TV first (`first`, or still dark), so that one sees what has changed, and then comes close if it has to. */
  function frameIt(first) {
    const shown = BEATS[beat];
    const isCut = shown.moment === 1;
    const box = boxOf(shown.chip ? { ...shown, ...chipBoxes(chipOf(at.pane.host)) } : shown, at.pane, isCut);
    const whole = box && at.pane.w >= ROOMY && (first || !on);
    look(at.pane, whole ? null : box, isCut);
    shine(stage, shown.shine);
    if (whole && on) later(after("slow-spatial", 1.94), () => frameIt(false));
  }

  /** The TV goes where the evening is, as the app would. */
  function play({ tv: { screen, ...options }, says }, p, animate) {
    const is = tv.state;
    const how = { animate };
    told = "";
    if (screen === "following") {
      if (is.screen === "following") return tv.set({ focus: 0 }, how);
      tv.back(how); // into its own card; then the focus goes to the evening's first
      if (tv.state.focus !== 0) animate ? later(after("default-spatial", 0.92), () => tv.set({ focus: 0 })) : tv.set({ focus: 0 }, how);
      return;
    }
    if (options.raid) options = { ...options, raid: { ...options.raid, left: raidLeft(p) } };
    if (screen === "past") options = { ...options, position: positionAt(p) };
    let wait = after("slow-spatial", 1.6);
    for (const [name, [ms, until]] of Object.entries(LATER)) {
      const to = options[name];
      if (!animate || !to || to === until || (is[name] === to && is.channel === options.channel)) continue;
      options = { ...options, [name]: until };
      later(ms, () => tv.set({ [name]: to }));
      wait = Math.max(wait, ms + after("slow-spatial", 1.7));
    }
    if (is.screen === screen) tv.set(options, how);
    else tv.show(screen, options, how);
    if (says && animate) later(wait, () => tv.say(says));
  }

  /** What the scroll itself moves on the TV: the raid's countdown, the past broadcast. */
  function scrub(p) {
    const { moment, tv: shown } = BEATS[beat];
    if (moment === 1) {
      const to = drawn(p);
      if (head.target !== to) head.to(to);
    } else if (shown.raid) {
      const left = raidLeft(p);
      if (told !== left) tv.set({ raid: { ...shown.raid, left: (told = left) } });
    } else if (shown.screen === "past") {
      const to = positionAt(p);
      if (told !== to) tv.set({ position: (told = to) });
    }
  }

  /* ---------------------------------------------------------------- one frame */

  function paint(stamp) {
    frame = 0;
    const passed = Math.max(1, stamp - last.time);
    const speed = passed > 120 ? 0 : (y - last.y) / passed; // px a millisecond
    last = { y, time: stamp, speed };
    const p = clamp((y - at.top) / at.length);

    // The bar and the clock are the scroll itself, and one time. Before the scene stands still the bar comes up to its
    // first stop, and the TV, with the app's two beams on it, to its size: the app opens when most of it is there.
    const enter = clamp(1 + (y - at.top) / at.height);
    stage.style.scale = enter < 1 ? mix(0.94, 1, enter).toFixed(4) : "";
    if (on !== (enter > (on ? 0.55 : 0.74))) {
      stage.classList.toggle("is-on", (on = !on));
      app.to(on, last.time > 0 && beat >= 0 && p < begins[1]);
      if (on && beat === 0) frameIt(true);
    }
    const x = tenth((p > 0 ? barAt(p) : stopAt(0) * enter) * at.bar);
    thumb.style.transform = `translateX(${x}px)`;
    wave.draw(x - 15); // its round end, 3 px, stops 8 before the thumb, as the line starts 8 after it
    rest.style.clipPath = `inset(0 0 0 ${tenth(Math.min(x + 12, at.bar))}px round var(--md-sys-shape-corner-full))`;
    stops.forEach((stop, n) => stop.classList.toggle("is-passed", x > stopAt(n) * at.bar - 14));
    const text = clockAt(p, LANG);
    if (clock.textContent !== text) clock.textContent = text;

    // The rest goes on by itself, once the scroll has come to it: a little late on the way back, so that it never
    // flickers between two, and not at all where the scroll is only passing.
    const margin = (0.03 * at.height) / at.length;
    if (bound && Math.abs(y - bound.y) < 2) bound = null;
    if (bound) return;
    let to = Math.max(0, beat);
    while (to < BEATS.length - 1 && p >= begins[to + 1]) to++;
    while (to > 0 && p < begins[to] - margin) to--;
    if (beat < 0) go(to, p, false);
    else if (to !== beat) {
      const soon = clamp(p + (speed * 180) / at.length);
      const passing = speed > 0 ? to < BEATS.length - 1 && soon >= begins[to + 1] : speed < 0 && to > 0 && soon < begins[to] - margin;
      if (passing) schedule();
      else go(to, p, true);
    } else scrub(p);
  }
  const schedule = () => {
    if (!frame) frame = requestAnimationFrame(paint);
  };

  /* ---------------------------------------------------------------- the links, and the sizes */

  const placeOf = (i) => Math.ceil(at.top + scrollOf(i) * at.length) + (i ? 1 : 0);
  links.forEach((link, i) => listen(link, "click", (event) => {
    if (event.button || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return;
    event.preventDefault();
    bound = { i, y: placeOf(i) };
    const to = BEATS.findIndex((b) => b.moment === i);
    if (to !== beat) go(to, scrollOf(i), true);
    scrollTo({ top: bound.y, behavior: "smooth" });
    history.replaceState(null, "", link.hash); // what one copies, or reads in another language, opens here
    schedule();
  }));
  // The visitor's own hand takes over at once.
  const free = () => {
    if (!bound) return;
    bound = null;
    schedule();
  };
  for (const type of ["wheel", "touchstart", "keydown", "scrollend", "pointerdown"]) listen(window, type, free, { passive: true, capture: true });
  /** An address that ends in one of the moments opens there. */
  const arrive = () => {
    const i = links.findIndex((link) => link.hash === location.hash);
    if (i >= 0) scrollTo({ top: placeOf(i), behavior: "instant" });
  };
  listen(window, "hashchange", arrive);
  listen(window, "scroll", () => {
    if (!near || innerWidth !== at.wide) return; // turned: fit() is about to find the place again
    y = scrollY;
    schedule();
  }, { passive: true });
  const sight = new IntersectionObserver((entries) => {
    near = entries.at(-1).isIntersecting;
    y = scrollY;
    schedule(); // once more when it leaves, to end where the scroll went
  });
  sight.observe(el);
  // The note's width is its words': right once their font is there.
  document.fonts.ready.then(() => !stop.signal.aborted && BEATS[beat]?.chip && frameIt(false));

  /** Changes what CSS would move, without moving it. */
  const still = (change) => {
    el.classList.add("is-still");
    change();
    void el.offsetWidth;
    el.classList.remove("is-still");
  };

  return {
    tv,
    /** The moment on the TV while the scene fills the window, or -1. */
    get moment() {
      const p = (y - at.top) / at.length;
      return beat >= 0 && p >= 0 && p <= 1 ? BEATS[beat].moment : -1;
    },
    fit(arriving, kept) {
      const was = { ...at };
      at.pane = { ...pane(stage), beside: lanesBox.offsetWidth / stage.offsetWidth };
      app.fit(at.pane);
      at.top = el.getBoundingClientRect().top + scrollY;
      at.height = box.offsetHeight;
      at.length = Math.max(1, el.offsetHeight - at.height);
      at.bar = track.clientWidth;
      at.wide = innerWidth;
      lines.fit();
      lines.draw(head.value);
      const { host, ...sizes } = at.pane;
      at.key = [at.top, at.height, at.length, at.bar, at.wide, ...Object.values(sizes)].join();
      if (at.key === was.key) return; // a phone's bar came or went: nothing here has changed
      wave.fit(at.bar, track.clientHeight);
      stage.style.setProperty("--evening-beside", at.pane.beside.toFixed(4));
      if (arriving) arrive();
      else if (kept >= 0) scrollTo({ top: placeOf(kept), behavior: "instant" });
      else if (was.length && (was.length !== at.length || was.top !== at.top)) {
        // The phone was turned, or what comes before has grown: the evening stays at the time it was.
        const p = (y - was.top) / was.length;
        if (bound) bound.y = placeOf(bound.i);
        if (bound || (p >= 0 && p <= 1)) scrollTo({ top: bound ? bound.y : at.top + p * at.length, behavior: "instant" });
      }
      y = scrollY;
      cancelAnimationFrame(frame);
      still(() => {
        if (beat >= 0) frameIt(false);
        paint(performance.now());
      });
      if (!el.classList.contains("is-ready")) {
        // evening.css keeps the scene unseen until its time is right.
        const { opacity } = getComputedStyle(box);
        el.classList.add("is-ready");
        if (opacity < 1) box.animate({ opacity: [opacity, 1] }, spring("slow-effects"));
      }
    },
    destroy() {
      stop.abort();
      sight.disconnect();
      cancelAnimationFrame(frame);
      timers.forEach(clearTimeout);
      head.jump(head.value);
      dark();
      app.remove();
      tv.destroy();
      stage.classList.remove("is-cut", "is-on");
      stage.style.scale = "";
      stage.querySelector(".evening-tv").style.transform = "";
      moments.forEach((moment, i) => (moment.classList.remove("is-done"), moment.classList.toggle("is-now", !i)));
    },
  };
}
