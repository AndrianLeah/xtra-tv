// One stream's chat: its lines from the bottom up, each new one pushing the others, and the same lines at another size.
import { EMOTES } from "../shared/channels.js";
import { SpringValue, reduced } from "../shared/motion.js";
import { BADGES, MOVES, NAMES } from "./content.js";
import { clamp } from "../shared/numbers.js";
import { make, quote, round, u } from "./dom.js";
import { H, W } from "./layout.js";
import { Talk, opening } from "./talk.js";

/** How much of a line's words is seen while they change size (g goes from 1 to 0), from `words` of them on. */
const shown = (words, g) => words + (1 - words) * clamp(1.15 - g * 1.3);
/** On how many rows a line's words are. */
const rowsOf = (el) => el.querySelector(".xtv-said")?.getClientRects().length;

export class List {
  constructor(tv, login, instant) {
    this.tv = tv;
    this.login = login;
    this.el = make(`<div class="xtv-list"></div>`);
    this.push = new SpringValue(0, () => this.paint());
    this.fit = new SpringValue(1, () => this.paint());
    const lines = opening(login, tv.raiding);
    this.talk = new Talk(login, lines);
    this.el.append(...lines.map((line) => this.line(...line)));
    if (!instant) tv.arrive(this.el);
  }
  line(who, said, moving = false) {
    if (said === null) return make(`<div class="xtv-line xtv-notice"><div>${who} gifted 5 subs to the community</div></div>`);
    const [, words, emote] = /^(.*?)\s*(?::([\w-]+):)?$/.exec(said);
    const name = emote && !moving ? emote.replace("-anim", "") : emote;
    const badge = BADGES[who] ? `<i class="xtv-chat-badge ${BADGES[who]}"></i> ` : "";
    const picture = name ? `<img class="xtv-emote" alt="" ${this.tv.near ? "" : "data-"}src="${EMOTES[name]}">` : "";
    const line = make(`<div class="xtv-line">${badge}<span class="xtv-who" style="color:${NAMES[who]}">${who}</span> <span class="xtv-said">${[quote(words), picture].filter(Boolean).join(" ")}</span></div>`);
    // An emote moves for some turns, then stands still.
    if (name?.endsWith("-anim")) setTimeout(() => { if (line.isConnected) line.querySelector("img").src = EMOTES[name.replace("-anim", "")]; }, MOVES[name] ?? 2100);
    return line;
  }
  add(animate) {
    const line = this.line(...this.talk.next(this.tv.raiding), !reduced());
    this.el.append(line);
    // One look at the layout per message: how much it pushes, and what it pushed out of sight.
    const unit = this.tv.el.clientWidth / W || 1;
    const gap = parseFloat(getComputedStyle(this.el).rowGap) / unit;
    const taken = (el) => el.offsetHeight / unit + gap;
    let all = this.el.offsetHeight / unit;
    const more = taken(line);
    if (animate) {
      this.tv.arrive(line);
      if (!reduced()) {
        this.push.value += more;
        this.push.onChange();
        this.push.to(0);
      }
    }
    for (let first = this.el.firstElementChild; first && all - taken(first) > H + this.push.value; first = this.el.firstElementChild) {
      all -= taken(first);
      first.remove();
    }
  }
  paint() {
    const g = 1 - this.fit.value;
    const still = !this.fit.frame && Math.abs(g) < 0.0005;
    this.el.style.transform = Math.abs(this.push.value) < 0.01 ? "" : `translateY(${u(this.push.value)})`;
    for (const { el, notice, dy, k, taller, words } of this.moved ?? []) {
      const size = round(1 + (k - 1) * g);
      if (notice) {
        // Its box keeps the column's width: only its words grow, and its foot follows them.
        el.style.transform = still ? "" : `translateY(${u(dy * g)})`;
        el.style.clipPath = still ? "" : `inset(0 0 ${u(Math.max(0, taller * g))} 0 round ${u(this.tv.tokens.inner)})`;
        el.firstElementChild.style.transform = still ? "" : `scale(${size})`;
        continue;
      }
      el.style.transform = still ? "" : `translateY(${u(dy * g)}) scale(${size})`;
      const emote = el.querySelector(".xtv-emote");
      // An emote is as large beside any text; words that break elsewhere come back in.
      if (emote) emote.style.transform = still ? "" : `scale(${round(1 / size)})`;
      if (words < 1) el.querySelector(".xtv-said").style.opacity = still ? "" : round(shown(words, g));
    }
    if (still) this.moved = null;
  }
  /** Changes the text's size or the column's foot: every line goes from where it is to where it will be. */
  restyle(change, animate) {
    if (!animate) {
      change();
      return void this.fit.jump(1);
    }
    const unit = this.tv.el.clientWidth / W || 1;
    const g = 1 - this.fit.value;
    const was = new Map((this.moved ?? []).map((line) => [line.el, line]));
    const sizeOf = () => parseFloat(getComputedStyle(this.el).fontSize) / unit;
    const topOf = (el) => (this.el.offsetTop + el.offsetTop) / unit;
    const heightOf = (el) => el.offsetHeight / unit;
    const lines = [...this.el.children];
    const size = sizeOf();
    const before = lines.map((el) => {
      const now = was.get(el);
      return { top: topOf(el) + (now ? now.dy * g : 0), k: now ? 1 + (now.k - 1) * g : 1, height: heightOf(el) - (now?.notice ? now.taller * g : 0), rows: rowsOf(el), seen: now ? shown(now.words, g) : 1 };
    });
    change();
    const to = sizeOf();
    this.moved = lines.map((el, i) => {
      const { top, k, height, rows, seen } = before[i];
      return { el, notice: rows === undefined, dy: top - topOf(el), k: (k * size) / to, taller: heightOf(el) - height, words: rowsOf(el) === rows ? seen : 0 };
    });
    this.fit.jump(0);
    this.fit.to(1);
  }
}
