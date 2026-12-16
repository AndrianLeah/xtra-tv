import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import { cpuSceneFor, entersOnLoad, entranceAt, progressFor, renderLight, sceneFor, swingState } from "../light.js";

const reference = JSON.parse(readFileSync(new URL("./light-reference.json", import.meta.url), "utf8"));

const near = (actual, expected, message) => assert.ok(Math.abs(actual - expected) < 1e-9, `${message}: ${actual} against ${expected}`);

/** The brightest channel of a picture's row. */
function brightest(pixels, columns, row) {
  let most = 0;
  for (let i = 0; i < columns; i++) {
    for (let c = 0; c < 3; c++) most = Math.max(most, pixels[(row * columns + i) * 4 + c]);
  }
  return most;
}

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

test("moves with the crossing and takes the height it is given", () => {
  const base = sceneFor("hero", 1440);
  const moved = sceneFor("hero", 1440, { crossY: 610, height: 800 });
  assert.equal(moved.height, 800);
  assert.deepEqual(moved.shades.map((s) => s[1]), base.shades.map((s) => s[1] + 100));
  // R21: Install crosses on its button below the note, 632 down a 900 high section (676 of 920 on a phone).
  // Its light starts at its top edge wherever the crossing is (R18.2).
  assert.deepEqual(sceneFor("close", 1440, { crossY: 592 }).fadeTop, [0, 150]);
  assert.deepEqual(sceneFor("close", 1440, { crossY: 882 }).fadeTop, [0, 150]);
  assert.deepEqual(sceneFor("close", 1440).fadeTop, [0, 150]);
  assert.deepEqual(sceneFor("close", 390, { crossY: 600 }).fadeTop, [0, 110]);
  assert.deepEqual(sceneFor("close", 390).fadeTop, [0, 110]);
});

test("Install's light starts dark at its top edge, even when it crosses higher than the design's", () => {
  // The CPU's picture starts at the section's top: a first row already lit would be an edge. (The fade moving up with
  // the crossing, to [-40, 110] here, lit that row at a fifth of the light.)
  for (const [width, crossY] of [[1440, 432], [1440, 632], [390, 476], [390, 676]]) {
    const scene = sceneFor("close", width, { crossY, height: 300 });
    const pixels = renderLight(scene, { dither: false });
    assert.ok(brightest(pixels, scene.width / scene.step, 0) <= 1, `${width}, crossing at ${crossY}`);
  }
});

test("the light goes out as the app's does: the picture's light, times 1 - d squared", () => {
  // Opening.kt draws each light's finished picture with alpha = 1 - d²: the light dims the picture, not the beams
  // before they are encoded, so they go out gently instead of snapping off near d = 1.
  // (At 390 the beams have swung off a phone's width by d = 0.9.)
  for (const [name, width, far] of [["hero", 1440, 0.95], ["close", 1440, 0.95], ["hero", 390, 0.75]]) {
    for (const d of [0.2, 0.5, 0.75, 0.9, 0.95].filter((d) => d <= far)) {
      const scene = sceneFor(name, width, { d, height: 600 });
      const dim = renderLight(scene, { dither: false });
      const full = renderLight({ ...scene, light: 1 }, { dither: false });
      const light = 1 - d * d;
      let worst = 0;
      let lit = 0;
      for (let n = 0; n < dim.length; n++) {
        if (n % 4 === 3) continue;
        worst = Math.max(worst, Math.abs(dim[n] - light * full[n]));
        if (full[n] > 10) lit++;
      }
      assert.ok(lit > 100, `${name}@${width}, d ${d}: a lit picture`);
      assert.ok(worst <= 1, `${name}@${width}, d ${d}: ${worst} levels from (1 - d²) x the picture`);
    }
  }
  // A beam's core, 208 levels crossed, is at 0.19 x 208 = 40 at d = 0.9, not 116.
  const scene = sceneFor("hero", 1440, { d: 0.9, height: 600 });
  const full = renderLight({ ...scene, light: 1 }, { dither: false });
  const dim = renderLight(scene, { dither: false });
  const brightestAt = full.reduce((best, v, n) => (n % 4 !== 3 && v > full[best] ? n : best), 0);
  assert.ok(Math.abs(dim[brightestAt] - 0.19 * full[brightestAt]) <= 1, `${dim[brightestAt]} against ${full[brightestAt]}`);
});

