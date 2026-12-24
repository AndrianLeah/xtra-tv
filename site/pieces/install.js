// Install's three numbers: their shapes turn in one after the other as the steps come into view, from a dot to a cookie.
import { Clock, once, shapeAt } from "../shared/kit.js";
import { clamp } from "../shared/numbers.js";
import { Spring, reduced } from "../shared/motion.js";

const APART = 140; // ms between one number and the next

export function mountInstall(root = document) {
  const section = root.querySelector(".install");
  if (!section) return { destroy() {} };
  return once("install", section, () => {
    const clock = new Clock();
    const numbers = [...section.querySelectorAll(".fact-number")].map((el) => {
      const shape = el.querySelector(".shape");
      const path = shape.querySelector("path");
      const digit = el.querySelector("span");
      const spring = new Spring(1, (v) => {
        path.setAttribute("d", shapeAt(["circle", "cookie9"], v));
        shape.style.transform = `rotate(${((v - 1) * 160).toFixed(1)}deg) scale(${Math.max(0, v).toFixed(3)})`;
        digit.style.opacity = clamp(v * 2 - 1).toFixed(3);
      }, "slow-spatial");
      return { el, spring };
    });
    // Waiting only where they can still be seen to come in.
    const waiting = !reduced() && section.getBoundingClientRect().bottom > 0;
    if (waiting) for (const { spring } of numbers) spring.jump(0);
    // All of them once one is there: a step never stands without its number, wherever the page comes to rest.
    const spy = new IntersectionObserver((entries) => {
      if (!entries.some(({ isIntersecting }) => isIntersecting)) return;
      spy.disconnect();
      numbers.forEach(({ spring }, i) => clock.after(i * APART, () => spring.to(1)));
    }, { threshold: 0.5 });
    if (waiting) for (const { el } of numbers) spy.observe(el);
    // How high the footer under it is: style.css leaves Install the rest of the window at the page's end.
    const footer = document.querySelector(".footer");
    const measured = new ResizeObserver(() => section.style.setProperty("--install-footer", `${footer.offsetHeight}px`));
    if (footer) measured.observe(footer);
    return [() => {
      measured.disconnect();
      section.style.removeProperty("--install-footer");
      spy.disconnect();
      clock.clear();
      for (const { spring } of numbers) spring.jump(1);
    }];
  });
}
