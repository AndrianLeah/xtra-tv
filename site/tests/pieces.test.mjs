import assert from "node:assert/strict";
import test from "node:test";

import { heartOutline } from "../shared/heart.js";
import { SHAPES } from "../shared/shapes.js";
import { wave } from "../shared/kit.js";

const BAR = { y: 26, amp: 8, half: 30 };
const points = (d) => d.match(/-?\d+(?:\.\d+)?/g).map(Number);
const near = (a, b) => assert.ok(Math.abs(a - b) <= 0.02, `${a} is not ${b}`);
const sine = (x, { y, amp, half, phase = 0 }) => y - amp * Math.sin(((x + phase) * Math.PI) / half);

test("a wave starts and ends on its line, and never leaves it by more than its height", () => {
  for (const [from, to, phase] of [[4, 240, 0], [0, 421, 17], [12.5, 40, 0]]) {
    const all = points(wave(from, to, { ...BAR, phase }));
    near(all[0], from);
    near(all[1], sine(from, { ...BAR, phase }));
    near(all.at(-2), to);
    near(all.at(-1), sine(to, { ...BAR, phase }));
    // The curve's controls are a third of a quarter wave from their ends: they may pass the crest only by little.
    for (let i = 1; i < all.length; i += 2) assert.ok(Math.abs(all[i] - BAR.y) <= BAR.amp * 1.05);
  }
});

test("a wave with no room is a dot", () => {
  assert.match(wave(4, 4, BAR), /^M4\.00 [\d.]+h0\.01$/);
});

const same = (d, shape) => points(d).forEach((v, i) => near(v, points(shape)[i]));

test("the heart goes through SoftBurst and settles into Cookie9Sided", () => {
  same(heartOutline(0, true), SHAPES.circle);
  same(heartOutline(1, true), SHAPES.softburst);
  same(heartOutline(2, true), SHAPES.cookie9);
});

test("let go of, the heart goes straight from the cookie to the circle", () => {
  same(heartOutline(2, false), SHAPES.cookie9);
  same(heartOutline(0, false), SHAPES.circle);
  assert.notEqual(heartOutline(1, false), heartOutline(1, true));
});
