import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import { renderLight, sceneFor, shouldRedraw } from "../light.js";

const reference = JSON.parse(readFileSync(new URL("./light-reference.json", import.meta.url), "utf8"));

test("matches the Python light", () => {
  for (const [key, picture] of Object.entries(reference)) {
    const scene = sceneFor(picture.name, picture.width);
    assert.equal(scene.height, picture.height, key);
    assert.equal(scene.step, picture.step, key);
    const pixels = renderLight(scene, { dither: false });
    const columns = scene.width / scene.step;
    assert.equal(pixels.length, columns * (scene.height / scene.step) * 4, key);
    for (const { i, j, x, y, rgb } of picture.points) {
      const at = (j * columns + i) * 4;
      for (let c = 0; c < 3; c++) {
        const off = Math.abs(pixels[at + c] - rgb[c]);
        assert.ok(off <= 1, `${key} at (${x}, ${y}) channel ${c}: ${pixels[at + c]} against ${rgb[c]}`);
      }
      assert.equal(pixels[at + 3], 255);
    }
  }
});

test("redraws only when the width changes", () => {
  assert.equal(shouldRedraw(390, 390), false);
  assert.equal(shouldRedraw(390, 391), true);
});

test("moves with the crossing and takes the height it is given", () => {
  const base = sceneFor("hero", 1440);
  const moved = sceneFor("hero", 1440, { crossY: 610, height: 800 });
  assert.equal(moved.height, 800);
  assert.deepEqual(moved.fade, base.fade.map((y) => y + 100));
  assert.deepEqual(moved.shades.map((s) => s[1]), base.shades.map((s) => s[1] + 100));
  assert.deepEqual(sceneFor("close", 1440, { crossY: 520 }).fadeTop, [-40, 110]);
  assert.deepEqual(sceneFor("close", 1440).fadeTop, [0, 150]);
});

test("renders fast enough", { skip: Boolean(process.env.CI) }, () => {
  const scene = sceneFor("hero", 1440);
  for (let n = 0; n < 3; n++) renderLight(scene); // the first draws compile the code: the page pays for them once
  // The processor's time, not the clock's: a busy machine makes the clock say more than the render took.
  const times = [];
  for (let n = 0; n < 5; n++) {
    const start = process.cpuUsage();
    renderLight(scene);
    const used = process.cpuUsage(start);
    times.push((used.user + used.system) / 1000);
  }
  times.sort((a, b) => a - b);
  assert.ok(times[2] < 40, `median ${times[2].toFixed(1)} ms`);
});
