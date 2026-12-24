import assert from "node:assert/strict";
import test from "node:test";

import { jumps, leaveFocusAt, overlaps } from "../shared/index-nav.js";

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

test("a jump leaves the focus at the section, which can take it only while it has it", () => {
  const heard = {};
  const section = {
    attributes: {},
    hasAttribute(name) { return name in this.attributes; },
    removeAttribute(name) { delete this.attributes[name]; },
    set tabIndex(value) { this.attributes.tabindex = value; },
    addEventListener(type, run) { heard[type] = run; },
    focus(options) { this.focused = options; },
  };
  leaveFocusAt(section);
  assert.equal(section.attributes.tabindex, -1);
  assert.deepEqual(section.focused, { preventScroll: true }, "the jump itself scrolls there");
  heard.blur();
  assert.deepEqual(section.attributes, {});
  leaveFocusAt(null);
});

test("a click that opens the address elsewhere is not a jump", () => {
  assert.equal(jumps({ button: 0 }), true);
  for (const held of [{ button: 1 }, { button: 0, ctrlKey: true }, { button: 0, metaKey: true }, { button: 0, shiftKey: true }]) assert.equal(jumps(held), false);
});
