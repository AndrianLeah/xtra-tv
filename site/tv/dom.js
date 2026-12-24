// Small tools the TV's files share.
import { LANG } from "../shared/words.js";

export const round = (v) => Math.round(v * 1000) / 1000;
/** A length of the app's 1920 x 1080 frame, at the size the TV has here (`--u`, tv.css). */
export const u = (v) => `calc(${round(v)} * var(--u))`;

export function make(html) {
  const box = document.createElement("template");
  box.innerHTML = html.trim();
  return box.content.firstElementChild;
}
export const quote = (text) => text.replaceAll("'", "’");

const two = (n) => String(n).padStart(2, "0");
/** A length as the app writes it (Format.kt, formatDuration): 4:12:08, or 0:30 under an hour. */
export const clock = (seconds) => {
  const s = Math.max(0, Math.round(seconds));
  const minutes = Math.floor(s / 60) % 60;
  return s < 3600 ? `${minutes}:${two(s % 60)}` : `${Math.floor(s / 3600)}:${two(minutes)}:${two(s % 60)}`;
};
export const secondsOf = (time) => time.split(":").reduce((sum, part) => sum * 60 + Number(part), 0);

/** "48.1K" as the app writes it in the page's language: "48,1K" in Italian (Format.kt). */
const POINT = ["en", "ja", "ko", "zh-CN", "zh-TW"].includes(LANG);
export const count = (text) => (POINT ? text : text.replace(".", ","));
let whole, percent;
export const grouped = (n) => (whole ??= new Intl.NumberFormat(LANG)).format(n);
export const share = (n) => (percent ??= new Intl.NumberFormat(LANG, { style: "percent" })).format(n / 100);
