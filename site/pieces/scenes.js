// The six pieces of "And for the TV.": each says its feature by moving. A scene has
//   wait()       how it stands before it has been seen,
//   play(how)    its motion, `how` "view" (it came into the window), "point" (hover, focus) or "press" (click, tap, key),
//   rest()       how the page draws it, at once,
//   halt()       out of the window: what goes on stops (without one, rest()),
//   busy()       whether it is playing: pointing at it again then changes nothing.
// Lengths are px of a 421 wide drawing; pieces.css turns them into the cell's with --p.
import { createHeart } from "../shared/heart.js";
import { listen, loop, shapeAt, wave } from "../shared/kit.js";
import { Spring, reduced } from "../shared/motion.js";
import { clamp, group, mix } from "../shared/numbers.js";
import { LANG } from "../shared/words.js";

const all = (root, selector) => [...root.querySelectorAll(selector)];

// ------------------------------------------------------------------ Follow with a heart
export function heart(el) {
  const button = el.querySelector(".pieces-heart-button");
  const drawn = createHeart(button);
  const followed = () => button.getAttribute("aria-pressed") === "true";
  const undo = [
    listen(button, "click", () => {
      drawn.set(!followed(), { press: true });
      // Just left, it is the plain grey circle: it lights up again when it is pointed at again.
      button.classList.toggle("pieces-heart-left", !followed());
    }),
    listen(button, "pointerleave blur", () => button.classList.remove("pieces-heart-left")),
  ];
  return {
    wait: () => drawn.set(false, { animate: false }),
    play(how) {
      if (how === "view") drawn.set(true, { press: true });
      // Pointing at a heart that is already red shows its burst again; at a grey one, only the button's light.
      else if (how === "point" && followed()) drawn.burst();
    },
    rest: () => drawn.set(true, { animate: false }),
    halt() {},
    busy: drawn.busy,
    destroy() { undo.forEach((off) => off()); },
  };
}

// ------------------------------------------------------------------ At your pace
const BAR = { width: 421, y: 26, amp: 8, half: 30, gap: 10, after: 12 };
/** px a second at 1×. */
const PACE = 30;
const GROUP = { at: [0, 103, 206, 309], rest: 96, wide: 112, gap: 4, height: 64, inner: 16, tight: 8, grow: 8 };

