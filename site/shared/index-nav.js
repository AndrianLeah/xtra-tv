// The index: its marker is one shape that rolls on a spring from the old section's name to the new one's and turns from
// the one's shape into the other's. It also says which section is current, and keeps the narrow button away
// while the hero shows and from a Download button.
import { drawFace, listen, once, shapeAt } from "./kit.js";
import { clamp, mix } from "./numbers.js";
import { Spring, spring } from "./motion.js";

const WIDE = "(min-width: 1320px)";
/** The room the marker takes beside a name, px: its size and the space style.css leaves around it. */
const ROOM_WIDE = 20;
const ROOM_NARROW = 34;
/** How far a shape has rolled when it gets to each section, in degrees: always a turn that leaves it upright. */
const ROLL = { cookie12: 30, cookie7: 360 / 7, sunny: 45, cookie9: 40, softburst: 36, clover4: 90, clover8: 45, cookie4: 90 };
const STEP = 110;

const rectOf = (el) => {
  const { left, top, width, height } = el.getBoundingClientRect();
  return { x: left, y: top, w: width, h: height };
};
/** Whether two boxes share area; edges that only touch don't count. The button steps aside from what it would sit on. */
export const overlaps = (a, b) => a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h;

/** Whether a click on a link goes to it here, not in another tab or window. */
export const jumps = ({ button, ctrlKey, metaKey, shiftKey, altKey }) => button === 0 && !(ctrlKey || metaKey || shiftKey || altKey);

/** Gives the keyboard's focus to the section a jump goes to, so that Tab goes on from there; it keeps it until it leaves. */
export function leaveFocusAt(section) {
  if (!section) return;
  if (!section.hasAttribute("tabindex")) {
    section.tabIndex = -1;
    section.addEventListener("blur", () => section.removeAttribute("tabindex"), { once: true });
  }
  section.focus({ preventScroll: true });
}

