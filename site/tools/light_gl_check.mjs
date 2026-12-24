// Checks the light's shader against the CPU's renderLight, in headless Chrome (WebGL through SwiftShader).
//
//   node site/tools/light_gl_check.mjs
//
// For each picture of tests/light-reference.json, at rest (d = 0) and without the dither, the shader must match
// renderLight within 2 levels per channel at the reference points (R18), in WebGL 2 and in WebGL 1. It also prints the
// largest and mean difference over every pixel, the shader against Python's reference points, and the same comparison
// with the beams swung and dimming (d = 0.25, 0.5, 0.75, 0.9). Set CHROME to the browser's path if it is not in the
// usual place. Exits 1 on a failure.
import { spawn } from "node:child_process";
import { existsSync, mkdtempSync, readFileSync, rmSync } from "node:fs";
import { createServer } from "node:http";
import { tmpdir } from "node:os";
import { extname, join, normalize } from "node:path";
import { fileURLToPath } from "node:url";

const SITE = fileURLToPath(new URL("..", import.meta.url));
const LIMIT = 2;
const CHROMES = [
  process.env.CHROME,
  "C:/Program Files/Google/Chrome/Application/chrome.exe",
  "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
  "/usr/bin/google-chrome",
  "/usr/bin/chromium",
].filter(Boolean);

// The page that runs the comparison: light.js and light-gl.js as the site serves them.
const HARNESS = `<!doctype html><meta charset="utf-8"><script type="module">
import { renderLight, sceneFor, shaderScene, useNoise } from "./light.js";
import { glPainter } from "./light-gl.js";
const reference = await (await fetch("./tests/light-reference.json")).json();
if (!useNoise(await (await fetch("./light-noise.bin")).arrayBuffer())) throw new Error("no noise");

function shader(scene, webgl2) {
  const canvas = document.createElement("canvas");
  const w = Math.floor(scene.width / scene.step);
  const h = Math.floor((scene.height - (scene.from ?? 0)) / scene.step);
  canvas.width = w;
  canvas.height = h;
  const painter = glPainter(canvas, undefined, { webgl2 });
  if (!painter) throw new Error("no WebGL");
  // The canvas starts at the picture's first row, which may be over the scene's top.
  painter.draw([shaderScene(scene, -(scene.from ?? 0))], { dither: false });
  const { gl } = painter;
  const flipped = new Uint8Array(w * h * 4);
  gl.readPixels(0, 0, w, h, gl.RGBA, gl.UNSIGNED_BYTE, flipped);
  const out = new Uint8Array(w * h * 4);
  for (let j = 0; j < h; j++) out.set(flipped.subarray((h - 1 - j) * w * 4, (h - j) * w * 4), j * w * 4);
  gl.getExtension("WEBGL_lose_context")?.loseContext();
  return { out, version: gl instanceof WebGL2RenderingContext ? 2 : 1 };
}

window.results = (async () => {
  const rows = [];
  for (const [key, picture] of Object.entries(reference)) {
    for (const [d, webgl2] of [[0, true], [0, false], [0.25, true], [0.5, true], [0.5, false], [0.75, true], [0.9, true], [0.9, false]]) {
      const scene = sceneFor(picture.name, picture.width, { ...picture.options, d });
      const cpu = renderLight(scene, { dither: false });
      const { out: gpu, version } = shader(scene, webgl2);
      const columns = scene.width / scene.step;
      let worst = 0, total = 0, over = 0, points = 0, python = 0;
      for (let n = 0; n < cpu.length; n += 4) {
        for (let c = 0; c < 3; c++) {
          const off = Math.abs(cpu[n + c] - gpu[n + c]);
          worst = Math.max(worst, off);
          total += off;
          if (off > ${LIMIT}) over++;
        }
      }
      for (const { i, j, rgb } of picture.points) {
        const at = (j * columns + i) * 4;
        for (let c = 0; c < 3; c++) {
          points = Math.max(points, Math.abs(cpu[at + c] - gpu[at + c]));
          if (d === 0) python = Math.max(python, Math.abs(rgb[c] - gpu[at + c]));
        }
      }
      rows.push({ key, d, version, points, worst, mean: total / (cpu.length * 0.75), over, python: d === 0 ? python : null });
    }
  }
  return rows;
})();
</script>`;

