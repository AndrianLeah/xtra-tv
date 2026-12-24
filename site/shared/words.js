// What the scripts say, in the page's language: the TV's own words ("app.…", the app's) and what is told aloud ("say.…").
// build.py writes them in the page (`#words`); every other text is in the HTML.

const page = typeof document === "undefined" ? null : document;
export const LANG = page?.documentElement.lang || "en";

/** The text of `key` in `table`, with each {name} taken from `values`; the key itself when there is none. */
export function wordIn(table, key, values = {}) {
  return (table[key] ?? key).replace(/\{(\w+)\}/g, (whole, name) => values[name] ?? whole);
}

const table = JSON.parse(page?.getElementById("words")?.textContent || "{}");
export const t = (key, values) => wordIn(table, key, values);
