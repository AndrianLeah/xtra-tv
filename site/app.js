// The landing page's behaviour: the language, the switchers, the index and the remote's arrow keys.
// Nothing here runs without JavaScript's `.js` class: the page is complete without it.

const STORAGE_KEY = "xtra-tv-language";
const WIDE_INDEX = "(min-width: 1320px)";

/** The page's language for these browser languages: a stored choice first, then the browser's, else English. */
export function pickLanguage(browserLanguages, stored, codes) {
  const byLowerCase = new Map(codes.map((code) => [code.toLowerCase(), code]));
  const known = (code) => byLowerCase.get(String(code).toLowerCase());

  const choice = stored && known(stored);
  if (choice) return choice;

  for (const language of browserLanguages ?? []) {
    const tag = String(language).toLowerCase();
    const base = tag.split("-")[0];
    let match = known(tag);
    if (!match && base === "zh") {
      const traditional = /^zh-(tw|hk|mo)\b/.test(tag) || tag.includes("-hant");
      match = known(traditional ? "zh-TW" : "zh-CN");
    }
    if (!match && base === "pt") match = known("pt-BR");
    if (!match) match = known(base);
    if (match) return match;
  }
  return "en";
}

/** The index of the control the arrow key moves focus to, or `current` when there is none. */
export function nextFocus(rects, current, key) {
  const centre = (rect) => ({ x: rect.x + rect.w / 2, y: rect.y + rect.h / 2 });
  const here = rects[current];
  const sameRow = (a, b) => Math.abs(centre(a).y - centre(b).y) < Math.min(a.h, b.h) / 2;

  if (key === "ArrowLeft" || key === "ArrowRight") {
    const sign = key === "ArrowRight" ? 1 : -1;
    let best = current;
    let bestDistance = Infinity;
    rects.forEach((rect, i) => {
      const distance = (centre(rect).x - centre(here).x) * sign;
      if (i !== current && sameRow(rect, here) && distance > 0 && distance < bestDistance) {
        best = i;
        bestDistance = distance;
      }
    });
    return best;
  }

  if (key === "ArrowUp" || key === "ArrowDown") {
    const sign = key === "ArrowDown" ? 1 : -1;
    const others = [];
    rects.forEach((rect, i) => {
      if (!sameRow(rect, here) && (centre(rect).y - centre(here).y) * sign > 0) others.push(i);
    });
    if (others.length === 0) return current;
    const gap = (i) => Math.abs(centre(rects[i]).y - centre(here).y);
    const nearest = others.reduce((a, b) => (gap(b) < gap(a) ? b : a));
    const row = others.filter((i) => sameRow(rects[i], rects[nearest]));
    const away = (i) => Math.abs(centre(rects[i]).x - centre(here).x);
    return row.reduce((a, b) => (away(b) < away(a) ? b : a));
  }
  return current;
}

