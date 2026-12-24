// The invented channels, as the app's design frames show them. Nothing here is a real streamer.
import { picture } from "./pictures.js";

/** `brand`: the channel's colour (the app's focus tones derive from it, see tones()). In the grid's order, 4 a row. */
export const CHANNELS = [
  { login: "lunaplays", title: "Cozy farm marathon, day 3: the greenhouse", category: "Stardew Valley", viewers: "48.1K", uptime: "3:12:40", brand: "#FF6B9A" },
  { login: "kairo_tv", title: "Late-night boss rush, no summons", category: "Elden Ring", viewers: "31.2K", uptime: "5:02:11", brand: "#FF9E80" },
  { login: "mossyboots", title: "Any% practice, chat picks the seed", category: "Minecraft", viewers: "27.9K", uptime: "1:44:09", brand: "#4FD6A6" },
  { login: "rookplays", title: "Blitz with viewers, come play", category: "Chess", viewers: "22.4K", uptime: "2:30:51", brand: "#AAD250" },
  { login: "pixelpasta", title: "Morning coffee and chill chat", category: "Just Chatting", viewers: "19.8K", uptime: "48:20", brand: "#6EB9FF" },
  { login: "driftwave", title: "Night drift sessions", category: "Forza Horizon 5", viewers: "17.3K", uptime: "3:05:44", brand: "#FFC85A" },
  { login: "sabbia", title: "Painting a desert city", category: "Art", viewers: "15K", uptime: "1:12:03", brand: "#F2A65A" },
  { login: "nebula_nik", title: "Exploring the outer rim", category: "Elite Dangerous", viewers: "12.6K", uptime: "4:21:37", brand: "#B58CFF" },
].map((c) => ({ ...c, initial: c.login[0].toUpperCase(), picture: picture(`stream/${c.login}`), card: picture(`card/${c.login}`) }));

export const channel = (login) => CHANNELS.find((c) => c.login === login);

/** What each chat says about its stream; the lines every chat shares are COMMON. `:Name:` is an emote of EMOTES. */
export const CHAT = {
  lunaplays: ["the greenhouse is going to be huge", "how many days are left on the calendar?", "she's speedrunning parsnips", "hi chat, hi luna", "water the back row!", "those lanterns though :Smitten:"],
  kairo_tv: ["phase two already?", "no summons, no mercy", "he read that swing :BigGasp:", "one more try", "roll INTO it", "my hands are sweating :Gulp:"],
  mossyboots: ["that seed is cursed", "boat trick, boat trick", "new best split? :BigGasp:", "chat picked well for once", "careful with the lava", "sub 15 today, I feel it"],
  rookplays: ["the bishop pair is huge", "how long is this game?", "he saw it three moves ago", "hi chat, hi rook", "takes takes takes", "I resign on his behalf :Sniffle:"],
  pixelpasta: ["what's in the mug?", "good morning from Lisbon", "that keyboard sounds great", "story time!", "hi chat, hi pasta", "I'm late for work and I don't care :Cackle:"],
  driftwave: ["that corner was clean", "is this the wet setup?", "he's saving the tyres", "hi chat, hi drift", "tail lights in the fog :Smitten:", "handbrake? never heard of it"],
  sabbia: ["that orange :Smitten:", "how many layers is this?", "the towers look so far away", "brush size?", "I can feel the heat", "she makes it look easy"],
  nebula_nik: ["what's that signal?", "fuel check, nik", "nobody has been here before", "screenshot this", "the silence out here", "boosting :Blaze:"],
};
export const COMMON = ["LETS GO :Blaze:", "first time here, love the vibe", "o7", "is that the new update?", "the music today :MochiBop-anim:", "GG :GGStamp:", ":Bravo-anim:", "good evening everyone", "snack break, don't do anything cool"];
export const PEOPLE = [["emberfox", "--xtra-color-chat-6"], ["mossyboots", "--xtra-color-chat-2"], ["pixelpasta", "--xtra-color-chat-3"], ["rookplays", "--xtra-color-chat-4"], ["driftwave", "--xtra-color-chat-5"], ["tinyforge", "--xtra-color-chat-7"], ["quietmoth", "--xtra-color-chat-8"], ["harbor", "--xtra-color-chat-9"], ["kairo_tv", "--xtra-color-chat-1"], ["nebula_nik", "--xtra-color-chat-6"]];
export const EMOTES = Object.fromEntries(["BigGasp", "Blaze", "Bravo", "Bravo-anim", "Cackle", "GGStamp", "Gulp", "MochiBop", "MochiBop-anim", "ShadesOn", "Smitten", "Sniffle"].map((n) => [n, picture(`emote/${n}`)]));

const mix = (a, b, f) => "#" + [1, 3, 5].map((i) => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - f) + parseInt(b.slice(i, i + 2), 16) * f).toString(16).padStart(2, "0")).join("");
/** The app's focusTones(brand): the focused card's container, the shape behind the initial, its ink and its text. */
export const tones = (brand) => ({ container: mix(brand, "#121214", 0.84), shape: mix(brand, "#FFFFFF", 0.25), onShape: mix(brand, "#000000", 0.82), text: mix(brand, "#FFFFFF", 0.88) });
