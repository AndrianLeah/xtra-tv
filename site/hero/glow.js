// The light the TV gives off: a rim that falls away from its edges, drawn once with a dither so that the dark end has no
// bands, and a soft spot of the focused channel's colour behind it, that goes along with the focus (hero.css).
import { clamp } from "../shared/numbers.js";

/** How far the light reaches, in parts of the TV's width, and how fast it falls. */
const REACH = 0.25;
const FALL = 0.12;
const SCALE = 1 / 3; // the light is soft: a third of the pixels are enough
const LEVEL = 3.5; // of the dither, in levels of 255: about one once the colour is on it

let rim; // the mask's address, the same for every width: it is stretched

/** A quiet moment: drawing it takes some tens of ms, and the page and its first picture come first. */
const quiet = () => new Promise((done) => (window.requestIdleCallback ? requestIdleCallback(done, { timeout: 2000 }) : setTimeout(done, 200)));

/** A TV 1040 wide with rounded corners, and the light around it. */
function drawRim() {
  const [w, h, margin, corner] = [1040, 585, 1040 * REACH, 25];
  const canvas = document.createElement("canvas");
  canvas.width = Math.round((w + 2 * margin) * SCALE);
  canvas.height = Math.round((h + 2 * margin) * SCALE);
  const context = canvas.getContext("2d", { willReadFrequently: true }); // in memory: its pixels are written and read once
  const image = context.createImageData(canvas.width, canvas.height);
  let seed = 7;
  const random = () => {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    return seed / 4294967296;
  };
  for (let j = 0, at = 3; j < canvas.height; j++) {
    const y = Math.abs((j + 0.5) / SCALE - canvas.height / SCALE / 2) - h / 2 + corner;
    for (let i = 0; i < canvas.width; i++, at += 4) {
      const x = Math.abs((i + 0.5) / SCALE - canvas.width / SCALE / 2) - w / 2 + corner;
      const [out, over] = [x > 0 ? x : 0, y > 0 ? y : 0];
      const d = Math.max(0, Math.sqrt(out * out + over * over) - corner);
      const t = clamp((d / margin - 0.45) / 0.55);
      const light = Math.exp(-d / (w * FALL)) * (1 - t * t * (3 - 2 * t));
      image.data[at] = light > 0 ? light * 255 + (random() - random()) * LEVEL + 0.5 : 0;
    }
  }
  context.putImageData(image, 0, 0);
  return new Promise((done) => canvas.toBlob((blob) => done(blob ? URL.createObjectURL(blob) : null)));
}

export function createGlow(el) {
  const spot = el.querySelector(".herotv-spot");
  let gone = false;
  rim ??= quiet().then(drawRim).then(async (url) => {
    // Ready before it shows, so that it comes in whole.
    if (url) await Object.assign(new Image(), { src: url }).decode().catch(() => {});
    return url;
  });
  rim.then((url) => {
    if (gone || !url) return;
    el.style.setProperty("--herotv-rim", `url(${url})`);
    el.classList.add("is-lit");
  });
  return {
    el,
    colour(value) {
      el.style.setProperty("--herotv-light", value);
    },
    /** The spot goes `x` and `y` px from the TV's middle. */
    at(x, y, scale = 1) {
      spot.style.transform = `translate(${x.toFixed(1)}px, ${y.toFixed(1)}px) scale(${scale})`;
    },
    destroy() {
      gone = true;
      el.classList.remove("is-lit");
      for (const name of ["--herotv-light", "--herotv-rim", "transform"]) el.style.removeProperty(name);
      spot.style.transform = "";
    },
  };
}
