import assert from "node:assert/strict";
import test from "node:test";

import { CHANNELS } from "../shared/channels.js";
import { SHAPES } from "../shared/shapes.js";
import { PAST, pollOf, shapeOf } from "../tv/content.js";
import { clock, secondsOf } from "../tv/dom.js";
import { INITIAL, changed, focused, moved, neighbours, shown } from "../tv/state.js";

test("the focus moves in Following's two rows of four, and stops at their ends", () => {
  assert.equal(moved(0, "right"), 1);
  assert.equal(moved(3, "right"), 3);
  assert.equal(moved(4, "left"), 4);
  assert.equal(moved(1, "down"), 5);
  assert.equal(moved(5, "down"), 5);
  assert.equal(moved(5, "up"), 1);
  assert.equal(moved(1, "up"), 1);
});

test("a stream opens with the chat beside it, a past broadcast without; what was over the last one is gone", () => {
  const poll = changed(shown(INITIAL, "player", { channel: "rookplays" }), { poll: true, chip: "ad" });
  assert.deepEqual([poll.channel, poll.focus, poll.chat.place, poll.poll], ["rookplays", 3, "beside", true]);
  const past = shown(poll, "past", { channel: "kairo_tv" });
  assert.deepEqual([past.screen, past.channel, past.chat.place, past.poll, past.chip], ["past", "kairo_tv", "hidden", false, null]);
  const back = shown(past, "following");
  assert.deepEqual([back.screen, back.focus, back.channel], ["following", 1, "kairo_tv"]);
});

test("a change keeps the rest, the chat's too; an unknown stream changes nothing", () => {
  const open = shown(INITIAL, "player", { channel: "lunaplays", chat: { side: "left" } });
  assert.deepEqual(changed(open, { chat: { size: 9 } }).chat, { place: "beside", side: "left", size: 3 });
  assert.equal(changed(open, { chat: null }).chat.place, "hidden");
  assert.equal(changed(open, { channel: "nobody" }).channel, "lunaplays");
  assert.equal(changed(shown(open, "following"), { focus: 6 }).channel, "sabbia");
  assert.equal(changed({ ...open, uptime: "3:18:40" }, { channel: "kairo_tv" }).uptime, null, "the hour was the last stream's");
});

test("the list's first stream has none before it, its last none after, as in the app", () => {
  assert.deepEqual(neighbours("lunaplays").map((c) => c?.login), [undefined, "kairo_tv"]);
  assert.deepEqual(neighbours("driftwave").map((c) => c?.login), ["pixelpasta", "sabbia"]);
  assert.deepEqual(neighbours("nebula_nik").map((c) => c?.login), ["sabbia", undefined]);
});

test("the focus starts on Chat; behind live and in a past broadcast on the bar", () => {
  const live = shown(INITIAL, "player", {});
  assert.equal(focused(live), "chat");
  assert.equal(focused(changed(live, { chip: "ad" })), "bar");
  assert.equal(focused(shown(live, "past", {})), "bar");
  assert.equal(focused(changed(live, { button: "info" })), "info");
  assert.equal(focused(changed(live, { raid: { to: "driftwave" }, controls: false })), "stay");
});

test("every stream has a shape, a last broadcast and a poll whose shares are the whole", () => {
  for (const { login } of CHANNELS) {
    assert.ok(shapeOf(login) && PAST[login]?.length > 0, login);
    const { options, votes } = pollOf(login, true);
    assert.equal(options.reduce((sum, [, share]) => sum + share, 0), 100, login);
    // "votes" is written once in each language, in the form Russian, Ukrainian and Polish have after 5 to 20.
    assert.equal(new Intl.PluralRules("ru").select(votes), "many", `${login}: ${votes}`);
  }
});

test("a login has the shape the app gives it", () => {
  // OwnShape.kt: (login.hashCode() mod 7) of its list, worked out in Java.
  const app = { lunaplays: "cookie9", kairo_tv: "sunny", mossyboots: "cookie4", rookplays: "cookie9", pixelpasta: "clover4", driftwave: "cookie12", sabbia: "cookie7", nebula_nik: "clover4" };
  for (const { login } of CHANNELS) assert.equal(shapeOf(login), SHAPES[app[login]], login);
});

test("a length is written as the app writes it, without the hours when there are none", () => {
  assert.deepEqual([0, 42, 2900, 3600, 15128].map(clock), ["0:00", "0:42", "48:20", "1:00:00", "4:12:08"]);
  for (const { login, uptime } of CHANNELS) assert.equal(clock(secondsOf(uptime)), uptime, login);
});
