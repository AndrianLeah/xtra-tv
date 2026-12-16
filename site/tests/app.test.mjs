import assert from "node:assert/strict";
import test from "node:test";

import { nextFocus, pickLanguage } from "../app.js";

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
