import assert from "node:assert/strict";
import test from "node:test";

import { buttonHidden, coversAny, nextFocus, overlaps, pickLanguage } from "../app.js";

const codes = ["en", "it", "es", "pt-BR", "zh-CN", "zh-TW", "de", "fr"];

test("pickLanguage matches the browser's languages", () => {
  const cases = [
    [["de-AT"], null, "de"],
    [["pt-PT"], null, "pt-BR"],
    [["zh-HK"], null, "zh-TW"],
    [["zh-Hant-TW"], null, "zh-TW"],
    [["zh-SG"], null, "zh-CN"],
    [["en-GB"], null, "en"],
    [["nb-NO", "it-IT"], null, "it"],
    [["nb-NO"], null, "en"],
    [["it-IT"], "en", "en"],
    [["fr-FR"], "xx", "fr"],
    [["PT-br"], null, "pt-BR"],
    [[], null, "en"],
  ];
  for (const [browser, stored, expected] of cases) {
    assert.equal(pickLanguage(browser, stored, codes), expected, `${browser} / ${stored}`);
  }
});

const rect = (x, y) => ({ x, y, w: 100, h: 40 });

test("nextFocus walks a row", () => {
  const row = [rect(0, 0), rect(150, 0), rect(300, 0)];
  assert.equal(nextFocus(row, 0, "ArrowRight"), 1);
  assert.equal(nextFocus(row, 2, "ArrowRight"), 2);
  assert.equal(nextFocus(row, 0, "ArrowLeft"), 0);
  assert.equal(nextFocus(row, 1, "ArrowLeft"), 0);
});

test("nextFocus goes to the nearest control of the next row", () => {
  const rects = [rect(0, 0), rect(600, 0), rect(0, 200), rect(300, 200), rect(600, 200), rect(900, 200)];
  assert.equal(nextFocus(rects, 1, "ArrowDown"), 4);
  assert.equal(nextFocus(rects, 5, "ArrowUp"), 1);
  assert.equal(nextFocus(rects, 0, "ArrowUp"), 0);
  assert.equal(nextFocus(rects, 4, "ArrowDown"), 4);
});

test("overlaps counts shared area only: touching edges do not", () => {
  const box = { x: 100, y: 100, w: 50, h: 50 };
  assert.equal(overlaps(box, { x: 120, y: 120, w: 50, h: 50 }), true);
  assert.equal(overlaps(box, { x: 149, y: 149, w: 10, h: 10 }), true);
  assert.equal(overlaps(box, { x: 150, y: 100, w: 50, h: 50 }), false);
  assert.equal(overlaps(box, { x: 50, y: 100, w: 50, h: 50 }), false);
  assert.equal(overlaps(box, { x: 100, y: 150, w: 50, h: 50 }), false);
  assert.equal(overlaps(box, { x: 100, y: 50, w: 50, h: 50 }), false);
  assert.equal(overlaps(box, { x: 300, y: 300, w: 5, h: 5 }), false);
  assert.equal(overlaps(box, { x: 90, y: 90, w: 100, h: 100 }), true);
});

test("coversAny gives the index of the first rectangle under the button, else -1", () => {
  const button = { x: 223, y: 760, w: 147, h: 60 };
  const rects = [
    { x: 96, y: 100, w: 198, h: 64 },
    { x: 96, y: 780, w: 198, h: 64 },
  ];
  assert.equal(coversAny(button, rects), 1);
  assert.equal(coversAny(button, [rects[0]]), -1);
  assert.equal(coversAny(button, []), -1);
  assert.equal(coversAny(button, [{ x: 370, y: 760, w: 50, h: 60 }]), -1);
});

test("buttonHidden: the hero or a covered Download hides it", () => {
  assert.equal(buttonHidden(true, false), true);
  assert.equal(buttonHidden(true, true), true);
  assert.equal(buttonHidden(false, true), true);
  assert.equal(buttonHidden(false, false), false);
});
