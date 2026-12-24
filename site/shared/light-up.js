// A TV comes on as it enters the window: from a little smaller and dark to its size and lit. The scroll drives it where
// the browser has view timelines, a spring where it doesn't (style.css); asked for less motion, it is simply there.
import { listen, once } from "./kit.js";
import { reduced } from "./motion.js";

/** How it comes on along its way into the window: the scroll itself is the easing. */
const COMING = [{ opacity: 0.12, scale: "0.94" }, { opacity: 0.7, offset: 0.55 }, { opacity: 1, scale: "1" }];

/** `element`: any element, a TV or its figure. `timeline: false` picks the spring even where view timelines exist. */
export function lightUp(element, { timeline = "ViewTimeline" in window } = {}) {
  return once("light-up", element, () => {
    if (timeline) {
      let coming = null;
      const set = () => {
        coming?.cancel();
        coming = reduced() ? null : element.animate(COMING, { fill: "both", timeline: new ViewTimeline({ subject: element }), rangeStart: "entry 0%", rangeEnd: "cover 45%" });
      };
      set();
      return [listen(matchMedia("(prefers-reduced-motion: reduce)"), "change", set), () => coming?.cancel()];
    }
    element.classList.add("light-up");
    // Lit once a third of it is there; dark again only when it has left the window, so it comes on each time.
    const spy = new IntersectionObserver((entries) => {
      const { intersectionRatio: seen, isIntersecting } = entries[entries.length - 1];
      if (!isIntersecting) element.classList.remove("is-on");
      else if (seen >= 0.33) element.classList.add("is-on");
    }, { threshold: [0, 0.33] });
    spy.observe(element);
    return [
      // The keyboard may get there first.
      listen(element, "focusin", () => element.classList.add("is-on")),
      () => {
        spy.disconnect();
        element.classList.remove("light-up", "is-on");
      },
    ];
  });
}
