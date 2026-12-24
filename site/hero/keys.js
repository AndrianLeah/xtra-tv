// Which of the keyboard's keys are the TV's, and when. The rest stay the page's: it scrolls, and its own controls are
// reached as on any page (shared/arrows.js). Space, Page Down, Home, End and Tab are never the TV's.
const NAMES = { ArrowLeft: "left", ArrowRight: "right", ArrowUp: "up", ArrowDown: "down", Enter: "ok", Escape: "back", GoBack: "back" };
/** Following's cards in a row. */
const COLUMNS = 4;

/**
 * The remote's key that `key` (a KeyboardEvent's) presses, or null when it isn't the TV's.
 *
 * `at` is what the hero shows: the TV's `screen` and the card with its `focus`, whether the TV is `inView`, whether the
 * press is a `repeat` of a held key, and what is `focused`: nothing (null), one of the TV's own buttons ("tv"), or
 * another control of the page ("other").
 */
export function taken(key, { screen, focus, inView, focused, repeat = false }) {
  const name = NAMES[key];
  if (!name || !inView) return null;
  const watching = screen !== "following";
  // Back closes a stream wherever the focus is.
  if (name === "back") return watching && !repeat ? name : null;
  if (focused === "other") return null;
  // A button that has the focus is pressed by Enter itself, and Enter held is one press.
  if (name === "ok") return repeat || focused === "tv" ? null : name;
  // Up and Down are the TV's only while they move something there: past its rows, and in the player, the page scrolls.
  if (name === "up" || name === "down") return !watching && (name === "up") === focus >= COLUMNS ? name : null;
  // A held arrow goes on over the cards, not through the streams.
  return repeat && watching ? null : name;
}

/** Whether a held key that presses nothing must still be kept from the page and from the button that has the focus. */
export function swallowed(key, at) {
  if (!at.repeat || taken(key, at)) return false;
  return !!taken(key, { ...at, repeat: false, focused: at.focused === "other" ? "other" : null });
}
