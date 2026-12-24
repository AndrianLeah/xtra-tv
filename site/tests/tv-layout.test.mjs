import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import { group } from "../shared/numbers.js";
import { buttonsAt, card, controls, tokensOf, videoFrame } from "../tv/layout.js";

const css = readFileSync(new URL("../tv/app-tokens.css", import.meta.url), "utf8");
const T = tokensOf((name) => css.match(new RegExp(`${name}: ([^;]+);`))?.[1]);
const rounded = (o) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, Math.round(v * 100) / 100]));
/** The words' widths over the video, in the app's px: beside the chat they are 20/24 of it. */
const WORDS = { live: 70, past: 172, mark: 54, behind: 60, back: 122, group: 420 };
const BESIDE = { beside: 1, shown: 1, left: 0, end: 1440, live: 1, behind: 0 };
const OVER = { ...BESIDE, beside: 0, shown: 0, end: 1920 };

test("every token of the layout is the app's", () => {
  assert.ok(Object.keys(T).length > 40);
  assert.deepEqual(Object.entries(T).filter(([, v]) => !Number.isFinite(v)), []);
});

test("the video is centred in what the chat beside it leaves", () => {
  assert.deepEqual(videoFrame(1, 1), { x: 0, y: 135, width: 1440, height: 810 });
  assert.deepEqual(videoFrame(1, 0), { x: 480, y: 135, width: 1440, height: 810 });
  assert.deepEqual(videoFrame(0, 1), { x: 0, y: 0, width: 1920, height: 1080 });
});

test("Following's cards are in the app's grid", () => {
  assert.deepEqual([0, 3, 5].map((i) => card(i, T)), [{ x: 116, y: 300 }, { x: 1406, y: 300 }, { x: 546, y: 672 }]);
});

test("the focused button of a group takes its room from the others", () => {
  assert.deepEqual(group([154, 202, 86], [1, 0, 0], T), [{ x: 0, width: 182 }, { x: 190, width: 188 }, { x: 386, width: 72 }]);
  const wide = (lit) => { const all = group([154, 202, 86], lit, T); return all[2].x + all[2].width; };
  for (const lit of [[0, 0, 0], [0, 1, 0], [0.4, 0.7, 0], [1.1, -0.1, 0]]) assert.ok(Math.abs(wide(lit) - 458) < 1e-9, `${lit}`);
});

test("beside the chat the title, the bar and the band are where the app has them", () => {
  const at = controls(BESIDE, WORDS, T);
  assert.deepEqual(rounded(at.badge), { x: 56, y: 44 });
  assert.deepEqual(rounded(at.title), { x: 150, y: 47 }, "the design's slot for LIVE, then 16");
  assert.deepEqual(rounded(at.face), { x: 48, y: 984, size: 88 });
  assert.equal(at.text.x, 152);
  assert.deepEqual([at.name.y, at.meta.y], [991, 1039]);
  assert.deepEqual(rounded(at.bar), { x: 150, y: 932, length: 1440 - 56 - 94 - 10 - 150 });
  assert.deepEqual(rounded(buttonsAt(BESIDE, WORDS.group, T)), { x: 1384 - WORDS.group, y: 988 });
});

test("over the video everything stands on the page's margin, the live buttons in the middle", () => {
  const at = controls(OVER, WORDS, T);
  assert.deepEqual(rounded(at.badge), { x: 116, y: 72 });
  assert.deepEqual(rounded(at.face), { x: 108, y: 698, size: 88 });
  assert.deepEqual([at.text.x, at.name.y, at.over.y, at.meta.y], [212, 680, 742, 778]);
  assert.deepEqual(rounded(at.bar), { x: 236, y: 864, length: 1920 - 116 - 100 - 20 - 236 });
  assert.deepEqual(rounded(buttonsAt(OVER, WORDS.group, T)), { x: 750, y: 972 });
  assert.equal(buttonsAt({ ...OVER, shown: 1, end: 1440 }, WORDS.group, T).x, 1440 - 116 - WORDS.group, "at the end beside a chat over the video");
  const past = controls({ ...OVER, live: 0 }, WORDS, T);
  assert.deepEqual(rounded(past.face), { x: 108, y: 686, size: 112 });
  assert.equal(buttonsAt({ ...OVER, live: 0 }, WORDS.group, T).y, 968);
});

test("a longer LIVE takes its room from the bar, and moves nothing else", () => {
  const short = controls(BESIDE, WORDS, T);
  const long = controls(BESIDE, { ...WORDS, mark: 240, live: 210 }, T);
  assert.ok(Math.abs(short.bar.length - long.bar.length - (200 + 10 - 94)) < 1e-9);
  assert.equal(long.end.x, 1384);
  assert.equal(long.title.x, 56 + 210 + 16);
});

test("behind live the bar gives way to how far, and to Back to live", () => {
  const at = controls({ ...BESIDE, behind: 1 }, WORDS, T);
  assert.equal(at.back.x, 1384);
  assert.equal(at.end.x, 1384 - 122 - 20);
  assert.ok(Math.abs(at.bar.x + at.bar.length - (1384 - 122 - 20 - 50 - 20)) < 1e-9);
});

test("the arrows stand halfway up, at the bar's margins, and at their own without a chat", () => {
  assert.deepEqual(controls(BESIDE, WORDS, T).arrows, { left: 56, right: 1384, y: 496 });
  assert.deepEqual(controls({ ...BESIDE, left: 480, end: 1920 }, WORDS, T).arrows, { left: 536, right: 1864, y: 496 });
  assert.deepEqual(controls(OVER, WORDS, T).arrows, { left: 104, right: 1820, y: 496 });
});

test("the TV's files name only tokens it has", () => {
  const known = new Set(Object.keys(T));
  for (const name of ["layout.js", "tv.js", "chat-list.js", "talk.js"]) {
    const code = readFileSync(new URL(`../tv/${name}`, import.meta.url), "utf8").replace(/\/\*[\s\S]*?\*\/|\/\/.*/g, "");
    const named = [...code.matchAll(/\b(?:T|tokens)\.(\w+)/g)].map(([, token]) => token);
    assert.deepEqual(named.filter((token) => !known.has(token)), [], name);
  }
});
