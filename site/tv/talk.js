// What the TV's chat says: who opens it, and who says what next. Every line is used up before one comes back, so that no
// two on the screen are the same.
import { CHAT, COMMON, PEOPLE } from "../shared/channels.js";

/** More of what each chat says about its stream (shared/channels.js has the first six). */
const MORE = {
  lunaplays: ["is the ancient fruit ready yet?", "chickens first, always", "that barn needs a name", "one more day, she said", "the scarecrow is judging us :Cackle:", "sprinklers were worth it", "save the melons for the fair", "it looks so cosy at night :Smitten:"],
  kairo_tv: ["the second bar, here we go", "that dodge was free", "drink, chat, he won't", "stamina, stamina, stamina", "one hit left :BigGasp:"],
  mossyboots: ["the campfire is so cosy", "is that a village on the left?", "beds, grab the beds", "pearls on the first try please", "that cave had iron, I swear", "chat, new seed vote soon?", "eleven minutes at the portal :BigGasp:", "sleep, there's a storm coming"],
  rookplays: ["that knight has seen things", "castle, castle, castle", "he has four seconds left", "I'd have lost by now", "that was theory, trust me :ShadesOn:"],
  pixelpasta: ["the plant grew again", "tea people, where are you?", "what are you reading this week?", "rain sounds and this stream", "second breakfast, chat?"],
  driftwave: ["fog lights on", "third gear, hold it", "the pass at night is unreal", "clean lap incoming", "that exit though :BigGasp:"],
  sabbia: ["the shadows make it", "I'd hang this on my wall", "which blue is that?", "take your time, we're here", "the light is changing :Smitten:"],
  nebula_nik: ["is that a ring system?", "scan everything", "how far from home are we?", "engines sound amazing", "land on it, land on it"],
};
const EVERYBODY = [...COMMON, "clip that", "I just got here, what did I miss?", "the lights in this scene :Smitten:", "hello from the sofa", "best part of my evening", "no way :BigGasp:", "ok that was smooth :ShadesOn:"];
const ABOUT = Object.fromEntries(Object.entries(CHAT).map(([login, lines]) => [login, [...lines, ...(MORE[login] ?? [])]]));

/** While a raid counts down. */
const RAID = ["raid train!", "thanks for the stream, gn chat", "off we go :Blaze:", "see you all over there", "bags packed", "who's bringing snacks?", "everybody in the car", "this was a good one :Bravo:"];

/** The lines a chat opens with, as in the design's frames; late in the evening, with a raid, others. `null`: a gift. */
export function opening(login, raiding) {
  const own = ABOUT[login];
  const lines = raiding
    ? [
        ["quietmoth", own.at(-1)],
        ["harbor", "what a night :Blaze:"],
        ["tinyforge", own.at(-2)],
        ["rookplays", "raid? raid! :BigGasp:"],
        ["nebula_nik", null],
        ["sabbia", "who are we raiding?"],
        ["kairo_tv", own.at(-3)],
        ["mossyboots", "gg everyone :GGStamp:"],
        ["pixelpasta", "same time tomorrow?"],
        ["harbor", "follow the lights :Smitten:"],
      ]
    : [
        ["kairo_tv", own[0]],
        ["mossyboots", "LETS GO :BigGasp:"],
        ["pixelpasta", own[1]],
        ["rookplays", own[2]],
        ["sabbia", null],
        ["driftwave", "first time here, love the vibe"],
        ["nebula_nik", "o7 :Bravo:"],
        ["tinyforge", login === "rookplays" ? "is that the new board?" : "is that the new update?"],
        ["quietmoth", login === "driftwave" ? "the music tonight :Smitten:" : "the music today :Smitten:"],
        ["harbor", `${own[3]} :MochiBop:`],
      ];
  return lines.map(([who, said]) => [who === login ? "emberfox" : who, said]); // nobody chats in their own stream
}

/** A line without its emote, by which it is the same one. */
const wordsOf = (said) => said.replace(/\s*:[\w-]+:$/, "") || said;

/** One stream's chat after its opening. */
export class Talk {
  constructor(login, lines) {
    this.people = PEOPLE.map(([name]) => name).filter((name) => name !== login);
    this.own = ABOUT[login];
    this.turn = 0;
    this.last = lines.at(-1)[0];
    this.when = new Map(lines.map(([, said], i) => [said && wordsOf(said), i - lines.length]));
  }
  /** The one of `lines` said longest ago, or never. */
  pick(lines) {
    const ago = (said) => this.when.get(wordsOf(said)) ?? -Infinity;
    const said = lines.reduce((a, b) => (ago(b) < ago(a) ? b : a));
    this.when.set(wordsOf(said), this.turn);
    return said;
  }
  /** Who and what next: the stream's own words, or the raid's, and everybody's by turns; nobody twice in a row. */
  next(raiding) {
    const n = this.turn++;
    let who = this.people[(n * 3 + 1) % this.people.length];
    if (who === this.last) who = this.people[(n * 3 + 2) % this.people.length];
    this.last = who;
    if (n % 11 === 8) return [who, null];
    return [who, this.pick(n % 2 ? EVERYBODY : raiding ? RAID : this.own)];
  }
}