export function pace(el, clock) {
  const played = el.querySelector(".pieces-bar-played");
  const left = el.querySelector(".pieces-bar-left");
  const thumb = el.querySelector(".pieces-bar-thumb");
  const buttons = all(el, ".pieces-speed");
  // As the app writes them (PlayerPanels.kt, speedLabel): 1,25× in Italian and German.
  for (const button of buttons) button.firstElementChild.textContent = `${(+button.value).toLocaleString(LANG)}×`;
  const REST = 250;
  let done = REST;
  const drawBar = () => {
    played.setAttribute("d", wave(4, Math.max(4, done - BAR.gap), BAR));
    left.setAttribute("d", `M${Math.min(done + BAR.after + 3, BAR.width - 3).toFixed(1)} ${BAR.y}H${BAR.width - 3}`);
    thumb.setAttribute("transform", `translate(${done.toFixed(2)} 0)`);
  };
  // Back to where it started when there is no more bar to play.
  const back = new Spring(REST, (v) => { done = v; drawBar(); }, "default-spatial");
  const rate = new Spring(0, () => {}, "slow-effects");
  let stop = () => {};
  let running = false;
  const run = (ms) => {
    clock.clear();
    if (reduced()) return;
    if (done + (PACE * speed() * ms) / 1000 > BAR.width - 40) back.to(110);
    rate.to(PACE * speed());
    clock.after(ms, () => rate.to(0));
    if (running) return;
    running = true;
    stop = loop((dt) => {
      if (back.moving) return true;
      back.value = back.target = done = Math.min(BAR.width - 30, done + rate.value * dt);
      drawBar();
      running = rate.moving || rate.target > 0;
      return running;
    });
  };

  // The group: the chosen one is light, round and wider; the pressed one grows and its neighbours give it the room.
  let chosen = 2;
  const speed = () => +buttons[chosen].value;
  /** Where each button starts and how wide it is, when `lit` of it is chosen and `press` of it is pressed. */
  const placed = (lit, press) =>
    group(lit.map((v) => mix(GROUP.rest, GROUP.wide, v)), press, GROUP).map(({ x, width }, i) => {
      const inner = mix(mix(GROUP.inner, GROUP.tight, press[i]), GROUP.height / 2, clamp(lit[i]));
      return { from: x - GROUP.at[i], to: GROUP.at[1] - (x - GROUP.at[i]) - width, start: i === 0 ? GROUP.height / 2 : inner, end: i === 3 ? GROUP.height / 2 : inner };
    });
  const write = (places, prefix) => places.forEach((place, i) => {
    for (const name of Object.keys(place)) buttons[i].style.setProperty(prefix + name, place[name].toFixed(2));
  });
  const drawGroup = () => write(placed(on.map((s) => s.value), down.map((s) => s.value)), "--");
  const on = buttons.map((_, i) => new Spring(i === chosen ? 1 : 0, () => drawGroup(), "fast-spatial"));
  const down = buttons.map(() => new Spring(0, () => drawGroup(), "fast-spatial"));
  const choose = (i, jump) => {
    chosen = i;
    buttons.forEach((button, n) => {
      button.setAttribute("aria-pressed", String(n === i));
      jump ? on[n].jump(+(n === i)) : on[n].to(+(n === i));
    });
    // The focus ring is drawn once, around where the button is going.
    write(placed(on.map((s) => s.target), [0, 0, 0, 0]), "--ring-");
    if (rate.target > 0) rate.to(PACE * speed());
  };
  drawBar();
  choose(chosen, true);
  const letGo = () => down.forEach((s) => s.target && s.to(0));
  const undo = buttons.flatMap((button, i) => [
    listen(button, "click", () => { choose(i); run(3600); }),
    listen(button, "pointerdown", (event) => event.button === 0 && down[i].to(1)),
    listen(button, "keydown", (event) => (event.key === "Enter" || event.key === " ") && !event.repeat && down[i].to(1)),
    listen(button, "keyup blur pointerleave", letGo),
  ]);
  undo.push(listen(window, "pointerup pointercancel", letGo));
  return {
    wait() { choose(0, true); back.jump(94); },
    play(how) {
      if (how === "press") return;
      run(how === "view" ? 3900 : 3000);
      if (how === "view") clock.after(1000, () => chosen === 0 && choose(2));
    },
    rest() { stop(); running = false; rate.jump(0); choose(2, true); back.jump(REST); },
    /** Out of the window: what the visitor chose stays, nothing goes on. */
    halt() { stop(); running = false; rate.jump(0); },
    busy: () => running,
    destroy() { stop(); undo.forEach((off) => off()); },
  };
}

// ------------------------------------------------------------------ Up to five people
/** Each person's shape as one of the others and as the chosen one. */
const PEOPLE = [["cookie4", "cookie9"], ["clover4", "clover8"], ["cookie7", "sunny"], ["cookie9", "softburst"], ["sunny", "cookie12"]];
const THREE = { chosen: 148, other: 124, gap: 12 };
const FIVE = { chosen: 105, other: 70, gap: 9 };