test("Install's light ends where the footer's small print starts, softly (R20)", () => {
  assert.equal(sceneFor("hero", 1440).fadeBottom, null);
  assert.equal(sceneFor("hero", 390).fadeBottom, null);
  // The design's: from below Download APK to the footer's first line; a page passes the ones it measures.
  assert.deepEqual(sceneFor("close", 1440).fadeBottom, [670, 941]);
  assert.deepEqual(sceneFor("close", 390).fadeBottom, [708, 961]);
  assert.deepEqual(sceneFor("close", 1440, { crossY: 700, fadeBottom: [750, 900] }).fadeBottom, [750, 900]);
  for (const width of [1440, 390]) {
    const scene = sceneFor("close", width, { height: 1100 });
    const [from, to] = scene.fadeBottom;
    const pixels = renderLight(scene, { dither: false });
    const open = renderLight({ ...scene, fadeBottom: null }, { dither: false });
    const columns = scene.width / scene.step;
    const row = (y) => Math.floor(y / scene.step);
    // Above the fade the light is untouched; from the small print down it is black.
    for (let j = 0; j < row(from); j++) assert.equal(brightest(pixels, columns, j), brightest(open, columns, j), `${width}: row ${j}`);
    for (let j = row(to) + 1; j < scene.height / scene.step; j++) assert.equal(brightest(pixels, columns, j), 0, `${width}: row ${j}`);
    // No edge: row to row, the fade takes at most a few levels more than the light itself changes.
    let step = 0;
    for (let j = row(from); j < row(to) + 1; j++) {
      const lost = (n) => brightest(open, columns, n) - brightest(pixels, columns, n);
      step = Math.max(step, Math.abs(lost(j + 1) - lost(j)));
    }
    assert.ok(step <= 3 * scene.step, `${width}: the fade changes ${step} levels between rows`);
  }
});

test("the hero's beams run on past their section: no bottom fade", () => {
  // The design's pictures went dark at their last row; now the hero's light carries on and fades out on its own.
  for (const [name, width, row] of [["hero", 1440, 900], ["hero", 390, 740]]) {
    const scene = sceneFor(name, width, { height: row + 400 });
    assert.equal(scene.fade, undefined, `${name}@${width}`);
    const pixels = renderLight(scene, { dither: false });
    const columns = scene.width / scene.step;
    const last = row / scene.step - 1;
    assert.ok(brightest(pixels, columns, last) > 60, `${name}@${width}, row ${row}: ${brightest(pixels, columns, last)}`);
    assert.ok(brightest(pixels, columns, last + 100 / scene.step) > 40, `${name}@${width}, row ${row + 100}`);
  }
});

test("the swing is the app's opening light", () => {
  assert.deepEqual(swingState(0), { swing: 0, light: 1, flare: 1, violet: 0, magenta: 0 });
  assert.deepEqual(swingState(1), { swing: 1, light: 0, flare: 0, violet: 48, magenta: -44 });
  const half = swingState(0.5);
  assert.equal(half.swing, 0.375);
  assert.equal(half.light, 0.75);
  assert.equal(half.violet, 18);
  assert.equal(half.magenta, -16.5);
  // The crossing's flare goes out first, by a third of the way.
  assert.equal(half.flare, 0);
  near(swingState(0.2).flare, 0.4, "flare at 0.2");
  assert.equal(swingState(1 / 3).flare, 0);
  // Out of range is clamped.
  assert.deepEqual(swingState(-1), swingState(0));
  assert.deepEqual(swingState(2), swingState(1));
});

test("the beams swing open toward their own sides, each around its source", () => {
  const length = (b) => Math.hypot(b.b[0] - b.a[0], b.b[1] - b.a[1]);
  const angle = (b) => (Math.atan2(b.b[1] - b.a[1], b.b[0] - b.a[0]) * 180) / Math.PI;
  for (const name of ["hero", "close"]) {
    for (const width of [1440, 390]) {
      const key = `${name}@${width}`;
      const [violet, magenta] = sceneFor(name, width).beams;
      const [violetOpen, magentaOpen] = sceneFor(name, width, { d: 1 }).beams;
      assert.deepEqual(violetOpen.a, violet.a, key);
      assert.deepEqual(magentaOpen.a, magenta.a, key);
      assert.ok(violetOpen.b[0] < violet.b[0], `${key}: the violet beam goes left`);
      assert.ok(magentaOpen.b[0] > magenta.b[0], `${key}: the magenta beam goes right`);
      near(length(violetOpen), length(violet), `${key} violet length`);
      near(length(magentaOpen), length(magenta), `${key} magenta length`);
      near(angle(violetOpen) - angle(violet), 48, `${key} violet angle`);
      near(angle(magentaOpen) - angle(magenta), -44, `${key} magenta angle`);
    }
  }
  const crossed = sceneFor("hero", 1440);
  assert.equal(crossed.light, 1);
  assert.equal(crossed.flare, 0.2);
  const half = sceneFor("hero", 1440, { d: 0.5 });
  assert.equal(half.light, 0.75);
  assert.equal(half.flare, 0);
});

