import assert from "node:assert/strict";
import test from "node:test";

import { PLACES, marked, shown, stepped } from "../chat/choices.js";

test("a chosen tab is the only one selected, and the only one in the Tab order", () => {
  for (const place of PLACES) {
    const row = marked(PLACES, place);
    assert.deepEqual(row.map((one) => one.on), PLACES.map((p) => p === place));
    assert.deepEqual(row.map((one) => one.tabIndex), PLACES.map((p) => (p === place ? 0 : -1)));
  }
});

test("the four choices give the TV its screen and its chat", () => {
  const chosen = (place) => shown({ place, side: "left", size: 2 });
  for (const place of ["beside", "see-through", "solid"]) {
    assert.deepEqual(chosen(place), { screen: "player", button: "chat", chat: { place, side: "left", size: 2 } });
  }
  assert.deepEqual(chosen("past"), { screen: "past", button: null, chat: { place: "beside", side: "left", size: 2 } });
});

test("the arrows move within a row and leave it at its ends", () => {
  assert.equal(stepped("ArrowRight", 0, 3), 1);
  assert.equal(stepped("ArrowLeft", 0, 3), -1);
  assert.equal(stepped("Home", 2, 3), 0);
  assert.equal(stepped("End", 0, 3), 3);
  assert.equal(stepped("ArrowDown", 0, 3), null, "up and down are the page's in the tabs");
});

test("in a group of settings up and down choose as well, and stop at its ends", () => {
  assert.equal(stepped("ArrowDown", 0, 3, true), 1);
  assert.equal(stepped("ArrowUp", 1, 3, true), 0);
  assert.equal(stepped("ArrowUp", 0, 3, true), 0);
  assert.equal(stepped("ArrowDown", 3, 3, true), 3);
});
