import assert from "node:assert/strict";
import test from "node:test";

import { t, wordIn } from "../shared/words.js";

test("a word takes its values, and a missing one shows its key", () => {
  const table = { "app.viewers": "{n} viewers", "say.open": "{name} is playing: {title}" };
  assert.equal(wordIn(table, "app.viewers", { n: "31.2K" }), "31.2K viewers");
  assert.equal(wordIn(table, "say.open", { name: "lunaplays", title: "{n}" }), "lunaplays is playing: {n}");
  assert.equal(wordIn(table, "app.viewers"), "{n} viewers");
  assert.equal(wordIn(table, "app.nope"), "app.nope");
  assert.equal(t("app.nope"), "app.nope", "without a page there are no words, and no error");
});
