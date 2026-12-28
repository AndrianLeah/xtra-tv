// The page of a report: shows what the link has, and helps to send it. Nothing goes anywhere but by the visitor's hand.
import { pickLanguage, storedLanguage } from "../language.js";
import { isCrash, issueAddress, whole } from "./message.js";
import { canUnpack, unpack } from "./unpack.js";

const find = (selector) => document.querySelector(selector);

const main = find("main");
const title = find("h1");
const lead = find(".lead");
const field = find("textarea");
const issue = find(".issue");
const share = find(".share");
const copy = find(".copy");
const lines = find(".lines");
const more = find(".more");
const status = find('[role="status"]');
const byHand = find(".by-hand"); // Shows only where this browser keeps the clipboard from the page.

const FORM = issue.href;
const FIRST_LINES = 3;
const SAYS_COPIED = 3000; // milliseconds

const languages = JSON.parse(find("#report-words").textContent);
const language = pickLanguage(navigator.languages ?? [navigator.language], storedLanguage(), Object.keys(languages));
const words = (key) => languages[language][`report.${key}`];

const NAMES = { TV: "tv", Memory: "memory", Page: "page", When: "when", "Last time": "last-time" };

let report = null;
let copied = 0; // The timer that takes "Copied" back.

const written = () => field.value.trim();

/** Gives the link to GitHub its address, and says whether all of the report is in it. */
function addressIssue() {
  const { address, fits } = issueAddress(FORM, report, written(), words("paste"));
  issue.href = address;
  return fits;
}

// ---- the ways to send it

/** Without a crash there is nothing to send until something is written. */
function asksFirst() {
  if (isCrash(report) || written()) return false;
  field.focus();
  return true;
}

async function toClipboard(text) {
  try {
    await navigator.clipboard.writeText(text);
    return true;
  } catch {
    return asChosen(text);
  }
}

/** The browser inside another app often keeps the clipboard from a page, but not from who copies what is chosen. */
function asChosen(text) {
  const { activeElement } = document;
  const holder = document.createElement("textarea");
  holder.className = "visually-hidden";
  holder.readOnly = true; // Or a phone would bring up its keyboard.
  holder.value = text;
  document.body.append(holder);
  holder.select();
  const done = document.execCommand("copy");
  holder.remove();
  activeElement?.focus();
  return done;
}

function sayCopied(is) {
  clearTimeout(copied);
  copy.classList.toggle("done", is);
  status.classList.add("visually-hidden");
  status.textContent = is ? words("copied") : "";
  if (is) copied = setTimeout(sayCopied, SAYS_COPIED, false);
}

/** Copies what is sent; where the browser doesn't let it, all of it is there and chosen, to be copied by hand. */
async function copyAll() {
  const text = whole(report, written());
  putAway();
  if (await toClipboard(text)) return true;
  status.classList.remove("visually-hidden");
  status.textContent = words("refused");
  byHand.value = text;
  byHand.hidden = false;
  byHand.select();
  return false;
}

/** What was to be copied by hand is no longer what is sent, or needn't be. */
function putAway() {
  byHand.hidden = true;
  sayCopied(false);
}

issue.addEventListener("click", async (event) => {
  if (asksFirst()) {
    event.preventDefault();
  } else if (!addressIssue() && byHand.hidden) { // Once it shows, it has been copied by hand, and the form opens.
    event.preventDefault();
    if (await copyAll()) location.assign(issue.href);
  }
});

copy.addEventListener("click", async () => {
  if (!asksFirst() && await copyAll()) sayCopied(true);
});

share.hidden = !navigator.share;
share.addEventListener("click", () => {
  if (!asksFirst()) navigator.share({ text: whole(report, written()) }).catch(() => {}); // It can be left without choosing an app.
});

field.addEventListener("input", () => {
  putAway();
  addressIssue();
});

more.addEventListener("click", () => showLines(!lines.classList.contains("all")));

// ---- what shows

function showLines(all) {
  lines.classList.toggle("all", all);
  more.setAttribute("aria-expanded", all);
  more.textContent = all ? words("less") : words("all").replace("{n}", report.lines.length);
}

/** "32-bit" stays on one line: a mark that doesn't show keeps what is around it together. */
const kept = (text) => text.replaceAll("-", "-\u2060");

const element = (tag, text) => Object.assign(document.createElement(tag), { textContent: text });

function showLead(...sentences) {
  lead.textContent = "";
  lead.append(...sentences.map((key) => element("span", words(key))));
}

function showReport() {
  const kind = isCrash(report) ? "crash" : "problem";
  title.textContent = words(kind);
  if (kind === "crash") showLead("crash.lead.1", "crash.lead.2");
  else showLead("problem.lead");
  find("label").textContent = words(`${kind}.ask`);
  field.placeholder = words(`${kind}.hint`);
  find(".card dl").replaceChildren(...report.facts.flatMap(([name, said]) => [element("dt", NAMES[name] ? words(NAMES[name]) : name), element("dd", kept(said))]));
  find(".card hr").hidden = lines.hidden = kind !== "crash";
  more.hidden = report.lines.length <= FIRST_LINES;
  find(".first").textContent = report.lines.slice(0, FIRST_LINES).join("\n");
  find(".rest").textContent = report.lines.slice(FIRST_LINES).map((line) => `\n${line}`).join("");
  showLines(false);
  putAway();
  addressIssue();
  main.dataset.shows = "report";
}

function showNothing(...why) {
  title.textContent = words("none");
  showLead(...why);
  main.dataset.shows = "nothing";
}

/** The words of a version, which the page already asks for as it loads. */
async function wordsOf(version) {
  const link = find(`link[data-words="${version}"]`);
  if (!link) return null;
  const answer = await fetch(link.href);
  if (!answer.ok) throw new Error(`${link.href}: ${answer.status}`);
  return new Uint8Array(await answer.arrayBuffer());
}

async function show() {
  const { hash } = location;
  let found = null;
  let why = ["old"];
  if (canUnpack()) {
    try {
      found = await unpack(hash, wordsOf);
      why = ["none.lead.1", "none.lead.2"];
    } catch {
      why = ["unloaded.1", "unloaded.2"];
    }
  }
  if (hash !== location.hash) return; // Another link came meanwhile.
  report = found;
  if (report) showReport();
  else showNothing(...why);
  document.title = `${title.textContent.replace(/[\u00AD\u200B]/g, "")} - Xtra TV`; // Without the marks of where a line can break.
}

document.documentElement.lang = language;
find(".about").textContent = words("about");
issue.textContent = words("issue");
share.textContent = words("share");
find(".copy .before").textContent = words("copy");
find(".copy .after").textContent = words("copied");
find(".public").textContent = words("note");
find("h2").textContent = words("says");
lines.setAttribute("aria-label", words("lines"));
byHand.setAttribute("aria-label", words("says"));

addEventListener("hashchange", show);
show();
