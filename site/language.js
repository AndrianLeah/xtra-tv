// The page's language: a visitor who comes to the root goes to theirs, and a choice in the picker is remembered.
// On its own and first, so that who has to go elsewhere doesn't wait for the rest.

const STORAGE_KEY = "xtra-tv-language";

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

/** What was chosen in the picker, if anything. */
export function storedLanguage() {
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
  // A middle click opens the language in a new tab: it is a choice too.
  for (const type of ["click", "auxclick"]) {
    document.addEventListener(type, (event) => {
      const link = event.target.closest?.("a[data-lang]");
      if (!link) return;
      remember(link.dataset.lang);
      link.hash = location.hash;
    });
  }
}

if (typeof document !== "undefined") {
  redirectRoot(JSON.parse(document.getElementById("language-data")?.textContent || "[]"));
  wirePicker();
}
