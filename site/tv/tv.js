// The app's screen as a working piece of HTML: Following, the player and a past broadcast, with the chat, the points, a
// poll and a raid. The page around it calls it (show, set, move, open, back, zap, say, live) and hears "change", "light",
// "raid" and "stay". What it shows is in state.js, where everything is in layout.js, both in the app's own terms; here
// they become elements, and the springs between one state and the next.
import { CHANNELS, channel as channelOf, tones } from "../shared/channels.js";
import { wave } from "../shared/kit.js";
import { SpringValue, morph, reduced } from "../shared/motion.js";
import { clamp, group, mix } from "../shared/numbers.js";
import { picture } from "../shared/pictures.js";
import { SHAPES } from "../shared/shapes.js";
import { t } from "../shared/words.js";
import { List } from "./chat-list.js";
import { PAST, pollOf, shapeOf } from "./content.js";
import { clock, count, grouped, make, quote, round, secondsOf, share, u } from "./dom.js";
import { ICONS } from "./icons.js";
import { CHAT, H, W, buttonsAt, card, controls, pollHeight, raidHeight, tokensOf, videoFrame } from "./layout.js";
import { INITIAL, TEXT_SIZES, changed, focused, moved, neighbours, shown, zapped } from "./state.js";

export { TEXT_SIZES };

/** The two rows of buttons; live, the heart comes after them. */
const BUTTONS = { live: ["chat", "quality", "info"], past: ["pause", "chat", "quality", "speed", "chapters", "info"] };
const LABELS = { chat: t("app.chat"), quality: "1080p60", chapters: t("app.chapters") };
/** How far behind the stream the channel's recording is, seconds (the ad break's chip says it too). */
const BEHIND = 15;
/** The app's wave uses this much of its room (WavyBar.kt); the points come in from this much of their size (PlayerCovers.kt). */
const AMPLITUDE = 0.6;
const POINTS_FROM = 0.4;
/** How many seconds a raid or a poll has when nobody says. */
const LEFT = 42;

const icon = (name) => `<svg viewBox="0 0 24 24"><path d="${ICONS[name]}"/></svg>`;
const shapeSvg = (d) => `<svg viewBox="0 0 100 100"><path d="${d}"/></svg>`;
const avatar = (shape, initial, more = "") => `<div class="xtv-avatar ${more}">${shapeSvg(shape)}<span>${initial}</span></div>`;

/** A second one of what is there, that is there at once. */
function copy(el) {
  const twin = el.cloneNode(true);
  twin.querySelectorAll(".is-new").forEach((n) => n.classList.remove("is-new"));
  return twin;
}

/** The video's picture, fetched once for all TVs and decoded before it is shown. */
const pictures = new Map();
function pictureOf(login) {
  if (!pictures.has(login)) {
    const img = new Image();
    img.src = channelOf(login).picture;
    const entry = { src: img.src, ready: false, done: null };
    entry.done = img.decode().then(() => (entry.ready = true), () => pictures.delete(login));
    entry.img = img;
    pictures.set(login, entry);
  }
  return pictures.get(login);
}

/** The width of a text in one of the app's type roles, in the app's px, whatever the TV's size here. */
const ruler = typeof document === "undefined" ? null : document.createElement("canvas").getContext("2d");
const FONTS = (read) =>
  Object.fromEntries(
    Object.entries({ large: "md-sys-typescale-label-large", medium: "md-sys-typescale-label-medium", body: "md-sys-typescale-body-medium" }).map(([name, role]) => [
      name,
      `${read(`--${role}-weight`)} ${read(`--${role}-size`)}px ${read(`--${role}-font`)}, "Rethink Stand-in", sans-serif`,
    ]),
  );
function widthOf(text, font) {
  ruler.font = font;
  return ruler.measureText(text).width;
}

/** A text of the TV that gives way to another. */
class Slot {
  constructor(host, tv) {
    Object.assign(this, { host, tv, key: null });
  }
  set(text, animate, className = "") {
    if (className + text === this.key) return;
    this.key = className + text;
    this.className = className;
    const next = document.createElement("span");
    next.className = `xtv-text ${className}`;
    next.textContent = text;
    if (!animate) return this.host.querySelectorAll(":scope > .xtv-text").forEach((n) => n.remove()), void this.host.append(next);
    for (const old of this.host.querySelectorAll(":scope > .xtv-text:not(.is-out)")) this.tv.leave(old, 160);
    this.host.append(next);
    this.tv.arrive(next);
  }
  /** The same text, counted on: no fade. */
  count(text) {
    if (this.key === null) return this.set(text, false);
    if (this.host.lastElementChild.textContent !== text) this.host.lastElementChild.textContent = text;
    this.key = this.className + text;
  }
}

const TEXTS = ["badge", "title", "title-over", "time", "end", "total", "name", "meta", "face"];

export class Tv extends EventTarget {
  #s = { ...INITIAL };
  #springs = [];
  #timers = new Set();
  #written = new WeakMap();
  #pics = [];
  #home = null;
  #slot = 0; // the card the video comes from and goes back to
  #light = "";
  #near = false;
  #changing = false;
  #seen = false;
  #live = false;
  #queue = 0;

