import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";
import { issueAddress, titleOf, whole } from "../report/message.js";
import { unpack } from "../report/unpack.js";

// The same examples as the app's own test (ReportLinksTest): what one packs, the other reads.
const EXAMPLES = JSON.parse(readFileSync(new URL("./reports.json", import.meta.url), "utf8"));
const WORDS = new Uint8Array(readFileSync(new URL("../report/words/words-1.txt", import.meta.url)));
const wordsOf = async (version) => (version === 1 ? WORDS : null);
const FORM = "https://github.com/AndrianLeah/xtra-tv/issues/new";
const PASTE = "Paste the report here: it has been copied.";

const hashOf = (example) => example.link.slice(example.link.indexOf("#"));
const read = (hash) => unpack(hash, wordsOf);
const CRASH = EXAMPLES.find((example) => example.report.includes("") && example.report.length > 8);
const NONE = EXAMPLES.find((example) => !example.report.includes(""));

/** A link that holds `text` as it is, in a block that isn't packed: anybody can write one. */
function linkOf(text) {
  const bytes = new TextEncoder().encode(text);
  const packed = [1, 1, bytes.length & 255, bytes.length >> 8, ~bytes.length & 255, (~bytes.length >> 8) & 255, ...bytes];
  return `#${BigInt(`0x${packed.map((byte) => byte.toString(16).padStart(2, "0")).join("")}`)}`;
}

test("every example comes back with all it says", async () => {
  assert.ok(EXAMPLES.length >= 5);
  for (const example of EXAMPLES) {
    const report = await read(hashOf(example));
    const end = example.report.indexOf("");
    assert.deepEqual(report.facts.map(([name, said], i) => (i === 0 ? `${name} ${said}` : `${name}: ${said}`)), end < 0 ? example.report : example.report.slice(0, end), example.name);
    assert.deepEqual(report.lines, end < 0 ? [] : example.report.slice(end + 1), example.name);
  }
});

test("a # written as %23 and a full stop after it change nothing", async () => {
  const digits = hashOf(CRASH).slice(1);
  const report = await read(`#${digits}`);
  assert.deepEqual(await read(`#%23${digits}`), report);
  assert.deepEqual(await read(`#${digits}.`), report);
});

test("what is no whole report is none", async () => {
  const hash = hashOf(CRASH);
  for (const other of ["", "#", "#top", "#12345", hash.slice(0, -9), hash.replace("#", "#9"), `#${"7".repeat(3001)}`, linkOf("Hello"), linkOf("Cathode 0.3.0")]) {
    assert.equal(await read(other), null, other.slice(0, 40));
  }
});

test("words that don't come are not the link's fault", async () => {
  await assert.rejects(unpack(hashOf(CRASH), async () => { throw new Error("offline"); }));
});

test("of a link that somebody wrote only what looks like a report shows", async () => {
  const report = await read(linkOf([
    "Xtra TV 0.10.0", `TV: ${"x".repeat(500)}`, "Password: 1234", "Page: <img src=x onerror=alert(1)>", "",
    "java.lang.Error", "Your TV is at risk, call this number", "<script>alert(1)</script>", "at a.b.c:12", "at evil.example/path",
  ].join("\n")));
  assert.deepEqual(report.facts, [["Xtra TV", "0.10.0"], ["TV", "x".repeat(80)], ["Page", "<img src=x onerror=alert(1)>"]]);
  assert.deepEqual(report.lines, ["java.lang.Error", "at a.b.c:12"]);
});

test("the page writes texts, never markup", () => {
  assert.doesNotMatch(readFileSync(new URL("../report/report.js", import.meta.url), "utf8"), /innerHTML|outerHTML|insertAdjacent|document\.write/);
});

test("what is sent is what was written, then the report between its marks", async () => {
  const report = await read(hashOf(CRASH));
  assert.equal(whole(report, "After the ads."), ["After the ads.", "", "```", ...CRASH.report, "```"].join("\n"));
  assert.equal(whole(report, ""), ["```", ...CRASH.report, "```"].join("\n"));
});

test("a crash is named by its error, a problem by its first line", async () => {
  const crash = await read(hashOf(CRASH));
  const none = await read(hashOf(NONE));
  assert.equal(titleOf(crash, "whatever"), `Crash: ${crash.lines[0].split(":")[0]} in Xtra TV ${crash.facts[0][1]}`);
  assert.equal(titleOf(none, "The chat stops.\nEvery evening."), "The chat stops.");
  const long = titleOf(none, "The picture stops for a moment every time the chat has a message with more than a few emotes");
  assert.ok(long.length <= 80 && long.endsWith("…"), long);
});

test("the form is filled in, and asks to paste what would be too long for it", async () => {
  const report = await read(hashOf(CRASH));
  const short = issueAddress(FORM, report, "After the ads.", PASTE);
  assert.ok(short.fits);
  assert.ok(short.address.startsWith(`${FORM}?title=Crash%3A%20`));
  assert.equal(new URL(short.address).searchParams.get("body"), whole(report, "After the ads."));
  const long = issueAddress(FORM, report, "é".repeat(1_000), PASTE);
  assert.ok(!long.fits);
  assert.equal(new URL(long.address).searchParams.get("body"), PASTE);
});
