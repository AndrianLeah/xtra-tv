// "And for the TV.": the six living pieces, and Install's numbered shapes.
import { Clock, listen, once } from "../shared/kit.js";
import { reduced } from "../shared/motion.js";
import * as scenes from "./scenes.js";
import { mountInstall } from "./install.js";

/** The pieces of a row that come into view together play one after the other, this far apart, ms. */
const APART = 420;

function wire(item, build, queue) {
  const stage = item.querySelector(".pieces-stage");
  const clock = new Clock();
  const scene = build(item.querySelector(".pieces-scene"), clock);
  let played = reduced();
  let waiting = 0;
  if (!played) scene.wait();

  const play = (how) => {
    clearTimeout(waiting);
    waiting = 0;
    // Its first motion is always the whole one, whoever starts it.
    const first = !played;
    played = true;
    stage.classList.add("is-lit");
    if (first && reduced()) return scene.rest();
    if (how === "point" && !first && scene.busy()) return;
    scene.play(first ? "view" : how);
  };
  const spy = new IntersectionObserver((entries) => {
    const { isIntersecting, intersectionRatio } = entries[entries.length - 1];
    if (!isIntersecting) {
      clearTimeout(waiting);
      waiting = 0;
      stage.classList.remove("is-lit");
      if (!played) return;
      clock.clear();
      (scene.halt ?? scene.rest)();
    } else if (intersectionRatio >= 0.6 && !played && !waiting) waiting = setTimeout(() => play("view"), queue());
    else if (intersectionRatio >= 0.6 && played) stage.classList.add("is-lit");
  }, { threshold: [0, 0.6] });
  spy.observe(stage);

  // The pointer starts it only by moving: a piece that the scroll brings under it has not been pointed at.
  let over = false;
  const undo = [
    listen(stage, "pointermove", (event) => {
      if (event.pointerType === "touch" || over) return;
      over = true;
      play("point");
    }),
    listen(stage, "pointerleave", (event) => {
      if (event.pointerType === "touch") return;
      over = false;
      scene.leave?.();
    }),
    listen(stage, "focusin", (event) => {
      if (event.target.matches(":focus-visible") && !stage.contains(event.relatedTarget)) play("point");
    }),
    listen(stage, "focusout", (event) => !stage.contains(event.relatedTarget) && scene.leave?.()),
    listen(matchMedia("(prefers-reduced-motion: reduce)"), "change", () => {
      if (!reduced()) return;
      played = true;
      clearTimeout(waiting);
      clock.clear();
      scene.rest();
    }),
  ];
  const again = stage.querySelector(".pieces-again");
  if (again) undo.push(listen(again, "click", () => play("press")));
  return () => {
    spy.disconnect();
    clearTimeout(waiting);
    clock.clear();
    scene.rest();
    scene.destroy();
    for (const off of undo) off();
  };
}

/** "And for the TV.": the six living pieces. */
function mountPieces(root = document) {
  const section = root.querySelector(".pieces");
  if (!section) return { destroy() {} };
  return once("pieces", section, () => {
    // The page writes the scenes' controls inert: without this script they would take the focus and do nothing.
    const controls = [...section.querySelectorAll("[inert]")];
    for (const el of controls) el.inert = false;
    let next = 0;
    const queue = () => {
      const now = performance.now();
      const at = Math.max(now, next);
      next = at + APART;
      return at - now;
    };
    return [
      ...[...section.querySelectorAll("[data-piece]")].map((item) => wire(item, scenes[item.dataset.piece], queue)),
      () => controls.forEach((el) => { el.inert = true; }),
    ];
  });
}

export function mount(root = document) {
  const parts = [mountPieces(root), mountInstall(root)];
  return { destroy: () => parts.forEach((part) => part.destroy()) };
}