export function mountIndex(root = document) {
  const nav = root.querySelector("nav.index");
  if (!nav) return { destroy() {} };
  return once("index", nav, () => {
    const list = nav.querySelector(".index-list");
    const marker = nav.querySelector(".index-marker");
    const path = marker.querySelector("path");
    const pill = nav.querySelector(".index-marker-pill");
    const button = nav.querySelector(".index-button");
    const now = button.querySelector(".index-now");
    const nowShape = button.querySelector(".shape");
    const nowPath = nowShape.querySelector("path");
    const links = [...list.querySelectorAll("a[data-shape]")]; // the sections': the languages' has no shape, never current
    const names = links.map((link) => link.dataset.shape);
    const wide = matchMedia(WIDE);
    // Wide, the index is over the hero's top bar, where the page has it. Narrow, it floats over the page's end and is
    // gone while the hero shows: there Tab would never meet it, so it comes after the sections instead.
    const home = document.createComment("the index, on a wide window");
    nav.before(home);
    const main = document.querySelector("main");
    const settle = () => (wide.matches || !main ? home : main).after(nav);
    settle();
    nav.classList.add("is-ready");
    const rolls = names.map((name, i) => {
      const turn = ROLL[name] ?? 360;
      return Math.round((i * STEP) / turn) * turn;
    });

    // ---- the marker: where it is along the line through the names, and how much of it is there
    let stops = []; // for each link: its box in the list, the marker's middle beside it, how far along the line that is
    let current = -1;
    const draw = () => {
      if (!stops.length) return;
      const u = placeAt(along.value);
      const here = open.value;
      const i = clamp(Math.floor(u), 0, stops.length - 2);
      const t = u - i;
      const d = shapeAt(names, u);
      const roll = mix(rolls[i], rolls[i + 1], t);
      path.setAttribute("d", d);
      nowPath.setAttribute("d", d);
      nowShape.style.transform = `translateX(${late.value.toFixed(2)}px) rotate(${roll.toFixed(1)}deg)`;
      if (!list.offsetParent && !wide.matches) return;
      const x = mix(stops[i].x, stops[i + 1].x, t);
      const y = mix(stops[i].y, stops[i + 1].y, t);
      marker.style.transform = `translate(${x.toFixed(2)}px, ${y.toFixed(2)}px) rotate(${roll.toFixed(1)}deg) scale(${clamp(here, 0, 1.2).toFixed(3)})`;
      if (wide.matches) {
        const half = (ROOM_WIDE / 2) * here;
        links.forEach((link, n) => {
          link.style.transform = `translateX(${(half * (1 - 2 * clamp(u - n))).toFixed(2)}px)`;
        });
        const left = mix(stops[i].left, stops[i + 1].left, t) - half;
        const right = mix(stops[i].right, stops[i + 1].right, t) + half;
        // The pill is cut out of a strip that reaches ROOM_WIDE past the list on both sides (style.css).
        const strip = ROOM_WIDE;
        pill.style.clipPath = `inset(${stops[i].top}px ${(list.clientWidth - right + strip).toFixed(2)}px ${stops[i].bottom}px ${(left + strip).toFixed(2)}px round 999px)`;
        pill.style.opacity = clamp(here).toFixed(3);
        drawFace(list, { w: list.offsetWidth, h: list.offsetHeight, grow: 2 * half, radius: list.offsetHeight / 2 });
      } else {
        links.forEach((link, n) => {
          link.style.transform = "";
          const { w, h } = stops[n];
          drawFace(link, { w, h, grow: ROOM_NARROW * here * clamp(1 - Math.abs(u - n)), radius: h / 2 });
        });
      }
    };
    const placeAt = (s) => {
      let i = 0;
      while (i < stops.length - 2 && s > stops[i + 1].s) i++;
      return i + (s - stops[i].s) / (stops[i + 1].s - stops[i].s || 1);
    };
    const along = new Spring(0, draw, "default-spatial");
    const open = new Spring(0, draw, "fast-spatial");
    const measure = () => {
      if (!list.offsetWidth) {
        // Closed, it has no places; the button's own shape still goes from one section's to the next.
        if (!stops.length) stops = links.map((_, i) => ({ left: 0, right: 0, top: 0, bottom: 0, w: 1, h: 1, x: 0, y: 0, s: i * 60 }));
        if (current >= 0) along.jump(stops[current].s);
        return;
      }
      let s = 0;
      stops = links.map((link) => {
        const left = link.offsetLeft;
        const top = link.offsetTop;
        const w = link.offsetWidth;
        const h = link.offsetHeight;
        const x = wide.matches ? left + 10 : left - 7;
        return { left, right: left + w, top, bottom: list.clientHeight - top - h, w, h, x, y: top + h / 2 };
      });
      stops.forEach((stop, i) => {
        if (i) s += Math.hypot(stop.x - stops[i - 1].x, stop.y - stops[i - 1].y);
        stop.s = s;
      });
      if (current >= 0) along.jump(stops[current].s);
      else draw();
    };

    // ---- the narrow button: the new name takes the old one's place, its right edge stays, its left one follows
    const late = new Spring(0, () => {
      const w = button.offsetWidth;
      if (w) drawFace(button, { w, h: button.offsetHeight, grow: -late.value, radius: corner.value });
      draw();
    }, "fast-spatial");
    const corner = new Spring(30, () => late.onChange(), "fast-spatial");
    const rename = (name) => {
      if (now.textContent === name) return;
      const before = button.offsetWidth - late.value;
      button.querySelector(".index-now-old")?.remove();
      const old = document.createElement("span");
      old.className = "index-now-old";
      old.setAttribute("aria-hidden", "true");
      old.textContent = now.textContent;
      now.textContent = name;
      if (!button.offsetWidth || away) return late.jump(0);
      now.before(old);
      now.getAnimations().forEach((a) => a.cancel());
      now.animate({ opacity: [0, 1] }, spring("slow-effects"));
      old.animate({ opacity: [1, 0] }, { ...spring("fast-effects"), fill: "forwards" }).finished.then(() => old.remove(), () => {});
      late.value = button.offsetWidth - before;
      late.to(0);
    };

    // ---- which section is current
    const sections = links.map((link) => document.getElementById(link.getAttribute("href").slice(1)));
    const mark = (i) => {
      if (i === current) return;
      const before = current;
      current = i;
      links.forEach((link, n) => (n === i ? link.setAttribute("aria-current", "true") : link.removeAttribute("aria-current")));
      if (i < 0) return open.to(0);
      if (stops.length) {
        // Out of sight it goes to its place at once; in sight it travels.
        if (before < 0 && open.value < 0.05) along.jump(stops[i].s);
        else along.to(stops[i].s);
      }
      open.to(1);
      rename(links[i].querySelector("span").textContent);
    };
    const LINE = 0.4; // of the window's height, from its top
    // The observer looks at a band a hundredth of the window high and speaks once: a slow scroll stops inside it, a little
    // under the line, so what it says counts; the line is for the sections it has left behind.
    const crossing = new Set();
    const spyNow = (entries = []) => {
      for (const { isIntersecting, target } of entries) isIntersecting ? crossing.add(target) : crossing.delete(target);
      const line = innerHeight * LINE;
      mark(sections.findLastIndex((section) => section && (crossing.has(section) || section.getBoundingClientRect().top <= line)));
    };
    const spy = new IntersectionObserver(spyNow, { rootMargin: `-${LINE * 100}% 0px -${99 - LINE * 100}% 0px` });
    for (const section of sections) if (section) spy.observe(section);

    // ---- the narrow button opens the list, waits for the hero to leave and steps aside from a Download button
    const isOpen = () => button.getAttribute("aria-expanded") === "true";
    const setOpen = (value) => {
      if (value === isOpen()) return;
      button.setAttribute("aria-expanded", String(value));
      corner.to(value ? 24 : 30);
      if (value) measure();
    };
    let away = true;
    const hero = document.getElementById("top");
    const heroDownload = hero?.querySelector("[data-download]");
    const downloads = [...document.querySelectorAll("#install [data-download]")];
    let heroVisible = !!hero;
    let frame = 0;
    const place = () => {
      frame = 0;
      if (wide.matches) return;
      const covered = heroVisible ? undefined : downloads.find((el) => overlaps(boxOfButton(), rectOf(el)));
      const hide = heroVisible || !!covered;
      if (hide === away) return;
      away = hide;
      const hadFocus = button.contains(document.activeElement);
      button.classList.toggle("is-away", hide);
      button.inert = hide;
      if (!hide) return;
      setOpen(false);
      if (hadFocus) (covered ?? heroDownload)?.focus({ preventScroll: true });
    };
    // Its box at rest, whatever its own motion makes of it now.
    const boxOfButton = () => {
      const { right, bottom } = nav.getBoundingClientRect();
      return { x: right - button.offsetWidth, y: bottom - button.offsetHeight, w: button.offsetWidth, h: button.offsetHeight };
    };
    const schedule = () => {
      if (!frame && !wide.matches) frame = requestAnimationFrame(place);
    };
    const heroSpy = new IntersectionObserver((entries) => {
      heroVisible = entries[entries.length - 1].isIntersecting;
      place();
      // A pixel in: a hero that only touches the window's edge, after a jump to the first section, is gone.
    }, { rootMargin: "-1px 0px" });
    button.classList.add("is-away");
    button.inert = true;
    if (hero) heroSpy.observe(hero);
    else place();

    const resized = new ResizeObserver(measure);
    resized.observe(list);
    measure();
    spyNow();

    return [
      listen(button, "click", () => setOpen(!isOpen())),
      listen(list, "click", (event) => {
        const link = event.target.closest("a");
        if (!link || !jumps(event)) return;
        setOpen(false);
        leaveFocusAt(document.getElementById(link.getAttribute("href").slice(1)));
      }),
      listen(document, "keydown", (event) => {
        if (event.key !== "Escape" || !isOpen()) return;
        setOpen(false);
        button.focus();
      }),
      // Going on elsewhere closes it, by pointer or by keyboard.
      listen(document, "pointerdown focusin", ({ target }) => {
        if (isOpen() && !nav.contains(target)) setOpen(false);
      }),
      listen(wide, "change", () => {
        setOpen(false);
        settle();
        for (const el of [list, ...links]) for (const name of ["--face-scale", "--face-radius"]) el.style.removeProperty(name);
        measure();
        place();
      }),
      listen(window, "scroll", schedule, { passive: true }),
      listen(window, "resize", schedule),
      () => {
        for (const watch of [spy, heroSpy, resized]) watch.disconnect();
        for (const spring of [along, open, late, corner]) spring.stop();
        cancelAnimationFrame(frame);
        home.replaceWith(nav);
        nav.classList.remove("is-ready");
      },
    ];
  });
}
