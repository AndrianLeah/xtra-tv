import assert from "node:assert/strict";
import test from "node:test";

import { Invitation, STEPS } from "../hero/invitation.js";
import { swallowed, taken } from "../hero/keys.js";
import { SPRINGS, springDuration } from "../shared/motion.js";

/** The hero in sight with Following's first card focused and nothing on the page focused. */
const at = (more = {}) => ({ screen: "following", focus: 0, inView: true, focused: null, ...more });
const open = (more = {}) => at({ screen: "player", ...more });

test("Left, Right and Enter are the TV's while it is in sight and nothing else has the focus", () => {
  assert.deepEqual(["ArrowLeft", "ArrowRight", "Enter"].map((key) => taken(key, at())), ["left", "right", "ok"]);
  for (const key of ["ArrowLeft", "ArrowRight", "ArrowDown", "Enter"]) {
    assert.equal(taken(key, at({ inView: false })), null, `${key} out of sight`);
    assert.equal(taken(key, at({ focused: "other" })), null, `${key} on the page's own control`);
  }
});

test("Down goes from the first row to the second, then the page scrolls", () => {
  for (const focus of [0, 1, 2, 3]) assert.equal(taken("ArrowDown", at({ focus })), "down");
  for (const focus of [4, 5, 6, 7]) assert.equal(taken("ArrowDown", at({ focus })), null);
  assert.equal(taken("ArrowUp", at({ focus: 5 })), "up");
  assert.equal(taken("ArrowUp", at({ focus: 2 })), null);
  assert.equal(taken("ArrowDown", open()), null, "with a stream open the page scrolls");
  assert.equal(taken("ArrowUp", open({ focus: 5 })), null);
});

test("Space, Page Down, Home, End and Tab are never taken", () => {
  for (const key of [" ", "PageDown", "PageUp", "Home", "End", "Tab"]) {
    for (const state of [at(), open(), at({ focused: "tv" })]) assert.equal(taken(key, state), null, key);
  }
});

test("Escape closes an open stream wherever the focus is", () => {
  for (const focused of [null, "tv", "other"]) assert.equal(taken("Escape", open({ focused })), "back");
  assert.equal(taken("GoBack", open()), "back");
  assert.equal(taken("Escape", at()), null, "Following has nothing to close");
  assert.equal(taken("Escape", open({ inView: false })), null);
});

test("on one of the TV's own buttons the arrows are the TV's and Enter is the button's", () => {
  assert.equal(taken("ArrowRight", at({ focused: "tv" })), "right");
  assert.equal(taken("Enter", at({ focused: "tv" })), null);
});

test("hold: a repeated Enter counts once, and is kept from the page", () => {
  assert.equal(taken("Enter", at({ repeat: true })), null);
  assert.equal(taken("Enter", open({ repeat: true })), null);
  assert.ok(swallowed("Enter", at({ repeat: true })));
  assert.ok(swallowed("Enter", at({ repeat: true, focused: "tv" })), "a button it has moved to must not take the rest");
  assert.ok(!swallowed("Enter", at({ repeat: true, focused: "other" })));
  assert.ok(!swallowed("Enter", at()), "the first press is not a repeat");
});

test("hold: a held arrow goes on over the cards, not through the streams", () => {
  assert.equal(taken("ArrowRight", at({ repeat: true })), "right");
  assert.equal(taken("ArrowRight", open({ repeat: true })), null);
  assert.ok(swallowed("ArrowRight", open({ repeat: true })));
  assert.ok(swallowed("Escape", open({ repeat: true })));
  assert.ok(!swallowed("ArrowDown", at({ repeat: true, focus: 4 })), "past the rows the held key scrolls");
});

test("queue: Right five times and OK open the card the focus ended on", () => {
  let focus = 0;
  // The row's end holds the focus, as on the TV.
  for (let i = 0; i < 5; i++) if (taken("ArrowRight", at({ focus })) === "right") focus = Math.min(3, focus + 1);
  assert.equal(taken("Enter", at({ focus })), "ok");
  assert.equal(focus, 3);
});

/** An invitation on a mocked clock, and what it has pressed. */
function invitation(t, page = {}) {
  t.mock.timers.enable({ apis: ["setTimeout"] });
  const pressed = [];
  const seen = { may: true, hidden: false, waiting: null, ...page };
  const it = new Invitation({
    press: (key) => pressed.push(key),
    may: () => seen.may,
    hidden: () => seen.hidden,
    whenSeen: (then) => (seen.waiting = then),
  });
  return { it, pressed, seen, tick: (ms) => t.mock.timers.tick(ms) };
}

test("the invitation presses Right, OK, Back and Left, starting 1.5 s after the page settles", (t) => {
  const { it, pressed, tick } = invitation(t);
  it.start();
  tick(1499);
  assert.deepEqual(pressed, []);
  tick(1);
  assert.deepEqual(pressed, ["right"]);
  assert.ok(it.under);
  for (const [ms] of STEPS.slice(1)) tick(ms);
  assert.deepEqual(pressed, ["right", "ok", "back", "left"]);
  assert.ok(it.over && !it.under);
});

test("it lasts under 5 s, its last spring included, and happens once", (t) => {
  const settle = Math.max(...Object.values(SPRINGS).map(([damping, stiffness]) => springDuration(damping, stiffness)));
  assert.ok(STEPS.slice(1).reduce((sum, [ms]) => sum + ms, 0) + settle < 5000);
  assert.equal(STEPS[0][0], 1500);
  const { it, pressed, tick } = invitation(t);
  it.start();
  for (const [ms] of STEPS) tick(ms);
  it.start();
  for (const [ms] of STEPS) tick(ms);
  assert.equal(pressed.length, STEPS.length);
});

test("after an input it never starts", (t) => {
  const { it, pressed, tick } = invitation(t);
  it.start();
  tick(1000);
  it.stop();
  tick(10000);
  it.start();
  tick(10000);
  assert.deepEqual(pressed, []);
  assert.ok(it.over);
});

test("stopped midway, the rest is not pressed", (t) => {
  const { it, pressed, tick } = invitation(t);
  it.start();
  tick(1500);
  tick(650);
  it.stop();
  tick(10000);
  assert.deepEqual(pressed, ["right", "ok"]);
  assert.ok(it.over && !it.under);
});

test("it doesn't start where it may not: less motion, the TV out of sight, the page scrolled", (t) => {
  const { it, pressed, tick } = invitation(t, { may: false });
  it.start();
  tick(10000);
  assert.deepEqual(pressed, []);
  assert.ok(it.over);
});

test("in a tab nobody has looked at it waits for the first look", (t) => {
  const { it, pressed, seen, tick } = invitation(t, { hidden: true });
  it.start();
  tick(10000);
  assert.deepEqual(pressed, []);
  assert.ok(!it.over);
  seen.hidden = false;
  seen.waiting();
  tick(1500);
  assert.deepEqual(pressed, ["right"]);
});
