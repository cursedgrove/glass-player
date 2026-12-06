# Glass Player

A Meta Quest app that plays Spotify in floating, see-through glass windows,
styled after Apple's "liquid glass" look. Spotify Premium is required to play music on the headset.

## Get it
Download **GlassPlayer.apk** from [Releases → latest](https://github.com/cursedgrove/glass-player/releases/latest).
GitHub Actions builds it automatically on every push to `main`.

## Install on the Quest
1. Turn on Developer Mode for the headset in the Meta Horizon phone app.
2. Plug the Quest into your PC and allow USB debugging inside the headset.
3. Run `adb install -r GlassPlayer.apk`, or drag it into SideQuest.
4. On the Quest, open Library → Unknown Sources → **Glass Player**.

## Using it
- Glass Player opens as a normal Quest app window in your home, next to your other apps (it isn't an immersive environment).
- It has three separate windows that you can grab, move and resize on their own: **Now Playing**, **Library**, and a **Mini player**.
  Bring a window closer and it shrinks, the same as other Quest windows.
- The first time, log in on the Now Playing window. You can use **Connect Spotify**, or **Log in with the Quest Browser instead**.
- The headset shows up as a Spotify Connect speaker named "Glass Player (Quest)". Select the device name above the song title to switch devices.
- Buttons and sliders give a small vibration when you use them.

## How it works
- A 2D Horizon OS app made of three windows, built with Kotlin and Jetpack Compose. Each window has a see-through background.
- Logs in to Spotify with PKCE (Client ID `3a013746f2944120bd93cec5594a2834`).
- Uses the Spotify Web API for search, library and controls.
- Plays audio through a hidden WebView running Spotify's Web Playback SDK (`web/engine.html` on GitHub Pages).

## Signing
Add the repo secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` so every build has the same signature
and installs as an update. Without them, each build uses a temporary key.
