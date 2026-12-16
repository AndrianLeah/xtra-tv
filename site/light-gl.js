// The light on the GPU: light.js's renderLight as a fragment shader, one pixel per step, for every frame of the motion.
// It reads the same noise tables as the CPU and sums the same light in linear light; light.js gives it each scene
// (shaderScene) and keeps the CPU's render as the reference and the fallback.
import { dust22, dust6, rays21, rays5 } from "./light-noise.js";

const SHADES = 4;

const VERTEX = `
attribute vec2 corner;
void main() {
  gl_Position = vec4(corner, 0.0, 1.0);
}`;

// GLSL ES 1.00, for WebGL 1 and 2 alike. Uniform arrays are read at constant indices only, as WebGL 1 asks.
const FRAGMENT = `
precision highp float;

uniform sampler2D tables;  // 64 x 66: rows 0-31 the two dust tables side by side, rows 64 and 65 the two ray tables
uniform float pitch;       // CSS px per pixel (the scene's step)
uniform float top;         // the scene's top, in CSS px down the window
uniform float rows;        // the canvas's height in pixels
uniform vec2 source[2];    // each beam's a
uniform vec2 along[2];     // its unit direction
uniform vec4 shape[2];     // L, wa, wb, power
uniform vec2 decay[2];     // fade, noise table
uniform vec3 colour[2];    // linear
uniform vec3 white;
uniform float light;
uniform float flare;
uniform vec3 fadeTop;      // from, to, on
uniform vec3 fadeBottom;   // from, to, on
uniform vec4 shade[${SHADES}];    // cx, cy, rx, ry
uniform float depth[${SHADES}];
uniform float dither;

float table(float column, float row) {
  vec4 t = texture2D(tables, (vec2(column, row) + 0.5) / vec2(64.0, 66.0));
  return (t.r * 65280.0 + t.g * 255.0) / 65535.0;
}

float rayNoise(float which, float x) {
  float f = floor(x);
  float u = x - f;
  float g0 = table(mod(f, 64.0), 64.0 + which);
  float g1 = table(mod(f + 1.0, 64.0), 64.0 + which);
  return g0 + (g1 - g0) * (u * u * (3.0 - 2.0 * u));
}

float dustNoise(float which, float x, float y) {
  float i = floor(x);
  float j = floor(y);
  float u = x - i;
  float v = y - j;
  float su = u * u * (3.0 - 2.0 * u);
  float sv = v * v * (3.0 - 2.0 * v);
  float i0 = which * 32.0 + mod(i, 32.0);
  float i1 = which * 32.0 + mod(i + 1.0, 32.0);
  float j0 = mod(j, 32.0);
  float j1 = mod(j + 1.0, 32.0);
  float a = table(i0, j0);
  float b = table(i0, j1);
  float up = a + (table(i1, j0) - a) * su;
  float down = b + (table(i1, j1) - b) * su;
  return up + (down - up) * sv;
}

// light.py's Beam.at.
float beam(vec2 p, vec2 a, vec2 u, vec4 s, vec2 f) {
  vec2 d = p - a;
  float t = dot(d, u) / s.x;
  float h = (s.y + (s.z - s.y) * t) / 2.0;
  if (h <= 1.0) return 0.0;
  float q = (d.x * u.y - d.y * u.x) / h;
  float m = abs(q);
  float soft = 0.5 + 0.45 * clamp(t, 0.0, 1.2);
  float e = clamp((1.0 + soft * 0.5 - m) / soft, 0.0, 1.0);
  e = e * e * (3.0 - 2.0 * e);
  if (e == 0.0 && m > 8.0) return 0.0;
  float fall = -f.x * max(-0.2, t);
  float halo = 0.06 * exp(fall - max(0.0, m - 0.6) * 1.1);
  if (e == 0.0) return halo * s.w;
  float rays = 0.62 + 0.5 * rayNoise(f.y, q * 2.6 + 40.0) + 0.22 * rayNoise(f.y, q * 8.3 + 11.0);
  float dust = 0.5 + 0.75 * dustNoise(f.y, p.x / 300.0, p.y / 300.0) + 0.25 * dustNoise(f.y, p.x / 110.0 + 9.0, p.y / 110.0);
  return (e * rays * dust * exp(fall) + halo) * s.w;
}

float hash(vec2 p) {
  vec3 q = fract(vec3(p.xyx) * 0.1031);
  q += dot(q, q.yzx + 33.33);
  return fract((q.x + q.y) * q.z);
}

void main() {
  vec2 cell = floor(gl_FragCoord.xy);
  float x = cell.x * pitch + pitch * 0.5;
  float y = (rows - 1.0 - cell.y) * pitch + pitch * 0.5 - top;
  vec2 p = vec2(x, y);
  float e0 = beam(p, source[0], along[0], shape[0], decay[0]);
  float e1 = beam(p, source[1], along[1], shape[1], decay[1]);
  float k = 1.0;
  if (fadeTop.z > 0.5) k *= smoothstep(fadeTop.x, fadeTop.y, y);
  if (fadeBottom.z > 0.5) k *= 1.0 - smoothstep(fadeBottom.x, fadeBottom.y, y);
  for (int n = 0; n < ${SHADES}; n++) {
    vec4 s = shade[n];
    float across = (x - s.x) / s.z;
    float down = (y - s.y) / s.w;
    k *= 1.0 - depth[n] * exp(-1.6 * across * across) * exp(-1.6 * down * down);
  }
  vec3 lit = (e0 * colour[0] + e1 * colour[1] + flare * e0 * e1 * white) * k;
  vec3 v = 1.0 - exp(-lit);
  // The light dims the finished picture, as Opening.kt draws it with alpha = light.
  vec3 encoded = light * 255.0 * mix(v * 12.92, 1.055 * pow(v, vec3(1.0 / 2.4)) - 0.055, step(0.0031308, v));
  float grain = 0.0;
  if (dither > 0.5 && max(encoded.r, max(encoded.g, encoded.b)) > 1.0) {
    grain = (hash(cell) - hash(cell + vec2(37.0, 17.0))) * 0.9;  // a dither of one level: no bands in the dark tones
  }
  gl_FragColor = vec4((encoded + grain) / 255.0, 1.0);
}`;