function storedLanguage() {
  try {
    return localStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}

function remember(code) {
  try {
    localStorage.setItem(STORAGE_KEY, code);
  } catch {
    // A private window that refuses storage still follows the link.
  }
}

function redirectRoot(languages) {
  if (document.documentElement.lang !== "en") return;
  // Only the languages built so far: the picker lists them.
  const built = new Set([...document.querySelectorAll("a[data-lang]")].map((link) => link.dataset.lang));
  const offered = languages.filter((language) => built.has(language.code));
  const choice = pickLanguage(navigator.languages ?? [navigator.language], storedLanguage(), offered.map((l) => l.code));
  const target = offered.find((language) => language.code === choice);
  if (target && target.dir) location.replace(target.dir + "/" + location.hash);
}

function wirePicker() {
  document.addEventListener("click", (event) => {
    const link = event.target.closest?.("a[data-lang]");
    if (!link) return;
    remember(link.dataset.lang);
    link.hash = location.hash;
  });
}

function wireSwitchers() {
  for (const group of document.querySelectorAll("[data-switch]")) {
    const tabs = [...group.querySelectorAll('[role="tab"]')];
    const show = (chosen) => {
      for (const tab of tabs) {
        const selected = tab === chosen;
        tab.setAttribute("aria-selected", String(selected));
        const panel = document.getElementById(tab.getAttribute("aria-controls"));
        if (panel) panel.hidden = !selected;
      }
    };
    for (const tab of tabs) tab.addEventListener("click", () => show(tab));
  }
}

function wireIndex() {
  const nav = document.querySelector("nav.index");
  if (!nav) return;
  const button = nav.querySelector(".index-button");
  const now = nav.querySelector(".index-now");
  const links = [...nav.querySelectorAll('.index-list a[href^="#"]')];
  const sectionLinks = new Map();
  for (const link of links) {
    const id = link.getAttribute("href").slice(1);
    const section = document.getElementById(id);
    if (section && section.matches("section, header")) sectionLinks.set(section, link);
  }
  sectionLinks.delete(document.getElementById("top"));
  sectionLinks.delete(document.getElementById("languages"));

  const setOpen = (open) => button.setAttribute("aria-expanded", String(open));
  const isOpen = () => button.getAttribute("aria-expanded") === "true";

  button.addEventListener("click", () => setOpen(!isOpen()));
  nav.querySelector(".index-list").addEventListener("click", (event) => {
    if (event.target.closest("a") && isOpen()) {
      setOpen(false);
      button.focus();
    }
  });
  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && isOpen()) {
      setOpen(false);
      button.focus();
    }
  });
  matchMedia(WIDE_INDEX).addEventListener("change", () => setOpen(false));

  if (typeof IntersectionObserver === "undefined") return;

  // The current section is the one under a line a little above the middle of the window.
  const crossing = new Set();
  const mark = () => {
    const sections = [...sectionLinks.keys()];
    const current = sections.filter((section) => crossing.has(section)).pop();
    for (const [section, link] of sectionLinks) {
      if (section === current) link.setAttribute("aria-current", "true");
      else link.removeAttribute("aria-current");
    }
    if (current) now.textContent = sectionLinks.get(current).querySelector("span").textContent;
  };
  const spy = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (entry.isIntersecting) crossing.add(entry.target);
        else crossing.delete(entry.target);
      }
      mark();
    },
    { rootMargin: "-40% 0px -59% 0px" },
  );
  for (const section of sectionLinks.keys()) spy.observe(section);

  // The narrow button waits until the hero has scrolled away, and steps aside while it would sit on a Download button.
  const hero = document.getElementById("top");
  const downloads = [...document.querySelectorAll("#install [data-download]")];
  let heroVisible = false;
  let frame = 0;
  const place = () => {
    frame = 0;
    let covers = false;
    if (!heroVisible && downloads.length) {
      button.hidden = false;
      const here = button.getBoundingClientRect();
      covers = downloads.some((link) => {
        const there = link.getBoundingClientRect();
        return there.right > here.left && there.left < here.right && there.bottom > here.top && there.top < here.bottom;
      });
    }
    button.hidden = heroVisible || covers;
    if (button.hidden) setOpen(false);
  };
  const schedule = () => {
    if (!frame) frame = requestAnimationFrame(place);
  };
  addEventListener("scroll", schedule, { passive: true });
  addEventListener("resize", schedule);
  if (hero) {
    new IntersectionObserver((entries) => {
      heroVisible = entries[entries.length - 1].isIntersecting;
      place();
    }).observe(hero);
  }
}

function wireArrowKeys() {
  const ARROWS = new Set(["ArrowLeft", "ArrowRight", "ArrowUp", "ArrowDown"]);
  document.addEventListener("keydown", (event) => {
    if (!ARROWS.has(event.key) || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return;
    const here = document.activeElement;
    if (!here || !here.matches("[data-focusable]")) return;
    const controls = [...document.querySelectorAll("[data-focusable]")].filter((el) => el.getClientRects().length > 0);
    const current = controls.indexOf(here);
    if (current < 0) return;
    const rects = controls.map((el) => {
      const { left, top, width, height } = el.getBoundingClientRect();
      return { x: left, y: top, w: width, h: height };
    });
    const next = nextFocus(rects, current, event.key);
    event.preventDefault();
    if (next !== current) controls[next].focus();
  });
}

export function init() {
  if (document.documentElement.classList.contains("no-js")) return;
  const data = document.getElementById("language-data");
  const languages = data ? JSON.parse(data.textContent) : [];
  redirectRoot(languages);
  wirePicker();
  wireSwitchers();
  wireIndex();
  wireArrowKeys();
}

if (typeof document !== "undefined") init();
