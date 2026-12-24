// What the app shows, as plain data, and how each key or word changes it. Nothing here touches the page.
import { CHANNELS, channel as channelOf } from "../shared/channels.js";
import { clamp } from "../shared/numbers.js";

/** The chat's text sizes: Small, Medium, Large, Extra large (xtra.typescale.chat). */
export const TEXT_SIZES = [20, 22, 26, 30];
const COLUMNS = 4;

/** What was over a stream and ends with it. */
const NOTHING_OVER = { chip: null, points: false, poll: false, raid: null };
/** Where the past broadcasts start here. */
const POSITION = 0.288;

export const INITIAL = {
  screen: "following",
  focus: 0,
  channel: CHANNELS[0].login,
  chat: { place: "beside", side: "right", size: 1 },
  controls: true,
  heart: false,
  button: null,
  uptime: null,
  position: POSITION,
  speed: 1,
  ...NOTHING_OVER,
};

const indexOf = (login) => Math.max(0, CHANNELS.findIndex((c) => c.login === login));

/** The card the focus goes to from `focus`; the same one where the grid ends. */
export function moved(focus, way) {
  const column = focus % COLUMNS;
  const to = { left: column ? focus - 1 : focus, right: column < COLUMNS - 1 ? focus + 1 : focus, up: focus - COLUMNS, down: focus + COLUMNS }[way];
  return CHANNELS[to] ? to : focus;
}

/** The streams before and after this one in Following: what the arrows lead to. The first has none before it. */
export const neighbours = (login) => [CHANNELS[indexOf(login) - 1], CHANNELS[indexOf(login) + 1]];

/** What has the focus in the player: the app's rule, unless `button` says another (its data-name). */
export function focused({ screen, button, chip, raid, controls }) {
  if (raid && !controls) return "stay";
  return button ?? (screen === "past" || chip ? "bar" : "chat");
}

/** `null` hides the chat; what `change` doesn't say stays. */
function chatOf(was, change) {
  if (change === null) return { ...was, place: "hidden" };
  const { place, side, size } = { ...was, ...change };
  return { place, side, size: clamp(Math.round(size), 0, TEXT_SIZES.length - 1) };
}

/** Another screen, from its start: the chat beside a stream and hidden in a past broadcast, unless `options` says so. */
export function shown(from, screen, options = {}) {
  const { controls, button, uptime, position, speed } = INITIAL;
  const next = { ...from, controls, button, uptime, position, speed, ...NOTHING_OVER, ...options, screen };
  if (screen === "following") {
    next.focus = options.focus ?? (from.screen === "following" ? from.focus : indexOf(from.channel));
    next.channel = CHANNELS[next.focus].login;
    next.chat = from.chat;
  } else {
    if (!channelOf(next.channel)) next.channel = from.channel;
    next.chat = chatOf({ ...INITIAL.chat, place: screen === "past" ? "hidden" : "beside" }, options.chat);
    next.focus = indexOf(next.channel);
  }
  return next;
}

/** The same screen with something else in it. */
export function changed(from, options) {
  const next = { ...from, ...options };
  if ("chat" in options) next.chat = chatOf(from.chat, options.chat);
  if ("focus" in options && next.screen === "following") next.channel = CHANNELS[next.focus].login;
  if (!channelOf(next.channel)) next.channel = from.channel;
  if (next.channel !== from.channel && !options.uptime) next.uptime = null;
  return next;
}

/** The stream before (-1) or after (1), without what was over this one; null where the list ends. */
export function zapped(from, way) {
  const to = neighbours(from.channel)[way < 0 ? 0 : 1];
  return to ? changed(from, { channel: to.login, ...NOTHING_OVER }) : null;
}
