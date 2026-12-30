<p align="center">
  <img src="docs/images/mark.svg" width="72" height="72" alt="">
</p>

<h1 align="center">Xtra TV</h1>

<p align="center"><strong>Twitch, made for the remote.</strong><br>An unofficial Twitch app for Android TV, with no ads and no breaks.</p>

<p align="center"><strong>Website:</strong> <a href="https://andrianleah.github.io/xtra-tv/">andrianleah.github.io/xtra-tv</a></p>

<p align="center">
  <a href="https://github.com/AndrianLeah/xtra-tv/releases/latest/download/xtra-tv.apk">Download APK</a>
</p>

![Following: nine channels live, in a grid of previews four across, with lunaplays in focus, under the tabs Live, Videos and Channels](docs/images/following.webp)

## Watch, don't wait

- **No ads, and no breaks.** When Twitch starts an ad break, the stream keeps playing from the channel's recording, about 15 seconds behind, and the chat stays live. Back to live is there when you want it. When the channel raids another, the player goes along at the end of Twitch's countdown, unless you choose Stay here.
- **The people you follow, first.** Xtra TV opens on who is live now, four across. When nobody is, it shows who is popular. Their latest videos, and every channel you follow, offline too, are one tab away; the heart on a channel's page or in the player follows a new one. Browse, Search, channels, past broadcasts and clips are a press away.
- **The chat where you want it.** Beside the video, or over it, see-through or solid, on the side and at the size you choose. BTTV, 7TV and FFZ emotes, animated too. Polls and predictions show in it live; past broadcasts replay their chat.
- **Points while you watch.** Channel points are claimed by themselves.
- **Past broadcasts at your pace.** Past broadcasts and clips play at 1×, 1.25×, 1.5× or 2×. A past broadcast's chapters list the categories it went through; pressing one goes to where it starts.
- **One TV, the whole house.** Up to five people, each with their own sign-in, settings and place in every past broadcast, kept on Twitch too.

<img src="docs/images/player.webp" alt="The player: a live stream beside its chat, with the controls as a group of buttons and the heart that follows the channel" width="49%"> <img src="docs/images/whos-watching.webp" alt="Who's watching?: a shape and a colour for each person on the TV" width="49%">

## Install

Xtra TV requires Android TV 8 or later and follows your TV's language, with 15 available.

1. [Download the APK](https://github.com/AndrianLeah/xtra-tv/releases/latest/download/xtra-tv.apk) and install it on the TV with a file manager or `adb install xtra-tv.apk`.
2. Open Xtra TV. On your phone, open twitch.tv/activate and enter the code the TV shows.

From then on it updates itself: when there is a new version, Xtra TV offers it at start, with what changed. The first time, Android asks you to allow Xtra TV in **Settings › Device Preferences › Security & restrictions › Unknown sources**. **Settings › About** checks by hand, or turns the check off.

## What it connects to

Twitch, for everything you watch; recent-messages.robotty.de, for the chat's last messages before you opened it; BTTV, 7TV and FFZ, for their emotes; GitHub, to look for updates. Your sign-in stays on the TV and goes only to Twitch. When every copy of a stream has an ad and the channel's recording can't be read, Xtra TV may ask a public proxy for the stream: the proxy receives the channel name, nothing else.

## When something goes wrong

If Xtra TV closes by itself, its next start shows a code. Scan it with your phone: a page opens with the report, for you to read and then send as a GitHub issue, share or copy. The report is in the link itself, so nothing leaves the TV or your phone until you send it, and it says nothing of your account, the channels you watch or what you search for. For any other problem the same code is in **Settings › About › Report a problem**.

## Why it isn't on the Play Store

Xtra TV removes Twitch's ads and uses Twitch's private API, so it is installed from here only. It is not made or endorsed by Twitch.

## More for your TV

Made by the same person, free and open source too:

- **[Lanternfish Launcher](https://github.com/AndrianLeah/lanternfish-launcher)** is a home screen you fill yourself, where the app you're on lights up in its own colour and shape.
- **[Cathode](https://github.com/AndrianLeah/cathode)** is a video app with SmartTube's engine and an interface of its own, with comments and live chat beside the video.

## Built on Xtra

The Twitch, playback and ad-skipping code comes from [Xtra](https://github.com/crackededed/Xtra), through the fork by [thiscallnet](https://github.com/thiscallnet/Xtra), under a new interface made for the TV. [UPSTREAM.md](UPSTREAM.md) lists what was taken; [RELEASING.md](RELEASING.md) says how a version is published.

[AGPL-3.0](LICENSE), like Xtra.
