// The app's Follow heart (core/designsystem/FollowButton.kt), on a button of any size: a press bursts the circle on to the
// cookie inside its own box, the heart in it pops, and six little hearts fly out and fade; an unfollow only turns it back
// into the circle. How it looks is style.css's (.follow-heart).
import { shapeAt } from "./kit.js";
import { clamp, mix } from "./numbers.js";
import { Spring, reduced } from "./motion.js";

const [CIRCLE, BURST, COOKIE] = [0, 1, 2];
const THROUGH = ["circle", "softburst", "cookie9"];
const STRAIGHT = ["circle", "cookie9"];
/** The heart at the burst, of its size. */
const POP = 1.2;
/** How far a little heart flies, of its own width: half of shape/burst over icon/small. */
const REACH = 80 / 24;
/** Their flight: out from the heart to the burst's edge, then faded away. */
const [AT_HEART, OUT, GONE] = [0, 1, 2];

/** The outline at a stage, from the circle to the cookie, through the burst or straight. */
export const heartOutline = (at, through) => (through ? shapeAt(THROUGH, at) : shapeAt(STRAIGHT, at / COOKIE));

export function createHeart(el) {
  const path = el.querySelector(".follow-heart-shape path");
  const icon = el.querySelector(".follow-heart-icon");
  const little = [...el.querySelectorAll(".follow-heart-little")];
  let through = false; // whether the stage goes through the burst: chosen when it sets off from rest
  let coming = 0; // on its way to the burst: from the circle's side (1) or the cookie's (-1)

  const stage = new Spring(CIRCLE, (at) => {
    path.setAttribute("d", heartOutline(at, through));
    const pop = through ? mix(1, POP, clamp(1 - Math.abs(at - BURST))) : 1;
    icon.style.transform = pop === 1 ? "" : `scale(${pop.toFixed(4)})`;
    // The burst reached, it goes on to the cookie, as one animateTo after the other.
    if (coming && (at - BURST) * coming > -0.01) {
      coming = 0;
      stage.to(COOKIE, { spring: "slow-spatial" });
    }
  });
  const flight = new Spring(GONE, (at) => {
    const reach = clamp(at) * REACH * 100;
    little.forEach((one, i) => {
      const angle = (2 * Math.PI * i) / little.length;
      one.style.transform = `translate(${(reach * Math.cos(angle)).toFixed(1)}%, ${(reach * Math.sin(angle)).toFixed(1)}%)`;
      one.style.opacity = clamp(GONE - at).toFixed(3);
    });
    if (flight.target === OUT && at > 0.985) flight.to(GONE);
  }, "slow-effects");

  /** The press's motion, also from a cookie that shows it again. */
  function burst() {
    if (reduced()) return stage.jump(COOKIE);
    if (!stage.moving) through = true;
    coming = stage.value < BURST ? 1 : -1;
    stage.to(BURST, { spring: "default-spatial" });
    flight.jump(AT_HEART);
    flight.to(OUT);
  }

  return {
    el,
    burst,
    /** Shows a state; `press` when it is this press that follows: only that one bursts. */
    set(followed, { press = false, animate = true } = {}) {
      el.setAttribute("aria-pressed", String(followed));
      const to = followed ? COOKIE : CIRCLE;
      if (!animate) {
        through = false;
        coming = 0;
        stage.jump(to);
        flight.jump(GONE);
      } else if (press && followed) burst();
      else if (!(coming && followed) && stage.target !== to) {
        if (!stage.moving) through = false;
        coming = 0;
        stage.to(to, { spring: "default-spatial" });
      }
    },
    busy: () => stage.moving || flight.moving,
    destroy() {
      this.set(false, { animate: false });
    },
  };
}