  constructor(host, options = {}) {
    super();
    this.el = make(`<div class="xtv" aria-hidden="true"><div class="xtv-screen">
      <div class="xtv-video"><div class="xtv-pics"></div><div class="xtv-shade"></div></div>
      <div class="xtv-chrome">
        <div class="xtv-scrim"></div><div class="xtv-badge"></div><div class="xtv-title"></div>
        <div class="xtv-face xtv-avatar">${shapeSvg(SHAPES.circle)}</div><div class="xtv-name"></div><div class="xtv-title-over"></div><div class="xtv-meta"></div>
        <div class="xtv-time"></div><div class="xtv-end"></div><div class="xtv-total"></div><div class="xtv-back"><div class="xtv-back-pill">${t("app.back")}</div></div>
        <div class="xtv-bar"><div class="xtv-rest"></div><div class="xtv-wave"><svg><path/></svg></div><div class="xtv-thumb"></div></div>
        ${["previous", "next"].map((way) => `<div class="xtv-arrow" data-way="${way}"><div>${icon("chevron")}${avatar(SHAPES.circle, "", "is-accent")}<b></b></div></div>`).join("")}
        ${Object.entries(BUTTONS).map(([row, names]) => `<div class="xtv-buttons" data-row="${row}">${names.map((name) => `<div class="xtv-button" data-name="${name}">${icon(name)}${name in LABELS || name === "speed" ? `<b>${LABELS[name] ?? ""}</b>` : ""}</div>`).join("")}${row === "live" ? `<div class="xtv-heart">${icon("follow")}</div>` : ""}</div>`).join("")}
      </div>
      <div class="xtv-chip-place"><div class="xtv-chip">${t("app.ad", { n: BEHIND })}</div></div>
      <div class="xtv-points"><div class="xtv-points-pill">${t("app.points")}</div><div class="xtv-points-burst">${shapeSvg(SHAPES.softburst)}<span>+50</span></div></div>
      <div class="xtv-chat"><div class="xtv-chat-back"></div><div class="xtv-chat-view"></div>
        <div class="xtv-top xtv-poll"><div class="xtv-poll-head"></div><div class="xtv-poll-title"></div><div class="xtv-options"></div><div class="xtv-votes"></div></div>
        <div class="xtv-top xtv-raid"><div class="xtv-raid-head"></div><div class="xtv-raid-to">${avatar(SHAPES.circle, "", "is-accent")}<div><div class="xtv-raid-name"></div><div class="xtv-raid-meta"></div></div></div><div class="xtv-stay">${t("app.raid.stay")}</div></div>
        <div class="xtv-chat-edge"></div></div>
    </div></div>`);
    const find = (name) => this.el.querySelector(`.xtv-${name}`);
    this.$ = Object.fromEntries(["screen", "video", "pics", "shade", "chrome", "scrim", ...TEXTS, "back", "back-pill", "heart", "bar", "rest", "wave", "thumb", "chip-place", "chip", "points", "chat", "chat-view", "poll", "poll-head", "raid", "raid-head", "stay"].map((name) => [name, find(name)]));
    this.$.path = this.$.face.querySelector("path");
    this.slots = Object.fromEntries(TEXTS.map((name) => [name, new Slot(this.$[name], this)]));

    const spring = (value, name) => {
      const s = new SpringValue(value, () => this.#paint(), name);
      this.#springs.push(s);
      return s;
    };
    this.m = {
      open: spring(0), beside: spring(1), shown: spring(1), side: spring(1), live: spring(1), behind: spring(0), heart: spring(0), bar: spring(0, "fast-spatial"), at: spring(INITIAL.position),
      face: spring(1), chip: spring(0), points: spring(0), raid: spring(0), poll: spring(0),
    };
    this.buttons = Object.fromEntries(Object.keys(BUTTONS).map((row) => {
      const el = this.el.querySelector(`[data-row="${row}"]`);
      return [row, { el, all: [...el.querySelectorAll(".xtv-button")].map((b) => ({ el: b, name: b.dataset.name, label: b.querySelector("b"), lit: spring(0, "fast-spatial") })) }];
    }));
    this.arrows = [...this.el.querySelectorAll(".xtv-arrow")];
    this.faceFrom = this.faceTo = SHAPES.circle;

    this.el.addEventListener("click", (event) => this.#click(event));
    host.append(this.el);
    const styles = getComputedStyle(this.el);
    const read = (name) => styles.getPropertyValue(name).trim();
    this.tokens = tokensOf(read);
    this.fonts = FONTS(read);
    const T = this.tokens;
    const svg = this.$.wave.firstElementChild;
    svg.setAttribute("viewBox", `0 0 ${W} ${T.bar}`);
    svg.firstElementChild.setAttribute("d", wave(0, W, { y: T.bar / 2, amp: ((T.waveRoom - T.waveStroke) / 2) * AMPLITUDE, half: T.waveLength / 2 }));
    this.#measure();
    // The words' widths once more, with the page's own fonts.
    Promise.all(Object.values(this.fonts).map((font) => document.fonts.load(font))).then(() => {
      if (!this.el.isConnected) return;
      this.#measure();
      this.#fit();
      this.#paint();
    }, () => {});

    this.sight = new IntersectionObserver((entries) => this.#see(entries.at(-1).isIntersecting));
    this.sight.observe(this.el);
    this.reach = new IntersectionObserver((entries) => {
      if (entries.at(-1).isIntersecting) this.#reached();
    }, { rootMargin: "100% 0px" });
    this.reach.observe(this.el);
    this.onVisibility = () => this.#see(this.#seen);
    document.addEventListener("visibilitychange", this.onVisibility);

    const { screen = "following", ...rest } = options;
    this.show(screen, rest, { animate: false });
    // Already in sight, or nearly: its pictures leave with the page's first frame, not after the observer's first call.
    const { top, bottom } = this.el.getBoundingClientRect();
    if (top < 2 * innerHeight && bottom > -innerHeight) this.#reached();
  }
  #reached() {
    this.#near = true;
    this.reach.disconnect();
    this.#fetch();
  }

  /* ---------------------------------------------------------------- what the page calls */

  get state() {
    const s = this.#s;
    return { ...s, chat: { ...s.chat }, raid: s.raid && { ...s.raid } };
  }
  get light() {
    return this.#light;
  }
  get near() {
    return this.#near;
  }
  get raiding() {
    return !!this.#s.raid;
  }

  show(screen, options = {}, { animate = true } = {}) {
    this.#go(shown(this.#s, screen, options), animate);
  }

  set(options, { animate = true } = {}) {
    this.#go(changed(this.#s, options), animate);
  }

  move(way, { animate = true } = {}) {
    const { screen, focus } = this.#s;
    const to = moved(focus, way);
    if (screen !== "following" || to === focus) return false;
    this.set({ focus: to }, { animate });
    return true;
  }

  open(login, { animate = true } = {}) {
    const s = this.#s;
    if (s.screen !== "following") return this.set({ channel: login ?? s.channel }, { animate });
    this.show("player", { channel: login ?? s.channel, chat: s.chat.place === "hidden" ? undefined : s.chat }, { animate });
  }

  back({ animate = true } = {}) {
    if (this.#s.screen !== "following") this.show("following", {}, { animate });
  }

  /** On to the stream after this one, or before it; false where the list ends. */
  zap(way = 1, { animate = true } = {}) {
    const next = this.#s.screen === "following" ? null : zapped(this.#s, way);
    if (!next) return false;
    this.zapping = way < 0 ? -1 : 1;
    this.#go(next, animate);
    return true;
  }

  say(n = 1, { animate = true } = {}) {
    if (!animate || !this.#awake()) for (; n > 0; n--) this.list?.add(false);
    else {
      this.#queue += n;
      if (!this.saying) this.#talk(120);
    }
  }

  /** Fetches a stream's picture before it opens; done when it can be shown, or doesn't come. */
  fetch(login) {
    return pictureOf(login).done;
  }

  live(on) {
    this.#live = !!on;
    if (this.#live && !this.saying && this.#awake()) this.#talk(900);
    this.#tick();
  }

  /** What has the focus, as parts of the screen: a card with its container, the raid's or the poll's card, or all of it. */
  focusBox() {
    const box = (x, y, w, h) => ({ x: x / W, y: y / H, w: w / W, h: h / H });
    const [s, T] = [this.#s, this.tokens];
    if (s.screen === "following") {
      const { x, y } = card(s.focus, T);
      return box(x - T.focusInset, y - T.focusInset, T.cardWidth + 2 * T.focusInset, T.cardHeight + 2 * T.focusInset);
    }
    if (s.chat.place !== "hidden" && (s.raid || s.poll)) return box((s.chat.side === "left" ? 0 : W - CHAT) + T.chatX, T.cardTop, CHAT - 2 * T.chatX, this.#height(s.raid ? "raid" : "poll"));
    return box(0, 0, W, H);
  }

  /** Where the player's heart is, as parts of the screen: a page that draws its own puts it there, and asks for `heart: "room"`. */
  heartBox() {
    const [T, all] = [this.tokens, this.#group("live", 1)];
    const { x, y } = buttonsAt({ ...this.#settled(), live: 1 }, all, T);
    return { x: (x + all - T.control) / W, y: y / H, w: T.control / W, h: T.control / H };
  }

  destroy() {
    this.sight.disconnect();
    this.reach.disconnect();
    document.removeEventListener("visibilitychange", this.onVisibility);
    for (const s of [...this.#springs, ...(this.#home?.cards.map((c) => c.f) ?? []), ...this.#pics.map((p) => p.x), this.list?.push, this.list?.fit]) s && s.jump(s.target);
    this.#timers.forEach(clearTimeout);
    clearInterval(this.ticking);
    clearTimeout(this.saying);
    clearTimeout(this.warming);
    this.el.remove();
  }

  /* ---------------------------------------------------------------- small tools */

  /** A new element comes in from the first style it has (tv.css); an old one goes. */
  arrive(el) {
    el.classList.add("is-new");
  }
  leave(el, ms) {
    el.classList.add("is-out");
    this.#after(ms, () => el.remove());
  }
  #after(ms, then) {
    const timer = setTimeout(() => {
      this.#timers.delete(timer);
      then();
    }, ms);
    this.#timers.add(timer);
    return timer;
  }
  #to(spring, target, animate) {
    if (animate) {
      if (spring.target !== target) spring.to(target);
    } else if (spring.value !== target || spring.frame) spring.jump(target);
  }
  #write(el, name, value) {
    let was = this.#written.get(el);
    if (!was) this.#written.set(el, (was = {}));
    if (was[name] !== value) el.style[name] = was[name] = value;
  }
  #place(el, x, y, scale = 1) {
    this.#write(el, "transform", `translate(${u(x)}, ${u(y)})${scale === 1 ? "" : ` scale(${round(scale)})`}`);
  }
  #awake() {
    return this.#seen && !document.hidden;
  }

  #height(name) {
    return name === "raid" ? raidHeight(this.tokens) : pollHeight(this.options ?? 3, this.tokens);
  }

  /* ---------------------------------------------------------------- the words' widths */

  /** The app gives every button and mark the room its words take, in any language. */
  #measure() {
    const [T, { large, medium, body }] = [this.tokens, this.fonts];
    const chip = (text) => widthOf(text, medium) + 2 * T.chipX;
    this.words = { live: chip(t("app.live")), past: chip(t("app.past")), mark: widthOf(t("app.live"), large), behind: widthOf(`−${clock(BEHIND)}`, body), back: widthOf(t("app.back"), large) + 2 * T.compact };
    for (const { all } of Object.values(this.buttons)) {
      for (const b of all) {
        b.rest = 2 * T.member + T.icon + (b.label ? T.iconLabel + widthOf(b.label.textContent, large) : 0);
        this.#write(b.el, "width", u(b.rest + 2 * T.grow));
      }
    }
  }
  /** How wide a row of buttons is, live with as much of the heart as there is. */
  #group(row, heart) {
    const { all } = this.buttons[row];
    return all.reduce((sum, b) => sum + b.rest + this.tokens.gap, -this.tokens.gap) + (row === "live" ? (this.tokens.control + this.tokens.gap) * heart : 0);
  }
  /** The player as it will be when the springs have come to rest: what layout.js asks for. */
  #settled() {
    const [beside, shown, right, live, behind] = ["beside", "shown", "side", "live", "behind"].map((name) => this.m[name].target);
    return { beside: beside * shown, shown, left: CHAT * shown * (1 - right), end: W - CHAT * shown * right, live, behind };
  }
  /** The names' and titles' room where they are going: what doesn't fit ends in an ellipsis. */
  #fit() {
    const [{ m, $ }, T] = [this, this.tokens];
    const v = this.#settled();
    const row = v.live > 0.5 ? "live" : "past";
    const { text, title, name } = controls(v, { ...this.words, group: this.#group(row, m.heart.target) }, T);
    this.#write($.name, "width", u(text.width / name.k));
    this.#write($["title-over"], "width", u(text.width));
    this.#write($.meta, "width", u(text.width));
    this.#write($.title, "width", u(Math.max(0, W - CHAT - T.page - (title.x - v.left - T.margin))));
  }

  /* ---------------------------------------------------------------- a change */

  #go(next, animate) {
    const was = this.#s;
    this.#s = next;
    // With less motion every change is there at once; another screen or stream comes in with a short fade.
    if (animate && reduced()) {
      animate = false;
      if (was.screen !== next.screen || (next.screen !== "following" && was.channel !== next.channel)) this.$.screen.animate({ opacity: [0, 1] }, 160);
    }
    if (!animate) this.el.classList.add("is-now");
    this.#changing = true; // painted once, at its end
    this.#render(was, next, animate);
    this.#changing = false;
    this.#paint();
    if (!animate) {
      // One look at the styles, for what is there at once. A change that moves asks for none: it costs no frame.
      void this.el.offsetWidth;
      this.el.classList.remove("is-now");
    }
    this.zapping = 0;
    this.#fetch();
    const light = channelOf(next.channel).brand;
    if (light !== this.#light) {
      this.#light = light;
      this.dispatchEvent(new CustomEvent("light", { detail: { light, channel: next.channel } }));
    }
    this.dispatchEvent(new CustomEvent("change", { detail: this.state }));
  }

  #render(was, s, animate) {
    const watching = s.screen !== "following";
    const wasWatching = this.el.classList.contains("is-watching");
    const { m } = this;
    const hiddenBefore = !wasWatching && m.open.value < 0.004 && !m.open.frame;
    if (!watching || !wasWatching) this.#build();

    // Following
    if (this.#home) {
      const returning = !watching && wasWatching;
      this.#home.cards.forEach((card, i) => {
        const on = i === s.focus;
        card.el.classList.toggle("is-on", on);
        this.#to(card.f, on ? 1 : 0, animate && !returning && !wasWatching);
      });
    }
    if (watching && !wasWatching) {
      const index = CHANNELS.findIndex((c) => c.login === s.channel);
      if (!hiddenBefore && (index !== this.#slot || this.#pics.at(-1)?.login !== s.channel)) {
        // Another card opens while the last one's picture is still on its way back: that one fades where it is.
        const ghost = copy(this.$.video);
        this.$.video.before(ghost);
        this.#home.cards[this.#slot].el.classList.remove("is-away");
        void ghost.offsetWidth;
        ghost.classList.remove("is-on");
        this.#after(200, () => ghost.remove());
        m.open.jump(0);
      }
      this.#slot = index;
      if (animate) {
        const { el } = this.#home.cards[index];
        const numbers = make(`<div class="xtv-numbers" style="left:${el.style.left};top:${el.style.top}"></div>`);
        numbers.append(...[...el.querySelectorAll(".xtv-viewers, .xtv-uptime")].map((n) => n.cloneNode(true)));
        this.$.video.after(numbers);
        this.#after(160, () => numbers.remove());
      }
    }
    if (!watching && wasWatching) this.#slot = s.focus;
    this.el.classList.toggle("is-watching", watching);
    this.el.classList.toggle("is-opening", watching && !wasWatching && animate);
    if (watching && !wasWatching && animate) this.#after(500, () => this.el.classList.remove("is-opening"));

    // The video, and where everything is around it: unseen, it is there at once.
    const seen = animate && !hiddenBefore;
    if (watching) {
      const chat = s.chat;
      const there = chat.place !== "hidden";
      if (there) {
        const slides = seen && m.shown.value > 0.01;
        this.#to(m.beside, chat.place === "beside" ? 1 : 0, slides);
        this.#side(chat.side === "right" ? 1 : 0, slides);
      }
      this.#to(m.shown, there ? 1 : 0, seen);
      this.#pictureOf(was, s, seen, wasWatching);
      this.#words(s, seen, was);
      this.#lines(s, seen);
    }
    this.#to(m.open, watching ? 1 : 0, animate);
    this.$.chrome.classList.toggle("is-on", watching && s.controls);
    this.$.shade.classList.toggle("is-on", s.controls);
    this.#over(was, s, seen, watching);
  }

  /** The column's side: the two of them and the video are one strip, that slides by the column's width. */
  #side(to, animate) {
    const { side } = this.m;
    if (side.target === to) return;
    const chat = this.$.chat;
    if (animate) {
      if (!this.ghost) {
        this.ghost = copy(chat);
        this.#written.set(this.ghost, {});
        chat.before(this.ghost);
      } else this.ghost.classList.toggle("is-left", side.target === 0);
      this.ghost.right = side.target === 1;
    }
    chat.classList.toggle("is-left", to === 0);
    this.#to(side, to, animate);
  }

