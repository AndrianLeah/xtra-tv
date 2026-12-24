import assert from "node:assert/strict";
import test from "node:test";

import { nextControl } from "../shared/arrows.js";

const at = (left, top, group, more = {}) => ({ left, top, right: left + 100, bottom: top + 40, group, ...more });
const view = { height: 900, top: 80, open: false, left: null };

test("Left and Right stay in the row and in the section", () => {
  const [a, b, c, other] = [at(0, 100, "tv"), at(150, 104, "tv"), at(300, 100, "tv"), at(450, 100, "chat")];
  assert.equal(nextControl(a, [b, c, other], "ArrowRight", view), b);
  assert.equal(nextControl(c, [a, b, other], "ArrowRight", view), null, "the next section's is not in this row");
  assert.equal(nextControl(a, [b, c, other], "ArrowLeft", view), null);
});

test("Up and Down go to the nearest row of the section, less than a window out of sight, and in it to the nearest", () => {
  const [here, below, right, far] = [at(300, 800, "tv"), at(0, 1000, "tv"), at(280, 1010, "tv"), at(300, 1400, "tv")];
  assert.equal(nextControl(here, [below, right, far], "ArrowDown", view), right);
  assert.equal(nextControl(here, [far], "ArrowDown", view), far);
  assert.equal(nextControl(here, [at(300, 1900, "tv")], "ArrowDown", view), null, "past what is near the page scrolls");
});

test("another section's control is reached only when it is all in the window, under the index", () => {
  const here = at(300, 600, "tv");
  const [seen, half, under] = [at(300, 820, "chat"), at(300, 870, "chat"), at(300, 60, "evening")];
  assert.equal(nextControl(here, [seen], "ArrowDown", view), seen);
  assert.equal(nextControl(here, [half], "ArrowDown", view), null);
  assert.equal(nextControl(here, [under], "ArrowUp", view), null);
});

test("then the index: its names over the page, its button under it; past its edge the key goes on from the page", () => {
  const [name, button] = [at(600, 20, "nav", { index: "name" }), at(1200, 820, "nav", { index: "button" })];
  const here = at(600, 200, "tv");
  assert.equal(nextControl(here, [name, button], "ArrowUp", view), name);
  assert.equal(nextControl(here, [name, button], "ArrowDown", view), button);
  const lower = at(600, 500, "tv");
  assert.equal(nextControl(button, [name, here, lower], "ArrowDown", { ...view, left: here }), lower);
  const higher = at(600, 100, "tv");
  assert.equal(nextControl(name, [button, higher], "ArrowUp", { ...view, left: here }), higher);
  assert.equal(nextControl(button, [name], "ArrowDown", { ...view, left: here }), null);
});

test("the index's open list keeps the arrows to itself; a radio group is not entered by Up or Down", () => {
  const [one, two, button] = [at(1200, 700, "nav", { index: "name" }), at(1200, 760, "nav", { index: "name" }), at(1200, 820, "nav", { index: "button" })];
  const page = at(1200, 600, "tv");
  const open = { ...view, open: true, left: page };
  assert.equal(nextControl(button, [one, two, page], "ArrowUp", open), two);
  assert.equal(nextControl(one, [two, button, page], "ArrowUp", open), null);
  const radio = at(300, 300, "chat", { upright: true });
  assert.equal(nextControl(at(300, 200, "chat"), [radio], "ArrowDown", view), null);
  assert.equal(nextControl(at(100, 300, "chat"), [radio], "ArrowRight", view), radio);
});
