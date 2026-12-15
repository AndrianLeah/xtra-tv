# Languages

Approved by Andrian on 2026-12-15 ("Approvato"), from their request: "supporta le lingue più comuni che ha senso
supportare per un'app internazionale nel 2026, imposta come default quella del dispositivo poi l'utente può sovrascrivere
la scelta dal menu dell'app, se la lingua del dispositivo non è supportata imposta inglese". Ships with Plan 9 (v0.4.0).

## What

- 15 languages: English, Italian, Spanish, Portuguese (Brazil), French, German, Dutch, Polish, Turkish, Russian, Ukrainian,
  Japanese, Korean, Chinese (simplified), Chinese (traditional).
- The device's language by default; English when the device's is none of these.
- Settings → **Language**, between Account and About (mockup "Settings — Language, Italiano chosen and focused"): "Device
  language" first, with what it is, then each language in its own name, a check on the chosen one. It applies at once.
- The choice is per person, as every setting (Plan 8). "Who's watching?" is in the device's language.

## Not now

- Arabic and other right-to-left languages: the screens are laid out with absolute left offsets and need their own pass.
  With an Arabic device the app is in English, laid out left to right.
- Release notes (written in English on GitHub) and Twitch's own texts (chat notices) stay as they come.

## How

- Chosen: the app applies the language itself, in the composition (a context, configuration and default locale for the
  chosen language around every screen). No restart, no flash.
- Not chosen: Android's per-app language (Android 13; the Shield has 11), and recreating the activity on a change (a
  visible flash at every change of person).
- Texts made outside the screens (the details of Account's and About's rows) go through one object that follows the
  language.
- The last language is also kept where it can be read at once, so the first frame is already in it.

## Good to know

- Claude translates; no native speaker has checked the texts.
- The app's fonts have the Latin alphabets, Polish and Turkish included; Cyrillic, Japanese, Korean and Chinese show in
  Android's own font.