  #pictureOf(was, s, animate, wasWatching) {
    const top = this.#pics.at(-1);
    if (top?.login === s.channel) return;
    const c = channelOf(s.channel);
    const el = make(`<div class="xtv-pic"><img alt="" decoding="sync" data-src="${c.card}"><img class="xtv-full" alt=""></div>`);
    const pic = { el, login: s.channel, way: 0, x: new SpringValue(0, () => this.#slide()) };
    this.$.pics.append(el);
    const going = this.zapping || (was.raid && was.raid.to === s.channel ? 1 : 0);
    if (!animate || !top || !wasWatching) {
      this.#pics.forEach((p) => p.el.remove());
      this.#pics = [pic];
    } else {
      this.#pics.push(pic);
      if (going) {
        pic.way = going;
        pic.x.jump(1);
        pic.x.to(0);
      } else {
        this.arrive(el);
        this.#after(380, () => this.#under(pic));
      }
    }
    this.#slide();
  }
  /** The new stream slides in over the last one, that gives way and dims. */
  #slide() {
    for (let i = this.#pics.length - 1, cover = 0, way = 0; i >= 0; i--) {
      const pic = this.#pics[i];
      const x = Math.max(0, pic.x.value) * pic.way * 100 - cover * way * 28;
      pic.el.style.transform = x ? `translateX(${round(x)}%)` : "";
      pic.el.style.opacity = cover ? round(1 - 0.55 * cover) : "";
      if (pic.way) [cover, way] = [clamp(1 - pic.x.value), pic.way];
    }
    const last = this.#pics.at(-1);
    if (last?.way && !last.x.frame && last.x.value === 0) this.#under(last);
  }
  #under(pic) {
    const at = this.#pics.indexOf(pic);
    if (at > 0) this.#pics.splice(0, at).forEach((p) => (p.x.frame && p.x.jump(0), p.el.remove()));
  }

  #words(s, animate, was) {
    const c = channelOf(s.channel);
    const past = s.screen === "past";
    const about = PAST[c.login];
    const { slots, m, $ } = this;
    if (was.channel !== s.channel || was.screen !== s.screen) this.passed = 0;
    const uptime = this.#uptime();
    const title = past ? about.title : c.title;
    // An ad break has moved the player to the recording: the bar is the recording's, at its end, with the way back to live.
    const behind = !past && !!s.chip;
    slots.badge.set(t(past ? "app.past" : "app.live"), animate, past ? "is-past" : "");
    slots.title.set(title, animate);
    slots["title-over"].set(title, animate);
    slots.name.set(c.login, animate);
    slots.meta.set(past ? `${t("app.days", { n: about.days })} · ${t("app.views", { n: count(about.views) })}` : this.#meta(), animate);
    slots.end.set(past ? "" : behind ? `−${clock(BEHIND)}` : t("app.live"), animate, past || behind ? "" : "is-live");
    slots.total.set(past ? clock(about.length) : "", animate);
    if (past && was.screen === "past" && was.channel === s.channel) slots.time.count(clock(s.position * about.length));
    else slots.time.set(past ? clock(s.position * about.length) : behind ? clock(secondsOf(uptime) - BEHIND) : uptime, animate);
    slots.face.set(c.initial, animate);
    const tone = tones(c.brand);
    $.face.style.setProperty("--xtv-shape", tone.shape);
    $.face.style.setProperty("--xtv-on-shape", tone.onShape);
    const shape = shapeOf(c.login);
    if (this.faceTo !== shape) {
      this.faceFrom = m.face.value === 1 ? this.faceTo : morph(this.faceFrom, this.faceTo, clamp(m.face.value));
      this.faceTo = shape;
      if (animate) {
        m.face.jump(0);
        m.face.to(1);
      } else m.face.jump(1);
    }
    this.#to(m.live, past ? 0 : 1, animate);
    this.#to(m.behind, behind ? 1 : 0, animate);
    this.#to(m.heart, s.heart ? 1 : 0, animate);
    this.#to(m.at, clamp(s.position), animate && was.screen === "past");
    const focus = focused(s);
    this.#to(m.bar, focus === "bar" ? 1 : 0, animate);
    $.bar.classList.toggle("is-on", focus === "bar");
    $.stay.classList.toggle("is-on", focus === "stay");
    for (const [row, { el, all }] of Object.entries(this.buttons)) {
      const on = row === (past ? "past" : "live");
      el.classList.toggle("is-on", on);
      for (const b of all) {
        const lit = on && b.name === focus;
        b.el.classList.toggle("is-on", lit);
        this.#to(b.lit, lit ? 1 : 0, animate);
      }
    }
    const speed = this.buttons.past.all.find((b) => b.name === "speed").label;
    if (speed.textContent !== `${s.speed}×`) {
      speed.textContent = `${s.speed}×`;
      this.#measure();
    }
    // The streams before and after this one, where Left and Right lead.
    neighbours(c.login).forEach((to, i) => {
      const arrow = this.arrows[i];
      arrow.classList.toggle("is-on", !past && !!to);
      if (!to || past) return;
      arrow.querySelector(".xtv-avatar path").setAttribute("d", shapeOf(to.login));
      arrow.querySelector("span").textContent = to.initial;
      arrow.querySelector("b").textContent = to.login;
    });
    this.#fit();
  }

  /** How long the stream has been going: from what it says when it opens, on by the seconds it has been watched `live`. */
  #uptime() {
    const from = this.#s.uptime ?? channelOf(this.#s.channel).uptime;
    return this.passed ? clock(secondsOf(from) + this.passed) : from;
  }
  #meta() {
    const c = channelOf(this.#s.channel);
    return [c.category, t("app.viewers", { n: count(c.viewers) }), this.#uptime()].join("  ·  ");
  }

  #lines(s, animate) {
    const { chat, $ } = { chat: s.chat, $: this.$ };
    const there = chat.place !== "hidden";
    const style = () => {
      if (there) for (const place of ["beside", "see-through", "solid"]) $.chat.classList.toggle(`is-${place}`, chat.place === place);
      $.chat.style.setProperty("--xtv-chat-size", TEXT_SIZES[chat.size]);
    };
    const now = [there ? chat.place : this.styled?.split(",")[0], chat.size].join();
    const before = this.styled;
    this.styled = now;
    if (this.list?.login === s.channel) {
      if (now !== before) this.list.restyle(style, animate);
      return;
    }
    style();
    this.#quiet();
    if (this.list) animate ? this.leave(this.list.el, 220) : this.list.el.remove();
    this.list = new List(this, s.channel, !animate);
    $["chat-view"].append(this.list.el);
    if (this.#live) this.#talk(1400);
  }

  /** The chip, the points, the poll and the raid. */
  #over(was, s, animate, watching) {
    const { $, m } = this;
    this.#to(m.chip, watching && s.chip ? 1 : 0, animate);
    $.chip.classList.toggle("is-on", watching && !!s.chip);

    // The points spring in from their left and fade away; the next ones spring in again.
    const points = watching && !!s.points;
    $.points.classList.toggle("is-on", points);
    if (points) this.#to(m.points, 1, animate);
    else if (!animate) m.points.jump(0);
    else if (m.points.target) this.#after(200, () => !this.#s.points && m.points.jump(0));

    const raid = watching ? s.raid : null;
    const poll = watching && s.poll && !raid;
    if (poll) {
      const { title, options, votes, left = LEFT } = pollOf(s.channel, s.poll);
      const key = JSON.stringify([title, options]);
      if (this.polled !== key || !was.poll) {
        const same = this.polled === key;
        this.polled = key;
        this.pollLeft = left;
        this.options = options.length;
        $.poll.querySelector(".xtv-poll-title").textContent = quote(title);
        $.poll.querySelector(".xtv-votes").textContent = t("app.votes", { n: grouped(votes) });
        const row = ([name, part]) => `<span>${quote(name)}</span><b>${share(part)}</b>`;
        if (!same) $.poll.querySelector(".xtv-options").innerHTML = options.map((option, i) => `<div class="xtv-option" style="--xtv-share:${option[1]}%;--xtv-nth:${i}"><div>${row(option)}</div><div class="xtv-share">${row(option)}</div></div>`).join("");
      }
      // The column takes the card first, then the votes are counted.
      if (animate) this.#after(200, () => this.#s.poll && $.poll.classList.add("is-counted"));
      else $.poll.classList.add("is-counted");
    } else if (!animate) $.poll.classList.remove("is-counted");
    this.#to(m.poll, poll ? 1 : 0, animate);

    if (raid) {
      if (raid.left !== was.raid?.left || raid.to !== was.raid?.to || this.left === undefined) this.left = Math.max(0, Math.round(raid.left ?? LEFT));
      const c = channelOf(raid.to) ?? CHANNELS[5];
      if (this.raidTo !== c.login) {
        this.raidTo = c.login;
        $.raid.querySelector("path").setAttribute("d", shapeOf(c.login));
        $.raid.querySelector("span").textContent = c.initial;
        $.raid.querySelector(".xtv-raid-name").textContent = c.login;
        $.raid.querySelector(".xtv-raid-meta").textContent = `${c.category} · ${t("app.viewers", { n: count(c.viewers) })}`;
      }
    } else this.left = undefined;
    this.#to(m.raid, raid ? 1 : 0, animate);
    this.#count();
    this.#tick();
  }

  /* ---------------------------------------------------------------- one frame */

  #paint() {
    if (this.#changing) return;
    const { m, $, tokens: T } = this;
    const open = m.open.value;
    const taken = CHAT * m.shown.value;
    const beside = m.beside.value * m.shown.value;
    const right = m.side.value;
    const [left, end] = [taken * (1 - right), W - taken * right];
    const s = this.#s;
    const watching = s.screen !== "following";

    // The video: from the card's picture to its frame.
    const frame = videoFrame(beside, right);
    const from = card(this.#slot, T);
    const k = mix(T.cardWidth, frame.width, open) / W;
    this.#place($.video, mix(from.x, frame.x, open), mix(from.y, frame.y, open), k);
    const rest = clamp(1 - open);
    this.#write($.video, "clipPath", rest < 0.0005 ? "none" : `inset(0 round ${u((T.previewCorner * rest) / k)})`);
    $.video.classList.toggle("is-on", watching || open > 0.004);
    this.#home?.cards.forEach((c, i) => c.el.classList.toggle("is-away", i === this.#slot && (watching || open > 0.004)));
    this.el.classList.toggle("is-moving", !!(m.open.frame || m.beside.frame || m.shown.frame || m.side.frame));
    this.#write($.shade, "opacity", round(clamp(beside) * clamp(open)));
    this.#write($.scrim, "opacity", round(clamp(1 - beside)));

    // The controls: their places beside the chat and with the whole screen, and anything between.
    const v = { beside, shown: m.shown.value, left, end, live: m.live.value, behind: clamp(m.behind.value) };
    const at = controls(v, { ...this.words, group: 0 }, T);
    this.#place($.badge, at.badge.x, at.badge.y);
    this.#place($.title, at.title.x, at.title.y);
    this.#write($.title, "opacity", round(clamp(beside * 2 - 1)));
    this.#place($.face, at.face.x, at.face.y, at.face.size / T.pictureLarge);
    this.#place($.name, at.text.x, at.name.y, at.name.k);
    this.#place($["title-over"], at.text.x, at.over.y);
    this.#write($["title-over"], "opacity", round(clamp(1 - beside * 2)));
    this.#place($.meta, at.text.x, at.meta.y);
    // On its way the channel crosses the bar: there it is not seen.
    const across = round(clamp(Math.abs(beside - 0.7) / 0.2 - 0.3));
    for (const el of [$.face, $.name, $.meta]) this.#write(el, "opacity", across);
    if (this.painted !== m.face.value || this.paintedTo !== this.faceTo) {
      this.painted = m.face.value;
      this.paintedTo = this.faceTo;
      $.path.setAttribute("d", m.face.value === 1 ? this.faceTo : morph(this.faceFrom, this.faceTo, m.face.value));
    }

    for (const name of ["time", "end", "total"]) this.#place($[name], at[name].x, at[name].y, at[name].k);
    this.#place($.back, at.back.x, at.back.y);
    this.#write($.back, "visibility", v.behind < 0.004 ? "hidden" : "inherit");
    this.#write($["back-pill"], "opacity", round(clamp(v.behind * 1.6 - 0.6)));
    this.#write($["back-pill"], "clipPath", `inset(0 0 0 ${u(this.words.back * 0.6 * (1 - v.behind))} round ${u(T.bar / 2)})`);
    const { x, y, length } = at.bar;
    const focus = m.bar.value;
    const thumb = length * mix(m.at.value, 1, v.live);
    this.#place($.bar, x, y);
    this.#write($.wave, "clipPath", `inset(${u(-T.thumb)} ${u(W - thumb)} ${u(-T.thumb)} ${u(-T.thumb)})`);
    this.#write($.rest, "clipPath", `inset(0 ${u(W - length)} 0 ${u(Math.min(thumb + T.waveGap, length))} round ${u(T.waveStroke / 2)})`);
    this.#write($.thumb, "transform", `translateX(${u(thumb - T.thumbLit / 2)})`);
    this.#write($.thumb, "clipPath", `inset(${u(((T.thumbLitHeight - T.thumbHeight) / 2) * (1 - focus))} ${u(((T.thumbLit - T.thumb) / 2) * (1 - focus))} round ${u(T.thumbLit / 2)})`);
    this.#place(this.arrows[0], at.arrows.left, at.arrows.y);
    this.#place(this.arrows[1], at.arrows.right, at.arrows.y);

    const heart = clamp(m.heart.value);
    for (const [row, { el, all }] of Object.entries(this.buttons)) {
      const place = buttonsAt({ ...v, live: row === "live" ? 1 : 0 }, this.#group(row, heart), T);
      this.#place(el, place.x, place.y);
      if (row === "live") {
        this.#place($.heart, this.#group(row, 0) + T.gap, 0);
        this.#write($.heart, "opacity", this.#s.heart === "room" ? 0 : round(heart));
      }
      const outer = T.control / 2;
      group(all.map((b) => b.rest), all.map((b) => b.lit.value), T).forEach((is, i) => {
        const b = all[i];
        const spare = (b.rest + 2 * T.grow - is.width) / 2;
        const inner = clamp(mix(T.inner, outer, b.lit.value), 0, outer);
        const [a, z] = [i ? inner : outer, i === all.length - 1 ? outer : inner];
        this.#place(b.el, is.x - spare, 0);
        this.#write(b.el, "clipPath", `inset(0 ${u(spare)} round ${u(a)} ${u(z)} ${u(z)} ${u(a)})`);
      });
    }

    // The chip and the points, over what the chat leaves of the video.
    this.#place($["chip-place"], at.chip.x, at.chip.y);
    this.#write($.chip, "transform", `translateY(${u(-T.pointsTop * (1 - m.chip.value))})`);
    this.#place($.points, left + T.pointsLeft, Math.max(frame.y + T.pointsTop, T.pointsLeft), mix(POINTS_FROM, 1, m.points.value));

    // The column.
    const seen = taken * Math.max(0, open);
    const put = (el, onRight) => {
      this.#place(el, onRight ? W - seen * right : seen * (1 - right) - CHAT, 0);
      el.classList.toggle("is-on", seen > 1);
    };
    put($.chat, s.chat.side === "right");
    if (this.ghost) {
      if (m.side.frame) put(this.ghost, this.ghost.right);
      else {
        this.ghost.remove();
        this.ghost = null;
      }
    }
    let top = 0;
    for (const name of ["poll", "raid"]) {
      const v = m[name].value;
      const height = T.cardTop + this.#height(name) + T.cardGap;
      const el = $[name];
      el.classList.toggle("is-on", v > 0.004);
      if (v > 0.004) {
        this.#write(el, "transform", `translateY(${u(-height * (1 - v))})`);
        top = Math.max(top, height * v);
      } else if (name === "poll") el.classList.remove("is-counted");
    }
    this.#write($["chat-view"], "clipPath", top > 0.5 ? `inset(${u(top)} 0 0 0)` : "none");
  }

  /* ---------------------------------------------------------------- Following, built when it is first needed */

  #build() {
    if (this.#home) return;
    const T = this.tokens;
    const at = (index) => `left:${u(card(index, T).x)};top:${u(card(index, T).y)}`;
    const cards = CHANNELS.map((c, i) => {
      const tone = tones(c.brand);
      return `<div class="xtv-card" data-card="${i}" style="${at(i)};--xtv-brand:${c.brand};--xtv-container:${tone.container};--xtv-shape:${tone.shape};--xtv-on-shape:${tone.onShape};--xtv-text:${tone.text}">
        <div class="xtv-card-glow"></div><div class="xtv-card-back"></div>
        <div class="xtv-shot"><img alt="" decoding="async" data-src="${c.card}"><div class="xtv-viewers">${count(c.viewers)}</div><div class="xtv-uptime">${c.uptime}</div></div>
        ${avatar(SHAPES.circle, c.initial)}
        <div class="xtv-card-text"><div class="xtv-card-name">${c.login}</div><div class="xtv-card-title">${quote(c.title)}</div><div class="xtv-card-category">${c.category}</div></div></div>`;
    });
    // The focus is on a card, so nothing up here has the light pill: this screen's icon is bright, the others are not.
    const nav = ["following", "browse", "search", "settings"].map((name) => `<div>${icon(name)}</div>`).join("");
    const tabs = ["live", "videos", "channels"].map((name) => `<div class="xtv-tab">${t(`app.tab.${name}`)}</div>`).join("");
    const el = make(`<div class="xtv-home">
      <div class="xtv-top-row"><div class="xtv-heading">${t("app.following")}</div><div class="xtv-count">${shapeSvg(SHAPES.sunny)}<span>${CHANNELS.length + 1}</span></div><div class="xtv-live-word">${t("app.following.count")}</div></div>
      <div class="xtv-nav">${nav}<div>${avatar(SHAPES.circle, "G")}</div></div>
      <div class="xtv-tabs">${tabs}</div>
      ${cards.join("")}<div class="xtv-shot" style="${at(CHANNELS.length)}"><img alt="" decoding="async" data-src="${picture("card/harbor")}"></div></div>`);
    this.$.screen.prepend(el);
    this.#home = { el, cards: [...el.querySelectorAll(".xtv-card")].map((el, i) => {
      const [back, path] = [".xtv-card-back", "path"].map((q) => el.querySelector(q));
      const own = shapeOf(CHANNELS[i].login);
      const paint = (f) => {
        // The container grows out of the card, and may go past its end: it is one more inset larger than it needs.
        back.style.clipPath = `inset(${u(T.focusInset * (2 - f))} round ${u(T.cardCorner)})`;
        path.setAttribute("d", f === 0 ? SHAPES.circle : f === 1 ? own : morph(SHAPES.circle, own, f));
      };
      paint(0);
      return { el, f: new SpringValue(0, paint) };
    }) };
  }

  #click(event) {
    const card = event.target.closest?.("[data-card]");
    if (card && this.#s.screen === "following") {
      this.set({ focus: +card.dataset.card });
      this.open();
    } else if (event.target.closest?.(".xtv-stay") && this.#s.raid) {
      this.set({ raid: null });
      this.dispatchEvent(new CustomEvent("stay"));
    }
  }

  /* ---------------------------------------------------------------- pictures, when they are near */

  #fetch() {
    if (!this.#near) return;
    const s = this.#s;
    const watching = s.screen !== "following";
    // Coming straight to a player, Following's own cards can wait until it goes back.
    for (const img of this.el.querySelectorAll(watching ? ":is(.xtv-pic, .xtv-list) img[data-src]" : "img[data-src]")) {
      img.src = img.dataset.src;
      img.removeAttribute("data-src");
    }
    for (const pic of this.#pics) {
      const full = pic.el.lastElementChild;
      if (full.src) continue;
      const got = pictureOf(pic.login);
      const show = () => {
        full.src = got.src;
        full.decode().then(() => full.classList.add("is-ready"), () => {});
      };
      if (got.ready) {
        full.src = got.src;
        full.style.transition = "none";
        full.classList.add("is-ready");
      } else got.done.then(show);
    }
    // The focused card's video picture, once the focus has stopped there and its own picture has come.
    clearTimeout(this.warming);
    if (!watching) {
      const img = this.#home.cards[s.focus].el.querySelector("img");
      this.warming = setTimeout(() => (img.complete ? pictureOf(s.channel) : img.addEventListener("load", () => this.#s.channel === s.channel && pictureOf(s.channel), { once: true })), 250);
    }
  }

  /* ---------------------------------------------------------------- time: only while it is looked at */

  #see(seen) {
    const was = this.awake;
    this.#seen = seen;
    this.awake = this.#awake();
    if (this.awake === was) return;
    if (!this.awake) this.#quiet();
    else if (this.#live) this.#talk(900);
    this.#tick();
  }

  #quiet() {
    clearTimeout(this.saying);
    this.saying = 0;
    for (; this.#queue > 0; this.#queue--) this.list?.add(false);
  }

  #talk(wait) {
    clearTimeout(this.saying);
    this.saying = setTimeout(() => {
      this.saying = 0;
      if (!this.list || this.#s.screen === "following") return void (this.#queue = 0);
      const asked = this.#queue > 0;
      if (asked) this.#queue--;
      else if (!this.#live) return;
      this.list.add(true);
      if (this.#queue) this.#talk([620, 860, 540, 780][this.list.talk.turn % 4]);
      else if (this.#live) this.#talk(1500 + ((this.list.talk.turn * 617) % 1500));
    }, wait);
  }

  #tick() {
    const s = this.#s;
    const playing = this.#live && s.screen === "player" && !s.chip;
    const on = this.#awake() && s.screen !== "following" && (playing || (s.raid && s.raid.ticks !== false && this.left > 0) || (s.poll && s.poll.ticks !== false && !s.raid && this.pollLeft > 0));
    if (!on) {
      clearInterval(this.ticking);
      this.ticking = 0;
    } else if (!this.ticking) this.ticking = setInterval(() => {
      if (this.#live && this.#s.screen === "player" && !this.#s.chip) {
        this.passed = (this.passed ?? 0) + 1;
        this.slots.time.count(this.#uptime());
        this.slots.meta.count(this.#meta());
      }
      const raiding = this.#s.raid && this.#s.raid.ticks !== false && this.left > 0;
      if (raiding) this.left--;
      else if (!this.#s.raid && this.#s.poll && this.#s.poll.ticks !== false && this.pollLeft > 0) this.pollLeft--;
      this.#count();
      if (raiding && this.left === 0) {
        const { to, follow } = this.#s.raid;
        this.dispatchEvent(new CustomEvent("raid", { detail: { to } }));
        if (follow) this.#after(900, () => this.#s.raid?.to === to && this.set({ channel: to, raid: null }));
      }
      this.#tick();
    }, 1000);
  }
  #count() {
    const { $ } = this;
    if (this.left !== undefined) $["raid-head"].textContent = this.left > 0 ? t("app.raid", { t: clock(this.left) }) : t("app.raid.now");
    if (this.pollLeft !== undefined) $["poll-head"].textContent = this.pollLeft > 0 ? t("app.poll", { t: clock(this.pollLeft) }) : t("app.poll.over");
  }
}

export const createTv = (host, options) => new Tv(host, options);
