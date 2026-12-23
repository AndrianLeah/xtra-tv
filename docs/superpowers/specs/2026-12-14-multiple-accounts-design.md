# Multiple accounts: design

Plan 8 of Xtra TV. Builds on the main design (`2026-12-12-xtra-tv-design.md`) and on Plans 1–7. Decided with Andrian
in conversation on 2026-12-14; the parts marked *(Claude's call)* are proposals he can still correct.

## Why

Two people watch Twitch on the same TV, each with their own Twitch account. Andrian (2026-12-14): "usiamo twitch in
più persone"; "principalmente io guardo certe cose mia moglie altre quindi vogliamo le nostre preferenze"; "ogni
account deve avere le sue impostazioni". Today the app holds one sign-in: whoever is not signed in watches through the
other person's follows, settings and resume points, or signs the other out.

The account also shapes playback, not just Following: the playback token decides whether 1440p is offered, and for a
subscriber whether Twitch serves ads on the channels they subscribe to.

## Goals

- Several people signed in on one TV, each with their own Twitch account (Andrian's wife has hers).
- Each person has their own:
  - Following (it comes from their Twitch account);
  - settings: everything in Settings and in the player's Chat panel (Andrian's requirement);
  - resume points of past broadcasts *(Claude's call: "where I left off" is as personal as a setting)*;
  - playback with their own token (1440p, subscriber benefits).
- Choosing who is watching costs at most one press, and nothing at all with one account or when the household chose a
  fixed person (below).
- The current sign-in, settings and resume points carry over as the first person: nobody signs in again, nothing is
  lost.
- Back-stack hygiene, from Plan 7's review: the past-broadcast and clip screens left in the back stack stop reacting to
  the shared player (see its own section).

## Non-goals

- Profiles without a Twitch account (local favourites instead of Following): not needed, everyone has an account.
- PINs, locks or kids' profiles.
- Sending chat as the person (chat stays read-only and anonymous, as today).
- Syncing settings anywhere (no backup, no cloud): they live on the TV.
- The rest of the Plan 8 list (zapping, deep links, Settings → Appearance and Player, baseline profile, voice search):
  later plans, designed one at a time.

## Anti-goals (a failure even if it works)

- Watching through someone else's account without noticing: their follows, changes to their settings, their resume
  points.
- A switch that makes the person wait (a cold restart of the app on the Shield) or leaves the previous person's data on
  screen (their Following, their name, a saved tab).
- Everyone's data kept in memory on a 2 GB TV: only the current person's stores are open.
- Losing the current sign-in or settings when updating to this version.

## Approaches considered

1. **One store per person, swapped live** *(chosen by Andrian, "sì, va bene la 1")*. Each person has their own files
   (sign-in, settings, resume points); a small list for the whole TV says who is there, in which order, and the
   startup choice. Screens keep asking for "the settings" and "the token" through today's interfaces and get the
   current person's. Switching is instant; removing a person deletes their files. Cost: every in-memory value that
   depends on the person must be reloaded or dropped at a switch, and each one has to be found.
2. One store with everyone's data under a per-person key prefix. One file, nothing to swap. Rejected: everyone's data
   mixed together; removing a person means cleaning key by key; the resume store's "last 100 videos" order would have
   to be rebuilt per person.
3. Restart the app process at every switch, so it starts fresh with the new person's files. Simplest code, no stale
   state. Rejected: a cold start on the Shield (several seconds) at every switch, paid by whoever watches less, every
   time.

## Design

### People and what belongs to each

- A person is a Twitch account: its user id (the stable key), login, display name and profile picture, plus its
  sign-in (access and refresh token). The identity is fetched right after sign-in and refreshed when the app starts
  (names and pictures change) *(Claude's call)*.
- Per person: the sign-in, every setting except the two below, the resume points.
- Per TV *(Claude's call)*: the list of people and their order, the startup choice, who watched last, the automatic
  update switch (Settings → About; the installed app is one), and the device id the app sends Twitch (one per TV, as
  the Twitch apps do).
- A new person starts with the default settings, not a copy of someone else's *(Claude's call: predictable)*.
- At most 5 people *(Claude's call: a household; it keeps the picker on one row)*.
- Upgrading from 0.2.x: the existing sign-in, settings file and resume file become the first person, identified with
  one current-user query at first start. If that query cannot run (offline), the move waits for the next start and
  the app works as today meanwhile.

### At start

- No one signed in: Sign in, as today.
- One person: straight in as that person, no question (Andrian: "se c'è un solo account non chiedere chi guarda
  selezionalo da solo").
- Two or more: "Who's watching?" ("Chi guarda?"), with each person's picture and name and an Add tile; the person who
  watched last has the focus, so OK enters *(Claude's call)*. Unless the household turned it off:
- Settings → Account → "At start" ("All'avvio"): "Ask who's watching" (default) / "Open as <name>" for each person
  (Andrian: "metti l'opzione di non chiedere più all'avvio … mia moglie lo guarda molto meno di me"). It names a fixed
  person, never "whoever watched last": otherwise after his wife's evening Andrian would wake up in her account
  *(Claude's call)*. If that person is removed, it falls back to "Ask who's watching".
- "Start" is also coming back to the app after at least 30 minutes away: the TV slept, or Home and back later
  (Andrian: "Dopo 30 minuti fuori"). The rule above runs again, with the back stack cleared and any stream that was
  reopening stopped, so nobody wakes up in the other person's account or stream. Back within 30 minutes, everything is
  where it was, as today. A cold start (including Android restoring the app after killing it) always runs the rule.
- The update offer made at start (Plan 6) comes after the choice, on the first screen of the app proper, never on top
  of "Who's watching?".

```
Who's watching?
   [ picture ]   [ picture ]   [ + ]
   Andrian       (his wife)    Add
```

### Switching

- The current person's picture sits in the top bar (with Following, Browse, Search, Settings); it opens "Who's
  watching?" from anywhere in the top navigation *(Claude's call)*.
- A switch opens Following for the new person with a cleared back stack and no saved tab state: nothing of the
  previous person stays on screen or behind it (this also ends any player left in the back stack).
- Anything held in memory that depends on the person is dropped or reloaded at the switch (Following, the name in
  Settings → Account, cached queries). The chat, emotes and badges do not depend on the person.

### Adding and removing

- Add: from the Add tile or Settings → Account → "Add person": today's Sign in screen (code and QR, scanned on that
  person's own phone), now with a way back. Signing in as someone already on the TV refreshes their sign-in instead of
  adding them twice.
- Sign out (Settings → Account): removes the current person only, with their settings and resume points, after a
  confirmation that says so ("Sign out Andrian? Their settings and resume points on this TV are deleted.") *(Claude's
  call: unlike today, the press now deletes data that a QR scan does not bring back)*. Then: one person left →
  straight in as them; several → "Who's watching?" (or the startup person); none → Sign in. Twitch is asked, once and in
  the background, to cancel the access token taken off the TV (`oauth2/revoke`), which otherwise never expires; offline it
  is only deleted here.
- Twitch refusing a person's refresh token (password changed, access revoked): today that signs the app out. Now that
  person stays on the TV with their settings, marked "Sign in again" on "Who's watching?"; choosing them opens Sign in,
  and signing in as the same account restores them. That Sign in screen also offers "Remove from this TV" (with the
  same confirmation), so a person nobody can sign in as again does not keep a place for good *(Claude's call)*.

### Where it lives (module rules unchanged: `app` → `feature:*` → `core:*`)

- A core module (new, or inside an existing one if it fits) owns the people list, the current person as an observable
  value, the per-TV choices, and gives each person their files. `TokenStore`, `SettingsStore` and `ResumePositions`
  keep their interfaces and resolve to the current person, so features do not change.
- Settings say whether they belong to the person (default) or the TV (the update switch and the startup choice).
- `feature:signin`: "Who's watching?", Sign in with a way back, the Account section's new rows.
- `app`: wiring, the start rule above in the shell, the picture in the top bar.
- Only the current person's DataStore files are open; the previous person's are released at a switch (DataStore allows
  one instance per file).

### Look

Drawn in `design/xtra-tv.figcraft` before any UI code, and approved by Andrian, as in Plan 7: "Who's watching?" with
two people and Add (and a person marked "Sign in again"), the top bar with the picture, Settings → Account with the new
rows, Sign in with its way back (and with "Remove from this TV" for a person marked "Sign in again"), the sign-out
confirmation. English and Italian copy, e.g. "Who's watching?" / "Chi guarda?", "Add" / "Aggiungi",
"At start" / "All'avvio", "Ask who's watching" / "Chiedi chi guarda", "Open as %1$s" / "Entra come %1$s", "Add
person" / "Aggiungi persona", "Sign in again" / "Accedi di nuovo".

### Back-stack hygiene

`VodViewModel` and `ClipViewModel` left in the back stack still collect the shared player's end: a live stream's error
can mark a past broadcast Failed, or Ended and saved as watched. They act on shared player events only between their
screen's start and stop, as Plan 7 made `PlayerViewModel` and `LiveTimeline` do, test first.

## Verification

- Unit tests, test first: the store resolving to the current person; per-TV settings staying put across a switch; the
  start rule (none / one / several / fixed person / fixed person removed) and coming back after 29 and 31 minutes
  away; the upgrade move from 0.2.x (and its retry
  when offline); a switch clearing what the previous person left; adding the same account twice; sign out of the
  current person; a refused refresh keeping the person; the two back-stack fixes.
- Emulator: upgrade from a 0.2.0 install keeps the sign-in and settings; the screens against the mockups. A second
  account needs a person to scan the QR: Andrian (or his wife) does it, after being asked.
- Shield, after asking Andrian: both accounts, switching, memory before and after a few switches (only the current
  person's stores open).

## Left to the builder

The module's name and boundaries, how settings declare their scope, how files are named and moved at the upgrade, how
the picture is loaded and cached, the exact focus order on "Who's watching?", and the test names.

## Release

v0.3.0, with Andrian's OK on the push and the notes.
