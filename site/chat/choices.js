// What the chat's tabs and settings choose, and what the TV is given for it: no page, so that Node can test it.

export const PLACES = ["beside", "see-through", "solid", "past"];

/** A past broadcast's chat stands beside its video. */
export function shown({ place, side, size }) {
  const screen = place === "past" ? "past" : "player";
  return { screen, button: screen === "player" ? "chat" : null, chat: { place: screen === "past" ? "beside" : place, side, size } };
}

/** For each of a row's values: whether it is the chosen one, and its place in the Tab order, the only one there. */
export const marked = (values, chosen) => values.map((value) => ({ on: value === chosen, tabIndex: value === chosen ? 0 : -1 }));

/** The keys that move within a row of choices; past its ends the page's own arrows go on (shared/arrows.js). */
const STEPS = { ArrowLeft: (i) => i - 1, ArrowRight: (i) => i + 1, Home: () => 0, End: (i, last) => last };
/** In a group of settings up and down choose as well, as radio buttons do, and at its ends they stop. */
const UPRIGHT = { ArrowUp: (i) => Math.max(0, i - 1), ArrowDown: (i, last) => Math.min(last, i + 1) };

/** Where `key` goes from place `i` of a row whose last is `last` (maybe past an end), or null when it isn't the row's. */
export function stepped(key, i, last, upright = false) {
  const step = STEPS[key] ?? (upright ? UPRIGHT[key] : undefined);
  return step ? step(i, last) : null;
}