/** The noise tables as a 64 x 66 RGBA texture, each value in 16 bits (red the high byte, green the low). */
function noiseTexels() {
  const texels = new Uint8Array(64 * 66 * 4);
  const put = (column, row, value) => {
    const n = Math.round(value * 65535);
    const at = (row * 64 + column) * 4;
    texels[at] = n >> 8;
    texels[at + 1] = n & 255;
    texels[at + 3] = 255;
  };
  [dust6, dust22].forEach((dust, which) => dust.forEach((v, n) => put(which * 32 + (n & 31), n >> 5, v)));
  [rays5, rays21].forEach((rays, which) => rays.forEach((v, n) => put(n, 64 + which, v)));
  return texels;
}

function compile(gl, type, source) {
  const shader = gl.createShader(type);
  gl.shaderSource(shader, source);
  gl.compileShader(shader);
  if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS) && !gl.isContextLost()) {
    throw new Error(gl.getShaderInfoLog(shader) || "the light's shader did not compile");
  }
  return shader;
}

/**
 * A painter for `canvas`, or null without WebGL or a fragment shader's full precision: WebGL 2 where there is one, else
 * WebGL 1 (`webgl2: false` asks for 1, for the check). `onLost` is called once if the context is lost: the canvas is
 * then the GPU's, and the caller draws on a new one.
 */
