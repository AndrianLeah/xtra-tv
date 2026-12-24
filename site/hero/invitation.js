// The invitation, once: the remote presses by itself, so that who only looks also sees what the app is for. The next card
// has the focus, its stream opens with a message or two coming in, Following is back.

/** Each press and how long after the one before it comes, ms; the first one counts from when the page has settled. With
    the last spring it stays under 5 s. */
export const STEPS = [[1500, "right"], [650, "ok"], [2300, "back"], [560, "left"]];

export class Invitation {
  #page;
  #next = 0; // the step that comes
  #timer = 0;
  #under = false;
  #over = false;

  /** `press(key)` does a step; `may()` says whether it can start now; while the page is `hidden()`, `whenSeen(then)`
      calls `then` at the first look. */
  constructor(page) {
    this.#page = page;
  }
  /** It has begun and has presses still to make. */
  get under() {
    return this.#under;
  }
  /** It has ended, or never will start. */
  get over() {
    return this.#over;
  }
  /** The page has settled. */
  start() {
    if (!this.#over && !this.#timer) this.#wait();
  }
  stop() {
    clearTimeout(this.#timer);
    this.#timer = 0;
    this.#under = false;
    this.#over = true;
  }
  #wait() {
    const [ms, key] = STEPS[this.#next];
    this.#timer = setTimeout(() => {
      this.#timer = 0;
      if (!this.#next) {
        if (this.#page.hidden()) return this.#page.whenSeen(() => this.start());
        if (!this.#page.may()) return this.stop();
        this.#under = true;
      }
      this.#next++;
      if (this.#next < STEPS.length) this.#wait();
      else [this.#under, this.#over] = [false, true];
      this.#page.press(key);
    }, ms);
  }
}