export function people(el, clock) {
  const buttons = all(el, ".pieces-person");
  let five = false;
  let chosen = 0;
  const places = () => {
    const { chosen: big, other, gap } = five ? FIVE : THREE;
    let x = 0;
    return buttons.map((_, i) => {
      const here = five || i < 3;
      const size = i === chosen ? big : other;
      // Those who haven't come yet wait past the last one, at the row's end.
      const place = here ? { x: x + size / 2, size, from: x, to: x + size } : { x: 421, size: 0, from: 999, to: 999 };
      if (here) x += size + gap;
      return place;
    });
  };
  const springs = buttons.map((button, i) => {
    const path = button.querySelector("path");
    const draw = () => {
      const { x, size, own } = springs[i];
      button.style.transform = `translateX(calc(${(x.value - 74).toFixed(2)} * var(--p))) scale(${Math.max(0, size.value / 148).toFixed(4)})`;
      path.setAttribute("d", shapeAt(PEOPLE[i], own.value));
    };
    return { x: new Spring(0, draw), size: new Spring(0, draw), own: new Spring(0, draw) };
  });
  const go = (jump) => {
    places().forEach((place, i) => {
      const { x, size, own } = springs[i];
      const move = (s, v) => (jump ? s.jump(v) : s.to(v));
      move(x, place.x);
      move(size, place.size);
      move(own, +(i === chosen));
      buttons[i].setAttribute("aria-pressed", String(i === chosen));
      buttons[i].classList.toggle("pieces-gone", !place.size);
    });
    // The light is theirs.
    el.style.setProperty("--pieces-light", `var(--xtra-color-people-${chosen})`);
    el.style.setProperty("--at", places()[chosen].x.toFixed(1));
  };
  const join = (value) => {
    if (five === value) return;
    five = value;
    if (!five && chosen > 2) chosen = 0;
    go();
  };
  const choose = (i) => {
    if (i === chosen) return;
    chosen = i;
    go();
  };
  // Who the pointer is on is read from where they are going, not from where they pass on their way.
  let pointer = null;
  const under = () => {
    if (pointer === null || !five) return;
    const box = el.getBoundingClientRect();
    const x = ((pointer - box.left) / box.width) * 421;
    const i = places().findIndex((place) => x >= place.from && x <= place.to);
    if (i >= 0) choose(i);
  };
  const undo = [
    listen(el, "pointermove", (event) => {
      if (event.pointerType === "touch") return;
      pointer = event.clientX;
      under();
    }),
    ...buttons.flatMap((button, i) => [
      listen(button, "click", () => { clock.clear(); join(true); choose(i); }),
      listen(button, "focus", () => button.matches(":focus-visible") && (clock.clear(), join(true), choose(i))),
    ]),
  ];
  go(true);
  return {
    wait() {},
    play(how) {
      clock.clear();
      if (how !== "view") {
        join(true);
        return under();
      }
      // The choice goes from one to the other and back, as with the remote.
      [1, 2, 1, 0].forEach((i, n) => clock.after(260 + n * 560, () => choose(i)));
    },
    /** The pointer or the focus has gone: after a moment the two leave again. */
    leave() { pointer = null; clock.clear(); clock.after(900, () => join(false)); },
    rest() { five = false; chosen = 0; go(true); },
    halt() { clock.clear(); if (five) { five = false; chosen = Math.min(chosen, 2); go(true); } },
    busy: () => false,
    destroy() { undo.forEach((off) => off()); },
  };
}

// ------------------------------------------------------------------ Sign in with your phone
const CODES = ["HXYFNDSC", "KRWTBMGL", "PVZQJHDN", "TNCGXWFR", "BDLKSYMV"];

export function phone(el, clock) {
  const boxes = all(el, ".pieces-code-box").map((box) => {
    const [came, going] = box.querySelectorAll("span");
    const roll = new Spring(1, (v) => {
      came.style.transform = `translateY(${((v - 1) * 100).toFixed(1)}%)`;
      going.style.transform = `translateY(${(v * 100).toFixed(1)}%)`;
      if (v === 1) going.textContent = "";
    }, "default-spatial");
    return { came, going, roll };
  });
  const check = el.querySelector(".pieces-done");
  const checkPath = check.querySelector("path");
  const done = new Spring(1, (v) => {
    checkPath.setAttribute("d", shapeAt(["circle", "cookie7"], v));
    check.style.transform = `scale(${Math.max(0, v).toFixed(3)})`;
    check.firstElementChild.style.transform = `rotate(${((v - 1) * 120).toFixed(1)}deg)`;
  }, "fast-spatial");
  let code = 0;
  let playing = false;
  const enter = (text) => {
    playing = true;
    done.to(0);
    boxes.forEach(({ came, going, roll }, i) => clock.after(60 + i * 75 + (i > 3 ? 90 : 0), () => {
      going.textContent = came.textContent;
      came.textContent = text[i];
      roll.jump(0);
      roll.to(1);
    }));
    clock.after(1350, () => { done.to(1); playing = false; });
  };
  return {
    wait() { boxes.forEach(({ came, roll }) => { came.textContent = ""; roll.jump(1); }); done.jump(0); },
    play(how) {
      if (reduced()) return;
      clock.clear();
      if (how !== "view") code = (code + 1) % CODES.length;
      enter(CODES[code]);
    },
    rest() { playing = false; boxes.forEach(({ came, roll }, i) => { came.textContent = CODES[code][i]; roll.jump(1); }); done.jump(1); },
    busy: () => playing,
    destroy() {},
  };
}

// ------------------------------------------------------------------ Speaks 15 languages
const LINE = 72;
/** ms from one language to the next: all of them in one turn of the wheel, slower and slower. */
const TURN = [60, 60, 60, 65, 70, 75, 85, 95, 110, 130, 160, 200, 250, 310, 380];

