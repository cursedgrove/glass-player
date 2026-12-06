# Glass Player

A native Meta Quest app that plays Spotify on floating, see-through glass panels in your room,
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
- Three glass panels appear in front of you over passthrough: **Browse** (left), **Now Playing** (right) and a **mini player** below.
- Grab a panel's edge with your hand or controller to move it.
- Select **Connect Spotify** and log in. The headset then shows up as a Spotify Connect speaker named "Glass Player (Quest)".
- Select the device name above the song title to move playback to another device.
- ⤡ hides the big panels and leaves only the mini player. ⤢ on the mini player brings them back.

## How it works
- Kotlin + Jetpack Compose on Meta Spatial SDK 0.15, running immersively with passthrough.
- Logs in to Spotify with PKCE inside the app (Client ID `3a013746f2944120bd93cec5594a2834`,
  redirect URI `https://cursedgrove.github.io/glass-player/callback`).
- Uses the Spotify Web API for search, library and controls.
- Plays audio through a hidden WebView running Spotify's Web Playback SDK (`web/engine.html`,
  hosted on GitHub Pages). If that can't start, the app controls Spotify on your other devices instead.

## Signing
Add the repo secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` so every build has the same signature
and installs as an update. Without them, each build uses a temporary key.
