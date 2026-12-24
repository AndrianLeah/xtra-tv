// Starts the page's parts: the first window's at once, the others when they are near or the page has time. When one of
// them doesn't come the page is the one without scripts (`withoutScripts`, in its head).
import { mountArrows } from "./shared/arrows.js";
import { mountButtons } from "./shared/buttons.js";
import { mountIndex } from "./shared/index-nav.js";
import { mount as mountHero } from "./hero/hero.js";

/** What waits: where each part comes from, and the section it belongs to. */
const LATER = {
  evening: () => import("./evening/evening.js"),
  chat: () => import("./chat/chat.js"),
  tv: () => import("./pieces/pieces.js"),
};

const mounted = [];
let plain = false;

/** A part that doesn't come would leave a dead remote, a scene with nothing in it or no index. */
function giveUp(error) {
  if (plain) return;
  plain = true;
  console.error(error);
  near.disconnect();
  for (const part of mounted.splice(0)) part.destroy();
  window.withoutScripts();
}

const begun = new Map();
/** Fetches and mounts the part of a section, once. */
function begin(id) {
  if (!begun.has(id)) {
    begun.set(id, LATER[id]().then((part) => {
      if (!plain) mounted.push(part.mount(document));
    }).catch(giveUp));
  }
  return begun.get(id);
}

const near = new IntersectionObserver((entries) => {
  for (const { isIntersecting, target } of entries) {
    if (!isIntersecting) continue;
    near.unobserve(target);
    begin(target.id);
  }
}, { rootMargin: "150% 0px" });

const idle = window.requestIdleCallback ?? ((run) => setTimeout(run, 200));

async function start() {
  try {
    for (const mount of [mountHero, mountButtons, mountIndex]) mounted.push(mount(document));
  } catch (error) {
    return giveUp(error);
  }
  mountArrows();
  for (const id of Object.keys(LATER)) near.observe(document.getElementById(id));
  for (const id of Object.keys(LATER)) {
    await new Promise((run) => idle(run, { timeout: 2000 }));
    if (!plain) await begin(id);
  }
}

start();