export function glPainter(canvas, onLost = () => {}, { webgl2 = true, onRestored = () => {} } = {}) {
  const options = { alpha: true, antialias: false, depth: false, stencil: false, premultipliedAlpha: true, preserveDrawingBuffer: false };
  const gl = (webgl2 && canvas.getContext("webgl2", options)) || canvas.getContext("webgl", options);
  if (!gl) return null;
  const precision = gl.getShaderPrecisionFormat(gl.FRAGMENT_SHADER, gl.HIGH_FLOAT);
  if (!precision || precision.precision < 23) return null;
  const program = gl.createProgram();
  gl.attachShader(program, compile(gl, gl.VERTEX_SHADER, VERTEX));
  gl.attachShader(program, compile(gl, gl.FRAGMENT_SHADER, FRAGMENT));
  gl.bindAttribLocation(program, 0, "corner");
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return null;
  gl.useProgram(program);

  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, -1, 1, 1, -1, 1, 1]), gl.STATIC_DRAW);
  gl.enableVertexAttribArray(0);
  gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);

  gl.activeTexture(gl.TEXTURE0);
  gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
  gl.pixelStorei(gl.UNPACK_ALIGNMENT, 1);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 64, 66, 0, gl.RGBA, gl.UNSIGNED_BYTE, noiseTexels());
  for (const [name, value] of [["TEXTURE_MIN_FILTER", "NEAREST"], ["TEXTURE_MAG_FILTER", "NEAREST"], ["TEXTURE_WRAP_S", "CLAMP_TO_EDGE"], ["TEXTURE_WRAP_T", "CLAMP_TO_EDGE"]]) {
    gl.texParameteri(gl.TEXTURE_2D, gl[name], gl[value]);
  }

  const at = (name) => gl.getUniformLocation(program, name);
  const u = Object.fromEntries(
    ["tables", "pitch", "top", "rows", "source", "along", "shape", "decay", "colour", "white", "light", "flare", "fadeTop", "fadeBottom", "shade", "depth", "dither"]
      .map((name) => [name, at(name)]),
  );
  gl.uniform1i(u.tables, 0);
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.ONE, gl.ONE); // two lights on screen at once add up

  let lost = false;
  // preventDefault: the browser may then restore the context, and the page hears of it.
  canvas.addEventListener("webglcontextlost", (event) => {
    event.preventDefault();
    if (lost) return;
    lost = true;
    onLost();
  });
  canvas.addEventListener("webglcontextrestored", () => onRestored());

  return {
    kind: "gl",
    canvas,
    gl,
    resize(width, height) {
      if (canvas.width !== width) canvas.width = width;
      if (canvas.height !== height) canvas.height = height;
    },
    /** Draws `scenes` (light.js's shaderScene), each over the whole canvas. */
    draw(scenes, { dither = true } = {}) {
      if (lost) return;
      gl.viewport(0, 0, canvas.width, canvas.height);
      gl.clearColor(0, 0, 0, 0);
      gl.clear(gl.COLOR_BUFFER_BIT);
      gl.uniform1f(u.rows, canvas.height);
      gl.uniform1f(u.dither, dither ? 1 : 0);
      for (const scene of scenes) {
        gl.uniform1f(u.pitch, scene.step);
        gl.uniform1f(u.top, scene.top);
        gl.uniform2fv(u.source, scene.beams.flatMap((b) => b.a));
        gl.uniform2fv(u.along, scene.beams.flatMap((b) => b.u));
        gl.uniform4fv(u.shape, scene.beams.flatMap((b) => b.shape));
        gl.uniform2fv(u.decay, scene.beams.flatMap((b) => b.fade));
        gl.uniform3fv(u.colour, scene.beams.flatMap((b) => b.colour));
        gl.uniform3fv(u.white, scene.white);
        gl.uniform1f(u.light, scene.light);
        gl.uniform1f(u.flare, scene.flare);
        gl.uniform3fv(u.fadeTop, scene.fadeTop ? [...scene.fadeTop, 1] : [0, 1, 0]);
        gl.uniform3fv(u.fadeBottom, scene.fadeBottom ? [...scene.fadeBottom, 1] : [0, 1, 0]);
        const shades = [];
        const depths = [];
        for (let n = 0; n < SHADES; n++) {
          const [cx, cy, rx, ry, depth] = scene.shades[n] ?? [0, 0, 1, 1, 0];
          shades.push(cx, cy, rx, ry);
          depths.push(depth);
        }
        gl.uniform4fv(u.shade, shades);
        gl.uniform1fv(u.depth, depths);
        gl.drawArrays(gl.TRIANGLES, 0, 6);
      }
    },
  };
}
