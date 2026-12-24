// The evening's time. How far the scene has been scrolled, `p` from 0 to 1, says everything that follows the scroll:
// which moment it is, the minute on the clock and the bar, the ad's lines, the raid's countdown, the past broadcast.
import { clamp, mix } from "../shared/numbers.js";

/** When each moment starts, in minutes of the day, and how much of the scrolling it takes; how long the scrolling is in
    all is in evening.css (--evening-windows). The page writes the same times beside the words and on the bar. */
export const MOMENTS = [
  { minute: 20 * 60 + 58, share: 0.6 },
  { minute: 21 * 60 + 4, share: 0.65 },
  { minute: 21 * 60 + 31, share: 0.7 },
  { minute: 22 * 60 + 47, share: 0.85 },
  { minute: 23 * 60 + 10, share: 0.7 },
];

const RAID_LEFT = 42;
const BROADCAST_FROM = 0.288; // where the past broadcast starts, of its length
/** From which part of the last moment it plays at 2x. */
export const FASTER = 0.62;

const whole = MOMENTS.reduce((sum, { share }) => sum + share, 0);
const spans = MOMENTS.map(({ share }) => share / whole);
const starts = spans.map((_, i) => spans.slice(0, i).reduce((sum, span) => sum + span, 0));

/** Where the stops are on the bar, of its length: the first 60 in, then 290 apart, on 1328; after them, its end. */
export const stopAt = (i) => (i < MOMENTS.length ? (60 + 290 * i) / 1328 : 1);
// After the last stop the clock goes on to the bar's end, at the pace it came with.
const [before, last] = MOMENTS.slice(-2).map(({ minute }) => minute);
const END = last + ((last - before) * (stopAt(5) - stopAt(4))) / (stopAt(4) - stopAt(3));
const minuteOf = (i) => MOMENTS[i]?.minute ?? END;

export const scrollOf = (moment) => starts[moment];
/** How far the scene is scrolled at a part, 0 to 1, of a moment. */
export const progressAt = (moment, part) => starts[moment] + spans[moment] * part;
export const partOf = (moment, p) => clamp((p - starts[moment]) / spans[moment]);
export function momentAt(p) {
  let i = MOMENTS.length - 1;
  while (i > 0 && p < starts[i]) i--;
  return i;
}

/** How far it is from one stop to the next: nearly still while there is something to read (a raid's 42 seconds are two
    minutes), then it hurries on. */
const gone = (f) => 0.12 * f + 0.88 * clamp((f - 0.5) / 0.5) ** 2;
/** The bar and the clock are one time: where each is between this moment's stop and the next one. */
function between(p, of) {
  const i = momentAt(p);
  return mix(of(i), of(i + 1), gone(partOf(i, p)));
}
export const barAt = (p) => between(p, stopAt);
export const minuteAt = (p) => Math.floor(between(p, minuteOf) + 0.001);

const clocks = new Map();
export function clockAt(p, locale) {
  if (!clocks.has(locale)) clocks.set(locale, new Intl.DateTimeFormat(locale, { hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: "UTC" }));
  return clocks.get(locale).format(minuteAt(p) * 60000);
}

/** The seconds left before the raid: from 0:42 to 0:00, then a breath before the player goes. */
export const raidLeft = (p) => Math.round(RAID_LEFT * (1 - clamp((partOf(3, p) - 0.06) / 0.54)));
/** How much of the ad break's two lines is drawn: the ad is already there when the moment comes, scrolling plays it out. */
export const drawn = (p) => mix(0.56, 1, clamp(partOf(1, p) / 0.9));
/** Where the past broadcast is: at 2x it goes twice as fast. */
export const positionAt = (p) => {
  const f = partOf(4, p);
  return Math.round((BROADCAST_FROM + 0.3 * f + 0.3 * Math.max(0, f - FASTER)) * 500) / 500;
};
