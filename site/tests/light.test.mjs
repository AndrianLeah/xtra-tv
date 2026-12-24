import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import { cpuSceneFor, entersOnLoad, entranceAt, loadNoise, progressFor, renderLight, sceneFor, swingState, useNoise } from "../light.js";

const read = (path) => readFileSync(new URL(path, import.meta.url));
const reference = JSON.parse(read("./light-reference.json"));
const noise = read("../light-noise.bin");
useNoise(noise);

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
    const scene = sceneFor(picture.name, picture.width, picture.options);
    assert.equal(scene.height, picture.height, key);
    assert.equal(scene.from ?? 0, picture.from, key);
    assert.equal(scene.step, picture.step, key);
    const pixels = renderLight(scene, { dither: false });
    const columns = Math.floor(scene.width / scene.step);
    assert.equal(pixels.length, columns * Math.floor((scene.height - picture.from) / scene.step) * 4, key);
    for (const { i, j, x, y, rgb } of picture.points) {
      const at = (j * columns + i) * 4;
      for (let c = 0; c < 3; c++) {
        const off = Math.abs(pixels[at + c] - rgb[c]);
        assert.ok(off <= 2, `${key} at (${x}, ${y}) channel ${c}: ${pixels[at + c]} against ${rgb[c]}`);
      }
      assert.equal(pixels[at + 3], 255);
    }
  }
});

/** How far `point` is from the line of `beam`, px. */
const offLine = ({ a, b }, [x, y]) => Math.abs((x - a[0]) * (b[1] - a[1]) - (y - a[1]) * (b[0] - a[0])) / Math.hypot(b[0] - a[0], b[1] - a[1]);

test("moves with the crossing and takes the height it is given", () => {
  // The hero crosses where the page says the remote's OK is; its shades stay on the words, which have not moved.
  const hero = sceneFor("hero", 1440, { cross: [1100, 610], height: 800 });
  assert.equal(hero.height, 800);
  for (const beam of hero.beams) near(offLine(beam, [1100, 610]), 0, "the hero's beam through its crossing");
  assert.deepEqual(hero.fadeBottom, [420, 1020]);
  // Install moves as one: beams, shades and the end of its light.
  const base = sceneFor("close", 1440);
  const moved = sceneFor("close", 1440, { crossY: 732, height: 1000 });
  assert.equal(moved.height, 1000);
  assert.deepEqual(moved.shades.map((s) => s[1]), base.shades.map((s) => s[1] + 100));
  assert.deepEqual(moved.fadeBottom, base.fadeBottom.map((y) => y + 100));
  for (const beam of moved.beams) near(offLine(beam, [720, 732]), 0, "Install's beam through its crossing");
});

test("a press pulls the hero's crossing, not its shades", () => {
  const rest = sceneFor("hero", 1440, { cross: [1270, 474] });
  const pulled = sceneFor("hero", 1440, { cross: [1270, 474], nudge: [14, -10] });
  for (const beam of pulled.beams) near(offLine(beam, [1284, 464]), 0, "pulled");
  assert.deepEqual(pulled.shades, rest.shades);
});

test("a stream open sends the hero's beams aside and dims them", () => {
  const angle = (b) => (Math.atan2(b.b[1] - b.a[1], b.b[0] - b.a[0]) * 180) / Math.PI;
  // Beside the words they swing wide; under them, on a phone, only along the screen's sides.
  for (const [width, violet, magenta] of [[1440, 40, -34], [390, 13, -13]]) {
    const rest = sceneFor("hero", width);
    const open = sceneFor("hero", width, { aside: 1 });
    near(angle(open.beams[0]) - angle(rest.beams[0]), violet, `${width} violet`);
    near(angle(open.beams[1]) - angle(rest.beams[1]), magenta, `${width} magenta`);
    open.beams.forEach((beam, n) => near(beam.power, 0.4 * rest.beams[n].power, `${width} power`));
    near(open.flare, 0.1, `${width} flare`);
    assert.deepEqual(open.shades, rest.shades, `${width}`);
  }
});

