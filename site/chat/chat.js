// "The chat, your way.": the app's own screen, four places for its chat, and two of its settings.
// The words, the tabs and the controls are in the page; this puts the TV above them and lets them change it.
import { createTv, TEXT_SIZES } from "../tv/tv.js";
import { lightUp } from "../shared/light-up.js";
import { SpringValue, reduced } from "../shared/motion.js";
import { PLACES, marked, shown, stepped } from "./choices.js";

/** A stream with bright lines across both its sides: they go on, dimmer, under a chat one sees through. */
const CHANNEL = "driftwave";
/** The smallest a chat's text may be here when the page opens, px. */
const LEGIBLE = 11;
/** Where the window is close to the chat it stands back for this long, with the whole TV in it, so that one sees where the
    chat has gone; and how long after it starts to the chat goes, ms. */
const BACK = { stay: 1500, goes: 240 };
const mounted = new WeakMap();

export function mount(root = document) {
  const el = root.matches?.(".chatway") ? root : root.querySelector(".chatway");
  if (!el) return { destroy() {} };
  if (!mounted.has(el)) mounted.set(el, start(el));
  return mounted.get(el);
}

function start(el) {
  const host = el.querySelector(".chatway-tv");
  const panel = el.querySelector(".chatway-panel");
  const lit = el.querySelector(".chatway-lit");
  const says = el.querySelector(".chatway-says");
  const tabs = el.querySelector(".chatway-tabs");
  const groups = [...el.querySelectorAll(".chatway-group")];
  const stop = new AbortController();
  const chosen = { place: PLACES[0], side: "right", size: 1 };

  // Where the window is narrower than the TV it stands at the chat's end, and goes along when the chat changes side.
  // `back` is how far it stands back from there: at 1 the whole TV is in its middle.
  let whole = { scale: 1, y: 0 };
  const place = () => {
    const k = 1 + (whole.scale - 1) * back.value;
    host.style.transform = `translate(calc((100cqw - 100% * ${k.toFixed(4)}) * ${pan.value.toFixed(4)}), ${(whole.y * back.value).toFixed(2)}px) scale(${k.toFixed(4)})`;
  };
  const pan = new SpringValue(1, place);
  const back = new SpringValue(0, place);
  place();

  let closer = 0;
  /** Stands back, then comes close again. False where there is nothing to stand back from, or nothing is to move. */
  function standBack({ animate = true } = {}) {
    const { clientWidth, clientHeight } = host.parentElement;
    const scale = clientWidth / host.offsetWidth;
    if (scale > 0.99 || reduced()) return false;
    whole = { scale, y: ((clientWidth * 9) / 16 - clientHeight) / 2 };
    clearTimeout(closer);
    if (!animate) back.jump(1);
    else {
      back.to(1);
      closer = setTimeout(() => back.to(0), BACK.stay);
    }
    return true;
  }

  /** The TV, made when it is first needed: until the section is near, nothing of it is built or fetched. */
  let tv = null;
  const screen = () => {
    if (!tv) {
      tv = createTv(host, { ...shown(chosen), channel: CHANNEL, heart: true });
      lit.style.setProperty("--tv-light", tv.light);
    }
    return tv;
  };

  let talk = 0;
  const say = (n, wait) => {
    clearTimeout(talk);
    talk = setTimeout(() => screen().say(n), wait);
  };

  /** Marks what is chosen, and tells it. */
  function mark() {
    for (const [row, value, attribute] of [[tabs, chosen.place, "aria-selected"], ...groups.map((g) => [g, String(chosen[g.dataset.set]), "aria-checked"])]) {
      const buttons = [...row.children];
      marked(buttons.map((button) => button.value), value).forEach(({ on, tabIndex }, i) => {
        buttons[i].setAttribute(attribute, String(on));
        buttons[i].tabIndex = tabIndex;
      });
    }
    panel.setAttribute("aria-labelledby", `chat-tab-${chosen.place}`);
    el.classList.toggle("is-left", chosen.side === "left");
    // In the page's own words: the chosen tab's, then each group's name and choice.
    const told = groups.map((group) => {
      const choice = group.querySelector('[aria-checked="true"]');
      return `${document.getElementById(group.getAttribute("aria-labelledby")).textContent}: ${choice.ariaLabel ?? choice.textContent}`;
    });
    says.textContent = `${[tabs.querySelector('[aria-selected="true"]').textContent.trim(), ...told].join(". ")}.`.replaceAll("\u00AD", "");
  }

  let goes = 0;
  function choose(name, value) {
    if (chosen[name] === value) return;
    screen();
    chosen[name] = value;
    mark();
    clearTimeout(goes);
    if (name !== "size" && standBack()) {
      goes = setTimeout(change, BACK.goes);
      return say(2, BACK.stay + 500);
    }
    change();
    say(2, 520);
  }
  /** The TV goes where the choices say. */
  function change() {
    const { screen: shows, chat, button } = shown(chosen);
    if (tv.state.screen === shows) tv.set({ chat });
    else tv.show(shows, { chat, button, channel: CHANNEL });
    const side = chosen.side === "right" ? 1 : 0;
    if (reduced()) pan.jump(side);
    else pan.to(side);
  }

  const pick = (button) => {
    const row = button.parentElement;
    if (row === tabs) choose("place", button.value);
    else choose(row.dataset.set, row.dataset.set === "size" ? +button.value : button.value);
  };
  const listen = (target, type, run) => target.addEventListener(type, run, { signal: stop.signal });
  for (const row of [tabs, ...groups]) {
    listen(row, "click", (event) => {
      const button = event.target.closest("button");
      if (button) pick(button);
    });
    listen(row, "keydown", (event) => {
      const all = [...row.children];
      const to = all[stepped(event.key, all.indexOf(event.target.closest("button")), all.length - 1, row !== tabs)];
      if (!to || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return;
      event.preventDefault();
      event.stopPropagation();
      to.focus();
      pick(to);
    });
  }

  /** Making the TV takes longer than a frame: it waits for the page to stand still, or until the section is about to come. */
  function atRest() {
    if (tv || stop.signal.aborted) return;
    const { top, bottom } = host.getBoundingClientRect();
    if (top < 1.25 * innerHeight && bottom > -0.25 * innerHeight) return void screen();
    if (!window.requestIdleCallback) return void setTimeout(atRest, 200);
    requestIdleCallback((idle) => (idle.timeRemaining() > 20 ? !stop.signal.aborted && screen() : requestAnimationFrame(atRest)));
  }

  // The first look, wherever the page is: how large the TV is says how large its text has to be.
  let sized = false;
  const near = new IntersectionObserver((entries) => {
    const { boundingClientRect: box, isIntersecting } = entries.at(-1);
    if (!sized && !tv) {
      const size = TEXT_SIZES.findIndex((px, i) => i && (px * box.width) / 1920 >= LEGIBLE);
      chosen.size = size < 0 ? 2 : Math.min(size, 2);
      mark();
      standBack({ animate: false }); // it comes close once one looks at it
    }
    sized = true;
    if (!isIntersecting) return;
    near.disconnect();
    if (box.top < innerHeight && box.bottom > 0) screen();
    else atRest();
  }, { rootMargin: "150% 0px" });
  near.observe(host);

  // The chat goes on a little when it is first looked at.
  const sight = new IntersectionObserver((entries) => {
    if (!entries.at(-1).isIntersecting) return;
    sight.disconnect();
    say(4, standBack() ? BACK.stay + 500 : 300);
  }, { threshold: 0.6 });
  sight.observe(panel);

  mark();
  says.setAttribute("role", "status"); // from now on what changes is told
  const comesOn = lightUp(lit);
  el.classList.add("is-ready");
  return {
    get tv() {
      return screen();
    },
    destroy() {
      stop.abort();
      near.disconnect();
      sight.disconnect();
      for (const timer of [talk, goes, closer]) clearTimeout(timer);
      pan.jump(1);
      back.jump(0);
      comesOn?.destroy?.();
      tv?.destroy();
      host.style.transform = "";
      says.removeAttribute("role");
      el.classList.remove("is-ready", "is-left");
      mounted.delete(el);
    },
  };
}
