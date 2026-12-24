import assert from "node:assert/strict";
import test from "node:test";

import { pickLanguage } from "../language.js";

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
