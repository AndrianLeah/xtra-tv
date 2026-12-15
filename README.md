# Xtra TV

A Twitch client built for Android TV and the remote first, with no ads, made for an NVIDIA Shield on an OLED TV. It reuses the Twitch, playback and ad-skipping code of [Xtra](https://github.com/crackededed/Xtra) (fork by [thiscallnet](https://github.com/thiscallnet/Xtra)) under a new TV interface.

It removes Twitch's ads and uses Twitch's private API, so it is not on the Play Store: install the APK from the releases. Licensed under the GNU AGPL-3.0, like Xtra.

## Install

1. On the Shield (or any Android TV), allow installing apps from unknown sources for the app you will install with
   (a file manager, or ADB from a computer).
2. Download [`xtra-tv.apk`](https://github.com/AndrianLeah/xtra-tv/releases/latest/download/xtra-tv.apk), the latest release, and install it.
3. Open Xtra TV and sign in with the code shown on screen, on your phone.

## Updates

Xtra TV checks for a newer release when it starts and offers it with its notes. The first time, Android asks to allow
"Install unknown apps" for Xtra TV (Settings → Device Preferences → Security & restrictions → Unknown sources); after
that, updates install from the app and keep your sign-in. The check can be switched off, or run by hand, in
Settings → About. Releasing is described in [RELEASING.md](RELEASING.md).
