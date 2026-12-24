import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import { MOMENTS, barAt, clockAt, drawn, minuteAt, momentAt, positionAt, progressAt, raidLeft, scrollOf, stopAt } from "../evening/moments.js";
import { BEATS, boxOf, cameraOf, chipBoxes } from "../evening/beats.js";

const clock = (h, m) => h * 60 + m;
const STARTS = [clock(20, 58), clock(21, 4), clock(21, 31), clock(22, 47), clock(23, 10)];
const each = [0, 1, 2, 3, 4];

test("the evening starts at 20:58, and its five moments at their times", () => {
  assert.equal(minuteAt(0), clock(20, 58));
  assert.deepEqual(each.map((i) => minuteAt(scrollOf(i))), STARTS);
  assert.deepEqual(MOMENTS.map(({ minute }) => minute), STARTS);
});

test("the page's times are the moments'", () => {
  const html = readFileSync(new URL("../parts/evening.html", import.meta.url), "utf8");
  const written = [...html.matchAll(/datetime="(\d\d):(\d\d)"/g)].map(([, h, m]) => clock(+h, +m));
  assert.deepEqual(written, [...STARTS, ...STARTS], "once beside each moment's words, once on the bar");
});

test("each stop is in its own moment, and the page's ends are in the first and the last", () => {
  for (const i of each) assert.equal(momentAt(scrollOf(i)), i);
  for (const i of each.slice(1)) assert.equal(momentAt(scrollOf(i) - 1e-9), i - 1);
  assert.equal(momentAt(-1), 0);
  assert.equal(momentAt(2), 4);
});

test("the time never goes back, on the clock or on the bar", () => {
  for (let i = 1; i <= 2000; i++) {
    assert.ok(minuteAt(i / 2000) >= minuteAt((i - 1) / 2000), `the clock at ${i / 2000}`);
    assert.ok(barAt(i / 2000) >= barAt((i - 1) / 2000), `the bar at ${i / 2000}`);
  }
  assert.equal(barAt(0), stopAt(0));
  for (const i of each) assert.ok(Math.abs(barAt(scrollOf(i)) - stopAt(i)) < 1e-9);
  assert.equal(barAt(1), 1);
  assert.equal(minuteAt(1), clock(23, 18), "past the last stop it goes on at the pace it came with");
});

test("it stands nearly still while there is something to read, then hurries on", () => {
  for (const i of each) {
    const [start, half, end] = [0, 0.5, 0.999999].map((part) => minuteAt(progressAt(i, part)));
    assert.ok(half - start <= (end - half) / 10, `moment ${i + 1}: ${half - start} then ${end - half} minutes`);
  }
});

test("the raid's 42 seconds are two minutes of the clock, and reach 0 before the channel changes", () => {
  assert.equal(raidLeft(scrollOf(3)), 42);
  assert.equal(raidLeft(progressAt(3, 0.06)), 42);
  assert.equal(raidLeft(progressAt(3, 0.6)), 0);
  assert.equal(minuteAt(progressAt(3, 0.6)) - minuteAt(progressAt(3, 0.06)), 2);
  const goes = BEATS.find(({ moment, tv }) => moment === 3 && tv.channel === "driftwave");
  assert.equal(raidLeft(progressAt(3, goes.at - 0.01)), 0);
});

test("the clock reads the same in the page's 15 languages", () => {
  for (const locale of "en it es pt-BR fr de nl pl tr ru uk ja ko zh-CN zh-TW".split(" ")) assert.equal(clockAt(0, locale), "20:58", locale);
  assert.equal(clockAt(scrollOf(4), "en"), "23:10");
});

test("the ad's lines and the past broadcast follow the scroll", () => {
  assert.equal(drawn(scrollOf(1)), 0.56);
  assert.equal(drawn(progressAt(1, 0.95)), 1);
  assert.equal(positionAt(scrollOf(4)), 0.288);
  assert.ok(positionAt(1) - positionAt(progressAt(4, 0.8)) > 0.5 * (positionAt(progressAt(4, 0.2)) - positionAt(scrollOf(4))), "at 2x it goes faster");
});

/* What each moment is about, in the app's px (x, y, width, height), on a TV whose chat is 480 wide; `size` is its text's,
   where that isn't the app's smallest, 20. */
const CHIP = [1024, 44, 360, 50];
const LONG_CHIP = [884, 44, 500, 50];
const NAMED = [
  { moment: 0, at: 0, what: "lunaplays' card", box: () => [100, 284, 430, 376] },
  { moment: 1, at: 0, what: "the ad chip", box: (chip) => chip },
  { moment: 1, at: 0.55, what: "Back to live", box: () => [1150, 932, 234, 48] },
  { moment: 2, at: 0, what: "+50", size: 44, box: () => [40, 163, 160, 160] },
  { moment: 2, at: 0.42, what: "the poll", box: () => [1472, 28, 416, 428] },
  { moment: 3, at: 0, what: "the raid and Stay here", box: () => [1472, 28, 416, 282] },
  { moment: 4, at: 0.62, what: "2x", box: () => [950, 988, 170, 80] },
];
/* The evening's window as evening.css makes it: its size, what the lanes take at its foot, and the smallest a named text
   may be there, px. */
const WINDOWS = [
  { at: "1440x900", w: 904, h: 509, cut: 0, least: 8 },
  { at: "1024x768", w: 580, h: 326, cut: 0, least: 8 },
  { at: "768x1024", w: 728, h: 410, cut: 84, least: 8 },
  { at: "390x844", w: 350, h: 290, cut: 84, least: 10 },
  { at: "360x640", w: 320, h: 245, cut: 84, least: 10 },
  { at: "844x390", w: 351, h: 278, cut: 84, least: 7 },
];

test("what a moment names is whole in its window, and large enough to read", () => {
  for (const chip of [CHIP, LONG_CHIP]) {
    for (const { at, w, h, cut, least } of WINDOWS) {
      for (const named of NAMED) {
        const beat = BEATS.find((b) => b.moment === named.moment && b.at === named.at);
        const isCut = named.moment === 1;
        const pane = { w, h, cut };
        const boxes = beat.chip ? chipBoxes(chip) : beat;
        const { unit, left, top } = cameraOf(pane, boxOf({ ...beat, ...boxes }, pane, isCut), isCut);
        const [x, y, across, down] = named.box(chip);
        const where = `${named.what} at ${at}`;
        const text = (named.size ?? 20) * unit;
        assert.ok(text >= least - 0.01, `${where}: ${text.toFixed(1)} px`);
        assert.ok(x >= left - 1 && x + across <= left + w / unit + 1, `${where}: cut at a side`);
        assert.ok(y >= top - 1 && y + down <= top + (h - (isCut ? cut : 0)) / unit + 1, `${where}: cut above or below`);
      }
    }
  }
});

test("a phone centres the ad chip, however long its language makes it", () => {
  const pane = { w: 350, h: 290, cut: 84 };
  for (const chip of [CHIP, LONG_CHIP]) {
    const beat = BEATS.find((b) => b.chip);
    const { unit, left } = cameraOf(pane, boxOf({ ...beat, ...chipBoxes(chip) }, pane, true), true);
    assert.ok(Math.abs(left + pane.w / unit / 2 - (chip[0] + chip[2] / 2)) < 2);
  }
});
