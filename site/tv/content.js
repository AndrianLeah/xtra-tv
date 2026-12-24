// What the app shows here besides the channels themselves (shared/channels.js): their shapes, their last broadcasts, their
// polls, who chats in which colour. All invented, as in the app's design frames.
import { PEOPLE } from "../shared/channels.js";
import { SHAPES } from "../shared/shapes.js";

/** The app's seven shapes, and which one belongs to a login (OwnShape.kt, shapeIndex: Java's hashCode), the same on every
    screen: a channel's picture on a focused card, in the player and in a raid. */
const OWN = [SHAPES.cookie9, SHAPES.clover4, SHAPES.sunny, SHAPES.cookie4, SHAPES.cookie12, SHAPES.clover8, SHAPES.cookie7];
export function shapeOf(login) {
  const hash = [...login.toLowerCase()].reduce((sum, letter) => (Math.imul(sum, 31) + letter.charCodeAt(0)) | 0, 0);
  return OWN[((hash % OWN.length) + OWN.length) % OWN.length];
}

/** Each channel's last broadcast; its length is in seconds. */
export const PAST = {
  lunaplays: { title: "Cozy farm marathon, day 2: the big harvest", days: 2, views: "18K", length: 15128 },
  kairo_tv: { title: "Late-night boss rush, no summons", days: 2, views: "18K", length: 15128 },
  mossyboots: { title: "Any% practice, the good seeds", days: 3, views: "9.4K", length: 11712 },
  rookplays: { title: "Endgames with viewers", days: 3, views: "11K", length: 9034 },
  pixelpasta: { title: "Morning coffee, long version", days: 3, views: "7.2K", length: 10925 },
  driftwave: { title: "Mountain roads at night", days: 2, views: "8.8K", length: 13260 },
  sabbia: { title: "The oasis, from sketch to light", days: 4, views: "6.1K", length: 12377 },
  nebula_nik: { title: "Out past the last beacon", days: 3, views: "5.5K", length: 16805 },
};

const POLLS = {
  rookplays: { title: "Which opening next?", options: [["Sicilian", 62], ["King's Gambit", 27], ["Caro-Kann", 11]], votes: 1285 },
  lunaplays: { title: "What do we plant next?", options: [["Starfruit", 58], ["Pumpkins", 31], ["Parsnips", 11]], votes: 3107 },
  kairo_tv: { title: "Which boss next?", options: [["The twins", 54], ["The dragon", 33], ["Try again", 13]], votes: 2416 },
  driftwave: { title: "Where do we drift next?", options: [["The docks", 49], ["The pass", 38], ["Car park", 13]], votes: 1056 },
};
const POLL = { title: "What comes next?", options: [["Keep going", 57], ["New game", 32], ["Chat decides", 11]], votes: 1730 };
/** The poll a channel runs, with what is asked of it (`left`, `ticks`). */
export const pollOf = (login, poll) => ({ ...(POLLS[login] ?? POLL), ...(typeof poll === "object" ? poll : {}) });

/** The colour of a name in the chat, and of the badge before it, for those who have one. */
export const NAMES = { ...Object.fromEntries(PEOPLE.map(([name, colour]) => [name, `var(${colour})`])), sabbia: "var(--xtra-color-chat-6)" };
export const BADGES = { kairo_tv: "is-one", emberfox: "is-one", mossyboots: "is-two", rookplays: "is-two", harbor: "is-two", tinyforge: "is-three" };

/** How long an animated emote moves, ms: whole turns of it, so that it stops where its still one stands. */
export const MOVES = { "Bravo-anim": 6 * 420, "MochiBop-anim": 3 * 720 };