const TYPES = { ".js": "text/javascript", ".json": "application/json", ".html": "text/html" };

function serve() {
  const server = createServer((request, response) => {
    const path = decodeURIComponent(new URL(request.url, "http://localhost").pathname);
    if (path === "/check.html") {
      response.writeHead(200, { "content-type": "text/html" });
      return response.end(HARNESS);
    }
    const file = normalize(join(SITE, path));
    if (!file.startsWith(normalize(SITE)) || !existsSync(file)) {
      response.writeHead(404);
      return response.end();
    }
    response.writeHead(200, { "content-type": TYPES[extname(file)] ?? "application/octet-stream" });
    response.end(readFileSync(file));
  });
  return new Promise((resolve) => server.listen(0, "127.0.0.1", () => resolve(server)));
}

async function cdp(url) {
  const socket = new WebSocket(url);
  await new Promise((resolve, reject) => {
    socket.onopen = resolve;
    socket.onerror = reject;
  });
  let id = 0;
  const pending = new Map();
  socket.onmessage = (event) => {
    const message = JSON.parse(event.data);
    if (pending.has(message.id)) {
      pending.get(message.id)(message);
      pending.delete(message.id);
    }
  };
  return {
    send: (method, params = {}, sessionId) =>
      new Promise((resolve) => {
        pending.set(++id, resolve);
        socket.send(JSON.stringify({ id, method, params, sessionId }));
      }),
    close: () => socket.close(),
  };
}

const chrome = CHROMES.find((path) => existsSync(path));
if (!chrome) {
  console.error("No Chrome found: set CHROME to its path.");
  process.exit(2);
}
const server = await serve();
const profile = mkdtempSync(join(tmpdir(), "light-gl-check-"));
const port = 9300 + Math.floor(Math.random() * 400);
const browser = spawn(chrome, [
  "--headless=new", `--remote-debugging-port=${port}`, `--user-data-dir=${profile}`, "--use-angle=swiftshader",
  "--enable-unsafe-swiftshader", "--no-first-run", "about:blank",
], { stdio: "ignore" });
let failed = true;
try {
  let version;
  for (let n = 0; n < 100 && !version; n++) {
    try {
      version = await (await fetch(`http://127.0.0.1:${port}/json/version`)).json();
    } catch {
      await new Promise((resolve) => setTimeout(resolve, 100));
    }
  }
  const client = await cdp(version.webSocketDebuggerUrl);
  const { result: target } = await client.send("Target.createTarget", { url: `http://127.0.0.1:${server.address().port}/check.html` });
  const { result: session } = await client.send("Target.attachToTarget", { targetId: target.targetId, flatten: true });
  let value;
  for (let n = 0; n < 600 && value === undefined; n++) {
    const reply = await client.send("Runtime.evaluate", { expression: "window.results", awaitPromise: true, returnByValue: true }, session.sessionId);
    if (reply.result?.exceptionDetails) throw new Error(reply.result.exceptionDetails.exception?.description ?? reply.result.exceptionDetails.text);
    value = reply.result?.result?.value;
    if (value === undefined) await new Promise((resolve) => setTimeout(resolve, 100));
  }
  client.close();
  console.log("picture                d     WebGL  at the points  largest  mean    pixels > 2  against Python");
  for (const row of value) {
    console.log(
      `${row.key.padEnd(22)} ${row.d.toFixed(2)}  ${row.version}      ${String(row.points).padEnd(13)}  ${String(row.worst).padEnd(7)}  ` +
        `${row.mean.toFixed(3)}   ${String(row.over).padEnd(10)}  ${row.python ?? ""}`,
    );
  }
  failed = value.some((row) => row.points > LIMIT || (row.python !== null && row.python > LIMIT + 1));
  console.log(failed ? "FAILED: the shader is more than 2 levels from the CPU at a reference point." : "The shader matches the CPU within 2 levels at every reference point.");
} finally {
  browser.kill();
  server.close();
  // Windows keeps the profile's files a moment after the browser has gone.
  browser.once("exit", () => rmSync(profile, { recursive: true, force: true, maxRetries: 12, retryDelay: 200 }));
}
process.exitCode = failed ? 1 : 0;