test("nothing cuts Install's light at the section's top: its picture starts dark, 300 px over it", () => {
  for (const [width, crossY] of [[1440, 432], [1440, 632], [390, 476], [390, 676]]) {
    const scene = sceneFor("close", width, { crossY, height: 300 });
    assert.equal(scene.from, -300);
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

test("Install's light ends where the footer's small print starts, softly", () => {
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
    const row = (y) => Math.floor((y - scene.from) / scene.step);
    // Above the fade the light is untouched; from the small print down it is black.
    for (let j = 0; j < row(from); j++) assert.equal(brightest(pixels, columns, j), brightest(open, columns, j), `${width}: row ${j}`);
    for (let j = row(to) + 1; j < (scene.height - scene.from) / scene.step; j++) assert.equal(brightest(pixels, columns, j), 0, `${width}: row ${j}`);
    // No edge: row to row, the fade takes at most a few levels more than the light itself changes.
    let step = 0;
    for (let j = row(from); j < row(to) + 1; j++) {
      const lost = (n) => brightest(open, columns, n) - brightest(pixels, columns, n);
      step = Math.max(step, Math.abs(lost(j + 1) - lost(j)));
    }
    assert.ok(step <= 3 * scene.step, `${width}: the fade changes ${step} levels between rows`);
  }
});

test("the hero's light goes out around its section's end, not along it", () => {
  for (const [width, end, fade] of [[1440, 960, [580, 1180]], [390, 844, [644, 974]]]) {
    assert.deepEqual(sceneFor("hero", width).fadeBottom, fade);
    const scene = sceneFor("hero", width, { height: end, fadeBottom: fade });
    const pixels = renderLight({ ...scene, height: end + 400, shades: [] }, { dither: false });
    const row = (y) => brightest(pixels, scene.width / scene.step, y / scene.step);
    assert.ok(row(end) > 20, `${width}: still lit at the section's end, ${row(end)}`);
    assert.equal(row(fade[1] + 10), 0, `${width}`);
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
  assert.equal(crossed.flare, 0.22);
  assert.equal(sceneFor("close", 1440).flare, 0.2);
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

test("the noise is light_noise.py's tables, a byte a value, and the page lists it", () => {
  assert.equal(noise.length, 2 * (64 + 32 * 32));
  assert.match(read("../parts/pictures.html").toString(), /data-picture="noise" data-src="\{\{a:light-noise\.bin\}\}"/);
});

test("without its noise the light is still drawn, smooth", () => {
  const scene = sceneFor("hero", 390);
  const grainy = renderLight(scene, { dither: false });
  useNoise(null);
  const smooth = renderLight(scene, { dither: false });
  assert.ok(smooth.some((v, n) => n % 4 !== 3 && v > 100), "lit");
  assert.notDeepEqual(smooth, grainy);
  assert.equal(useNoise(noise.subarray(0, 100)), false, "a file cut short");
  assert.deepEqual(renderLight(scene, { dither: false }), smooth);
  useNoise(noise);
  assert.deepEqual(renderLight(scene, { dither: false }), grainy);
});

test("the noise is fetched once, and a fetch that fails leaves the light without it", async () => {
  const asked = [];
  const file = () => noise.buffer.slice(noise.byteOffset, noise.byteOffset + noise.length);
  const get = (ok) => async (url) => (asked.push(url), { ok, arrayBuffer: async () => file() });
  assert.equal(await loadNoise("noise.bin", get(true)), true);
  assert.deepEqual(asked, ["noise.bin"]);
  assert.equal(await loadNoise("noise.bin", get(false)), false);
  assert.equal(await loadNoise("noise.bin", async () => Promise.reject(new TypeError("offline"))), false);
  assert.equal(await loadNoise("", get(true)), false, "a page that doesn't list it");
  assert.equal(asked.length, 2);
  useNoise(noise);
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
