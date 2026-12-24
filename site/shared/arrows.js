// The arrow keys between the page's own controls, as on a TV. The remote's keys have the arrows for its TV
// (hero/hero.js); from the page they are reached by OK, and left where the TV has no use for the arrow.

const ARROWS = { ArrowLeft: ["x", -1], ArrowRight: ["x", 1], ArrowUp: ["y", -1], ArrowDown: ["y", 1] };
export const isArrow = (key) => key in ARROWS;

const middle = (c, axis) => (axis === "x" ? c.left + c.right : c.top + c.bottom) / 2;
/** Beside each other: more than half of the lower one is level with the other. */
const sameRow = (a, b) => Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top) > Math.min(a.bottom - a.top, b.bottom - b.top) / 2;

/**
 * The control an arrow key goes to from `from`, or null when the key is the page's, to scroll. A control is its box on
 * the window ({ left, top, right, bottom }) with its `group` (its section, or the index), `index` ("name" or "button")
 * when it is of the index, and `upright` when it is in a group that keeps Up and Down for itself. The `view` is the
 * window's `height`, the `top` of it that the index covers, whether the index's list is `open`, and where the page was
 * `left` for the index.
 *
 * Left and Right stay in the row and in the section. Up and Down go to the nearest row of the same section, less than a
 * window out of sight, then to one of another section that is all in the window, then to the index; never past what
 * isn't in sight yet. The index's open list keeps the arrows to itself, as a menu does.
 */
export function nextControl(from, others, key, view) {
  const [axis, sign] = ARROWS[key];
  const edge = sign > 0 ? "button" : "name"; // the index floats: its button at the bottom, its names at the top
  if (axis === "y" && from.index && !view.open && from.index === edge && view.left) {
    // Past the index's own edge the key goes on from where the page was left.
    const next = nextControl(view.left, others, key, { ...view, left: null });
    return next?.index ? null : next;
  }
  const there = others.filter(
    (c) => !(axis === "y" && c.upright) && c.right > c.left && c.bottom > c.top && (middle(c, axis) - middle(from, axis)) * sign > 0 && sameRow(c, from) === (axis === "x"),
  );
  const nearest = (list, along) => list.reduce((a, b) => (Math.abs(middle(b, along) - middle(from, along)) < Math.abs(middle(a, along) - middle(from, along)) ? b : a));
  const own = there.filter((c) => c.group === from.group);
  if (axis === "x") return own.length ? nearest(own, "x") : null;
  const near = own.filter((c) => (sign > 0 ? c.bottom > 0 && c.top < 2 * view.height : c.top < view.height && c.bottom > -view.height));
  const ways = [near];
  if (!(from.index && view.open)) {
    const seen = there.filter((c) => c.group !== from.group && c.bottom <= view.height && c.top >= (c.index ? 0 : view.top));
    ways.push(seen.filter((c) => !c.index), seen.filter((c) => c.index === edge));
  }
  const way = ways.find((list) => list.length);
  if (!way) return null;
  const row = nearest(way, "y");
  return nearest(way.filter((c) => c === row || sameRow(c, row)), "x");
}

const CONTROLS = "[data-focusable]";
const REMOTE = "[data-press]";
const REMOTE_OK = '[data-press="ok"]';
const canFocus = (el) => !el.disabled && !el.closest("[inert]") && el.checkVisibility({ visibilityProperty: true });

/** The control `el` is, for nextControl(). */
function controlOf(el) {
  const { left, top, right, bottom } = el.getBoundingClientRect();
  const nav = el.closest("nav.index");
  const index = nav && (el.matches(".index-button") ? "button" : "name");
  return { el, left, top, right, bottom, group: nav ?? el.closest("main > *, header, footer"), index, upright: !!el.closest('[role="radiogroup"]') };
}

/** The arrow keys on the window: after the parts' own keys, that listen on the document and on their controls. */
export function mountArrows() {
  let left = null; // the last control of the page itself, not of its index, that had the focus
  addEventListener("focusin", ({ target }) => {
    if (!target.closest("nav.index")) left = target;
  });
  addEventListener("keydown", (event) => {
    if (event.defaultPrevented || !isArrow(event.key) || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return;
    const here = document.activeElement;
    if (!here?.matches(`${CONTROLS}, ${REMOTE}`)) return;
    const others = [...document.querySelectorAll(`${CONTROLS}, ${REMOTE_OK}`)].filter((el) => el !== here && canFocus(el)).map(controlOf);
    const next = nextControl(controlOf(here), others, event.key, {
      height: innerHeight,
      top: parseFloat(getComputedStyle(document.documentElement).scrollPaddingTop) || 0,
      open: !!here.closest("nav.index")?.querySelector('[aria-expanded="true"]'),
      left: left?.isConnected ? controlOf(left) : null,
    });
    if (!next) return; // nowhere to go: the arrow keeps its own meaning (scrolling)
    next.el.focus();
    if (document.activeElement === next.el) event.preventDefault();
  });
}