test("apart and out, the light is gone", () => {
  const scene = sceneFor("hero", 390, { d: 1 });
  const pixels = renderLight(scene, { dither: false });
  for (let row = 0; row < scene.height; row++) assert.equal(brightest(pixels, scene.width, row), 0, `row ${row}`);
  const crossed = renderLight(sceneFor("hero", 390), { dither: false });
  const half = renderLight(sceneFor("hero", 390, { d: 0.5 }), { dither: false });
  const sum = (pixels) => pixels.reduce((total, v, n) => (n % 4 === 3 ? total : total + v), 0);
  assert.ok(sum(half) < sum(crossed));
  assert.ok(sum(half) > 0);
});

test("the progress: the hero opens as the page leaves the top, Install closes as its top nears the window's", () => {
  const view = { viewHeight: 1000, installTop: 8000, maxScroll: 9000 }; // H = 600
  assert.deepEqual(progressFor({ ...view, scrollY: 0 }), { hero: 0, close: 1 });
  assert.deepEqual(progressFor({ ...view, scrollY: -40 }), { hero: 0, close: 1 });
  assert.deepEqual(progressFor({ ...view, scrollY: 300 }), { hero: 0.5, close: 1 });
  assert.deepEqual(progressFor({ ...view, scrollY: 600 }), { hero: 1, close: 1 });
  assert.deepEqual(progressFor({ ...view, scrollY: 4000 }), { hero: 1, close: 1 });
  assert.deepEqual(progressFor({ ...view, scrollY: 7400 }), { hero: 1, close: 1 });
  assert.deepEqual(progressFor({ ...view, scrollY: 7550 }), { hero: 1, close: 0.75 });
  assert.deepEqual(progressFor({ ...view, scrollY: 8000 }), { hero: 1, close: 0 });
  // Past Install's top meeting the window's, its light stays crossed.
  assert.deepEqual(progressFor({ ...view, scrollY: 8800 }), { hero: 1, close: 0 });
  // A page that cannot scroll that far: S is its end.
  assert.deepEqual(progressFor({ viewHeight: 1000, installTop: 8000, maxScroll: 7700, scrollY: 7400 }), { hero: 1, close: 0.5 });
  assert.deepEqual(progressFor({ viewHeight: 1000, installTop: 8000, maxScroll: 7700, scrollY: 7700 }), { hero: 1, close: 0 });
  // H follows the window: half the height, half the distance.
  assert.deepEqual(progressFor({ viewHeight: 500, installTop: 8000, maxScroll: 9000, scrollY: 150 }), { hero: 0.5, close: 1 });
});

test("the entrance: from apart to crossed in 900 ms, and a scroll takes over where it passes it", () => {
  assert.equal(entranceAt(0), 1);
  assert.equal(entranceAt(450), 0.5);
  assert.equal(entranceAt(900), 0);
  assert.equal(entranceAt(2000), 0);
  assert.equal(entranceAt(-10), 1);
  const view = { viewHeight: 1000, installTop: 8000, maxScroll: 9000 };
  assert.equal(progressFor({ ...view, scrollY: 0, entrance: 0.5 }).hero, 0.5);
  assert.equal(progressFor({ ...view, scrollY: 60, entrance: 0.5 }).hero, 0.5);
  assert.equal(progressFor({ ...view, scrollY: 420, entrance: 0.5 }).hero, 0.7);
  assert.equal(progressFor({ ...view, scrollY: 0, entrance: 0 }).hero, 0);
});

test("the entrance plays only when the page opens at the top", () => {
  assert.equal(entersOnLoad({ scrollY: 0 }), true);
  assert.equal(entersOnLoad({ scrollY: 0, targetTop: 0, heroBottom: 1219 }), true, "#top");
  assert.equal(entersOnLoad({ scrollY: 0, targetTop: 1219, heroBottom: 1219 }), false, "#no-ads");
  assert.equal(entersOnLoad({ scrollY: 0, targetTop: 8035, heroBottom: 1219 }), false, "#install");
  assert.equal(entersOnLoad({ scrollY: 1 }), false);
  assert.equal(entersOnLoad({ scrollY: 300, targetTop: 0, heroBottom: 1219 }), false);
});

test("the CPU's picture is at step 2 at every width", () => {
  for (const width of [390, 899, 900, 1440]) assert.equal(cpuSceneFor("hero", width).step, 2, `${width}`);
  assert.equal(sceneFor("hero", 390).step, 1, "the reference keeps its step");
});

test("renders fast enough", { skip: Boolean(process.env.CI) }, () => {
  // The pictures the page asks for: the hero's, down to the window's bottom at the last scroll before its light is gone
  // (0.6 of the window, plus the window), on a phone and on a desktop.
  for (const [width, window] of [[390, 844], [1440, 900]]) {
    const scene = cpuSceneFor("hero", width, { height: Math.ceil(1.6 * window) });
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
    console.log(`cpu render ${width}x${scene.height}: median ${times[2].toFixed(1)} ms`);
    assert.ok(times[2] < 40, `${width}: median ${times[2].toFixed(1)} ms`);
  }
});