export function languages(el, clock) {
  const words = all(el, "li");
  const count = words.length;
  const page = document.documentElement.lang.toLowerCase();
  const own = Math.max(0, words.findIndex(({ lang }) => lang.toLowerCase() === page || lang.toLowerCase().split("-")[0] === page.split("-")[0]));
  let fits = words.map(() => 1);
  const at = new Spring(own, (v) => {
    words.forEach((word, i) => {
      const away = ((((i - v + count / 2) % count) + count) % count) - count / 2;
      const far = Math.abs(away);
      // One line lit, its two neighbours dim, the next ones gone.
      const seen = far <= 1 ? mix(1, DIM, far) : clamp(mix(DIM, 0, (far - 1) / 0.6));
      word.style.transform = `translateY(calc(${(away * LINE).toFixed(1)} * var(--p))) scale(${fits[i].toFixed(3)})`;
      word.style.opacity = seen.toFixed(3);
      word.style.visibility = seen ? "" : "hidden";
    });
  }, "default-spatial");
  const fit = () => {
    const room = el.clientWidth;
    if (!room) return;
    fits = words.map((word) => Math.min(1, room / word.offsetWidth));
    at.onChange(at.value);
  };
  const resized = new ResizeObserver(fit);
  resized.observe(el);
  document.fonts?.ready.then(fit);
  fit();
  let playing = false;
  return {
    wait() { at.jump(own - FEW); },
    play() {
      if (reduced()) return;
      clock.clear();
      playing = true;
      // Up to the page's language: a few steps the first time, all fifteen when it is already there.
      const from = Math.round(at.target);
      const steps = TURN.slice(-((((own - from) % count) + count) % count || count));
      let ms = 0;
      steps.forEach((step, i) => {
        clock.after(ms, () => at.to(from + i + 1));
        ms += step;
      });
      clock.after(ms, () => { playing = false; });
    },
    rest() { playing = false; at.jump(own); },
    busy: () => playing,
    destroy() { resized.disconnect(); },
  };
}
const FEW = 7;
const DIM = 0.46; // the drawing's .28 is under 4.5:1 on black

// ------------------------------------------------------------------ Updates itself
// As the app does (feature/update): it looks for a new version, the shape turning from one into the next as Material's
// loading indicator, then the new one is there with what changed and the button that updates.
const LOOKING = ["cookie12", "softburst", "cookie9", "sunny", "cookie12"];
const LOOK = { step: 420, turn: 90 };

export function update(el, clock) {
  const shape = el.querySelector(".pieces-update-shape");
  const path = shape.querySelector("path");
  const digits = el.querySelector(".pieces-digit-strip");
  const lines = all(el, ".pieces-news-line");
  const button = el.querySelector(".pieces-news-update");
  const last = LOOKING.length - 1;
  const kind = new Spring(last, (v) => path.setAttribute("d", shapeAt(LOOKING, v)), "default-spatial");
  const turn = new Spring(0, (v) => { shape.style.transform = `rotate(${v.toFixed(1)}deg)`; }, "default-spatial");
  const version = new Spring(1, (v) => { digits.style.transform = `translateY(${(-50 * v).toFixed(2)}%)`; }, "default-spatial");
  const news = lines.map((line) => new Spring(1, (v) => { line.style.clipPath = `inset(0 ${(100 * (1 - clamp(v))).toFixed(2)}% 0 0 round 999px)`; }, "default-spatial"));
  const offer = new Spring(1, (v) => {
    button.style.transform = `scale(${mix(0.4, 1, v).toFixed(4)})`;
    button.style.opacity = clamp(v * 1.6).toFixed(3);
  }, "fast-spatial");
  let playing = false;
  const old = (jump) => {
    const move = (s, v) => (jump ? s.jump(v) : s.to(v));
    move(version, 0);
    move(offer, 0);
    news.forEach((s) => move(s, 0));
  };
  const fresh = (jump) => {
    const move = (s, v) => (jump ? s.jump(v) : s.to(v));
    move(version, 1);
    news.forEach((s, i) => (jump ? s.jump(1) : clock.after(60 + i * 70, () => s.to(1))));
    jump ? offer.jump(1) : clock.after(330, () => offer.to(1));
  };
  return {
    wait() { old(true); kind.jump(0); },
    play() {
      if (reduced()) return;
      clock.clear();
      playing = true;
      old();
      if (kind.value >= last - 0.01) kind.jump(0);
      for (let i = 1; i <= last; i++) clock.after(120 + (i - 1) * LOOK.step, () => { kind.to(i); turn.to(turn.target + LOOK.turn); });
      clock.after(120 + last * LOOK.step, () => fresh());
      clock.after(120 + last * LOOK.step + 700, () => { playing = false; });
    },
    rest() { playing = false; turn.jump(0); kind.jump(last); fresh(true); },
    busy: () => playing,
    destroy() {},
  };
}
